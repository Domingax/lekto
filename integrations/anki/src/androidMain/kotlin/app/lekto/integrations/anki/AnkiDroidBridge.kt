package app.lekto.integrations.anki

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Android driver behind [AnkiBridge] (issue #344, ticket #349): AnkiDroid's
 * `ContentProvider` over its documented `FlashCardsContract`, in the order the
 * #347 spike proved (`docs/research/anki-bridge/spike.md`).
 *
 * A send is one transaction: check availability, ensure the runtime permission,
 * ensure the per-language deck, ensure the global `Lekto` note type, skip an
 * exact duplicate, bulk-insert the note into the target deck, then suspend the
 * card the setting did not ask for. Every provider call is a synchronous binder
 * call, so the whole sequence runs on [ioDispatcher].
 *
 * The driver never modifies a user's existing note type: an incompatible
 * `Lekto` is reported as [AnkiFailure.INCOMPATIBLE_NOTE_TYPE]. Provider and
 * binder exceptions are mapped to [AnkiFailure] values; no message reaches the
 * UI, and availability never prompts.
 *
 * @param context any context; the driver keeps its application context.
 * @param permission the seam that requests `READ_WRITE_DATABASE`. The driver
 *   checks `checkSelfPermission` first, so an already-granted permission never
 *   calls it.
 * @param ioDispatcher where the blocking binder calls run; tests or a caller
 *   that already owns an IO-bound coroutine may supply their own.
 */
class AnkiDroidBridge(
    context: Context,
    private val permission: AnkiPermission,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AnkiBridge {

    private val appContext: Context = context.applicationContext ?: context
    private val client = AnkiDroidClient(appContext.contentResolver)

    override fun availability(): AnkiAvailability {
        val provider = appContext.packageManager.resolveContentProvider(
            AnkiDroidContract.PROVIDER_AUTHORITY,
            PackageManager.GET_META_DATA,
        )
        return when {
            provider == null -> unavailableAvailability(appContext.packageManager)

            provider.specVersion() >= AnkiDroidContract.REQUIRED_PROVIDER_SPEC -> AnkiAvailability.AVAILABLE

            // Installed and resolvable, but too old to target a deck: the product
            // hides every send affordance, the same as a disabled API.
            else -> AnkiAvailability.API_DISABLED
        }
    }

    override suspend fun send(request: AnkiSendRequest): AnkiSendResult = withContext(ioDispatcher) {
        if (availability() != AnkiAvailability.AVAILABLE) {
            return@withContext AnkiSendResult.Failed(AnkiFailure.UNAVAILABLE)
        }
        try {
            if (!hasPermission()) {
                return@withContext AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED)
            }
            addNote(request)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: SecurityException) {
            AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED)
        } catch (_: Exception) {
            failureAfterProviderError()
        }
    }

    private fun addNote(request: AnkiSendRequest): AnkiSendResult {
        val mapping = noteFor(request.entry, request.bookTitle, request.target)
        val deckId = ensureDeck(request.target.deckName)
        return when (val noteType = ensureNoteType(deckId)) {
            NoteTypeSetup.Incompatible -> AnkiSendResult.Failed(AnkiFailure.INCOMPATIBLE_NOTE_TYPE)
            is NoteTypeSetup.Ready -> addToDeck(deckId, noteType.modelId, request, mapping)
        }
    }

    private fun addToDeck(
        deckId: Long,
        modelId: Long,
        request: AnkiSendRequest,
        mapping: AnkiNoteMapping,
    ): AnkiSendResult {
        val selection = duplicateQuery(request.target, mapping.note.key)
        return when (val insertion = insertNote(deckId, modelId, mapping.note, selection)) {
            InsertOutcome.AlreadyThere -> AnkiSendResult.AlreadyThere

            is InsertOutcome.Inserted -> {
                insertion.noteId?.let { noteId -> suspendUnwantedCard(noteId, mapping) }
                AnkiSendResult.Added(
                    recognition = true,
                    // The note always carries both cards when it has a context
                    // prompt; suspension changes which one is active, not which
                    // cards the note has.
                    context = mapping.note.hasContextCard,
                    fallbackToRecognition = mapping.fallbackToRecognition,
                )
            }
        }
    }

    /**
     * Skips an exact duplicate, then bulk-inserts the note. The provider reports
     * a duplicate race as a rejected insert, which is the same outcome; any
     * other rejection is a real failure mapped by [send].
     */
    private fun insertNote(deckId: Long, modelId: Long, note: AnkiNote, selection: String): InsertOutcome {
        if (client.findNoteId(selection, note.key) != null) return InsertOutcome.AlreadyThere
        val failure = runCatching { client.bulkInsertNote(deckId, modelId, note) }.exceptionOrNull()
        return when {
            failure == null -> InsertOutcome.Inserted(client.findNoteId(selection, note.key))
            failure is CancellationException -> throw failure
            failure.isDuplicateRejection() -> InsertOutcome.AlreadyThere
            else -> throw failure
        }
    }

    /**
     * The target deck, created on first use. AnkiDroid rejects a duplicate deck
     * name with [`IllegalArgumentException`], so a creation race re-queries
     * instead of failing the send.
     */
    private fun ensureDeck(deckName: String): Long {
        client.decks().firstOrNull { it.name == deckName }?.let { return it.id }
        return try {
            client.insertDeck(deckName)
        } catch (race: IllegalArgumentException) {
            client.decks().firstOrNull { it.name == deckName }?.id ?: throw race
        }
    }

    /**
     * The global `Lekto` note type, created on first use with both templates. An
     * existing type is reused only when its six fields, its two cards and both
     * templates' names and bodies match; it is never migrated or edited.
     */
    private fun ensureNoteType(deckId: Long): NoteTypeSetup {
        val existing = client.models().firstOrNull { it.name == LektoNoteType.NAME }
        if (existing != null) {
            val compatible = existing.fieldNames == LektoNoteType.FIELD_NAMES &&
                existing.cardCount == LektoNoteType.TEMPLATES.size &&
                client.templates(existing.id).matches(LektoNoteType.TEMPLATES)
            return if (compatible) NoteTypeSetup.Ready(existing.id) else NoteTypeSetup.Incompatible
        }
        val modelId = client.insertModel(deckId)
        LektoNoteType.TEMPLATES.forEach { template -> client.updateTemplate(modelId, template) }
        return NoteTypeSetup.Ready(modelId)
    }

    /**
     * Keeps only the cards the setting asked for by suspending the other one.
     * A note without a context prompt has no context card, so ord 1 is never
     * suspended; [AnkiCards.BOTH] suspends nothing.
     */
    private fun suspendUnwantedCard(noteId: Long, mapping: AnkiNoteMapping) {
        if (!mapping.note.hasContextCard) return
        val ordinal = when (mapping.cards) {
            AnkiCards.RECOGNITION -> CONTEXT_ORDINAL
            AnkiCards.CONTEXT -> RECOGNITION_ORDINAL
            AnkiCards.BOTH -> return
        }
        client.suspendCard(noteId, ordinal)
    }

    private suspend fun hasPermission(): Boolean =
        appContext.checkSelfPermission(AnkiPermission.READ_WRITE_DATABASE) == PackageManager.PERMISSION_GRANTED ||
            permission.ensure()

    /** The provider was reachable at the start of the send; if it is gone now, say so. */
    private fun failureAfterProviderError(): AnkiSendResult = when (availability()) {
        AnkiAvailability.AVAILABLE -> AnkiSendResult.Failed(AnkiFailure.FAILED)
        else -> AnkiSendResult.Failed(AnkiFailure.BRIDGE_DISABLED)
    }
}

/** Whether a first send created the note type or found a compatible one. */
private sealed interface NoteTypeSetup {

    data class Ready(val modelId: Long) : NoteTypeSetup

    data object Incompatible : NoteTypeSetup
}

/** What the duplicate-check-and-insert step did, with the id suspension needs. */
private sealed interface InsertOutcome {

    data object AlreadyThere : InsertOutcome

    data class Inserted(val noteId: Long?) : InsertOutcome
}

/** The provider declares no spec below this, and spec 1 cannot target a deck. */
private const val DEFAULT_PROVIDER_SPEC = 1

/** `Reconnaissance` is template ord 0; `Contexte` is ord 1. */
private const val RECOGNITION_ORDINAL = 0
private const val CONTEXT_ORDINAL = 1

/** Distinguishes an installed AnkiDroid with its API off from an absent one; never prompts. */
private fun unavailableAvailability(packageManager: PackageManager): AnkiAvailability =
    if (isAnkiDroidInstalled(packageManager)) AnkiAvailability.API_DISABLED else AnkiAvailability.NOT_INSTALLED

@Suppress("DEPRECATION") // The flags overload needs API 33; minSdk is 27.
private fun isAnkiDroidInstalled(packageManager: PackageManager): Boolean = try {
    packageManager.getPackageInfo(AnkiDroidContract.PACKAGE, 0)
    true
} catch (_: PackageManager.NameNotFoundException) {
    false
}

private fun ProviderInfo.specVersion(): Int = metaData?.getInt(AnkiDroidContract.PROVIDER_SPEC) ?: DEFAULT_PROVIDER_SPEC

/** Whether the provider's templates are exactly the note type's, ord by ord. */
private fun List<AnkiTemplateRow>.matches(expected: List<AnkiCardTemplate>): Boolean {
    if (size != expected.size) return false
    val actualByOrd = associateBy(AnkiTemplateRow::ordinal)
    return expected.all { template ->
        val actual = actualByOrd[template.ordinal] ?: return@all false
        actual.name == template.name && actual.question == template.question && actual.answer == template.answer
    }
}

private fun Throwable.isDuplicateRejection(): Boolean = generateSequence(this) { failure -> failure.cause }
    .any { failure -> failure.message?.contains("duplicate", ignoreCase = true) == true }

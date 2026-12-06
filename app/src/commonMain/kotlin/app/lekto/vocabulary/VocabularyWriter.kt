package app.lekto.vocabulary

import app.lekto.core.MasteryLevel
import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.reader.MasteryController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * The one funnel for every **Vocabulary entry** write (issue #388): the reader's
 * panel, the **Guide**'s demonstrated save and the **Vocabulary** list's level
 * change all come through here, so the entry is built once, the blocking vault
 * write runs on [dispatcher] once, and the outcome is reported once (issue #279;
 * ADR-0032).
 *
 * A `null` [mastery] means this build wires no **Vocabulary** store: nothing is
 * ever saved, and every write reports that honestly instead of silently doing
 * nothing. A save that the **Vault** refuses returns `null` too, so a screen can
 * state the failure without inventing a second rule.
 *
 * [dispatcher] is injected because a hard-coded one cannot be driven by virtual
 * time (docs/development.md, "Deterministic seams"); it is the only place a
 * vocabulary write moves off the caller's thread.
 */
class VocabularyWriter(private val mastery: MasteryController?, private val dispatcher: CoroutineDispatcher) {

    /** Whether this build wires a **Vocabulary** store, so a caller can tell "nothing saves here" from a refusal. */
    val canSave: Boolean get() = mastery != null

    /**
     * Saves [level] on the word [key] and returns the written entry, or `null`
     * when there is no store or the **Vault** refused. [bookId] is the book the
     * word was saved from, which the entry remembers as part of its history
     * (issue #280; ADR-0050).
     */
    @Suppress("LongParameterList") // The entry's five facts plus the book; a bundle would restate the entry.
    suspend fun save(
        key: WordKey,
        surface: String,
        translation: String?,
        contextSentence: String?,
        level: MasteryLevel,
        bookId: String? = null,
    ): VocabularyEntry? {
        val writer = mastery ?: return null
        val entry = VocabularyEntry.saved(
            key = key,
            surface = surface,
            translation = translation,
            contextSentence = contextSentence,
            mastery = level,
        )
        val landed = withContext(dispatcher) { writer.save(entry, bookId) }
        return if (landed) writer.entryFor(key) else null
    }

    /**
     * Raises the **stored** entry of [key] to [level] (issue #178) and returns the
     * written entry, or `null` when the word is unknown or the write was refused.
     * It starts from the stored record, never a row's pack-derived copy, so a
     * derived translation never reaches the **Vault** (ADR-0032).
     */
    @Suppress("ReturnCount") // Three guards name the ways there is nothing to raise; one happy path follows.
    suspend fun raise(key: WordKey, level: MasteryLevel): VocabularyEntry? {
        val writer = mastery ?: return null
        val stored = writer.entryFor(key) ?: return null
        val landed = withContext(dispatcher) { writer.save(stored.copy(mastery = level)) }
        return if (landed) writer.entryFor(key) else null
    }

    /** Deletes [key]'s entry, so the reader drops its colour and sync pushes the removal (ADR-0028). */
    suspend fun delete(key: WordKey) {
        val writer = mastery ?: return
        withContext(dispatcher) { writer.delete(key) }
    }
}

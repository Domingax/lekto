package app.lekto.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import app.lekto.core.dictionary.dictionaryShortcuts
import app.lekto.core.dictionary.translationShortcut
import app.lekto.core.text.baseLanguage
import app.lekto.dictionary.Pronunciation
import app.lekto.dictionary.VocabularyPanel
import app.lekto.dictionary.WordLookupActions
import app.lekto.dictionary.WordLookupPanel
import app.lekto.translation.PhraseLookupActions
import app.lekto.translation.PhraseLookupPanel
import app.lekto.translation.PhraseTranslationUiState

/**
 * The two lookup panels the reader may show, and the switch between them: one
 * kind leaves on its own 240 ms exit before the other mounts, so no panel is
 * disposed mid-flight and two are never open together (ADR-0053).
 */
private class LookupPanels(initialWord: WordSelection?, initialPhrase: PhraseSelection?) {
    var word by mutableStateOf(initialWord)
    var wordOpen by mutableStateOf(initialWord != null)
    var phrase by mutableStateOf(initialPhrase)
    var phraseOpen by mutableStateOf(initialPhrase != null)
    private var pendingWord by mutableStateOf<WordSelection?>(null)
    private var pendingPhrase by mutableStateOf<PhraseSelection?>(null)

    /** Follows the app's live lookup, keeping the outgoing panel until its exit reports. */
    fun sync(nextWord: WordSelection?, nextPhrase: PhraseSelection?) {
        when {
            nextWord != null -> showWord(nextWord)
            nextPhrase != null -> showPhrase(nextPhrase)
            else -> close()
        }
    }

    /** A word is live: replace it in place, or queue it behind a leaving phrase. */
    private fun showWord(next: WordSelection) {
        when {
            word != null -> {
                word = next
                wordOpen = true
                pendingWord = null
            }

            phrase != null || phraseOpen -> {
                pendingWord = next
                phraseOpen = false
            }

            else -> {
                word = next
                wordOpen = true
            }
        }
    }

    /** A phrase is live: replace it in place, or queue it behind a leaving word. */
    private fun showPhrase(next: PhraseSelection) {
        when {
            phrase != null -> {
                phrase = next
                phraseOpen = true
                pendingPhrase = null
            }

            word != null || wordOpen -> {
                pendingPhrase = next
                wordOpen = false
            }

            else -> {
                phrase = next
                phraseOpen = true
            }
        }
    }

    /** Nothing is live: let whichever panel is mounted leave, and forget what was queued. */
    private fun close() {
        wordOpen = false
        phraseOpen = false
        pendingWord = null
        pendingPhrase = null
    }

    /** The word sheet finished its exit; show the phrase that was waiting for it, if still live. */
    fun wordClosed(livePhrase: PhraseSelection?) {
        word = null
        wordOpen = false
        pendingPhrase?.let { next ->
            if (livePhrase == next) {
                phrase = next
                phraseOpen = true
            }
            pendingPhrase = null
        }
    }

    /** The phrase sheet finished its exit; show the word that was waiting for it, if still live. */
    fun phraseClosed(liveWord: WordSelection?) {
        phrase = null
        phraseOpen = false
        pendingWord?.let { next ->
            if (liveWord == next) {
                word = next
                wordOpen = true
            }
            pendingWord = null
        }
    }
}

/** The panel for the open word or phrase, in the context column or bottom-aligned over the reader. */
@Suppress("LongParameterList", "LongMethod") // The lookup, its host and its measured height; its two retained panels.
@Composable
internal fun LookupOverlays(
    lookup: Lookup,
    language: String?,
    openUrl: (String) -> Unit,
    inColumn: Boolean,
    modifier: Modifier,
    origin: FocusRequester,
    onWordPanelHeight: (Int) -> Unit,
) {
    // The sheet keeps the last word or phrase through its exit. A lookup of the
    // other kind waits in a pending slot until the outgoing sheet reports that its
    // exit finished, so neither panel is disposed mid-flight and two are never
    // open together.
    val panels = remember { LookupPanels(lookup.selection, lookup.phrase) }
    panels.sync(lookup.selection, lookup.phrase)
    panels.word?.let { selected ->
        LookupPanel(
            selected = selected,
            pronunciation = lookup.pronunciation,
            vocabulary = lookup.vocabulary,
            translationLanguage = lookup.translationLanguage,
            openUrl = openUrl,
            onOpenSettings = lookup.onOpenSettings,
            onDismiss = lookup.onDismiss,
            onPanelHeight = onWordPanelHeight,
            inColumn = inColumn,
            origin = origin,
            open = panels.wordOpen,
            modifier = modifier,
            onClosed = { panels.wordClosed(lookup.phrase) },
        )
    }
    panels.phrase?.let { selected ->
        PhrasePanel(
            phrase = selected,
            language = language,
            translationLanguage = lookup.translationLanguage,
            openUrl = openUrl,
            translation = lookup.translation,
            onOpenSettings = lookup.onOpenSettings,
            onCancel = lookup.onTranslateCancel,
            onRetry = lookup.onTranslateRetry,
            onDownloadModel = lookup.onDownloadModel,
            onUseProvider = lookup.onUseProvider,
            onDismiss = lookup.onDismiss,
            inColumn = inColumn,
            origin = origin,
            open = panels.phraseOpen,
            modifier = modifier,
            onClosed = { panels.phraseClosed(lookup.selection) },
        )
    }
}

/** The lookup panel for [selected], with the book's reference shortcuts built for its language. */
@Suppress("LongParameterList") // The panel's inputs are independent; a bundle would only hide that.
@Composable
private fun LookupPanel(
    selected: WordSelection,
    pronunciation: Pronunciation,
    vocabulary: VocabularyPanel,
    translationLanguage: String?,
    openUrl: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    onPanelHeight: (Int) -> Unit,
    inColumn: Boolean,
    origin: FocusRequester,
    open: Boolean,
    modifier: Modifier = Modifier,
    onClosed: () -> Unit = {},
) {
    val token = selected.tap.token
    val language = token.key.language?.let { code -> baseLanguage(code) }
    val shortcuts = remember(token, language, translationLanguage) {
        dictionaryShortcuts(token.surface, language, translationLanguage)
    }
    WordLookupPanel(
        result = selected.result,
        term = token.surface,
        shortcuts = shortcuts,
        actions = WordLookupActions(
            onOpenShortcut = { shortcut -> openUrl(shortcut.url) },
            onDismiss = onDismiss,
        ),
        pronunciation = pronunciation,
        vocabulary = vocabulary,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
        inColumn = inColumn,
        open = open,
        origin = origin,
        onHeight = onPanelHeight,
        onClosed = onClosed,
    )
}

/**
 * The phrase panel for [phrase] (issue #87): the book's zero-configuration
 * **Translation shortcut**, built from the book's language and the pack's target
 * language. It needs no provider and no key, so the panel always offers it.
 */
@Suppress("LongParameterList") // The panel's inputs are independent; a bundle would only hide that.
@Composable
private fun PhrasePanel(
    phrase: PhraseSelection,
    language: String?,
    translationLanguage: String?,
    openUrl: (String) -> Unit,
    translation: PhraseTranslationUiState,
    onOpenSettings: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDownloadModel: () -> Unit,
    onUseProvider: () -> Unit,
    onDismiss: () -> Unit,
    inColumn: Boolean,
    origin: FocusRequester,
    open: Boolean,
    modifier: Modifier = Modifier,
    onClosed: () -> Unit = {},
) {
    val shortcut = remember(phrase, language, translationLanguage) {
        translationShortcut(
            phrase.text,
            language?.let { code -> baseLanguage(code) },
            translationLanguage,
        )
    }
    PhraseLookupPanel(
        phrase = phrase.text,
        shortcut = shortcut,
        actions = PhraseLookupActions(
            onOpenShortcut = { chosen -> openUrl(chosen.url) },
            onDismiss = onDismiss,
            onCancel = onCancel,
            onUseProvider = onUseProvider,
            onDownloadModel = onDownloadModel,
            onRetry = onRetry,
        ),
        translation = translation,
        sentence = phrase.sentence,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
        inColumn = inColumn,
        open = open,
        origin = origin,
        onClosed = onClosed,
    )
}

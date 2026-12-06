package app.lekto.reader

import app.lekto.dictionary.Pronunciation
import app.lekto.dictionary.VocabularyPanel
import app.lekto.translation.PhraseTranslationUiState

/**
 * The lookup panel's live state and events, bundled so the reader's signature
 * stays small: the word or phrase whose panel is open, its pronunciation and
 * vocabulary controls, and the taps that open and close it (issues #19, #21, #22
 * and #87).
 */
@Suppress("LongParameterList") // The reader's own pieces, bundled as one value; a second bundle only hides them.
internal class Lookup(
    val selection: WordSelection?,
    val phrase: PhraseSelection?,
    val pronunciation: Pronunciation,
    val vocabulary: VocabularyPanel,
    val translation: PhraseTranslationUiState,
    val translationLanguage: String?,
    val onTranslateCancel: () -> Unit,
    val onTranslateRetry: () -> Unit = {},
    val onDownloadModel: () -> Unit = {},
    val onUseProvider: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onWordTap: (WordTap) -> Unit,
    val onPhraseSelected: (PhraseSelection) -> Unit,
    val onDismiss: () -> Unit,
) {
    /** Whether a word or phrase panel is open above the reader, for the page's dismiss scrim. */
    val hasPanel: Boolean get() = selection != null || phrase != null
}

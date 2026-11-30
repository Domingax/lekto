package app.lekto.catalogue

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lekto.core.book.Book
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.catalogue.CatalogueListing

/**
 * The **Catalogue** list's view state (issue #362): the query the reader typed,
 * the **Reading language** chips they have selected, and the rows the two narrow
 * the asset to. It is view state only — nothing here reaches the **Vault** — so it
 * lives no longer than the screen.
 *
 * The chips open on the reader's declared **Reading languages** that the asset
 * offers, or on every offered language when none of the declared ones is offered,
 * so the shelf always shows what it has. The last selected chip cannot be turned
 * off: the design has no "no languages" state, so a chip tap can never empty the
 * list. The selection is always a non-empty subset of [offeredLanguages], which
 * is why [CatalogueUiState.narrowed] can compare the two sets directly.
 */
class CatalogueController(private val entries: List<CatalogueEntry>, readingLanguages: List<String> = emptyList()) {
    /** The languages the asset holds, each once, in the **Languages** surface's name order. */
    val offeredLanguages: List<String> = CatalogueListing.of(entries).offeredLanguages

    /** The text in the search field. */
    var query by mutableStateOf("")
        private set

    /** The languages the chips keep; never empty while the asset holds one. */
    var selectedLanguages by mutableStateOf(initialSelection(offeredLanguages, readingLanguages))
        private set

    /** Replaces the search text; every keystroke is the reader's. */
    fun search(text: String) {
        query = text
    }

    /** Empties the search field, leaving the chips as they were. */
    fun clearSearch() {
        query = ""
    }

    /**
     * Turns [language] on, or off when another chip remains selected. Tapping the
     * only selected chip is a no-op, so the list never empties on a language.
     */
    fun toggleLanguage(language: String) {
        if (language !in offeredLanguages) return
        selectedLanguages = if (language in selectedLanguages) {
            if (selectedLanguages.size == 1) selectedLanguages else selectedLanguages - language
        } else {
            selectedLanguages + language
        }
    }

    /** The screen's state for [books], the **Library**'s books whose origins mark entries owned. */
    fun state(books: List<Book> = emptyList()): CatalogueUiState = CatalogueUiState(
        listing = CatalogueListing.of(entries, books, query, selectedLanguages),
        query = query,
        selectedLanguages = selectedLanguages,
    )

    private companion object {
        /** The declared languages the asset offers, or every offered language when none is. */
        fun initialSelection(offered: List<String>, readingLanguages: List<String>): Set<String> {
            val declared = readingLanguages.toSet().intersect(offered.toSet())
            return declared.ifEmpty { offered.toSet() }
        }
    }
}

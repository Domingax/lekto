package app.lekto.catalogue

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.lekto.core.book.Book
import app.lekto.core.catalogue.CatalogueEntry

/**
 * The Catalogue package's session and its two destinations (issue #392): the
 * list and one **Entry**'s **fourth cover** share one [CatalogueController], so a
 * transfer keeps running while its page is closed and reopening the row returns
 * to the one control that can stop it. [books] is the shelf's listing — the state
 * the root collects because the **Library**, the Anki section and Settings read
 * it too — carried so an entry the **Library** already holds is marked owned
 * without a network call (ADR-0056).
 */
internal class CatalogueSession(
    val controller: CatalogueController,
    val books: List<Book>,
    val covers: CatalogueCoverLoader?,
    val openUrl: (String) -> Unit,
) {

    /**
     * The list's state, recomputed only when the query, the chips, a download or
     * [books] change (issue #418). An unrelated ancestor recomposition — a sync
     * tick, an Anki or artifact state — reads this same value instead of
     * rebuilding 2 041 rows.
     */
    val state: CatalogueUiState by derivedStateOf { controller.state(books) }
}

/** Builds the Catalogue's session once, above the router, over the controller the root owns. */
@Composable
internal fun rememberCatalogueSession(
    controller: CatalogueController,
    books: List<Book>,
    covers: CatalogueCoverLoader?,
    openUrl: (String) -> Unit,
): CatalogueSession = remember(controller, books, covers, openUrl) {
    CatalogueSession(controller, books, covers, openUrl)
}

/** Where the Catalogue's taps lead: into an **Entry**'s page, or into a **Book** it made readable. */
internal class CatalogueNavigation(
    val onOpenEntry: (CatalogueEntry) -> Unit,
    val onRead: (Book) -> Unit,
    val onBack: () -> Unit,
)

/**
 * The **Catalogue** destination (issues #362, #363): the list over the entries this
 * build ships, narrowed by the reader's query and language chips. The query and the
 * chip selection are the controller's view state; the books the **Library** holds
 * mark entries owned without a network call (ADR-0056). A row opens its book's page.
 */
@Composable
internal fun CatalogueDestination(session: CatalogueSession, navigation: CatalogueNavigation) {
    CatalogueScreen(
        state = session.state,
        actions = CatalogueActions(
            onSearch = session.controller::search,
            onToggleLanguage = session.controller::toggleLanguage,
            onClearSearch = session.controller::clearSearch,
            onOpen = { row -> navigation.onOpenEntry(row.entry) },
        ),
        covers = session.covers,
    )
}

/**
 * One **Catalogue Entry**'s page (issue #363): the fourth cover over the same
 * controller, so its action and the row behind read one word per state. Leaving
 * the page leaves the download running; `Cancel` lives here, so reopening the row
 * returns to the one control that can stop it. Once the **Library** holds the
 * book, `Read` resolves it by its **Catalogue origin** and opens the reader, so
 * Back returns to this page (docs/design.md §7.9).
 */
@Composable
internal fun CatalogueBookDestination(
    session: CatalogueSession,
    entry: CatalogueEntry,
    navigation: CatalogueNavigation,
) {
    CatalogueBookScreen(
        entry = entry,
        state = session.controller.stateOf(entry, session.books),
        actions = CatalogueBookActions(
            onBack = navigation.onBack,
            onDownload = { session.controller.download(entry) },
            onCancel = { session.controller.cancel(entry) },
            onRetry = { session.controller.retry(entry) },
            onDismissFailure = { session.controller.dismissFailure(entry) },
            onRead = { session.controller.bookFor(entry, session.books)?.let(navigation.onRead) },
            onBackToCatalogue = navigation.onBack,
            onOpenSourcePage = { session.openUrl(entry.pageUrl) },
        ),
        covers = session.covers,
    )
}

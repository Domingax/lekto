package app.lekto.library

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.lekto.core.book.Book
import app.lekto.core.book.BookLibrary
import app.lekto.platform.PickedFile
import app.lekto.reader.MasteryController
import app.lekto.text.AppMessage
import app.lekto.text.TextKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The Library package's destination and its wiring (issue #392): the shelf's
 * composition lives here, beside the screen, rather than in `App.kt`.
 *
 * [state] arrives collected because the shelf is a fact several screens read —
 * the **Catalogue**'s owned marks, the Anki library, Settings' **Reading
 * language**s and the **Guide**'s gate (issue #390's rule, restated in ADR-0063).
 * Everything else is the module's own: the controller the shelf drives, the
 * platform picker its **Import** calls, and the two derived-asset loaders its
 * rows resolve their cover and **Resume snippet** through.
 */
@Suppress("LongParameterList") // The shelf's controller, its state, its loaders and the platform picker.
internal class LibrarySession(
    val state: LibraryUiState,
    val controller: LibraryController,
    val mastery: MasteryController?,
    val scope: CoroutineScope,
    val pickFile: (suspend () -> PickedFile?)?,
    val covers: LibraryBookCovers,
    val snippets: LibraryBookSnippets,
)

/**
 * Builds the Library's session once, above the router, so its loaders and the
 * shelf's identity survive leaving and returning to the screen. The root calls
 * this from the shell it owns; the destination below only renders.
 */
@Suppress("LongParameterList") // The session's own inputs, each one the shelf names.
@Composable
internal fun rememberLibrarySession(
    controller: LibraryController,
    state: LibraryUiState,
    mastery: MasteryController?,
    library: BookLibrary,
    pickFile: (suspend () -> PickedFile?)?,
    scope: CoroutineScope,
): LibrarySession {
    val covers = remember(library) { LibraryBookCovers(library) }
    val snippets = remember(library) { LibraryBookSnippets(library) }
    return remember(controller, state, mastery, scope, pickFile, covers, snippets) {
        LibrarySession(
            state = state,
            controller = controller,
            mastery = mastery,
            scope = scope,
            pickFile = pickFile,
            covers = covers,
            snippets = snippets,
        )
    }
}

/**
 * The Library destination: the shelf over the session the root built, with the
 * one move it raises — opening a book, or the **Sample book**, in the reader
 * (issue #278: the reader's screen is pushed at once and loads the text itself,
 * so the shelf answers the tap without waiting for the vault and the parser).
 */
@Composable
internal fun LibraryDestination(session: LibrarySession, navigation: LibraryNavigation) {
    LibraryScreen(
        state = session.state,
        actions = libraryActions(session, navigation),
        covers = session.covers,
        snippets = session.snippets,
        levelLine = levelLine(session.state, session.mastery),
        modifier = Modifier.fillMaxSize(),
    )
}

/** Where the library's taps lead: the one move the screen raises. */
internal class LibraryNavigation(val onOpen: (Book) -> Unit)

/**
 * The library's actions: import through the platform picker, open a book or the
 * **Sample book**, dismiss a failure, remove the sample. Opening asks the sample
 * first (issue #278): its identity is not a vault record, so the vault library
 * cannot answer for it, and everything else is the vault's as before.
 */
private fun libraryActions(session: LibrarySession, navigation: LibraryNavigation): LibraryActions = LibraryActions(
    onImport = {
        session.pickFile?.let { pick ->
            session.scope.launch {
                val file = pick() ?: return@launch
                session.controller.import(file.name, file.bytes)
            }
        }
    },
    onOpen = navigation.onOpen,
    onDelete = { book -> session.controller.delete(book.id) },
    onDismissSample = session.controller::dismissSample,
    onDismissError = session.controller::dismissError,
    onSearch = session.controller::search,
    onClearSearch = session.controller::clearSearch,
    onToggleState = session.controller::toggleState,
    onShowAllBooks = session.controller::showAllBooks,
)

/**
 * The shelf's "level not set" reminder (issue #277): after the guide, the sample
 * stays on the shelf with no **Reader level**, so the shelf says where the level
 * is set and the line goes when it exists. A shelf with no sample has no line:
 * there is no language whose level it could name.
 */
internal fun levelLine(state: LibraryUiState, mastery: MasteryController?): AppMessage? {
    val language = state.sample?.book?.language ?: return null
    return if (mastery?.levelFor(language) == null) AppMessage.of(TextKey.GUIDE_LEVEL_NOT_SET) else null
}

package app.lekto.library

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.lekto.core.book.Book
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
 * platform picker its **Import** calls, and the **SampleWriter** the guide and
 * the shelf's removal share (issue #408).
 */
@Suppress("LongParameterList") // The shelf's controller, its state and the platform picker.
internal class LibrarySession(
    val state: LibraryUiState,
    val controller: LibraryController,
    val mastery: MasteryController?,
    val scope: CoroutineScope,
    val pickFile: (suspend () -> PickedFile?)?,
    val sampleWriter: SampleWriter,
)

/**
 * Builds the Library's session once, above the router, so the shelf's identity
 * survives leaving and returning to the screen. The root calls this from the
 * shell it owns; the destination below only renders.
 */
@Suppress("LongParameterList") // The session's own inputs, each one the shelf names.
@Composable
internal fun rememberLibrarySession(
    controller: LibraryController,
    state: LibraryUiState,
    mastery: MasteryController?,
    pickFile: (suspend () -> PickedFile?)?,
    scope: CoroutineScope,
    sampleWriter: SampleWriter,
): LibrarySession = remember(controller, state, mastery, scope, pickFile, sampleWriter) {
    LibrarySession(
        state = state,
        controller = controller,
        mastery = mastery,
        scope = scope,
        pickFile = pickFile,
        sampleWriter = sampleWriter,
    )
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
        levelLine = levelLine(session.state, session.mastery),
        sampleFailure = session.sampleWriter.failure,
        modifier = Modifier.fillMaxSize(),
    )
}

/** Where the library's taps lead: the one move the screen raises. */
internal class LibraryNavigation(val onOpen: (Book) -> Unit)

/**
 * The library's actions: import through the platform picker, open a book or the
 * **Sample book**, dismiss a failure, remove the sample through its one writer
 * (issue #408).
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
    onDismissSample = {
        session.state.sample?.let { row -> session.sampleWriter.dismiss(row.book.id) }
    },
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

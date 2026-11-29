package app.lekto.navigation

import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.ReadingSession
import app.lekto.core.text.BlockKind
import app.lekto.core.text.StructuredText
import app.lekto.core.text.TextBlock
import app.lekto.core.text.TextRun
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The back stack's own behaviour (issue #185; docs/design.md §6). It is a value
 * with pure moves, so the whole history question is settled here, without a
 * composition: what the bar pushes, what it unwinds, what Back walks, and where
 * Back stops being the app's and becomes the platform's.
 */
@Suppress("TooManyFunctions") // One test per move; the moves are the stack's whole surface.
class BackStackTest {

    @Test
    fun opensOnTheLibraryWithNothingBehindIt() {
        assertEquals(Destination.Library, BackStack.Root.current)
        assertFalse(BackStack.Root.canGoBack, "the Library is the root: Back there belongs to the platform")
    }

    @Test
    fun backAtTheRootChangesNothing() {
        assertEquals(BackStack.Root, BackStack.Root.back())
    }

    @Test
    fun theBarOpensEachSection() {
        ShellSection.entries.forEach { section ->
            val opened = BackStack.Root.select(section)

            assertEquals(section, opened.current.section, "$section is what its bar item opens")
        }
        assertTrue(BackStack.Root.select(ShellSection.SETTINGS).canGoBack)
    }

    @Test
    fun backFromSettingsReturnsToWhereItCameFrom() {
        val settings = BackStack.Root.select(ShellSection.VOCABULARY).select(ShellSection.SETTINGS)

        assertEquals(Destination.Settings, settings.current)
        assertEquals(Destination.Vocabulary(), settings.back().current)
        assertEquals(Destination.Library, settings.back().back().current)
        assertFalse(settings.back().back().canGoBack, "back from the Library exits")
    }

    @Test
    fun tappingTheCurrentSectionAgainChangesNothing() {
        val vocabulary = BackStack.Root.select(ShellSection.VOCABULARY)

        assertEquals(vocabulary, vocabulary.select(ShellSection.VOCABULARY))
    }

    @Test
    fun tappingTheCurrentSectionClosesTheScreenOpenOverIt() {
        // The item that reads as "here" is the section, so a second tap returns to
        // the section's first screen rather than doing nothing — the way a tab bar
        // pops what is open inside the tab.
        val languages = BackStack.Root.select(ShellSection.SETTINGS).push(Destination.Languages)

        val settings = languages.select(ShellSection.SETTINGS)

        assertEquals(Destination.Settings, settings.current)
        assertEquals(Destination.Library, settings.back().current)
    }

    @Test
    fun aSectionAlreadyBehindUnwindsToItRatherThanStackingASecondCopy() {
        val stack = BackStack.Root.select(ShellSection.VOCABULARY).select(ShellSection.SETTINGS)

        val unwound = stack.select(ShellSection.VOCABULARY)

        assertEquals(Destination.Vocabulary(), unwound.current)
        assertEquals(Destination.Library, unwound.back().current)
        assertFalse(unwound.back().canGoBack, "the bar cannot build a loop")
    }

    @Test
    fun theReaderCoversTheShellAndBackReturnsToTheShelf() {
        val reading = BackStack.Root.push(Destination.Reading(session))

        assertNull(reading.current.section, "the reader has no section: it is full-screen over the shell")
        assertEquals(Destination.Library, reading.back().current)
        assertFalse(reading.back().canGoBack, "the shelf it was opened from still exits")
    }

    @Test
    fun aSubScreenWalksBackThroughTheSectionThatOfferedIt() {
        val stack = BackStack.Root
            .select(ShellSection.SETTINGS)
            .push(Destination.Languages)
            .push(Destination.Attribution)

        assertEquals(ShellSection.SETTINGS, stack.current.section, "a Settings entry keeps Settings current")
        assertEquals(Destination.Languages, stack.back().current)
        assertEquals(Destination.Settings, stack.back().back().current)
        assertEquals(Destination.Library, stack.back().back().back().current)
    }

    @Test
    fun theTwoExtractedSettingsFormsWalkBackToSettings() {
        // The provider and vault forms are screens of their own now (issue #213), and
        // Back returns to the Settings index that opened them.
        listOf(Destination.ProviderSettings, Destination.VaultSettings).forEach { screen ->
            val stack = BackStack.Root.select(ShellSection.SETTINGS).push(screen)

            assertEquals(ShellSection.SETTINGS, stack.current.section)
            assertEquals(Destination.Settings, stack.back().current)
            assertEquals(Destination.Library, stack.back().back().current)
        }
    }

    @Test
    fun pushingThePlaceAlreadyShownIsANoOp() {
        val stack = BackStack.Root.select(ShellSection.SETTINGS)

        assertSame(stack, stack.push(Destination.Settings))
    }

    @Test
    fun theSettingsLinkInTheReaderLeavesTheBookBehindIt() {
        // The phrase panel's settings link takes the reader out of the book, so the
        // book is not left on the stack: back would otherwise reopen a session
        // captured before the reader had turned a page.
        val reading = BackStack.Root.push(Destination.Reading(session))

        val settings = reading.replace(Destination.Settings)

        assertEquals(Destination.Settings, settings.current)
        assertEquals(Destination.Library, settings.back().current)
        assertFalse(settings.back().canGoBack, "the book is not behind the link")
    }

    @Test
    fun replacingAtTheRootStillLeavesTheLibraryBehindTheNewPlace() {
        val settings = BackStack.Root.replace(Destination.Settings)

        assertEquals(Destination.Settings, settings.current)
        assertEquals(Destination.Library, settings.back().current, "the root is never lost")
    }

    @Test
    fun theRootIsTheFirstPlaceAndEachScreenAddsOne() {
        val stack = BackStack.Root
            .select(ShellSection.SETTINGS)
            .push(Destination.Languages)

        assertEquals(0, BackStack.Root.depth)
        assertEquals(1, BackStack.Root.select(ShellSection.SETTINGS).depth)
        assertEquals(2, stack.depth)
    }

    @Test
    fun theFirstCompositionHasNoMovement() {
        assertEquals(ScreenMove.Root, BackStack.Root.movementFrom(null))
    }

    @Test
    fun aMoveThatChangesNothingHasNoMovement() {
        val stack = BackStack.Root.select(ShellSection.SETTINGS)

        assertEquals(ScreenMove.Root, stack.movementFrom(stack))
        assertEquals(ScreenMove.Root, stack.movementFrom(stack.push(Destination.Settings)))
    }

    @Test
    fun openingAScreenOnTheSameSectionIsAPush() {
        val settings = BackStack.Root.select(ShellSection.SETTINGS)

        val languages = settings.push(Destination.Languages)

        assertEquals(ScreenMove.Push, languages.movementFrom(settings))
    }

    @Test
    fun theReaderIsPushedOverTheShell() {
        val reading = BackStack.Root.push(Destination.Reading(session))

        assertEquals(ScreenMove.Push, reading.movementFrom(BackStack.Root))
    }

    @Test
    fun walkingBackIsAPop() {
        val reading = BackStack.Root.push(Destination.Reading(session))

        // The reader has no section of its own, so closing it is a pop even
        // though the shelf behind it belongs to a section (docs/design.md §8).
        assertEquals(ScreenMove.Pop, reading.back().movementFrom(reading))
    }

    @Test
    fun walkingBackThroughPushedScreensIsAPop() {
        val languages = BackStack.Root
            .select(ShellSection.SETTINGS)
            .push(Destination.Languages)

        assertEquals(ScreenMove.Pop, languages.back().movementFrom(languages))
    }

    @Test
    fun aBarTapThatUnwindsWithinASectionIsAPop() {
        val languages = BackStack.Root
            .select(ShellSection.SETTINGS)
            .push(Destination.Languages)

        // Tapping the section the reader is already in closes the screen over it.
        val settings = languages.select(ShellSection.SETTINGS)

        assertEquals(ScreenMove.Pop, settings.movementFrom(languages))
    }

    @Test
    fun aBarTapThatOpensAnotherSectionIsASelect() {
        val library = BackStack.Root

        val vocabulary = library.select(ShellSection.VOCABULARY)

        assertEquals(ScreenMove.Select, vocabulary.movementFrom(library))
    }

    @Test
    fun aBarTapThatUnwindsAcrossSectionsIsASelect() {
        // Vocabulary is behind the Settings screen, so the bar unwinds rather than
        // stacking a second copy — but the reader is changing section, and a
        // section switch crosses over in both directions (docs/design.md §8).
        val settings = BackStack.Root.select(ShellSection.VOCABULARY).select(ShellSection.SETTINGS)

        val unwound = settings.select(ShellSection.VOCABULARY)

        assertEquals(ScreenMove.Select, unwound.movementFrom(settings))
    }

    @Test
    fun aBarTapBackToTheLibraryFromSettingsIsASelect() {
        // The reported case: the bar's Library item unwinds to the shelf that is
        // already behind Settings, and that is a switch rather than a pop.
        val settings = BackStack.Root.select(ShellSection.SETTINGS)

        val library = settings.select(ShellSection.LIBRARY)

        assertEquals(ScreenMove.Select, library.movementFrom(settings))
    }

    @Test
    fun replacingTheReaderCrossesOver() {
        val reading = BackStack.Root.push(Destination.Reading(session))

        val settings = reading.replace(Destination.Settings)

        assertEquals(ScreenMove.Replace, settings.movementFrom(reading))
    }

    @Test
    fun theShellKeepsTheSectionTheReaderLeft() {
        val reading = BackStack.Root.push(Destination.Reading(session))

        assertEquals(BackStack.Root, reading.shell)
        assertEquals(Destination.Reading(session), reading.current)
    }

    @Test
    fun replacingTheReaderWithAScreenLeavesThatScreenInTheShell() {
        val reading = BackStack.Root.push(Destination.Reading(session))

        val settings = reading.replace(Destination.Settings)

        assertEquals(settings, settings.shell)
        assertEquals(ShellSection.SETTINGS, settings.shell.current.section)
    }

    private val session = ReadingSession(
        book = Book(
            id = "b1",
            title = "The Lantern Keeper",
            language = "en",
            format = BookFormat.EPUB,
            fileName = "lantern.epub",
        ),
        text = StructuredText(
            title = "The Lantern Keeper",
            language = "en",
            blocks = listOf(TextBlock(BlockKind.PARAGRAPH, listOf(TextRun("On the shelf.")))),
        ),
    )
}

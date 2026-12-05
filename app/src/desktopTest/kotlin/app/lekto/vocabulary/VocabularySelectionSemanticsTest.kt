package app.lekto.vocabulary

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.core.MasteryLevel
import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.testkit.testVocabularyEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** How long a test holds a row before the release: past the 420 ms the screen waits. */
private const val LONG_PRESS_HOLD_MILLIS = 500L

/**
 * The Vocabulary list's bulk selection (issue #344; ticket #351; plates C3 and the
 * phone selection flow): a 420 ms long press is the only way into the mode, a tap
 * toggles while it is on and opens the word at rest, `Select all` takes exactly
 * the filtered list, and **Send (0)** is disabled rather than gone.
 *
 * The list is hosted by a tiny reducer that does what the composition root does,
 * so a gesture's effect is read from the next frame instead of from a mock: the
 * screen is the surface under test, not the host.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions") // One behaviour per test; splitting hides the mode's surface.
class VocabularySelectionSemanticsTest {

    private val lantern = testVocabularyEntry()
    private val harbour = testVocabularyEntry(surface = "harbour", key = "harbour", mastery = MasteryLevel.RECOGNIZED)
    private val fromBook = testVocabularyEntry(surface = "caprice", key = "caprice", bookIds = listOf(BOOK.id))

    @Test
    fun aLongPressEntersSelectionAndSelectsTheRow() = runComposeUiTest {
        setContent { Selection(listOf(lantern, harbour)) }

        onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()

        onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertIsDisplayed()
        onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("1 selected")
        onNodeWithTag(vocabularyRowTag(lantern.key)).assertIsOn()
        onNodeWithTag(vocabularyRowTag(harbour.key)).assertIsOff()
    }

    @Test
    fun theSelectionBarCountsEveryPickedWord() = runComposeUiTest {
        setContent { Selection(listOf(lantern, harbour)) }

        onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        onNodeWithTag(vocabularyRowTag(harbour.key)).performClick()

        onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("2 selected")
        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).assertIsEnabled()
    }

    @Test
    fun tappingASelectedRowTogglesItOff() = runComposeUiTest {
        setContent { Selection(listOf(lantern, harbour)) }

        onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        onNodeWithTag(vocabularyRowTag(lantern.key)).performClick()

        onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("0 selected")
        onNodeWithTag(vocabularyRowTag(lantern.key)).assertIsOff()
    }

    @Test
    fun atRestARowTapOpensTheWordInsteadOfSelecting() = runComposeUiTest {
        var opened: VocabularyEntry? = null
        setContent { Selection(listOf(lantern), onOpen = { opened = it }) }

        onNodeWithTag(vocabularyRowTag(lantern.key)).performClick()

        assertEquals(lantern, opened)
        onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
    }

    @Test
    fun aSelectingRowIsACheckboxWithAnActionThatNamesItself() = runComposeUiTest {
        // A selection row says whether it is picked and what the tap will do:
        // `Select` until it is on, `Deselect` once it is (docs/design.md §9).
        setContent { Selection(listOf(lantern, harbour)) }

        onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        val picked = onNodeWithTag(vocabularyRowTag(lantern.key)).fetchSemanticsNode()
        assertEquals(Role.Checkbox, picked.config[SemanticsProperties.Role])
        assertEquals("Deselect", picked.config[SemanticsActions.OnClick].label)

        val unpicked = onNodeWithTag(vocabularyRowTag(harbour.key)).fetchSemanticsNode()
        assertEquals("Select", unpicked.config[SemanticsActions.OnClick].label)
        assertTrue(
            unpicked.config.getOrElse(SemanticsActions.CustomActions) { emptyList() }.isEmpty(),
            "the mode has one job: no row menu and no delete action while selecting",
        )
    }

    @Test
    fun aSelectingRowOffersNoDeleteGesture() = runComposeUiTest {
        // The swipe and the hover trash are the resting row's delete; while
        // selecting they would fight the finger that picks, so they are gone —
        // the row is a checkbox and nothing else (ticket #351).
        setContent { Selection(listOf(lantern)) }

        onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        onNodeWithTag(vocabularyRowTag(lantern.key)).performMouseInput { moveTo(center) }

        onNodeWithTag(vocabularyDeleteTag(lantern.key)).assertDoesNotExist()
        onNodeWithText("Delete « lantern »?").assertDoesNotExist()
    }

    @Test
    fun aRestingRowOffersTheLongPressToAScreenReader() = runComposeUiTest {
        // A screen reader cannot hold a finger still, so the gesture is also an
        // action with a name: the row says what a long press will do (ticket #351).
        setContent { Selection(listOf(lantern)) }

        val row = onNodeWithTag(vocabularyRowTag(lantern.key)).fetchSemanticsNode()

        assertEquals("Select", row.config[SemanticsActions.OnLongClick].label)
    }

    @Test
    fun sendIsDisabledAtZeroAndEnabledWithASelection() = runComposeUiTest {
        // The place does not move: `Send (0)` greys, it does not disappear.
        setContent { Selection(listOf(lantern), selecting = true) }

        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).assertIsDisplayed().assertIsNotEnabled()
        onNodeWithText("Send (0)").assertIsDisplayed()
    }

    @Test
    fun sendingRaisesThePickedWordsOnce() = runComposeUiTest {
        var sends = 0
        setContent { Selection(listOf(lantern, harbour), onSend = { sends++ }) }

        onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        assertEquals(1, sends)
    }

    @Test
    fun selectAllTakesTheSearchAndTheLevelTogether() = runComposeUiTest {
        // The filtered list, never the whole Vault: a word the search hides is not
        // picked by `Select all` (issue #344).
        val hidden = testVocabularyEntry(surface = "bottle", key = "bottle")
        setContent { Selection(listOf(lantern, harbour, hidden), query = "harb", mastery = MasteryLevel.RECOGNIZED) }

        onNodeWithTag(vocabularyRowTag(lantern.key)).assertDoesNotExist()
        onNodeWithTag(vocabularyRowTag(harbour.key)).longPress()
        onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).assertHasClickAction().performClick()

        onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("1 selected")
        onNodeWithTag(vocabularyRowTag(harbour.key)).assertIsOn()
        onNodeWithTag(VOCABULARY_FILTERED_COUNT_TAG).assertTextEquals("1 filtered word")
    }

    @Test
    fun selectAllTakesOnlyTheBooksWords() = runComposeUiTest {
        // A list reached from a book is narrowed to that book's history, so its
        // `Select all` cannot reach a word saved from another book.
        val elsewhere = testVocabularyEntry(surface = "harbour", key = "harbour", bookIds = listOf("other"))
        setContent { Selection(listOf(fromBook, elsewhere), book = BOOK) }

        onNodeWithTag(vocabularyRowTag(fromBook.key)).longPress()
        onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()

        onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("1 selected")
        onNodeWithTag(vocabularyRowTag(fromBook.key)).assertIsOn()
    }

    @Test
    fun theHintIsDrawnOnlyWhenTheBridgeIsAvailable() = runComposeUiTest {
        setContent { Selection(listOf(lantern), canSelect = true) }

        onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertIsDisplayed()
        onNodeWithText("Long-press a word to select it.").assertIsDisplayed()
    }

    @Test
    fun aListWithoutABridgeShowsNoHintAndNoSelectionGesture() = runComposeUiTest {
        // No AnkiDroid, no affordance: no hint, and a long press leaves the list
        // exactly where it was (docs/design.md §8; ticket #351).
        setContent { Selection(listOf(lantern), canSelect = false) }

        onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertDoesNotExist()
        onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
    }

    @Test
    fun theListOffersNoSelectButtonAndNoRowMenu() = runComposeUiTest {
        // The long press is the only entry: a visible `Select` control would be a
        // second way in, and a row menu a third (issue #351).
        setContent { Selection(listOf(lantern), canSelect = true) }

        onNodeWithText("Select").assertDoesNotExist()
        val actions = onNodeWithTag(vocabularyRowTag(lantern.key)).fetchSemanticsNode()
            .config.getOrElse(SemanticsActions.CustomActions) { emptyList() }
        assertTrue(
            actions.all { action ->
                action.label == "Delete"
            },
            "the row carries its delete and no menu: $actions",
        )
    }

    @Test
    fun leavingSelectionRestoresTheRowTapAndTheLongPress() = runComposeUiTest {
        var opened: VocabularyEntry? = null
        setContent { Selection(listOf(lantern), onOpen = { opened = it }) }

        onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        onNodeWithTag(VOCABULARY_SELECTION_CLOSE_TAG).performClick()
        onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
        onNodeWithTag(vocabularyRowTag(lantern.key)).performClick()

        assertEquals(lantern, opened, "the row is a word again, not a checkbox")
        onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertIsDisplayed()
    }

    @Test
    fun `the selected count speaks the singular at one`() = runComposeUiTest {
        setContent { Selection(listOf(lantern, harbour)) }

        onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()

        onNodeWithText("1 selected").assertIsDisplayed()
        onNodeWithTag(vocabularyRowTag(harbour.key)).performClick()
        onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("2 selected")
    }

    /** Holds [this] row past the long-press timeout, then lets the finger go. */
    private fun SemanticsNodeInteraction.longPress() {
        performTouchInput {
            down(center)
            advanceEventTime(LONG_PRESS_HOLD_MILLIS)
            up()
        }
    }

    /**
     * The list with a host that does what the composition root does: a long press
     * enters and picks, a tap toggles, `Select all` takes the filtered rows, and
     * the close leaves. [query], [mastery] and [book] narrow the rows exactly as
     * the screen's own filters do.
     */
    @Suppress("LongParameterList") // The rows, the filters, the bridge and the two taps are independent.
    @Composable
    private fun Selection(
        entries: List<VocabularyEntry>,
        query: String = "",
        mastery: MasteryLevel? = null,
        book: VocabularyBook? = null,
        canSelect: Boolean = true,
        selecting: Boolean = false,
        onOpen: (VocabularyEntry) -> Unit = {},
        onSend: () -> Unit = {},
    ) {
        val shown = filterByMastery(filterByBook(searchVocabulary(entries, query), book?.id), mastery)
        var mode by remember { mutableStateOf(selecting) }
        var picked by remember { mutableStateOf<Set<WordKey>>(emptySet()) }
        MaterialTheme {
            VocabularyScreen(
                state = VocabularyUiState.Results(
                    entries = shown,
                    query = query,
                    masteryLevel = mastery,
                    total = entries.size,
                    book = book,
                    selection = VocabularySelectionView(
                        canSelect = canSelect,
                        selecting = mode,
                        selected = picked,
                    ),
                ),
                actions = VocabularyActions(
                    onOpen = { entry, _ -> onOpen(entry) },
                    onLongPress = { entry ->
                        if (canSelect) {
                            mode = true
                            picked = picked + entry.key
                        }
                    },
                    onToggleSelection = { entry ->
                        picked = if (entry.key in picked) picked - entry.key else picked + entry.key
                    },
                    onSelectAll = { picked = shown.mapTo(mutableSetOf()) { entry -> entry.key } },
                    onExitSelection = {
                        mode = false
                        picked = emptySet()
                    },
                    onSendSelected = onSend,
                ),
                modifier = Modifier.size(width = 360.dp, height = 640.dp),
            )
        }
    }
}

/** The book a `See the words` opening narrows the list to. */
private val BOOK = VocabularyBook(id = "b1", title = "The Lantern Keeper")

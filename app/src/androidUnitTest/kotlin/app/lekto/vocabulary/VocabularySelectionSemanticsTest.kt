package app.lekto.vocabulary

import androidx.activity.ComponentActivity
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
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import app.lekto.core.MasteryLevel
import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.testkit.testVocabularyEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** How long a test holds a row before the release: past the 420 ms the screen waits. */
private const val LONG_PRESS_HOLD_MILLIS = 500L

/**
 * The Vocabulary list's bulk selection on a **simulated Android runtime** (issue
 * #344; ticket #351): the same-named twin of `app/desktopTest`'s
 * `VocabularySelectionSemanticsTest`, so the parity rule (issue #73) sees both
 * lanes. It proves the 420 ms long press, the checkbox semantics, the filtered
 * `Select all`, the disabled `Send (0)` and the hint's one condition on the
 * touch runtime the phone ships.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // `android-compileSdk`; Robolectric 4.16 supports API 36.
@Suppress("TooManyFunctions") // One behaviour per test; splitting hides the mode's surface.
class VocabularySelectionSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val lantern = testVocabularyEntry()
    private val harbour = testVocabularyEntry(surface = "harbour", key = "harbour", mastery = MasteryLevel.RECOGNIZED)
    private val fromBook = testVocabularyEntry(surface = "caprice", key = "caprice", bookIds = listOf(BOOK.id))

    @Test
    fun aLongPressEntersSelectionAndSelectsTheRow() {
        compose.setContent { Selection(listOf(lantern, harbour)) }

        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()

        compose.onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertIsDisplayed()
        compose.onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("1 selected")
        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).assertIsOn()
        compose.onNodeWithTag(vocabularyRowTag(harbour.key)).assertIsOff()
    }

    @Test
    fun theSelectionBarCountsEveryPickedWord() {
        compose.setContent { Selection(listOf(lantern, harbour)) }

        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        compose.onNodeWithTag(vocabularyRowTag(harbour.key)).performClick()

        compose.onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("2 selected")
        compose.onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).assertIsEnabled()
    }

    @Test
    fun tappingASelectedRowTogglesItOff() {
        compose.setContent { Selection(listOf(lantern, harbour)) }

        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).performClick()

        compose.onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("0 selected")
        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).assertIsOff()
    }

    @Test
    fun atRestARowTapOpensTheWordInsteadOfSelecting() {
        var opened: VocabularyEntry? = null
        compose.setContent { Selection(listOf(lantern), onOpen = { opened = it }) }

        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).performClick()

        assertEquals(lantern, opened)
        compose.onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
    }

    @Test
    fun aSelectingRowIsACheckboxWithAnActionThatNamesItself() {
        compose.setContent { Selection(listOf(lantern, harbour)) }

        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        val picked = compose.onNodeWithTag(vocabularyRowTag(lantern.key)).fetchSemanticsNode()
        assertEquals(Role.Checkbox, picked.config[SemanticsProperties.Role])
        assertEquals("Deselect", picked.config[SemanticsActions.OnClick].label)

        val unpicked = compose.onNodeWithTag(vocabularyRowTag(harbour.key)).fetchSemanticsNode()
        assertEquals("Select", unpicked.config[SemanticsActions.OnClick].label)
        assertTrue(
            "the mode has one job: no row menu and no delete action while selecting",
            unpicked.config.getOrElse(SemanticsActions.CustomActions) { emptyList() }.isEmpty(),
        )
    }

    @Test
    fun aSelectingRowOffersNoDeleteGesture() {
        compose.setContent { Selection(listOf(lantern)) }

        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).performTouchInput { swipeLeft() }

        compose.onNodeWithTag(vocabularyDeleteTag(lantern.key)).assertDoesNotExist()
        compose.onNodeWithText("Delete « lantern »?").assertDoesNotExist()
    }

    @Test
    fun aRestingRowOffersTheLongPressToAScreenReader() {
        compose.setContent { Selection(listOf(lantern)) }

        val row = compose.onNodeWithTag(vocabularyRowTag(lantern.key)).fetchSemanticsNode()

        assertEquals("Select", row.config[SemanticsActions.OnLongClick].label)
    }

    @Test
    fun sendIsDisabledAtZeroAndEnabledWithASelection() {
        compose.setContent { Selection(listOf(lantern), selecting = true) }

        compose.onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("Send (0)").assertIsDisplayed()
    }

    @Test
    fun sendingRaisesThePickedWordsOnce() {
        var sends = 0
        compose.setContent { Selection(listOf(lantern, harbour), onSend = { sends++ }) }

        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        compose.onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        assertEquals(1, sends)
    }

    @Test
    fun selectAllTakesTheSearchAndTheLevelTogether() {
        val hidden = testVocabularyEntry(surface = "bottle", key = "bottle")
        compose.setContent {
            Selection(listOf(lantern, harbour, hidden), query = "harb", mastery = MasteryLevel.RECOGNIZED)
        }

        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).assertDoesNotExist()
        compose.onNodeWithTag(vocabularyRowTag(harbour.key)).longPress()
        compose.onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).assertHasClickAction().performClick()

        compose.onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("1 selected")
        compose.onNodeWithTag(vocabularyRowTag(harbour.key)).assertIsOn()
        compose.onNodeWithTag(VOCABULARY_FILTERED_COUNT_TAG).assertTextEquals("1 filtered word")
    }

    @Test
    fun selectAllTakesOnlyTheBooksWords() {
        val elsewhere = testVocabularyEntry(surface = "harbour", key = "harbour", bookIds = listOf("other"))
        compose.setContent { Selection(listOf(fromBook, elsewhere), book = BOOK) }

        compose.onNodeWithTag(vocabularyRowTag(fromBook.key)).longPress()
        compose.onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()

        compose.onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("1 selected")
        compose.onNodeWithTag(vocabularyRowTag(fromBook.key)).assertIsOn()
    }

    @Test
    fun theHintIsDrawnOnlyWhenTheBridgeIsAvailable() {
        compose.setContent { Selection(listOf(lantern), canSelect = true) }

        compose.onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertIsDisplayed()
        compose.onNodeWithText("Long-press a word to select it.").assertIsDisplayed()
    }

    @Test
    fun aListWithoutABridgeShowsNoHintAndNoSelectionGesture() {
        compose.setContent { Selection(listOf(lantern), canSelect = false) }

        compose.onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertDoesNotExist()
        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        compose.onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
    }

    @Test
    fun theListOffersNoSelectButtonAndNoRowMenu() {
        compose.setContent { Selection(listOf(lantern), canSelect = true) }

        compose.onNodeWithText("Select").assertDoesNotExist()
        val actions = compose.onNodeWithTag(vocabularyRowTag(lantern.key)).fetchSemanticsNode()
            .config.getOrElse(SemanticsActions.CustomActions) { emptyList() }
        assertTrue(
            "the row carries its delete and no menu: $actions",
            actions.all { action ->
                action.label == "Delete"
            },
        )
    }

    @Test
    fun leavingSelectionRestoresTheRowTapAndTheLongPress() {
        var opened: VocabularyEntry? = null
        compose.setContent { Selection(listOf(lantern), onOpen = { opened = it }) }

        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        compose.onNodeWithTag(VOCABULARY_SELECTION_CLOSE_TAG).performClick()
        compose.onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).performClick()

        assertEquals(lantern, opened)
        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()
        compose.onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertIsDisplayed()
    }

    @Test
    fun theSelectedCountSpeaksTheSingularAtOne() {
        compose.setContent { Selection(listOf(lantern, harbour)) }

        compose.onNodeWithTag(vocabularyRowTag(lantern.key)).longPress()

        compose.onNodeWithText("1 selected").assertIsDisplayed()
        compose.onNodeWithTag(vocabularyRowTag(harbour.key)).performClick()
        compose.onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("2 selected")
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
     * the close leaves.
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

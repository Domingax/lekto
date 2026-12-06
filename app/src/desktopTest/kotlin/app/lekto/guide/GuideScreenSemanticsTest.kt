package app.lekto.guide

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import app.lekto.core.CefrLevel
import app.lekto.core.MasteryLevel
import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.BookOwner
import app.lekto.core.book.BookProgress
import app.lekto.core.book.LibraryListing
import app.lekto.core.book.LibraryRow
import app.lekto.core.book.ReadingState
import app.lekto.core.language.SampleRoster
import app.lekto.core.language.sampleRosterLanguages
import app.lekto.core.sample.Sample
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.dictionary.LOOKUP_CLOSE_TAG
import app.lekto.dictionary.LOOKUP_INSTALL_TAG
import app.lekto.dictionary.LOOKUP_PANEL_TAG
import app.lekto.dictionary.masteryTag
import app.lekto.library.LibraryScreen
import app.lekto.library.LibraryUiState
import app.lekto.testkit.WhitespaceTextSegmenter
import app.lekto.testkit.guideSample
import app.lekto.testkit.testOfferedArtifact
import app.lekto.testkit.testVocabularyEntry
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.text.appTextsFor
import app.lekto.theme.LektoTheme
import app.lekto.theme.LocalReduceMotion
import app.lekto.ui.Announcer
import app.lekto.ui.LocalAnnouncer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The two titles the step tests follow across a move. */
private const val LANGUAGE_TITLE = "Which language would you like to read first?"
private const val PAGE_TITLE = "Lekto rethinks the way you discover a new language"

/** When a move is sampled, well inside its 300 ms interval. */
private const val STEP_SAMPLE_MILLIS: Long = 150L

/** Long enough that any move has settled. */
private const val STEP_SETTLE_MILLIS: Long = 1_000L

/** The travel the arriving step must have crossed at the sample. */
private val STEP_TRAVEL_FLOOR = 40.dp

/**
 * The first-launch guide's five screens through semantics (issue #277): the
 * language question with no preselection and its eight-row scroll, the page's
 * two beats and their four notes, the real sheet's word and meaning, the level
 * that saves and states `Saved · <level>`, the six bands, `Skip` on every screen,
 * and the arrival's sample row and download line. The copy is the contract here;
 * the goldens carry the layout.
 */
// One behaviour per screen; the render inputs are independent.
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions", "LongParameterList", "LargeClass")
class GuideScreenSemanticsTest {

    private val segmenter = WhitespaceTextSegmenter()
    private val sample = guideSample()
    private val texts = appTextsFor("en")

    @Test
    fun theQuestionListsEveryRosterLanguageWithNoPreselection() = runComposeUiTest {
        render(GuideUiState(stage = GuideStage.LANGUAGE), sample = null)

        onNodeWithTag(GUIDE_LANGUAGE_LIST_TAG).assertIsDisplayed()
        onNodeWithText("Which language would you like to read first?").assertIsDisplayed()
        SampleRoster.LANGUAGES.forEach { language ->
            onNodeWithTag(guideLanguageRowTag(language)).performScrollTo().assertIsDisplayed()
        }
        // No row carries a selection, so the way forward is shown but cannot be taken yet.
        SampleRoster.LANGUAGES.forEach { language ->
            onNodeWithTag(guideLanguageRowTag(language)).performScrollTo().assertIsNotSelected()
        }
        onNodeWithTag(GUIDE_CONTINUE_TAG).assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    fun theContinueButtonIsDisabledUntilALanguageIsChosen() = runComposeUiTest {
        var continued = 0
        render(
            GuideUiState(stage = GuideStage.LANGUAGE),
            sample = null,
            actions = GuideActions(onContinue = { continued++ }),
        )

        // A disabled button is announced as such and does nothing, rather than
        // vanishing: the screen always shows its one way forward.
        onNodeWithTag(GUIDE_CONTINUE_TAG).assertIsDisplayed().assertIsNotEnabled()
        onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()

        assertEquals(0, continued)
    }

    @Test
    fun selectingALanguageRaisesIt() = runComposeUiTest {
        var chosen: String? = null
        render(
            GuideUiState(stage = GuideStage.LANGUAGE),
            sample = null,
            actions = GuideActions(onSelectLanguage = { language -> chosen = language }),
        )

        onNodeWithTag(guideLanguageRowTag("fr")).performClick()

        assertEquals("fr", chosen)
    }

    @Test
    fun theSelectedLanguageCarriesTheSelectedTreatmentAndRevealsContinue() = runComposeUiTest {
        var continued = 0
        render(
            GuideUiState(stage = GuideStage.LANGUAGE, selectedLanguage = "fr"),
            sample = null,
            actions = GuideActions(onContinue = { continued++ }),
        )

        onNodeWithTag(guideLanguageRowTag("fr")).assertIsSelected()
        SampleRoster.LANGUAGES.filter { language -> language != "fr" }.forEach { language ->
            onNodeWithTag(guideLanguageRowTag(language)).performScrollTo().assertIsNotSelected()
        }

        onNodeWithTag(GUIDE_CONTINUE_TAG).assertIsEnabled().performClick()

        assertEquals(1, continued)
    }

    @Test
    fun thePageAndTapScreensAlwaysOfferAWayForward() = runComposeUiTest {
        var continued = 0
        render(
            GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = true),
            actions = GuideActions(onContinue = { continued++ }),
        )

        onNodeWithTag(GUIDE_CONTINUE_TAG).assertIsDisplayed().assertIsEnabled().performClick()

        assertEquals(1, continued)
    }

    @Test
    fun theLevelScreensStartReadingIsTheSameFilledAction() = runComposeUiTest {
        var finished = 0
        render(
            GuideUiState(stage = GuideStage.LEVEL, sample = sample, plain = false),
            actions = GuideActions(onFinish = { finished++ }),
        )

        onNodeWithTag(GUIDE_START_READING_TAG).assertIsDisplayed().assertIsEnabled().performClick()

        assertEquals(1, finished)
    }

    @Test
    fun aLeftwardSwipeOnALaterScreenDoesNothing() = runComposeUiTest {
        var backed = 0
        var continued = 0
        render(
            GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = false),
            actions = GuideActions(onBack = { backed++ }, onContinue = { continued++ }),
        )

        onRoot().performTouchInput { swipeLeft() }

        // The owner's fifth review: only a left-to-right swipe is the back gesture,
        // so the other direction is inert rather than a second way back.
        assertEquals(0, backed, "a leftward swipe is not the back gesture")
        assertEquals(0, continued, "a swipe never advances the guide")
    }

    @Test
    fun aRightwardSwipeOnALaterScreenAlsoGoesBack() = runComposeUiTest {
        var backed = 0
        render(
            GuideUiState(stage = GuideStage.TAP, sample = sample, plain = false),
            actions = GuideActions(onBack = { backed++ }),
        )

        onRoot().performTouchInput { swipeRight() }

        assertEquals(1, backed, "a rightward swipe is the chevron's gesture")
    }

    @Test
    fun aSwipeOnTheLanguageScreenChangesNothing() = runComposeUiTest {
        var backed = 0
        var continued = 0
        render(
            GuideUiState(stage = GuideStage.LANGUAGE),
            sample = null,
            actions = GuideActions(onBack = { backed++ }, onContinue = { continued++ }),
        )

        onRoot().performTouchInput { swipeLeft() }
        onRoot().performTouchInput { swipeRight() }

        assertEquals(0, backed, "there is no previous screen on the question, in either direction")
        assertEquals(0, continued, "a swipe never advances the guide")
        onNodeWithTag(GUIDE_CONTINUE_TAG).assertIsNotEnabled()
    }

    @Test
    fun everyScreenAfterTheFirstCarriesTheBackAffordance() = runComposeUiTest {
        var backed = 0
        val stages = listOf(
            GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = true),
            GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = false),
            GuideUiState(stage = GuideStage.TAP, sample = sample, plain = false),
            GuideUiState(stage = GuideStage.LEVEL, sample = sample, plain = false),
        )
        val current = mutableStateOf(stages.first())
        setContent {
            CompositionLocalProvider(LocalAppTexts provides texts) {
                LektoTheme { GuideUnderTest(current.value, GuideActions(onBack = { backed++ })) }
            }
        }

        stages.forEach { stage ->
            current.value = stage
            waitForIdle()
            onNodeWithTag(GUIDE_BACK_TAG).performClick()
        }

        assertEquals(stages.size, backed)
    }

    @Test
    fun theFirstScreenCarriesNoBackAffordance() = runComposeUiTest {
        render(GuideUiState(stage = GuideStage.LANGUAGE), sample = null)

        onNodeWithTag(GUIDE_BACK_TAG).assertDoesNotExist()
    }

    /**
     * The guide's screens move like every pushed screen (docs/design.md §8): the
     * step forward enters from the trailing edge while the step it leaves travels
     * the push's parallax behind it. Only the body moves — the bar and its five
     * marks keep their place, like the shell's bar while a screen moves.
     */
    @Test
    fun aStepForwardEntersFromTheTrailingEdge() = runComposeUiTest {
        val current = mutableStateOf(GuideUiState(stage = GuideStage.LANGUAGE))
        setContent { GuideUnderTest(current.value, GuideActions()) }
        waitForIdle()
        val languageAtRest = onNodeWithText(LANGUAGE_TITLE).getUnclippedBoundsInRoot()
        val barAtRest = onNodeWithTag(GUIDE_SKIP_TAG).getUnclippedBoundsInRoot()

        mainClock.autoAdvance = false
        current.value = GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = true)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(STEP_SAMPLE_MILLIS)

        val arriving = onNodeWithText(PAGE_TITLE).getUnclippedBoundsInRoot()

        assertTrue(
            arriving.left > languageAtRest.left + STEP_TRAVEL_FLOOR,
            "the page enters from the trailing edge: $arriving / $languageAtRest",
        )
        onNodeWithText(LANGUAGE_TITLE).assertDoesNotExist()
        assertEquals(barAtRest, onNodeWithTag(GUIDE_SKIP_TAG).getUnclippedBoundsInRoot(), "the bar stays put")
    }

    @Test
    fun aStepBackReversesTheMove() = runComposeUiTest {
        val current = mutableStateOf(GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = true))
        setContent { GuideUnderTest(current.value, GuideActions()) }
        waitForIdle()
        val pageAtRest = onNodeWithText(PAGE_TITLE).getUnclippedBoundsInRoot()

        mainClock.autoAdvance = false
        current.value = GuideUiState(stage = GuideStage.LANGUAGE)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(STEP_SAMPLE_MILLIS)

        val arriving = onNodeWithText(LANGUAGE_TITLE).getUnclippedBoundsInRoot()

        assertTrue(arriving.left < pageAtRest.left, "the question returns from the leading edge: $arriving")
        onNodeWithText(PAGE_TITLE).assertDoesNotExist()
    }

    @Test
    fun reducedMotionChangesTheStepWithoutTravel() = runComposeUiTest {
        val current = mutableStateOf(GuideUiState(stage = GuideStage.LANGUAGE))
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                GuideUnderTest(current.value, GuideActions())
            }
        }
        mainClock.advanceTimeByFrame()

        current.value = GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = true)
        // The change composes on one frame and resolves on the next; with no
        // transition spec neither layer is kept beyond it.
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()

        onNodeWithText(LANGUAGE_TITLE).assertDoesNotExist()
        val arriving = onNodeWithText(PAGE_TITLE).getUnclippedBoundsInRoot()
        mainClock.advanceTimeBy(STEP_SETTLE_MILLIS)

        assertEquals(
            arriving,
            onNodeWithText(PAGE_TITLE).getUnclippedBoundsInRoot(),
            "reduced motion drops the travel; the step is already where it will settle",
        )
    }

    @Test
    fun aStepChangeIsAnnouncedOnce() = runComposeUiTest {
        val announcer = Announcer()
        val current = mutableStateOf(GuideUiState(stage = GuideStage.LANGUAGE))
        setContent {
            CompositionLocalProvider(LocalAppTexts provides texts, LocalAnnouncer provides announcer) {
                LektoTheme { GuideUnderTest(current.value, GuideActions()) }
            }
        }
        waitForIdle()
        assertEquals(0, announcer.count, "the first composition is silent")

        current.value = GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = true)
        waitForIdle()

        assertEquals(PAGE_TITLE, announcer.message, "the arriving step speaks its title")
    }

    @Test
    fun theBackChevronHeadsTheBarAfterTheFirstScreen() = runComposeUiTest {
        render(GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = true))

        val back = onNodeWithTag(GUIDE_BACK_TAG).fetchSemanticsNode().boundsInRoot
        val steps = onNodeWithTag(GUIDE_STEPS_TAG).fetchSemanticsNode().boundsInRoot
        val skip = onNodeWithTag(GUIDE_SKIP_TAG).fetchSemanticsNode().boundsInRoot

        assertTrue(back.right <= steps.left, "the chevron heads the row: $back / $steps")
        assertTrue(skip.left >= steps.right, "Skip keeps the far right: $steps / $skip")
    }

    @Test
    fun theFirstBeatShowsTheParagraphWithNoColourAndNoNotes() = runComposeUiTest {
        render(GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = true))

        onNodeWithText("Lekto rethinks the way you discover a new language").assertIsDisplayed()
        onNodeWithText("Here is a page as you are used to reading it.").assertIsDisplayed()
        onNodeWithTag(GUIDE_NOTES_TAG).assertDoesNotExist()
        onNodeWithText("fisherman", substring = true).assertIsDisplayed()
    }

    @Test
    fun theQuestionCarriesTheOwnersIntroAndNoFootnote() = runComposeUiTest {
        render(GuideUiState(stage = GuideStage.LANGUAGE), sample = null)

        onNodeWithText("We prepare the app around your target language. You can add more later.")
            .assertIsDisplayed()
        // The owner's fifth review folded the footnote's promise into the intro line.
        onNodeWithText("You can add other languages later in Settings.").assertDoesNotExist()
    }

    @Test
    fun theSecondBeatNamesFourNotesWithTheirLevelAndMeaning() = runComposeUiTest {
        render(GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = false))

        onNodeWithText("The more you know, the less colour").assertIsDisplayed()
        onNodeWithTag(GUIDE_NOTES_TAG).assertIsDisplayed()
        listOf(
            MasteryLevel.UNKNOWN to "Unknown",
            MasteryLevel.RECOGNIZED to "Recognized",
            MasteryLevel.FAMILIAR to "Familiar",
            MasteryLevel.LEARNED to "Learned",
        ).forEach { (level, name) ->
            onNodeWithTag(guideNoteTag(level)).assertExists()
            onNodeWithText(name.uppercase()).assertExists()
        }
        onNodeWithText("fisherman").assertExists()
        onNodeWithText("pêcheur").assertExists()
        onNodeWithText("calme").assertExists()
    }

    @Test
    fun theColouredBeatAddsItsOneLineUnderTheHeading() = runComposeUiTest {
        render(GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = false))

        onNodeWithText("The more you know, the less colour").assertIsDisplayed()
        onNodeWithText("Lekto colours words according to how well you know your target language.")
            .assertIsDisplayed()
        onNodeWithText("Four words on this page, four levels.").assertDoesNotExist()
    }

    @Test
    fun theTapScreenAsksTheWordAndPromisesTheVocabulary() = runComposeUiTest {
        render(GuideUiState(stage = GuideStage.TAP, sample = sample, plain = false))

        onNodeWithText("Tap a word: discover its meaning").assertIsDisplayed()
        onNodeWithText("Learn and grow your vocabulary.").assertIsDisplayed()
        // The sheet's own receipt states the save, so the guide's explainer is gone.
        onNodeWithText("Choosing a level saves the word. Level 4 has no colour: it is the normal text.")
            .assertDoesNotExist()
    }

    @Test
    fun theTapScreenArrivesWithoutTheSheetOpen() = runComposeUiTest {
        render(GuideUiState(stage = GuideStage.TAP, sample = sample, plain = false))

        onNodeWithTag(LOOKUP_PANEL_TAG).assertDoesNotExist()
        onNodeWithTag(GUIDE_CONTINUE_TAG).assertIsDisplayed()
    }

    @Test
    fun theSheetHidesTheWayForwardAndClosingBringsItBack() = runComposeUiTest {
        val lookupOpen = mutableStateOf(true)
        setContent {
            CompositionLocalProvider(LocalAppTexts provides texts) {
                LektoTheme {
                    GuideScreen(
                        state = GuideUiState(
                            stage = GuideStage.TAP,
                            sample = sample,
                            plain = false,
                            lookupOpen = lookupOpen.value,
                            tapped = note("calm"),
                        ),
                        languages = sampleRosterLanguages(),
                        segmenter = segmenter,
                        translationLanguage = "fr",
                    )
                }
            }
        }

        // The sheet is the interaction: while it is open the guide offers nothing under it.
        onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        onNodeWithTag(GUIDE_CONTINUE_TAG).assertDoesNotExist()

        lookupOpen.value = false
        waitForIdle()

        onNodeWithTag(LOOKUP_PANEL_TAG).assertDoesNotExist()
        onNodeWithTag(GUIDE_CONTINUE_TAG).assertIsDisplayed()
    }

    @Test
    fun aTapOutsideTheSheetDismissesItAndSavesNothing() = runComposeUiTest {
        val lookupOpen = mutableStateOf(true)
        var saved: MasteryLevel? = null
        setContent {
            CompositionLocalProvider(LocalAppTexts provides texts) {
                LektoTheme {
                    GuideScreen(
                        state = GuideUiState(
                            stage = GuideStage.TAP,
                            sample = sample,
                            plain = false,
                            lookupOpen = lookupOpen.value,
                            tapped = note("calm"),
                        ),
                        languages = sampleRosterLanguages(),
                        segmenter = segmenter,
                        translationLanguage = "fr",
                        actions = GuideActions(
                            onDismissLookup = { lookupOpen.value = false },
                            onSaveWord = { level -> saved = level },
                        ),
                    )
                }
            }
        }

        onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        // The page's first line is above the raised sheet: a tap there is outside.
        onNodeWithTag(GUIDE_PAGE_TAG).performTouchInput { click(Offset(width / 2f, 1f)) }

        waitForIdle()

        onNodeWithTag(LOOKUP_PANEL_TAG).assertDoesNotExist()
        assertEquals(null, saved, "a tap outside the sheet is not a save")
        onNodeWithTag(GUIDE_CONTINUE_TAG).assertIsDisplayed()
    }

    @Test
    fun aTapOnAWordAsksForThatWord() = runComposeUiTest {
        var tapped: app.lekto.reader.WordTap? = null
        render(
            GuideUiState(stage = GuideStage.TAP, sample = sample, plain = false),
            actions = GuideActions(onTapWord = { tap -> tapped = tap }),
        )

        onNodeWithTag(GUIDE_PAGE_TAG).performTouchInput { click(guideWordTapPoint("calm")) }

        assertEquals("calm", tapped?.token?.surface, "the embedded page hit-tests the reader's own word layer")
    }

    @Test
    fun theTapOpensTheRealSheetForTheTappedWord() = runComposeUiTest {
        render(
            GuideUiState(
                stage = GuideStage.TAP,
                sample = sample,
                plain = false,
                lookupOpen = true,
                tapped = note("calm"),
            ),
        )

        onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        onNodeWithText("calm").assertIsDisplayed()
        onNodeWithText("→ calme", substring = true).assertExists()
        onNodeWithText("Not saved").assertExists()
    }

    @Test
    fun theTapSheetOffersNoInstallAction() = runComposeUiTest {
        // The guide answers from the sample's glossary, never from the offline
        // pack, so the offline door has nothing to open here (issue #282's seam).
        render(
            GuideUiState(
                stage = GuideStage.TAP,
                sample = sample,
                plain = false,
                lookupOpen = true,
                tapped = note("calm"),
            ),
        )

        onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        onNodeWithTag(LOOKUP_INSTALL_TAG).assertDoesNotExist()
    }

    @Test
    fun tappingALevelSavesTheWordAndStatesIt() = runComposeUiTest {
        val saved = mutableStateOf<VocabularyEntry?>(null)
        render(
            GuideUiState(
                stage = GuideStage.TAP,
                sample = sample,
                plain = false,
                lookupOpen = true,
                tapped = note("calm"),
            ),
            actions = GuideActions(onSaveWord = { level -> saved.value = entry(note("calm"), level) }),
            savedEntry = saved,
        )

        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()

        onNodeWithText("Saved · Familiar").assertExists()
    }

    @Test
    fun closingTheSheetWithoutChoosingWritesNothing() = runComposeUiTest {
        var saved: MasteryLevel? = null
        var closed = false
        render(
            GuideUiState(
                stage = GuideStage.TAP,
                sample = sample,
                plain = false,
                lookupOpen = true,
                tapped = note("calm"),
            ),
            actions = GuideActions(
                onSaveWord = { level -> saved = level },
                onDismissLookup = { closed = true },
            ),
        )

        onNodeWithTag(LOOKUP_CLOSE_TAG).performClick()

        assertTrue(closed, "the sheet closes")
        assertEquals(null, saved, "closing is not a save")
    }

    @Test
    fun thePageScreensHostTheEmbeddedBlockAndNoReaderChrome() = runComposeUiTest {
        val stages = listOf(
            GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = false),
            GuideUiState(stage = GuideStage.TAP, sample = sample, plain = false),
            GuideUiState(stage = GuideStage.LEVEL, sample = sample, plain = false),
        )
        val current = mutableStateOf(stages.first())
        setContent {
            CompositionLocalProvider(LocalAppTexts provides texts) {
                LektoTheme { GuideUnderTest(current.value, GuideActions()) }
            }
        }

        stages.forEach { stage ->
            current.value = stage
            waitForIdle()
            onNodeWithTag(GUIDE_PAGE_TAG).assertIsDisplayed()
            onNodeWithTag(app.lekto.reader.READER_PAGE_TAG).assertDoesNotExist()
        }
    }

    @Test
    fun theLevelScreenCarriesSixBandsAndTheirOneLine() = runComposeUiTest {
        var chosen: CefrLevel? = null
        render(
            GuideUiState(stage = GuideStage.LEVEL, sample = sample, plain = false, band = CefrLevel.B1),
            actions = GuideActions(onChooseBand = { level -> chosen = level }),
        )

        onNodeWithTag(GUIDE_LEVEL_PREVIEW_TAG).assertIsDisplayed()
        CefrLevel.entries.forEach { level ->
            onNodeWithTag(guideBandTag(level)).assertIsDisplayed()
            onNodeWithText(texts.bandName(level)).assertIsDisplayed()
            onNodeWithText(texts.bandLine(level)).assertIsDisplayed()
        }
        onNodeWithText("What is your level in English?").assertIsDisplayed()

        onNodeWithTag(guideBandTag(CefrLevel.C1)).performClick()

        assertEquals(CefrLevel.C1, chosen)
    }

    @Test
    fun theLevelPreviewCarriesNoLabel() = runComposeUiTest {
        render(GuideUiState(stage = GuideStage.LEVEL, sample = sample, plain = false))

        onNodeWithTag(GUIDE_LEVEL_PREVIEW_TAG).assertIsDisplayed()
        onNodeWithText("Preview · the sample page").assertDoesNotExist()
    }

    @Test
    fun a1IsTheStandingChoiceFromEntry() = runComposeUiTest {
        render(GuideUiState(stage = GuideStage.LEVEL, sample = sample, plain = false))

        onNodeWithTag(GUIDE_LEVEL_PREVIEW_TAG).assertIsDisplayed()
        onNodeWithTag(guideBandTag(CefrLevel.A1)).assertIsSelected()
        CefrLevel.entries.filter { level -> level != CefrLevel.A1 }.forEach { level ->
            onNodeWithTag(guideBandTag(level)).assertIsNotSelected()
        }
    }

    @Test
    fun aTappedBandIsTheOnlyOneChosen() = runComposeUiTest {
        render(
            GuideUiState(stage = GuideStage.LEVEL, sample = sample, plain = false, chosenBand = CefrLevel.C1),
        )

        onNodeWithTag(guideBandTag(CefrLevel.C1)).assertIsSelected()
        CefrLevel.entries.filter { level -> level != CefrLevel.C1 }.forEach { level ->
            onNodeWithTag(guideBandTag(level)).assertIsNotSelected()
        }
    }

    @Test
    fun skipSitsOnEveryScreen() = runComposeUiTest {
        var skipped = 0
        val stages = listOf(
            GuideUiState(stage = GuideStage.LANGUAGE),
            GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = true),
            GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = false),
            GuideUiState(stage = GuideStage.TAP, sample = sample, plain = false),
            GuideUiState(stage = GuideStage.LEVEL, sample = sample, plain = false),
        )
        val current = mutableStateOf(stages.first())
        setContent {
            CompositionLocalProvider(LocalAppTexts provides texts) {
                LektoTheme { GuideUnderTest(current.value, stageActions { skipped++ }) }
            }
        }

        stages.forEach { stage ->
            current.value = stage
            waitForIdle()
            onNodeWithTag(GUIDE_SKIP_TAG).assertHasClickAction().performClick()
        }

        assertEquals(stages.size, skipped)
    }

    @Test
    fun oneLanguageOpensOnThePageWithoutTheQuestionOrTheLabel() = runComposeUiTest {
        render(
            GuideUiState(stage = GuideStage.PAGE, sample = sample),
            languages = listOf(app.lekto.testkit.testOfferedLanguage("en")),
        )

        onNodeWithTag(GUIDE_LANGUAGE_LIST_TAG).assertDoesNotExist()
        onNodeWithText("Reading in English").assertDoesNotExist()
    }

    @Test
    fun theTapScreenNamesNoReadingLanguage() = runComposeUiTest {
        render(GuideUiState(stage = GuideStage.TAP, sample = sample, plain = false))

        // The owner's third review removed the label from the last screen that
        // carried it: the tapped word is the subject, and no beat names the language.
        onNodeWithText("Reading in English").assertDoesNotExist()
        onNodeWithText("Lecture en anglais").assertDoesNotExist()
    }

    @Test
    fun theDownloadCardSitsOnTheFirstScreenAndOffersStop() = runComposeUiTest {
        val artifacts = listOf(
            testOfferedArtifact("lekto-difficulty-en.sqlite.gz", sizeBytes = 12_000_000),
            testOfferedArtifact("lekto-dictionary-en-fr.sqlite.gz", sizeBytes = 24_000_000),
        )
        val download = mutableStateOf(GuideDownloadUiState(GuideDownloadPhase.DOWNLOADING, "en", artifacts))
        render(
            GuideUiState(stage = GuideStage.LANGUAGE, selectedLanguage = "en"),
            downloadState = download,
            actions = GuideActions(
                onStopDownload = { download.value = download.value.copy(phase = GuideDownloadPhase.STOPPED) },
            ),
        )

        onNodeWithText("Table and dictionary · English").assertIsDisplayed()
        onNodeWithText("36 MB in the background").assertIsDisplayed()

        onNodeWithTag(GUIDE_DOWNLOAD_STOP_TAG).performClick()

        onNodeWithText("Stopped").assertIsDisplayed()
        onNodeWithTag(GUIDE_DOWNLOAD_STOP_TAG).assertDoesNotExist()
        onNodeWithTag(GUIDE_DOWNLOAD_RESUME_TAG).assertIsDisplayed()
    }

    @Test
    fun theMiddleScreensShowNoDownloadCard() = runComposeUiTest {
        val download = GuideDownloadUiState(GuideDownloadPhase.DOWNLOADING, "en")
        val stages = listOf(
            GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = true),
            GuideUiState(stage = GuideStage.PAGE, sample = sample, plain = false),
            GuideUiState(stage = GuideStage.TAP, sample = sample, plain = false),
            GuideUiState(stage = GuideStage.LEVEL, sample = sample, plain = false),
        )
        val current = mutableStateOf(stages.first())
        setContent {
            CompositionLocalProvider(LocalAppTexts provides texts) {
                LektoTheme {
                    GuideScreen(
                        state = current.value,
                        languages = sampleRosterLanguages(),
                        segmenter = segmenter,
                        download = download,
                        translationLanguage = "fr",
                    )
                }
            }
        }

        stages.forEach { stage ->
            current.value = stage
            waitForIdle()
            onNodeWithTag(GUIDE_DOWNLOAD_TAG).assertDoesNotExist()
        }
    }

    @Test
    fun aFailedDownloadSaysSoAndOffersRetry() = runComposeUiTest {
        var retried = 0
        render(
            GuideUiState(stage = GuideStage.LANGUAGE, selectedLanguage = "en"),
            downloadState = mutableStateOf(GuideDownloadUiState(GuideDownloadPhase.FAILED, "en")),
            actions = GuideActions(onRetryDownload = { retried++ }),
        )

        onNodeWithText("The download did not finish. Check your connection.").assertIsDisplayed()
        val message = onNodeWithText("The download did not finish. Check your connection.")
            .fetchSemanticsNode().boundsInRoot
        val retry = onNodeWithTag(GUIDE_DOWNLOAD_RETRY_TAG).fetchSemanticsNode().boundsInRoot
        assertTrue(retry.top >= message.bottom, "Retry stands below the message: $message / $retry")
        onNodeWithTag(GUIDE_DOWNLOAD_RETRY_TAG).performClick()

        assertEquals(1, retried)
    }

    @Test
    fun anUnreachableManifestSaysSoAndOffersRetry() = runComposeUiTest {
        var retried = 0
        render(
            GuideUiState(stage = GuideStage.LANGUAGE, selectedLanguage = "en"),
            downloadState = mutableStateOf(GuideDownloadUiState(GuideDownloadPhase.UNAVAILABLE, "en")),
            actions = GuideActions(onRetryDownload = { retried++ }),
        )

        onNodeWithText("The language data could not be reached. Check your connection.").assertIsDisplayed()
        onNodeWithTag(GUIDE_DOWNLOAD_RETRY_TAG).assertHasClickAction().performClick()

        assertEquals(1, retried)
    }

    @Test
    fun aRefusedManifestSaysTheBuildCannotReadItAndOffersNoRetry() = runComposeUiTest {
        var retried = 0
        render(
            GuideUiState(stage = GuideStage.LANGUAGE, selectedLanguage = "en"),
            downloadState = mutableStateOf(GuideDownloadUiState(GuideDownloadPhase.REFUSED, "en")),
            actions = GuideActions(onRetryDownload = { retried++ }),
        )

        onNodeWithText("This build does not understand the published language data. Update the app.")
            .assertIsDisplayed()
        onNodeWithTag(GUIDE_DOWNLOAD_RETRY_TAG).assertDoesNotExist()
    }

    @Test
    fun aLanguageTheManifestDoesNotPublishSaysSoAndOffersNoRetry() = runComposeUiTest {
        render(
            GuideUiState(stage = GuideStage.LANGUAGE, selectedLanguage = "en"),
            downloadState = mutableStateOf(GuideDownloadUiState(GuideDownloadPhase.LANGUAGE_NOT_OFFERED, "en")),
            actions = GuideActions(onRetryDownload = {}),
        )

        onNodeWithText("This language is not published yet.").assertIsDisplayed()
        onNodeWithTag(GUIDE_DOWNLOAD_RETRY_TAG).assertDoesNotExist()
    }

    @Test
    fun aStoppedDownloadOffersToResume() = runComposeUiTest {
        var resumed = 0
        render(
            GuideUiState(stage = GuideStage.LANGUAGE, selectedLanguage = "en"),
            downloadState = mutableStateOf(GuideDownloadUiState(GuideDownloadPhase.STOPPED, "en")),
            actions = GuideActions(onResumeDownload = { resumed++ }),
        )

        onNodeWithText("Stopped").assertIsDisplayed()
        val message = onNodeWithText("Stopped").fetchSemanticsNode().boundsInRoot
        val resume = onNodeWithTag(GUIDE_DOWNLOAD_RESUME_TAG).fetchSemanticsNode().boundsInRoot
        assertTrue(resume.top >= message.bottom, "Resume stands below the message: $message / $resume")
        onNodeWithTag(GUIDE_DOWNLOAD_RESUME_TAG).performClick()

        assertEquals(1, resumed)
    }

    @Test
    fun theArrivalIsTheShelfWithTheSampleAndNoDownloadLine() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalAppTexts provides texts) {
                LektoTheme {
                    LibraryScreen(
                        state = LibraryUiState(listing = LibraryListing(lastRead = listOf(sampleBookRow()))),
                        levelLine = AppMessage.of(TextKey.GUIDE_LEVEL_NOT_SET),
                    )
                }
            }
        }

        onNodeWithText("A Guide Sample").performScrollTo().assertIsDisplayed()
        onNodeWithText("Your reading level is not set yet. Settings ▸ Languages.").assertIsDisplayed()
        onNodeWithTag(GUIDE_DOWNLOAD_TAG).assertDoesNotExist()
    }

    /** Renders the guide over [state], with the page and notes its sample produces. */
    private fun ComposeUiTest.render(
        state: GuideUiState,
        sample: Sample? = guideSample(),
        languages: List<app.lekto.core.language.OfferedLanguage> = sampleRosterLanguages(),
        actions: GuideActions = GuideActions(),
        download: GuideDownloadUiState = GuideDownloadUiState(),
        downloadState: androidx.compose.runtime.MutableState<GuideDownloadUiState> = mutableStateOf(download),
        savedEntry: androidx.compose.runtime.MutableState<VocabularyEntry?> = mutableStateOf(state.savedEntry),
    ) {
        setContent {
            CompositionLocalProvider(LocalAppTexts provides texts) {
                LektoTheme {
                    GuideScreen(
                        state = state.copy(sample = sample, savedEntry = savedEntry.value),
                        languages = languages,
                        segmenter = segmenter,
                        download = downloadState.value,
                        translationLanguage = "fr",
                        actions = actions,
                    )
                }
            }
        }
    }

    private fun stageActions(onSkip: () -> Unit): GuideActions = GuideActions(onSkip = onSkip, onFinish = onSkip)

    /** The note the covered word would produce, for the sheet and its save. */
    private fun note(surface: String): GuideNote = guideNotes(sample, GUIDE_DEFAULT_BAND, segmenter, "fr")
        .first { note -> note.surface == surface }

    /** The entry a landed save of [note] at [level] writes, for the sheet's footer. */
    private fun entry(note: GuideNote, level: MasteryLevel): VocabularyEntry = testVocabularyEntry(
        language = note.key.language,
        surface = note.surface,
        key = note.key.key,
        translation = note.meaning,
        contextSentence = note.context,
        mastery = level,
    )

    /** The point at the centre of [word] on the embedded page, in the page block's own coordinates. */
    private fun ComposeUiTest.guideWordTapPoint(word: String): Offset {
        val page = onNodeWithTag(GUIDE_PAGE_TAG).fetchSemanticsNode().boundsInRoot
        val text = onNodeWithTag(GUIDE_PAGE_TEXT_TAG).fetchSemanticsNode()
        val shown = text.config[SemanticsProperties.Text].joinToString("") { line -> line.text }
        val results = mutableListOf<TextLayoutResult>()
        text.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val layout = results.first()
        val at = shown.indexOf(word).takeIf { index -> index >= 0 }
            ?: error("the page does not show $word: $shown")
        val box = layout.getBoundingBox(at)
        val origin = text.boundsInRoot.topLeft
        return Offset(origin.x - page.left + box.left + box.width / 2f, origin.y - page.top + box.top + box.height / 2f)
    }

    private fun sampleBookRow(): LibraryRow = LibraryRow(
        owner = BookOwner.Sample,
        book = Book(
            id = Sample.identityOf("en"),
            title = "A Guide Sample",
            language = "en",
            format = BookFormat.TXT,
            fileName = "sample-en.txt",
        ),
        progress = BookProgress.NotStarted,
        state = ReadingState.UNREAD,
    )
}

/** The guide inside the test's text and theme providers, so a stage can be swapped without re-setting content. */
@androidx.compose.runtime.Composable
private fun GuideUnderTest(state: GuideUiState, actions: GuideActions) {
    GuideScreen(
        state = state,
        languages = sampleRosterLanguages(),
        segmenter = WhitespaceTextSegmenter(),
        translationLanguage = "fr",
        actions = actions,
    )
}

package app.lekto.settings

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.core.MasteryLevel
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.core.theme.MasteryPaperChoices
import app.lekto.reader.MasteryPalette
import app.lekto.reader.MasteryRamp
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The **Mastery colours** screen through semantics (ADR-0068; docs/design.md
 * §7.6): a row per highlighted level with its name, number, sample word, swatch
 * and hex field; a default row says so and offers no reset; a chosen row offers
 * one; the two paper-wide actions, the paper's name and the way back.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions") // One test per reader-facing rule; splitting hides the screen's contract.
class MasteryColoursScreenSemanticsTest {

    private val highlighted = MasteryLevel.entries.filter { level -> level.highlighted }

    /** Opens [level]'s row, closed at rest, so its editor is composed. */
    private fun ComposeUiTest.open(level: MasteryLevel) {
        onNodeWithTag(masteryColoursRowTag(level)).performScrollTo().performClick()
    }

    @Test
    fun itOffersARowPerHighlightedLevel() = runComposeUiTest {
        masteryColours()

        highlighted.forEach { level ->
            onNodeWithTag(masteryColoursRowTag(level)).performScrollTo().assertIsDisplayed()
            onNodeWithTag(masteryColoursSwatchTag(level), useUnmergedTree = true).assertIsDisplayed()
            open(level)
            onNodeWithTag(masteryColoursHexTag(level)).performScrollTo().assertIsDisplayed()
            onNodeWithTag(masteryColoursPickerTag(level)).performScrollTo().assertIsDisplayed()
            onNodeWithTag(masteryColoursHueTag(level)).assertIsDisplayed()
        }
        onNodeWithText("Unknown · 0").performScrollTo().assertIsDisplayed()
        onNodeWithText("Recognized · 1").performScrollTo().assertIsDisplayed()
        onNodeWithText("Familiar · 2").performScrollTo().assertIsDisplayed()
        onNodeWithText("Learned · 3").performScrollTo().assertIsDisplayed()
        onNodeWithText("glimmer").performScrollTo().assertIsDisplayed()
        onNodeWithText("lantern").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun openingARowClosesThePreviousOne() = runComposeUiTest {
        masteryColours()

        open(MasteryLevel.UNKNOWN)
        onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN)).assertIsDisplayed()

        open(MasteryLevel.RECOGNIZED)
        onNodeWithTag(masteryColoursPickerTag(MasteryLevel.RECOGNIZED)).assertIsDisplayed()
        onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN)).assertDoesNotExist()

        open(MasteryLevel.RECOGNIZED)
        onNodeWithTag(masteryColoursPickerTag(MasteryLevel.RECOGNIZED)).assertDoesNotExist()
    }

    @Test
    fun aRowWithNoChoiceSaysSoAndOffersNoReset() = runComposeUiTest {
        masteryColours()

        onAllNodesWithText("Default").assertCountEquals(highlighted.size)
        highlighted.forEach { level ->
            open(level)
            onNodeWithTag(masteryColoursResetTag(level)).assertDoesNotExist()
        }
    }

    @Test
    fun anUnreadableStoredColourShowsTheDefaultAndOffersNoReset() = runComposeUiTest {
        val unreadable = MasteryPaletteChoices(
            mapOf(AppTheme.LIGHT to MasteryPaperChoices(unknown = "not-a-colour")),
        )
        masteryColours(choices = unreadable)

        open(MasteryLevel.UNKNOWN)
        onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN))
            .performScrollTo()
            .assertTextContains("#09347C", substring = true)
        onNodeWithTag(masteryColoursResetTag(MasteryLevel.UNKNOWN)).assertDoesNotExist()
    }

    @Test
    fun aChosenRowOffersItsResetAndMarksTheOthersAsDefault() = runComposeUiTest {
        masteryColours(choices = choices(MasteryLevel.UNKNOWN to "#123456"))

        open(MasteryLevel.UNKNOWN)
        onNodeWithTag(masteryColoursResetTag(MasteryLevel.UNKNOWN)).performScrollTo().assertIsDisplayed()
        onAllNodesWithText("Default").assertCountEquals(highlighted.size - 1)
    }

    @Test
    fun typingAHexColourRaisesItInItsCanonicalForm() = runComposeUiTest {
        var chosen: Pair<MasteryLevel, String>? = null
        masteryColours(actions = MasteryColoursActions(onChooseColour = { level, hex -> chosen = level to hex }))

        open(MasteryLevel.RECOGNIZED)
        onNodeWithTag(masteryColoursHexTag(MasteryLevel.RECOGNIZED)).performScrollTo().performTextClearance()
        onNodeWithTag(masteryColoursHexTag(MasteryLevel.RECOGNIZED)).performTextInput("abcdef")

        assertEquals(MasteryLevel.RECOGNIZED to "#ABCDEF", chosen)
    }

    @Test
    fun aMalformedHexSavesNothing() = runComposeUiTest {
        var chosen: Pair<MasteryLevel, String>? = null
        masteryColours(actions = MasteryColoursActions(onChooseColour = { level, hex -> chosen = level to hex }))

        open(MasteryLevel.UNKNOWN)
        listOf("#12345678", "#12345", "not-a-colour").forEach { input ->
            onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performScrollTo().performTextClearance()
            onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performTextInput(input)
        }

        assertNull(chosen)
    }

    @Test
    fun aMalformedHexShowsAnErrorAndAValidValueClearsIt() = runComposeUiTest {
        masteryColours()

        open(MasteryLevel.UNKNOWN)
        onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performScrollTo().performTextClearance()
        onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performTextInput("#12345")

        onNodeWithTag(masteryColoursHexErrorTag(MasteryLevel.UNKNOWN)).performScrollTo().assertIsDisplayed()
        onNodeWithText("Use six hex digits, like #09347C").assertIsDisplayed()

        onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performTextClearance()
        onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performTextInput("#123456")

        onNodeWithTag(masteryColoursHexErrorTag(MasteryLevel.UNKNOWN)).assertDoesNotExist()
    }

    @Test
    fun theFieldAlwaysShowsTheCurrentColour() = runComposeUiTest {
        masteryColours()

        open(MasteryLevel.UNKNOWN)
        onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN))
            .performScrollTo()
            .assertTextContains("#09347C", substring = true)
    }

    @Test
    fun thePickerAnnouncesTheLevelAndItsCurrentColour() = runComposeUiTest {
        masteryColours()

        open(MasteryLevel.UNKNOWN)
        onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN))
            .performScrollTo()
            .assertContentDescriptionEquals("Unknown colour, #09347C")
        onNodeWithTag(masteryColoursHueTag(MasteryLevel.UNKNOWN))
            .assertContentDescriptionEquals("Unknown hue, #09347C")
    }

    @Test
    fun aKeyboardStepInThePickerSavesAndUpdatesTheField() = runComposeUiTest {
        var choices by mutableStateOf(MasteryPaletteChoices.None)
        setContent {
            LektoTheme(theme = Light) {
                MasteryColoursScreen(
                    theme = AppTheme.LIGHT,
                    paper = AppTheme.LIGHT,
                    ramp = MasteryPalette.Light,
                    choices = choices,
                    textSize = 18f,
                    actions = MasteryColoursActions(
                        onChooseColour = { level, hex ->
                            choices = choices.choosing(AppTheme.LIGHT, level, hex)
                        },
                    ),
                    modifier = Modifier.size(width = 360.dp, height = 720.dp),
                )
            }
        }

        open(MasteryLevel.UNKNOWN)
        onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performScrollTo().performTextClearance()
        onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performTextInput("ff0000")
        onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN))
            .assertContentDescriptionEquals("Unknown colour, #FF0000")

        onNodeWithTag(masteryColoursHueTag(MasteryLevel.UNKNOWN)).performScrollTo().requestFocus()
        onNodeWithTag(masteryColoursHueTag(MasteryLevel.UNKNOWN))
            .performKeyInput { pressKey(Key.DirectionRight) }

        onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN))
            .performScrollTo()
            .assertTextContains("#FF4000", substring = true)
        onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN))
            .assertContentDescriptionEquals("Unknown colour, #FF4000")
    }

    @Test
    fun aKeyboardStepInTheSaturationValueFieldSavesWithoutConfirmation() = runComposeUiTest {
        var chosen: Pair<MasteryLevel, String>? = null
        masteryColours(
            choices = choices(MasteryLevel.UNKNOWN to "#FF0000"),
            actions = MasteryColoursActions(onChooseColour = { level, hex -> chosen = level to hex }),
        )

        open(MasteryLevel.UNKNOWN)
        onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN)).performScrollTo().requestFocus()
        onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN))
            .performKeyInput { pressKey(Key.DirectionLeft) }

        assertEquals(MasteryLevel.UNKNOWN to "#FF0D0D", chosen)
    }

    @Test
    fun aTouchOnTheHueBarSavesWithoutConfirmation() = runComposeUiTest {
        var chosen: Pair<MasteryLevel, String>? = null
        masteryColours(
            choices = choices(MasteryLevel.RECOGNIZED to "#8A6D00"),
            actions = MasteryColoursActions(onChooseColour = { level, hex -> chosen = level to hex }),
        )

        open(MasteryLevel.RECOGNIZED)
        onNodeWithTag(masteryColoursHueTag(MasteryLevel.RECOGNIZED)).performScrollTo()
            .performTouchInput { click(center) }

        assertEquals(MasteryLevel.RECOGNIZED to "#008A8A", chosen)
    }

    @Test
    fun resettingALevelRaisesIt() = runComposeUiTest {
        var reset: MasteryLevel? = null
        masteryColours(
            choices = choices(MasteryLevel.FAMILIAR to "#123456"),
            actions = MasteryColoursActions(onResetLevel = { level -> reset = level }),
        )

        open(MasteryLevel.FAMILIAR)
        onNodeWithTag(masteryColoursResetTag(MasteryLevel.FAMILIAR)).performScrollTo().performClick()

        assertEquals(MasteryLevel.FAMILIAR, reset)
    }

    @Test
    fun resettingAllRaisesIt() = runComposeUiTest {
        var reset = false
        masteryColours(
            choices = choices(MasteryLevel.UNKNOWN to "#123456"),
            actions = MasteryColoursActions(onResetAll = { reset = true }),
        )

        onNodeWithTag(MASTERY_COLOURS_RESET_ALL_TAG).performScrollTo().performClick()

        assertTrue(reset)
    }

    @Test
    fun resettingAllIsOfferedWithoutChoices() = runComposeUiTest {
        var reset = false
        masteryColours(actions = MasteryColoursActions(onResetAll = { reset = true }))

        onNodeWithTag(MASTERY_COLOURS_RESET_ALL_TAG).performScrollTo().performClick()

        assertTrue(reset)
    }

    @Test
    fun copyingIsInertWithoutChoices() = runComposeUiTest {
        masteryColours()

        onNodeWithTag(MASTERY_COLOURS_COPY_TAG).performScrollTo().assertHasNoClickAction()
    }

    @Test
    fun copyingRaisesOnceThePaperHasChoices() = runComposeUiTest {
        var copied = false
        masteryColours(
            choices = choices(MasteryLevel.UNKNOWN to "#123456"),
            actions = MasteryColoursActions(onCopyToOtherPapers = { copied = true }),
        )

        onNodeWithTag(MASTERY_COLOURS_COPY_TAG).performScrollTo().performClick()

        assertTrue(copied)
    }

    @Test
    fun theScreenNamesThePaperItEdits() = runComposeUiTest {
        masteryColours(theme = AppTheme.LIGHT, paper = AppTheme.LIGHT)

        onNodeWithText("Paper: Light").assertIsDisplayed()
    }

    @Test
    fun systemNamesThePaperInEffect() = runComposeUiTest {
        masteryColours(theme = AppTheme.SYSTEM, paper = AppTheme.DARK, ramp = MasteryPalette.Dark)

        onNodeWithText("Paper: System (Dark)").assertIsDisplayed()
    }

    @Test
    fun theSampleSentencePaintsTheFourLevelsAndAKnownWord() = runComposeUiTest {
        masteryColours()

        onNodeWithTag(MASTERY_COLOURS_PREVIEW_TAG).performScrollTo().assertIsDisplayed()
        onNodeWithText("At evening, a glimmer crossed the lantern and reached the harbour beyond the meadow.")
            .assertIsDisplayed()
    }

    @Test
    fun theBackControlLeavesForAppearance() = runComposeUiTest {
        var back = false
        masteryColours(actions = MasteryColoursActions(onBack = { back = true }))

        onNodeWithTag(MASTERY_COLOURS_BACK_TAG).performClick()

        assertTrue(back)
    }

    @Test
    fun theWholeScreenRendersInTheAppLanguage() = runComposeUiTest {
        masteryColours(texts = appTextsFor("fr"))

        onNodeWithText("Couleurs de maîtrise").assertIsDisplayed()
        onNodeWithText("Inconnu · 0").assertIsDisplayed()
        onAllNodesWithText("Par défaut").assertCountEquals(highlighted.size)
        onNodeWithText("Tout réinitialiser").performScrollTo().assertIsDisplayed()
    }
}

/** A palette with the levels in [choices] chosen on the light paper. */
private fun choices(vararg choices: Pair<MasteryLevel, String>): MasteryPaletteChoices =
    choices.fold(MasteryPaletteChoices.None) { palette, (level, hex) ->
        palette.choosing(AppTheme.LIGHT, level, hex)
    }

/** Renders the screen in the app theme, sized like a phone. */
@OptIn(ExperimentalTestApi::class)
@Suppress("LongParameterList") // The test's own inputs: the paper, its ramp, the choices, the actions and the language.
private fun ComposeUiTest.masteryColours(
    theme: AppTheme = AppTheme.LIGHT,
    paper: AppTheme = AppTheme.LIGHT,
    ramp: MasteryRamp = MasteryPalette.Light,
    choices: MasteryPaletteChoices = MasteryPaletteChoices.None,
    actions: MasteryColoursActions = MasteryColoursActions(),
    texts: AppTexts? = null,
) {
    val screen: @Composable () -> Unit = {
        MasteryColoursScreen(
            theme = theme,
            paper = paper,
            ramp = ramp,
            choices = choices,
            textSize = 18f,
            actions = actions,
            modifier = Modifier.size(width = 360.dp, height = 720.dp),
        )
    }
    setContent {
        LektoTheme(theme = Light) {
            if (texts == null) screen() else CompositionLocalProvider(LocalAppTexts provides texts) { screen() }
        }
    }
}

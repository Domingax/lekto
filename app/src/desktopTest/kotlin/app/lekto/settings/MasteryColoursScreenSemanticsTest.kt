package app.lekto.settings

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.core.MasteryLevel
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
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

    @Test
    fun itOffersARowPerHighlightedLevel() = runComposeUiTest {
        masteryColours()

        highlighted.forEach { level ->
            onNodeWithTag(masteryColoursRowTag(level)).performScrollTo().assertIsDisplayed()
            onNodeWithTag(masteryColoursSwatchTag(level)).assertIsDisplayed()
            onNodeWithTag(masteryColoursHexTag(level)).performScrollTo().assertIsDisplayed()
        }
        onNodeWithText("Unknown · 0").assertIsDisplayed()
        onNodeWithText("Recognized · 1").assertIsDisplayed()
        onNodeWithText("Familiar · 2").assertIsDisplayed()
        onNodeWithText("Learned · 3").assertIsDisplayed()
        onNodeWithText("glimmer").assertIsDisplayed()
        onNodeWithText("lantern").assertIsDisplayed()
    }

    @Test
    fun aRowWithNoChoiceSaysSoAndOffersNoReset() = runComposeUiTest {
        masteryColours()

        onAllNodesWithText("Default").assertCountEquals(highlighted.size)
        highlighted.forEach { level ->
            onNodeWithTag(masteryColoursResetTag(level)).assertDoesNotExist()
        }
    }

    @Test
    fun aChosenRowOffersItsResetAndMarksTheOthersAsDefault() = runComposeUiTest {
        masteryColours(choices = choices(MasteryLevel.UNKNOWN to "#123456"))

        onNodeWithTag(masteryColoursResetTag(MasteryLevel.UNKNOWN)).performScrollTo().assertIsDisplayed()
        onAllNodesWithText("Default").assertCountEquals(highlighted.size - 1)
    }

    @Test
    fun typingAHexColourRaisesItInItsCanonicalForm() = runComposeUiTest {
        var chosen: Pair<MasteryLevel, String>? = null
        masteryColours(actions = MasteryColoursActions(onChooseColour = { level, hex -> chosen = level to hex }))

        onNodeWithTag(masteryColoursHexTag(MasteryLevel.RECOGNIZED)).performScrollTo().performTextClearance()
        onNodeWithTag(masteryColoursHexTag(MasteryLevel.RECOGNIZED)).performTextInput("abcdef")

        assertEquals(MasteryLevel.RECOGNIZED to "#ABCDEF", chosen)
    }

    @Test
    fun aMalformedHexSavesNothing() = runComposeUiTest {
        var chosen: Pair<MasteryLevel, String>? = null
        masteryColours(actions = MasteryColoursActions(onChooseColour = { level, hex -> chosen = level to hex }))

        listOf("#12345678", "#12345", "not-a-colour").forEach { input ->
            onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performScrollTo().performTextClearance()
            onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performTextInput(input)
        }

        assertNull(chosen)
    }

    @Test
    fun theFieldAlwaysShowsTheCurrentColour() = runComposeUiTest {
        masteryColours()

        onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN))
            .performScrollTo()
            .assertTextContains("#09347C", substring = true)
    }

    @Test
    fun resettingALevelRaisesIt() = runComposeUiTest {
        var reset: MasteryLevel? = null
        masteryColours(
            choices = choices(MasteryLevel.FAMILIAR to "#123456"),
            actions = MasteryColoursActions(onResetLevel = { level -> reset = level }),
        )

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

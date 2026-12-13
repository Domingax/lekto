package app.lekto.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The **Mastery colours** screen on a **simulated Android runtime** (ADR-0068):
 * the same-named twin of `app/desktopTest`'s `MasteryColoursScreenSemanticsTest`,
 * so the parity rule (issue #73) sees the two lanes together. The rows, the hex
 * field, the resets, the copy action, the paper's name and the way back are the
 * behaviours the desktop lane proves, run here on the runtime the app ships on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // `android-compileSdk`; Robolectric 4.16 supports API 36.
@Suppress("TooManyFunctions") // One test per reader-facing rule; splitting hides the screen's contract.
class MasteryColoursScreenSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val highlighted = MasteryLevel.entries.filter { level -> level.highlighted }

    /** Opens [level]'s row, closed at rest, so its editor is composed. */
    private fun open(level: MasteryLevel) {
        compose.onNodeWithTag(masteryColoursRowTag(level)).performScrollTo().performClick()
    }

    @Test
    fun `it offers a row per highlighted level on Android`() {
        compose.setContent { MasteryColours() }

        compose.onNodeWithText("Unknown · 0").assertIsDisplayed()
        compose.onNodeWithText("Learned · 3").performScrollTo().assertIsDisplayed()
        highlighted.forEach { level ->
            compose.onNodeWithTag(masteryColoursRowTag(level)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag(masteryColoursSwatchTag(level), useUnmergedTree = true).assertIsDisplayed()
            open(level)
            compose.onNodeWithTag(masteryColoursHexTag(level)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag(masteryColoursPickerTag(level)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag(masteryColoursHueTag(level)).assertIsDisplayed()
        }
    }

    @Test
    fun `opening a row closes the previous one on Android`() {
        compose.setContent { MasteryColours() }

        open(MasteryLevel.UNKNOWN)
        compose.onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN)).assertIsDisplayed()

        open(MasteryLevel.RECOGNIZED)
        compose.onNodeWithTag(masteryColoursPickerTag(MasteryLevel.RECOGNIZED)).assertIsDisplayed()
        compose.onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN)).assertDoesNotExist()

        open(MasteryLevel.RECOGNIZED)
        compose.onNodeWithTag(masteryColoursPickerTag(MasteryLevel.RECOGNIZED)).assertDoesNotExist()
    }

    @Test
    fun `a row with no choice says so and offers no reset on Android`() {
        compose.setContent { MasteryColours() }

        compose.onAllNodesWithText("Default").assertCountEquals(highlighted.size)
        highlighted.forEach { level ->
            open(level)
            compose.onNodeWithTag(masteryColoursResetTag(level)).assertDoesNotExist()
        }
    }

    @Test
    fun `an unreadable stored colour shows the default and offers no reset on Android`() {
        val unreadable = MasteryPaletteChoices(
            mapOf(AppTheme.LIGHT to MasteryPaperChoices(unknown = "not-a-colour")),
        )
        compose.setContent { MasteryColours(choices = unreadable) }

        open(MasteryLevel.UNKNOWN)
        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN))
            .performScrollTo().assertTextContains("#09347C", substring = true)
        compose.onNodeWithTag(masteryColoursResetTag(MasteryLevel.UNKNOWN)).assertDoesNotExist()
    }

    @Test
    fun `a chosen row offers its reset on Android`() {
        compose.setContent { MasteryColours(choices = choices(MasteryLevel.UNKNOWN)) }

        open(MasteryLevel.UNKNOWN)
        compose.onNodeWithTag(masteryColoursResetTag(MasteryLevel.UNKNOWN)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `typing a hex colour raises it in its canonical form on Android`() {
        var chosen: Pair<MasteryLevel, String>? = null
        compose.setContent {
            MasteryColours(actions = MasteryColoursActions(onChooseColour = { level, hex -> chosen = level to hex }))
        }

        open(MasteryLevel.RECOGNIZED)
        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.RECOGNIZED)).performScrollTo().performTextClearance()
        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.RECOGNIZED)).performTextInput("abcdef")

        assertEquals(MasteryLevel.RECOGNIZED to "#ABCDEF", chosen)
    }

    @Test
    fun `a malformed hex saves nothing on Android`() {
        var chosen: Pair<MasteryLevel, String>? = null
        compose.setContent {
            MasteryColours(actions = MasteryColoursActions(onChooseColour = { level, hex -> chosen = level to hex }))
        }

        open(MasteryLevel.UNKNOWN)
        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performScrollTo().performTextClearance()
        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performTextInput("#12345678")

        assertNull(chosen)
    }

    @Test
    fun `a malformed hex shows an error and a valid value clears it on Android`() {
        compose.setContent { MasteryColours() }

        open(MasteryLevel.UNKNOWN)
        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN))
            .performScrollTo().performTextClearance()
        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performTextInput("#12345")

        compose.onNodeWithTag(masteryColoursHexErrorTag(MasteryLevel.UNKNOWN))
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Use six hex digits, like #09347C").assertIsDisplayed()

        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performTextClearance()
        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performTextInput("#123456")

        compose.onNodeWithTag(masteryColoursHexErrorTag(MasteryLevel.UNKNOWN)).assertDoesNotExist()
    }

    @Test
    fun `the field always shows the current colour on Android`() {
        compose.setContent { MasteryColours() }

        open(MasteryLevel.UNKNOWN)
        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN))
            .performScrollTo()
            .assertTextContains("#09347C", substring = true)
    }

    @Test
    fun `the picker announces the level and its current colour on Android`() {
        compose.setContent { MasteryColours() }

        open(MasteryLevel.UNKNOWN)
        compose.onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN))
            .performScrollTo()
            .assertContentDescriptionEquals("Unknown colour, #09347C")
        compose.onNodeWithTag(masteryColoursHueTag(MasteryLevel.UNKNOWN))
            .assertContentDescriptionEquals("Unknown hue, #09347C")
    }

    @Test
    fun `a keyboard step in the picker saves and updates the field on Android`() {
        var choices by mutableStateOf(MasteryPaletteChoices.None)
        compose.setContent {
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
        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN))
            .performScrollTo().performTextClearance()
        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN)).performTextInput("ff0000")
        compose.onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN))
            .assertContentDescriptionEquals("Unknown colour, #FF0000")

        compose.onNodeWithTag(masteryColoursHueTag(MasteryLevel.UNKNOWN)).performScrollTo().requestFocus()
        compose.onNodeWithTag(masteryColoursHueTag(MasteryLevel.UNKNOWN))
            .performKeyInput { pressKey(Key.DirectionRight) }

        compose.onNodeWithTag(masteryColoursHexTag(MasteryLevel.UNKNOWN))
            .performScrollTo().assertTextContains("#FF4000", substring = true)
        compose.onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN))
            .assertContentDescriptionEquals("Unknown colour, #FF4000")
    }

    @Test
    fun `a keyboard step in the saturation and value field saves without confirmation on Android`() {
        var chosen: Pair<MasteryLevel, String>? = null
        compose.setContent {
            MasteryColours(
                choices = MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#FF0000"),
                actions = MasteryColoursActions(onChooseColour = { level, hex -> chosen = level to hex }),
            )
        }

        open(MasteryLevel.UNKNOWN)
        compose.onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN)).performScrollTo().requestFocus()
        compose.onNodeWithTag(masteryColoursPickerTag(MasteryLevel.UNKNOWN))
            .performKeyInput { pressKey(Key.DirectionLeft) }

        assertEquals(MasteryLevel.UNKNOWN to "#FF0D0D", chosen)
    }

    @Test
    fun `a touch on the hue bar saves without confirmation on Android`() {
        var chosen: Pair<MasteryLevel, String>? = null
        compose.setContent {
            MasteryColours(
                choices = MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, MasteryLevel.RECOGNIZED, "#8A6D00"),
                actions = MasteryColoursActions(onChooseColour = { level, hex -> chosen = level to hex }),
            )
        }

        open(MasteryLevel.RECOGNIZED)
        compose.onNodeWithTag(masteryColoursHueTag(MasteryLevel.RECOGNIZED)).performScrollTo()
            .performTouchInput { click(center) }

        assertEquals(MasteryLevel.RECOGNIZED to "#008A8A", chosen)
    }

    @Test
    fun `the resets raise their actions on Android`() {
        var resetLevel: MasteryLevel? = null
        var resetAll = false
        compose.setContent {
            MasteryColours(
                choices = choices(MasteryLevel.FAMILIAR),
                actions = MasteryColoursActions(
                    onResetLevel = { level -> resetLevel = level },
                    onResetAll = { resetAll = true },
                ),
            )
        }

        open(MasteryLevel.FAMILIAR)
        compose.onNodeWithTag(masteryColoursResetTag(MasteryLevel.FAMILIAR)).performScrollTo().performClick()
        compose.onNodeWithTag(MASTERY_COLOURS_RESET_ALL_TAG).performScrollTo().performClick()

        assertEquals(MasteryLevel.FAMILIAR, resetLevel)
        assertTrue(resetAll)
    }

    @Test
    fun `copying raises once the paper has choices on Android`() {
        var copied = false
        compose.setContent {
            MasteryColours(
                choices = choices(MasteryLevel.UNKNOWN),
                actions = MasteryColoursActions(onCopyToOtherPapers = { copied = true }),
            )
        }

        compose.onNodeWithTag(MASTERY_COLOURS_COPY_TAG).performScrollTo().performClick()

        assertTrue(copied)
    }

    @Test
    fun `resetting all is offered without choices on Android`() {
        var reset = false
        compose.setContent { MasteryColours(actions = MasteryColoursActions(onResetAll = { reset = true })) }

        compose.onNodeWithTag(MASTERY_COLOURS_RESET_ALL_TAG).performScrollTo().performClick()

        assertTrue(reset)
    }

    @Test
    fun `copying is inert without choices on Android`() {
        compose.setContent { MasteryColours() }

        compose.onNodeWithTag(MASTERY_COLOURS_COPY_TAG).performScrollTo().assertHasNoClickAction()
    }

    @Test
    fun `the screen names the paper it edits on Android`() {
        compose.setContent { MasteryColours(theme = AppTheme.SYSTEM, paper = AppTheme.DARK) }

        compose.onNodeWithText("Paper: System (Dark)").assertIsDisplayed()
    }

    @Test
    fun `the sample sentence paints the four levels and a known word on Android`() {
        compose.setContent { MasteryColours() }

        compose.onNodeWithTag(MASTERY_COLOURS_PREVIEW_TAG).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("At evening, a glimmer crossed the lantern and reached the harbour beyond the meadow.")
            .assertIsDisplayed()
    }

    @Test
    fun `the back control leaves for appearance on Android`() {
        var back = false
        compose.setContent { MasteryColours(actions = MasteryColoursActions(onBack = { back = true })) }

        compose.onNodeWithTag(MASTERY_COLOURS_BACK_TAG).performClick()

        assertTrue(back)
    }

    @Test
    fun `the whole screen renders in the app language on Android`() {
        compose.setContent { MasteryColours(texts = appTextsFor("fr")) }

        compose.onNodeWithText("Couleurs de maîtrise").assertIsDisplayed()
        compose.onNodeWithText("Inconnu · 0").assertIsDisplayed()
        compose.onAllNodesWithText("Par défaut").assertCountEquals(highlighted.size)
    }

    @Composable
    @Suppress("LongParameterList") // The test's own inputs: paper, ramp, choices, actions and language.
    private fun MasteryColours(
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
        LektoTheme(theme = Light) {
            if (texts == null) screen() else CompositionLocalProvider(LocalAppTexts provides texts) { screen() }
        }
    }

    private fun choices(level: MasteryLevel): MasteryPaletteChoices =
        MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, level, "#123456")
}

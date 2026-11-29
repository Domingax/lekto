@file:Suppress("MagicNumber") // The gallery lays out its states in design tokens and fixed sample points.

package app.lekto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.theme.Dark
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import app.lekto.theme.LocalReduceMotion
import app.lekto.theme.Sepia
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The press primitive in the screenshot lane (docs/design.md §8; ADR-0053): the
 * five states a surface can be in — at rest, pressed at 90 ms, just released, a
 * keyboard's focus, and disabled — on the identity's three papers. Two more tests
 * walk the movement: the press and the release, sampled over eight
 * `pressable-frame-*` plates, so a jump between two states cannot hide.
 *
 * It is deliberately text-free, like every other golden: the two surfaces carry
 * bars instead of words, and the ink, the radii, the spacing and the transient
 * shadow are the primitive's own tokens. The filled surface shows the white wash
 * a primary action answers with; the paper surface shows the theme ink's wash,
 * and the two are pressed at different points so the plate itself proves the wash
 * starts where the finger landed. [twoPressPointsStartTheWashWhereTheFingerLanded]
 * measures that origin, [reducedMotionKeepsTheWashAsAStillTint] pins the platform's
 * reduced-motion answer, and [aReleasedPressStopsPaintingQuickly] pins the release
 * that ends the answer with the touch.
 *
 * Record with
 * `scripts/gradlew-locked :app:recordRoborazziDesktop --tests "app.lekto.ui.PressableGalleryTest"`;
 * verify with `scripts/gradlew-locked :app:desktopTest -Proborazzi.test.verify=true
 * --tests "app.lekto.ui.PressableGalleryTest"`.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions") // One plate, one helper per state and per measured origin; splitting hides the surface.
class PressableGalleryTest {

    @Test
    fun atRest() = papers.forEach { (name, theme) -> golden(name, theme, GalleryState.REST) }

    @Test
    fun pressedAtNinetyMilliseconds() = papers.forEach { (name, theme) -> golden(name, theme, GalleryState.PRESSED) }

    @Test
    fun justReleased() = papers.forEach { (name, theme) -> golden(name, theme, GalleryState.RELEASED) }

    @Test
    fun aKeyboardFocus() = papers.forEach { (name, theme) -> golden(name, theme, GalleryState.FOCUS) }

    @Test
    fun disabled() = papers.forEach { (name, theme) -> golden(name, theme, GalleryState.DISABLED) }

    @Test
    fun twoPressPointsStartTheWashWhereTheFingerLanded() {
        val left = washImage(pressAt = Offset(12f, 24f), reduceMotion = false)
        val right = washImage(pressAt = Offset(128f, 24f), reduceMotion = false)

        val leftX = left.inkCentreX()
        val rightX = right.inkCentreX()

        assertTrue(leftX < WASH_SURFACE_WIDTH.value / 2, "the ink sits under the left finger: $leftX")
        assertTrue(rightX > WASH_SURFACE_WIDTH.value / 2, "the ink sits under the right finger: $rightX")
        assertNotEquals(leftX, rightX)
    }

    @Test
    fun reducedMotionKeepsTheWashAsAStillTint() {
        val moving = washImage(pressAt = Offset(12f, 24f), reduceMotion = false)
        val still = washImage(pressAt = Offset(12f, 24f), reduceMotion = true)

        val animatedFarCorner = moving.toPixelMap()[moving.width - 8, 24].luminance()
        val stillFarCorner = still.toPixelMap()[still.width - 8, 24].luminance()

        // At 90 ms the growing wash has not reached the far side of the surface;
        // the still tint covers it from the first frame.
        assertTrue(
            stillFarCorner < animatedFarCorner,
            "the still tint covers the whole surface: $stillFarCorner vs $animatedFarCorner",
        )
    }

    @Test
    fun aReleasedPressStopsPaintingQuickly() {
        listOf(false, true).forEach { reduceMotion ->
            val pressed = washImage(pressAt = PRESS_AT, reduceMotion = reduceMotion)
            val released = washImage(
                pressAt = PRESS_AT,
                reduceMotion = reduceMotion,
                releaseAfterMillis = RELEASE_CHECK_MILLIS,
            )
            val paper = Light.background.luminance()

            // The wash is visible under the finger, then leaves soon after it lifts:
            // a have-finished-pressing card must not keep painting while its book loads.
            assertTrue(
                pressed.inkLuminance(PRESS_AT) < paper - WASH_FLOOR,
                "the press paints the paper (reduced motion=$reduceMotion): " +
                    "${pressed.inkLuminance(PRESS_AT)} vs $paper",
            )
            assertTrue(
                abs(released.inkLuminance(PRESS_AT) - paper) < WASH_FLOOR,
                "the wash leaves once the finger lifts (reduced motion=$reduceMotion): " +
                    "${released.inkLuminance(PRESS_AT)} vs $paper",
            )
        }
    }

    @Test
    fun aQuickTapStillShowsTheWashAsItClears() {
        // A finger that lifts after 90 ms has barely grown the disc; the release
        // finishes the spread, so the tap is still visible away from the fingertip.
        val image = washImage(pressAt = PRESS_AT, reduceMotion = false, releaseAfterMillis = 60L)
        val paper = Light.background.luminance()
        val besideTheFinger = Offset(PRESS_AT.x + 40f, PRESS_AT.y)

        assertTrue(
            image.inkLuminance(besideTheFinger) < paper - WASH_FLOOR,
            "a quick tap still paints the card: ${image.inkLuminance(besideTheFinger)} vs $paper",
        )
    }

    @Test
    fun aPressAnimatesTheLayerWithoutRecomposingTheSurface() {
        val inputMode = FakeInputMode(InputMode.Touch)
        runComposeUiTest {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalInputModeManager provides inputMode) {
                    LektoTheme {
                        Pressable(
                            onClick = {},
                            modifier = Modifier
                                .size(WASH_SURFACE_WIDTH, WASH_SURFACE_HEIGHT)
                                .testTag(WASH_TAG),
                        ) {
                            Box(Modifier.size(LABEL_WIDTH, LABEL_HEIGHT))
                        }
                    }
                }
            }
            onNodeWithTag(WASH_TAG).performTouchInput { down(PRESS_AT) }
            waitForIdle()
            mainClock.advanceTimeBy(PRESS_ANIMATION_STEP_MILLIS)
            val readsAfterFirstFrame = inputMode.reads
            mainClock.advanceTimeBy(PRESS_ANIMATION_STEP_MILLIS)
            mainClock.advanceTimeBy(PRESS_ANIMATION_STEP_MILLIS)

            // PressSurface reads the input mode while it composes, so this probe counts
            // its recompositions: the press-in must invalidate the layer, not the surface.
            assertEquals(
                readsAfterFirstFrame,
                inputMode.reads,
                "the press-in must invalidate the layer, not recompose the surface every frame",
            )
        }
    }

    @Test
    fun aLiftOnlySurfaceKeepsAStillTintOnlyUnderReducedMotion() {
        val moving = washImage(pressAt = Offset(12f, 24f), reduceMotion = false, ripple = false, lift = true)
        val still = washImage(pressAt = Offset(12f, 24f), reduceMotion = true, ripple = false, lift = true)

        val movingCentre = moving.centreLuminance()
        val stillCentre = still.centreLuminance()
        val paper = Light.background.luminance()

        // A card with a lift normally answers with its shadow alone: no wash over its art.
        assertTrue(
            abs(movingCentre - paper) < 0.01f,
            "a lift-only surface must not wash over its art: $movingCentre vs $paper",
        )
        // Reduced motion drops the shadow, so the ink stays as the answer.
        assertTrue(
            stillCentre < movingCentre,
            "a lift-only surface must still answer under reduced motion: $stillCentre vs $movingCentre",
        )
    }

    @Test
    fun thePressSequence() = PRESS_FRAMES.forEach { millis ->
        captureFrame("pressable-frame-press-${millis.toString().padStart(3, '0')}-light", pressMillis = millis)
    }

    @Test
    fun theReleaseSequence() = RELEASE_FRAMES.forEach { millis ->
        captureFrame(
            "pressable-frame-release-${millis.toString().padStart(3, '0')}-light",
            pressMillis = PRESS_SAMPLE_MILLIS,
            releaseMillis = millis,
        )
    }

    /**
     * One plate of the movement: the paper surface held down for [pressMillis]
     * and, when asked, released for [releaseMillis]. Read the family in order as
     * the contact sheet of a tap; a single state plate cannot show a jump.
     */
    private fun captureFrame(fileName: String, pressMillis: Long, releaseMillis: Long? = null) = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(
                LocalReduceMotion provides false,
                LocalInputModeManager provides FakeInputMode(InputMode.Touch),
            ) {
                LektoTheme {
                    Box(Modifier.size(WASH_WIDTH, WASH_HEIGHT).background(Color.White)) {
                        Pressable(
                            onClick = {},
                            modifier = Modifier
                                .size(WASH_SURFACE_WIDTH, WASH_SURFACE_HEIGHT)
                                .background(MaterialTheme.colorScheme.background)
                                .testTag(WASH_TAG),
                            shape = RoundedCornerShape(0.dp),
                        ) {}
                    }
                }
            }
        }
        onNodeWithTag(WASH_TAG).performTouchInput { down(PRESS_AT) }
        waitForIdle()
        mainClock.advanceTimeBy(pressMillis)
        if (releaseMillis != null) {
            onNodeWithTag(WASH_TAG).performTouchInput { up() }
            mainClock.advanceTimeBy(releaseMillis)
        }
        onNodeWithTag(WASH_TAG).captureRoboImage("$fileName.png")
    }

    private fun golden(name: String, theme: ColorScheme, state: GalleryState) = runComposeUiTest {
        val animated = state == GalleryState.PRESSED || state == GalleryState.RELEASED
        mainClock.autoAdvance = !animated
        val focus = FocusRequester()
        setContent {
            CompositionLocalProvider(
                LocalInputModeManager provides FakeInputMode(
                    if (state == GalleryState.FOCUS) InputMode.Keyboard else InputMode.Touch,
                ),
            ) {
                LektoTheme(theme = theme) { Gallery(state = state, focus = focus) }
            }
        }
        when (state) {
            GalleryState.PRESSED -> {
                pressBoth()
                mainClock.advanceTimeBy(PRESS_SAMPLE_MILLIS)
            }

            GalleryState.RELEASED -> {
                pressBoth()
                mainClock.advanceTimeBy(PRESS_SAMPLE_MILLIS)
                releaseBoth()
                mainClock.advanceTimeBy(RELEASE_SAMPLE_MILLIS)
            }

            GalleryState.FOCUS -> {
                runOnIdle { focus.requestFocus() }
                waitForIdle()
            }

            else -> Unit
        }
        onRoot().captureRoboImage("pressable-${state.fileName}-$name.png")
    }

    private fun ComposeUiTest.pressBoth() {
        onNodeWithTag(FILLED_TAG).performTouchInput { down(pointerId = 0, position = Offset(30f, 30f)) }
        onNodeWithTag(PAPER_TAG).performTouchInput { down(pointerId = 1, position = Offset(150f, 18f)) }
        waitForIdle()
    }

    private fun ComposeUiTest.releaseBoth() {
        onNodeWithTag(FILLED_TAG).performTouchInput { up(pointerId = 0) }
        onNodeWithTag(PAPER_TAG).performTouchInput { up(pointerId = 1) }
    }

    /** One surface of the plate: the filled action's white wash, or the paper's ink wash. */
    @Composable
    private fun Gallery(state: GalleryState, focus: FocusRequester) {
        val theme = MaterialTheme.colorScheme
        val enabled = state != GalleryState.DISABLED
        Box(
            modifier = Modifier.size(GALLERY_WIDTH, GALLERY_HEIGHT)
                .background(theme.background)
                .padding(LektoSpacing.ScreenEdge),
            contentAlignment = Alignment.Center,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows)) {
                FilledAction(
                    onClick = {},
                    enabled = enabled,
                    haptic = false,
                    modifier = Modifier
                        .size(CELL_WIDTH, CELL_HEIGHT)
                        .focusRequester(focus)
                        .testTag(FILLED_TAG),
                ) { Label() }
                OutlinedAction(
                    onClick = {},
                    enabled = enabled,
                    modifier = Modifier
                        .size(CELL_WIDTH, CELL_HEIGHT)
                        .testTag(PAPER_TAG),
                ) { Label() }
            }
        }
    }

    /** A bar where a label would be, in the ink the control hands its content, so no font enters the plate. */
    @Composable
    private fun Label() {
        Box(
            Modifier
                .size(width = LABEL_WIDTH, height = LABEL_HEIGHT)
                .background(LocalContentColor.current, RoundedCornerShape(LABEL_HEIGHT / 2)),
        )
    }

    /**
     * The paper surface pressed at [pressAt] and sampled at 90 ms, or
     * [releaseAfterMillis] after the finger lifts when a release is asked for.
     */
    @Suppress("LongParameterList") // The sample's point, motion policy, two surface answers and release moment.
    private fun washImage(
        pressAt: Offset,
        reduceMotion: Boolean,
        ripple: Boolean = true,
        lift: Boolean = false,
        releaseAfterMillis: Long? = null,
    ): ImageBitmap {
        var image: ImageBitmap? = null
        runComposeUiTest {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(
                    LocalReduceMotion provides reduceMotion,
                    LocalInputModeManager provides FakeInputMode(InputMode.Touch),
                ) {
                    LektoTheme {
                        Box(Modifier.size(WASH_WIDTH, WASH_HEIGHT).background(Color.White)) {
                            Pressable(
                                onClick = {},
                                modifier = Modifier
                                    .size(WASH_SURFACE_WIDTH, WASH_SURFACE_HEIGHT)
                                    .background(MaterialTheme.colorScheme.background)
                                    .testTag(WASH_TAG),
                                shape = RoundedCornerShape(0.dp),
                                ripple = ripple,
                                lift = lift,
                            ) {}
                        }
                    }
                }
            }
            onNodeWithTag(WASH_TAG).performTouchInput { down(pressAt) }
            waitForIdle()
            mainClock.advanceTimeBy(PRESS_SAMPLE_MILLIS)
            if (releaseAfterMillis != null) {
                onNodeWithTag(WASH_TAG).performTouchInput { up() }
                mainClock.advanceTimeBy(releaseAfterMillis)
            }
            image = onNodeWithTag(WASH_TAG).captureToImage()
        }
        return image ?: error("the wash was not captured")
    }

    /** The luminance of the pixel under [at], in the sample surface's own pixels. */
    private fun ImageBitmap.inkLuminance(at: Offset): Float = toPixelMap()[at.x.toInt(), at.y.toInt()].luminance()

    /** The luminance under the middle of the surface, clear of the lift's shadow at its edges. */
    private fun ImageBitmap.centreLuminance(): Float = toPixelMap()[width / 2, height / 2].luminance()

    /**
     * The x the ink is centred on: the wash is a flat disc, so the weight is how
     * far each pixel falls below the paper, and the centroid follows the finger.
     */
    private fun ImageBitmap.inkCentreX(): Float {
        val pixels = toPixelMap()
        var paper = 0f
        for (row in 0 until pixels.height) {
            for (column in 0 until pixels.width) {
                paper = maxOf(paper, pixels[column, row].luminance())
            }
        }
        var weighted = 0f
        var weight = 0f
        for (row in 0 until pixels.height) {
            for (column in 0 until pixels.width) {
                val ink = (paper - pixels[column, row].luminance()).coerceAtLeast(0f)
                weighted += column * ink
                weight += ink
            }
        }
        return if (weight == 0f) 0f else weighted / weight
    }

    /** The five states the plate records. */
    private enum class GalleryState(val fileName: String) {
        REST("rest"),
        PRESSED("pressed-90ms"),
        RELEASED("released"),
        FOCUS("focus"),
        DISABLED("disabled"),
    }

    /**
     * A fixed input mode, so the focus ring is the keyboard's whatever the host
     * last did. [reads] counts how often composition asks for it, which lets a
     * test observe whether a surface recomposed.
     */
    private class FakeInputMode(private val mode: InputMode) : InputModeManager {
        var reads: Int = 0
            private set

        override val inputMode: InputMode
            get() {
                reads++
                return mode
            }

        override fun requestInputMode(inputMode: InputMode): Boolean = true
    }

    private companion object {
        val GALLERY_WIDTH = 260.dp
        val GALLERY_HEIGHT = 210.dp
        val CELL_WIDTH = 180.dp
        val CELL_HEIGHT = 56.dp
        val LABEL_WIDTH = 64.dp
        val LABEL_HEIGHT = 8.dp
        val WASH_WIDTH = 180.dp
        val WASH_HEIGHT = 96.dp
        val WASH_SURFACE_WIDTH = 140.dp
        val WASH_SURFACE_HEIGHT = 48.dp

        /** The moment the pressed golden samples: the press-in has landed, the wash is opening. */
        const val PRESS_SAMPLE_MILLIS = 90L

        /** The moment the released golden samples: the quick clear is under way, the wash still visible. */
        const val RELEASE_SAMPLE_MILLIS = 120L

        /** How long after a release the paint check reads: past the wash's 240 ms release spread. */
        const val RELEASE_CHECK_MILLIS = 300L

        /** A frame step inside the 90 ms press-in, where the scale is still moving. */
        const val PRESS_ANIMATION_STEP_MILLIS = 30L

        /** How far under the paper a sample must fall to count as painted. */
        const val WASH_FLOOR = 0.005f

        /** The press frames, in milliseconds after the finger lands. */
        val PRESS_FRAMES = listOf(0L, 60L, 120L, 240L)

        /** The release frames, in milliseconds after the finger lifts. */
        val RELEASE_FRAMES = listOf(0L, 80L, 160L, 240L)

        /** A point under the wash's origin, clear of the surface's edges at every scale. */
        val PRESS_AT = Offset(20f, 24f)

        const val FILLED_TAG = "gallery-filled"
        const val PAPER_TAG = "gallery-paper"
        const val WASH_TAG = "gallery-wash"

        val papers = listOf("light" to Light, "dark" to Dark, "sepia" to Sepia)
    }
}

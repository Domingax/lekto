package app.lekto.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.lekto.core.MasteryLevel
import app.lekto.reader.toMasteryHex
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoRadii
import app.lekto.ui.handCursor

/**
 * The visual picker beside a level's hex field (ADR-0068; issue #442): a
 * saturation/value field and a hue bar over the pure [MasteryHsv] model, so the
 * two views of a level's colour cannot drift. A change is raised as the opaque
 * `#RRGGBB` the hex field would have produced, as soon as it is made: there is
 * nothing to confirm.
 *
 * The field and the bar are each focusable: the arrows move saturation and value
 * (left/right and up/down) and hue (left/right), so the picker is operable without
 * a pointer. Both announce the level and its current hex to a screen reader.
 */
@Composable
internal fun MasteryColourPicker(
    level: MasteryLevel,
    colour: Color,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val texts = LocalAppTexts.current
    val currentHex = colour.toMasteryHex()
    val fieldDescription = texts.message(
        AppMessage.of(TextKey.MASTERY_COLOURS_PICKER, texts.masteryName(level), currentHex),
    )
    val hueDescription = texts.message(
        AppMessage.of(TextKey.MASTERY_COLOURS_HUE, texts.masteryName(level), currentHex),
    )
    var hsv by remember { mutableStateOf(colour.toMasteryHsv()) }
    // A typed hex repaints the picker; a step the picker itself raised keeps its
    // hue, so dragging value through black and back does not turn the colour red.
    LaunchedEffect(currentHex) {
        if (hsv.toMasteryHex() != currentHex) hsv = colour.toMasteryHsv()
    }
    val onChooseNow by rememberUpdatedState(onChoose)
    fun choose(next: MasteryHsv) {
        hsv = next
        onChooseNow(next.toMasteryHex())
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(PICKER_GAP)) {
        SaturationValueField(level, hsv, fieldDescription) { saturation, value ->
            choose(hsv.copy(saturation = saturation.coerceIn(0f, 1f), value = value.coerceIn(0f, 1f)))
        }
        HueBar(level, hsv, hueDescription) { hue ->
            choose(hsv.copy(hue = hue.coerceIn(0f, 1f) * FULL_TURN))
        }
    }
}

/** The saturation/value field: white to the hue across, black down, with the current choice marked. */
@Composable
private fun SaturationValueField(
    level: MasteryLevel,
    hsv: MasteryHsv,
    description: String,
    onFraction: (saturation: Float, value: Float) -> Unit,
) {
    val hue = MasteryHsv(hsv.hue, SATURATION_PEAK, VALUE_PEAK).toMasteryColour()
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(SV_ASPECT)
            .clip(LektoRadii.Control)
            .border(HAIRLINE_WIDTH, MaterialTheme.colorScheme.outline, LektoRadii.Control)
            .drawBehind {
                drawRect(Brush.horizontalGradient(listOf(Color.White, hue)))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                drawMarker(
                    x = hsv.saturation.coerceIn(0f, 1f) * size.width,
                    y = (1f - hsv.value.coerceIn(0f, 1f)) * size.height,
                    radius = MARKER_RADIUS.toPx(),
                )
            }
            .testTag(masteryColoursPickerTag(level))
            .semantics { contentDescription = description }
            .dragFraction { x, y -> onFraction(x, 1f - y) }
            .focusable()
            .handCursor()
            .onKeyEvent { event ->
                hsv.saturationValueStep(event)?.let { next ->
                    onFraction(next.saturation, next.value)
                    true
                } ?: false
            },
    )
}

/** The hue bar: the rainbow the field is read against, with the current hue marked. */
@Composable
private fun HueBar(level: MasteryLevel, hsv: MasteryHsv, description: String, onHue: (hue: Float) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(HUE_TOUCH_TARGET)
            .testTag(masteryColoursHueTag(level))
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(hsv.hue / FULL_TURN, 0f..1f)
            }
            .dragFraction { x, _ -> onHue(x) }
            .focusable()
            .handCursor()
            .onKeyEvent { event ->
                hsv.hueStep(event)?.let { next ->
                    onHue(next / FULL_TURN)
                    true
                } ?: false
            }
            .drawBehind {
                val barHeight = HUE_BAR_HEIGHT.toPx()
                val top = (size.height - barHeight) / 2f
                drawRoundRect(
                    brush = Brush.horizontalGradient(HUE_SWEEP),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, barHeight),
                    cornerRadius = CornerRadius(barHeight / 2f),
                )
                drawMarker(
                    x = hsv.hue / FULL_TURN * size.width,
                    y = size.height / 2f,
                    radius = barHeight * MARKER_SHARE,
                )
            },
    )
}

/** The white disc with an ink rim that marks a point on either control. */
private fun DrawScope.drawMarker(x: Float, y: Float, radius: Float) {
    drawCircle(Color.White, radius, Offset(x, y))
    drawCircle(Color.Black, radius, Offset(x, y), style = Stroke(MARKER_RIM.toPx()))
}

/** Dragging anywhere on a control reports its fraction, which is what both axes speak. */
private fun Modifier.dragFraction(onFraction: (x: Float, y: Float) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        onFraction(down.position.x / size.width, down.position.y / size.height)
        down.consume()
        var dragging = true
        while (dragging) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            onFraction(change.position.x / size.width, change.position.y / size.height)
            change.consume()
            dragging = change.pressed
        }
    }
}

/** The next saturation/value model an arrow key asks for, or `null` when the key is not the field's. */
private fun MasteryHsv.saturationValueStep(event: KeyEvent): MasteryHsv? {
    if (event.type != KeyEventType.KeyDown) return null
    return when (event.key) {
        Key.DirectionLeft -> copy(saturation = (saturation - SATURATION_STEP).coerceIn(0f, 1f))
        Key.DirectionRight -> copy(saturation = (saturation + SATURATION_STEP).coerceIn(0f, 1f))
        Key.DirectionUp -> copy(value = (value + VALUE_STEP).coerceIn(0f, 1f))
        Key.DirectionDown -> copy(value = (value - VALUE_STEP).coerceIn(0f, 1f))
        else -> null
    }
}

/** The hue in degrees an arrow key asks for, or `null` when the key is not the bar's. */
private fun MasteryHsv.hueStep(event: KeyEvent): Float? {
    if (event.type != KeyEventType.KeyDown) return null
    return when (event.key) {
        Key.DirectionLeft -> (hue - HUE_STEP + FULL_TURN) % FULL_TURN
        Key.DirectionRight -> (hue + HUE_STEP) % FULL_TURN
        else -> null
    }
}

/** The hue bar's seven stops: red through the wheel and back to red. */
private val HUE_SWEEP = listOf(
    Color(0xFFFF0000),
    Color(0xFFFFFF00),
    Color(0xFF00FF00),
    Color(0xFF00FFFF),
    Color(0xFF0000FF),
    Color(0xFFFF00FF),
    Color(0xFFFF0000),
)

/** The saturation/value field's shape: wide enough to aim in, not a letterbox. */
private const val SV_ASPECT = 1.8f

/** The hue bar's drawn stroke inside its touch target. */
private val HUE_BAR_HEIGHT = 10.dp

/** The hue bar's 48 dp touch target, so a thin stroke is still a finger's. */
private val HUE_TOUCH_TARGET = 48.dp

/** The gap between the field and the bar. */
private val PICKER_GAP = 6.dp

/** The control's hairline, the same stroke a field takes. */
private val HAIRLINE_WIDTH = 1.dp

/** The disc that marks a choice, and its rim. */
private val MARKER_RADIUS = 5.dp
private val MARKER_RIM = 2.dp

/** The marker's share of the hue bar's height. */
private const val MARKER_SHARE = 0.8f

/** One hue-arrow step, a twenty-fourth of the wheel. */
private const val HUE_STEP = 15f

/** One saturation or value arrow step, a twentieth of the axis. */
private const val SATURATION_STEP = 0.05f
private const val VALUE_STEP = 0.05f

private const val SATURATION_PEAK = 1f
private const val VALUE_PEAK = 1f
private const val FULL_TURN = 360f

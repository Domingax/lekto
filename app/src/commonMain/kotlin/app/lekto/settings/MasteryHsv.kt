package app.lekto.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.lekto.reader.masteryColourOrNull
import app.lekto.reader.toMasteryHex
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The hue/saturation/value model under the **Mastery colours** picker (ADR-0068;
 * issue #442). The picker moves in hue, saturation and value and the stored
 * contract stays the opaque `#RRGGBB` the hex field speaks, so every colour the
 * picker can produce is one a reader could have typed.
 */
internal data class MasteryHsv(val hue: Float, val saturation: Float, val value: Float)

/** [this] colour as hue in degrees `[0, 360)`, saturation and value in `[0, 1]`. */
internal fun Color.toMasteryHsv(): MasteryHsv {
    val argb = toArgb()
    val red = channel(argb, RED_SHIFT)
    val green = channel(argb, GREEN_SHIFT)
    val blue = channel(argb, BLUE_SHIFT)
    val maximum = maxOf(red, green, blue)
    val minimum = minOf(red, green, blue)
    val delta = maximum - minimum
    val hue = if (delta == 0f) {
        GREY_HUE
    } else {
        val sector = when (maximum) {
            red -> (green - blue) / delta
            green -> (blue - red) / delta + 2f
            else -> (red - green) / delta + 4f
        }
        (sector * HUE_SECTOR % FULL_TURN + FULL_TURN) % FULL_TURN
    }
    return MasteryHsv(
        hue = hue,
        saturation = if (maximum == 0f) 0f else delta / maximum,
        value = maximum,
    )
}

/** The colour this model names, clamped to the cube and always opaque. */
internal fun MasteryHsv.toMasteryColour(): Color {
    val hue = ((hue % FULL_TURN) + FULL_TURN) % FULL_TURN
    val saturation = saturation.coerceIn(0f, 1f)
    val value = value.coerceIn(0f, 1f)
    val chroma = value * saturation
    val sector = hue / HUE_SECTOR
    val second = chroma * (1f - abs(sector % 2f - 1f))
    val (red, green, blue) = when (sector.toInt()) {
        0 -> Triple(chroma, second, 0f)
        1 -> Triple(second, chroma, 0f)
        2 -> Triple(0f, chroma, second)
        SECTOR_THREE -> Triple(0f, second, chroma)
        SECTOR_FOUR -> Triple(second, 0f, chroma)
        else -> Triple(chroma, 0f, second)
    }
    val lift = value - chroma
    return Color(
        red = byte(red + lift),
        green = byte(green + lift),
        blue = byte(blue + lift),
    )
}

/** This model's colour as the opaque uppercase `#RRGGBB` the palette stores. */
internal fun MasteryHsv.toMasteryHex(): String = toMasteryColour().toMasteryHex()

/** The model [input] names under the hex contract, or `null` when it is unreadable. */
internal fun masteryHsvOf(input: String): MasteryHsv? = masteryColourOrNull(input)?.toMasteryHsv()

/** One 8-bit channel of [argb], as a share of full intensity. */
private fun channel(argb: Int, shift: Int): Float = ((argb shr shift) and CHANNEL_MASK) / CHANNEL_MAX

/** [share] as an 8-bit channel, rounded rather than truncated so a round trip finds its colour again. */
private fun byte(share: Float): Int = (share * CHANNEL_MAX).roundToInt().coerceIn(0, CHANNEL_MASK)

/** A grey has no hue; the model reads it as red's, the wheel's own zero. */
private const val GREY_HUE = 0f

private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val BLUE_SHIFT = 0
private const val CHANNEL_MASK = 0xFF
private const val CHANNEL_MAX = 255f
private const val HUE_SECTOR = 60f
private const val FULL_TURN = 360f
private const val SECTOR_THREE = 3
private const val SECTOR_FOUR = 4

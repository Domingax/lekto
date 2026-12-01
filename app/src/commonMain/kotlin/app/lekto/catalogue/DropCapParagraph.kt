package app.lekto.catalogue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.takeOrElse

/** The drop cap's share of the body size: a 2.7 em serif bold initial (docs/design.md §7.9). */
private const val DROP_CAP_SCALE = 2.7f

/** The air between the cap and the two lines that flow beside it. */
private val DROP_CAP_GAP = 8.dp

/** The two lines the cap spans, so the remainder starts under a complete drop. */
private const val DROP_CAP_LINES = 2

/**
 * A synopsis paragraph with a drop cap (issue #363; docs/design.md §7.9): the
 * first **grapheme** in the reading serif at 2.7 em, the first two lines flowing
 * beside it, and the remainder at the paragraph's full measure.
 *
 * Compose has no CSS `::first-letter` and no float, so the split is measured: the
 * prefix is the text a [androidx.compose.ui.text.TextMeasurer] puts on the first
 * two lines of the narrowed column, and the cap is laid out beside it. The whole
 * original string is the paragraph's one accessible description, and the two
 * visual fragments clear their own semantics, so a screen reader hears one
 * paragraph and a future search still sees one string.
 *
 * Only a caller that has a source-supplied synopsis draws this; the page never
 * invents a sentence to fill the cap.
 */
@Composable
internal fun DropCapParagraph(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    if (text.isEmpty()) return
    val cap = remember(text) { firstGrapheme(text) }
    val rest = remember(text, cap) { text.substring(cap.length) }
    val measurer = rememberTextMeasurer()
    val capStyle = remember(style) {
        style.copy(
            fontSize = style.fontSize.takeOrElse { 15.sp } * DROP_CAP_SCALE,
            lineHeight = style.lineHeight.takeOrElse { style.fontSize.takeOrElse { 15.sp } * 1.6f } *
                DROP_CAP_LINES.toFloat(),
            fontWeight = FontWeight.Bold,
        )
    }
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val split = remember(rest, cap, style, capStyle, measurer, maxWidth, density) {
            splitForDropCap(rest, cap, measurer, style, capStyle, maxWidth, density)
        }
        Column(modifier.semantics(mergeDescendants = true) { contentDescription = text }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DROP_CAP_GAP),
                verticalAlignment = Alignment.Top,
            ) {
                Text(cap, style = capStyle, modifier = Modifier.clearAndSetSemantics { })
                if (split.prefix.isNotEmpty()) {
                    Text(split.prefix, style = style, modifier = Modifier.weight(1f).clearAndSetSemantics { })
                }
            }
            if (split.remainder.isNotEmpty()) {
                Text(split.remainder, style = style, modifier = Modifier.clearAndSetSemantics { })
            }
        }
    }
}

/** The two fragments a drop cap splits its paragraph into: the first two lines and what follows. */
private class DropCapSplit(val prefix: String, val remainder: String)

/**
 * Measures the first two lines of [rest] in the column narrowed by [cap]'s own
 * width, so the remainder starts under a complete drop rather than beside a
 * half-filled line.
 */
@Suppress("LongParameterList") // The measurement's inputs are independent; a bag would only rename them.
private fun splitForDropCap(
    rest: String,
    cap: String,
    measurer: TextMeasurer,
    style: TextStyle,
    capStyle: TextStyle,
    maxWidth: Dp,
    density: Density,
): DropCapSplit {
    val capWidth = with(density) { measurer.measure(AnnotatedString(cap), capStyle).size.width.toDp() }
    val lineWidth = (maxWidth - capWidth - DROP_CAP_GAP).coerceAtLeast(1.dp)
    val layout = measurer.measure(
        text = AnnotatedString(rest),
        style = style,
        overflow = TextOverflow.Clip,
        maxLines = DROP_CAP_LINES,
        constraints = Constraints(maxWidth = with(density) { lineWidth.roundToPx() }.coerceAtLeast(1)),
    )
    val end = if (layout.lineCount >= DROP_CAP_LINES) layout.getLineEnd(DROP_CAP_LINES - 1) else rest.length
    val prefix = rest.substring(0, end).trimEnd()
    return DropCapSplit(prefix, rest.substring(prefix.length).trimStart())
}

/**
 * The paragraph's first grapheme cluster: the code point plus the marks a reader
 * sees as part of the same letter — combining marks, variation selectors, a
 * joined emoji, a skin-tone modifier, a flag pair or a keycap. It is deliberately
 * a small common-code approximation of Unicode segmentation, enough that a
 * combining accent or an emoji is never cut in half; a caller with no grapheme at
 * all gets the whole string back.
 */
@Suppress("CyclomaticComplexMethod") // One branch per Unicode continuation class; splitting them hides the sequence.
private fun firstGrapheme(text: String): String {
    if (text.isEmpty()) return ""
    var end = codePointLengthAt(text, 0)
    val first = codePointAt(text, 0)
    if (first in REGIONAL_INDICATORS && end < text.length && codePointAt(text, end) in REGIONAL_INDICATORS) {
        end += codePointLengthAt(text, end)
    }
    while (end < text.length) {
        val point = codePointAt(text, end)
        when {
            point == ZERO_WIDTH_JOINER -> {
                end += codePointLengthAt(text, end)
                if (end < text.length) end += codePointLengthAt(text, end)
            }

            point.isCombining() || point in VARIATION_SELECTORS || point in SKIN_TONES || point in EMOJI_TAGS -> {
                end += codePointLengthAt(text, end)
            }

            else -> break
        }
    }
    return text.substring(0, end)
}

/** The code point at [index], combining a surrogate pair when one is there. */
private fun codePointAt(text: String, index: Int): Int {
    val first = text[index]
    return if (first.isHighSurrogate() && index + 1 < text.length && text[index + 1].isLowSurrogate()) {
        val low = text[index + 1]
        CHARACTER_BASE + ((first.code - HIGH_SURROGATE_BASE) shl SURROGATE_BITS) + (low.code - LOW_SURROGATE_BASE)
    } else {
        first.code
    }
}

/** How many chars the code point at [index] occupies: 2 for a surrogate pair, 1 otherwise. */
private fun codePointLengthAt(text: String, index: Int): Int =
    if (text[index].isHighSurrogate() && index + 1 < text.length && text[index + 1].isLowSurrogate()) 2 else 1

/** Whether [point] is a combining or enclosing mark that belongs to the preceding letter. */
@Suppress("MagicNumber") // The Unicode blocks are the definition; naming each range would add noise, not meaning.
private fun Int.isCombining(): Boolean = this in 0x0300..0x036F ||
    this in 0x1AB0..0x1AFF ||
    this in 0x1DC0..0x1DFF ||
    this in 0x20D0..0x20FF ||
    this in 0xFE20..0xFE2F

/** The zero-width joiner that glues an emoji sequence into one glyph. */
private const val ZERO_WIDTH_JOINER = 0x200D

/** Variation selectors and emoji tag characters are part of the preceding glyph. */
private val VARIATION_SELECTORS = 0xFE00..0xFE0F
private val EMOJI_TAGS = 0xE0020..0xE007F

/** Skin-tone modifiers belong to the emoji they tint. */
private val SKIN_TONES = 0x1F3FB..0x1F3FF

/** A flag is two regional indicators in a row. */
private val REGIONAL_INDICATORS = 0x1F1E6..0x1F1FF

/** The arithmetic that turns a surrogate pair into one code point. */
private const val CHARACTER_BASE = 0x10000
private const val HIGH_SURROGATE_BASE = 0xD800
private const val LOW_SURROGATE_BASE = 0xDC00
private const val SURROGATE_BITS = 10

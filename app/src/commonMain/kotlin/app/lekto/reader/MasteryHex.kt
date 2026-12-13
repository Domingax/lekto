package app.lekto.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * The hex contract of the reader's **Mastery palette** (ADR-0068): a colour is
 * opaque `#RRGGBB`, stored and shown uppercase. Input accepts either case and an
 * optional leading `#`, because a reader pastes what they have; an alpha
 * component or a malformed value is refused, so a typo never saves a colour the
 * reader did not mean.
 */
internal fun masteryHexOrNull(input: String): String? {
    val digits = input.trim().removePrefix("#")
    if (digits.length != HEX_DIGITS || !digits.all(Char::isHexDigit)) return null
    return "#${digits.uppercase()}"
}

/** The colour [input] names under the hex contract, or `null` when it is unreadable. */
internal fun masteryColourOrNull(input: String): Color? {
    val canonical = masteryHexOrNull(input) ?: return null
    return Color(OPAQUE_ALPHA or canonical.drop(1).toLong(HEX_RADIX))
}

/** [this] colour as the opaque uppercase `#RRGGBB` the palette stores. */
internal fun Color.toMasteryHex(): String =
    "#${(toArgb() and RGB_MASK).toString(HEX_RADIX).uppercase().padStart(HEX_DIGITS, '0')}"

/** A stored colour is opaque: its alpha is added here because the document never holds one. */
private const val OPAQUE_ALPHA: Long = 0xFF000000
private const val RGB_MASK: Int = 0xFFFFFF
private const val HEX_DIGITS: Int = 6
private const val HEX_RADIX: Int = 16

private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

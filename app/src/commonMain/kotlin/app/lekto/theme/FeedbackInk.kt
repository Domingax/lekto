package app.lekto.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/**
 * The three shares of a paper's own ink that answer a pointer or a finger
 * (`docs/design.md` §2.3, §8; ADR-0053).
 *
 * [pressAlpha] is the wash a thumb's press opens from the point touched,
 * [hoverAlpha] the lighter hint a pointer leaves while it rests, and
 * [selectedAlpha] the wash the looked-up word keeps. Each paper needs its own
 * share because its ink starts at a different distance from its paper.
 */
data class PaperInk(val pressAlpha: Float, val hoverAlpha: Float, val selectedAlpha: Float) {
    /** The press wash this paper answers with, over its own [ink]. */
    fun press(ink: Color): Color = ink.copy(alpha = pressAlpha)

    /** The resting hover this paper answers with, over its own [ink]. */
    fun hover(ink: Color): Color = ink.copy(alpha = hoverAlpha)

    /** The selected word's wash on this paper, over its own [ink]. */
    fun selected(ink: Color): Color = ink.copy(alpha = selectedAlpha)
}

/**
 * The feedback ink: every paper's press, hover and selected wash, measured
 * rather than guessed (`docs/design.md` §2.3, §8, §9; ADR-0053). It is the one
 * source a press primitive, a sheet's scrim and the reader's selected word read,
 * superseding the single share the app carried before the interaction layer.
 *
 * The legacy `selectionHighlight` helper keeps its fixed 14 % share for the
 * default `ReaderStyles` and the previews that predate the per-paper selected
 * wash; the reader itself moves to this table through `ReaderStyles.of(theme)`
 * (ADR-0053).
 */
object FeedbackInk {

    /** The daylight paper: the lightest pass of its near-black ink. */
    val Light = PaperInk(pressAlpha = 0.10f, hoverAlpha = 0.055f, selectedAlpha = 0.14f)

    /** Rag paper: its warmer ink needs one step more than the daylight paper. */
    val Sepia = PaperInk(pressAlpha = 0.12f, hoverAlpha = 0.06f, selectedAlpha = 0.15f)

    /** Warm night: ink on night reads weaker, so every share is the deepest. */
    val Dark = PaperInk(pressAlpha = 0.14f, hoverAlpha = 0.07f, selectedAlpha = 0.18f)

    /** The share above which the selected word's level stops reading through (§2.3). */
    const val MAXIMUM_SELECTED_ALPHA: Float = 0.24f

    /** The share of white a wash puts over an ink fill, so a filled control still answers. */
    const val ON_INK_ALPHA: Float = 0.28f

    /** White at [ON_INK_ALPHA]: the answer on a filled control or a sheet's scrim. */
    val OnInk: Color = Color.White.copy(alpha = ON_INK_ALPHA)

    /** The feedback ink for [theme]'s paper. */
    fun of(theme: ColorScheme): PaperInk = ofPaper(theme.background)

    /**
     * The feedback ink for [paper]. Sepia is recognised by its own tone; any other
     * dark paper takes [Dark] rather than falling back to the daylight shares,
     * which are measured against a paper it is not.
     */
    internal fun ofPaper(paper: Color): PaperInk = feedbackInkOf(paper)
}

/**
 * The lookup behind [FeedbackInk.ofPaper]. It sits outside the object so
 * [Sepia] names the paper's colour scheme rather than the object's own ink.
 */
private fun feedbackInkOf(paper: Color): PaperInk = when {
    paper == Sepia.background -> FeedbackInk.Sepia
    isDarkPaper(paper) -> FeedbackInk.Dark
    else -> FeedbackInk.Light
}

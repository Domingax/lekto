package app.lekto.reader

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import app.lekto.core.MasteryLevel
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.theme.FeedbackInk
import app.lekto.theme.isDarkPaper
import app.lekto.theme.Sepia as SepiaScheme

/**
 * One paper's measured mastery ramp (`docs/design.md` §2.2, ADR-0036). Four
 * hues keep their meanings; their lightness is chosen against their own paper,
 * because a coloured word is 18 sp of running text and so its bar is WCAG AA,
 * 4.5:1. Level 4 is absent: "known" is normal text.
 */
data class MasteryRamp(val unknown: Color, val recognized: Color, val familiar: Color, val learned: Color)

/**
 * Where the **Mastery palette** in effect comes from (ADR-0068): the ramp a
 * paper should be painted with. A screen asks for the paper it is painting
 * rather than naming the palette, so the app root can put the reader's own
 * colours on top without each screen learning to read a store.
 */
fun interface MasteryPaletteSource {

    /** The ramp [paper] is painted with: the reader's choice where they made one, the default otherwise. */
    fun rampFor(paper: ColorScheme): MasteryRamp
}

/**
 * The **Mastery palette** in effect, provided once at the app root — the
 * counterpart of [app.lekto.text.LocalAppTexts] (ADR-0068). It defaults to the
 * shipped **Default ramp**s, so a tree composed without a provider (a preview,
 * a test) still paints every paper as Lekto ships it.
 */
val LocalMasteryPalette = staticCompositionLocalOf<MasteryPaletteSource> {
    MasteryPaletteSource { paper -> MasteryPalette.of(paper) }
}

/**
 * The mastery palette: one measured ramp per paper, and the lookup from the
 * active **App theme** to it (`docs/design.md` §2.2; ADR-0036).
 */
object MasteryPalette {
    /**
     * The daylight paper's ramp: blue unknown, gold recognized, red familiar and
     * green learned, each at or above 4.5:1 on `#FAF7F2` and at least 1.25:1 from
     * every other level.
     */
    val Light = MasteryRamp(
        unknown = Color(0xFF09347C),
        recognized = Color(0xFF8A6D00),
        familiar = Color(0xFF941818),
        learned = Color(0xFF006B3C),
    )

    /**
     * Warm night: the same meanings, lifted until they read on near-black and
     * spread so no two levels are the same blot.
     */
    val Dark = MasteryRamp(
        unknown = Color(0xFF2B7FFF),
        recognized = Color(0xFFE0AB00),
        familiar = Color(0xFFFF6D60),
        learned = Color(0xFF73E19A),
    )

    /**
     * Rag paper: the same four meanings, tuned to `#F6ECD8` so each level clears
     * both the paper bar and the pair bar. Its warmer ink leaves less room than
     * the daylight paper's, so this ramp is the tightest of the three.
     */
    val Sepia = MasteryRamp(
        unknown = Color(0xFF092D6B),
        recognized = Color(0xFF826600),
        familiar = Color(0xFF871616),
        learned = Color(0xFF006538),
    )

    /** The ramp for [theme]'s paper. */
    fun of(theme: ColorScheme): MasteryRamp = ofPaper(theme.background)

    /**
     * The ramp in effect for [theme]'s paper (CONTEXT.md, "Mastery palette";
     * ADR-0068): the reader's own colour for each level they chose on that
     * paper, and the paper's **Default ramp** for the rest. A stored value this
     * build cannot read falls back for its level alone, so one bad value never
     * costs the other three their colours.
     */
    fun of(theme: ColorScheme, choices: MasteryPaletteChoices): MasteryRamp {
        val paper = paperOf(theme.background)
        return ofPaper(theme.background).withChoices(paper, choices)
    }

    /**
     * The ramp for [paper]. Sepia is recognised by its own tone; any other dark
     * paper takes [Dark] rather than silently falling back to the daylight hues,
     * which are the ones that fail on a dark background.
     */
    internal fun ofPaper(paper: Color): MasteryRamp = when (paperOf(paper)) {
        AppTheme.SEPIA -> Sepia
        AppTheme.DARK -> Dark
        AppTheme.LIGHT, AppTheme.SYSTEM -> Light
    }

    /** The **App theme** whose paper is [paper], so a choice is looked up on the right one. */
    internal fun paperOf(paper: Color): AppTheme = when {
        paper == SepiaScheme.background -> AppTheme.SEPIA
        isDarkPaper(paper) -> AppTheme.DARK
        else -> AppTheme.LIGHT
    }
}

/** This ramp with [paper]'s chosen levels replaced; every other level keeps its shipped hue. */
private fun MasteryRamp.withChoices(paper: AppTheme, choices: MasteryPaletteChoices): MasteryRamp = MasteryRamp(
    unknown = choices.colourOf(paper, MasteryLevel.UNKNOWN).chosenOr(unknown),
    recognized = choices.colourOf(paper, MasteryLevel.RECOGNIZED).chosenOr(recognized),
    familiar = choices.colourOf(paper, MasteryLevel.FAMILIAR).chosenOr(familiar),
    learned = choices.colourOf(paper, MasteryLevel.LEARNED).chosenOr(learned),
)

/** The colour [this] value names, or [fallback] when it is absent or unreadable. */
private fun String?.chosenOr(fallback: Color): Color = this?.toColourOrNull() ?: fallback

/** The six hex digits of a stored `#RRGGBB`, accepting either case and an optional hash. */
private fun String.toColourOrNull(): Color? {
    val digits = removePrefix("#")
    if (digits.length != HEX_DIGITS || !digits.all { digit -> digit.isHexDigit() }) return null
    return Color(OPAQUE_ALPHA or digits.toLong(HEX_RADIX))
}

private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

/** A stored colour is opaque: its alpha is added here because the document never holds one. */
private const val OPAQUE_ALPHA: Long = 0xFF000000
private const val HEX_DIGITS: Int = 6
private const val HEX_RADIX: Int = 16

/**
 * The wash the tapped word carries while its lookup panel is open — the
 * `WordToken` `selected` state of the UX spec. It is the daylight paper's own
 * measured share ([FeedbackInk.Light]), so the legacy default and the reader's
 * per-paper wash cannot drift apart; the reader itself reads
 * `FeedbackInk.of(theme)` (`docs/design.md` §2.3).
 */
fun selectionHighlight(ink: Color): Color = FeedbackInk.Light.selected(ink)

/** The colour a word at [level] is painted with; `Unspecified` means normal text. */
fun MasteryLevel.readerColor(ramp: MasteryRamp): Color = when (this) {
    MasteryLevel.UNKNOWN -> ramp.unknown
    MasteryLevel.RECOGNIZED -> ramp.recognized
    MasteryLevel.FAMILIAR -> ramp.familiar
    MasteryLevel.LEARNED -> ramp.learned
    MasteryLevel.KNOWN -> Color.Unspecified
}

/**
 * [readerColor], or [normal] when the level has no colour of its own — the
 * single place "a known word is normal text" is expressed, so the renderer and
 * the golden preview cannot drift apart.
 */
fun MasteryLevel.readerColorOr(normal: Color, ramp: MasteryRamp): Color =
    readerColor(ramp).takeIf { colour -> colour != Color.Unspecified } ?: normal

/**
 * The non-colour indicator for [this] level, for colour-blind readers (UX spec
 * §Accessibility). Compose's [TextDecoration] offers only none/underline/
 * line-through, so the spike uses a single underline: highlighted words carry
 * one, known words do not. A distinct shape per level needs a custom
 * `TextDecoration` renderer and is recorded as follow-up in the spike report.
 */
fun MasteryLevel.readerDecoration(): TextDecoration = if (highlighted) TextDecoration.Underline else TextDecoration.None

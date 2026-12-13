package app.lekto.reader

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import app.lekto.core.MasteryLevel
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.theme.Dark
import app.lekto.theme.FeedbackInk
import app.lekto.theme.Light
import app.lekto.theme.Sepia
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

/** The AA bar a coloured word clears against its own paper (`docs/design.md` §2.2). */
private const val MINIMUM_PAPER_CONTRAST: Float = 4.5f

/** The bar any two levels clear against each other (`docs/design.md` §2.2). */
private const val MINIMUM_PAIR_CONTRAST: Float = 1.25f

/**
 * The bar a coloured level clears over its selected wash (`docs/design.md` §2.3):
 * the tint sits behind the word, so the level must still read through it; the
 * 4.5:1 rule above is measured against the paper itself, and the 24 % ceiling is
 * where this one starts to fail.
 */
private const val MINIMUM_TINTED_CONTRAST: Float = 3f

/**
 * The one rule the mastery palette cannot break (`docs/design.md` §2.2,
 * ADR-0036): a coloured word is 18 sp of running text, so every hue is at least
 * 4.5:1 against its own paper. A second rule is the reader's actual comparison:
 * any two levels must differ from each other, because a page puts any two words
 * side by side, not only the neighbours of the scale. The feedback layer adds a
 * third: the selected wash and the pointer's hover must not swallow the hue or
 * the interface ink that sits on them (§2.3, §8). Measured tests, not comments,
 * because the delivered palette failed three of its four levels and no golden can
 * tell a readable hue from a pretty one.
 */
@Suppress("MagicNumber") // The bars and WCAG's luminance offsets are the rule's own constants.
class MasteryPaletteContrastTest {

    private data class Paper(val name: String, val theme: ColorScheme)

    private val papers = listOf(
        Paper("Light", Light),
        Paper("Dark", Dark),
        Paper("Sepia", Sepia),
    )

    @Test
    fun everyHighlightedLevelMeetsAaAgainstItsOwnPaper() {
        forEachPaper { paper, ramp ->
            highlightedLevels().forEach { level ->
                val ratio = contrast(level.readerColor(ramp), paper.theme.background)
                assertTrue(
                    ratio >= MINIMUM_PAPER_CONTRAST,
                    "${paper.name} ${level.name}: $ratio:1 against ${paper.theme.background}",
                )
            }
        }
    }

    @Test
    fun everyPairOfLevelsMeetsTheMinimum() {
        forEachPaper { paper, ramp ->
            // A page can show any two levels together, not only the neighbours of the scale.
            highlightedLevels().forEachIndexed { index, lower ->
                highlightedLevels().drop(index + 1).forEach { higher ->
                    val ratio = contrast(lower.readerColor(ramp), higher.readerColor(ramp))
                    assertTrue(
                        ratio >= MINIMUM_PAIR_CONTRAST,
                        "${paper.name} ${lower.name}/${higher.name}: $ratio:1 against each other",
                    )
                }
            }
        }
    }

    @Test
    fun knownStaysColourlessOnEveryPaper() {
        forEachPaper { paper, ramp ->
            assertTrue(
                MasteryLevel.KNOWN.readerColor(ramp) == Color.Unspecified,
                "${paper.name} paints a known word",
            )
        }
    }

    /**
     * The reader's own colour is exempt (ADR-0068): none of the bars above reads
     * it. They measure [MasteryPalette.of] with no choices, so a deliberately
     * unreadable choice may fail a bar without ever changing the ramp the bars
     * answer for — the exemption cannot quietly become a regression of the
     * shipped **Default ramp**.
     */
    @Test
    fun aReaderOverrideNeverEntersTheMeasuredRamp() {
        val override = MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#FFFFFF")

        val chosen = MasteryPalette.of(Light, override).unknown

        assertTrue(
            contrast(chosen, Light.background) < MINIMUM_PAPER_CONTRAST,
            "the reader's white should fail this paper's bar, so the test is meaningful",
        )
        assertTrue(
            contrast(MasteryPalette.of(Light).unknown, Light.background) >= MINIMUM_PAPER_CONTRAST,
            "the shipped Light ramp stays measured whatever a reader chose",
        )
    }

    @Test
    fun everyColouredLevelStillReadsThroughEveryFeedbackWash() {
        forEachPaper { paper, ramp ->
            washes(paper).forEach { (name, washedPaper) ->
                highlightedLevels().forEach { level ->
                    val ratio = contrast(level.readerColor(ramp), washedPaper)
                    assertTrue(
                        ratio >= MINIMUM_TINTED_CONTRAST,
                        "${paper.name} ${level.name}: $ratio:1 over the $name wash",
                    )
                }
            }
        }
    }

    @Test
    fun interfaceInkClearsItsBarOverEveryFeedbackWash() {
        forEachPaper { paper, _ ->
            washes(paper).forEach { (name, washedPaper) ->
                val ratio = contrast(paper.theme.onBackground, washedPaper)
                assertTrue(
                    ratio >= MINIMUM_PAPER_CONTRAST,
                    "${paper.name} ink over the $name wash: $ratio:1",
                )
            }
        }
    }

    @Test
    fun theSelectedWashStaysUnderTheCeiling() {
        forEachPaper { paper, _ ->
            val selected = FeedbackInk.of(paper.theme).selectedAlpha
            assertTrue(
                selected <= FeedbackInk.MAXIMUM_SELECTED_ALPHA,
                "${paper.name}'s selected wash is $selected, above the ${FeedbackInk.MAXIMUM_SELECTED_ALPHA} ceiling",
            )
        }
    }

    /** Each of a paper's three washes composited over its paper, named as the design names them. */
    private fun washes(paper: Paper): List<Pair<String, Color>> {
        val ink = FeedbackInk.of(paper.theme)
        return listOf(
            "press" to ink.press(paper.theme.onBackground),
            "hover" to ink.hover(paper.theme.onBackground),
            "selected" to ink.selected(paper.theme.onBackground),
        ).map { (name, wash) -> name to wash.compositeOver(paper.theme.background) }
    }

    private fun highlightedLevels(): List<MasteryLevel> = MasteryLevel.entries.filter { level -> level.highlighted }

    private fun forEachPaper(assertion: (Paper, MasteryRamp) -> Unit) {
        papers.forEach { paper -> assertion(paper, MasteryPalette.of(paper.theme)) }
    }

    /** WCAG 2.1's relative-luminance contrast ratio. */
    private fun contrast(a: Color, b: Color): Float {
        val first = a.luminance()
        val second = b.luminance()
        return (max(first, second) + 0.05f) / (min(first, second) + 0.05f)
    }
}

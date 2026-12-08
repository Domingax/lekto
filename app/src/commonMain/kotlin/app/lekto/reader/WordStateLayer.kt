package app.lekto.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import app.lekto.core.text.WordToken
import app.lekto.theme.FeedbackInk
import app.lekto.theme.LektoMotion
import app.lekto.theme.LocalReduceMotion

/** The test tag on the word's state layer while it is drawn, so a UI test can see the press answer. */
internal const val READER_WORD_PRESS_TAG = "reader-word-press"

/** The ring around the touched word (`docs/design.md` §2.3). */
internal val WORD_RING_WIDTH = 2.dp

/** The touched word's answer at one moment: which word, in which press ink, faded to [alpha]. */
internal data class WordPress(val word: WordToken, val ink: Color, val alpha: Float)

/**
 * What the page's tap seam hands the state layer: [onPress] takes the finger's
 * position on the down and `null` on the release or cancel, and [press] is the
 * word to draw right now, or `null` when no wash is showing.
 */
@Stable
internal class WordPressInput(val onPress: State<(Offset?) -> Unit>, val press: WordPress?)

/**
 * Follows the finger on [pageTap]'s page: a down on a word opens its press ink
 * over 140 ms, and a release, a drag or a cancelled gesture fades it out. The
 * word stays drawn while it fades, so the answer leaves rather than snaps, and a
 * page turn ([pageStart] changes) starts the new page clean.
 *
 * [enabled] is the page's own rule — a panel above the page owns the surface —
 * and [liftPx] reports how far a lookup has raised the text, so the word is found
 * where it is drawn, not where it was paginated (issue #338).
 */
@Composable
internal fun rememberWordPress(
    pageTap: PageTap,
    pageStart: Int,
    enabled: Boolean,
    liftPx: () -> Float,
): WordPressInput {
    val reduceMotion = LocalReduceMotion.current
    val scheme = MaterialTheme.colorScheme
    val pressInk = remember(scheme) { FeedbackInk.of(scheme).press(scheme.onBackground) }
    var pressedWord by remember { mutableStateOf<WordToken?>(null) }
    var drawnWord by remember { mutableStateOf<WordToken?>(null) }
    val alpha by animateFloatAsState(
        targetValue = if (pressedWord != null) 1f else 0f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = LektoMotion.Word.durationMillis, easing = LektoMotion.Word.easing)
        },
        finishedListener = { value -> if (value == 0f) drawnWord = null },
        label = "word press",
    )
    // A page turn takes any wash with the old page.
    LaunchedEffect(pageStart) {
        pressedWord = null
        drawnWord = null
    }
    val onPress = rememberUpdatedState<(Offset?) -> Unit> { position ->
        val word = if (enabled && position != null) {
            // The text is lifted with the page, so the finger's coordinates are
            // that much lower than the word's.
            pageTap.wordUnder(Offset(position.x, position.y + liftPx()))
        } else {
            null
        }
        pressedWord = word
        if (word != null) drawnWord = word
    }
    val word = drawnWord
    return WordPressInput(onPress = onPress, press = word?.let { WordPress(it, pressInk, alpha) })
}

/**
 * The touched word's state layer, drawn **behind** the text (`docs/design.md`
 * §2.3; ADR-0053): the press ink over the word's own path and a [WORD_RING_WIDTH]
 * ring of the same ink, so the target reads as the word rather than the line.
 *
 * It is drawn from the page's measured [layout] rather than by re-annotating the
 * page: a word's span would rebuild the `AnnotatedString` and could repaginate,
 * while a path over the same glyphs cannot move a line. The layer sits in the
 * text's plane, so the page's lift carries it with the words (issue #338).
 *
 * A range that no longer fits the layout — the page turned out from under a
 * fading wash — draws nothing rather than reading past it.
 */
@Composable
internal fun WordStateLayer(layout: TextLayoutResult, press: WordPress, modifier: Modifier = Modifier) {
    if (press.alpha <= 0f || press.word.end > layout.layoutInput.text.length) return
    Canvas(modifier.fillMaxSize().testTag(READER_WORD_PRESS_TAG)) {
        val wash = press.ink.copy(alpha = press.ink.alpha * press.alpha)
        val path = layout.getPathForRange(press.word.start, press.word.end)
        // The layout's path is unstretched; the page draws a justified line with
        // the spare width in its spaces, so the word's glyphs sit that much right.
        val shift = justifiedShift(layout, press.word)
        withTransform({ translate(left = shift, top = 0f) }) {
            drawPath(path, wash)
            // A stroke straddles its path, so the doubled width leaves the ring's
            // 2 dp outside the word's own box, the way the design's spread does.
            drawPath(path, wash, style = Stroke(width = WORD_RING_WIDTH.toPx() * 2f))
        }
    }
}

package app.lekto.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import app.lekto.core.text.WordToken
import app.lekto.core.text.contextSentence

/**
 * A phrase the reader selected while reading: the [text] the user sees, its
 * [range] into the chapter text — so the panel and the reading position both use
 * the chapter's coordinates rather than the page's — and the [sentence] that
 * contains it, so a provider call can send the phrase in context (issue #89).
 * Like [WordToken], the range is half-open: `range.last` is the offset just past
 * the last character.
 */
data class PhraseSelection(val text: String, val range: IntRange, val sentence: String? = null)

/**
 * The page-local range covering the words from [anchor] to [current] inclusive
 * (in either order): from the earlier word's start to the later word's end, the
 * same half-open convention [WordToken] uses.
 */
internal fun phraseRangeAt(words: List<WordToken>, anchor: Int, current: Int): IntRange {
    val first = minOf(anchor, current)
    val last = maxOf(anchor, current)
    return words[first].start..words[last].end
}

/**
 * The index of the word under [position], or `null` when the position is not on
 * a word. With [snapToNearest] a position in the whitespace before or between
 * words resolves to the nearest word instead — when selecting a phrase, pressing
 * the gap beside a word should pick that word up, whereas a plain tap on the gap
 * must stay a page turn ([wordAt] keeps the strict resolution).
 *
 * The hit is the word whose **drawn glyphs** contain the point. Neither the
 * character offset `getOffsetForPosition` returns nor [TextLayoutResult]'s boxes
 * can be used raw: both describe the line *before* justification, while the page
 * draws it stretched to the margin. A word's drawn box is its layout box shifted
 * right by the extra spacing before it — the shift grows toward the line's right
 * edge, which is why a tap on a word's right side used to find the next word.
 * Only a point over the word itself opens it.
 */
@Suppress("ReturnCount", "LongParameterList") // Two resolution paths; the page's geometry travels together.
internal fun wordIndexAt(
    position: Offset,
    marginPx: Int,
    words: List<WordToken>,
    layout: TextLayoutResult?,
    snapToNearest: Boolean = false,
): Int? {
    val local = Offset(position.x - marginPx, position.y)
    if (layout == null) return null
    if (local.x !in 0f..layout.size.width.toFloat() || local.y !in 0f..layout.size.height.toFloat()) return null
    val line = layout.getLineForVerticalPosition(local.y)
    val placement = LinePlacement.of(layout, line)
    val exact = words.withIndex().firstOrNull { (_, word) -> placement.contains(layout, word, local) }
    if (exact != null || !snapToNearest) return exact?.index
    return nearestWord(layout, words, local)
}

/**
 * Where one line's words are **drawn**. A justified line's spare width is spread
 * across its spaces, but [TextLayoutResult] reports the positions it would have
 * without that spread; [extraPerSpace] is the share one space takes, so a word's
 * drawn box is its layout box moved by the spaces before it.
 */
@Suppress("LongParameterList") // The line's range, bounds, text and justification are the row's own numbers.
private class LinePlacement(
    private val lineStart: Int,
    private val lineEnd: Int,
    private val top: Float,
    private val bottom: Float,
    private val text: String,
    private val extraPerSpace: Float,
) {
    /** Whether [point] is over [word]'s drawn box on this line. */
    @Suppress("ReturnCount") // The two misses (off the line, off the word) and the hit.
    fun contains(layout: TextLayoutResult, word: WordToken, point: Offset): Boolean {
        if (point.y < top || point.y >= bottom) return false
        val bounds = boundsOf(layout, word) ?: return false
        return point.x >= bounds.first && point.x < bounds.second
    }

    /** How far [x] is from [word]'s drawn box, for snapping to the nearest word. */
    fun distanceTo(layout: TextLayoutResult, word: WordToken, x: Float): Float {
        val bounds = boundsOf(layout, word) ?: return Float.MAX_VALUE
        return when {
            x < bounds.first -> bounds.first - x
            x > bounds.second -> x - bounds.second
            else -> 0f
        }
    }

    /** The horizontal shift justification adds before [offset]'s drawn glyphs. */
    fun shiftBefore(offset: Int): Float = extraPerSpace * spacesBefore(offset)

    private fun spacesBefore(offset: Int): Int {
        var spaces = 0
        for (index in lineStart until minOf(offset, lineEnd)) if (text[index].isWhitespace()) spaces++
        return spaces
    }

    /** [word]'s drawn left and right on this line, or `null` when it does not reach the line. */
    private fun boundsOf(layout: TextLayoutResult, word: WordToken): Pair<Float, Float>? {
        val from = maxOf(word.start, lineStart)
        val to = minOf(word.end, lineEnd)
        if (from >= to) return null
        val first = layout.getBoundingBox(from)
        val last = layout.getBoundingBox(to - 1)
        val shift = shiftBefore(from)
        return (minOf(first.left, last.left) + shift) to (maxOf(first.right, last.right) + shift)
    }

    companion object {
        fun of(layout: TextLayoutResult, line: Int): LinePlacement {
            val start = layout.getLineStart(line)
            val end = layout.getLineEnd(line)
            val text = layout.layoutInput.text.text
            var lastContent = end - 1
            while (lastContent >= start && text[lastContent].isWhitespace()) lastContent--
            val lineRight = layout.getLineRight(line)
            val naturalRight = if (lastContent >= start) layout.getBoundingBox(lastContent).right else lineRight
            var spaces = 0
            for (index in start..lastContent) if (text[index].isWhitespace()) spaces++
            val lineStartsLeftToRight = layout.getParagraphDirection(start) == ResolvedTextDirection.Ltr
            val slack = lineRight - naturalRight
            val extra = if (lineStartsLeftToRight && spaces > 0 && slack > 0f) slack / spaces else 0f
            return LinePlacement(start, end, layout.getLineTop(line), layout.getLineBottom(line), text, extra)
        }
    }
}

/** The horizontal shift justification adds before [word]'s drawn glyphs; zero on a ragged line. */
internal fun justifiedShift(layout: TextLayoutResult, word: WordToken): Float =
    LinePlacement.of(layout, layout.getLineForOffset(word.start)).shiftBefore(word.start)

/**
 * The word to snap to for a phrase selection: the nearest on the line under
 * [point], or, when that line holds no word (the blank line a page can open
 * with), the nearest on the closest line that does.
 */
private fun nearestWord(layout: TextLayoutResult, words: List<WordToken>, point: Offset): Int? {
    val line = layout.getLineForVerticalPosition(point.y)
    val snapLine = if (words.any { word -> word.intersectsLine(layout, line) }) {
        line
    } else {
        nearestLineWithWords(layout, words, point.y) ?: return null
    }
    val placement = LinePlacement.of(layout, snapLine)
    return words.withIndex()
        .filter { (_, word) -> word.intersectsLine(layout, snapLine) }
        .minByOrNull { (_, word) -> placement.distanceTo(layout, word, point.x) }
        ?.index
}

/** The line closest to [y] that holds at least one word, or `null` when the page has none. */
private fun nearestLineWithWords(layout: TextLayoutResult, words: List<WordToken>, y: Float): Int? =
    (0 until layout.lineCount)
        .filter { line -> words.any { word -> word.intersectsLine(layout, line) } }
        .minByOrNull { line ->
            val top = layout.getLineTop(line)
            val bottom = layout.getLineBottom(line)
            when {
                y < top -> top - y
                y > bottom -> y - bottom
                else -> 0f
            }
        }

/** Whether any part of [word] falls on [line]. */
private fun WordToken.intersectsLine(layout: TextLayoutResult, line: Int): Boolean {
    val start = layout.getLineStart(line)
    val end = layout.getLineEnd(line)
    return this.start < end && this.end > start
}

/**
 * The range the page washes, in the page's own coordinates: the live drag already
 * is, while the committed selection sits in the chapter's and is moved onto the
 * page by [pageStart] (issue #244). A committed range from another page lands
 * outside it, so no word matches.
 */
internal fun washedRange(drag: IntRange?, committed: IntRange?, pageStart: Int): IntRange? =
    drag ?: committed?.shiftedBy(-pageStart)

/** The same range, moved [offset] characters along the text. */
private fun IntRange.shiftedBy(offset: Int): IntRange = (first + offset)..(last + offset)

/** Lifts a page-local [range] to the chapter coordinates and cuts the phrase [chapter] holds there. */
internal fun phraseInChapter(chapter: String, pageStart: Int, range: IntRange): PhraseSelection {
    val lifted = range.shiftedBy(pageStart)
    return PhraseSelection(
        text = chapter.substring(lifted.first, lifted.last),
        range = lifted,
        sentence = contextSentence(chapter, lifted.first, lifted.last),
    )
}

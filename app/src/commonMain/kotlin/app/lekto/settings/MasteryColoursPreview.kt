package app.lekto.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import app.lekto.core.MasteryLevel
import app.lekto.reader.MasteryRamp
import app.lekto.text.AppTexts
import app.lekto.text.TextKey

/**
 * The sample sentence, with each placeholder painted as the level it stands for:
 * the four highlighted levels take the resolved [ramp], and the known word takes
 * the paper's normal [ink]. The mapping is structural, so the sentence can read in
 * any **App language** without the words losing their levels.
 */
internal fun masteryPreviewSentence(texts: AppTexts, ramp: MasteryRamp, ink: Color): AnnotatedString {
    val template = texts[TextKey.MASTERY_PREVIEW_SENTENCE]
    val words = MasteryLevel.entries.map { level -> texts.masterySampleWord(level) }
    val colours = with(ramp) { listOf(unknown, recognized, familiar, learned, ink) }
    return buildAnnotatedString {
        var cursor = 0
        PLACEHOLDER.findAll(template).forEach { match ->
            append(template.substring(cursor, match.range.first))
            val level = match.groupValues[1].toInt()
            pushStyle(
                SpanStyle(
                    color = colours[level],
                    textDecoration = if (MasteryLevel.entries[level].highlighted) {
                        TextDecoration.Underline
                    } else {
                        TextDecoration.None
                    },
                ),
            )
            append(words[level])
            pop()
            cursor = match.range.last + 1
        }
        append(template.substring(cursor))
    }
}

/** A placeholder in the sample sentence, `{0}` through `{4}`. */
private val PLACEHOLDER = Regex("""\{(\d)}""")

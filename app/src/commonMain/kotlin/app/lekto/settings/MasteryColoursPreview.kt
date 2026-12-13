package app.lekto.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import app.lekto.core.MasteryLevel
import app.lekto.reader.MasteryRamp
import app.lekto.reader.readerColorOr
import app.lekto.reader.readerDecoration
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
    return buildAnnotatedString {
        var cursor = 0
        PLACEHOLDER.findAll(template).forEach { match ->
            append(template.substring(cursor, match.range.first))
            val level = PLACEHOLDER_LEVELS.getValue(match.groupValues[1])
            pushStyle(
                SpanStyle(
                    color = level.readerColorOr(ink, ramp),
                    textDecoration = level.readerDecoration(),
                ),
            )
            append(texts.masterySampleWord(level))
            pop()
            cursor = match.range.last + 1
        }
        append(template.substring(cursor))
    }
}

/** The level each placeholder stands for, so its word, level and colour cannot drift apart. */
private val PLACEHOLDER_LEVELS: Map<String, MasteryLevel> = mapOf(
    "0" to MasteryLevel.UNKNOWN,
    "1" to MasteryLevel.RECOGNIZED,
    "2" to MasteryLevel.FAMILIAR,
    "3" to MasteryLevel.LEARNED,
    "4" to MasteryLevel.KNOWN,
)

/**
 * A placeholder in the sample sentence, `{0}` through `{4}`. Both braces are
 * escaped: Android's ICU engine rejects a bare closing brace that the desktop
 * JVM's pattern compiler happens to tolerate.
 */
private val PLACEHOLDER = Regex("""\{(\d)\}""")

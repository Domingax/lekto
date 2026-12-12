package app.lekto.translation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lekto.core.offline.TranslationEngine
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.theme.PanelSentence
import app.lekto.ui.LookupHeader
import app.lekto.ui.OutlinedAction
import app.lekto.ui.PanelCloseButton
import app.lekto.ui.TextAction
import app.lekto.ui.icons.Info
import app.lekto.ui.icons.LektoIcons

/** The test tag on the header, so a test can read the phrase or the sentence shown. */
internal const val PHRASE_HEADER_TAG: String = "phrase-lookup-header"

/** The test tag on the offline header's explanation toggle, and on the dialog it opens. */
internal const val PHRASE_SENTENCE_INFO_TAG: String = "phrase-lookup-sentence-info"
internal const val PHRASE_SENTENCE_INFO_CLOSE_TAG: String = "phrase-lookup-sentence-info-close"

/** A sentence and the span of it the reader selected, ready to be drawn with that span in bold. */
internal data class AnnotatedSentence(val text: String, val boldRange: IntRange?)

/**
 * Finds [selection] inside [text] — the quoted sentence as the header displays it
 * — so the selected part can be drawn in bold (issue #377). A missing or blank
 * selection has no bold span; the sentence still shows as sent.
 */
internal fun annotatedSentence(text: String, selection: String): AnnotatedSentence {
    val start = if (selection.isBlank()) NO_SELECTION else text.indexOf(selection)
    return AnnotatedSentence(
        text = text,
        boldRange = if (start < 0) null else start until start + selection.length,
    )
}

/** The sentinel the annotation uses when nothing was selected. */
private const val NO_SELECTION = -1

/**
 * The header (issues #87, #377; docs/design.md §3, §7.3): the phrase in the serif
 * with the close icon, or — when the **Offline translator** answers — the whole
 * sentence that was sent in [PanelSentence]'s smaller normal-weight serif, with
 * the selected part in bold and an information icon that opens why the sentence is
 * shown. A provider keeps the phrase and offers no explanation. A long line wraps
 * instead of clipping.
 */
@Composable
internal fun PhraseHeader(phrase: String, sentence: String?, engine: TranslationEngine?, onDismiss: () -> Unit) {
    val showingSentence = engine == TranslationEngine.OFFLINE &&
        !sentence.isNullOrBlank() && sentence != phrase
    LookupHeader {
        Column(
            Modifier.weight(1f).padding(bottom = LektoSpacing.BetweenRelatedLines),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
        ) {
            if (showingSentence) {
                SentenceHeader(phrase, sentence)
            } else {
                PhraseTitle(phrase)
            }
        }
        PanelCloseButton(onDismiss = onDismiss, tag = PHRASE_CLOSE_TAG)
    }
}

/** The offline header: the sentence as sent, its selection bold, and an info icon that explains it. */
@Composable
private fun SentenceHeader(phrase: String, sentence: String) {
    val texts = LocalAppTexts.current
    var explaining by remember(phrase, sentence) { mutableStateOf(false) }
    val quoted = texts.message(AppMessage.of(TextKey.QUOTED_PHRASE, sentence))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
    ) {
        Text(
            text = annotatedSentence(quoted, phrase).asComposeString(),
            style = PanelSentence,
            modifier = Modifier.weight(1f).testTag(PHRASE_HEADER_TAG),
        )
        SentenceInfoAction(onClick = { explaining = true })
    }
    if (explaining) SentenceExplanationDialog(onDismiss = { explaining = false })
}

/** The quiet info icon that trails the sentence and explains why the whole of it shows. */
@Composable
private fun SentenceInfoAction(onClick: () -> Unit) {
    TextAction(
        onClick = onClick,
        modifier = Modifier.testTag(PHRASE_SENTENCE_INFO_TAG),
        onClickLabel = LocalAppTexts.current[TextKey.PHRASE_SENTENCE_INFO],
    ) {
        Icon(
            imageVector = LektoIcons.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** The one paragraph behind the info icon, with its single way out. */
@Composable
private fun SentenceExplanationDialog(onDismiss: () -> Unit) {
    val texts = LocalAppTexts.current
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(texts[TextKey.WHOLE_SENTENCE_EXPLANATION]) },
        confirmButton = {
            OutlinedAction(
                onClick = onDismiss,
                modifier = Modifier.testTag(PHRASE_SENTENCE_INFO_CLOSE_TAG),
            ) {
                Text(texts[TextKey.CLOSE])
            }
        },
    )
}

/** The phrase as the reader selected it, in the larger serif the panel has always used. */
@Composable
private fun PhraseTitle(phrase: String) {
    Text(
        text = LocalAppTexts.current.message(AppMessage.of(TextKey.QUOTED_PHRASE, phrase)),
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.testTag(PHRASE_HEADER_TAG),
    )
}

/** The header's text with its selected span drawn in bold, and nothing else restyled. */
internal fun AnnotatedSentence.asComposeString(): AnnotatedString = buildAnnotatedString {
    append(text)
    boldRange?.let { range -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), range.first, range.last + 1) }
}

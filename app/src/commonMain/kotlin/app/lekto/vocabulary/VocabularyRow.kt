package app.lekto.vocabulary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.lekto.core.MasteryLevel
import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.reader.LocalMasteryPalette
import app.lekto.reader.readerColorOr
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.FeedbackInk
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.ui.DeleteAction
import app.lekto.ui.DeletingRow
import app.lekto.ui.HAIRLINE_THICKNESS
import app.lekto.ui.Pressable
import app.lekto.ui.ToggleablePressable
import app.lekto.ui.icons.Check
import app.lekto.ui.icons.LektoIcons

/** The test tag on an entry's delete button, so a UI test can click exactly one. */
internal fun vocabularyDeleteTag(key: WordKey): String = "vocabulary-delete-${key.language.orEmpty()}-${key.key}"

/** The test tag on an entry's frame, so a UI test can swipe exactly one row. */
internal fun vocabularyRowTag(key: WordKey): String = "vocabulary-row-${key.language.orEmpty()}-${key.key}"

/** The test tag on an entry's mastery label, so a UI test can read it apart from the filter chips. */
internal fun vocabularyMasteryTag(key: WordKey): String = "vocabulary-mastery-${key.language.orEmpty()}-${key.key}"

/** The dot that stands for a **Mastery level** on a row and in a filter (§2.2, §7.4). */
internal val MASTERY_DOT_SIZE = 10.dp

/** The gap between that dot and the level's name, on a row and in a filter chip (§4: 6–8 between related lines). */
internal val MASTERY_DOT_GAP = 6.dp

/** The box a selecting row draws at its leading edge: the plate's 18 dp square (§7.4; ticket #351). */
internal val SELECTION_MARK_SIZE = 18.dp

/** The check inside that box, at the size the identity draws a mark inside a control. */
internal val SELECTION_CHECK_SIZE = 12.dp

/** The nudge that centres the box on the row's word line, whose serif is taller than the mark. */
internal val SELECTION_MARK_INSET = 4.dp

/**
 * The selection a row offers (issue #344; ticket #351): whether the list is
 * selecting, which words are picked, and the two gestures — a long press that
 * enters the mode and a tap that toggles once it is on.
 *
 * It is a plain class, not a data class: the two callbacks are lambdas with no
 * value equality, so a `copy` would report two different values for the same row.
 */
internal class VocabularySelection(
    val selecting: Boolean,
    val selected: Set<WordKey>,
    val onLongPress: (VocabularyEntry) -> Unit,
    val onToggle: (VocabularyEntry) -> Unit,
)

/**
 * One entry (§7.4; issue #212): the word in the book's serif — the word as the
 * book printed it — with its colour-dotted level beside it, then the translation,
 * then the sentence it came from in the muted ink. The row is one tap target that
 * opens the word's level sheet (#178), and the delete is the shared row gesture
 * ([DeletingRow]): a swipe on Android, a trash on hover with a pointer, and the
 * confirmation either way.
 *
 * A row with a bridge also answers a 420 ms long press (#344; ticket #351), which
 * is the only way into selection mode. While the list is selecting, the row is a
 * checkbox instead: one tap toggles it, nothing opens, and the swipe and the hover
 * trash are gone — a delete gesture and a picking gesture cannot share a finger.
 *
 * The row also carries the delete as an accessibility action, because a screen
 * reader cannot swipe a row the way a thumb does, and the tap names itself so it
 * is not announced as an anonymous click. While selecting, the action's own name
 * is Select or Deselect and the delete is not offered: the mode has one job.
 */
@Composable
internal fun VocabularyRow(
    entry: VocabularyEntry,
    onDelete: (VocabularyEntry) -> Unit,
    onOpen: (VocabularyEntry, FocusRequester) -> Unit,
    selection: VocabularySelection? = null,
) {
    Column {
        if (selection?.selecting == true) {
            SelectingRow(entry, selection)
        } else {
            RestingRow(entry, onDelete, onOpen, selection)
        }
        HorizontalDivider(thickness = HAIRLINE_THICKNESS, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The row at rest: one tap opens the word, a long press enters selection, the delete is its usual gesture. */
@Composable
@Suppress("LongParameterList") // The word, its delete, its open, its selection and its focus are independent.
private fun RestingRow(
    entry: VocabularyEntry,
    onDelete: (VocabularyEntry) -> Unit,
    onOpen: (VocabularyEntry, FocusRequester) -> Unit,
    selection: VocabularySelection?,
) {
    val texts = LocalAppTexts.current
    val focus = remember { FocusRequester() }
    DeletingRow(
        delete = DeleteAction(tag = vocabularyDeleteTag(entry.key), onDelete = { onDelete(entry) }),
        verticalAlignment = Alignment.Top,
    ) { content ->
        Pressable(
            onClick = { onOpen(entry, focus) },
            // The long press is the only entry into selection mode, and a list
            // without a bridge has neither the gesture nor its name.
            onLongPress = selection?.let { chosen -> { chosen.onLongPress(entry) } },
            onLongPressLabel = if (selection == null) null else texts[TextKey.ANKI_SELECT],
            modifier = content
                .focusRequester(focus)
                .testTag(vocabularyRowTag(entry.key))
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(texts[TextKey.DELETE]) {
                            onDelete(entry)
                            true
                        },
                    )
                },
            role = Role.Button,
            onClickLabel = texts[TextKey.CHANGE_LEVEL],
        ) {
            RowContent(entry)
        }
    }
}

/**
 * The row while selecting: a checkbox at the leading edge, the same word, level,
 * translation and sentence, and the picked row washed in the paper's selected ink
 * (§8). The checkbox is drawn here rather than taken from Material, because the
 * row itself is the 48 dp target and the box is only its state.
 */
@Composable
private fun SelectingRow(entry: VocabularyEntry, selection: VocabularySelection) {
    val texts = LocalAppTexts.current
    val theme = MaterialTheme.colorScheme
    val selected = entry.key in selection.selected
    ToggleablePressable(
        checked = selected,
        onCheckedChange = { selection.onToggle(entry) },
        onClickLabel = texts[if (selected) TextKey.ANKI_DESELECT else TextKey.ANKI_SELECT],
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) FeedbackInk.of(theme).selected(theme.onBackground) else theme.background)
            .padding(vertical = LektoSpacing.BetweenRows)
            .testTag(vocabularyRowTag(entry.key)),
        shape = RectangleShape,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
            verticalAlignment = Alignment.Top,
        ) {
            SelectionMark(selected)
            Column(Modifier.weight(1f)) { RowContent(entry) }
        }
    }
}

/** The square a selecting row carries: outlined while unpicked, filled with the ink and checked once picked. */
@Composable
private fun SelectionMark(selected: Boolean) {
    val theme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .padding(top = SELECTION_MARK_INSET)
            .size(SELECTION_MARK_SIZE)
            .background(if (selected) theme.onBackground else Color.Transparent, LektoRadii.Control)
            .border(
                width = 1.dp,
                color = if (selected) theme.onBackground else theme.outline,
                shape = LektoRadii.Control,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = LektoIcons.Check,
                contentDescription = null,
                tint = theme.background,
                modifier = Modifier.size(SELECTION_CHECK_SIZE),
            )
        }
    }
}

/** The row's words: the word and its level, the translation and the sentence it came from. */
@Composable
private fun RowContent(entry: VocabularyEntry) {
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair)) {
        WordLine(entry)
        entry.translation?.let { translation ->
            Text(translation, style = MaterialTheme.typography.bodyMedium)
        }
        entry.contextSentence?.let { sentence ->
            Text(
                text = sentence,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The row's first line: the word in the serif, and its level right after it. */
@Composable
private fun WordLine(entry: VocabularyEntry) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = entry.surface,
            style = MaterialTheme.typography.titleMedium,
            // The level keeps its room on the line; a long word wraps rather than
            // pushing it out of the row.
            modifier = Modifier.weight(1f, fill = false),
        )
        Mastery(entry.mastery, entry.key)
    }
}

/**
 * The entry's mastery: its level named in ordinary ink, with the reader's colour
 * as a dot beside it. The name is what carries the meaning, so the level is
 * legible even where the palette's light colours have too little contrast to be
 * read as text; the dot ties the entry to the colour the reader paints it.
 */
@Composable
private fun Mastery(level: MasteryLevel, key: WordKey) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MASTERY_DOT_GAP),
    ) {
        val theme = MaterialTheme.colorScheme
        val palette = LocalMasteryPalette.current
        val ramp = remember(palette, theme) { palette.rampFor(theme) }
        LevelDot(level.readerColorOr(theme.outline, ramp))
        Text(
            LocalAppTexts.current.masteryName(level),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.testTag(vocabularyMasteryTag(key)),
        )
    }
}

/** The level's colour, 10 dp across: the one non-text mark that ties a row to the reader's ramp. */
@Composable
internal fun LevelDot(colour: Color) {
    Box(Modifier.size(MASTERY_DOT_SIZE).background(colour, CircleShape))
}

/**
 * The Bundle-safe key for a word's row (issue #69). Compose saves a lazy item's
 * state through a saveable-state holder, and Android only accepts a key it can
 * put in a `Bundle`; a [WordKey] is a data class and is not one, so keying a
 * `LazyColumn` on it crashed the vocabulary list on Android. This projects the
 * key onto the `String` Android needs, joined the same way the vault's own
 * record id joins its fields, so distinct words get distinct rows.
 */
internal fun WordKey.rowKey(): String = "${language.orEmpty()}\u0000$key"

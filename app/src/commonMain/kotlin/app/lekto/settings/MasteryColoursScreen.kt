package app.lekto.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lekto.core.MasteryLevel
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.reader.MasteryRamp
import app.lekto.reader.masteryHexOrNull
import app.lekto.reader.readerColor
import app.lekto.reader.toMasteryHex
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.ui.ScreenHeader
import app.lekto.ui.TextAction

/** The test tag on the way back to **Appearance**. */
internal const val MASTERY_COLOURS_BACK_TAG: String = "mastery-colours-back"

/** The test tag on the screen's title. */
internal const val MASTERY_COLOURS_TITLE_TAG: String = "mastery-colours-title"

/** The test tag on the sample sentence. */
internal const val MASTERY_COLOURS_PREVIEW_TAG: String = "mastery-colours-preview"

/** The test tag on `Reset all`. */
internal const val MASTERY_COLOURS_RESET_ALL_TAG: String = "mastery-colours-reset-all"

/** The test tag on `Same colours on the other papers`. */
internal const val MASTERY_COLOURS_COPY_TAG: String = "mastery-colours-copy"

/** The test tag on one level's row. */
internal fun masteryColoursRowTag(level: MasteryLevel): String = "mastery-colours-${level.name.lowercase()}"

/** The test tag on one level's colour swatch. */
internal fun masteryColoursSwatchTag(level: MasteryLevel): String = "mastery-colours-swatch-${level.name.lowercase()}"

/** The test tag on one level's hex field. */
internal fun masteryColoursHexTag(level: MasteryLevel): String = "mastery-colours-hex-${level.name.lowercase()}"

/** The test tag on one level's `Reset this level`. */
internal fun masteryColoursResetTag(level: MasteryLevel): String = "mastery-colours-reset-${level.name.lowercase()}"

/**
 * The actions the **Mastery colours** screen raises (ADR-0068): choose a hex
 * colour for a level, reset one level or the whole paper, carry this paper's
 * choices to the others, or go back to **Appearance**.
 */
data class MasteryColoursActions(
    val onChooseColour: (MasteryLevel, String) -> Unit = { _, _ -> },
    val onResetLevel: (MasteryLevel) -> Unit = {},
    val onResetAll: () -> Unit = {},
    val onCopyToOtherPapers: () -> Unit = {},
    val onBack: () -> Unit = {},
)

/**
 * The **Mastery colours** screen (ADR-0068; docs/design.md §7.6): the paper it
 * edits, one sample sentence painted as the reader's page paints, and one row per
 * highlighted level with its name, its sample word, its swatch and its hex field.
 * A level on its **Default ramp** says so and offers no reset; a chosen level
 * offers `Reset this level`. Below the rows, `Reset all` clears the paper and
 * `Same colours on the other papers` writes this paper's choices onto the other
 * two, replacing theirs.
 *
 * The screen shows no contrast ratio and no warning: the reader's colours are
 * theirs to judge (ADR-0068). Every change applies at once, so the sample, the
 * rows and the surfaces behind all follow the same resolved [ramp].
 */
@Composable
@Suppress("LongParameterList") // The paper, its ramp, the choices, the reader's size and the actions are independent.
fun MasteryColoursScreen(
    theme: AppTheme,
    paper: AppTheme,
    ramp: MasteryRamp,
    choices: MasteryPaletteChoices,
    textSize: Float,
    actions: MasteryColoursActions,
    modifier: Modifier = Modifier,
) {
    val texts = LocalAppTexts.current
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(vertical = LektoSpacing.InsidePanel),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenBlocks),
    ) {
        ScreenHeader(
            title = texts[TextKey.SECTION_MASTERY_COLOURS],
            backTag = MASTERY_COLOURS_BACK_TAG,
            titleTag = MASTERY_COLOURS_TITLE_TAG,
            onBack = actions.onBack,
        )
        Body(Colours(theme, paper, ramp, choices, textSize), actions)
    }
}

/** The values the screen paints with: the setting, the resolved paper, its ramp, the choices and the reader's size. */
private data class Colours(
    val theme: AppTheme,
    val paper: AppTheme,
    val ramp: MasteryRamp,
    val choices: MasteryPaletteChoices,
    val textSize: Float,
)

/** The editable body: the paper's name, the sample, the rows and the two paper-wide actions. */
@Composable
private fun Body(colours: Colours, actions: MasteryColoursActions) {
    val texts = LocalAppTexts.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = LektoSpacing.ScreenEdge),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenBlocks),
    ) {
        Text(
            texts.message(AppMessage.of(TextKey.MASTERY_COLOURS_PAPER, paperName(texts, colours))),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Preview(colours)
        LevelRows(colours, actions)
        Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
            PaperAction(
                colours.paperHasChoices,
                actions.onCopyToOtherPapers,
                MASTERY_COLOURS_COPY_TAG,
                texts[TextKey.MASTERY_COLOURS_COPY],
            )
            PaperAction(
                colours.paperHasChoices,
                actions.onResetAll,
                MASTERY_COLOURS_RESET_ALL_TAG,
                texts[TextKey.MASTERY_COLOURS_RESET_ALL],
            )
        }
    }
}

/** The paper's name as the screen names it: **System** resolves to the paper in effect. */
private fun paperName(texts: AppTexts, colours: Colours): String = if (colours.theme == AppTheme.SYSTEM) {
    texts.message(
        AppMessage.of(
            TextKey.MASTERY_COLOURS_SYSTEM_PAPER,
            texts.themeName(colours.theme),
            texts.themeName(colours.paper),
        ),
    )
} else {
    texts.themeName(colours.theme)
}

/** The sample sentence, on the screen's own paper, at the reader's text size. */
@Composable
private fun Preview(colours: Colours) {
    val paper = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth()
            .background(paper.background)
            .testTag(MASTERY_COLOURS_PREVIEW_TAG),
    ) {
        Text(
            text = masteryPreviewSentence(LocalAppTexts.current, colours.ramp, paper.onBackground),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = colours.textSize.sp,
                lineHeight = (colours.textSize * PREVIEW_LEADING_RATIO).sp,
            ),
        )
    }
}

/** One row per highlighted level, in the scale's own order. */
@Composable
private fun LevelRows(colours: Colours, actions: MasteryColoursActions) {
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows)) {
        MasteryLevel.entries.filter { level -> level.highlighted }.forEach { level ->
            LevelRow(level, colours, actions)
        }
    }
}

/** One level: its name and number, its sample word, its swatch and its hex field. */
@Composable
private fun LevelRow(level: MasteryLevel, colours: Colours, actions: MasteryColoursActions) {
    val texts = LocalAppTexts.current
    val colour = level.readerColor(colours.ramp)
    Column(
        Modifier.fillMaxWidth().testTag(masteryColoursRowTag(level)),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        ) {
            Text(
                texts.message(AppMessage.of(TextKey.MASTERY_COLOURS_LEVEL, texts.masteryName(level), level.level)),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Swatch(colour, Modifier.testTag(masteryColoursSwatchTag(level)))
        }
        Text(
            texts.masterySampleWord(level),
            color = colour,
            textDecoration = TextDecoration.Underline,
            style = MaterialTheme.typography.bodyMedium,
        )
        HexField(level, colours.hexOf(level), actions.onChooseColour)
        LevelFooter(level, colours.isChosen(level), actions)
    }
}

/** What a level carries: `Reset this level` once it is the reader's, otherwise the word that it is the default. */
@Composable
private fun LevelFooter(level: MasteryLevel, chosen: Boolean, actions: MasteryColoursActions) {
    if (chosen) {
        TextAction(
            onClick = { actions.onResetLevel(level) },
            modifier = Modifier.testTag(masteryColoursResetTag(level)),
        ) {
            Text(
                LocalAppTexts.current[TextKey.MASTERY_COLOURS_RESET_LEVEL],
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    } else {
        Text(
            LocalAppTexts.current[TextKey.MASTERY_COLOURS_DEFAULT],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The level's current colour as a small square, beside the field that names it. */
@Composable
private fun Swatch(colour: Color, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.extraSmall
    Box(
        modifier.size(SWATCH_SIZE).background(colour, shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape),
    )
}

/**
 * The level's hex field: the current colour is always what it shows, and a value
 * the contract accepts is raised as soon as it is complete. A malformed value
 * stays in the field as typed and saves nothing, so a typo never changes a colour.
 */
@Composable
private fun HexField(level: MasteryLevel, current: String, onChoose: (MasteryLevel, String) -> Unit) {
    var typed by remember(level, current) { mutableStateOf(current) }
    FormField(
        value = typed,
        onValueChange = { next ->
            val canonical = masteryHexOrNull(next)
            typed = canonical ?: next
            if (canonical != null) onChoose(level, canonical)
        },
        label = LocalAppTexts.current[TextKey.MASTERY_COLOURS_HEX],
        modifier = Modifier.fillMaxWidth().testTag(masteryColoursHexTag(level)),
    )
}

/**
 * One paper-wide action — `Same colours on the other papers` or `Reset all`: a
 * quiet text action when there is something to do, and the same words muted when
 * not, because there is nothing to copy or clear.
 */
@Composable
private fun PaperAction(enabled: Boolean, onClick: () -> Unit, tag: String, text: String) {
    if (enabled) {
        TextAction(onClick = onClick, modifier = Modifier.testTag(tag)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    } else {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(tag),
        )
    }
}

/** Whether [level] carries one of the reader's own choices on this paper. */
private fun Colours.isChosen(level: MasteryLevel): Boolean = choices.colourOf(paper, level) != null

/** The level's current colour as the reader sees it: their choice, or the paper's **Default ramp**. */
private fun Colours.hexOf(level: MasteryLevel): String =
    choices.colourOf(paper, level) ?: level.readerColor(ramp).toMasteryHex()

/** Whether any highlighted level carries the reader's own colour on this paper. */
private val Colours.paperHasChoices: Boolean
    get() = MasteryLevel.entries.any { level -> level.highlighted && isChosen(level) }

/** The sample's leading, as a multiple of the reader's size. */
private const val PREVIEW_LEADING_RATIO = 1.4f

/** The swatch's frame beside a level's name. */
private val SWATCH_SIZE = 24.dp

package app.lekto.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lekto.core.MasteryLevel
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.reader.MasteryRamp
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.ui.HAIRLINE_THICKNESS
import app.lekto.ui.ScreenHeader
import app.lekto.ui.TextAction

/**
 * The **Mastery colours** screen (ADR-0068; docs/design.md §7.6): the paper it
 * edits, one sample sentence painted as the reader's page paints, and one row per
 * highlighted level. A row is closed at rest — its swatch, its name and number,
 * its sample word and whether the level is the reader's own or on its **Default
 * ramp** — and opens in place, one at a time, to the visual picker, the hex field
 * and `Reset this level`. Below the rows, `Reset all` clears the paper and `Same
 * colours on the other papers` writes this paper's choices onto the other two,
 * replacing theirs.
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
        Body(Screen(Colours(theme, paper, ramp, choices, textSize), actions))
    }
}

/** The values the screen paints with: the setting, the resolved paper, its ramp, the choices and the reader's size. */
internal data class Colours(
    val theme: AppTheme,
    val paper: AppTheme,
    val ramp: MasteryRamp,
    val choices: MasteryPaletteChoices,
    val textSize: Float,
)

/** Everything the screen paints with and the actions it raises, so one row takes one object. */
internal data class Screen(val colours: Colours, val actions: MasteryColoursActions)

/** The editable body: the paper's name, the sample, the accordion and the two paper-wide actions. */
@Composable
private fun Body(screen: Screen) {
    var open by remember { mutableStateOf<MasteryLevel?>(null) }
    Column(
        Modifier.widthIn(max = CONTENT_MAX_WIDTH).fillMaxWidth().padding(horizontal = LektoSpacing.ScreenEdge),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenBlocks),
    ) {
        PaperLine(screen.colours)
        Preview(screen.colours)
        LevelList(screen, open) { level -> open = if (open == level) null else level }
        PaperActions(screen)
    }
}

/** Which paper this screen is editing, with **System** already resolved to the paper in effect. */
@Composable
private fun PaperLine(colours: Colours) {
    val texts = LocalAppTexts.current
    Text(
        texts.message(AppMessage.of(TextKey.MASTERY_COLOURS_PAPER, paperName(texts, colours))),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The accordion: one row per highlighted level, parted by a hairline, open one at a time. */
@Composable
private fun LevelList(screen: Screen, open: MasteryLevel?, onToggle: (MasteryLevel) -> Unit) {
    Column {
        highlightedLevels().forEachIndexed { index, level ->
            LevelRow(level, screen, expanded = open == level) { onToggle(level) }
            if (index != highlightedLevels().lastIndex) FormHairline()
        }
    }
}

/** The two paper-wide actions, the copy first because it is the one that can be inert. */
@Composable
private fun PaperActions(screen: Screen) {
    val texts = LocalAppTexts.current
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
        PaperAction(
            enabled = screen.colours.paperHasChoices,
            onClick = screen.actions.onCopyToOtherPapers,
            tag = MASTERY_COLOURS_COPY_TAG,
            text = texts[TextKey.MASTERY_COLOURS_COPY],
        )
        PaperAction(
            enabled = true,
            onClick = screen.actions.onResetAll,
            tag = MASTERY_COLOURS_RESET_ALL_TAG,
            text = texts[TextKey.MASTERY_COLOURS_RESET_ALL],
        )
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

/** The four levels the editor offers, in the scale's own order. */
private fun highlightedLevels(): List<MasteryLevel> = MasteryLevel.entries.filter { level -> level.highlighted }

/** The sample sentence in a framed block of the screen's own paper, at the reader's text size. */
@Composable
private fun Preview(colours: Colours) {
    val paper = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair)) {
        FormGroupLabel(LocalAppTexts.current[TextKey.MASTERY_COLOURS_PREVIEW])
        Box(
            Modifier.fillMaxWidth()
                .background(paper.background, shape)
                .border(BorderStroke(HAIRLINE_THICKNESS, paper.outline), shape)
                .padding(LektoSpacing.InsidePanel)
                .testTag(MASTERY_COLOURS_PREVIEW_TAG),
        ) {
            Text(
                text = masteryPreviewSentence(LocalAppTexts.current, colours.ramp, paper.onBackground),
                color = paper.onBackground,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = colours.textSize.sp,
                    lineHeight = (colours.textSize * PREVIEW_LEADING_RATIO).sp,
                ),
            )
        }
    }
}

/**
 * One paper-wide action — `Same colours on the other papers` or `Reset all`: a
 * quiet text action when there is something to do, and the same words muted when
 * not. Only the copy is muted without choices; `Reset all` is always offered,
 * because resetting a paper that has none is a harmless no-op.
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

/** Whether any highlighted level carries the reader's own colour on this paper. */
private val Colours.paperHasChoices: Boolean
    get() = choices.hasChoices(paper)

/** The sample's leading, as a multiple of the reader's size. */
private const val PREVIEW_LEADING_RATIO = 1.4f

/** The content's measure on a wide window: rows stop before they become a pair of opposite edges. */
private val CONTENT_MAX_WIDTH = 640.dp

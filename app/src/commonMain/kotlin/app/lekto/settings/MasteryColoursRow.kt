package app.lekto.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.lekto.core.MasteryLevel
import app.lekto.reader.masteryColourOrNull
import app.lekto.reader.masteryHexOrNull
import app.lekto.reader.readerColor
import app.lekto.reader.toMasteryHex
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.ui.Pressable
import app.lekto.ui.TextAction
import app.lekto.ui.rowHover

/**
 * One level: its closed line and, once opened, its editor. A press opens the
 * editor in place; a second press closes it.
 */
@Composable
internal fun LevelRow(level: MasteryLevel, screen: Screen, expanded: Boolean, onToggle: () -> Unit) {
    Column {
        LevelHeader(level, screen.colours, expanded, onToggle)
        if (expanded) {
            Editor(level, screen.colours, screen.colours.isChosen(level), screen.actions)
        }
    }
}

/** The level's closed line, which is the whole row's target. */
@Composable
private fun LevelHeader(level: MasteryLevel, colours: Colours, expanded: Boolean, onToggle: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Pressable(
        onClick = onToggle,
        modifier = Modifier
            .fillMaxWidth()
            .rowHover(hovered)
            .semantics(mergeDescendants = true) {}
            .testTag(masteryColoursRowTag(level)),
        role = Role.Button,
        interactionSource = interaction,
    ) {
        LevelLine(level, colours.colourOf(level), colours.isChosen(level), expanded)
    }
}

/** The row's line: its swatch, its name and number, its sample word, its state and the chevron. */
@Composable
private fun LevelLine(level: MasteryLevel, colour: Color, chosen: Boolean, expanded: Boolean) {
    val texts = LocalAppTexts.current
    Row(
        Modifier.padding(vertical = LektoSpacing.BetweenRows),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.InsidePanel),
    ) {
        Swatch(colour, Modifier.testTag(masteryColoursSwatchTag(level)))
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
        ) {
            Text(
                texts.message(
                    AppMessage.of(TextKey.MASTERY_COLOURS_LEVEL, texts.masteryName(level), level.level),
                ),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                texts.masterySampleWord(level),
                color = colour,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            texts[if (chosen) TextKey.MASTERY_COLOURS_CUSTOM else TextKey.MASTERY_COLOURS_DEFAULT],
            style = MaterialTheme.typography.bodySmall,
            color = if (chosen) {
                MaterialTheme.colorScheme.onBackground
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Box(Modifier.rotate(if (expanded) CHEVRON_OPEN_TURN else 0f)) { Chevron() }
    }
}

/** The open row's editor: the visual picker, the hex field and, once the level is the reader's, its reset. */
@Composable
private fun Editor(level: MasteryLevel, colours: Colours, chosen: Boolean, actions: MasteryColoursActions) {
    Column(
        Modifier.widthIn(max = EDITOR_MAX_WIDTH).fillMaxWidth()
            .padding(start = EDITOR_INDENT, bottom = LektoSpacing.BetweenRows),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        MasteryColourPicker(
            level = level,
            colour = colours.colourOf(level),
            onChoose = { hex -> actions.onChooseColour(level, hex) },
            modifier = Modifier.fillMaxWidth(),
        )
        HexField(level, colours.hexOf(level)) { hex -> actions.onChooseColour(level, hex) }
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
        }
    }
}

/** The level's current colour as a small square, beside the name it belongs to. */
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
private fun HexField(level: MasteryLevel, current: String, onChoose: (String) -> Unit) {
    var typed by remember(level, current) { mutableStateOf(current) }
    val texts = LocalAppTexts.current
    val errorText = texts[TextKey.MASTERY_COLOURS_HEX_INVALID]
    val malformed = typed.isNotEmpty() && masteryHexOrNull(typed) == null
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair)) {
        FormField(
            value = typed,
            onValueChange = { next ->
                val canonical = masteryHexOrNull(next)
                typed = canonical ?: next
                if (canonical != null) onChoose(canonical)
            },
            label = texts[TextKey.MASTERY_COLOURS_HEX],
            modifier = Modifier.fillMaxWidth().testTag(masteryColoursHexTag(level))
                .semantics { if (malformed) error(errorText) },
        )
        if (malformed) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(masteryColoursHexErrorTag(level)),
            )
        }
    }
}

/** Whether [level] carries one of the reader's own choices on this paper. */
private fun Colours.isChosen(level: MasteryLevel): Boolean = choices.colourOf(paper, level) != null

/** The level's current colour as the reader sees it: their choice, or the paper's **Default ramp**. */
private fun Colours.colourOf(level: MasteryLevel): Color =
    choices.colourOf(paper, level)?.let(::masteryColourOrNull) ?: level.readerColor(ramp)

/** [colourOf] as the field shows it, in the uppercase `#RRGGBB` the document stores. */
private fun Colours.hexOf(level: MasteryLevel): String = colourOf(level).toMasteryHex()

/** The swatch's frame beside a level's name. */
private val SWATCH_SIZE = 24.dp

/** How far the open editor is indented, so it lines up under the level's name rather than its swatch. */
private val EDITOR_INDENT = 40.dp

/** The editor's own measure: a field that wide is a rule, not a control. */
private val EDITOR_MAX_WIDTH = 320.dp

/** A quarter turn: the chevron points down while its row is open. */
private const val CHEVRON_OPEN_TURN = 90f

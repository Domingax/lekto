package app.lekto.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import app.lekto.core.MasteryLevel
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing

/**
 * The five-point **Mastery level** selector, as one control (issue #178): the
 * name the call site gives it, then the five chips, the current one filled and
 * the others ringed. The name stands beside the chips so their numbers never
 * need a legend, and one tap on a chip raises that level.
 *
 * It is the reader's lookup footer (issue #22, docs/design.md §7.3) and the
 * Vocabulary list's level sheet (#178), in one place so the two cannot drift into
 * two selectors. The chips are compact, a number, so all five fit one row on a
 * phone; each still carries a full 48 dp target.
 *
 * [level] is the level the word carries, or `null` when it carries none — a word
 * that is not saved yet (issue #279). With no level no chip is marked or ringed,
 * and `selected` is announced for no chip; the caller states the suggestion in
 * [name] instead, so a suggestion never reads as a fact.
 *
 * [stacked] puts the name above the chips instead of beside them: the reader's
 * desktop context column has no room for both on one line (issue #199). The same
 * two blocks, stacked, rather than a name broken mid-word.
 *
 * [trailing] stands after the chips — on their row while both fit, and on a second
 * line at the trailing edge when they do not — for the lookup footer's **Send to
 * Anki** (ticket #438). Five 48 dp chips leave too little of a phone for a framed
 * action, so the action wraps rather than losing its frame.
 *
 * [chipTag] and [levelTag] are the call site's test tags: the two surfaces prove
 * the same control from different screens. [name] replaces the default level
 * name; the reader's footer states its own line there.
 */
@Suppress("LongParameterList") // The level, its action, the two tags, the call site's name, and the shape.
@Composable
fun MasterySelector(
    level: MasteryLevel?,
    onSelect: (MasteryLevel) -> Unit,
    chipTag: (MasteryLevel) -> String,
    levelTag: String,
    modifier: Modifier = Modifier,
    stacked: Boolean = false,
    name: @Composable () -> Unit = { level?.let { current -> LevelName(current) } },
    trailing: (@Composable () -> Unit)? = null,
) {
    if (stacked) {
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Name(levelTag, name, Modifier.padding(bottom = LektoSpacing.InsideLabelPair))
            Chips(level, onSelect, chipTag, trailing)
        }
    } else {
        Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Name(levelTag, name, Modifier.weight(1f))
            Chips(level, onSelect, chipTag, trailing)
        }
    }
}

/** The call site's name, in whichever arrangement it asked for, carrying its test tag. */
@Composable
private fun Name(levelTag: String, name: @Composable () -> Unit, modifier: Modifier) {
    Box(modifier.testTag(levelTag), contentAlignment = Alignment.CenterStart) { name() }
}

/** The five chips, with the call site's [trailing] action beside or under them when it has one. */
@Composable
private fun Chips(
    level: MasteryLevel?,
    onSelect: (MasteryLevel) -> Unit,
    chipTag: (MasteryLevel) -> String,
    trailing: (@Composable () -> Unit)?,
) {
    if (trailing == null) {
        ChipsRow(level, onSelect, chipTag)
    } else {
        ChipsWithTrailing(level, onSelect, chipTag, trailing)
    }
}

/**
 * The five chips on one row. A compact chip's 48 dp target already leaves 8 dp on
 * each side of its 32 dp frame; a gap between targets would push the row past a
 * 360 dp phone.
 */
@Composable
private fun ChipsRow(level: MasteryLevel?, onSelect: (MasteryLevel) -> Unit, chipTag: (MasteryLevel) -> String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        MasteryLevel.entries.forEach { entry ->
            MasteryChip(
                level = entry,
                label = entry.shortLabel(),
                selected = entry == level,
                onClick = { onSelect(entry) },
                modifier = Modifier.testTag(chipTag(entry)),
                compact = true,
            )
        }
    }
}

/**
 * The chips and the call site's [trailing] action, on one row while the two fit
 * and on two — the chips, then the action at the trailing edge — when they do
 * not (ticket #438). The chips cannot shrink below their touch target, so only
 * the action moves; it is placed from the measured widths rather than a guessed
 * breakpoint, and it keeps its place when a send only disables it.
 */
@Composable
private fun ChipsWithTrailing(
    level: MasteryLevel?,
    onSelect: (MasteryLevel) -> Unit,
    chipTag: (MasteryLevel) -> String,
    trailing: @Composable () -> Unit,
) {
    Layout(
        contents = listOf(
            { ChipsRow(level, onSelect, chipTag) },
            trailing,
        ),
        measurePolicy = ChipsWithTrailingPolicy,
    )
}

/**
 * Places the chips and their trailing action — one slot each — side by side, the
 * chips at the leading edge and the action at the trailing one, while both fit;
 * otherwise the chips on the first line and the action at the trailing edge of
 * the second.
 */
private object ChipsWithTrailingPolicy : MultiContentMeasurePolicy {
    override fun MeasureScope.measure(measurables: List<List<Measurable>>, constraints: Constraints): MeasureResult {
        val chips = measurables[0].first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        // A framed action wider than the panel wraps its label rather than overflowing it.
        val actionConstraints =
            if (constraints.hasBoundedWidth) Constraints(maxWidth = constraints.maxWidth) else Constraints()
        val action = measurables[1].first().measure(actionConstraints)
        // The chips' own targets already leave air; this is the action's gap.
        val gap = LektoSpacing.BetweenRelatedLines.roundToPx()
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else chips.width + gap + action.width
        val sharesRow = chips.width + gap + action.width <= width
        val height = if (sharesRow) maxOf(chips.height, action.height) else chips.height + gap + action.height
        return layout(width, height) {
            chips.place(0, if (sharesRow) (height - chips.height) / 2 else 0)
            action.place(
                x = width - action.width,
                y = if (sharesRow) (height - action.height) / 2 else chips.height + gap,
            )
        }
    }
}

/** The current level's name, in ordinary ink, so a chip's number is never the only signal. */
@Composable
private fun LevelName(level: MasteryLevel) {
    val texts = LocalAppTexts.current
    Column(
        modifier = Modifier.heightIn(min = LektoSpacing.TouchTarget),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = texts[TextKey.MASTERY],
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(texts.masteryName(level), style = MaterialTheme.typography.bodyMedium)
    }
}

/** A selector chip's compact label: its number, and a check for the known level. */
private fun MasteryLevel.shortLabel(): String = when (this) {
    MasteryLevel.UNKNOWN -> "0"
    MasteryLevel.RECOGNIZED -> "1"
    MasteryLevel.FAMILIAR -> "2"
    MasteryLevel.LEARNED -> "3"
    MasteryLevel.KNOWN -> "4"
}

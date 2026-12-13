package app.lekto.settings

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import app.lekto.theme.LektoSpacing
import app.lekto.ui.LocalFocusReturn
import app.lekto.ui.Pressable
import app.lekto.ui.focusReturnOrigin
import app.lekto.ui.rowHover

/**
 * One row of a settings index: its area, its current value when it has one, what
 * it opens, and whether it answers (docs/design.md §7.5).
 */
internal data class IndexEntry(
    val tag: String,
    val title: String,
    val value: String?,
    val onClick: () -> Unit,
    /**
     * Whether the row answers a press (ticket #352). A row whose screen exists but
     * whose platform wiring does not — **Anki** without AnkiDroid — stays visible,
     * greyed and inert, and its value says why.
     */
    val enabled: Boolean = true,
)

/**
 * One group of an index: its small muted label, then its rows parted by a
 * hairline — never one after the last, which would close the group against the
 * next label for no reason (docs/design.md §7.5).
 *
 * Shared by the main **Settings** index and the **Translation** screen's
 * configuration rows (issue #377), so a row looks and reads the same wherever the
 * reader meets it.
 */
@Composable
internal fun SettingsGroup(label: String, rows: List<IndexEntry>) {
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
        FormGroupLabel(label)
        Column {
            rows.forEachIndexed { index, row ->
                IndexRow(row)
                if (index != rows.lastIndex) FormHairline()
            }
        }
    }
}

/**
 * One row of an index (docs/design.md §7.5): the area's name, its current value
 * in the muted ink, and the chevron that says a screen opens.
 *
 * The row merges its children's semantics, so a screen reader announces the name
 * and the value as one button, and a test can assert both on the row's own tag.
 * The chevron carries no description: the row's name already names it (§9).
 *
 * A row whose screen the platform cannot wire — **Anki** without AnkiDroid
 * (ticket #352) — keeps its place, its value and its chevron, but dims to the
 * muted ink and answers no press. It is not a disabled button: it is a printed
 * row with no press semantics at all (ticket #353), because `clickable(enabled =
 * false)` still advertises an `OnClick` action a screen reader can invoke and a
 * test can click.
 */
@Composable
internal fun IndexRow(row: IndexEntry) {
    val padding = Modifier.padding(vertical = LektoSpacing.BetweenRows)
    if (!row.enabled) {
        IndexRowLine(
            row,
            padding
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .testTag(row.tag),
        )
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focus = LocalFocusReturn.current
    Pressable(
        onClick = {
            focus?.opened(row.tag)
            row.onClick()
        },
        modifier = Modifier
            .fillMaxWidth()
            .rowHover(hovered)
            .focusReturnOrigin(row.tag)
            .semantics(mergeDescendants = true) {}
            .testTag(row.tag),
        role = Role.Button,
        interactionSource = interaction,
    ) {
        IndexRowLine(row, padding)
    }
}

/** A row's line: its name and value, then the chevron that promises a screen. */
@Composable
private fun IndexRowLine(row: IndexEntry, modifier: Modifier = Modifier) {
    val titleColour = if (row.enabled) {
        MaterialTheme.colorScheme.onBackground
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IndexRowText(row, titleColour, Modifier.weight(1f))
        Chevron()
    }
}

/** A row's name and, when it has one, its current value under it. */
@Composable
private fun IndexRowText(row: IndexEntry, titleColour: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
    ) {
        Text(row.title, style = MaterialTheme.typography.bodyLarge, color = titleColour)
        if (row.value != null) {
            Text(
                row.value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

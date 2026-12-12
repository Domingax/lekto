package app.lekto.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lekto.core.MasteryLevel
import app.lekto.theme.FeedbackInk
import app.lekto.theme.LektoRadii
import app.lekto.theme.contentColorOn
import app.lekto.ui.Pressable

/** The air inside the chip's frame: wide enough for a level's name, inside the 48 dp target. */
private val ChipPaddingHorizontal = 12.dp
private val ChipPaddingVertical = 4.dp

/** The visible frame of a compact chip, inside its 48 dp touch target. */
private val CompactChipWidth = 32.dp
private val CompactChipHeight = 32.dp

/**
 * One mastery chip: the level's colour behind [label], filled when [selected]
 * and ringed otherwise, raising [onClick]. This is the lookup panel's level
 * selector (issue #22) — the control that saves a word — and its numbered
 * variant is the row [compact] draws.
 *
 * The vocabulary list's filter is deliberately *not* this chip (issue #212): it is
 * the **Aa** panel's `ChoiceChip` (`app.lekto.ui.Chip`), whose selection is the
 * theme's ink behind the paper, while saving a word keeps the level's own colour
 * as the signal (`docs/design.md` §7.2, §7.4).
 *
 * [level] is `null` for a chip that takes the outline colour instead of a palette
 * one. The [label] carries the meaning and the colour is supplementary, taken
 * from the active paper's measured ramp (`docs/design.md` §2.2); the selected
 * chip also carries `selected` semantics, so the active choice is announced, not
 * shown by fill alone.
 *
 * [compact] draws the lookup panel's numbered chip (issue #210): the same colour
 * and selection, in a 32 × 28 frame inside a full 48 dp touch target, so all five
 * fit one row beside the level's name without shrinking the target.
 */
@Suppress("LongParameterList") // The chip's inputs are independent; a bundle would only hide that.
@Composable
fun MasteryChip(
    level: MasteryLevel?,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val theme = MaterialTheme.colorScheme
    val palette = LocalMasteryPalette.current
    val ramp = remember(palette, theme) { palette.rampFor(theme) }
    val colour = level?.readerColorOr(theme.outline, ramp) ?: theme.outline
    val marked = modifier.semantics { this.selected = selected }
    if (compact) {
        CompactChip(label, colour, selected, onClick, marked)
    } else {
        FullChip(label, colour, selected, onClick, marked)
    }
}

/**
 * The numbered chip (issue #210's mockup): every level keeps its colour as a
 * filled frame, and the selected one adds an ink ring, so the ramp reads at once
 * and "which one is the word's level" is a second, separate signal. The hover is
 * the paper's ink at its measured hover share over the whole 48 dp target, so the
 * pointer's row reads as one control.
 */
@Suppress("LongParameterList") // The chip's frame, its colour, its state and its tap are independent.
@Composable
private fun CompactChip(
    label: String,
    colour: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val theme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Pressable(
        onClick = onClick,
        modifier = Modifier
            .background(if (hovered) FeedbackInk.of(theme).hover(theme.onSurface) else Color.Transparent)
            .then(modifier),
        role = Role.Button,
        haptic = true,
        interactionSource = interaction,
    ) {
        Box(
            modifier = Modifier
                .width(CompactChipWidth)
                .height(CompactChipHeight)
                .background(colour, LektoRadii.Control)
                .then(
                    if (selected) Modifier.border(SelectedRing, theme.onBackground, LektoRadii.Control) else Modifier,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = contentColorOn(colour),
            )
        }
    }
}

/**
 * The lookup footer's labelled chip: the level's own colour behind its name when
 * selected, and the same colour as a 2 dp ring when it is not. The visible frame
 * keeps the framed look of the numbered chip inside the shared 48 dp target, and
 * a filled chip washes white at 28 % because its own ink is invisible on a fill.
 */
@Suppress("LongParameterList") // The chip's frame, its colour, its state and its tap are independent.
@Composable
private fun FullChip(
    label: String,
    colour: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val theme = MaterialTheme.colorScheme
    Pressable(
        onClick = onClick,
        modifier = modifier,
        role = Role.Button,
        onInk = selected,
        haptic = true,
    ) {
        Box(
            modifier = Modifier
                .background(if (selected) colour else Color.Transparent, LektoRadii.Control)
                .then(
                    if (selected) Modifier else Modifier.border(SelectedRing, colour, LektoRadii.Control),
                )
                .padding(horizontal = ChipPaddingHorizontal, vertical = ChipPaddingVertical),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = if (selected) contentColorOn(colour) else theme.primary,
            )
        }
    }
}

/** The ring that marks the word's current level, in the theme's ink. */
private val SelectedRing = 2.dp

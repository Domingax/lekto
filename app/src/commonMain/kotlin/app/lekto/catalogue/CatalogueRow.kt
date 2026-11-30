package app.lekto.catalogue

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.catalogue.CatalogueRow
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.ui.HAIRLINE_THICKNESS
import app.lekto.ui.Pressable
import app.lekto.ui.focusReturnOrigin
import app.lekto.ui.icons.Check
import app.lekto.ui.icons.LektoIcons
import app.lekto.ui.rowHover

/** The test tag on one Catalogue row, keyed by the entry's stable identity. */
internal fun catalogueRowTag(entry: CatalogueEntry): String = "catalogue-row-${catalogueRowKey(entry)}"

/** The same tag from a row value, for a caller that already holds one. */
internal fun catalogueRowTag(row: CatalogueRow): String = catalogueRowTag(row.entry)

/** The test tag on an owned row's check, so a test can prove the trailing slot echoes the state. */
internal fun catalogueOwnedTag(entry: CatalogueEntry): String = "catalogue-owned-${catalogueRowKey(entry)}"

/** The same tag from a row value, for a caller that already holds one. */
internal fun catalogueOwnedTag(row: CatalogueRow): String = catalogueOwnedTag(row.entry)

/** The stable key an entry is known by: its source and its identity in that source. */
internal fun catalogueRowKey(entry: CatalogueEntry): String = "${entry.source}/${entry.sourceId}"

/** The check in an owned row's trailing slot: the Library's finished mark, not a control. */
private val OWNED_CHECK_SIZE = 18.dp

/** The space between the plate, the text and the trailing slot. */
private val ROW_GAP = 12.dp

/** The row's vertical air: the plate's 72 dp plus two of these reads as a list row, not a card. */
private val ROW_VERTICAL_PADDING = 6.dp

/** The title's two lines: enough for a real title, never enough to grow the row without bound. */
private const val TITLE_LINES = 2

/**
 * One row of the **Catalogue** (issue #362; docs/design.md §7.9): a
 * **Catalogue plate** tinted by the entry's **Reading language**, the title, the
 * **Author** when the source names one, and the language with the book's state in
 * the muted ink. The trailing slot echoes the state: a check when the **Library**
 * already holds the entry, and an empty reserved slot otherwise.
 *
 * The whole row is one 48 dp target ([Pressable]); nothing inside it — not the
 * plate, not the title, not the state — is separately tappable. The row's one
 * accessible label carries title, author (when present), language and state, so a
 * screen reader hears one item rather than five, and the decorative plate and
 * check add no words of their own.
 *
 * A row with no author shows no author line and no placeholder: the source says
 * nothing, so the row says nothing.
 *
 * [onOpen] is the row's one action. Ticket #362 lands the list and leaves it a
 * no-op; ticket #363 pushes the book's page and passes the real one.
 */
@Composable
internal fun CatalogueRowItem(
    row: CatalogueRow,
    last: Boolean,
    modifier: Modifier = Modifier,
    onOpen: (CatalogueRow) -> Unit = {},
) {
    val texts = LocalAppTexts.current
    val theme = MaterialTheme.colorScheme
    val stateKey = if (row.owned) TextKey.CATALOGUE_STATE_IN_LIBRARY else TextKey.CATALOGUE_STATE_NOT_DOWNLOADED
    val language = texts.languageName(row.entry.language)
    val state = texts[stateKey]
    val key = catalogueRowKey(row.entry)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Column(modifier.fillMaxWidth()) {
        // The hover band is drawn outside the press surface so its measured 10 dp
        // overhang reaches past the content instead of being clipped to the row.
        Box(Modifier.fillMaxWidth().hoverable(interaction).rowHover(hovered)) {
            Pressable(
                onClick = { onOpen(row) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(catalogueRowTag(row))
                    .focusReturnOrigin(key)
                    .semantics(mergeDescendants = true) {
                        contentDescription = row.description(texts, language, state)
                    },
                onClickLabel = texts[TextKey.CATALOGUE_OPEN],
                interactionSource = interaction,
                shape = LektoRadii.Control,
                contentAlignment = Alignment.CenterStart,
            ) {
                CatalogueRowContent(row, language, state)
            }
        }
        if (!last) HorizontalDivider(thickness = HAIRLINE_THICKNESS, color = theme.outlineVariant)
    }
}

/** The row's visible content: the plate, the title, the author when present, the meta and the trailing slot. */
@Composable
private fun CatalogueRowContent(row: CatalogueRow, language: String, state: String) {
    val texts = LocalAppTexts.current
    val theme = MaterialTheme.colorScheme
    val entry = row.entry
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = ROW_VERTICAL_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CataloguePlate(language = entry.language, title = entry.title)
        Spacer(Modifier.width(ROW_GAP))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
        ) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = TITLE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            entry.author?.let { author ->
                Text(
                    text = author,
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.onSurfaceVariant,
                )
            }
            Text(
                text = texts.message(AppMessage.of(TextKey.CATALOGUE_ROW_META, language, state)),
                style = MaterialTheme.typography.labelSmall,
                color = theme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(ROW_GAP))
        OwnedSlot(row)
    }
}

/** The trailing slot: a check when the Library holds the entry, otherwise an empty reserved width. */
@Composable
private fun OwnedSlot(row: CatalogueRow) {
    Box(
        modifier = Modifier.widthIn(min = LektoSpacing.TouchTarget).heightIn(min = LektoSpacing.TouchTarget),
        contentAlignment = Alignment.CenterEnd,
    ) {
        if (row.owned) {
            Icon(
                imageVector = LektoIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(OWNED_CHECK_SIZE).testTag(catalogueOwnedTag(row)),
            )
        }
    }
}

/** The row's one accessible label: title, author when the source names one, language and state. */
private fun CatalogueRow.description(texts: AppTexts, language: String, state: String): String =
    entry.author?.let { author ->
        texts.message(AppMessage.of(TextKey.CATALOGUE_ROW_DESCRIPTION, entry.title, author, language, state))
    } ?: texts.message(AppMessage.of(TextKey.CATALOGUE_ROW_DESCRIPTION_NO_AUTHOR, entry.title, language, state))

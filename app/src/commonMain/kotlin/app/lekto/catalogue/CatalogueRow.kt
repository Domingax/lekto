package app.lekto.catalogue

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.catalogue.CatalogueIdentity
import app.lekto.core.catalogue.CatalogueRow
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.ui.HAIRLINE_THICKNESS
import app.lekto.ui.LocalFocusReturn
import app.lekto.ui.Pressable
import app.lekto.ui.focusReturnOrigin
import app.lekto.ui.icons.Check
import app.lekto.ui.icons.LektoIcons
import app.lekto.ui.rowHover

/** The test tag on one Catalogue row, keyed by the entry's stable identity. */
internal fun catalogueRowTag(entry: CatalogueEntry): String = "catalogue-row-${catalogueRowTagSuffix(entry)}"

/** The same tag from a row value, for a caller that already holds one. */
internal fun catalogueRowTag(row: CatalogueRow): String = catalogueRowTag(row.entry)

/** The test tag on an owned row's check, so a test can prove the trailing slot echoes the state. */
internal fun catalogueOwnedTag(entry: CatalogueEntry): String = "catalogue-owned-${catalogueRowTagSuffix(entry)}"

/** The same tag from a row value, for a caller that already holds one. */
internal fun catalogueOwnedTag(row: CatalogueRow): String = catalogueOwnedTag(row.entry)

/**
 * The suffix a row's test tags carry: its source and its identity in that source.
 * It is a tag, never a map key — the identity is [CatalogueIdentity], because a
 * source id may itself contain `/`.
 */
internal fun catalogueRowTagSuffix(entry: CatalogueEntry): String = "${entry.source}/${entry.sourceId}"

/** The check in an owned row's trailing slot: the Library's finished mark, not a control. */
private val OWNED_CHECK_SIZE = 18.dp

/** The failed state's mark: 7 dp in the red, not a control (docs/design.md §7.9). */
private val FAILED_DOT_SIZE = 7.dp

/** The test tag on a failed row's dot, so a test can prove the trailing slot echoes the state. */
internal fun catalogueFailedTag(entry: CatalogueEntry): String = "catalogue-failed-${catalogueRowTagSuffix(entry)}"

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
 * already holds the entry, a tabular percentage while it downloads, a red dot
 * after a failure, and an empty reserved slot at rest.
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
 * [state] is the controller's one-word state for the entry, which the row and the
 * book's page share (issue #363): the meta line, the trailing slot, the 3 dp rule
 * and the accessible label all read it.
 *
 * [covers] is the source-cover seam: when the entry names a cover and the loader
 * returns one, the 48 dp face is the image over the plate; otherwise the plate
 * stays. The image is decorative, so the row's one label still names the book.
 *
 * [onOpen] is the row's one action: it pushes the book's page.
 */
@Composable
@Suppress("LongParameterList") // The row, its shared state, its place in the list and its one action are independent.
internal fun CatalogueRowItem(
    row: CatalogueRow,
    state: CatalogueEntryState,
    last: Boolean,
    modifier: Modifier = Modifier,
    covers: CatalogueCoverLoader? = null,
    onOpen: (CatalogueRow) -> Unit = {},
) {
    val texts = LocalAppTexts.current
    val theme = MaterialTheme.colorScheme
    val stateKey = state.key
    val language = texts.languageName(row.entry.language)
    val stateLabel = texts[stateKey]
    val key = catalogueRowTagSuffix(row.entry)
    val focus = LocalFocusReturn.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Column(modifier.fillMaxWidth()) {
        // The hover band is drawn outside the press surface so its measured 10 dp
        // overhang reaches past the content instead of being clipped to the row.
        Box(Modifier.fillMaxWidth().hoverable(interaction).rowHover(hovered)) {
            Pressable(
                onClick = {
                    focus?.opened(key)
                    onOpen(row)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(catalogueRowTag(row))
                    .focusReturnOrigin(key)
                    .semantics(mergeDescendants = true) {
                        contentDescription = row.description(texts, language, stateLabel)
                    },
                onClickLabel = texts[TextKey.CATALOGUE_OPEN],
                interactionSource = interaction,
                shape = LektoRadii.Control,
                contentAlignment = Alignment.CenterStart,
            ) {
                CatalogueRowContent(row, state, covers)
            }
        }
        when {
            state is CatalogueEntryState.Downloading -> CatalogueRowProgress(row.entry, state.fraction)
            !last -> HorizontalDivider(thickness = HAIRLINE_THICKNESS, color = theme.outlineVariant)
        }
    }
}

/** The row's visible content: the face, the text and the trailing state slot. */
@Composable
private fun CatalogueRowContent(row: CatalogueRow, state: CatalogueEntryState, covers: CatalogueCoverLoader?) {
    val texts = LocalAppTexts.current
    val entry = row.entry
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = ROW_VERTICAL_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CatalogueFace(
            language = entry.language,
            title = entry.title,
            width = CATALOGUE_PLATE_WIDTH,
            coverUrl = entry.coverUrl,
            covers = covers,
            coverTag = catalogueCoverTag(entry),
        )
        Spacer(Modifier.width(ROW_GAP))
        RowText(entry, texts.languageName(entry.language), texts[state.key], Modifier.weight(1f))
        Spacer(Modifier.width(ROW_GAP))
        StateSlot(row.entry, state)
    }
}

/** The title, the Author when present and the language-and-state line, in the row's middle column. */
@Composable
private fun RowText(entry: CatalogueEntry, language: String, stateLabel: String, modifier: Modifier = Modifier) {
    val texts = LocalAppTexts.current
    val theme = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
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
            text = texts.message(AppMessage.of(TextKey.CATALOGUE_ROW_META, language, stateLabel)),
            style = MaterialTheme.typography.labelSmall,
            color = theme.onSurfaceVariant,
        )
    }
}

/** The trailing slot: the state echoed in 48 dp, decorative because the row's label carries the word. */
@Composable
private fun StateSlot(entry: CatalogueEntry, state: CatalogueEntryState) {
    val texts = LocalAppTexts.current
    Box(
        modifier = Modifier.widthIn(min = LektoSpacing.TouchTarget).heightIn(min = LektoSpacing.TouchTarget),
        contentAlignment = Alignment.CenterEnd,
    ) {
        when (state) {
            CatalogueEntryState.NotDownloaded -> Unit

            is CatalogueEntryState.InLibrary -> Icon(
                imageVector = LektoIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(OWNED_CHECK_SIZE).testTag(catalogueOwnedTag(entry)),
            )

            is CatalogueEntryState.Downloading -> Text(
                text = texts.message(AppMessage.of(TextKey.CATALOGUE_PERCENT, cataloguePercent(state.fraction))),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.clearAndSetSemantics { },
            )

            CatalogueEntryState.Failed -> Box(
                Modifier
                    .size(FAILED_DOT_SIZE)
                    .background(MaterialTheme.colorScheme.error, CircleShape)
                    .testTag(catalogueFailedTag(entry)),
            )
        }
    }
}

/** The one-word state's text key, shared by the meta line, the page and the accessible label. */
internal val CatalogueEntryState.key: TextKey
    get() = when (this) {
        CatalogueEntryState.NotDownloaded -> TextKey.CATALOGUE_STATE_NOT_DOWNLOADED
        is CatalogueEntryState.Downloading -> TextKey.CATALOGUE_STATE_DOWNLOADING
        CatalogueEntryState.Failed -> TextKey.CATALOGUE_STATE_FAILED
        CatalogueEntryState.InLibrary -> TextKey.CATALOGUE_STATE_IN_LIBRARY
    }

/** The row's one accessible label: title, author when the source names one, language and state. */
private fun CatalogueRow.description(texts: AppTexts, language: String, state: String): String =
    entry.author?.let { author ->
        texts.message(AppMessage.of(TextKey.CATALOGUE_ROW_DESCRIPTION, entry.title, author, language, state))
    } ?: texts.message(AppMessage.of(TextKey.CATALOGUE_ROW_DESCRIPTION_NO_AUTHOR, entry.title, language, state))

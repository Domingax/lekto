@file:Suppress("TooManyFunctions") // The list, its header, its chips, its no-match state and its row are one surface.

package app.lekto.catalogue

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.lekto.core.catalogue.CatalogueRow
import app.lekto.navigation.ShellSection
import app.lekto.text.AppMessage
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LanguageHues
import app.lekto.theme.LektoSpacing
import app.lekto.ui.ScrollEdge
import app.lekto.ui.SearchField
import app.lekto.ui.TextAction
import app.lekto.ui.ToggleChip
import app.lekto.ui.sectionTitle
import app.lekto.ui.touchClient

/** The test tag on the Catalogue title, so a test can tell the screen from the shell's bar. */
internal const val CATALOGUE_TITLE_TAG: String = "catalogue-title"

/** The test tag on the Catalogue search field. */
internal const val CATALOGUE_SEARCH_TAG: String = "catalogue-search"

/** The test tag on the count beside the title, always present. */
internal const val CATALOGUE_COUNT_TAG: String = "catalogue-count"

/** The test tag on the action that empties the search from the no-match state. */
internal const val CATALOGUE_CLEAR_SEARCH_TAG: String = "catalogue-clear-search"

/** The test tag on the list's one quiet source-and-licence line. */
internal const val CATALOGUE_SOURCES_TAG: String = "catalogue-sources"

/** The tag on a language filter chip. */
internal fun catalogueLanguageTag(language: String): String = "catalogue-language-$language"

/** The dot before a language's name: 7 dp, the Vocabulary level chip's own mark (§7.4, §7.9). */
private val LANGUAGE_DOT_SIZE = 7.dp
private val LANGUAGE_DOT_RING = 1.5.dp

/**
 * The list's one tap per control (issues #362, #363). A row's `onOpen` pushes the
 * book's page; the screen itself never fetches.
 */
data class CatalogueActions(
    val onSearch: (String) -> Unit = {},
    val onToggleLanguage: (String) -> Unit = {},
    val onClearSearch: () -> Unit = {},
    val onOpen: (CatalogueRow) -> Unit = {},
)

/**
 * The **Catalogue** (issue #362; docs/design.md §7.9): the title with the count of
 * the books the query and the language chips leave — always shown, including the
 * whole catalogue and a no-match `0 books` — the shared search field, a chip per
 * **Reading language** the asset holds, one row per **Entry** ordered by title,
 * and one quiet line naming the sources and the licences their entries arrive
 * under.
 *
 * The header, search and chips are fixed; only the rows scroll, so the scroll edge
 * under the chrome is the list's own. The asset ships with the app, so there is no
 * empty-catalogue state and no loading state: a build with no readable catalogue
 * shows the chrome over no rows rather than inventing a product state for a build
 * defect. [covers] is the source-cover seam, and its absence leaves every row's
 * plate in place.
 */
@Composable
fun CatalogueScreen(
    state: CatalogueUiState,
    actions: CatalogueActions = CatalogueActions(),
    modifier: Modifier = Modifier,
    covers: CatalogueCoverLoader? = null,
) {
    Column(modifier.fillMaxSize().padding(horizontal = LektoSpacing.ScreenEdge, vertical = LektoSpacing.InsidePanel)) {
        CatalogueHeader(state)
        SearchField(
            query = state.query,
            onSearch = actions.onSearch,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = LektoSpacing.InsidePanel)
                .testTag(CATALOGUE_SEARCH_TAG),
        )
        LanguageChips(state, actions, Modifier.padding(top = LektoSpacing.BetweenRelatedLines))
        CatalogueBody(
            state = state,
            actions = actions,
            covers = covers,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = LektoSpacing.BetweenRelatedLines),
        )
        SourceLine(state.sources)
    }
}

/** The screen's title, and the count of the books the query and chips leave (§7.9). */
@Composable
private fun CatalogueHeader(state: CatalogueUiState) {
    val texts = LocalAppTexts.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = texts[TextKey.CATALOGUE],
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.testTag(CATALOGUE_TITLE_TAG).sectionTitle(ShellSection.CATALOGUE),
        )
        Text(
            text = texts.count(
                state.rows.size,
                TextKey.CATALOGUE_COUNT_ONE,
                TextKey.CATALOGUE_COUNT_MANY,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(CATALOGUE_COUNT_TAG),
        )
    }
}

/**
 * The **Reading language** chips (docs/design.md §7.9): only the languages the
 * asset holds, each with a 7 dp dot of its hue, drawn as the Vocabulary list's
 * level chips. A touch screen gets one line that scrolls; a pointer gets the chips
 * wrapped, exactly as the Vocabulary filters do.
 */
@OptIn(ExperimentalLayoutApi::class) // `FlowRow` wraps the chip set for a pointer.
@Composable
private fun LanguageChips(state: CatalogueUiState, actions: CatalogueActions, modifier: Modifier = Modifier) {
    if (state.offeredLanguages.isEmpty()) return
    val texts = LocalAppTexts.current
    val group = Modifier.semantics { contentDescription = texts[TextKey.CATALOGUE_LANGUAGE_FILTER] }
    if (touchClient) {
        Row(
            modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).then(group),
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        ) {
            LanguageChipRow(state, actions)
        }
    } else {
        FlowRow(
            modifier = modifier.fillMaxWidth().then(group),
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
        ) {
            LanguageChipRow(state, actions)
        }
    }
}

/** The chips themselves, emitted into whichever layout the platform asked for. */
@Composable
private fun LanguageChipRow(state: CatalogueUiState, actions: CatalogueActions) {
    val texts = LocalAppTexts.current
    state.offeredLanguages.forEach { language ->
        val selected = language in state.selectedLanguages
        ToggleChip(
            label = texts.languageName(language),
            selected = selected,
            onClick = { actions.onToggleLanguage(language) },
            modifier = Modifier.testTag(catalogueLanguageTag(language)),
            leading = { LanguageDot(language, selected) },
        )
    }
}

/**
 * The chip's decorative dot: the language's hue, ringed with the paper while the
 * chip is selected so it does not disappear into the ink behind it. It carries no
 * words; the chip's label names the language.
 */
@Composable
private fun LanguageDot(language: String, selected: Boolean) {
    val theme = MaterialTheme.colorScheme
    val dot = Modifier.size(LANGUAGE_DOT_SIZE).background(LanguageHues.fill(language, theme), CircleShape)
    Box(if (selected) dot.border(LANGUAGE_DOT_RING, theme.background, CircleShape) else dot)
}

/**
 * What fills the list area: the rows, or — when a query leaves nothing — the
 * query named back with `Clear search`. The header, the search field and the chips
 * stay in place above either, so the reader can widen the list without leaving.
 */
@Composable
private fun CatalogueBody(
    state: CatalogueUiState,
    actions: CatalogueActions,
    covers: CatalogueCoverLoader?,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        if (state.noMatch) {
            NoCatalogueMatch(query = state.query, onClearSearch = actions.onClearSearch)
        } else {
            val list = rememberLazyListState()
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = LektoSpacing.InsidePanel),
            ) {
                itemsIndexed(state.rows, key = { _, row -> catalogueRowTagSuffix(row.entry) }) { index, row ->
                    CatalogueRowItem(
                        row = row,
                        state = state.stateOf(row.entry),
                        last = index == state.rows.lastIndex,
                        covers = covers,
                        onOpen = actions.onOpen,
                    )
                }
            }
            ScrollEdge(list, Modifier.align(Alignment.TopCenter))
        }
    }
}

/**
 * The list's one quiet line (issue #362): the sources the shipped entries name,
 * each with the licence its entries arrive under. It is built from
 * [CatalogueSourceFacts], so it states the asset's own facts rather than a
 * written claim, and a source the pipeline adds appears without an app edit.
 */
@Composable
private fun SourceLine(sources: List<CatalogueSourceFacts>) {
    if (sources.isEmpty()) return
    val texts = LocalAppTexts.current
    val facts = sources.joinToString(" · ") { source -> "${source.name} (${source.licence})" }
    Text(
        text = texts.message(AppMessage.of(TextKey.CATALOGUE_SOURCES, facts)),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LektoSpacing.BetweenRelatedLines)
            .testTag(CATALOGUE_SOURCES_TAG),
    )
}

/** The one no-match state (docs/design.md §7.9, §8): the query in the reader's own words, and the way out. */
@Composable
private fun NoCatalogueMatch(query: String, onClearSearch: () -> Unit) {
    val texts = LocalAppTexts.current
    Column(Modifier.fillMaxWidth().padding(top = LektoSpacing.BetweenSections)) {
        Text(
            text = texts.message(AppMessage.of(TextKey.NO_BOOKS_MATCH_QUERY, query.trim())),
            style = MaterialTheme.typography.bodyLarge,
        )
        TextAction(onClick = onClearSearch, modifier = Modifier.testTag(CATALOGUE_CLEAR_SEARCH_TAG)) {
            Text(texts[TextKey.CLEAR_SEARCH])
        }
    }
}

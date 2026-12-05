@file:Suppress("TooManyFunctions") // The page, its band, its synopsis, its facts and its credit are one surface.

package app.lekto.catalogue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.library.languageCode
import app.lekto.navigation.ShellRailWidth
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.theme.ReadingSnippet
import app.lekto.theme.WIDE_WINDOW_BREAKPOINT
import app.lekto.ui.HAIRLINE_THICKNESS
import app.lekto.ui.ScreenHeader
import app.lekto.ui.ScrollEdge
import app.lekto.ui.TextAction

/** The test tag on the page's back control, so a test can click exactly it. */
internal const val CATALOGUE_BACK_TAG: String = "catalogue-back"

/** The test tag on the header's title, so a test can tell the page from the shell's section. */
internal const val CATALOGUE_BOOK_TITLE_TAG: String = "catalogue-book-title"

/** The plate is 104 dp on a phone and 180 dp on a wide window (docs/design.md §7.9). */
private val PHONE_PLATE_WIDTH = 104.dp
private val WIDE_PLATE_WIDTH = 180.dp

/**
 * The page's wide switch is the app's window breakpoint minus the rail the wide
 * shell has already taken: the page sees the screen area, so at the 1100 dp
 * window it has 900 dp to fill. Below the rail breakpoint the bar takes no width
 * and the page is already narrower than this, so the same figure is right there.
 */
private val WIDE_PAGE_WIDTH = WIDE_WINDOW_BREAKPOINT - ShellRailWidth

/** The air between the plate and the text beside it: 16 dp phone, 32 dp wide. */
private val PHONE_BAND_GAP = 16.dp
private val WIDE_BAND_GAP = 32.dp

/** How far the rule under the plate runs past its edges, and how far the plate sits above it. */
private val PLATE_RULE_OVERHANG = 6.dp
private val PLATE_RULE_GAP = 8.dp

/** The synopsis's measure: 46 characters, approximated at the body size (docs/design.md §7.9). */
private val SYNOPSIS_MEASURE = 344.dp

/** The gaps between the page's blocks, from the design's scale. */
private val BAND_TO_SYNOPSIS = 16.dp
private val SYNOPSIS_TO_FACTS = 24.dp
private val FACTS_RULE_GAP = 14.dp

/** A fact's least width, so an SPDX id wraps instead of squeezing (docs/design.md §7.9). */
private val FACT_MIN_WIDTH = 104.dp

/** The two-fact list's gaps. */
private val FACT_GAP = 20.dp
private val FACT_ROW_GAP = 14.dp

/** The page's controls, so [CatalogueBookScreen] stays a surface rather than a callback list. */
data class CatalogueBookActions(
    val onBack: () -> Unit = {},
    val onDownload: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onDismissFailure: () -> Unit = {},
    val onRead: () -> Unit = {},
    val onBackToCatalogue: () -> Unit = onBack,
    val onOpenSourcePage: () -> Unit = {},
)

/**
 * One **Catalogue Entry**'s fourth cover (issue #363; docs/design.md §7.9): the
 * **Catalogue plate** on its rule at 104 dp (180 dp on a wide window), the title,
 * the **Author** and the language banded beside it on a phone; the source's
 * synopsis in the reading serif at a 46-character measure with a drop cap only
 * when the source supplies one; the `Source` and `Licence` facts; a credit line
 * built from the licence; and an action that opens the edition on its source's
 * page.
 *
 * The header and the fixed [CatalogueActionBar] hold their place while the middle
 * scrolls, so Back is never scrolled away and the book's one download action is
 * always at the foot. The bar reads the same [CatalogueEntryState] as the row that
 * opened the page, so the two can never disagree about the word. [covers] is the
 * source-cover seam: when the entry names a cover the plate is replaced by it,
 * and otherwise the plate stays.
 */
@Composable
@Suppress("LongParameterList") // The entry, its shared state, its actions, its covers and its frame are independent.
internal fun CatalogueBookScreen(
    entry: CatalogueEntry,
    state: CatalogueEntryState,
    actions: CatalogueBookActions,
    modifier: Modifier = Modifier,
    covers: CatalogueCoverLoader? = null,
) {
    val texts = LocalAppTexts.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= WIDE_PAGE_WIDTH
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = texts[TextKey.CATALOGUE],
                backTag = CATALOGUE_BACK_TAG,
                titleTag = CATALOGUE_BOOK_TITLE_TAG,
                onBack = actions.onBack,
            )
            Box(Modifier.fillMaxWidth().weight(1f)) {
                val scroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .padding(horizontal = LektoSpacing.ScreenEdge, vertical = LektoSpacing.InsidePanel),
                ) {
                    if (wide) {
                        WideBody(entry, covers, actions.onOpenSourcePage)
                    } else {
                        PhoneBody(entry, covers, actions.onOpenSourcePage)
                    }
                }
                ScrollEdge(scroll, Modifier.align(Alignment.TopCenter))
            }
            CatalogueActionBar(entry = entry, state = state, wide = wide, actions = actions)
        }
    }
}

/** The wide page: the 180 dp plate spans the metadata and the text beside it. */
@Composable
private fun WideBody(entry: CatalogueEntry, covers: CatalogueCoverLoader?, onOpenSourcePage: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        PlateOnRule(entry, WIDE_PLATE_WIDTH, covers)
        Spacer(Modifier.width(WIDE_BAND_GAP))
        Column(Modifier.weight(1f)) {
            Metadata(entry, wide = true)
            SynopsisBlock(entry)
            FactsBlock(entry)
            CreditBlock(entry, onOpenSourcePage)
        }
    }
}

/** The phone page: the 104 dp plate banded beside title, author and language, then the text full width. */
@Composable
private fun PhoneBody(entry: CatalogueEntry, covers: CatalogueCoverLoader?, onOpenSourcePage: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            PlateOnRule(entry, PHONE_PLATE_WIDTH, covers)
            Spacer(Modifier.width(PHONE_BAND_GAP))
            Box(Modifier.weight(1f)) { Metadata(entry, wide = false) }
        }
        SynopsisBlock(entry)
        FactsBlock(entry)
        CreditBlock(entry, onOpenSourcePage)
    }
}

/** The plate sitting on its own 1 dp rule, which runs a little past each side (docs/design.md §7.9). */
@Composable
private fun PlateOnRule(entry: CatalogueEntry, width: Dp, covers: CatalogueCoverLoader?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CatalogueFace(
            language = entry.language,
            title = entry.title,
            width = width,
            coverUrl = entry.coverUrl,
            covers = covers,
            coverTag = CATALOGUE_PAGE_COVER_TAG,
        )
        Spacer(Modifier.height(PLATE_RULE_GAP))
        HorizontalDivider(
            modifier = Modifier.width(width + PLATE_RULE_OVERHANG * 2),
            thickness = HAIRLINE_THICKNESS,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

/** The title, the Author when the source names one, and the language band. */
@Composable
private fun Metadata(entry: CatalogueEntry, wide: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = entry.title,
            style = if (wide) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
        )
        entry.author?.let { author ->
            Text(
                text = author,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LanguageBand(entry.language)
    }
}

/** The language appears once on the page, here: its name muted and its two-letter code in full ink. */
@Composable
private fun LanguageBand(language: String) {
    val texts = LocalAppTexts.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = texts.languageName(language),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = languageCode(language),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
        )
    }
}

/** The source's synopsis with its drop cap, only when the entry has one; no placeholder ever fills the gap. */
@Composable
private fun SynopsisBlock(entry: CatalogueEntry) {
    val description = entry.description?.takeIf { text -> text.isNotBlank() } ?: return
    DropCapParagraph(
        text = description,
        style = ReadingSnippet.copy(lineHeight = 24.sp),
        modifier = Modifier
            .padding(top = BAND_TO_SYNOPSIS)
            .widthIn(max = SYNOPSIS_MEASURE)
            .testTag(CATALOGUE_SYNOPSIS_TAG),
    )
}

/** The two facts after the synopsis: the source's display name and the licence verbatim. */
@OptIn(ExperimentalLayoutApi::class) // A long SPDX id wraps instead of squeezing.
@Composable
private fun FactsBlock(entry: CatalogueEntry) {
    val texts = LocalAppTexts.current
    Column(Modifier.fillMaxWidth().padding(top = SYNOPSIS_TO_FACTS)) {
        HorizontalDivider(thickness = HAIRLINE_THICKNESS, color = MaterialTheme.colorScheme.outlineVariant)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = FACTS_RULE_GAP),
            horizontalArrangement = Arrangement.spacedBy(FACT_GAP),
            verticalArrangement = Arrangement.spacedBy(FACT_ROW_GAP),
        ) {
            Fact(label = texts[TextKey.FIELD_SOURCE], value = catalogueSourceName(entry.source))
            if (entry.licence.isNotBlank()) {
                Fact(label = texts[TextKey.FIELD_LICENCE], value = entry.licence)
            }
        }
    }
}

/** One label and its value, at least [FACT_MIN_WIDTH] so the pair never reads as one run-on line. */
@Composable
private fun Fact(label: String, value: String) {
    Column(
        modifier = Modifier.widthIn(min = FACT_MIN_WIDTH),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

/** The credit line built from the entry's own licence, and the action that opens its source page. */
@Composable
private fun CreditBlock(entry: CatalogueEntry, onOpenSourcePage: () -> Unit) {
    val texts = LocalAppTexts.current
    catalogueCredit(texts, entry)?.let { credit ->
        Text(
            text = credit,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = FACTS_RULE_GAP).testTag(CATALOGUE_CREDIT_TAG),
        )
    }
    if (entry.pageUrl.isNotBlank()) {
        TextAction(
            onClick = onOpenSourcePage,
            modifier = Modifier.padding(top = LektoSpacing.BetweenRelatedLines).testTag(CATALOGUE_SOURCE_PAGE_TAG),
        ) {
            Text(texts[TextKey.CATALOGUE_SOURCE_PAGE], textDecoration = TextDecoration.Underline)
        }
    }
}

/** The test tag on the synopsis, so a test can prove a missing source's synopsis draws no block. */
internal const val CATALOGUE_SYNOPSIS_TAG: String = "catalogue-synopsis"

/** The test tag on the credit line. */
internal const val CATALOGUE_CREDIT_TAG: String = "catalogue-credit"

/** The test tag on the action that opens the edition on its source's page. */
internal const val CATALOGUE_SOURCE_PAGE_TAG: String = "catalogue-source-page"

/**
 * The page's credit from the entry's own licence (docs/design.md §7.9): the
 * Author sentence when the source names one, then the licence sentence chosen by
 * the SPDX family — public domain or licensed — with the **Catalogue source**'s
 * display name. A missing licence has no line, because no wording is honest
 * without it.
 */
internal fun catalogueCredit(texts: AppTexts, entry: CatalogueEntry): String? {
    val licence = entry.licence.takeIf { text -> text.isNotBlank() } ?: return null
    val source = catalogueSourceName(entry.source)
    val licenceKey = if (licence.isPublicDomainLicence()) {
        TextKey.CATALOGUE_CREDIT_PUBLIC_DOMAIN
    } else {
        TextKey.CATALOGUE_CREDIT_LICENSED
    }
    val licenceSentence = texts.message(AppMessage.of(licenceKey, source, licence))
    return entry.author?.let { author ->
        texts.message(AppMessage.of(TextKey.CATALOGUE_CREDIT_AUTHOR, author)) + " " + licenceSentence
    } ?: licenceSentence
}

/** Whether [this] SPDX id names a public-domain edition rather than a licensed one. */
private fun String.isPublicDomainLicence(): Boolean {
    val id = lowercase()
    return id.startsWith("cc0") || id.startsWith("pd") || id == "public-domain"
}

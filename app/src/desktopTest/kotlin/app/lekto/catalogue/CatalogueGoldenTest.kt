@file:Suppress("MagicNumber", "TooManyFunctions") // The preview lays out the screens' fixed frames and bar sizes.

package app.lekto.catalogue

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.theme.Dark
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import app.lekto.theme.Sepia
import app.lekto.theme.contentColorOn
import app.lekto.ui.ChipFrame
import app.lekto.ui.FilledAction
import app.lekto.ui.HAIRLINE_THICKNESS
import app.lekto.ui.icons.Check
import app.lekto.ui.icons.ChevronLeft
import app.lekto.ui.icons.LektoIcons
import app.lekto.ui.icons.Search
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * The **Catalogue**'s visual anatomy in the screenshot lane (docs/design.md
 * §7.9; docs/development.md's golden rule): the list's plate, its rows and its
 * one quiet source line, and the book page's plate and action bar.
 *
 * It is text-free, like the Library's and the theme's goldens: glyphs render with
 * the host's fonts and would not verify on another machine. The plate is the
 * production [CataloguePlateFrame] with ink bars where its title and code sit;
 * the rows, the search surface, the chips, the 3 dp rules and the filled action
 * are the screen's own composables and constants, so a hue, a radius, a rule or a
 * spacing step that moves is caught here. The semantics suite covers the words.
 *
 * Record with
 * `scripts/gradlew-locked :app:recordRoborazziDesktop --tests "app.lekto.catalogue.CatalogueGoldenTest"`;
 * verify with `scripts/gradlew-locked :app:desktopTest -Proborazzi.test.verify=true
 * --tests "app.lekto.catalogue.CatalogueGoldenTest"`.
 */
@OptIn(ExperimentalTestApi::class)
class CatalogueGoldenTest {

    @Test
    fun lightList() = listGolden("light", Light)

    @Test
    fun darkList() = listGolden("dark", Dark)

    @Test
    fun sepiaList() = listGolden("sepia", Sepia)

    @Test
    fun lightListWithCover() = listWithCoverGolden("light", Light)

    @Test
    fun darkListWithCover() = listWithCoverGolden("dark", Dark)

    @Test
    fun lightBookPage() = bookPageGolden("light", Light)

    @Test
    fun darkBookPage() = bookPageGolden("dark", Dark)

    private fun listGolden(name: String, theme: ColorScheme) =
        runSkikoComposeUiTest(size = Size(PHONE_WIDTH.value, PHONE_HEIGHT.value)) {
            setContent { LektoTheme(theme = theme) { CatalogueListPreview() } }
            onRoot().captureRoboImage("catalogue-list-$name.png")
        }

    private fun listWithCoverGolden(name: String, theme: ColorScheme) =
        runSkikoComposeUiTest(size = Size(PHONE_WIDTH.value, PHONE_HEIGHT.value)) {
            setContent { LektoTheme(theme = theme) { CatalogueListPreview(covered = true) } }
            onRoot().captureRoboImage("catalogue-list-cover-$name.png")
        }

    private fun bookPageGolden(name: String, theme: ColorScheme) =
        runSkikoComposeUiTest(size = Size(PHONE_WIDTH.value, PHONE_HEIGHT.value)) {
            setContent { LektoTheme(theme = theme) { CatalogueBookPagePreview() } }
            onRoot().captureRoboImage("catalogue-book-page-$name.png")
        }
}

/** The phone preview's window, the size the semantics suites drive the screens at. */
private val PHONE_WIDTH = 360.dp
private val PHONE_HEIGHT = 640.dp

/** A stand-in portrait cover for the cover family: one flat colour is enough to pin its frame and rule. */
private val PREVIEW_COVER: ImageBitmap by lazy {
    ImageBitmap(width = 120, height = 180).also { bitmap ->
        Canvas(bitmap).drawRect(
            left = 0f,
            top = 0f,
            right = bitmap.width.toFloat(),
            bottom = bitmap.height.toFloat(),
            paint = Paint().apply { color = Color(0xFF7A4E3B) },
        )
    }
}

/** A bar where a line of words would be: its height and the share of the width it takes. */
private data class LineBar(val height: Dp, val share: Float)

private val SCREEN_TITLE_BAR = LineBar(height = 24.dp, share = 0.36f)
private val SEARCH_PLACEHOLDER_BAR = LineBar(height = 12.dp, share = 0.34f)
private val CHIP_BAR = LineBar(height = 10.dp, share = 0.5f)
private val TITLE_BAR = LineBar(height = 14.dp, share = 0.58f)
private val AUTHOR_BAR = LineBar(height = 10.dp, share = 0.3f)
private val META_BAR = LineBar(height = 8.dp, share = 0.42f)
private val SOURCES_BAR = LineBar(height = 8.dp, share = 0.62f)
private val SYNOPSIS_BAR = LineBar(height = 11.dp, share = 0.92f)
private val FACT_LABEL_BAR = LineBar(height = 8.dp, share = 0.4f)
private val FACT_VALUE_BAR = LineBar(height = 11.dp, share = 0.7f)
private val PERCENT_BAR = LineBar(height = 9.dp, share = 0.2f)

/** One preview row: the language its plate takes and the state its trailing slot echoes. */
private data class PreviewRow(val language: String, val state: CatalogueEntryState)

private val PREVIEW_ROWS = listOf(
    PreviewRow(language = "en", state = CatalogueEntryState.InLibrary),
    PreviewRow(language = "it", state = CatalogueEntryState.Downloading(0.62f)),
    PreviewRow(language = "fr", state = CatalogueEntryState.Failed),
    PreviewRow(language = "de", state = CatalogueEntryState.NotDownloaded),
)

/**
 * The list's frame: the title, the search surface, the language chips, four rows
 * across four languages and states, and the quiet source line at the foot.
 */
@Composable
private fun CatalogueListPreview(covered: Boolean = false) {
    val theme = MaterialTheme.colorScheme
    Column(
        Modifier
            .size(PHONE_WIDTH, PHONE_HEIGHT)
            .background(theme.background)
            .padding(horizontal = LektoSpacing.ScreenEdge, vertical = LektoSpacing.InsidePanel),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Line(theme.onBackground, SCREEN_TITLE_BAR)
            Box(
                Modifier
                    .width(48.dp)
                    .height(8.dp)
                    .background(theme.onSurfaceVariant, LektoRadii.Control),
            )
        }
        SearchSurface()
        ChipRow()
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = LektoSpacing.BetweenRelatedLines),
        ) {
            PREVIEW_ROWS.forEachIndexed { index, row ->
                RowPreview(row, last = index == PREVIEW_ROWS.lastIndex, covered = covered && index == 0)
            }
        }
        RowPreviewSourceLine()
    }
}

/** The search field's frame: the surface, the hairline, the icon and a muted placeholder bar. */
@Composable
private fun SearchSurface() {
    val theme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LektoSpacing.InsidePanel)
            .heightIn(min = LektoSpacing.TouchTarget)
            .background(theme.surface, LektoRadii.Control)
            .border(HAIRLINE_THICKNESS, theme.outline, LektoRadii.Control)
            .padding(start = LektoSpacing.InsidePanel, end = LektoSpacing.InsideLabelPair),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = LektoIcons.Search,
            contentDescription = null,
            tint = theme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(LektoSpacing.BetweenRows))
        Line(theme.onSurfaceVariant, SEARCH_PLACEHOLDER_BAR)
    }
}

/** Three language chips in the screen's own frame, one selected, with a bar for each label. */
@Composable
private fun ChipRow() {
    val theme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = LektoSpacing.BetweenRelatedLines),
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        listOf(true, false, false).forEach { selected ->
            ChipFrame(selected = selected) {
                Box(
                    Modifier
                        .width(CHIP_BAR.height * 3)
                        .height(CHIP_BAR.height)
                        .background(if (selected) theme.onPrimary else theme.onSurfaceVariant, LektoRadii.Control),
                )
            }
        }
    }
}

/** One row: the plate, the title and author bars, the meta bar and the trailing state slot. */
@Composable
private fun RowPreview(row: PreviewRow, last: Boolean, covered: Boolean = false) {
    val theme = MaterialTheme.colorScheme
    val entry = previewEntry(row.language)
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowFace(row.language, covered)
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
            ) {
                Line(theme.onBackground, TITLE_BAR)
                Line(theme.onSurfaceVariant, AUTHOR_BAR)
                Line(theme.onSurfaceVariant, META_BAR)
            }
            Spacer(Modifier.width(12.dp))
            StateSlot(row)
        }
        when {
            row.state is CatalogueEntryState.Downloading -> CatalogueRowProgress(entry, row.state.fraction)
            !last -> HorizontalDivider(thickness = HAIRLINE_THICKNESS, color = theme.outlineVariant)
        }
    }
}

/** The face a row shows: the source cover when the family exercises one, the plate otherwise. */
@Composable
private fun RowFace(language: String, covered: Boolean) {
    if (!covered) {
        RowPlate(language)
        return
    }
    Image(
        bitmap = PREVIEW_COVER,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .width(CATALOGUE_PLATE_WIDTH)
            .height(CATALOGUE_PLATE_WIDTH * 1.5f)
            .clip(LektoRadii.Control)
            .border(HAIRLINE_THICKNESS, MaterialTheme.colorScheme.outline, LektoRadii.Control),
    )
}

/** A row's plate: the production frame with two ink bars where its title and code sit. */
@Composable
private fun RowPlate(language: String) {
    CataloguePlateFrame(language = language, width = CATALOGUE_PLATE_WIDTH) { look ->
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            InkBar(look.ink, width = CATALOGUE_PLATE_WIDTH * PLATE_TITLE_SHARE, height = CATALOGUE_PLATE_WIDTH * 0.1f)
        }
        InkBar(
            look.ink.copy(alpha = PLATE_CODE_ALPHA),
            width = CATALOGUE_PLATE_WIDTH * PLATE_CODE_SHARE,
            height = CATALOGUE_PLATE_WIDTH * 0.12f,
        )
    }
}

/** The shares of a plate's width its title and its code occupy, as the semantics suite reads them. */
private const val PLATE_TITLE_SHARE = 0.52f
private const val PLATE_CODE_SHARE = 0.28f

/** The plate's code ink is the title's at a reduced alpha (docs/design.md §7.9). */
private const val PLATE_CODE_ALPHA = 0.72f

/** The trailing slot's state mark: the check, the percentage bar, the red dot, or nothing. */
@Composable
private fun StateSlot(row: PreviewRow) {
    val theme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.widthIn(min = LektoSpacing.TouchTarget).heightIn(min = LektoSpacing.TouchTarget),
        contentAlignment = Alignment.CenterEnd,
    ) {
        when (row.state) {
            CatalogueEntryState.InLibrary -> Icon(
                imageVector = LektoIcons.Check,
                contentDescription = null,
                tint = theme.primary,
                modifier = Modifier.size(18.dp),
            )

            is CatalogueEntryState.Downloading -> Line(theme.onSurface, PERCENT_BAR)

            CatalogueEntryState.Failed -> Box(Modifier.size(7.dp).background(theme.error, CircleShape))

            CatalogueEntryState.NotDownloaded -> Unit
        }
    }
}

/** The list's quiet source line, as one muted bar. */
@Composable
private fun RowPreviewSourceLine() {
    val theme = MaterialTheme.colorScheme
    Line(theme.onSurfaceVariant, SOURCES_BAR, top = LektoSpacing.BetweenRelatedLines)
}

/**
 * The book page's frame: the header with its back chevron, the plate on its rule
 * and the metadata beside it, the synopsis and fact bars, and the fixed action
 * bar's filled action over its determinate rule.
 */
@Composable
private fun CatalogueBookPagePreview() {
    val theme = MaterialTheme.colorScheme
    Column(
        Modifier
            .size(PHONE_WIDTH, PHONE_HEIGHT)
            .background(theme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = LektoSpacing.TouchTarget)
                .padding(horizontal = LektoSpacing.ScreenEdge),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = LektoIcons.ChevronLeft,
                contentDescription = null,
                tint = theme.onBackground,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(LektoSpacing.BetweenRows))
            Line(theme.onBackground, SCREEN_TITLE_BAR)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = LektoSpacing.ScreenEdge, vertical = LektoSpacing.InsidePanel),
        ) {
            PageBandPreview()
            SynopsisPreview()
            PageFactsPreview()
            Line(theme.onSurfaceVariant, META_BAR, top = 14.dp)
        }
        ActionBarPreview()
    }
}

/** The phone page's band: the 104 dp plate on its rule and the metadata beside it. */
@Composable
private fun PageBandPreview() {
    val theme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CataloguePlateFrame(language = "it", width = PAGE_PLATE_WIDTH) { look ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    InkBar(look.ink, width = PAGE_PLATE_WIDTH * 0.5f, height = PAGE_PLATE_WIDTH * 0.06f)
                }
                InkBar(
                    look.ink.copy(alpha = PLATE_CODE_ALPHA),
                    width = PAGE_PLATE_WIDTH * 0.2f,
                    height = PAGE_PLATE_WIDTH * 0.08f,
                )
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(
                modifier = Modifier.width(PAGE_PLATE_WIDTH + 12.dp),
                thickness = HAIRLINE_THICKNESS,
                color = theme.outline,
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Line(theme.onBackground, LineBar(height = 20.dp, share = 0.8f))
            Line(theme.onSurfaceVariant, AUTHOR_BAR)
            Line(theme.onSurfaceVariant, META_BAR)
        }
    }
}

/** The synopsis's three lines in the reading ink. */
@Composable
private fun SynopsisPreview() {
    val theme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Line(theme.onBackground, SYNOPSIS_BAR)
        Line(theme.onBackground, SYNOPSIS_BAR, top = 6.dp)
        Line(theme.onBackground, LineBar(height = 11.dp, share = 0.55f), top = 6.dp)
    }
}

/** The facts' hairline and their two pairs of label and value bars. */
@Composable
private fun PageFactsPreview() {
    val theme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        HorizontalDivider(thickness = HAIRLINE_THICKNESS, color = theme.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            FactPreview()
            FactPreview()
        }
    }
}

/** A fixed ink bar, for the words a plate or a control would carry. */
@Composable
private fun InkBar(colour: Color, width: Dp, height: Dp) {
    Box(Modifier.width(width).height(height).background(colour, LektoRadii.Control))
}

/** The book page's plate: 104 dp on a phone, 180 dp on a wide window (docs/design.md §7.9). */
private val PAGE_PLATE_WIDTH = 104.dp

/** One fact's label and value, as two bars. */
@Composable
private fun FactPreview() {
    val theme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.widthIn(min = 104.dp),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
    ) {
        Line(theme.onSurfaceVariant, FACT_LABEL_BAR)
        Line(theme.onSurface, FACT_VALUE_BAR)
    }
}

/**
 * The page's fixed action bar: its top hairline, the determinate rule the same
 * 3 dp track the page shows, and the filled `Download` as a bar in its control.
 */
@Composable
private fun ActionBarPreview() {
    val theme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = HAIRLINE_THICKNESS, color = theme.outlineVariant)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = LektoSpacing.ScreenEdge,
                    end = LektoSpacing.ScreenEdge,
                    top = 12.dp,
                    bottom = 24.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        ) {
            CatalogueActionProgress(title = "", fraction = 0.62f, modifier = Modifier.widthIn(max = 340.dp))
            FilledAction(onClick = {}, modifier = Modifier.widthIn(min = 176.dp).height(LektoSpacing.TouchTarget)) {
                Box(
                    Modifier
                        .width(64.dp)
                        .height(12.dp)
                        .background(contentColorOn(theme.primary), LektoRadii.Control),
                )
            }
        }
    }
}

/** A bar where a line of text would be, with an optional gap above it. */
@Composable
private fun Line(colour: Color, bar: LineBar, top: Dp = 0.dp) {
    Box(
        Modifier
            .padding(top = top)
            .fillMaxWidth(bar.share)
            .height(bar.height)
            .background(colour, LektoRadii.Control),
    )
}

/** The entry whose progress rule the preview draws; only its identity reaches the tag. */
private fun previewEntry(language: String): CatalogueEntry = CatalogueEntry(
    source = "standard_ebooks",
    sourceId = "preview-$language",
    title = "Preview",
    language = language,
    fileUrl = "https://example.com/preview.epub",
    pageUrl = "https://example.com/preview",
    fileName = "preview.epub",
    licence = "CC0-1.0",
)

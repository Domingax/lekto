@file:Suppress("MagicNumber") // The preview lays out the card's frame in design tokens and fixed heights.

package app.lekto.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.theme.Dark
import app.lekto.theme.LanguageHues
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import app.lekto.theme.Sepia
import app.lekto.theme.WIDE_WINDOW_BREAKPOINT
import app.lekto.theme.contentColorOn
import app.lekto.ui.ACTION_ICON_SIZE
import app.lekto.ui.ChipFrame
import app.lekto.ui.HAIRLINE_THICKNESS
import app.lekto.ui.OutlinedAction
import app.lekto.ui.SEARCH_ICON_SIZE
import app.lekto.ui.cardHover
import app.lekto.ui.icons.ChevronRight
import app.lekto.ui.icons.Import
import app.lekto.ui.icons.LektoIcons
import app.lekto.ui.icons.Search
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * The Library's visual anatomy in the screenshot lane, one sheet per **App
 * theme** and one for the desktop grid (issue #337; docs/design.md §7.1).
 *
 * It is deliberately text-free, like the theme and mastery goldens: glyphs are
 * rendered with the host's fonts and would not verify on another machine.
 * Instead it records a shelf of four books across three **Reading languages**:
 * the chrome, the **Sample book**'s card with its mark, the **Resume card** with
 * its larger plate, its facts, its filled action, its hairline and its two
 * snippet lines, then each card's 12 dp surface, hairline, 56 × 76 plate — the
 * first one a solid stand-in for a **Cover**, the others in the language's own
 * hue — its title and `Author · 28 %` as ink bars, its 3 dp rule and its
 * chevron. The phone sheet is one column; the desktop sheet uses the screen's
 * own adaptive grid, so a card is never narrower than its plate and its text.
 * The surface, the radius, the plate frame, the search surface, the spacing and
 * the rule are the screen's own constants and composables; only the words are
 * bars, because glyphs are the one thing a golden cannot pin. A hue, a radius or
 * a spacing step that moves is caught here — the semantics suite covers the text
 * and the cover's fallback.
 *
 * Record with
 * `scripts/gradlew-locked :app:recordRoborazziDesktop --tests "app.lekto.library.LibraryGoldenTest"`;
 * verify with `scripts/gradlew-locked :app:desktopTest -Proborazzi.test.verify=true
 * --tests "app.lekto.library.LibraryGoldenTest"`.
 */
@OptIn(ExperimentalTestApi::class)
class LibraryGoldenTest {

    @Test
    fun lightShelf() = shelfGolden("light", Light)

    @Test
    fun darkShelf() = shelfGolden("dark", Dark)

    @Test
    fun sepiaShelf() = shelfGolden("sepia", Sepia)

    @Test
    fun lightDesktopGrid() = runSkikoComposeUiTest(size = Size(WIDE_WINDOW_BREAKPOINT.value, DESKTOP_HEIGHT.value)) {
        setContent {
            LektoTheme(theme = Light) {
                ShelfPreview(width = WIDE_WINDOW_BREAKPOINT, height = DESKTOP_HEIGHT)
            }
        }
        onRoot().captureRoboImage("library-desktop-light.png")
    }

    /** A card under the pointer: the wash follows its own surface and 12 dp radius, not a row band. */
    @Test
    fun hoveredCard() = runSkikoComposeUiTest(size = Size(SHELF_WIDTH.value, HOVER_HEIGHT.value)) {
        setContent {
            LektoTheme(theme = Light) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Light.background)
                        .padding(LektoSpacing.ScreenEdge),
                ) {
                    CardPreview(PREVIEW_BOOKS.first(), hovered = true)
                }
            }
        }
        onRoot().captureRoboImage("library-hover-light.png")
    }

    private fun shelfGolden(name: String, theme: ColorScheme) =
        runSkikoComposeUiTest(size = Size(SHELF_WIDTH.value, SHELF_HEIGHT.value)) {
            setContent { LektoTheme(theme = theme) { ShelfPreview(width = SHELF_WIDTH, height = SHELF_HEIGHT) } }
            onRoot().captureRoboImage("library-$name.png")
        }
}

/** A book the preview draws: its language, its rule, whether it leads, and whether it carries art. */
private data class PreviewBook(
    val language: String,
    val percent: Int,
    val recentlyRead: Boolean,
    val hasCover: Boolean = false,
)

/** A bar where a line of text would be: its height, and the share of the width it takes. */
private data class LineBar(val height: Dp, val share: Float)

/** Four books across three languages, two of them in the leading group; the first carries art. */
private val PREVIEW_BOOKS = listOf(
    PreviewBook(language = "en", percent = 32, recentlyRead = true, hasCover = true),
    PreviewBook(language = "fr", percent = 4, recentlyRead = true),
    PreviewBook(language = "es", percent = 0, recentlyRead = false),
    PreviewBook(language = "en", percent = 61, recentlyRead = false),
)

/** The phone preview's window; taller than a phone so the sample, block and both groups fit. */
private val SHELF_WIDTH = 360.dp
private val SHELF_HEIGHT = 1160.dp

/** The desktop preview's window: the width where the shell shows its rail, and room for a grid of rows. */
private val DESKTOP_HEIGHT = 900.dp

/** One card and its screen air, for the hover golden. */
private val HOVER_HEIGHT = 160.dp

/** The bars that stand in for a card's title, its second line and the chrome's words. */
private val TITLE_BAR = LineBar(height = 16.dp, share = 0.6f)
private val LINE_BAR = LineBar(height = 12.dp, share = 0.35f)
private val SCREEN_TITLE_BAR = LineBar(height = 24.dp, share = 0.4f)
private val IMPORT_WORD_WIDTH = 56.dp
private val SECTION_HEADING_BAR = LineBar(height = 20.dp, share = 0.3f)
private val SEARCH_PLACEHOLDER_BAR = LineBar(height = 12.dp, share = 0.35f)

/** The vignette's two-letter code, drawn as a bar. */
private val CODE_BAR = 22.dp to 10.dp

/** The resume block's cover stand-in: a solid plate where a real book's art goes. */
private val PREVIEW_COVER_COLOUR = Color(0xFF5C6B52)

/** The block's trash glyph, the filled `Resume`'s word, and its snippet's two lines (issue #288). */
private val TRASH_BAR = 16.dp to 16.dp
private val RESUME_WORD_BAR = 16.dp to 10.dp
private val SNIPPET_BAR = LineBar(height = 12.dp, share = 0.9f)

/**
 * The shelf's frame, drawn without glyphs: the chrome, the **Sample book**'s card,
 * the **Resume card**, and the two groups of cards in the screen's adaptive grid
 * (docs/design.md §7.1; issue #337).
 */
@Composable
private fun ShelfPreview(width: Dp, height: Dp) {
    val theme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .size(width = width, height = height)
            .background(theme.background)
            .padding(horizontal = LektoSpacing.ScreenEdge, vertical = LektoSpacing.InsidePanel),
    ) {
        ShelfHeader()
        SearchSurface()
        FilterChips()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(LIBRARY_CARD_MIN_WIDTH),
            modifier = Modifier.fillMaxWidth().weight(1f).padding(top = LektoSpacing.BetweenRelatedLines),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows),
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows),
        ) {
            item(key = "sample") { SampleCardPreview() }
            fullWidthItem(key = "resume") { ResumeBlockPreview(PREVIEW_BOOKS.first { book -> book.hasCover }) }
            fullWidthItem(key = "recent-heading") { SectionHeading(top = LektoSpacing.BetweenRelatedLines) }
            item(key = "recent") { CardPreview(PREVIEW_BOOKS.filter { book -> book.recentlyRead }.drop(1).first()) }
            fullWidthItem(key = "other-heading") { SectionHeading(top = LektoSpacing.BetweenBlocks) }
            PREVIEW_BOOKS.filterNot { book -> book.recentlyRead }.forEach { book ->
                item(key = "other-${book.language}-${book.percent}") { CardPreview(book) }
            }
        }
    }
}

/** A full-width band: the resume card and a group's heading belong to the shelf, not to one column. */
private fun LazyGridScope.fullWidthItem(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

/** The screen title and the outlined Import button, as bars and the real vector icon. */
@Composable
private fun ShelfHeader() {
    val theme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = LektoSpacing.TouchTarget),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Line(theme.onBackground, SCREEN_TITLE_BAR)
        OutlinedAction(onClick = {}, compact = true) {
            Icon(
                imageVector = LektoIcons.Import,
                contentDescription = null,
                modifier = Modifier.size(ACTION_ICON_SIZE),
            )
            Box(
                Modifier
                    .width(IMPORT_WORD_WIDTH)
                    .height(14.dp)
                    .background(theme.primary, LektoRadii.Control),
            )
        }
    }
}

/**
 * The **Sample book**'s card (issue #278): the card's surface, plate, title with
 * its outlined `Sample` mark and its second line, exactly as the shelf draws it.
 * Like the rest of the preview, the words are bars.
 */
@Composable
private fun SampleCardPreview() {
    val theme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.surface, LektoRadii.Surface)
            .border(HAIRLINE_THICKNESS, theme.outline, LektoRadii.Surface)
            .padding(LektoSpacing.BetweenRows),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlatePreview("en", hasCover = false)
        Spacer(Modifier.width(LektoSpacing.BetweenRows))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Block(theme.onBackground, SAMPLE_TITLE_BAR)
                Spacer(Modifier.width(LektoSpacing.BetweenRelatedLines))
                SampleMarkPreview()
            }
            Line(theme.onSurfaceVariant, LINE_BAR)
        }
        ChevronSlot()
    }
}

/** The mark's frame: the outlined pair the screen draws, with a bar where its word sits. */
@Composable
private fun SampleMarkPreview() {
    val theme = MaterialTheme.colorScheme
    Box(
        Modifier
            .width(SAMPLE_MARK_WIDTH)
            .height(SAMPLE_MARK_HEIGHT)
            .border(HAIRLINE_THICKNESS, theme.outline, LektoRadii.Control),
        contentAlignment = Alignment.Center,
    ) {
        Block(theme.primary, SAMPLE_MARK_BAR)
    }
}

/** The sample preview's title bar, its mark's frame, and the word inside it. */
private val SAMPLE_TITLE_BAR = 120.dp to 16.dp
private val SAMPLE_MARK_WIDTH = 64.dp
private val SAMPLE_MARK_HEIGHT = 20.dp
private val SAMPLE_MARK_BAR = 40.dp to 8.dp

/**
 * The **Resume card**'s frame (issue #288): one card on the surface tone holding
 * the larger plate, the facts, the trash, the filled `Resume`, the hairline and
 * the two snippet lines. The plate, the radius, the rule and the spacing are the
 * screen's own constants; only the words are bars.
 */
@Composable
private fun ResumeBlockPreview(book: PreviewBook) {
    val theme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .background(theme.surface, LektoRadii.Surface)
            .border(HAIRLINE_THICKNESS, theme.outline, LektoRadii.Surface)
            .padding(LektoSpacing.InsidePanel),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Block(
                colour = if (book.hasCover) PREVIEW_COVER_COLOUR else LanguageHues.fill(book.language, theme),
                size = RESUME_COVER_WIDTH to RESUME_COVER_HEIGHT,
            )
            ResumeFactsPreview(book)
            Block(theme.onSurfaceVariant, TRASH_BAR)
        }
        ResumeActionPreview()
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = LektoSpacing.InsidePanel)
                .height(HAIRLINE_THICKNESS)
                .background(theme.outline),
        )
        Column(Modifier.padding(top = LektoSpacing.BetweenRelatedLines)) {
            Line(theme.onSurfaceVariant, SNIPPET_BAR)
            Line(theme.onSurfaceVariant, SNIPPET_BAR)
        }
    }
}

/** The block's filled `Resume` control, as bars. */
@Composable
private fun ResumeActionPreview() {
    val theme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = LektoSpacing.InsidePanel)
            .height(LektoSpacing.TouchTarget)
            .background(theme.primary, LektoRadii.Control),
        contentAlignment = Alignment.Center,
    ) {
        Block(contentColorOn(theme.primary), RESUME_WORD_BAR)
    }
}

/** The block's title, author and line, as bars. */
@Composable
private fun RowScope.ResumeFactsPreview(book: PreviewBook) {
    val theme = MaterialTheme.colorScheme
    Column(
        Modifier
            .weight(1f)
            .padding(start = LektoSpacing.BetweenRows, end = LektoSpacing.TouchTarget),
    ) {
        Line(theme.onBackground, TITLE_BAR)
        Line(theme.onSurfaceVariant, LINE_BAR, top = LektoSpacing.InsideLabelPair)
        Line(theme.onSurfaceVariant, LINE_BAR, top = LektoSpacing.BetweenRelatedLines)
        ProgressRule(bookId = "preview-block", percent = book.percent)
    }
}

/** The search field's frame: the surface, the hairline, the icon and the muted placeholder. */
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
            modifier = Modifier.size(SEARCH_ICON_SIZE),
        )
        Spacer(Modifier.width(LektoSpacing.BetweenRows))
        Line(theme.onSurfaceVariant, SEARCH_PLACEHOLDER_BAR)
    }
}

/**
 * The **Reading state** filter row (issue #200; docs/design.md §7.1): the same
 * [ChipFrame] the rest of the app uses, two chips inked and one on the paper,
 * with a bar where each label would be. The row is what the golden records; the
 * words are the semantics suite's.
 */
@Composable
private fun FilterChips() {
    val theme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = LektoSpacing.BetweenRelatedLines),
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        listOf(true, true, false).forEach { selected ->
            ChipFrame(selected = selected) {
                Box(
                    Modifier
                        .width(CHIP_BAR_WIDTH)
                        .height(CHIP_BAR_HEIGHT)
                        .background(if (selected) theme.onPrimary else theme.onSurfaceVariant, LektoRadii.Control),
                )
            }
        }
    }
}

/** The bars that stand in for a filter chip's word and its box. */
private val CHIP_BAR_WIDTH = 28.dp
private val CHIP_BAR_HEIGHT = 10.dp

/** A group's heading: the serif section title, drawn as a bar, with the gap that parts the groups. */
@Composable
private fun SectionHeading(top: Dp) {
    Column(Modifier.padding(top = top, bottom = LektoSpacing.BetweenRelatedLines)) {
        Line(colour = MaterialTheme.colorScheme.onBackground, bar = SECTION_HEADING_BAR)
    }
}

/**
 * One card's frame (issue #337): the surface at 12 dp, the hairline, the 56 × 76
 * plate, the title and second line, the 3 dp rule and the trailing chevron. The
 * card is separated by the grid's own gap, not by a padding of its own.
 */
@Composable
private fun CardPreview(book: PreviewBook, hovered: Boolean = false) {
    val theme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.surface, LektoRadii.Surface)
            .cardHover(hovered)
            .border(HAIRLINE_THICKNESS, theme.outline, LektoRadii.Surface)
            .padding(LektoSpacing.BetweenRows),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlatePreview(book.language, book.hasCover)
        Spacer(Modifier.width(LektoSpacing.BetweenRows))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair)) {
            Line(theme.onBackground, TITLE_BAR)
            Line(theme.onSurfaceVariant, LINE_BAR)
            if (book.percent >
                0
            ) {
                ProgressRule(bookId = "preview-${book.language}-${book.percent}", percent = book.percent)
            }
        }
        ChevronSlot()
    }
}

/** The trailing slot the screen reserves, with the real chevron centred in it. */
@Composable
private fun ChevronSlot() {
    Box(Modifier.size(LektoSpacing.TouchTarget), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = LektoIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(CARD_CHEVRON_SIZE),
        )
    }
}

/** The card's plate: the production [BookPlate] for a stand-in cover, the hue and a code bar otherwise. */
@Composable
private fun PlatePreview(language: String, hasCover: Boolean) {
    if (hasCover) {
        BookPlate(language = language, cover = PREVIEW_COVER)
        return
    }
    val fill = LanguageHues.fill(language, MaterialTheme.colorScheme)
    Box(
        modifier = Modifier
            .width(BOOK_PLATE_WIDTH)
            .height(BOOK_PLATE_HEIGHT)
            .background(fill, LektoRadii.Control),
        contentAlignment = Alignment.Center,
    ) {
        Block(contentColorOn(fill), CODE_BAR)
    }
}

/**
 * A solid stand-in for a cover: the golden pins the plate's frame and radius,
 * never the pixels of a real book's art, which no two machines share.
 */
private val PREVIEW_COVER: ImageBitmap = ImageBitmap(
    width = BOOK_PLATE_WIDTH.value.toInt(),
    height = BOOK_PLATE_HEIGHT.value.toInt(),
).also { bitmap ->
    Canvas(bitmap).drawRect(
        Rect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat()),
        Paint().apply { color = Color(0xFF5C6B52) },
    )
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

/** A fixed-size block where the vignette's code would be. */
@Composable
private fun Block(colour: Color, size: Pair<Dp, Dp>) {
    val (width, height) = size
    Box(Modifier.width(width).height(height).background(colour, LektoRadii.Control))
}

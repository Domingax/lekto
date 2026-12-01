package app.lekto.catalogue

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.lekto.library.languageCode
import app.lekto.theme.LanguageHues
import app.lekto.theme.LektoRadii
import app.lekto.theme.contentColorOn
import app.lekto.theme.isDarkPaper
import app.lekto.ui.HAIRLINE_THICKNESS

/** The plate's width in a Catalogue row (docs/design.md §7.9). */
internal val CATALOGUE_PLATE_WIDTH: Dp = 48.dp

/** The plate is a book's face, so it is always one and a half times as tall as it is wide. */
internal const val CATALOGUE_PLATE_HEIGHT_RATIO: Float = 1.5f

/** How much of the paper's language hue the field carries (§2.4). */
private const val LIGHT_FIELD_SHARE = 0.24f
private const val DARK_FIELD_SHARE = 0.34f

/** The spine stands out from the field without becoming a second colour (§2.4). */
private const val LIGHT_SPINE_SHARE = 0.80f
private const val DARK_SPINE_SHARE = 0.62f

/** The spine's width: a strip the eye reads at 48 dp without stealing the title's room. */
private val SPINE_WIDTH = 5.dp

/** The title and the code scale with the plate rather than the reader's font size, so a fixed frame holds them. */
private const val TITLE_WIDTH_SHARE = 0.105f
private const val CODE_WIDTH_SHARE = 0.115f
private val MIN_TITLE_SIZE = 8.5.dp
private val MIN_CODE_SIZE = 9.dp
private const val CODE_LETTER_SPACING = 0.14f
private const val CODE_INK_ALPHA = 0.72f
private const val PLATE_LINE_HEIGHT = 1.15f

/** The title's four lines: enough for a real title, never enough to overflow the plate. */
private const val TITLE_LINES = 4

/**
 * The **Catalogue plate** (CONTEXT.md, "Catalogue plate"; docs/design.md §2.4,
 * §7.9): the face the **Catalogue** gives an **Entry**, where a **Book** would
 * have its **Cover**. The **Reading language**'s hue is composed over the paper at
 * 24 % on Light and Sepia and 34 % on Dark, a darker spine runs down the leading
 * edge, and the entry's title and two-letter code sit on the tint.
 *
 * It is decoration. The row's accessible label names the title and the language,
 * and the page's metadata band names them again, so the plate clears its own
 * semantics rather than asking a screen reader to read the same words twice.
 *
 * [width] is 48 dp in a row and 104/180 dp on the book page; the height follows
 * it, and the title and code follow the width, so the same drawing fills every
 * size.
 */
@Composable
internal fun CataloguePlate(
    language: String,
    title: String,
    modifier: Modifier = Modifier,
    width: Dp = CATALOGUE_PLATE_WIDTH,
) {
    CataloguePlateFrame(language, width, modifier) { look ->
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            PlateTitle(title, look.ink, look.titleSize)
        }
        PlateCode(language, look.ink, look.codeSize)
    }
}

/**
 * The plate without its words: the field, the spine, the hairline and the radius,
 * with [words] drawn on the field. [CataloguePlate] is this plus the title and the
 * code; a screenshot golden uses it with ink bars, because glyphs are the one
 * thing a golden cannot pin across machines.
 */
@Composable
internal fun CataloguePlateFrame(
    language: String,
    width: Dp,
    modifier: Modifier = Modifier,
    words: @Composable ColumnScope.(CataloguePlateLook) -> Unit,
) {
    val look = plateLook(language, width)
    Box(
        modifier = modifier
            .width(width)
            .height(width * CATALOGUE_PLATE_HEIGHT_RATIO)
            .clip(LektoRadii.Control)
            .background(look.field)
            .border(HAIRLINE_THICKNESS, MaterialTheme.colorScheme.outline, LektoRadii.Control)
            .clearAndSetSemantics { },
    ) {
        Box(Modifier.fillMaxHeight().width(SPINE_WIDTH).background(look.spine))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            words(look)
        }
    }
}

/** The field, spine, ink and two type sizes one plate is drawn with. */
internal class CataloguePlateLook(
    val field: Color,
    val spine: Color,
    val ink: Color,
    val titleSize: TextUnit,
    val codeSize: TextUnit,
)

/** The plate's colours and sizes for [language] at [width]. */
@Composable
private fun plateLook(language: String, width: Dp): CataloguePlateLook {
    val theme = MaterialTheme.colorScheme
    val hue = LanguageHues.fill(language, theme)
    val dark = isDarkPaper(theme.background)
    val field = lerp(theme.background, hue, if (dark) DARK_FIELD_SHARE else LIGHT_FIELD_SHARE)
    val spine = lerp(theme.background, hue, if (dark) DARK_SPINE_SHARE else LIGHT_SPINE_SHARE)
    val density = LocalDensity.current
    return CataloguePlateLook(
        field = field,
        spine = spine,
        ink = contentColorOn(field),
        titleSize = with(density) { maxOf(MIN_TITLE_SIZE, width * TITLE_WIDTH_SHARE).toSp() },
        codeSize = with(density) { maxOf(MIN_CODE_SIZE, width * CODE_WIDTH_SHARE).toSp() },
    )
}

/** The entry's title on the plate: reading serif, bold, centred, and no taller than the frame. */
@Composable
private fun PlateTitle(title: String, ink: Color, size: TextUnit) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = size,
            lineHeight = size * PLATE_LINE_HEIGHT,
        ),
        color = ink,
        textAlign = TextAlign.Center,
        maxLines = TITLE_LINES,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The **Reading language**'s two-letter code at the plate's foot: the information the hue only decorates. */
@Composable
private fun PlateCode(language: String, ink: Color, size: TextUnit) {
    Text(
        text = languageCode(language),
        style = MaterialTheme.typography.labelMedium.copy(
            fontSize = size,
            letterSpacing = CODE_LETTER_SPACING.em,
        ),
        color = ink.copy(alpha = CODE_INK_ALPHA),
    )
}

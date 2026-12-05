package app.lekto.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.ui.icons.LektoIcons
import app.lekto.ui.icons.X

/**
 * The most of the screen a lookup sheet may cover, so the page and the washed word
 * stay visible. The sheet is content-sized under it: a one-sense word opens much
 * shorter, and a long answer rises to the cap and scrolls inside the body
 * (docs/design.md §7.3, issue #282).
 */
internal const val LOOKUP_SHEET_MAX_HEIGHT_FRACTION: Float = 0.60f

/** The test tag on the drag handle, kept for the panels and tests that name it. */
internal const val LOOKUP_HANDLE_TAG: String = SHEET_HANDLE_TAG

/**
 * The sheet's header band: the title at the content edge and whatever controls
 * sit beside it. The frame lives here so a word and a phrase cannot disagree
 * about where the title starts or where the close action lands.
 */
@Composable
internal fun LookupHeader(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            start = LektoSpacing.InsidePanel,
            end = LektoSpacing.InsideLabelPair,
            top = LektoSpacing.InsideLabelPair,
        ),
        verticalAlignment = Alignment.Top,
        content = content,
    )
}

/**
 * The close action every panel and sheet carries, as the icon the design draws
 * (§7.3, §8). It is a [Pressable] rather than Material's `IconButton`, so it
 * answers with the same ink wash as every other control; the circle is 48 dp on
 * both clients, where `IconButton` is 40 dp under a pointer (issue #340, §9).
 */
@Composable
internal fun PanelCloseButton(onDismiss: () -> Unit, tag: String) {
    Pressable(
        onClick = onDismiss,
        modifier = Modifier.size(LektoSpacing.TouchTarget).testTag(tag),
        shape = CircleShape,
    ) {
        Icon(imageVector = LektoIcons.X, contentDescription = LocalAppTexts.current[TextKey.CLOSE])
    }
}

/** A hairline between two blocks; inset so it parts the content, not the sheet's whole width. */
@Composable
internal fun SheetDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = LektoSpacing.InsidePanel),
        color = MaterialTheme.colorScheme.outline,
    )
}

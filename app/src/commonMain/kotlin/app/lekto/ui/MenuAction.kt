package app.lekto.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import app.lekto.theme.LektoSpacing

/** The air inside a menu action, the rhythm Material's own menu items use. */
private val MenuActionPadding = PaddingValues(
    horizontal = LektoSpacing.BetweenRows,
    vertical = LektoSpacing.BetweenRelatedLines,
)

/**
 * One row of a dropdown menu (docs/design.md §8): full width, the body size, a
 * 48 dp target and the shared [Pressable] answer. Material's `DropdownMenuItem`
 * paints its own centre-started ripple, so the app's menus use this instead and
 * keep the ink wash every other control answers with. The enclosing menu stays
 * Material's; only the row is the app's.
 */
@Composable
internal fun MenuAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Pressable(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        role = Role.Button,
        shape = RectangleShape,
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.fillMaxWidth().padding(MenuActionPadding),
        )
    }
}

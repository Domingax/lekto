@file:Suppress("MagicNumber") // The sheet lays out the snackbar's frame in fixed heights.

package app.lekto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import app.lekto.ui.icons.LektoIcons
import app.lekto.ui.icons.X
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * The snackbar's frame in the screenshot lane (docs/design.md §8; ADR-0059): the
 * message alone, the action, and the pointer client's close. It is text-free like
 * every golden; the words are bars, and the close is the real vector.
 *
 * Record with `scripts/gradlew-locked :app:recordRoborazziDesktop --tests
 * "app.lekto.ui.SnackbarGoldenTest"`; verify with `:app:desktopTest
 * -Proborazzi.test.verify=true --tests "app.lekto.ui.SnackbarGoldenTest"`.
 */
@OptIn(ExperimentalTestApi::class)
class SnackbarGoldenTest {

    @Test
    fun snackbar() = runSkikoComposeUiTest(size = Size(420f, 260f)) {
        setContent {
            LektoTheme(theme = Light) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SnackbarFrame(message = { Bar(width = 180.dp) })
                    SnackbarFrame(
                        message = { Bar(width = 160.dp) },
                        action = { ActionBar() },
                    )
                    SnackbarFrame(
                        message = { Bar(width = 150.dp) },
                        action = { ActionBar() },
                        close = { CloseBar() },
                    )
                }
            }
        }
        onRoot().captureRoboImage("snackbar-light.png")
    }
}

/** A line of the message as a bar. */
@Composable
private fun Bar(width: Dp) {
    Box(
        Modifier
            .width(width)
            .height(14.dp)
            .background(MaterialTheme.colorScheme.inverseOnSurface, LektoRadii.Control),
    )
}

/** The action's 48 dp frame and its label bar. */
@Composable
private fun ActionBar() {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .width(56.dp)
                .height(14.dp)
                .background(MaterialTheme.colorScheme.inversePrimary, LektoRadii.Control),
        )
    }
}

/** The pointer client's close: the real icon in its 48 dp circle. */
@Composable
private fun CloseBar() {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = LektoIcons.X,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.inverseOnSurface,
        )
    }
}

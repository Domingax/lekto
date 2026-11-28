package app.lekto.ui

import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Android's own clock tick (docs/design.md §8; ADR-0053). The platform's haptics
 * setting is still the gate: `performHapticFeedback` honours it, so a reader who
 * turned haptics off gets no tick.
 */
@Composable
internal actual fun rememberHapticTick(): () -> Unit {
    val view = LocalView.current
    return remember(view) {
        {
            if (view.isHapticFeedbackEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
    }
}

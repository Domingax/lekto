package app.lekto.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** A window has no haptic channel: the tick is the one answer a pointer never gets (docs/design.md §8). */
@Composable
internal actual fun rememberHapticTick(): () -> Unit = remember { {} }

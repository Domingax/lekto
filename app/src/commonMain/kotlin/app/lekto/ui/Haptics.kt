package app.lekto.ui

import androidx.compose.runtime.Composable

/**
 * The platform's own answer to a primary press (ADR-0053; docs/design.md §8): a
 * thumb gets a tick, a mouse gets nothing.
 *
 * The tick is an event, not a duration: the prototype's 8 ms vibration is a
 * browser idiom, and the native client asks the platform for its own
 * `CLOCK_TICK` instead. A window has no haptic channel, so the desktop's tick is
 * a no-op. The call site decides which actions are primary; rows and text actions
 * do not tick, a filled action and the shell's sections do.
 */
@Composable
internal expect fun rememberHapticTick(): () -> Unit

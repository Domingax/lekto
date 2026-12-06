package app.lekto

import com.sun.jna.Library
import com.sun.jna.Native

/**
 * Tells AWT that the Linux window manager does not reparent its windows.
 *
 * AWT assumes a reparenting X11 window manager (one that wraps each client in a
 * decoration frame) and, when it believes it is talking to one, it keeps the
 * window at the size it first requested: a tiling or scrolling compositor's
 * later `ConfigureNotify` is not applied, so the client keeps painting an
 * 800 × 600 (the default [androidx.compose.ui.window.WindowState] size) corner
 * of a much larger tile. The JDK's own detection knows only a short, hard-coded
 * list of window managers (Compiz, Looking Glass, cwm), so neither Umbriel,
 * Niri, Sway, Hyprland nor the other tiling compositors are recognised
 * (JDK-8058197).
 *
 * The documented escape hatch is the `_JAVA_AWT_WM_NONREPARENTING` environment
 * variable, which AWT reads once through the C library's `getenv` before it
 * creates its first window. Java cannot set its own environment, so this sets
 * it through JNA, from `main()` and before anything loads AWT. On Windows and
 * macOS there is no X11 and nothing to do.
 */
internal fun treatWindowManagerAsNonReparenting() {
    if (!System.getProperty("os.name").lowercase().contains("linux")) return
    // Any value, including "0", means true to AWT; leave an explicit choice alone.
    if (System.getenv(NON_REPARENTING_WM_ENV) != null) return
    runCatching {
        Native.load("c", LibC::class.java).setenv(NON_REPARENTING_WM_ENV, "1", SETENV_OVERWRITE)
    }
}

/** The environment variable AWT's X11 toolkit reads to skip reparenting assumptions. */
private const val NON_REPARENTING_WM_ENV = "_JAVA_AWT_WM_NONREPARENTING"

/** `setenv`'s `overwrite` argument: replace an existing value. */
private const val SETENV_OVERWRITE = 1

/** The one C library call this fix needs; JNA already ships for the desktop keychain. */
private interface LibC : Library {
    fun setenv(name: String, value: String, overwrite: Int): Int
}

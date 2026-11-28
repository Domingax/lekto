package app.lekto.ui

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import app.lekto.navigation.Destination
import app.lekto.navigation.ScreenMove
import app.lekto.navigation.ShellSection

/**
 * The focus contract of a pushed screen (issue #336; docs/design.md §9, ADR-0053):
 * opening one moves focus to its back control, and closing it hands focus back to
 * the row or card that opened it — or to the section's title when that origin has
 * gone, which is what happens when marking a book finished removes its card.
 *
 * The contract is one value the hosts share, not a per-screen concern. A row names
 * itself when it opens a place ([opened]), a screen registers the control a push
 * should land on (the header's back button, [screenEntry]), and the section roots
 * register their title for the fallback ([sectionTitle]). The host reads the
 * movement and calls [arrive] once the place it is entering has composed.
 *
 * The first composition never moves focus: [ScreenMove.Root] is a no-op, so a
 * launch leaves the keyboard where the platform put it.
 */
@Suppress("TooManyFunctions") // One small function per registration; the class is the focus registry.
internal class FocusReturn {

    private var entry: FocusRequester? = null
    private val origins = mutableMapOf<String, FocusRequester>()
    private val titles = mutableMapOf<ShellSection, FocusRequester>()

    /** The key of the control the user activated to open the next place, until that place arrives. */
    private var opened: String? = null

    /**
     * The origin a pop must return to, one per depth: the row or card that opened
     * the screen now at that depth. It is a stack of its own, so walking back
     * through nested screens returns to each one's own origin in turn.
     */
    private val originsByDepth = mutableListOf<String?>()

    /** Remembers the control that asked for the next place, so a pop can hand focus back to it. */
    fun opened(key: String) {
        opened = key
    }

    /** Records the control a pushed screen lands on — its header's back button. */
    fun registerEntry(requester: FocusRequester) {
        entry = requester
    }

    /** Forgets [requester] when the screen that registered it leaves. */
    fun unregisterEntry(requester: FocusRequester) {
        if (entry === requester) entry = null
    }

    /** Records a row or card under [key], so a pop can find it again when it recomposes. */
    fun registerOrigin(key: String, requester: FocusRequester) {
        origins[key] = requester
    }

    /** Forgets an origin that has left the composition — a book whose card was filtered out. */
    fun unregisterOrigin(key: String, requester: FocusRequester) {
        if (origins[key] === requester) origins.remove(key)
    }

    /** Records a section's title, the place focus lands when the origin is gone. */
    fun registerTitle(section: ShellSection, requester: FocusRequester) {
        titles[section] = requester
    }

    /** Forgets a section's title when the section root leaves the composition. */
    fun unregisterTitle(section: ShellSection, requester: FocusRequester) {
        if (titles[section] === requester) titles.remove(section)
    }

    /**
     * Moves focus for [move] into the place at [depth] the app has just entered. It
     * is called once the entering screen has composed, so a pushed screen's back
     * button and a popped-to row are both there to take it.
     */
    fun arrive(move: ScreenMove, destination: Destination, depth: Int) {
        when (move) {
            ScreenMove.Push -> {
                rememberOrigin(depth, opened)
                focusEntryOrTitle(destination)
            }

            ScreenMove.Pop -> {
                // Focus goes back to whatever opened the screen that is leaving —
                // the origin one depth below the place we land on.
                val key = originsByDepth.getOrNull(depth + 1)
                trimTo(depth)
                focusOriginOrTitle(key, destination)
            }

            ScreenMove.Replace -> {
                rememberOrigin(depth, null)
                focusEntryOrTitle(destination)
            }

            // The bar item that was tapped is already the focused control, and a
            // move that changed nothing has nowhere to send focus.
            ScreenMove.Select -> trimTo(depth)

            ScreenMove.Root -> Unit
        }
        opened = null
    }

    private fun rememberOrigin(depth: Int, key: String?) {
        while (originsByDepth.size <= depth) originsByDepth.add(null)
        originsByDepth[depth] = key
    }

    /** Keeps the origins down to [depth], so a screen that has left cannot be returned to. */
    private fun trimTo(depth: Int) {
        while (originsByDepth.size > depth + 1) originsByDepth.removeAt(originsByDepth.lastIndex)
    }

    private fun focusEntryOrTitle(destination: Destination) {
        if (entry?.requestFocus() == true) return
        focusTitle(destination)
    }

    private fun focusOriginOrTitle(key: String?, destination: Destination) {
        if (key != null && origins[key]?.requestFocus() == true) return
        focusTitle(destination)
    }

    private fun focusTitle(destination: Destination) {
        destination.section?.let { section -> titles[section]?.requestFocus() }
    }
}

/**
 * The focus contract, provided once around the hosted screens. `null` outside the
 * app — a screen preview or a golden — leaves every helper in this file inert.
 */
internal val LocalFocusReturn = staticCompositionLocalOf<FocusReturn?> { null }

/**
 * The requester a pushed screen's first control takes: the layer that is arriving
 * provides it, and the layer leaving is given `null`, so a transition never has two
 * live back buttons asking for the same focus.
 */
internal val LocalScreenEntry = staticCompositionLocalOf<FocusRequester?> { null }

/**
 * Makes a surface the control a push lands on. Applied to the header's back button
 * (or the reader's), it is what [FocusReturn] moves focus to as the screen arrives.
 */
@Composable
internal fun Modifier.screenEntry(): Modifier {
    val focus = LocalFocusReturn.current
    val entry = LocalScreenEntry.current
    if (focus != null && entry != null) {
        DisposableEffect(focus, entry) {
            focus.registerEntry(entry)
            onDispose { focus.unregisterEntry(entry) }
        }
    }
    return if (entry == null) this else focusRequester(entry)
}

/**
 * Registers a row or card as a place focus can come back to. [key] is the control's
 * stable test tag, so the row that recomposes when a screen pops is the same origin
 * the push remembered.
 */
@Composable
internal fun Modifier.focusReturnOrigin(key: String): Modifier {
    val focus = LocalFocusReturn.current ?: return this
    val requester = remember(key) { FocusRequester() }
    DisposableEffect(focus, key, requester) {
        focus.registerOrigin(key, requester)
        onDispose { focus.unregisterOrigin(key, requester) }
    }
    return focusRequester(requester)
}

/**
 * Makes a section's title the place focus lands when the row that opened a screen
 * has gone (docs/design.md §9). The title is programmatically focusable, so the
 * fallback never strands the keyboard on a screen with no control.
 */
@Composable
internal fun Modifier.sectionTitle(section: ShellSection): Modifier {
    val focus = LocalFocusReturn.current ?: return this
    val requester = remember(section) { FocusRequester() }
    DisposableEffect(focus, section, requester) {
        focus.registerTitle(section, requester)
        onDispose { focus.unregisterTitle(section, requester) }
    }
    return focusRequester(requester).focusable()
}

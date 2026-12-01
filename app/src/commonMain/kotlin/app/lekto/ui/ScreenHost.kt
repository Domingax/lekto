package app.lekto.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import app.lekto.navigation.BackStack
import app.lekto.navigation.Destination
import app.lekto.navigation.ScreenMove
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoMotion
import app.lekto.theme.LocalReduceMotion
import app.lekto.theme.MotionPolicy
import kotlin.math.roundToInt

/**
 * The screen host (issue #336; docs/design.md §8, §9; ADR-0053): a pushed screen
 * enters from the trailing edge over 300 ms while the base travels
 * [LektoMotion.PUSH_PARALLAX] behind it, a pop reverses that, and a section switch
 * or a `replace` crosses over. The first composition animates nothing, because
 * motion only answers an action.
 *
 * The host owns the two layers of a move, not the screens: [content] renders a
 * place, the incoming layer is the only one that can take focus, and the layer
 * leaving is [inert] — no focus, no semantics, no pointer — so neither a tap, a
 * keyboard nor a screen reader can reach behind the screen that is arriving.
 *
 * Focus is part of the move: a push sends it to the new screen's back control (or
 * its title when it has no header), and a pop hands it back to the row or card that
 * opened the screen, or to the section's title when that origin has gone. The
 * whole contract lives in [FocusReturn]; the host only reports the move.
 *
 * The shell renders this host inside its screen area, which is why the phone bar
 * and the desktop rail keep their place while a section screen moves.
 */
@Composable
internal fun ScreenHost(stack: BackStack, modifier: Modifier = Modifier, content: @Composable (Destination) -> Unit) {
    val focus = LocalFocusReturn.current
    val announce = LocalAnnouncer.current
    val texts = LocalAppTexts.current
    val policy = MotionPolicy(LocalReduceMotion.current)
    val entry = remember(stack) { FocusRequester() }
    var previous by remember { mutableStateOf(stack) }
    LaunchedEffect(stack) {
        val move = stack.movementFrom(previous)
        previous = stack
        focus?.arrive(move, stack.current, stack.depth)
        // One sentence per move, spoken by the app's one live region (issue #339):
        // the place the app has just entered, never the two layers mid-transition.
        if (move != ScreenMove.Root) announce?.announce(placeSentence(texts, stack.current))
    }
    AnimatedContent(
        targetState = stack,
        modifier = modifier.fillMaxSize(),
        contentKey = { it.current },
        transitionSpec = { screenTransform(targetState.movementFrom(initialState), policy) },
        label = "screen-host",
    ) { shown ->
        val active = shown.current == stack.current
        Layer(active = active, entry = if (active) entry else null) {
            CompositionLocalProvider(LocalScreenPlace provides shown.current) {
                content(shown.current)
            }
        }
    }
}

/**
 * The reader over the shell (issue #336; docs/design.md §6, §8): it leaves the
 * shell and covers it, so it enters from the trailing edge over the whole window
 * while the shell's screen area travels the same 8 % behind it. The shell keeps
 * its own bar — the bar does not move; only the screen area is [parallax]ed.
 *
 * It enters once per opening: [updateTransition] follows the reader's presence, not
 * every recomposition of the page, so a page turn or a lookup never replays the
 * entrance. A pop reverses it, and a `replace` — the reader's settings link or
 * "See the words" — crosses over instead. Reduced motion resolves the whole thing
 * to a still frame while focus still moves.
 */
@Composable
internal fun ReaderHost(
    place: ReaderPlace,
    modifier: Modifier = Modifier,
    shell: @Composable (parallax: () -> Float) -> Unit,
    content: @Composable (Destination.Reading) -> Unit,
) {
    val focus = LocalFocusReturn.current
    val announce = LocalAnnouncer.current
    val texts = LocalAppTexts.current
    val policy = MotionPolicy(LocalReduceMotion.current)
    val reading = place.reading
    var lastReading by remember { mutableStateOf(reading) }
    var wasReading by remember { mutableStateOf(reading) }
    val transition = updateTransition(targetState = reading != null, label = "reader-host")
    val progress = transition.animateFloat(
        transitionSpec = { readerSpec(policy) },
        label = "reader-progress",
        targetValueByState = { present -> readerProgress(present) },
    )
    val entering = transition.currentState || transition.targetState
    val shown = reading ?: lastReading
    val entry = remember(shown) { FocusRequester() }

    LaunchedEffect(reading) {
        arriveFor(place, wasReading, focus)
        // The reader is not one of the shell's places, so its arrival and its
        // return are announced here rather than by [ScreenHost] (issue #339).
        announcedReaderPlace(place, wasReading)?.let { announced ->
            announce?.announce(placeSentence(texts, announced))
        }
        wasReading = reading
        if (reading != null) lastReading = reading
    }

    Box(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().inert(reading != null)) {
            shell { progress.value * LektoMotion.PUSH_PARALLAX }
        }
        if (entering) {
            ReaderLayer(progress, place, reading, entry, shown, content)
        }
    }
}

/** The reader's layer: the screen that covers the shell, with its one move's travel. */
@Composable
@Suppress("LongParameterList") // The host's travel, its place, its focus and the screen it carries are independent.
private fun ReaderLayer(
    progress: State<Float>,
    place: ReaderPlace,
    reading: Destination.Reading?,
    entry: FocusRequester,
    screen: Destination.Reading?,
    content: @Composable (Destination.Reading) -> Unit,
) {
    // The entering flag is only true while a reader is present or leaving, so a
    // null here has nothing to draw; the guard keeps the invariant local.
    if (screen == null) return
    Layer(
        modifier = Modifier.readerLayer(progress, reading == null && place.move == ScreenMove.Replace),
        active = reading != null,
        entry = entry,
    ) {
        content(screen)
    }
}

/**
 * The reader's place in the app's one move: whether it is open, the shell place it
 * covers, the move that brought it here and how deep it sits, so focus return can
 * find the row that opened it (issue #336).
 */
internal data class ReaderPlace(
    val reading: Destination.Reading?,
    val shellDestination: Destination,
    val move: ScreenMove,
    val depth: Int,
)

/** Moves focus for a reader that has just opened or closed; a `replace` is the shell's move to focus. */
private fun arriveFor(place: ReaderPlace, before: Destination.Reading?, focus: FocusReturn?) {
    when {
        place.reading != null && before == null -> focus?.arrive(ScreenMove.Push, place.reading, place.depth)

        place.reading == null && before != null && place.move == ScreenMove.Pop ->
            focus?.arrive(ScreenMove.Pop, place.shellDestination, place.depth)
    }
}

/**
 * The place a reader's move has just entered, for the live region (issue #339): the
 * reader when it opens, the shell place it uncovers when it pops. A `replace` speaks
 * from [ScreenHost] — the shell's stack moved — so the reader stays silent there and
 * one move is one sentence.
 */
private fun announcedReaderPlace(place: ReaderPlace, before: Destination.Reading?): Destination? = when {
    place.reading != null && before == null -> place.reading
    place.reading == null && before != null && place.move == ScreenMove.Pop -> place.shellDestination
    else -> null
}

/**
 * The one sentence a move speaks (issue #339; `docs/design.md` §8): the place's own
 * title, which is the words a screen reader would have met on the screen's title,
 * and `Reading <title>` for the reader, which has no section title of its own.
 *
 * The flat `when` is a lookup table of the app's places rather than a decision
 * tree, so the complexity rule is suppressed: its branch count is the map of
 * screens, not logic that a reader has to hold at once.
 */
@Suppress("CyclomaticComplexMethod") // One branch per destination: a table, not a decision.
private fun placeSentence(texts: AppTexts, destination: Destination): String = when (destination) {
    is Destination.Reading -> texts.message(AppMessage.of(TextKey.ANNOUNCE_READING, destination.book.title))
    Destination.Library -> texts[TextKey.LIBRARY]
    Destination.Catalogue -> texts[TextKey.CATALOGUE]
    is Destination.CatalogueBook -> texts[TextKey.CATALOGUE]
    is Destination.Vocabulary -> texts[TextKey.VOCABULARY]
    Destination.Settings -> texts[TextKey.SETTINGS]
    Destination.Languages -> texts[TextKey.LANGUAGES]
    Destination.Appearance -> texts[TextKey.SECTION_APPEARANCE]
    Destination.AppLanguage -> texts[TextKey.SECTION_APP_LANGUAGE]
    Destination.ProviderSettings -> texts[TextKey.SECTION_LLM_PROVIDER]
    Destination.VaultSettings -> texts[TextKey.VAULT_AND_SYNC]
    Destination.AnkiSettings -> texts[TextKey.SECTION_ANKI]
    Destination.Attribution -> texts[TextKey.ATTRIBUTION]
    Destination.About -> texts[TextKey.ABOUT]
}

/** The reader's presence as the animation's target: covering the window, or gone. */
private fun readerProgress(present: Boolean): Float = if (present) 1f else 0f

/**
 * One layer of the host: an opaque sheet of the paper, so two screens crossing over
 * never show each other's words, a full-size pointer target, so a tap can never
 * fall through to the layer beneath, the focus seam a header can take, and — when
 * it is not the active layer — everything [inert] takes away.
 */
@Composable
private fun Layer(
    modifier: Modifier = Modifier,
    active: Boolean,
    entry: FocusRequester?,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(if (active) Modifier else Modifier.inert())
            // Claim every point of the layer: a sibling behind is never hit, even
            // where this screen has no control.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Final)
                    }
                }
            },
    ) {
        CompositionLocalProvider(LocalScreenEntry provides entry) { content() }
    }
}

/**
 * The transition a move runs. A push slides the incoming screen in from the
 * trailing edge while the base travels [LektoMotion.PUSH_PARALLAX]; a pop is that
 * reversed, with the outgoing screen above the base so its slide away is the one
 * the eye follows; a section switch and a `replace` cross over. Reduced motion
 * resolves to a still frame.
 */
private fun screenTransform(move: ScreenMove, policy: MotionPolicy): ContentTransform {
    if (!policy.travelEnabled) return EnterTransition.None togetherWith ExitTransition.None
    val slide = tween<IntOffset>(
        durationMillis = LektoMotion.Push.durationMillis,
        easing = LektoMotion.Push.easing,
    )
    val fade = tween<Float>(
        durationMillis = LektoMotion.Push.durationMillis,
        easing = LektoMotion.Push.easing,
    )
    return when (move) {
        ScreenMove.Push -> (
            slideInHorizontally(slide) { width -> width } togetherWith
                slideOutHorizontally(slide) { width -> -parallaxOf(width) }
            ).apply { targetContentZIndex = FOREGROUND }

        ScreenMove.Pop -> (
            slideInHorizontally(slide) { width -> -parallaxOf(width) } togetherWith
                slideOutHorizontally(slide) { width -> width }
            ).apply { targetContentZIndex = BACKGROUND }

        ScreenMove.Select, ScreenMove.Replace -> (
            fadeIn(fade) togetherWith fadeOut(fade)
            ).apply { targetContentZIndex = FOREGROUND }

        ScreenMove.Root -> EnterTransition.None togetherWith ExitTransition.None
    }
}

/** The interval the reader's own push and pop run over. */
private fun readerSpec(policy: MotionPolicy) = if (policy.travelEnabled) {
    tween<Float>(durationMillis = LektoMotion.Push.durationMillis, easing = LektoMotion.Push.easing)
} else {
    snap()
}

/** The reader's place in the move: a slide from the trailing edge, or a crossfade for a replace. */
private fun Modifier.readerLayer(progress: State<Float>, crossfade: Boolean): Modifier = graphicsLayer {
    if (crossfade) {
        alpha = progress.value
    } else {
        translationX = (1f - progress.value) * size.width
    }
}

/** The base's share of the push, as a pixel offset across [width]. */
private fun parallaxOf(width: Int): Int = (width * LektoMotion.PUSH_PARALLAX).roundToInt()

/**
 * The two depths a pushing layer can take: the arriving screen is in front; the
 * screen it covers is behind. They are not `0` and `1` because a layer keeps the
 * z-index it entered with, so a pushed screen is always recognised above any base.
 */
private const val FOREGROUND = 2f
private const val BACKGROUND = -2f

/**
 * Makes a layer unreachable (issue #336; docs/design.md §8, §9): no focus, no
 * semantics, no pointer, over the whole subtree.
 *
 * Compose has no `inert`, so it is three answers at once. `focusProperties` is the
 * one that covers the subtree — its properties reach every focus target down the
 * chain and on child layout nodes. `clearAndSetSemantics {}` is what takes the
 * subtree out of the semantics tree, which `hideFromAccessibility` (the renamed
 * `invisibleToUser`) does not: that only asks a screen reader to skip a node and
 * leaves it findable by a test. And a pointer listener on the initial pass
 * consumes the touch before any control behind the arriving screen can see it.
 */
internal fun Modifier.inert(enabled: Boolean = true): Modifier = if (!enabled) {
    this
} else {
    this
        .focusProperties { canFocus = false }
        .clearAndSetSemantics { }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { change ->
                        change.consume()
                    }
                }
            }
        }
}

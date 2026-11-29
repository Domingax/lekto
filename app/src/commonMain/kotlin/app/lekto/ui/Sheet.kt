@file:Suppress("TooManyFunctions") // One host: its scrim, travel, drag and docked shape.

package app.lekto.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.lekto.navigation.PlatformBackHandler
import app.lekto.theme.LektoMotion
import app.lekto.theme.LocalReduceMotion
import app.lekto.theme.MotionPolicy
import kotlinx.coroutines.launch

/** The share of the paper's ink a raised sheet lays over the page (`docs/design.md` §8). */
internal const val SHEET_SCRIM_ALPHA: Float = 0.28f

/** The test tag on the sheet's drag handle, so a test can start the gesture where a reader would. */
internal const val SHEET_HANDLE_TAG: String = "lookup-handle"

/** How far a drag must travel before it dismisses the sheet (`docs/design.md` §8). */
internal val SHEET_DISMISS_DISTANCE = 92.dp

/** How far a fast flick must travel: a short flick still counts when the finger was moving. */
internal val SHEET_FLICK_DISTANCE = 24.dp

/** How fast a flick must be, in dp per second, before its short travel dismisses the sheet. */
internal val SHEET_DISMISS_VELOCITY = 650.dp

/** The shadow a sheet carries only while a finger drags it. */
internal val SHEET_DRAG_SHADOW = 10.dp

/** The ink share of that transient shadow, the same `10 %` a lifted control takes (§8). */
private const val DRAG_SHADOW_ALPHA = 0.10f

/** The spring a short drag releases back to rest with. */
private const val DRAG_SPRING_DAMPING = 0.75f
private const val DRAG_SPRING_STIFFNESS = 400f

/** The air above the grabber that says where the sheet was raised from. */
private val HANDLE_TOP_AIR = 8.dp

/** The grabber's bar: its width and its height. */
private val HANDLE_WIDTH = 32.dp
private val HANDLE_HEIGHT = 4.dp

/**
 * The way every panel closes: one guarded action, shared through
 * [LocalSheetDismiss]. A Close action, the scrim, `Escape` and Back all run it,
 * so a gesture that arrives twice in one frame still dismisses exactly once.
 */
internal val LocalSheetDismiss = compositionLocalOf<() -> Unit> { {} }

/**
 * The one panel host (ADR-0053; `docs/design.md` §7.2, §7.3, §8). It owns the
 * sheet's whole life: whether it is mounted, how far in it has travelled, the
 * scrim that fades with it, the drag that closes it, `Escape` on desktop, Back on
 * Android, and the focus it takes and hands back.
 *
 * [open] is the caller's intent; the sheet stays mounted for [LektoMotion.SheetOut]
 * after it turns false, so a close has an exit rather than a disappearance.
 * Turning it true again during that exit reverses the travel from wherever it
 * had reached, with no flash. Reduced motion keeps the scrim and the panel but
 * snaps the travel, so nothing slides and no drag shadow is painted.
 *
 * [inColumn] is the desktop shape (issue #199): the panel fills the room it is
 * given, has no scrim and no drag — it was never raised from an edge — but takes
 * the same focus contract. [onHeight] reports the raised sheet's measured height,
 * so the reader can lift its page by the room the panel really takes.
 *
 * [onClosed] runs once the exit has finished and the panel has left the
 * composition. A re-open during the exit cancels it, so it is the signal a caller
 * uses to swap one panel for another only after the first has gone.
 *
 * [content] is the panel's body. A tap that lands between its controls stops on
 * the panel's own surface ([swallowTaps]); only a tap on the scrim dismisses.
 */
@Suppress("LongParameterList") // The host's frame, its shape, its exit and its focus are independent choices.
@Composable
internal fun Sheet(
    open: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    sheetModifier: Modifier = Modifier,
    scrimModifier: Modifier = Modifier,
    inColumn: Boolean = false,
    maxHeightFraction: Float = 0.60f,
    origin: FocusRequester? = null,
    handle: Boolean = true,
    onHeight: (Int) -> Unit = {},
    onClosed: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val policy = MotionPolicy(LocalReduceMotion.current)
    val panelFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val returnFocus = { if (origin != null) origin.requestFocus() else focusManager.clearFocus() }
    val dismiss = rememberDismissRequest(open) {
        returnFocus()
        onDismiss()
    }
    val host = rememberSheetHost(open, policy, panelFocus, origin, onClosed)
    if (!host.mounted) return

    PlatformBackHandler(enabled = open) { dismiss() }
    CompositionLocalProvider(LocalSheetDismiss provides dismiss) {
        if (inColumn) {
            ColumnSheet(
                modifier = modifier,
                sheetModifier = sheetModifier,
                panelFocus = panelFocus,
                content = content,
            )
        } else {
            RaisedSheet(
                open = open,
                dismiss = dismiss,
                policy = policy,
                progress = host.progress,
                modifier = modifier,
                sheetModifier = sheetModifier,
                scrimModifier = scrimModifier,
                maxHeightFraction = maxHeightFraction,
                panelFocus = panelFocus,
                handle = handle,
                onHeight = onHeight,
                content = content,
            )
        }
    }
}

/** The host's mounted state and its one travel value, shared by both shapes. */
private class SheetHost(val mounted: Boolean, val progress: Animatable<Float, *>)

/**
 * The sheet's life, kept out of the drawing code: turn the intent true and it
 * mounts, focuses and rises; turn it false and it leaves before unmounting. A
 * re-open during the exit cancels the leave and reverses from the current travel.
 */
@Suppress("LongParameterList") // The host's intent, its motion, its focus and its close signal are independent.
@Composable
private fun rememberSheetHost(
    open: Boolean,
    policy: MotionPolicy,
    panelFocus: FocusRequester,
    origin: FocusRequester?,
    onClosed: () -> Unit,
): SheetHost {
    val focusManager = LocalFocusManager.current
    val progress = remember { Animatable(0f) }
    var mounted by remember { mutableStateOf(open) }
    val latestClosed by rememberUpdatedState(onClosed)
    LaunchedEffect(open, policy.travelEnabled) {
        if (open) {
            mounted = true
            withFrameNanos { }
            panelFocus.requestFocus()
            withFrameNanos { }
            focusManager.moveFocus(FocusDirection.Next)
            progress.animateToIn(policy)
        } else if (mounted) {
            progress.animateOut(policy)
            mounted = false
            if (origin != null) origin.requestFocus() else focusManager.clearFocus()
            // Only a finished exit reaches here; a re-open cancels this effect.
            latestClosed()
        }
    }
    return SheetHost(mounted, progress)
}

/** The entrance: the design's 380 ms when travel is allowed, its final frame otherwise. */
private suspend fun Animatable<Float, *>.animateToIn(policy: MotionPolicy) {
    if (policy.travelEnabled) {
        animateTo(1f, tween(LektoMotion.SheetIn.durationMillis, easing = LektoMotion.SheetIn.easing))
    } else {
        snapTo(1f)
    }
}

/** The exit: the design's 240 ms, the same timer the unmount waits for. */
private suspend fun Animatable<Float, *>.animateOut(policy: MotionPolicy) {
    if (policy.travelEnabled) {
        animateTo(0f, tween(LektoMotion.SheetOut.durationMillis, easing = LektoMotion.SheetOut.easing))
    } else {
        snapTo(0f)
    }
}

/**
 * The desktop shape: a surface that fills the context column, with no edge to be
 * raised from and therefore no handle, scrim or drag. It still focuses its
 * content and hands focus back when it closes.
 */
@Composable
private fun ColumnSheet(
    modifier: Modifier,
    sheetModifier: Modifier,
    panelFocus: FocusRequester,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxSize().then(sheetModifier).focusRequester(panelFocus).focusable(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.matchParentSize().swallowTaps())
            Column(Modifier.fillMaxSize()) { content() }
        }
    }
}

/** The phone shape: the scrim, then the sheet raised from the bottom edge. */
@Suppress("LongParameterList") // The frame, the drag, the travel and the way out.
@Composable
private fun RaisedSheet(
    open: Boolean,
    dismiss: () -> Unit,
    policy: MotionPolicy,
    progress: Animatable<Float, *>,
    modifier: Modifier,
    sheetModifier: Modifier,
    scrimModifier: Modifier,
    maxHeightFraction: Float,
    panelFocus: FocusRequester,
    handle: Boolean,
    onHeight: (Int) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val theme = MaterialTheme.colorScheme
    var sheetHeightPx by remember { mutableStateOf(0) }
    val drag = rememberSheetDrag(open)
    BoxWithConstraints(modifier.sheetEscape(open, dismiss)) {
        val hiddenPx = hiddenOffset(sheetHeightPx, constraints.maxHeight)
        DismissScrim(
            onDismiss = dismiss,
            modifier = scrimModifier.sheetScrim(progress, drag.offset, sheetHeightPx, theme.scrim),
        )
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxHeight * maxHeightFraction)
                .sheetLayer(progress, drag, hiddenPx, policy, theme)
                .then(sheetModifier)
                .focusRequester(panelFocus)
                .focusable()
                .onSizeChanged { size ->
                    sheetHeightPx = size.height
                    onHeight(size.height)
                },
            color = theme.surface,
            border = BorderStroke(1.dp, theme.outline),
        ) {
            SheetColumn(handle, dismiss, policy, drag) { content() }
        }
    }
}

/** The drag's live value and whether the finger is down, so the shadow is transient. */
private class SheetDrag(val offset: MutableState<Float>, val dragging: MutableState<Boolean>)

/** A fresh drag for a newly opened sheet; a re-open starts at rest. */
@Composable
private fun rememberSheetDrag(open: Boolean): SheetDrag {
    val offset = remember { mutableStateOf(0f) }
    val dragging = remember { mutableStateOf(false) }
    LaunchedEffect(open) { if (open) offset.value = 0f }
    return SheetDrag(offset, dragging)
}

/**
 * The sheet's own surface, its swallow band and its grabber. The surface's tap
 * band stops a tap between controls before it reaches the scrim; children still
 * take their tap first.
 */
@Suppress("LongParameterList") // The surface's handle, its gesture and its content are independent.
@Composable
private fun SheetColumn(
    handle: Boolean,
    dismiss: () -> Unit,
    policy: MotionPolicy,
    drag: SheetDrag,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.matchParentSize().swallowTaps())
        Column(Modifier.fillMaxWidth()) {
            if (handle) {
                DragHandle(
                    dismiss = dismiss,
                    policy = policy,
                    dragY = drag.offset,
                    onDragging = { drag.dragging.value = it },
                )
            }
            content()
        }
    }
}

/** Escape closes a raised sheet on desktop, where there is no system Back. */
private fun Modifier.sheetEscape(open: Boolean, dismiss: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    if (open && event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
        dismiss()
        true
    } else {
        false
    }
}

/** How far the sheet travels to leave the screen: its own height once measured. */
private fun hiddenOffset(sheetHeightPx: Int, maxHeightPx: Int): Float =
    if (sheetHeightPx > 0) sheetHeightPx.toFloat() else maxHeightPx.toFloat().takeIf { it.isFinite() } ?: 0f

/** The scrim fades with the sheet and with the drag that is dismissing it. */
private fun Modifier.sheetScrim(
    progress: Animatable<Float, *>,
    dragY: MutableState<Float>,
    sheetHeightPx: Int,
    ink: androidx.compose.ui.graphics.Color,
): Modifier = graphicsLayer {
    val dragged = if (sheetHeightPx > 0) (dragY.value / sheetHeightPx).coerceIn(0f, 1f) else 0f
    alpha = SHEET_SCRIM_ALPHA * progress.value * (1f - dragged)
}.background(ink)

/** The sheet's travel, and the transient shadow that lifts it only while dragged. */
@Suppress("LongParameterList") // The layer's moving values and the paper its shadow takes.
private fun Modifier.sheetLayer(
    progress: Animatable<Float, *>,
    drag: SheetDrag,
    hiddenPx: Float,
    policy: MotionPolicy,
    theme: androidx.compose.material3.ColorScheme,
): Modifier = graphicsLayer {
    translationY = hiddenPx * (1f - progress.value) + drag.offset.value
    val shadow = if (drag.dragging.value && policy.travelEnabled) SHEET_DRAG_SHADOW.toPx() else 0f
    shadowElevation = shadow
    shape = RectangleShape
    clip = false
    if (shadow > 0f) {
        val ink = theme.onBackground.copy(alpha = DRAG_SHADOW_ALPHA)
        ambientShadowColor = ink
        spotShadowColor = ink
    }
}

/**
 * The grabber, and the one gesture that makes it true: a downward drag follows
 * the finger, dismisses past [SHEET_DISMISS_DISTANCE] or a fast flick past
 * [SHEET_FLICK_DISTANCE], and otherwise springs back to rest.
 */
@Suppress("LongParameterList") // The drag's state, its two thresholds and the sheet's motion policy.
@Composable
private fun DragHandle(
    dismiss: () -> Unit,
    policy: MotionPolicy,
    dragY: MutableState<Float>,
    onDragging: (Boolean) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = HANDLE_TOP_AIR)
            .testTag(SHEET_HANDLE_TAG)
            .then(rememberDismissDrag(policy, dismiss, dragY, onDragging)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(HANDLE_WIDTH)
                .height(HANDLE_HEIGHT)
                .background(MaterialTheme.colorScheme.outline, CircleShape),
        )
    }
}

/** The downward-drag recogniser, with its distance and velocity thresholds and its spring back. */
@Suppress("LongMethod") // One gesture's start, move, end and cancel; splitting hides the thresholds.
@Composable
private fun rememberDismissDrag(
    policy: MotionPolicy,
    dismiss: () -> Unit,
    dragY: MutableState<Float>,
    onDragging: (Boolean) -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val latestDismiss by rememberUpdatedState(dismiss)
    val settled = remember { Animatable(0f) }
    return Modifier.pointerInput(policy.travelEnabled) {
        if (!policy.travelEnabled) return@pointerInput
        val velocity = VelocityTracker()
        val distance = SHEET_DISMISS_DISTANCE.toPx()
        val flick = SHEET_FLICK_DISTANCE.toPx()
        val fast = SHEET_DISMISS_VELOCITY.toPx()
        detectVerticalDragGestures(
            onDragStart = {
                velocity.resetTracking()
                onDragging(true)
            },
            onDragCancel = {
                onDragging(false)
                scope.launch { settled.springBack(dragY) }
            },
            onDragEnd = {
                onDragging(false)
                val speed = velocity.calculateVelocity().y
                val travelled = dragY.value
                if (travelled >= distance || (speed >= fast && travelled >= flick)) {
                    latestDismiss()
                } else {
                    scope.launch { settled.springBack(dragY) }
                }
            },
            onVerticalDrag = { change, amount ->
                velocity.addPosition(change.uptimeMillis, change.position)
                dragY.value = (dragY.value + amount).coerceAtLeast(0f)
                change.consume()
            },
        )
    }
}

/** A released short drag returns to rest with a spring, never a jump. */
private suspend fun Animatable<Float, *>.springBack(dragY: MutableState<Float>) {
    snapTo(dragY.value)
    animateTo(0f, spring(dampingRatio = DRAG_SPRING_DAMPING, stiffness = DRAG_SPRING_STIFFNESS)) {
        dragY.value = value
    }
}

/** The one guarded dismissal: a second gesture in the same frame does nothing. */
@Composable
private fun rememberDismissRequest(open: Boolean, onDismiss: () -> Unit): () -> Unit {
    val latest by rememberUpdatedState(onDismiss)
    var requested by remember { mutableStateOf(false) }
    LaunchedEffect(open) { if (open) requested = false }
    return remember(open, requested, latest) {
        {
            if (open && !requested) {
                requested = true
                latest()
            }
        }
    }
}

/**
 * A docked panel: the **Aa** panel's shape (ADR-0035; `docs/design.md` §7.2).
 * It stays in the reader's column rather than floating over it, so it has no
 * scrim and no drag, but it shares the sheet's 380/240 ms — the band lifts and
 * the page clips as it opens — and the same focus contract. Reduced motion drops
 * the reveal and shows the panel at its final height.
 */
@Suppress("LongParameterList") // The panel's content, its open intent, its origin and its tap are independent.
@Composable
internal fun DockedPanel(
    open: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    origin: FocusRequester? = null,
    content: @Composable () -> Unit,
) {
    val policy = MotionPolicy(LocalReduceMotion.current)
    val panelFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var opened by remember { mutableStateOf(open) }
    val dismiss = rememberDismissRequest(open) {
        if (origin != null) origin.requestFocus() else focusManager.clearFocus()
        onDismiss()
    }
    LaunchedEffect(open) {
        if (open) {
            opened = true
            withFrameNanos { }
            panelFocus.requestFocus()
            withFrameNanos { }
            focusManager.moveFocus(FocusDirection.Next)
        } else if (opened) {
            opened = false
            if (origin != null) origin.requestFocus() else focusManager.clearFocus()
        }
    }
    CompositionLocalProvider(LocalSheetDismiss provides dismiss) {
        AnimatedVisibility(
            visible = open,
            modifier = modifier,
            enter = dockedEnter(policy),
            exit = dockedExit(policy),
        ) {
            Box(Modifier.focusRequester(panelFocus).focusable()) { content() }
        }
    }
}

/** The docked reveal: the band lifts and the page clips over the sheet's 380 ms. */
private fun dockedEnter(policy: MotionPolicy): EnterTransition = if (policy.travelEnabled) {
    expandVertically(
        animationSpec = tween(LektoMotion.SheetIn.durationMillis, easing = LektoMotion.SheetIn.easing),
        expandFrom = Alignment.Bottom,
    )
} else {
    EnterTransition.None
}

/** The docked leave: the same 240 ms, or the final frame under reduced motion. */
private fun dockedExit(policy: MotionPolicy): ExitTransition = if (policy.travelEnabled) {
    shrinkVertically(
        animationSpec = tween(LektoMotion.SheetOut.durationMillis, easing = LektoMotion.SheetOut.easing),
        shrinkTowards = Alignment.Bottom,
    )
} else {
    ExitTransition.None
}

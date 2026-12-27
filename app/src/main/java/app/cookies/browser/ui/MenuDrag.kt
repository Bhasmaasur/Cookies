package app.cookies.browser.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

/**
 * The ⋮ menu in one movement, as in Chrome: put a finger on ⋮ and slide (or just hold), and the menu
 * opens under it; the item you're over lights up, with a tick from the phone for each; let go on one
 * and it's done. Letting go outside the menu closes it. A plain tap opens the menu as before.
 *
 * The touch belongs to the ⋮ button from start to finish; the button tells this where the finger is,
 * and the menu's items say where they are.
 */
class MenuDrag(private val buzz: (Buzz) -> Unit = {}) {
    /** One thing in the menu that can be let go on. */
    class Target(var enabled: Boolean, var onClick: () -> Unit) {
        internal var at: LayoutCoordinates? = null
        /** Where it is now: menus move (open, scroll) under a finger that doesn't. */
        internal fun bounds(): Rect? = at?.takeIf { it.isAttached }?.boundsInRoot()
    }

    /** The finger that opened the menu is still down. */
    var active by mutableStateOf(false)
        private set
    /** What it's over. */
    var hovered by mutableStateOf<Target?>(null)
        private set
    /** How far it is past the menu's far end, px (the menu stretches after it). */
    var beyond by mutableFloatStateOf(0f)
        private set
    /** The finger, in the window. */
    var finger = Offset.Zero
        private set

    /** The menu's card (what you see of it), and what closing it takes; set while it's open. */
    internal var card: LayoutCoordinates? = null
    internal var dismiss: () -> Unit = {}
    internal val targets = LinkedHashSet<Target>()

    private var start = Offset.Zero
    private var armAfter = 0f
    /** The finger has moved far enough from ⋮ to mean something in the menu. */
    internal var armed = false
        private set

    fun begin(at: Offset, armAfterPx: Float, held: Boolean) {
        start = at; finger = at; armAfter = armAfterPx
        armed = false; hovered = null; beyond = 0f
        active = true
        buzz(if (held) Buzz.LONG_PRESS else Buzz.TAP)
    }

    fun moveTo(at: Offset) {
        if (!active) return
        finger = at
        if (!armed && (at - start).getDistance() > armAfter) armed = true
        look()
    }

    /** Finds what's under the finger; also as the menu moves under a finger that's still. */
    internal fun look() {
        if (!active || !armed) return
        val now = targets.firstOrNull { it.enabled && it.bounds()?.contains(finger) == true }
        if (now !== hovered) {
            hovered = now
            if (now != null) buzz(Buzz.TICK)
        }
        val b = card?.takeIf { it.isAttached }?.boundsInRoot()
        beyond = when {
            b == null || b.isEmpty -> 0f
            finger.y > b.bottom -> finger.y - b.bottom
            finger.y < b.top -> finger.y - b.top
            else -> 0f
        }
    }

    /** The finger went up. */
    fun release(at: Offset) {
        if (!active) return
        moveTo(at)
        val chosen = hovered
        val b = card?.takeIf { it.isAttached }?.boundsInRoot()
        val outside = armed && b != null && !b.isEmpty && !b.contains(at)
        end()
        when {
            chosen != null -> { buzz(Buzz.CONFIRM); chosen.onClick() }
            outside -> dismiss()
            // Not moved, or over a line or something greyed out: the menu stays open, to tap in.
        }
    }

    /** Android took the touch away: the menu stays, nothing is chosen. */
    fun cancel() = end()

    private fun end() { active = false; armed = false; hovered = null; beyond = 0f }
}

/** The menu being drawn, for its items; null where a menu isn't dragged through. */
internal val LocalMenuDrag = staticCompositionLocalOf<MenuDrag?> { null }

/** Holding ⋮ this long opens the menu without moving. */
internal const val MENU_HOLD_MS = 320L

/** Opens the menu ([open]) by holding this button, or sliding off it (unless it only opens [held]), and follows the finger from there. */
@Composable
internal fun Modifier.opensMenuByDragging(drag: MenuDrag?, held: Boolean = false, open: () -> Unit): Modifier {
    if (drag == null) return this
    val currentOpen by rememberUpdatedState(open)
    val me = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return this
        .onGloballyPositioned { me[0] = it }
        .pointerInput(drag, held) {
            val slop = viewConfiguration.touchSlop
            val arm = 24.dp.toPx()
            fun root(p: Offset) = me[0]?.takeIf { it.isAttached }?.localToRoot(p) ?: p
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var opened = false
                var now = down.uptimeMillis
                fun start(held: Boolean) { opened = true; drag.begin(root(down.position), arm, held); currentOpen() }
                while (true) {
                    val ev = if (opened) awaitPointerEvent(PointerEventPass.Initial)
                    else withTimeoutOrNull((down.uptimeMillis + MENU_HOLD_MS - now).coerceAtLeast(1L)) { awaitPointerEvent(PointerEventPass.Initial) }
                    if (ev == null) { start(held = true); continue }
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    now = ch.uptimeMillis
                    val up = ch.changedToUpIgnoreConsumed()
                    // An "up" that's used up before anyone saw it is Android taking the touch away.
                    if (up && ch.isConsumed) { drag.cancel(); break }
                    // A plain tap, or not enough yet: the button's own.
                    if (!opened && (up || (ch.position - down.position).getDistance() <= slop)) { if (up) break else continue }
                    if (!opened && held) break
                    if (!opened) start(held = false)
                    ch.consume()
                    if (up) { drag.release(root(ch.position)); break }
                    drag.moveTo(root(ch.position))
                }
            }
        }
}

/** Registers a menu item with the [LocalMenuDrag] it's in, so the finger can be let go on it. */
@Composable
internal fun rememberMenuTarget(enabled: Boolean, onClick: () -> Unit): MenuDrag.Target {
    val drag = LocalMenuDrag.current
    val t = remember { MenuDrag.Target(enabled, onClick) }
    SideEffect { t.enabled = enabled; t.onClick = onClick }
    DisposableEffect(drag) {
        drag?.targets?.add(t)
        onDispose { drag?.targets?.remove(t) }
    }
    return t
}

internal fun Modifier.menuTarget(t: MenuDrag.Target): Modifier = onGloballyPositioned { t.at = it }

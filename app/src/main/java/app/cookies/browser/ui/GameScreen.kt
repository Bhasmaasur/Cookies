package app.cookies.browser.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.cookies.browser.BrowserController
import app.cookies.browser.game.Bits
import app.cookies.browser.game.CookieRoll
import app.cookies.browser.game.CookieRoll.Event
import app.cookies.browser.game.CookieRoll.State
import app.cookies.browser.game.Crumb
import app.cookies.browser.game.Line
import app.cookies.browser.game.Pen
import app.cookies.browser.game.PixelArt
import app.cookies.browser.game.RollingCookie
import app.cookies.browser.game.Stage
import app.cookies.browser.ui.theme.Cookies
import java.util.IdentityHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * A game to pass the time without the internet, in black and white: your cookie (the app icon you chose) rolls along a
 * line and jumps over what stands there. The rules are in [CookieRoll], the picture is in [Stage]; here it moves, and
 * listens to your finger.
 */
@Composable
fun GameScreen(controller: BrowserController) {
    val s = controller.settings
    val calm = Cookies.reduceMotion
    val dark = Cookies.colors.isDark
    val game = remember { CookieRoll() }
    val cookie = rollingCookie(LocalCookieIcon.current)
    val ink = remember { InkPen() }
    val crumbs = remember { ArrayList<Crumb>() }
    var frame by remember { mutableLongStateOf(0L) }
    var state by remember { mutableStateOf(game.state) }
    var paused by remember { mutableStateOf(false) }
    var newBest by remember { mutableStateOf(false) }
    val before = remember { intArrayOf(s.gameBest) }
    val shake = remember { floatArrayOf(0f) }
    /** Seconds since it broke. */
    val since = remember { floatArrayOf(0f) }
    var night by remember { mutableStateOf(dark) }
    // The page you were waiting for has come while you played.
    val waiting = remember { controller.current?.error != null }
    val arrived = waiting && controller.current?.let { it.error == null && !it.loading } == true
    // Nobody touches the screen while waiting for the next jump: it stays on.
    val view = LocalView.current
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false; controller.gameIsLight = null } }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (game.state == State.ROLLING) paused = true }

    fun begin() {
        before[0] = s.gameBest
        newBest = false
        crumbs.clear()
        since[0] = 0f
        game.start()
        state = game.state; paused = false
    }

    fun crumble(n: Int, up: Float, y: Float = game.height + 0.2f) {
        if (calm) return
        repeat(n) {
            val a = Random.nextFloat() * PI.toFloat()
            val v = up * (0.4f + Random.nextFloat() * 0.8f)
            crumbs.add(Crumb(cos(a) * 0.3f, y, cos(a) * v * 0.8f - 1.5f, sin(a) * v, 1 + Random.nextInt(2), 0.9f + Random.nextFloat() * 0.5f))
        }
    }

    fun told(e: Event) {
        when (e) {
            Event.JUMP, Event.LAND -> crumble(3, 2.8f)
            Event.CHIP -> { controller.buzz(Buzz.TICK); crumble(4, 3.5f, game.height + 0.7f) }
            Event.GLAZE -> { controller.buzz(Buzz.TOGGLE_ON); crumble(8, 5f, game.height + 0.7f) }
            Event.CRACK -> { controller.buzz(Buzz.LONG_PRESS); shake[0] = 0.5f; crumble(14, 7f, game.height + 0.6f) }
            Event.OVER -> {
                controller.buzz(Buzz.LONG_PRESS)
                shake[0] = 1f
                crumble(26, 9f, game.height + 0.6f)
                if (game.points > s.gameBest) { newBest = before[0] > 0; s.gameBest = game.points }
            }
            Event.HUNDRED -> controller.buzz(Buzz.SEGMENT)
        }
    }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withInfiniteAnimationFrameNanos { now ->
            val t = if (last == 0L) 0f else ((now - last) / 1e9f).coerceIn(0f, 0.05f)
            last = now
            // Drawn again only while something moves.
            if (!paused && (game.state == State.ROLLING || crumbs.isNotEmpty() || shake[0] > 0f || (game.state == State.OVER && since[0] < 1f))) {
                game.step(t)
                if (game.events.isNotEmpty()) { game.events.toList().forEach(::told); game.events.clear() }
                shake[0] = (shake[0] - t * 2.6f).coerceAtLeast(0f)
                if (game.state == State.OVER) since[0] += t
                val i = crumbs.iterator()
                while (i.hasNext()) i.next().let { p ->
                    p.left -= t; p.vy -= 26f * t; p.x += (p.vx - if (game.state == State.ROLLING) game.speed else 0f) * t; p.y += p.vy * t
                    if (p.y < 0f) { p.y = 0f; p.vy = -p.vy * 0.35f; p.vx *= 0.6f }
                    if (p.left <= 0f) i.remove()
                }
                if (game.state != state) state = game.state
                frame = now
            }
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .semantics { contentDescription = "Cookie Roll. Tap to jump"; onClick("Jump") { if (game.state == State.ROLLING) game.press() else begin(); true } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    when {
                        paused -> paused = false
                        game.state == State.ROLLING -> game.press()
                        // Not the same tap that came too late to save it.
                        game.state == State.READY || shake[0] <= 0f || calm -> { begin(); game.press() }
                    }
                    waitForUpOrCancellation()
                    game.release()
                }
            },
    ) {
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val kept = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        val left = kept.getLeft(density, direction)
        val top = kept.getTop(density)
        val right = kept.getRight(density, direction)
        val wide = constraints.maxWidth
        val high = constraints.maxHeight
        val stage = remember(wide, high, left, top, right, dark, density) {
            val tall = high > wide
            // One cookie's width: small enough on a narrow phone that there's time to see what's coming.
            val unit = with(density) { (if (tall) (wide.toDp() / 11.5f).coerceIn(30.dp, 54.dp) else (high.toDp() / 6.6f).coerceIn(36.dp, 64.dp)).toPx() }
            Stage(wide, high, max(1, (unit / PixelArt.ONE).roundToInt()), tall, dark, left, top, right)
        }
        LaunchedEffect(stage) { game.ahead = stage.ahead }
        val words = remember(stage, state, paused, newBest) {
            when {
                paused -> stage.words("Paused", "Tap to go on")
                state == State.READY -> stage.words("Cookie Roll", "Tap to jump.", "Hold for a higher jump.", "Stay down when birds fly high")
                state == State.OVER -> stage.words(if (newBest) "A new best!" else "Oh, crumbs!", "${game.points} points, ${game.chips} ${if (game.chips == 1) "chocolate chip" else "chocolate chips"}", "Tap to roll again")
                else -> emptyList()
            }
        }
        // The phone's own clock stays readable, by day and by night.
        SideEffect { controller.gameIsLight = !night }

        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION") frame // read here: a new frame draws this again, and nothing else
            val jolt = if (calm) 0 else (sin(shake[0] * 40f) * shake[0] * 2.6f).roundToInt()
            val fell = if (calm) 9f else 14f * since[0] * since[0]
            ink.on(this) { stage.draw(it, game, cookie, crumbs, words, s.gameBest, arrived, jolt, fell) }
            stage.nightAtClock(game.way).let { if (it != night) night = it }
        }

        // What's written and what can be pressed, for the screen reader and for fingers.
        for (l in words) Box(Modifier.at(l, 0).semantics { text = AnnotatedString(l.words) })
        val room = with(density) { 20.dp.roundToPx() }
        Box(
            Modifier.offset { IntOffset(max(0, stage.close.x - room), max(0, stage.close.y - room)) }.size(with(density) { (11 * stage.dot + 2 * room).toDp() })
                .clickable(null, null, onClickLabel = null, role = Role.Button) { controller.closeScreen() }.semantics { contentDescription = "Leave the game" },
        )
        if (arrived) Box(Modifier.at(stage.open, room).clickable(null, null, role = Role.Button) { controller.closeScreen() }.semantics { text = AnnotatedString(Stage.OPEN) })
    }
}

@Composable
private fun Modifier.at(l: Line, room: Int): Modifier = with(LocalDensity.current) {
    offset { IntOffset(l.x - room, l.y - room) }.size((l.wide + 2 * room).toDp(), (l.high + 2 * room).toDp())
}

/** Draws the stage on the screen. Each small picture is made once by day and once by night, and shown larger without smoothing. */
private class InkPen : Pen {
    private val byDay = IdentityHashMap<Bits, ImageBitmap>()
    private val byNight = IdentityHashMap<Bits, ImageBitmap>()
    private var scope: DrawScope? = null
    private var night = false

    fun on(scope: DrawScope, draw: (Pen) -> Unit) { this.scope = scope; draw(this); this.scope = null }

    override fun box(x: Int, y: Int, wide: Int, high: Int, ink: Boolean) {
        scope?.drawRect(if (ink != night) Color.Black else Color.White, Offset(x.toFloat(), y.toFloat()), Size(wide.toFloat(), high.toFloat()))
    }

    override fun picture(bits: Bits, x: Int, y: Int, k: Int) {
        val image = (if (night) byNight else byDay).getOrPut(bits) { bits.image(night) }
        scope?.drawImage(image, dstOffset = IntOffset(x, y), dstSize = IntSize(bits.wide * k, bits.high * k), filterQuality = FilterQuality.None)
    }

    override fun within(from: Int, to: Int, night: Boolean, draw: () -> Unit) {
        val outer = scope ?: return
        this.night = night
        outer.clipRect(left = from.toFloat(), right = min(to.toFloat(), outer.size.width)) { scope = this; draw() }
        scope = outer
    }
}

private fun Bits.image(night: Boolean): ImageBitmap {
    val black = 0xFF000000.toInt()
    val white = 0xFFFFFFFF.toInt()
    val points = IntArray(wide * high) { i -> when (on[i]) { Bits.INK -> if (night) white else black; Bits.PAPER -> if (night) black else white; else -> 0 } }
    return Bitmap.createBitmap(points, wide, high, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Your icon's cookie in black and white, in sixteen steps of a turn. */
@Composable
private fun rollingCookie(icon: CookieIcon): RollingCookie {
    val context = LocalContext.current
    return remember(icon) {
        val large = runCatching {
            android.graphics.BitmapFactory.decodeResource(context.resources, icon.cookie ?: icon.art, android.graphics.BitmapFactory.Options().apply { inScaled = false; inSampleSize = 8 })
        }.getOrNull()
        val fine = 5
        val side = PixelArt.COOKIE * fine
        val out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        val points = IntArray(side * side)
        // Round for the drawn scenes; the cookies have their own shape, with room around it in the picture.
        val round = if (icon.cookie == null) android.graphics.Path().apply { addCircle(side / 2f, side / 2f, side * 0.45f, android.graphics.Path.Direction.CW) } else null
        val whole = if (icon.cookie == null) side.toFloat() else side / 1.12f / (752f / 1536f)
        val from = (side - whole) / 2f
        val turns = List(16) { i ->
            out.eraseColor(0)
            canvas.save()
            canvas.rotate(i * 360f / 16f, side / 2f, side / 2f)
            if (large != null) {
                round?.let { canvas.clipPath(it) }
                canvas.drawBitmap(large, null, android.graphics.RectF(from, from, from + whole, from + whole), paint)
            } else {
                paint.color = 0xFFC98A4B.toInt()
                canvas.drawCircle(side / 2f, side / 2f, side * 0.45f, paint)
            }
            canvas.restore()
            out.getPixels(points, 0, side, 0, 0, side, side)
            PixelArt.cookie(points, PixelArt.COOKIE, fine)
        }
        large?.recycle(); out.recycle()
        RollingCookie(turns)
    }
}

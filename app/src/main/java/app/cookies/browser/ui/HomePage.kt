package app.cookies.browser.ui

import androidx.compose.foundation.Image
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import app.cookies.browser.ui.theme.turned
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import app.cookies.browser.data.Quote
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.ui.theme.Cookies
import java.time.LocalTime
import androidx.compose.runtime.getValue

fun greeting(hour: Int = LocalTime.now().hour) = when (hour) {
    in 5..11 -> "Morning"
    in 12..16 -> "Afternoon"
    in 17..21 -> "Evening"
    else -> "Night"
}

@Composable
fun HomePage(controller: BrowserController) {
    val st = controller.settings
    // Your own greeting name, or else your main account's first name.
    val accountName = controller.accounts.store.main?.name?.trim()?.substringBefore(' ').orEmpty()
    val private = controller.current?.isPrivate == true
    val showReading = st.showQuotes && !private && controller.front?.isPrivate == false && !controller.safety.locked && controller.resumed
    androidx.compose.runtime.LaunchedEffect(showReading) {
        if (showReading) controller.app.quotes.showIfPending(true)
    }
    val who = if (private) "" else st.greetingName.trim().ifBlank { accountName }
    val hello = if (private) "Private tab" else greeting() + if (who.isNotBlank()) ", $who" else ""
    val sh = controller.shields
    val tabId = controller.current?.id
    // Plays once, on the tab the person just opened; switching back to it later shows it still.
    val intro = remember(tabId) { tabId != null && controller.introTabId == tabId }
    HomeContent(
        intro = intro,
        over = remember(tabId) { controller.introOver.takeIf { intro }.also { controller.introOver = null } },
        onLanded = {
            if (controller.introTabId == tabId) controller.introTabId = -1L
            controller.buzz(Buzz.TICK)
        },
        greeting = hello,
        quote = if (!private && st.showQuotes) controller.app.quotes.current else null,
        photo = if (private) null else controller.homePhoto,
        blocked = sh.blockedTotal, upgrades = sh.upgradesTotal, popups = sh.popupsTotal,
        showStats = !private && st.showStats,
        barAtTop = st.addressAtTop,
        barAtBottom = !st.addressAtTop || st.splitToolbar,
        corner = if (!st.addressAtTop && !private && controller.tor.state != app.cookies.browser.tor.TorState.ON) { { AccountButton(controller) } } else null,
    )
}

@Composable
internal fun HomeContent(
    greeting: String,
    quote: Quote? = null,
    photo: ImageBitmap? = null,
    blocked: Long,
    upgrades: Long,
    popups: Long,
    showStats: Boolean = true,
    intro: Boolean = false,
    /** The web page it opens over: it grows up in front of that. From another home page only what's on it moves. */
    over: PageStill? = null,
    onLanded: () -> Unit = {},
    /** Room the floating bar takes, and what sits in the top corner. */
    barAtTop: Boolean = false,
    barAtBottom: Boolean = !barAtTop,
    corner: (@Composable () -> Unit)? = null,
    turn: Turn = remember { Turn() },
    now: () -> Long = System::currentTimeMillis,
) {
    val c = Cookies.colors
    val onPhoto = photo != null
    val play = intro && !Cookies.reduceMotion
    // The opening: the page grows up from the + like a card, the Earth turns in, then the words rise.
    val page = remember { Animatable(if (play && over != null) 0f else 1f) }
    val mark = remember { Animatable(if (play) 0f else 1f) }
    val words = remember { Animatable(if (play) 0f else 1f) }
    val rest = remember { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!play) { if (intro) onLanded(); return@LaunchedEffect }
        delay(40)
        launch { page.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 320f)) }
        launch { delay(110); mark.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 260f)) }
        launch { delay(230); onLanded() }
        launch { delay(190); words.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        launch { delay(300); rest.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
    }
    val density = LocalDensity.current
    val rise = with(density) { 18.dp.toPx() }
    val behind by remember { androidx.compose.runtime.derivedStateOf { over != null && page.value < 1f } }
    Box(Modifier.fillMaxSize()) {
    // The page it came from stays in sight, out of focus and a little darker, until the new one covers it.
    if (behind && over != null) Box(Modifier.fillMaxSize().blur(10.dp).drawBehind { with(over) { paint() }; drawRect(Color.Black.copy(alpha = 0.16f)) })
    BoxWithConstraints(
        Modifier.fillMaxSize().graphicsLayer {
            val p = page.value
            val s = 0.86f + 0.14f * p
            scaleX = s; scaleY = s
            alpha = p.coerceIn(0f, 1f)
            transformOrigin = TransformOrigin(0.5f, 0.94f)
            val r = with(density) { (30.dp * (1f - p).coerceIn(0f, 1f)).toPx() }
            shape = RoundedCornerShape(r)
            clip = p < 1f
            shadowElevation = with(density) { (18.dp * (1f - p).coerceIn(0f, 1f)).toPx() }
        }.background(c.background).homeLight(photo == null),
    ) {
        val minH = maxHeight
        // Large where there's room, and not so large that the words and the numbers no longer fit under it.
        val globe = minOf(maxHeight * 0.25f, maxWidth * 0.54f).coerceIn(104.dp, 260.dp)
        if (photo != null) {
            Image(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            // A soft shade so the greeting and quote stay readable on any photo.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.18f), Color.Black.copy(alpha = 0.45f))),
                ),
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .elastic()
                .verticalScroll(rememberScrollState())
                .heightIn(min = minH)
                .barsPadding(status = true, navigation = true)
                .padding(start = 22.dp, end = 22.dp, top = if (barAtTop) 66.dp else 0.dp, bottom = if (barAtBottom) 66.dp else 0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The Earth, greeting and quote sit in the middle of the page; the address bar is the only search field.
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(24.dp))
            Box(Modifier.graphicsLayer {
                val m = mark.value
                val sc = 0.35f + 0.65f * m
                scaleX = sc; scaleY = sc
                alpha = m.coerceIn(0f, 1f)
                // Its glow reaches past its edges: faded as one picture, that was cut off in a square.
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
            }) { Globe(globe, turn = turn, onPhoto = onPhoto, swing = { 140f * (1f - mark.value) }, now = now) }
            Spacer(Modifier.height(30.dp))
            Text(
                modifier = Modifier.graphicsLayer { alpha = words.value; translationY = rise * (1f - words.value) },
                text = greeting, style = MaterialTheme.typography.displaySmall.copy(shadow = if (onPhoto) TextShadow else null),
                color = if (onPhoto) Color.White else c.text, textAlign = TextAlign.Center,
            )
            AnimatedContent(quote, modifier = Modifier.graphicsLayer { alpha = rest.value; translationY = rise * (1f - rest.value) }, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(200)) }, label = "quote") { q ->
                if (q != null) {
                    Column(Modifier.widthIn(max = 480.dp).padding(top = 10.dp, start = 8.dp, end = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (q.meaning != null || q.lesson) q.text else "“${q.text}”",
                            style = MaterialTheme.typography.bodyLarge.copy(shadow = if (onPhoto) TextShadow else null),
                            color = if (onPhoto) Color.White.copy(alpha = 0.92f) else c.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                        q.meaning?.let { meaning ->
                            Spacer(Modifier.height(8.dp))
                            Text(meaning, style = MaterialTheme.typography.bodyMedium.copy(shadow = if (onPhoto) TextShadow else null),
                                textAlign = TextAlign.Center, color = if (onPhoto) Color.White else c.textSecondary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (q.lesson) q.author else "— ${q.author}", textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium.copy(shadow = if (onPhoto) TextShadow else null),
                            color = if (onPhoto) Color.White.copy(alpha = 0.8f) else c.textTertiary,
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(24.dp))
            if (showStats) Box(Modifier.graphicsLayer { alpha = rest.value; translationY = rise * (1f - rest.value) }) { PrivacyStats(blocked, upgrades, popups) }
            Spacer(Modifier.height(18.dp))
        }
        if (corner != null) Box(Modifier.align(Alignment.TopEnd).barsPadding(status = true).padding(top = 8.dp, end = 14.dp).graphicsLayer { alpha = rest.value }) { corner() }
    }
    }
}

/**
 * What's behind the home page when there's no photo: soft light in the look's own colours, and its scene. It's
 * what the glass bars have to bend. All of it is worked out once for a size and then only painted.
 */
@Composable
internal fun Modifier.homeLight(on: Boolean): Modifier {
    if (!on) return this
    val c = Cookies.colors
    val near = c.mark
    val look = c.look
    val gold = remember(near, c.second) { c.second ?: turned(near, 16f, 0.85f) }
    val rose = remember(near, look) { if (look != null && c.second != null) look.ground else turned(near, -34f, 0.85f) }
    val k = if (c.isDark) 0.30f else 0.26f
    return this.drawWithCache {
        val r = size.maxDimension
        fun glow(colour: Color, strength: Float, x: Float, y: Float, reach: Float) =
            Brush.radialGradient(listOf(colour.copy(alpha = strength), colour.copy(alpha = 0f)), Offset(size.width * x, size.height * y), (r * reach).coerceAtLeast(1f))
        val light = listOf(glow(gold, k, 0.10f, -0.02f, 0.62f), glow(rose, k * 0.85f, 1.02f, 0.30f, 0.52f), glow(near, k * 0.95f, 0.35f, 1.06f, 0.56f))
        val scene = if (look == null || size.minDimension <= 0f) emptyList() else ScenePainter(size.width, size.height, density, near, gold, c.isDark).paint(look.scene)
        val lines = scene.map { if (it.line > 0f) Stroke(it.line, cap = StrokeCap.Round, join = StrokeJoin.Round) else null }
        // Kept as a finished picture on the graphics chip: the Earth's breathing glow above it repaints the page
        // many times a second, and this needn't be drawn again for it.
        val picture = obtainGraphicsLayer().apply { compositingStrategy = CompositingStrategy.Offscreen }
        picture.record {
            light.forEach { drawRect(it) }
            scene.forEachIndexed { i, layer -> lines[i]?.let { drawPath(layer.path, layer.color, style = it) } ?: drawPath(layer.path, layer.color) }
        }
        onDrawBehind { drawLayer(picture) }
    }
}

/** What every page lies on: its background, and in an icon's look a soft light from above in that look's colours. */
@Composable
internal fun Modifier.ground(): Modifier {
    val c = Cookies.colors
    val look = c.look ?: return background(c.background)
    val left = c.mark
    val right = if (c.second != null) look.ground else left
    val k = if (c.isDark) 0.24f else 0.17f
    return this.drawWithCache {
        fun glow(colour: Color, strength: Float, x: Float, y: Float, reach: Float) =
            Brush.radialGradient(listOf(colour.copy(alpha = strength), colour.copy(alpha = strength * 0.36f), colour.copy(alpha = 0f)), Offset(size.width * x, size.width * y), (size.width * reach).coerceAtLeast(1f))
        val one = glow(left, k, 0.05f, -0.10f, 0.95f)
        val two = glow(right, k * 0.9f, 1.0f, -0.05f, 0.85f)
        onDrawBehind { drawRect(c.background); drawRect(one); drawRect(two) }
    }
}

private val TextShadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 8f)

@Composable
private fun PrivacyStats(blocked: Long, upgrades: Long, popups: Long) {
    val c = Cookies.colors
    Row(
        Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .clip(CardShape).background(c.raised.copy(alpha = 0.72f)).glassEdge(CardShape)
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        Stat(formatCount(blocked), "ads & trackers\nblocked")
        Stat(formatCount(upgrades), "upgraded\nto HTTPS")
        Stat(formatCount(popups), "pop-ups\nstopped")
    }
}

@Composable
private fun Stat(value: String, label: String) {
    val c = Cookies.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = c.text)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, textAlign = TextAlign.Center)
    }
}

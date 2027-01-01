package app.cookies.browser.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.cookies.browser.BrowserController
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.reader.Article
import app.cookies.browser.reader.ReadAloud
import app.cookies.browser.ui.icons.Icons
import app.cookies.browser.ui.theme.Cookies
import app.cookies.browser.ui.theme.CookiesColors
import app.cookies.browser.ui.theme.LocalCookies
import app.cookies.browser.ui.theme.SansFamily
import app.cookies.browser.ui.theme.SerifFamily

/** What the article lies on in the reading view. */
enum class Paper(val label: String) {
    APP("App"), WHITE("White"), SEPIA("Sepia"), GREY("Grey"), BLACK("Black");

    internal fun wear(c: CookiesColors): CookiesColors {
        val (page, ink) = when (this) {
            APP -> return c
            WHITE -> Color(0xFFFFFFFF) to Color(0xFF161618)
            SEPIA -> Color(0xFFF6ECD9) to Color(0xFF40301D)
            GREY -> Color(0xFF3A3A3D) to Color(0xFFDADADD)
            BLACK -> Color(0xFF000000) to Color(0xFFB9B9BE)
        }
        val dark = this == GREY || this == BLACK
        return c.copy(
            background = page, surface = lerp(page, ink, 0.06f), raised = lerp(page, ink, if (dark) 0.10f else 0.02f), border = lerp(page, ink, 0.14f),
            text = ink, textSecondary = lerp(ink, page, 0.32f), textTertiary = lerp(ink, page, 0.52f), sheet = lerp(page, ink, if (dark) 0.08f else 0.01f), isDark = dark,
            accentStrong = when (this) { SEPIA -> Color(0xFF8A4A12); WHITE -> if (c.isDark) Color(0xFF9A4A0C) else c.accentStrong; else -> if (c.isDark) c.accentStrong else Color(0xFFF0A35E) },
        )
    }

    companion object { fun of(name: String) = entries.firstOrNull { it.name == name } ?: APP }
}

/** The article of a page, and nothing else of it: in type you choose, and read out if you like. */
@Composable
fun ReaderScreen(controller: BrowserController) {
    val tools = controller.tools
    val s = controller.settings
    val now = tools.article
    // While the screen slides away the article stays on it.
    var kept by remember { mutableStateOf(now) }
    if (now != null) kept = now
    val article = kept ?: return
    DisposableEffect(Unit) { onDispose { if (app.cookies.browser.Screen.READER !in controller.screens) tools.leaveReader() } }
    CompositionLocalProvider(LocalCookies provides Paper.of(s.readerPaper).wear(Cookies.colors)) {
        val c = Cookies.colors
        val voice = tools.voice
        val list = rememberLazyListState()
        val px = with(LocalDensity.current) { 60.dp.toPx() }
        var choosing by remember { mutableStateOf(false) }
        val reading = voice.state != ReadAloud.State.OFF
        // The paragraph being read comes into view, unless you've gone elsewhere yourself.
        LaunchedEffect(voice.at, voice.state) {
            if (voice.state != ReadAloud.State.READING || list.isScrollInProgress) return@LaunchedEffect
            val seen = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == voice.at }
            val end = list.layoutInfo.viewportEndOffset
            if (seen == null || seen.offset + minOf(seen.size, end / 3) > end * 3 / 4 || seen.offset < 0 && seen.offset + seen.size < end / 4) list.animateScrollToItem(voice.at, -(end / 5))
        }
        PageFrame(
            article.site.ifBlank { UrlUtils.displayHost(article.url) }, onBack = { controller.closeScreen() }, gone = { list.titleGone(px) },
            actions = {
                RoundIconButton(Icons.Rounded.FormatSize, "Text and paper", { choosing = true }, size = 42.dp, iconSize = 22.dp)
                RoundIconButton(Icons.Rounded.Share, "Share", { controller.share() }, size = 42.dp, iconSize = 21.dp)
            },
            footer = { ListenBar(controller, article, reading, list.firstVisibleItemIndex) },
        ) { room -> CompositionLocalProvider(LocalLayoutDirection provides if (article.rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            val type = remember(s.readerSize, s.readerSerif) { ReaderType(s.readerSize, s.readerSerif) }
            LazyColumn(
                Modifier.fillMaxSize().elastic(), list, contentPadding = PaddingValues(top = room.calculateTopPadding() + 4.dp, bottom = room.calculateBottomPadding() + 84.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "head") { Head(article, type, lit = reading && voice.at == 0) }
                itemsIndexed(article.pieces, key = { i, _ -> i }, contentType = { _, p -> p::class }) { i, piece ->
                    val lit = reading && voice.at == i + 1
                    Box(Modifier.widthIn(max = 720.dp).fillMaxWidth()) { PieceOf(controller, article, piece, type, lit, if (reading && piece.spoken.isNotEmpty()) { { voice.goTo(i + 1) } } else null) }
                }
            }
        } }
        if (choosing) TypeDialog(controller) { choosing = false }
    }
}

private class ReaderType(percent: Int, serif: Boolean) {
    val k = percent / 100f
    val family = if (serif) SerifFamily else SansFamily
    private fun style(size: Float, line: Float, weight: FontWeight = FontWeight.Normal, family: FontFamily = this.family, track: Float = -0.01f) =
        TextStyle(fontFamily = family, fontWeight = weight, fontSize = (size * k).sp, lineHeight = (size * k * line).sp, letterSpacing = track.em, lineBreak = LineBreak.Paragraph)
    val strong = if (serif) FontWeight.Medium else FontWeight.SemiBold
    val title = style(28f, 1.2f, if (serif) FontWeight.Medium else FontWeight.Bold, track = -0.025f)
    val heading = style(22f, 1.28f, strong, track = -0.02f)
    val small = style(18.5f, 1.32f, strong, track = -0.015f)
    val body = style(18f, 1.6f)
    val caption = style(14.5f, 1.45f)
    val code = style(14.5f, 1.5f, family = FontFamily.Monospace, track = 0f)
}

@Composable
private fun Head(a: Article, type: ReaderType, lit: Boolean) {
    val c = Cookies.colors
    Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 18.dp)) {
        Text(a.title, style = type.title, color = c.text, modifier = Modifier.reads(lit).semantics { heading() })
        Spacer(Modifier.height(10.dp))
        Text(
            listOfNotNull(a.byline.takeIf { it.isNotBlank() }, if (a.minutes == 1) "1 minute" else "${a.minutes} minutes").joinToString(" \u00b7 "),
            style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The paragraph being read out lies on a soft light. */
@Composable
private fun Modifier.reads(lit: Boolean): Modifier {
    val glow by animateColorAsState(if (lit) Cookies.colors.accentStrong.copy(alpha = if (Cookies.colors.isDark) 0.22f else 0.14f) else Color.Transparent, tween(220), label = "reads")
    return drawBehind {
        if (glow.alpha == 0f) return@drawBehind
        val out = 9.dp.toPx()
        drawRoundRect(glow, Offset(-out, -out / 2), Size(size.width + out * 2, size.height + out), androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()))
    }
}

@Composable
private fun PieceOf(controller: BrowserController, a: Article, piece: Article.Piece, type: ReaderType, lit: Boolean, onTap: (() -> Unit)?) {
    val c = Cookies.colors
    val side = 22.dp
    when (piece) {
        is Article.Line -> Box(Modifier.fillMaxWidth().padding(horizontal = 80.dp, vertical = 18.dp).height(1.dp).background(c.text.copy(alpha = 0.16f)))
        is Article.Picture -> PictureOf(controller, a, piece)
        is Article.Table -> TableOf(piece, type)
        is Article.Text -> {
            val text = remember(piece, c.accentStrong) { piece.styled(c.accentStrong, c.fill) { controller.closeScreen(); controller.current?.let { t -> controller.load(t, it, byPage = true) } } }
            val held: @Composable (@Composable () -> Unit) -> Unit = { inside -> if (onTap == null) SelectionContainer { inside() } else inside() }
            val tapped = if (onTap != null) Modifier.tap(ripple = false, scaleTo = 1f, onClick = onTap) else Modifier
            when (piece.kind) {
                Article.Kind.HEADING, Article.Kind.TITLE -> held { Text(text, Modifier.padding(start = side, end = side, top = 20.dp, bottom = 8.dp).then(tapped).reads(lit).semantics { heading() }, style = type.heading, color = c.text) }
                Article.Kind.SMALL_HEADING -> held { Text(text, Modifier.padding(start = side, end = side, top = 14.dp, bottom = 6.dp).then(tapped).reads(lit).semantics { heading() }, style = type.small, color = c.text) }
                Article.Kind.CAPTION -> held { Text(text, Modifier.padding(start = side, end = side, bottom = 18.dp).then(tapped).reads(lit), style = type.caption, color = c.textSecondary) }
                Article.Kind.QUOTE -> held { Text(
                    text, Modifier.padding(start = side, end = side, top = 4.dp, bottom = 14.dp).drawBehind { drawRoundRect(c.accentStrong.copy(alpha = 0.7f), size = Size(3.dp.toPx(), size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())) }
                        .padding(start = 16.dp).then(tapped).reads(lit),
                    style = type.body.copy(fontStyle = FontStyle.Italic), color = c.text.copy(alpha = 0.86f),
                ) }
                Article.Kind.ITEM -> Row(Modifier.padding(start = side + 20.dp * (piece.depth - 1).coerceIn(0, 4), end = side, bottom = 9.dp).then(tapped).reads(lit)) {
                    Text(if (piece.number > 0) "${piece.number}." else "\u2022", style = type.body, color = c.textSecondary, modifier = Modifier.width(if (piece.number > 9) 34.dp else 22.dp))
                    held { Text(text, style = type.body, color = c.text) }
                }
                Article.Kind.CODE -> held { Text(
                    text, Modifier.padding(start = side, end = side, bottom = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).horizontalScroll(rememberScrollState()).padding(14.dp),
                    style = type.code, color = c.text, softWrap = false,
                ) }
                Article.Kind.PARAGRAPH -> held { Text(text, Modifier.padding(start = side, end = side, bottom = 16.dp).then(tapped).reads(lit), style = type.body, color = c.text) }
            }
        }
    }
}

/** The words with their styles; links open in the tab the article came from. */
private fun Article.Text.styled(link: Color, wash: Color, open: (String) -> Unit): AnnotatedString = buildAnnotatedString {
    for (r in runs) {
        val style = SpanStyle(
            fontWeight = if (r.style and Article.BOLD != 0) FontWeight.SemiBold else null, fontStyle = if (r.style and Article.ITALIC != 0) FontStyle.Italic else null,
            fontFamily = if (r.style and Article.CODE != 0) FontFamily.Monospace else null, background = if (r.style and Article.CODE != 0) wash else Color.Unspecified,
            fontSize = if (r.style and (Article.RAISED or Article.LOWERED) != 0) 0.72.em else androidx.compose.ui.unit.TextUnit.Unspecified,
            baselineShift = if (r.style and Article.RAISED != 0) BaselineShift.Superscript else if (r.style and Article.LOWERED != 0) BaselineShift.Subscript else null,
        )
        if (r.link == null) withStyle(style) { append(r.text) }
        else withLink(LinkAnnotation.Clickable(r.link, TextLinkStyles(SpanStyle(color = link))) { open(r.link) }) { withStyle(style) { append(r.text) } }
    }
}

@Composable
private fun PictureOf(controller: BrowserController, a: Article, p: Article.Picture) {
    val c = Cookies.colors
    val wide = with(LocalDensity.current) { 720.dp.roundToPx() }
    val pictures = remember { controller.picturesFor(controller.sessionOf(controller.current)) }
    val picture by produceState(pictures.cachedThumb(p.url), p.url) {
        if (value == null || value!!.width < 300) value = pictures.thumbnail(p.url, a.url, controller.current?.webView?.settings?.userAgentString ?: app.cookies.browser.downloads.DownloadRepository.DEFAULT_UA, minOf(wide, 1280)) ?: value
    }
    val shown = picture
    val ratio = shown?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: p.ratio ?: return
    // A small picture stays small.
    val small = shown != null && shown.width < 260
    Box(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 6.dp, bottom = 14.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.then(if (small) Modifier.width(160.dp) else Modifier.fillMaxWidth()).aspectRatio(ratio.coerceIn(0.4f, 4f)).clip(RoundedCornerShape(18.dp)).background(c.surface)) {
            AnimatedContent(shown, transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(120)) }, label = "picture") { b ->
                if (b != null) Image(b.asImageBitmap(), p.says.ifBlank { null }, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
    }
}

@Composable
private fun TableOf(t: Article.Table, type: ReaderType) {
    val c = Cookies.colors
    val columns = t.rows.maxOf { it.size }
    Column(Modifier.padding(start = 22.dp, bottom = 18.dp).horizontalScroll(rememberScrollState()).padding(end = 22.dp).clip(RoundedCornerShape(16.dp)).background(c.surface)) {
        t.rows.forEachIndexed { y, row ->
            Row(if (y > 0) Modifier.drawBehind { drawRect(c.text.copy(alpha = 0.10f), size = Size(size.width, 0.7.dp.toPx())) } else Modifier) {
                for (x in 0 until columns) Text(
                    row.getOrElse(x) { "" }, Modifier.width(if (columns <= 2) 168.dp else 132.dp).padding(horizontal = 12.dp, vertical = 9.dp),
                    style = if (y == 0) type.caption.copy(fontWeight = FontWeight.SemiBold) else type.caption, color = c.text,
                )
            }
        }
    }
}

/** "Listen", and while it reads: back, stop, on, and how fast. */
@Composable
private fun BoxScope.ListenBar(controller: BrowserController, a: Article, reading: Boolean, firstSeen: Int) {
    val c = Cookies.colors
    val voice = controller.tools.voice
    Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 14.dp)) {
        AnimatedContent(reading, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, contentAlignment = Alignment.Center, label = "listen") { on ->
            if (!on) Row(
                Modifier.height(52.dp).glass(CircleShape, fallback = c.raised, fallbackShadow = 8.dp).tap { controller.tools.listen(if (firstSeen <= 1) 0 else firstSeen - 1) }.padding(start = 18.dp, end = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Listen, null, tint = c.text, modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(10.dp))
                Text("Listen", style = MaterialTheme.typography.titleMedium, color = c.text)
            } else GlassGroup(height = 56.dp) {
                val stopped = voice.state == ReadAloud.State.PAUSED
                RoundIconButton(Icons.Rounded.SkipPrevious, "Previous paragraph", { voice.skip(false) }, size = 50.dp, iconSize = 22.dp)
                RoundIconButton(if (stopped) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, if (stopped) "Go on" else "Pause", { if (stopped) voice.resume() else voice.pause() }, size = 54.dp, iconSize = 28.dp)
                RoundIconButton(Icons.Rounded.SkipNext, "Next paragraph", { voice.skip(true) }, size = 50.dp, iconSize = 22.dp)
                Box(Modifier.size(width = 60.dp, height = 50.dp).clip(CircleShape).tap(onClickLabel = "Reading speed") { voice.setPace(PACES.firstOrNull { it > voice.speed + 0.01f } ?: PACES.first()) }, contentAlignment = Alignment.Center) {
                    Text(paceLabel(voice.speed), style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1)
                }
                RoundIconButton(Icons.Rounded.Close, "Stop reading", { voice.stop() }, size = 50.dp, iconSize = 20.dp, tint = c.textSecondary)
            }
        }
    }
}

private val PACES = listOf(0.8f, 1f, 1.2f, 1.5f, 1.8f, 2.2f)
internal fun paceLabel(v: Float): String = (if (v % 1f == 0f) v.toInt().toString() else "%.1f".format(java.util.Locale.US, v)) + "\u00d7"

@Composable
private fun TypeDialog(controller: BrowserController, close: () -> Unit) {
    val s = controller.settings
    val c = Cookies.colors
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Text and paper") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("A", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    GlassSlider(s.readerSize.toFloat(), { s.readerSize = (it / 10).let { n -> Math.round(n) * 10 } }, 80f..180f, Modifier.weight(1f).padding(horizontal = 12.dp), steps = 9)
                    Text("A", style = MaterialTheme.typography.headlineSmall, color = c.textSecondary)
                }
                Segmented(listOf("Sans", "Serif"), if (s.readerSerif) 1 else 0, inset = 0.dp) { s.readerSerif = it == 1 }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Paper.entries.forEach { p ->
                        val on = Paper.of(s.readerPaper) == p
                        val look = p.wear(LocalCookies.current)
                        Column(Modifier.clip(RoundedCornerShape(16.dp)).tap(buzz = Buzz.TICK, onClickLabel = p.label) { s.readerPaper = p.name }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(46.dp).clip(CircleShape).background(if (p == Paper.APP) c.accentStrong else look.background)
                                    .border(if (on) 2.5.dp else 1.dp, if (on) c.accentStrong else c.text.copy(alpha = 0.2f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { if (p == Paper.APP) Icon(Icons.Rounded.Logo, null, tint = Color.White, modifier = Modifier.size(22.dp)) else Text("Aa", style = MaterialTheme.typography.titleSmall, color = look.text) }
                            Text(p.label, style = MaterialTheme.typography.bodySmall, color = if (on) c.text else c.textSecondary, modifier = Modifier.padding(top = 5.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = tapped(action = close)) { Text("Done") } },
    )
}

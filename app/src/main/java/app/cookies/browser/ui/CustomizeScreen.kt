package app.cookies.browser.ui

import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cookies.browser.BrowserController
import app.cookies.browser.data.ThemeMode
import app.cookies.browser.data.BackgroundTone
import app.cookies.browser.ui.theme.Accent
import app.cookies.browser.ui.theme.onAccentFor
import app.cookies.browser.ui.theme.Cookies
import kotlin.math.roundToInt

@Composable
fun CustomizeScreen(controller: BrowserController) {
    val c = Cookies.colors
    val s = controller.settings
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        TopBar("Customize", onBack = { controller.closeScreen() })
        Column(Modifier.weight(1f).elastic().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            LivePreview(
                toolbarOnTop = s.toolbarOnTop, navButtons = s.showNavButtons, name = s.greetingName, photo = controller.homePhoto,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )

            SectionLabel("Theme")
            Segmented(ThemeMode.entries.map { it.label }, ThemeMode.entries.indexOf(s.themeMode)) {
                s.themeMode = ThemeMode.entries[it]
                controller.applyThemeMode()
                controller.onSettingsChanged()
            }

            val usingPhoto = controller.homePhoto != null && s.matchPhotoColors
            val night = s.themeMode == ThemeMode.NIGHT
            ColourPicker(
                title = "Background colour", options = BackgroundTone.entries, current = s.backgroundTone,
                label = { it.label }, swatch = { Color(it.argb(c.isDark, night)) }, background = true,
            ) { s.backgroundTone = it }
            if (controller.homePhoto != null) {
                Text(
                    "Your photo covers the home page. Remove it to see the background colour there too.",
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }

            SectionLabel("Background photo")
            PhotoRow(controller)
            if (controller.homePhoto != null) {
                SwitchRow(
                    "Match colours to photo",
                    if (night || s.backgroundTone != BackgroundTone.DEFAULT) "Use the accent from your photo"
                    else "Use your photo for the accent and background tint",
                    s.matchPhotoColors, { s.matchPhotoColors = it }, Icons.Rounded.AutoAwesome,
                )
            }

            ColourPicker(
                title = "Accent colour", options = Accent.entries, current = if (usingPhoto) null else Accent.of(s.accent),
                label = { it.label }, swatch = { it.color },
            ) {
                s.accent = it.key
                s.matchPhotoColors = false
            }

            SectionLabel("Layout")
            SwitchRow("Address bar at the top", "Easier to reach with a big phone held in two hands", s.toolbarOnTop, { s.toolbarOnTop = it }, Icons.Rounded.VerticalAlignTop)
            SwitchRow("Back and forward buttons", "Shown beside the address bar", s.showNavButtons, { s.showNavButtons = it }, Icons.Rounded.SwapHoriz)
            SwitchRow("Pull down to refresh", "At the top of a page, pull down to reload it (pages that use the pull themselves keep it)", s.pullToRefresh, { s.pullToRefresh = it }, Icons.Rounded.Refresh)
            SwitchRow("Hide address bar when scrolling", "Slides away as you scroll down a page and comes back as you scroll up", s.hideBarOnScroll, { s.hideBarOnScroll = it }, Icons.Rounded.UnfoldLess)
            SwitchRow("Serif headings", "The calm book-style type for titles", s.serifHeadings, { s.serifHeadings = it }, Icons.Rounded.TextFields)
            SwitchRow(
                "Liquid glass", glassSubtitle(),
                s.liquidGlass, { s.liquidGlass = it }, Icons.Rounded.BlurOn,
            )

            SectionLabel("Home page")
            Text("Your name, for the greeting", style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 20.dp, bottom = 6.dp))
            Box(Modifier.padding(horizontal = 20.dp)) { FieldBox(s.greetingName, { s.greetingName = it.take(30) }, "Optional") }
            Spacer(Modifier.height(14.dp))
            SwitchRow("Privacy stats", "What Shields blocked, on the home page", s.showStats, { s.showStats = it }, Icons.Rounded.BarChart)
            SwitchRow(
                "Quotes", "Show a quote under your greeting",
                s.showQuotes, { s.showQuotes = it; if (it && controller.front?.isPrivate == false) controller.app.quotes.onAppOpened(true) }, Icons.Rounded.FormatQuote,
            )
            Text(
                "Cookies saves quotes from ZenQuotes on your phone in batches. Built-in quotes are available offline.",
                style = MaterialTheme.typography.bodySmall, color = c.textTertiary,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
            )

            SectionLabel("Web pages")
            StepSlider(Icons.Rounded.FormatSize, "Text size", s.textZoom, 70..200, 10, { "$it%" }) {
                s.textZoom = it
                controller.onSettingsChanged()
            }
            SwitchRow("Darken websites", "Shows every site dark, even in Light theme", s.darkenWebsites, {
                s.darkenWebsites = it; controller.onSettingsChanged()
            }, Icons.Rounded.DarkMode)

            SectionLabel("Feel")
            SwitchRow("Reduce motion", "Fewer animations and no glow", s.reduceMotion, { s.reduceMotion = it }, Icons.Rounded.Animation)
            SwitchRow("Haptic feedback", "A gentle tap for buttons, switches, tabs and gestures", s.haptics, { s.haptics = it }, Icons.Rounded.Vibration)
            SwitchRow("Reopen tabs on start", "Otherwise Cookies starts on a fresh home page", s.restoreTabs, { s.restoreTabs = it }, Icons.Rounded.Restore)
            Spacer(Modifier.height(28.dp))
        }
    }
}

/** A small, live picture of Cookies with the current choices. */
@Composable
fun LivePreview(toolbarOnTop: Boolean, navButtons: Boolean, name: String, modifier: Modifier = Modifier, photo: ImageBitmap? = null) {
    val c = Cookies.colors
    val bg by animateColorAsState(c.background, tween(300), label = "bg")
    Column(
        modifier
            .fillMaxWidth()
            .height(250.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(bg)
            .border(1.dp, c.border, RoundedCornerShape(26.dp)),
    ) {
        if (toolbarOnTop) MiniBar(navButtons, top = true)
        Box(Modifier.weight(1f).fillMaxWidth()) {
        if (photo != null) {
            Image(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            CookieMark(30.dp, breathing = true)
            Spacer(Modifier.height(6.dp))
            Text(
                greeting() + if (name.isNotBlank()) ", ${name.trim()}" else "",
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp, lineHeight = 26.sp), color = if (photo != null) Color.White else c.text,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(14.dp)).background(c.raised)
                    .border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = c.textTertiary, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(8.dp))
                Text("Search privately", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
            }
        }
        }
        if (!toolbarOnTop) MiniBar(navButtons, top = false)
    }
}

@Composable
private fun MiniBar(navButtons: Boolean, top: Boolean) {
    val c = Cookies.colors
    Column {
        if (!top) Hairline()
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (navButtons) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = c.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(10.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = c.textTertiary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(10.dp))
            }
            Row(
                Modifier.weight(1f).height(32.dp).glassSurface(RoundedCornerShape(16.dp), c.surface).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Shield, null, tint = c.accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.Lock, null, tint = c.textTertiary, modifier = Modifier.size(10.dp))
                Spacer(Modifier.width(4.dp))
                Text("example.com", style = MaterialTheme.typography.bodySmall, color = c.text)
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(15.dp).border(1.3.dp, c.text, RoundedCornerShape(5.dp)))
            Spacer(Modifier.width(10.dp))
            Icon(Icons.Rounded.MoreVert, null, tint = c.text, modifier = Modifier.size(16.dp))
        }
        if (top) Hairline()
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().glassSurface(RoundedCornerShape(50), c.surface).padding(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val bg by animateColorAsState(if (on) c.raised else c.raised.copy(alpha = 0f), tween(200), label = "seg")
            Box(
                Modifier.weight(1f).then(if (on) Modifier.glassSurface(RoundedCornerShape(50), bg, alpha = 0.9f) else Modifier.clip(RoundedCornerShape(50)))
                    .tap(buzz = Buzz.TICK) { onPick(i) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) c.text else c.textSecondary, maxLines = 1)
            }
        }
    }
}

/** Always show the entire palette, including the current colour at the end of a row. */
@Composable
private fun <T : Any> ColourPicker(
    title: String, options: List<T>, current: T?, label: (T) -> String, swatch: (T) -> Color,
    background: Boolean = false, onPick: (T) -> Unit,
) {
    val shape = if (background) RoundedCornerShape(14.dp) else CircleShape
    val inner = if (background) RoundedCornerShape(9.dp) else CircleShape
    val c = Cookies.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SectionLabel(title, Modifier.weight(1f))
        Text(
            current?.let(label) ?: "From photo", style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary, modifier = Modifier.padding(top = 22.dp, bottom = 6.dp, end = 20.dp),
        )
    }
    BoxWithConstraints(Modifier.padding(horizontal = 14.dp).widthIn(max = 600.dp).fillMaxWidth()) {
        val columns = when {
            maxWidth >= 520.dp -> 10
            maxWidth >= 240.dp -> 5
            else -> (maxWidth.value / 48f).toInt().coerceIn(1, 4)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            options.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { option ->
                        val on = current == option
                        val color = swatch(option)
                        val name = label(option)
                        Box(
                            Modifier.size(48.dp).clip(shape)
                                .semantics {
                                    contentDescription = if (background) "$name background" else name
                                    selected = on
                                    role = Role.RadioButton
                                }
                                .tap(buzz = Buzz.TICK) { onPick(option) }
                                .border(2.dp, if (on) c.text else Color.Transparent, shape)
                                .padding(6.dp).clip(inner).background(color)
                                .border(1.dp, c.text.copy(alpha = if (background) 0.32f else 0.14f), inner),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (on || option == BackgroundTone.DEFAULT) {
                                Icon(
                                    if (on) Icons.Rounded.Check else Icons.Rounded.Restore,
                                    null, tint = onAccentFor(color), modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.size(48.dp)) }
                }
            }
        }
    }
}

@Composable
fun StepSlider(icon: ImageVector, title: String, value: Int, range: IntRange, step: Int, format: (Int) -> String, onChange: (Int) -> Unit) {
    val c = Cookies.colors
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val shown = ((v / step).roundToInt() * step).coerceIn(range)
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = c.textSecondary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(16.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
            Text(
                format(shown), style = MaterialTheme.typography.titleMedium, color = c.accentStrong,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.accentSoft).padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
        val buzzer = LocalBuzzer.current
        Slider(
            value = v,
            onValueChange = { n ->
                if (((n / step).roundToInt() * step).coerceIn(range) != shown) buzzer.buzz(Buzz.SEGMENT)
                v = n
            },
            onValueChangeFinished = { onChange(shown) },
            valueRange = range.first.toFloat()..range.last.toFloat(), steps = (range.last - range.first) / step - 1,
            colors = SliderDefaults.colors(
                thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface,
                activeTickColor = c.onAccent.copy(alpha = 0.5f), inactiveTickColor = c.textTertiary.copy(alpha = 0.4f),
            ),
            modifier = Modifier.padding(start = 38.dp),
        )
    }
}

/** Choose or remove the home background photo. */
@Composable
private fun PhotoRow(controller: BrowserController) {
    val c = Cookies.colors
    val photo = controller.homePhoto
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 64.dp, height = 84.dp).glassSurface(RoundedCornerShape(14.dp), c.surface), contentAlignment = Alignment.Center) {
            if (photo != null) Image(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Icon(Icons.Rounded.Image, null, tint = c.textTertiary, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(if (photo != null) "Your photo" else "No photo", style = MaterialTheme.typography.bodyLarge, color = c.text)
            Text("Shown behind the home page", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentPill(if (photo != null) "Change" else "Choose from gallery", { controller.pickHomePhoto() }, icon = Icons.Rounded.PhotoLibrary)
                if (photo != null) {
                    Text(
                        "Remove", style = MaterialTheme.typography.labelLarge, color = c.danger,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).tap { controller.removeHomePhoto() }.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

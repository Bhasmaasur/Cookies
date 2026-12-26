package app.cookies.browser.ui

import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import app.cookies.browser.ui.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.data.ThemeMode
import app.cookies.browser.data.BackgroundTone
import app.cookies.browser.ui.theme.Cookies
import kotlin.math.roundToInt
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape

@Composable
fun CustomizeScreen(controller: BrowserController) {
    val c = Cookies.colors
    val s = controller.settings
    Page("Customize", onBack = { controller.closeScreen() }) {
        LivePreview(
            toolbarOnTop = s.addressAtTop, split = s.splitToolbar, navButtons = s.showNavButtons, name = s.greetingName, photo = controller.homePhoto,
            modifier = Modifier.padding(start = PageMargin, end = PageMargin, bottom = 22.dp),
        )
        GroupTitle("Theme", Modifier.padding(horizontal = PageMargin))
        Segmented(ThemeMode.entries.map { it.label }, ThemeMode.entries.indexOf(s.themeMode)) {
            s.themeMode = ThemeMode.entries[it]
            controller.applyThemeMode()
            controller.onSettingsChanged()
        }
        Spacer(Modifier.height(22.dp))
        Group { IconFolder(controller) }
        Group(
            "Colours", inset = 16.dp,
            note = if (controller.homePhoto != null) "Your photo covers the home page. Remove it to see the background colour there too." else null,
        ) { ColourControls(controller) }
        Group("Background photo") {
            PhotoRow(controller)
            if (controller.homePhoto != null) SwitchRow(
                "Match colours to photo",
                if (s.themeMode == ThemeMode.NIGHT || s.backgroundName != BackgroundTone.DEFAULT.name) "Use the accent from your photo"
                else "Use your photo for the accent and background tint",
                s.matchPhotoColors, { s.matchPhotoColors = it }, Icons.Rounded.AutoAwesome,
            )
        }

        GroupTitle("Address bar", Modifier.padding(horizontal = PageMargin))
        Segmented(listOf("Top", "Bottom", "Split"), when {
            s.splitToolbar -> 2
            s.toolbarOnTop -> 0
            else -> 1
        }) {
            if (it != 2) s.toolbarOnTop = it == 0
            s.splitToolbar = it == 2
        }
        Text("Split keeps the address bar at the top and five buttons at the bottom.",
            style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
            modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 8.dp, bottom = 16.dp))
        Group {
            SwitchRow("Back and forward buttons", "Shown beside the address bar", s.showNavButtons, { s.showNavButtons = it }, Icons.Rounded.SwapHoriz)
            SwitchRow("Hide address bar when scrolling", "Slides away as you scroll down a page and comes back as you scroll up", s.hideBarOnScroll, { s.hideBarOnScroll = it }, Icons.Rounded.UnfoldLess)
            SwitchRow("Pull down to refresh", "At the top of a page, pull down to reload it (pages that use the pull themselves keep it)", s.pullToRefresh, { s.pullToRefresh = it }, Icons.Rounded.Refresh)
        }

        Group("Look and feel") {
            SwitchRow("Liquid glass", glassSubtitle(), s.liquidGlass, { s.liquidGlass = it }, Icons.Rounded.BlurOn)
            SwitchRow("Serif headings", "The calm book-style type for titles", s.serifHeadings, { s.serifHeadings = it }, Icons.Rounded.TextFields)
            SwitchRow("Reduce motion", "Fewer animations and no glow", s.reduceMotion, { s.reduceMotion = it }, Icons.Rounded.Animation)
            SwitchRow("Haptic feedback", "A gentle tap for buttons, switches, tabs and gestures", s.haptics, { s.haptics = it }, Icons.Rounded.Vibration)
        }

        Group("Home page", note = "Verses with English meanings and short lessons work offline. Cookies also saves quotes from ZenQuotes on your phone.") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Your name, for the greeting", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(start = 2.dp, bottom = 7.dp))
                Box(Modifier.clip(RoundedCornerShape(14.dp)).background(c.fill)) { PlainField(s.greetingName, { s.greetingName = it.take(30) }, "Optional") }
            }
            SwitchRow("Privacy stats", "What Shields blocked, on the home page", s.showStats, { s.showStats = it }, Icons.Rounded.BarChart)
            SwitchRow(
                "Quotes", "Rotate quotes, Sanskrit verses and short lessons",
                s.showQuotes, { s.showQuotes = it; if (it && controller.front?.isPrivate == false) controller.app.quotes.onAppOpened(true) }, Icons.Rounded.FormatQuote,
            )
        }

        Group("Web pages") {
            StepSlider(Icons.Rounded.FormatSize, "Text size", s.textZoom, 70..200, 10, { "$it%" }) {
                s.textZoom = it
                controller.onSettingsChanged()
            }
            SwitchRow("Darken websites", "Shows every site dark, even in Light theme", s.darkenWebsites, {
                s.darkenWebsites = it; controller.onSettingsChanged()
            }, Icons.Rounded.DarkMode)
            SwitchRow("Reopen tabs on start", "Otherwise Cookies starts on a fresh home page", s.restoreTabs, { s.restoreTabs = it }, Icons.Rounded.Restore)
        }
    }
}

/** A small, live picture of Cookies with the current choices. */
@Composable
fun LivePreview(toolbarOnTop: Boolean, navButtons: Boolean, name: String, modifier: Modifier = Modifier, photo: ImageBitmap? = null, split: Boolean = false) {
    val c = Cookies.colors
    val bg by animateColorAsState(c.background, tween(300), label = "bg")
    val shape = RoundedCornerShape(30.dp)
    Box(modifier.fillMaxWidth().height(256.dp).clip(shape).background(bg).homeLight(photo == null).border(1.dp, c.text.copy(alpha = 0.10f), shape)) {
        if (photo != null) {
            Image(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.22f)))
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            CookieMark(58.dp, breathing = true)
            Spacer(Modifier.height(12.dp))
            Text(
                greeting() + if (name.isNotBlank()) ", ${name.trim()}" else "",
                style = MaterialTheme.typography.headlineSmall, color = if (photo != null) Color.White else c.text,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        MiniBar(navButtons, split, Modifier.align(if (toolbarOnTop) Alignment.TopCenter else Alignment.BottomCenter))
        if (split) MiniGlass(Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
                for (i in listOf(Icons.Outlined.Home, Icons.Outlined.BookmarkBorder, Icons.Rounded.Search, Icons.Rounded.Tabs, Icons.Rounded.MoreVert)) Icon(i, null, tint = c.text, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun MiniGlass(modifier: Modifier, content: @Composable () -> Unit) {
    val c = Cookies.colors
    Box(
        modifier.height(36.dp).shadow(8.dp, CircleShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.4f))
            .clip(CircleShape).background(c.raised.copy(alpha = 0.92f)).glassEdge(CircleShape).padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) { content() }
}

@Composable
private fun MiniBar(navButtons: Boolean, split: Boolean, modifier: Modifier) {
    val c = Cookies.colors
    Row(modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (navButtons) MiniGlass(Modifier) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = c.text, modifier = Modifier.size(16.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = c.textTertiary, modifier = Modifier.size(16.dp))
            }
        }
        MiniGlass(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, null, tint = c.mark, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(8.dp))
                Text("example.com", style = MaterialTheme.typography.bodySmall, color = c.text, maxLines = 1)
            }
        }
        if (!split) MiniGlass(Modifier) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.Tabs, null, tint = c.text, modifier = Modifier.size(16.dp))
                Icon(Icons.Rounded.MoreVert, null, tint = c.text, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun StepSlider(icon: ImageVector, title: String, value: Int, range: IntRange, step: Int, format: (Int) -> String, onChange: (Int) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val shown = ((v / step).roundToInt() * step).coerceIn(range)
    val buzzer = LocalBuzzer.current
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        RowFrame(title, icon = icon) { Text(format(shown), style = MaterialTheme.typography.titleMedium, color = Cookies.colors.textSecondary) }
        GlassSlider(
            v,
            { n ->
                if (((n / step).roundToInt() * step).coerceIn(range) != shown) buzzer.buzz(Buzz.SEGMENT)
                v = n
            },
            range.first.toFloat()..range.last.toFloat(), Modifier.padding(horizontal = 18.dp), steps = (range.last - range.first) / step - 1, onDone = { onChange(shown) },
        )
    }
}

/** Choose or remove the home background photo. */
@Composable
private fun PhotoRow(controller: BrowserController) {
    val c = Cookies.colors
    val photo = controller.homePhoto
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 62.dp, height = 84.dp).clip(RoundedCornerShape(16.dp)).background(c.fill), contentAlignment = Alignment.Center) {
            if (photo != null) Image(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Icon(Icons.Rounded.Image, null, tint = c.textTertiary, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(if (photo != null) "Your photo" else "No photo", style = MaterialTheme.typography.bodyLarge, color = c.text)
            Text("Shown behind the home page", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                QuietPill(if (photo != null) "Change" else "Choose from gallery", { controller.pickHomePhoto() })
                if (photo != null) Text(
                    "Remove", style = MaterialTheme.typography.labelLarge, color = c.danger,
                    modifier = Modifier.clip(CircleShape).tap { controller.removeHomePhoto() }.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
    }
}

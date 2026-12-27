package app.cookies.browser.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import app.cookies.browser.ui.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.Screen
import app.cookies.browser.data.BackgroundTone
import app.cookies.browser.data.ColourCode
import app.cookies.browser.data.ThemeMode
import app.cookies.browser.ui.theme.Cookies
import app.cookies.browser.ui.theme.accentOf
import app.cookies.browser.ui.theme.browserColors
import app.cookies.browser.ui.theme.worn
import app.cookies.browser.ui.theme.onAccentFor
import kotlin.math.roundToInt

@Composable
internal fun ColourControls(controller: BrowserController) {
    val c = Cookies.colors
    if (controller.settings.themeMode == ThemeMode.NIGHT) RowFrame("Background colour", subtitle = "Always black in Night") {
        Box(Modifier.size(30.dp).background(Color.Black, CircleShape).border(1.dp, c.text.copy(alpha = 0.2f), CircleShape))
        Spacer(Modifier.width(26.dp))
    } else ColourRow("Background colour", c.background) { controller.open(Screen.BACKGROUND_MIXER) }
    ColourRow("Accent colour", c.accent) { controller.open(Screen.ACCENT_MIXER) }
}

@Composable
private fun ColourRow(label: String, color: Color, onClick: () -> Unit) {
    val c = Cookies.colors
    RowFrame(label, Modifier.tap(onClick = onClick, scaleTo = 1f), subtitle = ColourCode.format(color.toArgb())) {
        Box(Modifier.size(30.dp).background(color, CircleShape).border(1.dp, c.text.copy(alpha = 0.2f), CircleShape))
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Rounded.ChevronRight, null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
    }
}

/** Colours that go well with the app's glass, to start from. */
private val accents = listOf(0xFFC05308, 0xFFD6336C, 0xFFE03131, 0xFFB7791F, 0xFF2B8A3E, 0xFF0B7285, 0xFF1864D6, 0xFF5F3DC4, 0xFF9C36B5, 0xFF3A3A40)

/** A local draft keeps dragging smooth. Only Apply writes preferences or changes photo matching. */
@Composable
internal fun ColourMixerScreen(controller: BrowserController, background: Boolean) {
    val c = Cookies.colors
    val s = controller.settings
    val focus = LocalFocusManager.current
    val original = if (background) s.customBackground?.let { Color(it) } ?: c.background else c.accent
    val night = s.themeMode == ThemeMode.NIGHT
    val dark = night || s.themeMode == ThemeMode.DARK || (s.themeMode == ThemeMode.SYSTEM && isSystemInDarkTheme())
    val photo = controller.homePhoto != null && s.matchPhotoColors
    val look = LocalCookieIcon.current.look
    val resetColor = if (background) remember(dark, night, photo, s.photoAccent, s.photoTint, look) {
        browserColors(
            dark, night, c.accent, BackgroundTone.DEFAULT,
            if (photo) Color(s.photoAccent) else null, if (photo) Color(s.photoTint) else null, look = look,
        ).background
    } else accentOf(ColourCode.DEFAULT_ACCENT, look, c.isDark)

    val initial = remember { components(original.toArgb()) }
    var hue by rememberSaveable { mutableFloatStateOf(initial[0]) }
    var saturation by rememberSaveable { mutableFloatStateOf(initial[1]) }
    var value by rememberSaveable { mutableFloatStateOf(initial[2]) }
    var hex by rememberSaveable { mutableStateOf(ColourCode.format(original.toArgb()).drop(1)) }
    var dirty by rememberSaveable { mutableStateOf(false) }
    var reset by rememberSaveable { mutableStateOf(false) }
    val rgb = ColourCode.parse("#$hex")
    val preview = if (rgb != null) Color(rgb) else Color.hsv(hue, saturation, value)
    val bg = if (background) worn(preview, dark, dark) else c.background
    val accent = if (background) c.accent else preview

    fun updateCode(code: String, useDefault: Boolean = false) {
        hex = code
        dirty = true
        reset = useDefault
        val argb = ColourCode.parse("#$code") ?: return
        val hsv = components(argb)
        if (hsv[1] > 0f) hue = hsv[0]
        saturation = hsv[1]
        value = hsv[2]
    }
    fun adjust(h: Float, sat: Float, v: Float) {
        hue = h.coerceIn(0f, 360f)
        saturation = sat.coerceIn(0f, 1f)
        value = v.coerceIn(0f, 1f)
        hex = ColourCode.format(Color.hsv(hue, saturation, value).toArgb()).drop(1)
        dirty = true
        reset = false
    }
    fun applyColour() {
        if (rgb == null) return
        if (dirty) controller.dissolve {
            if (background) {
                s.backgroundName = if (reset) BackgroundTone.DEFAULT.name else ColourCode.format(rgb)
                s.backgroundPickedDark = !reset && dark
            } else {
                s.accent = if (reset) ColourCode.DEFAULT_ACCENT else ColourCode.format(rgb)
                s.matchPhotoColors = false
            }
        }
        controller.closeScreen()
    }

    Page(
        if (background) "Background colour" else "Accent colour", onBack = { controller.closeScreen() }, modifier = Modifier.imePadding(),
        footer = {
            Row(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().widthIn(max = 540.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier.weight(1f).height(52.dp).glass(RoundedCornerShape(50), fallback = c.raised, fallbackShadow = 6.dp).tap { controller.closeScreen() }, contentAlignment = Alignment.Center,
                ) { Text("Cancel", color = c.text, style = MaterialTheme.typography.titleMedium) }
                MainButton("Apply", { applyColour() }, Modifier.weight(1f), enabled = rgb != null)
            }
        },
    ) {
        Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 540.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 70.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(CardShape).background(bg)
                    .border(1.dp, c.text.copy(alpha = 0.14f), CardShape).padding(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Cookies", style = MaterialTheme.typography.headlineMedium, color = onAccentFor(bg))
                    Text("Live preview", style = MaterialTheme.typography.bodySmall, color = onAccentFor(bg))
                }
                Box(
                    Modifier.size(48.dp).background(accent, CircleShape)
                        .border(1.dp, onAccentFor(bg).copy(alpha = 0.38f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, null, tint = onAccentFor(accent)) }
            }
            Spacer(Modifier.height(18.dp))
            if (!background) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    accents.forEach { a ->
                        val one = Color(a)
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(one).semantics { contentDescription = "Accent " + ColourCode.format(one.toArgb()) }
                                .tap(buzz = Buzz.TICK) { updateCode(ColourCode.format(one.toArgb()).drop(1)) },
                            contentAlignment = Alignment.Center,
                        ) { if (preview.toArgb() == one.toArgb()) Icon(Icons.Rounded.Check, null, tint = onAccentFor(one), modifier = Modifier.size(16.dp)) }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
            ShadeField(hue, saturation, value) { sat, v -> adjust(hue, sat, v) }
            Spacer(Modifier.height(8.dp))
            HueStrip(hue) { h ->
                // A hue change on black, white or grey should immediately reveal the new hue.
                val neutral = saturation < 0.02f || value < 0.02f
                adjust(h, if (neutral) 0.75f else saturation, if (neutral) 0.95f else value)
            }
            Text(
                "Choose a hue on the rainbow. Drag across the square for colour intensity and up or down for brightness.",
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(c.surface)
                        .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("#", color = c.textSecondary, style = MaterialTheme.typography.titleMedium)
                    BasicTextField(
                        value = hex,
                        onValueChange = { raw ->
                            val input = raw.trim().removePrefix("#")
                            if (input.length <= 6) updateCode(input)
                        },
                        modifier = Modifier.weight(1f).semantics { contentDescription = "Hex colour" }.padding(vertical = 15.dp),
                        textStyle = MaterialTheme.typography.titleMedium.copy(color = c.text, fontFamily = FontFamily.Monospace),
                        singleLine = true, cursorBrush = SolidColor(c.text),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    )
                    Box(Modifier.size(24.dp).background(preview, CircleShape).border(1.dp, c.text.copy(alpha = 0.35f), CircleShape))
                }
                Spacer(Modifier.width(12.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(16.dp)).tap {
                        focus.clearFocus()
                        updateCode(ColourCode.format(resetColor.toArgb()).drop(1), useDefault = true)
                    }.padding(horizontal = 10.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Restore, null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Default", style = MaterialTheme.typography.labelLarge, color = c.text)
                }
            }
            if (rgb == null) Text(
                "Enter six digits using 0–9 and A–F.", color = c.danger, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (background) Text(
                if (reset) "The background will follow your theme again."
                else if (bg != preview) "The Dark theme stays dark, so it wears a deep shade of this colour."
                else "Dark wears a deep shade of a bright colour. Night is always black.",
                color = c.textSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp),
            ) else if (photo) Text(
                "Applying a new accent turns off photo matching.",
                color = c.textSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

private fun components(argb: Int) = FloatArray(3).also { android.graphics.Color.colorToHSV(argb, it) }

/** Keep the initial pointer for the entire stroke, even when the finger leaves the gradient. */
@Composable
private fun Modifier.mixGesture(change: (Float, Float) -> Unit): Modifier {
    val latest by rememberUpdatedState(change)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            fun move(p: Offset) {
                latest((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
            }
            down.consume()
            move(down.position)
            while (true) {
                val point = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!point.pressed) break
                point.consume()
                move(point.position)
            }
        }
    }
}

private fun DrawScope.marker(x: Float, y: Float, fill: Color) {
    val radius = 10.dp.toPx()
    val center = Offset(x.coerceIn(radius, size.width - radius), y.coerceIn(radius, size.height - radius))
    drawCircle(fill, radius, center)
    drawCircle(Color.Black.copy(alpha = 0.65f), radius, center, style = Stroke(4.dp.toPx()))
    drawCircle(Color.White, radius, center, style = Stroke(2.dp.toPx()))
}

@Composable
private fun ShadeField(hue: Float, saturation: Float, value: Float, onChange: (Float, Float) -> Unit) {
    val edge = Cookies.colors.text.copy(alpha = 0.22f)
    Canvas(
        Modifier.fillMaxWidth().height(218.dp).semantics {
            contentDescription = "Saturation and brightness"
            stateDescription = "Saturation " + (saturation * 100).roundToInt() + "%, brightness " + (value * 100).roundToInt() + "%"
            customActions = listOf(
                CustomAccessibilityAction("More saturated") { onChange(saturation + 0.05f, value); true },
                CustomAccessibilityAction("Less saturated") { onChange(saturation - 0.05f, value); true },
                CustomAccessibilityAction("Brighter") { onChange(saturation, value + 0.05f); true },
                CustomAccessibilityAction("Darker") { onChange(saturation, value - 0.05f); true },
            )
        }.mixGesture { x, y -> onChange(x, 1f - y) },
    ) {
        val corners = CornerRadius(16.dp.toPx())
        drawRoundRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))), cornerRadius = corners)
        drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)), cornerRadius = corners)
        drawRoundRect(edge, cornerRadius = corners, style = Stroke(1.dp.toPx()))
        marker(size.width * saturation, size.height * (1f - value), Color.hsv(hue, saturation, value))
    }
}

@Composable
private fun HueStrip(hue: Float, onChange: (Float) -> Unit) {
    val rainbow = remember { Brush.horizontalGradient((0..6).map { Color.hsv(60f * it, 1f, 1f) }) }
    Canvas(
        Modifier.fillMaxWidth().height(48.dp).semantics {
            contentDescription = "Hue"
            progressBarRangeInfo = ProgressBarRangeInfo(hue, 0f..360f)
            setProgress { onChange(it.coerceIn(0f, 360f)); true }
        }.mixGesture { x, _ -> onChange(x * 360f) },
    ) {
        val r = 9.dp.toPx()
        drawRoundRect(rainbow, Offset(0f, center.y - r), Size(size.width, 2f * r), CornerRadius(r))
        marker(size.width * hue / 360f, center.y, Color.hsv(hue, 1f, 1f))
    }
}

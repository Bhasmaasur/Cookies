package app.cookies.browser.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Restore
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
import app.cookies.browser.ui.theme.browserColors
import app.cookies.browser.ui.theme.onAccentFor
import kotlin.math.roundToInt

@Composable
internal fun ColourControls(controller: BrowserController) {
    val c = Cookies.colors
    Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(20.dp)).background(c.surface)) {
        ColourRow("Background colour", c.background) { controller.open(Screen.BACKGROUND_MIXER) }
        Hairline(Modifier.padding(start = 68.dp, end = 16.dp))
        ColourRow("Accent colour", c.accent) { controller.open(Screen.ACCENT_MIXER) }
    }
}

@Composable
private fun ColourRow(label: String, color: Color, onClick: () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().tap(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).background(color, CircleShape).border(1.dp, c.text.copy(alpha = 0.35f), CircleShape))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = c.text, style = MaterialTheme.typography.bodyLarge)
            Text(ColourCode.format(color.toArgb()), color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = c.textSecondary)
    }
}

/** A local draft keeps dragging smooth. Only Apply writes preferences or changes photo matching. */
@Composable
internal fun ColourMixerScreen(controller: BrowserController, background: Boolean) {
    val c = Cookies.colors
    val s = controller.settings
    val focus = LocalFocusManager.current
    val original = if (background) c.background else c.accent
    val night = s.themeMode == ThemeMode.NIGHT
    val dark = night || s.themeMode == ThemeMode.DARK || (s.themeMode == ThemeMode.SYSTEM && isSystemInDarkTheme())
    val photo = controller.homePhoto != null && s.matchPhotoColors
    val resetColor = if (background) remember(dark, night, photo, s.photoAccent, s.photoTint) {
        browserColors(
            dark, night, c.accent, BackgroundTone.DEFAULT,
            if (photo) Color(s.photoAccent) else null, if (photo) Color(s.photoTint) else null,
        ).background
    } else Color(ColourCode.accent(ColourCode.DEFAULT_ACCENT))

    val initial = remember { components(original.toArgb()) }
    var hue by rememberSaveable { mutableFloatStateOf(initial[0]) }
    var saturation by rememberSaveable { mutableFloatStateOf(initial[1]) }
    var value by rememberSaveable { mutableFloatStateOf(initial[2]) }
    var hex by rememberSaveable { mutableStateOf(ColourCode.format(original.toArgb()).drop(1)) }
    var dirty by rememberSaveable { mutableStateOf(false) }
    var reset by rememberSaveable { mutableStateOf(false) }
    val rgb = ColourCode.parse("#$hex")
    val preview = if (rgb != null) Color(rgb) else Color.hsv(hue, saturation, value)
    val bg = if (background) preview else c.background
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
        if (dirty) {
            if (background) {
                s.backgroundName = if (reset) BackgroundTone.DEFAULT.name else ColourCode.format(rgb)
            } else {
                s.accent = if (reset) ColourCode.DEFAULT_ACCENT else ColourCode.format(rgb)
                s.matchPhotoColors = false
            }
        }
        controller.closeScreen()
    }

    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().navigationBarsPadding().imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TopBar(if (background) "Background colour" else "Accent colour", onBack = { controller.closeScreen() })
        Column(
            Modifier.weight(1f).widthIn(max = 540.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(bg)
                    .border(1.dp, c.text.copy(alpha = 0.24f), RoundedCornerShape(22.dp)).padding(20.dp),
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
            Spacer(Modifier.height(20.dp))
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
                        .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically,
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
                else if (night) "Only Night uses this colour. Choose Default for pure black."
                else "System, Light and Dark share this colour. Night has its own background.",
                color = c.textSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp),
            ) else if (photo) Text(
                "Applying a new accent turns off photo matching.",
                color = c.textSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp),
            )
        }
        Row(
            Modifier.widthIn(max = 540.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.weight(1f).clip(CircleShape).background(c.surface).tap { controller.closeScreen() }
                .padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                Text("Cancel", color = c.text, style = MaterialTheme.typography.labelLarge)
            }
            Box(Modifier.weight(1f).clip(CircleShape).background(if (rgb != null) c.text else c.border)
                .tap(enabled = rgb != null) { applyColour() }.padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                Text("Apply", color = if (rgb != null) c.background else c.textSecondary, style = MaterialTheme.typography.labelLarge)
            }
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

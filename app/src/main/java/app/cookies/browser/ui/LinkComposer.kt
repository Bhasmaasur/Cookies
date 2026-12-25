package app.cookies.browser.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cookies.browser.downloads.SiteEngine
import app.cookies.browser.downloads.SiteInfo
import app.cookies.browser.downloads.SiteOptions
import app.cookies.browser.ui.theme.Cookies

/** Everything about the link that isn't the person's choice: what was found, and what to say about it. */
data class LinkFacts(
    val info: SiteInfo? = null,
    /** The link is being read, or the download is being put together. */
    val busy: Boolean = false,
    /** Said under the button: the engine's state, or what went wrong. */
    val status: String = "",
    val failed: Boolean = false,
    val canAdd: Boolean = false,
    /** The link names a video and the playlist it's in. */
    val inList: Boolean = false,
)

private val CARD = RoundedCornerShape(20.dp)

@Composable
private fun LinkCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = Cookies.colors
    Column(modifier.fillMaxWidth().glassSurface(CARD, c.raised, alpha = 0.85f).then(if (LocalGlassOn.current) Modifier else Modifier.border(1.dp, c.border, CARD)).padding(14.dp), content = content)
}

@Composable
private fun Caption(text: String, modifier: Modifier = Modifier) = Text(
    text.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp), color = Cookies.colors.textSecondary, modifier = modifier,
)

/** The address, with Paste inside it (or a way to clear it once there's something in it). */
@Composable
internal fun LinkAddress(url: String, change: (String) -> Unit, paste: () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).glassSurface(CARD, c.raised, alpha = 0.85f)
            .then(if (LocalGlassOn.current) Modifier else Modifier.border(1.dp, c.border, CARD)).padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Download, null, tint = c.accentStrong, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (url.isEmpty()) Text("Paste or type a link", style = MaterialTheme.typography.bodyLarge, color = c.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                url, change, textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text), cursorBrush = SolidColor(c.accentStrong), maxLines = 3,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Link" },
            )
        }
        Spacer(Modifier.width(8.dp))
        if (url.isEmpty()) Text(
            "Paste", style = MaterialTheme.typography.labelLarge, color = c.accentStrong,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(c.accentSoft).border(1.dp, c.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .tap(onClick = paste).padding(horizontal = 16.dp, vertical = 11.dp),
        ) else RoundIconButton(Icons.Rounded.Close, "Clear the link", { change("") }, tint = c.textSecondary)
    }
}

/** One of a few choices in a row that scrolls sideways. */
@Composable
private fun PickChip(text: String, on: Boolean, pick: () -> Unit) {
    val c = Cookies.colors
    val shape = RoundedCornerShape(12.dp)
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = if (on) c.accentStrong else c.textSecondary, maxLines = 1,
        modifier = Modifier.clip(shape).background(if (on) c.accentSoft else c.surface).border(1.dp, if (on) c.accent else c.border, shape)
            .tap(buzz = Buzz.TICK, onClick = pick).semantics { selected = on; role = Role.RadioButton }.padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) { content() }

/** What the link leads to, once it's been read. */
@Composable
private fun LinkFound(info: SiteInfo, picture: suspend (String) -> Bitmap?) {
    val c = Cookies.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        val thumb by produceState<Bitmap?>(null, info.thumbnail) { value = info.thumbnail?.let { picture(it) } }
        Box(Modifier.width(96.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) {
            thumb?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                ?: Icon(if (info.isPlaylist) Icons.Rounded.PlaylistPlay else Icons.Rounded.Movie, null, tint = c.accentStrong)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(info.title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val meta = listOfNotNull(info.site, info.uploader, info.durationSec.takeIf { it > 0 }?.let(::clock),
                if (info.isPlaylist) "${info.entries.size} items" else null).joinToString(" · ")
            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

internal fun clock(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private fun nameOf(lines: Int) = when (lines) { 2160 -> "2160p 4K"; 1440 -> "1440p 2K"; 1080 -> "1080p FHD"; 720 -> "720p HD"; else -> "${lines}p" }

/**
 * Video or audio, the quality, advanced options, what will be downloaded in one line, and the button: all in
 * view at once, before the link has even been read. What the link says (its title, how big each quality is)
 * fills in as it comes.
 */
@Composable
internal fun LinkComposer(form: LinkForm, facts: LinkFacts, picture: suspend (String) -> Bitmap? = { null }, loops: @Composable (SiteInfo) -> Unit = {}, add: () -> Unit) {
    val c = Cookies.colors
    val info = facts.info
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (info != null) { LinkFound(info, picture); loops(info) }
        LinkCard {
            Segmented(listOf("Video", "Audio"), if (form.audio) 1 else 0, inset = 0.dp) { form.audio = it == 1 }
            Spacer(Modifier.height(14.dp))
            if (!form.audio) {
                Caption("Video resolution")
                Spacer(Modifier.height(8.dp))
                // Once the link is read: only what it has, with sizes.
                val top = info?.takeIf { !it.isPlaylist }?.lines ?: 0
                val shown = listOf(0) + SiteEngine.QUALITIES.filter { top == 0 || it <= top }
                ChipRow {
                    shown.forEach { q ->
                        val bytes = info?.sizes?.get(q) ?: -1L
                        PickChip((if (q == 0) "Best available" else nameOf(q)) + (if (bytes > 0) " · ${formatBytes(bytes)}" else ""),
                            on = form.lines == q || (q == 0 && form.lines !in shown)) { form.lines = q }
                    }
                }
            } else {
                Caption("Audio format")
                Spacer(Modifier.height(8.dp))
                ChipRow { listOf("mp3" to "MP3", "m4a" to "M4A", "opus" to "Opus", "wav" to "WAV").forEach { (id, name) -> PickChip(name, form.format == id) { form.format = id } } }
                if (form.format == "mp3") {
                    Spacer(Modifier.height(14.dp))
                    Caption("MP3 bitrate")
                    Spacer(Modifier.height(8.dp))
                    ChipRow { SiteOptions.BITRATES.forEach { b -> PickChip("$b kbps", form.bitrate == b) { form.bitrate = b } } }
                }
                Text(
                    when (form.format) {
                        "mp3" -> "Plays everywhere"
                        "m4a" -> "The site's own sound when it has M4A, without converting it"
                        "opus" -> "The best sound for its size. Some older players can't open it"
                        else -> "Uncompressed and very large. For editing"
                    }, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (facts.inList) {
                Spacer(Modifier.height(14.dp))
                Caption("This link is part of a playlist")
                Spacer(Modifier.height(8.dp))
                ChipRow { PickChip("This one only", !form.playlist) { form.playlist = false }; PickChip("Whole playlist", form.playlist) { form.playlist = true } }
            }
        }
        LinkAdvanced(form, facts)
        Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            Caption("Download readout")
            Spacer(Modifier.height(4.dp))
            Text(form.readout(), style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val extras = form.extras()
            if (extras.isNotEmpty()) Text(extras, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val many = info?.takeIf { it.isPlaylist }?.entries?.indices?.count { !form.playlist || form.range?.contains(it + 1) != false } ?: 0
        WideButton(if (many > 1) "Add $many to queue" else "Add to queue", facts.canAdd, press = add)
        if (facts.status.isNotEmpty() || facts.busy) Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (facts.busy) {
                CircularProgressIndicator(Modifier.size(14.dp), color = c.accentStrong, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(facts.status, style = MaterialTheme.typography.bodySmall, color = if (facts.failed) c.danger else c.textSecondary)
        }
    }
}

@Composable
internal fun WideButton(text: String, enabled: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.Download, press: () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).glassSurface(RoundedCornerShape(18.dp), if (enabled) c.mark else c.mark.copy(alpha = 0.35f), alpha = 0.95f)
            .pressable(press, enabled, scaleTo = ROW_PRESS),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val on = c.onMark.copy(alpha = if (enabled) 1f else 0.6f)
        Icon(icon, null, tint = on, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(9.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, color = on)
    }
}

// ---------------------------------------------------------------- advanced options

@Composable
private fun OptionRow(title: String, detail: String?, on: Boolean, change: (Boolean) -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .tap(buzz = if (on) Buzz.TOGGLE_OFF else Buzz.TOGGLE_ON, scaleTo = ROW_PRESS) { change(!on) }.padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = c.text)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            on, toggled(change),
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, checkedBorderColor = c.accentStrong,
                uncheckedThumbColor = c.textTertiary, uncheckedTrackColor = c.surface, uncheckedBorderColor = c.border,
            ),
        )
    }
}

@Composable
private fun Field(label: String, value: String, hint: String, modifier: Modifier = Modifier, type: KeyboardType = KeyboardType.Text, change: (String) -> Unit) {
    val c = Cookies.colors
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        Box(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 11.dp), contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyMedium, color = c.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                value, change, singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.text), cursorBrush = SolidColor(c.accentStrong),
                keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkAdvanced(form: LinkForm, facts: LinkFacts) {
    val c = Cookies.colors
    var open by remember { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(180), label = "advanced")
    LinkCard {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).tap(scaleTo = ROW_PRESS, onClickLabel = if (open) "Hide" else "Show") { open = !open }.padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Tune, null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text("Advanced options", style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ExpandMore, null, tint = c.accentStrong, modifier = Modifier.size(22.dp).rotate(turn))
        }
        AnimatedVisibility(open, enter = expandVertically(tween(200)) + fadeIn(tween(180)), exit = shrinkVertically(tween(160)) + fadeOut(tween(140))) {
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Hairline(Modifier.padding(bottom = 6.dp))
                if (!form.audio) OptionRow("Prefer 60 FPS", "Smoother video when the site has it", form.prefer60) { form.prefer60 = it }

                OptionRow("Playlist or range", if (facts.info?.isPlaylist == true) "${facts.info.entries.size} items found" else "Every video of a playlist, or some of them", form.playlist) { form.playlist = it }
                if (form.playlist) Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field("First item", form.first, "1", Modifier.weight(1f), KeyboardType.Number) { form.first = it.filter(Char::isDigit).take(4) }
                    Field("Last item", form.last, "The end", Modifier.weight(1f), KeyboardType.Number) { form.last = it.filter(Char::isDigit).take(4) }
                }

                OptionRow("Download subtitles", null, form.subtitles) { form.subtitles = it }
                if (form.subtitles) Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Field("Languages", form.languages, "en, hi") { form.languages = it.take(60) }
                    OptionRow("Include automatic captions", null, form.autoCaptions) { form.autoCaptions = it }
                    if (!form.audio) OptionRow("Put them inside the video", "Off saves them as separate files", form.embedSubtitles) { form.embedSubtitles = it }
                }

                OptionRow("Add title and details to the file", null, form.metadata) { form.metadata = it }
                if (!(form.audio && form.format == "wav")) OptionRow("Add the cover picture", null, form.cover) { form.cover = it }

                OptionRow("Cut out sponsor segments", "YouTube only. Asks sponsor.ajay.app where they are", form.cut) { form.cut = it }
                if (form.cut) FlowRow(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SiteOptions.SKIPPABLE.forEach { (id, name) -> PickChip(name, id in form.skip) { form.skip = if (id in form.skip) form.skip - id else form.skip + id } }
                }

                Caption("Trim", Modifier.padding(top = 8.dp, bottom = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field("Start", form.start, "0:00", Modifier.weight(1f)) { form.start = it.take(12) }
                    Field("End", form.end, "1:30", Modifier.weight(1f)) { form.end = it.take(12) }
                }

                Caption("Network headers", Modifier.padding(top = 14.dp, bottom = 4.dp))
                Text("Only for sites that refuse a download without them", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(bottom = 6.dp))
                Field("Referer", form.referer, "https://…", type = KeyboardType.Uri) { form.referer = it.take(500) }
                Spacer(Modifier.height(4.dp))
                Field("Origin", form.origin, "https://…", type = KeyboardType.Uri) { form.origin = it.take(200) }
                form.headers.forEachIndexed { i, (name, value) ->
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                        fun set(n: String, v: String) { form.headers = form.headers.toMutableList().also { it[i] = n to v } }
                        Field("Header ${i + 1}", name, "Name", Modifier.weight(1f)) { set(it.take(64), value) }
                        Field("Value ${i + 1}", value, "Value", Modifier.weight(1.2f)) { set(name, it.take(500)) }
                        RoundIconButton(Icons.Rounded.Close, "Remove header ${i + 1}", { form.headers = form.headers.filterIndexed { at, _ -> at != i } }, tint = c.textSecondary)
                    }
                }
                if (form.headers.size < 6) Row(Modifier.padding(top = 8.dp)) { QuietPill("Add a header", { form.headers = form.headers + ("" to "") }) }
            }
        }
    }
}

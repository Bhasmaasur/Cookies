package app.cookies.browser.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// Drawn from Lucide (https://lucide.dev), ISC License, Copyright (c) 2026 Lucide Icons and Contributors. AdClosed and WindowClosed were drawn for Cookies.
// Made by tools/icons/interface.py: one family of thin, round lines for every icon in the app.

private fun glyph(name: String, solid: Boolean, vararg lines: String): ImageVector =
    ImageVector.Builder("Cookies.$name", 24.dp, 24.dp, 24f, 24f).apply {
        for (d in lines) addPath(
            PathParser().parsePathString(d).toNodes(), fill = if (solid) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black), strokeLineWidth = if (solid) 1.6f else 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

/** The logo as one flat shape in a 24 by 24 drawing, its chips cut out: the same one as in drawable/cookies_notification.xml. */
internal const val LOGO_PATH = "M14.10,1.24 L14.50,1.55 L14.62,2.06 L14.80,2.55 L15.08,2.99 L15.44,3.37 L15.87,3.67 L16.33,3.92 L16.50,4.40 L16.57,4.92 L16.71,5.42 L16.91,5.91 L17.18,6.36 L17.50,6.77 L17.87,7.13 L18.29,7.45 L18.75,7.70 L19.24,7.89 L19.74,8.02 L20.22,8.21 L20.44,8.68 L20.68,9.14 L21.01,9.55 L21.40,9.89 L21.86,10.15 L22.35,10.32 L22.81,10.54 L22.96,11.03 L23.00,11.56 L23.02,12.08 L23.01,12.60 L22.98,13.12 L22.92,13.64 L22.82,14.16 L22.71,14.67 L22.56,15.17 L22.39,15.66 L22.20,16.15 L21.98,16.63 L21.74,17.09 L21.47,17.54 L21.19,17.98 L20.89,18.41 L20.58,18.83 L20.24,19.23 L19.89,19.62 L19.52,19.99 L19.14,20.34 L18.74,20.68 L18.32,21.00 L17.90,21.30 L17.45,21.58 L17.00,21.83 L16.53,22.06 L16.04,22.27 L15.55,22.45 L15.05,22.60 L14.55,22.73 L14.03,22.83 L13.51,22.90 L12.99,22.95 L12.47,22.98 L11.95,22.98 L11.42,22.95 L10.90,22.91 L10.38,22.84 L9.87,22.75 L9.36,22.64 L8.85,22.51 L8.35,22.36 L7.86,22.18 L7.37,21.98 L6.90,21.76 L6.44,21.52 L5.99,21.25 L5.55,20.96 L5.14,20.64 L4.73,20.31 L4.35,19.95 L3.99,19.58 L3.64,19.18 L3.32,18.77 L3.02,18.34 L2.73,17.90 L2.47,17.45 L2.23,16.99 L2.01,16.51 L1.81,16.03 L1.63,15.54 L1.46,15.04 L1.33,14.54 L1.21,14.03 L1.11,13.51 L1.04,13.00 L1.00,12.47 L0.98,11.95 L0.98,11.43 L1.02,10.91 L1.08,10.39 L1.17,9.87 L1.29,9.36 L1.43,8.86 L1.60,8.36 L1.79,7.88 L2.01,7.40 L2.25,6.94 L2.51,6.48 L2.79,6.04 L3.09,5.61 L3.41,5.20 L3.74,4.79 L4.09,4.41 L4.46,4.03 L4.84,3.68 L5.24,3.34 L5.65,3.02 L6.08,2.71 L6.52,2.44 L6.98,2.18 L7.45,1.95 L7.93,1.74 L8.42,1.56 L8.92,1.41 L9.43,1.28 L9.94,1.18 L10.46,1.10 L10.98,1.05 L11.50,1.02 L12.02,1.02 L12.54,1.04 L13.07,1.09 L13.59,1.15 Z M10.09,6.49 L10.22,7.14 L10.16,7.66 L9.94,8.13 L9.56,8.52 L9.02,8.84 L8.24,9.09 L7.61,9.15 L7.07,9.06 L6.62,8.81 L6.26,8.42 L5.99,7.83 L5.86,7.18 L5.92,6.66 L6.14,6.19 L6.52,5.80 L7.06,5.48 L7.84,5.23 L8.47,5.17 L9.01,5.26 L9.46,5.51 L9.82,5.90 Z M7.18,13.98 L7.06,14.44 L6.85,14.77 L6.55,15.00 L6.18,15.14 L5.72,15.17 L5.13,15.09 L4.70,14.93 L4.38,14.70 L4.16,14.39 L4.05,14.02 L4.06,13.54 L4.18,13.08 L4.39,12.75 L4.69,12.52 L5.06,12.38 L5.52,12.35 L6.11,12.43 L6.54,12.59 L6.86,12.82 L7.08,13.13 L7.19,13.50 Z M14.88,13.12 L14.53,13.75 L14.10,14.16 L13.58,14.39 L12.98,14.46 L12.29,14.34 L11.45,14.00 L10.88,13.61 L10.49,13.14 L10.28,12.61 L10.25,12.02 L10.44,11.32 L10.79,10.69 L11.22,10.28 L11.74,10.05 L12.34,9.98 L13.03,10.10 L13.87,10.44 L14.44,10.83 L14.83,11.30 L15.04,11.83 L15.07,12.42 Z M19.69,14.45 L19.76,14.96 L19.68,15.37 L19.48,15.72 L19.16,16.01 L18.72,16.22 L18.10,16.38 L17.61,16.40 L17.19,16.29 L16.85,16.08 L16.59,15.75 L16.41,15.27 L16.34,14.76 L16.42,14.35 L16.62,14.00 L16.94,13.71 L17.38,13.50 L18.00,13.34 L18.49,13.32 L18.91,13.43 L19.25,13.64 L19.51,13.97 Z M12.28,18.67 L12.05,19.26 L11.73,19.67 L11.31,19.94 L10.79,20.07 L10.18,20.05 L9.41,19.85 L8.86,19.59 L8.46,19.23 L8.22,18.79 L8.12,18.28 L8.20,17.65 L8.43,17.06 L8.75,16.65 L9.17,16.38 L9.69,16.25 L10.30,16.27 L11.07,16.47 L11.62,16.73 L12.02,17.09 L12.26,17.53 L12.36,18.04 Z"

private val logo by lazy {
    ImageVector.Builder("Cookies.Logo", 24.dp, 24.dp, 24f, 24f)
        .addPath(PathParser().parsePathString(LOGO_PATH).toNodes(), PathFillType.EvenOdd, fill = SolidColor(Color.Black)).build()
}

@Suppress("MemberVisibilityCanBePrivate", "unused")
object Icons {
    object Rounded {
        /** The app's own logo. For cookies that websites leave, there's [Cookie]. */
        val Logo: ImageVector get() = logo
        val Close: ImageVector by lazy { glyph("Close", false, "M18 6 6 18", "m6 6 12 12") }
        val Download: ImageVector by lazy { glyph("Download", false, "M12 15V3", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "m7 10 5 5 5-5") }
        val Search: ImageVector by lazy { glyph("Search", false, "m21 21-4.34-4.34", "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z") }
        val MoreVert: ImageVector by lazy { glyph("MoreVert", false, "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M18 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M4 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z") }
        val Check: ImageVector by lazy { glyph("Check", false, "M20 6 9 17l-5-5") }
        val VisibilityOff: ImageVector by lazy { glyph("VisibilityOff", false, "M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.8 10.8 0 0 1-1.444 2.49", "M14.084 14.158a3 3 0 0 1-4.242-4.242", "M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143", "m2 2 20 20") }
        val Add: ImageVector by lazy { glyph("Add", false, "M5 12h14", "M12 5v14") }
        val Refresh: ImageVector by lazy { glyph("Refresh", false, "M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8", "M21 3v5h-5") }
        val Lock: ImageVector by lazy { glyph("Lock", false, "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-7a2 2 0 0 1 2 -2z", "M7 11V7a5 5 0 0 1 10 0v4") }
        val Image: ImageVector by lazy { glyph("Image", false, "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z", "M7 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z", "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21") }
        val ContentCopy: ImageVector by lazy { glyph("ContentCopy", false, "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z", "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2") }
        val ArrowBack: ImageVector by lazy { glyph("ArrowBack", false, "m15 18-6-6 6-6") }
        val VerifiedUser: ImageVector by lazy { glyph("VerifiedUser", false, "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z", "m9 12 2 2 4-4") }
        val PhotoLibrary: ImageVector by lazy { glyph("PhotoLibrary", false, "m22 11-1.296-1.296a2.4 2.4 0 0 0-3.408 0L11 16", "M4 8a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2", "M12 7a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M10 2h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z") }
        val Key: ImageVector by lazy { glyph("Key", false, "M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z", "M16 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z") }
        val Fingerprint: ImageVector by lazy { glyph("Fingerprint", false, "M12 10a2 2 0 0 0-2 2c0 1.02-.1 2.51-.26 4", "M14 13.12c0 2.38 0 6.38-1 8.88", "M17.29 21.02c.12-.6.43-2.3.5-3.02", "M2 12a10 10 0 0 1 18-6", "M2 16h.01", "M21.8 16c.2-2 .131-5.354 0-6", "M5 19.5C5.5 18 6 15 6 12a6 6 0 0 1 .34-2", "M8.65 22c.21-.66.45-1.32.57-2", "M9 6.8a6 6 0 0 1 9 5.2v2") }
        val LockOpen: ImageVector by lazy { glyph("LockOpen", false, "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-7a2 2 0 0 1 2 -2z", "M7 11V7a5 5 0 0 1 9.9-1") }
        val Https: ImageVector by lazy { glyph("Https", false, "M11 16a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M5 10h14a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z", "M7 10V7a5 5 0 0 1 10 0v3") }
        val History: ImageVector by lazy { glyph("History", false, "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 6v6l4 2") }
        val Cookie: ImageVector by lazy { glyph("Cookie", false, "M11 17h.01", "M11.496 2c.324-.016.558.292.529.615a4 4 0 0 0 4.235 4.368.713.713 0 0 1 .758.757 4 4 0 0 0 4.366 4.237c.323-.03.63.204.614.527a10 10 0 0 1-2.915 6.566A1 1 0 1 1 4.93 4.918 10 10 0 0 1 11.496 2", "M12 12h.01", "M16 16h.01", "M16 3h.01", "M21 4h.01", "M21 8h.01", "M7 14h.01", "M9 8h.01") }
        val Videocam: ImageVector by lazy { glyph("Videocam", false, "m16 13 5.223 3.482a.5.5 0 0 0 .777-.416V7.87a.5.5 0 0 0-.752-.432L16 10.5", "M4 6h10a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z") }
        val StarBorder: ImageVector by lazy { glyph("StarBorder", false, "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.12 2.12 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.12 2.12 0 0 0 1.597-1.16z") }
        val Star: ImageVector by lazy { glyph("Star", true, "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.12 2.12 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.12 2.12 0 0 0 1.597-1.16z") }
        val Shield: ImageVector by lazy { glyph("Shield", true, "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z") }
        val RemoveModerator: ImageVector by lazy { glyph("RemoveModerator", false, "m2 2 20 20", "M5 5a1 1 0 0 0-1 1v7c0 5 3.5 7.5 7.67 8.94a1 1 0 0 0 .67.01c2.35-.82 4.48-1.97 5.9-3.71", "M9.309 3.652A12.3 12.3 0 0 0 11.24 2.28a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1v7a10 10 0 0 1-.08 1.264") }
        val Movie: ImageVector by lazy { glyph("Movie", false, "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z", "M7 3v18", "M3 7.5h4", "M3 12h18", "M3 16.5h4", "M17 3v18", "M17 7.5h4", "M17 16.5h4") }
        val LinkOff: ImageVector by lazy { glyph("LinkOff", false, "m11 6 1.5-1.5a5 5 0 0 1 8.415 3.51A5 5 0 0 1 19.5 11.5L18 13", "m13 18-1.5 1.5a5 5 0 0 1-8.415-3.51A5 5 0 0 1 4.5 12.5L6 11", "M17 20v2", "M2 7h2", "M20 17h2", "M7 2v2") }
        val Edit: ImageVector by lazy { glyph("Edit", false, "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z", "m15 5 4 4") }
        val Description: ImageVector by lazy { glyph("Description", false, "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5", "M10 9H8", "M16 13H8", "M16 17H8") }
        val DeleteOutline: ImageVector by lazy { glyph("DeleteOutline", false, "M10 11v6", "M14 11v6", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6", "M3 6h18", "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2") }
        val ChevronRight: ImageVector by lazy { glyph("ChevronRight", false, "m9 18 6-6-6-6") }
        val Bookmarks: ImageVector by lazy { glyph("Bookmarks", false, "M12 5v16", "M20.001 19A2 2 0 0 0 22 17V5a2 2 0 0 0-1.999-2L16 3.002A5 5 0 0 0 12 5a5 5 0 0 0-4-2H4a2 2 0 0 0-2 2v12a2 2 0 0 0 1.999 2H8a5 5 0 0 1 4 2 5 5 0 0 1 4-2z") }
        val Audiotrack: ImageVector by lazy { glyph("Audiotrack", false, "M21 16V3a1 1 0 0 0-1.28-.96l-10 2.917a1 1 0 0 0-.72.96V19", "M15 16a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M3 19a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z") }
        val AccountCircle: ImageVector by lazy { glyph("AccountCircle", false, "M17.925 20.056a6 6 0 0 0-11.851.001", "M8 11a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z") }
        val OpenInNew: ImageVector by lazy { glyph("OpenInNew", false, "M21 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h6", "m21 3-9 9", "M15 3h6v6") }
        val InsertDriveFile: ImageVector by lazy { glyph("InsertDriveFile", false, "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5") }
        val ArrowForward: ImageVector by lazy { glyph("ArrowForward", false, "m9 18 6-6-6-6") }
        val WebAsset: ImageVector by lazy { glyph("WebAsset", false, "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z", "M14 4v4", "M18 4v4", "M2 8h20") }
        val Visibility: ImageVector by lazy { glyph("Visibility", false, "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z") }
        val Upload: ImageVector by lazy { glyph("Upload", false, "M12 3v12", "m17 8-5-5-5 5", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4") }
        val UnfoldMore: ImageVector by lazy { glyph("UnfoldMore", false, "m7 15 5 5 5-5", "m7 9 5-5 5 5") }
        val Tune: ImageVector by lazy { glyph("Tune", false, "M10 5H3", "M12 19H3", "M14 3v4", "M16 17v4", "M21 12h-9", "M21 19h-5", "M21 5h-7", "M8 10v4", "M8 12H3") }
        val TravelExplore: ImageVector by lazy { glyph("TravelExplore", false, "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20", "M2 12h20") }
        val Speed: ImageVector by lazy { glyph("Speed", false, "m12 14 4-4", "M3.34 19a10 10 0 1 1 17.32 0") }
        val Share: ImageVector by lazy { glyph("Share", false, "M12 2v13", "m16 6-4-4-4 4", "M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8") }
        val Security: ImageVector by lazy { glyph("Security", false, "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z") }
        val Restore: ImageVector by lazy { glyph("Restore", false, "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5") }
        val PictureAsPdf: ImageVector by lazy { glyph("PictureAsPdf", false, "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5", "M10 9H8", "M16 13H8", "M16 17H8") }
        val Palette: ImageVector by lazy { glyph("Palette", false, "M12 22a1 1 0 0 1 0-20 10 9 0 0 1 10 9 5 5 0 0 1-5 5h-2.25a1.75 1.75 0 0 0-1.4 2.8l.3.4a1.75 1.75 0 0 1-1.4 2.8z", "M13 6.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", "M17 10.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", "M6 12.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", "M8 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z") }
        val ManageAccounts: ImageVector by lazy { glyph("ManageAccounts", false, "M10 15H6a4 4 0 0 0-4 4v2", "m14.305 16.53.923-.382", "m15.228 13.852-.923-.383", "m16.852 12.228-.383-.923", "m16.852 17.772-.383.924", "m19.148 12.228.383-.923", "m19.53 18.696-.382-.924", "m20.772 13.852.924-.383", "m20.772 16.148.924.383", "M15 15a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M5 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z") }
        val KeyboardArrowUp: ImageVector by lazy { glyph("KeyboardArrowUp", false, "m18 15-6-6-6 6") }
        val Inbox: ImageVector by lazy { glyph("Inbox", false, "M22 12L16 12L14 15L10 15L8 12L2 12", "M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11") }
        val DeleteSweep: ImageVector by lazy { glyph("DeleteSweep", false, "M10 11v6", "M14 11v6", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6", "M3 6h18", "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2") }
        val CreateNewFolder: ImageVector by lazy { glyph("CreateNewFolder", false, "M12 10v6", "M9 13h6", "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z") }
        val Bolt: ImageVector by lazy { glyph("Bolt", false, "M15.914 4a1.5 1.5 0 0 0-2.474-1.561l-9 9A1.5 1.5 0 0 0 5.5 14h4.002a.5.5 0 0 1 .471.666L8.086 20a1.5 1.5 0 0 0 2.475 1.56l9-9A1.5 1.5 0 0 0 18.5 10h-3.997a.5.5 0 0 1-.472-.667z") }
        val Block: ImageVector by lazy { glyph("Block", false, "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M4.929 4.929 19.07 19.071") }
        val AutoAwesome: ImageVector by lazy { glyph("AutoAwesome", false, "M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z", "M20 2v4", "M22 4h-4", "M2 20a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z") }
        val Android: ImageVector by lazy { glyph("Android", false, "M8 2h8a2 2 0 0 1 2 2v16a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2v-16a2 2 0 0 1 2 -2z", "M12 18h.01") }
        val Home: ImageVector by lazy { glyph("Home", false, "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8", "M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z") }
        val BookmarkBorder: ImageVector by lazy { glyph("BookmarkBorder", false, "M17 3a2 2 0 0 1 2 2v15a1 1 0 0 1-1.496.868l-4.512-2.578a2 2 0 0 0-1.984 0l-4.512 2.578A1 1 0 0 1 5 20V5a2 2 0 0 1 2-2z") }
        val Login: ImageVector by lazy { glyph("Login", false, "m10 17 5-5-5-5", "M15 12H3", "M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4") }
        val Vibration: ImageVector by lazy { glyph("Vibration", false, "m2 8 2 2-2 2 2 2-2 2", "m22 8-2 2 2 2-2 2 2 2", "M10 5h4a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-4a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z") }
        val UnfoldLess: ImageVector by lazy { glyph("UnfoldLess", false, "M10 12H8", "M12 22v-6", "M12 8V2", "m15 19-3-3-3 3", "m15 5-3 3-3-3", "M16 12h-2", "M22 12h-2", "M4 12H2") }
        val TextFields: ImageVector by lazy { glyph("TextFields", false, "M12 4v16", "M4 7V5a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v2", "M9 20h6") }
        val TaskAlt: ImageVector by lazy { glyph("TaskAlt", false, "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "m16 9-5.5 5.5L8 12") }
        val Tab: ImageVector by lazy { glyph("Tab", false, "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z", "M14 4v4", "M18 4v4", "M2 8h20") }
        val SystemUpdateAlt: ImageVector by lazy { glyph("SystemUpdateAlt", false, "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 8v8", "m8 12 4 4 4-4") }
        val SwapVert: ImageVector by lazy { glyph("SwapVert", false, "m21 16-4 4-4-4", "M17 20V4", "m3 8 4-4 4 4", "M7 4v16") }
        val SwapHoriz: ImageVector by lazy { glyph("SwapHoriz", false, "M8 3 4 7l4 4", "M4 7h16", "m16 21 4-4-4-4", "M20 17H4") }
        val StarOutline: ImageVector by lazy { glyph("StarOutline", false, "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.12 2.12 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.12 2.12 0 0 0 1.597-1.16z") }
        val SettingsBackupRestore: ImageVector by lazy { glyph("SettingsBackupRestore", false, "M12 13v8", "M20 8v11a2 2 0 0 1-2 2h-2", "M4 8v11a2 2 0 0 0 2 2h2", "m9 16 3-3 3 3", "M3 3h18a1 1 0 0 1 1 1v3a1 1 0 0 1 -1 1h-18a1 1 0 0 1 -1 -1v-3a1 1 0 0 1 1 -1z") }
        val Settings: ImageVector by lazy { glyph("Settings", false, "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z") }
        val Replay: ImageVector by lazy { glyph("Replay", false, "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5") }
        val Remove: ImageVector by lazy { glyph("Remove", false, "M5 12h14") }
        val Public: ImageVector by lazy { glyph("Public", false, "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20", "M2 12h20") }
        val PrivacyTip: ImageVector by lazy { glyph("PrivacyTip", false, "M18 11V6a2 2 0 0 0-2-2 2 2 0 0 0-2 2", "M14 10V4a2 2 0 0 0-2-2 2 2 0 0 0-2 2v2", "M10 10.5V6a2 2 0 0 0-2-2 2 2 0 0 0-2 2v8", "M18 8a2 2 0 1 1 4 0v6a8 8 0 0 1-8 8h-2c-2.8 0-4.5-.86-5.99-2.34l-3.6-3.6a2 2 0 0 1 2.83-2.82L7 15") }
        val Policy: ImageVector by lazy { glyph("Policy", false, "M3.85 8.62a4 4 0 0 1 4.78-4.77 4 4 0 0 1 6.74 0 4 4 0 0 1 4.78 4.78 4 4 0 0 1 0 6.74 4 4 0 0 1-4.77 4.78 4 4 0 0 1-6.75 0 4 4 0 0 1-4.78-4.77 4 4 0 0 1 0-6.76", "m16 9-5.5 5.5L8 12") }
        val PlaylistPlay: ImageVector by lazy { glyph("PlaylistPlay", false, "M21 5H3", "M10 12H3", "M10 19H3", "M15 12.003a1 1 0 0 1 1.517-.859l4.997 2.997a1 1 0 0 1 0 1.718l-4.997 2.997a1 1 0 0 1-1.517-.86z") }
        val PlayCircle: ImageVector by lazy { glyph("PlayCircle", false, "M9 9.003a1 1 0 0 1 1.517-.859l4.997 2.997a1 1 0 0 1 0 1.718l-4.997 2.997A1 1 0 0 1 9 14.996z", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z") }
        val PlayArrow: ImageVector by lazy { glyph("PlayArrow", true, "M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 5 19z") }
        val Person: ImageVector by lazy { glyph("Person", false, "M7 8a5 5 0 1 0 10 0a5 5 0 1 0 -10 0z", "M20 21a8 8 0 0 0-16 0") }
        val Pause: ImageVector by lazy { glyph("Pause", true, "M15 3h3a1 1 0 0 1 1 1v16a1 1 0 0 1 -1 1h-3a1 1 0 0 1 -1 -1v-16a1 1 0 0 1 1 -1z", "M6 3h3a1 1 0 0 1 1 1v16a1 1 0 0 1 -1 1h-3a1 1 0 0 1 -1 -1v-16a1 1 0 0 1 1 -1z") }
        val Password: ImageVector by lazy { glyph("Password", false, "M4 6h16a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z", "M12 12h.01", "M17 12h.01", "M7 12h.01") }
        val NorthWest: ImageVector by lazy { glyph("NorthWest", false, "M7 17V7h10", "M17 17 7 7") }
        val MusicNote: ImageVector by lazy { glyph("MusicNote", false, "m19 6-5.2-3.9a.5.5 0 0 0-.8.4V18", "M5 18a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z") }
        val Mic: ImageVector by lazy { glyph("Mic", false, "M12 19v3", "M19 10v2a7 7 0 0 1-14 0v-2", "M12 2h0a3 3 0 0 1 3 3v7a3 3 0 0 1 -3 3h-0a3 3 0 0 1 -3 -3v-7a3 3 0 0 1 3 -3z") }
        val LiveTv: ImageVector by lazy { glyph("LiveTv", false, "m17 2-5 5-5-5", "M4 7h16a2 2 0 0 1 2 2v11a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-11a2 2 0 0 1 2 -2z") }
        val Link: ImageVector by lazy { glyph("Link", false, "m11 6 1.5-1.5a5 5 0 0 1 8.415 3.51A5 5 0 0 1 19.5 11.5L18 13", "m13 18-1.5 1.5a5 5 0 0 1-8.415-3.51A5 5 0 0 1 4.5 12.5L6 11", "m9 15 6-6") }
        val Layers: ImageVector by lazy { glyph("Layers", false, "M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z", "M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12", "M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17") }
        val Language: ImageVector by lazy { glyph("Language", false, "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20", "M2 12h20") }
        val KeyboardArrowDown: ImageVector by lazy { glyph("KeyboardArrowDown", false, "m6 9 6 6 6-6") }
        val Inventory2: ImageVector by lazy { glyph("Inventory2", false, "M11 21.73a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73z", "M12 22V12", "M3.29 7L12 12L20.71 7", "m7.5 4.27 9 5.15") }
        val Hub: ImageVector by lazy { glyph("Hub", false, "M17 16h4a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1z", "M3 16h4a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1z", "M10 2h4a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1z", "M5 16v-3a1 1 0 0 1 1-1h12a1 1 0 0 1 1 1v3", "M12 12V8") }
        val GridView: ImageVector by lazy { glyph("GridView", false, "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z", "M15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z", "M15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z", "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z") }
        val GppMaybe: ImageVector by lazy { glyph("GppMaybe", false, "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z", "M12 8v4", "M12 16h.01") }
        val FormatSize: ImageVector by lazy { glyph("FormatSize", false, "m15 16 2.536-7.328a1.02 1.02 1 0 1 1.928 0L22 16", "M15.697 14h5.606", "m2 16 4.039-9.69a.5.5 0 0 1 .923 0L11 16", "M3.304 13h6.392") }
        val FormatQuote: ImageVector by lazy { glyph("FormatQuote", false, "M16 3a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2 1 1 0 0 1 1 1v1a2 2 0 0 1-2 2 1 1 0 0 0-1 1v2a1 1 0 0 0 1 1 6 6 0 0 0 6-6V5a2 2 0 0 0-2-2z", "M5 3a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2 1 1 0 0 1 1 1v1a2 2 0 0 1-2 2 1 1 0 0 0-1 1v2a1 1 0 0 0 1 1 6 6 0 0 0 6-6V5a2 2 0 0 0-2-2z") }
        val FolderZip: ImageVector by lazy { glyph("FolderZip", false, "M13 19a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z", "M20.9 19.8A2 2 0 0 0 22 18V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h5.1", "M15 11v-1", "M15 17v-2") }
        val FindInPage: ImageVector by lazy { glyph("FindInPage", false, "M21 5H3", "M10 12H3", "M10 19H3", "M14 15a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "m21 19-1.9-1.9") }
        val ExpandMore: ImageVector by lazy { glyph("ExpandMore", false, "m6 9 6 6 6-6") }
        val DriveFileMove: ImageVector by lazy { glyph("DriveFileMove", false, "M2 13h8", "M2 9V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H20a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-1", "m7 16 3-3-3-3") }
        val DoneAll: ImageVector by lazy { glyph("DoneAll", false, "M18 6 7 17l-5-5", "m22 10-7.5 7.5L13 16") }
        val DesktopWindows: ImageVector by lazy { glyph("DesktopWindows", false, "M4 3h16a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z", "M8 21L16 21", "M12 17L12 21") }
        val DarkMode: ImageVector by lazy { glyph("DarkMode", false, "M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401") }
        val CloudOff: ImageVector by lazy { glyph("CloudOff", false, "M10.94 5.274A7 7 0 0 1 15.71 10h1.79a4.5 4.5 0 0 1 4.222 6.057", "M18.796 18.81A4.5 4.5 0 0 1 17.5 19H9A7 7 0 0 1 5.79 5.78", "m2 2 20 20") }
        val CheckCircle: ImageVector by lazy { glyph("CheckCircle", false, "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "m16 9-5.5 5.5L8 12") }
        val BlurOn: ImageVector by lazy { glyph("BlurOn", false, "M7 16.3c2.2 0 4-1.83 4-4.05 0-1.16-.57-2.26-1.71-3.19S7.29 6.75 7 5.3c-.29 1.45-1.14 2.84-2.29 3.76S3 11.1 3 12.25c0 2.22 1.8 4.05 4 4.05", "M12.56 6.6A11 11 0 0 0 14 3.02c.5 2.5 2 4.9 4 6.5s3 3.5 3 5.5a6.98 6.98 0 0 1-11.91 4.97") }
        val BarChart: ImageVector by lazy { glyph("BarChart", false, "M3 3v16a2 2 0 0 0 2 2h16", "M18 17V9", "M13 17V5", "M8 17v-3") }
        val AutoDelete: ImageVector by lazy { glyph("AutoDelete", false, "M10 2h4", "M12 14v-4", "M4 13a8 8 0 0 1 8-7 8 8 0 1 1-5.3 14L4 17.6", "M9 17H4v5") }
        val ArrowDropDown: ImageVector by lazy { glyph("ArrowDropDown", false, "m6 9 6 6 6-6") }
        val Animation: ImageVector by lazy { glyph("Animation", false, "M12.8 19.6A2 2 0 1 0 14 16H2", "M17.5 8a2.5 2.5 0 1 1 2 4H2", "M9.8 4.4A2 2 0 1 1 11 8H2") }
        val AlternateEmail: ImageVector by lazy { glyph("AlternateEmail", false, "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z", "M16 8v5a3 3 0 0 0 6 0v-1a10 10 0 1 0-4 8") }
        val AddLink: ImageVector by lazy { glyph("AddLink", false, "M9 17H7A5 5 0 0 1 7 7h2", "M15 7h2a5 5 0 1 1 0 10h-2", "M8 12L16 12") }
        val ManageSearch: ImageVector by lazy { glyph("ManageSearch", false, "M21 5H3", "M10 12H3", "M10 19H3", "M14 15a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "m21 19-1.9-1.9") }
        val Logout: ImageVector by lazy { glyph("Logout", false, "m16 17 5-5-5-5", "M21 12H9", "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4") }
        val Tabs: ImageVector by lazy { glyph("Tabs", false, "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z", "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2") }
        val Sun: ImageVector by lazy { glyph("Sun", false, "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z", "M12 2v2", "M12 20v2", "m4.93 4.93 1.41 1.41", "m17.66 17.66 1.41 1.41", "M2 12h2", "M20 12h2", "m6.34 17.66-1.41 1.41", "m19.07 4.93-1.41 1.41") }
        val Ellipsis: ImageVector by lazy { glyph("Ellipsis", false, "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M18 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M4 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z") }
        val Compass: ImageVector by lazy { glyph("Compass", false, "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "m16.24 7.76-1.804 5.411a2 2 0 0 1-1.265 1.265L7.76 16.24l1.804-5.411a2 2 0 0 1 1.265-1.265z") }
        val LightMode: ImageVector by lazy { glyph("LightMode", false, "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z", "M12 2v2", "M12 20v2", "m4.93 4.93 1.41 1.41", "m17.66 17.66 1.41 1.41", "M2 12h2", "M20 12h2", "m6.34 17.66-1.41 1.41", "m19.07 4.93-1.41 1.41") }
        val Contrast: ImageVector by lazy { glyph("Contrast", false, "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 18a6 6 0 0 0 0-12z") }
        val Reader: ImageVector by lazy { glyph("Reader", false, "M12 5v16", "M16 13h2", "M16 9h2", "M20.001 19A2 2 0 0 0 22 17V5a2 2 0 0 0-1.999-2L16 3.002A5 5 0 0 0 12 5a5 5 0 0 0-4-2H4a2 2 0 0 0-2 2v12a2 2 0 0 0 1.999 2H8a5 5 0 0 1 4 2 5 5 0 0 1 4-2z", "M6 13h2", "M6 9h2") }
        val Translate: ImageVector by lazy { glyph("Translate", false, "m5 8 6 6", "m4 14 6-6 2-3", "M2 5h12", "M7 2h1", "m22 22-5-10-5 10", "M14 18h6") }
        val Pick: ImageVector by lazy { glyph("Pick", false, "M12.034 12.681a.498.498 0 0 1 .647-.647l9 3.5a.5.5 0 0 1-.033.943l-3.444 1.068a1 1 0 0 0-.66.66l-1.067 3.443a.5.5 0 0 1-.943.033z", "M5 3a2 2 0 0 0-2 2", "M19 3a2 2 0 0 1 2 2", "M5 21a2 2 0 0 1-2-2", "M9 3h1", "M9 21h2", "M14 3h1", "M3 9v1", "M21 9v2", "M3 14v1") }
        val Listen: ImageVector by lazy { glyph("Listen", false, "M3 14h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a9 9 0 0 1 18 0v7a2 2 0 0 1-2 2h-1a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h3") }
        val AddToHome: ImageVector by lazy { glyph("AddToHome", false, "M12.35 21H5a2 2 0 0 1-2-2v-9a2 2 0 0 1 .71-1.53l7-6a2 2 0 0 1 2.58 0l7 6A2 2 0 0 1 21 10v2.35", "M14.8 12.4a1 1 0 0 0-.8-.4h-4a1 1 0 0 0-1 1v8", "M15 18h6", "M18 15v6") }
        val Wifi: ImageVector by lazy { glyph("Wifi", false, "M12 20h.01", "M2 8.82a15 15 0 0 1 20 0", "M5 12.859a10 10 0 0 1 14 0", "M8.5 16.429a5 5 0 0 1 7 0") }
        val Later: ImageVector by lazy { glyph("Later", false, "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 6v6l4 2") }
        val Gauge: ImageVector by lazy { glyph("Gauge", false, "m12 14 4-4", "M3.34 19a10 10 0 1 1 17.32 0") }
        val SkipPrevious: ImageVector by lazy { glyph("SkipPrevious", false, "M17.971 4.285A2 2 0 0 1 21 6v12a2 2 0 0 1-3.029 1.715l-9.997-5.998a2 2 0 0 1-.003-3.432z", "M3 20V4") }
        val SkipNext: ImageVector by lazy { glyph("SkipNext", false, "M21 4v16", "M6.029 4.285A2 2 0 0 0 3 6v12a2 2 0 0 0 3.029 1.715l9.997-5.998a2 2 0 0 0 .003-3.432z") }
        val Filter: ImageVector by lazy { glyph("Filter", false, "M2 5h20", "M6 12h12", "M9 19h6") }
        val Undo: ImageVector by lazy { glyph("Undo", false, "M9 14 4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5 5.5 5.5 0 0 1-5.5 5.5H11") }
        val Copies: ImageVector by lazy { glyph("Copies", false, "M15 12L15 18", "M12 15L18 15", "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z", "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2") }
        val Game: ImageVector by lazy { glyph("Game", false, "M6 11L10 11", "M8 9L8 13", "M15 12L15.01 12", "M18 10L18.01 10", "M17.32 5H6.68a4 4 0 0 0-3.978 3.59l-.017.152C2.604 9.416 2 14.456 2 16a3 3 0 0 0 3 3c1 0 1.5-.5 2-1l1.414-1.414A2 2 0 0 1 9.828 16h4.344a2 2 0 0 1 1.414.586L17 18c.5.5 1 1 2 1a3 3 0 0 0 3-3c0-1.545-.604-6.584-.685-7.258q-.01-.075-.017-.151A4 4 0 0 0 17.32 5") }
        val AdClosed: ImageVector by lazy { glyph("AdClosed", false, "M14.5 4H4a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7.5", "m17 2.5 5 5", "m22 2.5-5 5", "m5.3 16 2.5-6.2 2.5 6.2", "M6.2 14h3.2", "M12.9 9.8V16h.5a3.1 3.1 0 0 0 0-6.2z") }
        val WindowClosed: ImageVector by lazy { glyph("WindowClosed", false, "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M2 8.5h20", "m9.7 12 4.6 4.6", "m14.3 12-4.6 4.6") }
        val UserLock: ImageVector by lazy { glyph("UserLock", false, "M19 16v-2a2 2 0 0 0-4 0v2", "M9.5 15H7a4 4 0 0 0-4 4v2", "M6 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z", "M13.899 16h6.202a0.899 0.899 0 0 1 0.899 0.899v3.202a0.899 0.899 0 0 1 -0.899 0.899h-6.202a0.899 0.899 0 0 1 -0.899 -0.899v-3.202a0.899 0.899 0 0 1 0.899 -0.899z") }
        val ListChecks: ImageVector by lazy { glyph("ListChecks", false, "M13 5h8", "M13 12h8", "M13 19h8", "m3 17 2 2 4-4", "m3 7 2 2 4-4") }
    }

    /** The same family: kept apart only because the screens name them so. */
    val Outlined = Rounded

    object AutoMirrored { val Rounded = Icons.Rounded }
}

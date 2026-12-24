# OkHttp ships its own consumer rules; these silence optional-platform warnings.
-dontwarn org.bouncycastle.jsse.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn okhttp3.internal.platform.**

# Keep line numbers for readable crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Tor: the native library calls back into these classes by name, and Cookies reads TorService's status.
-keep class org.torproject.jni.** { *; }
-keep class net.freehaven.tor.control.** { *; }

# yt-dlp / FFmpeg wrapper (youtubedl-android) reads its JSON with Jackson by reflection.
-keep class com.yausername.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**
-dontwarn java.beans.**
-dontwarn org.w3c.dom.bootstrap.**

# The engine unzips Python and FFmpeg with Commons Compress, whose ExtraFieldUtils builds every
# ZipExtraField type by reflection (its no-argument constructor). Without these, R8 strips those
# constructors and the engine fails to start with ExceptionInInitializerError.
-keep class org.apache.commons.compress.archivers.zip.** { *; }
-keep class org.apache.commons.io.** { *; }
-dontwarn org.apache.commons.compress.**
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Keep the glass code's names readable, so a crash in it is recognised (and glass turned off).
-keepnames class com.kyant.backdrop.** { *; }
-keepnames class app.cookies.browser.ui.GlassKt { *; }

# Icon names are launcher component names in the manifest.
-keep enum app.cookies.browser.ui.CookieIcon { *; }

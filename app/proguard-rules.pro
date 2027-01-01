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

-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Keep the glass code's names readable, so a crash in it is recognised (and glass turned off).
-keepnames class com.kyant.backdrop.** { *; }
-keepnames class app.cookies.browser.ui.GlassKt { *; }

# Icon names are launcher component names in the manifest.
-keep enum app.cookies.browser.ui.CookieIcon { *; }

# Kotlin checks at every call that nothing empty was handed over where it may not be. The compiler has checked that already; in
# the small functions that run a million times (reading the filter lists, drawing) the asking took longer than the work.
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNullParameter(java.lang.Object, java.lang.String);
    public static void checkNotNullExpressionValue(java.lang.Object, java.lang.String);
}

import java.util.Properties
import java.util.zip.ZipFile
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.CertificateFactory

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Only the public Cookies certificate belongs in source control. Unknown keys stop the build.
val signingCertificate = rootProject.file("signing/Cookies.crt").inputStream().use { stream ->
    CertificateFactory.getInstance("X.509").generateCertificate(stream)
}
val certificateId = MessageDigest.getInstance("SHA-256").digest(signingCertificate.encoded)
    .joinToString("") { "%02x".format(it) }
require(certificateId == rootProject.file("signing/certificate.sha256").readText().trim()) {
    "The public Cookies certificate and its fingerprint disagree."
}
// Google Play signs the independently installed edition. Keep the GitHub signing key out of it.
val playBuild = providers.gradleProperty("play").map { it != "false" }.getOrElse(false)
val keystoreProps = Properties().apply {
    val config = rootProject.file("keystore.properties")
    if (!playBuild && config.exists()) {
        config.inputStream().use { load(it) }
        val file = rootProject.file(getProperty("storeFile"))
        val store = KeyStore.getInstance("PKCS12")
        file.inputStream().use { store.load(it, getProperty("storePassword").toCharArray()) }
        require(store.isKeyEntry("cookies") && store.getCertificate("cookies") == signingCertificate) {
            "Use the Cookies release keystore matching signing/Cookies.crt."
        }
    }
}

// F-Droid builds pass -Pfdroid. Every feature stays; the built-in updater just asks before it is used.
val fdroidBuild = providers.gradleProperty("fdroid").map { it != "false" }.getOrElse(false)

require(!(playBuild && fdroidBuild)) { "Choose one distribution channel" }

android {
    if (playBuild) {
        // Share a high-priority manifest overlay for both debug and release builds.
        for (type in listOf("debug", "release")) {
            sourceSets.getByName(type).manifest.srcFile("src/play/AndroidManifest.xml")
        }
    }
    // What only Google Play's edition does, and the nothing that stands in for it everywhere else.
    sourceSets.getByName("main").java.srcDir(if (playBuild) "src/play/java" else "src/direct/java")
    if (playBuild) sourceSets.getByName("test").java.srcDir("src/testPlay/java")
    namespace = "app.cookies.browser"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.bhasmaasur.cookies.browser"
        minSdk = 29
        targetSdk = if (playBuild) 36 else 35
        buildConfigField("boolean", "PLAY_BUILD", playBuild.toString())
        // Each upload to Google Play needs a higher number than the one before.
        versionCode = if (playBuild) 116 else 115
        versionName = "2.5.1"
        vectorDrawables { useSupportLibrary = true }
        buildConfigField("boolean", "FDROID_BUILD", fdroidBuild.toString())
        buildConfigField("String", "COOKIES_CERTIFICATE", "\"$certificateId\"")
        // Tor, Python and FFmpeg ship a native library per CPU type; phones are ARM, so only those are packed.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                storeType = "PKCS12"
                keyAlias = "cookies"
                keyPassword = keystoreProps.getProperty("storePassword")
            }
        }
    }

    buildTypes {
        release {
            if (playBuild) applicationIdSuffix = ".play"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystoreProps.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = if (playBuild) ".play.debug" else ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/*.kotlin_module")
        // yt-dlp's Python and FFmpeg run as programs from the app's library folder, so they must be unpacked on install.
        jniLibs.useLegacyPackaging = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            // The normal build can fetch Robolectric's Android runtimes on a fresh machine.
            val offlineDir = System.getenv("ROBOLECTRIC_DEPENDENCY_DIR")
            if (!offlineDir.isNullOrBlank()) {
                it.systemProperty("robolectric.offline", "true")
                it.systemProperty("robolectric.dependency.dir", offlineDir)
            } else {
                val central = if (System.getenv("GITHUB_ACTIONS") == "true") {
                    "https://maven-central.storage-download.googleapis.com/maven2"
                } else "https://repo.maven.apache.org/maven2"
                it.systemProperty("robolectric.dependency.repo.url", central)
            }
            it.testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            it.maxHeapSize = "3g"
            // Every test starts a new copy of the app (with its filter lists), and its threads outlive
            // the test: start over before they fill the memory.
            it.setForkEvery(8)
        }
    }
}

/**
 * What a phone should have ready compiled (app/src/main/baselineProfiles), put where Android 15 and newer look while
 * they install an APK. The Android plugin only puts it where it waits for a night on the charger: until then a new
 * version is slower than the one it replaced. A store gets the same list as a .dm file, which the plugin writes too.
 */
abstract class ReadyAtInstall : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val compiled: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val assets: DirectoryProperty

    @TaskAction
    fun write() {
        val lists = compiled.asFileTree.files.filter { it.name.endsWith(".dm") }.map { dm ->
            ZipFile(dm).use { zip -> zip.getInputStream(zip.getEntry("primary.prof")).readBytes() }
        }
        // "pro", a zero, and the format's number: 015 is the one of Android 12 and newer.
        val list = lists.single { String(it, 4, 3, Charsets.US_ASCII) == "015" }
        assets.file("art-profile/baseline.prof").get().asFile.apply { parentFile.mkdirs() }.writeBytes(list)
        logger.lifecycle("Ready at install: ${list.size} bytes")
    }
}

/**
 * Python and QuickJS, ready-made for phones, out of the package that youtubedl-android puts them in. That library's own code is
 * other people's under the GPL, which Google's closed library can't share an app with, so none of it is built in: see
 * downloads/PythonFiles.kt and downloads/EngineRunner.kt for what runs these.
 */
abstract class EnginePrograms : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.NONE)
    abstract val packed: ConfigurableFileCollection

    @get:Input
    abstract val cpus: SetProperty<String>

    @get:OutputDirectory
    abstract val programs: DirectoryProperty

    @TaskAction
    fun write() {
        val to = programs.get().asFile
        to.deleteRecursively()
        ZipFile(packed.singleFile).use { zip ->
            for (entry in zip.entries()) {
                val path = entry.name.split('/')
                if (entry.isDirectory || path.size != 3 || path[0] != "jni" || path[1] !in cpus.get()) continue
                val file = to.resolve(path[1]).apply { mkdirs() }.resolve(path[2])
                zip.getInputStream(entry).use { from -> file.outputStream().use { from.copyTo(it) } }
            }
        }
    }
}

val engineProgramsPackage: Configuration by configurations.creating { isTransitive = false }

androidComponents {
    onVariants { variant ->
        val name = variant.name.replaceFirstChar(Char::uppercase)
        val programs = tasks.register<EnginePrograms>("unpack${name}EnginePrograms") {
            packed.from(engineProgramsPackage)
            cpus.set(android.defaultConfig.ndk.abiFilters)
        }
        variant.sources.jniLibs?.addGeneratedSourceDirectory(programs, EnginePrograms::programs)
    }
    onVariants(selector().withBuildType("release")) { variant ->
        val name = variant.name.replaceFirstChar(Char::uppercase)
        val ready = tasks.register<ReadyAtInstall>("ready${name}AtInstall") { compiled.from(tasks.named("compile${name}ArtProfile")) }
        variant.sources.assets?.addGeneratedSourceDirectory(ready, ReadyAtInstall::assets)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.ui:ui-tooling-preview")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    implementation("androidx.webkit:webkit:1.18.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.localbroadcastmanager:localbroadcastmanager:1.1.0")
    implementation("androidx.palette:palette-ktx:1.0.0")
    // Tor itself, built by the Guardian Project (the makers of Orbot).
    implementation("info.guardianproject:tor-android:0.4.9.18.1")

    // Page-link downloads (the VRKA feature): yt-dlp with its own Python (see EnginePrograms above). The FFmpeg that joins and converts is Cookies' own
    // build (tools/build-ffmpeg.sh, in src/main/jniLibs): the ready-made packages stayed at one with known security problems.
    engineProgramsPackage("io.github.junkfood02.youtubedl-android:library:0.18.1@aar")

    // Google Play's own update popup, under Google's terms. Never in the GitHub and F-Droid editions.
    if (playBuild) implementation("com.google.android.play:app-update:2.1.0")
    // It asks for the first Fragment library, which can't work with today's ways of asking Android for a file or a permission.
    constraints { implementation("androidx.fragment:fragment:1.3.6") }

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("org.json:json:20240303")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}

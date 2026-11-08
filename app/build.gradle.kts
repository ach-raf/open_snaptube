// AGP 9 has built-in Kotlin support: do NOT apply org.jetbrains.kotlin.android here.
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Release signing: keystore material lives in /keystore, gitignored and NEVER regenerated.
// Without keystore/keystore.properties (fresh clone, CI before secrets are wired) the release
// build stays unsigned on purpose — the warning below makes that loud, never silent.
val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("keystore/keystore.properties")
val keystoreLoaded = keystorePropertiesFile.exists()
if (keystoreLoaded) {
    keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
    listOf("storeFile", "storePassword", "keyAlias", "keyPassword").forEach { key ->
        check(!keystoreProperties.getProperty(key).isNullOrBlank()) {
            "keystore/keystore.properties is missing '$key'"
        }
    }
} else {
    logger.warn("Release signing: keystore/keystore.properties not found — :app:assembleRelease will produce an UNSIGNED APK.")
}

android {
    namespace = "com.open.snaptube"
    compileSdk = 37 // current AndroidX (navigation 2.10, coil 3.6) requires it; checkDebugAarMetadata says when to bump

    defaultConfig {
        applicationId = "com.open.snaptube"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        // arm64-v8a only for now: the bundled deno AAR has no other ABIs, and skipping them
        // keeps the APK at a sane size. Widen when the app is proven on a real device.
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    // Must be declared BEFORE buildTypes: getByName("release") below resolves eagerly.
    signingConfigs {
        if (keystoreLoaded) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            // Emulator system images are x86_64; all three bundled runtime AARs ship that ABI.
            // Debug-only so the release APK stays arm64-only and small.
            ndk {
                abiFilters += listOf("x86_64")
            }
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystoreLoaded) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // the runtime packages are executables shipped as fake .so libs: they must be extracted
    // to disk in nativeLibraryDir or ProcessBuilder can't exec them
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // yt-dlp runtime packages (bundled runtimes, extracted on first launch).
    // python AAR also carries res/raw/ytdlp (the yt-dlp binary itself).
    // deno is the JS runtime modern yt-dlp needs for YouTube extraction.
    implementation("io.github.deniscerri:ytdlnis_packages.python:3.14.6")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.17.2")
    implementation("io.github.deniscerri:ytdlnis_packages.deno:2.7.7")

    // zip extraction of the runtime packages (symlink-aware, same combo YTDLnis ships)
    implementation("commons-io:commons-io:2.5")
    implementation("org.apache.commons:commons-compress:1.12")

    // engine package extraction + yt-dlp updater store their state in default shared prefs
    implementation("androidx.preference:preference-ktx:1.2.1")

    // Optional features — uncomment what the app needs (versions already in libs.versions.toml).
    // See references/patterns.md of the android-app-scaffold skill for the code that goes with each.
    // implementation(libs.androidx.camera.core)
    // implementation(libs.androidx.camera.camera2)
    // implementation(libs.androidx.camera.lifecycle)
    // implementation(libs.androidx.camera.view)
    // implementation(libs.androidx.exifinterface)
    // implementation(libs.play.services.location)
    // implementation(libs.kotlinx.coroutines.play.services)
    // implementation(libs.maplibre.android)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp) // Coil 3 needs a network fetcher artifact
    implementation(libs.androidx.core.splashscreen)

    testImplementation(libs.junit)
    // android.jar's org.json is a stub in JVM tests; the real artifact parses for real
    testImplementation("org.json:json:20240303")
    testImplementation(libs.kotlinx.coroutines.test)
}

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

        // Real backend base URL (must end with "/"). See docs/API.md.
        buildConfigField("String", "API_BASE_URL", "\"https://example.invalid/api/v1/\"")
        // true = in-app FakeApi with demo data from assets/demo (no server needed).
        buildConfigField("boolean", "USE_FAKE_API", "false")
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
            buildConfigField("boolean", "USE_FAKE_API", "true")
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Client demo build: ./gradlew :app:assembleRelease -PdemoApi → signed APK against FakeApi.
            if (project.hasProperty("demoApi")) {
                buildConfigField("boolean", "USE_FAKE_API", "true")
            }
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
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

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
    // implementation(libs.coil.compose)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

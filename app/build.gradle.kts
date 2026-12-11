plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.detekt)
}

android {
    namespace = "com.etducky.lamplight"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.etducky.lamplight"
        minSdk = 26
        targetSdk = 36
        // Stores refuse an upload whose number is not higher than the last, so store builds count up by themselves.
        versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = "1.0"
        // Playlists for live TV are left out of the builds that go to the app stores. Everything
        // built without the store key has them, and LAMPLIGHT_IPTV can say otherwise either way.
        val playlists = System.getenv("LAMPLIGHT_IPTV")?.toBooleanStrictOrNull() ?: System.getenv("STORE_KEYSTORE").isNullOrEmpty()
        buildConfigField("boolean", "IPTV", playlists.toString())
    }

    // Test builds are signed with the key in the repository so each build can be installed over the
    // last one. It is public and only suitable for testing. Store builds are signed with a private
    // key that is handed to the build through the environment and never stored in the repository.
    val storeKey = System.getenv("STORE_KEYSTORE")?.takeIf { it.isNotEmpty() }
    signingConfigs {
        if (storeKey != null) {
            create("store") {
                storeFile = file(storeKey)
                storePassword = System.getenv("STORE_PASSWORD")
                keyAlias = System.getenv("STORE_KEY_ALIAS")
                keyPassword = System.getenv("STORE_KEY_PASSWORD") ?: System.getenv("STORE_PASSWORD")
            }
        }
        getByName("debug") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    // The release build is what gets installed. A debug build of a Compose app runs several times
    // slower, which shows as laggy focus and scrolling on a Chromecast.
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (storeKey != null) "store" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += "-opt-in=androidx.tv.material3.ExperimentalTvMaterial3Api"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

detekt {
    buildUponDefaultConfig = false
    config.setFrom(rootProject.file("config/detekt.yml"))
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.tv.material)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.navigation.compose)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.ui)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)
    implementation(libs.serialization.json)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
}

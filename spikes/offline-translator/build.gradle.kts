import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// PROTOTYPE (issue #368). Throwaway code. It exists to answer one question: is
// Hy-MT3-1.8B usable on a 6 GB Android phone, and which prompt shape translates
// best? It is not product code, has no tests, and is included in the build only
// with `-Plekto.spike=true`. Delete it once the question is settled.
plugins {
    alias(libs.plugins.androidApplication)
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.lekto.spike.offlinetranslator"
    // The spike's engine artefact is built against API 37. The main app stays on
    // 36; this module is throwaway and only joins the build on request.
    compileSdk = 37

    defaultConfig {
        applicationId = "app.lekto.spike.offlinetranslator"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1"
        // The test device is a Pixel 6a (arm64-v8a); shipping every ABI would
        // double the APK for nothing.
        ndk { abiFilters += "arm64-v8a" }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("com.llamatik:core-android:2.5.2")
}

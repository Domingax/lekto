@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)

import com.android.build.api.dsl.androidLibrary
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The offline translator (spec #367; ticket #369): the adapter that maps the
// on-device engine onto `core`'s **Offline translator** port, and the only module
// allowed to name the engine (Llamatik, MIT). Android is the first platform;
// the JVM target exists so the adapter's mapping tests run on the host with a
// fake engine, never the 1.26 GB model.
//
// The engine AAR is declared under `androidMain` only, so a desktop build never
// resolves it and `jvmMain` compiles against an engine that reports
// `EngineUnavailable` (ARCHITECTURE.md).
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKotlinMultiplatformLibrary) apply false
}

val androidEnabled: Boolean =
    gradle.extensions.extraProperties.get("lekto.androidEnabled") as Boolean

if (androidEnabled) {
    apply(plugin = libs.plugins.androidKotlinMultiplatformLibrary.get().pluginId)
}

kotlin {
    jvmToolchain(libs.versions.jdk.get().toInt())

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
        // Adapter tests are plain JVM tests, so the run uses the JUnit Platform
        // like the other host lanes. See docs/development.md.
        testRuns["test"].executionTask.configure {
            useJUnitPlatform()
        }
    }

    if (androidEnabled) {
        androidLibrary {
            namespace = "app.lekto.integrations.offlinetranslation"
            compileSdk = libs.versions.android.compileSdk.get().toInt()
            minSdk = libs.versions.android.minSdk.get().toInt()
            // The Android platform glue (file presence and memory) runs under
            // Robolectric; the native engine itself is proved on a device, not
            // here (ticket #369; docs/development.md#android-host-lane).
            withHostTest {
                isIncludeAndroidResources = true
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            // The port's domain types are part of this module's public API.
            api(project(":core"))
        }
        getByName("jvmTest").dependencies {
            implementation(project(":testkit"))
            implementation(kotlin("test"))
            implementation(libs.junit.jupiter)
        }
        if (androidEnabled) {
            // Android-only engine. NEVER put this in jvmMain: the desktop build
            // must not carry an 86 MB AAR it cannot run.
            getByName("androidMain").dependencies {
                implementation(libs.llamatik.core.android)
            }
            getByName("androidHostTest").dependencies {
                implementation(libs.junit4)
                implementation(libs.robolectric)
            }
        }
    }
}

@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)

import com.android.build.api.dsl.androidLibrary
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The Anki bridge (issue #344): the outbound port that hands a saved
// **Vocabulary entry** to Anki, and the pure `VocabularyEntry + bookTitle +
// settings -> note` mapping the JVM tests pin. Anki owns review and scheduling;
// Lekto only produces, so nothing here reads Anki state back (ADR-0054).
//
// The port and the mapping are Kotlin Multiplatform: `commonMain` is pure
// Kotlin, `androidMain` holds the AnkiDroid `ContentProvider` driver (ticket
// #349; the app wires it in #350), and `jvmMain` holds the AnkiConnect desktop
// driver (ticket #432). The JVM target also runs the mapping and port tests on
// the host. The module depends on `core` alone: `core` never names Anki, and
// only the app composes the bridge (ARCHITECTURE.md).
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    // The card choice is one app-private JSON document (ticket #352), encoded
    // with the same kotlinx.serialization the rest of the device-local settings
    // use (ADR-0023).
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.androidKotlinMultiplatformLibrary) apply false
}

// The Android target is applied only when an Android SDK is discoverable, the
// same rule as `core` and `integrations/webdav`
// (docs/development.md#prerequisites).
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
        // The mapping and port tests are plain JVM tests, so the run uses the
        // JUnit Platform like every other JVM lane. See docs/development.md.
        testRuns["test"].executionTask.configure {
            useJUnitPlatform()
        }
    }

    if (androidEnabled) {
        androidLibrary {
            namespace = "app.lekto.integrations.anki"
            compileSdk = libs.versions.android.compileSdk.get().toInt()
            minSdk = libs.versions.android.minSdk.get().toInt()
            // Enables the `androidHostTest` source set, where the driver's
            // provider calls run against a fake provider under Robolectric
            // (ticket #349; docs/development.md#android-host-lane).
            withHostTest {
                isIncludeAndroidResources = true
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            // A note is built from a `VocabularyEntry`, so the domain type is
            // part of the port's public API.
            api(project(":core"))
        }
        getByName("jvmTest").dependencies {
            implementation(kotlin("test"))
            implementation(libs.junit.jupiter)
            // The in-memory byte store the settings document is proved against,
            // so the format is tested without a disk.
            implementation(project(":testkit"))
        }
        if (androidEnabled) {
            // The Android driver's lane on the runtime Android uses: JUnit 4 and
            // Robolectric run the provider client against a fake provider on the
            // host JVM, with no emulator and no AnkiDroid install.
            getByName("androidHostTest").dependencies {
                implementation(libs.junit4)
                implementation(libs.robolectric)
                // The shared fixtures live in `testkit`; the fake provider stays
                // beside this lane because it speaks Android's provider API.
                implementation(project(":testkit"))
            }
        }
    }
}

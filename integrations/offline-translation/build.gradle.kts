@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)

import com.android.build.api.dsl.androidLibrary
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The offline translator (spec #367; tickets #369, #426): the adapter that maps
// the on-device engine onto `core`'s **Offline translator** port, and the only
// module allowed to name the engine (Llamatik, MIT).
//
// The bridge that drives the engine is shared by the Android and JVM targets in
// `jvmSharedMain`; each target supplies its own Llamatik artefact, so neither
// carries the other's native payload. The JVM gate reports the engine
// unavailable on the OS/architectures that artefact does not cover
// (ARCHITECTURE.md).
//
// The adapter's mapping runs on the host against a fake engine. The one test
// that loads a real native — the opt-in smoke test over the committed 1.13 MiB
// fixture — runs only under `-Plekto.native.smoke=true`, never in the fast lane
// (docs/development.md#the-native-smoke-lane).
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKotlinMultiplatformLibrary) apply false
}

val androidEnabled: Boolean =
    gradle.extensions.extraProperties.get("lekto.androidEnabled") as Boolean

if (androidEnabled) {
    apply(plugin = libs.plugins.androidKotlinMultiplatformLibrary.get().pluginId)
}

// The opt-in switch the native smoke test reads. It is forwarded to the test JVM
// on every run, defaulting to `false`, so the ordinary `jvmTest`/`check` run
// skips the test before it loads the native library.
val nativeSmokeEnabled: String = providers.gradleProperty("lekto.native.smoke").orNull ?: "false"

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
            systemProperty("lekto.native.smoke", nativeSmokeEnabled)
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

    // Share the engine bridge between the JVM and Android targets. The default
    // hierarchy template keeps `jvmMain` and `androidMain` as siblings, so the
    // bridge would otherwise be copied or compiled for one target only. The AGP
    // Android target is an external KMP target named "android", so it is matched
    // by name rather than by `withAndroidTarget()` (same pattern as `core`).
    applyDefaultHierarchyTemplate {
        common {
            group("jvmShared") {
                withJvm()
                withCompilations { compilation -> compilation.target.name == "android" }
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            // The port's domain types are part of this module's public API.
            api(project(":core"))
        }
        getByName("jvmMain").dependencies {
            // Desktop engine. The JAR carries the natives for Linux x86-64,
            // Windows x86-64 and macOS arm64; `PlatformEngine` gates the rest.
            // Never put the Android AAR here.
            implementation(libs.llamatik.core.jvm)
        }
        getByName("jvmTest").dependencies {
            implementation(project(":testkit"))
            implementation(kotlin("test"))
            implementation(libs.junit.jupiter)
        }
        if (androidEnabled) {
            // Android-only engine. NEVER put the AAR in jvmMain: the desktop
            // build must not carry an 86 MB native payload it cannot run.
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

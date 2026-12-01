import org.gradle.api.tasks.JavaExec
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The catalogue pipeline (ticket #360): a standalone JVM CLI that walks
// Standard Ebooks' public sitemap and writes the committed Catalogue asset the
// app ships (ADR-0055). It is run by hand, is off the application CI path and
// depends on no Lekto module, so the architecture policy keeps it a leaf.
plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kotlinSerialization)
    application
}

kotlin {
    jvmToolchain(libs.versions.jdk.get().toInt())
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Keep javac's target in step with Kotlin's: a plain JVM module compiles Java
// too, and the plugin fails the build when the two disagree.
tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
}

application {
    mainClass.set("app.lekto.tools.catalogue.MainKt")
    applicationName = "catalogue"
}

// The tool's relative output path (`../core/...`) and docs are written from this
// module. Gradle's JavaExec defaults to the root project's directory instead.
tasks.named<JavaExec>("run") {
    workingDir = projectDir
}

// The live walk is one request per second for about half an hour; it must never
// run as part of a test or `check`.
tasks.test {
    useJUnitPlatform()
}

dependencies {
    // Serialises the asset with a fixed field order (Apache-2.0).
    implementation(libs.kotlinx.serialization.json)
    // Parses the sitemap and the RDFa pages the same way the reader's parsers do
    // (MIT).
    implementation(libs.jsoup)
    testImplementation(kotlin("test"))
}

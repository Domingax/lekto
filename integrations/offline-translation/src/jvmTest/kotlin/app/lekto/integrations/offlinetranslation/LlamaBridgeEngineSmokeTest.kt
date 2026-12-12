package app.lekto.integrations.offlinetranslation

import app.lekto.testkit.TestResources
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertTimeoutPreemptively
import org.junit.jupiter.api.condition.EnabledIfSystemProperty
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import kotlin.test.assertTrue

private const val SMOKE_PROPERTY = "lekto.native.smoke"

/**
 * The native smoke proof (ticket #426): the real desktop engine loads the
 * committed 1.13 MiB Llama 2 fixture and generates at least one token, on each
 * OS/architecture Llamatik's JVM artefact covers. It is opt-in because it loads
 * the native library from a 146 MiB artefact; `./gradlew check` skips it without
 * `-Plekto.native.smoke=true`, and the CI `native-smoke` job supplies that
 * property on the three covered runners. No network and no 1.26 GB model are
 * involved.
 *
 * The fixture's output is nonsense by design, so the assertion is "it produced
 * text", not a golden (see the README beside the fixture).
 *
 * This class uses JUnit Jupiter even though the module's baseline is `kotlin.test`:
 * `@EnabledIfSystemProperty` is the opt-in switch that keeps the native out of
 * the fast lane, and the module runs on the JUnit Platform so Jupiter's condition
 * is honoured. `kotlin.test` still supplies the assertion.
 */
@EnabledIfSystemProperty(named = SMOKE_PROPERTY, matches = "true")
class LlamaBridgeEngineSmokeTest {

    @Test
    fun `loads the committed fixture and generates text`() {
        assumeTrue(DesktopEngineSupport.isCovered(HOST_OS, HOST_ARCH)) {
            "Llamatik's JVM artefact has no native for $HOST_OS/$HOST_ARCH"
        }

        val model = Files.createTempFile("lekto-stories260k", ".gguf")
        try {
            Files.write(model, TestResources.bytes(FIXTURE))
            assertTimeoutPreemptively(Duration.ofSeconds(TIMEOUT_SECONDS)) {
                assertGenerates(model)
            }
        } finally {
            // Windows can keep an mmap handle briefly after unload; the temp
            // directory cleans up a file that cannot be removed here.
            runCatching { Files.deleteIfExists(model) }
        }
    }

    private fun assertGenerates(model: Path) {
        val engine = LlamaBridgeEngine()
        try {
            assertTrue(engine.load(model.toString()), "the native engine must load the fixture")

            val errors = mutableListOf<String>()
            val output = StringBuilder()
            val completed = engine.generate(
                prompt = "Once upon a time",
                onDelta = { delta -> output.append(delta) },
                onError = { message -> errors += message },
            )

            assertTrue(errors.isEmpty(), "the engine reported an error: ${errors.joinToString()}")
            assertTrue(completed, "generation must end without a failure")
            assertTrue(output.isNotBlank(), "the fixture must produce at least one token")
        } finally {
            engine.unload()
        }
    }

    private companion object {
        const val FIXTURE = "/gguf/stories260K.gguf"
        const val TIMEOUT_SECONDS = 120L

        val HOST_OS: String = System.getProperty("os.name")
        val HOST_ARCH: String = System.getProperty("os.arch")
    }
}

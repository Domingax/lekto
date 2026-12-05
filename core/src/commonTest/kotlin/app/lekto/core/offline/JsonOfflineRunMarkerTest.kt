package app.lekto.core.offline

import app.lekto.testkit.InMemoryVaultFileSystem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * The marker that tells the next reader open a model load did not finish
 * (issue #372): a run that starts is unclean until it is cleared, a clean run
 * leaves nothing behind, and a marker that is read is consumed exactly once so
 * the same death is not reported forever.
 */
class JsonOfflineRunMarkerTest :
    FunSpec({

        test("a marker that was never written reports a clean run") {
            JsonOfflineRunMarker(InMemoryVaultFileSystem()).isUnclean() shouldBe false
        }

        test("a run that starts is unclean until it is cleared") {
            val files = InMemoryVaultFileSystem()
            val marker = JsonOfflineRunMarker(files)

            marker.markUnclean()
            marker.isUnclean() shouldBe true
            files.listFiles() shouldBe listOf(JsonOfflineRunMarker.PATH)

            marker.clear()
            marker.isUnclean() shouldBe false
        }

        test("a corrupt marker reads as a clean run, never a crash") {
            val files = InMemoryVaultFileSystem()
            files.writeAtomically(JsonOfflineRunMarker.PATH, "not json at all".encodeToByteArray())

            JsonOfflineRunMarker(files).isUnclean() shouldBe false
        }

        test("a clean run leaves no document behind") {
            val files = InMemoryVaultFileSystem()
            val marker = JsonOfflineRunMarker(files)

            marker.markUnclean()
            marker.clear()

            files.listFiles() shouldBe emptyList()
        }
    })

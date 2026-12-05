package app.lekto.core.sync

import app.lekto.testkit.InMemoryVaultFileSystem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * The sync configuration's JSON document store (issue #28): a saved
 * configuration round-trips, an absent document reads as the default, and the
 * save lands at the store's own path so the endpoint never touches a vault
 * record. The corrupt and wrong-shape fallbacks belong to the shared
 * `JsonDocument` and are tested once there (ADR-0061).
 */
class JsonSyncSettingsStoreTest :
    FunSpec({

        test("an absent document reads as the default configuration") {
            JsonSyncSettingsStore(InMemoryVaultFileSystem()).load() shouldBe SyncSettings.DEFAULT
        }

        test("a saved configuration round-trips") {
            val files = InMemoryVaultFileSystem()
            val settings = SyncSettings(serverUrl = "https://cloud.example.test/dav", username = "r", enabled = true)

            JsonSyncSettingsStore(files).save(settings)

            JsonSyncSettingsStore(files).load() shouldBe settings
        }

        test("a save writes one document under the store's own path") {
            val files = InMemoryVaultFileSystem()

            JsonSyncSettingsStore(
                files,
            ).save(SyncSettings(serverUrl = "https://cloud.example.test/dav", username = "r"))

            files.listFiles() shouldBe listOf(JsonSyncSettingsStore.PATH)
        }
    })

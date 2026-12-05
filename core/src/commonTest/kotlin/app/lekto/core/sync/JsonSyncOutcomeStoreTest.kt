package app.lekto.core.sync

import app.lekto.testkit.InMemoryVaultFileSystem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * The last sync outcome's JSON document store (issue #121): a saved outcome
 * round-trips, an absent or cleared document reads as no outcome, and the save
 * lands at the store's own path so the outcome never touches a vault record. The
 * corrupt and wrong-shape fallbacks belong to the shared `JsonDocument` and are
 * tested once there (ADR-0061).
 */
class JsonSyncOutcomeStoreTest :
    FunSpec({

        test("an absent document reads as no outcome") {
            JsonSyncOutcomeStore(InMemoryVaultFileSystem()).load() shouldBe null
        }

        test("a corrupt document reads as no outcome") {
            val files = InMemoryVaultFileSystem()
            files.writeAtomically(JsonSyncOutcomeStore.PATH, "not json at all".encodeToByteArray())

            JsonSyncOutcomeStore(files).load() shouldBe null
        }

        test("a saved outcome round-trips") {
            val files = InMemoryVaultFileSystem()
            val outcome = SyncOutcome(succeeded = true, message = "Synced: uploaded 1.", atMillis = 1_700_000_000_000)

            JsonSyncOutcomeStore(files).save(outcome)

            JsonSyncOutcomeStore(files).load() shouldBe outcome
        }

        test("a save writes one document under the store's own path") {
            val files = InMemoryVaultFileSystem()

            JsonSyncOutcomeStore(files).save(SyncOutcome(succeeded = true, message = "Synced: uploaded 1."))

            files.listFiles() shouldBe listOf(JsonSyncOutcomeStore.PATH)
        }

        test("clearing removes the document") {
            val files = InMemoryVaultFileSystem()
            val store = JsonSyncOutcomeStore(files)
            store.save(SyncOutcome(succeeded = false, message = "The last sync didn't finish."))

            store.clear()

            files.listFiles() shouldBe emptyList()
            store.load() shouldBe null
        }
    })

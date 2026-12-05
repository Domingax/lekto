package app.lekto.core.sync

import app.lekto.testkit.InMemoryVaultFileSystem
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import kotlinx.serialization.SerializationException

/**
 * The tombstone document's one deliberate difference from the app-private
 * documents (ADR-0061): emptying the memory of deletion could resurrect deleted
 * records, so a corrupt document fails loudly where a setting degrades. The pin
 * lives in `commonTest` because the store is `commonMain`.
 */
class JsonTombstoneStoreCorruptTest :
    FunSpec({

        test("a corrupt document throws rather than reading as empty") {
            val files = InMemoryVaultFileSystem()
            files.writeAtomically("tombstones.json", "not json at all".encodeToByteArray())

            shouldThrow<SerializationException> { JsonTombstoneStore(files).all() }
        }
    })

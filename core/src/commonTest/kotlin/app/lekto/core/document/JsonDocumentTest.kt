package app.lekto.core.document

import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.JsonDocumentContract
import io.kotest.core.spec.style.FunSpec

/**
 * The document seam over the in-memory filesystem (ADR-0061): absent, corrupt or
 * unknown reads as the default, a save round-trips and replaces, a refused write
 * propagates, and delete is a no-op when absent. [JsonDocumentDirectoryTest]
 * repeats the same cases over a real directory.
 */
class JsonDocumentTest :
    FunSpec({
        JsonDocumentContract { InMemoryVaultFileSystem() }.cases().forEach { case ->
            test(case.name) { case.body() }
        }
    })

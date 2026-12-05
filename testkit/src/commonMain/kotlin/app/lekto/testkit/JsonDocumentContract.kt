package app.lekto.testkit

import app.lekto.core.document.JsonDocument
import app.lekto.core.reading.ReadingFace
import app.lekto.core.reading.ReadingMargin
import app.lekto.core.reading.ReadingPreferences
import app.lekto.core.vault.VaultFileSystem

/**
 * The specification of the [JsonDocument] seam, as executable cases (ADR-0061).
 * It is framework-free like the other contract suites, so the in-memory
 * filesystem and a real directory run the same list and the document seam cannot
 * differ by platform. It is the one contract the app-private stores no longer
 * repeat: they keep a binding test for their own path, serializer and default.
 * [ReadingPreferences] is the document it reads and writes because it is a public
 * serializable type with an enum, so the unknown-value case has a real value to
 * reject.
 */
class JsonDocumentContract(private val newFiles: () -> VaultFileSystem) {

    /** Every behaviour the document seam promises, as `(name, run)` pairs. */
    fun cases(): List<ContractCase> = listOf(
        ContractCase("an absent document reads as the default") { loadsDefault() },
        ContractCase("a corrupt document reads as the default") { degradesCorrupt() },
        ContractCase("a value this build does not know reads as the default") { degradesUnknownValue() },
        ContractCase("a field this build does not know reads as the default until issue #396") {
            degradesUnknownField()
        },
        ContractCase("a saved document round-trips") { roundTrips() },
        ContractCase("a later save replaces the previous document") { replaces() },
        ContractCase("a save writes under the document's own path") { writesAtItsPath() },
        ContractCase("a refused write propagates and keeps the previous document") { refusesWrite() },
        ContractCase("a document of defaults encodes no field") {
            val files = newFiles()
            document(files).write(ReadingPreferences())

            expectEquals("{}", files.read(PATH)?.decodeToString(), "an all-default document")
        },
        ContractCase("delete removes the document") { deletes() },
        ContractCase("deleting an absent document is not an error") { document(newFiles()).delete() },
    )

    private fun loadsDefault() {
        expectEquals(ReadingPreferences.DEFAULT, document(newFiles()).read(), "an absent document")
    }

    private fun degradesCorrupt() {
        val files = newFiles()
        files.writeAtomically(PATH, "not json at all".encodeToByteArray())

        expectEquals(ReadingPreferences.DEFAULT, document(files).read(), "a corrupt document")
    }

    private fun degradesUnknownValue() {
        val files = newFiles()
        val stored = """{"face":"COMIC_SANS","size":18.0,"margin":"COMFORTABLE"}"""
        files.writeAtomically(PATH, stored.encodeToByteArray())

        expectEquals(ReadingPreferences.DEFAULT, document(files).read(), "an unknown face")
    }

    private fun degradesUnknownField() {
        val files = newFiles()
        val stored = """{"face":"SERIF","size":18.0,"margin":"COMFORTABLE","addedByALaterBuild":true}"""
        files.writeAtomically(PATH, stored.encodeToByteArray())

        expectEquals(ReadingPreferences.DEFAULT, document(files).read(), "an unknown field")
    }

    private fun roundTrips() {
        val files = newFiles()
        document(files).write(SAVED)

        expectEquals(SAVED, document(files).read(), "a saved document")
    }

    private fun replaces() {
        val document = document(newFiles())
        document.write(ReadingPreferences(size = 20f))
        document.write(SAVED)

        expectEquals(SAVED, document.read(), "the replaced document")
    }

    private fun writesAtItsPath() {
        val files = newFiles()
        document(files).write(SAVED)

        expectEquals(listOf(PATH), files.listFiles(), "the document's files")
    }

    private fun refusesWrite() {
        val files = FlakyVaultFileSystem(newFiles())
        val document = document(files)
        document.write(SAVED)
        files.failOn = { path -> path == PATH }

        var refused = false
        try {
            document.write(ReadingPreferences(size = 20f))
        } catch (_: SimulatedWriteFailure) {
            refused = true
        }

        expectTrue(refused, "a refused write must propagate")
        expectEquals(SAVED, document.read(), "the document after a refused write")
    }

    private fun deletes() {
        val files = newFiles()
        val document = document(files)
        document.write(SAVED)

        document.delete()

        expectTrue(files.listFiles().isEmpty(), "the document's files after a delete")
        expectEquals(ReadingPreferences.DEFAULT, document.read(), "a deleted document")
    }

    private fun document(files: VaultFileSystem): JsonDocument<ReadingPreferences> =
        JsonDocument(files, PATH, ReadingPreferences.serializer(), ReadingPreferences.DEFAULT)

    private companion object {
        const val PATH: String = "test-document.json"

        val SAVED: ReadingPreferences = ReadingPreferences(ReadingFace.SANS_SERIF, 24f, ReadingMargin.WIDE)
    }
}

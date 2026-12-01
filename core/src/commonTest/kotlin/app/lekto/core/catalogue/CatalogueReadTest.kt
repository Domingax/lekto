package app.lekto.core.catalogue

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The **Catalogue** reader (issue #359): a pure function from the committed
 * asset's bytes to the **Entries** the screen shows. A version this build does
 * not read is refused rather than guessed past, and an entry that cannot become
 * a book — a blank required field, a file name that is not an EPUB, an address
 * that is not an absolute http(s) URL — is malformed. A collection's own
 * identity is data: an unknown source id is not malformed.
 */
class CatalogueReadTest :
    FunSpec({

        test("a well-formed asset reads with every field of the schema intact") {
            val read = readCatalogue(PRIDE_AND_PREJUDICE.encodeToByteArray())

            read shouldBe CatalogueRead.Read(listOf(prideAndPrejudice()))
        }

        test("an entry with no author and one with no description still reads") {
            val read = readCatalogue(
                catalogueJson(
                    listOf(
                        entryJson(author = null, sourceId = "no-author", title = "No Author"),
                        entryJson(description = null, sourceId = "no-description", title = "No Description"),
                    ),
                ),
            )

            read shouldBe CatalogueRead.Read(
                listOf(
                    anEntry(sourceId = "no-author", title = "No Author", author = null),
                    anEntry(sourceId = "no-description", title = "No Description", description = null),
                ),
            )
        }

        test("an entry with a source cover reads its cover, and one without reads no cover") {
            val cover = "https://standardebooks.org/images/covers/jane-austen_pride-and-prejudice/abc/cover@2x.jpg"
            val read = readCatalogue(
                catalogueJson(
                    listOf(
                        entryJson(coverUrl = cover),
                        entryJson(sourceId = "no-cover", title = "No Cover", coverUrl = null),
                    ),
                ),
            )

            read shouldBe CatalogueRead.Read(
                listOf(
                    anEntry(coverUrl = cover),
                    anEntry(sourceId = "no-cover", title = "No Cover", coverUrl = null),
                ),
            )
        }

        test("a blank optional cover reads as absent") {
            val read = readCatalogue(catalogueJson(listOf(entryJson(coverUrl = " "))))

            read shouldBe CatalogueRead.Read(listOf(anEntry(coverUrl = null)))
        }

        test("a blank optional author or description reads as absent") {
            val read = readCatalogue(catalogueJson(listOf(entryJson(author = "", description = " "))))

            read shouldBe CatalogueRead.Read(listOf(anEntry(author = null, description = null)))
        }

        test("a catalogue whose format this build does not read is refused") {
            val bytes = catalogueJson(version = CatalogueFormatVersion.VERSION + 1)

            readCatalogue(bytes) shouldBe CatalogueRead.Refused(CatalogueFormatVersion.VERSION + 1)
        }

        test("an unknown version is refused before its entries are read, even when their shape changed") {
            // A future format may rename or drop entry fields. The version is the
            // app's "too old" signal, and it must reach that answer rather than
            // reporting the file as malformed.
            val bytes = buildJsonObject {
                put("formatVersion", JsonPrimitive(CatalogueFormatVersion.VERSION + 1))
                put(
                    "entries",
                    JsonArray(
                        listOf(
                            buildJsonObject {
                                put("work", JsonPrimitive("pride-and-prejudice"))
                                put("manifest", JsonArray(listOf(JsonPrimitive("epub"))))
                            },
                        ),
                    ),
                )
            }.toString().encodeToByteArray()

            readCatalogue(bytes) shouldBe CatalogueRead.Refused(CatalogueFormatVersion.VERSION + 1)
        }

        test("a blank required field is malformed") {
            val malformed = listOf(
                entryJson(source = " "),
                entryJson(sourceId = " "),
                entryJson(title = " "),
                entryJson(language = " "),
                entryJson(licence = " "),
            )

            malformed.forEach { entry ->
                readCatalogue(catalogueJson(listOf(entry))) shouldBe CatalogueRead.Malformed
            }
        }

        test("an entry with no file name or a file name that is not an EPUB is malformed") {
            listOf("", " ", "book", "book.txt", "book.pdf", "book.epub.txt").forEach { fileName ->
                readCatalogue(catalogueJson(listOf(entryJson(fileName = fileName)))) shouldBe CatalogueRead.Malformed
            }
        }

        test("a file name's EPUB extension is matched without case") {
            val read = readCatalogue(catalogueJson(listOf(entryJson(fileName = "Pride.EPUB"))))

            (read as CatalogueRead.Read).entries.single().fileName shouldBe "Pride.EPUB"
        }

        test("an address that is not a non-blank absolute http(s) URL is malformed") {
            val malformedUrls = listOf(
                "",
                " ",
                "/ebooks/pride.epub",
                "standardebooks.org/ebooks/pride",
                "ftp://standardebooks.org/pride.epub",
                "https://",
                "https:///pride.epub",
                "https://standardebooks.org/a b.epub",
            )

            malformedUrls.forEach { url ->
                readCatalogue(catalogueJson(listOf(entryJson(fileUrl = url)))) shouldBe CatalogueRead.Malformed
                readCatalogue(catalogueJson(listOf(entryJson(pageUrl = url)))) shouldBe CatalogueRead.Malformed
                if (url.isNotBlank()) {
                    readCatalogue(catalogueJson(listOf(entryJson(coverUrl = url)))) shouldBe CatalogueRead.Malformed
                }
            }
        }

        test("an unknown source id is data, not a malformed entry") {
            val entry = anEntry(source = "a_new_source", sourceId = "some-book")

            readCatalogue(catalogueJson(listOf(entryJson(source = entry.source, sourceId = entry.sourceId))))
                .shouldBe(CatalogueRead.Read(listOf(entry)))
        }

        test("unknown keys at the same format version are tolerated") {
            val bytes = buildJsonObject {
                put("formatVersion", JsonPrimitive(CatalogueFormatVersion.VERSION))
                put(
                    "entries",
                    JsonArray(
                        listOf(
                            JsonObject(entryJson() + ("subjects" to JsonArray(listOf(JsonPrimitive("Classics"))))),
                        ),
                    ),
                )
                put("generatedBy", JsonPrimitive("tools/catalogue"))
            }.toString().encodeToByteArray()

            readCatalogue(bytes) shouldBe CatalogueRead.Read(listOf(anEntry()))
        }

        test("a missing required field, a missing entries list or bytes that are not JSON are malformed") {
            val missing = listOf("source", "sourceId", "title", "language", "fileUrl", "pageUrl", "fileName", "licence")

            missing.forEach { field ->
                readCatalogue(catalogueJson(listOf(JsonObject(entryJson() - field)))) shouldBe CatalogueRead.Malformed
            }
            readCatalogue("""{"formatVersion":1}""".encodeToByteArray()) shouldBe CatalogueRead.Malformed
            readCatalogue("not a catalogue".encodeToByteArray()) shouldBe CatalogueRead.Malformed
        }

        test("an empty entries list reads as an empty catalogue") {
            readCatalogue(catalogueJson(emptyList())) shouldBe CatalogueRead.Read(emptyList())
        }
    })

/** The example asset from #357, written as the producer writes it. */
private const val PRIDE_AND_PREJUDICE: String = """
    {
      "formatVersion": 1,
      "entries": [
        {
          "source": "standard_ebooks",
          "sourceId": "jane-austen/pride-and-prejudice",
          "title": "Pride and Prejudice",
          "author": "Jane Austen",
          "language": "en",
          "description": "A novel of manners.",
          "fileUrl": "https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice/downloads/pride-and-prejudice.epub",
          "pageUrl": "https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice",
          "fileName": "pride-and-prejudice.epub",
          "licence": "CC0-1.0"
        }
      ]
    }
"""

/** The edition's download address, kept on one named constant so the fixtures read as fields. */
private const val PRIDE_FILE_URL: String =
    "https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice/" +
        "downloads/pride-and-prejudice.epub"

/** The entry [PRIDE_AND_PREJUDICE] carries. */
private fun prideAndPrejudice(): CatalogueEntry = CatalogueEntry(
    source = "standard_ebooks",
    sourceId = "jane-austen/pride-and-prejudice",
    title = "Pride and Prejudice",
    author = "Jane Austen",
    language = "en",
    description = "A novel of manners.",
    fileUrl = PRIDE_FILE_URL,
    pageUrl = "https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice",
    fileName = "pride-and-prejudice.epub",
    licence = "CC0-1.0",
)

/** An entry shaped like a source's, with each field a test can break. */
@Suppress("LongParameterList") // One parameter per field the reader validates.
private fun anEntry(
    source: String = "standard_ebooks",
    sourceId: String = "jane-austen/pride-and-prejudice",
    title: String = "Pride and Prejudice",
    author: String? = "Jane Austen",
    language: String = "en",
    description: String? = "A novel of manners.",
    fileUrl: String = PRIDE_FILE_URL,
    pageUrl: String = "https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice",
    fileName: String = "pride-and-prejudice.epub",
    licence: String = "CC0-1.0",
    coverUrl: String? = null,
): CatalogueEntry = CatalogueEntry(
    source,
    sourceId,
    title,
    author,
    language,
    description,
    fileUrl,
    pageUrl,
    fileName,
    licence,
    coverUrl,
)

/** The producer's JSON shape for one entry, omitting an optional field when it is null. */
@Suppress("LongParameterList") // Mirrors [anEntry]; a bundle would hide the field names this proves.
private fun entryJson(
    source: String = "standard_ebooks",
    sourceId: String = "jane-austen/pride-and-prejudice",
    title: String = "Pride and Prejudice",
    author: String? = "Jane Austen",
    language: String = "en",
    description: String? = "A novel of manners.",
    fileUrl: String = PRIDE_FILE_URL,
    pageUrl: String = "https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice",
    fileName: String = "pride-and-prejudice.epub",
    licence: String = "CC0-1.0",
    coverUrl: String? = null,
): JsonObject = buildJsonObject {
    put("source", source)
    put("sourceId", sourceId)
    put("title", title)
    author?.let { put("author", it) }
    put("language", language)
    description?.let { put("description", it) }
    put("fileUrl", fileUrl)
    put("pageUrl", pageUrl)
    put("fileName", fileName)
    put("licence", licence)
    coverUrl?.let { put("coverUrl", it) }
}

/** A whole asset carrying [entries], with the handshake [version]. */
private fun catalogueJson(
    entries: List<JsonObject> = listOf(entryJson()),
    version: Int = CatalogueFormatVersion.VERSION,
): ByteArray = buildJsonObject {
    put("formatVersion", JsonPrimitive(version))
    put("entries", JsonArray(entries))
}.toString().encodeToByteArray()

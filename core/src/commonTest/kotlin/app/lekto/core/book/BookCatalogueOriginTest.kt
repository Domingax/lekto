package app.lekto.core.book

import app.lekto.core.catalogue.CatalogueIdentity
import app.lekto.core.catalogue.CatalogueOrigin
import app.lekto.core.catalogue.identity
import app.lekto.core.vault.DeviceId
import app.lekto.core.vault.VaultCodec
import app.lekto.core.vault.VaultRecord
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.jsonObject
import kotlin.time.Instant

/**
 * A **Book**'s **Catalogue origin** on its vault record (ADR-0056; issue #359):
 * the four facts that let the **Catalogue** recognise a downloaded book, carried
 * as four optional fields of the same record body so they travel through export
 * and **Sync**. The fields are individually defaulted, so a record written before
 * they existed — or one that names only some of them — still decodes and its
 * book still lists.
 */
class BookCatalogueOriginTest :
    FunSpec({

        test("a book's catalogue origin survives a vault-record round-trip") {
            val book = Book(
                id = "jane-austen/pride-and-prejudice.epub",
                title = "Pride and Prejudice",
                language = "en",
                format = BookFormat.EPUB,
                fileName = "pride-and-prejudice.epub",
                author = "Jane Austen",
                catalogueSource = "standard_ebooks",
                catalogueSourceId = "jane-austen/pride-and-prejudice",
                cataloguePageUrl = "https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice",
                catalogueLicence = "CC0-1.0",
            )

            val record = BookRecord.of(book, Instant.fromEpochMilliseconds(0), DeviceId("device-a"))

            BookRecord.bookOf(record) shouldBe book
            BookRecord.bookOf(record).catalogueOrigin shouldBe CatalogueOrigin(
                source = "standard_ebooks",
                sourceId = "jane-austen/pride-and-prejudice",
                pageUrl = "https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice",
                licence = "CC0-1.0",
            )
            BookRecord.bookOf(record).catalogueOrigin?.identity shouldBe
                CatalogueIdentity("standard_ebooks", "jane-austen/pride-and-prejudice")
        }

        test("a record written before the origin existed decodes as a hand-imported book") {
            val record = aRecord(
                """
                    {
                      "id": "lantern.epub",
                      "title": "The Lantern Keeper",
                      "language": "en",
                      "format": "EPUB",
                      "fileName": "lantern.epub"
                    }
                """,
            )

            BookRecord.bookOf(record) shouldBe Book(
                id = "lantern.epub",
                title = "The Lantern Keeper",
                language = "en",
                format = BookFormat.EPUB,
                fileName = "lantern.epub",
                author = null,
            )
            BookRecord.bookOf(record).catalogueOrigin shouldBe null
        }

        test("a partial origin decodes and lists, but names no catalogue entry") {
            val record = aRecord(
                """
                    {
                      "id": "half-remembered.epub",
                      "title": "Half Remembered",
                      "language": "en",
                      "format": "EPUB",
                      "fileName": "half-remembered.epub",
                      "catalogueSource": "standard_ebooks"
                    }
                """,
            )

            val book = BookRecord.bookOf(record)

            book.catalogueSource shouldBe "standard_ebooks"
            book.catalogueSourceId shouldBe null
            book.catalogueOrigin shouldBe null
        }
    })

/** A book record whose body is the hand-written JSON [body], for the decode cases. */
private fun aRecord(body: String): VaultRecord {
    val id = VaultCodec.json.parseToJsonElement(body).jsonObject.getValue("id").toString().trim('"')
    return VaultRecord(
        id = id,
        kind = BookRecord.KIND,
        schemaVersion = BookRecord.SCHEMA_VERSION,
        updatedAt = Instant.fromEpochMilliseconds(0),
        deviceId = DeviceId("device-a"),
        body = VaultCodec.json.parseToJsonElement(body).jsonObject,
    )
}

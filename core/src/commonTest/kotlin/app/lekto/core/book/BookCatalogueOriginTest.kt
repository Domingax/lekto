package app.lekto.core.book

import app.lekto.core.catalogue.CatalogueOrigin
import app.lekto.core.vault.DeviceId
import app.lekto.core.vault.VaultCodec
import app.lekto.core.vault.VaultRecord
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.jsonObject
import kotlin.time.Instant

/**
 * A **Book**'s **Catalogue origin** on its vault record (ADR-0055; issue #359):
 * the four facts that let the **Catalogue** recognise a downloaded book, carried
 * in the same record body so they travel through export and **Sync**. The field
 * is appended and defaulted, so a record written before it existed still decodes
 * as a hand-imported book.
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
                catalogue = CatalogueOrigin(
                    source = "standard_ebooks",
                    sourceId = "jane-austen/pride-and-prejudice",
                    pageUrl = "https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice",
                    licence = "CC0-1.0",
                ),
            )

            val record = BookRecord.of(book, Instant.fromEpochMilliseconds(0), DeviceId("device-a"))

            BookRecord.bookOf(record) shouldBe book
        }

        test("a record written before the origin existed decodes as a hand-imported book") {
            val body = """
                {
                  "id": "lantern.epub",
                  "title": "The Lantern Keeper",
                  "language": "en",
                  "format": "EPUB",
                  "fileName": "lantern.epub"
                }
            """.trimIndent()
            val record = VaultRecord(
                id = "lantern.epub",
                kind = BookRecord.KIND,
                schemaVersion = 1,
                updatedAt = Instant.fromEpochMilliseconds(0),
                deviceId = DeviceId("device-a"),
                body = VaultCodec.json.parseToJsonElement(body).jsonObject,
            )

            BookRecord.bookOf(record) shouldBe Book(
                id = "lantern.epub",
                title = "The Lantern Keeper",
                language = "en",
                format = BookFormat.EPUB,
                fileName = "lantern.epub",
                author = null,
            )
            BookRecord.bookOf(record).catalogue shouldBe null
        }
    })

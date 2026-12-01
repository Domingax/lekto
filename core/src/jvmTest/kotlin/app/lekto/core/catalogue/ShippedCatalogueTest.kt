package app.lekto.core.catalogue

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe

/**
 * The **Catalogue** the build ships (issue #362): the committed asset beside the
 * domain's classes must still be one the build's reader understands, or the
 * section would open with no rows on every desktop client.
 */
class ShippedCatalogueTest :
    FunSpec({

        test("the build ships a readable catalogue of Standard Ebooks entries") {
            val entries = shippedCatalogue().shouldNotBeNull()

            entries.shouldNotBeEmpty()
            entries.map(CatalogueEntry::source).distinct() shouldContain "standard_ebooks"
            entries.all { entry -> entry.licence.isNotBlank() } shouldBe true
        }

        test("the shipped English entries carry source covers and the Italian ones keep the plate") {
            val entries = shippedCatalogue().shouldNotBeNull()
            val english = entries.filter { entry -> entry.source == "standard_ebooks" }
            val italian = entries.filter { entry -> entry.source == "liber_liber" }

            english.any { entry -> entry.coverUrl != null } shouldBe true
            italian.none { entry -> entry.coverUrl != null } shouldBe true
        }
    })

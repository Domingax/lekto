package app.lekto.core.theme

import app.lekto.core.MasteryLevel
import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.InMemoryVaultStore
import app.lekto.testkit.testVaultRecord
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain

/**
 * The **Mastery palette**'s JSON document store (ADR-0068; ADR-0061's document,
 * ADR-0023's pattern): a save lands at the store's own path, the reader's colours
 * round-trip paper by paper, and the document never touches a vault record or
 * its export. An absent or corrupt document reads as no choices, so every level
 * keeps its **Default ramp** rather than a crash.
 */
class JsonMasteryPaletteStoreTest :
    FunSpec({

        test("a save writes one document under the store's own path") {
            val files = InMemoryVaultFileSystem()

            JsonMasteryPaletteStore(files).save(
                MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#123456"),
            )

            files.listFiles() shouldBe listOf(JsonMasteryPaletteStore.PATH)
        }

        test("the reader's colours round-trip, paper by paper") {
            val files = InMemoryVaultFileSystem()
            val choices = MasteryPaletteChoices.None
                .choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#123456")
                .choosing(AppTheme.DARK, MasteryLevel.FAMILIAR, "#ABCDEF")
                .choosing(AppTheme.SEPIA, MasteryLevel.LEARNED, "#0a0B0c")

            JsonMasteryPaletteStore(files).save(choices)

            JsonMasteryPaletteStore(files).load() shouldBe choices
        }

        test("an absent document reads as no choices") {
            JsonMasteryPaletteStore(InMemoryVaultFileSystem()).load() shouldBe MasteryPaletteChoices.None
        }

        test("a mixed-case document reads as the uppercase the screen shows") {
            val files = InMemoryVaultFileSystem()
            files.writeAtomically(
                JsonMasteryPaletteStore.PATH,
                """{"papers":{"LIGHT":{"unknown":"#abcdef"}}}""".encodeToByteArray(),
            )

            val choices = JsonMasteryPaletteStore(files).load()

            choices.colourOf(AppTheme.LIGHT, MasteryLevel.UNKNOWN) shouldBe "#ABCDEF"
        }

        test("an unreadable stored colour reads as no choice") {
            val files = InMemoryVaultFileSystem()
            files.writeAtomically(
                JsonMasteryPaletteStore.PATH,
                """{"papers":{"LIGHT":{"unknown":"not-a-colour"}}}""".encodeToByteArray(),
            )

            val choices = JsonMasteryPaletteStore(files).load()

            choices.colourOf(AppTheme.LIGHT, MasteryLevel.UNKNOWN) shouldBe null
            choices.isEmpty shouldBe true
        }

        test("a corrupt document reads as no choices") {
            val files = InMemoryVaultFileSystem()
            files.writeAtomically(JsonMasteryPaletteStore.PATH, "{ not a palette".encodeToByteArray())

            JsonMasteryPaletteStore(files).load() shouldBe MasteryPaletteChoices.None
        }

        test("the palette never lands in the vault or its export (ADR-0068)") {
            val settings = InMemoryVaultFileSystem()
            val vault = InMemoryVaultStore()

            JsonMasteryPaletteStore(settings).save(
                MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#123456"),
            )
            vault.put(testVaultRecord("vocabulary"))

            // The palette lives under the settings root, not the vault's kinds, so it
            // is structurally absent from an export and a sync (ADR-0005, ADR-0068).
            settings.listFiles() shouldBe listOf(JsonMasteryPaletteStore.PATH)
            vault.all().map { record -> record.kind } shouldBe listOf("vocabulary")
            vault.exportBundle().decodeToString() shouldNotContain "mastery-palette"
        }
    })

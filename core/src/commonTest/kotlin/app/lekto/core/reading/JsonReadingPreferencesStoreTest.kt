package app.lekto.core.reading

import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.InMemoryVaultStore
import app.lekto.testkit.testVaultRecord
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain

/**
 * The reading preferences' JSON document store (ADR-0035; ADR-0023's pattern): a
 * chosen preference round-trips, an absent document reads as the defaults, and
 * the preference lands at the store's own path so it never touches a vault record
 * or its export. The corrupt and unknown-value fallbacks belong to the shared
 * `JsonDocument` and are tested once there (ADR-0061).
 */
class JsonReadingPreferencesStoreTest :
    FunSpec({

        test("a save writes one document under the store's own path") {
            val files = InMemoryVaultFileSystem()

            JsonReadingPreferencesStore(files).save(ReadingPreferences(size = 24f))

            files.listFiles() shouldBe listOf(JsonReadingPreferencesStore.PATH)
        }

        test("a chosen preference round-trips") {
            val files = InMemoryVaultFileSystem()
            val preferences = ReadingPreferences(ReadingFace.SANS_SERIF, 24f, ReadingMargin.WIDE)

            JsonReadingPreferencesStore(files).save(preferences)

            JsonReadingPreferencesStore(files).load() shouldBe preferences
        }

        test("an absent document reads as the defaults") {
            JsonReadingPreferencesStore(InMemoryVaultFileSystem()).load() shouldBe ReadingPreferences.DEFAULT
        }

        test("the preference never lands in the vault or its export (ADR-0035)") {
            val settings = InMemoryVaultFileSystem()
            val vault = InMemoryVaultStore()

            JsonReadingPreferencesStore(settings).save(ReadingPreferences(size = 24f))
            vault.put(testVaultRecord("vocabulary"))

            // The preference lives under the settings root, not the vault's kinds, so
            // it is structurally absent from an export and a sync (ADR-0005, ADR-0035).
            settings.listFiles() shouldBe listOf(JsonReadingPreferencesStore.PATH)
            vault.all().map { record -> record.kind } shouldBe listOf("vocabulary")
            vault.exportBundle().decodeToString() shouldNotContain "reading-preferences"
        }
    })

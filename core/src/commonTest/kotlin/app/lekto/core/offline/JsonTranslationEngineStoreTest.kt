package app.lekto.core.offline

import app.lekto.testkit.InMemoryVaultFileSystem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * The engine choice's JSON document store (spec #367; issue #370): an absent
 * document reads as the provider default, a saved choice round-trips, and the
 * preselect rule is pure domain logic beside it. The corrupt and unknown-engine
 * fallbacks belong to the shared `JsonDocument` and are tested once there
 * (ADR-0061).
 */
class JsonTranslationEngineStoreTest :
    FunSpec({

        test("an absent document reads as the provider default") {
            JsonTranslationEngineStore(InMemoryVaultFileSystem()).load() shouldBe TranslationEngineSettings()
        }

        test("a saved choice round-trips") {
            val files = InMemoryVaultFileSystem()
            val settings = TranslationEngineSettings(engine = TranslationEngine.OFFLINE, chosen = true)

            JsonTranslationEngineStore(files).save(settings)

            JsonTranslationEngineStore(files).load() shouldBe settings
        }

        test("a save writes one document under the store's own path") {
            val files = InMemoryVaultFileSystem()

            JsonTranslationEngineStore(files).save(TranslationEngineSettings(engine = TranslationEngine.OFFLINE))

            files.listFiles() shouldBe listOf(JsonTranslationEngineStore.PATH)
        }

        test("the first successful install selects the offline translator") {
            TranslationEngineSettings().afterModelInstalled() shouldBe TranslationEngineSettings(
                engine = TranslationEngine.OFFLINE,
                chosen = false,
                modelEverInstalled = true,
            )
        }

        test("the first install never overrides an explicit provider choice") {
            TranslationEngineSettings(chosen = true, engine = TranslationEngine.PROVIDER)
                .afterModelInstalled() shouldBe TranslationEngineSettings(
                engine = TranslationEngine.PROVIDER,
                chosen = true,
                modelEverInstalled = true,
            )
        }

        test("a later install keeps the reader's current engine") {
            TranslationEngineSettings(
                engine = TranslationEngine.PROVIDER,
                chosen = true,
                modelEverInstalled = true,
            ).afterModelInstalled().engine shouldBe TranslationEngine.PROVIDER
        }

        test("an explicit choice is remembered") {
            TranslationEngineSettings().withChoice(TranslationEngine.OFFLINE) shouldBe
                TranslationEngineSettings(engine = TranslationEngine.OFFLINE, chosen = true)
        }

        test("deleting the model switches to the provider only when one is configured") {
            val offline = TranslationEngineSettings(
                engine = TranslationEngine.OFFLINE,
                modelEverInstalled = true,
            )

            offline.afterModelRemoved(providerConfigured = true).engine shouldBe TranslationEngine.PROVIDER
            offline.afterModelRemoved(providerConfigured = false).engine shouldBe TranslationEngine.OFFLINE
        }

        test("deleting the model leaves a provider choice alone") {
            TranslationEngineSettings(engine = TranslationEngine.PROVIDER, chosen = true)
                .afterModelRemoved(providerConfigured = false) shouldBe
                TranslationEngineSettings(engine = TranslationEngine.PROVIDER, chosen = true)
        }
    })

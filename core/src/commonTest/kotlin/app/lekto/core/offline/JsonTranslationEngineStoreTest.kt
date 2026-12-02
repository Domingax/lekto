package app.lekto.core.offline

import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.TranslationEngineStoreContract
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * The engine choice's JSON document (spec #367; issue #370): the contract's
 * cases over an in-memory store, and the resilience a document store owes a
 * reader whose file was damaged or written by a future build.
 */
class JsonTranslationEngineStoreTest :
    FunSpec({

        TranslationEngineStoreContract {
            JsonTranslationEngineStore(InMemoryVaultFileSystem())
        }.cases().forEach { case -> test(case.name) { case.body() } }

        test("a corrupt document reads as the provider default, not a crash") {
            val files = InMemoryVaultFileSystem()
            files.writeAtomically(JsonTranslationEngineStore.PATH, "not json at all".encodeToByteArray())

            JsonTranslationEngineStore(files).load() shouldBe TranslationEngineSettings()
        }

        test("a document naming an unknown engine reads as the provider default") {
            val files = InMemoryVaultFileSystem()
            val document = """{"engine":"MADE_UP","chosen":true,"modelEverInstalled":true}"""
            files.writeAtomically(JsonTranslationEngineStore.PATH, document.encodeToByteArray())

            JsonTranslationEngineStore(files).load() shouldBe TranslationEngineSettings()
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

package app.lekto.core.llm

import app.lekto.testkit.InMemoryVaultFileSystem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * The LLM configuration's JSON document store (issue #88; ADR-0023): a saved
 * configuration round-trips, an absent document reads as the default, and the
 * save lands at the store's own path so the configuration never touches a vault
 * record. The corrupt and unknown-provider fallbacks belong to the shared
 * `JsonDocument` and are tested once there (ADR-0061).
 */
class JsonLlmSettingsStoreTest :
    FunSpec({

        test("an absent document reads as the default configuration") {
            JsonLlmSettingsStore(InMemoryVaultFileSystem()).load() shouldBe LlmProviderConfig.DEFAULT
        }

        test("a saved configuration round-trips, custom base URL included") {
            val files = InMemoryVaultFileSystem()
            val config = LlmProviderConfig(
                LlmProvider.CUSTOM,
                "my-model",
                customBaseUrl = "https://example.test/v1",
            )

            JsonLlmSettingsStore(files).save(config)

            JsonLlmSettingsStore(files).load() shouldBe config
        }

        test("a save writes one document under the store's own path") {
            val files = InMemoryVaultFileSystem()

            JsonLlmSettingsStore(files).save(LlmProviderConfig(LlmProvider.OPENAI, "gpt-4o-mini"))

            files.listFiles() shouldBe listOf(JsonLlmSettingsStore.PATH)
        }
    })

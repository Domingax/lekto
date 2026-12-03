package app.lekto.core.offline

import app.lekto.core.vault.DerivedAssetStore
import app.lekto.testkit.InMemoryVaultFileSystem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json

/**
 * The shipped model catalogue and its published manifest (issue #370; spec #367):
 * the card always has an entry, a manifest this build understands moves the
 * pinned URL and fingerprint, and an unreachable, malformed or future document
 * never replaces the shipped entry or a previously cached one.
 */
class OfflineModelCatalogTest :
    FunSpec({

        fun catalog(
            downloader: app.lekto.core.language.ManifestDownloader,
            derived: DerivedAssetStore = DerivedAssetStore(InMemoryVaultFileSystem()),
        ): OfflineModelCatalog = OfflineModelCatalog(derived, downloader, URL)

        fun manifest(model: OfflineModel, format: Int = OfflineModelCatalog.FORMAT_VERSION): ByteArray =
            """{"formatVersion":$format,"models":[${Json.encodeToString(model)}]}""".encodeToByteArray()

        test("with no cache and no fetch the card renders the shipped entry") {
            val shipped = catalog(downloader = { error("no network") })

            shipped.current() shouldBe OfflineModels.SHIPPED
        }

        test("a manifest this build understands updates the pinned URL and fingerprint and is cached") {
            val derived = DerivedAssetStore(InMemoryVaultFileSystem())
            val refreshed = OfflineModels.SHIPPED.copy(
                url = "https://example.test/model.gguf",
                sha256 = "A".repeat(64),
                version = "hy-mt3-1.8b-q4_k_m-2",
            )
            val catalog = catalog(downloader = { manifest(refreshed) }, derived = derived)

            catalog.reload() shouldBe refreshed

            catalog.current() shouldBe refreshed
            derived.paths() shouldBe listOf(OfflineModelCatalog.PATH)
        }

        test("a malformed manifest leaves the shipped entry in place and is not cached") {
            val derived = DerivedAssetStore(InMemoryVaultFileSystem())
            val catalog = catalog(downloader = { "not json".encodeToByteArray() }, derived = derived)

            catalog.reload() shouldBe OfflineModels.SHIPPED

            derived.paths() shouldBe emptyList()
        }

        test("a manifest of a future format is refused and is not cached") {
            val derived = DerivedAssetStore(InMemoryVaultFileSystem())
            val future = OfflineModels.SHIPPED.copy(url = "https://example.test/new.gguf")
            val catalog = catalog(
                downloader = { manifest(future, format = OfflineModelCatalog.FORMAT_VERSION + 1) },
                derived = derived,
            )

            catalog.reload() shouldBe OfflineModels.SHIPPED

            derived.paths() shouldBe emptyList()
        }

        test("an unreachable manifest leaves a previously cached entry in place") {
            val derived = DerivedAssetStore(InMemoryVaultFileSystem())
            val cached = OfflineModels.SHIPPED.copy(url = "https://example.test/cached.gguf")
            var served: ByteArray? = manifest(cached)
            val catalog = catalog(downloader = { served ?: error("offline") }, derived = derived)
            catalog.reload() shouldBe cached

            served = null

            catalog.reload() shouldBe cached
            catalog.current() shouldBe cached
        }

        test("a manifest fetched after the entry was read replaces the cached parse") {
            val derived = DerivedAssetStore(InMemoryVaultFileSystem())
            val refreshed = OfflineModels.SHIPPED.copy(url = "https://example.test/refreshed.gguf")
            val catalog = catalog(downloader = { manifest(refreshed) }, derived = derived)

            catalog.current() shouldBe OfflineModels.SHIPPED

            catalog.reload() shouldBe refreshed
            catalog.current() shouldBe refreshed
        }

        test("a manifest without the shipped model's entry changes nothing") {
            val other = OfflineModels.SHIPPED.copy(id = "another-model")
            val catalog = catalog(downloader = { manifest(other) })

            catalog.reload() shouldBe OfflineModels.SHIPPED
        }

        test("the shipped entry carries the pinned facts the card and download rely on") {
            OfflineModels.SHIPPED.name shouldBe "Hy-MT3-1.8B"
            OfflineModels.SHIPPED.fileName shouldBe "Hy-MT3-1.8B-Q4_K_M.gguf"
            OfflineModels.SHIPPED.sizeBytes shouldBe 1_348_432_160L
            OfflineModels.SHIPPED.sizeLabel shouldBe "1.26 GB"
            OfflineModels.SHIPPED.languages shouldBe 102
            OfflineModels.SHIPPED.license shouldBe "Apache-2.0"
            OfflineModels.SHIPPED.author shouldBe "Tencent Hunyuan"
            OfflineModels.SHIPPED.sha256 shouldBe
                "bae6e591103654ff43ef0de7d1492f6e6df1f955505f6bb2cc52e86fc399a942"
            OfflineModels.SHIPPED.url shouldBe
                "https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF/resolve/" +
                "02969629feae5b30a9c084179517a5de188f8862/Hy-MT3-1.8B-Q4_K_M.gguf"
        }
    }) {
    companion object {
        const val URL = "https://example.test/models.json"
    }
}

package app.lekto.core.offline

import app.lekto.core.vault.DerivedAssetStore
import app.lekto.testkit.FakeOfflineModelDownloader
import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.InMemoryVaultStore
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.test.assertFalse

/**
 * The **Offline translator** model's lifecycle (issue #370): it reports what is
 * installed, downloads on demand into a dedicated app-private root, reports a
 * full disk and a failed transfer as outcomes, installs only verified bytes and
 * removes the file when asked. The model's weights are never a **Vault** record,
 * so an export can never carry them.
 */
class OfflineModelInstallerTest :
    FunSpec({

        fun installer(
            files: InMemoryVaultFileSystem = InMemoryVaultFileSystem(),
            totalMemoryBytes: Long? = null,
            downloader: FakeOfflineModelDownloader? = null,
        ): Triple<OfflineModelInstaller, FakeOfflineModelDownloader, DerivedAssetStore> {
            val derived = DerivedAssetStore(files)
            val fake = downloader ?: FakeOfflineModelDownloader(
                derived = derived,
                installedBytes = ByteArray(TEST_MODEL.sizeBytes.toInt()),
            )
            val install = OfflineModelInstaller(
                models = derived,
                downloader = fake,
                model = { TEST_MODEL },
                totalMemoryBytes = totalMemoryBytes,
            )
            return Triple(install, fake, derived)
        }

        test("a fresh installer reports the model as not downloaded") {
            val (modelInstaller, _, derived) = installer()

            modelInstaller.status() shouldBe OfflineModelState.NotDownloaded
            modelInstaller.installedPath() shouldBe null
            derived.paths().shouldBeEmpty()
        }

        test("an install downloads the model, reports it installed and exposes its path") {
            val (modelInstaller, downloader, derived) = installer()
            val progress = mutableListOf<OfflineDownloadProgress>()

            val state = modelInstaller.install { progress += it }

            state shouldBe OfflineModelState.Installed
            modelInstaller.status() shouldBe OfflineModelState.Installed
            modelInstaller.installedPath() shouldBe TEST_PATH
            derived.size(TEST_PATH) shouldBe TEST_MODEL.sizeBytes
            downloader.calls shouldBe 1
            downloader.lastUrl shouldBe TEST_MODEL.url
            downloader.lastSha256 shouldBe TEST_MODEL.sha256
            downloader.lastExpectedBytes shouldBe TEST_MODEL.sizeBytes
            progress.first().shouldBeInstanceOf<OfflineDownloadProgress.Downloading>()
            progress.last() shouldBe OfflineDownloadProgress.Verifying
        }

        test("the model lives in its own root, outside the vault and its export") {
            val vault = InMemoryVaultStore()
            val files = InMemoryVaultFileSystem()
            val (modelInstaller, _, _) = installer(files)

            modelInstaller.install() shouldBe OfflineModelState.Installed

            val export = vault.exportBundle().decodeToString()
            assertFalse(export.contains(TEST_MODEL.id), "the export cannot name the model")
            assertFalse(export.contains(TEST_MODEL.fileName), "the export cannot carry the model")
            vault.files.listFiles().shouldBeEmpty()
            files.listFiles() shouldBe listOf(TEST_PATH, TEST_VERSION_PATH)
        }

        test("a successful install records the catalogue version beside the weights") {
            val (modelInstaller, _, derived) = installer()

            modelInstaller.install() shouldBe OfflineModelState.Installed

            derived.get(TEST_VERSION_PATH)?.decodeToString() shouldBe TEST_MODEL.version
            modelInstaller.installedVersion() shouldBe TEST_MODEL.version
        }

        test("a newer catalogue entry reports the older installed version until the model is installed again") {
            var offered = TEST_MODEL
            val derived = DerivedAssetStore(InMemoryVaultFileSystem())
            val downloader = FakeOfflineModelDownloader(
                derived = derived,
                installedBytes = ByteArray(TEST_MODEL.sizeBytes.toInt()),
            )
            val modelInstaller = OfflineModelInstaller(
                models = derived,
                downloader = downloader,
                model = { offered },
            )

            modelInstaller.install() shouldBe OfflineModelState.Installed
            offered = TEST_MODEL.copy(version = "hy-mt3-1.8b-q4_k_m-2")

            modelInstaller.status() shouldBe OfflineModelState.Installed
            modelInstaller.installedVersion() shouldBe TEST_MODEL.version

            modelInstaller.install() shouldBe OfflineModelState.Installed
            modelInstaller.installedVersion() shouldBe offered.version
        }

        test("a failed transfer leaves no installed model and keeps the partial to resume") {
            val files = InMemoryVaultFileSystem()
            val derived = DerivedAssetStore(files)
            val downloader = FakeOfflineModelDownloader(derived).apply {
                result = OfflineDownloadResult.Failed
                partialBytes = byteArrayOf(1, 2, 3)
            }
            val (modelInstaller, _, _) = installer(files, downloader = downloader)

            modelInstaller.install() shouldBe OfflineModelState.Failed

            modelInstaller.status() shouldBe OfflineModelState.NotDownloaded
            modelInstaller.installedPath() shouldBe null
            derived.paths() shouldBe listOf("$TEST_PATH.part")
        }

        test("a failed transfer whose bytes were refused leaves nothing at all") {
            val files = InMemoryVaultFileSystem()
            val derived = DerivedAssetStore(files)
            val downloader = FakeOfflineModelDownloader(derived).apply { result = OfflineDownloadResult.Failed }
            val (modelInstaller, _, _) = installer(files, downloader = downloader)

            modelInstaller.install() shouldBe OfflineModelState.Failed

            derived.paths().shouldBeEmpty()
        }

        test("a full disk is reported with the room that is left, and nothing is installed") {
            val files = InMemoryVaultFileSystem()
            val derived = DerivedAssetStore(files)
            val downloader = FakeOfflineModelDownloader(derived).apply {
                result = OfflineDownloadResult.NoSpace(freeBytes = 4096)
            }
            val (modelInstaller, _, _) = installer(files, downloader = downloader)

            modelInstaller.install() shouldBe OfflineModelState.NoSpace(4096)

            modelInstaller.status() shouldBe OfflineModelState.NotDownloaded
            derived.paths().shouldBeEmpty()
        }

        test("a phone below the memory floor reports it before any download is tried") {
            val (modelInstaller, downloader, _) = installer(totalMemoryBytes = 4_000_000_000L)

            modelInstaller.status() shouldBe
                OfflineModelState.BelowMemoryFloor(OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES)
            modelInstaller.install() shouldBe
                OfflineModelState.BelowMemoryFloor(OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES)
            downloader.calls shouldBe 0
        }

        test("a phone at the memory floor is offered the download") {
            val (modelInstaller, _, _) = installer(totalMemoryBytes = OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES)

            modelInstaller.status() shouldBe OfflineModelState.NotDownloaded
        }

        test("a device that reports no memory total is not refused") {
            val (modelInstaller, _, _) = installer(totalMemoryBytes = null)

            modelInstaller.status() shouldBe OfflineModelState.NotDownloaded
        }

        test("removing the model deletes it and any partial download, reclaiming the space") {
            val files = InMemoryVaultFileSystem()
            val (modelInstaller, _, derived) = installer(files)
            modelInstaller.install() shouldBe OfflineModelState.Installed
            derived.put("$TEST_PATH.part", byteArrayOf(9))

            modelInstaller.remove() shouldBe OfflineModelState.NotDownloaded

            modelInstaller.status() shouldBe OfflineModelState.NotDownloaded
            modelInstaller.installedPath() shouldBe null
            derived.paths().shouldBeEmpty()
        }

        test("an installed model with the wrong length is not reported installed") {
            val files = InMemoryVaultFileSystem()
            val derived = DerivedAssetStore(files)
            derived.put(TEST_PATH, byteArrayOf(1))

            val (modelInstaller, _, _) = installer(files)

            modelInstaller.status() shouldBe OfflineModelState.NotDownloaded
        }

        test("a downloader that throws is reported as a failure, not thrown into the screen") {
            val files = InMemoryVaultFileSystem()
            val derived = DerivedAssetStore(files)
            val downloader = OfflineModelDownloader { _, _, _, _, _ -> error("the wire broke") }
            val modelInstaller = OfflineModelInstaller(derived, downloader, model = { TEST_MODEL })

            modelInstaller.install() shouldBe OfflineModelState.Failed
        }

        test("the installer exposes the model it owns, so the card and the download cannot disagree") {
            val (modelInstaller, _, _) = installer()

            modelInstaller.currentModel shouldBe TEST_MODEL
        }
    }) {
    companion object {
        /** A model scaled down to a few bytes, so the lifecycle is proved without 1.26 GB in CI. */
        val TEST_MODEL: OfflineModel = OfflineModels.SHIPPED.copy(sizeBytes = 8, sizeLabel = "8 B")
        const val TEST_PATH = "hy-mt3-1.8b/Hy-MT3-1.8B-Q4_K_M.gguf"
        const val TEST_VERSION_PATH = "hy-mt3-1.8b/installed-version.txt"
    }
}

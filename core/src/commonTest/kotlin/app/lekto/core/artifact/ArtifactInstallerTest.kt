package app.lekto.core.artifact

import app.lekto.core.dictionary.DictionaryPack
import app.lekto.core.dictionary.DictionaryPackFormat
import app.lekto.core.difficulty.DifficultyFormat
import app.lekto.core.difficulty.WordDifficulty
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.JsonVaultStore
import app.lekto.testkit.ArtifactInstallerContract
import app.lekto.testkit.ArtifactInstallerFixture
import app.lekto.testkit.FakeArtifactFiles
import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.testOfferedArtifact
import app.lekto.testkit.testVaultRecord
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

/**
 * The one installation lifecycle every artifact the **Language manifest**
 * publishes shares (issues #148, #149, #386), run over the pack and table
 * formats so neither adapter can drift again: the dictionary side now removes a
 * refused file exactly as the difficulty side always did. Per-kind tests keep
 * only what makes each artifact itself.
 */
class ArtifactInstallerTest :
    FunSpec({

        val artifact = testOfferedArtifact("lekto-artifact.sqlite.gz")

        context("the dictionary pack format") {
            ArtifactInstallerContract { derived ->
                val files = FakeArtifactFiles(derived, DictionaryPackFormat.pathOf("en", "fr"))
                ArtifactInstallerFixture(
                    installer = ArtifactInstaller(
                        derived = derived,
                        downloader = files,
                        format = DictionaryPackFormat(files, "en", "fr"),
                    ),
                    files = files,
                    path = DictionaryPackFormat.pathOf("en", "fr"),
                    version = DictionaryPack.FORMAT_VERSION,
                    checksumReason =
                    "The downloaded dictionary pack does not match the SHA-256 the manifest published.",
                )
            }.cases(artifact).forEach { case -> test(case.name) { case.body() } }
        }

        context("the difficulty table format") {
            ArtifactInstallerContract { derived ->
                val files = FakeArtifactFiles(derived, DifficultyFormat.pathOf("en"))
                ArtifactInstallerFixture(
                    installer = ArtifactInstaller(
                        derived = derived,
                        downloader = files,
                        format = DifficultyFormat(files, "en"),
                    ),
                    files = files,
                    path = DifficultyFormat.pathOf("en"),
                    version = WordDifficulty.FORMAT_VERSION,
                    checksumReason =
                    "The downloaded reading-level data does not match the SHA-256 the manifest published.",
                )
            }.cases(artifact).forEach { case -> test(case.name) { case.body() } }
        }

        test("a successful install leaves the artifact in the derived store, never in the vault") {
            val vault = JsonVaultStore(InMemoryVaultFileSystem())
            vault.put(testVaultRecord("a"))
            val derived = DerivedAssetStore(InMemoryVaultFileSystem())
            val files = FakeArtifactFiles(derived, DictionaryPackFormat.pathOf("en", "fr"))
            val installer = ArtifactInstaller(
                derived = derived,
                downloader = files,
                format = DictionaryPackFormat(files, "en", "fr"),
            )

            installer.install(artifact).shouldBeInstanceOf<ArtifactState.Ready>()

            derived.paths() shouldBe listOf(DictionaryPackFormat.pathOf("en", "fr"))
            vault.exportBundle().decodeToString().contains("artifact-bytes") shouldBe false
        }
    })

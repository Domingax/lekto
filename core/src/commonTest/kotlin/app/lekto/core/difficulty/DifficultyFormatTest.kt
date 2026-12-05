package app.lekto.core.difficulty

import app.lekto.core.artifact.ArtifactInstaller
import app.lekto.core.artifact.ArtifactState
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.testkit.FakeArtifactFiles
import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.testDifficultyMetadataValues
import app.lekto.testkit.testOfferedArtifact
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

/**
 * What makes a **Difficulty table** itself, once the shared lifecycle has proved
 * the rest (issue #386): its path collapses to a base tag, it opens as a
 * [WordDifficulty], and its metadata is the table's own class.
 */
class DifficultyFormatTest :
    FunSpec({

        test("the language's path collapses to its base tag") {
            DifficultyFormat.pathOf("en-US") shouldBe "difficulty/en/table.sqlite"
        }

        test("opening the installed table yields a table with its own metadata") {
            val derived = DerivedAssetStore(InMemoryVaultFileSystem())
            val files = FakeArtifactFiles(
                derived = derived,
                relativePath = DifficultyFormat.pathOf("en"),
                metadata = testDifficultyMetadataValues(),
            )
            val installer = ArtifactInstaller(
                derived = derived,
                downloader = files,
                format = DifficultyFormat(files, "en"),
            )

            installer.install(testOfferedArtifact("lekto-difficulty-en.sqlite.gz"))
                .shouldBeInstanceOf<ArtifactState.Ready>()

            val table = installer.open().shouldBeInstanceOf<WordDifficulty>()
            table.metadata.attribution shouldBe "wordfreq by Robyn Speer"
        }
    })

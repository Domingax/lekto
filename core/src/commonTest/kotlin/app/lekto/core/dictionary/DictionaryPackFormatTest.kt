package app.lekto.core.dictionary

import app.lekto.core.artifact.ArtifactInstaller
import app.lekto.core.artifact.ArtifactState
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.testkit.FakeArtifactFiles
import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.testOfferedArtifact
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

/**
 * What makes a **Dictionary pack** itself, once the shared lifecycle has proved
 * the rest (issue #386): its path collapses each half to a base tag, it opens as
 * a [DictionaryPack], and its metadata is the pack's own class.
 */
class DictionaryPackFormatTest :
    FunSpec({

        test("the pair's path collapses each half to its base tag") {
            DictionaryPackFormat.pathOf("en-US", "fr-CA") shouldBe "dictionary/en-fr/pack.sqlite"
        }

        test("opening the installed pack yields a pack with its own metadata") {
            val derived = DerivedAssetStore(InMemoryVaultFileSystem())
            val files = FakeArtifactFiles(derived, DictionaryPackFormat.pathOf("en", "fr"))
            val installer = ArtifactInstaller(
                derived = derived,
                downloader = files,
                format = DictionaryPackFormat(files, "en", "fr"),
            )

            installer.install(testOfferedArtifact("lekto-dictionary-en-fr.sqlite.gz"))
                .shouldBeInstanceOf<ArtifactState.Ready>()

            val pack = installer.open().shouldBeInstanceOf<DictionaryPack>()
            pack.metadata.attribution shouldBe "Wiktionary contributors"
            pack.metadata.licenseFullTextUrl shouldBe null
        }
    })

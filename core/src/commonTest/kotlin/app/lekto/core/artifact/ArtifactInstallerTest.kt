package app.lekto.core.artifact

import app.lekto.core.dictionary.DictionaryPack
import app.lekto.core.dictionary.DictionaryPackFormat
import app.lekto.core.difficulty.DifficultyFormat
import app.lekto.core.difficulty.WordDifficulty
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.JsonVaultStore
import app.lekto.testkit.FakeArtifactFiles
import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.MISMATCHED_SHA256
import app.lekto.testkit.testOfferedArtifact
import app.lekto.testkit.testVaultRecord
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.test.assertFailsWith

/**
 * The one installation lifecycle every artifact the **Language manifest**
 * publishes shares (issues #148, #149, #386): it downloads on demand into the
 * derived store, reports what is installed, refuses an artifact whose format it
 * does not understand, and degrades honestly when the download or the artifact
 * fails.
 *
 * The suite is parameterized over the pack and table formats, so neither adapter
 * can drift again: the dictionary side now removes a refused file exactly as the
 * difficulty side always did. Per-kind tests keep only what makes each artifact
 * itself.
 */
class ArtifactInstallerTest :
    FunSpec({

        val artifact = testOfferedArtifact("lekto-artifact.sqlite.gz")

        context("the dictionary pack format") {
            lifecycleCases { derived ->
                val files = FakeArtifactFiles(derived, DictionaryPackFormat.pathOf("en", "fr"))
                fixture(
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
            }.forEach { case -> test(case.name) { case.body() } }
        }

        context("the difficulty table format") {
            lifecycleCases { derived ->
                val files = FakeArtifactFiles(derived, DifficultyFormat.pathOf("en"))
                fixture(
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
            }.forEach { case -> test(case.name) { case.body() } }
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

/** One parameterized lifecycle fixture: the installer, its fake, and the facts the cases share. */
private class Fixture<H : ArtifactHandle>(
    val installer: ArtifactInstaller<H>,
    val files: FakeArtifactFiles,
    val path: String,
    val version: Int,
    val checksumReason: String,
)

@Suppress("LongParameterList") // The fixture's path, version and refusal sentence are independent facts.
private fun <H : ArtifactHandle> fixture(
    installer: ArtifactInstaller<H>,
    files: FakeArtifactFiles,
    path: String,
    version: Int,
    checksumReason: String,
): Fixture<H> = Fixture(installer, files, path, version, checksumReason)

private class LifecycleCase(val name: String, val body: suspend () -> Unit)

/**
 * The cases every [ArtifactFormat] must satisfy, built once and run by both
 * contexts above. [create] builds a fresh installer over a derived store, so a
 * case can also prove what a second installer sees after a refusal.
 */
@Suppress("LongMethod") // One case per line; splitting the list would hide the contract it states.
private fun <H : ArtifactHandle> lifecycleCases(create: (DerivedAssetStore) -> Fixture<H>): List<LifecycleCase> {
    val artifact = testOfferedArtifact("lekto-artifact.sqlite.gz")
    fun fresh(): Pair<DerivedAssetStore, Fixture<H>> =
        DerivedAssetStore(InMemoryVaultFileSystem()).let { derived -> derived to create(derived) }

    return listOf(
        LifecycleCase("an install downloads the artifact, reports it ready and opens it") {
            val (derived, fixture) = fresh()

            val state = fixture.installer.install(artifact)

            state.shouldBeInstanceOf<ArtifactState.Ready>()
            fixture.installer.status().shouldBeInstanceOf<ArtifactState.Ready>()
            fixture.installer.open() shouldNotBe null
            fixture.files.downloads shouldBe 1
            fixture.files.lastUrl shouldBe artifact.url
            derived.paths() shouldBe listOf(fixture.path)
        },
        LifecycleCase("an uninstalled artifact reports not installed and cannot be opened") {
            val (_, fixture) = fresh()

            fixture.installer.status() shouldBe ArtifactState.NotInstalled
            fixture.installer.open() shouldBe null
        },
        LifecycleCase("an artifact of an unsupported format is refused, reported and removed") {
            val (derived, fixture) = fresh()
            fixture.files.version = fixture.version + 1

            fixture.installer.install(artifact) shouldBe
                ArtifactState.Incompatible(fixture.version + 1, fixture.version)
            fixture.installer.status() shouldBe ArtifactState.Incompatible(fixture.version + 1, fixture.version)
            // The refused file is gone, so a fresh installer sees nothing to refuse.
            create(derived).installer.status() shouldBe ArtifactState.NotInstalled
        },
        LifecycleCase("a corrupt artifact degrades to a corrupt state rather than throwing, and is removed") {
            val (derived, fixture) = fresh()
            fixture.files.openFailure = IllegalStateException("file is not a database")

            val state = fixture.installer.install(artifact)

            state.shouldBeInstanceOf<ArtifactState.Corrupt>().reason shouldBe "file is not a database"
            create(derived).installer.status() shouldBe ArtifactState.NotInstalled
        },
        LifecycleCase("a download whose digest is not the manifest's is refused, not installed") {
            val (derived, fixture) = fresh()
            fixture.files.servedSha256 = MISMATCHED_SHA256

            val state = fixture.installer.install(artifact)

            state.shouldBeInstanceOf<ArtifactState.Corrupt>().reason shouldBe fixture.checksumReason
            fixture.installer.status() shouldBe state
            fixture.installer.open() shouldBe null
            derived.paths() shouldBe emptyList()
        },
        LifecycleCase("a refused download leaves an artifact already installed in place") {
            val (derived, fixture) = fresh()
            fixture.installer.install(artifact).shouldBeInstanceOf<ArtifactState.Ready>()
            fixture.files.servedSha256 = MISMATCHED_SHA256

            fixture.installer.install(artifact).shouldBeInstanceOf<ArtifactState.Ready>()

            fixture.installer.status().shouldBeInstanceOf<ArtifactState.Ready>()
            fixture.installer.open() shouldNotBe null
            derived.paths() shouldBe listOf(fixture.path)
        },
        LifecycleCase("a failed download propagates and leaves nothing installed") {
            val (_, fixture) = fresh()
            fixture.files.failure = java.io.IOException("offline")

            assertFailsWith<java.io.IOException> { fixture.installer.install(artifact) }

            fixture.installer.status() shouldBe ArtifactState.NotInstalled
        },
        LifecycleCase("a pre-existing incompatible artifact is refused and removed on inspection") {
            val (derived, fixture) = fresh()
            derived.put(fixture.path, byteArrayOf(1))
            fixture.files.version = fixture.version + 1

            fixture.installer.status() shouldBe ArtifactState.Incompatible(fixture.version + 1, fixture.version)

            derived.paths() shouldBe emptyList()
            fixture.installer.open() shouldBe null
        },
        LifecycleCase("a pre-existing unreadable artifact is refused and removed on inspection") {
            val (derived, fixture) = fresh()
            derived.put(fixture.path, byteArrayOf(1))
            fixture.files.openFailure = IllegalStateException("file is not a database")

            fixture.installer.status() shouldBe ArtifactState.Corrupt("file is not a database")

            derived.paths() shouldBe emptyList()
            fixture.installer.open() shouldBe null
        },
        LifecycleCase("closing the installer releases the open artifact, and a later status reopens it") {
            val (_, fixture) = fresh()
            fixture.installer.install(artifact)

            fixture.installer.close()

            // The file is still installed, so a fresh status opens it again.
            fixture.installer.status().shouldBeInstanceOf<ArtifactState.Ready>()
        },
    )
}

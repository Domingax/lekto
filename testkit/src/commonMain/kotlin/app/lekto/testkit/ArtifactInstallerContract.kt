package app.lekto.testkit

import app.lekto.core.artifact.ArtifactInstaller
import app.lekto.core.artifact.ArtifactState
import app.lekto.core.language.OfferedArtifact
import app.lekto.core.vault.DerivedAssetStore

/** One fixture a contract case builds: the installer, its fake, and the facts the cases share. */
@Suppress("LongParameterList") // The path, version and refusal sentence are independent facts the cases assert.
class ArtifactInstallerFixture<H : AutoCloseable>(
    val installer: ArtifactInstaller<H>,
    val files: FakeArtifactFiles,
    val path: String,
    val version: Int,
    val checksumReason: String,
)

/**
 * The one installation lifecycle every artifact the **Language manifest**
 * publishes shares (issues #148, #149, #386): it downloads on demand into the
 * derived store, reports what is installed, refuses an artifact whose format it
 * does not understand, and degrades honestly when the download or the artifact
 * fails.
 *
 * A format adapter supplies only its path, version, open and metadata through
 * [create]; the cases then prove the shared behaviour once, for the **Dictionary
 * pack** and the **Difficulty table** alike. The factory is also handed the
 * derived store so a case can build a second installer and prove what a refusal
 * left behind.
 */
class ArtifactInstallerContract<H : AutoCloseable>(
    private val create: (DerivedAssetStore) -> ArtifactInstallerFixture<H>,
) {

    /** The contract's cases, over [artifact] the manifest publishes. */
    @Suppress("LongMethod") // One case per line; splitting the list would hide the contract it states.
    fun cases(artifact: OfferedArtifact = testOfferedArtifact("lekto-artifact.sqlite.gz")): List<SuspendContractCase> {
        fun fresh(): Pair<DerivedAssetStore, ArtifactInstallerFixture<H>> =
            DerivedAssetStore(InMemoryVaultFileSystem()).let { derived -> derived to create(derived) }

        return listOf(
            SuspendContractCase("an install downloads the artifact, reports it ready and opens it") {
                val (derived, fixture) = fresh()

                val state = fixture.installer.install(artifact)

                expectTrue(state is ArtifactState.Ready, "a fresh install is ready")
                expectTrue(fixture.installer.status() is ArtifactState.Ready, "status agrees with the install")
                expectTrue(fixture.installer.open() != null, "a ready artifact opens")
                expectEquals(1, fixture.files.downloads, "one download")
                expectEquals(artifact.url, fixture.files.lastUrl, "the manifest's own address")
                expectEquals(listOf(fixture.path), derived.paths(), "the derived store holds the artifact")
            },
            SuspendContractCase("an uninstalled artifact reports not installed and cannot be opened") {
                val (_, fixture) = fresh()

                expectEquals(ArtifactState.NotInstalled, fixture.installer.status(), "no artifact is installed")
                expectEquals(null, fixture.installer.open(), "an absent artifact cannot open")
            },
            SuspendContractCase("an artifact of an unsupported format is refused, reported and removed") {
                val (derived, fixture) = fresh()
                fixture.files.version = fixture.version + 1
                val refused = ArtifactState.Incompatible(fixture.version + 1, fixture.version)

                expectEquals(refused, fixture.installer.install(artifact), "the format is refused")
                expectEquals(refused, fixture.installer.status(), "the refusal is reported")
                // The refused file is gone, so a fresh installer sees nothing to refuse.
                expectEquals(
                    ArtifactState.NotInstalled,
                    create(derived).installer.status(),
                    "a refused file is removed",
                )
            },
            SuspendContractCase("a corrupt artifact degrades to a corrupt state rather than throwing, and is removed") {
                val (derived, fixture) = fresh()
                fixture.files.openFailure = IllegalStateException("file is not a database")

                val state = fixture.installer.install(artifact)

                expectEquals("file is not a database", (state as? ArtifactState.Corrupt)?.reason, "the file's failure")
                expectEquals(
                    ArtifactState.NotInstalled,
                    create(derived).installer.status(),
                    "a corrupt file is removed",
                )
            },
            SuspendContractCase("a download whose digest is not the manifest's is refused, not installed") {
                val (derived, fixture) = fresh()
                fixture.files.servedSha256 = MISMATCHED_SHA256

                val state = fixture.installer.install(artifact)

                expectEquals(fixture.checksumReason, (state as? ArtifactState.Corrupt)?.reason, "the digest is refused")
                expectEquals(state, fixture.installer.status(), "the mismatch is reported")
                expectEquals(null, fixture.installer.open(), "a mismatched artifact does not open")
                expectEquals(emptyList<String>(), derived.paths(), "nothing is installed")
            },
            SuspendContractCase("a refused download leaves an artifact already installed in place") {
                val (derived, fixture) = fresh()
                expectTrue(fixture.installer.install(artifact) is ArtifactState.Ready, "the first install is ready")
                fixture.files.servedSha256 = MISMATCHED_SHA256

                expectTrue(fixture.installer.install(artifact) is ArtifactState.Ready, "the good artifact survives")

                expectTrue(fixture.installer.status() is ArtifactState.Ready, "the good artifact is still ready")
                expectTrue(fixture.installer.open() != null, "the good artifact still opens")
                expectEquals(listOf(fixture.path), derived.paths(), "a refused download removed nothing")
            },
            SuspendContractCase("a failed download propagates and leaves nothing installed") {
                val (_, fixture) = fresh()
                fixture.files.failure = java.io.IOException("offline")

                expectFails<java.io.IOException>("a network failure propagates") {
                    fixture.installer.install(artifact)
                }

                expectEquals(ArtifactState.NotInstalled, fixture.installer.status(), "nothing is installed")
            },
            SuspendContractCase("a pre-existing incompatible artifact is refused and removed on inspection") {
                val (derived, fixture) = fresh()
                derived.put(fixture.path, byteArrayOf(1))
                fixture.files.version = fixture.version + 1

                expectEquals(
                    ArtifactState.Incompatible(fixture.version + 1, fixture.version),
                    fixture.installer.status(),
                    "the pre-existing file is refused",
                )

                expectEquals(emptyList<String>(), derived.paths(), "the refused file is removed")
                expectEquals(null, fixture.installer.open(), "the refused file does not open")
            },
            SuspendContractCase("a pre-existing unreadable artifact is refused and removed on inspection") {
                val (derived, fixture) = fresh()
                derived.put(fixture.path, byteArrayOf(1))
                fixture.files.openFailure = IllegalStateException("file is not a database")

                expectEquals(
                    ArtifactState.Corrupt("file is not a database"),
                    fixture.installer.status(),
                    "the unreadable file degrades honestly",
                )

                expectEquals(emptyList<String>(), derived.paths(), "the unreadable file is removed")
                expectEquals(null, fixture.installer.open(), "the unreadable file does not open")
            },
            SuspendContractCase("closing the installer releases the artifact, and a later status reopens it") {
                val (_, fixture) = fresh()
                fixture.installer.install(artifact)

                fixture.installer.close()

                // The file is still installed, so a fresh status opens it again.
                expectTrue(fixture.installer.status() is ArtifactState.Ready, "the installed file is still ready")
                expectTrue(fixture.installer.open() != null, "a later status reopens the artifact")
            },
        )
    }
}

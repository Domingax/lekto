package app.lekto.testkit

import app.lekto.core.artifact.ArtifactMissing
import app.lekto.core.artifact.AssetChecksumMismatch
import app.lekto.core.artifact.PackDownloader
import app.lekto.core.dictionary.PackDatabase
import app.lekto.core.dictionary.PackDatabaseFactory
import app.lekto.core.dictionary.PackRow
import app.lekto.core.vault.DerivedAssetStore

/**
 * A [PackDatabase] that answers just the metadata both published artifacts
 * share, so the one [app.lekto.core.artifact.ArtifactInstaller] lifecycle can be
 * driven without a SQLite file (issue #386).
 */
class FakeArtifactDatabase(
    override val formatVersion: Int,
    private val values: Map<String, String> = testPackMetadataValues(),
) : PackDatabase {

    override fun rows(sql: String, args: List<String>): List<PackRow> =
        if (sql.contains("metadata")) values.map { (key, value) -> listOf(key, value) } else emptyList()

    override fun close() = Unit
}

/**
 * A published artifact's platform I/O as a fake: a download writes [marker]
 * through the [derived] store at [relativePath], and the factory opens whatever
 * version was configured. One fake drives both the pack and the table through the
 * shared lifecycle seam (issue #386).
 */
class FakeArtifactFiles(
    private val derived: DerivedAssetStore,
    private val relativePath: String,
    private val metadata: Map<String, String> = testPackMetadataValues(),
    private val marker: ByteArray = "artifact-bytes".encodeToByteArray(),
    var version: Int = 1,
) : PackDownloader,
    PackDatabaseFactory {

    /** When set, the next download fails with it; used to test graceful failure. */
    var failure: Exception? = null

    /** When set, opening the artifact throws it; used to test a corrupt file. */
    var openFailure: Exception? = null

    /** The digest the fake reports for the bytes it serves; a test changes it to prove refusal (issue #305). */
    var servedSha256: String = TEST_SHA256

    /** The last address the installer asked for; a test asserts it is the manifest's own URL (issue #305). */
    var lastUrl: String? = null
        private set

    /** How many downloads have been attempted. */
    var downloads: Int = 0
        private set

    override fun download(url: String, destination: String, sha256: String) {
        failure?.let { throw it }
        downloads++
        lastUrl = url
        if (!servedSha256.equals(sha256, ignoreCase = true)) throw AssetChecksumMismatch()
        derived.put(relativePath, marker)
    }

    override fun open(path: String): PackDatabase {
        openFailure?.let { throw it }
        if (derived.get(relativePath) == null) throw ArtifactMissing()
        return FakeArtifactDatabase(version, metadata)
    }
}

package app.lekto.core.artifact

/**
 * One kind of published artifact's format seam: where it lives in the
 * device-local derived store, which format version this build reads, how to open
 * it into its domain handle, and the metadata that handle carries.
 *
 * The [ArtifactInstaller] owns the store and the downloader; this seam owns only
 * the format — so the pack and the table share one lifecycle while each keeps its
 * own SQL, metadata class and refusal wording.
 */
interface ArtifactFormat<H : AutoCloseable> {

    /** The artifact's path inside [app.lekto.core.vault.DerivedAssetStore], app-private and never exported. */
    val relativePath: String

    /** The format version this build understands; another is refused as [ArtifactState.Incompatible]. */
    val expectedVersion: Int

    /** The honest sentence a file that cannot be read degrades to. */
    val unreadableReason: String

    /** The honest sentence a download whose bytes do not match the published digest degrades to. */
    val checksumMismatchReason: String

    /** Opens the file at [path] into its domain handle. */
    fun open(path: String): H

    /** The read-only attribution and format version [opened] carries. */
    fun metadataOf(opened: H): ArtifactMetadata
}

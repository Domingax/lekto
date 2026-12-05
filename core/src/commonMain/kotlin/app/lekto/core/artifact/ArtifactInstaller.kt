package app.lekto.core.artifact

import app.lekto.core.language.OfferedArtifact
import app.lekto.core.vault.DerivedAssetStore

/**
 * The lifecycle every artifact the **Language manifest** publishes shares
 * (issues #148, #149): report what is installed, download the published asset on
 * demand into the device-local derived store, validate the format handshake and
 * refuse an artifact this build does not understand.
 *
 * The artifact is a **Derived asset**: it lives under a [DerivedAssetStore], a
 * different root from the vault, so it can never enter the vault or an export.
 * Downloading is blocking; the application runs [install] off the UI thread.
 *
 * The address is carried by the [OfferedArtifact] rather than a field because the
 * **Language manifest** names the asset it published, with its URL and digest,
 * and the app fetches exactly that (issue #305): the installer owns the
 * lifecycle, the catalogue owns the address.
 *
 * A file the installer refuses — [ArtifactState.Corrupt] or
 * [ArtifactState.Incompatible] — is removed on inspection, so it cannot be handed
 * to a reader and a later download starts from a clean store. A good installed
 * artifact is never removed on a checksum mismatch, because the downloader does
 * not replace the destination before the digest matches; only a first install has
 * nothing to keep.
 */
class ArtifactInstaller<H : AutoCloseable>(
    private val derived: DerivedAssetStore,
    private val downloader: PackDownloader,
    private val format: ArtifactFormat<H>,
) : AutoCloseable {

    private var artifact: H? = null
    private var state: ArtifactState? = null

    /** The artifact's current state, inspecting the derived store once and caching the result. */
    fun status(): ArtifactState = state ?: inspect(destination()).also { inspected -> state = inspected }

    /** The open artifact when one is [ArtifactState.Ready], otherwise `null`. */
    fun open(): H? {
        status()
        return artifact
    }

    /**
     * Downloads [offered] and installs it, replacing any previous version. Bytes
     * that do not hash to the manifest's digest are refused before they reach the
     * store, so a previously installed artifact survives and a first install
     * reports the mismatch rather than an artifact (issue #305). An artifact this
     * build otherwise refuses leaves the store clean, so a later download can
     * replace it.
     */
    fun install(offered: OfferedArtifact): ArtifactState {
        try {
            downloader.download(offered.url, destination(), offered.sha256)
        } catch (_: AssetChecksumMismatch) {
            // The downloader never replaced the destination, so a good artifact already
            // installed stays installed; only a first install has nothing to open.
            val inspected = inspect(destination())
            val reported = if (inspected is ArtifactState.Ready) {
                inspected
            } else {
                ArtifactState.Corrupt(format.checksumMismatchReason)
            }
            state = reported
            return reported
        }
        val inspected = inspect(destination())
        state = inspected
        return inspected
    }

    override fun close() {
        artifact?.close()
        artifact = null
        // Forget the cached verdict too: the next status inspects the file again,
        // so it cannot say Ready while open() has nothing to hand back.
        state = null
    }

    private fun destination(): String = derived.storedPath(format.relativePath)

    @Suppress("TooGenericExceptionCaught") // Opening the artifact may fail any way; report it, do not crash.
    private fun inspect(target: String): ArtifactState = try {
        validate(format.open(target))
    } catch (ignored: ArtifactMissing) {
        ArtifactState.NotInstalled
    } catch (failure: Exception) {
        // A file that cannot be read is refused and removed, so it cannot be
        // handed to the reader and a later download starts from a clean store.
        discard()
        ArtifactState.Corrupt(failure.message ?: format.unreadableReason)
    }

    /** Accepts a readable artifact, or names why this build refuses it and drops the refused file. */
    private fun validate(opened: H): ArtifactState {
        val metadata = format.metadataOf(opened)
        if (metadata.formatVersion != format.expectedVersion) {
            opened.close()
            discard()
            return ArtifactState.Incompatible(metadata.formatVersion, format.expectedVersion)
        }
        artifact?.close()
        artifact = opened
        return ArtifactState.Ready(metadata)
    }

    /** Closes and removes the installed artifact, so a refused or stale file cannot linger. */
    private fun discard() {
        artifact?.close()
        artifact = null
        derived.remove(format.relativePath)
    }
}

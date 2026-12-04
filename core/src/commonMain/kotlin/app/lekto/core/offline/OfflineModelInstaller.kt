package app.lekto.core.offline

import app.lekto.core.vault.DerivedAssetStore

/** Where the installed **Offline translator** model stands, for an honest surface (issue #370). */
sealed interface OfflineModelState {

    /** Nothing has been downloaded yet. */
    data object NotDownloaded : OfflineModelState

    /** The download is in flight; [OfflineDownloadProgress] carries how far. */
    data object Downloading : OfflineModelState

    /** The bytes arrived and are being verified. */
    data object Checking : OfflineModelState

    /** The file is present with the expected length and is ready to load. */
    data object Installed : OfflineModelState

    /** The download or its verification did not finish. */
    data object Failed : OfflineModelState

    /** The disk cannot hold the remaining bytes; [freeBytes] is what is available. */
    data class NoSpace(val freeBytes: Long) : OfflineModelState

    /** The device reports less memory than the model needs, so the download is not offered. */
    data class BelowMemoryFloor(val requiredMemoryBytes: Long) : OfflineModelState
}

/** How far a model download has come (issue #370). */
sealed interface OfflineDownloadProgress {

    /** Bytes written so far out of the model's published total. */
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : OfflineDownloadProgress

    /** Every byte arrived; the file is being hashed before it is installed. */
    data object Verifying : OfflineDownloadProgress
}

/** What a model download ended as (issue #370): a first-class outcome, never an exception. */
sealed interface OfflineDownloadResult {

    /** The bytes matched the pinned fingerprint and were renamed into place. */
    data object Installed : OfflineDownloadResult

    /** The disk cannot hold the remaining bytes; [freeBytes] is what is available. */
    data class NoSpace(val freeBytes: Long) : OfflineDownloadResult

    /** The transfer failed, or the bytes did not match the fingerprint. */
    data object Failed : OfflineDownloadResult
}

/**
 * Streams a model's weights to an app-private destination (issue #370). It is
 * blocking, like the pack downloader: the application runs it off the UI thread.
 * A transport failure keeps the partial file so the next attempt resumes it; a
 * fingerprint mismatch deletes it, because those bytes can never be installed.
 */
fun interface OfflineModelDownloader {
    // The address, the destination, the pinned digest, the expected length and the progress
    // listener are five independent facts the wire needs; a bundle would only rename them.
    @Suppress("LongParameterList")
    fun download(
        url: String,
        destination: String,
        sha256: String,
        expectedBytes: Long,
        onProgress: (OfflineDownloadProgress) -> Unit,
    ): OfflineDownloadResult
}

/**
 * The **Offline translator** model's lifecycle (issue #370): it reports what is
 * installed, downloads on demand into a dedicated app-private root, verifies the
 * pinned fingerprint before installing atomically, and removes the file when the
 * reader asks.
 *
 * The model is deliberately **not** a **Vault** record and **not** a regular
 * **Derived asset**: its store is a root of its own, so an export, a sync run or
 * a derived-asset clear can never see a gigabyte of weights (ADR-0005, ADR-0017).
 * [status] measures the file's length without reading it, so a settings screen
 * can compose without hashing 1.26 GB.
 */
class OfflineModelInstaller(
    private val models: DerivedAssetStore,
    private val downloader: OfflineModelDownloader,
    private val model: () -> OfflineModel = { OfflineModels.SHIPPED },
    private val totalMemoryBytes: Long? = null,
) {

    /** The model this installer owns, so the card and the install cannot disagree. */
    val currentModel: OfflineModel get() = model()

    /**
     * The model's persistent state: below the memory floor first, then installed
     * when a file of the expected length is present, otherwise not downloaded.
     * A download in flight is the caller's transient state, never a fact read back
     * from the disk.
     */
    fun status(): OfflineModelState {
        val current = model()
        if (isBelowMemoryFloor()) {
            return OfflineModelState.BelowMemoryFloor(OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES)
        }
        return if (isComplete(current)) OfflineModelState.Installed else OfflineModelState.NotDownloaded
    }

    /**
     * Downloads and installs the model, reporting progress as it goes. A failure
     * is an outcome: a full disk says how much room is left, a transport failure
     * or a fingerprint mismatch leaves nothing installed. Installing replaces a
     * previous file only after the new bytes verify.
     */
    fun install(onProgress: (OfflineDownloadProgress) -> Unit = {}): OfflineModelState {
        val current = model()
        if (isBelowMemoryFloor()) {
            return OfflineModelState.BelowMemoryFloor(OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES)
        }
        val result = downloadSafely(current, onProgress)
        return when (result) {
            OfflineDownloadResult.Installed ->
                if (isComplete(current)) {
                    recordVersion(current)
                    OfflineModelState.Installed
                } else {
                    OfflineModelState.Failed
                }

            is OfflineDownloadResult.NoSpace -> OfflineModelState.NoSpace(result.freeBytes)

            OfflineDownloadResult.Failed -> OfflineModelState.Failed
        }
    }

    /**
     * The version of the weights currently installed, or `null` when none is installed
     * or the install predates the marker. The marker sits beside the weights under the
     * model's own root, so it is replaced with them and removed with them.
     */
    fun installedVersion(): String? = models.get("${model().id}/$VERSION_FILE")
        ?.decodeToString()
        ?.trim()
        ?.takeIf { version -> version.isNotEmpty() }

    /**
     * Removes the installed file and any partial download, reclaiming the space.
     * A filesystem that refuses the delete leaves the file installed rather than
     * claiming space that was not reclaimed.
     */
    fun remove(): OfflineModelState = try {
        val current = model()
        models.remove(pathOf(current))
        models.remove(partPathOf(current))
        models.remove("${current.id}/$VERSION_FILE")
        OfflineModelState.NotDownloaded
    } catch (_: Exception) {
        status()
    }

    /** The app-private absolute path of an installed model, or `null` when none is installed. */
    fun installedPath(): String? =
        if (status() == OfflineModelState.Installed) models.storedPath(pathOf(model())) else null

    /** Catches a downloader that departs from its contract and reports the failure as an outcome. */
    private fun downloadSafely(
        current: OfflineModel,
        onProgress: (OfflineDownloadProgress) -> Unit,
    ): OfflineDownloadResult = try {
        downloader.download(
            url = current.url,
            destination = models.storedPath(pathOf(current)),
            sha256 = current.sha256,
            expectedBytes = current.sizeBytes,
            onProgress = onProgress,
        )
    } catch (_: Exception) {
        OfflineDownloadResult.Failed
    }

    private fun isBelowMemoryFloor(): Boolean {
        val reported = totalMemoryBytes ?: return false
        return reported < OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES
    }

    private fun isComplete(current: OfflineModel): Boolean = models.size(pathOf(current)) == current.sizeBytes

    /** A version marker that cannot be written must not turn a verified install into a failure. */
    private fun recordVersion(current: OfflineModel) {
        runCatching { models.put("${current.id}/$VERSION_FILE", current.version.encodeToByteArray()) }
    }

    /** The model's path under its dedicated root; safe segments, one directory below it. */
    private fun pathOf(current: OfflineModel): String = "${current.id}/${current.fileName}"

    /** The sibling a partial download lives at, so a resume never touches the installed file. */
    private fun partPathOf(current: OfflineModel): String = "${current.id}/${current.fileName}.part"

    private companion object {
        /** Beside the weights, so a re-download replaces it and a delete removes it. */
        const val VERSION_FILE = "installed-version.txt"
    }
}

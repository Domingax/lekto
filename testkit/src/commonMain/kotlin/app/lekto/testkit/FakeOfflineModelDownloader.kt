package app.lekto.testkit

import app.lekto.core.offline.OfflineDownloadProgress
import app.lekto.core.offline.OfflineDownloadResult
import app.lekto.core.offline.OfflineModelDownloader
import app.lekto.core.vault.DerivedAssetStore

/**
 * A scripted [OfflineModelDownloader] for the model installer's and the settings
 * controller's tests: it records the call, reports progress, and writes
 * [installedBytes] into the store when it succeeds.
 *
 * The store must be the same [DerivedAssetStore] the installer reads back from —
 * an in-memory one in tests, whose [DerivedAssetStore.storedPath] is the relative
 * path itself. [partialBytes] writes a partial sibling on a failed attempt, so a
 * test can pin that a kept partial is never reported installed.
 */
class FakeOfflineModelDownloader(
    private val derived: DerivedAssetStore? = null,
    var installedBytes: ByteArray = ByteArray(PLACEHOLDER_SIZE),
) : OfflineModelDownloader {

    /** How many times a download was asked for. */
    var calls: Int = 0

    /** The outcome this download ends as. */
    var result: OfflineDownloadResult = OfflineDownloadResult.Installed

    /** Bytes left in the `.part` sibling when a failed download keeps a partial. */
    var partialBytes: ByteArray? = null

    /** The URL and fingerprint the installer last passed, so a test can pin the pinned facts. */
    var lastUrl: String? = null
    var lastSha256: String? = null
    var lastExpectedBytes: Long = 0

    override fun download(
        url: String,
        destination: String,
        sha256: String,
        expectedBytes: Long,
        onProgress: (OfflineDownloadProgress) -> Unit,
    ): OfflineDownloadResult {
        calls += 1
        lastUrl = url
        lastSha256 = sha256
        lastExpectedBytes = expectedBytes
        onProgress(OfflineDownloadProgress.Downloading(0, expectedBytes))
        if (result == OfflineDownloadResult.Installed) {
            derived?.put(destination, installedBytes)
        } else {
            partialBytes?.let { bytes -> derived?.put("$destination.part", bytes) }
        }
        onProgress(OfflineDownloadProgress.Verifying)
        return result
    }
}

/** A few stand-in bytes for a test that never compares a real model's contents. */
private const val PLACEHOLDER_SIZE = 3

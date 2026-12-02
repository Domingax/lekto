package app.lekto.core.offline

import kotlinx.serialization.Serializable

/**
 * One **Offline translator** model this app can download (issue #370; spec #367):
 * its identity, the address its weights are fetched from, and the fingerprint
 * those bytes must have. It is data, so the settings card renders with no
 * network and a fetched manifest can replace the pinned address without a code
 * change.
 *
 * [sizeLabel] is the number the card shows; [sizeBytes] is the exact figure the
 * disk pre-flight compares against, because a 1.26 GB label is a promise and a
 * byte count is what fits.
 */
@Serializable
data class OfflineModel(
    val id: String,
    val name: String,
    val fileName: String,
    val sizeBytes: Long,
    val sizeLabel: String,
    val languages: Int,
    val license: String,
    val licenseUrl: String,
    val author: String,
    val sourceUrl: String,
    val url: String,
    val sha256: String,
    val version: String,
) {

    /** The model's file name is safe to put in an app-private path, so the card never needs a second id. */
    val isUsable: Boolean
        get() = id.isNotBlank() && name.isNotBlank() && fileName.isNotBlank() &&
            sizeBytes > 0 && url.isNotBlank() && sha256.isNotBlank()
}

/**
 * The model catalogue the app ships (issue #370; spec #367). It is the entry the
 * settings card renders before any network call, and the fallback whenever the
 * published manifest cannot be read.
 *
 * The pinned URL names one immutable commit on Hugging Face, not a branch, so the
 * bytes behind it cannot move; the SHA-256 is the second lock on the same door.
 * The card shows the literal `1.26 GB` the spec settled on; [OfflineModel.sizeBytes]
 * is the exact figure the download uses.
 */
object OfflineModels {

    /** The one model the app ships: Hy-MT3-1.8B, Apache-2.0, 102 languages. */
    val HY_MT3_1_8B: OfflineModel = OfflineModel(
        id = "hy-mt3-1.8b",
        name = "Hy-MT3-1.8B",
        fileName = "Hy-MT3-1.8B-Q4_K_M.gguf",
        sizeBytes = 1_348_432_160L,
        sizeLabel = "1.26 GB",
        languages = 102,
        license = "Apache-2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        author = "Tencent Hunyuan",
        sourceUrl = "https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF",
        url = "https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF/resolve/" +
            "02969629feae5b30a9c084179517a5de188f8862/Hy-MT3-1.8B-Q4_K_M.gguf",
        sha256 = "bae6e591103654ff43ef0de7d1492f6e6df1f955505f6bb2cc52e86fc399a942",
        version = "hy-mt3-1.8b-q4_k_m-1",
    )

    /** The entry the card renders before a manifest is fetched. */
    val SHIPPED: OfflineModel = HY_MT3_1_8B
}

/**
 * The memory floor the model needs on the device (spec #367): the measured
 * 5.4 GiB a 6 GB phone reports, not a literal six gigabytes, because a Pixel 6a
 * reports 5.5 GB and must be accepted. The card names it as the 6 GB phone the
 * reader knows; the number itself is only compared with the platform's report.
 */
const val OFFLINE_MODEL_MEMORY_FLOOR_BYTES: Long = 5_368_709_120L

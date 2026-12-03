package app.lekto.core.offline

import app.lekto.core.language.ManifestDownloader
import app.lekto.core.vault.DerivedAssetStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The published model manifest (issue #370): a format handshake and the entries it updates. */
@Serializable
private data class ModelManifest(val formatVersion: Int = 0, val models: List<OfflineModel> = emptyList())

/**
 * The **Offline translator** model catalogue (issue #370; spec #367): the app
 * ships [OfflineModels.SHIPPED] so the settings card renders with no network, and
 * a small published manifest can move the pinned URL and fingerprint without an
 * app release. It reuses the **Language manifest**'s mechanism — a blocking
 * fetch, a cached derived document, a format handshake — but its own document and
 * cache path, so a model update cannot break the language list.
 *
 * [reload] caches only a well-formed manifest it understands. An unreachable,
 * malformed or refused fetch leaves the shipped entry in place, including before
 * the manifest is ever published.
 */
open class OfflineModelCatalog(
    private val derived: DerivedAssetStore,
    private val downloader: ManifestDownloader,
    private val url: String,
    private val shipped: OfflineModel = OfflineModels.SHIPPED,
    private val json: Json = Json,
) {

    /** The parsed entry the cache held when it was first read, or `null` before that read. */
    private var cached: OfflineModel? = null

    /** Whether [cached] reflects the cache on disk, so a composition never re-parses 1.26 GB's metadata. */
    private var cacheRead: Boolean = false

    /** The entry to render and download: the cached manifest's, or the shipped one. */
    fun current(): OfflineModel {
        if (!cacheRead) {
            cached = derived.get(PATH)?.let(::read) ?: shipped
            cacheRead = true
        }
        return cached ?: shipped
    }

    /** Fetches the published manifest, caches it only when understood, and reports the entry in force. */
    fun reload(): OfflineModel {
        val refreshed = runCatching { downloader.download(url) }.getOrNull()?.let { bytes ->
            read(bytes)?.also { model ->
                derived.put(PATH, bytes)
                cached = model
                cacheRead = true
            }
        }
        return refreshed ?: current()
    }

    /** The shipped model's entry in [bytes], or `null` when this build cannot use the document. */
    private fun read(bytes: ByteArray): OfflineModel? = runCatching {
        val manifest = json.decodeFromString<ModelManifest>(bytes.decodeToString())
        if (manifest.formatVersion != FORMAT_VERSION) return null
        manifest.models.firstOrNull { model -> model.id == shipped.id }?.takeIf { model -> model.isWellFormed }
    }.getOrNull()

    companion object {
        /** The derived-asset path the model manifest is cached at; app-private and never exported. */
        const val PATH: String = "model/manifest.json"

        /** The manifest format this build reads; another number is refused and the shipped entry stays. */
        const val FORMAT_VERSION: Int = 1
    }
}

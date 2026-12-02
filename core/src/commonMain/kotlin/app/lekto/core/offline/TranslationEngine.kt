package app.lekto.core.offline

import app.lekto.core.vault.VaultFileSystem
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The two engines a phrase translation can be answered by (spec #367): exactly one is active. */
enum class TranslationEngine {

    /** The **Offline translator**, answering from an installed model file. */
    OFFLINE,

    /** The reader's own **LLM provider**, answering over the network. */
    PROVIDER,
}

/**
 * The reader's engine choice, app-privately (spec #367; ADR-0022): which engine
 * answers, whether the reader ever chose explicitly, and whether a model has
 * ever been installed.
 *
 * The three facts are stored together because the preselect rule needs all of
 * them: installing a model for the first time turns the **Offline translator** on
 * only when the reader has not chosen for themselves, and a later explicit choice
 * is never overridden.
 */
@Serializable
data class TranslationEngineSettings(
    val engine: TranslationEngine = TranslationEngine.PROVIDER,
    /** The reader explicitly picked an engine; never override it later. */
    val chosen: Boolean = false,
    /** A model has been installed successfully once. */
    val modelEverInstalled: Boolean = false,
)

/** The reader has picked [engine] for themselves, so the preselect rule must leave it alone. */
fun TranslationEngineSettings.withChoice(engine: TranslationEngine): TranslationEngineSettings =
    copy(engine = engine, chosen = true)

/**
 * The first successful install of a model: it records that a model has now been
 * installed and, if the reader never chose, selects the **Offline translator** so
 * installing it is enough to make it work (spec #367).
 */
fun TranslationEngineSettings.afterModelInstalled(): TranslationEngineSettings = if (modelEverInstalled) {
    this
} else {
    copy(
        engine = if (chosen) engine else TranslationEngine.OFFLINE,
        modelEverInstalled = true,
    )
}

/**
 * The model was deleted. The app switches to the provider only when one is
 * configured — otherwise the offline choice stays, and the panel says the model
 * is missing rather than silently answering from an engine the reader never set
 * up (spec #367).
 */
fun TranslationEngineSettings.afterModelRemoved(providerConfigured: Boolean): TranslationEngineSettings =
    if (engine == TranslationEngine.OFFLINE && providerConfigured) {
        copy(engine = TranslationEngine.PROVIDER)
    } else {
        this
    }

/**
 * The app-private home of the engine choice (spec #367; ADR-0023's pattern): one
 * JSON document beside the provider's configuration, never a **Vault** record, so
 * it never appears in an export or a sync payload.
 */
interface TranslationEngineStore {

    /** The stored choice, or the fresh-install default (the provider) when none is stored. */
    fun load(): TranslationEngineSettings

    /** Replaces the stored choice. */
    fun save(settings: TranslationEngineSettings)
}

/**
 * The platform [TranslationEngineStore]: one JSON document in an app-private
 * byte store. A document this version cannot read — corrupt, or written by a
 * future one — reads as the default (the provider), never as a crash: the reader
 * can choose again, and no secret is involved.
 */
class JsonTranslationEngineStore(private val files: VaultFileSystem, private val json: Json = Json) :
    TranslationEngineStore {

    override fun load(): TranslationEngineSettings {
        val bytes = files.read(PATH) ?: return TranslationEngineSettings()
        return runCatching { json.decodeFromString<TranslationEngineSettings>(bytes.decodeToString()) }
            .getOrDefault(TranslationEngineSettings())
    }

    override fun save(settings: TranslationEngineSettings) {
        files.writeAtomically(PATH, json.encodeToString(settings).encodeToByteArray())
    }

    companion object {
        /** The single document the store owns, relative to its root. */
        const val PATH: String = "translation-engine.json"
    }
}

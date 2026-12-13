package app.lekto.platform

import app.lekto.LocalChanges
import app.lekto.anki.AnkiAvailabilityPolicy
import app.lekto.anki.AnkiUnavailable
import app.lekto.catalogue.CatalogueCoverLoader
import app.lekto.core.MasteryLookup
import app.lekto.core.book.BookSessions
import app.lekto.core.book.Library
import app.lekto.core.catalogue.BookDownloader
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.guide.GuideProgressStore
import app.lekto.core.language.LanguageCatalog
import app.lekto.core.language.LanguageSettingsStore
import app.lekto.core.llm.LlmClient
import app.lekto.core.llm.LlmProvider
import app.lekto.core.llm.LlmSettingsStore
import app.lekto.core.offline.OfflineModelCatalog
import app.lekto.core.offline.OfflineModelInstaller
import app.lekto.core.offline.OfflineRunMarker
import app.lekto.core.offline.OfflineTranslator
import app.lekto.core.offline.TranslationEngineStore
import app.lekto.core.reading.ReadingPreferencesStore
import app.lekto.core.readinglevel.ReaderLevels
import app.lekto.core.secret.SecretStore
import app.lekto.core.speech.Pronouncer
import app.lekto.core.text.LemmaLookup
import app.lekto.core.text.TextSegmenter
import app.lekto.core.theme.AppThemeStore
import app.lekto.core.theme.MasteryPaletteStore
import app.lekto.core.vocabulary.Vocabulary
import app.lekto.dictionary.DictionaryServices
import app.lekto.difficulty.DifficultyServices
import app.lekto.integrations.anki.AnkiBridge
import app.lekto.integrations.anki.AnkiSettingsStore
import app.lekto.settings.SyncServices
import app.lekto.settings.VaultTransfer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * The pieces a platform entry point supplies to the [App]: the [segmenter], the
 * vault-backed [library], the wording palette's [mastery], the file [pickFile],
 * the dictionary [dictionary] services (issue #18), the [pronouncer] the lookup
 * panel speaks through (issue #21), the [openUrl] the lookup panel's reference
 * shortcuts open in the platform browser (issue #19), the [vaultTransfer] that
 * exports and imports the vault (issue #20), the saved [vocabulary] the reader
 * colours by and the lookup panel saves into (issue #22), the [readerLevels] the
 * reader declares per language and the [difficulty] table its words are banded by
 * (issue #64), the [secrets] store an
 * API key is kept in and never in the vault (issue #24; ADR-0021), the
 * [masteryPalette] store the reader's own colours live in (ADR-0068), the [lemmas]
 * that give each word its identity, the [sync] services that reconcile the vault
 * with a WebDAV server (issue #28), and the [dispatcher] blocking work runs on.
 * Bundled so the root composable's signature stays small and grows in one named
 * place.
 */
data class AppEnvironment(
    val segmenter: TextSegmenter,
    /**
     * The **Library** module (issue #408): the shelf's read and write over the
     * **Vault**'s books and the one **Sample book**. `null` is not a state: every
     * build has a shelf, even one that ships no sample.
     */
    val library: Library,
    /**
     * The reader's per-book operations over the same owners (issue #387), built
     * by the same factory as [library] so the two cannot hold different stores
     * (issue #408).
     */
    val books: BookSessions = BookSessions.None,
    /**
     * The one signal a local write raises, created by the platform entry point
     * because the **Library** must hold it when it is built (issue #408). The
     * root reads it for the readers that still raise their own writes
     * (vocabulary, reading positions, declared facts).
     */
    val changes: LocalChanges = LocalChanges(),
    val mastery: MasteryLookup = MasteryLookup.AllKnown,
    val lemmas: LemmaLookup = LemmaLookup.None,
    val vocabulary: Vocabulary? = null,
    val readerLevels: ReaderLevels? = null,
    /**
     * The **Catalogue** this build ships (issue #362; ADR-0055): the **Entries**
     * read from the committed asset, never fetched. Empty when the platform wires
     * none or the asset is missing or refused, so the section stays reachable and
     * the app stays usable; the list itself is view state over these entries.
     */
    val catalogue: List<CatalogueEntry> = emptyList(),
    /**
     * The **Catalogue**'s one HTTP seam (issue #361; ADR-0055): the driver a
     * reader's `Download` calls. `null` when the platform wires none, so the
     * action stays `Download` and fails honestly instead of crashing; nothing is
     * prefetched or queued, and the transfer dies with the app.
     */
    val bookDownloader: BookDownloader? = null,
    /**
     * The **Catalogue**'s cover seam: the platform's small source covers, fetched,
     * decoded and cached off the UI thread. `null` when the platform wires none,
     * so every face keeps its **Catalogue plate** and the app stays usable.
     */
    val catalogueCovers: CatalogueCoverLoader? = null,
    /**
     * The app-private first-launch progress (issue #277; ADR-0023's pattern): the
     * device-local fact that the reader has seen the guide. `null` when the
     * platform wires none, so the gate treats the guide as seen and the app opens
     * on its shell as before.
     */
    val guide: GuideProgressStore? = null,
    /**
     * The app-private language settings store (ADR-0034): the device-local
     * **app language** and **Translation language**, neither a **Vault** record.
     * `null` when the platform wires none, so the app behaves as "no pack" and
     * stays honest.
     */
    val languageSettings: LanguageSettingsStore? = null,
    /**
     * The app-private reading preference store (ADR-0035): the device-local
     * face, size and margin a book's text renders with, never a **Vault** record.
     * `null` when the platform wires none, so the reader renders the defaults.
     */
    val readingPreferences: ReadingPreferencesStore? = null,
    /**
     * The app-private **App theme** store (ADR-0036): the device-local paper the
     * whole app paints itself in — Light, Dark, Sepia, or System following the
     * platform — never a **Vault** record. `null` when the platform wires none, so
     * the app follows the platform.
     */
    val appTheme: AppThemeStore? = null,
    /**
     * The app-private **Mastery palette** store (ADR-0068): the reader's own
     * colours, one optional choice per highlighted level per **App theme**,
     * device-local and never a **Vault** record. `null` when the platform wires
     * none, so every level keeps its **Default ramp**.
     */
    val masteryPalette: MasteryPaletteStore? = null,
    /**
     * The language the platform reports for this device (ADR-0034): the first-launch
     * suggestion for the **app language**. `null` when the platform reports none —
     * a case that defaults to English, like any language the app does not ship.
     */
    val systemLanguage: String? = null,
    val pickFile: (suspend () -> PickedFile?)? = null,
    val dictionary: DictionaryServices? = null,
    val difficulty: DifficultyServices? = null,
    /**
     * The published **Language manifest** the **Languages** surface lists the
     * offered **Reading language**s from, fetched and cached as a **Derived
     * asset** (issue #146). `null` when the platform wires none, so the surface
     * stays reachable and honest.
     */
    val languages: LanguageCatalog? = null,
    val pronouncer: Pronouncer? = null,
    val openUrl: (String) -> Unit = {},
    val vaultTransfer: VaultTransfer? = null,
    val secrets: SecretStore? = null,
    val llm: LlmServices? = null,
    /**
     * The **Offline translator**'s install surface (issue #370; spec #367): the
     * model's lifecycle and the reader's engine choice, both app-private. `null`
     * where the platform does not ship the model — desktop on macOS Intel or Linux
     * arm64 — so the screen stays reachable and says the feature is unavailable.
     */
    val offlineTranslation: OfflineTranslationServices? = null,
    val sync: SyncServices? = null,
    /**
     * The outbound Anki bridge (issue #344; ticket #350): the AnkiDroid driver on
     * Android and the AnkiConnect driver on desktop (ticket #433). `null` where a
     * build wires no driver, so every send affordance stays hidden and the app
     * behaves as if Anki were unavailable.
     */
    val anki: AnkiBridge? = null,
    /**
     * The app-private Anki card choice (issue #344; ticket #352): which cards a
     * new send creates, device-local and never a **Vault** record. `null` when
     * the platform wires none, so the choice lives in memory for this run.
     */
    val ankiSettings: AnkiSettingsStore? = null,
    /**
     * The platform's rule for a probe that falls below the session's availability
     * (ticket #433; ADR-0068): desktop is [AnkiAvailabilityPolicy.STICKY] because
     * Anki is an app the reader closes and reopens, Android is
     * [AnkiAvailabilityPolicy.REPLACING] so a removed AnkiDroid takes its
     * affordances with it (issue #353). Defaults to replacing, the Android rule
     * every screen test and every build without its own policy has always seen.
     */
    val ankiAvailability: AnkiAvailabilityPolicy = AnkiAvailabilityPolicy.REPLACING,
    /**
     * The words that platform shows when its Anki bridge cannot reach Anki
     * (ticket #433). A driver reports a typed availability; the entry point
     * supplies the nouns the reader sees, so Android says AnkiDroid and desktop
     * says neither Anki's name nor its add-on's. Defaults to the AnkiDroid lines
     * a build without its own copy has always shown.
     */
    val ankiUnavailable: AnkiUnavailable = AnkiUnavailable.Default,
    /**
     * A signal the app returned to the foreground (issue #121): each emission asks
     * sync to run if it is on. Desktop raises it on window focus; a platform with
     * no lifecycle leaves it empty, and the bounded periodic run still applies.
     */
    val onResume: Flow<Unit> = emptyFlow(),
    val dispatcher: CoroutineDispatcher = Dispatchers.Default,
)

/**
 * The LLM provider pieces a platform entry point supplies (issue #88;
 * ADR-0022): the app-private [settings] store for the non-secret provider
 * configuration — preset, model, base URL — and the [client] the connection
 * test reaches the provider with. The **API key** is deliberately not here; it
 * lives in [AppEnvironment.secrets].
 */
data class LlmServices(
    val settings: LlmSettingsStore,
    val client: LlmClient,
    /**
     * The presets this platform can reach. Android omits `Ollama`, a local server
     * reachable only from a desktop (ADR-0022), so the picker never offers an
     * endpoint the client cannot call.
     */
    val providers: List<LlmProvider> = LlmProvider.entries,
)

/**
 * The **Offline translator** pieces a platform entry point supplies (issues #370,
 * #371; spec #367): the model's installer over a dedicated app-private root, the
 * app-private engine choice, the shipped catalogue a manifest can update, and the
 * engine-backed translator the phrase panel dispatches to. The translator is
 * `null` on a platform that ships no engine — the desktop composition root wires
 * it only on Linux x86-64, Windows x86-64 and macOS arm64 — so the panel stays
 * honest and the provider remains the only engine there.
 */
data class OfflineTranslationServices(
    val models: OfflineModelInstaller,
    val engineSettings: TranslationEngineStore,
    /**
     * The model catalogue the card reads and a fetched `models.json` updates. It
     * is optional so a platform can wire the installer alone; a build with no
     * catalogue still renders and downloads the shipped entry.
     */
    val catalog: OfflineModelCatalog? = null,
    /** The engine-backed translator; `null` where the platform has no engine. */
    val translator: OfflineTranslator? = null,
    /**
     * The flag that records a model run the process did not finish (issue #372),
     * so the next reader open reports the memory state instead of retrying
     * blindly. `null` leaves the session unable to remember it.
     */
    val runMarker: OfflineRunMarker? = null,
)

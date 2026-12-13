@file:Suppress("TooManyFunctions") // The composition root: one function per destination and per seam it wires.

package app.lekto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import app.lekto.anki.AnkiController
import app.lekto.anki.AnkiLibrary
import app.lekto.anki.AnkiUiState
import app.lekto.anki.LocalAnkiUnavailable
import app.lekto.artifact.ArtifactInstallController
import app.lekto.catalogue.CatalogueBookDestination
import app.lekto.catalogue.CatalogueController
import app.lekto.catalogue.CatalogueDestination
import app.lekto.catalogue.CatalogueNavigation
import app.lekto.catalogue.rememberCatalogueSession
import app.lekto.core.book.BookSessions
import app.lekto.core.language.AppLanguages
import app.lekto.core.language.LanguageCatalogState
import app.lekto.core.language.OfferedLanguage
import app.lekto.core.language.offeredLanguages
import app.lekto.core.language.readingLanguagesOf
import app.lekto.core.language.sampleRosterLanguages
import app.lekto.core.readinglevel.ReaderLevels
import app.lekto.core.text.LemmaLookup
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.core.vocabulary.Vocabulary
import app.lekto.guide.GuideActions
import app.lekto.guide.GuideController
import app.lekto.guide.GuideDownloadController
import app.lekto.guide.GuideDownloadUiState
import app.lekto.guide.GuideProgressController
import app.lekto.guide.GuideScreen
import app.lekto.integrations.anki.ankiDeckName
import app.lekto.language.LanguageController
import app.lekto.language.LanguageSettingsController
import app.lekto.language.LanguagesDestination
import app.lekto.language.LanguagesNavigation
import app.lekto.language.rememberLanguagesSession
import app.lekto.library.LibraryController
import app.lekto.library.LibraryDestination
import app.lekto.library.LibraryNavigation
import app.lekto.library.LibraryUiState
import app.lekto.library.SampleWriter
import app.lekto.library.rememberLibrarySession
import app.lekto.navigation.AppShell
import app.lekto.navigation.BackStack
import app.lekto.navigation.Destination
import app.lekto.navigation.PlatformBackHandler
import app.lekto.offline.OfflineTranslationController
import app.lekto.offline.TranslationProviderStatus
import app.lekto.offline.TranslationUiState
import app.lekto.platform.AppEnvironment
import app.lekto.reader.LocalMasteryPalette
import app.lekto.reader.MasteryController
import app.lekto.reader.MasteryPalette
import app.lekto.reader.MasteryPaletteController
import app.lekto.reader.MasteryPaletteSource
import app.lekto.reader.ReaderDestination
import app.lekto.reader.ReaderNavigation
import app.lekto.reader.ReadingPreferencesController
import app.lekto.reader.rememberReaderSession
import app.lekto.reader.speakHandler
import app.lekto.settings.AboutDestination
import app.lekto.settings.AnkiSettingsDestination
import app.lekto.settings.AppLanguageDestination
import app.lekto.settings.AppearanceDestination
import app.lekto.settings.AttributionDestination
import app.lekto.settings.MasteryColoursDestination
import app.lekto.settings.ProviderController
import app.lekto.settings.ProviderSettingsDestination
import app.lekto.settings.ProviderUiState
import app.lekto.settings.SettingsDestination
import app.lekto.settings.SettingsNavigation
import app.lekto.settings.SettingsSession
import app.lekto.settings.SettingsUiState
import app.lekto.settings.SyncUiState
import app.lekto.settings.TranslationModelDestination
import app.lekto.settings.TranslationSettingsDestination
import app.lekto.settings.VaultSettingsDestination
import app.lekto.settings.VaultTransferController
import app.lekto.settings.VaultUiState
import app.lekto.settings.isProviderConfigured
import app.lekto.settings.rememberSettingsSession
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import app.lekto.theme.AppThemeController
import app.lekto.theme.LektoTheme
import app.lekto.theme.appThemeScheme
import app.lekto.ui.Announcements
import app.lekto.ui.Announcer
import app.lekto.ui.FocusReturn
import app.lekto.ui.LocalAnnouncer
import app.lekto.ui.LocalFocusReturn
import app.lekto.ui.ReaderHost
import app.lekto.ui.ReaderPlace
import app.lekto.ui.ScreenHost
import app.lekto.vocabulary.VocabularyBook
import app.lekto.vocabulary.VocabularyController
import app.lekto.vocabulary.VocabularyDestination
import app.lekto.vocabulary.VocabularyNavigation
import app.lekto.vocabulary.VocabularyWriter
import app.lekto.vocabulary.rememberVocabularySession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The application root and the composition root for the reading loop: it shows
 * the library, drives an import through the environment's library, and opens the
 * chosen book in the reader (issue #15). Since issue #18 it also reaches settings,
 * the attribution screen, and an offline word lookup, and since issue #20 the
 * settings screen exports and imports the whole vault.
 *
 * The host supplies the file picker as [AppEnvironment.pickFile], because
 * choosing a file is a platform action. When it is absent the Import button does
 * nothing, so the app still builds and stays usable where no picker is wired.
 *
 * Parsing, opening and downloading are blocking, so they run on
 * [AppEnvironment.dispatcher] rather than the composition thread; it is injected
 * because a hard-coded dispatcher cannot be driven by virtual time
 * (docs/development.md, "Deterministic seams").
 *
 * [windowInsets] is the space the window's system UI occupies — the status and
 * navigation bars and any display cutout on Android — and it is a parameter
 * rather than a direct read of [WindowInsets.safeDrawing] for the same reason:
 * it is a deterministic seam a test drives with a known inset, which on Android
 * a host test cannot otherwise supply. It defaults to [WindowInsets.safeDrawing]
 * so a platform entry point passes nothing.
 *
 * [systemInDarkTheme] is the platform's own light-or-dark report, injected so the
 * **App theme** resolves **System** in one place ([appThemeScheme]) and a test can
 * drive both answers (ADR-0036). [onWindowBackgroundChange] reports the active
 * paper to the host, so the platform's own window — the strip before the first
 * frame — is the theme's background rather than a white flash.
 */
@Suppress("LongMethod", "CyclomaticComplexMethod", "CognitiveComplexMethod") // The composition root.
@Composable
fun App(
    environment: AppEnvironment,
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    systemInDarkTheme: Boolean = isSystemInDarkTheme(),
    onWindowBackgroundChange: (Color) -> Unit = {},
) {
    // The one signal the local writers raise and sync subscribes to (issue #121):
    // a book imported, a word saved or deleted, a reading position moved. The
    // platform creates it because the **Library** holds it from construction
    // (issue #408): its import and removal are the writes it must raise.
    // The platform's one instance, held for this composition: a test builds a new
    // environment on every recomposition, and a signal that changed identity
    // would restart every effect that keys on it (issue #408).
    val changes = remember { environment.changes }
    // The reader's ownership seam over the same owners (issue #387), built beside
    // the **Library** module so a sample page turn stays beside the sample.
    val books = environment.books
    val controller = remember(environment.library, environment.dispatcher) {
        LibraryController(environment.library, environment.dispatcher)
    }
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    // The one **Sample book** write funnel (issue #408): the guide materialises
    // through it and the shelf's removal dismisses through it, so the guide names
    // no screen controller and a failure is one line rather than an exception.
    val sampleWriter = remember(environment.library, environment.dispatcher, scope, controller) {
        SampleWriter(environment.library, environment.dispatcher, scope) { controller.refresh() }
    }
    val progress = remember(environment.dispatcher, scope, books) {
        ReadingProgressWriter(scope, environment.dispatcher) { position, blocks ->
            books.savePosition(position, blocks)
        }
    }
    val vaultTransfer = remember(environment.vaultTransfer, environment.dispatcher, scope) {
        environment.vaultTransfer?.let { transfer -> VaultTransferController(transfer, environment.dispatcher, scope) }
    }
    val vaultState = vaultTransfer?.state?.collectAsState()?.value ?: VaultUiState()
    val vocabulary = remember(environment.vocabulary, changes) {
        environment.vocabulary?.let { store -> VocabularyController(store, changes) }
    }
    // The reader's single mastery composition (ADR-0030): saved vocabulary, the
    // reader level and the difficulty table, with one revision the reader keys
    // its word layer on. The difficulty accessor is a function because the table
    // is installed at runtime.
    val mastery = remember(vocabulary, environment.readerLevels, environment.difficulty, changes) {
        vocabulary?.let { store ->
            MasteryController(
                vocabulary = store,
                levels = environment.readerLevels ?: ReaderLevels.None,
                difficulty = { language -> environment.difficulty?.table(language) },
                changes = changes,
            )
        }
    }
    // The one vocabulary write funnel (issue #388): the reader's panel, the
    // Guide's demonstrated save and the Vocabulary list's level change all come
    // through it, so the entry is built and dispatched once.
    val writer = remember(mastery, environment.dispatcher) {
        VocabularyWriter(mastery, environment.dispatcher)
    }
    // The manifest-published artifacts' one state holder (issue #386): the
    // **Difficulty table** and the **Dictionary pack** share one map, keyed by the
    // manifest's artifact name, so the Languages surface and the Guide read the
    // same facts. A successful install recolours the open book through the same
    // mastery composition a save does (ADR-0030).
    val artifacts = remember(environment.dictionary, environment.difficulty, environment.dispatcher, mastery) {
        if (environment.dictionary == null && environment.difficulty == null) {
            null
        } else {
            ArtifactInstallController(
                difficulty = environment.difficulty,
                dictionary = environment.dictionary,
                dispatcher = environment.dispatcher,
                onInstalled = { mastery?.invalidate() },
            )
        }
    }
    val artifactStates = artifacts?.states?.collectAsState()?.value.orEmpty()
    // Inspect the cached manifest's languages at once — without fetching — so a
    // table or a pack already installed on this device is reported without the
    // reader having to open the Languages surface first (issues #148, #149).
    LaunchedEffect(artifacts, environment.languages) {
        val cached = (environment.languages?.status() as? LanguageCatalogState.Available)?.languages
        artifacts?.refresh(cached.orEmpty())
    }
    // The **Languages** surface's catalogue (issue #146): the Language manifest
    // cached as a derived asset, its offered languages ordered by the books the
    // library currently holds.
    val language = remember(environment.languages, environment.dispatcher) {
        environment.languages?.let { catalog -> LanguageController(catalog, { state.books }, environment.dispatcher) }
    }
    // The reader's language settings (ADR-0034): the app language, the language of
    // the app's texts, and the translation language every lookup, lemma index and
    // phrase prompt resolves into. Both are device-local; the first launch defaults
    // them, with no question.
    val languageSettings = remember(environment.languageSettings) {
        environment.languageSettings?.let { store -> LanguageSettingsController(store) }
    }
    LaunchedEffect(languageSettings) { languageSettings?.applyAppLanguageDefault(environment.systemLanguage) }
    // The manifest's offered languages, read here so the settings session's
    // attribution screen and the guide's roster share one answer. The cached
    // catalogue is the fallback because Settings ▸ Attribution is reachable
    // without ever opening Languages, and the old per-kind maps were refreshed at
    // launch; without it an installed artifact would render as not installed.
    val cachedLanguages = remember(environment.languages) {
        (environment.languages?.status() as? LanguageCatalogState.Available)?.languages.orEmpty()
    }
    // The reader's reading preference (ADR-0035): the device-local face, size and
    // margin the reader's own **Aa** panel changes, read once and observed as state.
    val readingPreferences = remember(environment.readingPreferences) {
        environment.readingPreferences?.let { store -> ReadingPreferencesController(store) }
    }
    // The **App theme** (ADR-0036): the device-local paper, read once and observed
    // as state, so choosing one repaints every screen at once. An unwired store
    // still follows the platform rather than pinning a paper.
    val appTheme = remember(environment.appTheme) {
        environment.appTheme?.let { store -> AppThemeController(store) }
    }
    // The reader's own **Mastery palette** (ADR-0068): the device-local colours,
    // read once and observed as state, so a choice repaints every surface that
    // shows a level at once. An unwired store keeps the shipped Default ramps.
    val masteryPalette = remember(environment.masteryPalette) {
        environment.masteryPalette?.let { store -> MasteryPaletteController(store) }
    }
    val masteryPaletteInEffect = remember(masteryPalette?.choices) {
        val choices = masteryPalette?.choices ?: MasteryPaletteChoices.None
        MasteryPaletteSource { paper -> MasteryPalette.of(paper, choices) }
    }
    val theme = appThemeScheme(appTheme?.theme ?: AppTheme.DEFAULT, systemInDarkTheme)
    // The window is the platform's, so it learns the paper from here: the strip
    // Android paints before the first frame and the desktop's own background.
    SideEffect { onWindowBackgroundChange(theme.background) }
    // The translation-language default needs the manifest, so it is filled from the
    // cached catalogue at launch and again when the Languages surface reads it; a
    // device whose language a pack serves needs no choice.
    LaunchedEffect(languageSettings, environment.languages) {
        val cached = (environment.languages?.status() as? LanguageCatalogState.Available)?.languages
        languageSettings?.applyTranslationLanguageDefault(environment.systemLanguage, cached.orEmpty())
    }
    // The lemma index resolves against the chosen **Translation language** — the
    // language a pack translates into — so a word's identity follows the pack that
    // translates it (ADR-0006); memoised on the choice so the reader's word layer is
    // rebuilt only when it moves. The unwired `environment.lemmas` is the fallback
    // for a build or a test that wires no dictionary.
    val lemmas = remember(environment.dictionary, environment.lemmas, languageSettings?.translationLanguage) {
        environment.dictionary?.lemmas(languageSettings?.translationLanguage) ?: environment.lemmas
    }
    val provider = remember(environment.llm, environment.secrets, environment.dispatcher, scope) {
        val llm = environment.llm
        val secrets = environment.secrets
        if (llm != null && secrets != null) {
            ProviderController(llm.settings, secrets, llm.client, llm.providers, environment.dispatcher, scope)
        } else {
            null
        }
    }
    val providerState = provider?.state?.collectAsState()?.value ?: ProviderUiState()
    val sync = rememberSyncController(
        sync = environment.sync,
        secrets = environment.secrets,
        dispatcher = environment.dispatcher,
        scope = scope,
        changes = changes,
    ) {
        // Reload what the run moved, so a book, a word, a level or a mastery
        // change from another device shows without relaunching the app
        // (issues #116, #132).
        controller.refresh()
        scope.launch {
            withContext(environment.dispatcher) {
                mastery?.refresh() ?: vocabulary?.refresh()
            }
        }
    }
    val syncState = sync?.state?.collectAsState()?.value ?: SyncUiState()
    // The Anki bridge (issue #344; tickets #350, #352, #353): the card choice is
    // read at composition, and availability is probed off the UI thread. A null
    // bridge leaves the default, unavailable state and no surface ever offers a
    // send. Availability is read again whenever the app resumes, because
    // AnkiDroid's API can be enabled or disabled while the app is in the
    // foreground; the platform's policy decides whether that re-read can hide the
    // affordances it already showed.
    val anki =
        remember(environment.anki, environment.ankiSettings, environment.ankiAvailability, environment.dispatcher) {
            environment.anki?.let { bridge ->
                AnkiController(bridge, environment.dispatcher, environment.ankiSettings, environment.ankiAvailability)
            }
        }
    val ankiState = anki?.state?.collectAsState()?.value ?: AnkiUiState()
    // The **Offline translator** install surface (issue #370): the model's state
    // and the reader's engine choice, read once and observed as state. The
    // provider answer is read through `rememberUpdatedState`, so the controller
    // kept by `remember` sees the latest configuration on a delete fallback.
    val providerStatusNow = rememberUpdatedState(
        TranslationProviderStatus(
            configured = isProviderConfigured(providerState),
            label = providerState.selectedProvider?.label,
            model = providerState.config.model.takeIf { it.isNotBlank() },
        ),
    )
    val offlineTranslation = remember(environment.offlineTranslation, environment.dispatcher, scope) {
        environment.offlineTranslation?.let { services ->
            OfflineTranslationController(
                services = services,
                providerConfigured = { providerStatusNow.value.configured },
                dispatcher = environment.dispatcher,
                scope = scope,
            )
        }
    }
    LaunchedEffect(environment.offlineTranslation, offlineTranslation) {
        // The launch read is the cheap one: the index row needs the installed
        // state, and the published manifest is fetched when its screen opens.
        offlineTranslation?.refresh()
    }
    LaunchedEffect(offlineTranslation, providerStatusNow.value) {
        offlineTranslation?.setProviderStatus(providerStatusNow.value)
    }
    val translationState = offlineTranslation?.state?.collectAsState()?.value ?: TranslationUiState(
        // Even where no offline services are wired, the screen still reaches the
        // provider: its summary and its door must be current (issue #377).
        loaded = true,
        providerConfigured = providerStatusNow.value.configured,
        providerLabel = providerStatusNow.value.label,
        providerModel = providerStatusNow.value.model,
    )
    LaunchedEffect(anki) {
        // The choice is read before availability, so the moment the Settings row
        // can be opened its value is the stored one: no flash of the default
        // (ticket #353).
        anki?.loadSettings()
        anki?.refreshAvailability()
    }
    LaunchedEffect(anki, environment.onResume) {
        environment.onResume.collect { anki?.refreshAvailability() }
    }
    // The first-launch guide (issue #277): its document's live state, the download
    // that starts after the language answer, and the flow over the sample #278
    // materialises. A build with no sample catalogue has no guide to show, so the
    // gate below stays shut and the app opens on its shell as before.
    val guideProgress = remember(environment.guide) {
        environment.guide?.let { store -> GuideProgressController(store) }
    }
    // The roster, corrected by a cached manifest when one is already on the
    // device: the guide never fetches for its list, so a first launch shows every
    // language the build ships, and a later one shows what the manifest kept.
    val guideLanguages = remember(environment.languages) {
        val manifest = (environment.languages?.status() as? LanguageCatalogState.Available)?.languages
        offeredLanguages(sampleRosterLanguages(), manifest)
    }
    // A build with no wired **Sample catalogue** has no guide: the library is the
    // one that knows, so a platform whose asset is missing never shows five
    // screens whose writes would silently do nothing (issue #408).
    val shipsSamples = remember(environment.library, guideLanguages) {
        guideLanguages.any { language -> environment.library.sample(language.language) != null }
    }
    val guideDownload = remember(shipsSamples, environment.languages, artifacts, scope) {
        if (shipsSamples) {
            GuideDownloadController(
                catalog = environment.languages,
                artifacts = artifacts,
                translationLanguage = { languageSettings?.translationLanguage },
                onOffered = { offered ->
                    languageSettings?.applyTranslationLanguageDefault(environment.systemLanguage, offered)
                },
                dispatcher = environment.dispatcher,
                scope = scope,
            )
        } else {
            null
        }
    }
    val guide = remember(environment.library, environment.segmenter, guideDownload, mastery, writer, guideLanguages) {
        if (!shipsSamples) {
            null
        } else {
            GuideController(
                languages = guideLanguages,
                sampleOf = environment.library::sample,
                materialise = sampleWriter::materialise,
                startDownload = { language -> guideDownload?.start(language) },
                mastery = mastery,
                writer = writer,
                segmenter = environment.segmenter,
                translationLanguage = { languageSettings?.translationLanguage },
            )
        }
    }
    // The guide opens once: on a device that has not seen it and whose shelf is
    // empty. A reader who already has books never gets five screens over their
    // shelf; the Settings row below is their way in.
    var guideReopened by remember { mutableStateOf(false) }
    val guideOpen = guide != null && guideLanguages.isNotEmpty() &&
        (guideReopened || (!(guideProgress?.seen ?: true) && state.vaultEmpty))
    // Every way out of the guide — the last screen's action and Skip on any
    // screen — leaves the reader on the shelf with the fact recorded.
    val closeGuide = {
        guideProgress?.markSeen()
        guideReopened = false
        controller.refresh()
    }
    val activeGuide = guide?.takeIf { guideOpen }
    // Automatic sync (issue #121; ADR-0028): arm it once the app is composed —
    // an app-start run plus the periodic timer — and ask for a run whenever the
    // platform reports the app has resumed.
    LaunchedEffect(sync, environment.onResume) {
        sync?.start()
        environment.onResume.collect { sync?.onResumed() }
    }
    val readingLanguages = readingLanguagesOf(state.books)
    val offered = language?.state?.collectAsState()?.value?.languages.orEmpty().ifEmpty { cachedLanguages }
    // The vault import's refresh, held once: a fresh lambda per composition would
    // re-key the settings session and rebuild it on every recomposition.
    val refreshLibrary = remember(controller) { { controller.refresh() } }
    val settings = rememberSettingsSession(
        vaultTransfer = vaultTransfer,
        provider = provider,
        translation = offlineTranslation,
        sync = sync,
        languageSettings = languageSettings,
        appTheme = appTheme,
        masteryPalette = masteryPalette,
        readingPreferences = readingPreferences,
        anki = anki,
        catalogue = environment.catalogue,
        offered = offered,
        artifactStates = artifactStates,
        openUrl = environment.openUrl,
        refreshLibrary = refreshLibrary,
        scope = scope,
        state = SettingsUiState(
            vault = vaultState,
            provider = providerState,
            translation = translationState,
            sync = syncState,
            appLanguage = languageSettings?.appLanguage ?: AppLanguages.ENGLISH,
            appTheme = appTheme?.theme ?: AppTheme.DEFAULT,
            readingLanguages = readingLanguages,
            // The target deck is derived, never stored (ticket #352): one deck
            // per **Reading language**, named the way the bridge will name it, so
            // the index, the Anki screen and the send cannot drift.
            anki = ankiState.copy(
                decks = readingLanguages.associateWith { language -> ankiDeckName(language) },
            ),
        ),
    )

    // The window's system UI — the status and navigation bars and any display
    // cutout — is kept out of every screen. An app targeting Android 15+ draws
    // edge to edge whether it asks to or not, so without this the chrome sits
    // under the status bar and the system, which owns that strip, eats its taps.
    //
    // The one live region belongs here, above the guide and the shell, so every
    // screen — and the guide — speaks through the same region (issue #339).
    val announcer = remember { Announcer() }
    LektoTheme(theme = theme) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(windowInsets)) {
            CompositionLocalProvider(
                LocalAppTexts provides appTextsFor(languageSettings?.appLanguage),
                LocalAnkiUnavailable provides environment.ankiUnavailable,
                LocalMasteryPalette provides masteryPaletteInEffect,
                LocalAnnouncer provides announcer,
            ) {
                if (activeGuide != null) {
                    GuideDestination(
                        guide = activeGuide,
                        languages = guideLanguages,
                        download = guideDownload,
                        environment = environment,
                        translationLanguage = languageSettings?.translationLanguage,
                        onFinish = closeGuide,
                    )
                } else {
                    AppScreens(
                        environment,
                        controller,
                        changes,
                        state,
                        scope,
                        progress,
                        writer,
                        books,
                        sampleWriter,
                        settings,
                        mastery,
                        language,
                        languageSettings,
                        readingPreferences,
                        lemmas,
                        artifacts,
                        anki,
                        ankiState,
                        onOpenGuide = {
                            guide?.restart()
                            guideReopened = true
                        },
                    )
                }
                Announcements(announcer)
            }
        }
    }
}

/** The app's destinations, so [App] stays a wiring function and each screen is small. */
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // The destinations' inputs and their `when`.
@Composable
private fun AppScreens(
    environment: AppEnvironment,
    controller: LibraryController,
    changes: LocalChanges,
    libraryState: LibraryUiState,
    scope: CoroutineScope,
    progress: ReadingProgressWriter,
    writer: VocabularyWriter,
    books: BookSessions,
    sampleWriter: SampleWriter,
    settings: SettingsSession,
    mastery: MasteryController?,
    language: LanguageController?,
    languageSettings: LanguageSettingsController?,
    readingPreferences: ReadingPreferencesController?,
    lemmas: LemmaLookup,
    artifacts: ArtifactInstallController?,
    anki: AnkiController?,
    ankiState: AnkiUiState,
    onOpenGuide: () -> Unit,
) {
    // The real back stack (issue #185; docs/design.md §6): the bar and every
    // push move it, and Back walks it. It is a value in state, so a move is a
    // recomposition and not a history kept somewhere else.
    var stack by remember { mutableStateOf(BackStack.Root) }
    val destination = stack.current
    // The shell's own stack: a reader covers the shell and is not one of its
    // places, so the bar keeps the section the reader left (issue #336).
    val shell = stack.shell
    val shellDestination = shell.current
    val shellSection = checkNotNull(shellDestination.section) {
        "$shellDestination covers the shell; it is rendered above it"
    }
    val reading = destination as? Destination.Reading
    // The move the reader's host needs; the screen host reads the two stacks it
    // animates between itself. `previousStack` trails the composition, so the
    // recomposition that first shows a new stack still sees the old one here.
    var previousStack by remember { mutableStateOf<BackStack?>(null) }
    val move = stack.movementFrom(previousStack)
    SideEffect { previousStack = stack }
    // The book facts a send resolves against (ticket #350), taken from the
    // library the screen already holds rather than a second vault read.
    val ankiLibrary = remember(libraryState.books) { AnkiLibrary.of(libraryState.books) }
    // The Catalogue's one controller (issues #362, #363): it sits above the
    // screens, so a download keeps running while its page is closed and the row
    // behind keeps counting. Its own scope is not the composition's, so pushing
    // the book's page never cancels a transfer.
    val catalogueLanguages = readingLanguagesOf(libraryState.books)
    val catalogue =
        remember(
            environment.catalogue,
            environment.library,
            environment.bookDownloader,
            environment.dispatcher,
        ) {
            CatalogueController(
                entries = environment.catalogue,
                library = environment.library,
                downloader = environment.bookDownloader,
                dispatcher = environment.dispatcher,
            )
        }
    LaunchedEffect(catalogue, catalogueLanguages) { catalogue.openOn(catalogueLanguages) }
    // The Library's session (issue #392): the module declares what the shelf
    // needs and builds its own composition; the root keeps the controller's
    // lifetime and the state three other screens read.
    val librarySession = rememberLibrarySession(
        controller = controller,
        state = libraryState,
        mastery = mastery,
        pickFile = environment.pickFile,
        scope = scope,
        sampleWriter = sampleWriter,
    )
    val catalogueSession = rememberCatalogueSession(
        controller = catalogue,
        books = libraryState.books,
        covers = environment.catalogueCovers,
        openUrl = environment.openUrl,
    )
    val catalogueNavigation = CatalogueNavigation(
        onOpenEntry = { entry -> stack = stack.push(Destination.CatalogueBook(entry)) },
        onRead = { book -> stack = stack.push(Destination.Reading(book)) },
        onBack = { stack = stack.back() },
    )
    val languagesSession = rememberLanguagesSession(
        language = language,
        artifacts = artifacts,
        mastery = mastery,
        languageSettings = languageSettings,
        systemLanguage = environment.systemLanguage,
    )
    val vocabularySession = rememberVocabularySession(
        mastery = mastery,
        writer = writer,
        languageSettings = languageSettings,
        anki = anki,
        ankiState = ankiState,
        ankiLibrary = ankiLibrary,
        dictionary = environment.dictionary,
        dispatcher = environment.dispatcher,
        scope = scope,
    )

    // The Library is re-read whenever it is shown, and again when a reading
    // position lands while it is shown: a page turned just before leaving must
    // still lead the list, even if its write had not reached the vault yet
    // (CONTEXT.md, "Last read"; issue #188).
    //
    // The search query goes the other way: it is view state that lives only as
    // long as the screen, so leaving clears it (issue #173).
    LaunchedEffect(destination) {
        if (destination is Destination.Library) controller.refresh() else controller.clearSearch()
    }
    LaunchedEffect(controller, changes) {
        changes.progress.collect { if (stack.current is Destination.Library) controller.refresh() }
    }
    // Android's back button walks the stack; at its root it is disabled, so the
    // platform leaves the app from the Library and only from there. A screen with
    // something open over it — the reader's panels — installs its own handler
    // deeper in the composition and closes that first.
    PlatformBackHandler(enabled = stack.canGoBack) { stack = stack.back() }

    // Where the settings screens lead: one bag for the package, built here so its
    // sections share the same pushes and the same back.
    val settingsNavigation = SettingsNavigation(
        onOpenAppearance = { stack = stack.push(Destination.Appearance) },
        onOpenMasteryColours = { stack = stack.push(Destination.MasteryColours) },
        onOpenAppLanguage = { stack = stack.push(Destination.AppLanguage) },
        onOpenLanguages = { stack = stack.push(Destination.Languages) },
        onOpenGuide = onOpenGuide,
        onOpenTranslation = { stack = stack.push(Destination.TranslationSettings) },
        onOpenVault = { stack = stack.push(Destination.VaultSettings) },
        onOpenAttribution = { stack = stack.push(Destination.Attribution) },
        onOpenAbout = { stack = stack.push(Destination.About) },
        onOpenAnki = { stack = stack.push(Destination.AnkiSettings) },
        onOpenProvider = { stack = stack.push(Destination.ProviderSettings) },
        onOpenTranslationModel = { stack = stack.push(Destination.TranslationModel) },
        onBack = { stack = stack.back() },
    )
    // The reader's two app effects, held once for the same reason: the session is
    // keyed on them, and a fresh lambda would rebuild it on every recomposition.
    val readerRefreshLibrary = remember(controller) { { controller.refresh() } }
    val readerRefreshTranslation: () -> Unit = remember(settings.translation) {
        { settings.translation?.refresh() }
    }
    val focus = remember { FocusReturn() }
    CompositionLocalProvider(LocalFocusReturn provides focus) {
        // The reader sits above the shell, because it leaves it and covers the bar
        // (docs/design.md §6). The host keeps the shell's screen area as its base,
        // so the reader's push travels the shell's page without moving the bar.
        ReaderHost(
            place = ReaderPlace(reading, shellDestination, move, stack.depth),
            modifier = Modifier.fillMaxSize(),
            shell = { parallax ->
                AppShell(
                    current = shellSection,
                    onSelect = { section -> stack = stack.select(section) },
                    contentOffset = parallax,
                ) {
                    ScreenHost(stack = shell) { target ->
                        when (target) {
                            is Destination.Attribution -> AttributionDestination(settings, settingsNavigation)

                            Destination.Settings -> SettingsDestination(settings, settingsNavigation)

                            Destination.AppLanguage -> AppLanguageDestination(settings, settingsNavigation)

                            Destination.About -> AboutDestination(settings, settingsNavigation)

                            Destination.ProviderSettings -> ProviderSettingsDestination(settings, settingsNavigation)

                            Destination.TranslationSettings ->
                                TranslationSettingsDestination(settings, settingsNavigation)

                            Destination.TranslationModel -> TranslationModelDestination(settings, settingsNavigation)

                            Destination.VaultSettings -> VaultSettingsDestination(settings, settingsNavigation)

                            Destination.AnkiSettings -> AnkiSettingsDestination(settings, settingsNavigation)

                            Destination.Appearance -> AppearanceDestination(settings, settingsNavigation)

                            Destination.MasteryColours -> MasteryColoursDestination(settings, settingsNavigation)

                            Destination.Languages -> LanguagesDestination(
                                session = languagesSession,
                                navigation = LanguagesNavigation(
                                    onOpenAttribution = { stack = stack.push(Destination.Attribution) },
                                    onBack = { stack = stack.back() },
                                ),
                            )

                            Destination.Catalogue -> CatalogueDestination(
                                session = catalogueSession,
                                navigation = catalogueNavigation,
                            )

                            is Destination.CatalogueBook -> CatalogueBookDestination(
                                session = catalogueSession,
                                entry = target.entry,
                                navigation = catalogueNavigation,
                            )

                            is Destination.Vocabulary -> VocabularyDestination(
                                session = vocabularySession,
                                book = target.book,
                                navigation = VocabularyNavigation {
                                    stack = stack.replace(Destination.Vocabulary())
                                },
                            )

                            Destination.Library -> LibraryDestination(
                                session = librarySession,
                                navigation = LibraryNavigation { book ->
                                    stack = stack.push(Destination.Reading(book))
                                },
                            )

                            // The shell's stack never holds the reader; it covers it.
                            is Destination.Reading -> Unit
                        }
                    }
                }
            },
            content = { active ->
                val readerNavigation = ReaderNavigation(
                    onBack = { stack = stack.back() },
                    onOpenSettings = { stack = stack.replace(Destination.Settings) },
                    // The book does not stay behind the list: the reader leaves the book
                    // for its words, and Back lands on the Library (issue #280).
                    onSeeWords = {
                        stack = stack.replace(
                            Destination.Vocabulary(VocabularyBook(active.book.id, active.book.title)),
                        )
                    },
                )
                ReaderDestination(
                    session = rememberReaderSession(
                        dispatcher = environment.dispatcher,
                        pronouncer = environment.pronouncer,
                        dictionary = environment.dictionary,
                        segmenter = environment.segmenter,
                        openUrl = environment.openUrl,
                        llm = environment.llm,
                        secrets = environment.secrets,
                        offlineTranslation = environment.offlineTranslation,
                        mastery = mastery,
                        defaultMastery = environment.mastery,
                        lemmas = lemmas,
                        languageSettings = languageSettings,
                        readingPreferences = readingPreferences,
                        anki = anki,
                        ankiState = ankiState,
                        ankiLibrary = ankiLibrary,
                        books = books,
                        writer = writer,
                        progress = progress,
                        scope = scope,
                        onLibraryChanged = readerRefreshLibrary,
                        onTranslationChanged = readerRefreshTranslation,
                    ),
                    book = active.book,
                    opened = active.session,
                    navigation = readerNavigation,
                )
            },
        )
    }
}

/**
 * The first-launch guide above the shell (issue #277): the real reader's page and
 * lookup sheet over the sample, with the guide's own frame. It sits inside the
 * app's theme and text provider, so it paints and reads exactly like every other
 * screen.
 *
 * The desktop keys are the guide's: `Escape` is `Skip` and the two arrows page the
 * screens (left back, right forward), through the same calls the controls make.
 * `Back` on Android is `Skip` too, so a phone reader can leave the guide the way
 * they leave any screen. The page's document is memoised on the band and the beat,
 * so a band choice repaints it at once with no transition.
 */
@Suppress("LongParameterList", "LongMethod") // The guide's independent inputs and its one wiring.
@Composable
private fun GuideDestination(
    guide: GuideController,
    languages: List<OfferedLanguage>,
    download: GuideDownloadController?,
    environment: AppEnvironment,
    translationLanguage: String?,
    onFinish: () -> Unit,
) {
    val state = guide.state
    val scope = rememberCoroutineScope()
    // The guide's demonstrated save is a level write like any other: it speaks the
    // saved level's name through the app's one live region (issue #339), and only
    // for a write that landed.
    val announce = LocalAnnouncer.current
    val texts = LocalAppTexts.current
    // The guide's speaker is a demonstration: a spoken word needs no receipt, and
    // the guide carries no line for a missing voice.
    val speak = speakHandler(environment.pronouncer, scope, environment.dispatcher) { }
    val keys = remember { FocusRequester() }
    LaunchedEffect(state.lookupOpen) { if (!state.lookupOpen) keys.requestFocus() }
    Box(
        Modifier
            .fillMaxSize()
            .focusRequester(keys)
            .focusable()
            .onPreviewKeyEvent { event -> guideKey(event, guide, onFinish) },
    ) {
        GuideScreen(
            state = state,
            languages = languages,
            segmenter = environment.segmenter,
            download = download?.state ?: GuideDownloadUiState(),
            translationLanguage = translationLanguage,
            actions = GuideActions(
                onSelectLanguage = guide::selectLanguage,
                onContinue = guide::advance,
                onTapWord = guide::tapWord,
                onDismissLookup = guide::dismissLookup,
                onSaveWord = { level ->
                    scope.launch {
                        // `save` folds the outcome into its state: a landed write
                        // names the level, a refusal leaves the old one.
                        if (guide.save(level)) announce?.announce(texts.masteryName(level))
                    }
                },
                onChooseBand = guide::chooseBand,
                onBack = guide::back,
                onSkip = onFinish,
                onFinish = {
                    guide.startReading()
                    onFinish()
                },
                onStopDownload = { download?.stop() },
                onRetryDownload = { download?.retry() },
                onResumeDownload = { download?.resume() },
                onOpenSettings = {},
                // The sheet speaks the word it shows: it hands over that word's
                // surface and language, so the demonstrated note is never spoken in
                // another word's place (issue #277's sixth review).
                onSpeakWord = speak,
            ),
        )
    }
    PlatformBackHandler(enabled = true) { onFinish() }
}

/** The guide's desktop keys: `Escape` leaves, the arrows page the screens (issue #277). */
private fun guideKey(event: KeyEvent, guide: GuideController, onFinish: () -> Unit): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    return when (event.key) {
        Key.Escape -> {
            onFinish()
            true
        }

        Key.DirectionRight -> {
            guide.advance()
            true
        }

        Key.DirectionLeft -> {
            guide.back()
            true
        }

        else -> false
    }
}

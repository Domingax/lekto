package app.lekto.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.catalogue.CatalogueBookActions
import app.lekto.catalogue.CatalogueBookScreen
import app.lekto.catalogue.CatalogueEntryState
import app.lekto.catalogue.CatalogueScreen
import app.lekto.catalogue.CatalogueUiState
import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.BookProgress
import app.lekto.core.book.ReadingState
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.catalogue.CatalogueListing
import app.lekto.core.dictionary.DictionaryUnavailable
import app.lekto.core.dictionary.WordLookup
import app.lekto.core.dictionary.dictionaryShortcuts
import app.lekto.core.dictionary.translationShortcut
import app.lekto.core.language.sampleRosterLanguages
import app.lekto.core.offline.OfflineModelState
import app.lekto.core.offline.OfflineModels
import app.lekto.core.offline.TranslationEngine
import app.lekto.core.reading.ReadingPreferences
import app.lekto.core.text.Chapter
import app.lekto.core.theme.AppTheme
import app.lekto.core.vocabulary.BookWords
import app.lekto.dictionary.Pronunciation
import app.lekto.dictionary.VocabularyPanel
import app.lekto.dictionary.WordLookupActions
import app.lekto.dictionary.WordLookupPanel
import app.lekto.guide.GuideScreen
import app.lekto.guide.GuideStage
import app.lekto.guide.GuideUiState
import app.lekto.language.LanguagesScreen
import app.lekto.language.LanguagesUiState
import app.lekto.library.LibraryActions
import app.lekto.library.LibraryScreen
import app.lekto.library.LibraryUiState
import app.lekto.library.libraryResumeBlockTag
import app.lekto.library.libraryRowTag
import app.lekto.offline.TranslationUiState
import app.lekto.reader.ChapterSheet
import app.lekto.reader.EndOfBookPanel
import app.lekto.reader.ReaderActions
import app.lekto.reader.ReaderChapterEntry
import app.lekto.reader.ReaderPageBar
import app.lekto.reader.ReaderTitle
import app.lekto.reader.ReadingPreferencesPanel
import app.lekto.settings.AboutActions
import app.lekto.settings.AboutScreen
import app.lekto.settings.AppLanguageActions
import app.lekto.settings.AppLanguageScreen
import app.lekto.settings.AppearanceActions
import app.lekto.settings.AppearanceScreen
import app.lekto.settings.AttributionScreen
import app.lekto.settings.ProviderSettingsActions
import app.lekto.settings.ProviderSettingsScreen
import app.lekto.settings.ProviderUiState
import app.lekto.settings.SettingsActions
import app.lekto.settings.SettingsScreen
import app.lekto.settings.SettingsUiState
import app.lekto.settings.SyncUiState
import app.lekto.settings.TranslationModelActions
import app.lekto.settings.TranslationModelScreen
import app.lekto.settings.TranslationSettingsActions
import app.lekto.settings.TranslationSettingsScreen
import app.lekto.settings.VaultSettingsActions
import app.lekto.settings.VaultSettingsScreen
import app.lekto.settings.VaultUiState
import app.lekto.testkit.WhitespaceTextSegmenter
import app.lekto.testkit.guideSample
import app.lekto.testkit.listingOf
import app.lekto.testkit.testVocabularyEntry
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LektoTheme
import app.lekto.translation.PhraseLookupActions
import app.lekto.translation.PhraseLookupPanel
import app.lekto.translation.PhraseTranslationState
import app.lekto.translation.PhraseTranslationUiState
import app.lekto.vocabulary.VocabularyLevelSheet
import app.lekto.vocabulary.VocabularyScreen
import app.lekto.vocabulary.VocabularyUiState
import app.lekto.vocabulary.vocabularyRowTag
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The 48 dp floor, walked rather than assumed (issue #340; docs/design.md §4,
 * §9): every control the app draws is measured at rest, on the runtime the reader
 * actually holds. Each surface is composed as the product composes it, in the
 * app theme, so a chip, a card, a sheet or a header cannot hide a smaller target
 * behind a golden.
 *
 * The walker reads the semantics tree, so a base layer behind a pushed screen is
 * not measured: `Modifier.inert()` removes it before the audit runs. The sheets
 * are audited with their own content, because a panel's controls are not on the
 * screen under it until it rises.
 */
private const val MEASURED_PERCENT = 28

/** A share inside a running transfer, so the downloading bar is walked as a determinate track. */
private const val SAMPLE_DOWNLOAD_SHARE = 0.42f

@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions", "LargeClass") // One surface per test; the walk is one assertion, the fixtures differ.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class TouchTargetSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val readingBook = Book(
        id = "reading",
        title = "The Lantern Keeper",
        language = "en",
        format = BookFormat.EPUB,
        fileName = "lantern.epub",
        author = "A. Writer",
    )

    private val shelfBook = Book(
        id = "shelf",
        title = "A Smaller Book",
        language = "fr",
        format = BookFormat.TXT,
        fileName = "smaller.txt",
    )

    @Test
    fun theLibraryClearsTheFloor() {
        compose.setContent { Phone { Library() } }

        compose.assertEveryTouchTargetClearsTheFloor("Library")
    }

    @Test
    fun aLibraryCardAndTheResumeBlockClearTheFloorWithTheirDelete() {
        compose.setContent { Phone { Library() } }

        compose.onNodeWithTag(libraryRowTag(shelfBook.id)).performMouseInput { moveTo(center) }
        compose.assertEveryTouchTargetClearsTheFloor("Library, a hovered card")

        compose.onNodeWithTag(libraryResumeBlockTag(readingBook.id)).performMouseInput { moveTo(center) }
        compose.assertEveryTouchTargetClearsTheFloor("Library, a hovered Resume block")
    }

    @Test
    fun theCatalogueClearsTheFloor() {
        compose.setContent { Phone { Catalogue() } }

        compose.assertEveryTouchTargetClearsTheFloor("Catalogue")
    }

    @Test
    fun theCatalogueBooksIdleActionClearsTheFloor() {
        compose.setContent { Phone { CatalogueBook(CatalogueEntryState.NotDownloaded) } }

        compose.assertEveryTouchTargetClearsTheFloor("Catalogue book, idle")
    }

    @Test
    fun theCatalogueBooksDownloadingActionClearsTheFloor() {
        compose.setContent { Phone { CatalogueBook(CatalogueEntryState.Downloading(SAMPLE_DOWNLOAD_SHARE)) } }

        compose.assertEveryTouchTargetClearsTheFloor("Catalogue book, downloading")
    }

    @Test
    fun theCatalogueBooksFailedActionClearsTheFloor() {
        val failure = CatalogueEntryState.Failed
        compose.setContent { Phone { CatalogueBook(failure) } }

        compose.assertEveryTouchTargetClearsTheFloor("Catalogue book, failed")
    }

    @Test
    fun theCatalogueBooksOwnedActionClearsTheFloor() {
        compose.setContent { Phone { CatalogueBook(CatalogueEntryState.InLibrary) } }

        compose.assertEveryTouchTargetClearsTheFloor("Catalogue book, in your library")
    }

    @Test
    fun theVocabularyListClearsTheFloor() {
        val entry = testVocabularyEntry()
        compose.setContent { Phone { Vocabulary(entry) } }

        compose.assertEveryTouchTargetClearsTheFloor("Vocabulary")
        compose.onNodeWithTag(vocabularyRowTag(entry.key)).performMouseInput { moveTo(center) }
        compose.assertEveryTouchTargetClearsTheFloor("Vocabulary, a hovered row")
    }

    @Test
    fun theSettingsIndexClearsTheFloor() {
        compose.setContent { Phone(tall = true) { Settings() } }

        compose.assertEveryTouchTargetClearsTheFloor("Settings")
    }

    @Test
    fun theAppearanceScreenClearsTheFloor() {
        compose.setContent {
            Phone {
                LektoTheme {
                    AppearanceScreen(
                        current = AppTheme.SYSTEM,
                        hasMasteryColours = false,
                        actions = AppearanceActions(),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Appearance")
    }

    @Test
    fun theAppLanguageScreenClearsTheFloor() {
        compose.setContent {
            Phone {
                LektoTheme {
                    AppLanguageScreen(actions = AppLanguageActions(), current = "en", modifier = Modifier.fillMaxSize())
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("App language")
    }

    @Test
    fun theLanguagesSurfaceClearsTheFloor() {
        compose.setContent {
            Phone(tall = true) {
                LektoTheme {
                    LanguagesScreen(
                        state = LanguagesUiState(languages = sampleRosterLanguages(), available = true),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Languages")
    }

    @Test
    fun theReaderChromeClearsTheFloor() {
        compose.setContent {
            Phone {
                LektoTheme {
                    Column(Modifier.fillMaxSize()) {
                        ReaderTitle(title = "The Lantern Keeper", onBack = {}, onPreferences = {})
                        ReaderPageBar(
                            progress = 28,
                            chapter = "Chapter Two",
                            hasChapters = true,
                            canPrevious = true,
                            canNext = true,
                            onPrevious = {},
                            onNext = {},
                            onOpenChapters = {},
                        )
                    }
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Reader chrome")
    }

    @Test
    fun theLookupSheetClearsTheFloor() {
        compose.setContent {
            Phone {
                LektoTheme {
                    WordLookupPanel(
                        result = WordLookup.Unavailable(DictionaryUnavailable.NotInstalled),
                        term = "zzzz",
                        shortcuts = dictionaryShortcuts("zzzz", "en", "fr"),
                        actions = WordLookupActions(onOpenShortcut = {}, onDismiss = {}),
                        pronunciation = Pronunciation(onSpeak = {}),
                        vocabulary = VocabularyPanel(entry = null, onSave = {}),
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Word lookup sheet")
    }

    @Test
    fun theVocabularyLevelSheetClearsTheFloor() {
        compose.setContent {
            Phone {
                LektoTheme {
                    VocabularyLevelSheet(
                        entry = testVocabularyEntry(),
                        onSave = {},
                        onDismiss = {},
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Vocabulary level sheet")
    }

    @Test
    fun theConfirmationClearsTheFloor() {
        compose.setContent {
            Phone {
                LektoTheme {
                    ConfirmationDialog(
                        title = "Delete « The Lantern Keeper »?",
                        message = "This cannot be undone.",
                        confirmLabel = "Delete",
                        onConfirm = {},
                        onDismiss = {},
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Confirmation")
    }

    @Test
    fun theGuidesLanguageQuestionClearsTheFloor() {
        compose.setContent { Phone(tall = true) { Guide(GuideStage.LANGUAGE) } }

        compose.assertEveryTouchTargetClearsTheFloor("Guide, language question")
    }

    @Test
    fun theGuidesPageScreenClearsTheFloor() {
        compose.setContent { Phone(tall = true) { Guide(GuideStage.PAGE) } }

        compose.assertEveryTouchTargetClearsTheFloor("Guide, page")
    }

    @Test
    fun theGuidesLevelScreenClearsTheFloor() {
        compose.setContent { Phone(tall = true) { Guide(GuideStage.LEVEL) } }

        compose.assertEveryTouchTargetClearsTheFloor("Guide, level")
    }

    @Test
    fun thePhraseSheetClearsTheFloor() {
        compose.setContent {
            Phone {
                LektoTheme {
                    PhraseLookupPanel(
                        phrase = "the lantern glows",
                        shortcut = translationShortcut("the lantern glows", "en", "fr"),
                        actions = PhraseLookupActions(onOpenShortcut = {}, onDismiss = {}),
                        translation = PhraseTranslationUiState(
                            engine = TranslationEngine.PROVIDER,
                            providerName = "Example",
                            state = PhraseTranslationState.Done("La lanterne brille."),
                        ),
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Phrase sheet")
    }

    @Test
    fun theChapterSheetClearsTheFloor() {
        val entries = listOf(
            ReaderChapterEntry(Chapter("One", startBlock = 0), depth = 0, startOffset = 0),
            ReaderChapterEntry(Chapter("Two", startBlock = 1), depth = 0, startOffset = 120),
        )
        compose.setContent {
            Phone {
                LektoTheme {
                    ChapterSheet(
                        entries = entries,
                        current = entries.first(),
                        onChoose = {},
                        onDismiss = {},
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Chapter sheet")
    }

    @Test
    fun theReadingPreferencesPanelClearsTheFloor() {
        compose.setContent {
            Phone {
                LektoTheme {
                    ReadingPreferencesPanel(
                        preferences = ReadingPreferences(),
                        onChange = {},
                        onDismiss = {},
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Reading preferences panel")
    }

    @Test
    fun theTranslationScreenClearsTheFloor() {
        compose.setContent {
            Phone(tall = true) {
                LektoTheme {
                    TranslationSettingsScreen(
                        actions = TranslationSettingsActions(),
                        state = translationState(OfflineModelState.Installed),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Translation")
    }

    @Test
    fun theOfflineModelScreensRetryClearsTheFloor() {
        compose.setContent {
            Phone(tall = true) {
                LektoTheme {
                    TranslationModelScreen(
                        actions = TranslationModelActions(),
                        state = translationState(OfflineModelState.Failed),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Offline model, a failed download")
    }

    @Test
    fun theOfflineModelScreenClearsTheFloor() {
        compose.setContent {
            Phone(tall = true) {
                LektoTheme {
                    TranslationModelScreen(
                        actions = TranslationModelActions(),
                        state = translationState(OfflineModelState.Installed),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Offline model")
    }

    @Test
    fun theProviderSettingsScreenClearsTheFloor() {
        compose.setContent {
            Phone(tall = true) {
                LektoTheme {
                    ProviderSettingsScreen(
                        actions = ProviderSettingsActions(),
                        state = ProviderUiState(available = true, providerChosen = true),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("LLM provider")
    }

    @Test
    fun theVaultAndSyncScreenClearsTheFloor() {
        compose.setContent {
            Phone(tall = true) {
                LektoTheme {
                    VaultSettingsScreen(
                        actions = VaultSettingsActions(),
                        vault = VaultUiState(available = true),
                        sync = SyncUiState(available = true),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Vault and sync")
    }

    @Test
    fun theAttributionScreenClearsTheFloor() {
        compose.setContent {
            Phone(tall = true) {
                LektoTheme {
                    AttributionScreen(metadata = null, modifier = Modifier.fillMaxSize())
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("Attribution")
    }

    @Test
    fun theAboutScreenClearsTheFloor() {
        compose.setContent {
            Phone {
                LektoTheme {
                    AboutScreen(actions = AboutActions(), modifier = Modifier.fillMaxSize())
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("About")
    }

    @Test
    fun theEndOfBookPanelClearsTheFloor() {
        compose.setContent {
            Phone {
                LektoTheme {
                    EndOfBookPanel(
                        title = "The Lantern Keeper",
                        finished = false,
                        words = BookWords(total = 2, known = 1),
                        actions = ReaderActions(),
                        onShowFinished = {},
                        onShowUnfinished = {},
                    )
                }
            }
        }

        compose.assertEveryTouchTargetClearsTheFloor("End of book")
    }

    @Test
    fun theGuidesTapScreenClearsTheFloor() {
        compose.setContent { Phone(tall = true) { Guide(GuideStage.TAP) } }

        compose.assertEveryTouchTargetClearsTheFloor("Guide, tap")
    }

    /** A phone-sized frame, so the audit measures the layout a thumb meets. */
    @Composable
    private fun Phone(tall: Boolean = false, content: @Composable () -> Unit) {
        Box(Modifier.size(width = 360.dp, height = if (tall) 1400.dp else 720.dp)) {
            content()
        }
    }

    /** The shelf with a Resume block, a vault card and the sample, so every card shape is walked. */
    @Composable
    private fun Library() {
        LektoTheme {
            LibraryScreen(
                state = LibraryUiState(
                    listing = listingOf(
                        lastRead = listOf(readingBook),
                        others = listOf(shelfBook),
                        progressByBook = mapOf(readingBook.id to BookProgress.Measured(MEASURED_PERCENT)),
                        readingStateByBook = mapOf(
                            readingBook.id to ReadingState.IN_PROGRESS,
                            shelfBook.id to ReadingState.UNREAD,
                        ),
                    ),
                ),
                actions = LibraryActions(),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    @Composable
    private fun Catalogue() {
        val entry = CatalogueEntry(
            source = "standard_ebooks",
            sourceId = "the-moonstone",
            title = "The Moonstone",
            author = "Wilkie Collins",
            language = "en",
            fileUrl = "https://example.com/the-moonstone.epub",
            pageUrl = "https://example.com/the-moonstone",
            fileName = "the-moonstone.epub",
            licence = "CC0-1.0",
        )
        LektoTheme {
            CatalogueScreen(
                state = CatalogueUiState(
                    listing = CatalogueListing.of(listOf(entry)),
                    selectedLanguages = setOf("en"),
                ),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    @Composable
    private fun CatalogueBook(state: CatalogueEntryState) {
        LektoTheme {
            CatalogueBookScreen(
                entry = CatalogueEntry(
                    source = "standard_ebooks",
                    sourceId = "the-moonstone",
                    title = "The Moonstone",
                    author = "Wilkie Collins",
                    language = "en",
                    description = "A diamond, a household and a long night.",
                    fileUrl = "https://example.com/the-moonstone.epub",
                    pageUrl = "https://example.com/the-moonstone",
                    fileName = "the-moonstone.epub",
                    licence = "CC0-1.0",
                ),
                state = state,
                actions = CatalogueBookActions(),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    @Composable
    private fun Vocabulary(entry: app.lekto.core.vocabulary.VocabularyEntry) {
        LektoTheme {
            VocabularyScreen(
                state = VocabularyUiState.Results(listOf(entry), ""),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    @Composable
    private fun Settings() {
        LektoTheme {
            SettingsScreen(
                actions = SettingsActions(),
                state = SettingsUiState(readingLanguages = listOf("en", "fr")),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    /** The Translation screen's card in [modelState], with an authored update so its quiet action is walked too. */
    private fun translationState(modelState: OfflineModelState): TranslationUiState = TranslationUiState(
        available = true,
        loaded = true,
        model = OfflineModels.SHIPPED.copy(version = "hy-mt3-1.8b-q4_k_m-2"),
        modelState = modelState,
        installedVersion = "hy-mt3-1.8b-q4_k_m-1",
        providerConfigured = true,
    )

    @Composable
    private fun Guide(stage: GuideStage) {
        val sample = guideSample()
        val segmenter = WhitespaceTextSegmenter()
        CompositionLocalProvider(LocalAppTexts provides appTextsFor("en")) {
            LektoTheme {
                GuideScreen(
                    state = GuideUiState(
                        stage = stage,
                        selectedLanguage = if (stage == GuideStage.LANGUAGE) null else "en",
                        sample = sample,
                        plain = false,
                    ),
                    languages = sampleRosterLanguages(),
                    segmenter = segmenter,
                    translationLanguage = "fr",
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** The smallest a finger's target may be (docs/design.md §4, §9). */
private val MINIMUM_TOUCH_TARGET: Dp = LektoSpacing.TouchTarget

/** What makes a semantics node a control: it can be tapped or typed into. */
private val IsInteractive = hasClickAction() or hasSetTextAction()

/**
 * Walks every interactive node in the composed tree and fails when one is
 * smaller than [MINIMUM_TOUCH_TARGET] in either direction (issue #340).
 *
 * It reads the **unclipped** size, so a control is measured as it is declared
 * rather than as the window happens to crop it, and it reads the semantics tree
 * at rest: a base layer under `Modifier.inert()` has left the tree, so the audit
 * never measures a node a finger cannot reach. [screen] names the surface in the
 * failure, because one screen's regression should not need a bisect.
 */
internal fun SemanticsNodeInteractionsProvider.assertEveryTouchTargetClearsTheFloor(screen: String) {
    val nodes = onAllNodes(IsInteractive, useUnmergedTree = true).fetchSemanticsNodes()
    assertTrue("$screen has no interactive node for the audit to measure", nodes.isNotEmpty())

    val failures = nodes.mapNotNull { node ->
        val density = node.layoutInfo.density
        if (!node.layoutInfo.isPlaced) {
            return@mapNotNull "$screen has an unplaced control"
        }
        val width = with(density) { node.size.width.toDp() }
        val height = with(density) { node.size.height.toDp() }
        if (width >= MINIMUM_TOUCH_TARGET && height >= MINIMUM_TOUCH_TARGET) return@mapNotNull null
        "$screen: ${node.describe()} is ${width.value} × ${height.value} dp"
    }
    assertTrue(
        "a control is under the 48 dp floor (docs/design.md §9):\n${failures.joinToString("\n")}",
        failures.isEmpty(),
    )
}

/** A node's own words, so a failure names the control a reader would see. */
private fun SemanticsNode.describe(): String {
    val tag = config.getOrNull(SemanticsProperties.TestTag)
    val text = config.getOrNull(SemanticsProperties.Text)
        ?.joinToString(" ") { line -> line.text }
    val description = config.getOrNull(SemanticsProperties.ContentDescription)
        ?.joinToString(" ")
    return listOfNotNull(tag?.let { "tag=$it" }, text?.takeIf { it.isNotBlank() }, description)
        .joinToString(" ")
        .ifBlank { "an unnamed control" }
}

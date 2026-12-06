@file:Suppress("TooManyFunctions") // The whole app's flows plus the fixtures they share.

package app.lekto

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import app.lekto.anki.ANKI_RESULT_ABORTED_TAG
import app.lekto.anki.ANKI_RESULT_CLOSE_TAG
import app.lekto.anki.ANKI_RESULT_FALLBACK_TAG
import app.lekto.anki.ANKI_RESULT_TAG
import app.lekto.anki.ANKI_SEND_TAG
import app.lekto.anki.ankiResultFailureTag
import app.lekto.catalogue.CATALOGUE_TITLE_TAG
import app.lekto.catalogue.CatalogueCoverLoader
import app.lekto.core.CefrLevel
import app.lekto.core.MasteryLevel
import app.lekto.core.MasteryLookup
import app.lekto.core.artifact.ArtifactInstaller
import app.lekto.core.book.Book
import app.lekto.core.book.BookFormat
import app.lekto.core.book.BookLibrary
import app.lekto.core.book.BookProgress
import app.lekto.core.book.FinishedBook
import app.lekto.core.book.ImportProgress
import app.lekto.core.book.LibraryListing
import app.lekto.core.book.ReadingPosition
import app.lekto.core.book.ReadingProgress
import app.lekto.core.book.ReadingSession
import app.lekto.core.book.ReadingState
import app.lekto.core.book.SampleLibrary
import app.lekto.core.book.paragraphAt
import app.lekto.core.catalogue.BookDownloader
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.catalogue.CatalogueOrigin
import app.lekto.core.dictionary.DictionaryPackFormat
import app.lekto.core.difficulty.DifficultyFormat
import app.lekto.core.guide.GuideProgress
import app.lekto.core.guide.GuideProgressStore
import app.lekto.core.guide.JsonGuideProgressStore
import app.lekto.core.language.LanguageCatalog
import app.lekto.core.language.LanguageCatalogState
import app.lekto.core.language.LanguageSettings
import app.lekto.core.language.LanguageSettingsStore
import app.lekto.core.language.OfferedArtifact
import app.lekto.core.llm.LlmModelsResult
import app.lekto.core.llm.LlmProvider
import app.lekto.core.llm.LlmProviderConfig
import app.lekto.core.offline.JsonTranslationEngineStore
import app.lekto.core.offline.OfflineModelInstaller
import app.lekto.core.reading.ReadingPreferencesStore
import app.lekto.core.readinglevel.ReaderLevels
import app.lekto.core.sample.Sample
import app.lekto.core.sample.SampleCatalogContent
import app.lekto.core.secret.SecretResult
import app.lekto.core.secret.SecretStore
import app.lekto.core.speech.Pronouncer
import app.lekto.core.speech.SpeechResult
import app.lekto.core.sync.SyncEngine
import app.lekto.core.sync.SyncSettings
import app.lekto.core.text.BlockKind
import app.lekto.core.text.Chapter
import app.lekto.core.text.LemmaLookup
import app.lekto.core.text.StructuredText
import app.lekto.core.text.TextBlock
import app.lekto.core.text.TextRun
import app.lekto.core.text.WordKey
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.AppThemeStore
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.DeviceId
import app.lekto.core.vault.JsonVaultStore
import app.lekto.core.vocabulary.VaultVocabulary
import app.lekto.core.vocabulary.Vocabulary
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.dictionary.DictionaryServices
import app.lekto.dictionary.LOOKUP_CLOSE_TAG
import app.lekto.dictionary.LOOKUP_INSTALL_TAG
import app.lekto.dictionary.LOOKUP_PANEL_TAG
import app.lekto.dictionary.PRONOUNCE_TAG
import app.lekto.dictionary.masteryTag
import app.lekto.difficulty.DifficultyServices
import app.lekto.guide.GUIDE_CONTINUE_TAG
import app.lekto.guide.GUIDE_DOWNLOAD_RETRY_TAG
import app.lekto.guide.GUIDE_DOWNLOAD_TAG
import app.lekto.guide.GUIDE_LANGUAGE_LIST_TAG
import app.lekto.guide.GUIDE_PAGE_TAG
import app.lekto.guide.GUIDE_PAGE_TEXT_TAG
import app.lekto.guide.GUIDE_SKIP_TAG
import app.lekto.guide.guideLanguageRowTag
import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.integrations.anki.AnkiBridge
import app.lekto.integrations.anki.AnkiCards
import app.lekto.integrations.anki.AnkiFailure
import app.lekto.integrations.anki.AnkiSendRequest
import app.lekto.integrations.anki.AnkiSendResult
import app.lekto.integrations.anki.AnkiSettingsStore
import app.lekto.language.LANGUAGES_ATTRIBUTION_TAG
import app.lekto.language.LANGUAGES_BACK_TAG
import app.lekto.language.LANGUAGES_RELOAD_TAG
import app.lekto.language.TRANSLATION_LANGUAGE_PICKER_TAG
import app.lekto.language.languageDifficultyDownloadTag
import app.lekto.language.languageLevelClearTag
import app.lekto.language.languageLevelOptionTag
import app.lekto.language.languageLevelPickerTag
import app.lekto.language.languageListNotLoadedTag
import app.lekto.language.translationLanguageOptionTag
import app.lekto.library.LIBRARY_SEARCH_TAG
import app.lekto.library.LIBRARY_TITLE_TAG
import app.lekto.library.libraryResumeBlockTag
import app.lekto.library.libraryRowTag
import app.lekto.library.libraryStateTag
import app.lekto.navigation.SHELL_NAV_TAG
import app.lekto.navigation.ShellSection
import app.lekto.navigation.shellSectionTag
import app.lekto.platform.AppEnvironment
import app.lekto.platform.LlmServices
import app.lekto.platform.OfflineTranslationServices
import app.lekto.platform.PickedFile
import app.lekto.reader.READER_BACK_TAG
import app.lekto.reader.READER_BACK_TO_LIBRARY_TAG
import app.lekto.reader.READER_END_PANEL_TAG
import app.lekto.reader.READER_MARK_FINISHED_TAG
import app.lekto.reader.READER_NEXT_PAGE_TAG
import app.lekto.reader.READER_PAGE_TAG
import app.lekto.reader.READER_PAGE_TEXT_TAG
import app.lekto.reader.READER_POSITION_TAG
import app.lekto.reader.READER_SEE_WORDS_TAG
import app.lekto.reader.READING_LARGER_TAG
import app.lekto.reader.READING_PREFERENCES_CLOSE_TAG
import app.lekto.reader.READING_PREFERENCES_TAG
import app.lekto.settings.ABOUT_LINK_TAG
import app.lekto.settings.ABOUT_SOURCE_TAG
import app.lekto.settings.ABOUT_VERSION_TAG
import app.lekto.settings.ANKI_LINK_TAG
import app.lekto.settings.ANKI_SETTINGS_BACK_TAG
import app.lekto.settings.ANKI_SETTINGS_TITLE_TAG
import app.lekto.settings.API_KEY_FIELD_TAG
import app.lekto.settings.APPEARANCE_LINK_TAG
import app.lekto.settings.APP_LANGUAGE_BACK_TAG
import app.lekto.settings.APP_LANGUAGE_LINK_TAG
import app.lekto.settings.ATTRIBUTION_BACK_TAG
import app.lekto.settings.ATTRIBUTION_LINK_TAG
import app.lekto.settings.GUIDE_LINK_TAG
import app.lekto.settings.LANGUAGES_LINK_TAG
import app.lekto.settings.LEKTO_SOURCE_URL
import app.lekto.settings.MODEL_FIELD_TAG
import app.lekto.settings.PROVIDER_CONNECT_TAG
import app.lekto.settings.PROVIDER_PICKER_TAG
import app.lekto.settings.PROVIDER_SETTINGS_TITLE_TAG
import app.lekto.settings.ProviderController
import app.lekto.settings.SETTINGS_TITLE_TAG
import app.lekto.settings.SYNC_CONNECT_TAG
import app.lekto.settings.SYNC_HOST_FIELD_TAG
import app.lekto.settings.SYNC_PASSWORD_FIELD_TAG
import app.lekto.settings.SYNC_USERNAME_FIELD_TAG
import app.lekto.settings.SyncController
import app.lekto.settings.SyncServices
import app.lekto.settings.TRANSLATION_LINK_TAG
import app.lekto.settings.TRANSLATION_MODEL_TITLE_TAG
import app.lekto.settings.TRANSLATION_OFFLINE_ROW_TAG
import app.lekto.settings.TRANSLATION_PROVIDER_ROW_TAG
import app.lekto.settings.VAULT_LINK_TAG
import app.lekto.settings.VaultTransfer
import app.lekto.settings.ankiCardsOptionTag
import app.lekto.settings.appLanguageOptionTag
import app.lekto.settings.appearanceOptionTag
import app.lekto.testkit.FakeAnkiBridge
import app.lekto.testkit.FakeDictionaryPackFiles
import app.lekto.testkit.FakeDifficultyFiles
import app.lekto.testkit.FakeLlmClient
import app.lekto.testkit.FakeOfflineModelDownloader
import app.lekto.testkit.FakePronouncer
import app.lekto.testkit.FlakyVaultFileSystem
import app.lekto.testkit.InMemoryAppThemeStore
import app.lekto.testkit.InMemoryGuideProgressStore
import app.lekto.testkit.InMemoryLanguageCatalog
import app.lekto.testkit.InMemoryLanguageSettingsStore
import app.lekto.testkit.InMemoryLlmSettingsStore
import app.lekto.testkit.InMemoryReaderLevels
import app.lekto.testkit.InMemoryReadingPreferencesStore
import app.lekto.testkit.InMemoryRemoteIndexStore
import app.lekto.testkit.InMemorySampleDismissedStore
import app.lekto.testkit.InMemorySecretStore
import app.lekto.testkit.InMemorySyncOutcomeStore
import app.lekto.testkit.InMemorySyncSettingsStore
import app.lekto.testkit.InMemorySyncTarget
import app.lekto.testkit.InMemoryTombstoneStore
import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.InMemoryVaultStore
import app.lekto.testkit.TestClock
import app.lekto.testkit.WhitespaceTextSegmenter
import app.lekto.testkit.deterministicSeams
import app.lekto.testkit.guideSample
import app.lekto.testkit.inMemoryVocabulary
import app.lekto.testkit.testOfferedArtifact
import app.lekto.testkit.testOfferedDictionary
import app.lekto.testkit.testOfferedLanguage
import app.lekto.translation.PHRASE_CLOSE_TAG
import app.lekto.translation.TRANSLATION_RESULT_TAG
import app.lekto.translation.TRANSLATION_SETTINGS_TAG
import app.lekto.translation.TRANSLATION_SHORTCUT_TAG
import app.lekto.ui.ANNOUNCEMENTS_TAG
import app.lekto.ui.AnnouncementCount
import app.lekto.ui.AnnouncementMessage
import app.lekto.ui.CONFIRM_DIALOG_CONFIRM_TAG
import app.lekto.ui.SCROLL_EDGE_TAG
import app.lekto.vocabulary.VOCABULARY_BOOK_CHIP_TAG
import app.lekto.vocabulary.VOCABULARY_LEVEL_CLOSE_TAG
import app.lekto.vocabulary.VOCABULARY_LEVEL_SHEET_TAG
import app.lekto.vocabulary.VOCABULARY_SEARCH_TAG
import app.lekto.vocabulary.VOCABULARY_SELECTED_COUNT_TAG
import app.lekto.vocabulary.VOCABULARY_SELECTION_BAR_TAG
import app.lekto.vocabulary.VOCABULARY_SELECTION_HINT_TAG
import app.lekto.vocabulary.VOCABULARY_SELECT_ALL_TAG
import app.lekto.vocabulary.VOCABULARY_SEND_SELECTED_TAG
import app.lekto.vocabulary.VOCABULARY_TITLE_TAG
import app.lekto.vocabulary.vocabularyFilterTag
import app.lekto.vocabulary.vocabularyLevelTag
import app.lekto.vocabulary.vocabularyMasteryTag
import app.lekto.vocabulary.vocabularyRowTag
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import kotlin.time.Instant

/**
 * The application's reading-loop flow on a **simulated Android runtime** (issue
 * #79): the same-named twin of `app/desktopTest`'s `AppSemanticsTest`, so the
 * parity rule (issue #73) sees the two lanes together. It drives the whole app —
 * import → library → reader → resume, word lookup and save, settings and
 * attribution, the vocabulary list with its search, filter and delete — through
 * the same composable on the runtime Android uses, which the desktop lane cannot
 * stand in for.
 *
 * It is a deliberate mirror, not a shared body: the desktop lane drives
 * `runComposeUiTest` and this one a Robolectric `createAndroidComposeRule`, and
 * `app` has no test source set both lanes compile, so the two files are kept in
 * step by hand (issue #79). The book's text is deliberately made of one-line
 * paragraphs: Robolectric lays glyphs out far more tightly than a device font
 * does, and a page boundary then always falls between paragraphs, so the second
 * page starts with the same word the first does and the resume and lemma
 * assertions hold (cf. the reader twin, which lengthens its chapter instead).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp") // `android-compileSdk`; Robolectric 4.16 supports API 36.
// One flow, one test per step; splitting the class hides the whole path.
@Suppress("TooManyFunctions", "LargeClass", "MagicNumber")
class AppSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun opensOnTheLibraryAndImportsABook() {
        val library = InMemoryLibrary()
        compose.setContent { App(environment(library, pickFile = { PickedFile("lantern.epub", byteArrayOf(1)) })) }

        // The first frame is the shelf in skeleton (docs/design.md §7.7); the
        // empty state lands once the local vault read returns (issue #208).
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("No books yet").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Import a book").performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("The Lantern Keeper").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("The Lantern Keeper").assertIsDisplayed()
    }

    @Test
    fun openingABookStartsAReadingSession() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library)) }

        compose.openBook()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(READER_POSITION_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(READER_POSITION_TAG).assertExists()
        compose.onNodeWithTag(READER_BACK_TAG).assertIsDisplayed()
    }

    @Test
    fun eachSectionIsReachedFromTheBar() {
        compose.setContent { App(environment(InMemoryLibrary())) }

        compose.tapSection(ShellSection.CATALOGUE)
        compose.onNodeWithTag(CATALOGUE_TITLE_TAG).assertIsDisplayed()

        compose.tapSection(ShellSection.VOCABULARY)
        compose.onNodeWithTag(VOCABULARY_TITLE_TAG).assertIsDisplayed()

        compose.tapSection(ShellSection.SETTINGS)
        compose.onNodeWithTag(SETTINGS_TITLE_TAG).assertIsDisplayed()

        compose.tapSection(ShellSection.LIBRARY)
        compose.onNodeWithTag(LIBRARY_TITLE_TAG).assertIsDisplayed()
    }

    @Test
    fun theReaderCoversTheShell() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library)) }
        compose.onNodeWithTag(SHELL_NAV_TAG).assertIsDisplayed()

        compose.openBook()

        // The reader leaves the shell and is full-screen over it (issue #185).
        compose.onNodeWithTag(SHELL_NAV_TAG).assertDoesNotExist()
        compose.leaveReader()
        compose.onNodeWithTag(SHELL_NAV_TAG).assertIsDisplayed()
    }

    @Test
    fun reopeningABookResumesWhereTheReaderLeftOff() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library)) }

        compose.openBook()
        compose.onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        val leftAt = compose.awaitPastTheFirstPage()
        // Opening records the first page and the turn records the second,
        // both off the UI thread; wait for the second before leaving the book.
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { (library.savedOffset() ?: 0) > 0 }

        compose.leaveReader()
        compose.openBook()

        assertEquals("the session resumes where it was left", leftAt, compose.awaitPastTheFirstPage())
    }

    @Test
    fun aPageTurnStoresTheResumeSnippet() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library)) }

        compose.openBook()
        compose.onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()

        // The turn writes the paragraph the reader landed in, from the open
        // document's own blocks (issue #258).
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { library.savedSnippet() != null }
        assertTrue(
            "the saved snippet is the paragraph on the page",
            library.savedSnippet()?.startsWith("On") == true,
        )
    }

    @Test
    fun declaringFinishedFromTheEndStateWritesTheFactAndTheLibraryFilterSeesIt() {
        val library = InMemoryLibrary().apply {
            import("lantern.epub", byteArrayOf(1))
            // Open on the last page, so the end state is one tap away.
            readAt("b1", offset = Int.MAX_VALUE)
        }
        compose.setContent { App(environment(library)) }
        compose.openBook()

        compose.onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        compose.onNodeWithTag(READER_END_PANEL_TAG).assertIsDisplayed()
        compose.onNodeWithTag(READER_MARK_FINISHED_TAG).performClick()

        // The declaration is a vault write off the app's dispatcher (issue #200).
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { library.finished("b1") != null }
        compose.onNodeWithTag(READER_BACK_TO_LIBRARY_TAG).performClick()

        // The default filter is Unread and In progress, so the only book is
        // hidden and the shelf says why (ADR-0038).
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("All your books are finished.").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(libraryStateTag(ReadingState.FINISHED)).performClick()
        compose.onNodeWithText("The Lantern Keeper").assertIsDisplayed()
        compose.onNodeWithTag(libraryRowTag("b1")).assertTextContains("Finished", substring = true)
    }

    @Test
    fun aPageTurnedJustBeforeLeavingLeadsTheLibrary() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library)) }

        compose.onNodeWithTag(libraryResumeBlockTag("b1")).assertDoesNotExist()
        compose.openBook()
        compose.onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        // Leave at once: the position write is still in flight, and the library
        // still has to re-read when it lands (issue #188).
        compose.leaveReader()

        // Only a refresh after the write can fill the block, so its appearance
        // proves the library re-read the vault (issues #188, #288).
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(libraryResumeBlockTag("b1")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(libraryResumeBlockTag("b1")).assertIsDisplayed()
    }

    @Test
    fun leavingTheLibraryClearsTheSearch() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library)) }

        compose.onNodeWithTag(LIBRARY_SEARCH_TAG).performTextInput("zzz")
        compose.onNodeWithText("No books match \"zzz\".").assertIsDisplayed()

        // The query is view state, so it lives no longer than the screen (issue #173).
        compose.tapSection(ShellSection.VOCABULARY)
        compose.tapSection(ShellSection.LIBRARY)

        compose.onNodeWithText("No books match \"zzz\".").assertDoesNotExist()
        compose.onNodeWithText("The Lantern Keeper").assertIsDisplayed()
    }

    @Test
    fun leavingTheLibraryForSettingsOrLanguagesClearsTheSearch() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library)) }

        compose.typeSearch("zzz")
        compose.tapSection(ShellSection.SETTINGS)
        compose.tapSection(ShellSection.LIBRARY)
        compose.onNodeWithText("No books match \"zzz\".").assertDoesNotExist()

        compose.typeSearch("zzz")
        compose.openLanguages()
        compose.onNodeWithTag(LANGUAGES_BACK_TAG).performClick()
        compose.tapSection(ShellSection.LIBRARY)
        compose.onNodeWithText("No books match \"zzz\".").assertDoesNotExist()
    }

    @Test
    fun leavingTheLibraryForABookClearsTheSearch() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library)) }

        compose.typeSearch("lantern")
        compose.openBook()
        compose.leaveReader()

        compose.onNodeWithTag(LIBRARY_SEARCH_TAG).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")),
        )
    }

    @Test
    fun theReadingPreferenceIsKeptAcrossSessions() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        val preferences = InMemoryReadingPreferencesStore()
        compose.setContent { App(environment(library, readingPreferences = preferences)) }

        compose.openBook()
        // Opening a book runs on the environment's dispatcher, so wait for the
        // reader's chrome before touching its **Aa** control.
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(READING_PREFERENCES_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(READING_PREFERENCES_TAG).performClick()
        compose.onNodeWithTag(READING_LARGER_TAG).performClick()

        assertEquals(20f, preferences.load().size)

        // Leave the book and reopen it: the choice is device-local configuration,
        // not session state, so the reader starts from it (ADR-0035).
        compose.onNodeWithTag(READING_PREFERENCES_CLOSE_TAG).performClick()
        compose.leaveReader()
        compose.openBook()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(READING_PREFERENCES_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(READING_PREFERENCES_TAG).performClick()
        compose.onNodeWithTag(READING_LARGER_TAG).performClick()

        assertEquals(22f, preferences.load().size)
    }

    @Test
    fun theAppThemeChoiceIsKeptAndMarkedAtOnce() {
        val library = InMemoryLibrary()
        val appTheme = InMemoryAppThemeStore()
        compose.setContent { App(environment(library, appTheme = appTheme), systemInDarkTheme = false) }

        compose.tapSection(ShellSection.SETTINGS)
        compose.onNodeWithTag(APPEARANCE_LINK_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(appearanceOptionTag(AppTheme.DARK)).performClick()

        // The store is the truth and the screen is already repainted in the new
        // paper: choosing one writes through and marks it, with no toast (ADR-0036).
        assertEquals(AppTheme.DARK, appTheme.load())
        compose.onNodeWithTag(appearanceOptionTag(AppTheme.DARK)).assertIsSelected()
    }

    @Test
    fun tappingAWordOpensTheLookupPanelWithTheShortcuts() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, languageSettings = frenchTranslations())) }

        compose.openBook()
        compose.tapFirstWord()

        compose.onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        // No pack is wired, so the panel degrades to the honest message and the
        // reference shortcuts (issue #19).
        compose.onNodeWithText("isn't installed yet", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Reverso").assertIsDisplayed()
    }

    @Test
    fun installingTheDictionaryFromTheOfflineLookupOpensSettings() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, languageSettings = frenchTranslations())) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithText("isn't installed yet", substring = true).assertIsDisplayed()

        compose.onNodeWithTag(LOOKUP_INSTALL_TAG).performClick()

        // The door leaves the book for Settings, where Languages lives; the book
        // is behind, so Back from Settings lands on the Library.
        compose.onNodeWithTag(SETTINGS_TITLE_TAG).assertIsDisplayed()
        compose.onNodeWithTag(LANGUAGES_LINK_TAG).assertIsDisplayed()
    }

    @Test
    fun aReferenceShortcutOpensTheCanonicalPageInTheBrowser() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        var opened: String? = null
        compose.setContent {
            App(
                environment(
                    library,
                    languageSettings = frenchTranslations(),
                    openUrl = { url -> opened = url },
                ),
            )
        }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithText("Reverso").performClick()

        assertTrue(
            "the shortcut must open Reverso's canonical page: $opened",
            opened.orEmpty().startsWith("https://context.reverso.net/translation/english-french/"),
        )
    }

    @Test
    fun closingTheLookupPanelReturnsToTheSameReadingPosition() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, languageSettings = frenchTranslations())) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        // The reader stays put behind the panel, at the same page. The panel is
        // bottom-aligned on Android and covers the page bar's position, so the
        // bar exists but is not visible; the reading progress is what matters.
        val atPanel = compose.readerProgress()

        compose.onNodeWithTag(LOOKUP_CLOSE_TAG).performClick()

        compose.onNodeWithTag(LOOKUP_PANEL_TAG).assertDoesNotExist()
        assertEquals("closing the panel must not turn the page", atPanel, compose.readerProgress())
    }

    @Test
    fun tappingOutsideTheWordLookupPanelClosesItWithoutTurningThePage() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, languageSettings = frenchTranslations())) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        val atPanel = compose.readerProgress()

        // A tap on the page, above the panel, is outside it: it closes the panel
        // and does not turn the page.
        compose.onNodeWithTag(READER_PAGE_TAG).performTouchInput { click(Offset(center.x, 4f)) }

        compose.onNodeWithTag(LOOKUP_PANEL_TAG).assertDoesNotExist()
        assertEquals("dismissing the panel must not turn the page", atPanel, compose.readerProgress())
    }

    @Test
    fun selectingAPhraseOffersTheTranslationShortcutWithNoProviderConfigured() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        var opened: String? = null
        compose.setContent {
            App(
                environment(
                    library,
                    languageSettings = frenchTranslations(),
                    openUrl = { url -> opened = url },
                ),
            )
        }

        compose.openBook()
        compose.onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        compose.awaitPastTheFirstPage()

        // Long-press and drag across the page's words to select a phrase.
        compose.selectFirstPhrase()

        // No provider and no key are configured: the shortcut is the whole offer.
        compose.onNodeWithText("Translate online").assertIsDisplayed()
        assertTrue("the session resumes past the start of the book", compose.readerProgress() > 0)
        compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).performClick()
        assertTrue(
            "the shortcut must open the translation service's prefilled page: $opened",
            opened.orEmpty().startsWith("https://translate.google.com/"),
        )

        compose.onNodeWithTag(PHRASE_CLOSE_TAG).performClick()
        compose.onNodeWithText("Translate online").assertDoesNotExist()
        compose.awaitPastTheFirstPage()
    }

    @Test
    fun tappingOutsideTheTranslationPanelClosesItWithoutLookingAWordUp() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, languageSettings = frenchTranslations())) }

        compose.openBook()
        compose.onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        compose.awaitPastTheFirstPage()

        compose.selectFirstPhrase()
        compose.onNodeWithText("Translate online").assertIsDisplayed()

        // A tap on the page, above the panel, is outside it: it closes the panel
        // and does not look the word under it up, nor turn the page.
        compose.onNodeWithTag(READER_PAGE_TAG).performTouchInput { click(Offset(center.x, 4f)) }

        compose.onNodeWithText("Translate online").assertDoesNotExist()
        compose.onNodeWithTag(LOOKUP_PANEL_TAG).assertDoesNotExist()
        compose.awaitPastTheFirstPage()
    }

    @Test
    fun selectingAPhraseStreamsATranslationFromTheConnectedProvider() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        val settings = InMemoryLlmSettingsStore(LlmProviderConfig(LlmProvider.ANTHROPIC, "claude-3"))
        val secrets = InMemorySecretStore().apply {
            put(ProviderController.providerSecretKey(LlmProvider.ANTHROPIC), "sk-live-123")
        }
        val client = FakeLlmClient(translation = listOf("La lanterne", " brille"))
        compose.setContent {
            App(
                environment(
                    library,
                    languageSettings = frenchTranslations(),
                    secrets = secrets,
                    llm = LlmServices(settings, client),
                ),
            )
        }

        compose.openBook()
        compose.onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        compose.awaitPastTheFirstPage()

        compose.selectFirstPhrase()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { client.translated.isNotEmpty() }
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(TRANSLATION_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        // The selection and its containing sentence leave the device; the answer streams in.
        val user = client.translated.single().messages.single { message -> message.role == "user" }
        assertTrue("the request discloses the context: ${user.content}", user.content.contains("Selected phrase:"))
        compose.onNodeWithTag(TRANSLATION_RESULT_TAG).assertTextEquals("La lanterne brille")
        // The reader stays put behind the panel.
        assertTrue("the session resumes past the start of the book", compose.readerProgress() > 0)
    }

    @Test
    fun selectingAPhraseWithoutAProviderLinksToSettings() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, dictionary = dictionaryServices())) }

        compose.openBook()
        compose.onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        compose.awaitPastTheFirstPage()

        compose.selectFirstPhrase()

        compose.onNodeWithText("A phrase needs a translator", substring = true).assertIsDisplayed()
        compose.onNodeWithText("A word is looked up in your offline dictionary.", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_SETTINGS_TAG).performClick()

        // The non-blocking prompt lands on settings, leaving the book behind.
        compose.onNodeWithTag(SETTINGS_TITLE_TAG).assertIsDisplayed()
    }

    @Test
    fun listeningToAWordSpeaksItThroughThePlatform() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        val pronouncer = FakePronouncer()
        compose.setContent { App(environment(library, pronouncer = pronouncer)) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(PRONOUNCE_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { pronouncer.utterances.isNotEmpty() }
        val (text, language) = pronouncer.utterances.single()
        assertTrue("the tapped word must be spoken", text.isNotBlank())
        assertEquals("en", language)
    }

    @Test
    fun aLanguageWithNoVoiceSaysSoRatherThanFailing() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        val pronouncer = FakePronouncer(SpeechResult.NoVoice("en"))
        compose.setContent { App(environment(library, pronouncer = pronouncer)) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(PRONOUNCE_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { pronouncer.utterances.isNotEmpty() }
        compose.waitForIdle()
        compose.onNodeWithText("No voice is installed", substring = true).assertIsDisplayed()
    }

    @Test
    fun speakingWithNoEngineWiredSaysSo() {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library)) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(PRONOUNCE_TAG).performClick()

        compose.onNodeWithText("No speech engine is available", substring = true).assertIsDisplayed()
    }

    @Test
    fun reachesTheLanguagesSurfaceAndItsAttributionFromTheLibrary() {
        compose.setContent {
            App(environment(InMemoryLibrary(), languages = dictionaryCatalog(), dictionary = dictionaryServices()))
        }

        compose.openLanguages()
        compose.onNodeWithText("English → French", substring = true).assertIsDisplayed()

        compose.onNodeWithTag(LANGUAGES_ATTRIBUTION_TAG).performClick()

        compose.onNodeWithText("Dictionary data is derived from Wiktionary contributors", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun theLanguagesSurfaceShowsAnInstalledDictionaryAndItsAttribution() {
        val installed = dictionaryServices().also { services ->
            services.installer("en", "fr").install(MANIFEST_PACK)
        }
        compose.setContent {
            App(environment(InMemoryLibrary(), languages = dictionaryCatalog(), dictionary = installed))
        }

        compose.openLanguages()
        compose.onNodeWithText("is installed", substring = true).assertIsDisplayed()

        compose.onNodeWithTag(LANGUAGES_ATTRIBUTION_TAG).performClick()
        compose.onNodeWithText("Wiktionary contributors").assertIsDisplayed()
    }

    @Test
    fun attributionFromSettingsShowsAnInstalledDictionaryWithoutOpeningLanguages() {
        val installed = dictionaryServices().also { services ->
            services.installer("en", "fr").install(MANIFEST_PACK)
        }
        compose.setContent {
            App(environment(InMemoryLibrary(), languages = dictionaryCatalog(), dictionary = installed))
        }

        compose.tapSection(ShellSection.SETTINGS)
        compose.onNodeWithTag(ATTRIBUTION_LINK_TAG).performScrollTo().performClick()
        compose.onNodeWithText("Wiktionary contributors").assertIsDisplayed()
    }

    @Test
    fun translationOffersBothConfigurationRowsAndOpensTheProvider() {
        compose.setContent { App(environment(InMemoryLibrary())) }

        compose.tapSection(ShellSection.SETTINGS)
        compose.onNodeWithTag(TRANSLATION_LINK_TAG).performScrollTo().performClick()

        // This test wires no offline services, so its row is a printed row with
        // no press; the provider row still opens the provider screen.
        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).performScrollTo().assertHasNoClickAction()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(PROVIDER_SETTINGS_TITLE_TAG).assertIsDisplayed()
    }

    @Test
    fun connectingALanguageModelFromSettingsRunsAConnectionTest() {
        val settings = InMemoryLlmSettingsStore()
        val secrets = InMemorySecretStore()
        val client = FakeLlmClient()
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    secrets = secrets,
                    llm = LlmServices(settings, client),
                ),
            )
        }

        compose.openProvider()
        compose.onNodeWithTag(PROVIDER_PICKER_TAG).performScrollTo().performClick()
        compose.onNodeWithText("Anthropic").performClick()
        compose.onNodeWithTag(MODEL_FIELD_TAG).performScrollTo().performTextInput("claude-3")
        compose.onNodeWithTag(API_KEY_FIELD_TAG).performScrollTo().performTextInput("sk-live-123")
        compose.onNodeWithTag(PROVIDER_CONNECT_TAG).performScrollTo().performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { client.tested.isNotEmpty() }
        assertEquals("sk-live-123", client.tested.single().second)
        // Connection stores the key only after the provider answers (issue #213).
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            secrets.get(ProviderController.providerSecretKey(LlmProvider.ANTHROPIC)) ==
                SecretResult.Found("sk-live-123")
        }
        compose.onNodeWithText("The provider answered.", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun choosingAModelFromTheProvidersListFillsTheModel() {
        val client = FakeLlmClient(models = LlmModelsResult.Loaded(listOf("claude-3", "claude-3-5")))
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    secrets = InMemorySecretStore(),
                    llm = LlmServices(InMemoryLlmSettingsStore(), client),
                ),
            )
        }

        compose.openProvider()
        compose.onNodeWithTag(PROVIDER_PICKER_TAG).performScrollTo().performClick()
        compose.onNodeWithText("Anthropic").performClick()

        // Choosing the provider loads its models with no separate action.
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { client.listed.isNotEmpty() }
        compose.onNodeWithTag(API_KEY_FIELD_TAG).performScrollTo().performTextInput("sk-live-123")
        compose.onNodeWithTag(MODEL_FIELD_TAG).performScrollTo().performClick()
        compose.onNodeWithText("claude-3-5").performClick()

        compose.onNodeWithTag(MODEL_FIELD_TAG).performScrollTo()
        compose.onNodeWithText("claude-3-5").assertIsDisplayed()
    }

    @Test
    fun configuresSyncFromSettings() {
        val settings = InMemorySyncSettingsStore()
        val secrets = InMemorySecretStore()
        val sync = SyncServices(
            settings = settings,
            target = { _, _ -> InMemorySyncTarget() },
            engine = { target ->
                SyncEngine(
                    InMemoryVaultStore(),
                    InMemoryTombstoneStore(),
                    InMemoryRemoteIndexStore(),
                    target,
                    TestClock(),
                )
            },
            outcomes = InMemorySyncOutcomeStore(),
        )
        compose.setContent { App(environment(InMemoryLibrary(), secrets = secrets, sync = sync)) }

        compose.openVault()
        compose.onNodeWithTag(SYNC_HOST_FIELD_TAG).performScrollTo().performTextInput("https://cloud.example.test/dav")
        compose.onNodeWithTag(SYNC_USERNAME_FIELD_TAG).performScrollTo().performTextInput("reader")

        // The endpoint is reversible, so it applies on change (issue #213).
        assertEquals(
            SyncSettings(serverUrl = "https://cloud.example.test/dav", username = "reader"),
            settings.load(),
        )
        compose.onNodeWithTag(SYNC_PASSWORD_FIELD_TAG).performScrollTo().performTextInput("app-password")
        compose.onNodeWithTag(SYNC_CONNECT_TAG).performScrollTo().performClick()

        // Connection tests the server, stores the password and turns sync on.
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { settings.load().enabled }
        assertEquals(SecretResult.Found("app-password"), secrets.get(SyncController.PASSWORD_KEY))
        assertEquals(
            SyncSettings(serverUrl = "https://cloud.example.test/dav", username = "reader", enabled = true),
            settings.load(),
        )
    }

    @Test
    fun savingAWordFromThePanelStoresItWithItsContextAndLevel() {
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary)) }

        compose.openBook()
        compose.tapFirstWord()
        // The level is the save: one tap on the fresh level's chip stores the word.
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { vocabulary.all().isNotEmpty() }
        val entry = vocabulary.all().single()
        assertEquals("on", entry.key.key)
        assertTrue(
            "the context sentence is kept: ${entry.contextSentence}",
            entry.contextSentence.orEmpty().contains("On"),
        )
        // The word has no signal (no reader level, no difficulty), so the fresh
        // save defaults to the familiar level (ADR-0030).
        assertEquals(MasteryLevel.FAMILIAR, entry.mastery)
        // No toast, no dialog and no Save control: the reader's colour is the
        // confirmation, and the footer states the fact (issue #279).
        compose.onNodeWithText("Saved · Familiar").assertIsDisplayed()
    }

    @Test
    fun sendingASavedWordFromTheReaderAddsItToAnkiAndLeavesTheVocabularyAlone() {
        // The acceptance of ticket #350: saving stays one tap, sending is the
        // second, deliberate tap, and a send is not a Vault write.
        val vocabulary = inMemoryVocabulary()
        val bridge = FakeAnkiBridge()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary, anki = bridge)) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithTag(ANKI_SEND_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        compose.onNodeWithText("Added to Anki").assertIsDisplayed()
        // The app's one polite region says the same sentence once (issue #339).
        assertEquals(
            "Added to Anki",
            compose.onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )
        val request = bridge.requests.single()
        assertEquals("on", request.entry.key.key)
        assertEquals(MasteryLevel.FAMILIAR, request.entry.mastery)
        assertEquals("The Lantern Keeper", request.bookTitle)
        assertEquals("Lekto::English", request.target.deckName)
        assertEquals("a send must not change the vocabulary", 1, vocabulary.all().size)
    }

    @Test
    fun aSavedWordOffersNoSendWithoutABridge() {
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary)) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        // The level write is asynchronous, so the footer states the fact once it lands.
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("Saved · Familiar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Saved · Familiar").assertIsDisplayed()

        assertEquals(
            "an unavailable bridge hides the action",
            0,
            compose.onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().size,
        )
    }

    @Test
    fun aVocabularyRowsTapOpensThePanelAndTheRowItselfNeverSends() {
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val bridge = FakeAnkiBridge()
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(
            "the row carries no send action and no overflow menu",
            0,
            compose.onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().size,
        )

        compose.onNodeWithTag(vocabularyRowTag(key)).performClick()
        compose.onNodeWithTag(VOCABULARY_LEVEL_SHEET_TAG).assertIsDisplayed()
        compose.onNodeWithTag(ANKI_SEND_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        assertEquals(vocabulary.all().single(), bridge.requests.single().entry)
        compose.onNodeWithText("Added to Anki").assertIsDisplayed()
        assertEquals(1, vocabulary.all().size)
    }

    @Test
    fun aLongPressSelectsTheFilteredRowsAndSendsThemToAnki() {
        val vocabulary = inMemoryVocabularyForBulkSend()
        val lantern = WordKey("en", "lantern")
        val bridge = FakeAnkiBridge()
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(lantern)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertIsDisplayed()

        compose.onNodeWithTag(vocabularyRowTag(lantern)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }

        compose.onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("1 selected")
        compose.onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()
        compose.onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("2 selected")
        compose.onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(ANKI_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("2 added").assertIsDisplayed()
        compose.onNodeWithText("0 failed").assertIsDisplayed()
        assertEquals("every picked word is one request", 2, bridge.requests.size)
        assertEquals("a send must not change the vocabulary", 2, vocabulary.all().size)
        assertEquals(
            "2 added, 0 already there, 0 failed.",
            compose.onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )

        // The result is the receipt: closing it lands on the ordinary list, not
        // on a mode still holding the words that were just sent.
        compose.onNodeWithTag(ANKI_RESULT_CLOSE_TAG).performClick()
        compose.onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
    }

    @Test
    fun aFilterChangeClearsThePickedWordsAndLeavesSendDisabled() {
        val vocabulary = inMemoryVocabularyForBulkSend()
        val key = WordKey("en", "lantern")
        val bridge = FakeAnkiBridge()
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(vocabularyRowTag(key)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        compose.onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("1 selected")

        compose.onNodeWithTag(VOCABULARY_SEARCH_TAG).performTextInput("harb")

        compose.onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("0 selected")
        compose.onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).assertIsNotEnabled()
        assertEquals("nothing is sent from a list that no longer shows a pick", 0, bridge.requests.size)

        compose.onNodeWithTag(VOCABULARY_SEARCH_TAG).performTextInput("zzzz")
        compose.onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
    }

    @Test
    fun withoutABridgeAVocabularyLongPressSelectsNothing() {
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertDoesNotExist()

        compose.onNodeWithTag(vocabularyRowTag(key)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }

        compose.onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
        compose.onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).assertDoesNotExist()
    }

    @Test
    fun settingsAnkiOpensTheCardChoiceWhenTheBridgeIsAvailable() {
        // The acceptance of ticket #352: Réglages ▸ Anki is reachable once the
        // bridge answers, and it holds the card choice.
        compose.setContent { App(environment(InMemoryLibrary(), anki = FakeAnkiBridge())) }

        compose.tapSection(ShellSection.SETTINGS)
        compose.awaitAnkiRowEnabled()
        compose.onNodeWithTag(ANKI_LINK_TAG).performScrollTo().performClick()

        compose.onNodeWithTag(ANKI_SETTINGS_TITLE_TAG).assertIsDisplayed()
        compose.onNodeWithTag(ankiCardsOptionTag(AnkiCards.BOTH)).assertIsSelected()
    }

    @Test
    fun settingsAnkiStaysInertWithoutABridge() {
        // No AnkiDroid, no way in — and no explanation: the row is visibly a fact,
        // not a disabled button, so it carries no click action for a screen reader
        // or a test to invoke (ticket #353).
        compose.setContent { App(environment(InMemoryLibrary())) }

        compose.tapSection(ShellSection.SETTINGS)
        compose.onNodeWithTag(ANKI_LINK_TAG).performScrollTo().assertIsDisplayed().assertHasNoClickAction()

        compose.onNodeWithTag(ANKI_SETTINGS_TITLE_TAG).assertDoesNotExist()
    }

    @Test
    fun changingTheCardChoiceAppliesToTheNextSend() {
        // The choice is read when the send is built, so a word sent after the tap
        // carries it — and nothing else about the word moves (ticket #352).
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val bridge = FakeAnkiBridge()
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        compose.tapSection(ShellSection.SETTINGS)
        compose.awaitAnkiRowEnabled()
        compose.onNodeWithTag(ANKI_LINK_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(ankiCardsOptionTag(AnkiCards.RECOGNITION)).performScrollTo().performClick()
        // The choice is a suspend write since ticket #353; wait for the state it
        // publishes before leaving Settings, so the next send cannot race it.
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(ankiCardsOptionTag(AnkiCards.RECOGNITION))
                .fetchSemanticsNodes()
                .any { node -> node.config.getOrNull(SemanticsProperties.Selected) == true }
        }
        compose.onNodeWithTag(ANKI_SETTINGS_BACK_TAG).performClick()
        compose.tapSection(ShellSection.VOCABULARY)

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(vocabularyRowTag(key)).performClick()
        compose.onNodeWithTag(ANKI_SEND_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        assertEquals(AnkiCards.RECOGNITION, bridge.requests.single().target.cards)
        assertEquals("a send must not change the vocabulary", 1, vocabulary.all().size)
    }

    @Test
    fun apiDisabledHidesEverySendAffordanceAndLeavesSettingsInert() {
        assertAnkiUnavailable(AnkiAvailability.API_DISABLED)
    }

    @Test
    fun notInstalledHidesEverySendAffordanceAndLeavesSettingsInert() {
        assertAnkiUnavailable(AnkiAvailability.NOT_INSTALLED)
    }

    @Test
    fun availableShowsTheSendAffordancesInBothSurfaces() {
        // The third arm of the matrix (issue #344; ticket #353): with AnkiDroid
        // installed and its API on, the reader and the Vocabulary panel both offer
        // the send, and the list says how selection is entered.
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val bridge = FakeAnkiBridge()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary, anki = bridge)) }
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.availabilityReads > 0 }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(READER_BACK_TAG).performClick()

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertIsDisplayed()
        compose.onNodeWithTag(vocabularyRowTag(key)).performClick()
        compose.onNodeWithTag(ANKI_SEND_TAG).assertIsDisplayed()
        compose.onNodeWithText("Deck Lekto::English").assertIsDisplayed()
    }

    @Test
    fun aDeniedPermissionLeavesTheWordSavedAndShowsOneLine() {
        // The failure matrix (issue #344; ticket #353): a denial abandons the send
        // with one line, keeps the word saved, and opens no setup screen.
        val vocabulary = inMemoryVocabulary()
        val bridge = FakeAnkiBridge(result = AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED))
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary, anki = bridge)) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(ANKI_SEND_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        compose.onNodeWithText("AnkiDroid access wasn't allowed.").assertIsDisplayed()
        compose.onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        compose.onNodeWithTag(ANKI_SETTINGS_TITLE_TAG).assertDoesNotExist()
        assertEquals("the word stays saved in Lekto", 1, vocabulary.all().size)
    }

    @Test
    fun aDeniedPermissionStopsTheWholeBatchWithOneLine() {
        // A denial is the batch's condition, not a word's: the batch stops and the
        // sheet says it once instead of naming every word it never tried.
        val vocabulary = inMemoryVocabularyForBulkSend()
        val lantern = WordKey("en", "lantern")
        val bridge = FakeAnkiBridge(result = AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED))
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(lantern)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(vocabularyRowTag(lantern)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        compose.onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()
        compose.onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(ANKI_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(ANKI_RESULT_ABORTED_TAG).assertTextEquals("AnkiDroid access wasn't allowed.")
        compose.onNodeWithText("1 failed").assertIsDisplayed()
        assertEquals("the batch stops at the first refusal", 1, bridge.requests.size)
        assertEquals("a refusal is not a Vault write", 2, vocabulary.all().size)
        assertEquals(
            "AnkiDroid access wasn't allowed.",
            compose.onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )
    }

    @Test
    fun aFailedSendReportsOneLineAndLeavesTheVocabularyAlone() {
        // A provider failure is stated once and never costs the saved word.
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val before = vocabulary.all()
        val bridge = FakeAnkiBridge(result = AnkiSendResult.Failed(AnkiFailure.FAILED))
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(vocabularyRowTag(key)).performClick()
        compose.onNodeWithTag(ANKI_SEND_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        compose.onNodeWithText("Couldn't send to Anki.").assertIsDisplayed()
        assertEquals("a failed send must not change the vocabulary", before, vocabulary.all())
    }

    @Test
    fun theSameWordSentTwiceIsAlreadyThereTheSecondTime() {
        // The duplicate rule through the panel (issue #344): the second send reads
        // "Already in this deck" and there is still one word in Lekto.
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val bridge = FakeAnkiBridge()
        bridge.willAnswer(
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            AnkiSendResult.AlreadyThere,
        )
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(vocabularyRowTag(key)).performClick()
        compose.onNodeWithTag(ANKI_SEND_TAG).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        compose.onNodeWithText("Added to Anki").assertIsDisplayed()

        compose.onNodeWithTag(ANKI_SEND_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 2 }
        compose.onNodeWithText("Already in this deck").assertIsDisplayed()
        assertEquals(1, vocabulary.all().size)
    }

    @Test
    fun aBulkSelectionReportsItsCountsAndLeavesTheVaultAlone() {
        // Added, skipped and failed each have a count, and the failure names its
        // word; the Vault is the same before and after (issue #344; ticket #353).
        val vocabulary = inMemoryVocabularyForThreeWayBulkSend()
        val before = vocabulary.all()
        val bridge = FakeAnkiBridge()
        bridge.willAnswer(
            AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false),
            AnkiSendResult.AlreadyThere,
            AnkiSendResult.Failed(AnkiFailure.FAILED),
        )
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(WordKey("en", "lantern"))).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(vocabularyRowTag(WordKey("en", "lantern"))).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        compose.onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()
        compose.onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(ANKI_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("1 added").assertIsDisplayed()
        compose.onNodeWithText("1 already there").assertIsDisplayed()
        compose.onNodeWithText("1 failed").assertIsDisplayed()
        val refused = bridge.requests.last().entry.surface
        compose.onNodeWithTag(ankiResultFailureTag(0)).assertTextEquals("$refused — Couldn't send to Anki.")
        assertEquals(3, bridge.requests.size)
        assertEquals("a batch is not a Vault write", before, vocabulary.all())
    }

    @Test
    fun aBulkFallbackIsStatedInTheSheetAndAnnouncement() {
        // The context setting with no context is a fact: the sheet and the live
        // region both say how many words used recognition (ticket #353).
        val vocabulary = inMemoryVocabularyForBulkSend()
        val lantern = WordKey("en", "lantern")
        val bridge = FakeAnkiBridge(
            result = AnkiSendResult.Added(recognition = true, context = false, fallbackToRecognition = true),
        )
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(lantern)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(vocabularyRowTag(lantern)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        compose.onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()
        compose.onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(ANKI_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(ANKI_RESULT_FALLBACK_TAG)
            .assertTextEquals("2 words had no context and used recognition cards.")
        assertEquals(
            "2 added, 0 already there, 0 failed, 2 without a context used recognition.",
            compose.onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )
    }

    @Test
    fun sendIsDisabledWhileItsBatchRunsAndASecondTapStartsNothing() {
        // Send (n) keeps its place and greys while the batch is in flight; the
        // second tap neither starts a second batch nor repeats a word.
        val vocabulary = inMemoryVocabularyForBulkSend()
        val lantern = WordKey("en", "lantern")
        val bridge = GatedAnkiBridge()
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(lantern)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(vocabularyRowTag(lantern)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        compose.onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()
        compose.onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }

        compose.onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).assertIsNotEnabled()
        compose.onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        bridge.release()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(ANKI_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("the second tap started nothing", 2, bridge.requests.size)
    }

    @Test
    fun availabilityIsRereadOnResumeSoTheSendActionAppears() {
        // Enabling AnkiDroid's API mid-session must show the affordances without a
        // relaunch (ticket #353).
        val vocabulary = inMemoryVocabulary()
        val bridge = FakeAnkiBridge(availability = AnkiAvailability.NOT_INSTALLED)
        val resumes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary, anki = bridge, onResume = resumes)) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("Saved · Familiar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Saved · Familiar").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().size)

        bridge.availability = AnkiAvailability.AVAILABLE
        resumes.tryEmit(Unit)

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun availabilityDroppingWhileSelectingLeavesSelectionAndHidesTheHint() {
        // Disabling the API mid-session retracts the affordances, and selection
        // cannot outlive the bridge it belongs to (ticket #353).
        val vocabulary = inMemoryVocabularyForBulkSend()
        val lantern = WordKey("en", "lantern")
        val bridge = FakeAnkiBridge()
        val resumes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        compose.setContent {
            App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge, onResume = resumes))
        }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(lantern)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(vocabularyRowTag(lantern)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        compose.onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertIsDisplayed()

        bridge.availability = AnkiAvailability.API_DISABLED
        resumes.tryEmit(Unit)

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(VOCABULARY_SELECTION_BAR_TAG).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertDoesNotExist()
        assertEquals(0, compose.onAllNodesWithTag(VOCABULARY_SEND_SELECTED_TAG).fetchSemanticsNodes().size)
    }

    @Test
    fun aScreenChangeAnnouncesOneSentence() {
        // The app's one live region speaks a move once (issue #339): opening the
        // book is one Push, so it is one sentence naming the book.
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library)) }

        compose.openBook()

        val region = compose.onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode()
        assertEquals("Reading The Lantern Keeper", region.config[AnnouncementMessage])
        assertEquals("one move is one sentence", 1, region.config[AnnouncementCount])
    }

    @Test
    fun twoIdenticalLevelWritesAreAnnouncedTwice() {
        // The acceptance (issue #339): the words are the same both times, so the
        // counter is what makes the second write reach a screen reader.
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary)) }

        compose.openBook()
        compose.tapFirstWord()
        val before = compose.onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementCount]

        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.announcementCount() == before + 1
        }
        assertEquals(
            "Familiar",
            compose.onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )

        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.announcementCount() == before + 2
        }
        assertEquals(
            "Familiar",
            compose.onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )
    }

    @Test
    fun theReaderHasNoScrollEdge() {
        // The reader is paginated, not scrolled, so the rule never appears there
        // (issue #339).
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library)) }

        compose.openBook()
        compose.onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()

        compose.onNodeWithTag(SCROLL_EDGE_TAG).assertDoesNotExist()
    }

    @Test
    fun savingAWordThenFinishingTheBookLeadsToItsWords() {
        // The whole loop (issue #280), on the Android runtime: a word saved while
        // reading remembers the book, the end state reports the book's two
        // numbers, and `See the words` lands on the Vocabulary narrowed to it.
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply {
            import("lantern.epub", byteArrayOf(1))
            readAt("b1", offset = Int.MAX_VALUE)
        }
        compose.setContent { App(environment(library, vocabulary = vocabulary)) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            vocabulary.all().singleOrNull()?.bookIds == listOf("b1")
        }
        compose.onNodeWithTag(LOOKUP_CLOSE_TAG).performClick()

        compose.onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        compose.onNodeWithTag(READER_END_PANEL_TAG).assertIsDisplayed()
        compose.onNodeWithText("1 word from this book").assertIsDisplayed()
        compose.onNodeWithText("0 now known").assertIsDisplayed()

        compose.onNodeWithTag(READER_SEE_WORDS_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(VOCABULARY_TITLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(VOCABULARY_BOOK_CHIP_TAG).assertIsDisplayed()
        compose.onNodeWithTag(vocabularyRowTag(WordKey("en", "on"))).assertIsDisplayed()
    }

    @Test
    fun theMasteryLevelCanBeChangedAfterSaving() {
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary)) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { vocabulary.all().isNotEmpty() }

        compose.onNodeWithTag(masteryTag(MasteryLevel.LEARNED)).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            vocabulary.all().single().mastery == MasteryLevel.LEARNED
        }
        assertEquals("changing the level must not add a second entry", 1, vocabulary.all().size)
        // The footer follows the fact: the new level, not the old one (issue #279).
        compose.onNodeWithText("Saved · Learned").assertIsDisplayed()
    }

    @Test
    fun aWordSavedInAnEarlierSessionIsShownAsSaved() {
        val vault = InMemoryVaultStore()
        val vocabulary = VaultVocabulary(vault, InMemoryTombstoneStore(), deterministicSeams(), DeviceId("device-a"))
        vocabulary.save(VocabularyEntry(WordKey("en", "on"), "On", mastery = MasteryLevel.LEARNED))
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary)) }

        compose.openBook()
        compose.tapFirstWord()

        // The entry survived the restart: the sheet opens on its level.
        compose.onNodeWithText("Saved · Learned").assertIsDisplayed()
        compose.onNodeWithTag(masteryTag(MasteryLevel.LEARNED)).assertIsSelected()
    }

    @Test
    fun savingAnInflectedFormDoesNotCreateASecondEntryForTheLemma() {
        val vocabulary = inMemoryVocabulary()
        // The pack resolves the page's first word to a lemma, so the two pages'
        // spellings collapse onto one key rather than adding a second entry.
        val lemmas = LemmaLookup { surface, _ -> if (surface == "On") "lantern" else null }
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary, lemmas = lemmas)) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { vocabulary.all().isNotEmpty() }
        assertEquals("the save must key on the lemma", "lantern", vocabulary.all().single().key.key)

        // The word panel is open over the page bar; close it before looking the
        // word up again. The page stays where it is: this runtime measures glyphs
        // too narrowly for the page to hit-test a word past the first character,
        // so the cross-page half of this test lives on the desktop lane.
        compose.onNodeWithTag(LOOKUP_CLOSE_TAG).performClick()
        // Let the panel's exit settle before reopening it on the same page.
        compose.mainClock.advanceTimeBy(1_000)
        compose.tapFirstWord()
        // The same lemma again, so its entry updates in place rather than adding a
        // second one.
        compose.onNodeWithText("Saved · Familiar").assertIsDisplayed()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).assertIsSelected()
        assertEquals(1, vocabulary.all().size)
    }

    @Test
    fun aRefusedSaveSaysSoAndNoChipClaimsTheSave() {
        // A full disk refuses the write: the footer must say it failed and the word
        // must stay unsaved, not show a receipt for a record the vault never took
        // (issue #279).
        val files = FlakyVaultFileSystem().apply { failOn = { path -> path.startsWith("vocabulary/") } }
        val vocabulary = VaultVocabulary(
            JsonVaultStore(files),
            InMemoryTombstoneStore(),
            deterministicSeams(),
            DeviceId("device-a"),
        )
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary)) }

        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("Couldn't save").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).assertIsNotSelected()
        assertTrue("the vault refused the write, so no entry may exist", vocabulary.all().isEmpty())
    }

    @Test
    fun theVocabularyListShowsSavedWordsWithTheirDetails() {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(
            VocabularyEntry(
                key = WordKey("en", "lantern"),
                surface = "lantern",
                translation = "lanterne",
                contextSentence = "The lantern burned all night.",
                mastery = MasteryLevel.LEARNED,
            ),
        )
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        compose.tapSection(ShellSection.VOCABULARY)

        compose.onNodeWithText("lantern").assertIsDisplayed()
        compose.onNodeWithText("lanterne").assertIsDisplayed()
        compose.onNodeWithText("The lantern burned all night.").assertIsDisplayed()
        compose.onNodeWithTag(vocabularyMasteryTag(WordKey("en", "lantern")), useUnmergedTree = true)
            .assertTextEquals("Learned")
    }

    @Test
    fun theVocabularyListDerivesItsTranslationFromTheInstalledPack() {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(
            VocabularyEntry(
                key = WordKey("en", "blorple"),
                surface = "blorpled",
                translation = "lanterne",
                mastery = MasteryLevel.LEARNED,
            ),
        )
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    dictionary = installedDictionary(),
                    vocabulary = vocabulary,
                    languageSettings = frenchTranslations(),
                ),
            )
        }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("blorper").fetchSemanticsNodes().isNotEmpty()
        }

        // The pack's gloss for the lemma, not the frozen translation the entry kept.
        compose.onNodeWithText("blorper").assertIsDisplayed()
        compose.onNodeWithText("lanterne").assertDoesNotExist()
    }

    @Test
    fun theVocabularyListFallsBackToTheStoredTranslationWhenThePackDoesNotKnowTheWord() {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(WordKey("en", "lantern"), "lantern", translation = "lanterne"))
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    dictionary = installedDictionary(),
                    vocabulary = vocabulary,
                    languageSettings = frenchTranslations(),
                ),
            )
        }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitForIdle()

        compose.onNodeWithText("lanterne").assertIsDisplayed()
    }

    @Test
    fun theVocabularyListFallsBackToTheStoredTranslationWithNoPackInstalled() {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(WordKey("en", "blorple"), "blorpled", translation = "lanterne"))
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    dictionary = dictionaryServices(),
                    vocabulary = vocabulary,
                    languageSettings = frenchTranslations(),
                ),
            )
        }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitForIdle()

        compose.onNodeWithText("lanterne").assertIsDisplayed()
    }

    @Test
    fun theVocabularyListFallsBackToTheStoredTranslationWhenNoTranslationLanguageIsChosen() {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(WordKey("en", "blorple"), "blorpled", translation = "lanterne"))
        compose.setContent {
            App(environment(InMemoryLibrary(), dictionary = installedDictionary(), vocabulary = vocabulary))
        }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitForIdle()

        compose.onNodeWithText("lanterne").assertIsDisplayed()
    }

    @Test
    fun theVocabularySearchesThePackDerivedTranslation() {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(
            VocabularyEntry(WordKey("en", "blorple"), "blorpled", translation = "lanterne"),
        )
        vocabulary.save(VocabularyEntry(WordKey("en", "harbour"), "harbour", translation = "port"))
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    dictionary = installedDictionary(),
                    vocabulary = vocabulary,
                    languageSettings = frenchTranslations(),
                ),
            )
        }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("blorper").fetchSemanticsNodes().isNotEmpty()
        }

        // The row searches what it shows: the derived gloss, not the frozen one.
        compose.onNodeWithTag(VOCABULARY_SEARCH_TAG).performTextInput("blorper")

        compose.onNodeWithText("blorpled").assertIsDisplayed()
        compose.onNodeWithText("harbour").assertDoesNotExist()
    }

    @Test
    fun theVocabularyCanBeSearched() {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(WordKey("en", "lantern"), "lantern", mastery = MasteryLevel.LEARNED))
        vocabulary.save(VocabularyEntry(WordKey("en", "harbour"), "harbour", mastery = MasteryLevel.RECOGNIZED))
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.onNodeWithText("lantern").assertIsDisplayed()
        compose.onNodeWithText("harbour").assertIsDisplayed()

        compose.onNodeWithTag(VOCABULARY_SEARCH_TAG).performTextInput("har")

        compose.onNodeWithText("harbour").assertIsDisplayed()
        compose.onNodeWithText("lantern").assertDoesNotExist()
    }

    @Test
    fun theVocabularyCanBeFilteredByMastery() {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(WordKey("en", "lantern"), "lantern", mastery = MasteryLevel.LEARNED))
        vocabulary.save(VocabularyEntry(WordKey("en", "harbour"), "harbour", mastery = MasteryLevel.RECOGNIZED))
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.onNodeWithText("lantern").assertIsDisplayed()
        compose.onNodeWithText("harbour").assertIsDisplayed()

        compose.onNodeWithTag(vocabularyFilterTag(MasteryLevel.LEARNED)).performScrollTo().performClick()

        compose.onNodeWithText("lantern").assertIsDisplayed()
        compose.onNodeWithText("harbour").assertDoesNotExist()
    }

    @Test
    fun changingALevelFromTheVocabularyListWritesItToTheVaultOnAndroid() {
        // The same action on the touch runtime (issue #178): a tap on the row
        // raises the level sheet, and one chip is the write.
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.onNodeWithTag(vocabularyRowTag(key)).performClick()
        compose.onNodeWithTag(VOCABULARY_LEVEL_SHEET_TAG).assertIsDisplayed()
        compose.onNodeWithTag(vocabularyLevelTag(MasteryLevel.KNOWN)).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            vocabulary.all().single().mastery == MasteryLevel.KNOWN
        }
        assertEquals("changing the level must not add a second entry", 1, vocabulary.all().size)
        compose.onNodeWithTag(vocabularyMasteryTag(key), useUnmergedTree = true).assertTextEquals("Known")
        compose.onNodeWithTag(vocabularyLevelTag(MasteryLevel.KNOWN)).assertIsSelected()
    }

    @Test
    fun aLevelOutsideTheActiveFilterLeavesTheListAndKeepsTheSheetOpenOnAndroid() {
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", mastery = MasteryLevel.UNKNOWN))
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        compose.tapSection(ShellSection.VOCABULARY)
        compose.onNodeWithTag(vocabularyFilterTag(MasteryLevel.UNKNOWN)).performScrollTo().performClick()
        compose.onNodeWithTag(vocabularyRowTag(key)).performClick()
        compose.onNodeWithTag(vocabularyLevelTag(MasteryLevel.KNOWN)).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag(VOCABULARY_LEVEL_SHEET_TAG).assertIsDisplayed()
        compose.onNodeWithTag(vocabularyLevelTag(MasteryLevel.KNOWN)).assertIsSelected()
    }

    @Test
    fun anEmptyVocabularyShowsTheInstructionalEmptyState() {
        compose.setContent { App(environment(InMemoryLibrary(), vocabulary = inMemoryVocabulary())) }

        compose.tapSection(ShellSection.VOCABULARY)

        compose.onNodeWithText("No words saved yet", substring = true).assertIsDisplayed()
    }

    @Test
    fun deletingAWordDropsItFromTheReader() {
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary)) }

        // Save the first word at a level, then find it in the list.
        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { vocabulary.all().isNotEmpty() }
        val saved = vocabulary.all().single()

        compose.leaveReader()
        compose.tapSection(ShellSection.VOCABULARY)
        // The delete is a row gesture behind a confirmation now (issue #212): a
        // swipe uncovers the trash, and only the dialog's own action removes the
        // word.
        compose.onNodeWithTag(vocabularyRowTag(saved.key)).performScrollTo().performTouchInput { swipeLeft() }
        compose.onNodeWithTag(CONFIRM_DIALOG_CONFIRM_TAG).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { vocabulary.all().isEmpty() }
        // The list recomposes after the write; wait for the empty state before asserting.
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("No words saved yet", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("No words saved yet", substring = true).assertIsDisplayed()

        // Reopening the book, the word is unsaved again — the reader's colour
        // dropped with the entry, so list and text agree.
        compose.tapSection(ShellSection.LIBRARY)
        compose.openBook()
        compose.tapFirstWord()

        compose.onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        assertTrue(
            "the level is the save; no Save word survives",
            compose.onAllNodesWithText("Save").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun theIndexReachesAttributionAndAboutInOneTap() {
        var opened: String? = null
        compose.setContent { App(environment(InMemoryLibrary(), openUrl = { url -> opened = url })) }

        compose.tapSection(ShellSection.SETTINGS)
        compose.onNodeWithTag(ATTRIBUTION_LINK_TAG).performScrollTo().performClick()
        compose.onNodeWithText("Dictionary data is derived from Wiktionary contributors", substring = true)
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(ATTRIBUTION_BACK_TAG).performClick()

        // The About row names the version, and its source opens where the platform
        // sends a link (issue #214).
        compose.onNodeWithTag(ABOUT_LINK_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(ABOUT_VERSION_TAG).assertTextEquals("Version $APP_VERSION")
        compose.onNodeWithTag(ABOUT_SOURCE_TAG).performScrollTo().performClick()

        assertEquals(LEKTO_SOURCE_URL, opened)
    }

    @Test
    fun theOfflineModelScreenOpensFromTheTranslationSettings() {
        compose.setContent { App(environment(InMemoryLibrary(), offlineTranslation = offlineTranslationServices())) }

        compose.tapSection(ShellSection.SETTINGS)
        compose.onNodeWithTag(TRANSLATION_LINK_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).performScrollTo().performClick()

        compose.onNodeWithTag(TRANSLATION_MODEL_TITLE_TAG).assertIsDisplayed()
    }

    @Test
    fun reachesTheLanguagesSurfaceFromSettings() {
        compose.setContent { App(environment(InMemoryLibrary(), languages = languageCatalog())) }

        compose.openLanguages()

        compose.onNodeWithText("English").assertIsDisplayed()
    }

    @Test
    fun theAppLanguageOffersTheLanguagesTheAppShips() {
        compose.setContent { App(environment(InMemoryLibrary(), languageSettings = InMemoryLanguageSettingsStore())) }

        compose.openAppLanguage()

        compose.onNodeWithTag(appLanguageOptionTag("en")).assertIsDisplayed()
        compose.onNodeWithTag(appLanguageOptionTag("fr")).assertIsDisplayed()
        // A language the app does not ship is never offered.
        compose.onNodeWithTag(appLanguageOptionTag("es")).assertDoesNotExist()
    }

    @Test
    fun choosingAnAppLanguageInSettingsStoresIt() {
        val settings = InMemoryLanguageSettingsStore()
        compose.setContent { App(environment(InMemoryLibrary(), languageSettings = settings)) }

        compose.openAppLanguage()
        compose.onNodeWithTag(appLanguageOptionTag("fr")).performClick()

        assertEquals("fr", settings.load().appLanguage)
        // The whole interface follows the choice without a relaunch (ADR-0034), and
        // the index names it under **App language** once back on the list.
        compose.onNodeWithTag(APP_LANGUAGE_BACK_TAG).performClick()
        compose.onNodeWithTag(SETTINGS_TITLE_TAG).assertIsDisplayed()
        compose.onNodeWithText("français").assertIsDisplayed()
    }

    @Test
    fun theFirstLaunchDefaultsTheAppLanguageToTheDeviceLanguage() {
        val settings = InMemoryLanguageSettingsStore()
        compose.setContent {
            App(environment(InMemoryLibrary(), languageSettings = settings, systemLanguage = "fr"))
        }

        // The default lands with no question and no surface opened.
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { settings.load().appLanguage != null }
        assertEquals("fr", settings.load().appLanguage)
    }

    @Test
    fun theFirstLaunchDefaultsTheAppLanguageToEnglishWhenTheAppDoesNotShipTheDeviceLanguage() {
        val settings = InMemoryLanguageSettingsStore()
        compose.setContent {
            App(environment(InMemoryLibrary(), languageSettings = settings, systemLanguage = "de"))
        }

        compose.waitForIdle()

        assertEquals("en", settings.load().appLanguage)
    }

    @Test
    fun theLanguagesSurfaceOffersOnlyThePublishedTranslationLanguages() {
        compose.setContent { App(environment(InMemoryLibrary(), languages = translationCatalog())) }

        compose.openLanguages()
        compose.onNodeWithTag(TRANSLATION_LANGUAGE_PICKER_TAG).performClick()

        compose.onNodeWithTag(translationLanguageOptionTag("fr")).assertIsDisplayed()
        compose.onNodeWithTag(translationLanguageOptionTag("es")).assertIsDisplayed()
        // English is a Reading language, not one the packs translate into.
        compose.onNodeWithTag(translationLanguageOptionTag("en")).assertDoesNotExist()
    }

    @Test
    fun choosingATranslationLanguageOnTheLanguagesSurfaceStoresIt() {
        val settings = InMemoryLanguageSettingsStore()
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    languages = translationCatalog(),
                    languageSettings = settings,
                ),
            )
        }

        compose.openLanguages()
        compose.onNodeWithTag(TRANSLATION_LANGUAGE_PICKER_TAG).performClick()
        compose.onNodeWithTag(translationLanguageOptionTag("es")).performClick()

        assertEquals("es", settings.load().translationLanguage)
        // The surface shows the choice without a relaunch.
        compose.onNodeWithText("Spanish").assertIsDisplayed()
    }

    @Test
    fun theFirstLaunchDefaultsTheTranslationLanguageToTheDeviceLanguage() {
        val settings = InMemoryLanguageSettingsStore()
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    languages = translationCatalog(),
                    languageSettings = settings,
                    systemLanguage = "fr",
                ),
            )
        }

        compose.openLanguages()

        // The default lands once the manifest is read; no question is asked.
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { settings.load().translationLanguage != null }
        assertEquals("fr", settings.load().translationLanguage)
    }

    @Test
    fun anEnglishDeviceKeepsEnglishForTheInterfaceButTheReaderChoosesTheTranslationLanguage() {
        // The bug this fixes: an English interface must not force English translations.
        val settings = InMemoryLanguageSettingsStore()
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    languages = translationCatalog(),
                    languageSettings = settings,
                    systemLanguage = "en",
                ),
            )
        }

        compose.openLanguages()
        compose.onNodeWithTag(TRANSLATION_LANGUAGE_PICKER_TAG).performClick()
        compose.onNodeWithTag(translationLanguageOptionTag("fr")).performClick()

        assertEquals("en", settings.load().appLanguage)
        assertEquals("fr", settings.load().translationLanguage)
    }

    @Test
    fun reloadingTheLanguageListRefetchesItWhenNoneIsCached() {
        // The first open finds no cache and the fetch fails: the roster with
        // `List not loaded`, not an empty page (issue #298).
        // The fetch is held in flight for a moment, the way a loaded machine holds
        // it, because that is where CI lost this test: the surface renders its empty
        // state at once, so a tap on **Reload list** asked for before the first
        // fetch lands is a dropped tap — the action is disabled while a fetch runs —
        // and the failure is never retried. Waiting for the failure first is the
        // fix, and the held fetch makes that wait load-bearing here too.
        val catalog = InMemoryLanguageCatalog().apply { failure = IOException("offline") }
        catalog.whileInFlight = { if (catalog.reloads == 1) Thread.sleep(FIRST_FETCH_MILLIS) }
        compose.setContent { App(environment(InMemoryLibrary(), languages = catalog)) }

        compose.openLanguages()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("offline").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("English").assertIsDisplayed()
        compose.onNodeWithTag(languageListNotLoadedTag("en")).assertTextEquals("List not loaded.")

        catalog.failure = null
        catalog.onReload = LanguageCatalogState.Available(listOf(testOfferedLanguage("en")))
        compose.onNodeWithTag(LANGUAGES_RELOAD_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("List not loaded.", substring = true).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText("English").assertIsDisplayed()
        compose.onNodeWithTag(languageListNotLoadedTag("en")).assertDoesNotExist()
    }

    @Test
    fun settingAReaderLevelOnTheLanguagesSurfaceStoresIt() {
        val levels = InMemoryReaderLevels()
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    languages = languageCatalog(),
                    vocabulary = inMemoryVocabulary(),
                    readerLevels = levels,
                ),
            )
        }

        compose.openLanguages()
        compose.onNodeWithTag(languageLevelPickerTag("en")).performClick()
        compose.onNodeWithTag(languageLevelOptionTag("en", CefrLevel.B1)).performClick()

        assertEquals(CefrLevel.B1, levels.levelFor("en"))
    }

    @Test
    fun clearingAReaderLevelOnTheLanguagesSurfaceDeletesIt() {
        val levels = InMemoryReaderLevels(mapOf("en" to CefrLevel.B2))
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    languages = languageCatalog(),
                    vocabulary = inMemoryVocabulary(),
                    readerLevels = levels,
                ),
            )
        }

        compose.openLanguages()
        compose.onNodeWithText("B2").assertIsDisplayed()
        compose.onNodeWithTag(languageLevelPickerTag("en")).performClick()
        compose.onNodeWithTag(languageLevelClearTag("en")).performClick()

        assertNull(levels.levelFor("en"))
    }

    @Test
    fun downloadingDifficultyOnTheLanguagesSurfaceMarksItInstalled() {
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    languages = difficultyCatalog(),
                    vocabulary = inMemoryVocabulary(),
                    readerLevels = InMemoryReaderLevels(),
                    difficulty = difficultyServices(),
                ),
            )
        }

        compose.openLanguages()
        // The manifest publishes a table for English, so the surface offers its download.
        compose.onNodeWithTag(languageDifficultyDownloadTag("en")).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("Download again").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("is installed", substring = true).assertIsDisplayed()
    }

    @Test
    fun aManifestThatLeavesOneLanguageOpensOnItsPage() {
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideSamples(),
                    guide = InMemoryGuideProgressStore(),
                    languages = InMemoryLanguageCatalog(
                        LanguageCatalogState.Available(listOf(testOfferedLanguage("en"))),
                    ),
                ),
            )
        }

        compose.onNodeWithText("Lekto rethinks the way you discover a new language").assertIsDisplayed()
        compose.onNodeWithText("Reading in English").assertDoesNotExist()
        compose.onNodeWithTag(GUIDE_LANGUAGE_LIST_TAG).assertDoesNotExist()
    }

    @Test
    fun aFreshInstallOpensOnTheGuideBeforeTheShell() {
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideSamples(),
                    guide = InMemoryGuideProgressStore(),
                ),
            )
        }

        compose.onNodeWithText("Which language would you like to read first?").assertIsDisplayed()
        compose.onNodeWithTag(GUIDE_SKIP_TAG).assertIsDisplayed()
        compose.onNodeWithTag(LIBRARY_TITLE_TAG).assertDoesNotExist()
    }

    @Test
    fun theGuidesSpeakerPronouncesTheDemonstratedWord() {
        val pronouncer = FakePronouncer()
        // Robolectric's text hit-testing only reaches the first word of a line, so
        // this lane's sample leads with the demonstrated word; the desktop lane
        // proves a tap on a word further along the paragraph.
        val sample = guideSample().let { fixture ->
            fixture.copy(
                paragraphs = listOf("fisherman rowed the boat"),
                colourMaps = CefrLevel.entries.associateWith {
                    mapOf("fisherman" to MasteryLevel.UNKNOWN)
                },
            )
        }
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideSamples(sample),
                    guide = InMemoryGuideProgressStore(),
                    pronouncer = pronouncer,
                ),
            )
        }

        compose.onNodeWithTag(guideLanguageRowTag("en")).performClick()
        compose.onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        compose.onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        compose.onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        compose.onNodeWithText("Tap a word: discover its meaning").assertIsDisplayed()
        compose.tapAGuideWord()
        compose.onNodeWithTag(PRONOUNCE_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { pronouncer.utterances.isNotEmpty() }
        val (text, language) = pronouncer.utterances.single()
        assertEquals("fisherman", text)
        assertEquals("en", language)
    }

    @Test
    fun theGuidesSpeakerPronouncesTheWordThatWasTapped() {
        val pronouncer = FakePronouncer()
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideSamples(calmFirstGuideSample()),
                    guide = InMemoryGuideProgressStore(),
                    pronouncer = pronouncer,
                ),
            )
        }

        compose.onNodeWithTag(guideLanguageRowTag("en")).performClick()
        compose.onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        compose.onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        compose.onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        compose.tapAGuideWord()
        compose.onNodeWithText("→ calme", substring = true).assertExists()
        compose.onNodeWithTag(PRONOUNCE_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { pronouncer.utterances.isNotEmpty() }
        assertEquals(
            "the sheet speaks the word it shows, never the demonstrated one",
            listOf("calm" to "en"),
            pronouncer.utterances,
        )
    }

    @Test
    fun savingAnotherWordWritesThatWordToTheVocabulary() {
        val vocabulary = inMemoryVocabulary()
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideSamples(calmFirstGuideSample()),
                    guide = InMemoryGuideProgressStore(),
                    vocabulary = vocabulary,
                    readerLevels = InMemoryReaderLevels(),
                ),
            )
        }

        compose.onNodeWithTag(guideLanguageRowTag("en")).performClick()
        compose.onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        compose.onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        compose.onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        compose.tapAGuideWord()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            vocabulary.entryFor(WordKey("en", "calm")) != null
        }
        assertEquals(MasteryLevel.FAMILIAR, vocabulary.entryFor(WordKey("en", "calm"))?.mastery)
        assertNull(
            "the demonstrated word was never tapped, so it was never saved",
            vocabulary.entryFor(WordKey("en", "fisherman")),
        )
        compose.onNodeWithText("Saved · Familiar").assertIsDisplayed()

        compose.onNodeWithTag(masteryTag(MasteryLevel.LEARNED)).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            vocabulary.entryFor(WordKey("en", "calm"))?.mastery == MasteryLevel.LEARNED
        }
        assertEquals("a level change follows the word the sheet shows", 1, vocabulary.all().size)
        compose.onNodeWithText("Saved · Learned").assertIsDisplayed()
    }

    @Test
    fun aReaderWhoSawTheGuideOpensOnTheShell() {
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideSamples(),
                    guide = InMemoryGuideProgressStore(GuideProgress.SEEN),
                ),
            )
        }

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(LIBRARY_TITLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Which language would you like to read first?").assertDoesNotExist()
    }

    @Test
    fun aCorruptGuideDocumentReadsAsNotSeen() {
        val files = InMemoryVaultFileSystem()
        files.writeAtomically(JsonGuideProgressStore.PATH, "not json at all".encodeToByteArray())

        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideSamples(),
                    guide = JsonGuideProgressStore(files),
                ),
            )
        }

        compose.onNodeWithText("Which language would you like to read first?").assertIsDisplayed()
    }

    @Test
    fun aVaultWithABookDoesNotOpenTheGuide() {
        val library = InMemoryLibrary().apply { import("book.txt", ByteArray(0), onProgress = {}) }

        compose.setContent {
            App(
                environment(
                    library,
                    samples = guideSamples(),
                    guide = InMemoryGuideProgressStore(),
                ),
            )
        }

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(LIBRARY_TITLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Which language would you like to read first?").assertDoesNotExist()
    }

    @Test
    fun skipLeavesTheGuideForTheShelf() {
        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideSamples(),
                    guide = InMemoryGuideProgressStore(),
                ),
            )
        }

        compose.onNodeWithTag(GUIDE_SKIP_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(LIBRARY_TITLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Which language would you like to read first?").assertDoesNotExist()
    }

    @Test
    fun theSettingsRowReopensTheGuideAtTheQuestion() {
        val library = InMemoryLibrary().apply { import("book.txt", ByteArray(0), onProgress = {}) }

        compose.setContent { App(environment(library, samples = guideSamples())) }

        compose.tapSection(ShellSection.SETTINGS)
        compose.onNodeWithTag(GUIDE_LINK_TAG).performScrollTo().performClick()

        compose.onNodeWithText("Which language would you like to read first?").assertIsDisplayed()

        compose.onNodeWithTag(guideLanguageRowTag("en")).performClick()
        compose.onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()

        compose.onNodeWithText("Lekto rethinks the way you discover a new language").assertIsDisplayed()
    }

    @Test
    fun aRelaunchMidGuideOpensOnTheQuestion() {
        // The language answer materialised a sample, but no progress document was
        // completed: the guide records completion only, so the relaunch starts over.
        val samples = guideSamples().apply { materialise("en") }

        compose.setContent {
            App(environment(InMemoryLibrary(), samples = samples, guide = InMemoryGuideProgressStore()))
        }

        compose.onNodeWithText("Which language would you like to read first?").assertIsDisplayed()
    }

    @Test
    fun aReplayReplacesTheSampleWithTheAnsweredLanguage() {
        val samples = SampleLibrary(
            catalogue = SampleCatalogContent(
                listOf(guideSample("en"), guideSample("fr").copy(title = "Échantillon français")),
            ),
            derived = DerivedAssetStore(InMemoryVaultFileSystem()),
            dismissed = InMemorySampleDismissedStore(),
        )
        samples.materialise("en")

        compose.setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = samples,
                    guide = InMemoryGuideProgressStore(GuideProgress.SEEN),
                ),
            )
        }

        compose.tapSection(ShellSection.SETTINGS)
        compose.onNodeWithTag(GUIDE_LINK_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(guideLanguageRowTag("fr")).performScrollTo().performClick()
        compose.onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            samples.row()?.book?.language == "fr"
        }
        compose.onNodeWithTag(GUIDE_SKIP_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("Échantillon français").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Échantillon français").assertIsDisplayed()
    }

    @Test
    fun theLanguageAnswerInstallsBothArtefactsAndTheLanguagesSurfaceShowsThem() {
        val rig = guideDownloadRig()

        compose.setContent { App(rig.environment) }

        // The selection starts the background download on screen 1, before Continue.
        compose.onNodeWithTag(guideLanguageRowTag("en")).performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("Table and dictionary · English").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("Installed").fetchSemanticsNodes().isNotEmpty()
        }

        assertTrue("the difficulty table was installed", rig.tables.downloads > 0)
        assertTrue(
            "the reader's own en→fr pack was installed",
            rig.packs.lastUrl.orEmpty().contains("en-fr"),
        )

        compose.onNodeWithTag(GUIDE_SKIP_TAG).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(LIBRARY_TITLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.openLanguages()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("Word difficulty is installed.").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Word difficulty is installed.").assertIsDisplayed()
        compose.onNodeWithText("Offline dictionary is installed.", substring = true).assertIsDisplayed()
    }

    @Test
    fun aFailedGuideDownloadSaysSoAndRetries() {
        val rig = guideDownloadRig(failingTable = true)

        compose.setContent { App(rig.environment) }

        compose.onNodeWithTag(guideLanguageRowTag("en")).performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("The download did not finish. Check your connection.")
                .fetchSemanticsNodes().isNotEmpty()
        }

        rig.tables.failure = null
        compose.onNodeWithTag(GUIDE_DOWNLOAD_RETRY_TAG).performClick()

        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("Installed").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun theShelfAfterTheGuideCarriesNoDownloadLine() {
        // The owner's final directive: the download's home is the guide's language
        // question, where it starts and can be stopped. The shelf the guide hands
        // over to says nothing about it, and the sample's own row is answer enough.
        val rig = guideDownloadRig()

        compose.setContent { App(rig.environment) }

        compose.onNodeWithTag(guideLanguageRowTag("en")).performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("Installed").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        compose.onNodeWithTag(GUIDE_SKIP_TAG).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("A Guide Sample").fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText("A Guide Sample").assertIsDisplayed()
        compose.onNodeWithTag(GUIDE_DOWNLOAD_TAG).assertDoesNotExist()
    }

    /** Taps one of the shell's four sections: the bar on a phone, the column on desktop (issue #185). */
    private fun ComposeTestRule.tapSection(section: ShellSection) {
        onNodeWithTag(shellSectionTag(section)).performClick()
    }

    /** Leaves the reader for the shelf through its own back control, an icon in its band (issue #185). */
    private fun ComposeTestRule.leaveReader() {
        onNodeWithTag(READER_BACK_TAG).performClick()
    }

    /**
     * Reaches the **Languages** surface: an entry inside Settings now that the
     * shell owns the sections, so the way in is Settings and its doorway
     * (ADR-0034, issue #185).
     */
    private fun ComposeTestRule.openLanguages() {
        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(LANGUAGES_LINK_TAG).performScrollTo().performClick()
    }

    /** Reaches the **App language** screen from Settings and its row (issue #214). */
    private fun ComposeTestRule.openAppLanguage() {
        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(APP_LANGUAGE_LINK_TAG).performScrollTo().performClick()
    }

    /**
     * Waits until the bridge's availability read has reached the **Anki** row
     * (ticket #352): the read runs on the injected dispatcher, so the row is
     * inert for the first frames even when a driver is wired.
     */
    private fun ComposeTestRule.awaitAnkiRowEnabled() {
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            runCatching { onNodeWithTag(ANKI_LINK_TAG).assertIsEnabled() }.isSuccess
        }
    }

    /**
     * Asserts the whole availability matrix for one unavailable state (issue #344;
     * ticket #353): no send in the reader, no send in the Vocabulary panel, no
     * hint, no selection entry point, and a Settings row that is visible but has no
     * press at all.
     */
    private fun assertAnkiUnavailable(availability: AnkiAvailability) {
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val bridge = FakeAnkiBridge(availability = availability)
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        compose.setContent { App(environment(library, vocabulary = vocabulary, anki = bridge)) }
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.availabilityReads > 0 }

        assertNoReaderSend(availability)
        assertNoVocabularySend(key, availability)
        compose.tapSection(ShellSection.SETTINGS)
        compose.onNodeWithTag(ANKI_LINK_TAG).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithTag(ANKI_SETTINGS_TITLE_TAG).assertDoesNotExist()
    }

    /** The reader's saved word offers no send with [availability] (ticket #353). */
    private fun assertNoReaderSend(availability: AnkiAvailability) {
        compose.openBook()
        compose.tapFirstWord()
        compose.onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithText("Saved · Familiar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Saved · Familiar").assertIsDisplayed()
        assertEquals(
            "the reader hides the send with $availability",
            0,
            compose.onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().size,
        )
        compose.onNodeWithTag(READER_BACK_TAG).performClick()
    }

    /** The Vocabulary list offers no send, hint or selection with [availability] (ticket #353). */
    private fun assertNoVocabularySend(key: WordKey, availability: AnkiAvailability) {
        compose.tapSection(ShellSection.VOCABULARY)
        compose.waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            compose.onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertDoesNotExist()
        compose.onNodeWithTag(vocabularyRowTag(key)).performClick()
        compose.onNodeWithTag(VOCABULARY_LEVEL_SHEET_TAG).assertIsDisplayed()
        assertEquals(
            "the Vocabulary panel hides the send with $availability",
            0,
            compose.onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().size,
        )
        compose.onNodeWithTag(VOCABULARY_LEVEL_CLOSE_TAG).performClick()
        compose.onNodeWithTag(vocabularyRowTag(key)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        compose.onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
    }

    /** Reaches the **LLM provider** screen from Settings and its doorway (issue #213). */
    private fun ComposeTestRule.openProvider() {
        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(TRANSLATION_LINK_TAG).performScrollTo().performClick()
        onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).performScrollTo().performClick()
    }

    /** Reaches the **Vault and sync** screen from Settings and its doorway (issue #213). */
    private fun ComposeTestRule.openVault() {
        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(VAULT_LINK_TAG).performScrollTo().performClick()
    }
}

/** The two fakes and the environment a guide-download test drives, over one shared derived store. */
private class GuideDownloadRig(
    val environment: AppEnvironment,
    val tables: FakeDifficultyFiles,
    val packs: FakeDictionaryPackFiles,
)

/**
 * A first launch whose manifest offers English and French, with English publishing
 * a difficulty table and two packs (Spanish first, French second) and the device's
 * language French: the guide must follow the reader's language, not the manifest's
 * order. [failingTable] makes the first table download fail, for the retry.
 */
private fun guideDownloadRig(failingTable: Boolean = false): GuideDownloadRig {
    val derived = DerivedAssetStore(InMemoryVaultFileSystem())
    val tables = FakeDifficultyFiles(derived, "en").apply {
        if (failingTable) failure = IllegalStateException("offline")
    }
    val packs = FakeDictionaryPackFiles(derived, "en", "fr")
    val catalog = InMemoryLanguageCatalog(
        LanguageCatalogState.Available(
            listOf(
                testOfferedLanguage(
                    "en",
                    difficulty = testOfferedArtifact("lekto-difficulty-en.sqlite.gz", sizeBytes = 12_000_000),
                    dictionaries = listOf(
                        testOfferedDictionary("es", "lekto-dictionary-en-es.sqlite.gz", sizeBytes = 1_000_000),
                        testOfferedDictionary("fr", "lekto-dictionary-en-fr.sqlite.gz", sizeBytes = 24_000_000),
                    ),
                ),
                testOfferedLanguage("fr"),
            ),
        ),
    )
    val environment = environment(
        InMemoryLibrary(),
        samples = guideSamples(),
        guide = InMemoryGuideProgressStore(),
        languages = catalog,
        difficulty = DifficultyServices { language ->
            ArtifactInstaller(derived, tables, DifficultyFormat(tables, language))
        },
        dictionary = DictionaryServices { reading, translation ->
            ArtifactInstaller(derived, packs, DictionaryPackFormat(packs, reading, translation))
        },
        languageSettings = InMemoryLanguageSettingsStore(LanguageSettings(appLanguage = "en")),
        systemLanguage = "fr",
    )
    return GuideDownloadRig(environment, tables, packs)
}

/** The one sample every guide test materialises, so the first launch has a language to answer. */
private fun guideSamples(sample: Sample = guideSample()): SampleLibrary = SampleLibrary(
    catalogue = SampleCatalogContent(listOf(sample)),
    derived = DerivedAssetStore(InMemoryVaultFileSystem()),
    dismissed = InMemorySampleDismissedStore(),
)

/**
 * The guide's fixture with the tapped word leading the line (Robolectric's text
 * reach stops at a line's first word), while "fisherman" stays the demonstrated
 * note the tap must never speak or save.
 */
private fun calmFirstGuideSample(): Sample = guideSample().let { fixture ->
    fixture.copy(
        paragraphs = listOf("calm old fisherman rowed the boat"),
        colourMaps = CefrLevel.entries.associateWith {
            mapOf(
                "calm" to MasteryLevel.FAMILIAR,
                "old" to MasteryLevel.RECOGNIZED,
                "fisherman" to MasteryLevel.UNKNOWN,
                "row" to MasteryLevel.LEARNED,
            )
        },
    )
}

/** An **in-memory catalog** offering English, so the Languages surface lists something. */
private fun languageCatalog(): LanguageCatalog =
    InMemoryLanguageCatalog(LanguageCatalogState.Available(listOf(testOfferedLanguage("en"))))

/** A catalog whose English entry publishes a **Difficulty table**, so its download is offered. */
private fun difficultyCatalog(): LanguageCatalog = InMemoryLanguageCatalog(
    LanguageCatalogState.Available(
        listOf(testOfferedLanguage("en", difficulty = testOfferedArtifact("lekto-difficulty-en.sqlite.gz"))),
    ),
)

/** A catalog whose English entry publishes an English → French **Dictionary pack**, so its download is offered. */
private fun dictionaryCatalog(): LanguageCatalog = InMemoryLanguageCatalog(
    LanguageCatalogState.Available(
        listOf(
            testOfferedLanguage(
                "en",
                dictionaries = listOf(
                    testOfferedDictionary("fr", "lekto-dictionary-en-fr.sqlite.gz"),
                ),
            ),
        ),
    ),
)

/** A catalog whose English entry publishes French and Spanish packs, so both are offered as translation languages. */
private fun translationCatalog(): LanguageCatalog = InMemoryLanguageCatalog(
    LanguageCatalogState.Available(
        listOf(
            testOfferedLanguage(
                "en",
                dictionaries = listOf(
                    testOfferedDictionary("fr", "lekto-dictionary-en-fr.sqlite.gz"),
                    testOfferedDictionary("es", "lekto-dictionary-en-es.sqlite.gz"),
                ),
            ),
        ),
    ),
)

/** Language settings with French translations, as a reader who reads English books and wants French. */
private fun frenchTranslations(): LanguageSettingsStore =
    InMemoryLanguageSettingsStore(LanguageSettings(translationLanguage = "fr"))

/** A **Difficulty table** bundle over the in-memory fakes, so a download needs no network. */
private fun difficultyServices(): DifficultyServices {
    val derived = DerivedAssetStore(InMemoryVaultFileSystem())
    val files = FakeDifficultyFiles(derived)
    return DifficultyServices { language ->
        ArtifactInstaller(
            derived,
            files,
            DifficultyFormat(files, language),
        )
    }
}

@Suppress("LongParameterList") // The environment's inputs are independent; a bundle would only hide that.
internal fun environment(
    library: BookLibrary,
    samples: SampleLibrary? = null,
    catalogue: List<CatalogueEntry> = emptyList(),
    bookDownloader: BookDownloader? = null,
    catalogueCovers: CatalogueCoverLoader? = null,
    guide: GuideProgressStore = InMemoryGuideProgressStore(GuideProgress.SEEN),
    pickFile: (suspend () -> PickedFile?)? = null,
    dictionary: DictionaryServices? = null,
    languages: LanguageCatalog? = null,
    difficulty: DifficultyServices? = null,
    pronouncer: Pronouncer? = null,
    openUrl: (String) -> Unit = {},
    vaultTransfer: VaultTransfer? = null,
    vocabulary: Vocabulary? = null,
    readerLevels: ReaderLevels? = null,
    languageSettings: LanguageSettingsStore? = null,
    systemLanguage: String? = null,
    readingPreferences: ReadingPreferencesStore? = null,
    appTheme: AppThemeStore? = null,
    lemmas: LemmaLookup = LemmaLookup.None,
    secrets: SecretStore? = null,
    llm: LlmServices? = null,
    offlineTranslation: OfflineTranslationServices? = null,
    sync: SyncServices? = null,
    anki: AnkiBridge? = null,
    ankiSettings: AnkiSettingsStore? = null,
    onResume: Flow<Unit> = emptyFlow(),
) = AppEnvironment(
    segmenter = WhitespaceTextSegmenter(),
    library = library,
    samples = samples,
    catalogue = catalogue,
    bookDownloader = bookDownloader,
    catalogueCovers = catalogueCovers,
    guide = guide,
    mastery = MasteryLookup.AllKnown,
    lemmas = lemmas,
    vocabulary = vocabulary,
    readerLevels = readerLevels,
    languageSettings = languageSettings,
    systemLanguage = systemLanguage,
    readingPreferences = readingPreferences,
    appTheme = appTheme,
    pickFile = pickFile,
    dictionary = dictionary,
    languages = languages,
    difficulty = difficulty,
    pronouncer = pronouncer,
    openUrl = openUrl,
    vaultTransfer = vaultTransfer,
    secrets = secrets,
    llm = llm,
    offlineTranslation = offlineTranslation,
    sync = sync,
    anki = anki,
    ankiSettings = ankiSettings,
    onResume = onResume,
)

/** An **Offline translator** wiring whose model screen a settings flow can open (issue #370). */
private fun offlineTranslationServices(): OfflineTranslationServices {
    val derived = DerivedAssetStore(InMemoryVaultFileSystem())
    return OfflineTranslationServices(
        models = OfflineModelInstaller(models = derived, downloader = FakeOfflineModelDownloader(derived)),
        engineSettings = JsonTranslationEngineStore(InMemoryVaultFileSystem()),
    )
}

/** A vocabulary with two words ready for a bulk send (ticket #351). */
private fun inMemoryVocabularyForBulkSend(): Vocabulary = inMemoryVocabulary().apply {
    save(
        VocabularyEntry(
            WordKey("en", "lantern"),
            "lantern",
            translation = "lanterne",
            mastery = MasteryLevel.RECOGNIZED,
        ),
    )
    save(VocabularyEntry(WordKey("en", "harbour"), "harbour", translation = "port", mastery = MasteryLevel.RECOGNIZED))
}

/** A vocabulary with one word each for added, already-there and failed (ticket #353). */
private fun inMemoryVocabularyForThreeWayBulkSend(): Vocabulary = inMemoryVocabularyForBulkSend().apply {
    save(VocabularyEntry(WordKey("en", "caprice"), "caprice", translation = "whim", mastery = MasteryLevel.RECOGNIZED))
}

/** A bridge whose sends wait for the test, so a batch can be observed in flight. */
private class GatedAnkiBridge : AnkiBridge {

    private val gate = CompletableDeferred<Unit>()
    val requests = mutableListOf<AnkiSendRequest>()

    override fun availability(): AnkiAvailability = AnkiAvailability.AVAILABLE

    override suspend fun send(request: AnkiSendRequest): AnkiSendResult {
        requests += request
        gate.await()
        return AnkiSendResult.Added(recognition = true, context = true, fallbackToRecognition = false)
    }

    /** Lets every waiting send finish. */
    fun release() {
        gate.complete(Unit)
    }
}

/**
 * Opens the one book every test imports and waits for its reader.
 *
 * Opening runs on the injected dispatcher, so on a loaded machine the reader is
 * not on screen when the click returns; a test that drove it at once would fail
 * on timing rather than behaviour (issue #194).
 */
private fun ComposeTestRule.openBook() {
    onNodeWithText("The Lantern Keeper").performClick()
    waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
        onAllNodesWithTag(READER_PAGE_TAG).fetchSemanticsNodes().isNotEmpty()
    }
}

/** Types [query] into the Library's search field, which the screen owns as view state. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeTestRule.typeSearch(query: String) {
    onNodeWithTag(LIBRARY_SEARCH_TAG).performTextInput(query)
}

/**
 * Taps a word on the page, so its lookup opens. Words carry no link of their own
 * (ADR-0007), so the page hit-tests the tap; the point is taken from the text's
 * own layout, and a few places are tried because a page opens with a block
 * separator that belongs to no word.
 */
@Suppress("MagicNumber") // The fractions are the points the tap probes.
private fun ComposeTestRule.tapFirstWord() {
    waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
        onAllNodesWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNodes().isNotEmpty()
    }
    waitForIdle()
    for (fraction in listOf(0.33f, 0.5f, 0.66f, 0.1f)) {
        onNodeWithTag(READER_PAGE_TAG).performTouchInput { click(firstWordPoint(fraction)) }
        waitForIdle()
        // A tap that missed a word turned the page instead; the next point is
        // taken from the page then on screen.
        if (openedLookup()) return
    }
    throw AssertionError("no word opened a lookup: the tap never landed on one")
}

/**
 * Taps the embedded page until a glossary-backed word opens its sheet (issue
 * #277's feedback). Robolectric's semantics layout and the rendered layout
 * disagree on glyph widths, so a few points along the line are probed rather than
 * one fixed coordinate.
 */
@Suppress("MagicNumber") // The fractions are the points the tap probes.
private fun ComposeTestRule.tapAGuideWord() {
    waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
        onAllNodesWithTag(GUIDE_PAGE_TEXT_TAG).fetchSemanticsNodes().isNotEmpty()
    }
    waitForIdle()
    val page = onNodeWithTag(GUIDE_PAGE_TAG).fetchSemanticsNode().boundsInRoot
    val text = onNodeWithTag(GUIDE_PAGE_TEXT_TAG).fetchSemanticsNode()
    val results = mutableListOf<TextLayoutResult>()
    text.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    val layout = results.first()
    val origin = text.boundsInRoot.topLeft
    val lineTop = layout.getBoundingBox(0).let { box -> box.top + box.height / 2f }
    var x = 8f
    val right = layout.size.width.toFloat() - 8f
    while (x < right) {
        onNodeWithTag(GUIDE_PAGE_TAG).performTouchInput {
            click(Offset(origin.x - page.left + x, origin.y - page.top + lineTop))
        }
        waitForIdle()
        if (openedLookup()) return
        x += 10f
    }
    throw AssertionError("no tap on the embedded page opened the guide's sheet")
}

/** Whether the lookup panel is open, waiting for its entrance rather than sampling a frame. */
private fun ComposeTestRule.openedLookup(): Boolean = try {
    waitUntil(timeoutMillis = 2_000) {
        onAllNodesWithTag(LOOKUP_PANEL_TAG).fetchSemanticsNodes().isNotEmpty()
    }
    true
} catch (_: ComposeTimeoutException) {
    false
}

/** The centre of a word on the page, [fraction] of the way into its text, from the text's own layout. */
@Suppress("MagicNumber") // The fractions are the points a tap probes.
private fun ComposeTestRule.firstWordPoint(fraction: Float = 0.33f): Offset {
    val text = onNodeWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNode()
    val page = onNodeWithTag(READER_PAGE_TAG).fetchSemanticsNode().boundsInRoot
    val results = mutableListOf<TextLayoutResult>()
    text.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    val layout = results.first()
    val shown = text.config[SemanticsProperties.Text].joinToString("") { it.text }
    val from = (shown.length * fraction).toInt().coerceIn(0, (shown.length - 1).coerceAtLeast(0))
    val anchorChar = (from until shown.length).firstOrNull { index -> !shown[index].isWhitespace() }
        ?: shown.indexOfFirst { character -> !character.isWhitespace() }.coerceAtLeast(0)
    val word = layout.getWordBoundary(anchorChar)
    val start = layout.getBoundingBox(word.start)
    val last = layout.getBoundingBox((word.end - 1).coerceAtLeast(word.start))
    val origin = text.boundsInRoot.topLeft
    return Offset(
        origin.x - page.left + (start.left + last.right) / 2f,
        origin.y - page.top + start.top + start.height / 2f,
    )
}

/**
 * Waits until the reader is past the start of the book. The bar reports
 * **Reading progress**, not a page number (ADR-0040), so "page 2" is "past the
 * start", and the percentage it shows is what the caller can compare.
 */
private fun ComposeTestRule.awaitPastTheFirstPage(): Int {
    waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { readerProgress() > 0 }
    return readerProgress()
}

/** Long-presses the first word link and drags across the line, selecting a phrase. */
@Suppress("MagicNumber") // The long-press delay and the drag distance are the test's parameters.
private fun ComposeTestRule.selectFirstPhrase() {
    waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
        onAllNodesWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNodes().isNotEmpty()
    }
    val start = firstWordPoint()
    onNodeWithTag(READER_PAGE_TAG).performTouchInput {
        down(start)
        advanceEventTime(1000)
        moveTo(Offset(start.x + 80f, start.y))
        moveTo(Offset(start.x + 160f, start.y))
        up()
    }
}

/** The pack the fixture manifest publishes for English → French. */
private val MANIFEST_PACK: OfferedArtifact = testOfferedArtifact("lekto-dictionary-en-fr.sqlite.gz")

private fun dictionaryServices(): DictionaryServices {
    val derived = DerivedAssetStore(InMemoryVaultFileSystem())
    return DictionaryServices { reading, translation ->
        val files = FakeDictionaryPackFiles(derived, reading, translation)
        ArtifactInstaller(derived, files, DictionaryPackFormat(files, reading, translation))
    }
}

/** The dictionary services with the en→fr pack installed, so a lookup answers the fixture words. */
private fun installedDictionary(): DictionaryServices = dictionaryServices().also { services ->
    services.installer("en", "fr").install(MANIFEST_PACK)
}

/** Enough one-line paragraphs to span several pages at any test viewport. */
private const val PARAGRAPHS = 40

/**
 * The budget for a wait that follows work on the app's injected dispatcher.
 * That work crosses a real thread, so the wait has to outlast a busy machine
 * rather than the one-second Compose default (issue #194).
 */
private const val AWAIT_DISPATCHED_WORK_MILLIS: Long = 10_000

/**
 * How long the Languages surface's first fetch is held in flight before it
 * reports its failure. Long enough that the surface renders while the fetch
 * runs — the window CI lost the reload test in — and short enough to be free.
 */
private const val FIRST_FETCH_MILLIS: Long = 300

/**
 * A [BookLibrary] held in memory: import, open and reading progress without a
 * vault. Shared with `AppWindowInsetsSemanticsTest`, which needs a book to open
 * without standing a vault up.
 */
@Suppress("TooManyFunctions") // It stands in for the whole BookLibrary seam; one function per member.
internal class InMemoryLibrary(private val chapters: Boolean = false) : BookLibrary {

    private var stored: List<Book> = emptyList()
    private val positions = mutableMapOf<String, Int>()
    private val lastRead = mutableMapOf<String, Long>()
    private val finished = mutableMapOf<String, FinishedBook>()
    private val snippets = mutableMapOf<String, String>()
    private var reads = 0L

    @Synchronized override fun books(): List<Book> = stored

    @Synchronized override fun listing(): LibraryListing = LibraryListing.of(
        books = stored,
        lastReadByBook = lastRead.mapValues { (_, order) -> Instant.fromEpochMilliseconds(order) },
        progressByBook = stored.mapNotNull { book ->
            positions[book.id]?.let { offset ->
                book.id to BookProgress.forPosition(
                    ReadingPosition(book.id, offset),
                    longText(book).renderedLength(),
                )
            }
        }.toMap(),
        readingStateByBook = stored.associate { book ->
            book.id to ReadingState.of(hasPosition = book.id in positions, finished = book.id in finished)
        },
    )

    @Synchronized override fun measure(bookId: String): ReadingProgress? {
        val book = stored.firstOrNull { it.id == bookId }
        val offset = positions[bookId]
        return if (book != null && offset != null) ReadingProgress(offset, longText(book).renderedLength()) else null
    }

    @Synchronized override fun import(
        fileName: String,
        bytes: ByteArray,
        onProgress: (ImportProgress) -> Unit,
        origin: CatalogueOrigin?,
    ): Book {
        val book = Book(
            id = "b${stored.size + 1}",
            title = "The Lantern Keeper",
            language = "en",
            format = BookFormat.ofFileName(fileName) ?: BookFormat.TXT,
            fileName = fileName,
            catalogueSource = origin?.source,
            catalogueSourceId = origin?.sourceId,
            cataloguePageUrl = origin?.pageUrl,
            catalogueLicence = origin?.licence,
        )
        stored = stored + book
        return book
    }

    @Synchronized override fun open(id: String): ReadingSession? {
        val book = stored.firstOrNull { it.id == id } ?: return null
        return ReadingSession(
            book = book,
            text = longText(book),
            position = positions[book.id]?.let { offset -> ReadingPosition(book.id, offset) },
            finished = finished[book.id],
        )
    }

    @Synchronized override fun cover(bookId: String): ByteArray? = null

    @Synchronized override fun imagePath(bookId: String, name: String): String? = null

    @Synchronized override fun snippet(bookId: String): String? = snippets[bookId]

    @Synchronized override fun delete(id: String) {
        stored = stored.filterNot { book -> book.id == id }
        positions.remove(id)
        lastRead.remove(id)
        finished.remove(id)
        snippets.remove(id)
    }

    @Synchronized
    override fun position(bookId: String): ReadingPosition? =
        positions[bookId]?.let { offset -> ReadingPosition(bookId, offset) }

    @Synchronized override fun finished(bookId: String): FinishedBook? = finished[bookId]

    @Synchronized override fun markFinished(bookId: String) {
        if (stored.none { book -> book.id == bookId }) return
        finished[bookId] = FinishedBook(bookId, Instant.fromEpochMilliseconds(++reads))
    }

    @Synchronized override fun markUnfinished(bookId: String) {
        finished.remove(bookId)
    }

    @Synchronized override fun savePosition(position: ReadingPosition, blocks: List<TextBlock>) {
        positions[position.bookId] = position.offset
        lastRead[position.bookId] = ++reads
        if (blocks.isEmpty()) return
        val snippet = blocks.paragraphAt(position.offset)?.text
        if (snippet == null) snippets.remove(position.bookId) else snippets[position.bookId] = snippet
    }

    /** The last snippet written, so a test can wait for the asynchronous save. */
    @Synchronized fun savedSnippet(): String? = snippets.values.firstOrNull()

    /** The last offset written, so a test can wait for the asynchronous save. */
    @Synchronized fun savedOffset(): Int? = positions.values.firstOrNull()

    /** Test hook: opens the book at [offset], so a test can resume on its last page. */
    @Synchronized fun readAt(bookId: String, offset: Int) {
        positions[bookId] = offset
    }

    /**
     * One short paragraph per line, each starting with "On": Robolectric's tight
     * glyph metrics then put the page boundary between paragraphs, so page two
     * starts with the same word as page one and the resume and lemma assertions
     * are deterministic instead of layout-dependent.
     */
    private fun longText(book: Book): StructuredText = StructuredText(
        title = book.title,
        language = book.language,
        chapters = if (chapters) {
            listOf(Chapter("First", startBlock = 0), Chapter("Second", startBlock = PARAGRAPHS / 2))
        } else {
            emptyList()
        },
        blocks = List(PARAGRAPHS) {
            TextBlock(BlockKind.PARAGRAPH, listOf(TextRun("On the quiet evening.")))
        },
    )
}

/** The **Reading progress** the position line shows, as a whole percentage. */
private fun ComposeTestRule.readerProgress(): Int {
    val text = onNodeWithTag(READER_POSITION_TAG).fetchSemanticsNode()
        .config[SemanticsProperties.Text]
        .joinToString(" ") { line -> line.text }
    return Regex("(\\d+)\\s*%").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: -1
}

/** How many sentences the app's one live region has spoken (issue #339). */
private fun ComposeTestRule.announcementCount(): Int =
    onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementCount]

@file:Suppress("TooManyFunctions") // The whole app's flows plus the fixtures they share.

package app.lekto

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import app.lekto.anki.ANKI_RESULT_ABORTED_TAG
import app.lekto.anki.ANKI_RESULT_CLOSE_TAG
import app.lekto.anki.ANKI_RESULT_FALLBACK_TAG
import app.lekto.anki.ANKI_RESULT_LEFT_ACTIVE_TAG
import app.lekto.anki.ANKI_RESULT_TAG
import app.lekto.anki.ANKI_SEND_TAG
import app.lekto.anki.AnkiAvailabilityPolicy
import app.lekto.anki.ankiResultFailureTag
import app.lekto.catalogue.CATALOGUE_TITLE_TAG
import app.lekto.catalogue.CatalogueCoverLoader
import app.lekto.core.CefrLevel
import app.lekto.core.MasteryLevel
import app.lekto.core.MasteryLookup
import app.lekto.core.artifact.ArtifactInstaller
import app.lekto.core.book.BookSessions
import app.lekto.core.book.Library
import app.lekto.core.book.ReadingState
import app.lekto.core.book.bookSessions
import app.lekto.core.catalogue.BookDownloader
import app.lekto.core.catalogue.CatalogueEntry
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
import app.lekto.core.text.LemmaLookup
import app.lekto.core.text.WordKey
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.AppThemeStore
import app.lekto.core.theme.MasteryPaletteStore
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.DeviceId
import app.lekto.core.vault.JsonVaultStore
import app.lekto.core.vault.VersionedRecord
import app.lekto.core.vocabulary.VaultVocabulary
import app.lekto.core.vocabulary.Vocabulary
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.core.vocabulary.VocabularyRecord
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
import app.lekto.settings.ANKI_INSTALL_TAG
import app.lekto.settings.ANKI_LINK_TAG
import app.lekto.settings.ANKI_SETTINGS_BACK_TAG
import app.lekto.settings.ANKI_SETTINGS_TITLE_TAG
import app.lekto.settings.API_KEY_FIELD_TAG
import app.lekto.settings.APPEARANCE_LINK_TAG
import app.lekto.settings.APPEARANCE_TITLE_TAG
import app.lekto.settings.APP_LANGUAGE_BACK_TAG
import app.lekto.settings.APP_LANGUAGE_LINK_TAG
import app.lekto.settings.ATTRIBUTION_BACK_TAG
import app.lekto.settings.ATTRIBUTION_LINK_TAG
import app.lekto.settings.GUIDE_LINK_TAG
import app.lekto.settings.LANGUAGES_LINK_TAG
import app.lekto.settings.LEKTO_SOURCE_URL
import app.lekto.settings.MASTERY_COLOURS_BACK_TAG
import app.lekto.settings.MASTERY_COLOURS_LINK_TAG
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
import app.lekto.settings.ankiInstallLinkTag
import app.lekto.settings.appLanguageOptionTag
import app.lekto.settings.appearanceOptionTag
import app.lekto.settings.masteryColoursHexTag
import app.lekto.settings.masteryColoursRowTag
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
import app.lekto.testkit.InMemoryLibrary
import app.lekto.testkit.InMemoryLlmSettingsStore
import app.lekto.testkit.InMemoryMasteryPaletteStore
import app.lekto.testkit.InMemoryReaderLevels
import app.lekto.testkit.InMemoryReadingPreferencesStore
import app.lekto.testkit.InMemoryRemoteIndexStore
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
import app.lekto.vocabulary.VOCABULARY_LEVEL_COLUMN_TAG
import app.lekto.vocabulary.VOCABULARY_LEVEL_SHEET_TAG
import app.lekto.vocabulary.VOCABULARY_SEARCH_TAG
import app.lekto.vocabulary.VOCABULARY_SELECTED_COUNT_TAG
import app.lekto.vocabulary.VOCABULARY_SELECTION_BAR_TAG
import app.lekto.vocabulary.VOCABULARY_SELECTION_HINT_TAG
import app.lekto.vocabulary.VOCABULARY_SELECT_ALL_TAG
import app.lekto.vocabulary.VOCABULARY_SEND_SELECTED_TAG
import app.lekto.vocabulary.VOCABULARY_TITLE_TAG
import app.lekto.vocabulary.vocabularyDeleteTag
import app.lekto.vocabulary.vocabularyFilterTag
import app.lekto.vocabulary.vocabularyLevelTag
import app.lekto.vocabulary.vocabularyMasteryTag
import app.lekto.vocabulary.vocabularyRowTag
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import java.io.IOException
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The application's reading-loop flow through semantics (issues #15 and #16): it
 * opens on the library, an import lands a book, tapping that book starts a
 * reading session over its parsed text, and leaving and reopening the book
 * resumes at the page the reader left.
 */
@OptIn(ExperimentalTestApi::class)
// One flow, one test per step; splitting the class hides the whole path.
@Suppress("TooManyFunctions", "LargeClass", "MagicNumber")
class AppSemanticsTest {

    @Test
    fun opensOnTheLibraryAndImportsABook() = runComposeUiTest {
        val library = InMemoryLibrary()
        setContent { App(environment(library, pickFile = { PickedFile("lantern.epub", byteArrayOf(1)) })) }

        // The first frame is the shelf in skeleton (docs/design.md §7.7); the
        // empty state lands once the local vault read returns (issue #208).
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("No books yet").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Import a book (.epub, .txt)").performClick()

        onNodeWithText("The Lantern Keeper").assertIsDisplayed()
    }

    @Test
    fun openingABookStartsAReadingSession() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library)) }

        openBook()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(READER_POSITION_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(READER_POSITION_TAG).assertIsDisplayed()
        onNodeWithTag(READER_BACK_TAG).assertIsDisplayed()
    }

    @Test
    fun eachSectionIsReachedFromTheBar() = runComposeUiTest {
        setContent { App(environment(InMemoryLibrary())) }

        tapSection(ShellSection.CATALOGUE)
        onNodeWithTag(CATALOGUE_TITLE_TAG).assertIsDisplayed()

        tapSection(ShellSection.VOCABULARY)
        onNodeWithTag(VOCABULARY_TITLE_TAG).assertIsDisplayed()

        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(SETTINGS_TITLE_TAG).assertIsDisplayed()

        tapSection(ShellSection.LIBRARY)
        onNodeWithTag(LIBRARY_TITLE_TAG).assertIsDisplayed()
    }

    @Test
    fun theReaderCoversTheShell() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library)) }
        onNodeWithTag(SHELL_NAV_TAG).assertIsDisplayed()

        openBook()

        // The reader leaves the shell and is full-screen over it (issue #185).
        onNodeWithTag(SHELL_NAV_TAG).assertDoesNotExist()
        leaveReader()
        onNodeWithTag(SHELL_NAV_TAG).assertIsDisplayed()
    }

    @Test
    fun reopeningABookResumesWhereTheReaderLeftOff() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library)) }

        openBook()
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        val leftAt = awaitPastTheFirstPage()
        // Opening records the first page and the turn records the second,
        // both off the UI thread; wait for the second before leaving the book.
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { (library.savedOffset() ?: 0) > 0 }

        leaveReader()
        openBook()

        assertEquals(leftAt, awaitPastTheFirstPage(), "the session resumes where it was left")
    }

    @Test
    fun aPageTurnStoresTheResumeSnippet() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library)) }

        openBook()
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()

        // The turn writes the paragraph the reader landed in, from the open
        // document's own blocks (issue #258).
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { library.savedSnippet() != null }
        assertTrue(
            library.savedSnippet()?.startsWith("On the quiet evening") == true,
            "the saved snippet is the paragraph on the page",
        )
    }

    @Test
    fun declaringFinishedFromTheEndStateWritesTheFactAndTheLibraryFilterSeesIt() = runComposeUiTest {
        val library = InMemoryLibrary().apply {
            import("lantern.epub", byteArrayOf(1))
            // Open on the last page, so the end state is one tap away.
            readAt("b1", offset = Int.MAX_VALUE)
        }
        setContent { App(environment(library)) }
        openBook()

        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        onNodeWithTag(READER_END_PANEL_TAG).assertIsDisplayed()
        onNodeWithTag(READER_MARK_FINISHED_TAG).performClick()

        // The declaration is a vault write off the app's dispatcher (issue #200).
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { library.finished("b1") != null }
        onNodeWithTag(READER_BACK_TO_LIBRARY_TAG).performClick()

        // The default filter is Unread and In progress, so the only book is
        // hidden and the shelf says why (ADR-0038).
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("All your books are finished.").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(libraryStateTag(ReadingState.FINISHED)).performClick()
        onNodeWithText("The Lantern Keeper").assertIsDisplayed()
        onNodeWithTag(libraryRowTag("b1")).assertTextContains("Finished", substring = true)
    }

    @Test
    fun aPageTurnedJustBeforeLeavingLeadsTheLibrary() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library)) }

        onNodeWithTag(libraryResumeBlockTag("b1")).assertDoesNotExist()
        openBook()
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        // Leave at once: the position write is still in flight, and the library
        // still has to re-read when it lands (issue #188).
        leaveReader()

        // Only a refresh after the write can fill the block, so its appearance
        // proves the library re-read the vault (issues #188, #288).
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(libraryResumeBlockTag("b1")).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(libraryResumeBlockTag("b1")).assertIsDisplayed()
    }

    @Test
    fun leavingTheLibraryClearsTheSearch() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library)) }

        onNodeWithTag(LIBRARY_SEARCH_TAG).performTextInput("zzz")
        onNodeWithText("No books match \"zzz\".").assertIsDisplayed()

        // The query is view state, so it lives no longer than the screen (issue #173).
        tapSection(ShellSection.VOCABULARY)
        tapSection(ShellSection.LIBRARY)

        onNodeWithText("No books match \"zzz\".").assertDoesNotExist()
        onNodeWithText("The Lantern Keeper").assertIsDisplayed()
    }

    @Test
    fun leavingTheLibraryForSettingsOrLanguagesClearsTheSearch() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library)) }

        typeSearch("zzz")
        tapSection(ShellSection.SETTINGS)
        tapSection(ShellSection.LIBRARY)
        onNodeWithText("No books match \"zzz\".").assertDoesNotExist()

        typeSearch("zzz")
        openLanguages()
        onNodeWithTag(LANGUAGES_BACK_TAG).performClick()
        tapSection(ShellSection.LIBRARY)
        onNodeWithText("No books match \"zzz\".").assertDoesNotExist()
    }

    @Test
    fun leavingTheLibraryForABookClearsTheSearch() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library)) }

        typeSearch("lantern")
        openBook()
        leaveReader()

        onNodeWithTag(LIBRARY_SEARCH_TAG).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")),
        )
    }

    @Test
    fun theReadingPreferenceIsKeptAcrossSessions() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        val preferences = InMemoryReadingPreferencesStore()
        setContent { App(environment(library, readingPreferences = preferences)) }

        openBook()
        // Opening a book runs on the environment's dispatcher, so wait for the
        // reader's chrome before touching its **Aa** control.
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(READING_PREFERENCES_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(READING_PREFERENCES_TAG).performClick()
        onNodeWithTag(READING_LARGER_TAG).performClick()

        assertEquals(20f, preferences.load().size)

        // Leave the book and reopen it: the choice is device-local configuration,
        // not session state, so the reader starts from it (ADR-0035).
        onNodeWithTag(READING_PREFERENCES_CLOSE_TAG).performClick()
        leaveReader()
        openBook()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(READING_PREFERENCES_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(READING_PREFERENCES_TAG).performClick()
        onNodeWithTag(READING_LARGER_TAG).performClick()

        assertEquals(22f, preferences.load().size)
    }

    @Test
    fun theAppThemeChoiceIsKeptAndMarkedAtOnce() = runComposeUiTest {
        val library = InMemoryLibrary()
        val appTheme = InMemoryAppThemeStore()
        setContent { App(environment(library, appTheme = appTheme), systemInDarkTheme = false) }

        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(APPEARANCE_LINK_TAG).performScrollTo().performClick()
        onNodeWithTag(appearanceOptionTag(AppTheme.DARK)).performClick()

        // The store is the truth and the screen is already repainted in the new
        // paper: choosing one writes through and marks it, with no toast (ADR-0036).
        assertEquals(AppTheme.DARK, appTheme.load())
        onNodeWithTag(appearanceOptionTag(AppTheme.DARK)).assertIsSelected()
    }

    @Test
    fun theMasteryColoursScreenWritesAColourAndThePaletteFollowsOnTheReader() = runComposeUiTest {
        val palette = InMemoryMasteryPaletteStore()
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent {
            App(
                environment(library, vocabulary = vocabulary, masteryPalette = palette),
                systemInDarkTheme = false,
            )
        }

        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(APPEARANCE_LINK_TAG).performScrollTo().performClick()
        onNodeWithText("Default colours").performScrollTo().assertIsDisplayed()
        onNodeWithTag(MASTERY_COLOURS_LINK_TAG).performScrollTo().performClick()
        onNodeWithTag(masteryColoursRowTag(MasteryLevel.FAMILIAR)).performScrollTo().performClick()

        onNodeWithTag(masteryColoursHexTag(MasteryLevel.FAMILIAR)).performScrollTo().performTextClearance()
        onNodeWithTag(masteryColoursHexTag(MasteryLevel.FAMILIAR)).performTextInput("#C81E7A")

        // The store is the truth, and the whole palette follows it at once (ADR-0068).
        assertEquals("#C81E7A", palette.load().colourOf(AppTheme.LIGHT, MasteryLevel.FAMILIAR))

        onNodeWithTag(MASTERY_COLOURS_BACK_TAG).performScrollTo().performClick()
        onNodeWithTag(APPEARANCE_TITLE_TAG).assertIsDisplayed()
        onNodeWithText("Your colours").performScrollTo().assertIsDisplayed()

        // A colour edited in Appearance reaches a real mastery surface: save a word
        // as Familiar in the reader and its own lookup chip is painted in that colour.
        tapSection(ShellSection.LIBRARY)
        openBook()
        tapWord("On")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("Saved · Familiar").fetchSemanticsNodes().isNotEmpty()
        }

        assertTrue(
            onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).captureToImage().containsColour(ChosenMasteryColour),
            "the reader's Familiar chip must be painted with the colour chosen in Appearance",
        )
    }

    @Test
    fun tappingAWordOpensTheLookupPanelWithTheShortcuts() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, languageSettings = frenchTranslations())) }

        openBook()
        tapWord("On")

        onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        // No pack is wired, so the panel degrades to the honest message and the
        // reference shortcuts (issue #19).
        onNodeWithText("isn't installed yet", substring = true).assertIsDisplayed()
        onNodeWithText("Reverso").assertIsDisplayed()
    }

    @Test
    fun installingTheDictionaryFromTheOfflineLookupOpensSettings() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, languageSettings = frenchTranslations())) }

        openBook()
        tapWord("On")
        onNodeWithText("isn't installed yet", substring = true).assertIsDisplayed()

        onNodeWithTag(LOOKUP_INSTALL_TAG).performClick()

        // The door leaves the book for Settings, where Languages lives; the book
        // is behind, so Back from Settings lands on the Library.
        onNodeWithTag(SETTINGS_TITLE_TAG).assertIsDisplayed()
        onNodeWithTag(LANGUAGES_LINK_TAG).assertIsDisplayed()
    }

    @Test
    fun aReferenceShortcutOpensTheCanonicalPageInTheBrowser() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        var opened: String? = null
        setContent {
            App(
                environment(
                    library,
                    languageSettings = frenchTranslations(),
                    openUrl = { url -> opened = url },
                ),
            )
        }

        openBook()
        tapWord("On")
        onNodeWithText("Reverso").performClick()

        assertTrue(
            opened.orEmpty().startsWith("https://context.reverso.net/translation/english-french/"),
            "the shortcut must open Reverso's canonical page: $opened",
        )
    }

    @Test
    fun closingTheLookupPanelReturnsToTheSameReadingPosition() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, languageSettings = frenchTranslations())) }

        openBook()
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        val atPageTwo = awaitPastTheFirstPage()

        tapWord("On")
        onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        // The reader stays put behind the panel, at the same page.
        assertEquals(atPageTwo, readerProgress(), "the panel must not turn the page")

        onNodeWithTag(LOOKUP_CLOSE_TAG).performClick()

        onNodeWithTag(LOOKUP_PANEL_TAG).assertDoesNotExist()
        assertEquals(atPageTwo, readerProgress(), "closing the panel must not turn the page")
    }

    @Test
    fun tappingOutsideTheWordLookupPanelClosesItWithoutTurningThePage() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, languageSettings = frenchTranslations())) }

        openBook()
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        val atPageTwo = awaitPastTheFirstPage()

        tapWord("On")
        onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()

        // A tap on the page, above the panel, is outside it: it closes the panel
        // and does not turn the page.
        onNodeWithTag(READER_PAGE_TAG).performTouchInput { click(Offset(center.x, 4f)) }

        onNodeWithTag(LOOKUP_PANEL_TAG).assertDoesNotExist()
        assertEquals(atPageTwo, readerProgress(), "dismissing the panel must not turn the page")
    }

    @Test
    fun selectingAPhraseOffersTheTranslationShortcutWithNoProviderConfigured() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        var opened: String? = null
        setContent {
            App(
                environment(
                    library,
                    languageSettings = frenchTranslations(),
                    openUrl = { url -> opened = url },
                ),
            )
        }

        openBook()
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        awaitPastTheFirstPage()

        // Long-press and drag across the page's words to select a phrase.
        selectFirstPhrase()

        // No provider and no key are configured: the shortcut is the whole offer.
        onNodeWithText("Translate online").assertIsDisplayed()
        // The reader stays put behind the panel, at the same page.
        awaitPastTheFirstPage()
        onNodeWithTag(TRANSLATION_SHORTCUT_TAG).performClick()
        assertTrue(
            opened.orEmpty().startsWith("https://translate.google.com/"),
            "the shortcut must open the translation service's prefilled page: $opened",
        )

        onNodeWithTag(PHRASE_CLOSE_TAG).performClick()
        onNodeWithText("Translate online").assertDoesNotExist()
        awaitPastTheFirstPage()
    }

    @Test
    fun tappingOutsideTheTranslationPanelClosesItWithoutLookingAWordUp() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, languageSettings = frenchTranslations())) }

        openBook()
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        awaitPastTheFirstPage()

        selectFirstPhrase()
        onNodeWithText("Translate online").assertIsDisplayed()

        // A tap on the page, above the panel, is outside it: it closes the panel
        // and does not look the word under it up, nor turn the page.
        onNodeWithTag(READER_PAGE_TAG).performTouchInput { click(Offset(center.x, 4f)) }

        onNodeWithText("Translate online").assertDoesNotExist()
        onNodeWithTag(LOOKUP_PANEL_TAG).assertDoesNotExist()
        awaitPastTheFirstPage()
    }

    @Test
    fun selectingAPhraseStreamsATranslationFromTheConnectedProvider() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        val settings = InMemoryLlmSettingsStore(LlmProviderConfig(LlmProvider.ANTHROPIC, "claude-3"))
        val secrets = InMemorySecretStore().apply {
            put(ProviderController.providerSecretKey(LlmProvider.ANTHROPIC), "sk-live-123")
        }
        val client = FakeLlmClient(translation = listOf("La lanterne", " brille"))
        setContent {
            App(
                environment(
                    library,
                    languageSettings = frenchTranslations(),
                    secrets = secrets,
                    llm = LlmServices(settings, client),
                ),
            )
        }

        openBook()
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        awaitPastTheFirstPage()

        selectFirstPhrase()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { client.translated.isNotEmpty() }
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(TRANSLATION_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        // The selection and its containing sentence leave the device; the answer streams in.
        val user = client.translated.single().messages.single { message -> message.role == "user" }
        assertTrue(user.content.contains("Selected phrase:"), "the request discloses the context: ${user.content}")
        onNodeWithTag(TRANSLATION_RESULT_TAG).assertTextEquals("La lanterne brille")
        // The reader stays put behind the panel.
        awaitPastTheFirstPage()
    }

    @Test
    fun selectingAPhraseWithoutAProviderLinksToSettings() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, dictionary = dictionaryServices())) }

        openBook()
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        awaitPastTheFirstPage()

        selectFirstPhrase()

        onNodeWithText("No sentence translator is configured.").assertIsDisplayed()
        onNodeWithTag(TRANSLATION_SETTINGS_TAG).performClick()

        // The non-blocking prompt lands on settings, leaving the book behind.
        onNodeWithTag(SETTINGS_TITLE_TAG).assertIsDisplayed()
    }

    @Test
    fun listeningToAWordSpeaksItThroughThePlatform() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        val pronouncer = FakePronouncer()
        setContent { App(environment(library, pronouncer = pronouncer)) }

        openBook()
        tapWord("On")
        onNodeWithTag(PRONOUNCE_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { pronouncer.utterances.isNotEmpty() }
        val (text, language) = pronouncer.utterances.single()
        assertTrue(text.isNotBlank(), "the tapped word must be spoken")
        assertEquals("en", language)
    }

    @Test
    fun aLanguageWithNoVoiceSaysSoRatherThanFailing() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        val pronouncer = FakePronouncer(SpeechResult.NoVoice("en"))
        setContent { App(environment(library, pronouncer = pronouncer)) }

        openBook()
        tapWord("On")
        onNodeWithTag(PRONOUNCE_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { pronouncer.utterances.isNotEmpty() }
        waitForIdle()
        onNodeWithText("No voice is installed", substring = true).assertIsDisplayed()
    }

    @Test
    fun speakingWithNoEngineWiredSaysSo() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library)) }

        openBook()
        tapWord("On")
        onNodeWithTag(PRONOUNCE_TAG).performClick()

        onNodeWithText("No speech engine is available", substring = true).assertIsDisplayed()
    }

    @Test
    fun reachesTheLanguagesSurfaceAndItsAttributionFromTheLibrary() = runComposeUiTest {
        setContent {
            App(environment(InMemoryLibrary(), languages = dictionaryCatalog(), dictionary = dictionaryServices()))
        }

        openLanguages()
        onNodeWithText("English → French", substring = true).assertIsDisplayed()

        onNodeWithTag(LANGUAGES_ATTRIBUTION_TAG).performClick()

        onNodeWithText("Dictionary data is derived from Wiktionary contributors", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun theLanguagesSurfaceShowsAnInstalledDictionaryAndItsAttribution() = runComposeUiTest {
        val installed = dictionaryServices().also { services ->
            services.installer("en", "fr").install(MANIFEST_PACK)
        }
        setContent { App(environment(InMemoryLibrary(), languages = dictionaryCatalog(), dictionary = installed)) }

        openLanguages()
        onNodeWithText("is installed", substring = true).assertIsDisplayed()

        onNodeWithTag(LANGUAGES_ATTRIBUTION_TAG).performClick()
        onNodeWithText("Wiktionary contributors").assertIsDisplayed()
    }

    @Test
    fun attributionFromSettingsShowsAnInstalledDictionaryWithoutOpeningLanguages() = runComposeUiTest {
        val installed = dictionaryServices().also { services ->
            services.installer("en", "fr").install(MANIFEST_PACK)
        }
        setContent { App(environment(InMemoryLibrary(), languages = dictionaryCatalog(), dictionary = installed)) }

        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(ATTRIBUTION_LINK_TAG).performScrollTo().performClick()

        onNodeWithText("Wiktionary contributors").assertIsDisplayed()
    }

    @Test
    fun translationOffersBothConfigurationRowsAndOpensTheProvider() = runComposeUiTest {
        setContent { App(environment(InMemoryLibrary())) }

        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(TRANSLATION_LINK_TAG).performScrollTo().performClick()

        // The desktop build wires no offline services, so its row is a printed
        // row with no press; the provider row still opens the provider screen.
        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).performScrollTo().assertHasNoClickAction()
        onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).performScrollTo().performClick()
        onNodeWithTag(PROVIDER_SETTINGS_TITLE_TAG).assertIsDisplayed()
    }

    @Test
    fun connectingALanguageModelFromSettingsRunsAConnectionTest() = runComposeUiTest {
        val settings = InMemoryLlmSettingsStore()
        val secrets = InMemorySecretStore()
        val client = FakeLlmClient()
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    secrets = secrets,
                    llm = LlmServices(settings, client),
                ),
            )
        }

        openProvider()
        onNodeWithTag(PROVIDER_PICKER_TAG).performScrollTo().performClick()
        onNodeWithText("Anthropic").performClick()
        onNodeWithTag(MODEL_FIELD_TAG).performScrollTo().performTextInput("claude-3")
        onNodeWithTag(API_KEY_FIELD_TAG).performScrollTo().performTextInput("sk-live-123")
        onNodeWithTag(PROVIDER_CONNECT_TAG).performScrollTo().performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { client.tested.isNotEmpty() }
        assertEquals("sk-live-123", client.tested.single().second)
        // Connection stores the key only after the provider answers (issue #213).
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            secrets.get(ProviderController.providerSecretKey(LlmProvider.ANTHROPIC)) ==
                SecretResult.Found("sk-live-123")
        }
        onNodeWithText("The provider answered.", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun choosingAModelFromTheProvidersListFillsTheModel() = runComposeUiTest {
        val client = FakeLlmClient(models = LlmModelsResult.Loaded(listOf("claude-3", "claude-3-5")))
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    secrets = InMemorySecretStore(),
                    llm = LlmServices(InMemoryLlmSettingsStore(), client),
                ),
            )
        }

        openProvider()
        onNodeWithTag(PROVIDER_PICKER_TAG).performScrollTo().performClick()
        onNodeWithText("Anthropic").performClick()

        // Choosing the provider loads its models with no separate action.
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { client.listed.isNotEmpty() }
        onNodeWithTag(API_KEY_FIELD_TAG).performScrollTo().performTextInput("sk-live-123")
        onNodeWithTag(MODEL_FIELD_TAG).performScrollTo().performClick()
        onNodeWithText("claude-3-5").performClick()

        onNodeWithTag(MODEL_FIELD_TAG).performScrollTo()
        onNodeWithText("claude-3-5").assertIsDisplayed()
    }

    @Test
    fun configuresSyncFromSettings() = runComposeUiTest {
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
        setContent { App(environment(InMemoryLibrary(), secrets = secrets, sync = sync)) }

        openVault()
        onNodeWithTag(SYNC_HOST_FIELD_TAG).performScrollTo().performTextInput("https://cloud.example.test/dav")
        onNodeWithTag(SYNC_USERNAME_FIELD_TAG).performScrollTo().performTextInput("reader")

        // The endpoint is reversible, so it applies on change (issue #213).
        assertEquals(
            SyncSettings(serverUrl = "https://cloud.example.test/dav", username = "reader"),
            settings.load(),
        )
        onNodeWithTag(SYNC_PASSWORD_FIELD_TAG).performScrollTo().performTextInput("app-password")
        onNodeWithTag(SYNC_CONNECT_TAG).performScrollTo().performClick()

        // Connection tests the server, stores the password and turns sync on.
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { settings.load().enabled }
        assertEquals(SecretResult.Found("app-password"), secrets.get(SyncController.PASSWORD_KEY))
        assertEquals(
            SyncSettings(serverUrl = "https://cloud.example.test/dav", username = "reader", enabled = true),
            settings.load(),
        )
    }

    @Test
    fun aWordSyncedFromAnotherDeviceAppearsWithoutARestart() = runComposeUiTest {
        // A mastery change (or a new word) on another device reaches this one by
        // sync; the reader must show it without relaunching the app (issue #132).
        val vault = InMemoryVaultStore()
        val target = InMemorySyncTarget(changeCursor = false)
        val entry = VocabularyEntry(WordKey("en", "lantern"), "lantern", mastery = MasteryLevel.RECOGNIZED)
        val record = VocabularyRecord.of(entry, deterministicSeams().clock.now(), DeviceId("device-b"))
        runBlocking { target.put(VersionedRecord.of(record), null) }
        val secrets = InMemorySecretStore().apply { put(SyncController.PASSWORD_KEY, "stored") }
        val vocabulary = VaultVocabulary(vault, InMemoryTombstoneStore(), deterministicSeams(), DeviceId("device-a"))
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    vocabulary = vocabulary,
                    secrets = secrets,
                    sync = enabledSyncServices(vault, target),
                ),
            )
        }

        tapSection(ShellSection.VOCABULARY)

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("lantern").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("lantern").assertIsDisplayed()
    }

    @Test
    fun savingAWordFromThePanelStoresItWithItsContextAndLevel() = runComposeUiTest {
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary)) }

        openBook()
        tapWord("On")
        // The level is the save: one tap on the fresh level's chip stores the word.
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { vocabulary.all().isNotEmpty() }
        val entry = vocabulary.all().single()
        assertEquals("on", entry.key.key)
        assertTrue(
            entry.contextSentence.orEmpty().contains("On"),
            "the context sentence is kept: ${entry.contextSentence}",
        )
        // The word has no signal (no reader level, no difficulty), so the fresh
        // save defaults to the familiar level (ADR-0030).
        assertEquals(MasteryLevel.FAMILIAR, entry.mastery)
        // No toast, no dialog and no Save control: the reader's colour is the
        // confirmation, and the footer states the fact (issue #279).
        onNodeWithText("Saved · Familiar").assertIsDisplayed()
    }

    @Test
    fun sendingASavedWordFromTheReaderAddsItToAnkiAndLeavesTheVocabularyAlone() = runComposeUiTest {
        // The acceptance of ticket #350: saving stays one tap, sending is the
        // second, deliberate tap, and a send is not a Vault write.
        val vocabulary = inMemoryVocabulary()
        val bridge = FakeAnkiBridge()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary, anki = bridge)) }

        openBook()
        tapWord("On")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().isNotEmpty()
        }

        onNodeWithTag(ANKI_SEND_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        onNodeWithText("Added to Anki").assertIsDisplayed()
        // The app's one polite region says the same sentence once (issue #339).
        assertEquals(
            "Added to Anki",
            onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )
        val request = bridge.requests.single()
        assertEquals("on", request.entry.key.key)
        assertEquals(MasteryLevel.FAMILIAR, request.entry.mastery)
        assertEquals("The Lantern Keeper", request.bookTitle)
        assertEquals("Lekto::English", request.target.deckName)
        assertEquals(1, vocabulary.all().size, "a send must not change the vocabulary")
    }

    @Test
    fun aSavedWordOffersNoSendWithoutABridge() = runComposeUiTest {
        // No AnkiDroid, no affordance — not a disabled action and not an
        // explanation (docs/design.md §8; ticket #350).
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary)) }

        openBook()
        tapWord("On")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        // The level write is asynchronous, so the footer states the fact once it lands.
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("Saved · Familiar").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Saved · Familiar").assertIsDisplayed()

        assertEquals(
            0,
            onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().size,
            "an unavailable bridge hides the action",
        )
    }

    @Test
    fun aVocabularyRowsTapOpensThePanelAndTheRowItselfNeverSends() = runComposeUiTest {
        // The row has one gesture: open the word's panel (ticket #350). The send
        // lives in the panel and starts from the stored entry.
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val bridge = FakeAnkiBridge()
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(
            0,
            onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().size,
            "the row carries no send action and no overflow menu",
        )

        onNodeWithTag(vocabularyRowTag(key)).performClick()
        onNodeWithTag(VOCABULARY_LEVEL_SHEET_TAG).assertIsDisplayed()
        onNodeWithTag(ANKI_SEND_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        assertEquals(vocabulary.all().single(), bridge.requests.single().entry)
        onNodeWithText("Added to Anki").assertIsDisplayed()
        assertEquals(1, vocabulary.all().size)
    }

    @Test
    fun aLongPressSelectsTheFilteredRowsAndSendsThemToAnki() = runComposeUiTest {
        // Ticket #351 end to end: the long press is the only entry, `Select all`
        // takes the list, and the batch's result is a sheet with its counts. The
        // Vault is untouched — a send is not a write (ADR-0054).
        val vocabulary = inMemoryVocabularyForBulkSend()
        val lantern = WordKey("en", "lantern")
        val bridge = FakeAnkiBridge()
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(lantern)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertIsDisplayed()

        onNodeWithTag(vocabularyRowTag(lantern)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }

        onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("1 selected")
        onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()
        onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("2 selected")
        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(ANKI_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("2 added").assertIsDisplayed()
        onNodeWithText("0 failed").assertIsDisplayed()
        assertEquals(2, bridge.requests.size, "every picked word is one request")
        assertEquals(2, vocabulary.all().size, "a send must not change the vocabulary")
        assertEquals(
            "2 added, 0 already there, 0 failed.",
            onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )

        // The result is the receipt: closing it lands on the ordinary list, not
        // on a mode still holding the words that were just sent.
        onNodeWithTag(ANKI_RESULT_CLOSE_TAG).performClick()
        onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
    }

    @Test
    fun aFilterChangeClearsThePickedWordsAndLeavesSendDisabled() = runComposeUiTest {
        // A hidden word must not ride along: narrowing the list drops the picks,
        // and Send (0) stays in place, disabled (ticket #351).
        val vocabulary = inMemoryVocabularyForBulkSend()
        val key = WordKey("en", "lantern")
        val bridge = FakeAnkiBridge()
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(vocabularyRowTag(key)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("1 selected")

        onNodeWithTag(VOCABULARY_SEARCH_TAG).performTextInput("harb")
        onNodeWithTag(VOCABULARY_SELECTED_COUNT_TAG).assertTextEquals("0 selected")
        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).assertIsNotEnabled()
        assertEquals(0, bridge.requests.size, "nothing is sent from a list that no longer shows a pick")

        // A search that matches nothing leaves selection: the no-match state has
        // its own shape and nothing to pick.
        onNodeWithTag(VOCABULARY_SEARCH_TAG).performTextInput("zzzz")
        onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
    }

    @Test
    fun withoutABridgeAVocabularyLongPressSelectsNothing() = runComposeUiTest {
        // No AnkiDroid, no hint and no mode: the list stays the list it was, with
        // no disabled control standing in for an action that cannot happen.
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertDoesNotExist()

        onNodeWithTag(vocabularyRowTag(key)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }

        onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).assertDoesNotExist()
    }

    @Test
    fun settingsAnkiOpensTheCardChoiceWhenTheBridgeIsAvailable() = runComposeUiTest {
        // The acceptance of ticket #352: Réglages ▸ Anki is reachable once the
        // bridge answers, and it holds the card choice.
        setContent { App(environment(InMemoryLibrary(), anki = FakeAnkiBridge())) }

        tapSection(ShellSection.SETTINGS)
        awaitAnkiRowEnabled()
        onNodeWithTag(ANKI_LINK_TAG).performScrollTo().performClick()

        onNodeWithTag(ANKI_SETTINGS_TITLE_TAG).assertIsDisplayed()
        onNodeWithTag(ankiCardsOptionTag(AnkiCards.BOTH)).assertIsSelected()
    }

    @Test
    fun settingsAnkiExplainsWhatToInstallWithoutABridge() = runComposeUiTest {
        // No Anki bridge, but the screen still explains what Anki is and what to
        // install: the desktop row is a door, not a printed fact (ticket #436).
        setContent { App(environment(InMemoryLibrary())) }

        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(ANKI_LINK_TAG).performScrollTo().assertIsDisplayed().performClick()

        onNodeWithTag(ANKI_SETTINGS_TITLE_TAG).assertIsDisplayed()
    }

    @Test
    fun changingTheCardChoiceAppliesToTheNextSend() = runComposeUiTest {
        // The choice is read when the send is built, so a word sent after the tap
        // carries it — and nothing else about the word moves (ticket #352).
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val bridge = FakeAnkiBridge()
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.SETTINGS)
        awaitAnkiRowEnabled()
        onNodeWithTag(ANKI_LINK_TAG).performScrollTo().performClick()
        onNodeWithTag(ankiCardsOptionTag(AnkiCards.RECOGNITION)).performScrollTo().performClick()
        // The choice is a suspend write since ticket #353; wait for the state it
        // publishes before leaving Settings, so the next send cannot race it.
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(ankiCardsOptionTag(AnkiCards.RECOGNITION))
                .fetchSemanticsNodes()
                .any { node -> node.config.getOrNull(SemanticsProperties.Selected) == true }
        }
        onNodeWithTag(ANKI_SETTINGS_BACK_TAG).performClick()
        tapSection(ShellSection.VOCABULARY)

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(vocabularyRowTag(key)).performClick()
        onNodeWithTag(ANKI_SEND_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        assertEquals(AnkiCards.RECOGNITION, bridge.requests.single().target.cards)
        assertEquals(1, vocabulary.all().size, "a send must not change the vocabulary")
    }

    @Test
    fun apiDisabledHidesEverySendAffordanceAndSettingsOpensTheExplanation() = runComposeUiTest {
        assertAnkiUnavailable(AnkiAvailability.API_DISABLED)
    }

    @Test
    fun unavailableHidesEverySendAffordanceAndSettingsOpensTheExplanation() = runComposeUiTest {
        assertAnkiUnavailable(AnkiAvailability.UNAVAILABLE)
    }

    @Test
    fun anUnreachableAnkiConnectRowSaysWhyAndOpensItsExplanation() = runComposeUiTest {
        // The composition root hands the common app the desktop words (tickets
        // #433, #436): no AnkiDroid noun reaches the desktop Settings row, and the
        // row still opens the screen that explains what to install.
        val bridge = FakeAnkiBridge(availability = AnkiAvailability.UNAVAILABLE)
        val opened = mutableListOf<String>()
        setContent { App(environment(InMemoryLibrary(), anki = bridge, openUrl = opened::add)) }

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.availabilityReads > 0 }
        tapSection(ShellSection.SETTINGS)

        onNodeWithTag(ANKI_LINK_TAG).assertTextEquals(
            "Anki",
            "Anki isn't running, or the AnkiConnect add-on isn't installed.",
        )
        onNodeWithTag(ANKI_LINK_TAG).performScrollTo().performClick()
        onNodeWithTag(ANKI_SETTINGS_TITLE_TAG).assertIsDisplayed()
        onNodeWithTag(ANKI_INSTALL_TAG).performScrollTo().assertIsDisplayed()
        onNodeWithTag(ankiInstallLinkTag(0)).performClick()
        onNodeWithTag(ankiInstallLinkTag(1)).performClick()

        assertEquals(listOf(ANKI_DOWNLOAD_URL, ANKI_ANKICONNECT_URL), opened)
    }

    @Test
    fun availableShowsTheSendAffordancesInBothSurfaces() = runComposeUiTest {
        // The third arm of the matrix (issue #344; ticket #353): with AnkiDroid
        // installed and its API on, the reader and the Vocabulary panel both offer
        // the send, and the list says how selection is entered.
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val bridge = FakeAnkiBridge()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary, anki = bridge)) }
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.availabilityReads > 0 }

        openBook()
        tapWord("On")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(READER_BACK_TAG).performClick()

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertIsDisplayed()
        onNodeWithTag(vocabularyRowTag(key)).performClick()
        onNodeWithTag(ANKI_SEND_TAG).assertIsDisplayed()
        onNodeWithText("Deck Lekto::English").assertIsDisplayed()
    }

    @Test
    fun aDeniedPermissionLeavesTheWordSavedAndShowsOneLine() = runComposeUiTest {
        // The failure matrix (issue #344; ticket #353): a denial abandons the send
        // with one line, keeps the word saved, and opens no setup screen.
        val vocabulary = inMemoryVocabulary()
        val bridge = FakeAnkiBridge(result = AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED))
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary, anki = bridge)) }

        openBook()
        tapWord("On")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(ANKI_SEND_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        onNodeWithText("AnkiDroid access wasn't allowed.").assertIsDisplayed()
        onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        onNodeWithTag(ANKI_SETTINGS_TITLE_TAG).assertDoesNotExist()
        assertEquals(1, vocabulary.all().size, "the word stays saved in Lekto")
    }

    @Test
    fun aDeniedPermissionStopsTheWholeBatchWithOneLine() = runComposeUiTest {
        // A denial is the batch's condition, not a word's: the batch stops and the
        // sheet says it once instead of naming every word it never tried.
        val vocabulary = inMemoryVocabularyForBulkSend()
        val lantern = WordKey("en", "lantern")
        val bridge = FakeAnkiBridge(result = AnkiSendResult.Failed(AnkiFailure.PERMISSION_DENIED))
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(lantern)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(vocabularyRowTag(lantern)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()
        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(ANKI_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(ANKI_RESULT_ABORTED_TAG).assertTextEquals("AnkiDroid access wasn't allowed.")
        onNodeWithText("1 failed").assertIsDisplayed()
        assertEquals(1, bridge.requests.size, "the batch stops at the first refusal")
        assertEquals(2, vocabulary.all().size, "a refusal is not a Vault write")
        assertEquals(
            "AnkiDroid access wasn't allowed.",
            onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )
    }

    @Test
    fun aFailedSendReportsOneLineAndLeavesTheVocabularyAlone() = runComposeUiTest {
        // A provider failure is stated once and never costs the saved word.
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val before = vocabulary.all()
        val bridge = FakeAnkiBridge(result = AnkiSendResult.Failed(AnkiFailure.FAILED))
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(vocabularyRowTag(key)).performClick()
        onNodeWithTag(ANKI_SEND_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        onNodeWithText("Couldn't send to Anki.").assertIsDisplayed()
        assertEquals(before, vocabulary.all(), "a failed send must not change the vocabulary")
    }

    @Test
    fun aSendWhileAnkiIsClosedReportsTheDesktopsLineAndTakesTheActionBack() = runComposeUiTest {
        // A probe never retracts the action, but a send the reader made and that
        // met no bridge does: the live region still says so, and the action stops
        // promising what the next send cannot do (ticket #438; ADR-0068).
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val bridge = FakeAnkiBridge(result = AnkiSendResult.Failed(AnkiFailure.UNAVAILABLE))
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(vocabularyRowTag(key)).performClick()
        onNodeWithTag(ANKI_SEND_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        assertEquals(
            "Anki isn't running, or the AnkiConnect add-on isn't installed.",
            onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )
        // The action goes with the demoted availability, but the send's line stays:
        // it is the only thing that can say why (ticket #438).
        onNodeWithTag(ANKI_SEND_TAG).assertDoesNotExist()
        onNodeWithText("Anki isn't running, or the AnkiConnect add-on isn't installed.").assertIsDisplayed()
    }

    @Test
    fun aFailedSendKeepsItsLineInTheReaderAfterTheActionGoes() = runComposeUiTest {
        // The repro of #438 in the reader: Anki answered once, the reader closes it
        // and sends again. The send fails, availability falls and the action goes;
        // the panel still states the failure for the word it was about.
        val vocabulary = inMemoryVocabulary()
        val bridge = FakeAnkiBridge(result = AnkiSendResult.Failed(AnkiFailure.UNAVAILABLE))
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary, anki = bridge)) }

        openBook()
        tapWord("On")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().isNotEmpty()
        }

        onNodeWithTag(ANKI_SEND_TAG).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }

        onNodeWithTag(ANKI_SEND_TAG).assertDoesNotExist()
        onNodeWithText("Anki isn't running, or the AnkiConnect add-on isn't installed.").assertIsDisplayed()
    }

    @Test
    fun theSameWordSentTwiceIsAlreadyThereTheSecondTime() = runComposeUiTest {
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
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(vocabularyRowTag(key)).performClick()
        onNodeWithTag(ANKI_SEND_TAG).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        onNodeWithText("Added to Anki").assertIsDisplayed()

        onNodeWithTag(ANKI_SEND_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 2 }
        onNodeWithText("Already in this deck").assertIsDisplayed()
        assertEquals(1, vocabulary.all().size)
    }

    @Test
    fun aBulkSelectionReportsItsCountsAndLeavesTheVaultAlone() = runComposeUiTest {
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
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(WordKey("en", "lantern"))).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(vocabularyRowTag(WordKey("en", "lantern"))).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()
        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(ANKI_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("1 added").assertIsDisplayed()
        onNodeWithText("1 already there").assertIsDisplayed()
        onNodeWithText("1 failed").assertIsDisplayed()
        val refused = bridge.requests.last().entry.surface
        onNodeWithTag(ankiResultFailureTag(0)).assertTextEquals("$refused — Couldn't send to Anki.")
        assertEquals(3, bridge.requests.size)
        assertEquals(before, vocabulary.all(), "a batch is not a Vault write")
    }

    @Test
    fun aBulkFallbackIsStatedInTheSheetAndAnnouncement() = runComposeUiTest {
        // The context setting with no context is a fact: the sheet and the live
        // region both say how many words used recognition (ticket #353).
        val vocabulary = inMemoryVocabularyForBulkSend()
        val lantern = WordKey("en", "lantern")
        val bridge = FakeAnkiBridge(
            result = AnkiSendResult.Added(recognition = true, context = false, fallbackToRecognition = true),
        )
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(lantern)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(vocabularyRowTag(lantern)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()
        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(ANKI_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(ANKI_RESULT_FALLBACK_TAG)
            .assertTextEquals("2 words had no context and used recognition cards.")
        assertEquals(
            "2 added, 0 already there, 0 failed, 2 without a context used recognition.",
            onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )
    }

    @Test
    fun aBulkCardLeftActiveIsStatedInTheSheetAndAnnouncement() = runComposeUiTest {
        // The sheet already states the card; the live region speaks the same
        // sentence so the two receipts cannot drift (tickets #434, #438).
        val vocabulary = inMemoryVocabularyForBulkSend()
        val lantern = WordKey("en", "lantern")
        val bridge = FakeAnkiBridge(
            result = AnkiSendResult.Added(
                recognition = true,
                context = true,
                fallbackToRecognition = false,
                suspendFailed = true,
            ),
        )
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(lantern)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(vocabularyRowTag(lantern)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()
        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(ANKI_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(ANKI_RESULT_LEFT_ACTIVE_TAG)
            .assertTextEquals("2 cards couldn't be suspended and are still active.")
        assertEquals(
            "2 added, 0 already there, 0 failed. 2 cards couldn't be suspended and are still active.",
            onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )
    }

    @Test
    fun aSendWhoseCardStayedActiveSaysItInThePanel() = runComposeUiTest {
        // The single send's inline line uses the sheet's wording, because the note
        // landed and only the card the choice did not ask for stayed active
        // (tickets #434, #438).
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val bridge = FakeAnkiBridge(
            result = AnkiSendResult.Added(
                recognition = true,
                context = true,
                fallbackToRecognition = false,
                suspendFailed = true,
            ),
        )
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(vocabularyRowTag(key)).performClick()
        onNodeWithTag(ANKI_SEND_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }
        onNodeWithText("1 card couldn't be suspended and is still active.").assertIsDisplayed()
    }

    @Test
    fun sendIsDisabledWhileItsBatchRunsAndASecondTapStartsNothing() = runComposeUiTest {
        // Send (n) keeps its place and greys while the batch is in flight; the
        // second tap neither starts a second batch nor repeats a word.
        val vocabulary = inMemoryVocabularyForBulkSend()
        val lantern = WordKey("en", "lantern")
        val bridge = GatedAnkiBridge()
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(lantern)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(vocabularyRowTag(lantern)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        onNodeWithTag(VOCABULARY_SELECT_ALL_TAG).performClick()
        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.requests.size == 1 }

        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).assertIsNotEnabled()
        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).performClick()

        bridge.release()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(ANKI_RESULT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(2, bridge.requests.size, "the second tap started nothing")
    }

    @Test
    fun availabilityIsRereadOnResumeSoTheSendActionAppears() = runComposeUiTest {
        // Enabling AnkiDroid's API mid-session must show the affordances without a
        // relaunch (ticket #353).
        val vocabulary = inMemoryVocabulary()
        val bridge = FakeAnkiBridge(availability = AnkiAvailability.UNAVAILABLE)
        val resumes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary, anki = bridge, onResume = resumes)) }

        openBook()
        tapWord("On")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("Saved · Familiar").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Saved · Familiar").assertIsDisplayed()
        assertEquals(0, onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().size)

        bridge.availability = AnkiAvailability.AVAILABLE
        resumes.tryEmit(Unit)

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun availabilityFallingWhileSelectingKeepsTheAffordances() = runComposeUiTest {
        // A probe only raises within a session (ticket #433): Anki closing
        // mid-selection must not retract the bar or the hint under the reader.
        val vocabulary = inMemoryVocabularyForBulkSend()
        val lantern = WordKey("en", "lantern")
        val bridge = FakeAnkiBridge()
        val resumes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary, anki = bridge, onResume = resumes)) }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            bridge.availabilityReads > 0 &&
                onAllNodesWithTag(vocabularyRowTag(lantern)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(vocabularyRowTag(lantern)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertIsDisplayed()

        bridge.availability = AnkiAvailability.UNAVAILABLE
        resumes.tryEmit(Unit)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.availabilityReads > 1 }

        onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertIsDisplayed()
        onNodeWithTag(VOCABULARY_SEND_SELECTED_TAG).assertIsDisplayed()
    }

    @Test
    fun aScreenChangeAnnouncesOneSentence() = runComposeUiTest {
        // The app's one live region speaks a move once (issue #339): opening the
        // book is one Push, so it is one sentence naming the book.
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library)) }

        openBook()

        val region = onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode()
        assertEquals("Reading The Lantern Keeper", region.config[AnnouncementMessage])
        assertEquals(1, region.config[AnnouncementCount], "one move is one sentence")
    }

    @Test
    fun twoIdenticalLevelWritesAreAnnouncedTwice() = runComposeUiTest {
        // The acceptance (issue #339): the words are the same both times, so the
        // counter is what makes the second write reach a screen reader.
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary)) }

        openBook()
        tapWord("On")
        val before = onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementCount]

        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            announcementCount() == before + 1
        }
        assertEquals("Familiar", onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage])

        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            announcementCount() == before + 2
        }
        assertEquals("Familiar", onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage])
    }

    @Test
    fun theReaderHasNoScrollEdge() = runComposeUiTest {
        // The reader is paginated, not scrolled, so the rule never appears there
        // (issue #339).
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library)) }

        openBook()
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()

        onNodeWithTag(SCROLL_EDGE_TAG).assertDoesNotExist()
    }

    @Test
    fun savingAWordThenFinishingTheBookLeadsToItsWords() = runComposeUiTest {
        // The whole loop (issue #280): a word saved while reading remembers the
        // book, the end state reports the book's two numbers, and `See the words`
        // lands on the Vocabulary narrowed to that book.
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply {
            import("lantern.epub", byteArrayOf(1))
            readAt("b1", offset = Int.MAX_VALUE)
        }
        setContent { App(environment(library, vocabulary = vocabulary)) }

        openBook()
        // A word the last page shows, found in the text rather than at a page position.
        tapWord("the")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            vocabulary.all().singleOrNull()?.bookIds == listOf("b1")
        }
        onNodeWithTag(LOOKUP_CLOSE_TAG).performClick()

        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        onNodeWithTag(READER_END_PANEL_TAG).assertIsDisplayed()
        onNodeWithText("1 word from this book").assertIsDisplayed()
        onNodeWithText("0 now known").assertIsDisplayed()

        onNodeWithTag(READER_SEE_WORDS_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(VOCABULARY_TITLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(VOCABULARY_BOOK_CHIP_TAG).assertIsDisplayed()
        onNodeWithTag(vocabularyRowTag(WordKey("en", "the"))).assertIsDisplayed()
    }

    @Test
    fun theMasteryLevelCanBeChangedAfterSaving() = runComposeUiTest {
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary)) }

        openBook()
        tapWord("On")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { vocabulary.all().isNotEmpty() }

        onNodeWithTag(masteryTag(MasteryLevel.LEARNED)).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            vocabulary.all().single().mastery == MasteryLevel.LEARNED
        }
        assertEquals(1, vocabulary.all().size, "changing the level must not add a second entry")
        // The footer follows the fact: the new level, not the old one (issue #279).
        onNodeWithText("Saved · Learned").assertIsDisplayed()
    }

    @Test
    fun aWordSavedInAnEarlierSessionIsShownAsSaved() = runComposeUiTest {
        val vault = InMemoryVaultStore()
        val vocabulary = VaultVocabulary(vault, InMemoryTombstoneStore(), deterministicSeams(), DeviceId("device-a"))
        vocabulary.save(VocabularyEntry(WordKey("en", "on"), "On", mastery = MasteryLevel.LEARNED))
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary)) }

        openBook()
        tapWord("On")

        // The entry survived the restart: the sheet opens on its level.
        onNodeWithText("Saved · Learned").assertIsDisplayed()
        onNodeWithTag(masteryTag(MasteryLevel.LEARNED)).assertIsSelected()
    }

    @Test
    fun savingAnInflectedFormDoesNotCreateASecondEntryForTheLemma() = runComposeUiTest {
        val vocabulary = inMemoryVocabulary()
        // The pack knows "lanterns" resolves to "lantern", so the two spellings
        // share one key.
        val lemmas = LemmaLookup { surface, _ -> if (surface == "lanterns") "lantern" else null }
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary, lemmas = lemmas)) }

        openBook()
        // The word is found in the text, not at a page position, so a page break
        // cannot move the tap away from it.
        tapWord("On")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { vocabulary.all().isNotEmpty() }

        // The word panel is open over the page bar; close it before turning the page.
        onNodeWithTag(LOOKUP_CLOSE_TAG).performClick()
        onNodeWithTag(READER_NEXT_PAGE_TAG).performClick()
        // The book repeats its paragraph, so the same spelling is on page two too:
        // its entry updates in place rather than adding a second one.
        tapWord("On")
        onNodeWithText("Saved · Familiar").assertIsDisplayed()
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).assertIsSelected()
        assertEquals(1, vocabulary.all().size)
    }

    @Test
    fun aRefusedSaveSaysSoAndNoChipClaimsTheSave() = runComposeUiTest {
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
        setContent { App(environment(library, vocabulary = vocabulary)) }

        openBook()
        tapWord("On")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("Couldn't save").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).assertIsNotSelected()
        assertTrue(vocabulary.all().isEmpty(), "the vault refused the write, so no entry may exist")
    }

    @Test
    fun theVocabularyListShowsSavedWordsWithTheirDetails() = runComposeUiTest {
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
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        tapSection(ShellSection.VOCABULARY)

        onNodeWithText("lantern").assertIsDisplayed()
        onNodeWithText("lanterne").assertIsDisplayed()
        onNodeWithText("The lantern burned all night.").assertIsDisplayed()
        onNodeWithTag(vocabularyMasteryTag(WordKey("en", "lantern")), useUnmergedTree = true)
            .assertTextEquals("Learned")
    }

    @Test
    fun theVocabularyListDerivesItsTranslationFromTheInstalledPack() = runComposeUiTest {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(
            VocabularyEntry(
                key = WordKey("en", "blorple"),
                surface = "blorpled",
                translation = "lanterne",
                mastery = MasteryLevel.LEARNED,
            ),
        )
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    dictionary = installedDictionary(),
                    vocabulary = vocabulary,
                    languageSettings = frenchTranslations(),
                ),
            )
        }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("blorper").fetchSemanticsNodes().isNotEmpty()
        }

        // The pack's gloss for the lemma, not the frozen translation the entry kept.
        onNodeWithText("blorper").assertIsDisplayed()
        onNodeWithText("lanterne").assertDoesNotExist()
    }

    @Test
    fun theVocabularyListFallsBackToTheStoredTranslationWhenThePackDoesNotKnowTheWord() = runComposeUiTest {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(WordKey("en", "lantern"), "lantern", translation = "lanterne"))
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    dictionary = installedDictionary(),
                    vocabulary = vocabulary,
                    languageSettings = frenchTranslations(),
                ),
            )
        }

        tapSection(ShellSection.VOCABULARY)
        waitForIdle()

        onNodeWithText("lanterne").assertIsDisplayed()
    }

    @Test
    fun theVocabularyListFallsBackToTheStoredTranslationWithNoPackInstalled() = runComposeUiTest {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(WordKey("en", "blorple"), "blorpled", translation = "lanterne"))
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    dictionary = dictionaryServices(),
                    vocabulary = vocabulary,
                    languageSettings = frenchTranslations(),
                ),
            )
        }

        tapSection(ShellSection.VOCABULARY)
        waitForIdle()

        onNodeWithText("lanterne").assertIsDisplayed()
    }

    @Test
    fun theVocabularyListFallsBackToTheStoredTranslationWhenNoTranslationLanguageIsChosen() = runComposeUiTest {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(WordKey("en", "blorple"), "blorpled", translation = "lanterne"))
        setContent {
            App(environment(InMemoryLibrary(), dictionary = installedDictionary(), vocabulary = vocabulary))
        }

        tapSection(ShellSection.VOCABULARY)
        waitForIdle()

        onNodeWithText("lanterne").assertIsDisplayed()
    }

    @Test
    fun theVocabularySearchesThePackDerivedTranslation() = runComposeUiTest {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(
            VocabularyEntry(WordKey("en", "blorple"), "blorpled", translation = "lanterne"),
        )
        vocabulary.save(VocabularyEntry(WordKey("en", "harbour"), "harbour", translation = "port"))
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    dictionary = installedDictionary(),
                    vocabulary = vocabulary,
                    languageSettings = frenchTranslations(),
                ),
            )
        }

        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("blorper").fetchSemanticsNodes().isNotEmpty()
        }

        // The row searches what it shows: the derived gloss, not the frozen one.
        onNodeWithTag(VOCABULARY_SEARCH_TAG).performTextInput("blorper")

        onNodeWithText("blorpled").assertIsDisplayed()
        onNodeWithText("harbour").assertDoesNotExist()
    }

    @Test
    fun theVocabularyCanBeSearched() = runComposeUiTest {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(WordKey("en", "lantern"), "lantern", mastery = MasteryLevel.LEARNED))
        vocabulary.save(VocabularyEntry(WordKey("en", "harbour"), "harbour", mastery = MasteryLevel.RECOGNIZED))
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        tapSection(ShellSection.VOCABULARY)
        onNodeWithText("lantern").assertIsDisplayed()
        onNodeWithText("harbour").assertIsDisplayed()

        onNodeWithTag(VOCABULARY_SEARCH_TAG).performTextInput("har")

        onNodeWithText("harbour").assertIsDisplayed()
        onNodeWithText("lantern").assertDoesNotExist()
    }

    @Test
    fun aWordOpensInTheContextColumnAtAWideWindow() = runSkikoComposeUiTest(size = Size(1400f, 900f)) {
        // At 1100 dp the word takes the reader's reserved column instead of a sheet
        // floating over the rows (issue #178, docs/design.md §6), and the write is
        // the same seam (ADR-0028).
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        tapSection(ShellSection.VOCABULARY)
        onNodeWithTag(vocabularyRowTag(key)).performClick()

        onNodeWithTag(VOCABULARY_LEVEL_COLUMN_TAG).assertIsDisplayed()
        onNodeWithTag(VOCABULARY_LEVEL_SHEET_TAG).assertDoesNotExist()
        // The row and the column both name the word: the column is the one the
        // sheet's own suite proves the content of.
        onAllNodesWithText("lanterne").assertCountEquals(2)

        onNodeWithTag(vocabularyLevelTag(MasteryLevel.KNOWN)).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            vocabulary.all().single().mastery == MasteryLevel.KNOWN
        }
        onNodeWithTag(vocabularyLevelTag(MasteryLevel.KNOWN)).assertIsSelected()
        // The list's own write speaks through the app's one region (issue #339).
        assertEquals(
            "Known",
            onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementMessage],
        )
    }

    @Test
    fun theVocabularyCanBeFilteredByMastery() = runComposeUiTest {
        val vocabulary = inMemoryVocabulary()
        vocabulary.save(VocabularyEntry(WordKey("en", "lantern"), "lantern", mastery = MasteryLevel.LEARNED))
        vocabulary.save(VocabularyEntry(WordKey("en", "harbour"), "harbour", mastery = MasteryLevel.RECOGNIZED))
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        tapSection(ShellSection.VOCABULARY)
        onNodeWithText("lantern").assertIsDisplayed()
        onNodeWithText("harbour").assertIsDisplayed()

        onNodeWithTag(vocabularyFilterTag(MasteryLevel.LEARNED)).performClick()

        onNodeWithText("lantern").assertIsDisplayed()
        onNodeWithText("harbour").assertDoesNotExist()
    }

    @Test
    fun changingALevelFromTheVocabularyListWritesItToTheVault() = runComposeUiTest {
        // The action a vocabulary list exists for (issue #178): a reader who now
        // knows a word promotes it without finding it again in the text.
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        tapSection(ShellSection.VOCABULARY)
        onNodeWithTag(vocabularyRowTag(key)).performClick()
        onNodeWithTag(VOCABULARY_LEVEL_SHEET_TAG).assertIsDisplayed()
        onNodeWithTag(vocabularyLevelTag(MasteryLevel.KNOWN)).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            vocabulary.all().single().mastery == MasteryLevel.KNOWN
        }
        assertEquals(1, vocabulary.all().size, "changing the level must not add a second entry")
        // The row behind says the new level, and the sheet stays open on it, so a
        // reader can correct twice.
        onNodeWithTag(vocabularyMasteryTag(key), useUnmergedTree = true).assertTextEquals("Known")
        onNodeWithTag(VOCABULARY_LEVEL_SHEET_TAG).assertIsDisplayed()
        onNodeWithTag(vocabularyLevelTag(MasteryLevel.KNOWN)).assertIsSelected()
    }

    @Test
    fun aLevelOutsideTheActiveFilterLeavesTheListAndKeepsTheSheetOpen() = runComposeUiTest {
        // The row vanishing from a narrowed list is the confirmation; there is no
        // toast, and the sheet must not close under the reader's finger (#178).
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", mastery = MasteryLevel.UNKNOWN))
        setContent { App(environment(InMemoryLibrary(), vocabulary = vocabulary)) }

        tapSection(ShellSection.VOCABULARY)
        onNodeWithTag(vocabularyFilterTag(MasteryLevel.UNKNOWN)).performClick()
        onNodeWithTag(vocabularyRowTag(key)).performClick()
        onNodeWithTag(vocabularyLevelTag(MasteryLevel.KNOWN)).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isEmpty()
        }
        onNodeWithTag(VOCABULARY_LEVEL_SHEET_TAG).assertIsDisplayed()
        onNodeWithTag(vocabularyLevelTag(MasteryLevel.KNOWN)).assertIsSelected()
    }

    @Test
    fun anEmptyVocabularyShowsTheInstructionalEmptyState() = runComposeUiTest {
        setContent { App(environment(InMemoryLibrary(), vocabulary = inMemoryVocabulary())) }

        tapSection(ShellSection.VOCABULARY)

        onNodeWithText("No words saved yet", substring = true).assertIsDisplayed()
    }

    @Test
    fun deletingAWordDropsItFromTheReader() = runComposeUiTest {
        val vocabulary = inMemoryVocabulary()
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary)) }

        // Save the first word at a level, then find it in the list.
        openBook()
        tapWord("On")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { vocabulary.all().isNotEmpty() }
        val saved = vocabulary.all().single()

        leaveReader()
        tapSection(ShellSection.VOCABULARY)
        // The delete is a row gesture behind a confirmation now (issue #212): the
        // trash appears on hover, and only the dialog's own action removes the word.
        onNodeWithTag(vocabularyRowTag(saved.key)).performMouseInput { moveTo(center) }
        onNodeWithTag(vocabularyDeleteTag(saved.key)).performClick()
        onNodeWithTag(CONFIRM_DIALOG_CONFIRM_TAG).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { vocabulary.all().isEmpty() }
        // The list recomposes after the write; wait for the empty state before asserting.
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("No words saved yet", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("No words saved yet", substring = true).assertIsDisplayed()

        // Reopening the book, the word is unsaved again — the reader's colour
        // dropped with the entry, so list and text agree.
        tapSection(ShellSection.LIBRARY)
        openBook()
        tapWord("On")

        onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        assertTrue(
            onAllNodesWithText("Save").fetchSemanticsNodes().isEmpty(),
            "the level is the save; no Save word survives",
        )
    }

    @Test
    fun theIndexReachesAttributionAndAboutInOneTap() = runComposeUiTest {
        var opened: String? = null
        setContent { App(environment(InMemoryLibrary(), openUrl = { url -> opened = url })) }

        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(ATTRIBUTION_LINK_TAG).performScrollTo().performClick()
        onNodeWithText("Dictionary data is derived from Wiktionary contributors", substring = true)
            .performScrollTo().assertIsDisplayed()
        onNodeWithTag(ATTRIBUTION_BACK_TAG).performClick()

        // The About row names the version, and its source opens where the platform
        // sends a link (issue #214).
        onNodeWithTag(ABOUT_LINK_TAG).performScrollTo().performClick()
        onNodeWithTag(ABOUT_VERSION_TAG).assertTextEquals("Version $APP_VERSION")
        onNodeWithTag(ABOUT_SOURCE_TAG).performScrollTo().performClick()

        assertEquals(LEKTO_SOURCE_URL, opened)
    }

    @Test
    fun theOfflineModelScreenOpensFromTheTranslationSettings() = runComposeUiTest {
        setContent { App(environment(InMemoryLibrary(), offlineTranslation = offlineTranslationServices())) }

        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(TRANSLATION_LINK_TAG).performScrollTo().performClick()
        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).performScrollTo().performClick()

        onNodeWithTag(TRANSLATION_MODEL_TITLE_TAG).assertIsDisplayed()
    }

    @Test
    fun reachesTheLanguagesSurfaceFromSettings() = runComposeUiTest {
        setContent { App(environment(InMemoryLibrary(), languages = languageCatalog())) }

        openLanguages()

        onNodeWithText("English").assertIsDisplayed()
    }

    @Test
    fun theAppLanguageOffersTheLanguagesTheAppShips() = runComposeUiTest {
        setContent { App(environment(InMemoryLibrary(), languageSettings = InMemoryLanguageSettingsStore())) }

        openAppLanguage()

        onNodeWithTag(appLanguageOptionTag("en")).assertIsDisplayed()
        onNodeWithTag(appLanguageOptionTag("fr")).assertIsDisplayed()
        // A language the app does not ship is never offered.
        onNodeWithTag(appLanguageOptionTag("es")).assertDoesNotExist()
    }

    @Test
    fun choosingAnAppLanguageInSettingsStoresIt() = runComposeUiTest {
        val settings = InMemoryLanguageSettingsStore()
        setContent { App(environment(InMemoryLibrary(), languageSettings = settings)) }

        openAppLanguage()
        onNodeWithTag(appLanguageOptionTag("fr")).performClick()

        assertEquals("fr", settings.load().appLanguage)
        // The whole interface follows the choice without a relaunch (ADR-0034), and
        // the index names it under **App language** once back on the list.
        onNodeWithTag(APP_LANGUAGE_BACK_TAG).performClick()
        onNodeWithTag(SETTINGS_TITLE_TAG).assertIsDisplayed()
        onNodeWithText("français").assertIsDisplayed()
    }

    @Test
    fun theFirstLaunchDefaultsTheAppLanguageToTheDeviceLanguage() = runComposeUiTest {
        val settings = InMemoryLanguageSettingsStore()
        setContent {
            App(environment(InMemoryLibrary(), languageSettings = settings, systemLanguage = "fr"))
        }

        // The default lands with no question and no surface opened.
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { settings.load().appLanguage != null }
        assertEquals("fr", settings.load().appLanguage)
    }

    @Test
    fun theFirstLaunchDefaultsTheAppLanguageToEnglishWhenTheAppDoesNotShipTheDeviceLanguage() = runComposeUiTest {
        val settings = InMemoryLanguageSettingsStore()
        setContent {
            App(environment(InMemoryLibrary(), languageSettings = settings, systemLanguage = "de"))
        }

        waitForIdle()

        assertEquals("en", settings.load().appLanguage)
    }

    @Test
    fun theLanguagesSurfaceOffersOnlyThePublishedTranslationLanguages() = runComposeUiTest {
        setContent { App(environment(InMemoryLibrary(), languages = translationCatalog())) }

        openLanguages()
        onNodeWithTag(TRANSLATION_LANGUAGE_PICKER_TAG).performClick()

        onNodeWithTag(translationLanguageOptionTag("fr")).assertIsDisplayed()
        onNodeWithTag(translationLanguageOptionTag("es")).assertIsDisplayed()
        // English is a Reading language, not one the packs translate into.
        onNodeWithTag(translationLanguageOptionTag("en")).assertDoesNotExist()
    }

    @Test
    fun choosingATranslationLanguageOnTheLanguagesSurfaceStoresIt() = runComposeUiTest {
        val settings = InMemoryLanguageSettingsStore()
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    languages = translationCatalog(),
                    languageSettings = settings,
                ),
            )
        }

        openLanguages()
        onNodeWithTag(TRANSLATION_LANGUAGE_PICKER_TAG).performClick()
        onNodeWithTag(translationLanguageOptionTag("es")).performClick()

        assertEquals("es", settings.load().translationLanguage)
        // The surface shows the choice without a relaunch.
        onNodeWithText("Spanish").assertIsDisplayed()
    }

    @Test
    fun theFirstLaunchDefaultsTheTranslationLanguageToTheDeviceLanguage() = runComposeUiTest {
        val settings = InMemoryLanguageSettingsStore()
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    languages = translationCatalog(),
                    languageSettings = settings,
                    systemLanguage = "fr",
                ),
            )
        }

        openLanguages()

        // The default lands once the manifest is read; no question is asked.
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { settings.load().translationLanguage != null }
        assertEquals("fr", settings.load().translationLanguage)
    }

    @Test
    fun anEnglishDeviceKeepsEnglishForTheInterfaceButTheReaderChoosesTheTranslationLanguage() = runComposeUiTest {
        // The bug this fixes: an English interface must not force English translations.
        val settings = InMemoryLanguageSettingsStore()
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    languages = translationCatalog(),
                    languageSettings = settings,
                    systemLanguage = "en",
                ),
            )
        }

        openLanguages()
        onNodeWithTag(TRANSLATION_LANGUAGE_PICKER_TAG).performClick()
        onNodeWithTag(translationLanguageOptionTag("fr")).performClick()

        assertEquals("en", settings.load().appLanguage)
        assertEquals("fr", settings.load().translationLanguage)
    }

    @Suppress("SleepInsteadOfDelay") // The fetch must block its worker: that is the in-flight window under test.
    @Test
    fun reloadingTheLanguageListRefetchesItWhenNoneIsCached() = runComposeUiTest {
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
        setContent { App(environment(InMemoryLibrary(), languages = catalog)) }

        openLanguages()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("offline").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("English").assertIsDisplayed()
        onNodeWithTag(languageListNotLoadedTag("en")).assertTextEquals("List not loaded.")

        catalog.failure = null
        catalog.onReload = LanguageCatalogState.Available(listOf(testOfferedLanguage("en")))
        onNodeWithTag(LANGUAGES_RELOAD_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("List not loaded.", substring = true).fetchSemanticsNodes().isEmpty()
        }
        onNodeWithText("English").assertIsDisplayed()
        onNodeWithTag(languageListNotLoadedTag("en")).assertDoesNotExist()
    }

    @Test
    fun settingAReaderLevelOnTheLanguagesSurfaceStoresIt() = runComposeUiTest {
        val levels = InMemoryReaderLevels()
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    languages = languageCatalog(),
                    vocabulary = inMemoryVocabulary(),
                    readerLevels = levels,
                ),
            )
        }

        openLanguages()
        onNodeWithTag(languageLevelPickerTag("en")).performClick()
        onNodeWithTag(languageLevelOptionTag("en", CefrLevel.B1)).performClick()

        assertEquals(CefrLevel.B1, levels.levelFor("en"))
    }

    @Test
    fun clearingAReaderLevelOnTheLanguagesSurfaceDeletesIt() = runComposeUiTest {
        val levels = InMemoryReaderLevels(mapOf("en" to CefrLevel.B2))
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    languages = languageCatalog(),
                    vocabulary = inMemoryVocabulary(),
                    readerLevels = levels,
                ),
            )
        }

        openLanguages()
        onNodeWithText("B2").assertIsDisplayed()
        onNodeWithTag(languageLevelPickerTag("en")).performClick()
        onNodeWithTag(languageLevelClearTag("en")).performClick()

        assertNull(levels.levelFor("en"))
    }

    @Test
    fun downloadingDifficultyOnTheLanguagesSurfaceMarksItInstalled() = runComposeUiTest {
        setContent {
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

        openLanguages()
        // The manifest publishes a table for English, so the surface offers its download.
        onNodeWithTag(languageDifficultyDownloadTag("en")).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("Download again").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("is installed", substring = true).assertIsDisplayed()
    }

    @Test
    fun aManifestThatLeavesOneLanguageOpensOnItsPage() = runComposeUiTest {
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideCatalog(),
                    guide = InMemoryGuideProgressStore(),
                    languages = InMemoryLanguageCatalog(
                        LanguageCatalogState.Available(listOf(testOfferedLanguage("en"))),
                    ),
                ),
            )
        }

        onNodeWithText("Once upon a time, a book in black and white…").assertIsDisplayed()
        onNodeWithText("Reading in English").assertDoesNotExist()
        onNodeWithTag(GUIDE_LANGUAGE_LIST_TAG).assertDoesNotExist()
    }

    @Test
    fun aFreshInstallOpensOnTheGuideBeforeTheShell() = runComposeUiTest {
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideCatalog(),
                    guide = InMemoryGuideProgressStore(),
                ),
            )
        }

        onNodeWithText("Which language would you like to learn first?").assertIsDisplayed()
        onNodeWithTag(GUIDE_SKIP_TAG).assertIsDisplayed()
        onNodeWithTag(LIBRARY_TITLE_TAG).assertDoesNotExist()
    }

    @Test
    fun theGuidesSpeakerPronouncesTheDemonstratedWord() = runComposeUiTest {
        val pronouncer = FakePronouncer()
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideCatalog(),
                    guide = InMemoryGuideProgressStore(),
                    pronouncer = pronouncer,
                ),
            )
        }

        openGuideToTheTapScreen()
        tapGuideWord("fisherman")
        onNodeWithTag(PRONOUNCE_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { pronouncer.utterances.isNotEmpty() }
        val (text, language) = pronouncer.utterances.single()
        assertEquals("fisherman", text)
        assertEquals("en", language)
    }

    @Test
    fun theGuidesSpeakerPronouncesTheWordThatWasTapped() = runComposeUiTest {
        val pronouncer = FakePronouncer()
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideCatalog(),
                    guide = InMemoryGuideProgressStore(),
                    pronouncer = pronouncer,
                ),
            )
        }

        openGuideToTheTapScreen()
        tapGuideWord("calm")
        onNodeWithText("→ calme", substring = true).assertExists()
        onNodeWithTag(PRONOUNCE_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { pronouncer.utterances.isNotEmpty() }
        assertEquals(
            listOf<Pair<String, String?>>("calm" to "en"),
            pronouncer.utterances,
            "the sheet speaks the word it shows, never the demonstrated one",
        )
    }

    @Test
    fun savingAnotherWordWritesThatWordToTheVocabulary() = runComposeUiTest {
        val vocabulary = inMemoryVocabulary()
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideCatalog(),
                    guide = InMemoryGuideProgressStore(),
                    vocabulary = vocabulary,
                    readerLevels = InMemoryReaderLevels(),
                ),
            )
        }

        openGuideToTheTapScreen()
        tapGuideWord("calm")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            vocabulary.entryFor(WordKey("en", "calm")) != null
        }
        assertEquals(MasteryLevel.FAMILIAR, vocabulary.entryFor(WordKey("en", "calm"))?.mastery)
        assertNull(
            vocabulary.entryFor(WordKey("en", "fisherman")),
            "the demonstrated word was never tapped, so it was never saved",
        )
        onNodeWithText("Saved · Familiar").assertIsDisplayed()

        onNodeWithTag(masteryTag(MasteryLevel.LEARNED)).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            vocabulary.entryFor(WordKey("en", "calm"))?.mastery == MasteryLevel.LEARNED
        }
        assertEquals(1, vocabulary.all().size, "a level change follows the word the sheet shows")
        onNodeWithText("Saved · Learned").assertIsDisplayed()
    }

    @Test
    fun aReaderWhoSawTheGuideOpensOnTheShell() = runComposeUiTest {
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideCatalog(),
                    guide = InMemoryGuideProgressStore(GuideProgress.SEEN),
                ),
            )
        }

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(LIBRARY_TITLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Which language would you like to learn first?").assertDoesNotExist()
    }

    @Test
    fun aCorruptGuideDocumentReadsAsNotSeen() = runComposeUiTest {
        val files = InMemoryVaultFileSystem()
        files.writeAtomically(JsonGuideProgressStore.PATH, "not json at all".encodeToByteArray())

        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideCatalog(),
                    guide = JsonGuideProgressStore(files),
                ),
            )
        }

        onNodeWithText("Which language would you like to learn first?").assertIsDisplayed()
    }

    @Test
    fun aVaultWithABookDoesNotOpenTheGuide() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("book.txt", ByteArray(0), onProgress = {}) }

        setContent {
            App(
                environment(
                    library,
                    samples = guideCatalog(),
                    guide = InMemoryGuideProgressStore(),
                ),
            )
        }

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(LIBRARY_TITLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Which language would you like to learn first?").assertDoesNotExist()
    }

    @Test
    fun skipLeavesTheGuideForTheShelf() = runComposeUiTest {
        setContent {
            App(
                environment(
                    InMemoryLibrary(),
                    samples = guideCatalog(),
                    guide = InMemoryGuideProgressStore(),
                ),
            )
        }

        onNodeWithTag(GUIDE_SKIP_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(LIBRARY_TITLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Which language would you like to learn first?").assertDoesNotExist()
    }

    @Test
    fun theSettingsRowReopensTheGuideAtTheQuestion() = runComposeUiTest {
        val library = InMemoryLibrary().apply { import("book.txt", ByteArray(0), onProgress = {}) }

        setContent { App(environment(library, samples = guideCatalog())) }

        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(GUIDE_LINK_TAG).performScrollTo().performClick()

        onNodeWithText("Which language would you like to learn first?").assertIsDisplayed()

        onNodeWithTag(guideLanguageRowTag("en")).performClick()
        onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()

        onNodeWithText("Once upon a time, a book in black and white…").assertIsDisplayed()
    }

    @Test
    fun aRelaunchMidGuideOpensOnTheQuestion() = runComposeUiTest {
        // The language answer materialised a sample, but no progress document was
        // completed: the guide records completion only, so the relaunch starts over.
        val library = InMemoryLibrary(samples = guideCatalog()).apply { materialise("en") }

        setContent {
            App(environment(library, guide = InMemoryGuideProgressStore()))
        }

        onNodeWithText("Which language would you like to learn first?").assertIsDisplayed()
    }

    @Test
    fun aReplayReplacesTheSampleWithTheAnsweredLanguage() = runComposeUiTest {
        val library = InMemoryLibrary(
            samples = SampleCatalogContent(
                listOf(guideSample("en"), guideSample("fr").copy(title = "Échantillon français")),
            ),
        )
        library.materialise("en")

        setContent {
            App(
                environment(
                    library,
                    guide = InMemoryGuideProgressStore(GuideProgress.SEEN),
                ),
            )
        }

        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(GUIDE_LINK_TAG).performScrollTo().performClick()
        onNodeWithTag(guideLanguageRowTag("fr")).performScrollTo().performClick()
        onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            library.listing().rowOf(Sample.identityOf("fr"))?.book?.language == "fr"
        }
        onNodeWithTag(GUIDE_SKIP_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("Échantillon français").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Échantillon français").assertIsDisplayed()
    }

    @Test
    fun theLanguageAnswerInstallsBothArtefactsAndTheLanguagesSurfaceShowsThem() = runComposeUiTest {
        val rig = guideDownloadRig()

        setContent { App(rig.environment) }

        // The selection starts the background download on screen 1, before Continue.
        onNodeWithTag(guideLanguageRowTag("en")).performScrollTo().performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("Language pack · English").fetchSemanticsNodes().isNotEmpty()
        }
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("Installed").fetchSemanticsNodes().isNotEmpty()
        }

        assertTrue(rig.tables.downloads > 0, "the difficulty table was installed")
        assertTrue(rig.packs.lastUrl.orEmpty().contains("en-fr"), "the reader's own en→fr pack was installed")

        onNodeWithTag(GUIDE_SKIP_TAG).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(LIBRARY_TITLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        openLanguages()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("Word difficulty is installed.").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Word difficulty is installed.").assertIsDisplayed()
        onNodeWithText("Offline dictionary is installed.", substring = true).assertIsDisplayed()
    }

    @Test
    fun aFailedGuideDownloadSaysSoAndRetries() = runComposeUiTest {
        val rig = guideDownloadRig(failingTable = true)

        setContent { App(rig.environment) }

        onNodeWithTag(guideLanguageRowTag("en")).performScrollTo().performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("The download did not finish. Check your connection.")
                .fetchSemanticsNodes().isNotEmpty()
        }

        rig.tables.failure = null
        onNodeWithTag(GUIDE_DOWNLOAD_RETRY_TAG).performClick()

        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("Installed").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun theShelfAfterTheGuideCarriesNoDownloadLine() = runComposeUiTest {
        // The owner's final directive: the download's home is the guide's language
        // question, where it starts and can be stopped. The shelf the guide hands
        // over to says nothing about it, and the sample's own row is answer enough.
        val rig = guideDownloadRig()

        setContent { App(rig.environment) }

        onNodeWithTag(guideLanguageRowTag("en")).performScrollTo().performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("Installed").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
        onNodeWithTag(GUIDE_SKIP_TAG).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("A Guide Sample").fetchSemanticsNodes().isNotEmpty()
        }

        onNodeWithText("A Guide Sample").assertIsDisplayed()
        onNodeWithTag(GUIDE_DOWNLOAD_TAG).assertDoesNotExist()
    }

    /** Taps one of the shell's four sections: the bar on a phone, the column on desktop (issue #185). */
    private fun ComposeUiTest.tapSection(section: ShellSection) {
        onNodeWithTag(shellSectionTag(section)).performClick()
    }

    /** Leaves the reader for the shelf through its own back control, an icon in its band (issue #185). */
    private fun ComposeUiTest.leaveReader() {
        onNodeWithTag(READER_BACK_TAG).performClick()
    }

    /**
     * Reaches the **Languages** surface: an entry inside Settings now that the
     * shell owns the sections, so the way in is Settings and its doorway
     * (ADR-0034, issue #185).
     */
    private fun ComposeUiTest.openLanguages() {
        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(LANGUAGES_LINK_TAG).performScrollTo().performClick()
    }

    /** Reaches the **App language** screen from Settings and its row (issue #214). */
    private fun ComposeUiTest.openAppLanguage() {
        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(APP_LANGUAGE_LINK_TAG).performScrollTo().performClick()
    }

    /**
     * Waits until the bridge's availability read has reached the **Anki** row
     * (ticket #352): the read runs on the injected dispatcher, so the row is
     * inert for the first frames even when a driver is wired.
     */
    @OptIn(ExperimentalTestApi::class)
    private fun ComposeUiTest.awaitAnkiRowEnabled() {
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            runCatching { onNodeWithTag(ANKI_LINK_TAG).assertIsEnabled() }.isSuccess
        }
    }

    /**
     * Asserts the whole availability matrix for one unavailable state (issue #344;
     * tickets #353, #436): no send in the reader, no send in the Vocabulary panel,
     * no hint and no selection entry point, while the Settings row stays visible
     * and opens the screen that says what to install.
     */
    @OptIn(ExperimentalTestApi::class)
    private fun ComposeUiTest.assertAnkiUnavailable(availability: AnkiAvailability) {
        val vocabulary = inMemoryVocabulary()
        val key = WordKey("en", "lantern")
        vocabulary.save(VocabularyEntry(key, "lantern", translation = "lanterne", mastery = MasteryLevel.RECOGNIZED))
        val bridge = FakeAnkiBridge(availability = availability)
        val library = InMemoryLibrary().apply { import("lantern.epub", byteArrayOf(1)) }
        setContent { App(environment(library, vocabulary = vocabulary, anki = bridge)) }
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { bridge.availabilityReads > 0 }

        assertNoReaderSend(availability)
        assertNoVocabularySend(key, availability)
        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(ANKI_LINK_TAG).performScrollTo().assertIsDisplayed().performClick()
        onNodeWithTag(ANKI_SETTINGS_TITLE_TAG).assertIsDisplayed()
    }

    /** The reader's saved word offers no send with [availability] (ticket #353). */
    @OptIn(ExperimentalTestApi::class)
    private fun ComposeUiTest.assertNoReaderSend(availability: AnkiAvailability) {
        openBook()
        tapWord("On")
        onNodeWithTag(masteryTag(MasteryLevel.FAMILIAR)).performClick()
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithText("Saved · Familiar").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Saved · Familiar").assertIsDisplayed()
        assertEquals(
            0,
            onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().size,
            "the reader hides the send with $availability",
        )
        onNodeWithTag(READER_BACK_TAG).performClick()
    }

    /** The Vocabulary list offers no send, hint or selection with [availability] (ticket #353). */
    @OptIn(ExperimentalTestApi::class)
    private fun ComposeUiTest.assertNoVocabularySend(key: WordKey, availability: AnkiAvailability) {
        tapSection(ShellSection.VOCABULARY)
        waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
            onAllNodesWithTag(vocabularyRowTag(key)).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(VOCABULARY_SELECTION_HINT_TAG).assertDoesNotExist()
        onNodeWithTag(vocabularyRowTag(key)).performClick()
        onNodeWithTag(VOCABULARY_LEVEL_SHEET_TAG).assertIsDisplayed()
        assertEquals(
            0,
            onAllNodesWithTag(ANKI_SEND_TAG).fetchSemanticsNodes().size,
            "the Vocabulary panel hides the send with $availability",
        )
        onNodeWithTag(VOCABULARY_LEVEL_CLOSE_TAG).performClick()
        onNodeWithTag(vocabularyRowTag(key)).performTouchInput {
            down(center)
            advanceEventTime(500)
            up()
        }
        onNodeWithTag(VOCABULARY_SELECTION_BAR_TAG).assertDoesNotExist()
    }

    /** Reaches the **LLM provider** screen through **Translation**, its single door (issue #377). */
    private fun ComposeUiTest.openProvider() {
        tapSection(ShellSection.SETTINGS)
        onNodeWithTag(TRANSLATION_LINK_TAG).performScrollTo().performClick()
        onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).performScrollTo().performClick()
    }

    /** Reaches the **Vault and sync** screen from Settings and its doorway (issue #213). */
    private fun ComposeUiTest.openVault() {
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
        samples = guideCatalog(),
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
private fun guideCatalog(): SampleCatalogContent = SampleCatalogContent(listOf(guideSample()))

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

/** The colour the journey test chooses for **Familiar**: a magenta no shipped ramp paints. */
private val ChosenMasteryColour = Color(0xFFC81E7A)

/** Whether [this] capture paints [colour] anywhere, within the capture's rounding. */
private fun ImageBitmap.containsColour(colour: Color): Boolean {
    val pixels = toPixelMap()
    return (0 until pixels.width).any { x ->
        (0 until pixels.height).any { y ->
            val pixel = pixels[x, y]
            abs(pixel.red - colour.red) <= COLOUR_TOLERANCE &&
                abs(pixel.green - colour.green) <= COLOUR_TOLERANCE &&
                abs(pixel.blue - colour.blue) <= COLOUR_TOLERANCE
        }
    }
}

/** Two 8-bit channels' worth of slack for the capture's rounding. */
private const val COLOUR_TOLERANCE = 2f / 255f

/** [library] with the sample catalogue's books shipped into it, when it is the in-memory shelf. */
private fun shelfWithSamples(library: Library, samples: SampleCatalogContent?): Library = library.let { target ->
    if (target is InMemoryLibrary && samples != null) target.apply { shipSamples(samples) } else target
}

/**
 * The reader's seam over the same fake, built the way the composition root builds
 * it over the real owners (issue #408).
 */
private fun readerSessions(shelf: Library, changes: LocalChanges): BookSessions =
    (shelf as? BookSessions)?.let { seam -> bookSessions(seam, null, changes) } ?: BookSessions.None

@Suppress("LongParameterList") // The environment's inputs are independent; a bundle would only hide that.
internal fun environment(
    library: Library,
    samples: SampleCatalogContent? = null,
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
    masteryPalette: MasteryPaletteStore? = null,
    lemmas: LemmaLookup = LemmaLookup.None,
    secrets: SecretStore? = null,
    llm: LlmServices? = null,
    offlineTranslation: OfflineTranslationServices? = null,
    sync: SyncServices? = null,
    anki: AnkiBridge? = null,
    ankiSettings: AnkiSettingsStore? = null,
    onResume: Flow<Unit> = emptyFlow(),
): AppEnvironment {
    val changes = LocalChanges()
    val shelf = shelfWithSamples(library, samples)
    val sessions = readerSessions(shelf, changes)
    return AppEnvironment(
        segmenter = WhitespaceTextSegmenter(),
        library = shelf,
        books = sessions,
        changes = changes,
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
        masteryPalette = masteryPalette,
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
        anki = anki, ankiSettings = ankiSettings,
        ankiAvailability = AnkiAvailabilityPolicy.STICKY,
        ankiUnavailable = desktopAnkiUnavailable,
        onResume = onResume,
    )
}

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
 * Sync services over [vault] and [target], turned on with a stored password, so
 * composing the app runs a sync; the test seeds [target] with what another device
 * pushed.
 */
private fun enabledSyncServices(vault: InMemoryVaultStore, target: InMemorySyncTarget): SyncServices = SyncServices(
    settings = InMemorySyncSettingsStore(
        SyncSettings(serverUrl = "https://cloud.example.test/dav", username = "reader", enabled = true),
    ),
    target = { _, _ -> target },
    engine = { chosen ->
        SyncEngine(
            vault,
            InMemoryTombstoneStore(),
            InMemoryRemoteIndexStore(),
            chosen,
            TestClock(),
        )
    },
    outcomes = InMemorySyncOutcomeStore(),
)

/**
 * Waits until the reader is past the start of the book. The bar reports
 * **Reading progress**, not a page number (ADR-0040), so "page 2" is "past the
 * start", and the percentage it shows is what the caller can compare.
 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.awaitPastTheFirstPage(): Int {
    waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) { readerProgress() > 0 }
    return readerProgress()
}

/** The **Reading progress** the position line shows, as a whole percentage. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.readerProgress(): Int {
    val text = onNodeWithTag(READER_POSITION_TAG).fetchSemanticsNode()
        .config[SemanticsProperties.Text]
        .joinToString(" ") { line -> line.text }
    return Regex("(\\d+)\\s*%").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: -1
}

/** How many sentences the app's one live region has spoken (issue #339). */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.announcementCount(): Int =
    onNodeWithTag(ANNOUNCEMENTS_TAG).fetchSemanticsNode().config[AnnouncementCount]

/**
 * Opens the one book every test imports and waits for its reader.
 *
 * Opening runs on the injected dispatcher, so on a loaded machine the reader is
 * not on screen when the click returns; a test that drove it at once would fail
 * on timing rather than behaviour (issue #194).
 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.openBook() {
    onNodeWithText("The Lantern Keeper").performClick()
    waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
        onAllNodesWithTag(READER_PAGE_TAG).fetchSemanticsNodes().isNotEmpty()
    }
}

/** Types [query] into the Library's search field, which the screen owns as view state. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.typeSearch(query: String) {
    onNodeWithTag(LIBRARY_SEARCH_TAG).performTextInput(query)
}

/**
 * Clicks [surface] where the page draws it, read from the text's own layout: a
 * page break moves a word, so its position is not a fixture. The first
 * occurrence on the page is the one clicked.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("MagicNumber") // A few points into the word, so the click lands on its glyphs.
private fun ComposeUiTest.tapWord(surface: String) {
    waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
        onAllNodesWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNodes().isNotEmpty()
    }
    val page = onNodeWithTag(READER_PAGE_TAG).fetchSemanticsNode().boundsInRoot
    val text = onNodeWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNode()
    val shown = text.config[SemanticsProperties.Text].joinToString("") { line -> line.text }
    val results = mutableListOf<TextLayoutResult>()
    text.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    val layout = results.first()
    val at = shown.indexOf(surface).takeIf { index -> index >= 0 }
        ?: error("the page does not show $surface: $shown")
    val box = layout.getBoundingBox(at)
    val origin = text.boundsInRoot.topLeft
    onNodeWithTag(READER_PAGE_TAG).performMouseInput {
        click(
            Offset(
                origin.x - page.left + box.left + box.width / 2f,
                origin.y - page.top + box.top + box.height / 2f,
            ),
        )
    }
}

/**
 * Answers the language question and walks the page's two beats to the tap screen,
 * where a word can be tapped (issue #277's sixth review).
 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.openGuideToTheTapScreen() {
    onNodeWithTag(guideLanguageRowTag("en")).performClick()
    onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
    onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
    onNodeWithTag(GUIDE_CONTINUE_TAG).performClick()
    waitForIdle()
}

/**
 * Clicks [surface] where the guide's embedded page draws it (issue #277's
 * feedback): the block keeps the reader's layout, so its word positions are the
 * text's, not a fixture.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("MagicNumber") // A few points into the word, so the click lands on its glyphs.
private fun ComposeUiTest.tapGuideWord(surface: String) {
    waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
        onAllNodesWithTag(GUIDE_PAGE_TEXT_TAG).fetchSemanticsNodes().isNotEmpty()
    }
    val page = onNodeWithTag(GUIDE_PAGE_TAG).fetchSemanticsNode().boundsInRoot
    val text = onNodeWithTag(GUIDE_PAGE_TEXT_TAG).fetchSemanticsNode()
    val shown = text.config[SemanticsProperties.Text].joinToString("") { line -> line.text }
    val results = mutableListOf<TextLayoutResult>()
    text.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    val layout = results.first()
    val at = shown.indexOf(surface).takeIf { index -> index >= 0 }
        ?: error("the page does not show $surface: $shown")
    val box = layout.getBoundingBox(at)
    val origin = text.boundsInRoot.topLeft
    onNodeWithTag(GUIDE_PAGE_TAG).performMouseInput {
        click(
            Offset(
                origin.x - page.left + box.left + box.width / 2f,
                origin.y - page.top + box.top + box.height / 2f,
            ),
        )
    }
}

/** Long-presses the first word link and drags across the line, selecting a phrase. */
@OptIn(ExperimentalTestApi::class)
@Suppress("MagicNumber") // The long-press delay and the drag distance are the test's parameters.
private fun ComposeUiTest.selectFirstPhrase() {
    waitUntil(timeoutMillis = AWAIT_DISPATCHED_WORK_MILLIS) {
        onAllNodesWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNodes().isNotEmpty()
    }
    val page = onNodeWithTag(READER_PAGE_TAG).fetchSemanticsNode().boundsInRoot
    val text = onNodeWithTag(READER_PAGE_TEXT_TAG).fetchSemanticsNode().boundsInRoot
    val start = Offset(text.left - page.left + 8f, text.top - page.top + 8f)
    onNodeWithTag(READER_PAGE_TAG).performTouchInput {
        down(start)
        advanceEventTime(1000)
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

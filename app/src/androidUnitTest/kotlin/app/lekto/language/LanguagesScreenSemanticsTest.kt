package app.lekto.language

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import app.lekto.core.CefrLevel
import app.lekto.core.dictionary.DictionaryPackState
import app.lekto.core.difficulty.DifficultyState
import app.lekto.core.language.OfferedArtifact
import app.lekto.core.language.OfferedDictionary
import app.lekto.dictionary.DictionaryUiState
import app.lekto.difficulty.DifficultyUiState
import app.lekto.testkit.testDifficultyMetadata
import app.lekto.testkit.testOfferedArtifact
import app.lekto.testkit.testOfferedDictionary
import app.lekto.testkit.testOfferedLanguage
import app.lekto.testkit.testPackMetadata
import app.lekto.text.AppMessage
import app.lekto.ui.SNACKBAR_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The **Languages** surface on a **simulated Android runtime** (issues #146,
 * #147): the same-named twin of `app/desktopTest`'s
 * `LanguagesScreenSemanticsTest`, so the parity rule (issue #73) sees the two
 * lanes together. The listing, each language's **Reader level** picker with its
 * **not set** choice, the honest empty state with its **Reload list** action, the
 * fetch progress and failure, and leaving are the same behaviours the desktop
 * lane proves, on the runtime the app ships on.
 *
 * The list is a `LazyColumn` keyed by the language tag — a `String`, which the
 * platform can save — so this lane also guards the key rule issue #69 learned.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // `android-compileSdk`; Robolectric 4.16 supports API 36.
// One behaviour, one test; splitting the class hides the surface's contract.
@Suppress("TooManyFunctions", "LargeClass")
class LanguagesScreenSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun listsTheOfferedLanguagesByName() {
        render(LanguagesUiState(languages = listOf(testOfferedLanguage("en"), testOfferedLanguage("fr"))))

        compose.onNodeWithText("Languages").assertIsDisplayed()
        compose.onNodeWithText("English").assertIsDisplayed()
        compose.onNodeWithText("French").assertIsDisplayed()
        compose.onNodeWithTag(LANGUAGES_RELOAD_TAG).assertIsDisplayed()
    }

    @Test
    fun theLanguagesSectionExplainsWhatTheDownloadsDo() {
        render(LanguagesUiState(languages = listOf(testOfferedLanguage("en"))))

        compose.onNodeWithText("By language").assertIsDisplayed()
        compose.onNodeWithText("Word difficulty colours each word", substring = true).assertIsDisplayed()
        compose.onNodeWithText("the offline dictionary looks words up with no network", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun reloadingIsOfferedEvenWhenTheListIsShown() {
        var reloaded = false
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"))),
            onReload = { reloaded = true },
        )

        compose.onNodeWithTag(LANGUAGES_RELOAD_TAG).performClick()

        assertTrue(reloaded)
    }

    @Test
    fun theReloadActionIsCentredWithTheTitle() {
        render(LanguagesUiState(languages = listOf(testOfferedLanguage("en"))))

        val title = compose.onNodeWithTag(LANGUAGES_TITLE_TAG).getBoundsInRoot()
        val reload = compose.onNodeWithTag(LANGUAGES_RELOAD_TAG).getBoundsInRoot()

        val titleCentre = (title.top.value + title.bottom.value) / 2f
        val reloadCentre = (reload.top.value + reload.bottom.value) / 2f
        assertTrue(
            "the reload action must share the title's centre line: $reload against $title",
            titleCentre - reloadCentre in -CENTRE_TOLERANCE..CENTRE_TOLERANCE,
        )
    }

    @Test
    fun withNoLanguagesItSaysSoAndOffersAReload() {
        var reloaded = false
        render(LanguagesUiState(), onReload = { reloaded = true })

        compose.onNodeWithText("hasn't loaded the list of languages", substring = true).assertIsDisplayed()
        compose.onNodeWithTag(LANGUAGES_RELOAD_TAG).performClick()

        assertTrue(reloaded)
    }

    @Test
    fun aRosterLanguageWithNoManifestShowsListNotLoaded() {
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"), testOfferedLanguage("fr"))),
            levels = mapOf("fr" to CefrLevel.B2),
        )

        compose.onNodeWithTag(languageListNotLoadedTag("en")).assertTextEquals("List not loaded.")
        compose.onNodeWithTag(languageListNotLoadedTag("fr")).assertTextEquals("List not loaded.")
        compose.onNodeWithTag(languageDifficultyDownloadTag("en")).assertDoesNotExist()
        compose.onNodeWithTag(languageLevelPickerTag("fr")).assertIsDisplayed()
        compose.onNodeWithText("B2").assertIsDisplayed()
    }

    @Test
    fun anAvailableButEmptyListSaysSoHonestly() {
        render(LanguagesUiState(available = true))

        compose.onNodeWithText("doesn't offer any languages", substring = true).assertIsDisplayed()
        compose.onNodeWithTag(LANGUAGES_RELOAD_TAG).assertIsDisplayed()
    }

    @Test
    fun reloadingDisablesTheActionAndReportsProgress() {
        render(LanguagesUiState(reloading = true))

        compose.onNodeWithText("Loading the language list", substring = true).assertIsDisplayed()
        compose.onNodeWithTag(LANGUAGES_RELOAD_TAG).assertIsNotEnabled()
    }

    @Test
    fun aFetchFailureIsShownHonestly() {
        render(LanguagesUiState(error = AppMessage.core("The language list couldn't be loaded.")))

        compose.onNodeWithText("The language list couldn't be loaded.").assertIsDisplayed()
    }

    @Test
    fun goingBackRaisesTheAction() {
        var backed = false
        render(LanguagesUiState(), onBack = { backed = true })

        compose.onNodeWithTag(LANGUAGES_BACK_TAG).performClick()

        assertTrue(backed)
    }

    @Test
    fun eachLanguageShowsAReaderLevelPicker() {
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"), testOfferedLanguage("fr"))),
            levels = mapOf("fr" to CefrLevel.B2),
        )

        compose.onNodeWithTag(languageLevelPickerTag("en")).assertIsDisplayed()
        compose.onNodeWithText("Not set").assertIsDisplayed()
        compose.onNodeWithTag(languageLevelPickerTag("fr")).assertIsDisplayed()
        compose.onNodeWithText("B2").assertIsDisplayed()
    }

    @Test
    fun eachLanguageExposesItsStateAndItsAction() {
        render(
            LanguagesUiState(
                languages = listOf(
                    testOfferedLanguage(
                        "en",
                        difficulty = testOfferedArtifact(DIFFICULTY),
                        dictionaries = listOf(PAIR),
                    ),
                ),
                available = true,
            ),
            difficulty = mapOf("en" to DifficultyUiState(status = DifficultyState.NotInstalled)),
            dictionaries = mapOf(DICTIONARY to DictionaryUiState(status = DictionaryPackState.NotInstalled)),
        )

        compose.onNodeWithTag(languageRowTag("en")).assertIsDisplayed()
        compose.onNodeWithTag(languageDifficultyStateTag("en")).assertTextEquals("Word difficulty isn't installed.")
        compose.onNodeWithText("English → French", substring = true).assertIsDisplayed()
        compose.onNodeWithTag(languageDictionaryStateTag(DICTIONARY)).assertTextEquals(
            "English → French · Offline dictionary isn't installed.",
        )
        compose.onNodeWithTag(languageDifficultyDownloadTag("en")).assertTextEquals("Download")
        compose.onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).assertTextEquals("Download")
    }

    @Test
    fun aDownloadShowsThePublishedSize() {
        render(
            LanguagesUiState(
                languages = listOf(
                    testOfferedLanguage(
                        "en",
                        difficulty = testOfferedArtifact(DIFFICULTY, sizeBytes = 12_345_678),
                        dictionaries = listOf(
                            testOfferedDictionary("fr", DICTIONARY, sizeBytes = 2_000_000),
                        ),
                    ),
                ),
                available = true,
            ),
        )

        compose.onNodeWithTag(languageDifficultyDownloadTag("en")).assertTextEquals("Download 12 MB")
        compose.onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).assertTextEquals("Download 2 MB")
    }

    @Test
    fun aMissingArtifactAndACorruptOneReadAndActDifferently() {
        render(
            LanguagesUiState(
                languages = listOf(
                    testOfferedLanguage(
                        "en",
                        difficulty = testOfferedArtifact(DIFFICULTY),
                        dictionaries = listOf(PAIR),
                    ),
                ),
                available = true,
            ),
            difficulty = mapOf("en" to DifficultyUiState(status = DifficultyState.NotInstalled)),
            dictionaries = mapOf(
                DICTIONARY to DictionaryUiState(status = DictionaryPackState.Corrupt("file is not a database")),
            ),
        )

        compose.onNodeWithTag(languageDifficultyStateTag("en")).assertTextEquals("Word difficulty isn't installed.")
        compose.onNodeWithTag(languageDifficultyDownloadTag("en")).assertTextEquals("Download")
        compose.onNodeWithTag(languageDictionaryStateTag(DICTIONARY)).assertTextEquals(
            "English → French · Offline dictionary is damaged.",
        )
        compose.onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).assertTextEquals("Download again")
    }

    @Test
    fun aLevelIsReadByItsBaseTag() {
        // The level is keyed by the language's base tag, so an offered tag with a
        // subtag still shows the level set for its base (CONTEXT.md, "Reading language").
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("pt-BR"))),
            levels = mapOf("pt" to CefrLevel.B1),
        )

        compose.onNodeWithText("B1").assertIsDisplayed()
    }

    @Test
    fun choosingALevelRaisesTheSetAction() {
        var chosen: Pair<String, CefrLevel>? = null
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"))),
            onSetLevel = { language, level -> chosen = language to level },
        )

        compose.onNodeWithTag(languageLevelPickerTag("en")).performClick()
        compose.onNodeWithTag(languageLevelOptionTag("en", CefrLevel.B1)).performClick()

        assertEquals("en" to CefrLevel.B1, chosen)
    }

    @Test
    fun choosingNotSetRaisesTheClearAction() {
        var cleared: String? = null
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"))),
            levels = mapOf("en" to CefrLevel.B2),
            onClearLevel = { language -> cleared = language },
        )

        compose.onNodeWithText("B2").assertIsDisplayed()
        compose.onNodeWithTag(languageLevelPickerTag("en")).performClick()
        compose.onNodeWithTag(languageLevelClearTag("en")).performClick()

        assertEquals("en", cleared)
    }

    @Test
    fun eachLanguageShowsItsDifficultyTableState() {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", difficulty = testOfferedArtifact(DIFFICULTY))),
                available = true,
            ),
            difficulty = mapOf("en" to DifficultyUiState(status = DifficultyState.Ready(testDifficultyMetadata()))),
        )

        compose.onNodeWithText("is installed", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Download again").assertIsDisplayed()
    }

    @Test
    fun aDownloadIsOfferedWhereTheManifestPublishesATable() {
        var chosen: Pair<String, OfferedArtifact>? = null
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", difficulty = testOfferedArtifact(DIFFICULTY))),
                available = true,
            ),
            onDownloadDifficulty = { language, artifact -> chosen = language to artifact },
        )

        compose.onNodeWithTag(languageDifficultyDownloadTag("en")).performClick()

        // The download carries the manifest's own artefact, not a name re-derived here.
        assertEquals("en" to testOfferedArtifact(DIFFICULTY), chosen)
    }

    @Test
    fun aLanguageWithNoPublishedTableSaysSoAndOffersNoDownload() {
        render(LanguagesUiState(languages = listOf(testOfferedLanguage("fr")), available = true))

        compose.onNodeWithText("doesn't publish word-difficulty data", substring = true).assertIsDisplayed()
        compose.onNodeWithTag(languageDifficultyDownloadTag("fr")).assertDoesNotExist()
    }

    @Test
    fun downloadingDifficultyShowsProgressAndDisablesTheAction() {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", difficulty = testOfferedArtifact(DIFFICULTY))),
                available = true,
            ),
            difficulty = mapOf("en" to DifficultyUiState(installing = true)),
        )

        compose.onNodeWithText("Downloading…").assertIsDisplayed()
        compose.onNodeWithTag(languageDifficultyDownloadTag("en")).assertIsNotEnabled()
    }

    @Test
    fun aDifficultyFailureShowsAndDismisses() {
        var dismissed: String? = null
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", difficulty = testOfferedArtifact(DIFFICULTY))),
                available = true,
            ),
            difficulty = mapOf("en" to DifficultyUiState(error = AppMessage.core("The download failed."))),
            onDismissDifficultyError = { language -> dismissed = language },
        )

        compose.onNodeWithText("English · The download failed.").assertIsDisplayed()
        compose.onNodeWithTag(SNACKBAR_TAG).performTouchInput { swipeLeft() }

        assertEquals("en", dismissed)
    }

    @Test
    fun theFirstVisibleFailureIsTheOneShown() {
        render(
            LanguagesUiState(
                languages = listOf(
                    testOfferedLanguage("en", difficulty = testOfferedArtifact(DIFFICULTY)),
                    testOfferedLanguage("fr", difficulty = testOfferedArtifact(DIFFICULTY)),
                ),
                available = true,
            ),
            difficulty = mapOf(
                "fr" to DifficultyUiState(error = AppMessage.core("The French table failed.")),
                "en" to DifficultyUiState(error = AppMessage.core("The English table failed.")),
            ),
        )

        compose.onNodeWithText("English · The English table failed.").assertIsDisplayed()
    }

    @Test
    fun eachPublishedDictionaryIsLabelledByItsPair() {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", dictionaries = listOf(PAIR))),
                available = true,
            ),
        )

        compose.onNodeWithText("English → French", substring = true).assertIsDisplayed()
    }

    @Test
    fun eachDictionaryShowsItsState() {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", dictionaries = listOf(PAIR))),
                available = true,
            ),
            dictionaries = mapOf(
                DICTIONARY to DictionaryUiState(status = DictionaryPackState.Ready(testPackMetadata())),
            ),
        )

        compose.onNodeWithText("is installed", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Download again").assertIsDisplayed()
    }

    @Test
    fun anIncompatibleDictionaryTellsTheUserToDownloadAgain() {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", dictionaries = listOf(PAIR))),
                available = true,
            ),
            dictionaries = mapOf(
                DICTIONARY to DictionaryUiState(status = DictionaryPackState.Incompatible(found = 9, expected = 1)),
            ),
        )

        compose.onNodeWithText("format 9", substring = true).assertIsDisplayed()
        compose.onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).assertTextEquals("Download again")
    }

    @Test
    fun aCorruptDictionaryTellsTheUserToDownloadAgain() {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", dictionaries = listOf(PAIR))),
                available = true,
            ),
            dictionaries = mapOf(
                DICTIONARY to DictionaryUiState(status = DictionaryPackState.Corrupt("file is not a database")),
            ),
        )

        compose.onNodeWithText("damaged", substring = true).assertIsDisplayed()
    }

    @Test
    fun aDownloadIsOfferedWhereTheManifestPublishesAPair() {
        var chosen: Triple<String, String, OfferedArtifact>? = null
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", dictionaries = listOf(PAIR))),
                available = true,
            ),
            onDownloadDictionary = { reading, translation, artifact ->
                chosen = Triple(reading, translation, artifact)
            },
        )

        compose.onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).performClick()

        // The download carries the pair and the manifest's own artefact.
        assertEquals(Triple("en", "fr", testOfferedArtifact(DICTIONARY)), chosen)
    }

    @Test
    fun aLanguageWithNoPublishedDictionarySaysSoAndOffersNoDownload() {
        render(LanguagesUiState(languages = listOf(testOfferedLanguage("fr")), available = true))

        compose.onNodeWithText("doesn't publish an offline dictionary", substring = true).assertIsDisplayed()
        compose.onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).assertDoesNotExist()
    }

    @Test
    fun downloadingADictionaryShowsProgressAndDisablesTheAction() {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", dictionaries = listOf(PAIR))),
                available = true,
            ),
            dictionaries = mapOf(DICTIONARY to DictionaryUiState(installing = true)),
        )

        compose.onNodeWithText("Downloading…").assertIsDisplayed()
        compose.onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).assertIsNotEnabled()
    }

    @Test
    fun aDictionaryFailureShowsAndDismisses() {
        var dismissed: String? = null
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", dictionaries = listOf(PAIR))),
                available = true,
            ),
            dictionaries = mapOf(
                DICTIONARY to DictionaryUiState(error = AppMessage.core("The dictionary download failed.")),
            ),
            onDismissDictionaryError = { artifact -> dismissed = artifact },
        )

        compose.onNodeWithText("English → French · The dictionary download failed.").assertIsDisplayed()
        compose.onNodeWithTag(SNACKBAR_TAG).performTouchInput { swipeLeft() }

        assertEquals(DICTIONARY, dismissed)
    }

    @Test
    fun theSurfaceOffersOnlyThePublishedTranslationLanguages() {
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"))),
            translationLanguages = listOf("fr", "es"),
        )

        compose.onNodeWithText("Translation language").assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_LANGUAGE_PICKER_TAG).assertIsDisplayed()
    }

    @Test
    fun choosingATranslationLanguageRaisesTheAction() {
        var chosen: String? = null
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"))),
            translationLanguages = listOf("fr", "es"),
            onSetTranslationLanguage = { language -> chosen = language },
        )

        compose.onNodeWithTag(TRANSLATION_LANGUAGE_PICKER_TAG).performClick()
        compose.onNodeWithTag(translationLanguageOptionTag("es")).performClick()

        assertEquals("es", chosen)
    }

    @Test
    fun theChosenTranslationLanguageIsShownByName() {
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"))),
            translationLanguage = "fr",
            translationLanguages = listOf("fr", "es"),
        )

        compose.onNodeWithText("French").assertIsDisplayed()
    }

    @Test
    fun withNoPublishedTranslationLanguageNoPickerIsOffered() {
        render(LanguagesUiState(languages = listOf(testOfferedLanguage("en"))))

        compose.onNodeWithTag(TRANSLATION_LANGUAGE_PICKER_TAG).assertDoesNotExist()
    }

    @Test
    fun attributionIsReachable() {
        var opened = false
        render(LanguagesUiState(), onOpenAttribution = { opened = true })

        compose.onNodeWithTag(LANGUAGES_ATTRIBUTION_TAG).performClick()

        assertTrue(opened)
    }
}

/** The manifest's published difficulty asset name for English. */
private const val DIFFICULTY: String = "lekto-difficulty-en.sqlite.gz"

/** The manifest's published English → French dictionary asset name. */
private const val DICTIONARY: String = "lekto-dictionary-en-fr.sqlite.gz"

/** The English → French dictionary pair the manifest publishes, as the surface reads it. */
private val PAIR: OfferedDictionary = testOfferedDictionary(translationLanguage = "fr", name = DICTIONARY)

/** How far a control's centre may sit from the title's while still reading as one line. */
private const val CENTRE_TOLERANCE = 2f

/** Renders the Languages surface in the app theme, sized like a phone. */
@Suppress("LongParameterList") // One helper mirroring the screen's state, levels, difficulty, dictionaries and actions.
private fun LanguagesScreenSemanticsTest.render(
    state: LanguagesUiState,
    levels: Map<String, CefrLevel> = emptyMap(),
    difficulty: Map<String, DifficultyUiState> = emptyMap(),
    dictionaries: Map<String, DictionaryUiState> = emptyMap(),
    translationLanguage: String? = null,
    translationLanguages: List<String> = emptyList(),
    onReload: () -> Unit = {},
    onSetLevel: (String, CefrLevel) -> Unit = { _, _ -> },
    onClearLevel: (String) -> Unit = {},
    onDownloadDifficulty: (String, OfferedArtifact) -> Unit = { _, _ -> },
    onDismissDifficultyError: (String) -> Unit = {},
    onDownloadDictionary: (String, String, OfferedArtifact) -> Unit = { _, _, _ -> },
    onDismissDictionaryError: (String) -> Unit = {},
    onSetTranslationLanguage: (String) -> Unit = {},
    onOpenAttribution: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    compose.setContent {
        MaterialTheme {
            LanguagesScreen(
                state = state,
                levels = levels,
                difficulty = difficulty,
                dictionaries = dictionaries,
                translationLanguage = translationLanguage,
                translationLanguages = translationLanguages,
                actions = LanguagesActions(
                    onReload = onReload,
                    onSetLevel = onSetLevel,
                    onClearLevel = onClearLevel,
                    onDownloadDifficulty = onDownloadDifficulty,
                    onDismissDifficultyError = onDismissDifficultyError,
                    onDownloadDictionary = onDownloadDictionary,
                    onDismissDictionaryError = onDismissDictionaryError,
                    onSetTranslationLanguage = onSetTranslationLanguage,
                    onOpenAttribution = onOpenAttribution,
                    onBack = onBack,
                ),
                modifier = Modifier.size(width = 360.dp, height = 640.dp),
            )
        }
    }
}

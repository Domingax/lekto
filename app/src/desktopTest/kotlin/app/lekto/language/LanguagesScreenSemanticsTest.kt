package app.lekto.language

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The **Languages** surface through semantics (issues #146, #147): it lists the
 * offered **Reading language**s by name, offers each one a **Reader level**
 * picker whose **not set** choice clears the level, shows the honest empty state
 * with a **Reload list** action when none is known, reports a fetch in progress
 * and a fetch failure, and leaves. The ordering is proved as a pure function in
 * `core`; this lane pins what the reader sees.
 */
@OptIn(ExperimentalTestApi::class)
// One behaviour, one test; splitting the class hides the surface's contract.
@Suppress("TooManyFunctions", "LargeClass")
class LanguagesScreenSemanticsTest {

    @Test
    fun listsTheOfferedLanguagesByName() = runComposeUiTest {
        render(LanguagesUiState(languages = listOf(testOfferedLanguage("en"), testOfferedLanguage("fr"))))

        onNodeWithText("Languages").assertIsDisplayed()
        onNodeWithText("English").assertIsDisplayed()
        onNodeWithText("French").assertIsDisplayed()
        onNodeWithTag(LANGUAGES_RELOAD_TAG).assertIsDisplayed()
    }

    @Test
    fun theLanguagesSectionExplainsWhatTheDownloadsDo() = runComposeUiTest {
        render(LanguagesUiState(languages = listOf(testOfferedLanguage("en"))))

        onNodeWithText("By language").assertIsDisplayed()
        onNodeWithText("Word difficulty colours each word", substring = true).assertIsDisplayed()
        onNodeWithText("the offline dictionary looks words up with no network", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun reloadingIsOfferedEvenWhenTheListIsShown() = runComposeUiTest {
        var reloaded = false
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"))),
            onReload = { reloaded = true },
        )

        onNodeWithTag(LANGUAGES_RELOAD_TAG).performClick()

        assertTrue(reloaded)
    }

    @Test
    fun theReloadActionIsCentredWithTheTitle() = runComposeUiTest {
        render(LanguagesUiState(languages = listOf(testOfferedLanguage("en"))))

        val title = onNodeWithTag(LANGUAGES_TITLE_TAG).getBoundsInRoot()
        val reload = onNodeWithTag(LANGUAGES_RELOAD_TAG).getBoundsInRoot()

        val titleCentre = (title.top.value + title.bottom.value) / 2f
        val reloadCentre = (reload.top.value + reload.bottom.value) / 2f
        assertTrue(
            titleCentre - reloadCentre in -CENTRE_TOLERANCE..CENTRE_TOLERANCE,
            "the reload action must share the title's centre line: $reload against $title",
        )
    }

    @Test
    fun withNoLanguagesItSaysSoAndOffersAReload() = runComposeUiTest {
        var reloaded = false
        render(LanguagesUiState(), onReload = { reloaded = true })

        onNodeWithText("hasn't loaded the list of languages", substring = true).assertIsDisplayed()
        onNodeWithTag(LANGUAGES_RELOAD_TAG).performClick()

        assertTrue(reloaded)
    }

    @Test
    fun anAvailableButEmptyListSaysSoHonestly() = runComposeUiTest {
        render(LanguagesUiState(available = true))

        onNodeWithText("doesn't offer any languages", substring = true).assertIsDisplayed()
        onNodeWithTag(LANGUAGES_RELOAD_TAG).assertIsDisplayed()
    }

    @Test
    fun aRosterLanguageWithNoManifestShowsListNotLoaded() = runComposeUiTest {
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"), testOfferedLanguage("fr"))),
            levels = mapOf("fr" to CefrLevel.B2),
        )

        onNodeWithTag(languageListNotLoadedTag("en")).assertTextEquals("List not loaded.")
        onNodeWithTag(languageListNotLoadedTag("fr")).assertTextEquals("List not loaded.")
        onNodeWithTag(languageDifficultyDownloadTag("en")).assertDoesNotExist()
        onNodeWithTag(languageLevelPickerTag("fr")).assertIsDisplayed()
        onNodeWithText("B2").assertIsDisplayed()
    }

    @Test
    fun reloadingDisablesTheActionAndReportsProgress() = runComposeUiTest {
        render(LanguagesUiState(reloading = true))

        onNodeWithText("Loading the language list", substring = true).assertIsDisplayed()
        onNodeWithTag(LANGUAGES_RELOAD_TAG).assertIsNotEnabled()
    }

    @Test
    fun aFetchFailureIsShownHonestly() = runComposeUiTest {
        render(LanguagesUiState(error = AppMessage.core("The language list couldn't be loaded.")))

        onNodeWithText("The language list couldn't be loaded.").assertIsDisplayed()
    }

    @Test
    fun goingBackRaisesTheAction() = runComposeUiTest {
        var backed = false
        render(LanguagesUiState(), onBack = { backed = true })

        onNodeWithTag(LANGUAGES_BACK_TAG).performClick()

        assertTrue(backed)
    }

    @Test
    fun eachLanguageShowsAReaderLevelPicker() = runComposeUiTest {
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"), testOfferedLanguage("fr"))),
            levels = mapOf("fr" to CefrLevel.B2),
        )

        onNodeWithTag(languageLevelPickerTag("en")).assertIsDisplayed()
        onNodeWithText("Not set").assertIsDisplayed()
        onNodeWithTag(languageLevelPickerTag("fr")).assertIsDisplayed()
        onNodeWithText("B2").assertIsDisplayed()
    }

    @Test
    fun eachLanguageExposesItsStateAndItsAction() = runComposeUiTest {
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

        onNodeWithTag(languageRowTag("en")).assertIsDisplayed()
        onNodeWithTag(languageDifficultyStateTag("en")).assertTextEquals("Word difficulty isn't installed.")
        onNodeWithText("English → French", substring = true).assertIsDisplayed()
        onNodeWithTag(languageDictionaryStateTag(DICTIONARY)).assertTextEquals(
            "English → French · Offline dictionary isn't installed.",
        )
        onNodeWithTag(languageDifficultyDownloadTag("en")).assertTextEquals("Download")
        onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).assertTextEquals("Download")
    }

    @Test
    fun aDownloadShowsThePublishedSize() = runComposeUiTest {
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

        onNodeWithTag(languageDifficultyDownloadTag("en")).assertTextEquals("Download 12 MB")
        onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).assertTextEquals("Download 2 MB")
    }

    @Test
    fun aMissingArtifactAndACorruptOneReadAndActDifferently() = runComposeUiTest {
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

        onNodeWithTag(languageDifficultyStateTag("en")).assertTextEquals("Word difficulty isn't installed.")
        onNodeWithTag(languageDifficultyDownloadTag("en")).assertTextEquals("Download")
        onNodeWithTag(languageDictionaryStateTag(DICTIONARY)).assertTextEquals(
            "English → French · Offline dictionary is damaged.",
        )
        onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).assertTextEquals("Download again")
    }

    @Test
    fun aLevelIsReadByItsBaseTag() = runComposeUiTest {
        // The level is keyed by the language's base tag, so an offered tag with a
        // subtag still shows the level set for its base (CONTEXT.md, "Reading language").
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("pt-BR"))),
            levels = mapOf("pt" to CefrLevel.B1),
        )

        onNodeWithText("B1").assertIsDisplayed()
    }

    @Test
    fun choosingALevelRaisesTheSetAction() = runComposeUiTest {
        var chosen: Pair<String, CefrLevel>? = null
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"))),
            onSetLevel = { language, level -> chosen = language to level },
        )

        onNodeWithTag(languageLevelPickerTag("en")).performClick()
        onNodeWithTag(languageLevelOptionTag("en", CefrLevel.B1)).performClick()

        assertEquals("en" to CefrLevel.B1, chosen)
    }

    @Test
    fun choosingNotSetRaisesTheClearAction() = runComposeUiTest {
        var cleared: String? = null
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"))),
            levels = mapOf("en" to CefrLevel.B2),
            onClearLevel = { language -> cleared = language },
        )

        onNodeWithText("B2").assertIsDisplayed()
        onNodeWithTag(languageLevelPickerTag("en")).performClick()
        onNodeWithTag(languageLevelClearTag("en")).performClick()

        assertEquals("en", cleared)
    }

    @Test
    fun eachLanguageShowsItsDifficultyTableState() = runComposeUiTest {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", difficulty = testOfferedArtifact(DIFFICULTY))),
                available = true,
            ),
            difficulty = mapOf("en" to DifficultyUiState(status = DifficultyState.Ready(testDifficultyMetadata()))),
        )

        onNodeWithText("is installed", substring = true).assertIsDisplayed()
        onNodeWithText("Download again").assertIsDisplayed()
    }

    @Test
    fun aDownloadIsOfferedWhereTheManifestPublishesATable() = runComposeUiTest {
        var chosen: Pair<String, OfferedArtifact>? = null
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", difficulty = testOfferedArtifact(DIFFICULTY))),
                available = true,
            ),
            onDownloadDifficulty = { language, artifact -> chosen = language to artifact },
        )

        onNodeWithTag(languageDifficultyDownloadTag("en")).performClick()

        // The download carries the manifest's own artefact, not a name re-derived here.
        assertEquals("en" to testOfferedArtifact(DIFFICULTY), chosen)
    }

    @Test
    fun aLanguageWithNoPublishedTableSaysSoAndOffersNoDownload() = runComposeUiTest {
        render(LanguagesUiState(languages = listOf(testOfferedLanguage("fr")), available = true))

        onNodeWithText("doesn't publish word-difficulty data", substring = true).assertIsDisplayed()
        onNodeWithTag(languageDifficultyDownloadTag("fr")).assertDoesNotExist()
    }

    @Test
    fun downloadingDifficultyShowsProgressAndDisablesTheAction() = runComposeUiTest {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", difficulty = testOfferedArtifact(DIFFICULTY))),
                available = true,
            ),
            difficulty = mapOf("en" to DifficultyUiState(installing = true)),
        )

        onNodeWithText("Downloading…").assertIsDisplayed()
        onNodeWithTag(languageDifficultyDownloadTag("en")).assertIsNotEnabled()
    }

    @Test
    fun aDifficultyFailureShowsAndDismisses() = runComposeUiTest {
        var dismissed: String? = null
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", difficulty = testOfferedArtifact(DIFFICULTY))),
                available = true,
            ),
            difficulty = mapOf("en" to DifficultyUiState(error = AppMessage.core("The download failed."))),
            onDismissDifficultyError = { language -> dismissed = language },
        )

        onNodeWithText("English · The download failed.").assertIsDisplayed()
        onNodeWithTag(languageDifficultyDismissTag("en")).performClick()

        assertEquals("en", dismissed)
    }

    @Test
    fun theFirstVisibleFailureIsTheOneShown() = runComposeUiTest {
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

        onNodeWithText("English · The English table failed.").assertIsDisplayed()
    }

    @Test
    fun eachPublishedDictionaryIsLabelledByItsPair() = runComposeUiTest {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", dictionaries = listOf(PAIR))),
                available = true,
            ),
        )

        onNodeWithText("English → French", substring = true).assertIsDisplayed()
    }

    @Test
    fun eachDictionaryShowsItsState() = runComposeUiTest {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", dictionaries = listOf(PAIR))),
                available = true,
            ),
            dictionaries = mapOf(
                DICTIONARY to DictionaryUiState(status = DictionaryPackState.Ready(testPackMetadata())),
            ),
        )

        onNodeWithText("is installed", substring = true).assertIsDisplayed()
        onNodeWithText("Download again").assertIsDisplayed()
    }

    @Test
    fun anIncompatibleDictionaryTellsTheUserToDownloadAgain() = runComposeUiTest {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", dictionaries = listOf(PAIR))),
                available = true,
            ),
            dictionaries = mapOf(
                DICTIONARY to DictionaryUiState(status = DictionaryPackState.Incompatible(found = 9, expected = 1)),
            ),
        )

        onNodeWithText("format 9", substring = true).assertIsDisplayed()
        onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).assertTextEquals("Download again")
    }

    @Test
    fun aCorruptDictionaryTellsTheUserToDownloadAgain() = runComposeUiTest {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", dictionaries = listOf(PAIR))),
                available = true,
            ),
            dictionaries = mapOf(
                DICTIONARY to DictionaryUiState(status = DictionaryPackState.Corrupt("file is not a database")),
            ),
        )

        onNodeWithText("damaged", substring = true).assertIsDisplayed()
    }

    @Test
    fun aDownloadIsOfferedWhereTheManifestPublishesAPair() = runComposeUiTest {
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

        onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).performClick()

        // The download carries the pair and the manifest's own artefact.
        assertEquals(Triple("en", "fr", testOfferedArtifact(DICTIONARY)), chosen)
    }

    @Test
    fun aLanguageWithNoPublishedDictionarySaysSoAndOffersNoDownload() = runComposeUiTest {
        render(LanguagesUiState(languages = listOf(testOfferedLanguage("fr")), available = true))

        onNodeWithText("doesn't publish an offline dictionary", substring = true).assertIsDisplayed()
        onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).assertDoesNotExist()
    }

    @Test
    fun downloadingADictionaryShowsProgressAndDisablesTheAction() = runComposeUiTest {
        render(
            LanguagesUiState(
                languages = listOf(testOfferedLanguage("en", dictionaries = listOf(PAIR))),
                available = true,
            ),
            dictionaries = mapOf(DICTIONARY to DictionaryUiState(installing = true)),
        )

        onNodeWithText("Downloading…").assertIsDisplayed()
        onNodeWithTag(languageDictionaryDownloadTag(DICTIONARY)).assertIsNotEnabled()
    }

    @Test
    fun aDictionaryFailureShowsAndDismisses() = runComposeUiTest {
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

        onNodeWithText("English → French · The dictionary download failed.").assertIsDisplayed()
        onNodeWithTag(languageDictionaryDismissTag(DICTIONARY)).performClick()

        assertEquals(DICTIONARY, dismissed)
    }

    @Test
    fun theSurfaceOffersOnlyThePublishedTranslationLanguages() = runComposeUiTest {
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"))),
            translationLanguages = listOf("fr", "es"),
        )

        onNodeWithText("Translation language").assertIsDisplayed()
        onNodeWithTag(TRANSLATION_LANGUAGE_PICKER_TAG).assertIsDisplayed()
    }

    @Test
    fun choosingATranslationLanguageRaisesTheAction() = runComposeUiTest {
        var chosen: String? = null
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"))),
            translationLanguages = listOf("fr", "es"),
            onSetTranslationLanguage = { language -> chosen = language },
        )

        onNodeWithTag(TRANSLATION_LANGUAGE_PICKER_TAG).performClick()
        onNodeWithTag(translationLanguageOptionTag("es")).performClick()

        assertEquals("es", chosen)
    }

    @Test
    fun theChosenTranslationLanguageIsShownByName() = runComposeUiTest {
        render(
            LanguagesUiState(languages = listOf(testOfferedLanguage("en"))),
            translationLanguage = "fr",
            translationLanguages = listOf("fr", "es"),
        )

        onNodeWithText("French").assertIsDisplayed()
    }

    @Test
    fun withNoPublishedTranslationLanguageNoPickerIsOffered() = runComposeUiTest {
        render(LanguagesUiState(languages = listOf(testOfferedLanguage("en"))))

        onNodeWithTag(TRANSLATION_LANGUAGE_PICKER_TAG).assertDoesNotExist()
    }

    @Test
    fun attributionIsReachable() = runComposeUiTest {
        var opened = false
        render(LanguagesUiState(), onOpenAttribution = { opened = true })

        onNodeWithTag(LANGUAGES_ATTRIBUTION_TAG).performClick()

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
@OptIn(ExperimentalTestApi::class)
@Suppress("LongParameterList") // One helper mirroring the screen's state, levels, difficulty, dictionaries and actions.
private fun ComposeUiTest.render(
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
    setContent {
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

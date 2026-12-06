package app.lekto.translation

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lekto.core.dictionary.DictionarySource
import app.lekto.core.dictionary.TranslationShortcut
import app.lekto.core.dictionary.translationShortcut
import app.lekto.core.llm.LlmFailure
import app.lekto.core.offline.TranslationEngine
import app.lekto.text.AppMessage
import app.lekto.text.textKey
import app.lekto.theme.PanelSentence
import app.lekto.ui.Announcer
import app.lekto.ui.LocalAnnouncer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The lookup panel in phrase mode through semantics (issues #87, #89, #371,
 * #372): a selected phrase shows the zero-configuration Translation shortcut;
 * the chosen engine's answer streams in, named by name only, with no label
 * between the engine and the answer; every offline failure is an inline sentence
 * with its own next step — install,
 * download again, retry, or the configured provider; cancellation rests
 * neutrally; and a screen reader hears the completed answer once, never token by
 * token (docs/design.md §3, §7.3).
 */
@OptIn(ExperimentalTestApi::class)
@Suppress(
    "TooManyFunctions",
    "LargeClass",
    "MagicNumber",
) // One panel, one test per state; splitting the class hides the surface.
class PhraseLookupPanelSemanticsTest {

    @Test
    fun aSelectedPhraseShowsTheTranslationShortcutWithNoProviderConfigured() = runComposeUiTest {
        setContent { Panel() }

        onNodeWithText("“the lantern glows”").assertIsDisplayed()
        onNodeWithText("Translate online").assertIsDisplayed()
        onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()
        onNodeWithText(DictionarySource.GOOGLE_TRANSLATE.label).assertIsDisplayed()
    }

    @Test
    fun theShortcutOpensTheServicePageWithThePhrasePrefilled() = runComposeUiTest {
        var opened: String? = null
        setContent { Panel(onOpenShortcut = { chosen -> opened = chosen.url }) }

        onNodeWithTag(TRANSLATION_SHORTCUT_TAG).performClick()

        assertEquals(
            "https://translate.google.com/?sl=en&tl=fr&text=the+lantern+glows&op=translate",
            opened,
        )
    }

    @Test
    fun aPhraseWithNoServiceStillCloses() = runComposeUiTest {
        var dismissed = false
        setContent { Panel(shortcut = null, onDismiss = { dismissed = true }) }

        onNodeWithText("No translation service is available", substring = true).assertIsDisplayed()
        onNodeWithTag(PHRASE_CLOSE_TAG).performClick()

        assertTrue(dismissed)
    }

    @Test
    fun withoutAnEngineThePanelShowsThePromptAndSettingsBesideTheShortcut() = runComposeUiTest {
        var openedSettings = false
        setContent { Panel(onOpenSettings = { openedSettings = true }) }

        onNodeWithText(
            "A phrase needs a translator. A word is looked up in your offline dictionary.",
        ).assertIsDisplayed()
        onNodeWithTag(TRANSLATION_SETTINGS_TAG).performClick()
        assertTrue(openedSettings)

        // The unconfigured state says what a phrase needs and does not pretend to
        // have a translation; the shortcut still works with no engine and no key.
        onNodeWithTag(TRANSLATION_RESULT_TAG).assertDoesNotExist()
        onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertDoesNotExist()
        onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()
    }

    @Test
    fun withoutAnEngineAConfiguredProviderIsOffered() = runComposeUiTest {
        var usedProvider = false
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    providerName = "OpenAI",
                    state = PhraseTranslationState.NoEngine,
                ),
                onUseProvider = { usedProvider = true },
            )
        }

        onNodeWithTag(TRANSLATION_PROVIDER_TAG).performClick()

        assertTrue(usedProvider, "the configured provider is the panel's fallback")
    }

    @Test
    fun anOfflineAnswerNamesTheOfflineTranslatorWithNoAnswerLabel() = runComposeUiTest {
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Done("La lanterne brille."),
                ),
            )
        }

        onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        onNodeWithTag(TRANSLATION_RESULT_TAG).assertTextEquals("La lanterne brille.")
        onNodeWithText("The sentence, translated").assertDoesNotExist()
    }

    @Test
    fun theAnswerReadsImmediatelyAfterTheEngineLine() = runComposeUiTest {
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.PROVIDER,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Done("La lanterne brille."),
                ),
            )
        }

        val engine = onNodeWithTag(TRANSLATION_ENGINE_TAG).getUnclippedBoundsInRoot()
        val answer = onNodeWithTag(TRANSLATION_RESULT_TAG).getUnclippedBoundsInRoot()

        assertTrue(
            engine.bottom.value <= answer.top.value,
            "the answer must follow the engine line, not sit above or beside it",
        )
        onNodeWithTag(TRANSLATION_RESULT_TAG).assertIsDisplayed()
    }

    @Test
    fun theSentenceIsNormalWeightAndOnlyTheSelectionIsBold() {
        assertEquals(17.sp, PanelSentence.fontSize)
        assertEquals(FontWeight.Normal, PanelSentence.fontWeight)

        val sentence = annotatedSentence("“The lantern glows in the dark.”", "lantern").asComposeString()
        val bold = sentence.spanStyles

        assertEquals(1, bold.size, "only the selected span is restyled")
        assertEquals(5, bold.single().start)
        assertEquals(12, bold.single().end)
        assertEquals(FontWeight.Bold, bold.single().item.fontWeight)
    }

    @Test
    fun theOfflineHeaderShowsTheWholeSentenceItSent() = runComposeUiTest {
        setContent {
            Panel(
                phrase = "lantern",
                sentence = "The lantern glows in the dark.",
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Done("La lanterne brille dans le noir."),
                ),
            )
        }

        onNodeWithTag(PHRASE_HEADER_TAG).assertTextEquals("“The lantern glows in the dark.”")
        onNodeWithText("the lantern glows").assertDoesNotExist()
    }

    @Test
    fun theOfflineHeaderExplainsWhyTheWholeSentenceIsShownAndTogglesIt() = runComposeUiTest {
        setContent {
            Panel(
                phrase = "lantern",
                sentence = "The lantern glows in the dark.",
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Done("La lanterne brille dans le noir."),
                ),
            )
        }

        onNodeWithTag(PHRASE_SENTENCE_INFO_TAG).performClick()

        onNodeWithText("a word's meaning depends on its context", substring = true).assertIsDisplayed()
        onNodeWithText("The part you selected is in bold.", substring = true).assertIsDisplayed()

        onNodeWithTag(PHRASE_SENTENCE_INFO_TAG).performClick()
        onNodeWithText("a word's meaning depends on its context", substring = true).assertDoesNotExist()
    }

    @Test
    fun theProviderHeaderKeepsThePhraseAndOffersNoExplanation() = runComposeUiTest {
        setContent {
            Panel(
                phrase = "lantern",
                sentence = "The lantern glows in the dark.",
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.PROVIDER,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Done("La lanterne brille."),
                ),
            )
        }

        onNodeWithTag(PHRASE_HEADER_TAG).assertTextEquals("“lantern”")
        onNodeWithTag(PHRASE_SENTENCE_INFO_TAG).assertDoesNotExist()
    }

    @Test
    fun aBlankOrIdenticalSentenceKeepsThePhraseHeader() = runComposeUiTest {
        setContent {
            Panel(
                phrase = "lantern",
                sentence = "lantern",
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Done("La lanterne."),
                ),
            )
        }

        onNodeWithTag(PHRASE_HEADER_TAG).assertTextEquals("“lantern”")
        onNodeWithTag(PHRASE_SENTENCE_INFO_TAG).assertDoesNotExist()
    }

    @Test
    fun aProviderAnswerNamesTheProviderWithNoAnswerLabel() = runComposeUiTest {
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.PROVIDER,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Done("La lanterne brille."),
                ),
            )
        }

        onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("OpenAI")
        onNodeWithTag(TRANSLATION_RESULT_TAG).assertTextEquals("La lanterne brille.")
        onNodeWithText("The phrase, translated").assertDoesNotExist()
    }

    @Test
    fun anOfflineTranslationSaysThatTheModelIsLoadingAndCanBeCancelled() = runComposeUiTest {
        var cancelled = false
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Loading,
                ),
                onCancel = { cancelled = true },
            )
        }

        onNodeWithText("Loading the model…").assertIsDisplayed()
        onNodeWithTag(TRANSLATION_CANCEL_TAG).performClick()

        assertTrue(cancelled)
    }

    @Test
    fun aStreamingTranslationCanBeCancelled() = runComposeUiTest {
        var cancelled = false
        val announcer = Announcer()
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Streaming("La lanterne"),
                ),
                onCancel = { cancelled = true },
                announcer = announcer,
            )
        }

        // The in-progress text draws, but it is not a live region and carries no
        // answer semantics: a screen reader must not hear the stream token by token.
        onNodeWithTag(TRANSLATION_RESULT_TAG).assertExists()
        onNodeWithText("La lanterne").assertDoesNotExist()
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
            .assertCountEquals(0)
        assertEquals("", announcer.message, "a streaming answer is not announced")
        onNodeWithTag(TRANSLATION_CANCEL_TAG).performClick()

        assertTrue(cancelled)
    }

    @Test
    fun theCompletedAnswerIsAnnouncedOnceThroughTheOneLiveRegion() = runComposeUiTest {
        val announcer = Announcer()
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Done("La lanterne brille."),
                ),
                announcer = announcer,
            )
        }
        waitForIdle()

        assertEquals("La lanterne brille.", announcer.message)
        assertEquals(1, announcer.count, "the answer is spoken once, not per token")
        onNodeWithTag(TRANSLATION_RESULT_TAG).assertTextEquals("La lanterne brille.")
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
            .assertCountEquals(0)
    }

    @Test
    fun aMissingModelOffersSettingsTheProviderAndTheShortcut() = runComposeUiTest {
        var openedSettings = false
        var usedProvider = false
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.NoModel,
                ),
                onOpenSettings = { openedSettings = true },
                onUseProvider = { usedProvider = true },
            )
        }

        onNodeWithText("The offline translator isn't installed.").assertIsDisplayed()
        onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        onNodeWithTag(TRANSLATION_SETTINGS_TAG).performClick()
        onNodeWithTag(TRANSLATION_PROVIDER_TAG).performClick()
        onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()

        assertTrue(openedSettings)
        assertTrue(usedProvider)
    }

    @Test
    fun aCorruptModelOffersDownloadAgainFirstAndTheShortcut() = runComposeUiTest {
        var downloaded = false
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Corrupt,
                ),
                onDownloadModel = { downloaded = true },
            )
        }

        onNodeWithText("The model file is damaged.").assertIsDisplayed()
        onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        // Download again is the corrupt state's primary action: no link to settings.
        onNodeWithTag(TRANSLATION_SETTINGS_TAG).assertDoesNotExist()
        onNodeWithTag(TRANSLATION_DOWNLOAD_TAG).performClick()
        onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertDoesNotExist()
        onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()

        assertTrue(downloaded)
    }

    @Test
    fun aCorruptModelOffersTheConfiguredProviderAsTheSecondWayOut() = runComposeUiTest {
        var usedProvider = false
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Corrupt,
                ),
                onUseProvider = { usedProvider = true },
            )
        }

        onNodeWithTag(TRANSLATION_DOWNLOAD_TAG).assertIsDisplayed()
        onNodeWithTag(TRANSLATION_PROVIDER_TAG).performClick()

        assertTrue(usedProvider)
    }

    @Test
    fun aFailedLoadSaysWhatHappenedAndOffersRetry() = runComposeUiTest {
        var retried = false
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.LoadFailed,
                ),
                onRetry = { retried = true },
            )
        }

        onNodeWithText("The offline translator didn't start.").assertIsDisplayed()
        onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        onNodeWithTag(TRANSLATION_RETRY_TAG).performClick()
        onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertDoesNotExist()
        onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()

        assertTrue(retried)
    }

    @Test
    fun anOutOfMemoryFailureSaysWhatHappenedAndOffersTheProviderWhenConfigured() = runComposeUiTest {
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.OutOfMemory,
                ),
            )
        }

        onNodeWithText("The offline translator ran out of memory.").assertIsDisplayed()
        onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        onNodeWithTag(TRANSLATION_RETRY_TAG).assertIsDisplayed()
        onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertIsDisplayed()
    }

    @Test
    fun theLoadAndMemoryFailuresHideTheProviderWhenNoneIsConfigured() = runComposeUiTest {
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.LoadFailed,
                ),
            )
        }

        onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertDoesNotExist()
    }

    @Test
    fun aCancelledTranslationRestsNeutrallyWithTheEngineNamedAndNoHalfAnswer() = runComposeUiTest {
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Stopped,
                ),
            )
        }

        onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        onNodeWithText("Translation stopped.").assertIsDisplayed()
        onNodeWithTag(TRANSLATION_RESULT_TAG).assertTextEquals("Translation stopped.")
        onNodeWithTag(TRANSLATION_CANCEL_TAG).assertDoesNotExist()
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
            .assertCountEquals(0)
        onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()
    }

    @Test
    fun aRedownloadingModelNamesTheEngineAndSaysWhatItIsDoing() = runComposeUiTest {
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Redownloading,
                ),
            )
        }

        onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        onNodeWithText("Downloading the model…").assertIsDisplayed()
        onNodeWithTag(TRANSLATION_DOWNLOAD_TAG).assertDoesNotExist()
    }

    @Test
    fun aPhoneBelowTheFloorExplainsTheNeedAndKeepsTheShortcut() = runComposeUiTest {
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.BelowMemoryFloor,
                ),
            )
        }

        onNodeWithText("needs a phone with 6 GB of memory", substring = true).assertIsDisplayed()
        onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertDoesNotExist()
        onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()
    }

    @Test
    fun aProviderFailureIsReportedInlineWithoutADisclosure() = runComposeUiTest {
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.PROVIDER,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Failed(AppMessage.of(LlmFailure.RejectedKey.textKey())),
                ),
            )
        }

        onNodeWithText("The provider rejected the API key.").assertIsDisplayed()
        // The failure is its own state: no prompt, and the shortcut still stands.
        onNodeWithText("A phrase needs a translator", substring = true).assertDoesNotExist()
        onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()
        onNodeWithText("What's sent?", substring = true).assertDoesNotExist()
        onNodeWithText("on this device", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun anEmptyProviderAnswerSaysSo() = runComposeUiTest {
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.PROVIDER,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Done(""),
                ),
            )
        }

        onNodeWithTag(TRANSLATION_RESULT_TAG).assertTextEquals("The provider returned no translation.")
    }

    @Test
    fun aLongTranslationScrollsRatherThanClipping() = runComposeUiTest {
        // One sentence per line, so the body outgrows the cap however the host
        // measures glyphs.
        val long = (1..40).joinToString("\n") { "Ligne $it de la traduction." }
        setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.PROVIDER,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Done(long),
                ),
                modifier = Modifier.size(width = 360.dp, height = 640.dp),
            )
        }

        val panel = onNodeWithTag(PHRASE_PANEL_TAG).getUnclippedBoundsInRoot()
        val height = panel.bottom.value - panel.top.value
        val ceiling = 640f * SHEET_MAX_FRACTION
        assertEquals(
            ceiling,
            height,
            1f,
            "the long translation must inherit the ${ceiling}dp cap, but the sheet is $height dp tall",
        )

        // The shortcut needs nothing configured, so it stays pinned while the long
        // translation scrolls inside the body.
        onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()
        onNodeWithTag(TRANSLATION_RESULT_TAG).performScrollTo().assertIsDisplayed()
        onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()

        val shortcut = onNodeWithTag(TRANSLATION_SHORTCUT_TAG).getUnclippedBoundsInRoot()
        assertTrue(
            shortcut.bottom.value <= panel.bottom.value + 1f,
            "the shortcut ends at ${shortcut.bottom} dp, past the sheet's ${panel.bottom} dp",
        )
    }

    @Test
    fun theColumnShapeFillsTheColumnInsteadOfCappingItsHeight() = runComposeUiTest {
        // In the reader's context column the panel is not a sheet raised from an
        // edge, so the sheet's height cap does not apply (issue #199).
        setContent {
            Panel(inColumn = true, modifier = Modifier.size(width = 320.dp, height = 640.dp))
        }

        val panel = onNodeWithTag(PHRASE_PANEL_TAG).getUnclippedBoundsInRoot()
        val height = panel.bottom.value - panel.top.value
        val ceiling = 640f * SHEET_MAX_FRACTION

        assertTrue(
            height > ceiling + 1f,
            "the column panel is $height dp tall, so it is still capped as a $ceiling dp sheet",
        )
    }

    @Suppress("LongParameterList") // The panel's inputs are independent; a bundle would only hide them.
    @Composable
    private fun Panel(
        phrase: String = "the lantern glows",
        sentence: String? = null,
        shortcut: TranslationShortcut? = translationShortcut(phrase, "en", "fr"),
        translation: PhraseTranslationUiState = PhraseTranslationUiState(),
        onOpenShortcut: (TranslationShortcut) -> Unit = {},
        onOpenSettings: () -> Unit = {},
        onCancel: () -> Unit = {},
        onUseProvider: () -> Unit = {},
        onDownloadModel: () -> Unit = {},
        onRetry: () -> Unit = {},
        onDismiss: () -> Unit = {},
        modifier: Modifier = Modifier,
        inColumn: Boolean = false,
        announcer: Announcer? = null,
    ) {
        CompositionLocalProvider(LocalAnnouncer provides announcer) {
            MaterialTheme {
                PhraseLookupPanel(
                    phrase = phrase,
                    shortcut = shortcut,
                    actions = PhraseLookupActions(
                        onOpenShortcut = onOpenShortcut,
                        onDismiss = onDismiss,
                        onCancel = onCancel,
                        onUseProvider = onUseProvider,
                        onDownloadModel = onDownloadModel,
                        onRetry = onRetry,
                    ),
                    translation = translation,
                    sentence = sentence,
                    onOpenSettings = onOpenSettings,
                    modifier = modifier,
                    inColumn = inColumn,
                )
            }
        }
    }

    @Test
    fun theAnnotatedSentenceBoldsTheSelectedPartAtItsPlace() {
        val annotated = annotatedSentence("“The lantern glows in the dark.”", "lantern")

        assertEquals("“The lantern glows in the dark.”", annotated.text)
        assertEquals(5..11, annotated.boldRange)
    }

    @Test
    fun aSelectionTheSentenceDoesNotContainHasNoBoldSpan() {
        val annotated = annotatedSentence("“The lantern glows in the dark.”", "lighthouse")

        assertEquals(null, annotated.boldRange)
    }

    private companion object {
        /** The most of the screen the shared lookup sheet may cover (docs/design.md §7.3). */
        const val SHEET_MAX_FRACTION = 0.60f
    }
}

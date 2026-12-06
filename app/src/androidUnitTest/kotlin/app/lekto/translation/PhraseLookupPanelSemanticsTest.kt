package app.lekto.translation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The phrase-mode lookup panel on a **simulated Android runtime** (issues #87,
 * #89, #371, #372): the same-named twin of `app/desktopTest`'s
 * `PhraseLookupPanelSemanticsTest`, so the parity rule (issue #73) sees the two
 * lanes together. It proves the shortcut, both engines' named answers with no
 * label between the engine and the answer, every offline failure with its own next step, cancellation that rests
 * neutrally, the completed answer announced once rather than token by token, and
 * the absence of any "what's sent" disclosure under Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@Suppress(
    "TooManyFunctions",
    "LargeClass",
    "MagicNumber",
) // One panel, one test per state; splitting the class hides the surface.
// `android-compileSdk`; Robolectric 4.16 supports API 36. The qualifiers give the
// sheet a phone-sized window (360 × 800 dp), so its 60 % cap leaves room for the
// prompt and the shortcut, and the test reads them where a reader would.
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class PhraseLookupPanelSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a selected phrase shows the translation shortcut with no provider configured`() {
        compose.setContent { Panel() }

        compose.onNodeWithText("“the lantern glows”").assertIsDisplayed()
        compose.onNodeWithText("Translate online").assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()
        compose.onNodeWithText(DictionarySource.GOOGLE_TRANSLATE.label).assertIsDisplayed()
    }

    @Test
    fun `the shortcut opens the service page with the phrase prefilled`() {
        var opened: String? = null
        compose.setContent { Panel(onOpenShortcut = { chosen -> opened = chosen.url }) }

        compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).performClick()

        assertEquals(
            "https://translate.google.com/?sl=en&tl=fr&text=the+lantern+glows&op=translate",
            opened,
        )
    }

    @Test
    fun `a phrase with no service still closes`() {
        var dismissed = false
        compose.setContent { Panel(shortcut = null, onDismiss = { dismissed = true }) }

        compose.onNodeWithText("No translation service is available", substring = true).assertIsDisplayed()
        compose.onNodeWithTag(PHRASE_CLOSE_TAG).performClick()

        assertTrue(dismissed)
    }

    @Test
    fun `without an engine the panel shows the prompt and settings beside the shortcut`() {
        var openedSettings = false
        compose.setContent { Panel(onOpenSettings = { openedSettings = true }) }

        compose.onNodeWithText(
            "A phrase needs a translator. A word is looked up in your offline dictionary.",
        ).assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_SETTINGS_TAG).performClick()
        assertTrue(openedSettings)

        compose.onNodeWithTag(TRANSLATION_RESULT_TAG).assertDoesNotExist()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertDoesNotExist()
        compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()
    }

    @Test
    fun `without an engine a configured provider is offered`() {
        var usedProvider = false
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    providerName = "OpenAI",
                    state = PhraseTranslationState.NoEngine,
                ),
                onUseProvider = { usedProvider = true },
            )
        }

        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).performClick()

        assertTrue(usedProvider)
    }

    @Test
    fun `an offline answer names the offline translator with no answer label`() {
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Done("La lanterne brille."),
                ),
            )
        }

        compose.onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        compose.onNodeWithTag(TRANSLATION_RESULT_TAG).assertTextEquals("La lanterne brille.")
        compose.onNodeWithText("The sentence, translated").assertDoesNotExist()
    }

    @Test
    fun `the answer reads immediately after the engine line`() {
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.PROVIDER,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Done("La lanterne brille."),
                ),
            )
        }

        val engine = compose.onNodeWithTag(TRANSLATION_ENGINE_TAG).getUnclippedBoundsInRoot()
        val answer = compose.onNodeWithTag(TRANSLATION_RESULT_TAG).getUnclippedBoundsInRoot()

        assertTrue(engine.bottom.value <= answer.top.value)
        compose.onNodeWithTag(TRANSLATION_RESULT_TAG).assertIsDisplayed()
    }

    @Test
    fun `the sentence is normal weight and only the selection is bold`() {
        assertTrue(PanelSentence.fontSize == 17.sp)
        assertTrue(PanelSentence.fontWeight == FontWeight.Normal)

        val sentence = annotatedSentence("“The lantern glows in the dark.”", "lantern").asComposeString()
        val bold = sentence.spanStyles

        assertTrue(bold.size == 1)
        assertTrue(bold.single().start == 5)
        assertTrue(bold.single().end == 12)
        assertTrue(bold.single().item.fontWeight == FontWeight.Bold)
    }

    @Test
    fun `the offline header shows the whole sentence it sent`() {
        compose.setContent {
            Panel(
                phrase = "lantern",
                sentence = "The lantern glows in the dark.",
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Done("La lanterne brille dans le noir."),
                ),
            )
        }

        compose.onNodeWithTag(PHRASE_HEADER_TAG).assertTextEquals("“The lantern glows in the dark.”")
        compose.onNodeWithText("the lantern glows").assertDoesNotExist()
    }

    @Test
    fun `the offline header explains why the whole sentence is shown and toggles it`() {
        compose.setContent {
            Panel(
                phrase = "lantern",
                sentence = "The lantern glows in the dark.",
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Done("La lanterne brille dans le noir."),
                ),
            )
        }

        compose.onNodeWithTag(PHRASE_SENTENCE_INFO_TAG).performClick()

        compose.onNodeWithText("a word's meaning depends on its context", substring = true).assertIsDisplayed()
        compose.onNodeWithText("The part you selected is in bold.", substring = true).assertIsDisplayed()

        compose.onNodeWithTag(PHRASE_SENTENCE_INFO_TAG).performClick()
        compose.onNodeWithText("a word's meaning depends on its context", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the provider header keeps the phrase and offers no explanation`() {
        compose.setContent {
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

        compose.onNodeWithTag(PHRASE_HEADER_TAG).assertTextEquals("“lantern”")
        compose.onNodeWithTag(PHRASE_SENTENCE_INFO_TAG).assertDoesNotExist()
    }

    @Test
    fun `a blank or identical sentence keeps the phrase header`() {
        compose.setContent {
            Panel(
                phrase = "lantern",
                sentence = "lantern",
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Done("La lanterne."),
                ),
            )
        }

        compose.onNodeWithTag(PHRASE_HEADER_TAG).assertTextEquals("“lantern”")
        compose.onNodeWithTag(PHRASE_SENTENCE_INFO_TAG).assertDoesNotExist()
    }

    @Test
    fun `a provider answer names the provider with no answer label`() {
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.PROVIDER,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Done("La lanterne brille."),
                ),
            )
        }

        compose.onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("OpenAI")
        compose.onNodeWithTag(TRANSLATION_RESULT_TAG).assertTextEquals("La lanterne brille.")
        compose.onNodeWithText("The phrase, translated").assertDoesNotExist()
    }

    @Test
    fun `an offline translation says that the model is loading and can be cancelled`() {
        var cancelled = false
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Loading,
                ),
                onCancel = { cancelled = true },
            )
        }

        compose.onNodeWithText("Loading the model…").assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_CANCEL_TAG).performClick()

        assertTrue(cancelled)
    }

    @Test
    fun `a streaming translation can be cancelled`() {
        var cancelled = false
        val announcer = Announcer()
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Streaming("La lanterne"),
                ),
                onCancel = { cancelled = true },
                announcer = announcer,
            )
        }

        compose.onNodeWithTag(TRANSLATION_RESULT_TAG).assertExists()
        compose.onNodeWithText("La lanterne").assertDoesNotExist()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
            .assertCountEquals(0)
        assertEquals("a streaming answer is not announced", "", announcer.message)
        compose.onNodeWithTag(TRANSLATION_CANCEL_TAG).performClick()

        assertTrue(cancelled)
    }

    @Test
    fun `the completed answer is announced once through the one live region`() {
        val announcer = Announcer()
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Done("La lanterne brille."),
                ),
                announcer = announcer,
            )
        }
        compose.waitForIdle()

        assertEquals("La lanterne brille.", announcer.message)
        assertEquals("the answer is spoken once, not per token", 1, announcer.count)
        compose.onNodeWithTag(TRANSLATION_RESULT_TAG).assertTextEquals("La lanterne brille.")
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
            .assertCountEquals(0)
    }

    @Test
    fun `a missing model offers settings the provider and the shortcut`() {
        var openedSettings = false
        var usedProvider = false
        compose.setContent {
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

        compose.onNodeWithText("The offline translator isn't installed.").assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        compose.onNodeWithTag(TRANSLATION_SETTINGS_TAG).performClick()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).performClick()
        compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()

        assertTrue(openedSettings)
        assertTrue(usedProvider)
    }

    @Test
    fun `a corrupt model offers download again first and the shortcut`() {
        var downloaded = false
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Corrupt,
                ),
                onDownloadModel = { downloaded = true },
            )
        }

        compose.onNodeWithText("The model file is damaged.").assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        compose.onNodeWithTag(TRANSLATION_SETTINGS_TAG).assertDoesNotExist()
        compose.onNodeWithTag(TRANSLATION_DOWNLOAD_TAG).performClick()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertDoesNotExist()
        compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()

        assertTrue(downloaded)
    }

    @Test
    fun `a corrupt model offers the configured provider as the second way out`() {
        var usedProvider = false
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Corrupt,
                ),
                onUseProvider = { usedProvider = true },
            )
        }

        compose.onNodeWithTag(TRANSLATION_DOWNLOAD_TAG).assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).performClick()

        assertTrue(usedProvider)
    }

    @Test
    fun `a failed load says what happened and offers retry`() {
        var retried = false
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.LoadFailed,
                ),
                onRetry = { retried = true },
            )
        }

        compose.onNodeWithText("The offline translator didn't start.").assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        compose.onNodeWithTag(TRANSLATION_RETRY_TAG).performClick()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertDoesNotExist()
        compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()

        assertTrue(retried)
    }

    @Test
    fun `an out-of-memory failure says what happened and offers the provider when configured`() {
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.OutOfMemory,
                ),
            )
        }

        compose.onNodeWithText("The offline translator ran out of memory.").assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        compose.onNodeWithTag(TRANSLATION_RETRY_TAG).assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertIsDisplayed()
    }

    @Test
    fun `the load and memory failures hide the provider when none is configured`() {
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.LoadFailed,
                ),
            )
        }

        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertDoesNotExist()
    }

    @Test
    fun `a cancelled translation rests neutrally with the engine named and no half answer`() {
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Stopped,
                ),
            )
        }

        compose.onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        compose.onNodeWithText("Translation stopped.").assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_RESULT_TAG).assertTextEquals("Translation stopped.")
        compose.onNodeWithTag(TRANSLATION_CANCEL_TAG).assertDoesNotExist()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
            .assertCountEquals(0)
        compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()
    }

    @Test
    fun `a redownloading model names the engine and says what it is doing`() {
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.Redownloading,
                ),
            )
        }

        compose.onNodeWithTag(TRANSLATION_ENGINE_TAG).assertTextEquals("Offline translator")
        compose.onNodeWithText("Downloading the model…").assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_DOWNLOAD_TAG).assertDoesNotExist()
    }

    @Test
    fun `a phone below the floor explains the need and keeps the shortcut`() {
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.OFFLINE,
                    state = PhraseTranslationState.BelowMemoryFloor,
                ),
            )
        }

        compose.onNodeWithText("needs a phone with 6 GB of memory", substring = true).assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertDoesNotExist()
        compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()
    }

    @Test
    fun `a provider failure is reported inline without a disclosure`() {
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.PROVIDER,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Failed(AppMessage.of(LlmFailure.RejectedKey.textKey())),
                ),
            )
        }

        compose.onNodeWithText("The provider rejected the API key.").assertIsDisplayed()
        compose.onNodeWithText("A phrase needs a translator", substring = true).assertDoesNotExist()
        compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()
        compose.onNodeWithText("What's sent?", substring = true).assertDoesNotExist()
        compose.onNodeWithText("on this device", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun `an empty provider answer says so`() {
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.PROVIDER,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Done(""),
                ),
            )
        }

        compose.onNodeWithTag(TRANSLATION_RESULT_TAG).assertTextEquals("The provider returned no translation.")
    }

    @Test
    fun `a long translation scrolls rather than clipping`() {
        // One sentence per line, so the body outgrows the cap however the host
        // measures glyphs.
        val long = (1..40).joinToString("\n") { "Ligne $it de la traduction." }
        compose.setContent {
            Panel(
                translation = PhraseTranslationUiState(
                    engine = TranslationEngine.PROVIDER,
                    providerName = "OpenAI",
                    state = PhraseTranslationState.Done(long),
                ),
                modifier = Modifier.size(width = 360.dp, height = 640.dp),
            )
        }

        val panel = compose.onNodeWithTag(PHRASE_PANEL_TAG).getUnclippedBoundsInRoot()
        val height = panel.bottom.value - panel.top.value
        val ceiling = 640f * SHEET_MAX_FRACTION
        assertEquals(
            "the long translation must inherit the ${ceiling}dp cap, but the sheet is $height dp tall",
            ceiling,
            height,
            1f,
        )

        compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_RESULT_TAG).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).assertIsDisplayed()

        val shortcut = compose.onNodeWithTag(TRANSLATION_SHORTCUT_TAG).getUnclippedBoundsInRoot()
        assertTrue(
            "the shortcut ends at ${shortcut.bottom} dp, past the sheet's ${panel.bottom} dp",
            shortcut.bottom.value <= panel.bottom.value + 1f,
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
                )
            }
        }
    }

    @Test
    fun `the annotated sentence bolds the selected part at its place`() {
        val annotated = annotatedSentence("“The lantern glows in the dark.”", "lantern")

        assertEquals("“The lantern glows in the dark.”", annotated.text)
        assertEquals(5..11, annotated.boldRange)
    }

    @Test
    fun `a selection the sentence does not contain has no bold span`() {
        val annotated = annotatedSentence("“The lantern glows in the dark.”", "lighthouse")

        assertEquals(null, annotated.boldRange)
    }

    private companion object {
        /** The most of the screen the shared lookup sheet may cover (docs/design.md §7.3). */
        const val SHEET_MAX_FRACTION = 0.60f
    }
}

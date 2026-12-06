@file:Suppress("MagicNumber") // The 100 ms sample and the 240 ms exit are the design's own numbers.

package app.lekto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.core.dictionary.DictionaryUnavailable
import app.lekto.core.dictionary.WordLookup
import app.lekto.core.text.WordKey
import app.lekto.core.text.WordToken
import app.lekto.dictionary.LOOKUP_PANEL_TAG
import app.lekto.dictionary.Pronunciation
import app.lekto.dictionary.VocabularyPanel
import app.lekto.reader.Lookup
import app.lekto.reader.LookupOverlays
import app.lekto.reader.PhraseSelection
import app.lekto.reader.WordSelection
import app.lekto.reader.WordTap
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import app.lekto.theme.LektoMotion
import app.lekto.theme.LektoTheme
import app.lekto.translation.PHRASE_PANEL_TAG
import app.lekto.translation.PhraseTranslationUiState
import kotlin.test.Test

/**
 * The app's lookup overlays across a change of kind (issue #331's review;
 * ADR-0053): the outgoing sheet keeps its 240 ms exit and the incoming one waits
 * for it, so no panel is disposed mid-flight and two are never open together.
 *
 * The switch is driven at the overlay seam rather than through a gesture because
 * the raised sheet's scrim covers the page: the lookup state changes from the
 * app's own events (a second tap's result arriving while a phrase is open), and
 * that is the transition this host serialises.
 */
@OptIn(ExperimentalTestApi::class)
class LookupSwitchSemanticsTest {

    @Test
    fun switchingFromAWordToAPhraseWaitsForTheWordsExit() = runComposeUiTest {
        mainClock.autoAdvance = false
        var phraseShown by mutableStateOf(false)
        setContent {
            CompositionLocalProvider(LocalAppTexts provides appTextsFor("en")) {
                LektoTheme {
                    Box(Modifier.size(360.dp, 720.dp)) {
                        LookupOverlays(
                            lookup = lookup(wordShown = !phraseShown, phraseShown = phraseShown),
                            language = "en",
                            openUrl = {},
                            inColumn = false,
                            modifier = Modifier.fillMaxSize(),
                            origin = remember { FocusRequester() },
                            onWordPanelHeight = {},
                        )
                    }
                }
            }
        }
        settleOpen()
        onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        onNodeWithTag(PHRASE_PANEL_TAG).assertDoesNotExist()

        phraseShown = true
        waitForIdle()
        mainClock.advanceTimeBy(100)

        // The word panel is on its way out, and the phrase has not arrived yet.
        onNodeWithTag(LOOKUP_PANEL_TAG).assertExists("the outgoing panel must stay through its exit")
        onNodeWithTag(PHRASE_PANEL_TAG).assertDoesNotExist()

        // The word's 240 ms exit completes, then the phrase mounts.
        mainClock.advanceTimeBy(LektoMotion.SheetOut.durationMillis.toLong())
        repeat(SETTLE_FRAMES) { mainClock.advanceTimeByFrame() }
        onNodeWithTag(LOOKUP_PANEL_TAG).assertDoesNotExist()
        onNodeWithTag(PHRASE_PANEL_TAG).assertExists()

        mainClock.advanceTimeBy(LektoMotion.SheetIn.durationMillis.toLong())
        mainClock.advanceTimeByFrame()
        onNodeWithTag(PHRASE_PANEL_TAG).assertIsDisplayed()
    }

    private fun ComposeUiTest.settleOpen() {
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(LektoMotion.SheetIn.durationMillis.toLong())
        mainClock.advanceTimeByFrame()
    }

    private fun lookup(wordShown: Boolean, phraseShown: Boolean): Lookup = Lookup(
        selection = if (wordShown) WORD else null,
        phrase = if (phraseShown) PHRASE else null,
        pronunciation = Pronunciation(onSpeak = {}),
        vocabulary = VocabularyPanel(entry = null, onSave = {}),
        translation = PhraseTranslationUiState(),
        translationLanguage = "fr",
        onTranslateCancel = {},
        onUseProvider = {},
        onOpenSettings = {},
        onWordTap = {},
        onPhraseSelected = {},
        onDismiss = {},
    )

    private companion object {
        const val SETTLE_FRAMES = 4

        val WORD = WordSelection(
            tap = WordTap(
                token = WordToken("lantern", start = 0, end = 7, key = WordKey("en", "lantern")),
                contextSentence = null,
            ),
            result = WordLookup.Unavailable(DictionaryUnavailable.NotInstalled),
        )
        val PHRASE = PhraseSelection("the lantern glows", range = 0..17, sentence = null)
    }
}

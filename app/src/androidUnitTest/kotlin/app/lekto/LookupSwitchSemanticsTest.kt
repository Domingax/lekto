@file:Suppress("MagicNumber") // The 100 ms sample and the 240 ms exit are the design's own numbers.

package app.lekto

import androidx.activity.ComponentActivity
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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The same-named Android twin of `app/desktopTest`'s `LookupSwitchSemanticsTest`
 * (the parity rule, issue #73): a change of lookup kind waits for the outgoing
 * sheet's 240 ms exit, so no panel is disposed mid-flight and two are never open
 * together.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class LookupSwitchSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `switching from a word to a phrase waits for the words exit`() {
        compose.mainClock.autoAdvance = false
        var phraseShown by mutableStateOf(false)
        compose.setContent {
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
        compose.onNodeWithTag(LOOKUP_PANEL_TAG).assertIsDisplayed()
        compose.onNodeWithTag(PHRASE_PANEL_TAG).assertDoesNotExist()

        phraseShown = true
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)

        // The word panel is on its way out, and the phrase has not arrived yet.
        compose.onNodeWithTag(LOOKUP_PANEL_TAG).assertExists("the outgoing panel must stay through its exit")
        compose.onNodeWithTag(PHRASE_PANEL_TAG).assertDoesNotExist()

        // The word's 240 ms exit completes, then the phrase mounts.
        compose.mainClock.advanceTimeBy(LektoMotion.SheetOut.durationMillis.toLong())
        repeat(SETTLE_FRAMES) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithTag(LOOKUP_PANEL_TAG).assertDoesNotExist()
        compose.onNodeWithTag(PHRASE_PANEL_TAG).assertExists()

        compose.mainClock.advanceTimeBy(LektoMotion.SheetIn.durationMillis.toLong())
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag(PHRASE_PANEL_TAG).assertIsDisplayed()
    }

    private fun settleOpen() {
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(LektoMotion.SheetIn.durationMillis.toLong())
        compose.mainClock.advanceTimeByFrame()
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

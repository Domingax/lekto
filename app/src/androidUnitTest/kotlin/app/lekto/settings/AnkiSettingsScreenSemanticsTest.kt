package app.lekto.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import app.lekto.anki.AnkiUiState
import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.integrations.anki.AnkiCards
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The **Anki** settings screen on a **simulated Android runtime** (ticket #352):
 * the same-named twin of `app/desktopTest`'s `AnkiSettingsScreenSemanticsTest`,
 * so the parity rule (issue #73) sees the two lanes together. The three card
 * choices and their check, the read-only target deck and note type, the note
 * that bounds the choice, and the inert state without a bridge are the same
 * behaviours the desktop lane proves, run here on the runtime the app ships on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // `android-compileSdk`; Robolectric 4.16 supports API 36.
@Suppress("TooManyFunctions") // One test per screen state; splitting hides the surface.
class AnkiSettingsScreenSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `it offers the three card choices on Android`() {
        compose.setContent { Anki(available()) }

        AnkiCards.entries.forEach { cards ->
            compose.onNodeWithTag(ankiCardsOptionTag(cards)).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("Both").assertIsDisplayed()
        compose.onNodeWithText("Recognition").assertIsDisplayed()
        compose.onNodeWithText("Context").assertIsDisplayed()
        compose.onNodeWithText("Recognition and context").assertIsDisplayed()
        compose.onNodeWithText("The word, then the translation").assertIsDisplayed()
        compose.onNodeWithText("The sentence with a blank").assertIsDisplayed()
    }

    @Test
    fun `the current choice is marked on Android`() {
        compose.setContent { Anki(available(cards = AnkiCards.RECOGNITION)) }

        compose.onNodeWithTag(ankiCardsOptionTag(AnkiCards.RECOGNITION)).assertIsSelected()
    }

    @Test
    fun `both cards is the default on Android`() {
        compose.setContent { Anki(available()) }

        compose.onNodeWithTag(ankiCardsOptionTag(AnkiCards.BOTH)).assertIsSelected()
    }

    @Test
    fun `choosing a card choice raises it on Android`() {
        var chosen: AnkiCards? = null
        compose.setContent { Anki(available(), AnkiSettingsActions(onSelectCards = { cards -> chosen = cards })) }

        compose.onNodeWithTag(ankiCardsOptionTag(AnkiCards.CONTEXT)).performScrollTo().performClick()

        assertEquals(AnkiCards.CONTEXT, chosen)
    }

    @Test
    fun `the deck rows name each reading language and target on Android`() {
        compose.setContent { Anki(available(decks = mapOf("fr" to "Lekto::Français", "en" to "Lekto::English"))) }

        compose.onNodeWithTag(ankiDeckTag("fr")).performScrollTo().assertTextContains("French")
        compose.onNodeWithTag(ankiDeckTag("fr")).assertTextContains("Lekto::Français")
        compose.onNodeWithTag(ankiDeckTag("en")).assertTextContains("Lekto::English")
        // A deck is derived from the language and has no override in v1: the row
        // is a printed fact, not a control.
        compose.onNodeWithTag(ankiDeckTag("fr")).assertHasNoClickAction()
    }

    @Test
    fun `the note type is read-only on Android`() {
        compose.setContent { Anki(available()) }

        compose.onNodeWithTag(ANKI_NOTE_TYPE_TAG).performScrollTo().assertTextContains("Note type")
        compose.onNodeWithTag(ANKI_NOTE_TYPE_TAG).assertTextContains("Lekto · 6 fields")
        compose.onNodeWithTag(ANKI_NOTE_TYPE_TAG).assertHasNoClickAction()
    }

    @Test
    fun `no deck rows are drawn before the first reading language on Android`() {
        compose.setContent { Anki(available(decks = emptyMap())) }

        compose.onNodeWithTag(ankiDeckTag("fr")).assertDoesNotExist()
        compose.onNodeWithText(
            "No reading language yet, so there is no target deck. It appears after your first book.",
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the screen bounds the choice to new sends on Android`() {
        compose.setContent { Anki(available()) }

        compose.onNodeWithText("The choice applies to new sends. Existing notes are not changed.")
            .performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the back control leaves for settings on Android`() {
        var back = false
        compose.setContent { Anki(available(), AnkiSettingsActions(onBack = { back = true })) }

        compose.onNodeWithTag(ANKI_SETTINGS_BACK_TAG).performClick()

        assertTrue(back)
    }

    @Test
    fun `the choices are inert without an available bridge on Android`() {
        var chosen: AnkiCards? = null
        compose.setContent {
            Anki(
                AnkiUiState(availability = AnkiAvailability.UNAVAILABLE),
                AnkiSettingsActions(onSelectCards = { cards -> chosen = cards }),
            )
        }

        compose.onNodeWithTag(ankiCardsOptionTag(AnkiCards.CONTEXT)).performClick()

        assertNull("an unavailable bridge must not let a choice be made", chosen)
        compose.onNodeWithTag(ankiCardsOptionTag(AnkiCards.CONTEXT)).assertIsNotEnabled()
    }

    @Test
    fun `the install box stays off Android even without a bridge`() {
        // The box names the desktop add-on, so it belongs to the desktop seam;
        // Android's screen keeps its own absence line and nothing else (ticket
        // #436).
        compose.setContent { Anki(AnkiUiState(availability = AnkiAvailability.UNAVAILABLE)) }

        compose.onNodeWithTag(ANKI_INSTALL_TAG).assertDoesNotExist()
    }

    @Test
    fun `the whole screen renders in the app language on Android`() {
        compose.setContent { Anki(available(decks = mapOf("fr" to "Lekto::Français")), texts = appTextsFor("fr")) }

        compose.onNodeWithText("Cartes créées").assertIsDisplayed()
        compose.onNodeWithText("Les deux").assertIsDisplayed()
        compose.onNodeWithText("Reconnaissance").assertIsDisplayed()
        compose.onNodeWithText("Contexte").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Paquet cible").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Type de note").performScrollTo().assertIsDisplayed()
    }

    @Composable
    private fun Anki(
        state: AnkiUiState,
        actions: AnkiSettingsActions = AnkiSettingsActions(),
        texts: AppTexts? = null,
    ) {
        val screen: @Composable () -> Unit = {
            AnkiSettingsScreen(
                state = state,
                actions = actions,
                modifier = Modifier.size(width = 360.dp, height = 720.dp),
            )
        }
        MaterialTheme {
            if (texts == null) screen() else CompositionLocalProvider(LocalAppTexts provides texts) { screen() }
        }
    }
}

/** The state of an available bridge, with the card choice and decks a test names. */
private fun available(
    cards: AnkiCards = AnkiCards.BOTH,
    decks: Map<String, String> = mapOf("fr" to "Lekto::Français"),
): AnkiUiState = AnkiUiState(
    availability = AnkiAvailability.AVAILABLE,
    cards = cards,
    cardsLoaded = true,
    decks = decks,
)

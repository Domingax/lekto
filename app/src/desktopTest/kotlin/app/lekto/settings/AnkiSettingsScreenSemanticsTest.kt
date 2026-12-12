package app.lekto.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.anki.AnkiUiState
import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.integrations.anki.AnkiCards
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The **Anki** settings screen through semantics (issue #344; ticket #352; plate
 * C5): the three card choices with the current one marked and applied on tap,
 * the read-only target deck per **Reading language**, the read-only note type,
 * the note that bounds the choice to new sends, and the inert state when the
 * bridge is unavailable.
 */
@OptIn(ExperimentalTestApi::class)
class AnkiSettingsScreenSemanticsTest {

    @Test
    fun itOffersTheThreeCardChoices() = runComposeUiTest {
        anki(available())

        AnkiCards.entries.forEach { cards ->
            onNodeWithTag(ankiCardsOptionTag(cards)).performScrollTo().assertIsDisplayed()
        }
        onNodeWithText("Both").assertIsDisplayed()
        onNodeWithText("Recognition").assertIsDisplayed()
        onNodeWithText("Context").assertIsDisplayed()
        onNodeWithText("Recognition and context").assertIsDisplayed()
        onNodeWithText("The word, then the translation").assertIsDisplayed()
        onNodeWithText("The sentence with a blank").assertIsDisplayed()
    }

    @Test
    fun theCurrentChoiceIsMarked() = runComposeUiTest {
        anki(available(cards = AnkiCards.RECOGNITION))

        onNodeWithTag(ankiCardsOptionTag(AnkiCards.RECOGNITION)).assertIsSelected()
    }

    @Test
    fun bothCardsIsTheDefault() = runComposeUiTest {
        anki(available())

        onNodeWithTag(ankiCardsOptionTag(AnkiCards.BOTH)).assertIsSelected()
    }

    @Test
    fun choosingACardChoiceRaisesIt() = runComposeUiTest {
        var chosen: AnkiCards? = null
        anki(available(), AnkiSettingsActions(onSelectCards = { cards -> chosen = cards }))

        onNodeWithTag(ankiCardsOptionTag(AnkiCards.CONTEXT)).performScrollTo().performClick()

        assertEquals(AnkiCards.CONTEXT, chosen)
    }

    @Test
    fun theDeckRowsNameEachReadingLanguageAndTarget() = runComposeUiTest {
        anki(available(decks = mapOf("fr" to "Lekto::Français", "en" to "Lekto::English")))

        onNodeWithTag(ankiDeckTag("fr")).performScrollTo().assertTextContains("French")
        onNodeWithTag(ankiDeckTag("fr")).assertTextContains("Lekto::Français")
        onNodeWithTag(ankiDeckTag("en")).assertTextContains("Lekto::English")
        // A deck is derived from the language and has no override in v1: the row
        // is a printed fact, not a control.
        onNodeWithTag(ankiDeckTag("fr")).assertHasNoClickAction()
    }

    @Test
    fun theNoteTypeIsReadOnly() = runComposeUiTest {
        anki(available())

        onNodeWithTag(ANKI_NOTE_TYPE_TAG).performScrollTo().assertTextContains("Note type")
        onNodeWithTag(ANKI_NOTE_TYPE_TAG).assertTextContains("Lekto · 6 fields")
        onNodeWithTag(ANKI_NOTE_TYPE_TAG).assertHasNoClickAction()
    }

    @Test
    fun noDeckRowsAreDrawnBeforeTheFirstReadingLanguage() = runComposeUiTest {
        anki(available(decks = emptyMap()))

        onNodeWithTag(ankiDeckTag("fr")).assertDoesNotExist()
        onNodeWithText(
            "No reading language yet, so there is no target deck. It appears after your first book.",
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theScreenBoundsTheChoiceToNewSends() = runComposeUiTest {
        anki(available())

        onNodeWithText("The choice applies to new sends. Existing notes are not changed.")
            .performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theBackControlLeavesForSettings() = runComposeUiTest {
        var back = false
        anki(available(), AnkiSettingsActions(onBack = { back = true }))

        onNodeWithTag(ANKI_SETTINGS_BACK_TAG).performClick()

        assertTrue(back)
    }

    @Test
    fun theChoicesAreInertWithoutAnAvailableBridge() = runComposeUiTest {
        var chosen: AnkiCards? = null
        anki(
            AnkiUiState(availability = AnkiAvailability.NOT_INSTALLED),
            AnkiSettingsActions(onSelectCards = { cards -> chosen = cards }),
        )

        onNodeWithTag(ankiCardsOptionTag(AnkiCards.CONTEXT)).performClick()

        assertNull(chosen, "an unavailable bridge must not let a choice be made")
        onNodeWithTag(ankiCardsOptionTag(AnkiCards.CONTEXT)).assertIsNotEnabled()
    }

    @Test
    fun theWholeScreenRendersInTheAppLanguage() = runComposeUiTest {
        anki(available(decks = mapOf("fr" to "Lekto::Français")), texts = appTextsFor("fr"))

        onNodeWithText("Cartes créées").assertIsDisplayed()
        onNodeWithText("Les deux").assertIsDisplayed()
        onNodeWithText("Reconnaissance").assertIsDisplayed()
        onNodeWithText("Contexte").performScrollTo().assertIsDisplayed()
        onNodeWithText("Paquet cible").performScrollTo().assertIsDisplayed()
        onNodeWithText("Type de note").performScrollTo().assertIsDisplayed()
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

/** Renders the screen in the app theme, sized like a phone. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.anki(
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
    setContent {
        MaterialTheme {
            if (texts == null) screen() else CompositionLocalProvider(LocalAppTexts provides texts) { screen() }
        }
    }
}

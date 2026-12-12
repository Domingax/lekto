package app.lekto.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lekto.ANKI_ANKICONNECT_URL
import app.lekto.ANKI_DOWNLOAD_URL
import app.lekto.anki.AnkiUiState
import app.lekto.anki.AnkiUnavailable
import app.lekto.anki.LocalAnkiUnavailable
import app.lekto.desktopAnkiUnavailable
import app.lekto.integrations.anki.AnkiAvailability
import app.lekto.integrations.anki.AnkiCards
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import kotlin.math.abs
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
@Suppress("TooManyFunctions") // One test per screen state; splitting hides the surface.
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
            AnkiUiState(availability = AnkiAvailability.UNAVAILABLE),
            AnkiSettingsActions(onSelectCards = { cards -> chosen = cards }),
        )

        onNodeWithTag(ankiCardsOptionTag(AnkiCards.CONTEXT)).performClick()

        assertNull(chosen, "an unavailable bridge must not let a choice be made")
        onNodeWithTag(ankiCardsOptionTag(AnkiCards.CONTEXT)).assertIsNotEnabled()
    }

    @Test
    fun theInstallBoxExplainsAnkiAndNamesTheAddOnCode() = runComposeUiTest {
        anki(AnkiUiState(availability = AnkiAvailability.UNAVAILABLE), ankiUnavailable = desktopAnkiUnavailable)

        onNodeWithTag(ANKI_INSTALL_TAG).performScrollTo().assertIsDisplayed()
        onNodeWithText(
            "Anki is free software for learning and reviewing cards through spaced repetition. " +
                "Lekto can send it the words you discover in your reading.",
        ).assertIsDisplayed()
        // The code is readable text, not only part of the link's URL (ticket #436).
        onNodeWithText(
            "On a computer: Anki + the AnkiConnect add-on (code 2055492159). On Android: AnkiDroid.",
        ).assertIsDisplayed()
        // A reader who set AnkiConnect's own key would otherwise be told the add-on
        // is missing; the box says Lekto sends none (ticket #438).
        onNodeWithText("Lekto doesn't handle AnkiConnect's API key: leave it empty.").assertIsDisplayed()
    }

    @Test
    fun theInstallLinksStayOutsideTheSelectableText() = runComposeUiTest {
        anki(AnkiUiState(availability = AnkiAvailability.UNAVAILABLE), ankiUnavailable = desktopAnkiUnavailable)

        // The code must stay copyable, but a link inside the selection surface
        // shows the text cursor and invites a selection instead of opening
        // (ticket #438).
        onNodeWithTag(ANKI_INSTALL_TEXT_TAG).performScrollTo().assertIsDisplayed()
        onNode(
            hasTestTag(ankiInstallLinkTag(0)) and hasAnyAncestor(hasTestTag(ANKI_INSTALL_TEXT_TAG)),
        ).assertDoesNotExist()
        onNode(
            hasTestTag(ankiInstallLinkTag(1)) and hasAnyAncestor(hasTestTag(ANKI_INSTALL_TEXT_TAG)),
        ).assertDoesNotExist()
    }

    @Test
    fun theTwoInstallLinksAreLabelledAndOpenInTheBrowser() = runComposeUiTest {
        val opened = mutableListOf<String>()
        anki(
            AnkiUiState(availability = AnkiAvailability.UNAVAILABLE),
            AnkiSettingsActions(onOpenUrl = opened::add),
            ankiUnavailable = desktopAnkiUnavailable,
        )

        // A screen reader reads each link's own label, and the two read in parallel (ticket #436).
        onNodeWithTag(ankiInstallLinkTag(0)).performScrollTo().assertTextEquals("Download Anki")
        onNodeWithTag(ankiInstallLinkTag(1)).assertTextEquals("Install AnkiConnect")
        onNodeWithTag(ankiInstallLinkTag(0)).performClick()
        onNodeWithTag(ankiInstallLinkTag(1)).performClick()

        assertEquals(listOf(ANKI_DOWNLOAD_URL, ANKI_ANKICONNECT_URL), opened)
    }

    @Test
    fun theTwoInstallLinksShareOneCompactRow() = runComposeUiTest {
        anki(AnkiUiState(availability = AnkiAvailability.UNAVAILABLE), ankiUnavailable = desktopAnkiUnavailable)

        val first = onNodeWithTag(ankiInstallLinkTag(0)).getUnclippedBoundsInRoot()
        val second = onNodeWithTag(ankiInstallLinkTag(1)).getUnclippedBoundsInRoot()

        assertTrue(
            abs(first.top.value - second.top.value) < 1f,
            "the two links stand on one row: $first then $second",
        )
        assertTrue(second.left > first.left, "the second link follows the first")
    }

    @Test
    fun theInstallBoxEmphasisesTheNamesAndTheAddOnCode() = runComposeUiTest {
        anki(AnkiUiState(availability = AnkiAvailability.UNAVAILABLE), ankiUnavailable = desktopAnkiUnavailable)

        assertBold(
            text = "On a computer: Anki + the AnkiConnect add-on (code 2055492159). On Android: AnkiDroid.",
            tokens = listOf("Anki", "AnkiConnect", "AnkiDroid", "2055492159"),
        )
        assertBold(
            text = "Anki is free software for learning and reviewing cards through spaced repetition. " +
                "Lekto can send it the words you discover in your reading.",
            tokens = listOf("Anki"),
        )
    }

    @Test
    fun theInstallBoxIsGoneOnceTheBridgeAnswers() = runComposeUiTest {
        anki(available(), ankiUnavailable = desktopAnkiUnavailable)

        onNodeWithTag(ANKI_INSTALL_TAG).assertDoesNotExist()
    }

    @Test
    fun theInstallBoxReadsInTheAppLanguage() = runComposeUiTest {
        anki(
            AnkiUiState(availability = AnkiAvailability.UNAVAILABLE),
            ankiUnavailable = desktopAnkiUnavailable,
            texts = appTextsFor("fr"),
        )

        onNodeWithText(
            "Anki est un logiciel libre qui permet d'apprendre et de réviser des cartes grâce à " +
                "la répétition espacée. Lekto peut lui envoyer les mots que vous découvrez au travers de vos lectures.",
        ).performScrollTo().assertIsDisplayed()
        onNodeWithText(
            "Sur ordinateur : Anki + l'extension AnkiConnect (code 2055492159). Sur Android : AnkiDroid.",
        ).assertIsDisplayed()
        onNodeWithText("Lekto ne gère pas la clé API d'AnkiConnect : laissez-la vide.").assertIsDisplayed()
        onNodeWithText("Télécharger Anki").assertIsDisplayed()
        onNodeWithText("Installer AnkiConnect").assertIsDisplayed()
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

/** Asserts every [token] in [text] carries a bold span, the one emphasis the box adds. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.assertBold(text: String, tokens: List<String>) {
    val annotated = onNodeWithText(text).fetchSemanticsNode()
        .config[SemanticsProperties.Text]
        .first()
    tokens.forEach { token ->
        val start = annotated.text.indexOf(token)
        assertTrue(start >= 0, "'$token' must be part of the box's sentence")
        assertTrue(
            annotated.spanStyles.any { span ->
                span.item.fontWeight == FontWeight.Bold &&
                    span.start <= start &&
                    span.end >= start + token.length
            },
            "'$token' must be bold",
        )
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
    ankiUnavailable: AnkiUnavailable = AnkiUnavailable.Default,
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
            CompositionLocalProvider(LocalAnkiUnavailable provides ankiUnavailable) {
                if (texts == null) screen() else CompositionLocalProvider(LocalAppTexts provides texts) { screen() }
            }
        }
    }
}

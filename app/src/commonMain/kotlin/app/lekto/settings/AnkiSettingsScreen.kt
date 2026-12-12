package app.lekto.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import app.lekto.anki.AnkiInstallLink
import app.lekto.anki.AnkiUiState
import app.lekto.anki.LocalAnkiUnavailable
import app.lekto.integrations.anki.AnkiCards
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.ui.HAIRLINE_THICKNESS
import app.lekto.ui.ScreenHeader
import app.lekto.ui.SelectablePressable
import app.lekto.ui.TextAction
import app.lekto.ui.rowHover

/** The test tag on the way back to Settings, so a UI test can click exactly it. */
internal const val ANKI_SETTINGS_BACK_TAG: String = "anki-settings-back"

/** The test tag on the screen's title, so a test can tell the screen from the shell's bar. */
internal const val ANKI_SETTINGS_TITLE_TAG: String = "anki-settings-title"

/** The test tag on the read-only note type row, so a test can prove it is not a control. */
internal const val ANKI_NOTE_TYPE_TAG: String = "anki-note-type"

/** The test tag on the install box, so a test can prove it exists only while unreachable. */
internal const val ANKI_INSTALL_TAG: String = "anki-install"

/** The test tag on the install box's selectable text, so a test can prove the links stay outside it. */
internal const val ANKI_INSTALL_TEXT_TAG: String = "anki-install-text"

/** The test tag on one install link, so a UI test can click exactly it. */
internal fun ankiInstallLinkTag(index: Int): String = "anki-install-link-$index"

/** The test tag on one **Cartes créées** entry, so a UI test can choose exactly it. */
internal fun ankiCardsOptionTag(cards: AnkiCards): String = "anki-cards-${cards.name.lowercase()}"

/** The test tag on one reading language's read-only deck row. */
internal fun ankiDeckTag(language: String): String = "anki-deck-$language"

/**
 * The actions the **Anki** screen raises (ticket #352): choose which cards a new
 * send creates, open one of the install box's links in the reader's browser, or
 * go back to Settings. The choice applies at once — it is reversible, so it needs
 * no confirmation — and is persisted by the app.
 */
data class AnkiSettingsActions(
    val onSelectCards: (AnkiCards) -> Unit = {},
    val onOpenUrl: (String) -> Unit = {},
    val onBack: () -> Unit = {},
)

/**
 * The **Anki** settings screen (issue #344; ticket #352; plate C5): **Cartes
 * créées**, three selectable entries — **Les deux**, **Reconnaissance**,
 * **Contexte** — and, read-only, **Paquet cible** per **Reading language** and
 * the **Lekto** note type.
 *
 * The card choice is a global setting that applies to new sends only; the note
 * under it says so, so the screen never promises to change a note already in
 * Anki. The deck is derived from the language and has no override in v1, so its
 * rows are printed facts, not controls: no chevron, no press semantics.
 *
 * The screen owns no state and raises [actions]. When the bridge is unavailable
 * every choice is inert — the index row is already inert on Android — and, on
 * desktop, a box above them explains what Anki is and what to install, with the
 * two links that get the reader there (ticket #436). The box exists only here and
 * only while Anki cannot be reached; nothing in the reader advertises Anki.
 */
@Composable
fun AnkiSettingsScreen(state: AnkiUiState, actions: AnkiSettingsActions, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = LektoSpacing.InsidePanel),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenBlocks),
    ) {
        ScreenHeader(
            title = LocalAppTexts.current[TextKey.SECTION_ANKI],
            backTag = ANKI_SETTINGS_BACK_TAG,
            titleTag = ANKI_SETTINGS_TITLE_TAG,
            onBack = actions.onBack,
        )
        Column(
            Modifier.padding(horizontal = LektoSpacing.ScreenEdge),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenBlocks),
        ) {
            InstallExplanation(state, actions.onOpenUrl)
            CardsSection(state, actions)
            DeckSection(state)
        }
    }
}

/**
 * The desktop's install box, shown only while Anki is unreachable: what Anki is,
 * which Anki each platform needs, and the two links. A platform that supplies no
 * [app.lekto.anki.AnkiInstall] — Android, whose AnkiDroid needs no add-on — shows
 * nothing here.
 *
 * The box is a real surface, not a run of naked text: the paper's background, an
 * outline, rounded corners and inner padding set it apart from the screen. Its
 * sentences come from the platform's [TextKey]s, with the product names and the
 * add-on code in bold so the code can be found at a glance, and those sentences
 * are selectable so the reader can copy that code (ticket #438).
 *
 * The links stand **outside** that selection surface: inside it they would show
 * the text cursor and start a selection on press, when they are meant to be
 * clicked. The copy itself is unchanged.
 */
@Composable
private fun InstallExplanation(state: AnkiUiState, onOpenUrl: (String) -> Unit) {
    val install = LocalAnkiUnavailable.current.install
    if (state.available || install == null) return
    val texts = LocalAppTexts.current
    val theme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .testTag(ANKI_INSTALL_TAG)
            .background(theme.background, LektoRadii.Surface)
            .border(HAIRLINE_THICKNESS, theme.outline, LektoRadii.Surface)
            .padding(LektoSpacing.InsidePanel),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        SelectionContainer(Modifier.testTag(ANKI_INSTALL_TEXT_TAG)) {
            Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
                Text(emphasised(texts[install.title]), style = MaterialTheme.typography.titleMedium)
                BoxLine(texts[install.intro])
                BoxLine(texts[install.platforms])
                BoxLine(texts[install.apiKey])
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
            install.links.forEachIndexed { index, link ->
                InstallLink(link, onOpenUrl, index)
            }
        }
    }
}

/** One muted sentence of the install box, with the names and the code in bold. */
@Composable
private fun BoxLine(sentence: String) {
    Text(
        text = emphasised(sentence),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * The install box's emphasis: the two apps, the add-on and its code carry a bold
 * span. Longer names come first so `Anki` never decides the span of
 * `AnkiConnect`; overlapping spans only make the same word bolder (ticket #438).
 */
private fun emphasised(sentence: String): AnnotatedString = buildAnnotatedString {
    append(sentence)
    INSTALL_EMPHASIS.forEach { token ->
        var start = sentence.indexOf(token)
        while (start >= 0) {
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, start + token.length)
            start = sentence.indexOf(token, start + token.length)
        }
    }
}

/** The words the install box sets in bold, longest first. */
private val INSTALL_EMPHASIS = listOf("AnkiConnect", "AnkiDroid", "Anki", "2055492159")

/** One install link: an underlined label that opens through the app's URL handler. */
@Composable
private fun InstallLink(link: AnkiInstallLink, onOpenUrl: (String) -> Unit, index: Int) {
    TextAction(
        onClick = { onOpenUrl(link.url) },
        modifier = Modifier.testTag(ankiInstallLinkTag(index)),
    ) {
        Text(
            text = LocalAppTexts.current[link.label],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            textDecoration = TextDecoration.Underline,
        )
    }
}

/** **Cartes créées**: the three choices, the current one checked, and the note that bounds them. */
@Composable
private fun CardsSection(state: AnkiUiState, actions: AnkiSettingsActions) {
    val texts = LocalAppTexts.current
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
        FormGroupLabel(texts[TextKey.ANKI_CARDS_TITLE])
        Column(Modifier.selectableGroup()) {
            AnkiCards.entries.forEachIndexed { index, cards ->
                CardsEntry(
                    cards = cards,
                    selected = state.cardsLoaded && cards == state.cards,
                    enabled = state.available,
                    onClick = { actions.onSelectCards(cards) },
                )
                if (index != AnkiCards.entries.lastIndex) FormHairline()
            }
        }
        Text(
            text = texts[TextKey.ANKI_SETTINGS_NOTE],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One card choice: its name, what it creates, and the check that marks the current one. */
@Composable
private fun CardsEntry(cards: AnkiCards, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    SelectablePressable(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .rowHover(hovered && enabled)
            .testTag(ankiCardsOptionTag(cards)),
        role = Role.RadioButton,
        interactionSource = interaction,
    ) {
        Row(
            Modifier.padding(vertical = LektoSpacing.BetweenRows),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.InsidePanel),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair)) {
                CardsEntryName(cards, selected, enabled)
                Text(
                    text = LocalAppTexts.current.ankiCardsDetail(cards),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) ChoiceCheck()
        }
    }
}

/** A card choice's name, weighted for the current one and dimmed when the bridge is inert. */
@Composable
private fun CardsEntryName(cards: AnkiCards, selected: Boolean, enabled: Boolean) {
    Text(
        text = LocalAppTexts.current.ankiCardsName(cards),
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        color = if (enabled) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * **Paquet cible** and the note type: one read-only row per **Reading language**
 * (`Lekto::Français`), then the single `Lekto` note type. With no reading
 * language there is no deck to name, so the group says that instead of standing
 * empty.
 */
@Composable
private fun DeckSection(state: AnkiUiState) {
    val texts = LocalAppTexts.current
    Column(verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
        FormGroupLabel(texts[TextKey.ANKI_TARGET_DECK])
        Column {
            if (state.decks.isEmpty()) {
                Text(
                    text = texts[TextKey.ANKI_NO_READING_LANGUAGE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = LektoSpacing.BetweenRows),
                )
                FormHairline()
            } else {
                state.decks.forEach { (language, deck) ->
                    ReadOnlyRow(
                        title = texts.languageName(language),
                        value = deck,
                        tag = ankiDeckTag(language),
                    )
                    FormHairline()
                }
            }
            ReadOnlyRow(
                title = texts[TextKey.ANKI_NOTE_TYPE],
                value = texts[TextKey.ANKI_NOTE_TYPE_VALUE],
                tag = ANKI_NOTE_TYPE_TAG,
            )
        }
        Text(
            text = texts[TextKey.ANKI_TARGET_DECK_NOTE],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One printed fact: its name at the start, its value at the trailing edge, and no press. */
@Composable
private fun ReadOnlyRow(title: String, value: String, tag: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = LektoSpacing.BetweenRows)
            .semantics(mergeDescendants = true) {}
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

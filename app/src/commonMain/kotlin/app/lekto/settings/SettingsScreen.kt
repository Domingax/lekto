package app.lekto.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.lekto.APP_VERSION
import app.lekto.anki.AnkiUiState
import app.lekto.anki.LocalAnkiUnavailable
import app.lekto.core.offline.OfflineModelState
import app.lekto.core.offline.TranslationEngine
import app.lekto.navigation.ShellSection
import app.lekto.offline.TranslationUiState
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.ui.ScrollEdge
import app.lekto.ui.sectionTitle
import kotlin.time.Clock
import kotlin.time.Instant

/** The test tag on the way to the **Languages** surface, so a UI test can click exactly it. */
internal const val LANGUAGES_LINK_TAG: String = "settings-languages"

/** The test tag on the way to the **Appearance** screen, so a UI test can click exactly it. */
internal const val APPEARANCE_LINK_TAG: String = "settings-appearance"

/** The test tag on the way to the **App language** screen, so a UI test can click exactly it. */
internal const val APP_LANGUAGE_LINK_TAG: String = "settings-app-language"

/** The test tag on the way to the **Translation** screen, so a UI test can click exactly it. */
internal const val TRANSLATION_LINK_TAG: String = "settings-translation"

/** The test tag on the way to the **Vault and sync** screen, so a UI test can click exactly it. */
internal const val VAULT_LINK_TAG: String = "settings-vault"

/** The test tag on the way to the **Anki** screen, so a UI test can click exactly it. */
internal const val ANKI_LINK_TAG: String = "settings-anki"

/** The test tag on the way to the attribution screen, so a UI test can click exactly it. */
internal const val ATTRIBUTION_LINK_TAG: String = "settings-attribution"

/** The test tag on the way to the **About** screen, so a UI test can click exactly it. */
internal const val ABOUT_LINK_TAG: String = "settings-about"

/** The test tag on the way back into the first-launch guide (issue #277). */
internal const val GUIDE_LINK_TAG: String = "settings-guide"

/** The test tag on the screen's title, so a test can tell the screen from the shell's bar (issue #185). */
internal const val SETTINGS_TITLE_TAG: String = "settings-title"

/**
 * The actions the settings index raises: the nine ways into the surfaces below
 * it (issues #213, #214). The index carries no control of its own, and no back
 * action — the shell's bar and the back stack replace it (issue #185). Each
 * surface below owns its own type, so this bundle never widens again (issue #391).
 */
data class SettingsActions(
    val onOpenAppearance: () -> Unit = {},
    val onOpenAppLanguage: () -> Unit = {},
    val onOpenLanguages: () -> Unit = {},
    val onOpenGuide: () -> Unit = {},
    val onOpenTranslation: () -> Unit = {},
    val onOpenVault: () -> Unit = {},
    val onOpenAttribution: () -> Unit = {},
    val onOpenAbout: () -> Unit = {},
    val onOpenAnki: () -> Unit = {},
)

/**
 * The settings screen as the index `docs/design.md` §7.5 asks for (issue #214):
 * a row per area, its current value under it, grouped in the sentence-case labels
 * **Reading**, **Data** and **Application**.
 *
 * The rows carry no controls. Every value that needs changing lives a screen
 * away — **Appearance** (ADR-0036), **App language** (ADR-0034), **Languages**,
 * the **LLM provider** and **Vault and sync** screens (issue #213), the
 * attribution screen and **About** — so a reader changes a setting where it is
 * explained, and the index stays a map.
 *
 * [now] is the clock the **Vault and sync** row's "Synced 2 minutes ago" is read
 * against; it is a parameter because a hard-coded clock cannot be driven by a test
 * (docs/development.md, "Deterministic seams").
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    now: Instant = Clock.System.now(),
) {
    // The column's own offset drives the header's scroll edge (issue #339).
    val scroll = rememberScrollState()
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = LektoSpacing.ScreenEdge, vertical = LektoSpacing.InsidePanel),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenBlocks),
        ) {
            Header()
            ReadingGroup(state, actions)
            DataGroup(state, actions, now)
            ApplicationGroup(actions)
        }
        ScrollEdge(scroll, Modifier.align(Alignment.TopCenter))
    }
}

/** The **Reading** group: how the app looks, the interface language, and what the reader reads. */
@Composable
private fun ReadingGroup(state: SettingsUiState, actions: SettingsActions) {
    val texts = LocalAppTexts.current
    SettingsGroup(
        label = texts[TextKey.SETTINGS_GROUP_READING],
        rows = listOf(
            IndexEntry(
                tag = APPEARANCE_LINK_TAG,
                title = texts[TextKey.SECTION_APPEARANCE],
                value = texts.themeName(state.appTheme),
                onClick = actions.onOpenAppearance,
            ),
            IndexEntry(
                tag = APP_LANGUAGE_LINK_TAG,
                title = texts[TextKey.SECTION_APP_LANGUAGE],
                value = texts.languageName(state.appLanguage),
                onClick = actions.onOpenAppLanguage,
            ),
            IndexEntry(
                tag = LANGUAGES_LINK_TAG,
                title = texts[TextKey.SETTINGS_READING_LANGUAGES],
                value = readingLanguagesValue(state),
                onClick = actions.onOpenLanguages,
            ),
            IndexEntry(
                tag = TRANSLATION_LINK_TAG,
                title = texts[TextKey.SECTION_TRANSLATION],
                value = translationValue(state.translation),
                onClick = actions.onOpenTranslation,
            ),
        ),
    )
}

/** The **Data** group: what leaves this device, through sync or into Anki. */
@Composable
private fun DataGroup(state: SettingsUiState, actions: SettingsActions, now: Instant) {
    val texts = LocalAppTexts.current
    SettingsGroup(
        label = texts[TextKey.SETTINGS_GROUP_DATA],
        rows = listOf(
            IndexEntry(
                tag = VAULT_LINK_TAG,
                title = texts[TextKey.VAULT_AND_SYNC],
                value = syncValue(state.sync, now),
                onClick = actions.onOpenVault,
            ),
            IndexEntry(
                tag = ANKI_LINK_TAG,
                title = texts[TextKey.SECTION_ANKI],
                value = ankiValue(state.anki),
                // Desktop's screen explains what to install, so its row opens
                // even before Anki answers; Android's only greys out choices, so
                // its row stays a printed fact (ticket #436).
                enabled = state.anki.available || LocalAnkiUnavailable.current.opensWhileUnavailable,
                onClick = actions.onOpenAnki,
            ),
        ),
    )
}

/** The **Application** group: the licences and the build the reader is holding. */
@Composable
private fun ApplicationGroup(actions: SettingsActions) {
    val texts = LocalAppTexts.current
    SettingsGroup(
        label = texts[TextKey.SETTINGS_GROUP_APPLICATION],
        rows = listOf(
            IndexEntry(
                tag = GUIDE_LINK_TAG,
                title = texts[TextKey.GUIDE],
                value = null,
                onClick = actions.onOpenGuide,
            ),
            IndexEntry(
                tag = ATTRIBUTION_LINK_TAG,
                title = texts[TextKey.ATTRIBUTION],
                value = null,
                onClick = actions.onOpenAttribution,
            ),
            IndexEntry(
                tag = ABOUT_LINK_TAG,
                title = texts[TextKey.ABOUT],
                value = texts.message(AppMessage.of(TextKey.ABOUT_VERSION, APP_VERSION)),
                onClick = actions.onOpenAbout,
            ),
        ),
    )
}

/** The **Reading languages** row's value: the reader's languages, most-read first. */
@Composable
private fun readingLanguagesValue(state: SettingsUiState): String {
    val texts = LocalAppTexts.current
    return if (state.readingLanguages.isEmpty()) {
        texts[TextKey.SETTINGS_NO_READING_LANGUAGES]
    } else {
        state.readingLanguages.joinToString(", ") { language -> texts.languageName(language) }
    }
}

/**
 * The **Translation** row's value (issues #370, #377; spec #367): the engine that
 * can actually answer. A stored choice whose engine is unusable is not reported
 * as if it were live — the screen keeps it only to explain what is missing — so
 * the row reads **Set up** instead. Below the memory floor it names the device's
 * limit, and while the stored choice is still being read it shows no value, so
 * the default never flashes over it.
 */
@Composable
private fun translationValue(state: TranslationUiState): String? {
    if (!state.loaded) return null
    val texts = LocalAppTexts.current
    return when {
        state.engine == TranslationEngine.OFFLINE -> offlineIndexValue(state, texts)
        state.providerConfigured -> texts[TextKey.YOUR_PROVIDER]
        !state.available -> texts[TextKey.TRANSLATION_INDEX_UNAVAILABLE]
        else -> texts[TextKey.TRANSLATION_INDEX_CONFIGURE]
    }
}

/** The offline engine's index value: its live state, or the setup line when it cannot answer. */
private fun offlineIndexValue(state: TranslationUiState, texts: AppTexts): String = when {
    state.modelState is OfflineModelState.BelowMemoryFloor -> texts[TextKey.TRANSLATION_INDEX_BELOW_FLOOR]
    state.modelState == OfflineModelState.Installed -> texts[TextKey.TRANSLATION_INDEX_OFFLINE]
    else -> texts[TextKey.TRANSLATION_INDEX_CONFIGURE]
}

/** The **Vault and sync** row's value: when it last ran, or the status at rest. */
@Composable
private fun syncValue(state: SyncUiState, now: Instant): String {
    val texts = LocalAppTexts.current
    if (!state.available) return texts[TextKey.SETTINGS_NOT_AVAILABLE]
    // A failed run is not a sync that happened, so the row keeps the status and
    // leaves the reason to the screen (issue #214).
    val lastRunAt = state.lastRunAt?.takeUnless { state.lastSync is SyncResult.Failure }
    return if (lastRunAt == null) texts.message(state.status) else texts.message(lastSyncLabel(now, lastRunAt))
}

/**
 * The **Anki** row's value (ticket #352): when the bridge can be reached, the
 * card choice and the target deck — `Les deux · Lekto::Français` — or a count of
 * decks when the library reads in several languages (`Les deux · 2 paquets`),
 * because naming one of them would hide the others. When it cannot, the row says
 * why in the platform's own words — **App not available**, **AnkiDroid API
 * disabled** on Android; **Anki isn't running, or the AnkiConnect add-on
 * isn't installed** on desktop — so the row tells the reader what to check
 * instead of only showing that it is inert (tickets #433, #436, #438).
 *
 * While the choice is being read from the store the enabled row shows no value
 * (ticket #353): a slow disk must not flash the default and then replace it with
 * the stored choice.
 */
@Composable
private fun ankiValue(state: AnkiUiState): String? {
    val texts = LocalAppTexts.current
    return when {
        !state.available -> LocalAnkiUnavailable.current.row(state.availability)?.let(texts::get)

        !state.cardsLoaded -> null

        else -> {
            val cards = texts.ankiCardsName(state.cards)
            val decks = state.decks.values
            when (decks.size) {
                0 -> cards
                1 -> "$cards · ${decks.first()}"
                else -> "$cards · ${texts.count(decks.size, TextKey.ANKI_DECKS_ONE, TextKey.ANKI_DECKS)}"
            }
        }
    }
}

/** The screen's title alone: the shell's bar and the back stack replace its old way back (issue #185). */
@Composable
private fun Header() {
    Text(
        text = LocalAppTexts.current[TextKey.SETTINGS],
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.testTag(SETTINGS_TITLE_TAG).sectionTitle(ShellSection.SETTINGS),
    )
}

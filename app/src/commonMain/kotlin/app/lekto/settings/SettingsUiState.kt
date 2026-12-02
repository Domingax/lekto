package app.lekto.settings

import app.lekto.anki.AnkiUiState
import app.lekto.core.language.AppLanguages
import app.lekto.core.theme.AppTheme
import app.lekto.offline.TranslationUiState

/**
 * What the settings screen renders: one state bundle per section. A later
 * section — reading preferences, say — is a new field here plus a new section
 * composable, not a redesign (issues #20, #28, #88).
 *
 * [appLanguage] is the device's own language (ADR-0034): the language of the
 * app's texts and of every translation it makes. [appTheme] is the device's own
 * **App theme** (ADR-0036), shown here as its current name; the choice itself is
 * made on the **Appearance** screen. [readingLanguages] is the set of **Reading
 * language**s the reader has books in, already ordered for display (issue #214;
 * see [readingLanguages]). The **Reader level**, the **Difficulty
 * table** and the **Dictionary pack** left for the **Languages** surface (issues
 * #147, #148, #149); this screen holds only the app's own configuration.
 *
 * [anki] is the Anki section's state (ticket #352): its card choice and the deck
 * each reading language targets. It defaults to an unavailable bridge with the
 * both-card choice, so a test helper that names only the fields it needs still
 * compiles and the index row is honestly inert.
 */
data class SettingsUiState(
    val appLanguage: String = AppLanguages.ENGLISH,
    val appTheme: AppTheme = AppTheme.DEFAULT,
    val readingLanguages: List<String> = emptyList(),
    val vault: VaultUiState = VaultUiState(),
    val provider: ProviderUiState = ProviderUiState(),
    val translation: TranslationUiState = TranslationUiState(),
    val sync: SyncUiState = SyncUiState(),
    val anki: AnkiUiState = AnkiUiState(),
)

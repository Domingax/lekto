package app.lekto.language

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import app.lekto.artifact.ArtifactInstallController
import app.lekto.core.language.publishedTranslationLanguages
import app.lekto.reader.MasteryController

/**
 * The **Languages** surface's wiring (issues #146, #147, #148, #149; ADR-0034),
 * moved out of `App.kt` into its own package (issue #392): the controller the
 * manifest is read through, the published artifacts' one state holder, the mastery
 * composition the **Reader level** is read and written through, and the
 * **Translation language** the choice fills. [systemLanguage] is the platform's
 * report, one of the defaults the surface applies.
 */
internal class LanguagesSession(
    val language: LanguageController?,
    val artifacts: ArtifactInstallController?,
    val mastery: MasteryController?,
    val languageSettings: LanguageSettingsController?,
    val systemLanguage: String?,
)

/** Builds the Languages session once, above the router, over the controllers the root owns. */
@Suppress("LongParameterList") // The surface's controllers and the platform fact it defaults from.
@Composable
internal fun rememberLanguagesSession(
    language: LanguageController?,
    artifacts: ArtifactInstallController?,
    mastery: MasteryController?,
    languageSettings: LanguageSettingsController?,
    systemLanguage: String?,
): LanguagesSession = remember(language, artifacts, mastery, languageSettings, systemLanguage) {
    LanguagesSession(language, artifacts, mastery, languageSettings, systemLanguage)
}

/** Where the surface leads: the attribution screen for the data it offers, and back into Settings. */
internal class LanguagesNavigation(val onOpenAttribution: () -> Unit, val onBack: () -> Unit)

/**
 * The **Languages** destination: it starts the controller once, so a first launch
 * fetches the manifest while a later one reads the cached copy, renders the
 * catalogue it reports together with the reader's declared **Reader level** per
 * language — read and written through the mastery composition, the single source
 * of the level (ADR-0030) — carries each language's **Difficulty table** and each
 * published **Dictionary pack** state and download, and offers the reader the
 * **Translation language**s the manifest publishes. It carries the way to the
 * attribution screen for the data it offers.
 *
 * When the offered languages change it re-reads each one's table and dictionary
 * state, so an asset already installed on this device shows as installed, and a
 * download recolours the open book through the mastery composition with no
 * relaunch (ADR-0030). It also fills the translation-language default from the
 * now-known catalogue, so a device whose language a pack serves needs no choice.
 *
 * It collects its own state: only this screen reads the manifest's live catalogue,
 * so the root has no reason to hold it.
 */
@Composable
internal fun LanguagesDestination(session: LanguagesSession, navigation: LanguagesNavigation) {
    val state = session.language?.state?.collectAsState()?.value ?: LanguagesUiState()
    val artifactStates = session.artifacts?.states?.collectAsState()?.value.orEmpty()
    LaunchedEffect(session.language) { session.language?.start() }
    LaunchedEffect(session.artifacts, state.languages) { session.artifacts?.refresh(state.languages) }
    LaunchedEffect(session.languageSettings, state.languages, session.systemLanguage) {
        session.languageSettings?.applyTranslationLanguageDefault(session.systemLanguage, state.languages)
    }
    LanguagesScreen(
        state = state,
        levels = session.mastery?.levels().orEmpty(),
        artifacts = artifactStates,
        translationLanguage = session.languageSettings?.translationLanguage,
        translationLanguages = publishedTranslationLanguages(state.languages),
        actions = LanguagesActions(
            onReload = { session.language?.reload() },
            onSetLevel = { code, level -> session.mastery?.setLevel(code, level) },
            onClearLevel = { code -> session.mastery?.clearLevel(code) },
            onDownloadDifficulty = { code, artifact -> session.artifacts?.installDifficulty(code, artifact) },
            onDismissDifficultyError = { artifact -> session.artifacts?.dismissError(artifact) },
            onDownloadDictionary = { reading, translation, artifact ->
                session.artifacts?.installDictionary(reading, translation, artifact)
            },
            onDismissDictionaryError = { artifact -> session.artifacts?.dismissError(artifact) },
            onSetTranslationLanguage = { code -> session.languageSettings?.chooseTranslationLanguage(code) },
            onOpenAttribution = navigation.onOpenAttribution,
            onBack = navigation.onBack,
        ),
    )
}

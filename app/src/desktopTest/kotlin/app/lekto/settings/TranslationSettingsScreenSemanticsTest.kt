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
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.core.offline.OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES
import app.lekto.core.offline.OfflineDownloadProgress
import app.lekto.core.offline.OfflineModel
import app.lekto.core.offline.OfflineModelState
import app.lekto.core.offline.OfflineModels
import app.lekto.core.offline.TranslationEngine
import app.lekto.offline.TranslationUiState
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The **Translation** screen through semantics (issues #370, #377; docs/design.md
 * §7.5, §7.6): the segmented engine choice, its hairline and disabled paint, and
 * the two index rows that open the **Offline model** and **LLM provider** screens.
 * The model card's seven states and the delete dialog live on the model screen's
 * own suite now.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions", "LargeClass") // One screen, one test per state; splitting hides the index.
class TranslationSettingsScreenSemanticsTest {

    @Test
    fun theScreenNamesItselfAndGoesBack() = runComposeUiTest {
        var wentBack = false
        translate(onBack = { wentBack = true })

        onNodeWithTag(TRANSLATION_SETTINGS_TITLE_TAG).assertIsDisplayed()
        onNodeWithTag(TRANSLATION_BACK_TAG).performClick()

        assertTrue(wentBack)
    }

    @Test
    fun theEngineChoiceCarriesItsGroupLabelAndAHairlineBetweenTheSegments() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed))

        onNodeWithText("Engine").performScrollTo().assertIsDisplayed()
        onNodeWithTag(TRANSLATION_SEGMENT_DIVIDER_TAG).assertIsDisplayed()
    }

    @Test
    fun theTwoConfigurationRowsCarryTheConfigurationLabel() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed))

        onNodeWithText("Configuration").performScrollTo().assertIsDisplayed()
        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertIsDisplayed()
        onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).assertIsDisplayed()
    }

    @Test
    fun theOfflineRowNamesTheNotDownloadedModelAndOpensItsScreen() = runComposeUiTest {
        var opened = false
        translate(
            state = state(modelState = OfflineModelState.NotDownloaded),
            actions = SettingsActions(onOpenTranslationModel = { opened = true }),
        )

        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG)
            .performScrollTo()
            .assertIsEnabled()
            .assertTextContains("Offline translator")
            .assertTextContains("Not downloaded")
        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).performClick()

        assertTrue(opened, "the model row opens the Offline model screen")
    }

    @Test
    fun theOfflineRowSaysDownloadingWhileBytesArrive() = runComposeUiTest {
        translate(
            state = state(
                modelState = OfflineModelState.Downloading,
                progress = OfflineDownloadProgress.Downloading(
                    DOWNLOADED_BYTES,
                    OfflineModels.SHIPPED.sizeBytes,
                ),
            ),
        )

        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertTextContains("Downloading…")
    }

    @Test
    fun theOfflineRowSaysCheckingWhileTheFileVerifies() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Checking))

        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertTextContains("Checking…")
    }

    @Test
    fun theOfflineRowSaysInstalled() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed))

        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertTextContains("Installed")
    }

    @Test
    fun theOfflineRowSaysFailed() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Failed))

        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertTextContains("Failed")
    }

    @Test
    fun theOfflineRowSaysNotEnoughSpace() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.NoSpace(freeBytes = 400_000_000)))

        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertTextContains("Not enough space")
    }

    @Test
    fun theOfflineRowSaysThePhoneCannotRunTheModel() = runComposeUiTest {
        translate(
            state = state(
                modelState = OfflineModelState.BelowMemoryFloor(OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES),
            ),
        )

        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG)
            .performScrollTo()
            .assertTextContains("Not available on this phone")
        onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun anInstalledOlderVersionReadsUpdateAvailable() = runComposeUiTest {
        translate(
            state = state(
                model = OfflineModels.SHIPPED.copy(version = NEW_VERSION),
                modelState = OfflineModelState.Installed,
                installedVersion = OLD_VERSION,
            ),
        )

        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertTextContains("Update available")
    }

    @Test
    fun theOfflineRowIsInertOnlyWhenThePlatformHasNoOfflineServices() = runComposeUiTest {
        translate(state = TranslationUiState(available = false))

        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG)
            .performScrollTo()
            .assertHasNoClickAction()
            .assertTextContains("Offline translator")
            .assertTextContains("Not available on this phone")
    }

    @Test
    fun theProviderRowNamesTheConfiguredProviderAndItsModel() = runComposeUiTest {
        translate(
            state = state(
                modelState = OfflineModelState.Installed,
                providerLabel = "Anthropic",
                providerModel = "claude-3",
            ),
        )

        onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).assertTextContains("Your provider")
            .assertTextContains("Anthropic · claude-3")
    }

    @Test
    fun theUnconfiguredProviderRowSaysHowToSetOneUp() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed, providerConfigured = false))

        onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).assertTextContains("Configure a provider")
    }

    @Test
    fun theProviderRowOpensTheProviderScreen() = runComposeUiTest {
        var opened = false
        translate(
            state = state(modelState = OfflineModelState.Installed),
            actions = SettingsActions(onOpenProvider = { opened = true }),
        )

        onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).performScrollTo().performClick()

        assertTrue(opened)
    }

    @Test
    fun theStoredUsableOfflineChoiceIsTheSelectedSegment() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed, engine = TranslationEngine.OFFLINE))

        onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsSelected()
        onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertIsNotSelected()
    }

    @Test
    fun theOfflineSegmentIsInactiveUntilAModelIsInstalled() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.NotDownloaded))

        onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotEnabled().assertIsNotSelected()
    }

    @Test
    fun anInstalledModelLetsTheReaderChooseTheOfflineTranslator() = runComposeUiTest {
        var chosen: TranslationEngine? = null
        translate(
            state = state(modelState = OfflineModelState.Installed, engine = TranslationEngine.PROVIDER),
            actions = SettingsActions(onSelectTranslationEngine = { engine -> chosen = engine }),
        )

        onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().performClick()

        assertEquals(TranslationEngine.OFFLINE, chosen)
    }

    @Test
    fun aStoredChoiceThatCannotAnswerLeavesNoSegmentSelected() = runComposeUiTest {
        translate(
            state = state(
                modelState = OfflineModelState.NotDownloaded,
                engine = TranslationEngine.OFFLINE,
                providerConfigured = true,
            ),
        )

        onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotSelected().assertIsNotEnabled()
        onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertIsNotSelected()
    }

    @Test
    fun theConfiguredProviderSegmentIsSelectedWhenItIsTheStoredChoice() = runComposeUiTest {
        translate(
            state = state(
                modelState = OfflineModelState.Installed,
                engine = TranslationEngine.PROVIDER,
                providerConfigured = true,
            ),
        )

        onNodeWithTag(TRANSLATION_PROVIDER_TAG).performScrollTo().assertIsSelected()
        onNodeWithTag(TRANSLATION_OFFLINE_TAG).assertIsNotSelected()
    }

    @Test
    fun theProviderSegmentIsInertWhenNoProviderIsConfigured() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed, providerConfigured = false))

        onNodeWithTag(TRANSLATION_PROVIDER_TAG).performScrollTo().assertIsNotEnabled().assertIsNotSelected()
    }

    @Test
    fun theProviderSegmentAnswersWhenAProviderIsConfigured() = runComposeUiTest {
        var chosen: TranslationEngine? = null
        translate(
            state = state(modelState = OfflineModelState.Installed, providerConfigured = true),
            actions = SettingsActions(onSelectTranslationEngine = { engine -> chosen = engine }),
        )

        onNodeWithTag(TRANSLATION_PROVIDER_TAG).performScrollTo().performClick()

        assertEquals(TranslationEngine.PROVIDER, chosen)
    }

    @Test
    fun aDeletedModelKeepsTheProviderSelectedAndBothRowsVisible() = runComposeUiTest {
        translate(
            state = state(
                modelState = OfflineModelState.NotDownloaded,
                engine = TranslationEngine.PROVIDER,
                providerConfigured = true,
            ),
        )

        onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotEnabled()
        onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertIsSelected()
        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertIsEnabled()
        onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).assertIsDisplayed()
    }

    @Test
    fun theScreenNoLongerShowsTheModelCardOrTheProviderForm() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed))

        onNodeWithTag(MODEL_CARD_TAG).assertDoesNotExist()
        onNodeWithText("Download 1.26 GB").assertDoesNotExist()
        onNodeWithText("Configure the provider").assertDoesNotExist()
    }

    @Test
    fun theScreenRendersInTheAppLanguage() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed), texts = appTextsFor("fr"))

        onNodeWithText("Traduction").assertIsDisplayed()
        onNodeWithText("Moteur").assertIsDisplayed()
        onNodeWithText("Configuration").assertIsDisplayed()
        onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertTextContains("Traducteur hors ligne")
            .assertTextContains("Installé")
        onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).assertTextContains("Votre fournisseur")
    }

    /** Renders the translation screen in the app theme, sized like a phone. */
    @Suppress("LongParameterList") // One test helper mirroring the screen's state and actions.
    private fun ComposeUiTest.translate(
        state: TranslationUiState = state(modelState = OfflineModelState.NotDownloaded),
        actions: SettingsActions = SettingsActions(),
        onBack: () -> Unit = {},
        texts: AppTexts? = null,
    ) {
        val screen: @Composable () -> Unit = {
            TranslationSettingsScreen(
                state = state,
                actions = actions,
                onBack = onBack,
                modifier = Modifier.size(width = 360.dp, height = 720.dp),
            )
        }
        setContent {
            MaterialTheme {
                if (texts == null) screen() else CompositionLocalProvider(LocalAppTexts provides texts) { screen() }
            }
        }
    }

    private companion object {
        /** A partial download that lands on 40 % of the shipped model, so the copy is exact. */
        const val DOWNLOADED_BYTES: Long = 540_000_000
        const val OLD_VERSION: String = "hy-mt3-1.8b-q4_k_m-1"
        const val NEW_VERSION: String = "hy-mt3-1.8b-q4_k_m-2"
    }

    /** A state with the shipped model, so the row's copy is the one the reader sees. */
    @Suppress("LongParameterList") // One test helper mirroring the screen's state and actions.
    private fun state(
        modelState: OfflineModelState,
        engine: TranslationEngine = TranslationEngine.PROVIDER,
        providerConfigured: Boolean = true,
        progress: OfflineDownloadProgress? = null,
        model: OfflineModel? = null,
        installedVersion: String? = null,
        providerLabel: String? = null,
        providerModel: String? = null,
    ): TranslationUiState = TranslationUiState(
        available = true,
        loaded = true,
        engine = engine,
        model = model ?: OfflineModels.SHIPPED,
        modelState = modelState,
        installedVersion = installedVersion,
        progress = progress,
        providerConfigured = providerConfigured,
        providerLabel = providerLabel,
        providerModel = providerModel,
    )
}

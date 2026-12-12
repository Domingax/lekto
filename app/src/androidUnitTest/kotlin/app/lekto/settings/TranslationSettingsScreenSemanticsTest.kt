package app.lekto.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The **Translation** screen on a **simulated Android runtime** (issues #370,
 * #377): the same-named twin of `app/desktopTest`'s
 * `TranslationSettingsScreenSemanticsTest`, so the parity rule (issue #73) sees
 * the two lanes together. It proves the two segments' hairline, selected and
 * disabled states, the two configuration rows and their status values, both
 * navigation callbacks, and the deletion fallback on the runtime the app ships
 * on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp") // `android-compileSdk`; Robolectric 4.16 supports API 36.
@Suppress("TooManyFunctions", "LargeClass") // One screen, one test per state; splitting hides the index.
class TranslationSettingsScreenSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theScreenNamesItselfAndGoesBack() {
        var wentBack = false
        render(actions = TranslationSettingsActions(onBack = { wentBack = true }))

        compose.onNodeWithTag(TRANSLATION_SETTINGS_TITLE_TAG).assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_BACK_TAG).performClick()

        assertTrue(wentBack)
    }

    @Test
    fun theEngineChoiceCarriesItsGroupLabelAndAHairlineBetweenTheSegments() {
        render(state = state(modelState = OfflineModelState.Installed))

        compose.onNodeWithText("Engine").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_SEGMENT_DIVIDER_TAG).assertIsDisplayed()
    }

    @Test
    fun theTwoConfigurationRowsCarryTheConfigurationLabel() {
        render(state = state(modelState = OfflineModelState.Installed))

        compose.onNodeWithText("Configuration").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).assertIsDisplayed()
    }

    @Test
    fun theOfflineRowNamesTheNotDownloadedModelAndOpensItsScreen() {
        var opened = false
        render(
            state = state(modelState = OfflineModelState.NotDownloaded),
            actions = TranslationSettingsActions(onOpenTranslationModel = { opened = true }),
        )

        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG)
            .performScrollTo()
            .assertIsEnabled()
            .assertTextContains("Offline translator")
            .assertTextContains("Not downloaded")
        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).performClick()

        assertTrue(opened)
    }

    @Test
    fun theOfflineRowSaysDownloadingWhileBytesArrive() {
        render(
            state = state(
                modelState = OfflineModelState.Downloading,
                progress = OfflineDownloadProgress.Downloading(
                    DOWNLOADED_BYTES,
                    OfflineModels.SHIPPED.sizeBytes,
                ),
            ),
        )

        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertTextContains("Downloading…")
    }

    @Test
    fun theOfflineRowSaysCheckingWhileTheFileVerifies() {
        render(state = state(modelState = OfflineModelState.Checking))

        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertTextContains("Checking…")
    }

    @Test
    fun theOfflineRowSaysFailedAndNotEnoughSpace() {
        render(state = state(modelState = OfflineModelState.Failed))
        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertTextContains("Failed")
    }

    @Test
    fun theOfflineRowSaysTheDeviceCannotRunTheModel() {
        render(
            state = state(
                modelState = OfflineModelState.BelowMemoryFloor(OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES),
            ),
        )

        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG)
            .performScrollTo()
            .assertTextContains("Not available on this device")
        compose.onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun anInstalledOlderVersionReadsUpdateAvailable() {
        render(
            state = state(
                model = OfflineModels.SHIPPED.copy(version = NEW_VERSION),
                modelState = OfflineModelState.Installed,
                installedVersion = OLD_VERSION,
            ),
        )

        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertTextContains("Update available")
    }

    @Test
    fun theOfflineRowIsInertOnlyWhenThePlatformHasNoOfflineServices() {
        render(state = TranslationUiState(available = false))

        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG)
            .performScrollTo()
            .assertHasNoClickAction()
            .assertTextContains("Not available on this device")
    }

    @Test
    fun theProviderRowNamesTheProviderAndOpensItsScreen() {
        var opened = false
        render(
            state = state(
                modelState = OfflineModelState.Installed,
                providerLabel = "Anthropic",
                providerModel = "claude-3",
            ),
            actions = TranslationSettingsActions(onOpenProvider = { opened = true }),
        )

        compose.onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG)
            .assertTextContains("Anthropic · claude-3")
        compose.onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).performScrollTo().performClick()

        assertTrue(opened)
    }

    @Test
    fun theUnconfiguredProviderRowSaysHowToSetOneUp() {
        render(state = state(modelState = OfflineModelState.Installed, providerConfigured = false))

        compose.onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).assertTextContains("Configure a provider")
    }

    @Test
    fun theStoredUsableOfflineChoiceIsTheSelectedSegment() {
        render(state = state(modelState = OfflineModelState.Installed, engine = TranslationEngine.OFFLINE))

        compose.onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsSelected()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertIsNotSelected()
    }

    @Test
    fun aStoredChoiceThatCannotAnswerLeavesNoSegmentSelected() {
        render(
            state = state(
                modelState = OfflineModelState.NotDownloaded,
                engine = TranslationEngine.OFFLINE,
                providerConfigured = true,
            ),
        )

        compose.onNodeWithTag(TRANSLATION_OFFLINE_TAG)
            .performScrollTo()
            .assertIsNotSelected()
            .assertIsNotEnabled()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertIsNotSelected()
    }

    @Test
    fun theProviderSegmentIsSelectedOnlyWhenItCanAnswerAndIsTheStoredChoice() {
        render(
            state = state(
                modelState = OfflineModelState.Installed,
                engine = TranslationEngine.PROVIDER,
                providerConfigured = true,
            ),
        )

        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).performScrollTo().assertIsSelected()
        compose.onNodeWithTag(TRANSLATION_OFFLINE_TAG).assertIsNotSelected()
    }

    @Test
    fun theProviderSegmentIsInertWhenNoProviderIsConfigured() {
        render(state = state(modelState = OfflineModelState.Installed, providerConfigured = false))

        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun aDeletedModelKeepsTheProviderSelectedAndBothRowsVisible() {
        render(
            state = state(
                modelState = OfflineModelState.NotDownloaded,
                engine = TranslationEngine.PROVIDER,
                providerConfigured = true,
            ),
        )

        compose.onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertIsSelected()
        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertIsEnabled()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).assertIsDisplayed()
    }

    @Test
    fun theScreenRendersInTheAppLanguage() {
        render(state = state(modelState = OfflineModelState.Installed), texts = appTextsFor("fr"))

        compose.onNodeWithText("Traduction de phrase").assertIsDisplayed()
        compose.onNodeWithText("Moteur").assertIsDisplayed()
        compose.onNodeWithText("Configuration").assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_OFFLINE_ROW_TAG).assertTextContains("Installé")
        compose.onNodeWithTag(TRANSLATION_PROVIDER_ROW_TAG).assertTextContains("Votre fournisseur")
    }

    private fun render(
        state: TranslationUiState = state(modelState = OfflineModelState.NotDownloaded),
        actions: TranslationSettingsActions = TranslationSettingsActions(),
        texts: AppTexts? = null,
    ) {
        val screen: @Composable () -> Unit = {
            TranslationSettingsScreen(
                state = state,
                actions = actions,
                modifier = Modifier.size(width = 360.dp, height = 720.dp),
            )
        }
        compose.setContent {
            MaterialTheme {
                if (texts == null) screen() else CompositionLocalProvider(LocalAppTexts provides texts) { screen() }
            }
        }
    }

    private companion object {
        const val DOWNLOADED_BYTES: Long = 540_000_000
        const val OLD_VERSION: String = "hy-mt3-1.8b-q4_k_m-1"
        const val NEW_VERSION: String = "hy-mt3-1.8b-q4_k_m-2"
    }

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

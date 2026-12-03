package app.lekto.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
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
import app.lekto.ui.CONFIRM_DIALOG_CONFIRM_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The **Translation** screen on a **simulated Android runtime** (issue #370): the
 * same-named twin of `app/desktopTest`'s
 * `TranslationSettingsScreenSemanticsTest`, so the parity rule (issue #73) sees
 * the two lanes together. The engine choices, the model card's seven states, the
 * download and its verification, deletion with and without a provider, and the
 * no-fingerprint wording are the same behaviours on the runtime the app ships on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp") // `android-compileSdk`; Robolectric 4.16 supports API 36.
@Suppress("TooManyFunctions", "LargeClass") // One screen, one test per state; splitting hides the seven states.
class TranslationSettingsScreenSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theScreenNamesItselfAndGoesBack() {
        var wentBack = false
        render(onBack = { wentBack = true })

        compose.onNodeWithTag(TRANSLATION_SETTINGS_TITLE_TAG).assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_BACK_TAG).performClick()

        assertTrue(wentBack)
    }

    @Test
    fun theCardNamesTheModelsAuthorAndLicenceBeforeAnyDownload() {
        render(state = state(modelState = OfflineModelState.NotDownloaded))

        compose.onNodeWithText("Hy-MT3-1.8B").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Tencent Hunyuan").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1.26 GB · 102 languages · Apache-2.0").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theCardRendersWithNoNetworkFromTheShippedEntry() {
        render(state = state(modelState = OfflineModelState.NotDownloaded))

        compose.onNodeWithText("Hy-MT3-1.8B").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1.26 GB · 102 languages · Apache-2.0").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Not downloaded").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Download 1.26 GB").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aDownloadReportsProgressAndThenTheCheckingState() {
        render(
            state = state(
                modelState = OfflineModelState.Downloading,
                progress = OfflineDownloadProgress.Downloading(DOWNLOADED_BYTES, OfflineModels.SHIPPED.sizeBytes),
            ),
        )

        compose.onNodeWithText("Downloading · 40 %").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("540 MB of 1.26 GB").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(MODEL_PROGRESS_TAG).assertIsDisplayed()
    }

    @Test
    fun theVerificationStateSaysTheFileIsBeingChecked() {
        render(state = state(modelState = OfflineModelState.Checking))

        compose.onNodeWithText("Checking the file…").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(MODEL_PROGRESS_TAG).assertIsDisplayed()
    }

    @Test
    fun theInstalledCardShowsTheLicenceAndDeleteWithoutALifecycleSentence() {
        render(state = state(modelState = OfflineModelState.Installed, engine = TranslationEngine.OFFLINE))

        compose.onNodeWithText("Installed").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1.26 GB · 102 languages · Apache-2.0").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(MODEL_DELETE_TAG).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("loaded", substring = true).assertDoesNotExist()
        compose.onNodeWithText("released", substring = true).assertDoesNotExist()
    }

    @Test
    fun aFailedDownloadIsInterruptedOrDamagedAndNeverNamesTheFingerprint() {
        render(state = state(modelState = OfflineModelState.Failed))

        compose.onNodeWithText("Download failed.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("The download was interrupted or damaged. Try again.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("fingerprint", substring = true).assertDoesNotExist()
        compose.onNodeWithText("SHA", substring = true).assertDoesNotExist()
        compose.onNodeWithText("checksum", substring = true).assertDoesNotExist()
    }

    @Test
    fun aFullDiskSaysWhatIsNeededAndWhatIsFree() {
        render(state = state(modelState = OfflineModelState.NoSpace(freeBytes = 400_000_000)))

        compose.onNodeWithText("Not enough space.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("This needs 1.26 GB. 400 MB is free.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun belowTheFloorTheCardNamesThePhoneAndDisablesTheOfflineRow() {
        render(state = state(modelState = OfflineModelState.BelowMemoryFloor(OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES)))

        compose.onNodeWithText("Unavailable on this phone.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("This needs a phone with 6 GB of memory.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun anInstalledOlderVersionOffersTheUpdateAndTheDownloadAgainAction() {
        var downloaded = false
        render(
            state = state(
                model = OfflineModels.SHIPPED.copy(version = NEW_VERSION),
                modelState = OfflineModelState.Installed,
                installedVersion = OLD_VERSION,
            ),
            actions = SettingsActions(onDownloadModel = { downloaded = true }),
        )

        compose.onNodeWithText("A newer version is available.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(MODEL_UPDATE_TAG).performScrollTo().performClick()

        assertTrue(downloaded)
    }

    @Test
    fun aModelInstalledFromTheCurrentVersionShowsNoUpdateNote() {
        render(
            state = state(
                model = OfflineModels.SHIPPED.copy(version = NEW_VERSION),
                modelState = OfflineModelState.Installed,
                installedVersion = NEW_VERSION,
            ),
        )

        compose.onNodeWithText("A newer version is available.").assertDoesNotExist()
        compose.onNodeWithTag(MODEL_UPDATE_TAG).assertDoesNotExist()
    }

    @Test
    fun theOfflineRowIsInertUntilAModelIsInstalled() {
        render(state = state(modelState = OfflineModelState.NotDownloaded))

        compose.onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun anInstalledModelLetsTheReaderChooseTheOfflineTranslator() {
        var chosen: TranslationEngine? = null
        render(
            state = state(modelState = OfflineModelState.Installed, engine = TranslationEngine.PROVIDER),
            actions = SettingsActions(onSelectTranslationEngine = { engine -> chosen = engine }),
        )

        compose.onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().performClick()

        assertEquals(TranslationEngine.OFFLINE, chosen)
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

        compose.onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotSelected().assertIsNotEnabled()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertIsNotSelected()
    }

    @Test
    fun theConfiguredProviderSegmentIsSelectedWhenItIsTheStoredChoice() {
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
    fun theProviderSectionNamesTheConfiguredProviderAndItsModel() {
        render(
            state = state(
                modelState = OfflineModelState.Installed,
                providerLabel = "Anthropic",
                providerModel = "claude-3",
            ),
        )

        compose.onNodeWithText("Anthropic · claude-3").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_CONFIGURE_TAG).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theUnconfiguredProviderSectionSaysHowToSetOneUp() {
        render(state = state(modelState = OfflineModelState.Installed, providerConfigured = false))

        compose.onNodeWithText("Configure a provider").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theProviderConfigurationActionOpensTheProviderScreen() {
        var opened = false
        render(
            state = state(modelState = OfflineModelState.Installed),
            actions = SettingsActions(onOpenProvider = { opened = true }),
        )

        compose.onNodeWithTag(TRANSLATION_PROVIDER_CONFIGURE_TAG).performScrollTo().performClick()

        assertTrue(opened)
    }

    @Test
    fun aDeletedModelStillLeavesTheProviderConfigurableAndTheCardVisible() {
        render(
            state = state(
                modelState = OfflineModelState.NotDownloaded,
                engine = TranslationEngine.PROVIDER,
                providerConfigured = true,
            ),
        )

        compose.onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertIsSelected()
        compose.onNodeWithTag(MODEL_CARD_TAG).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_PROVIDER_CONFIGURE_TAG).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theProviderRowIsInertWhenNoProviderIsConfigured() {
        render(state = state(modelState = OfflineModelState.Installed, providerConfigured = false))

        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun theProviderRowAnswersWhenAProviderIsConfigured() {
        var chosen: TranslationEngine? = null
        render(
            state = state(modelState = OfflineModelState.Installed, providerConfigured = true),
            actions = SettingsActions(onSelectTranslationEngine = { engine -> chosen = engine }),
        )

        compose.onNodeWithTag(TRANSLATION_PROVIDER_TAG).performScrollTo().performClick()

        assertEquals(TranslationEngine.PROVIDER, chosen)
    }

    @Test
    fun downloadingRaisesTheDownloadAction() {
        var downloaded = false
        render(
            state = state(modelState = OfflineModelState.NotDownloaded),
            actions = SettingsActions(onDownloadModel = { downloaded = true }),
        )

        compose.onNodeWithTag(MODEL_DOWNLOAD_TAG).performScrollTo().performClick()

        assertTrue(downloaded)
    }

    @Test
    fun aFailedDownloadOffersTryAgain() {
        var retried = false
        render(
            state = state(modelState = OfflineModelState.Failed),
            actions = SettingsActions(onRetryModelDownload = { retried = true }),
        )

        compose.onNodeWithTag(MODEL_RETRY_TAG).performScrollTo().performClick()

        assertTrue(retried)
    }

    @Test
    fun theDeleteDialogPromisesTheProviderOnlyWhenOneIsConfigured() {
        render(state = state(modelState = OfflineModelState.Installed, providerConfigured = true))

        compose.onNodeWithTag(MODEL_DELETE_TAG).performScrollTo().performClick()

        compose.onNodeWithText("Your provider will answer until you download it again.").assertIsDisplayed()
    }

    @Test
    fun theDeleteDialogSaysTheModelCanBeDownloadedAgainWithNoProvider() {
        render(state = state(modelState = OfflineModelState.Installed, providerConfigured = false))

        compose.onNodeWithTag(MODEL_DELETE_TAG).performScrollTo().performClick()

        compose.onNodeWithText("Download it again whenever you want offline translation.").assertIsDisplayed()
    }

    @Test
    fun confirmingTheDeleteRaisesItAndNothingHappensBeforeTheConfirmation() {
        var deleted = false
        render(
            state = state(modelState = OfflineModelState.Installed, providerConfigured = true),
            actions = SettingsActions(onDeleteModel = { deleted = true }),
        )

        compose.onNodeWithTag(MODEL_DELETE_TAG).performScrollTo().performClick()
        assertFalse("opening the dialog must not delete the model", deleted)
        compose.onNodeWithTag(CONFIRM_DIALOG_CONFIRM_TAG).performClick()

        assertTrue(deleted)
    }

    @Test
    fun anUnwiredBuildSaysTranslationIsUnavailableInsteadOfOfferingACard() {
        render(state = TranslationUiState(available = false))

        compose.onNodeWithText("Offline translation isn't available in this build.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithTag(MODEL_CARD_TAG).assertDoesNotExist()
    }

    @Test
    fun theScreenRendersInTheAppLanguage() {
        render(state = state(modelState = OfflineModelState.Installed), texts = appTextsFor("fr"))

        compose.onNodeWithText("Traduction").assertIsDisplayed()
        compose.onNodeWithText("Installé").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1.26 GB · 102 langues · Apache-2.0").performScrollTo().assertIsDisplayed()
    }

    /** Renders the translation screen in the app theme, sized like a phone. */
    @Suppress("LongParameterList") // One test helper mirroring the screen's state and actions.
    private fun render(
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
        compose.setContent {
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

    /** A state with the shipped model, so the card's copy is the one the reader sees. */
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

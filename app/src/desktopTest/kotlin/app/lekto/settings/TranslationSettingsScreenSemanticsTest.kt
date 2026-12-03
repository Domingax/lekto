package app.lekto.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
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
import app.lekto.ui.CONFIRM_DIALOG_CONFIRM_TAG
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The **Translation** screen through semantics (issue #370; docs/design.md §7.5,
 * §7.6): the two engine choices, the model card's seven states, the download and
 * its verification, deletion with and without a configured provider, and the copy
 * that keeps a failure honest without naming a fingerprint.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions", "LargeClass") // One screen, one test per state; splitting hides the seven states.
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
    fun theCardRendersWithNoNetworkFromTheShippedEntry() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.NotDownloaded))

        onNodeWithText("Hy-MT3-1.8B").performScrollTo().assertIsDisplayed()
        onNodeWithText("1.26 GB · 102 languages · Apache-2.0").performScrollTo().assertIsDisplayed()
        onNodeWithText("Not downloaded").performScrollTo().assertIsDisplayed()
        onNodeWithText("Download 1.26 GB").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theCardNamesTheModelsAuthorAndLicenceBeforeAnyDownload() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.NotDownloaded))

        onNodeWithText("Hy-MT3-1.8B").performScrollTo().assertIsDisplayed()
        onNodeWithText("Tencent Hunyuan").performScrollTo().assertIsDisplayed()
        onNodeWithText("1.26 GB · 102 languages · Apache-2.0").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aDownloadReportsProgressAndThenTheCheckingState() = runComposeUiTest {
        translate(
            state = state(
                modelState = OfflineModelState.Downloading,
                progress = OfflineDownloadProgress.Downloading(DOWNLOADED_BYTES, OfflineModels.SHIPPED.sizeBytes),
            ),
        )

        onNodeWithText("Downloading · 40 %").performScrollTo().assertIsDisplayed()
        onNodeWithText("540 MB of 1.26 GB").performScrollTo().assertIsDisplayed()
        onNodeWithTag(MODEL_PROGRESS_TAG).assertIsDisplayed()
    }

    @Test
    fun theVerificationStateSaysTheFileIsBeingChecked() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Checking))

        onNodeWithText("Checking the file…").performScrollTo().assertIsDisplayed()
        onNodeWithTag(MODEL_PROGRESS_TAG).assertIsDisplayed()
    }

    @Test
    fun theInstalledCardShowsTheLicenceAndDeleteWithoutALifecycleSentence() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed, engine = TranslationEngine.OFFLINE))

        onNodeWithText("Installed").performScrollTo().assertIsDisplayed()
        onNodeWithText("1.26 GB · 102 languages · Apache-2.0").performScrollTo().assertIsDisplayed()
        onNodeWithTag(MODEL_DELETE_TAG).performScrollTo().assertIsDisplayed()
        onNodeWithText("loaded", substring = true).assertDoesNotExist()
        onNodeWithText("released", substring = true).assertDoesNotExist()
    }

    @Test
    fun aFailedDownloadIsInterruptedOrDamagedAndNeverNamesTheFingerprint() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Failed))

        onNodeWithText("Download failed.").performScrollTo().assertIsDisplayed()
        onNodeWithText("The download was interrupted or damaged. Try again.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        onNodeWithText("fingerprint", substring = true).assertDoesNotExist()
        onNodeWithText("SHA", substring = true).assertDoesNotExist()
        onNodeWithText("checksum", substring = true).assertDoesNotExist()
    }

    @Test
    fun aFullDiskSaysWhatIsNeededAndWhatIsFree() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.NoSpace(freeBytes = 400_000_000)))

        onNodeWithText("Not enough space.").performScrollTo().assertIsDisplayed()
        onNodeWithText("This needs 1.26 GB. 400 MB is free.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun belowTheFloorTheCardNamesThePhoneAndDisablesTheOfflineRow() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.BelowMemoryFloor(OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES)))

        onNodeWithText("Unavailable on this phone.").performScrollTo().assertIsDisplayed()
        onNodeWithText("This needs a phone with 6 GB of memory.").performScrollTo().assertIsDisplayed()
        onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun anInstalledOlderVersionOffersTheUpdateAndTheDownloadAgainAction() = runComposeUiTest {
        var downloaded = false
        translate(
            state = state(
                model = OfflineModels.SHIPPED.copy(version = NEW_VERSION),
                modelState = OfflineModelState.Installed,
                installedVersion = OLD_VERSION,
            ),
            actions = SettingsActions(onDownloadModel = { downloaded = true }),
        )

        onNodeWithText("A newer version is available.").performScrollTo().assertIsDisplayed()
        onNodeWithTag(MODEL_UPDATE_TAG).performScrollTo().performClick()

        assertTrue(downloaded)
    }

    @Test
    fun aModelInstalledFromTheCurrentVersionShowsNoUpdateNote() = runComposeUiTest {
        translate(
            state = state(
                model = OfflineModels.SHIPPED.copy(version = NEW_VERSION),
                modelState = OfflineModelState.Installed,
                installedVersion = NEW_VERSION,
            ),
        )

        onNodeWithText("A newer version is available.").assertDoesNotExist()
        onNodeWithTag(MODEL_UPDATE_TAG).assertDoesNotExist()
    }

    @Test
    fun theOfflineRowIsInertUntilAModelIsInstalled() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.NotDownloaded))

        onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotEnabled()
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
    fun theStoredUsableOfflineChoiceIsTheSelectedSegment() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed, engine = TranslationEngine.OFFLINE))

        onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsSelected()
        onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertIsNotSelected()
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
    fun theProviderSectionNamesTheConfiguredProviderAndItsModel() = runComposeUiTest {
        translate(
            state = state(
                modelState = OfflineModelState.Installed,
                providerLabel = "Anthropic",
                providerModel = "claude-3",
            ),
        )

        onNodeWithText("Anthropic · claude-3").performScrollTo().assertIsDisplayed()
        onNodeWithTag(TRANSLATION_PROVIDER_CONFIGURE_TAG).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theUnconfiguredProviderSectionSaysHowToSetOneUp() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed, providerConfigured = false))

        onNodeWithText("Configure a provider").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theProviderConfigurationActionOpensTheProviderScreen() = runComposeUiTest {
        var opened = false
        translate(
            state = state(modelState = OfflineModelState.Installed),
            actions = SettingsActions(onOpenProvider = { opened = true }),
        )

        onNodeWithTag(TRANSLATION_PROVIDER_CONFIGURE_TAG).performScrollTo().performClick()

        assertTrue(opened)
    }

    @Test
    fun aDeletedModelStillLeavesTheProviderConfigurableAndTheCardVisible() = runComposeUiTest {
        translate(
            state = state(
                modelState = OfflineModelState.NotDownloaded,
                engine = TranslationEngine.PROVIDER,
                providerConfigured = true,
            ),
        )

        onNodeWithTag(TRANSLATION_OFFLINE_TAG).performScrollTo().assertIsNotEnabled()
        onNodeWithTag(TRANSLATION_PROVIDER_TAG).assertIsSelected()
        onNodeWithTag(MODEL_CARD_TAG).performScrollTo().assertIsDisplayed()
        onNodeWithTag(TRANSLATION_PROVIDER_CONFIGURE_TAG).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theProviderRowIsInertWhenNoProviderIsConfigured() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed, providerConfigured = false))

        onNodeWithTag(TRANSLATION_PROVIDER_TAG).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun theProviderRowAnswersWhenAProviderIsConfigured() = runComposeUiTest {
        var chosen: TranslationEngine? = null
        translate(
            state = state(modelState = OfflineModelState.Installed, providerConfigured = true),
            actions = SettingsActions(onSelectTranslationEngine = { engine -> chosen = engine }),
        )

        onNodeWithTag(TRANSLATION_PROVIDER_TAG).performScrollTo().performClick()

        assertEquals(TranslationEngine.PROVIDER, chosen)
    }

    @Test
    fun downloadingRaisesTheDownloadAction() = runComposeUiTest {
        var downloaded = false
        translate(
            state = state(modelState = OfflineModelState.NotDownloaded),
            actions = SettingsActions(onDownloadModel = { downloaded = true }),
        )

        onNodeWithTag(MODEL_DOWNLOAD_TAG).performScrollTo().performClick()

        assertTrue(downloaded)
    }

    @Test
    fun aFailedDownloadOffersTryAgain() = runComposeUiTest {
        var retried = false
        translate(
            state = state(modelState = OfflineModelState.Failed),
            actions = SettingsActions(onRetryModelDownload = { retried = true }),
        )

        onNodeWithTag(MODEL_RETRY_TAG).performScrollTo().performClick()

        assertTrue(retried)
    }

    @Test
    fun theDeleteDialogPromisesTheProviderOnlyWhenOneIsConfigured() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed, providerConfigured = true))

        onNodeWithTag(MODEL_DELETE_TAG).performScrollTo().performClick()

        onNodeWithText("Your provider will answer until you download it again.").assertIsDisplayed()
    }

    @Test
    fun theDeleteDialogSaysTheModelCanBeDownloadedAgainWithNoProvider() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed, providerConfigured = false))

        onNodeWithTag(MODEL_DELETE_TAG).performScrollTo().performClick()

        onNodeWithText("Download it again whenever you want offline translation.").assertIsDisplayed()
    }

    @Test
    fun confirmingTheDeleteRaisesItAndNothingHappensBeforeTheConfirmation() = runComposeUiTest {
        var deleted = false
        translate(
            state = state(modelState = OfflineModelState.Installed, providerConfigured = true),
            actions = SettingsActions(onDeleteModel = { deleted = true }),
        )

        onNodeWithTag(MODEL_DELETE_TAG).performScrollTo().performClick()
        assertFalse(deleted, "opening the dialog must not delete the model")
        onNodeWithTag(CONFIRM_DIALOG_CONFIRM_TAG).performClick()

        assertTrue(deleted)
    }

    @Test
    fun anUnwiredBuildSaysTranslationIsUnavailableInsteadOfOfferingACard() = runComposeUiTest {
        translate(state = TranslationUiState(available = false))

        onNodeWithText("Offline translation isn't available in this build.").performScrollTo().assertIsDisplayed()
        onNodeWithTag(MODEL_CARD_TAG).assertDoesNotExist()
    }

    @Test
    fun theScreenRendersInTheAppLanguage() = runComposeUiTest {
        translate(state = state(modelState = OfflineModelState.Installed), texts = appTextsFor("fr"))

        onNodeWithText("Traduction").assertIsDisplayed()
        onNodeWithText("Installé").performScrollTo().assertIsDisplayed()
        onNodeWithText("1.26 GB · 102 langues · Apache-2.0").performScrollTo().assertIsDisplayed()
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

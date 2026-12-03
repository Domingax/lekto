package app.lekto.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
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
import app.lekto.offline.TranslationUiState
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import app.lekto.ui.CONFIRM_DIALOG_CONFIRM_TAG
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The **Offline model** screen through semantics (issue #377; docs/design.md
 * §7.6): the model card's seven states, the download and its verification,
 * deletion with and without a configured provider, and the copy that keeps a
 * failure honest without naming a fingerprint. The tests moved here from the
 * **Translation** screen's suite when the card got a screen of its own.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions", "LargeClass") // One screen, one test per state; splitting hides the seven states.
class TranslationModelScreenSemanticsTest {

    @Test
    fun theScreenNamesItselfAndGoesBack() = runComposeUiTest {
        var wentBack = false
        model(onBack = { wentBack = true })

        onNodeWithTag(TRANSLATION_MODEL_TITLE_TAG).assertIsDisplayed()
        onNodeWithText("Offline model").assertIsDisplayed()
        onNodeWithTag(TRANSLATION_MODEL_BACK_TAG).performClick()

        assertTrue(wentBack)
    }

    @Test
    fun theCardRendersWithNoNetworkFromTheShippedEntry() = runComposeUiTest {
        model(state = state(modelState = OfflineModelState.NotDownloaded))

        onNodeWithText("Hy-MT3-1.8B").performScrollTo().assertIsDisplayed()
        onNodeWithText("1.26 GB · 102 languages · Apache-2.0").performScrollTo().assertIsDisplayed()
        onNodeWithText("Not downloaded").performScrollTo().assertIsDisplayed()
        onNodeWithText("Download 1.26 GB").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theCardNamesTheModelsAuthorAndLicenceBeforeAnyDownload() = runComposeUiTest {
        model(state = state(modelState = OfflineModelState.NotDownloaded))

        onNodeWithText("Hy-MT3-1.8B").performScrollTo().assertIsDisplayed()
        onNodeWithText("Tencent Hunyuan").performScrollTo().assertIsDisplayed()
        onNodeWithText("1.26 GB · 102 languages · Apache-2.0").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aDownloadReportsProgressAndThenTheCheckingState() = runComposeUiTest {
        model(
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
        model(state = state(modelState = OfflineModelState.Checking))

        onNodeWithText("Checking the file…").performScrollTo().assertIsDisplayed()
        onNodeWithTag(MODEL_PROGRESS_TAG).assertIsDisplayed()
    }

    @Test
    fun theInstalledCardShowsTheLicenceAndDeleteWithoutALifecycleSentence() = runComposeUiTest {
        model(state = state(modelState = OfflineModelState.Installed))

        onNodeWithText("Installed").performScrollTo().assertIsDisplayed()
        onNodeWithText("1.26 GB · 102 languages · Apache-2.0").performScrollTo().assertIsDisplayed()
        onNodeWithTag(MODEL_DELETE_TAG).performScrollTo().assertIsDisplayed()
        onNodeWithText("loaded", substring = true).assertDoesNotExist()
        onNodeWithText("released", substring = true).assertDoesNotExist()
    }

    @Test
    fun aFailedDownloadIsInterruptedOrDamagedAndNeverNamesTheFingerprint() = runComposeUiTest {
        model(state = state(modelState = OfflineModelState.Failed))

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
        model(state = state(modelState = OfflineModelState.NoSpace(freeBytes = 400_000_000)))

        onNodeWithText("Not enough space.").performScrollTo().assertIsDisplayed()
        onNodeWithText("This needs 1.26 GB. 400 MB is free.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun belowTheFloorTheCardNamesThePhone() = runComposeUiTest {
        model(
            state = state(
                modelState = OfflineModelState.BelowMemoryFloor(OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES),
            ),
        )

        onNodeWithText("Unavailable on this phone.").performScrollTo().assertIsDisplayed()
        onNodeWithText("This needs a phone with 6 GB of memory.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun anInstalledOlderVersionOffersTheUpdateAndTheDownloadAgainAction() = runComposeUiTest {
        var downloaded = false
        model(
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
        model(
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
    fun downloadingRaisesTheDownloadAction() = runComposeUiTest {
        var downloaded = false
        model(
            state = state(modelState = OfflineModelState.NotDownloaded),
            actions = SettingsActions(onDownloadModel = { downloaded = true }),
        )

        onNodeWithTag(MODEL_DOWNLOAD_TAG).performScrollTo().performClick()

        assertTrue(downloaded)
    }

    @Test
    fun aFailedDownloadOffersTryAgain() = runComposeUiTest {
        var retried = false
        model(
            state = state(modelState = OfflineModelState.Failed),
            actions = SettingsActions(onRetryModelDownload = { retried = true }),
        )

        onNodeWithTag(MODEL_RETRY_TAG).performScrollTo().performClick()

        assertTrue(retried)
    }

    @Test
    fun theDeleteDialogPromisesTheProviderOnlyWhenOneIsConfigured() = runComposeUiTest {
        model(state = state(modelState = OfflineModelState.Installed, providerConfigured = true))

        onNodeWithTag(MODEL_DELETE_TAG).performScrollTo().performClick()

        onNodeWithText("Your provider will answer until you download it again.").assertIsDisplayed()
    }

    @Test
    fun theDeleteDialogSaysTheModelCanBeDownloadedAgainWithNoProvider() = runComposeUiTest {
        model(state = state(modelState = OfflineModelState.Installed, providerConfigured = false))

        onNodeWithTag(MODEL_DELETE_TAG).performScrollTo().performClick()

        onNodeWithText("Download it again whenever you want offline translation.").assertIsDisplayed()
    }

    @Test
    fun confirmingTheDeleteRaisesItAndNothingHappensBeforeTheConfirmation() = runComposeUiTest {
        var deleted = false
        model(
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
        model(state = TranslationUiState(available = false))

        onNodeWithText("Offline translation isn't available in this build.")
            .performScrollTo()
            .assertIsDisplayed()
        onNodeWithTag(MODEL_CARD_TAG).assertDoesNotExist()
    }

    @Test
    fun theScreenRendersInTheAppLanguage() = runComposeUiTest {
        model(state = state(modelState = OfflineModelState.Installed), texts = appTextsFor("fr"))

        onNodeWithText("Modèle hors ligne").assertIsDisplayed()
        onNodeWithText("Installé").performScrollTo().assertIsDisplayed()
        onNodeWithText("1.26 GB · 102 langues · Apache-2.0").performScrollTo().assertIsDisplayed()
    }

    /** Renders the model screen in the app theme, sized like a phone. */
    @Suppress("LongParameterList") // One test helper mirroring the screen's state and actions.
    private fun ComposeUiTest.model(
        state: TranslationUiState = state(modelState = OfflineModelState.NotDownloaded),
        actions: SettingsActions = SettingsActions(),
        onBack: () -> Unit = {},
        texts: AppTexts? = null,
    ) {
        val screen: @Composable () -> Unit = {
            TranslationModelScreen(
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
        providerConfigured: Boolean = true,
        progress: OfflineDownloadProgress? = null,
        model: OfflineModel? = null,
        installedVersion: String? = null,
    ): TranslationUiState = TranslationUiState(
        available = true,
        loaded = true,
        model = model ?: OfflineModels.SHIPPED,
        modelState = modelState,
        installedVersion = installedVersion,
        progress = progress,
        providerConfigured = providerConfigured,
    )
}

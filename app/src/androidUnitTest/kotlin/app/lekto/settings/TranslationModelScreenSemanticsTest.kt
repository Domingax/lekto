package app.lekto.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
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
import app.lekto.offline.TranslationUiState
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import app.lekto.ui.CONFIRM_DIALOG_CONFIRM_TAG
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The **Offline model** screen on a **simulated Android runtime** (issue #377):
 * the same-named twin of `app/desktopTest`'s `TranslationModelScreenSemanticsTest`,
 * so the parity rule (issue #73) sees the two lanes together. It proves the seven
 * card states, the update note, the delete dialog and the back action on the
 * runtime the app ships on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp") // `android-compileSdk`; Robolectric 4.16 supports API 36.
@Suppress("TooManyFunctions", "LargeClass") // One screen, one test per state.
class TranslationModelScreenSemanticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theScreenNamesItselfAndGoesBack() {
        var wentBack = false
        render(onBack = { wentBack = true })

        compose.onNodeWithTag(TRANSLATION_MODEL_TITLE_TAG).assertIsDisplayed()
        compose.onNodeWithText("Offline model").assertIsDisplayed()
        compose.onNodeWithTag(TRANSLATION_MODEL_BACK_TAG).performClick()

        assertTrue(wentBack)
    }

    @Test
    fun theCardNamesTheModelItsAuthorAndLicenceBeforeAnyDownload() {
        render(state = state(modelState = OfflineModelState.NotDownloaded))

        compose.onNodeWithText("Hy-MT3-1.8B").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Tencent Hunyuan").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1.26 GB · 102 languages · Apache-2.0").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Not downloaded").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Download 1.26 GB").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aDownloadShowsProgressAndThenTheCheckingState() {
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
    fun theCheckingStateSaysTheFileIsBeingChecked() {
        render(state = state(modelState = OfflineModelState.Checking))

        compose.onNodeWithText("Checking the file…").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theInstalledCardShowsDeleteWithoutALifecycleSentence() {
        render(state = state(modelState = OfflineModelState.Installed))

        compose.onNodeWithText("Installed").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(MODEL_DELETE_TAG).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("loaded", substring = true).assertDoesNotExist()
        compose.onNodeWithText("released", substring = true).assertDoesNotExist()
    }

    @Test
    fun aFailedDownloadNeverNamesTheFingerprint() {
        render(state = state(modelState = OfflineModelState.Failed))

        compose.onNodeWithText("Download failed.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("fingerprint", substring = true).assertDoesNotExist()
        compose.onNodeWithText("checksum", substring = true).assertDoesNotExist()
    }

    @Test
    fun aFullDiskSaysWhatIsNeededAndWhatIsFree() {
        render(state = state(modelState = OfflineModelState.NoSpace(freeBytes = 400_000_000)))

        compose.onNodeWithText("Not enough space.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("This needs 1.26 GB. 400 MB is free.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun belowTheFloorTheCardNamesThePhone() {
        render(
            state = state(
                modelState = OfflineModelState.BelowMemoryFloor(OFFLINE_TRANSLATOR_MEMORY_FLOOR_BYTES),
            ),
        )

        compose.onNodeWithText("Unavailable on this phone.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("This needs a phone with 6 GB of memory.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun anInstalledOlderVersionOffersTheUpdateAndDownloadAgain() {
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
    fun aCurrentInstallShowsNoUpdateNote() {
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
    fun confirmingTheDeleteRaisesItOnlyAfterTheConfirmation() {
        var deleted = false
        render(
            state = state(modelState = OfflineModelState.Installed),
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

        compose.onNodeWithText("Modèle hors ligne").assertIsDisplayed()
        compose.onNodeWithText("Installé").performScrollTo().assertIsDisplayed()
    }

    private fun render(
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

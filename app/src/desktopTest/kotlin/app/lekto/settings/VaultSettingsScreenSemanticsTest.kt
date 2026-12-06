package app.lekto.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.core.sync.SyncSettings
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.appTextsFor
import app.lekto.ui.SNACKBAR_CLOSE_TAG
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

/** How long the test waits to prove an indefinite snackbar did not leave on its own. */
private const val SETTLE_MILLIS = 10_000L

/**
 * The **Vault and sync** screen's behaviour through semantics (issues #20, #28,
 * #213; docs/design.md §7.5, §7.6): the vault's export and import, the WebDAV
 * endpoint, the masked application password, testing, turning sync on and off,
 * the manual run, the last outcome and disconnect. The screen was extracted from
 * Settings, so these are the two sections' own tests moved with it, still driven
 * through the existing actions.
 */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions", "LargeClass") // One screen, one test per control; splitting hides the section.
class VaultSettingsScreenSemanticsTest {

    @Test
    fun theScreenNamesItselfAndGoesBack() = runComposeUiTest {
        var wentBack = false
        vault(actions = VaultSettingsActions(onBack = { wentBack = true }))

        onNodeWithTag(VAULT_SETTINGS_TITLE_TAG).assertIsDisplayed()
        onNodeWithTag(VAULT_BACK_TAG).performClick()

        assertTrue(wentBack)
    }

    @Test
    fun theVaultOffersExportAndImport() = runComposeUiTest {
        var exported = false
        var imported = false
        vault(
            vault = VaultUiState(available = true, message = AppMessage.external("Vault exported.")),
            actions = VaultSettingsActions(onExportVault = { exported = true }, onImportVault = { imported = true }),
        )

        onNodeWithText("Vault exported.").assertIsDisplayed()
        onNodeWithText("Export vault").performScrollTo().performClick()
        onNodeWithText("Import vault").performScrollTo().performClick()

        assertTrue(exported)
        assertTrue(imported)
    }

    @Test
    fun anUnwiredVaultTransferSaysSoAndDisablesItsActions() = runComposeUiTest {
        vault(vault = VaultUiState(available = false))

        onNodeWithText("Vault export and import aren't available", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        onNodeWithText("Export vault").performScrollTo().assertIsNotEnabled()
        onNodeWithText("Import vault").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun aVaultErrorRendersAndDismisses() = runComposeUiTest {
        var dismissed = false
        vault(
            vault = VaultUiState(available = true, error = AppMessage.external("That file isn't a Lekto vault.")),
            actions = VaultSettingsActions(onDismissVaultMessage = { dismissed = true }),
        )

        onNodeWithText("That file isn't a Lekto vault.").assertIsDisplayed()
        onNodeWithTag(SNACKBAR_CLOSE_TAG).performClick()

        assertTrue(dismissed)
    }

    @Test
    fun aVaultFailureStaysUntilItIsDismissed() = runComposeUiTest {
        vault(vault = VaultUiState(available = true, error = AppMessage.external("That file isn't a Lekto vault.")))

        mainClock.advanceTimeBy(SETTLE_MILLIS)
        waitForIdle()

        onNodeWithText("That file isn't a Lekto vault.").assertIsDisplayed()
    }

    @Test
    fun exportingInProgressDisablesTheActions() = runComposeUiTest {
        vault(vault = VaultUiState(available = true, transferring = true))

        onNodeWithText("Export vault").performScrollTo().assertIsNotEnabled()
        onNodeWithText("Import vault").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun theServerAddressInfoExplainsFolderSyncTools() = runComposeUiTest {
        vault(sync = SyncUiState(available = true))

        onNodeWithTag(SYNC_WARNING_INFO_TAG).performScrollTo().performClick()

        onNodeWithText("Syncthing", substring = true).assertIsDisplayed()
        onNodeWithText("corrupt", substring = true).assertIsDisplayed()
        onNodeWithTag(SYNC_WARNING_CLOSE_TAG).assertHasClickAction().performClick()

        onNodeWithText("Syncthing", substring = true).assertDoesNotExist()
    }

    @Test
    fun anUnwiredSyncSaysSoAndHidesItsControls() = runComposeUiTest {
        vault(sync = SyncUiState(available = false))

        onNodeWithText("Sync isn't available", substring = true).performScrollTo().assertIsDisplayed()
        onNodeWithTag(SYNC_HOST_FIELD_TAG).assertDoesNotExist()
    }

    @Test
    fun aConfiguredSyncShowsItsStatusAndEndpoint() = runComposeUiTest {
        vault(
            sync = SyncUiState(
                available = true,
                config = SyncSettings(serverUrl = "https://cloud.example.test/dav", username = "reader"),
            ),
        )

        onNodeWithText("Sync is off.").performScrollTo().assertIsDisplayed()
        onNodeWithTag(SYNC_HOST_FIELD_TAG).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theServerAndUserWriteOnChange() = runComposeUiTest {
        var host: String? = null
        var username: String? = null
        vault(
            sync = SyncUiState(available = true),
            actions = VaultSettingsActions(
                onSyncHostChange = { typed -> host = typed },
                onSyncUsernameChange = { typed -> username = typed },
            ),
        )

        onNodeWithTag(SYNC_HOST_FIELD_TAG).performScrollTo().performTextInput("https://cloud.example.test/dav")
        assertEquals("https://cloud.example.test/dav", host)

        onNodeWithTag(SYNC_USERNAME_FIELD_TAG).performScrollTo().performTextInput("reader")
        assertEquals("reader", username)
    }

    @Test
    fun anEnabledSyncSaysSyncIsOn() = runComposeUiTest {
        vault(
            sync = SyncUiState(
                available = true,
                config = configured(enabled = true),
                hasStoredPassword = true,
            ),
        )

        onNodeWithText("Sync is on.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun connectingPassesTheTypedPasswordToTheController() = runComposeUiTest {
        var connected: String? = null
        vault(
            sync = SyncUiState(available = true),
            actions = VaultSettingsActions(onConnectSync = { password -> connected = password }),
        )

        onNodeWithTag(SYNC_PASSWORD_FIELD_TAG).performScrollTo().performTextInput("app-password")
        onNodeWithTag(SYNC_CONNECT_TAG).performScrollTo().performClick()

        assertEquals("app-password", connected)
    }

    @Test
    fun aStoredPasswordShowsAMaskedPlaceholder() = runComposeUiTest {
        vault(sync = SyncUiState(available = true, hasStoredPassword = true))

        onNodeWithText(SECRET_PLACEHOLDER).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theLastRunTimeIsShown() = runComposeUiTest {
        val now = Instant.fromEpochMilliseconds(FIXED_NOW_MILLIS)
        vault(
            sync = SyncUiState(
                available = true,
                config = configured(enabled = true),
                hasStoredPassword = true,
                lastRunAt = now.toEpochMilliseconds() - TWO_MINUTES_MILLIS,
            ),
            now = now,
        )

        onNodeWithText("Synced 2 minutes ago.", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun syncNowIsOfferedOnlyWhenSyncIsOn() = runComposeUiTest {
        vault(sync = SyncUiState(available = true, config = configured()))

        onNodeWithTag(SYNC_NOW_TAG).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun syncNowRaisesTheActionWhenSyncIsOn() = runComposeUiTest {
        var synced = false
        vault(
            sync = SyncUiState(available = true, config = configured(enabled = true)),
            actions = VaultSettingsActions(onSyncNow = { synced = true }),
        )

        onNodeWithTag(SYNC_NOW_TAG).performScrollTo().performClick()

        assertTrue(synced)
    }

    @Test
    fun aFailedSyncIsShownInPlainLanguage() = runComposeUiTest {
        vault(
            sync = SyncUiState(
                available = true,
                config = configured(enabled = true),
                lastSync = SyncResult.Failure(
                    AppMessage.external("The last sync didn't finish: the server is unreachable"),
                ),
            ),
        )

        onNodeWithText("The last sync didn't finish", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aSyncResultIsReported() = runComposeUiTest {
        vault(sync = SyncUiState(available = true, result = SyncResult.Success(AppMessage.external("Saved."))))

        onNodeWithText("Saved.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aConnectionTestShowsTheLoader() = runComposeUiTest {
        vault(sync = SyncUiState(available = true, testing = true))

        onNodeWithTag(SYNC_PROGRESS_TAG).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aSyncRunShowsTheLoader() = runComposeUiTest {
        vault(sync = SyncUiState(available = true, syncing = true))

        onNodeWithTag(SYNC_PROGRESS_TAG).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun disconnectingRaisesTheAction() = runComposeUiTest {
        var disconnected = false
        vault(
            sync = SyncUiState(available = true, config = configured()),
            actions = VaultSettingsActions(onDisconnectSync = { disconnected = true }),
        )

        onNodeWithTag(SYNC_DISCONNECT_TAG).performScrollTo().performClick()

        assertTrue(disconnected)
    }

    @Test
    fun syncingInProgressDisablesTheControls() = runComposeUiTest {
        vault(sync = SyncUiState(available = true, config = configured(enabled = true), syncing = true))

        onNodeWithTag(SYNC_CONNECT_TAG).performScrollTo().assertIsNotEnabled()
        onNodeWithTag(SYNC_NOW_TAG).performScrollTo().assertIsNotEnabled()
        onNodeWithTag(SYNC_DISCONNECT_TAG).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun theScreenRendersInTheAppLanguage() = runComposeUiTest {
        vault(vault = VaultUiState(available = true), texts = appTextsFor("fr"))

        onNodeWithText("Coffre et synchronisation").assertIsDisplayed()
        onNodeWithText("Exporter le coffre").performScrollTo().assertIsDisplayed()
        onNodeWithText("Importer un coffre").performScrollTo().assertIsDisplayed()
    }

    /** Renders the vault screen in the app theme, sized like a phone. */
    @Suppress("LongParameterList") // One test helper mirroring the screen's state bundles.
    private fun ComposeUiTest.vault(
        vault: VaultUiState = VaultUiState(),
        sync: SyncUiState = SyncUiState(),
        actions: VaultSettingsActions = VaultSettingsActions(),
        texts: AppTexts? = null,
        now: Instant = Instant.fromEpochMilliseconds(FIXED_NOW_MILLIS),
    ) {
        val screen: @Composable () -> Unit = {
            VaultSettingsScreen(
                vault = vault,
                sync = sync,
                actions = actions,
                modifier = Modifier.size(width = 360.dp, height = 720.dp),
                now = now,
            )
        }
        setContent {
            MaterialTheme {
                if (texts == null) screen() else CompositionLocalProvider(LocalAppTexts provides texts) { screen() }
            }
        }
    }
}

private const val FIXED_NOW_MILLIS = 1_700_000_000_000L
private const val TWO_MINUTES_MILLIS = 2 * 60 * 1000L

/** A usable endpoint with the password stored, for the sync tests. */
private fun configured(enabled: Boolean = false): SyncSettings =
    SyncSettings(serverUrl = "https://cloud.example.test/dav", username = "reader", enabled = enabled)

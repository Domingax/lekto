package app.lekto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.lekto.core.secret.SecretStore
import app.lekto.settings.SyncController
import app.lekto.settings.SyncServices
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

/**
 * Builds the sync controller where both a driver ([sync]) and a **Secret store**
 * are wired, so [App] itself stays a flat wiring function. A platform that
 * supplies neither gets `null`, and the sync section says it is unavailable
 * rather than offering a dead action.
 *
 * It takes its two services explicitly rather than the platform's bundle (issue
 * #392): nothing below the composition root names `AppEnvironment`.
 *
 * [onSynced] runs after each sync attempt, so the library reloads the books a
 * sync moved instead of showing its stale list (issue #116). [changes] is the
 * signal the writers raise, so sync pushes a run on a local change (issue #121).
 */
@Suppress("LongParameterList") // Two services, the dispatcher, the scope, the signal and the refresh.
@Composable
internal fun rememberSyncController(
    sync: SyncServices?,
    secrets: SecretStore?,
    dispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
    changes: LocalChanges,
    onSynced: () -> Unit = {},
): SyncController? = remember(sync, secrets, dispatcher, scope, changes) {
    if (sync != null && secrets != null) {
        SyncController(sync, secrets, dispatcher, scope, onSynced, changes)
    } else {
        null
    }
}

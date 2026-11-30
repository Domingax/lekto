package app.lekto

import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.result.ActivityResultLauncher
import app.lekto.integrations.anki.AnkiPermission
import kotlinx.coroutines.CompletableDeferred

/**
 * The Activity-backed [AnkiPermission] (issue #344; ticket #350): the first send
 * asks the OS for AnkiDroid's `READ_WRITE_DATABASE` permission and suspends until
 * the reader answers.
 *
 * Launching a permission request is an activity action that returns through a
 * callback, not a suspend call, so an answer is a one-shot deferred, the same
 * shape [AndroidFilePicker] uses. The deferred is created *before* the launch, so
 * the callback can never race [ensure]. An already-granted permission never
 * prompts, and a denial resolves to `false`, which the bridge reports as
 * [app.lekto.integrations.anki.AnkiFailure.PERMISSION_DENIED]: the send is
 * abandoned with one line and the word stays saved.
 */
class AndroidAnkiPermission(private val context: Context, private val launcher: ActivityResultLauncher<String>) :
    AnkiPermission {

    private var pending: CompletableDeferred<Boolean>? = null

    override suspend fun ensure(): Boolean {
        if (context.checkSelfPermission(AnkiPermission.READ_WRITE_DATABASE) == PackageManager.PERMISSION_GRANTED) {
            return true
        }
        val answer = CompletableDeferred<Boolean>()
        pending = answer
        launcher.launch(AnkiPermission.READ_WRITE_DATABASE)
        return answer.await()
    }

    /** Completes the pending request with the OS answer; called by the Activity's launcher callback. */
    fun resolve(granted: Boolean) {
        pending?.complete(granted)
        pending = null
    }
}

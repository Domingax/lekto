package app.lekto.integrations.offlinetranslation

import android.content.Context
import app.lekto.core.offline.OfflineAvailability
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/**
 * The Android platform glue (ticket #369): resolving a model path under the
 * app's private storage and reporting its presence. The native engine is not
 * exercised — Robolectric cannot load its `.so` — so generation stays a
 * device proof, while this lane pins the path and availability handshake.
 */
@RunWith(RobolectricTestRunner::class)
@Suppress("InjectDispatcher") // The test drives the adapter with the real background dispatcher; no UI is involved.
class AndroidPlatformEngineTest {

    @Test
    fun `reports a missing model as not installed without loading it`() {
        val translator = offlineTranslator(
            modelPath = { File(context().filesDir, "absent.gguf").absolutePath },
            totalMemoryBytes = null,
            dispatcher = Dispatchers.Default,
        )

        assertEquals(OfflineAvailability.NotInstalled, translator.availability())
        assertEquals(OfflineAvailability.NotInstalled, translator.prepare())
    }

    @Test
    fun `reports a present model as ready`() {
        val model = File(context().filesDir, "model.gguf").apply { writeText("weights") }

        val translator = offlineTranslator(
            modelPath = { model.absolutePath },
            totalMemoryBytes = null,
            dispatcher = Dispatchers.Default,
        )

        assertEquals(OfflineAvailability.Ready, translator.availability())
    }

    private fun context(): Context = RuntimeEnvironment.getApplication()
}

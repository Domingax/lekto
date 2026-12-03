package app.lekto

import android.app.ActivityManager
import android.content.Context
import app.lekto.core.language.JvmManifestDownloader
import app.lekto.core.offline.JsonOfflineRunMarker
import app.lekto.core.offline.JsonTranslationEngineStore
import app.lekto.core.offline.JvmOfflineModelDownloader
import app.lekto.core.offline.OfflineModelCatalog
import app.lekto.core.offline.OfflineModelInstaller
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.JvmVaultFileSystem
import app.lekto.integrations.offlinetranslation.offlineTranslator
import app.lekto.offline.ModelRelease
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File

/**
 * The Android wiring of the **Offline translator** (issues #370, #371; spec #367):
 * the model lives under its own `models/` root in `Context.filesDir`, outside the
 * **Vault** and outside the shared `derived/` root, so neither an export, a sync
 * payload nor a derived-asset clear can reach a gigabyte of weights. The engine
 * choice is one JSON document in the same `settings/` root the app's other
 * device-local settings use, and the translator loads the installed file lazily.
 *
 * The memory floor is read from the platform's total-memory report, not from the
 * marketing number on the box: a 6 GB phone reports about 5.5 GB, and a literal
 * six-gigabyte comparison would exclude it.
 */
@Suppress("InjectDispatcher") // The composition root is where a real dispatcher belongs; tests inject their own.
fun androidOfflineTranslation(
    context: Context,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
): OfflineTranslationServices {
    val modelStore = DerivedAssetStore(JvmVaultFileSystem(File(context.filesDir, "models")))
    val catalog = AndroidOfflineModelCatalog(modelStore)
    val totalMemory = totalMemoryBytes(context)
    val installer = OfflineModelInstaller(
        models = modelStore,
        downloader = JvmOfflineModelDownloader(),
        model = { catalog.current() },
        totalMemoryBytes = totalMemory,
    )
    val settings = JvmVaultFileSystem(File(context.filesDir, "settings"))
    return OfflineTranslationServices(
        models = installer,
        engineSettings = JsonTranslationEngineStore(settings),
        catalog = catalog,
        translator = offlineTranslator(
            modelPath = { installer.installedPath() },
            totalMemoryBytes = totalMemory,
            dispatcher = dispatcher,
        ),
        runMarker = JsonOfflineRunMarker(settings),
    )
}

/**
 * The Android model catalogue: the shipped entry, updated by the published
 * `models.json` and cached beside the model it describes. A manifest that cannot
 * be fetched or read leaves the shipped entry in place (issue #370).
 */
class AndroidOfflineModelCatalog(models: DerivedAssetStore) :
    OfflineModelCatalog(
        derived = models,
        downloader = JvmManifestDownloader(),
        url = ModelRelease.URL,
    )

/** The device's total memory in bytes, as the platform reports it, or `null` when it cannot be read. */
private fun totalMemoryBytes(context: Context): Long? {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
    val info = ActivityManager.MemoryInfo()
    manager.getMemoryInfo(info)
    return info.totalMem.takeIf { total -> total > 0 }
}

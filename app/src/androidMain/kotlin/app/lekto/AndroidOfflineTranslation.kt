package app.lekto

import android.app.ActivityManager
import android.content.Context
import app.lekto.core.language.JvmManifestDownloader
import app.lekto.core.offline.JsonTranslationEngineStore
import app.lekto.core.offline.JvmOfflineModelDownloader
import app.lekto.core.offline.OfflineModelCatalog
import app.lekto.core.offline.OfflineModelInstaller
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.JvmVaultFileSystem
import app.lekto.offline.ModelRelease
import java.io.File

/**
 * The Android wiring of the **Offline translator**'s install surface (issue #370;
 * spec #367): the model lives under its own `models/` root in `Context.filesDir`,
 * outside the **Vault** and outside the shared `derived/` root, so neither an
 * export, a sync payload nor a derived-asset clear can reach a gigabyte of
 * weights. The engine choice is one JSON document in the same `settings/` root
 * the app's other device-local settings use.
 *
 * The memory floor is read from the platform's total-memory report, not from the
 * marketing number on the box: a 6 GB phone reports about 5.5 GB, and a literal
 * six-gigabyte comparison would exclude it.
 */
fun androidOfflineTranslation(context: Context): OfflineTranslationServices {
    val models = DerivedAssetStore(JvmVaultFileSystem(File(context.filesDir, "models")))
    val catalog = AndroidOfflineModelCatalog(models)
    return OfflineTranslationServices(
        models = OfflineModelInstaller(
            models = models,
            downloader = JvmOfflineModelDownloader(),
            model = { catalog.current() },
            totalMemoryBytes = totalMemoryBytes(context),
        ),
        engineSettings = JsonTranslationEngineStore(JvmVaultFileSystem(File(context.filesDir, "settings"))),
        catalog = catalog,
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

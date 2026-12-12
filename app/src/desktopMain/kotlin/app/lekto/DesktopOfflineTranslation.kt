package app.lekto

import app.lekto.core.language.JvmManifestDownloader
import app.lekto.core.offline.JsonOfflineRunMarker
import app.lekto.core.offline.JsonTranslationEngineStore
import app.lekto.core.offline.JvmOfflineModelDownloader
import app.lekto.core.offline.OfflineModelCatalog
import app.lekto.core.offline.OfflineModelInstaller
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.JvmVaultFileSystem
import app.lekto.integrations.offlinetranslation.isOfflineTranslationSupported
import app.lekto.integrations.offlinetranslation.offlineTranslator
import app.lekto.offline.ModelRelease
import app.lekto.platform.OfflineTranslationServices
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.lang.management.ManagementFactory

/**
 * The desktop wiring of the **Offline translator** (ticket #428; spec #367): the
 * mirror of `androidOfflineTranslation`. The model lives under its own `models/`
 * root beside the vault, so an export, a sync payload or a derived-asset clear
 * never reaches a gigabyte of weights; the engine choice and the run marker share
 * the app's `settings/` root, beside its other device-local documents.
 *
 * [osName] and [osArch] are the probe the composition root injects: on the three
 * pairs the JVM artefact covers the services are wired, and on macOS Intel, Linux
 * arm64 or an unknown platform [isOfflineTranslationSupported] returns `null`
 * here, so the screen keeps its honest unavailable state and never offers a
 * download that could not load. Returning no services — rather than services
 * with a null translator — is what makes that state the only one reachable.
 *
 * The **Memory floor** is the JVM's reported physical memory, compared with the
 * same constant Android uses. [root] and the probe are the test seams; production
 * never passes them.
 */
@Suppress("InjectDispatcher") // The composition root is where a real dispatcher belongs; tests inject their own.
fun desktopOfflineTranslation(
    root: File = appDataDirectory("lekto"),
    osName: String = System.getProperty("os.name"),
    osArch: String = System.getProperty("os.arch"),
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
): OfflineTranslationServices? {
    if (!isOfflineTranslationSupported(osName, osArch)) return null
    val totalMemoryBytes = totalPhysicalMemoryBytes()
    val modelStore = DerivedAssetStore(JvmVaultFileSystem(File(root, "models")))
    val catalog = DesktopOfflineModelCatalog(modelStore)
    val installer = OfflineModelInstaller(
        models = modelStore,
        downloader = JvmOfflineModelDownloader(),
        model = { catalog.current() },
        totalMemoryBytes = totalMemoryBytes,
    )
    val settings = JvmVaultFileSystem(File(root, "settings"))
    return OfflineTranslationServices(
        models = installer,
        engineSettings = JsonTranslationEngineStore(settings),
        catalog = catalog,
        translator = offlineTranslator(
            modelPath = { installer.installedPath() },
            totalMemoryBytes = totalMemoryBytes,
            dispatcher = dispatcher,
        ),
        runMarker = JsonOfflineRunMarker(settings),
    )
}

/**
 * The desktop model catalogue: the shipped entry, updated by the published
 * `models.json` and cached beside the model it describes. A manifest that cannot
 * be fetched or read leaves the shipped entry in place (issue #370).
 */
class DesktopOfflineModelCatalog(models: DerivedAssetStore) :
    OfflineModelCatalog(
        derived = models,
        downloader = JvmManifestDownloader(),
        url = ModelRelease.URL,
    )

/**
 * The machine's total physical memory in bytes, as the JVM reports it, or `null`
 * when the operating-system bean cannot answer. The **Memory floor** is compared
 * with this figure, not with the marketing number on the box (spec #367).
 *
 * The cast needs `com.sun.management.OperatingSystemMXBean` from `jdk.management`,
 * which `app/build.gradle.kts` ships in `nativeDistributions.modules`: a jpackage
 * image without it returns the base bean, this cast yields `null`, and every
 * machine is treated as above the floor.
 */
internal fun totalPhysicalMemoryBytes(): Long? = runCatching {
    (ManagementFactory.getOperatingSystemMXBean() as? com.sun.management.OperatingSystemMXBean)
        ?.totalMemorySize
        ?.takeIf { total -> total > 0 }
}.getOrNull()

package app.lekto.offline

import app.lekto.core.offline.JsonTranslationEngineStore
import app.lekto.core.offline.OfflineDownloadResult
import app.lekto.core.offline.OfflineModel
import app.lekto.core.offline.OfflineModelInstaller
import app.lekto.core.offline.OfflineModelState
import app.lekto.core.offline.OfflineModels
import app.lekto.core.offline.TranslationEngine
import app.lekto.core.offline.TranslationEngineSettings
import app.lekto.core.offline.TranslationEngineStore
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.platform.OfflineTranslationServices
import app.lekto.testkit.FakeOfflineModelDownloader
import app.lekto.testkit.InMemoryVaultFileSystem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * The **Offline translator** settings state holder (issue #370): it reads the
 * engine choice and the model's state, installs and removes the model off the UI
 * thread, applies the first-install preselect and the delete fallback, and reports
 * a below-floor phone and a full disk as states rather than crashes. The
 * dispatcher is the test dispatcher, so virtual time drives the work.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // One state holder, one test per rule; splitting hides the rules.
class OfflineTranslationControllerTest {

    private val model = OfflineModels.SHIPPED.copy(sizeBytes = 4, sizeLabel = "4 B")

    @Test
    fun `a build with no offline wiring is reported unavailable`() = runTest {
        val controller = OfflineTranslationController(services = null, providerConfigured = { false }, scope = this)

        assertFalse(controller.state.value.available)
        assertFalse(controller.state.value.loaded)
    }

    @Test
    fun `it reads the stored choice and the installed state`() = runTest {
        val harness = harness()
        val controller = controller(harness)

        controller.refresh()
        advanceUntilIdle()

        val state = controller.state.value
        assertTrue(state.available)
        assertTrue(state.loaded)
        assertEquals(TranslationEngine.PROVIDER, state.engine)
        assertEquals(OfflineModelState.NotDownloaded, state.modelState)
        assertEquals(model, state.model)
    }

    @Test
    fun `installing shows the download, then installs and preselects the offline translator`() = runTest {
        val harness = harness()
        val controller = controller(harness)

        controller.install()
        assertEquals(OfflineModelState.Downloading, controller.state.value.modelState)

        advanceUntilIdle()

        assertEquals(OfflineModelState.Installed, controller.state.value.modelState)
        assertEquals(TranslationEngine.OFFLINE, controller.state.value.engine)
        val stored = harness.store.load()
        assertFalse(stored.chosen, "the preselect is not an explicit choice")
        assertTrue(stored.modelEverInstalled)
        assertEquals(1, harness.downloader.calls)
    }

    @Test
    fun `a first install never overrides an explicit provider choice`() = runTest {
        val harness = harness()
        harness.store.save(TranslationEngineSettings(chosen = true, engine = TranslationEngine.PROVIDER))
        val controller = controller(harness)

        controller.install()
        advanceUntilIdle()

        assertEquals(TranslationEngine.PROVIDER, controller.state.value.engine)
        assertTrue(harness.store.load().modelEverInstalled)
    }

    @Test
    fun `choosing the provider after an install records the reader's choice`() = runTest {
        val harness = harness(providerConfigured = true)
        val controller = controller(harness)
        controller.install()
        advanceUntilIdle()

        controller.choose(TranslationEngine.PROVIDER)
        advanceUntilIdle()

        assertEquals(TranslationEngine.PROVIDER, controller.state.value.engine)
        assertEquals(
            TranslationEngineSettings(engine = TranslationEngine.PROVIDER, chosen = true, modelEverInstalled = true),
            harness.store.load(),
        )
    }

    @Test
    fun `an offline choice waits for an installed model`() = runTest {
        val harness = harness()
        val controller = controller(harness)
        controller.refresh()
        advanceUntilIdle()

        controller.choose(TranslationEngine.OFFLINE)
        advanceUntilIdle()

        assertEquals(TranslationEngine.PROVIDER, harness.store.load().engine)
        assertFalse(harness.store.load().chosen)
    }

    @Test
    fun `deleting the model switches to a configured provider`() = runTest {
        val harness = harness(providerConfigured = true)
        val controller = controller(harness)
        controller.install()
        advanceUntilIdle()

        controller.remove()
        advanceUntilIdle()

        assertEquals(OfflineModelState.NotDownloaded, controller.state.value.modelState)
        assertEquals(TranslationEngine.PROVIDER, controller.state.value.engine)
        assertEquals(TranslationEngine.PROVIDER, harness.store.load().engine)
    }

    @Test
    fun `deleting the model keeps the offline choice when no provider is configured`() = runTest {
        val harness = harness(providerConfigured = false)
        val controller = controller(harness)
        controller.install()
        advanceUntilIdle()

        controller.remove()
        advanceUntilIdle()

        assertEquals(TranslationEngine.OFFLINE, controller.state.value.engine)
        assertEquals(TranslationEngine.OFFLINE, harness.store.load().engine)
        assertEquals(OfflineModelState.NotDownloaded, controller.state.value.modelState)
    }

    @Test
    fun `a device below the memory floor is reported and no download starts`() = runTest {
        val harness = harness(totalMemoryBytes = 4_000_000_000L)
        val controller = controller(harness)

        controller.refresh()
        advanceUntilIdle()

        assertIs<OfflineModelState.BelowMemoryFloor>(controller.state.value.modelState)
        assertEquals(0, harness.downloader.calls)
    }

    @Test
    fun `a full disk is reported with the room that is left`() = runTest {
        val harness = harness()
        harness.downloader.result = OfflineDownloadResult.NoSpace(freeBytes = FREE_BYTES)
        val controller = controller(harness)

        controller.install()
        advanceUntilIdle()

        assertEquals(OfflineModelState.NoSpace(FREE_BYTES), controller.state.value.modelState)
        assertEquals(TranslationEngine.PROVIDER, controller.state.value.engine)
    }

    @Test
    fun `a failed download is reported without changing the engine`() = runTest {
        val harness = harness()
        harness.downloader.result = OfflineDownloadResult.Failed
        val controller = controller(harness)

        controller.install()
        advanceUntilIdle()

        assertEquals(OfflineModelState.Failed, controller.state.value.modelState)
        assertEquals(TranslationEngine.PROVIDER, controller.state.value.engine)
    }

    @Test
    fun `an older installed model reports an update until it is downloaded again`() = runTest {
        var offered = model
        val harness = harness(model = { offered })
        val controller = controller(harness)

        controller.install()
        advanceUntilIdle()
        assertFalse(controller.state.value.updateAvailable)

        offered = model.copy(version = "hy-mt3-1.8b-q4_k_m-2")
        controller.refresh()
        advanceUntilIdle()
        assertTrue(controller.state.value.updateAvailable)

        controller.install()
        advanceUntilIdle()

        assertFalse(controller.state.value.updateAvailable)
        assertEquals(offered.version, controller.state.value.installedVersion)
    }

    @Test
    fun `the app can report a provider that was configured after composition`() = runTest {
        val harness = harness()
        val controller = controller(harness)

        controller.setProviderConfigured(true)

        assertTrue(controller.state.value.providerConfigured)
    }

    @Test
    fun `removing the provider falls back to an installed offline model`() = runTest {
        val harness = harness(providerConfigured = true)
        val controller = controller(harness)
        controller.install()
        advanceUntilIdle()
        controller.choose(TranslationEngine.PROVIDER)
        advanceUntilIdle()

        harness.providerConfigured = false
        controller.setProviderConfigured(false)
        advanceUntilIdle()

        assertEquals(TranslationEngine.OFFLINE, controller.state.value.engine)
        assertEquals(TranslationEngine.OFFLINE, harness.store.load().engine)
        assertFalse(controller.state.value.providerConfigured)
    }

    @Test
    fun `a stored provider choice falls back when the app starts without one`() = runTest {
        val harness = harness(providerConfigured = true)
        val first = controller(harness)
        first.install()
        advanceUntilIdle()
        first.choose(TranslationEngine.PROVIDER)
        advanceUntilIdle()

        harness.providerConfigured = false
        val restarted = OfflineTranslationController(
            services = harness.services,
            providerConfigured = { harness.providerConfigured },
            dispatcher = StandardTestDispatcher(testScheduler),
            scope = this,
        )
        restarted.setProviderStatus(TranslationProviderStatus(configured = false))
        advanceUntilIdle()

        assertEquals(TranslationEngine.OFFLINE, restarted.state.value.engine)
        assertEquals(TranslationEngine.OFFLINE, harness.store.load().engine)
    }

    @Test
    fun `removing the provider keeps its stored choice when no model is installed`() = runTest {
        val harness = harness(providerConfigured = true)
        val controller = controller(harness)

        harness.providerConfigured = false
        controller.setProviderConfigured(false)
        advanceUntilIdle()

        assertEquals(TranslationEngine.PROVIDER, controller.state.value.engine)
        assertEquals(TranslationEngine.PROVIDER, harness.store.load().engine)
        assertFalse(controller.state.value.providerConfigured)
    }

    @Test
    fun `removing the provider keeps its stored choice below the memory floor`() = runTest {
        val harness = harness(providerConfigured = true, totalMemoryBytes = 4_000_000_000L)
        val controller = controller(harness)

        harness.providerConfigured = false
        controller.setProviderConfigured(false)
        advanceUntilIdle()

        assertEquals(TranslationEngine.PROVIDER, controller.state.value.engine)
        assertEquals(TranslationEngine.PROVIDER, harness.store.load().engine)
    }

    /** The store, the installer and the fake downloader one controller test drives. */
    private class Harness(
        val store: TranslationEngineStore,
        val downloader: FakeOfflineModelDownloader,
        val services: OfflineTranslationServices,
        var providerConfigured: Boolean,
    )

    private fun harness(
        providerConfigured: Boolean = false,
        totalMemoryBytes: Long? = null,
        model: () -> OfflineModel = { this.model },
    ): Harness {
        val derived = DerivedAssetStore(InMemoryVaultFileSystem())
        val downloader = FakeOfflineModelDownloader(derived, installedBytes = ByteArray(this.model.sizeBytes.toInt()))
        val store = JsonTranslationEngineStore(InMemoryVaultFileSystem())
        val services = OfflineTranslationServices(
            models = OfflineModelInstaller(
                models = derived,
                downloader = downloader,
                model = model,
                totalMemoryBytes = totalMemoryBytes,
            ),
            engineSettings = store,
        )
        return Harness(store, downloader, services, providerConfigured)
    }

    private companion object {
        /** A small free-space figure the no-space test can name back exactly. */
        const val FREE_BYTES: Long = 512
    }

    private fun TestScope.controller(harness: Harness): OfflineTranslationController = OfflineTranslationController(
        services = harness.services,
        providerConfigured = { harness.providerConfigured },
        dispatcher = StandardTestDispatcher(testScheduler),
        scope = this,
    )
}

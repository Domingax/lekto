package app.lekto.testkit

import app.lekto.core.offline.TranslationEngine
import app.lekto.core.offline.TranslationEngineSettings
import app.lekto.core.offline.TranslationEngineStore

/**
 * The [TranslationEngineStore]'s promises (spec #367; issue #370): a fresh store
 * starts on the provider with nothing chosen and no model ever installed, and a
 * saved choice reads back unchanged. A corrupt document is the JSON store's own
 * test, because the contract has no way to write bytes behind the store's back.
 */
class TranslationEngineStoreContract(private val newStore: () -> TranslationEngineStore) {

    /** Every behaviour the seam promises, as `(name, run)` pairs. */
    fun cases(): List<ContractCase> = listOf(
        ContractCase("a fresh store starts on the provider, with nothing chosen") { startsOnProvider() },
        ContractCase("a saved choice reads back unchanged") { roundTrips() },
    )

    private fun startsOnProvider() {
        expectEquals(TranslationEngineSettings(), newStore().load(), "a fresh store")
    }

    private fun roundTrips() {
        val store = newStore()
        val chosen = TranslationEngineSettings(
            engine = TranslationEngine.OFFLINE,
            chosen = true,
            modelEverInstalled = true,
        )

        store.save(chosen)

        expectEquals(chosen, store.load(), "a saved choice")
    }
}

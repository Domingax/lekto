package app.lekto.testkit

/** One named behaviour a seam must exhibit, and how to run it. */
data class ContractCase(val name: String, val body: () -> Unit)

/** A contract case whose body may suspend, e.g. to collect a flow or await a target. */
data class SuspendContractCase(val name: String, val body: suspend () -> Unit)

/**
 * The assertion helpers every framework-free contract suite in `testkit` shares,
 * so `VaultStoreContract` and `DictionaryPackContract` state a violation the same
 * way and the wording lives once.
 */
internal const val CONTRACT_MISMATCH = "contract violation"

internal fun expectEquals(expected: Any?, actual: Any?, what: String) {
    if (expected != actual) {
        throw AssertionError("$CONTRACT_MISMATCH: $what: expected <$expected> but was <$actual>")
    }
}

internal fun expectTrue(condition: Boolean, what: String) {
    if (!condition) throw AssertionError("$CONTRACT_MISMATCH: $what")
}

/**
 * Runs a suspending [block] and fails unless it throws [T], which it returns.
 *
 * The broad catch is the point: the contract must observe whatever a seam threw
 * and report the expected against the actual type, rather than let an
 * unexpected failure stand in for the one under test.
 */
@Suppress("TooGenericExceptionCaught", "InstanceOfCheckForException")
internal suspend inline fun <reified T : Throwable> expectFails(what: String, block: suspend () -> Unit): T {
    try {
        block()
    } catch (failure: Throwable) {
        if (failure is T) return failure
        throw AssertionError(
            "$CONTRACT_MISMATCH: $what: expected ${T::class.simpleName} but was ${failure::class.simpleName}",
            failure,
        )
    }
    throw AssertionError("$CONTRACT_MISMATCH: $what: expected ${T::class.simpleName} but nothing was thrown")
}

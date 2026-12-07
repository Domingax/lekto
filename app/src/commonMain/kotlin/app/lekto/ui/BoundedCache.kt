package app.lekto.ui

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A least-recently-used cache of at most [capacity] values (issue #418).
 *
 * The app's cover caches are read from several coroutines at once — a scroll
 * composes several rows, and each decodes off the main thread — so every touch
 * takes the [mutex]. A hit moves its key to the most-recent end; the oldest key
 * is evicted once the cache is over its bound, which is what keeps a long scroll
 * from retaining every cover the reader has seen.
 *
 * [getOrPut] also runs one load per key at a time: two surfaces asking for the
 * same cover at once await one decode rather than decoding it twice.
 *
 * A `null` value is never stored: the loaders treat a failed decode as "try
 * again later", not as a cached absence.
 */
internal class BoundedCache<K, V>(private val capacity: Int) {

    init {
        require(capacity > 0) { "a cache needs room for at least one value" }
    }

    private val mutex = Mutex()
    private val entries = LinkedHashMap<K, V>()
    private val inFlight = mutableMapOf<K, CompletableDeferred<V?>>()

    /** The value for [key], or `null` when it is absent; a hit becomes the most recent. */
    suspend fun get(key: K): V? = mutex.withLock {
        val value = entries.remove(key) ?: return@withLock null
        entries[key] = value
        value
    }

    /** Stores [value] for [key] and evicts the least recently used values beyond [capacity]. */
    suspend fun put(key: K, value: V) {
        mutex.withLock { store(key, value) }
    }

    /**
     * The cached value for [key], or [load]'s answer once it lands and is
     * non-null. Concurrent callers for the same key await that one load, and a
     * failed load is not stored, so a later call tries again.
     */
    suspend fun getOrPut(key: K, load: suspend () -> V?): V? {
        val cached = get(key)
        if (cached != null) return cached
        val (mine, pending) = mutex.withLock {
            val running = inFlight[key]
            if (running != null) {
                false to running
            } else {
                true to CompletableDeferred<V?>().also { started -> inFlight[key] = started }
            }
        }
        return if (!mine) {
            pending.await()
        } else {
            var value: V? = null
            try {
                value = load()
            } finally {
                if (value != null) put(key, value)
                mutex.withLock { inFlight.remove(key) }
                pending.complete(value)
            }
            value
        }
    }

    private fun store(key: K, value: V) {
        entries.remove(key)
        entries[key] = value
        while (entries.size > capacity) {
            val eldest = entries.keys.first()
            entries.remove(eldest)
        }
    }
}

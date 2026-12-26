package com.offlinelabs.nutcracker.data.service

import com.offlinelabs.nutcracker.data.model.Product
import com.offlinelabs.nutcracker.data.model.SearchResponse
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * The pure parts of how the food search spares Open Food Facts, which allows 10 searches a minute
 * per user: a client-side cap, a short-lived cache and the merging of result pages. Time is
 * injected, so tests never wait.
 */

/** Monotonic milliseconds; the app passes `SystemClock.elapsedRealtime`, which also counts sleep. */
internal fun monotonicMillis(): Long = System.nanoTime() / 1_000_000

/** One page of search results. [hasMore]: the server has further results after it. */
data class SearchPage(val products: List<Product>, val hasMore: Boolean)

/** What a search is doing, for the screen to show. */
sealed interface SearchProgress {
    /** A first request is on its way. */
    data object Requesting : SearchProgress

    /** Our own request cap is reached; waiting for a free slot. */
    data object WaitingForSlot : SearchProgress

    /** The server was busy (or the connection dropped); trying again in [delayMillis]. */
    data class WaitingToRetry(val delayMillis: Long) : SearchProgress

    /** The second and last attempt is on its way. */
    data object Retrying : SearchProgress
}

/** At most [maxRequests] in any [windowMillis]; further callers wait for a free slot. */
class SearchRateLimiter(
    private val maxRequests: Int = 8,
    private val windowMillis: Long = 60_000,
    private val clock: () -> Long = ::monotonicMillis,
    private val sleep: suspend (Long) -> Unit = { delay(it) }
) {
    private val mutex = Mutex()
    private val sentAt = ArrayDeque<Long>()

    /** Takes a slot, waiting (cancellably) if none is free. [onWait] is called before waiting. */
    suspend fun acquire(onWait: () -> Unit = {}) {
        while (true) {
            val wait = mutex.withLock {
                val now = clock()
                while (sentAt.isNotEmpty() && now - sentAt.first() >= windowMillis) sentAt.removeFirst()
                if (sentAt.size < maxRequests) {
                    sentAt.addLast(now)
                    return
                }
                sentAt.first() + windowMillis - now
            }
            onWait()
            sleep(wait)
        }
    }
}

/** Raw server responses of successful searches, least recently used dropped first. Thread-safe. */
class SearchCache(
    private val maxEntries: Int = 20,
    private val ttlMillis: Long = 30 * 60_000,
    private val clock: () -> Long = ::monotonicMillis
) {
    private data class Key(val query: String, val language: String?, val page: Int)
    private class Entry(val response: SearchResponse, val storedAt: Long)

    private val entries = object : LinkedHashMap<Key, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Entry>?) = size > maxEntries
    }

    private fun key(query: String, language: String?, page: Int) =
        Key(query.trim().lowercase(), language, page)

    @Synchronized
    fun get(query: String, language: String?, page: Int): SearchResponse? {
        val key = key(query, language, page)
        val entry = entries[key] ?: return null
        if (clock() - entry.storedAt >= ttlMillis) {
            entries.remove(key)
            return null
        }
        return entry.response
    }

    @Synchronized
    fun put(query: String, language: String?, page: Int, response: SearchResponse) {
        entries[key(query, language, page)] = Entry(response, clock())
    }
}

/**
 * The products of all [pages] that pass [filter]. A later page doesn't repeat a name that an earlier
 * page already listed.
 */
fun mergeSearchPages(pages: List<SearchPage>, filter: (Product) -> Boolean = { true }): List<Product> {
    val merged = mutableListOf<Product>()
    val names = mutableSetOf<String?>()
    for (page in pages) {
        val fresh = page.products.filter { filter(it) && (it.productName.isNullOrBlank() || it.productName !in names) }
        merged += fresh
        fresh.forEach { names += it.productName }
    }
    return merged
}

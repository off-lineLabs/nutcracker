package com.offlinelabs.nutcracker.data.service

import com.offlinelabs.nutcracker.data.model.SearchResponse
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodSearchPolicyTest {
    private var now = 0L
    private val waits = mutableListOf<Long>()
    private fun limiter() = SearchRateLimiter(clock = { now }, sleep = { waits += it; now += it })

    @Test fun eightRequestsPassAndTheNinthWaitsForTheOldest() = runBlocking {
        val limiter = limiter()
        repeat(8) { limiter.acquire(); now += 1_000 }
        assertTrue(waits.isEmpty())
        var told = 0
        limiter.acquire { told++ }
        assertEquals(listOf(52_000L), waits)
        assertEquals(1, told)
    }

    @Test fun oldRequestsFreeTheirSlot() = runBlocking {
        val limiter = limiter()
        repeat(8) { limiter.acquire() }
        now = 60_000
        repeat(8) { limiter.acquire() }
        assertTrue(waits.isEmpty())
    }

    @Test fun concurrentCallersNeverExceedTheCap() = runBlocking {
        val times = mutableListOf<Long>()
        val limiter = SearchRateLimiter(clock = { now }, sleep = { wait ->
            val until = now + wait
            yield()
            if (now < until) now = until
        })
        (1..20).map { async { limiter.acquire(); times += now } }.awaitAll()
        for (time in times) assertTrue(times.count { it > time - 60_000 && it <= time } <= 8)
    }

    @Test fun waitingIsCancellable() = runBlocking {
        val limiter = SearchRateLimiter(maxRequests = 1, clock = { 0L }, sleep = { delay(Long.MAX_VALUE) })
        limiter.acquire()
        var passed = false
        val job = launch(start = CoroutineStart.UNDISPATCHED) { limiter.acquire(); passed = true }
        job.cancel()
        job.join()
        assertFalse(passed)
    }

    private fun response(count: Int) = SearchResponse(emptyList(), count, 1, 30)

    @Test fun cacheKeysIgnoreCaseAndSpacesButNotLanguageOrPage() {
        val cache = SearchCache(clock = { now })
        cache.put(" Leche Entera ", "es", 1, response(1))
        assertNotNull(cache.get("leche entera", "es", 1))
        assertNull(cache.get("leche entera", "en", 1))
        assertNull(cache.get("leche entera", "es", 2))
    }

    @Test fun cacheExpiresAndDropsTheLeastRecentlyUsed() {
        val cache = SearchCache(maxEntries = 2, ttlMillis = 100, clock = { now })
        cache.put("a", null, 1, response(1))
        cache.put("b", null, 1, response(2))
        cache.get("a", null, 1)
        cache.put("c", null, 1, response(3))
        assertNull(cache.get("b", null, 1))
        assertNotNull(cache.get("a", null, 1))
        now = 100
        assertNull(cache.get("a", null, 1))
    }

    @Test fun pagingDecisions() {
        // The total decides: a page may come back a product short
        assertTrue(FoodSearchThrottle.hasMoreResults(29, page = 1, total = 1104))
        assertTrue(FoodSearchThrottle.hasMoreResults(30, page = 1, total = 31))
        assertFalse(FoodSearchThrottle.hasMoreResults(30, page = 1, total = 30))
        assertFalse(FoodSearchThrottle.hasMoreResults(12, page = 2, total = 42))
        assertFalse(FoodSearchThrottle.hasMoreResults(0, page = 2, total = 1104))
        // No total reported
        assertTrue(FoodSearchThrottle.hasMoreResults(30, page = 1, total = 0))
        assertFalse(FoodSearchThrottle.hasMoreResults(29, page = 1, total = 0))
        assertTrue(FoodSearchThrottle.shouldLoadExtraPage(0, true, 1))
        assertFalse(FoodSearchThrottle.shouldLoadExtraPage(5, true, 1))
        assertFalse(FoodSearchThrottle.shouldLoadExtraPage(0, false, 1))
        assertFalse(FoodSearchThrottle.shouldLoadExtraPage(0, true, 2))
    }

    @Test fun laterPagesDoNotRepeatNames() {
        val first = SearchPage(listOf(testProduct("Milk"), testProduct("Milk"), testProduct("Oats")), true)
        val second = SearchPage(listOf(testProduct("Oats"), testProduct("Rice")), false)
        assertEquals(
            listOf("Milk", "Milk", "Oats", "Rice"),
            mergeSearchPages(listOf(first, second)).map { it.productName }
        )
        assertEquals(listOf("Rice"), mergeSearchPages(listOf(first, second)) { it.productName == "Rice" }.map { it.productName })
    }

    @Test fun userAgentNamesTheAppVersionAndContactOnly() =
        assertEquals("NutCracker/2.3.2 (online@offline-labs.com)", openFoodFactsUserAgent("2.3.2"))
}

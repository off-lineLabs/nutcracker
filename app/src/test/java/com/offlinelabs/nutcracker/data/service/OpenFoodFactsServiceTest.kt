package com.offlinelabs.nutcracker.data.service

import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.offlinelabs.nutcracker.data.model.OpenFoodFactsResponse
import com.offlinelabs.nutcracker.data.model.Product
import com.offlinelabs.nutcracker.data.model.SearchResponse
import com.offlinelabs.nutcracker.data.network.OfflineModeException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import retrofit2.Response

internal fun testProduct(name: String?, kcal: Double? = 100.0, novaGroup: Int? = null): Product {
    val nutriments = if (kcal == null) "" else ""","nutriments":{"energy-kcal_100g":$kcal}"""
    val named = if (name == null) "" else ""","product_name":"$name""""
    val nova = if (novaGroup == null) "" else ""","nova_group":$novaGroup"""
    return Gson().fromJson("""{"brands":"b"$named$nutriments$nova}""", Product::class.java)
}

/** Answers each search with the next of [answers] (the last one repeats) and counts the requests. */
private class FakeApi(private vararg val answers: () -> Response<SearchResponse>) : OpenFoodFactsApi {
    val requests = mutableListOf<Pair<Int, Int>>() // page to page size

    override suspend fun getProductByBarcode(barcode: String): Response<OpenFoodFactsResponse> = error("unused")

    override suspend fun searchProducts(
        searchTerms: String, searchSimple: Int, action: String, json: Int, pageSize: Int,
        languageCode: String?, sortBy: String?, page: Int, tagType: String?, tagContains: String?,
        tagValue: String?, fields: String?
    ): Response<SearchResponse> {
        requests += page to pageSize
        return answers[minOf(requests.size, answers.size) - 1]()
    }
}

private fun ok(vararg products: Product): () -> Response<SearchResponse> =
    { Response.success(SearchResponse(products.toList(), products.size, 1, 30)) }

private fun status(code: Int): () -> Response<SearchResponse> =
    { Response.error(code, "<html>busy</html>".toResponseBody()) }

private fun thrown(e: Exception): () -> Response<SearchResponse> = { throw e }

@RunWith(RobolectricTestRunner::class)
class OpenFoodFactsServiceTest {
    private var now = 0L
    private val sleeps = mutableListOf<Long>()
    private val progress = mutableListOf<SearchProgress>()

    private fun service(api: OpenFoodFactsApi, internet: Boolean = true) = OpenFoodFactsService(
        api, hasInternet = { internet }, clock = { now }, sleep = { sleeps += it; now += it }
    )

    private fun OpenFoodFactsService.search(query: String = "leche entera", page: Int = 1) =
        runBlocking { searchProducts(query, "es", page) { progress += it } }

    @Test fun asksForThirtyAndKeepsEveryUsableProduct() {
        val products = Array(30) { testProduct("Food $it") }
        products[0] = testProduct(null)
        products[1] = testProduct("No kcal", kcal = null)
        val api = FakeApi(ok(*products))
        val page = service(api).search().getOrThrow()
        assertEquals(28, page.products.size)
        assertFalse(page.hasMore)
        assertEquals(listOf(1 to 30), api.requests)
    }

    @Test fun aShortPageOfManyResultsHasMore_alsoFromTheCache() {
        val api = FakeApi({ Response.success(SearchResponse(List(29) { testProduct("Food $it") }, 1104, 1, 30)) })
        val service = service(api)
        assertTrue(service.search().getOrThrow().hasMore)
        assertTrue(service.cachedPage("leche entera", "es", 1)!!.hasMore)
        assertEquals(1, api.requests.size)
    }

    @Test fun theSameQueryIsAnsweredFromTheCache() {
        val api = FakeApi(ok(testProduct("Milk", novaGroup = 1), testProduct("Candy", novaGroup = 4)))
        val service = service(api)
        service.search("Leche Entera")
        val page = service.search("  leche entera ").getOrThrow()
        // The whole foods filter works on the cached page
        assertEquals(listOf("Milk"), page.products.filter { service.isWholeFood(it) }.map { it.productName })
        assertEquals(2, service.cachedPage("leche entera", "es", 1)!!.products.size)
        assertEquals(1, api.requests.size)
    }

    @Test fun busyThenFineWaitsOnceAndSucceeds() {
        val api = FakeApi(status(503), ok(testProduct("Milk")))
        assertTrue(service(api).search().isSuccess)
        assertEquals(2, api.requests.size)
        assertEquals(listOf(4_000L), sleeps)
        assertEquals(
            listOf(SearchProgress.Requesting, SearchProgress.WaitingToRetry(4_000), SearchProgress.Retrying),
            progress
        )
    }

    @Test fun busyTwiceFailsAfterTwoRequestsAndIsNotCached() {
        val api = FakeApi(status(503))
        val service = service(api)
        val error = service.search().exceptionOrNull()
        assertEquals(503, (error as OpenFoodFactsHttpException).code)
        assertEquals(2, api.requests.size)
        assertEquals(null, service.cachedPage("leche entera", "es", 1))
    }

    @Test fun nonJsonAnswerAndDroppedConnectionRetryOnce() {
        for (e in listOf(JsonSyntaxException("html"), IOException("reset"))) {
            val api = FakeApi(thrown(e), ok())
            assertTrue(service(api).search().isSuccess)
            assertEquals(2, api.requests.size)
        }
    }

    @Test fun timeoutNoInternetOfflineAndNotFoundDoNotRetryOrWait() {
        val cases = listOf(
            thrown(SocketTimeoutException()) to true,
            thrown(UnknownHostException()) to false,
            thrown(IOException("unreachable")) to false,
            thrown(OfflineModeException()) to true,
            status(404) to true
        )
        for ((answer, internet) in cases) {
            val api = FakeApi(answer)
            assertTrue(service(api, internet).search().isFailure)
            assertEquals(1, api.requests.size)
        }
        assertTrue(sleeps.isEmpty())
    }

    @Test fun theNinthDifferentSearchInAMinuteWaitsInsteadOfFailing() {
        val api = FakeApi(ok())
        val service = service(api)
        repeat(9) { assertTrue(service.search("food $it").isSuccess) }
        assertEquals(9, api.requests.size)
        assertEquals(listOf(60_000L), sleeps)
        assertTrue(SearchProgress.WaitingForSlot in progress)
    }

    @Test fun retriesCountTowardsTheCap() {
        val api = FakeApi(status(503))
        val service = service(api)
        repeat(4) { service.search("food $it") } // 8 requests, 16 s of waiting
        service.search("one more")
        assertEquals(44_000L, sleeps[4])
    }
}

package com.offlinelabs.nutcracker.data.service

import com.google.gson.JsonParseException
import com.offlinelabs.nutcracker.data.network.OfflineModeException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** What went wrong with an online food lookup (text search or barcode), as far as the user cares. */
enum class FoodLookupError {
    /** The service answered and has nothing for this query or barcode. */
    NotFound,

    /** The device has no usable internet connection. */
    NoInternet,

    /** Open Food Facts is busy or down: HTTP 429/5xx, a timeout while online, a non-JSON answer. */
    ServiceUnavailable,

    /** "Fully offline" mode is on; the screens show their own notice. */
    OfflineMode,

    Other
}

/** The server answered with a non-success HTTP status. [retryAfterSeconds] is its Retry-After, if any. */
class OpenFoodFactsHttpException(
    val code: Int,
    message: String? = null,
    val retryAfterSeconds: Long? = null
) : IOException(message ?: "Open Food Facts answered HTTP $code")

/** The barcode lookup worked, but Open Food Facts has no such product. */
class ProductNotFoundException(message: String = "Product not found") : Exception(message)

object FoodLookupErrorClassifier {
    /**
     * @param hasInternet whether the device currently has a validated internet connection
     *        (see `NetworkStatus.hasInternet`).
     */
    fun classify(error: Throwable, hasInternet: Boolean): FoodLookupError = when {
        error is OfflineModeException -> FoodLookupError.OfflineMode
        error is ProductNotFoundException -> FoodLookupError.NotFound
        error is OpenFoodFactsHttpException -> classifyHttp(error.code)
        // Without a connection, any network failure is a connection problem, not the server's
        error is IOException && !hasInternet -> FoodLookupError.NoInternet
        error is UnknownHostException -> FoodLookupError.NoInternet
        error is SocketTimeoutException -> FoodLookupError.ServiceUnavailable
        // An HTML error page or a truncated body where JSON was expected
        error is JsonParseException -> FoodLookupError.ServiceUnavailable
        error is IOException -> FoodLookupError.ServiceUnavailable
        else -> FoodLookupError.Other
    }

    fun classifyHttp(code: Int): FoodLookupError = when {
        code == 404 -> FoodLookupError.NotFound
        code == 408 || code == 429 || code in 500..599 -> FoodLookupError.ServiceUnavailable
        else -> FoodLookupError.Other
    }

    /**
     * How long the search waits before its one retry after [error], or null when it shouldn't retry:
     * no internet, offline mode, 404, a timeout (the user already waited long) or a server that asks
     * for more than [MAX_RETRY_AFTER_SECONDS].
     */
    fun retryDelayMillis(error: Throwable, hasInternet: Boolean): Long? = when {
        classify(error, hasInternet) != FoodLookupError.ServiceUnavailable -> null
        // SocketTimeoutException and OkHttp's call timeout
        error is InterruptedIOException -> null
        error is OpenFoodFactsHttpException -> {
            val retryAfter = error.retryAfterSeconds
            when {
                retryAfter == null -> RETRY_DELAY_MILLIS
                retryAfter > MAX_RETRY_AFTER_SECONDS -> null
                else -> retryAfter.coerceAtLeast(1) * 1000
            }
        }
        else -> RETRY_DELAY_MILLIS
    }

    const val RETRY_DELAY_MILLIS = 4_000L
    const val MAX_RETRY_AFTER_SECONDS = 15L
}

/** Pure decisions about how often the food search talks to the server. */
object FoodSearchThrottle {
    const val MIN_QUERY_LENGTH = 3
    const val MAX_PAGES = 4
    /** Products asked for per request. */
    const val PAGE_SIZE = 30
    /** A first page with fewer visible results than this gets the next one without scrolling. */
    const val NEARLY_EMPTY = 5

    /**
     * Whether the server has results after [page]. Goes by the [total] it reports: a page can come
     * back a product short with hundreds left. Without a total, only a full page has a next one.
     */
    fun hasMoreResults(returnedByServer: Int, page: Int, total: Int): Boolean = when {
        returnedByServer <= 0 -> false
        total > 0 -> page * PAGE_SIZE < total
        else -> returnedByServer >= PAGE_SIZE
    }

    /** Whether a submitted search fetches page 2 by itself (at most this one extra page). */
    fun shouldLoadExtraPage(visibleResults: Int, lastPageFull: Boolean, loadedPages: Int): Boolean =
        loadedPages == 1 && visibleResults < NEARLY_EMPTY && canLoadMore(lastPageFull, loadedPages)

    fun isSearchable(query: String): Boolean = query.trim().length >= MIN_QUERY_LENGTH

    /** True when the user has scrolled within [threshold] items of the end of a list of [total]. */
    fun isNearEnd(lastVisibleIndex: Int, total: Int, threshold: Int = 3): Boolean =
        total > 0 && lastVisibleIndex >= total - 1 - threshold

    /** Whether another page may be requested: the last one was full and the page cap isn't reached. */
    fun canLoadMore(lastPageFull: Boolean, loadedPages: Int): Boolean =
        lastPageFull && loadedPages < MAX_PAGES
}

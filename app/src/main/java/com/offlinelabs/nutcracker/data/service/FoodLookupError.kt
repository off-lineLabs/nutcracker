package com.offlinelabs.nutcracker.data.service

import com.google.gson.JsonParseException
import com.offlinelabs.nutcracker.data.network.OfflineModeException
import java.io.IOException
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

    /** Whether the search service should try the request again after [error]. */
    fun isRetryable(error: Throwable): Boolean = when (error) {
        is OfflineModeException, is OpenFoodFactsHttpException, is UnknownHostException -> false
        is IOException -> true
        else -> false
    }
}

/** Pure decisions about how often the food search talks to the server. */
object FoodSearchThrottle {
    const val DEBOUNCE_MS = 800L
    const val MIN_QUERY_LENGTH = 3
    const val MAX_PAGES = 4

    fun isSearchable(query: String): Boolean = query.trim().length >= MIN_QUERY_LENGTH

    /** True when the user has scrolled within [threshold] items of the end of a list of [total]. */
    fun isNearEnd(lastVisibleIndex: Int, total: Int, threshold: Int = 3): Boolean =
        total > 0 && lastVisibleIndex >= total - 1 - threshold

    /** Whether another page may be requested: the last one was full and the page cap isn't reached. */
    fun canLoadMore(lastPageFull: Boolean, loadedPages: Int): Boolean =
        lastPageFull && loadedPages < MAX_PAGES
}

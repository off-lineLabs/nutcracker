package com.offlinelabs.nutcracker.data.service

import com.google.gson.JsonSyntaxException
import com.offlinelabs.nutcracker.data.network.OfflineModeException
import java.io.IOException
import java.io.InterruptedIOException
import org.junit.Assert.assertNull
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodLookupErrorTest {
    private fun c(e: Throwable, internet: Boolean = true) = FoodLookupErrorClassifier.classify(e, internet)

    @Test fun offlineModeIsItsOwnCase() = assertEquals(FoodLookupError.OfflineMode, c(OfflineModeException(), false))

    @Test fun productNotFound() = assertEquals(FoodLookupError.NotFound, c(ProductNotFoundException()))

    @Test fun http404IsNotFound() = assertEquals(FoodLookupError.NotFound, c(OpenFoodFactsHttpException(404)))

    @Test fun rateLimitAndServerErrorsAreUnavailableEvenWhenOnline() {
        for (code in listOf(429, 500, 502, 503, 504, 408)) {
            assertEquals(code.toString(), FoodLookupError.ServiceUnavailable, c(OpenFoodFactsHttpException(code)))
        }
    }

    @Test fun otherClientErrorsAreOther() = assertEquals(FoodLookupError.Other, c(OpenFoodFactsHttpException(400)))

    @Test fun noNetworkMeansNoInternet() {
        assertEquals(FoodLookupError.NoInternet, c(UnknownHostException("x"), true))
        assertEquals(FoodLookupError.NoInternet, c(ConnectException("x"), false))
        assertEquals(FoodLookupError.NoInternet, c(SocketTimeoutException(), false))
    }

    @Test fun httpStatusIsNeverNoInternet() =
        assertEquals(FoodLookupError.ServiceUnavailable, c(OpenFoodFactsHttpException(429), false))

    @Test fun timeoutWhileOnlineIsUnavailable() =
        assertEquals(FoodLookupError.ServiceUnavailable, c(SocketTimeoutException(), true))

    @Test fun htmlBodyIsUnavailable() =
        assertEquals(FoodLookupError.ServiceUnavailable, c(JsonSyntaxException("Expected BEGIN_OBJECT"), true))

    @Test fun otherIoWhileOnlineIsUnavailable() =
        assertEquals(FoodLookupError.ServiceUnavailable, c(IOException("reset"), true))

    @Test fun unknownThrowableIsOther() = assertEquals(FoodLookupError.Other, c(IllegalStateException(), true))

    private fun d(e: Throwable, internet: Boolean = true) = FoodLookupErrorClassifier.retryDelayMillis(e, internet)

    @Test fun busyOrDroppedRetriesAfterFourSeconds() {
        for (e in listOf(
            OpenFoodFactsHttpException(429), OpenFoodFactsHttpException(408), OpenFoodFactsHttpException(503),
            JsonSyntaxException("html"), ConnectException(), IOException("reset")
        )) assertEquals(e.toString(), 4_000L, d(e))
    }

    @Test fun retryAfterIsHonouredUpToFifteenSeconds() {
        assertEquals(15_000L, d(OpenFoodFactsHttpException(503, retryAfterSeconds = 15)))
        assertEquals(1_000L, d(OpenFoodFactsHttpException(503, retryAfterSeconds = 0)))
        assertNull(d(OpenFoodFactsHttpException(429, retryAfterSeconds = 16)))
    }

    @Test fun noRetryOtherwise() {
        assertNull(d(SocketTimeoutException()))
        assertNull(d(InterruptedIOException("timeout")))
        assertNull(d(OfflineModeException()))
        assertNull(d(UnknownHostException()))
        assertNull(d(IOException("reset"), internet = false))
        assertNull(d(ProductNotFoundException()))
        assertNull(d(OpenFoodFactsHttpException(400)))
        assertNull(d(IllegalStateException()))
    }

    @Test fun throttleRules() {
        assertFalse(FoodSearchThrottle.isSearchable("ab"))
        assertFalse(FoodSearchThrottle.isSearchable("  a "))
        assertTrue(FoodSearchThrottle.isSearchable("abc"))
        assertFalse(FoodSearchThrottle.isNearEnd(0, 10))
        assertTrue(FoodSearchThrottle.isNearEnd(7, 10))
        assertFalse(FoodSearchThrottle.isNearEnd(-1, 0))
        assertTrue(FoodSearchThrottle.canLoadMore(true, 1))
        assertFalse(FoodSearchThrottle.canLoadMore(false, 1))
        assertFalse(FoodSearchThrottle.canLoadMore(true, FoodSearchThrottle.MAX_PAGES))
    }
}

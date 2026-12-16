package com.offlinelabs.nutcracker.data.network

import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class NetworkPolicyTest {
    @After
    fun reset() { NetworkPolicy.isOffline = false }

    private class FakeChain(private val req: Request) : Interceptor.Chain {
        var proceeded = false
        override fun request() = req
        override fun proceed(request: Request): Response {
            proceeded = true
            return Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK").build()
        }
        override fun connection() = null
        override fun call() = throw UnsupportedOperationException()
        override fun connectTimeoutMillis() = 0
        override fun withConnectTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
        override fun readTimeoutMillis() = 0
        override fun withReadTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
        override fun writeTimeoutMillis() = 0
        override fun withWriteTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
    }

    @Test
    fun interceptorThrowsWhenOffline() {
        NetworkPolicy.isOffline = true
        val chain = FakeChain(Request.Builder().url("https://world.openfoodfacts.org/").build())
        try {
            OfflineModeOkHttpInterceptor().intercept(chain)
            fail("expected OfflineModeException")
        } catch (e: OfflineModeException) {
            assertFalse(chain.proceeded)
        }
    }

    @Test
    fun interceptorPassesWhenOnline() {
        val chain = FakeChain(Request.Builder().url("https://world.openfoodfacts.org/").build())
        assertEquals(200, OfflineModeOkHttpInterceptor().intercept(chain).code)
        assertTrue(chain.proceeded)
    }

    @Test
    fun requireOnlineFollowsCurrentValue() {
        NetworkPolicy.requireOnline()
        NetworkPolicy.isOffline = true
        try { NetworkPolicy.requireOnline(); fail() } catch (_: OfflineModeException) {}
        NetworkPolicy.isOffline = false
        NetworkPolicy.requireOnline()
    }

    @Test
    fun coilGuardBlocksOnlyRemoteSchemesWhenOffline() {
        val remote = listOf("http://a/b.jpg", "https://a/b.jpg", "HTTPS://a/b.jpg")
        val local = listOf(
            "file:///data/user/0/app/files/x.jpg", "file:///android_asset/thumbs/x.webp",
            "content://media/1", "/data/user/0/app/files/x.jpg", "android.resource://p/1"
        )
        remote.forEach {
            assertTrue(it, NetworkPolicy.shouldBlockImage(it, offline = true))
            assertFalse(it, NetworkPolicy.shouldBlockImage(it, offline = false))
        }
        local.forEach { assertFalse(it, NetworkPolicy.shouldBlockImage(it, offline = true)) }
        assertFalse(NetworkPolicy.shouldBlockImage(null, offline = true))
    }
}

package com.offlinelabs.nutcracker.data.network

import coil.intercept.Interceptor
import coil.request.ErrorResult
import coil.request.ImageResult
import java.io.IOException

/** Thrown instead of any request the app itself would make while "Fully offline" mode is on. */
class OfflineModeException : IOException("Fully offline mode is on")

/**
 * The single switch every network call of the app checks. It's read at call time, so toggling the
 * setting takes effect immediately. Keep it in sync through `SettingsManager.updateOfflineMode`.
 */
object NetworkPolicy {
    @Volatile
    var isOffline: Boolean = false

    /** Throws [OfflineModeException] when offline mode is on. */
    fun requireOnline() {
        if (isOffline) throw OfflineModeException()
    }

    /** True for the schemes that need the internet; files, assets and content URIs don't. */
    fun isRemoteScheme(scheme: String?): Boolean =
        scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)

    /** Whether an image request for [data] (a URL string, Uri...) must be refused. */
    fun shouldBlockImage(data: Any?, offline: Boolean = isOffline): Boolean {
        if (!offline) return false
        val text = when (data) {
            is String -> data
            null -> return false
            else -> data.toString()
        }
        val scheme = text.substringBefore(':', missingDelimiterValue = "")
        return isRemoteScheme(scheme)
    }
}

/** OkHttp interceptor: fails fast with [OfflineModeException] while offline mode is on. */
class OfflineModeOkHttpInterceptor : okhttp3.Interceptor {
    override fun intercept(chain: okhttp3.Interceptor.Chain): okhttp3.Response {
        NetworkPolicy.requireOnline()
        return chain.proceed(chain.request())
    }
}

/** Coil interceptor: http(s) images fail while offline; local files, assets and content URIs load. */
class OfflineModeCoilInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        if (NetworkPolicy.shouldBlockImage(request.data)) {
            return ErrorResult(
                drawable = request.error,
                request = request,
                throwable = OfflineModeException()
            )
        }
        return chain.proceed(request)
    }
}

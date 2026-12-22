package com.surfaceocean.nexttraceroute

import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

private fun apiV4Url(host: String, path: String) = HttpUrl.Builder()
    .scheme("https").host(host).addPathSegment("v4").addPathSegment(path).build()

internal fun apiV4TokenUrl(host: String): String = apiV4Url(host, "api-tokens").toString()

internal sealed interface ApiQuota {
    data object Unknown : ApiQuota
    data object InvalidToken : ApiQuota
    data class Remaining(val value: ULong) : ApiQuota
}

// OkHttp retains the custom token header on HTTPS redirects.
internal class NextTraceApiV4(
    private val settings: ApiV4Settings,
    host: String,
    client: OkHttpClient
) {
    private val endpoint = apiV4Url(host, "ipGeo")
    private val http = client.newBuilder()
        .followRedirects(true)
        .followSslRedirects(false)
        .callTimeout(5, TimeUnit.SECONDS)
        .build()
    private fun request(ip: String): Response {
        if (!settings.enabled || !settings.hasToken) throw IOException("Missing v4 token")
        val url = endpoint.newBuilder()
            .addQueryParameter("ip", ip)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "NextTracerouteAndroid/${BuildConfig.VERSION_NAME}")
            .header("X-NextTrace-Token", settings.token)
            .build()
        return http.newCall(request).execute()
    }

    private fun quota(response: Response): ApiQuota {
        if (response.code == 401 || response.code == 403) return ApiQuota.InvalidToken
        val remaining = response.header("X-NextTrace-Quota-Remaining")?.toULongOrNull()
        return when {
            remaining != null -> ApiQuota.Remaining(remaining)
            response.code == 429 -> ApiQuota.Remaining(0uL)
            else -> ApiQuota.Unknown
        }
    }

    // The status endpoint only exposes has_quota. The official service returns
    // the numeric balance on local-address lookups without billing them.
    fun initialQuota(): ApiQuota = try {
        request("127.0.0.1").use { quota(it) }
    } catch (_: IOException) {
        ApiQuota.Unknown
    }

    fun lookup(ip: String, updateQuota: (ApiQuota) -> Unit): HopGeo? {
        request(ip).use { response ->
            val balance = quota(response)
            if (balance != ApiQuota.Unknown) updateQuota(balance)
            if (!response.isSuccessful) throw IOException("v4 HTTP ${response.code}")
            val source = response.body.source()
            if (source.request(1024L * 1024 + 1)) throw IOException("Oversized v4 response")
            return HopGeo.forQuery(ip, response.body.string())
        }
    }
}

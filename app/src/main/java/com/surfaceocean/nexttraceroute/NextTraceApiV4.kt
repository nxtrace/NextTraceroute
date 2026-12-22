package com.surfaceocean.nexttraceroute

import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

private fun apiV4Url(host: String, path: String) = HttpUrl.Builder()
    .scheme("https").host(host).addPathSegment("v4").addPathSegment(path).build()

internal fun apiV4TokenUrl(host: String): String = apiV4Url(host, "api-tokens").toString()

// One instance per trace. OkHttp retains the custom token header on HTTPS redirects.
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
    private val cache = mutableMapOf<String, HopGeo>()

    fun lookup(ip: String): HopGeo = cache.getOrPut(ip) {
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
        http.newCall(request).execute().use { response ->
            // Never display or log a server error body which may contain the token.
            if (!response.isSuccessful) throw IOException("v4 HTTP ${response.code}")
            val source = response.body.source()
            if (source.request(1024L * 1024 + 1)) throw IOException("Oversized v4 response")
            val json = try {
                JsonParser.parseString(response.body.string())
            } catch (_: JsonParseException) {
                throw IOException("Invalid v4 response")
            }
            if (!json.isJsonObject || json.asJsonObject.has("error") ||
                json.asJsonObject["ip"]?.takeIf { it.isJsonPrimitive }?.asString.isNullOrBlank()
            ) {
                throw IOException("Invalid v4 GeoIP data")
            }
            HopGeo(json.asJsonObject)
        }
    }
}

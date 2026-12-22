/*

NextTraceroute, an Android traceroute app using Nexttrace API
Copyright (C) 2024-2026 surfaceocean
Email: r2qb8uc5@protonmail.com
GitHub: https://github.com/nxtrace/NextTraceroute
This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with this program.  If not, see <https://www.gnu.org/licenses/>.

Disclaimer: The NextTrace API (hosted at nxtrace.org) used by default in this program is not managed by the program's developer.
We do not guarantee the performance, accuracy, or any other aspect of the NextTrace API,
nor do we endorse, approve, or guarantee the results returned by the NextTrace API. Users may customize the API server address themselves.

This project uses the libraries listed below. Detailed information can be found in the LICENSE file of this project.
The "dnsjava" library is licensed under the BSD 3-Clause License.
The "seancfoley/IPAddress" library is licensed under the Apache 2.0 License.
The "square/okhttp" library is licensed under the Apache 2.0 License.
The "gson" library is licensed under the Apache 2.0 License.
The "slf4j-android" library is licensed under the MIT License.
The "androidx" library is licensed under the Apache 2.0 License.
The "Compose Color Picker" library is licensed under the MIT License.

*/

package com.surfaceocean.nexttraceroute


import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.MutableState
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import inet.ipaddr.IPAddress
import inet.ipaddr.IPAddressString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.math.BigInteger
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds

const val MAGIC_NEGATIVE_INT = -114514
const val ERROR_IDENTIFIER = "ERR"
const val MAGIC_UUID = "e3ee9949-bd5f-401c-8a57-395a98ed40ee"

val RESERVED_IPV4_CIDR = mapOf(
    "0.0.0.0/8" to "RFC1122",
    "100.64.0.0/10" to "RFC6598",
    "127.0.0.0/8" to "RFC1122",
    "169.254.0.0/16" to "RFC3927",
    "192.0.0.0/24" to "RFC6890",
    "192.0.2.0/24" to "RFC5737",
    "192.88.99.0/24" to "RFC3068",
    "198.18.0.0/15" to "RFC2544",
    "198.51.100.0/24" to "RFC5737",
    "203.0.113.0/24" to "RFC5737",
    "224.0.0.0/4" to "RFC5771",
    "255.255.255.255/32" to "RFC0919",
    "240.0.0.0/4" to "RFC1112",
    "10.0.0.0/8" to "RFC1918",
    "172.16.0.0/12" to "RFC1918",
    "192.168.0.0/16" to "RFC1918",
    "192.52.193.0/24" to "RFC7450",
    "6.0.0.0/8" to "DoD",
    "7.0.0.0/8" to "DoD",
    "11.0.0.0/8" to "DoD",
    "21.0.0.0/8" to "DoD",
    "22.0.0.0/8" to "DoD",
    "26.0.0.0/8" to "DoD",
    "28.0.0.0/8" to "DoD",
    "29.0.0.0/8" to "DoD",
    "30.0.0.0/8" to "DoD",
    "33.0.0.0/8" to "DoD",
    "55.0.0.0/8" to "DoD",
    "214.0.0.0/8" to "DoD",
    "215.0.0.0/8" to "DoD"

)

val RESERVED_IPV6_CIDR = mapOf(
    "fe80::/10" to "RFC4291",
    "ff00::/8" to "RFC4291",
    "fec0::/10" to "RFC3879",
    "fe00::/9" to "RFC4291",
    "64:ff9b::/96" to "RFC6052",
    "0::/96" to "RFC4291",
    "64:ff9b:1::/48" to "RFC6052",
    "2001:db8::/32" to "RFC3849",
    "2002::/16" to "RFC3056",
    "fc00::/7" to "RFC4193"
)

private val reservedNetworks by lazy {
    (RESERVED_IPV4_CIDR + RESERVED_IPV6_CIDR).map { [cidr, label] ->
        IPAddressString(cidr).toAddress() to label
    }
}

private fun reservedIPFilter(address: IPAddress): String? =
    reservedNetworks.firstOrNull { [network, _] ->
        network.ipVersion == address.ipVersion && network.contains(address)
    }?.second

internal class TracerouteHandler(private val ui: UiStrings) {


    fun testNativePing(
        v4Status: MutableState<Boolean>,
        v6Status: MutableState<Boolean>,
        errorText: MutableState<String>
    ) {
        try {
            val process = Runtime.getRuntime().exec("ping")
            process.waitFor()
        } catch (e: Exception) {
            Log.e("testNativePing", "", e)
            v4Status.value = false
        }
        try {
            val process6 = Runtime.getRuntime().exec("ping6")
            process6.waitFor()

        } catch (e: Exception) {
            Log.e("testNativePing", "", e)
            v6Status.value = false
        }
        if (v4Status.value && v6Status.value) {
            errorText.value = ""
        } else if (v4Status.value) {
            errorText.value = ui[UiText.PingV6Failed]
        } else if (v6Status.value) {
            errorText.value = ui[UiText.PingV4Failed]
        } else {
            errorText.value = ui[UiText.PingBothFailed]
        }

    }

    private fun extractRttValues(inputString: String): String {
        //val regex = """(?i)rtt[^0-9]*(\d+(\.\d+)?)(/(\d+(\.\d+)?))*""".toRegex()
        val regex = "(?i)^.*rtt.*=\\s*(.*)$".toRegex(setOf(RegexOption.MULTILINE))
        val matchResult = regex.find(inputString)
        //var finalResult=""
        return if (matchResult != null) {
            matchResult.groupValues[1].trim()
        } else {
            "*"
        }
    }

    private fun nativeGetHopIPv4(inputText: String): String {
        val linePattern = "(?i).*exceeded.*".toRegex()
        val unreachablePattern = "(?i).*unreachable.*".toRegex()
        val fromPattern = "(?i)from\\s+([\\d.]+)".toRegex()
        //val fromPattern = ("(?i)from\\s+([^\\s]*)\\s").toRegex()
        val lines = inputText.lines().filter { linePattern.containsMatchIn(it) }
        for (line in lines) {
            val match1 = fromPattern.find(line)
            if (match1 != null) {
                return match1.groupValues[1].trim()
            }
        }
        //drop unreachable
        val notUnreachableLines =
            inputText.lines().filter { !unreachablePattern.containsMatchIn(it) }
        for (line in notUnreachableLines) {
            val match2 = fromPattern.find(line)
            if (match2 != null) {
                return match2.groupValues[1].trim()
            }
        }
        return "*"

    }

    private fun nativeGetHopIPv6(inputText: String): String {
        val from = Regex("""(?i)\bfrom\s+(\S+)""")
        var response = "*"
        for (line in inputText.lineSequence()) {
            if (line.contains("unreachable", ignoreCase = true)) continue
            val token = from.find(line)?.groupValues?.get(1)?.substringBefore('%') ?: continue
            // ping6 may add a colon after the sender. It may also be part of the IP.
            val ip = if (literalIp(token) != null) token else token.removeSuffix(":")
            if (literalIp(ip)?.isIPv6 != true) continue
            if (line.contains("exceeded", ignoreCase = true)) return ip
            if (response == "*") response = ip
        }
        return response
    }

    private fun rho(challenge: BigInteger): BigInteger {
        val two = BigInteger.valueOf(2L)
        if (challenge.mod(two) == BigInteger.ZERO) {
            return two
        }

        var x = challenge
        var y = challenge
        val c = BigInteger.ONE
        var g = BigInteger.ONE

        while (g == BigInteger.ONE) {
            x = x.multiply(x).add(c).mod(challenge)
            y = y.multiply(y).add(c).mod(challenge)
            y = y.multiply(y).add(c).mod(challenge)
            g = (x.subtract(y)).abs().gcd(challenge)
        }
        return g
    }

    //Pollard's Rho algorithm
    private fun powHandler(challenge: BigInteger): MutableList<BigInteger> {
        val one = BigInteger.ONE
        if (challenge == one) {
            return mutableListOf()
        }
        val factor = rho(challenge)
        if (factor == challenge) {
            return listOf(challenge).toMutableList()
        }
        return (powHandler(factor) + powHandler(challenge.divide(factor))).sorted().toMutableList()
    }


    private val userAgent =
        "NextTrace v5.1.4/linux/android NextTracerouteAndroid/" + BuildConfig.VERSION_NAME

    private fun client(dns: Dns) = OkHttpClient.Builder()
        .dns(dns)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    private fun apiError(status: Int, message: String): String =
        if (status == 429) ui[UiText.RateLimited]
        else ui.format(UiText.ApiError, message.ifBlank { status.toString() })

    private suspend fun apiToken(
        dns: TraceDns,
        host: String,
        address: String,
        error: MutableState<String>
    ): String? = withContext(Dispatchers.IO) {
        val candidates = dns.resolve(address)
        if (candidates.isEmpty()) return@withContext null
        repeat(4) {
            for (candidate in candidates) {
                val http = client(dns.forHost(host, candidate.hostAddress ?: continue))
                fun send(path: String, body: String? = null): JsonObject? {
                    val request = Request.Builder()
                        .url("https://$host/v3/challenge/$path")
                        .header("User-Agent", userAgent)
                    if (body != null) request.post(body.toRequestBody("application/json".toMediaType()))
                    http.newCall(request.build()).execute().use { response ->
                        val text = response.body.string()
                        if (!response.isSuccessful) {
                            error.value = apiError(response.code, text)
                            return null
                        }
                        error.value = ""
                        return JsonParser.parseString(text).asJsonObject
                    }
                }
                try {
                    val data = send("request_challenge") ?: continue
                    val challenge = data.getAsJsonObject("challenge")
                    val number = challenge["challenge"].asString.toBigInteger()
                    val answer = powHandler(number)
                    if (answer.size != 2) continue
                    val payload = mapOf(
                        "challenge" to mapOf(
                            "request_id" to challenge["request_id"].asString,
                            "challenge" to number.toString()
                        ),
                        "answer" to answer.map { it.toString() },
                        "request_time" to data["request_time"].asString
                    )
                    val token =
                        send("submit_answer", Gson().toJson(payload))?.get("token")?.asString
                    if (!token.isNullOrBlank()) return@withContext token
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("APIPowHandler", "Challenge request failed", e)
                }
            }
            delay(500.milliseconds)
        }
        null
    }

    // The listener never writes to a row. Late or unsolicited messages are ignored
    // by the consumer until the current request receives a matching IP or times out.
    private suspend fun queryV3(
        http: OkHttpClient,
        host: String,
        token: String,
        ips: List<IPAddress>,
        onResult: (IPAddress, HopGeo?) -> Unit
    ) {
        val request = Request.Builder().url("wss://$host/v3/ipGeoWs")
            .header("User-Agent", userAgent)
            .header("Authorization", "Bearer $token").build()
        // Keep the cursor across reconnects. Each socket gets its own reply queue.
        var next = 0
        repeat(5) { attempt ->
            if (next == ips.size) return
            if (attempt > 0) delay(1_000.milliseconds)
            val replies = Channel<String>(Channel.BUFFERED)
            val socket = http.newWebSocket(request, object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    replies.trySend(text)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    replies.close()
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    replies.close()
                }
            })
            try {
                val first = next
                while (next < ips.size) {
                    val address = ips[next]
                    val ip = address.toCanonicalString()
                    if (!socket.send(ip)) break
                    var disconnected = false
                    val result =
                        withTimeoutOrNull((if (next == first) 10_000L else 2_000L).milliseconds) {
                            for (reply in replies) {
                                val geo = HopGeo.forQuery(ip, reply)
                                if (geo != null) return@withTimeoutOrNull geo
                        }
                            disconnected = true
                            null
                    }
                    if (disconnected) break
                    onResult(address, result)
                    next++
                }
            } finally {
                replies.cancel()
                socket.cancel()
            }
        }
    }

    private suspend fun submitMap(
        http: OkHttpClient,
        host: String,
        hops: List<List<Map<String, Any?>>>
    ): String? = withContext(Dispatchers.IO) {
        val payload = mapOf("Hops" to hops, "TraceMapUrl" to "")
        val json = GsonBuilder().serializeNulls().create().toJson(payload)
        val request = Request.Builder().url("https://$host/tracemap/api")
            .header("User-Agent", userAgent)
            .post(json.toRequestBody("application/json".toMediaType())).build()
        try {
            http.newCall(request).execute().use { response ->
                if (response.isSuccessful) validMapUrl(response.body.string()) else null
            }
        } catch (_: IOException) {
            null
        }
    }

    suspend fun trace(
        target: String,
        grid: List<List<List<MutableState<String>>>>,
        count: String,
        timeout: String,
        dns: TraceDns,
        apiHost: String,
        apiAddress: String,
        powHost: String,
        powAddress: String,
        apiV4: ApiV4Settings,
        quota: MutableState<ApiQuota>,
        language: String,
        mapEnabled: Boolean,
        apiError: MutableState<String>,
        context: Context
    ): String? = coroutineScope {
        val destination = checkNotNull(literalIp(target))
        var destinationIndex = grid.size
        val mapHops = sortedMapOf<Int, List<Map<String, Any?>>>()
        val pending = mutableMapOf<IPAddress, MutableList<Int>>()
        var token: Deferred<String?>? = null

        fun record(index: Int, geo: HopGeo?) {
            val row = grid[index]
            row[0][2].value = geo?.asLabel ?: "*"
            row[0][3].value = geo?.whois ?: "*"
            row[1][0].value = geo?.location(language) ?: "*"
            if (geo != null && mapEnabled) {
                mapHops[index] = listOf(geo.mapHop(row[0][1].value, index + 1))
            }
        }

        // All writes to the grid and the per-trace IP index run on the caller's
        // (main) dispatcher. Only the network and native calls run on IO.
        fun publish(index: Int, ip: String) {
            val row = grid[index]
            row[0][0].value = (index + 1).toString()
            val address = literalIp(ip)
            row[0][1].value = if (address == null) "*" else ip
            if (address == null) return

            val local = reservedIPFilter(address)
            if (local != null) {
                record(index, HopGeo(reserved = local))
            } else {
                pending.getOrPut(address) { mutableListOf() }.add(index)
                if (!apiV4.enabled && token == null) {
                    token = async { apiToken(dns, powHost, powAddress, apiError) }
                }
            }
            launch {
                row[2][0].value = dns.reverse(ip)
            }
            launch {
                row[2][1].value = withContext(Dispatchers.IO) {
                    extractRttValues(nativePingHandler(ip, count, "", timeout))
                }
            }
        }

        grid.indices.map { index ->
            launch {
                val reply = withContext(Dispatchers.IO) {
                    val output = nativePingHandler(target, count, (index + 1).toString(), timeout)
                    if (destination.isIPv6) nativeGetHopIPv6(output) else nativeGetHopIPv4(output)
                }
                if (literalIp(reply) == destination) {
                    destinationIndex = minOf(destinationIndex, index)
                } else {
                    publish(index, reply)
                }
            }
        }.joinAll()
        if (destinationIndex in grid.indices) publish(destinationIndex, target)

        // One lookup per distinct address, even if the same router occurs at several TTLs.
        val addresses = pending.keys.sortedBy { pending.getValue(it).min() }
        val localCount = mapHops.size
        fun complete(address: IPAddress, geo: HopGeo?) {
            pending.remove(address)?.forEach { record(it, geo) }
        }
        if (addresses.isEmpty()) return@coroutineScope null
        val http = client(dns.forHost(apiHost, apiAddress))
        if (apiV4.enabled) {
            val api = NextTraceApiV4(apiV4, apiHost, http)
            var unavailable = !apiV4.hasToken
            for (address in addresses) {
                if (unavailable) break
                try {
                    val geo = withContext(Dispatchers.IO) {
                        api.lookup(address.toCanonicalString()) { quota.value = it }
                    }
                    complete(address, geo)
                } catch (_: IOException) {
                    unavailable = true
                }
            }
            if (unavailable) {
                val message = ui.format(UiText.ApiV4Unavailable, ui[UiText.GetApiV4Token])
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        } else {
            token?.await()?.let { queryV3(http, apiHost, it, addresses, ::complete) }
        }
        pending.keys.toList().forEach { complete(it, null) }

        if (!mapEnabled || mapHops.size == localCount) {
            return@coroutineScope null
        }
        val hops = mapHops.values.distinctBy { it.first()["Address"] }
        submitMap(http, apiHost, hops)
    }

    private fun nativePingHandler(ip: String, count: String, ttl: String, timeout: String): String {

        try {
            var command: String
            val address = literalIp(ip) ?: return ERROR_IDENTIFIER
            if (address.isIPv4) {
                command = "ping -n -c $count -W $timeout -t $ttl $ip"
                if (ttl == "") {
                    command = "ping -n -c $count -W $timeout $ip"
                }
            } else if (address.isIPv6) {
                command = "ping6 -n -c $count -W $timeout -t $ttl $ip"
                if (ttl == "") {
                    command = "ping6 -n -c $count -W $timeout $ip"
                }
            } else {
                return ERROR_IDENTIFIER
            }
            val process = Runtime.getRuntime().exec(command)
            process.waitFor()
            val stdReader = BufferedReader(InputStreamReader(process.inputStream))
            val errReader = BufferedReader(InputStreamReader(process.errorStream))
            val stdOutput = StringBuilder()
            val errOutput = StringBuilder()

            var lineStd: String?
            while (stdReader.readLine().also { lineStd = it } != null) {
                stdOutput.append(lineStd + "\n")
            }
            var lineErr: String?
            while (errReader.readLine().also { lineErr = it } != null) {
                errOutput.append(lineErr + "\n")
            }
            stdOutput.append(errOutput)

            return stdOutput.toString()
        } catch (e: Exception) {
            Log.e("nativePingHandler", "", e)
            return ERROR_IDENTIFIER
        }


    }
}

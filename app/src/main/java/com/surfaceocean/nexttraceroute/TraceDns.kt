package com.surfaceocean.nexttraceroute

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.ByteString.Companion.toByteString
import org.xbill.DNS.AAAARecord
import org.xbill.DNS.ARecord
import org.xbill.DNS.CNAMERecord
import org.xbill.DNS.DClass
import org.xbill.DNS.Flags
import org.xbill.DNS.Message
import org.xbill.DNS.Name
import org.xbill.DNS.PTRRecord
import org.xbill.DNS.Rcode
import org.xbill.DNS.Record
import org.xbill.DNS.ReverseMap
import org.xbill.DNS.Section
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.Type
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

internal const val SYSTEM_DNS = "system"

internal fun dohEndpoint(value: String) =
    webEndpoint(value)?.takeIf { it.isHttps && it.fragment == null }

// An immutable snapshot of the resolver selected for the current run.
internal class TraceDns(
    private val mode: String,
    private val server: String,
    private val dohUrl: String
) : Dns {
    // OkHttp also calls this for redirects. Do not apply an API override to other hosts.
    fun forHost(host: String, address: String) = Dns { requested ->
        lookup(if (requested.trimEnd('.').equals(host.trimEnd('.'), true)) address else requested)
    }

    override fun lookup(hostname: String): List<InetAddress> =
        runBlocking { resolve(hostname) }.ifEmpty { throw UnknownHostException(hostname) }

    suspend fun resolve(host: String): List<InetAddress> {
        literalIp(host)?.let { return listOf(it.toInetAddress()) }
        val ascii = asciiDomain(host) ?: return emptyList()
        if (mode == SYSTEM_DNS) {
            return withContext(Dispatchers.IO) {
                try {
                    InetAddress.getAllByName(ascii).distinct()
                } catch (_: UnknownHostException) {
                    emptyList()
                }
            }
        }
        return coroutineScope {
            val v4 = async(Dispatchers.IO) { addresses(ascii, Type.A) }
            val v6 = async(Dispatchers.IO) { addresses(ascii, Type.AAAA) }
            (v4.await() + v6.await()).distinct()
        }
    }

    suspend fun reverse(ip: String): String = withContext(Dispatchers.IO) {
        val address = literalIp(ip)?.toInetAddress() ?: return@withContext "*"
        if (mode == SYSTEM_DNS) {
            address.canonicalHostName.takeUnless { sameIp(it, ip) } ?: "*"
        } else {
            val ptr = records(ReverseMap.fromAddress(address), Type.PTR).firstOrNull() as? PTRRecord
            ptr?.target?.toString() ?: "*"
        }
    }

    private fun addresses(host: String, type: Int): List<InetAddress> =
        records(Name.fromString(host, Name.root), type).mapNotNull {
            when (it) {
                is ARecord -> it.address
                is AAAARecord -> it.address
                else -> null
            }
        }

    // Follow only aliases rooted at the question. Reuse records in the current answer
    // before issuing another request, including for reverse DNS.
    private fun records(start: Name, type: Int): List<Record> {
        var owner = start
        var answer = emptyList<Record>()
        val visited = mutableSetOf<Name>()
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6)
        try {
            while (visited.size < 16 && visited.add(owner) && System.nanoTime() < deadline) {
                if (answer.none { it.name == owner && (it.type == type || it.type == Type.CNAME) }) {
                    val question = Record.newRecord(owner, type, DClass.IN)
                    val request = Message.newQuery(question)
                    val response =
                        if (mode == "doh") httpsQuery(request) else resolver.send(request)
                    if (!response.header.getFlag(Flags.QR.toInt()) || response.header.id != request.header.id ||
                        response.question != question || response.rcode != Rcode.NOERROR
                    ) break
                    answer = response.getSection(Section.ANSWER)
                }
                val matching = answer.filter { it.name == owner && it.dClass == DClass.IN }
                val result = matching.filter { it.type == type }
                if (result.isNotEmpty()) return result
                owner = matching.filterIsInstance<CNAMERecord>().firstOrNull()?.target ?: break
            }
        } catch (_: IOException) {
            // A failed address family must not discard usable answers from the other.
        }
        return emptyList()
    }

    private val resolver by lazy {
        val address = literalIp(server)?.toInetAddress() ?: throw UnknownHostException(server)
        SimpleResolver(address).apply {
            tcp = mode == "tcp"
            @Suppress("DEPRECATION")
            setTimeout(3)
        }
    }

    private fun httpsQuery(query: Message): Message {
        val endpoint = dohEndpoint(dohUrl) ?: throw IOException("Invalid DoH endpoint")
        val encoded = query.toWire().toByteString().base64Url().trimEnd('=')
        val url = endpoint.newBuilder().setQueryParameter("dns", encoded).build()
        val request = Request.Builder().url(url).header("Accept", "application/dns-message").build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("DoH HTTP ${response.code}")
            val source = response.body.source()
            if (source.request(65536L)) throw IOException("Oversized DNS response")
            Message(source.readByteArray())
        }
    }

    private companion object {
        // The endpoint's own hostname must be bootstrapped without recursively using DoH.
        val http by lazy {
            OkHttpClient.Builder().callTimeout(3, TimeUnit.SECONDS)
                .followSslRedirects(false).build()
        }
    }
}

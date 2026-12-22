package com.surfaceocean.nexttraceroute

import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.util.Locale

// Both the v3 WebSocket and v4 HTTP API return the same GeoIP fields.
internal class HopGeo(
    private val data: JsonObject = JsonObject(),
    private val reserved: String = ""
) {
    companion object {
        fun forQuery(ip: String, response: String): HopGeo? {
            val json = try {
                JsonParser.parseString(response)
            } catch (_: JsonParseException) {
                return null
            }
            if (!json.isJsonObject || json.asJsonObject.has("error")) return null
            val data = json.asJsonObject
            val reply = data.get("ip") ?: return null
            if (!reply.isJsonPrimitive || !reply.asJsonPrimitive.isString || !sameIp(
                    ip,
                    reply.asString
                )
            ) {
                return null
            }
            return HopGeo(data)
        }
    }

    private fun field(key: String) = data[key]?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

    private fun coordinate(key: String): Number =
        field(key).toDoubleOrNull()?.takeIf { it.isFinite() && it != 0.0 } ?: 0

    val asLabel =
        reserved.ifEmpty { field("asnumber").takeIf { it.isNotEmpty() }?.let { "AS$it" } ?: "*" }
    val whois = field("whois").ifBlank { "*" }

    fun location(language: String): String {
        if (reserved.isNotEmpty()) return reserved
        val chinese =
            language == "zh" || (language == "Default" && Locale.getDefault().language == "zh")
        val suffix = if (chinese) "" else "_en"
        return listOf(
            field("country$suffix"), field("prov$suffix"), field("city$suffix"),
            field("domain").ifBlank { field("owner") }
        ).filter { it.isNotBlank() }.joinToString(" ").ifEmpty { "*" }
    }

    fun mapHop(ip: String, ttl: Int): MutableMap<String, Any?> = mutableMapOf(
        "Success" to true,
        "Address" to mapOf("IP" to ip, "zone" to ""),
        "Hostname" to "",
        "TTL" to ttl,
        "Error" to null,
        "Geo" to mapOf(
            "ip" to "",
            "asnumber" to reserved.ifEmpty { field("asnumber") },
            "country" to field("country"),
            "country_en" to field("country_en"),
            "prov" to field("prov"),
            "prov_en" to field("prov_en"),
            "city" to field("city"),
            "city_en" to field("city_en"),
            "district" to "",
            "owner" to field("owner"),
            "isp" to field("isp"),
            "domain" to field("domain"),
            "whois" to reserved.ifEmpty { field("whois") },
            "lat" to coordinate("lat"),
            "lng" to coordinate("lng"),
            "prefix" to "",
            "router" to emptyMap<String, Any>(),
            "source" to ""
        ),
        "Lang" to "cn",
        "MPLS" to null
    )
}

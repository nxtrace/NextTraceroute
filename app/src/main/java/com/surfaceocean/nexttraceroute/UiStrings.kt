package com.surfaceocean.nexttraceroute

import android.content.res.AssetManager
import android.content.res.Resources
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.ConfigurationCompat
import org.json.JSONObject
import java.util.IllegalFormatException
import java.util.Locale

internal enum class UiLanguage(val tag: String, val label: UiText) {
    Simplified("zh-Hans", UiText.SimplifiedChinese),
    Traditional("zh-Hant", UiText.TraditionalChinese),
    English("en", UiText.English);

    companion object {
        fun resolve(
            savedTag: Any? = null,
            systemLocale: Locale? = ConfigurationCompat.getLocales(Resources.getSystem().configuration)[0]
        ): UiLanguage {
            entries.firstOrNull { it.tag == savedTag }?.let { return it }
            if (systemLocale?.language != "zh") return English
            return when (systemLocale.script) {
                "Hant" -> Traditional
                "Hans" -> Simplified
                else -> when (systemLocale.country) {
                    "TW", "HK", "MO" -> Traditional
                    else -> Simplified
                }
            }
        }
    }
}

private fun loadTranslations(assets: AssetManager, language: UiLanguage): Map<UiText, String> {
    return try {
        val json = assets.open("i18n/${language.tag}.json").bufferedReader().use { it.readText() }
        val translations = JSONObject(json)
        buildMap {
            for (key in UiText.entries) {
                val value = translations.opt(key.name) as? String
                if (!value.isNullOrBlank()) put(key, value)
            }
        }
    } catch (e: Exception) {
        Log.w("UiStrings", "Could not load ${language.tag}", e)
        emptyMap()
    }
}

@Composable
internal fun rememberUiStrings(language: UiLanguage): UiStrings {
    val assets = LocalContext.current.assets
    val english = remember(assets) { loadTranslations(assets, UiLanguage.English) }
    return remember(assets, language) {
        val translations =
            if (language == UiLanguage.English) english else loadTranslations(assets, language)
        UiStrings(english, translations)
    }
}

internal class UiStrings(
    private val english: Map<UiText, String>,
    private val translations: Map<UiText, String>
) {
    // Keep the label readable even if the bundled English entry is unavailable.
    private fun emergencyLabel(key: UiText) = key.name.replace(Regex("([a-z])([A-Z])"), "$1 $2")

    operator fun get(key: UiText): String =
        translations[key] ?: english[key] ?: emergencyLabel(key)

    private fun String.render(vararg args: String): String? {
        return try {
            format(Locale.ROOT, *args)
        } catch (_: IllegalFormatException) {
            null
        }
    }

    fun format(key: UiText, vararg args: String): String =
        translations[key]?.render(*args) ?: english[key]?.render(*args) ?: emergencyLabel(key)

    fun traceResult(ip: String, domain: String, hops: String): String {
        val header = format(UiText.TraceHeader, ip, domain)
        // Older records included the English header. New records only store the hop data.
        val oldHeader = english[UiText.TraceHeader]?.render(ip, domain).orEmpty()
        val body = hops.removePrefix(oldHeader).trimStart('\n', '\r')
        return if (body.isEmpty()) header else "$header\n$body"
    }
}

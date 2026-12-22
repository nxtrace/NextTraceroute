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
import android.util.AtomicFile
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.util.writeBytes
import com.godaddy.android.colorpicker.ClassicColorPicker
import com.godaddy.android.colorpicker.HsvColor
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.IOException
import kotlin.math.roundToInt

internal const val DEFAULT_API_HOST = "api.nxtrace.org"

internal const val CUSTOM_DOH = "custom"
private val dohPresets = listOf(
    "https://1.1.1.1/dns-query",
    "https://[2606:4700:4700::1111]/dns-query",
    "https://8.8.8.8/dns-query",
    "https://[2001:4860:4860::8888]/dns-query",
    "https://223.5.5.5/dns-query",
    "https://doh.pub/dns-query",
    "https://dns.cloudflare.com/dns-query",
    "https://dns.adguard-dns.com/dns-query",
    "https://doh.opendns.com/dns-query",
    "https://dns.google/dns-query",
    "https://ordns.he.net/dns-query",
    "https://dns.quad9.net/dns-query"
)

internal data class DohSettings(
    val selected: String = dohPresets.first(),
    val custom: String = ""
) {
    val url get() = if (selected == CUSTOM_DOH) custom else selected

    companion object {
        fun from(settings: Map<String, Any>): DohSettings {
            val endpoint = settings["currentDOHServer"] as? String ?: dohPresets.first()
            val custom = settings["customDOHServer"] as? String ?: ""
            return if (endpoint !in dohPresets || settings["useCustomDoH"] == true) {
                DohSettings(CUSTOM_DOH, endpoint)
            } else DohSettings(endpoint, custom)
        }
    }
}

// Separate from the short-lived v3 token that is cleared on every trace.
internal class ApiV4Settings(val enabled: Boolean = false, token: String = DEFAULT_TOKEN) {
    val token = token.trim().ifEmpty { DEFAULT_TOKEN }
    val hasToken = this.token != DEFAULT_TOKEN && this.token.all { it in '!'..'~' }

    fun toMap(): Map<String, Any> = mapOf(
        "isApiV4Enabled" to enabled,
        "apiV4Token" to token
    )

    companion object {
        private const val DEFAULT_TOKEN = "ModifyMe"

        fun from(settings: Map<String, Any>) = ApiV4Settings(
            enabled = settings["isApiV4Enabled"] as? Boolean ?: false,
            token = settings["apiV4Token"] as? String ?: DEFAULT_TOKEN
        )
    }
}

private fun Context.settingsFile() = AtomicFile(filesDir.resolve("settings.json"))

private fun Context.saveSettings(settings: Map<String, Any>) {
    settingsFile().writeBytes(Gson().toJson(settings).toByteArray())
}

internal fun Context.readSettings(): Map<String, Any> {
    val file = settingsFile()
    val settings = if (file.baseFile.exists()) {
        val type = object : TypeToken<Map<String, Any>>() {}.type
        file.openRead().bufferedReader().use { Gson().fromJson<Map<String, Any>>(it, type) }
            .orEmpty()
    } else {
        emptyMap()
    }
    // Initialize new installs and upgrade existing files without resetting unrelated settings.
    val initialized =
        mapOf("currentDNSMode" to SYSTEM_DNS) + settings + ApiV4Settings.from(settings).toMap()
    if (initialized != settings) {
        try {
            saveSettings(initialized)
        } catch (e: IOException) {
            Log.w("readSettingsHandler", "Could not initialize API v4 settings", e)
        }
    }
    return initialized
}

private enum class ColorOption(
    val settingsKey: String,
    val label: UiText,
    val dark: Color,
    val light: Color
) {
    Border("borderColor", UiText.BorderColor, Color.DarkGray, Color(0xFF334F77)),
    DisabledContent(
        "disabledContentColor",
        UiText.DisabledContentColor,
        Color.DarkGray,
        Color(0x61FFFFFF)
    ),
    Background("backgroundColor", UiText.BackgroundColor, Color.Black, Color(0xFF012456)),
    Text("genericTextColor", UiText.GenericTextColor, Color.White, Color.White),
    NavigationIcon("navigationIconColor", UiText.NavigationIconColor, Color.White, Color.White),
    ButtonEnabled(
        "buttonEnabledColor",
        UiText.ButtonEnabledColor,
        Color(0xFF00F6FF),
        Color(0xFFFF9900)
    ),
    ButtonDisabled(
        "buttonDisabledColor",
        UiText.ButtonDisabledColor,
        Color.Gray,
        Color(0x1EFF9900)
    ),
    ButtonText("buttonTextColor", UiText.ButtonTextColor, Color.Black, Color.White),
    ResultSN("resultSNColor", UiText.ResultSnColor, Color.Yellow, Color.Yellow),
    ResultAS("resultASColor", UiText.ResultAsColor, Color.Green, Color.Green),
    ResultPing("resultPingColor", UiText.ResultPingColor, Color(0xFF00FFFF), Color(0xFF00FFFF))
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    textColor: Color,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = textColor)
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.padding(start = 12.dp),
            colors = CheckboxDefaults.colors(
                checkedColor = Color.Green,
                uncheckedColor = Color.Gray,
                checkmarkColor = Color.White
            )
        )
    }
}

@Composable
private fun <T> ChoiceRow(
    label: String,
    options: Map<T, String>,
    selected: T,
    textColor: Color,
    backgroundColor: Color,
    onSelect: (T) -> Unit
) {
    val expanded = remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 1.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = textColor)
        Spacer(Modifier.width(12.dp))
        Box {
            TextButton(
                onClick = { expanded.value = true },
                border = BorderStroke(2.dp, textColor),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(options.getValue(selected), color = textColor)
            }
            DropdownMenu(
                modifier = Modifier.background(backgroundColor),
                expanded = expanded.value,
                onDismissRequest = { expanded.value = false }
            ) {
                options.forEach { [value, name] ->
                    DropdownMenuItem(
                        text = { Text(name, color = textColor) },
                        onClick = {
                            expanded.value = false
                            onSelect(value)
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsColumn(
    modifier: Modifier = Modifier, context: Context,
    currentPage: MutableState<String>,
    uiLanguage: MutableState<UiLanguage>,
    currentLanguage: MutableState<String>, isTraceMapEnabled: MutableState<Boolean>,
    maxTraceTTL: MutableIntState, traceTimeout: MutableState<String>,
    traceCount: MutableState<String>, currentDNSMode: MutableState<String>,
    tracerouteDNSServer: MutableState<String>, currentDOHServer: MutableState<DohSettings>,
    apiHostNamePOW: MutableState<String>, apiDNSNamePOW: MutableState<String>,
    apiHostName: MutableState<String>, apiDNSName: MutableState<String>,
    apiV4: MutableState<ApiV4Settings>,
    borderColor: MutableState<Color>,
    disabledContentColor: MutableState<Color>,
    backgroundColor: MutableState<Color>,
    genericTextColor: MutableState<Color>,
    navigationIconColor: MutableState<Color>,
    buttonEnabledColor: MutableState<Color>,
    buttonDisabledColor: MutableState<Color>,
    buttonTextColor: MutableState<Color>,
    resultSNColor: MutableState<Color>,
    resultASColor: MutableState<Color>,
    resultPingColor: MutableState<Color>

) {
    val keyboardController = LocalSoftwareKeyboardController.current
    // Preview the selected language here. Only Save applies it to the rest of the app.
    val selectedUiLanguage = remember(uiLanguage.value) { mutableStateOf(uiLanguage.value) }
    val ui = rememberUiStrings(selectedUiLanguage.value)
    val scrollState = rememberScrollState()
    val apiLanguages = mapOf(
        "Default" to ui[UiText.ApiDefault],
        "zh" to ui[UiText.ApiChinese],
        "en" to ui[UiText.ApiEnglish]
    )
    val selectedApiLanguage = remember(currentLanguage.value) {
        mutableStateOf(currentLanguage.value.takeIf { it in apiLanguages } ?: "Default")
    }
    val enableTraceMapCheckedState = remember { mutableStateOf(true) }
    var enableApiV4 by remember { mutableStateOf(apiV4.value.enabled) }
    var apiV4Token by remember { mutableStateOf(apiV4.value.token) }
    val maxHopSliderValue = remember { mutableFloatStateOf(30f) }
    val maxTimeoutSliderValue = remember { mutableFloatStateOf(1f) }
    val maxPacketCountSliderValue = remember { mutableFloatStateOf(5f) }
    val dnsModes = mapOf(
        SYSTEM_DNS to ui[UiText.SystemDns],
        "udp" to ui[UiText.Udp], "tcp" to ui[UiText.Tcp], "doh" to ui[UiText.Doh]
    )
    val selectedDnsMode = remember(currentDNSMode.value) {
        mutableStateOf(currentDNSMode.value.takeIf { it in dnsModes } ?: SYSTEM_DNS)
    }
    val dnsServerText = remember { mutableStateOf("") }
    val dohOptions = dohPresets.associateWith { it } + (CUSTOM_DOH to ui[UiText.CustomDoh])
    var doh by remember { mutableStateOf(currentDOHServer.value) }
    val powHostNameText = remember { mutableStateOf("") }
    val powDNSNameText = remember { mutableStateOf("") }
    val apiHostNameText = remember { mutableStateOf(apiHostName.value) }
    val apiDNSNameText = remember { mutableStateOf(apiDNSName.value) }

    // Only publish the draft palette after the settings file has been written.
    val savedColors = mapOf(
        ColorOption.Border to borderColor,
        ColorOption.DisabledContent to disabledContentColor,
        ColorOption.Background to backgroundColor,
        ColorOption.Text to genericTextColor,
        ColorOption.NavigationIcon to navigationIconColor,
        ColorOption.ButtonEnabled to buttonEnabledColor,
        ColorOption.ButtonDisabled to buttonDisabledColor,
        ColorOption.ButtonText to buttonTextColor,
        ColorOption.ResultSN to resultSNColor,
        ColorOption.ResultAS to resultASColor,
        ColorOption.ResultPing to resultPingColor
    )
    var palette by remember { mutableStateOf(savedColors.mapValues { [_, state] -> state.value }) }
    val previewBackground = palette.getValue(ColorOption.Background)
    val previewText = palette.getValue(ColorOption.Text)
    val previewBorder = palette.getValue(ColorOption.Border)
    val buttonColors = ButtonDefaults.buttonColors(
        containerColor = palette.getValue(ColorOption.ButtonEnabled),
        contentColor = palette.getValue(ColorOption.ButtonText),
        disabledContainerColor = palette.getValue(ColorOption.ButtonDisabled),
        disabledContentColor = palette.getValue(ColorOption.DisabledContent)
    )
    val fieldColors = TextFieldDefaults.colors(
        unfocusedContainerColor = previewBackground,
        focusedContainerColor = previewBackground,
        focusedTextColor = previewText,
        unfocusedTextColor = previewText
    )
    var selectedColor by remember { mutableStateOf(ColorOption.Border) }
    var colorPickerExpanded by remember { mutableStateOf(false) }
    var colorListExpanded by remember { mutableStateOf(false) }
    val swatchColor = palette.getValue(selectedColor)

    LaunchedEffect(Unit) {
        enableTraceMapCheckedState.value = isTraceMapEnabled.value
        maxHopSliderValue.floatValue = maxTraceTTL.intValue.toFloat()
        maxTimeoutSliderValue.floatValue = traceTimeout.value.toFloat()
        maxPacketCountSliderValue.floatValue = traceCount.value.toFloat()
        dnsServerText.value = tracerouteDNSServer.value
        powHostNameText.value = apiHostNamePOW.value
        powDNSNameText.value = apiDNSNamePOW.value
    }
    BackHandler {
        currentPage.value = "main"
    }

    if (colorPickerExpanded) {
        var pickedColor by remember { mutableStateOf(swatchColor) }
        AlertDialog(
            onDismissRequest = { colorPickerExpanded = false },
            containerColor = previewBackground,
            titleContentColor = previewText,
            title = { Text(ui[selectedColor.label]) },
            text = {
                ClassicColorPicker(
                    modifier = modifier,
                    color = HsvColor.from(color = pickedColor),
                    showAlphaBar = true,
                    onColorChanged = { pickedColor = it.toColor() }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        palette = palette + (selectedColor to pickedColor)
                        colorPickerExpanded = false
                    },
                    colors = buttonColors
                ) {
                    Text(ui[UiText.Ok])
                }
            },
            dismissButton = {
                Button(
                    onClick = { colorPickerExpanded = false },
                    colors = buttonColors
                ) {
                    Text(ui[UiText.Cancel])
                }
            }
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(previewBackground)
            .border(1.dp, previewBorder)
            .padding(bottom = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { currentPage.value = "main" }) {
            Icon(
                Icons.Filled.Home,
                contentDescription = ui[UiText.Home],
                tint = palette.getValue(ColorOption.NavigationIcon)
            )
        }
        Button(
            modifier = Modifier.alignByBaseline(),
            onClick = {
                val errors = mutableListOf<String>()
                val mode = selectedDnsMode.value
                val server = dnsServerText.value.trim()
                if (mode in listOf("udp", "tcp") && literalIp(server) == null) {
                    errors += ui[UiText.InvalidDnsServer]
                }
                if (mode == "doh" && dohEndpoint(doh.url) == null) {
                    errors += ui[UiText.InvalidDoh]
                }
                fun endpoint(value: String): String? =
                    if (literalIp(value) != null) value else asciiDomain(value)

                val powHost = asciiDomain(powHostNameText.value).orEmpty()
                val powDns = endpoint(powDNSNameText.value).orEmpty()
                val apiHost = asciiDomain(apiHostNameText.value).orEmpty()
                val apiDns = endpoint(apiDNSNameText.value).orEmpty()
                if (powHost.isEmpty()) errors += ui[UiText.InvalidPowHost]
                if (powDns.isEmpty()) errors += ui[UiText.InvalidPowDns]
                if (apiHost.isEmpty()) errors += ui[UiText.InvalidApiHost]
                if (apiDns.isEmpty()) errors += ui[UiText.InvalidApiDns]

                if (errors.isNotEmpty()) {
                    Toast.makeText(context, errors.joinToString("\n"), Toast.LENGTH_LONG).show()
                } else {
                    val v4 = ApiV4Settings(enableApiV4, apiV4Token)
                    val dnsIp = server.takeIf { literalIp(it) != null } ?: tracerouteDNSServer.value
                    val savedDoh = if (dohEndpoint(doh.url) != null) doh else currentDOHServer.value
                    val savingSettingsMap = mapOf(
                        "uiLanguage" to selectedUiLanguage.value.tag,
                        "currentLanguage" to selectedApiLanguage.value,
                        "isTraceMapEnabled" to enableTraceMapCheckedState.value,
                        "maxTraceTTL" to maxHopSliderValue.floatValue.toInt().toString(),
                        "traceTimeout" to maxTimeoutSliderValue.floatValue.toInt().toString(),
                        "traceCount" to maxPacketCountSliderValue.floatValue.toInt().toString(),
                        "currentDNSMode" to mode,
                        "tracerouteDNSServer" to dnsIp,
                        "currentDOHServer" to savedDoh.url,
                        "customDOHServer" to savedDoh.custom,
                        "useCustomDoH" to (savedDoh.selected == CUSTOM_DOH),
                        "apiHostNamePOW" to powHost,
                        "apiDNSNamePOW" to powDns,
                        "apiHostName" to apiHost,
                        "apiDNSName" to apiDns
                    ) + v4.toMap() + palette.map { [option, color] -> option.settingsKey to color.toArgb() }
                    try {
                        context.saveSettings(savingSettingsMap)
                        isTraceMapEnabled.value = enableTraceMapCheckedState.value
                        maxTraceTTL.intValue = maxHopSliderValue.floatValue.toInt()
                        traceTimeout.value = maxTimeoutSliderValue.floatValue.toInt().toString()
                        traceCount.value = maxPacketCountSliderValue.floatValue.toInt().toString()
                        currentDNSMode.value = mode
                        tracerouteDNSServer.value = dnsIp
                        currentDOHServer.value = savedDoh
                        apiHostNamePOW.value = powHost
                        apiDNSNamePOW.value = powDns
                        apiHostName.value = apiHost
                        apiDNSName.value = apiDns
                        apiV4.value = v4
                        apiV4Token = v4.token
                        savedColors.forEach { [option, state] ->
                            state.value = palette.getValue(option)
                        }
                        uiLanguage.value = selectedUiLanguage.value
                        currentLanguage.value = selectedApiLanguage.value
                        val message = if (v4.enabled && !v4.hasToken) {
                            ui.format(UiText.ApiV4Unavailable, ui[UiText.GetApiV4Token])
                        } else ui[UiText.Saved]
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    } catch (e: Exception) {
                        Log.e("SettingSaveHandler", "Failed to save settings", e)
                        Toast.makeText(context, ui[UiText.SaveFailed], Toast.LENGTH_LONG).show()
                    }
                }
            },
            colors = buttonColors
        ) {
            Text(ui[UiText.Save])
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(previewBackground)
            .padding(top = 8.dp)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CheckRow(ui[UiText.EnableApiV4], enableApiV4, previewText) { enableApiV4 = it }
        TextField(
            modifier = Modifier.fillMaxWidth(),
            label = { Text(ui[UiText.ApiV4Token], color = previewText) },
            supportingText = {
                Text(ui.format(UiText.ApiV4TokenHint, apiHostNameText.value), color = previewText)
            },
            value = apiV4Token,
            onValueChange = { apiV4Token = it.trim() },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
            colors = fieldColors
        )
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
        ChoiceRow(
            label = ui[UiText.UiLanguage],
            options = UiLanguage.entries.associateWith { ui[it.label] },
            selected = selectedUiLanguage.value,
            textColor = previewText,
            backgroundColor = previewBackground
        ) { selectedUiLanguage.value = it }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
        ChoiceRow(
            label = ui[UiText.ApiLanguage],
            options = apiLanguages,
            selected = selectedApiLanguage.value,
            textColor = previewText,
            backgroundColor = previewBackground
        ) { selectedApiLanguage.value = it }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
        CheckRow(ui[UiText.EnableTraceMap], enableTraceMapCheckedState.value, previewText) {
            enableTraceMapCheckedState.value = it
        }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 1.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                ui.format(UiText.Ttl, maxHopSliderValue.floatValue.toInt().toString()),
                color = previewText
            )
            Slider(
                value = maxHopSliderValue.floatValue,
                onValueChange = { newValue: Float ->
                    maxHopSliderValue.floatValue = newValue.roundToInt().toFloat()
                },
                valueRange = 1f..255f,
                steps = 254
            )

        }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 1.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                ui.format(UiText.Timeout, maxTimeoutSliderValue.floatValue.toInt().toString()),
                color = previewText
            )
            Slider(
                value = maxTimeoutSliderValue.floatValue,
                onValueChange = { newValue: Float ->
                    maxTimeoutSliderValue.floatValue = newValue.roundToInt().toFloat()
                },
                valueRange = 1f..10f,
                steps = 10
            )

        }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 1.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                ui.format(
                    UiText.PacketCount,
                    maxPacketCountSliderValue.floatValue.toInt().toString()
                ),
                color = previewText
            )
            Slider(
                value = maxPacketCountSliderValue.floatValue,
                onValueChange = { newValue: Float ->
                    maxPacketCountSliderValue.floatValue = newValue.roundToInt().toFloat()
                },
                valueRange = 1f..10f,
                steps = 10
            )

        }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
        ChoiceRow(
            label = ui[UiText.DnsMode],
            options = dnsModes,
            selected = selectedDnsMode.value,
            textColor = previewText,
            backgroundColor = previewBackground
        ) { selectedDnsMode.value = it }
        if (selectedDnsMode.value == "udp" || selectedDnsMode.value == "tcp") {
            HorizontalDivider(color = previewBorder, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 1.dp),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(ui[UiText.DnsServer], color = previewText)
                TextField(
                    keyboardOptions = KeyboardOptions.Default.copy(
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            keyboardController?.hide()
                        }
                    ),
                    singleLine = true,
                    value = dnsServerText.value,
                    onValueChange = {
                        dnsServerText.value = it
                        dnsServerText.value = dnsServerText.value.replace("\n", "").trim()
                    },
                    colors = fieldColors,
                    placeholder = {
                        Text(ui[UiText.IpHint], color = previewText)
                    },
                    modifier = modifier
                        .fillMaxWidth()
                        .heightIn(min = 20.dp)
                )

            }
        } else if (selectedDnsMode.value == "doh") {
            HorizontalDivider(color = previewBorder, thickness = 1.dp)
            ChoiceRow(
                label = ui[UiText.DohServer],
                options = dohOptions,
                selected = doh.selected,
                textColor = previewText,
                backgroundColor = previewBackground
            ) { doh = doh.copy(selected = it) }
            if (doh.selected == CUSTOM_DOH) {
                TextField(
                    value = doh.custom,
                    onValueChange = { doh = doh.copy(custom = it.trim()) },
                    placeholder = { Text("https://example.com/dns-query", color = previewText) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() })
                )
            }
        }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 1.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(ui[UiText.PowHost], color = previewText)
            TextField(
                keyboardOptions = KeyboardOptions.Default.copy(
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        keyboardController?.hide()
                    }
                ),
                singleLine = true,
                value = powHostNameText.value,
                onValueChange = {
                    powHostNameText.value = it
                    powHostNameText.value = powHostNameText.value.replace("\n", "").trim()
                },
                colors = fieldColors,
                placeholder = {
                    Text(ui[UiText.HostHint], color = previewText)
                },
                modifier = modifier
                    .fillMaxWidth()
                    .heightIn(min = 20.dp)
            )

        }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 1.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(ui[UiText.PowDns], color = previewText)
            TextField(
                keyboardOptions = KeyboardOptions.Default.copy(
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        keyboardController?.hide()
                    }
                ),
                singleLine = true,
                value = powDNSNameText.value,
                onValueChange = {
                    powDNSNameText.value = it
                    powDNSNameText.value = powDNSNameText.value.replace("\n", "").trim()
                },
                colors = fieldColors,
                placeholder = {
                    Text(ui[UiText.AddressHint], color = previewText)
                },
                modifier = modifier
                    .fillMaxWidth()
                    .heightIn(min = 20.dp)
            )

        }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 1.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(ui[UiText.ApiHost], color = previewText)
            TextField(
                keyboardOptions = KeyboardOptions.Default.copy(
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        keyboardController?.hide()
                    }
                ),
                singleLine = true,
                value = apiHostNameText.value,
                onValueChange = {
                    apiHostNameText.value = it
                    apiHostNameText.value = apiHostNameText.value.replace("\n", "").trim()
                },
                colors = fieldColors,
                placeholder = {
                    Text(ui[UiText.HostHint], color = previewText)
                },
                modifier = modifier
                    .fillMaxWidth()
                    .heightIn(min = 20.dp)
            )

        }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 1.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(ui[UiText.ApiDns], color = previewText)
            TextField(
                keyboardOptions = KeyboardOptions.Default.copy(
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        keyboardController?.hide()
                    }
                ),
                singleLine = true,
                value = apiDNSNameText.value,
                onValueChange = {
                    apiDNSNameText.value = it
                    apiDNSNameText.value = apiDNSNameText.value.replace("\n", "").trim()
                },
                colors = fieldColors,
                placeholder = {
                    Text(ui[UiText.AddressHint], color = previewText)
                },
                modifier = modifier
                    .fillMaxWidth()
                    .heightIn(min = 20.dp)
            )

        }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 1.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(ui[UiText.SelectColor], color = previewText)
            Spacer(modifier = Modifier.width(12.dp))
            TextButton(
                onClick = { colorListExpanded = true },
                border = BorderStroke(2.dp, previewText),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(ui[selectedColor.label], color = previewText)
            }
            DropdownMenu(
                modifier = Modifier.background(previewBackground),
                expanded = colorListExpanded,
                onDismissRequest = { colorListExpanded = false }
            ) {
                ColorOption.entries.forEach { option ->
                    DropdownMenuItem(
                        onClick = {
                            selectedColor = option
                            colorListExpanded = false
                        },
                        text = { Text(ui[option.label], color = previewText) }
                    )
                }
            }
            Button(
                modifier = Modifier
                    .alignByBaseline()
                    .semantics {
                        contentDescription = ui[selectedColor.label]
                    },
                onClick = { colorPickerExpanded = true },
                colors = ButtonDefaults.buttonColors(containerColor = swatchColor)
            ) {
                Spacer(Modifier.width(1.dp))
            }
        }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 1.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(ui[UiText.ColorPresets], color = previewText)
            Spacer(modifier = Modifier.width(12.dp))
            Button(
                onClick = { palette = ColorOption.entries.associateWith { it.dark } },
                colors = buttonColors
            ) {
                Text(ui[UiText.DarkPreset])
            }
            Button(
                onClick = { palette = ColorOption.entries.associateWith { it.light } },
                colors = buttonColors
            ) {
                Text(ui[UiText.LightPreset])
            }
        }
        HorizontalDivider(color = previewBorder, thickness = 1.dp)
    }
}


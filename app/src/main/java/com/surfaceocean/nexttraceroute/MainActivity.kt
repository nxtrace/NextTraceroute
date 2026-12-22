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

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import androidx.core.net.toUri
import androidx.room.Room
import androidx.room.withTransaction
import com.surfaceocean.nexttraceroute.ui.theme.NextTracerouteTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import kotlin.time.Duration.Companion.milliseconds

private const val LEGACY_API_HOST = "origin-fallback.nxtrace.org"
private const val PROJECT_URL = "https://github.com/nxtrace/NextTraceroute"

private fun Map<String, Any>.apiAddress(key: String): String {
    val address = this[key] as? String ?: return DEFAULT_API_HOST
    return if (address.trim().removeSuffix(".").equals(LEGACY_API_HOST, ignoreCase = true)) {
        DEFAULT_API_HOST
    } else {
        address
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NextTracerouteTheme {
                val borderColor = remember { mutableStateOf(Color(0xFF334F77)) }
                val disabledContentColor = remember { mutableStateOf(Color(0x61FFFFFF)) }
                val backgroundColor = remember { mutableStateOf(Color(0xFF012456)) }
                val genericTextColor = remember { mutableStateOf(Color.White) }
                val navigationIconColor = remember { mutableStateOf(Color.White) }
                val buttonEnabledColor = remember { mutableStateOf(Color(0xFFFF9900)) }
                val buttonDisabledColor = remember { mutableStateOf(Color(0x1EFF9900)) }
                val buttonTextColor = remember { mutableStateOf(Color.White) }
                val resultSNColor = remember { mutableStateOf(Color.Yellow) }
                val resultASColor = remember { mutableStateOf(Color.Green) }
                val resultPingColor = remember { mutableStateOf(Color(0xFF00FFFF)) }
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .systemBarsPadding(),
                    //color = MaterialTheme.colorScheme.background,
                    color = backgroundColor.value
                ) {
                    val isSearchBarEnabled = remember { mutableStateOf(true) }
                    val currentPage = remember { mutableStateOf("main") }
                    val context = LocalContext.current
                    val uiLanguage = remember { mutableStateOf(UiLanguage.resolve()) }
                    val settingsLoaded = remember { mutableStateOf(false) }
                    val currentLanguage =
                        remember { mutableStateOf("Default") } // Default, zh or en
                    val isTraceMapEnabled = remember { mutableStateOf(true) }
                    val maxTraceTTL = remember { mutableIntStateOf(30) }
                    val traceTimeout = remember { mutableStateOf("1") }
                    val traceCount = remember { mutableStateOf("5") }
                    val currentDNSMode = remember { mutableStateOf(SYSTEM_DNS) }
                    val currentDOHServer = remember { mutableStateOf(DohSettings()) }
                    val tracerouteDNSServer = remember { mutableStateOf("1.1.1.1") }
                    val apiHostNamePOW = remember { mutableStateOf(DEFAULT_API_HOST) }
                    val apiDNSNamePOW = remember { mutableStateOf(DEFAULT_API_HOST) }
                    val apiHostName = remember { mutableStateOf(DEFAULT_API_HOST) }
                    val apiDNSName = remember { mutableStateOf(DEFAULT_API_HOST) }
                    val apiV4 = remember { mutableStateOf(ApiV4Settings()) }
                    val lastBackPress = remember { mutableLongStateOf(0L) }
                    val listState = rememberLazyListState()
                    val isScrollToFirstLineTriggered = remember { mutableStateOf(false) }
                    val db = remember(context) {
                        Room.databaseBuilder(context, AppDatabase::class.java, "app-database")
                            .build()
                    }
                    val historyDao = db.historyDao()

                    // Resolve the saved language before showing any app text.
                    LaunchedEffect(Unit) {
                        try {
                            val settings = withContext(Dispatchers.IO) { context.readSettings() }
                            uiLanguage.value = UiLanguage.resolve(settings["uiLanguage"])
                            apiV4.value = ApiV4Settings.from(settings)
                            apiHostNamePOW.value = settings.apiAddress("apiHostNamePOW")
                            apiDNSNamePOW.value = settings.apiAddress("apiDNSNamePOW")
                            apiHostName.value = settings.apiAddress("apiHostName")
                            apiDNSName.value = settings.apiAddress("apiDNSName")
                            (settings["currentLanguage"] as? String)?.let {
                                currentLanguage.value = it
                            }
                            (settings["isTraceMapEnabled"] as? Boolean)?.let {
                                isTraceMapEnabled.value = it
                            }
                            (settings["maxTraceTTL"] as? String)?.toIntOrNull()
                                ?.let { maxTraceTTL.intValue = it }
                            (settings["traceTimeout"] as? String)?.let { traceTimeout.value = it }
                            (settings["traceCount"] as? String)?.let { traceCount.value = it }
                            currentDNSMode.value = (settings["currentDNSMode"] as? String)
                                ?.takeIf { it in listOf(SYSTEM_DNS, "udp", "tcp", "doh") }
                                ?: SYSTEM_DNS
                            (settings["tracerouteDNSServer"] as? String)?.let {
                                tracerouteDNSServer.value = it
                            }
                            currentDOHServer.value = DohSettings.from(settings)
                            fun restoreColor(key: String, state: MutableState<Color>) {
                                (settings[key] as? Number)?.let { state.value = Color(it.toInt()) }
                            }
                            restoreColor("borderColor", borderColor)
                            restoreColor("disabledContentColor", disabledContentColor)
                            restoreColor("backgroundColor", backgroundColor)
                            restoreColor("genericTextColor", genericTextColor)
                            restoreColor("navigationIconColor", navigationIconColor)
                            restoreColor("buttonEnabledColor", buttonEnabledColor)
                            restoreColor("buttonDisabledColor", buttonDisabledColor)
                            restoreColor("buttonTextColor", buttonTextColor)
                            restoreColor("resultSNColor", resultSNColor)
                            restoreColor("resultASColor", resultASColor)
                            restoreColor("resultPingColor", resultPingColor)
                        } catch (e: Exception) {
                            Log.e("readSettingsHandler", "Failed to read settings", e)
                        } finally {
                            settingsLoaded.value = true
                        }
                    }
                    if (!settingsLoaded.value) return@Surface
                    val ui = rememberUiStrings(uiLanguage.value)
                    val dns = remember(
                        currentDNSMode.value,
                        tracerouteDNSServer.value,
                        currentDOHServer.value
                    ) {
                        if (currentDNSMode.value != SYSTEM_DNS) {
                            org.xbill.DNS.config.AndroidResolverConfigProvider.setContext(
                                applicationContext
                            )
                        }
                        TraceDns(
                            currentDNSMode.value,
                            tracerouteDNSServer.value,
                            currentDOHServer.value.url
                        )
                    }
                    val quota = remember(apiV4.value, apiHostName.value, apiDNSName.value, dns) {
                        mutableStateOf<ApiQuota>(
                            if (apiV4.value.hasToken) ApiQuota.Unknown else ApiQuota.InvalidToken
                        )
                    }
                    LaunchedEffect(quota) {
                        val settings = apiV4.value
                        if (settings.enabled && settings.hasToken) {
                            val host = apiHostName.value
                            val route = dns.forHost(host, apiDNSName.value)
                            val initial = withContext(Dispatchers.IO) {
                                val http = OkHttpClient.Builder().dns(route).build()
                                NextTraceApiV4(settings, host, http).initialQuota()
                            }
                            // A trace might already have reported a newer balance.
                            if (quota.value == ApiQuota.Unknown) quota.value = initial
                        }
                    }

                    LaunchedEffect(Unit) {
                        while (true) {
                            if (isScrollToFirstLineTriggered.value) {
                                isScrollToFirstLineTriggered.value = false
                                listState.animateScrollToItem(index = 0)
                            }
                            delay(timeMillis = 1000)
                        }
                    }

                    BackHandler {
                        if (System.currentTimeMillis() - lastBackPress.longValue < 2000) {
                            db.close()
                            (context as? Activity)?.finish()
                        } else {
                            Toast.makeText(
                                context,
                                ui[UiText.ExitPrompt],
                                Toast.LENGTH_SHORT
                            ).show()
                            lastBackPress.longValue = System.currentTimeMillis()
                        }
                    }
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        when (currentPage.value) {
                            "settings" -> {
                                SettingsColumn(
                                    context = context,
                                    currentPage = currentPage,
                                    uiLanguage = uiLanguage,
                                    currentLanguage = currentLanguage,
                                    isTraceMapEnabled = isTraceMapEnabled,
                                    maxTraceTTL = maxTraceTTL,
                                    traceTimeout = traceTimeout,
                                    traceCount = traceCount,
                                    tracerouteDNSServer = tracerouteDNSServer,
                                    apiHostNamePOW = apiHostNamePOW,
                                    apiDNSNamePOW = apiDNSNamePOW,
                                    apiHostName = apiHostName,
                                    apiDNSName = apiDNSName,
                                    apiV4 = apiV4,
                                    currentDOHServer = currentDOHServer,
                                    currentDNSMode = currentDNSMode,
                                    borderColor = borderColor,
                                    disabledContentColor = disabledContentColor,
                                    backgroundColor = backgroundColor,
                                    genericTextColor = genericTextColor,
                                    navigationIconColor = navigationIconColor,
                                    buttonEnabledColor = buttonEnabledColor,
                                    buttonDisabledColor = buttonDisabledColor,
                                    buttonTextColor = buttonTextColor,
                                    resultSNColor = resultSNColor,
                                    resultASColor = resultASColor,
                                    resultPingColor = resultPingColor
                                )
                            }

                            "history" -> {
                                HistoryPage(
                                    ui = ui,
                                    context = context,
                                    currentPage = currentPage,
                                    historyDao = historyDao,
                                    db = db,
                                    borderColor = borderColor,
                                    disabledContentColor = disabledContentColor,
                                    backgroundColor = backgroundColor,
                                    genericTextColor = genericTextColor,
                                    navigationIconColor = navigationIconColor,
                                    buttonEnabledColor = buttonEnabledColor,
                                    buttonDisabledColor = buttonDisabledColor,
                                    buttonTextColor = buttonTextColor,
                                    resultSNColor = resultSNColor,
                                    resultASColor = resultASColor,
                                    resultPingColor = resultPingColor
                                )
                            }

                            "main" -> {
                                MyTopAppBar(
                                    ui = ui,
                                    apiHostName = apiHostName.value,
                                    quota = quota.value.takeIf { apiV4.value.enabled },
                                    currentPage = currentPage,
                                    isSearchBarEnabled = isSearchBarEnabled,
                                    context = context,
                                    borderColor = borderColor,
                                    disabledContentColor = disabledContentColor,
                                    backgroundColor = backgroundColor,
                                    genericTextColor = genericTextColor,
                                    navigationIconColor = navigationIconColor
                                )
                                MainColumn(
                                    ui = ui,
                                    isSearchBarEnabled = isSearchBarEnabled,
                                    currentLanguage = currentLanguage,
                                    isTraceMapEnabled = isTraceMapEnabled,
                                    maxTraceTTL = maxTraceTTL,
                                    traceTimeout = traceTimeout,
                                    dns = dns,
                                    quota = quota,
                                    traceCount = traceCount,
                                    apiHostNamePOW = apiHostNamePOW,
                                    apiDNSNamePOW = apiDNSNamePOW,
                                    apiHostName = apiHostName,
                                    apiDNSName = apiDNSName,
                                    apiV4 = apiV4.value,
                                    context = context,
                                    listState = listState,
                                    isScrollToFirstLineTriggered = isScrollToFirstLineTriggered,
                                    historyDao = historyDao,
                                    db = db,
                                    borderColor = borderColor,
                                    disabledContentColor = disabledContentColor,
                                    backgroundColor = backgroundColor,
                                    genericTextColor = genericTextColor,
                                    buttonEnabledColor = buttonEnabledColor,
                                    buttonDisabledColor = buttonDisabledColor,
                                    buttonTextColor = buttonTextColor,
                                    resultSNColor = resultSNColor,
                                    resultASColor = resultASColor,
                                    resultPingColor = resultPingColor
                                )


                            }

                            "about" -> {
                                AboutPage(
                                    ui = ui,
                                    currentPage = currentPage,
                                    borderColor = borderColor,
                                    genericTextColor = genericTextColor,
                                    navigationIconColor = navigationIconColor,
                                    buttonEnabledColor = buttonEnabledColor,
                                    buttonTextColor = buttonTextColor
                                )
                            }
                        }

                    }

                }
            }
        }
    }
}


@Composable
internal fun AboutPage(
    ui: UiStrings,
    currentPage: MutableState<String>,
    borderColor: MutableState<Color>,
    genericTextColor: MutableState<Color>,
    navigationIconColor: MutableState<Color>,
    buttonEnabledColor: MutableState<Color>,
    buttonTextColor: MutableState<Color>
) {
    BackHandler {
        currentPage.value = "main"
    }
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .systemBarsPadding()
            .border(1.dp, borderColor.value)
            .padding(bottom = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { currentPage.value = "main" }) {
            Icon(
                Icons.Filled.Home,
                contentDescription = ui[UiText.Home],
                tint = navigationIconColor.value
            )
        }
        Button(
            onClick = {
                val issuesUrl = "$PROJECT_URL/issues"
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, issuesUrl.toUri()))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, issuesUrl, Toast.LENGTH_LONG).show()
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = buttonEnabledColor.value,
                contentColor = buttonTextColor.value
            )
        ) {
            Text(ui[UiText.SubmitIssue])
        }
    }
    Spacer(modifier = Modifier.height(8.dp))

    Column(modifier = Modifier.verticalScroll(scrollState)) {
        Text(
            color = genericTextColor.value,
            text = ui.format(
                UiText.AboutIntro,
                BuildConfig.VERSION_NAME,
                "r2qb8uc5@protonmail.com",
                PROJECT_URL
            ) + "\n" +
                    "This program is free software: you can redistribute it and/or modify\n" +
                    "it under the terms of the GNU General Public License as published by\n" +
                    "the Free Software Foundation, either version 3 of the License, or\n" +
                    "any later version.\n" +
                    "\n" +
                    "This program is distributed in the hope that it will be useful,\n" +
                    "but WITHOUT ANY WARRANTY; without even the implied warranty of\n" +
                    "MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the\n" +
                    "GNU General Public License for more details.\n" +
                    "\n" +
                    "You should have received a copy of the GNU General Public License\n" +
                    "along with this program in the LICENSE file.  If not, see <https://www.gnu.org/licenses/>.\n" +
                    "\n" +
                    "Disclaimer: The NextTrace API (hosted at nxtrace.org) used by default in this program is not managed by the program's developer.\n" +
                    "We do not guarantee the performance, accuracy, or any other aspect of the NextTrace API,\n" +
                    "nor do we endorse, approve, or guarantee the results returned by the NextTrace API. Users may customize the API server address themselves.\n\n" +
                    "This project uses the libraries listed below. Detailed information can be found in the LICENSE file of this project.\n" +
                    "The \"dnsjava\" library is licensed under the BSD 3-Clause License.\n" +
                    "The \"seancfoley/IPAddress\" library is licensed under the Apache 2.0 License.\n" +
                    "The \"square/okhttp\" library is licensed under the Apache 2.0 License.\n" +
                    "The \"gson\" library is licensed under the Apache 2.0 License.\n" +
                    "The \"slf4j-android\" library is licensed under the MIT License.\n" +
                    "The \"androidx\" library is licensed under the Apache 2.0 License.\n" +
                    "\n",
            modifier = Modifier
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MyTopAppBar(
    ui: UiStrings,
    apiHostName: String,
    quota: ApiQuota?,
    modifier: Modifier = Modifier,
    currentPage: MutableState<String>,
    isSearchBarEnabled: MutableState<Boolean>,
    context: Context,
    borderColor: MutableState<Color>,
    disabledContentColor: MutableState<Color>,
    backgroundColor: MutableState<Color>,
    genericTextColor: MutableState<Color>,
    navigationIconColor: MutableState<Color>
) {
    var showMenu by remember { mutableStateOf(false) }
    TopAppBar(
        colors = TopAppBarColors(
            containerColor = backgroundColor.value,
            scrolledContainerColor = genericTextColor.value,
            navigationIconContentColor = genericTextColor.value,
            titleContentColor = genericTextColor.value,
            actionIconContentColor = genericTextColor.value,
            subtitleContentColor = genericTextColor.value
        ),
        title = {
            Column {
                Text(
                    ui[UiText.AppName],
                    style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                )
                if (quota != null) {
                    val label = when (quota) {
                        ApiQuota.InvalidToken -> ui[UiText.GetNewToken]
                        ApiQuota.Unknown -> ui.format(UiText.QuotaRemaining, "—")
                        is ApiQuota.Remaining -> ui.format(
                            UiText.QuotaRemaining,
                            quota.value.toString()
                        )
                    }
                    Text(label, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1)
                }
            }
        },
        modifier = modifier
            .border(1.dp, borderColor.value)
            .padding(bottom = 1.dp)
            .statusBarsPadding()
            .systemBarsPadding(),
        actions = {
            IconButton(onClick = { showMenu = !showMenu }
            ) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = ui[UiText.More],
                    tint = navigationIconColor.value
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                modifier = Modifier.background(backgroundColor.value),
            ) {
                DropdownMenuItem(
                    modifier = Modifier.background(backgroundColor.value),
                    text = {
                        Text(
                            ui[UiText.Settings],
                            color = if (isSearchBarEnabled.value) genericTextColor.value else disabledContentColor.value
                        )
                    },
                    onClick = {
                        showMenu = false
                        currentPage.value = "settings"
                    },
                    enabled = isSearchBarEnabled.value
                )
                DropdownMenuItem(
                    modifier = Modifier.background(backgroundColor.value),
                    text = {
                        Text(
                            ui[UiText.History],
                            color = if (isSearchBarEnabled.value) genericTextColor.value else disabledContentColor.value
                        )
                    },
                    onClick = {
                        showMenu = false
                        currentPage.value = "history"
                    },
                    enabled = isSearchBarEnabled.value
                )
                DropdownMenuItem(
                    text = { Text(ui[UiText.GetApiV4Token], color = genericTextColor.value) },
                    onClick = {
                        showMenu = false
                        val tokenUrl = apiV4TokenUrl(apiHostName)
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, tokenUrl.toUri()))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, tokenUrl, Toast.LENGTH_LONG).show()
                        }
                    }
                )
                DropdownMenuItem(
                    modifier = Modifier.background(backgroundColor.value),
                    text = {
                        Text(
                            ui[UiText.PrivacyPolicy],
                            color = if (isSearchBarEnabled.value) genericTextColor.value else disabledContentColor.value
                        )
                    },
                    onClick = {
                        val privacyURL = "$PROJECT_URL/blob/master/PrivacyPolicy.md"
                        context.startActivity(Intent(Intent.ACTION_VIEW, privacyURL.toUri()))
                    },
                    enabled = isSearchBarEnabled.value
                )
                DropdownMenuItem(
                    modifier = Modifier.background(backgroundColor.value),
                    text = {
                        Text(
                            ui[UiText.About],
                            color = if (isSearchBarEnabled.value) genericTextColor.value else disabledContentColor.value
                        )
                    },
                    onClick = {
                        showMenu = false
                        currentPage.value = "about"
                    },
                    enabled = isSearchBarEnabled.value
                )
            }
        }
    )

}


@Composable
internal fun rememberCopyText(ui: UiStrings): (UiText, String) -> Unit {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(clipboard, context, ui, scope) {
        { label, text ->
            scope.launch {
                val clip = ClipData.newPlainText(ui[label], text)
                clipboard.setClipEntry(ClipEntry(clip))
                Toast.makeText(context, ui[UiText.Copied], Toast.LENGTH_SHORT).show()
            }
        }
    }
}

//@Preview(showBackground = true)
@Composable
internal fun MainColumn(
    ui: UiStrings,
    currentLanguage: MutableState<String>, isTraceMapEnabled: MutableState<Boolean>,
    maxTraceTTL: MutableIntState, traceTimeout: MutableState<String>,
    traceCount: MutableState<String>, dns: TraceDns,
    apiHostNamePOW: MutableState<String>, apiDNSNamePOW: MutableState<String>,
    apiHostName: MutableState<String>, apiDNSName: MutableState<String>,
    apiV4: ApiV4Settings,
    context: Context, isSearchBarEnabled: MutableState<Boolean>,
    quota: MutableState<ApiQuota>, listState: LazyListState,
    isScrollToFirstLineTriggered: MutableState<Boolean>,
    historyDao: HistoryDao, db: AppDatabase,
    borderColor: MutableState<Color>,
    disabledContentColor: MutableState<Color>,
    backgroundColor: MutableState<Color>,
    genericTextColor: MutableState<Color>,
    buttonEnabledColor: MutableState<Color>,
    buttonDisabledColor: MutableState<Color>,
    buttonTextColor: MutableState<Color>,
    resultSNColor: MutableState<Color>,
    resultASColor: MutableState<Color>,
    resultPingColor: MutableState<Color>
) {

    var multipleIps by remember { mutableStateOf(emptyList<String>()) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<HistoryData?>(null) }
    var selectedRtt by remember { mutableStateOf<String?>(null) }
    val isNativePing4Available = remember { mutableStateOf(true) }
    val isNativePing6Available = remember { mutableStateOf(true) }
    val nativePingCheckErrorText = remember { mutableStateOf("") }
    val insertErrorText = remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    val searchText = remember { mutableStateOf("") }
    val copyText = rememberCopyText(ui)
    val keyboardController = LocalSoftwareKeyboardController.current
    val trHandler = remember(ui) { TracerouteHandler(ui) }
    val testText = remember { mutableStateOf("") }
    val gridDataList = remember(maxTraceTTL.intValue) {
        List(maxTraceTTL.intValue) {
            listOf(4, 1, 2).map { size -> List(size) { mutableStateOf("") } }
        }
    }

    fun runTrace(input: String, domain: String = "") {
        if (running) return
        val target = traceHost(input)
        if (target == null) {
            Toast.makeText(context, ui[UiText.InvalidInput], Toast.LENGTH_LONG).show()
            return
        }
        keyboardController?.hide()
        searchText.value = target
        isSearchBarEnabled.value = false
        running = true
        result = null
        multipleIps = emptyList()
        testText.value = ""
        insertErrorText.value = ""
        gridDataList.forEach { hop -> hop.forEach { row -> row.forEach { it.value = "" } } }
        isScrollToFirstLineTriggered.value = true
        coroutineScope.launch {
            try {
                if (literalIp(target) == null) {
                    multipleIps = dns.resolve(target).mapNotNull { it.hostAddress }.distinct()
                    if (multipleIps.isEmpty()) insertErrorText.value = ui[UiText.NoDnsResponse]
                    return@launch
                }
                val started = android.os.SystemClock.elapsedRealtime()
                withContext(Dispatchers.IO) {
                    trHandler.testNativePing(
                        isNativePing4Available, isNativePing6Available, nativePingCheckErrorText
                    )
                }
                val mapUrl = trHandler.trace(
                    target, gridDataList, traceCount.value, traceTimeout.value, dns,
                    apiHostName.value, apiDNSName.value, apiHostNamePOW.value, apiDNSNamePOW.value,
                    apiV4, quota, currentLanguage.value, isTraceMapEnabled.value, testText, context
                )
                val body = gridDataList.filter { it[0][0].value.isNotEmpty() }
                    .joinToString("\n") { hop ->
                        hop.joinToString("\n") { row -> row.joinToString(", ") { it.value } }
                    }
                // Keep the resolved address and original name together. Editing the search
                // field after a run must not change what Copy or History reports.
                val completed =
                    HistoryData(ip = target, domain = domain, history = body, mapUrl = mapUrl)
                result = completed
                running = false
                // Retain the existing minimum interval before another trace can start.
                delay((10_000L - (android.os.SystemClock.elapsedRealtime() - started)).milliseconds)
                db.withTransaction { historyDao.insertHistory(completed) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                Log.e("MainColumn", "Could not complete trace", e)
                if (result == null) insertErrorText.value = ui[UiText.NoDnsResponse]
            } finally {
                running = false
                isSearchBarEnabled.value = multipleIps.isEmpty()
            }
        }
    }

    selectedRtt?.let { rtt ->
        AlertDialog(
            containerColor = backgroundColor.value,
            onDismissRequest = { selectedRtt = null },
            title = { Text(rtt, color = resultPingColor.value) },
            text = { Text(ui[UiText.RttExplanation], color = genericTextColor.value) },
            confirmButton = {
                Button(
                    onClick = { selectedRtt = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = buttonEnabledColor.value,
                        contentColor = buttonTextColor.value
                    )
                ) { Text(ui[UiText.Ok]) }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        //Top Bar

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SearchBar(
                ui = ui,
                onSearchResults = searchText,
                modifier = Modifier.weight(1f),
                onRun = { runTrace(searchText.value) },
                isSearchBarEnabled = isSearchBarEnabled,
                borderColor = borderColor,
                backgroundColor = backgroundColor,
                genericTextColor = genericTextColor,
                buttonEnabledColor = buttonEnabledColor
            )
            val searchDatabaseResultList = remember { mutableStateListOf<String>() }
            val scope = rememberCoroutineScope()
            LaunchedEffect(searchText.value) {
                scope.launch(Dispatchers.IO) {
                    if (isSearchBarEnabled.value && searchText.value != "") {
                        try {
                            db.withTransaction {
                                searchDatabaseResultList.clear()
                                val searchDatabaseReturn =
                                    (historyDao.findInputIP(searchText.value) + historyDao.findInputDomain(
                                        searchText.value
                                    )).distinct()
                                //only add if it's not perfectly matched
                                if (!(searchDatabaseReturn.size == 1 && searchDatabaseReturn[0] == searchText.value)
                                ) {
                                    searchDatabaseResultList.addAll(searchDatabaseReturn)
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("databaseHandler", e.printStackTrace().toString())
                        }
                    }
                }
            }
            DropdownMenu(
                modifier = Modifier.background(backgroundColor.value),
                expanded = isSearchBarEnabled.value && searchDatabaseResultList.isNotEmpty(),
                properties = PopupProperties(
                    focusable = false,
                    dismissOnClickOutside = true,
                    dismissOnBackPress = true
                ),
                onDismissRequest = { }
            ) {
                searchDatabaseResultList.forEach { text ->
                    DropdownMenuItem(onClick = {
                        searchText.value = text
                        searchDatabaseResultList.clear()
                    }, text = { Text(text = text) })
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                modifier = Modifier.alignByBaseline(),
                enabled = isSearchBarEnabled.value,
                onClick = { runTrace(searchText.value) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSearchBarEnabled.value) buttonEnabledColor.value else buttonDisabledColor.value,
                    contentColor = buttonTextColor.value,
                    disabledContainerColor = buttonDisabledColor.value,
                    disabledContentColor = disabledContentColor.value
                )

            ) {
                Text(ui[UiText.Run])
            }

        }
        if (running) {
            Spacer(modifier = Modifier.height(20.dp))
            CircularProgressIndicator(
                color = genericTextColor.value,
                strokeWidth = 4.dp,
                modifier = Modifier.size(50.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
        }

        if (insertErrorText.value != "") {
            Text(text = insertErrorText.value, color = genericTextColor.value)
        }
        if (testText.value != "") {
            Text(text = testText.value, color = genericTextColor.value)
        }
        LaunchedEffect(nativePingCheckErrorText.value) {
            if (nativePingCheckErrorText.value.isNotEmpty()) {
                Toast.makeText(context, nativePingCheckErrorText.value, Toast.LENGTH_LONG).show()
                nativePingCheckErrorText.value = ""
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            result?.mapUrl?.let { mapUrl ->
                Button(
                    onClick = { openMap(context, mapUrl) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = buttonEnabledColor.value,
                        contentColor = buttonTextColor.value,
                        disabledContainerColor = buttonDisabledColor.value,
                        disabledContentColor = disabledContentColor.value
                    )
                ) {
                    Text(ui[UiText.Map])
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            result?.let { completed ->
                Button(
                    onClick = {
                        copyText(
                            UiText.CopyResult,
                            ui.traceResult(completed.ip, completed.domain, completed.history)
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = buttonEnabledColor.value,
                        contentColor = buttonTextColor.value,
                        disabledContainerColor = buttonDisabledColor.value,
                        disabledContentColor = disabledContentColor.value
                    )
                ) {
                    Text(ui[UiText.CopyResult])
                }
            }
        }

        if (multipleIps.isNotEmpty() && !running) {
            LazyColumn(
                modifier = Modifier
                    .border(1.dp, borderColor.value)
                    .fillMaxWidth()
            ) {
                itemsIndexed(
                    items = multipleIps,
                    key = { _, item -> item }) { _, multipleIPItem ->
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Button(
                            onClick = { runTrace(multipleIPItem, domain = searchText.value) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = buttonEnabledColor.value,
                                contentColor = buttonTextColor.value,
                                disabledContainerColor = buttonDisabledColor.value,
                                disabledContentColor = disabledContentColor.value
                            )
                        ) {
                            Text(multipleIPItem)
                        }
                    }
                }
            }
        }
        //LazyVerticalGrid(columns = GridCells.Fixed(gridRows),
        LazyColumn(
            state = listState,
            modifier = Modifier
                .border(1.dp, borderColor.value)
            //.padding(bottom = 1.dp)
        ) {
            itemsIndexed(items = gridDataList) { _, gridDataListItem ->
                //for ((gridDataListItemIndex, gridDataListItem) in gridDataList.withIndex()) {
                for ([gridDataIndex, gridDataItem] in gridDataListItem.withIndex()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (gridDataItem.size == 1) {
                            Arrangement.Center
                        } else Arrangement.SpaceBetween,
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        for ([colIndex, item] in gridDataItem.withIndex()) {
                            val isRtt = gridDataIndex == 2 && colIndex == 1
                            val isTtl = gridDataIndex == 0 && colIndex == 0
                            val cellColor = when {
                                isTtl -> resultSNColor.value
                                gridDataIndex == 0 && colIndex in 2..3 -> resultASColor.value
                                isRtt -> resultPingColor.value
                                else -> genericTextColor.value
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .padding(8.dp)
                                    //.border(1.dp, genericTextColor.value, RoundedCornerShape(4.dp))
                                    .pointerInput(item, copyText) {
                                        detectTapGestures(
                                            onLongPress = {
                                                copyText(
                                                    UiText.ClipboardText,
                                                    item.value
                                                )
                                            },
                                            onTap = {
                                                if (item.value != "*" && item.value != "") {
                                                    if (isRtt) {
                                                        selectedRtt = item.value
                                                    } else if (!isTtl) {
                                                        val tapURL =
                                                            "https://bgp.tools/search?q=" + item.value
                                                        context.startActivity(
                                                            Intent(
                                                                Intent.ACTION_VIEW,
                                                                tapURL.toUri()
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        )
                                    },

                                ) {
                                Text(
                                    text = item.value,
                                    style = TextStyle(color = cellColor)
                                )

                            }
                        }
                    }
                    if (gridDataIndex == 2) {
                        HorizontalDivider(
                            modifier = Modifier,
                            thickness = 1.dp,
                            color = borderColor.value
                        )
                    }

                }
            }


        }


    }


}


@Composable
internal fun SearchBar(
    ui: UiStrings,
    modifier: Modifier = Modifier,
    onSearchResults: MutableState<String>,
    isSearchBarEnabled: MutableState<Boolean>,
    onRun: () -> Unit,
    borderColor: MutableState<Color>,
    backgroundColor: MutableState<Color>,
    genericTextColor: MutableState<Color>,
    buttonEnabledColor: MutableState<Color>
) {
    // var searchText by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current
    TextField(
        keyboardOptions = KeyboardOptions.Default.copy(
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onDone = {
                if (isSearchBarEnabled.value) {
                    onRun()
                }
                keyboardController?.hide()
            }
        ),
        singleLine = true,
        textStyle = TextStyle(color = genericTextColor.value),
        value = onSearchResults.value,
        //search bar can only be clicked again if everything is done
        onValueChange = {
            if (isSearchBarEnabled.value) {
                val pasted = it.length > onSearchResults.value.length + 1
                val text = it.trim()
                onSearchResults.value = if (pasted) traceHost(text) ?: text else text
            }
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = ui[UiText.Search]
            )
        },
        colors = TextFieldDefaults.colors(
            unfocusedContainerColor = backgroundColor.value,
            focusedContainerColor = backgroundColor.value,
            focusedTextColor = genericTextColor.value,
            unfocusedTextColor = genericTextColor.value,
            unfocusedIndicatorColor = borderColor.value,
            focusedIndicatorColor = buttonEnabledColor.value
        ),
        placeholder = {
            Text(ui[UiText.SearchHint], color = genericTextColor.value)
        },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    )

}





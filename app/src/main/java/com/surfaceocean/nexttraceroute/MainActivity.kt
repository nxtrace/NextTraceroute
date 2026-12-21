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
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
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
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.surfaceocean.nexttraceroute.ui.theme.NextTracerouteTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

private const val DEFAULT_API_HOST = "api.nxtrace.org"
private const val LEGACY_API_HOST = "origin-fallback.nxtrace.org"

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
                    org.xbill.DNS.config.AndroidResolverConfigProvider.setContext(this)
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
                    val currentDNSMode = remember { mutableStateOf("udp") }
                    val currentDOHServer = remember { mutableStateOf("https://1.1.1.1/dns-query") }
                    val tracerouteDNSServer = remember { mutableStateOf("1.1.1.1") }
                    val apiHostNamePOW = remember { mutableStateOf(DEFAULT_API_HOST) }
                    val apiDNSNamePOW = remember { mutableStateOf(DEFAULT_API_HOST) }
                    val apiHostName = remember { mutableStateOf(DEFAULT_API_HOST) }
                    val apiDNSName = remember { mutableStateOf(DEFAULT_API_HOST) }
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
                            val file = File(context.filesDir, "settings.json")
                            if (file.exists()) {
                                val settingsMap = withContext(Dispatchers.IO) {
                                    val mapType = object : TypeToken<Map<String, Any>>() {}.type
                                    file.bufferedReader()
                                        .use { Gson().fromJson<Map<String, Any>>(it, mapType) }
                                }
                                if (settingsMap != null) {
                                    uiLanguage.value = UiLanguage.resolve(settingsMap["uiLanguage"])
                                    currentLanguage.value =
                                        settingsMap["currentLanguage"] as? String ?: "Default"
                                    apiHostNamePOW.value = settingsMap.apiAddress("apiHostNamePOW")
                                    apiDNSNamePOW.value = settingsMap.apiAddress("apiDNSNamePOW")
                                    apiHostName.value = settingsMap.apiAddress("apiHostName")
                                    apiDNSName.value = settingsMap.apiAddress("apiDNSName")
                                    isTraceMapEnabled.value =
                                        settingsMap["isTraceMapEnabled"] as Boolean
                                    maxTraceTTL.intValue =
                                        (settingsMap["maxTraceTTL"] as String).toInt()
                                    traceTimeout.value = settingsMap["traceTimeout"] as String
                                    traceCount.value = settingsMap["traceCount"] as String
                                    currentDNSMode.value = settingsMap["currentDNSMode"] as String
                                    tracerouteDNSServer.value =
                                        settingsMap["tracerouteDNSServer"] as String
                                    currentDOHServer.value =
                                        settingsMap["currentDOHServer"] as String
                                    borderColor.value =
                                        Color((settingsMap["borderColor"] as Double).toInt())
                                    disabledContentColor.value =
                                        Color((settingsMap["disabledContentColor"] as Double).toInt())
                                    backgroundColor.value =
                                        Color((settingsMap["backgroundColor"] as Double).toInt())
                                    genericTextColor.value =
                                        Color((settingsMap["genericTextColor"] as Double).toInt())
                                    navigationIconColor.value =
                                        Color((settingsMap["navigationIconColor"] as Double).toInt())
                                    buttonEnabledColor.value =
                                        Color((settingsMap["buttonEnabledColor"] as Double).toInt())
                                    buttonDisabledColor.value =
                                        Color((settingsMap["buttonDisabledColor"] as Double).toInt())
                                    buttonTextColor.value =
                                        Color((settingsMap["buttonTextColor"] as Double).toInt())
                                    resultSNColor.value =
                                        Color((settingsMap["resultSNColor"] as Double).toInt())
                                    resultASColor.value =
                                        Color((settingsMap["resultASColor"] as Double).toInt())
                                    resultPingColor.value =
                                        Color((settingsMap["resultPingColor"] as Double).toInt())
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("readSettingsHandler", "Failed to read settings", e)
                        } finally {
                            settingsLoaded.value = true
                        }
                    }
                    if (!settingsLoaded.value) return@Surface
                    val ui = rememberUiStrings(uiLanguage.value)

                    //scroll to first line after run button is pressed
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
                                    traceCount = traceCount,
                                    tracerouteDNSServer = tracerouteDNSServer,
                                    apiHostNamePOW = apiHostNamePOW,
                                    apiDNSNamePOW = apiDNSNamePOW,
                                    apiHostName = apiHostName,
                                    apiDNSName = apiDNSName,
                                    context = context,
                                    currentDOHServer = currentDOHServer,
                                    currentDNSMode = currentDNSMode,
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
                                    navigationIconColor = navigationIconColor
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
    navigationIconColor: MutableState<Color>

) {
    BackHandler {
        currentPage.value = "main"
    }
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
    }
    Spacer(modifier = Modifier.height(8.dp))

    Column(modifier = Modifier.verticalScroll(scrollState)) {
        Text(
            color = genericTextColor.value,
            text = ui.format(
                UiText.AboutIntro,
                BuildConfig.VERSION_NAME,
                "r2qb8uc5@protonmail.com",
                "https://github.com/nxtrace/NextTraceroute"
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
            Text(
                ui[UiText.AppName],
                style = TextStyle(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            )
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
                DropdownMenuItem(
                    modifier = Modifier.background(backgroundColor.value),
                    text = {
                        Text(
                            ui[UiText.PrivacyPolicy],
                            color = if (isSearchBarEnabled.value) genericTextColor.value else disabledContentColor.value
                        )
                    },
                    onClick = {
                        val privacyURL =
                            "https://github.com/nxtrace/NextTraceroute/blob/master/PrivacyPolicy.md"
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                privacyURL.toUri()
                            )
                        )
                    },
                    enabled = isSearchBarEnabled.value
                )
            }
        }
    )

}


@Composable
fun CheckThreadsStatus(
    scope: CoroutineScope,
    mutex: Mutex,
    tracerouteThreadsIntList: MutableList<Int>,
    isSearchBarEnabled: MutableState<Boolean>,
    multipleIps: MutableList<MutableState<String>>,
    isDNSInProgress: MutableState<Boolean>,
    currentDomain: MutableState<String>,
    searchText: MutableState<String>,
    copyHistory: MutableState<String>,
    historyDao: HistoryDao,
    db: AppDatabase
) {
    LaunchedEffect(Unit) {
        scope.launch(Dispatchers.IO) {
            delay(timeMillis = 200)
            while (isDNSInProgress.value) {
                return@launch
            }
            var allDone = true
            delay(timeMillis = 10000)
            while (allDone) {
                delay(timeMillis = 1000)
                if (tracerouteThreadsIntList.all { it == 0 }) {
                    allDone = false
                }

            }
            mutex.withLock {
                tracerouteThreadsIntList.removeAll { it == 0 }
            }
            //tracerouteThreadsIntList.clear()
            if (multipleIps.isEmpty()) {
                isSearchBarEnabled.value = true
                //Add history after all threads are finished
                val historyData = HistoryData(
                    ip = searchText.value,
                    domain = currentDomain.value,
                    history = copyHistory.value
                )
                db.withTransaction {
                    historyDao.insertHistory(historyData)
                }
                currentDomain.value = ""
            }
        }
    }

}


fun clearData(
    multipleIps: MutableList<MutableState<String>>,
    insertErrorText: MutableState<String>,
    nativePingCheckErrorText: MutableState<String>,
    singleHopCursor: MutableList<MutableState<String>>,
    gridDataList: MutableList<MutableList<MutableList<MutableState<String>>>>,
    testAPIText: MutableState<String>,
    preferredAPIIp: MutableState<String>,
    apiDNSList: MutableList<String>,
    apiToken: MutableState<String>,
    preferredAPIIpPOW: MutableState<String>,
    apiDNSListPOW: MutableList<String>,
    traceMapThreadsMapList: MutableList<List<MutableMap<String, Any?>>>,
    traceMapURL: MutableState<String>, isAPIFinished: MutableState<Boolean>,
    copyHistory: MutableState<String>
) {
    copyHistory.value = ""
    isAPIFinished.value = false
    traceMapURL.value = ""
    testAPIText.value = ""
    preferredAPIIp.value = ""
    apiDNSList.clear()
    apiDNSListPOW.clear()
    preferredAPIIpPOW.value = ""
    apiToken.value = ""
    multipleIps.clear()
    nativePingCheckErrorText.value = ""
    insertErrorText.value = ""
    traceMapThreadsMapList.clear()
    singleHopCursor.forEach { i ->
        i.value = ""
    }
    for (gridRow in gridDataList) {
        for (gridColumn in gridRow) {
            for (i in gridColumn) {
                i.value = ""
            }
        }
    }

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
    traceCount: MutableState<String>, tracerouteDNSServer: MutableState<String>,
    apiHostNamePOW: MutableState<String>, apiDNSNamePOW: MutableState<String>,
    apiHostName: MutableState<String>, apiDNSName: MutableState<String>,
    context: Context, isSearchBarEnabled: MutableState<Boolean>,
    currentDOHServer: MutableState<String>,
    currentDNSMode: MutableState<String>, listState: LazyListState,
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

    val threadMutex = Mutex()
    val tracerouteThreadsIntList = remember { mutableStateListOf<Int>() }
    val traceMapThreadsMapList = remember { mutableListOf<List<MutableMap<String, Any?>>>() }
    val traceMapURL = remember { mutableStateOf("") }
    val multipleIps = remember { mutableStateListOf<MutableState<String>>() }
    val isDNSInProgress = remember { mutableStateOf(false) }
    val isNativePing4Available = remember { mutableStateOf(true) }
    val isNativePing6Available = remember { mutableStateOf(true) }
    val nativePingCheckErrorText = remember { mutableStateOf("") }
    val isButtonClicked = remember { mutableStateOf(false) }
    val singleHopCursor = remember(maxTraceTTL.intValue) {
        MutableList(maxTraceTTL.intValue) { mutableStateOf("") }
    }
    val insertErrorText = remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    val searchText = remember { mutableStateOf("") }
    val copyText = rememberCopyText(ui)
    val keyboardController = LocalSoftwareKeyboardController.current
    val trHandler = remember(ui) { TracerouteHandler(ui) }


    val preferredAPIIpPOW = remember { mutableStateOf("") }
    val apiDNSListPOW = remember { mutableListOf<String>() }
    val apiToken = remember { mutableStateOf("") }
    val preferredAPIIp = remember { mutableStateOf("") }
    val apiDNSList = remember { mutableListOf<String>() }
    val isAPIFinished = remember { mutableStateOf(false) }

    val currentDomain = remember { mutableStateOf("") }

    val basicGridData = remember {
        mutableStateListOf(
            mutableStateListOf(
                mutableStateOf(""), mutableStateOf(""),
                mutableStateOf(""), mutableStateOf("")
            ),
            mutableStateListOf(mutableStateOf("")),
            mutableStateListOf(mutableStateOf(""), mutableStateOf(""))
        )
    }
    val gridDataList = remember(maxTraceTTL.intValue) {
        mutableStateListOf<MutableList<MutableList<MutableState<String>>>>().apply {
            repeat(maxTraceTTL.intValue) {
                add(basicGridData.map { row ->
                    row.map { item ->
                        mutableStateOf(item.value)
                    }.toMutableList()
                }.toMutableList())
            }
        }
    }
    val testText = remember { mutableStateOf("") }
    val copyHistory = remember { mutableStateOf("") }




    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        //Top Bar

        Spacer(modifier = Modifier.height(8.dp))
        //Run button
        if (isButtonClicked.value) {
            isButtonClicked.value = false
            isSearchBarEnabled.value = false
            keyboardController?.hide()
            clearData(
                multipleIps = multipleIps,
                nativePingCheckErrorText = nativePingCheckErrorText,
                singleHopCursor = singleHopCursor,
                gridDataList = gridDataList, insertErrorText = insertErrorText,
                testAPIText = testText, preferredAPIIp = preferredAPIIp,
                apiDNSList = apiDNSList, preferredAPIIpPOW = preferredAPIIpPOW,
                apiDNSListPOW = apiDNSListPOW,
                apiToken = apiToken,
                traceMapThreadsMapList = traceMapThreadsMapList,
                traceMapURL = traceMapURL, isAPIFinished = isAPIFinished,
                copyHistory = copyHistory
            )
            trHandler.testNativePing(
                v4Status = isNativePing4Available,
                v6Status = isNativePing6Available, errorText = nativePingCheckErrorText
            )
            trHandler.InsertHandler(
                threadMutex = threadMutex,
                tracerouteThreadsIntList = tracerouteThreadsIntList,
                insertion = searchText,
                insertErrorText = insertErrorText,
                gridDataList = gridDataList,
                scope = coroutineScope,
                maxTTL = maxTraceTTL, count = traceCount, timeout = traceTimeout,
                multipleIps = multipleIps,
                tracerouteDNSServer = tracerouteDNSServer, context = context,
                isDNSInProgress = isDNSInProgress,
                testAPIText = testText,
                currentDOHServer = currentDOHServer,
                currentDNSMode = currentDNSMode,
                isTraceMapEnabled = isTraceMapEnabled,
                traceMapURL = traceMapURL,
                preferredAPIIp = preferredAPIIp,
                apiHostName = apiHostName,
                traceMapThreadsMapList = traceMapThreadsMapList,
                isSearchBarEnabled = isSearchBarEnabled,
                isAPIFinished = isAPIFinished,
                apiToken = apiToken,
                currentLanguage = currentLanguage,
                apiDNSList = apiDNSList,
                apiDNSListPOW = apiDNSListPOW,
                apiDNSName = apiDNSName,
                apiDNSNamePOW = apiDNSNamePOW,
                apiHostNamePOW = apiHostNamePOW,
                preferredAPIIpPOW = preferredAPIIpPOW
            )
            CheckThreadsStatus(
                scope = coroutineScope,
                mutex = threadMutex,
                tracerouteThreadsIntList = tracerouteThreadsIntList,
                isDNSInProgress = isDNSInProgress,
                isSearchBarEnabled = isSearchBarEnabled,
                multipleIps = multipleIps,
                currentDomain = currentDomain,
//                insertErrorText = insertErrorText,
                searchText = searchText,
                copyHistory = copyHistory,
                historyDao = historyDao,
                db = db
            )
            isScrollToFirstLineTriggered.value = true
        }
        //Compare singleHopCursor with current value

        trHandler.EachHopHandler(
            threadMutex = threadMutex,
            tracerouteThreadsIntList = tracerouteThreadsIntList,
            singleHopCursor = singleHopCursor,
            gridDataList = gridDataList,
            scope = coroutineScope,
            count = traceCount,

            timeout = traceTimeout,
            tracerouteDNSServer = tracerouteDNSServer,
            //testAPIText = testText,
            currentDNSMode = currentDNSMode,
            currentDOHServer = currentDOHServer
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SearchBar(
                ui = ui,
                onSearchResults = searchText,
                modifier = Modifier.weight(1f),
                isButtonClicked = isButtonClicked,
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
                onClick = { isButtonClicked.value = true },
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
        if (!isSearchBarEnabled.value && tracerouteThreadsIntList.any { it != 0 }) {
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
            if (traceMapURL.value != "" && Patterns.WEB_URL.matcher(traceMapURL.value).matches()) {
                Button(
                    onClick = {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                traceMapURL.value.toUri()
                            )
                        )
                    },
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
            if (tracerouteThreadsIntList.all { it == 0 }) {
                copyHistory.value = gridDataList.joinToString(separator = "\n") { layer ->
                    if (layer[0][0].value != "") {
                        layer.joinToString(separator = "\n") { row ->
                            row.joinToString(separator = ", ") { cell ->
                                cell.value
                            }
                        }
                    } else {
                        ""
                    }
                }.trim()
                Button(
                    onClick = {
                        copyText(
                            UiText.CopyResult,
                            ui.traceResult(searchText.value, currentDomain.value, copyHistory.value)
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
        //test text

//        val testtest: MutableList<Int> = tracerouteThreadsIntList.toMutableStateList()
//        Text(text = testtest.toList().toString(), color = genericTextColor.value)
        //test button
//        Button(onClick = {
//            gridDataList[0][0][0].value = "1"
//            gridDataList[0][0][1].value = "114.51.41.91"
//            gridDataList[0][0][2].value = "AS114514"
//            gridDataList[0][0][3].value = "[EXAMPLE-peers]"
//            gridDataList[0][1][0].value = "United States example.com"
//            gridDataList[0][2][0].value = "123.example.com"
//            gridDataList[0][2][1].value = " 123.45 ms / 234.56 ms / 345.67 ms"
//
//        }) {
//            Text("Update")
//        }
        //Select an ip and change
        if (multipleIps.isNotEmpty() && tracerouteThreadsIntList.none { it != 0 }) {
            //Fix crash caused by potential duplicated IPs
            val uniqueItems = multipleIps.distinctBy { it.value.trim() }
            if (uniqueItems.size != multipleIps.size) {
                multipleIps.clear()
                multipleIps.addAll(uniqueItems)
            }
            LazyColumn(
                modifier = Modifier
                    .border(1.dp, borderColor.value)
                    .fillMaxWidth()
            ) {
                itemsIndexed(
                    items = multipleIps,
                    key = { _, item -> item.value }) { _, multipleIPItem ->
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Button(
                            onClick = {
                                currentDomain.value = searchText.value
                                searchText.value = multipleIPItem.value
                                multipleIps.clear()
                                isButtonClicked.value = true

                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = buttonEnabledColor.value,
                                contentColor = buttonTextColor.value,
                                disabledContainerColor = buttonDisabledColor.value,
                                disabledContentColor = disabledContentColor.value
                            )
                        ) {
                            Text(multipleIPItem.value)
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
                    val arrangementForOneColumn =
                        remember { mutableStateOf(Arrangement.SpaceBetween) }
                    if (gridDataItem.size == 1) {
                        arrangementForOneColumn.value = Arrangement.Center
                    }
                    //Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = arrangementForOneColumn.value,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for ([colIndex, item] in gridDataItem.withIndex()) {
//                            var uGridIndex = remember { mutableIntStateOf(
//                                gridDataListItemIndex*100+gridDataIndex*10+colIndex) }
                            val colorForSpecialUse = remember {
                                mutableStateOf(genericTextColor.value)
                            }
                            colorForSpecialUse.value = genericTextColor.value
                            if (gridDataIndex == 0 && colIndex == 0) {
                                colorForSpecialUse.value = resultSNColor.value
                            }
                            if (gridDataIndex == 0 && (colIndex == 2 || colIndex == 3)) {
                                colorForSpecialUse.value = resultASColor.value
                            }
                            if (gridDataIndex == 2 && (colIndex == 1)) {
                                colorForSpecialUse.value = resultPingColor.value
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
                                                    if (!(gridDataIndex == 0 && colIndex == 0) && !(gridDataIndex == 2 && colIndex == 1)) {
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
                                    style = TextStyle(color = colorForSpecialUse.value)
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
    isButtonClicked: MutableState<Boolean>,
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
                    isButtonClicked.value = true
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
                onSearchResults.value = it
                val regex = """.*://?([^/]+)""".toRegex()
                val matchResult = regex.find(onSearchResults.value)
                onSearchResults.value = matchResult?.groups?.get(1)?.value ?: onSearchResults.value
                onSearchResults.value = onSearchResults.value.replace("\n", "").trim()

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





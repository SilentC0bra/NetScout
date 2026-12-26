package com.amir.netscout.feature.tools

import com.amir.netscout.*
import com.amir.netscout.ui.*
import com.amir.netscout.storage.CipherValues
import com.amir.netscout.feature.wifi.DiagnosePanel
import com.amir.netscout.feature.share.QrSharePanel
import androidx.compose.material.icons.filled.Star
import com.amir.netscout.feature.maps.*
import com.amir.netscout.feature.internet.*
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ln

fun toolName(id: String): String = when (id) {
    "diagnosis" -> t("Connection diagnosis", "تشخيص الاتصال", "Diagnostic de connexion")
    "ping" -> "Ping"
    "trace" -> "Traceroute"
    "dns" -> localized(com.amir.netscout.R.string.ns_163)
    "whois" -> "WHOIS"
    "ports" -> localized(com.amir.netscout.R.string.ns_198)
    "wol" -> "Wake-on-LAN"
    "http" -> localized(com.amir.netscout.R.string.ns_199)
    "router" -> localized(com.amir.netscout.R.string.ns_200)
    "ble" -> localized(com.amir.netscout.R.string.ns_201)
    "subnet" -> localized(com.amir.netscout.R.string.ns_202)
    "ssl" -> localized(com.amir.netscout.R.string.ns_203)
    "banner" -> localized(com.amir.netscout.R.string.ns_204)
    "dnsbench" -> localized(com.amir.netscout.R.string.ns_205)
    "channel" -> localized(com.amir.netscout.R.string.ns_206)
    "iplookup" -> localized(com.amir.netscout.R.string.ns_207)
    "vendor" -> localized(com.amir.netscout.R.string.ns_208)
    "traffic" -> localized(com.amir.netscout.R.string.ns_209)
    "floorplan" -> t("Wi-Fi floor plan", "خريطة الواي فاي في الدار", "Plan de couverture Wi-Fi")
    "heat" -> localized(com.amir.netscout.R.string.ns_210)
    "firewall" -> localized(com.amir.netscout.R.string.ns_017)
    "usage" -> localized(com.amir.netscout.R.string.ns_211)
    "radar" -> localized(com.amir.netscout.R.string.ns_212)
    "cameras" -> localized(com.amir.netscout.R.string.ns_213)
    "topology" -> localized(com.amir.netscout.R.string.ns_214)
    "security" -> localized(com.amir.netscout.R.string.ns_215)
    "history" -> localized(com.amir.netscout.R.string.ns_216)
    "qrshare" -> t("QR file transfer", "نقل الملفات بكود QR", "Transfert de fichiers par QR")
    "share" -> localized(com.amir.netscout.R.string.ns_217)
    else -> localized(com.amir.netscout.R.string.ns_218)
}

@Composable
fun ToolsTab(onOpen: (String) -> Unit) {
    val favoriteStar = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        Color(0xFFFFC83D)
    } else {
        Color(0xFFA36A00)
    }
    val favoritePrefs = remember(LocalContext.current) { CipherValues(AppStrings.context, "tools") }
    var favorites by remember { mutableStateOf(favoritePrefs.getStringSet("favorites", emptySet())) }
    val groups = listOf(
        localized(com.amir.netscout.R.string.ns_219) to listOf("diagnosis", "topology", "security", "history"),
        localized(com.amir.netscout.R.string.ns_220) to listOf("firewall", "usage", "radar", "cameras"),
        localized(com.amir.netscout.R.string.ns_221) to listOf("qrshare", "share"),
        localized(com.amir.netscout.R.string.ns_222) to listOf("floorplan", "heat", "channel", "router"),
        localized(com.amir.netscout.R.string.ns_223) to listOf(
            "dnsbench", "ssl", "subnet", "banner", "iplookup", "vendor", "traffic",
            "ping", "trace", "dns", "whois", "ports", "wol", "http", "ble", "pass"
        )
    )
    val all = groups.flatMap { it.second }
    val pinned = all.filter { it in favorites }
    val sections = if (pinned.isEmpty()) groups else listOf(t("Favorites", "المفضلة", "Favoris") to pinned) + groups
    LazyColumn {
        for ((section, entry) in sections.withIndex()) {
            val (title, ids) = entry
            val shown = if (pinned.isNotEmpty() && section > 0) ids.filterNot { it in favorites } else ids
            if (shown.isEmpty()) continue
            item {
                Text(title, Modifier.padding(16.dp, 16.dp, 16.dp, 4.dp),
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            items(shown) { id ->
                ListItem(headlineContent = { Text(toolName(id)) }, modifier = Modifier.clickable { onOpen(id) }, trailingContent = {
                    IconButton(onClick = {
                        favorites = if (id in favorites) favorites - id else favorites + id
                        favoritePrefs.edit().putStringSet("favorites", favorites).apply()
                    }) {
                        Icon(Icons.Default.Star,
                            if (id in favorites) t("Remove favorite", "نحّي من المفضلة", "Retirer des favoris") else t("Add favorite", "زيد للمفضلة", "Ajouter aux favoris"),
                            tint = if (id in favorites) favoriteStar else MaterialTheme.colorScheme.outline)
                    }
                })
                HorizontalDivider()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolScreen(id: String, info: NetInfo?, devices: List<Device>, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember {
        mutableStateOf(
            when (id) {
                "ports", "router" -> info?.gateway ?: ""
                "dns", "http", "whois", "ssl" -> "example.com"
                "subnet" -> info?.let { it.ip + "/" + it.prefix } ?: "192.168.1.0/24"
                "banner" -> info?.gateway ?: ""
                "ping", "trace" -> "1.1.1.1"
                else -> ""
            }
        )
    }
    var extra by remember { mutableStateOf(when (id) { "ports" -> "1-1024"; "banner" -> "80"; else -> "A" }) }
    var out by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun go(block: suspend () -> String) {
        busy = true; out = ""
        scope.launch { out = try { block() } catch (e: Exception) { "Error: ${e.message}" }; busy = false }
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(toolName(id)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }
        )
    }) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (id) {
                "diagnosis" -> DiagnosePanel()
                "pass" -> PasswordGen()
                "ble" -> BleTool()
                "floorplan" -> FloorPlan()
                "heat" -> HeatMap(info)
                "firewall" -> FirewallTool()
                "usage" -> UsageTool()
                "radar" -> RadarTool()
                "cameras" -> CameraTool(info, devices)
                "qrshare" -> QrSharePanel()
                "share" -> ShareTool(info)
                "traffic" -> TrafficTool()
                "topology" -> NetworkTopologyScreen(info, devices)
                "security" -> SecurityCenterScreen(devices)
                "history" -> NetworkHistoryScreen()
                "router", "dnsbench", "channel" -> Button(enabled = !busy, onClick = {
                    go {
                        when (id) {
                            "router" -> Tools.routerCheck(ctx, info)
                            "dnsbench" -> Tools.dnsBench(info)
                            else -> Tools.channelAdvice(ctx)
                        }
                    }
                }) { Text(localized(com.amir.netscout.R.string.ns_224)) }
                else -> {
                    OutlinedTextField(
                        input, { input = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = {
                            Text(
                                when (id) {
                                    "wol", "vendor" -> "MAC"
                                    "subnet" -> "CIDR"
                                    "iplookup" -> localized(com.amir.netscout.R.string.ns_225)
                                    else -> localized(com.amir.netscout.R.string.ns_226)
                                }
                            )
                        }
                    )
                    if (id == "dns") Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (ty in listOf("A", "AAAA", "MX", "TXT", "NS")) {
                            FilterChip(selected = extra == ty, onClick = { extra = ty }, label = { Text(ty) })
                        }
                    }
                    if (id == "ports" || id == "banner") OutlinedTextField(
                        extra, { extra = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(if (id == "ports") localized(com.amir.netscout.R.string.ns_227) else localized(com.amir.netscout.R.string.ns_228)) }
                    )
                    Button(enabled = !busy && (input.isNotBlank() || id == "iplookup"), onClick = {
                        val h = input.trim()
                        when (id) {
                            "ping" -> go { Tools.ping(h) }
                            "trace" -> {
                                busy = true; out = ""
                                scope.launch { Tools.trace(h) { out += it + "\n" }; busy = false }
                            }
                            "dns" -> go { Tools.dns(h, extra) }
                            "whois" -> go { Tools.whois(h) }
                            "http" -> go { Tools.http(h) }
                            "ports" -> go {
                                val ps = Tools.parsePorts(extra)
                                val open = Tools.scanPorts(h, ps)
                                "Scanned ${ps.size} ports\n" +
                                    (if (open.isEmpty()) "No open ports" else open.joinToString("\n") { "$it  ${Net.ports[it] ?: ""}" })
                            }
                            "wol" -> go { Tools.wol(h, info?.let { Net.broadcast(it) } ?: "255.255.255.255") }
                            "subnet" -> go { Tools.subnet(h) }
                            "ssl" -> go { Tools.ssl(h) }
                            "banner" -> go { Tools.banner(h, extra.trim().toIntOrNull() ?: 80) }
                            "iplookup" -> go { Tools.ipLookup(h) }
                            "vendor" -> go { Vendor.describe(ctx, h) }
                            else -> {}
                        }
                    }) { Text(localized(com.amir.netscout.R.string.ns_224)) }
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Out(out)
        }
    }
}

@Composable
fun PasswordGen() {
    val clip = LocalClipboardManager.current
    var len by remember { mutableFloatStateOf(20f) }
    var up by remember { mutableStateOf(true) }
    var low by remember { mutableStateOf(true) }
    var dig by remember { mutableStateOf(true) }
    var sym by remember { mutableStateOf(true) }
    var pwd by remember { mutableStateOf("") }
    fun gen() {
        val pools = mutableListOf<String>()
        if (up) pools.add("ABCDEFGHJKLMNPQRSTUVWXYZ")
        if (low) pools.add("abcdefghijkmnopqrstuvwxyz")
        if (dig) pools.add("23456789")
        if (sym) pools.add("!@#\$%^&*()-_=+[]{};:,.?")
        if (pools.isEmpty()) { pwd = ""; return }
        val r = SecureRandom()
        val all = pools.joinToString("")
        val chars = MutableList(len.toInt()) { all[r.nextInt(all.length)] }
        for ((i, p) in pools.withIndex()) if (i < chars.size) chars[i] = p[r.nextInt(p.length)]
        chars.shuffle(r)
        pwd = chars.joinToString("")
    }
    val poolSize = (if (up) 24 else 0) + (if (low) 25 else 0) + (if (dig) 8 else 0) + (if (sym) 22 else 0)
    val bits = if (poolSize > 0) (len.toInt() * ln(poolSize.toDouble()) / ln(2.0)).toInt() else 0
    Text(localized(com.amir.netscout.R.string.ns_229) + len.toInt())
    Slider(len, { len = it }, valueRange = 8f..64f)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        FilterChip(up, { up = !up }, { Text("A-Z") })
        FilterChip(low, { low = !low }, { Text("a-z") })
        FilterChip(dig, { dig = !dig }, { Text("0-9") })
        FilterChip(sym, { sym = !sym }, { Text("#$%") })
    }
    Button(onClick = { gen() }) { Text(localized(com.amir.netscout.R.string.ns_230)) }
    if (pwd.isNotEmpty()) {
        SelectionContainer { Text(pwd, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleMedium) }
        Text(localized(com.amir.netscout.R.string.ns_231) + "$bits bits", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = { clip.setText(AnnotatedString(pwd)) }) { Text(localized(com.amir.netscout.R.string.ns_232)) }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun BleTool() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<Ble>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    fun start() {
        busy = true
        scope.launch { list = Tools.bleScan(ctx); busy = false }
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { start() }
    Button(enabled = !busy, onClick = {
        val req = mutableListOf<String>()
        if (android.os.Build.VERSION.SDK_INT >= 31) req.add(Manifest.permission.BLUETOOTH_SCAN)
            else req.addAll(listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
        perm.launch(req.toTypedArray())
    }) { Text(localized(com.amir.netscout.R.string.ns_233)) }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    for (b in list) KV(b.name.ifBlank { b.addr }, "${b.rssi} dBm")
}

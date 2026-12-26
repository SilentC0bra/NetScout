package com.amir.netscout.feature.devices

import com.amir.netscout.*
import com.amir.netscout.R
import com.amir.netscout.ui.*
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DevicesTab(
    devices: List<Device>,
    scanning: Boolean,
    info: NetInfo?,
    onScan: () -> Unit,
    onOpen: (Device) -> Unit
) {
    val ctxTick = Store.tick
    var query by remember { mutableStateOf("") }
    val input = query.trim()
    val filtered = if (input.isEmpty()) devices else devices.filter {
        it.ip.contains(input, true) || it.host.contains(input, true) ||
            it.mac.contains(input, true) || it.vendor.contains(input, true) || Store.meta[Store.key(it)]?.nick?.contains(input, true) == true
    }
    Column {
        if (scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
        Card(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(localized(com.amir.netscout.R.string.ns_141), style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary)
                        Text(info?.ssid?.takeIf { it != "—" } ?: if (info != null) localized(R.string.ns_244) else localized(R.string.ns_002),
                            style = MaterialTheme.typography.titleLarge)
                    }
                    FilledTonalButton(onClick = onScan, enabled = !scanning && info != null) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (scanning) localized(com.amir.netscout.R.string.ns_142) else localized(com.amir.netscout.R.string.ns_143))
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NetworkBadge("${devices.size} ${localized(R.string.ns_123)}", Icons.Default.Info)
                    NetworkBadge(info?.gateway?.ifBlank { null } ?: localized(R.string.ns_144), Icons.Default.Home)
                }
                Text(
                    if (info != null) t("Local IP: ${info.ip} · Signal: ${info.rssi} dBm", "عنوان IP: ${info.ip} · الإشارة: ${info.rssi} dBm", "IP locale : ${info.ip} · Signal : ${info.rssi} dBm")
                    else localized(com.amir.netscout.R.string.ns_145),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            singleLine = true,
            placeholder = { Text(localized(com.amir.netscout.R.string.ns_146)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) ({
                IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, contentDescription = localized(com.amir.netscout.R.string.ns_147)) }
            }) else null
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "${filtered.size} / ${devices.size} " + localized(com.amir.netscout.R.string.ns_123),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(androidx.compose.ui.Alignment.CenterVertically)
            )
            if (ctxTick >= 0 && info?.networkId != null && !Store.baseline(info.networkId) && devices.isNotEmpty()) {
                TextButton(onClick = { Store.trustAll(devices.toList()) }) {
                    Text(localized(com.amir.netscout.R.string.ns_148))
                }
            }
        }
        if (devices.isEmpty() && !scanning) Text(localized(R.string.ns_013), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn {
            items(filtered.sortedBy { Net.ipToLong(it.ip) }) { d ->
                val m = Store.metaFor(d)
                val nick = m.nick
                val tag = when {
                    d.isSelf -> localized(com.amir.netscout.R.string.ns_040)
                    d.isGateway -> localized(com.amir.netscout.R.string.ns_006)
                    d.kind == "camera" -> localized(com.amir.netscout.R.string.ns_149)
                    Store.baseline(info?.networkId) && !m.trusted -> localized(com.amir.netscout.R.string.ns_150)
                    else -> null
                }
                ListItem(
                    overlineContent = if (tag != null) { { Text(tag) } } else null,
                    headlineContent = { Text(nick.ifBlank { d.host.ifBlank { d.ip } }) },
                    supportingContent = { Text(d.ip + " · " + kindLabel(d.kind) + (if (d.vendor.isNotBlank()) " · " + d.vendor else "")) },
                    trailingContent = { Text(if (d.pingMs >= 0) "${d.pingMs} ms" else "") },
                    modifier = Modifier.clickable { onOpen(d) }
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun NetworkBadge(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceDetail(d: Device, info: NetInfo?, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val m = Store.metaFor(d)
    var nick by remember { mutableStateOf(m.nick) }
    var note by remember { mutableStateOf(m.note) }
    var mac by remember { mutableStateOf(m.mac.ifEmpty { d.mac }) }
    var trusted by remember { mutableStateOf(m.trusted) }
    var out by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun go(block: suspend () -> String) {
        busy = true; out = ""
        scope.launch { out = try { block() } catch (e: Exception) { "Error: ${e.message}" }; busy = false }
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(nick.ifBlank { d.host.ifBlank { d.ip } }) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }
        )
    }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            KV("IP", d.ip)
            if (d.host.isNotBlank()) KV(localized(com.amir.netscout.R.string.ns_037), d.host)
            KV(localized(com.amir.netscout.R.string.ns_039), kindLabel(d.kind))
            if (d.vendor.isNotBlank()) KV(localized(com.amir.netscout.R.string.ns_038), d.vendor)
            if (d.info.isNotBlank()) KV("UPnP", d.info)
            KV(localized(com.amir.netscout.R.string.ns_151), fmtTime(m.first))
            KV(localized(com.amir.netscout.R.string.ns_152), fmtTime(m.last))
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nick, { nick = it; m.nick = it; Store.touch() }, Modifier.fillMaxWidth(),
                    label = { Text(localized(com.amir.netscout.R.string.ns_153)) }, singleLine = true)
                OutlinedTextField(note, { note = it; m.note = it; Store.touch() }, Modifier.fillMaxWidth(),
                    label = { Text(localized(com.amir.netscout.R.string.ns_154)) })
                OutlinedTextField(mac, { mac = it; m.mac = it; Store.touch() }, Modifier.fillMaxWidth(),
                    label = { Text("MAC (AA:BB:CC:DD:EE:FF)") }, singleLine = true)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(localized(com.amir.netscout.R.string.ns_155), Modifier.weight(1f))
                    Switch(trusted, { trusted = it; m.trusted = it; Store.touch() }, enabled = d.networkId != null)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !busy, onClick = { go { Tools.ping(d.ip) } }) { Text("Ping") }
                    OutlinedButton(enabled = !busy, onClick = {
                        go {
                            val o = Net.portScan(d.ip)
                            if (o.isEmpty()) localized(com.amir.netscout.R.string.ns_156)
                            else o.joinToString("\n") { "${it.first}  ${it.second}" }
                        }
                    }) { Text(localized(com.amir.netscout.R.string.ns_157)) }
                    OutlinedButton(enabled = !busy, onClick = {
                        busy = true; out = ""
                        scope.launch { Tools.trace(d.ip) { out += it + "\n" }; busy = false }
                    }) { Text("Traceroute") }
                    OutlinedButton(enabled = !busy, onClick = { go { Tools.http(d.ip) } }) { Text("HTTPS") }
                    OutlinedButton(enabled = !busy && mac.isNotBlank(), onClick = {
                        go { Tools.wol(mac, info?.let { Net.broadcast(it) } ?: "255.255.255.255") }
                    }) { Text("Wake-on-LAN") }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Out(out)
            }
        }
    }
}

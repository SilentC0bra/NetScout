package com.amir.netscout

import com.amir.netscout.feature.firewall.DailyWindow
import java.time.DayOfWeek
import com.amir.netscout.feature.firewall.DomainRules
import com.amir.netscout.feature.firewall.UsageAlerts
import com.amir.netscout.ui.KV
import com.amir.netscout.ui.Out

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections
import java.util.Locale

fun fmtBytes(b: Long): String = when {
    b >= (1L shl 30) -> String.format(Locale.US, "%.2f GB", b / 1073741824.0)
    b >= (1L shl 20) -> String.format(Locale.US, "%.1f MB", b / 1048576.0)
    b >= (1L shl 10) -> String.format(Locale.US, "%.0f KB", b / 1024.0)
    else -> "$b B"
}

// ---------------- Firewall ----------------

@Composable
fun FirewallTool() {
    val ctx = LocalContext.current
    var enabled by remember { mutableStateOf(FirewallStore.enabled(ctx)) }
    var blocked by remember { mutableStateOf(FirewallStore.blocked(ctx)) }
    var scheduled by remember { mutableStateOf(FirewallStore.scheduled(ctx)) }
    var dns by remember { mutableStateOf(FirewallStore.dnsMode(ctx)) }
    var windows by remember { mutableStateOf(FirewallStore.windows(ctx)) }
    var day by remember { mutableStateOf(DayOfWeek.MONDAY) }
    fun viewTime(m: Int) = String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
    var start by remember { mutableStateOf(viewTime(windows.byDay[day]?.start ?: 1320)) }
    var end by remember { mutableStateOf(viewTime(windows.byDay[day]?.end ?: 420)) }
    var domains by remember { mutableStateOf(FirewallStore.domains(ctx).sorted().joinToString("\n")) }
    var status by remember { mutableStateOf("") }
    fun restart() { if (enabled && !Firewall.apply(ctx)) FirewallStore.fault = true }

    var query by remember { mutableStateOf("") }
    var showSystem by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var log by remember { mutableStateOf<List<Attempt>>(emptyList()) }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { Apps.list(ctx) } }
    LaunchedEffect(Unit) {
        while (true) {
            log = FirewallStore.snapshot()
            delay(1500)
        }
    }
    fun startFirewall() {
        FirewallStore.setEnabled(ctx, true)
        enabled = true
        restart()
    }
    val vpn = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            startFirewall()
        }
    }
    fun turnOn() {
        val i = VpnService.prepare(ctx)
        if (i == null) startFirewall() else vpn.launch(i)
    }
    fun turnOff() { FirewallStore.setEnabled(ctx, false); enabled = false; Firewall.stop(ctx) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        val headline = if (FirewallStore.fault) localized(com.amir.netscout.R.string.ns_056)
        else if (FirewallStore.running) localized(com.amir.netscout.R.string.ns_057)
        else if (enabled) localized(com.amir.netscout.R.string.ns_058) else localized(com.amir.netscout.R.string.ns_059)
        Text(localized(com.amir.netscout.R.string.ns_060) + " · " + headline, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(enabled, { if (it) turnOn() else turnOff() })
    }
    Text(localized(com.amir.netscout.R.string.ns_061), style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(!dns, { if (dns) { dns = false; status = ""; FirewallStore.setDnsMode(ctx, false); restart() } }, { Text(localized(com.amir.netscout.R.string.ns_062)) })
        FilterChip(dns, { if (!dns) { dns = true; status = ""; FirewallStore.setDnsMode(ctx, true); restart() } }, { Text(localized(com.amir.netscout.R.string.ns_063)) })
    }
    if (dns) {
        Text(localized(com.amir.netscout.R.string.ns_064), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(domains, { if (it.length <= 64_000) domains = it }, Modifier.fillMaxWidth(),
            minLines = 3, maxLines = 6, label = { Text(localized(com.amir.netscout.R.string.ns_065)) })
        Button(onClick = {
            try {
                val rules = DomainRules.parse(domains)
                FirewallStore.setDomains(ctx, rules)
                restart()
                status = localized(com.amir.netscout.R.string.ns_066)
            } catch (_: IllegalArgumentException) { status = localized(com.amir.netscout.R.string.ns_067) }
        }) { Text(localized(com.amir.netscout.R.string.ns_068)) }
        if (status.isNotEmpty()) Text(status)
        return
    }
    Text(t("Weekly schedule", "الجدول الأسبوعي", "Horaire hebdomadaire"), style = MaterialTheme.typography.titleSmall)
    Text(t("Choose a day and save its time. Overnight windows end the next morning.",
        "اختار نهار واحفظ الساعات. الفترة الليلية تكمل حتى صباح الغد.",
        "Choisissez un jour et enregistrez l’heure. Un créneau de nuit se termine le lendemain."),
        style = MaterialTheme.typography.bodySmall)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DayOfWeek.values().forEach { option ->
            val label = option.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault())
            FilterChip(option == day, { day = option; status = "";
                start = viewTime(windows.byDay[day]?.start ?: 1320); end = viewTime(windows.byDay[day]?.end ?: 420)
            }, { Text(if (option in windows.byDay) "$label •" else label) })
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(start, { start = it.take(5) }, Modifier.weight(1f), singleLine = true, label = { Text(localized(R.string.ns_070)) })
        OutlinedTextField(end, { end = it.take(5) }, Modifier.weight(1f), singleLine = true, label = { Text(localized(R.string.ns_071)) })
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            val from = DailyWindow.minute(start); val to = DailyWindow.minute(end)
            if (from == null || to == null || from == to) status = localized(R.string.ns_072)
            else { FirewallStore.setWindow(ctx, day, DailyWindow(from, to)); windows = FirewallStore.windows(ctx); restart()
                status = t("Saved for this day.", "تحفظ لهذا النهار.", "Enregistré pour ce jour.") }
        }) { Text(localized(R.string.ns_074)) }
        TextButton(onClick = { FirewallStore.setWindow(ctx, day, null); windows = FirewallStore.windows(ctx); restart()
            status = t("No schedule for this day.", "ما كاش جدول لهذا النهار.", "Aucun horaire pour ce jour.") }, enabled = day in windows.byDay) {
            Text(t("Clear day", "مسح النهار", "Effacer ce jour"))
        }
    }
    if (status.isNotEmpty()) Text(status)
    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(localized(com.amir.netscout.R.string.ns_075)) })
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(localized(com.amir.netscout.R.string.ns_076), Modifier.weight(1f))
        Switch(showSystem, { showSystem = it })
    }
    val shown = apps.filter {
        (showSystem || !it.system) && (query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true))
    }.take(150)
    for (a in shown) {
        ListItem(
            headlineContent = { Text(a.label) },
            supportingContent = {
                Column {
                    Text(a.pkg, style = MaterialTheme.typography.labelSmall)
                    FilterChip(a.pkg in scheduled, onClick = {
                        FirewallStore.setScheduled(ctx, a.pkg, a.pkg !in scheduled)
                        scheduled = FirewallStore.scheduled(ctx)
                        restart()
                    }, label = { Text(localized(com.amir.netscout.R.string.ns_077)) })
                }
            },
            trailingContent = {
                Switch(a.pkg in blocked, { on ->
                    FirewallStore.setBlocked(ctx, a.pkg, on)
                    blocked = FirewallStore.blocked(ctx)
                    restart()
                })
            }
        )
    }
    if (log.isNotEmpty()) {
        Text(localized(com.amir.netscout.R.string.ns_078), style = MaterialTheme.typography.titleSmall)
        for (x in log.take(30)) {
            val name = apps.firstOrNull { it.pkg == x.pkg }?.label ?: x.pkg
            Text("${x.count}×  $name → ${x.dst}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = { FirewallStore.clear(); log = emptyList() }) { Text(localized(com.amir.netscout.R.string.ns_079)) }
    }
}

// ---------------- Per-app usage ----------------

@Composable
fun UsageTool() {
    val ctx = LocalContext.current
    var has by remember { mutableStateOf(Usage.hasAccess(ctx)) }
    var days by remember { mutableIntStateOf(0) }
    var list by remember { mutableStateOf<List<AppUse>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var blocked by remember { mutableStateOf(FirewallStore.blocked(ctx)) }
    LaunchedEffect(days, has) {
        if (has) {
            busy = true
            list = withContext(Dispatchers.IO) { Usage.query(ctx, days) }
            busy = false
        }
    }
    if (!has) {
        Text(
            localized(com.amir.netscout.R.string.ns_080),
            style = MaterialTheme.typography.bodySmall
        )
        Button(onClick = { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) {
            Text(localized(com.amir.netscout.R.string.ns_081))
        }
        OutlinedButton(onClick = { has = Usage.hasAccess(ctx) }) { Text(localized(com.amir.netscout.R.string.ns_082)) }
        return
    }
    var threshold by remember { mutableIntStateOf(UsageAlerts.limit(ctx)) }
    val notice = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    Text(localized(com.amir.netscout.R.string.ns_083), style = MaterialTheme.typography.titleMedium)
    Text(localized(com.amir.netscout.R.string.ns_084), style = MaterialTheme.typography.bodySmall)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UsageAlerts.limits.forEach { limit ->
            FilterChip(threshold == limit, onClick = {
                UsageAlerts.set(ctx, limit); threshold = limit
                if (limit != 0 && android.os.Build.VERSION.SDK_INT >= 33) notice.launch(Manifest.permission.POST_NOTIFICATIONS)
            }, label = { Text(if (limit == 0) localized(com.amir.netscout.R.string.ns_059) else "$limit MiB") })
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0 to localized(com.amir.netscout.R.string.ns_085), 7 to localized(com.amir.netscout.R.string.ns_086), 30 to localized(com.amir.netscout.R.string.ns_087)).forEach { (d, l) ->
            FilterChip(days == d, { days = d }, { Text(l) })
        }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    Text(localized(com.amir.netscout.R.string.ns_088),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    for (u in list) {
        val isBlocked = u.pkg in blocked
        ListItem(
            headlineContent = { Text(u.label) },
            supportingContent = { Text("Wi-Fi ${fmtBytes(u.wifi)} · " + localized(com.amir.netscout.R.string.ns_089) + fmtBytes(u.mobile)) },
            trailingContent = { Text(if (isBlocked) "🚫" else fmtBytes(u.wifi + u.mobile)) },
            modifier = Modifier.clickable(enabled = u.pkg.isNotEmpty()) {
                FirewallStore.setBlocked(ctx, u.pkg, !isBlocked)
                blocked = FirewallStore.blocked(ctx)
                if (FirewallStore.enabled(ctx)) Firewall.apply(ctx)
            }
        )
    }
}

// ---------------- Radar ----------------

data class SeenHit(val hit: RadarHit, val first: Long, val last: Long, val count: Int)

private fun effSev(s: SeenHit): Int =
    if (s.hit.key.startsWith("ble:") && (s.last - s.first) > 10 * 60_000L) 2 else s.hit.severity

@Composable
fun RadarTool() {
    val ctx = LocalContext.current
    val seen = remember { mutableStateMapOf<String, SeenHit>() }
    var watching by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var rounds by remember { mutableIntStateOf(0) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { watching = true }
    LaunchedEffect(watching) {
        while (watching) {
            busy = true
            val hits = Tools.radarScan(ctx)
            val now = System.currentTimeMillis()
            for (h in hits) {
                val o = seen[h.key]
                seen[h.key] = SeenHit(h, o?.first ?: now, now, (o?.count ?: 0) + 1)
            }
            rounds++
            busy = false
            delay(3000)
        }
    }
    Text(
        localized(com.amir.netscout.R.string.ns_090),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Button(onClick = {
        if (watching) watching = false else {
            val req = mutableListOf<String>()
            if (android.os.Build.VERSION.SDK_INT >= 31) req.add(Manifest.permission.BLUETOOTH_SCAN)
            else req.addAll(listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            perm.launch(req.toTypedArray())
        }
    }) { Text(if (watching) localized(com.amir.netscout.R.string.ns_091) else localized(com.amir.netscout.R.string.ns_092)) }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (rounds > 0 && seen.isEmpty()) Text(localized(com.amir.netscout.R.string.ns_093))
    val sorted = seen.values.sortedWith(compareByDescending<SeenHit> { effSev(it) }.thenBy { it.first })
    for (s in sorted) {
        val mins = (s.last - s.first) / 60_000L
        ListItem(
            overlineContent = {
                Text(when (effSev(s)) { 2 -> "⚠ " + localized(com.amir.netscout.R.string.ns_094); 1 -> localized(com.amir.netscout.R.string.ns_095); else -> localized(com.amir.netscout.R.string.ns_096) })
            },
            headlineContent = { Text(s.hit.title) },
            supportingContent = { Text(s.hit.detail + " · " + localized(com.amir.netscout.R.string.ns_097) + mins + localized(com.amir.netscout.R.string.ns_098) + " · " + s.count + "×") }
        )
    }
}

// ---------------- Camera finder ----------------

@Composable
fun CameraTool(info: NetInfo?, devices: List<Device>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf(devices.filter { it.kind == "camera" }) }
    var busy by remember { mutableStateOf(false) }
    var scanned by remember { mutableStateOf(false) }
    Text(
        localized(com.amir.netscout.R.string.ns_099),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Button(enabled = !busy && info != null, onClick = {
        busy = true
        found = emptyList()
        scope.launch {
            val list = Collections.synchronizedList(mutableListOf<Device>())
            Net.scan(ctx, info!!) { if (it.kind == "camera") list.add(it) }
            found = list.toList().sortedBy { Net.ipToLong(it.ip) }
            scanned = true
            busy = false
        }
    }) { Text(localized(com.amir.netscout.R.string.ns_100)) }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (scanned && found.isEmpty()) Text(localized(com.amir.netscout.R.string.ns_101))
    for (d in found) {
        ListItem(
            overlineContent = { Text("📷 " + localized(com.amir.netscout.R.string.ns_052)) },
            headlineContent = { Text(d.host.ifBlank { d.ip }) },
            supportingContent = { Text((d.ip + " · " + d.vendor + "\n" + d.info).trim()) },
            trailingContent = {
                TextButton(onClick = {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://" + d.ip)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Text(localized(com.amir.netscout.R.string.ns_102)) }
            }
        )
    }
}

// ---------------- File sharing ----------------

@Composable
fun ShareTool(info: NetInfo?) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var receive by remember { mutableStateOf(false) }
    var peers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var pending by remember { mutableStateOf<Incoming?>(null) }
    var received by remember { mutableStateOf<List<String>>(emptyList()) }
    var target by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(0f) }
    var sending by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { Share.stop() } }
    LaunchedEffect(Unit) {
        while (true) {
            peers = HashMap(Share.peers)
            pending = Share.pending
            received = Share.received.toList()
            delay(800)
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty() && target.isNotBlank()) {
            sending = true
            scope.launch {
                for (u in uris) {
                    progress = 0f
                    status = try {
                        localized(com.amir.netscout.R.string.ns_103) + Share.send(ctx, target.trim(), u) { progress = it }
                    } catch (e: Exception) { "✖ " + (e.message ?: "error") }
                }
                sending = false
            }
        }
    }
    Text(
        localized(com.amir.netscout.R.string.ns_104),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(localized(com.amir.netscout.R.string.ns_105), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(receive, { receive = it; if (it) Share.start(ctx, info) else Share.stop() })
    }
    Text(localized(com.amir.netscout.R.string.ns_106), style = MaterialTheme.typography.titleSmall)
    if (peers.isEmpty()) Text(localized(com.amir.netscout.R.string.ns_107),
        style = MaterialTheme.typography.bodySmall)
    for ((ip, name) in peers) {
        ListItem(
            headlineContent = { Text(name) },
            supportingContent = { Text(ip) },
            trailingContent = { RadioButton(target == ip, { target = ip }) },
            modifier = Modifier.clickable { target = ip }
        )
    }
    OutlinedTextField(target, { target = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(localized(com.amir.netscout.R.string.ns_108)) })
    Button(enabled = target.isNotBlank() && !sending, onClick = { picker.launch("*/*") }) { Text(localized(com.amir.netscout.R.string.ns_109)) }
    if (sending) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
    if (status.isNotEmpty()) Text(status)
    if (received.isNotEmpty()) {
        Text(localized(com.amir.netscout.R.string.ns_110), style = MaterialTheme.typography.titleSmall)
        for (p in received.take(20)) {
            val f = File(p)
            ListItem(
                headlineContent = { Text(f.name) },
                supportingContent = { Text(fmtBytes(f.length())) },
                trailingContent = {
                    TextButton(onClick = {
                        try {
                            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"
                            ctx.startActivity(
                                Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (e: Exception) { }
                    }) { Text(localized(com.amir.netscout.R.string.ns_102)) }
                }
            )
        }
    }
    pending?.let { inc ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(localized(com.amir.netscout.R.string.ns_111)) },
            text = { Text(inc.from + "\n" + inc.name + " (" + fmtBytes(inc.size) + ")") },
            confirmButton = { TextButton(onClick = { inc.decision.complete(true) }) { Text(localized(com.amir.netscout.R.string.ns_112)) } },
            dismissButton = { TextButton(onClick = { inc.decision.complete(false) }) { Text(localized(com.amir.netscout.R.string.ns_113)) } }
        )
    }
}

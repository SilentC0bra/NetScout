package com.amir.netscout.feature.wifi

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.amir.netscout.Ap
import com.amir.netscout.Net
import com.amir.netscout.NetInfo
import com.amir.netscout.R
import com.amir.netscout.localized
import com.amir.netscout.ui.KV
import kotlinx.coroutines.launch

@Composable
fun WifiTab(i: NetInfo?, onDiagnosis: () -> Unit) {
    val ctx = LocalContext.current
    val addresses = Net.wifiAddresses(ctx)
    val scanner = remember(ctx) { NearbyWifiScanner(ctx) }
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<WifiScanOutcome<Ap>?>(null) }
    val aps = result?.results.orEmpty()
    val start = {
        if (!scanning) {
            scanning = true
            result = null
            scope.launch {
                try { result = scanner.scan() }
                finally { scanning = false }
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        // Android can report the permission as already granted or auto-denied; re-check actual state.
        val issue = scanner.preflight()
        if (issue == null) start() else result = WifiScanOutcome(issue)
    }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        WifiHealth(i, onDiagnosis)
        if (i == null && addresses == null) {
            Text(localized(R.string.ns_234), Modifier.padding(16.dp))
        } else if (i != null) {
            KV(localized(R.string.ns_235), i.ssid)
            KV(localized(R.string.ns_236), i.ip + "/" + i.prefix)
            KV(localized(R.string.ns_006), i.gateway)
            KV("DNS", i.dns)
            KV(localized(R.string.ns_237), "${i.speedMbps} Mbps")
            KV(localized(R.string.ns_169), "${i.rssi} dBm")
            KV(localized(R.string.ns_238), "${i.freqMhz} MHz")
        }
        addresses?.let { connection ->
            connection.ipv6.forEach { KV(localized(R.string.ns_239), it) }
            connection.gatewayV6?.let { KV(localized(R.string.ns_240), it) }
            if (i == null && connection.dns.isNotEmpty()) KV("DNS", connection.dns.joinToString())
        }
        Button(onClick = {
            when (val issue = scanner.preflight()) {
                null -> start()
                WifiScanStatus.NEED_PERMISSION -> {
                    result = null
                    permission.launch(scanner.locationPermissions)
                }
                else -> result = WifiScanOutcome(issue)
            }
        }, enabled = !scanning, modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)) {
            Text(localized(if (scanning) R.string.wifi_scan_running else R.string.ns_241))
        }
        if (scanning) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        }
        result?.let { outcome ->
            val message = when (outcome.status) {
                WifiScanStatus.NEED_PERMISSION -> R.string.wifi_scan_permission
                WifiScanStatus.LOCATION_OFF -> R.string.wifi_scan_location_off
                WifiScanStatus.WIFI_OFF -> R.string.wifi_scan_wifi_off
                WifiScanStatus.UNAVAILABLE -> R.string.wifi_scan_unavailable
                WifiScanStatus.CACHED -> R.string.wifi_scan_cached
                WifiScanStatus.NOT_STARTED -> R.string.wifi_scan_not_started
                WifiScanStatus.FAILED -> R.string.wifi_scan_failed
                WifiScanStatus.TIMED_OUT -> R.string.wifi_scan_timeout
                WifiScanStatus.FRESH -> if (aps.isEmpty()) R.string.wifi_scan_empty else null
            }
            if (message != null) {
                Text(localized(message), Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
            }
            val settings = when (outcome.status) {
                WifiScanStatus.NEED_PERMISSION -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                WifiScanStatus.LOCATION_OFF -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                WifiScanStatus.WIFI_OFF -> Intent(Settings.ACTION_WIFI_SETTINGS)
                else -> null
            }
            if (settings != null) TextButton(onClick = {
                try { ctx.startActivity(settings) } catch (_: ActivityNotFoundException) { }
            }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(localized(R.string.wifi_scan_settings))
            }
        }
        if (aps.isNotEmpty()) {
            val busy = aps.groupBy { it.channel }.entries.sortedBy { it.key }
                .joinToString("   ") { "ch${it.key}: ${it.value.size}" }
            Text(localized(R.string.ns_242) + busy, Modifier.padding(horizontal = 16.dp))
        }
        for (a in aps) {
            ListItem(
                headlineContent = { Text(a.ssid.ifBlank { localized(R.string.wifi_scan_hidden) }) },
                supportingContent = { Text("ch${a.channel} · ${a.freq} MHz · ${a.sec}") },
                trailingContent = { Text("${a.level} dBm") }
            )
            LinearProgressIndicator(
                progress = { ((a.level + 100) / 60f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
        }
    }
}

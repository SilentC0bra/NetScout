package com.amir.netscout

import com.amir.netscout.ui.KV
import com.amir.netscout.ui.Out

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NetworkTopologyScreen(
    info: NetInfo?,
    devices: List<Device>
) {
    val primary = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.outlineVariant
    val shown = devices.take(12)
    Column(Modifier.fillMaxSize()) {
        Text(
            localized(com.amir.netscout.R.string.ns_000),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(localized(com.amir.netscout.R.string.ns_001), style = MaterialTheme.typography.labelMedium, color = primary)
                Canvas(Modifier.fillMaxWidth().height(210.dp)) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = minOf(size.width * 0.36f, size.height * 0.39f)
                    val count = maxOf(1, shown.size)
                    shown.indices.forEach { index ->
                        val angle = (2.0 * Math.PI * index / count) - Math.PI / 2.0
                        val p = Offset(
                            center.x + cos(angle).toFloat() * radius,
                            center.y + sin(angle).toFloat() * radius
                        )
                        drawLine(line, center, p, strokeWidth = 2.dp.toPx())
                        drawCircle(
                            color = when {
                                shown[index].isSelf -> Color(0xFF16A34A)
                                shown[index].isGateway -> Color(0xFF2563EB)
                                Store.baseline(shown[index].networkId) && !Store.metaFor(shown[index]).trusted -> Color(0xFFDC6B35)
                                else -> primary
                            },
                            radius = 9.dp.toPx(),
                            center = p
                        )
                    }
                    drawCircle(Color(0xFF2563EB), 19.dp.toPx(), center)
                }
                Text(info?.ssid?.takeIf { it != "—" } ?: localized(com.amir.netscout.R.string.ns_002),
                    style = MaterialTheme.typography.titleMedium)
                Text("${devices.size} " + localized(com.amir.netscout.R.string.ns_003),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (devices.isEmpty()) {
            Text(localized(com.amir.netscout.R.string.ns_004),
                Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(localized(com.amir.netscout.R.string.ns_005), Modifier.padding(start = 16.dp, top = 14.dp),
                style = MaterialTheme.typography.titleSmall)
            devices.sortedBy { Net.ipToLong(it.ip) }.take(40).forEach { d ->
                ListItem(
                    headlineContent = { Text(Store.metaFor(d).nick.ifBlank { d.host.ifBlank { d.ip } }) },
                    supportingContent = { Text("${d.ip} · ${kindLabel(d.kind)}", fontFamily = FontFamily.Monospace) },
                    trailingContent = { Text(if (d.isGateway) localized(com.amir.netscout.R.string.ns_006) else if (d.isSelf) localized(com.amir.netscout.R.string.ns_007) else "${d.pingMs} ms") }
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun SecurityCenterScreen(devices: List<Device>) {
    val context = LocalContext.current
    val firewallEnabled = FirewallStore.enabled(context)
    val unknown = devices.filter { !it.isSelf && !it.isGateway && Store.baseline(it.networkId) && !Store.metaFor(it).trusted }
    val hasBaseline = devices.any { Store.baseline(it.networkId) }
    val checks = listOf(
        Triple(hasBaseline, localized(com.amir.netscout.R.string.ns_008),
            if (hasBaseline) localized(com.amir.netscout.R.string.ns_009)
            else localized(com.amir.netscout.R.string.ns_010)),
        Triple(devices.isNotEmpty(), localized(com.amir.netscout.R.string.ns_011),
            if (devices.isNotEmpty()) "${devices.size} " + localized(com.amir.netscout.R.string.ns_012)
            else localized(com.amir.netscout.R.string.ns_013)),
        Triple(unknown.isEmpty(), localized(com.amir.netscout.R.string.ns_014),
            if (unknown.isEmpty()) localized(com.amir.netscout.R.string.ns_015)
            else "${unknown.size} " + localized(com.amir.netscout.R.string.ns_016)),
        Triple(firewallEnabled, localized(com.amir.netscout.R.string.ns_017),
            if (firewallEnabled) localized(com.amir.netscout.R.string.ns_018)
            else localized(com.amir.netscout.R.string.ns_019))
    )
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(localized(com.amir.netscout.R.string.ns_020),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        checks.forEach { (ok, title, detail) ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(if (ok) Color(0xFF16A34A) else Color(0xFFE09A32), CircleShape))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(if (ok) "OK" else "CHECK", color = if (ok) Color(0xFF16A34A) else Color(0xFFE09A32),
                        style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        if (unknown.isNotEmpty()) {
            Text(localized(com.amir.netscout.R.string.ns_021), style = MaterialTheme.typography.titleSmall)
            unknown.forEach { d ->
                ListItem(headlineContent = { Text(d.host.ifBlank { d.ip }) },
                    supportingContent = { Text("${d.ip} · ${d.mac}") })
            }
        }
        Text(localized(com.amir.netscout.R.string.ns_022),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(localized(com.amir.netscout.R.string.ns_023),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun NetworkHistoryScreen() {
    val entries = Store.meta.entries.sortedByDescending { it.value.last }
    Column(Modifier.fillMaxSize()) {
        Text(localized(com.amir.netscout.R.string.ns_024),
            Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text(localized(com.amir.netscout.R.string.ns_025), style = MaterialTheme.typography.titleSmall)
                Text("${Store.speeds.size} " + localized(com.amir.netscout.R.string.ns_026))
                val last = Store.speeds.lastOrNull()
                if (last != null) {
                    Text("↓ %.2f Mbps   ↑ %.2f Mbps".format(last.down, last.up),
                        style = MaterialTheme.typography.titleMedium)
                    Text(fmtTime(last.t), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(localized(com.amir.netscout.R.string.ns_027),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Text(localized(com.amir.netscout.R.string.ns_028), Modifier.padding(start = 16.dp, top = 16.dp),
            style = MaterialTheme.typography.titleSmall)
        if (entries.isEmpty()) {
            Text(localized(com.amir.netscout.R.string.ns_029),
                Modifier.padding(16.dp))
        } else {
            entries.take(80).forEach { entry ->
                val m = entry.value
                ListItem(
                    headlineContent = { Text(m.nick.ifBlank { entry.key.substringAfter('|') }) },
                    supportingContent = { Text(
                        localized(com.amir.netscout.R.string.ns_030) + fmtTime(m.first) +
                            " · " + localized(com.amir.netscout.R.string.ns_031) + fmtTime(m.last)
                    ) },
                    trailingContent = { Text(if (m.trusted) localized(com.amir.netscout.R.string.ns_032) else localized(com.amir.netscout.R.string.ns_033)) }
                )
                HorizontalDivider()
            }
        }
    }
}

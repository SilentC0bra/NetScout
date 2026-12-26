package com.amir.netscout.feature.maps

import com.amir.netscout.*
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

fun heatColor(rssi: Double): Color {
    val f = ((rssi + 90) / 50).coerceIn(0.0, 1.0).toFloat()
    return if (f < 0.5f) lerp(Color(0xFFD32F2F), Color(0xFFFBC02D), f * 2)
    else lerp(Color(0xFFFBC02D), Color(0xFF388E3C), (f - 0.5f) * 2)
}

@Composable
fun HeatMap(info: NetInfo?) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val key = info?.ssid ?: "—"
    val sig = remember(key) { mutableStateMapOf<Int, Int>().apply { putAll(Store.heat[key] ?: emptyMap()) } }
    val spd = remember(key) { mutableStateMapOf<Int, Int>().apply { putAll(Store.heatSpeed[key] ?: emptyMap()) } }
    var mode by remember { mutableIntStateOf(0) }
    var sel by remember { mutableIntStateOf(-1) }
    var busy by remember { mutableStateOf(false) }
    var interp by remember { mutableStateOf(true) }
    val cols = 8
    val rows = 10
    val line = MaterialTheme.colorScheme.outlineVariant
    val data = if (mode == 0) sig else spd
    val mx = maxOf((spd.values.maxOrNull() ?: 0) / 10.0, 10.0)
    fun colorOf(x: Double): Color =
        if (mode == 0) heatColor(x) else heatColor(-90.0 + 50.0 * ((x / 10.0) / mx).coerceIn(0.0, 1.0))
    fun save() {
        Store.heat[key] = HashMap(sig)
        Store.heatSpeed[key] = HashMap(spd)
        Store.touch()
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(mode == 0, { mode = 0; sel = -1 }, { Text(localized(com.amir.netscout.R.string.ns_169)) })
        FilterChip(mode == 1, { mode = 1; sel = -1 }, { Text(localized(com.amir.netscout.R.string.ns_170)) })
    }
    Text(
        localized(com.amir.netscout.R.string.ns_171),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(cols / rows.toFloat()).border(1.dp, line)
            .pointerInput(key, mode) {
                detectTapGestures(
                    onTap = { o ->
                        val c = (o.x / size.width * cols).toInt().coerceIn(0, cols - 1)
                        val r = (o.y / size.height * rows).toInt().coerceIn(0, rows - 1)
                        val idx = r * cols + c
                        sel = idx
                        if (!busy) {
                            busy = true
                            scope.launch {
                                if (mode == 0) {
                                    val v = Tools.sampleRssi(ctx)
                                    if (v != null) { sig[idx] = v; save() }
                                } else {
                                    val v = Net.downloadMbps(8_000_000, 4000)
                                    if (v >= 0) { spd[idx] = (v * 10).toInt(); save() }
                                }
                                busy = false
                            }
                        }
                    },
                    onLongPress = { o ->
                        val c = (o.x / size.width * cols).toInt().coerceIn(0, cols - 1)
                        val r = (o.y / size.height * rows).toInt().coerceIn(0, rows - 1)
                        data.remove(r * cols + c)
                        save()
                    }
                )
            }
    ) {
        val cw = size.width / cols
        val ch = size.height / rows
        for (r in 0 until rows) for (c in 0 until cols) {
            val idx = r * cols + c
            val m = data[idx]
            val color: Color? = when {
                m != null -> colorOf(m.toDouble())
                interp && data.isNotEmpty() -> {
                    var num = 0.0
                    var den = 0.0
                    for ((k, v) in data) {
                        val dr = (k / cols - r).toDouble()
                        val dc = (k % cols - c).toDouble()
                        val w = 1.0 / (dr * dr + dc * dc)
                        num += w * v
                        den += w
                    }
                    colorOf(num / den).copy(alpha = 0.5f)
                }
                else -> null
            }
            if (color != null) drawRect(color, Offset(c * cw, r * ch), Size(cw, ch))
            if (idx == sel) drawRect(Color.White, Offset(c * cw, r * ch), Size(cw, ch), style = Stroke(4f))
        }
        for (c in 1 until cols) drawLine(line, Offset(c * cw, 0f), Offset(c * cw, size.height), 1f)
        for (r in 1 until rows) drawLine(line, Offset(0f, r * ch), Offset(size.width, r * ch), 1f)
    }
    if (busy) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(localized(com.amir.netscout.R.string.ns_172))
    }
    if (sel >= 0) data[sel]?.let {
        Text(localized(com.amir.netscout.R.string.ns_173) + (if (mode == 0) "$it dBm" else String.format(java.util.Locale.US, "%.1f Mbps", it / 10.0)))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(if (mode == 0) localized(com.amir.netscout.R.string.ns_174) else localized(com.amir.netscout.R.string.ns_175), style = MaterialTheme.typography.labelSmall)
        for (v in listOf(-90, -80, -70, -60, -50)) Box(Modifier.size(width = 28.dp, height = 12.dp).background(heatColor(v.toDouble())))
        Text(if (mode == 0) localized(com.amir.netscout.R.string.ns_176) else localized(com.amir.netscout.R.string.ns_177), style = MaterialTheme.typography.labelSmall)
    }
    if (data.isNotEmpty()) {
        val worst = data.values.minOrNull() ?: 0
        val avg = data.values.sum() / data.size
        val fmt: (Int) -> String = { if (mode == 0) "$it dBm" else String.format(java.util.Locale.US, "%.1f Mbps", it / 10.0) }
        Text(localized(com.amir.netscout.R.string.ns_178) + data.size + "  ·  " + localized(com.amir.netscout.R.string.ns_179) + fmt(avg) + "  ·  " + localized(com.amir.netscout.R.string.ns_180) + fmt(worst))
    }
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(localized(com.amir.netscout.R.string.ns_181), Modifier.weight(1f))
        Switch(interp, { interp = it })
    }
    OutlinedButton(onClick = { data.clear(); sel = -1; save() }) { Text(localized(com.amir.netscout.R.string.ns_182)) }
}

@Composable
fun TrafficTool() {
    val hist = remember { mutableStateListOf<SpeedRec>() }
    var cur by remember { mutableStateOf("") }
    var sampleCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        var rx = android.net.TrafficStats.getTotalRxBytes()
        var tx = android.net.TrafficStats.getTotalTxBytes()
        while (true) {
            delay(1000)
            val nrx = android.net.TrafficStats.getTotalRxBytes()
            val ntx = android.net.TrafficStats.getTotalTxBytes()
            val d = (nrx - rx) * 8 / 1e6
            val u = (ntx - tx) * 8 / 1e6
            rx = nrx
            tx = ntx
            val sample = SpeedRec(System.currentTimeMillis(), d, u, 0)
            hist.add(sample)
            if (hist.size > 40) hist.removeAt(0)
            sampleCount++
            if (sampleCount % 5 == 0) Store.addSpeed(sample)
            cur = "↓ %.2f Mbps    ↑ %.2f Mbps".format(d, u)
        }
    }
    Text(cur.ifEmpty { "…" }, style = MaterialTheme.typography.titleLarge)
    SpeedChart(hist.toList())
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("● " + localized(com.amir.netscout.R.string.ns_164), color = MaterialTheme.colorScheme.primary)
        Text("● " + localized(com.amir.netscout.R.string.ns_165), color = MaterialTheme.colorScheme.tertiary)
    }
}

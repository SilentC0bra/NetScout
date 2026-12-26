package com.amir.netscout.feature.internet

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
import androidx.lifecycle.viewmodel.compose.viewModel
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

@Composable
fun SpeedChart(recs: List<SpeedRec>) {
    val dc = MaterialTheme.colorScheme.primary
    val uc = MaterialTheme.colorScheme.tertiary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(160.dp).padding(16.dp)) {
        if (recs.size < 2) return@Canvas
        val mx = maxOf(recs.maxOf { maxOf(it.down, it.up) }, 1.0).toFloat()
        val dx = size.width / (recs.size - 1)
        fun pt(i: Int, v: Double) = Offset(i * dx, size.height - (maxOf(v, 0.0).toFloat() / mx) * size.height)
        drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), 2f)
        for (i in 1 until recs.size) {
            drawLine(dc, pt(i - 1, recs[i - 1].down), pt(i, recs[i].down), 5f)
            drawLine(uc, pt(i - 1, recs[i - 1].up), pt(i, recs[i].up), 5f)
        }
    }
}

@Composable
fun InternetTab() {
    val model: SpeedViewModel = viewModel()
    val state = model.state
    val ctx = LocalContext.current
    val tick = Store.tick
    var cadence by remember { mutableIntStateOf(SpeedSchedule.hours(ctx)) }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Button(enabled = !state.busy, onClick = model::measure, modifier = Modifier.padding(16.dp)) {
            Text(localized(com.amir.netscout.R.string.ns_160))
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.failed) Text(t("Speed test incomplete. Try again from a working connection.",
            "لم يكتمل اختبار السرعة. أعد المحاولة بعد التأكد من الاتصال.", "Test de débit incomplet. Vérifiez la connexion et réessayez."),
            Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
        if (state.ip.isNotEmpty()) KV(localized(com.amir.netscout.R.string.ns_161), state.ip)
        state.latencyMs?.let { KV(localized(com.amir.netscout.R.string.ns_162), if (it >= 0) "$it ms" else "×") }
        state.dnsMs?.let { KV(localized(com.amir.netscout.R.string.ns_163), if (it >= 0) "$it ms" else "×") }
        state.down?.let { KV(localized(com.amir.netscout.R.string.ns_164), if (it >= 0) "%.1f Mbps".format(it) else "×") }
        state.up?.let { KV(localized(com.amir.netscout.R.string.ns_165), if (it >= 0) "%.1f Mbps".format(it) else "×") }
        Text(localized(com.amir.netscout.R.string.ns_166), Modifier.padding(start = 16.dp, top = 16.dp), style = MaterialTheme.typography.titleMedium)
        Text(localized(com.amir.netscout.R.string.ns_167),
            Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 6, 24).forEach { hours ->
                FilterChip(selected = cadence == hours, onClick = {
                    SpeedSchedule.set(ctx, hours)
                    cadence = hours
                }, label = { Text(if (hours == 0) localized(com.amir.netscout.R.string.ns_059) else "$hours h") })
            }
        }
        if (tick >= 0 && Store.speeds.size >= 2) {
            Text(localized(com.amir.netscout.R.string.ns_168), Modifier.padding(start = 16.dp, top = 16.dp),
                style = MaterialTheme.typography.titleSmall)
            SpeedChart(Store.speeds.takeLast(20))
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("● " + localized(com.amir.netscout.R.string.ns_164), color = MaterialTheme.colorScheme.primary)
                Text("● " + localized(com.amir.netscout.R.string.ns_165), color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

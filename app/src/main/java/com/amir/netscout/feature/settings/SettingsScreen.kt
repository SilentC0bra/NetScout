package com.amir.netscout.feature.settings

import com.amir.netscout.*
import com.amir.netscout.feature.baseline.BaselinePanel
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

@Composable
fun SettingsTab(devices: List<Device>) {
    val ctx = LocalContext.current
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    fun configureNetworkAlerts(minutes: Int) {
        if (minutes > 0) {
            val requested = mutableListOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            if (android.os.Build.VERSION.SDK_INT >= 33) requested.add(Manifest.permission.POST_NOTIFICATIONS)
            permissions.launch(requested.toTypedArray())
        }
        Store.monitorMin = minutes
        Store.touch()
        Monitor.schedule(ctx, minutes)
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(localized(com.amir.netscout.R.string.ns_190), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(localized(com.amir.netscout.R.string.ns_191), localized(com.amir.netscout.R.string.ns_192), localized(com.amir.netscout.R.string.ns_193)).forEachIndexed { i, l ->
                FilterChip(selected = Store.mode == i, onClick = { Store.mode = i; Store.touch() }, label = { Text(l) })
            }
        }
        Text(localized(com.amir.netscout.R.string.ns_194), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            accents.forEachIndexed { i, c ->
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(c)
                        .border(if (Store.accent == i) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        .clickable { Store.accent = i; Store.touch() }
                )
            }
        }
        Text(localized(com.amir.netscout.R.string.ns_195), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 15, 30, 60).forEach { m ->
                FilterChip(
                    selected = Store.monitorMin == m,
                    onClick = { configureNetworkAlerts(m) },
                    label = { Text(if (m == 0) localized(com.amir.netscout.R.string.ns_059) else "$m min") }
                )
            }
        }
        Text(
            localized(com.amir.netscout.R.string.ns_196),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        BaselinePanel()
        Text(localized(com.amir.netscout.R.string.ns_197), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { Store.share(ctx, Store.csvFile(ctx, devices.toList()), "text/csv") }) { Text("CSV") }
            Button(onClick = { Store.share(ctx, Store.pdfFile(ctx, devices.toList()), "application/pdf") }) { Text("PDF") }
            Button(onClick = { Store.share(ctx, Dashboard.file(ctx, devices.toList(), Net.info(ctx)), "text/html") }) { Text("HTML") }
        }
    }
}

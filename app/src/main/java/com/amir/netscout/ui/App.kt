package com.amir.netscout.ui

import com.amir.netscout.*
import com.amir.netscout.R
import com.amir.netscout.feature.devices.*
import com.amir.netscout.feature.tools.*
import com.amir.netscout.feature.wifi.*
import com.amir.netscout.feature.internet.*
import com.amir.netscout.feature.settings.*
import android.Manifest
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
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
import androidx.compose.ui.unit.sp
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(onLock: () -> Unit) {
    val ctx = LocalContext.current
    val model: DevicesViewModel = viewModel()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val info = model.info
    val devices = model.devices
    val scanning = model.scanning
    var page by remember { mutableStateOf<Page?>(null) }
    val location = Manifest.permission.ACCESS_FINE_LOCATION
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        model.refreshNetwork()
        if (grants[location] == true) model.scan()
    }
    val scan = {
        if (ContextCompat.checkSelfPermission(ctx, location) == android.content.pm.PackageManager.PERMISSION_GRANTED) model.scan()
        else permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, location))
    }
    DisposableEffect(model) {
        val owner = ctx as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) model.refreshNetwork()
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }

    LaunchedEffect(tab) {
        while (tab == 0 || tab == 2) { model.refreshNetwork(); delay(5_000) }
    }

    val pg = page
    if (pg != null) {
        BackHandler { page = null }
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            when (pg) {
                is Page.Detail -> DeviceDetail(pg.d, info) { page = null }
                is Page.Tool -> ToolScreen(pg.id, info, devices.toList()) { page = null }
            }
        }
        return
    }

    val tabs = listOf(
        localized(com.amir.netscout.R.string.ns_035) to Icons.AutoMirrored.Filled.List,
        localized(com.amir.netscout.R.string.ns_243) to Icons.Default.Build,
        localized(com.amir.netscout.R.string.ns_244) to Icons.Default.Search,
        localized(com.amir.netscout.R.string.ns_245) to Icons.AutoMirrored.Filled.Send,
        localized(com.amir.netscout.R.string.ns_246) to Icons.Default.Settings
    )
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column {
                    Text(localized(R.string.ns_247), style = MaterialTheme.typography.titleLarge)
                    Text(tabs[tab].first, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } },
                actions = {
                    if (tab == 0) IconButton(onClick = { scan() }) { Icon(Icons.Default.Refresh, localized(R.string.ns_248)) }
                    IconButton(onClick = onLock) { Icon(Icons.Default.Lock, t("Lock app", "قفل التطبيق", "Verrouiller l’application")) }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                tabs.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, null) }, label = { Text(label, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
            when (tab) {
                0 -> DevicesTab(devices, scanning, info, onScan = { scan() }, onOpen = { page = Page.Detail(it) })
                1 -> ToolsTab { page = Page.Tool(it) }
                2 -> WifiTab(info) { page = Page.Tool("diagnosis") }
                3 -> InternetTab()
                else -> SettingsTab(devices)
            }
            }
        }
    }
}

package com.amir.netscout

import android.os.Bundle
import android.os.SystemClock
import android.app.KeyguardManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.view.WindowCompat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.amir.netscout.feature.security.PinLock
import com.amir.netscout.feature.security.PinScreen
import com.amir.netscout.ui.App
import com.amir.netscout.ui.NetTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Page {
    data class Detail(val d: Device) : Page
    data class Tool(val id: String) : Page
}

class MainActivity : ComponentActivity() {
    private enum class Gate { LOADING, SETUP, LOCKED, UNLOCKED, FAILED }
    private var gate by mutableStateOf(Gate.LOADING)
    private var generation by mutableIntStateOf(0)
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE == 0) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        setContent {
            NetTheme {
                val systemDark = isSystemInDarkTheme()
                val dark = when (Store.mode) { 1 -> false; 2 -> true; else -> systemDark }
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding(), propagateMinConstraints = true) {
                        when (gate) {
                            Gate.LOADING -> Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                            Gate.FAILED -> Box(Modifier.safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text(localized(com.amir.netscout.R.string.ns_054))
                            }
                            Gate.SETUP, Gate.LOCKED -> PinScreen(gate == Gate.SETUP, generation, onSuccess = { attempted ->
                                if (attempted == generation) gate = Gate.UNLOCKED
                                else if (gate == Gate.SETUP) gate = Gate.LOCKED
                            }, onStorageFailure = { gate = Gate.FAILED })
                            Gate.UNLOCKED -> App { generation++; gate = Gate.LOCKED }
                        }
                    }
                }
            }
        }
        lifecycleScope.launch {
            try {
                val hasPin = withContext(Dispatchers.IO) { Store.init(applicationContext); PinLock.exists(applicationContext) }
                gate = if (hasPin) Gate.LOCKED else Gate.SETUP
                if (Store.monitorMin > 0) Monitor.schedule(applicationContext, Store.monitorMin)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { gate = Gate.FAILED }
        }
    }

    override fun onResume() {
        super.onResume()
        val longAbsence = stoppedAt != 0L && SystemClock.elapsedRealtime() - stoppedAt >= 30_000L
        if (gate == Gate.UNLOCKED && (longAbsence || getSystemService(KeyguardManager::class.java).isKeyguardLocked)) {
            gate = Gate.LOCKED
        }
        stoppedAt = 0L
    }

    override fun onStop() {
        generation++
        stoppedAt = SystemClock.elapsedRealtime()
        super.onStop()
    }
}

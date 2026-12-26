package com.amir.netscout.feature.wifi

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.amir.netscout.Ap
import com.amir.netscout.Tools
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

internal class NearbyWifiScanner(context: Context) {
    private val app = context.applicationContext
    private val wifi = app.getSystemService(WifiManager::class.java)
    val locationPermissions: Array<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Request both together so Android 12+ can present the Precise option.
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        } else {
            arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

    @Suppress("DEPRECATION")
    fun preflight(): WifiScanStatus? {
        val manager = wifi ?: return WifiScanStatus.UNAVAILABLE
        if (!app.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI)) return WifiScanStatus.UNAVAILABLE
        // Scan-only Wi-Fi can work on devices configured to allow it while Wi-Fi is off.
        if (!manager.isWifiEnabled && !manager.isScanAlwaysAvailable) return WifiScanStatus.WIFI_OFF
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val location = app.getSystemService(LocationManager::class.java)
            if (location == null || !LocationManagerCompat.isLocationEnabled(location)) return WifiScanStatus.LOCATION_OFF
            val fine = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!fine && (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || !coarse)) return WifiScanStatus.NEED_PERMISSION
        }
        return null
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission") // Checked above, and checked again if permissions change during the scan.
    suspend fun scan(): WifiScanOutcome<Ap> {
        val manager = wifi ?: return WifiScanOutcome(WifiScanStatus.UNAVAILABLE)
        preflight()?.let { return WifiScanOutcome(it) }
        val completion = CompletableDeferred<Boolean>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (!isInitialStickyBroadcast && intent.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
                    completion.complete(intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false))
                }
            }
        }
        var registered = false
        return try {
            // Listen before asking Android to scan. Only the OS-sent protected Wi-Fi action is handled.
            ContextCompat.registerReceiver(app, receiver, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION), ContextCompat.RECEIVER_EXPORTED)
            registered = true
            runWifiScanSession(
                start = { manager.startScan() },
                awaitCompletion = { withTimeoutOrNull(15_000) { completion.await() } },
                readResults = {
                    // Don't show data if the user turned off location or revoked the grant mid-scan.
                    val issue = preflight()
                    if (issue != null) throw ScanUnavailable(issue)
                    Tools.readWifiAccessPoints(manager)
                }
            )
        } catch (e: ScanUnavailable) {
            WifiScanOutcome(e.status)
        } catch (_: SecurityException) {
            WifiScanOutcome(preflight() ?: WifiScanStatus.FAILED)
        } catch (_: IllegalStateException) {
            WifiScanOutcome(preflight() ?: WifiScanStatus.FAILED)
        } finally {
            if (registered) app.unregisterReceiver(receiver)
        }
    }

    private class ScanUnavailable(val status: WifiScanStatus) : RuntimeException()
}

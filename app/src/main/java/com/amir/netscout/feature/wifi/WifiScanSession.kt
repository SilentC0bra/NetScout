package com.amir.netscout.feature.wifi

internal enum class WifiScanStatus {
    NEED_PERMISSION, LOCATION_OFF, WIFI_OFF, UNAVAILABLE,
    FRESH, CACHED, NOT_STARTED, FAILED, TIMED_OUT
}

internal data class WifiScanOutcome<T>(val status: WifiScanStatus, val results: List<T> = emptyList())

/** The Android cache is only fresh after a successful scan-completion broadcast. */
internal suspend fun <T> runWifiScanSession(
    start: () -> Boolean,
    awaitCompletion: suspend () -> Boolean?,
    readResults: () -> List<T>
): WifiScanOutcome<T> {
    val status = if (!start()) WifiScanStatus.NOT_STARTED else when (awaitCompletion()) {
        true -> WifiScanStatus.FRESH
        false -> WifiScanStatus.FAILED
        null -> WifiScanStatus.TIMED_OUT
    }
    val results = readResults()
    if (status != WifiScanStatus.FRESH && results.isNotEmpty()) {
        return WifiScanOutcome(WifiScanStatus.CACHED, results)
    }
    return WifiScanOutcome(status, results)
}

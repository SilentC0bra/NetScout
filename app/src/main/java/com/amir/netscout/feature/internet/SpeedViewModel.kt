package com.amir.netscout.feature.internet

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amir.netscout.Net
import com.amir.netscout.NetWidget
import com.amir.netscout.SpeedRec
import com.amir.netscout.Store
import com.amir.netscout.Tools
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class SpeedViewModel(private val context: Application) : AndroidViewModel(context) {
    data class SpeedState(
        val busy: Boolean = false,
        val latencyMs: Long? = null,
        val dnsMs: Long? = null,
        val down: Double? = null,
        val up: Double? = null,
        val ip: String = "",
        val failed: Boolean = false
    )

    var state by mutableStateOf(SpeedState())
        private set

    fun measure() {
        if (state.busy) return
        val startingWifi = Net.info(context)?.networkId
        state = SpeedState(busy = true)
        viewModelScope.launch {
            try {
                val latency = Net.tcpLatency("speed.cloudflare.com")
                state = state.copy(latencyMs = latency)
                state = state.copy(dnsMs = Net.dnsTime("example.com"))
                state = state.copy(ip = Tools.publicIp())
                val download = Net.downloadMbps()
                state = state.copy(down = download)
                val upload = Tools.upMbps()
                state = state.copy(up = upload, failed = download < 0 || upload < 0)
                if (download >= 0 && upload >= 0) {
                    Store.addSpeed(SpeedRec(System.currentTimeMillis(), download, upload, latency, startingWifi?.takeIf { it == Net.info(context)?.networkId }))
                    NetWidget.updateAll(context)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { state = state.copy(failed = true) }
            finally { state = state.copy(busy = false) }
        }
    }
}

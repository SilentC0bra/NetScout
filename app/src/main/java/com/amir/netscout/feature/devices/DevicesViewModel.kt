package com.amir.netscout.feature.devices

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amir.netscout.Device
import com.amir.netscout.Net
import com.amir.netscout.NetWidget
import com.amir.netscout.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Owns the scan lifecycle across Activity recreation; the UI owns permission prompts. */
class DevicesViewModel(private val app: Application) : AndroidViewModel(app) {
    private val results = mutableStateListOf<Device>()
    val devices: List<Device> get() = results
    var info by mutableStateOf(Net.info(app))
        private set
    var scanning by mutableStateOf(false)
        private set

    fun refreshNetwork() {
        val next = Net.info(app)
        if (!scanning && (info?.networkId != next?.networkId || info?.ip != next?.ip)) results.clear()
        info = next
    }

    fun scan() {
        if (scanning) return
        refreshNetwork()
        val network = info ?: return
        scanning = true
        results.clear()
        viewModelScope.launch {
            try {
                Net.scan(app, network) { device -> withContext(Dispatchers.Main.immediate) { results.add(device) } }
                val current = Net.info(app)
                if (current?.networkId != network.networkId || current?.ip != network.ip) { results.clear(); return@launch }
                Store.record(results.toList())
                Store.setLast(results.size, network.networkId)
                NetWidget.updateAll(app)
                Store.tick++
            } finally {
                scanning = false
            }
        }
    }
}

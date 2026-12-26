package com.amir.netscout

import java.net.URLEncoder
import java.util.Locale

/** Stable across access points using the same SSID/gateway, without copying a trust list to an unnamed Wi-Fi. */
internal fun networkIdentity(ssid: String, gateway: String): String? =
    if (ssid.isBlank() || ssid == "—" || gateway.isBlank()) null
    else URLEncoder.encode(ssid, "UTF-8") + "@" + gateway

internal fun scopedDeviceKey(networkId: String?, id: String) =
    "${networkId ?: "unidentified"}|${id.lowercase(Locale.ROOT)}"

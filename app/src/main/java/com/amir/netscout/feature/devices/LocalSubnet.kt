package com.amir.netscout.feature.devices

/** Existing LAN discovery is intentionally limited to the directly attached, private IPv4 subnet. */
internal data class LocalSubnet(val base: Long, val prefix: Int) {
    val hostOffsets: LongRange get() = 1 until ((1L shl (32 - prefix)) - 1)
    companion object {
        fun parseIp(address: String): Long? {
            val parts = address.split('.')
            if (parts.size != 4) return null
            var value = 0L
            for (part in parts) {
                if (part.length !in 1..3 || part.any { it !in '0'..'9' }) return null
                val byte = part.toInt()
                if (byte > 255) return null
                value = (value shl 8) or byte.toLong()
            }
            return value
        }
        fun forScan(address: String, linkPrefix: Int): LocalSubnet? {
            if (linkPrefix !in 1..30) return null
            val ip = parseIp(address) ?: return null
            val private = ip ushr 24 == 10L || ip ushr 20 == 0xac1L || ip ushr 16 == 0xc0a8L || ip ushr 16 == 0xa9feL
            if (!private) return null
            val prefix = maxOf(linkPrefix, 24)
            val mask = 0xffffffffL shl (32 - prefix)
            return LocalSubnet(ip and mask, prefix)
        }
    }
}

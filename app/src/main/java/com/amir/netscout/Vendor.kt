package com.amir.netscout

import android.content.Context

/** MAC vendor lookup from the bundled IEEE OUI list (assets/oui.txt, "MAC prefix<TAB>Vendor"). */
object Vendor {
    private var map: HashMap<String, String>? = null

    @Synchronized
    private fun load(ctx: Context): HashMap<String, String> {
        map?.let { return it }
        val m = HashMap<String, String>(73000)
        try {
            ctx.applicationContext.assets.open("oui.txt").bufferedReader().useLines { ls ->
                for (l in ls) {
                    val split = l.indexOf('\t')
                    if (split in listOf(6, 7, 9)) m[l.substring(0, split)] = l.substring(split + 1).trim()
                }
            }
        } catch (e: Exception) { }
        map = m
        return m
    }

    /** Phones rotate random "private" MACs (locally administered bit). They have no vendor. */
    fun isPrivate(mac: String): Boolean {
        val first = mac.filter { it.isLetterOrDigit() }.take(2).toIntOrNull(16) ?: return false
        return (first and 2) != 0
    }

    fun lookup(ctx: Context, mac: String): String {
        val hex = mac.filter { it.isLetterOrDigit() }.uppercase()
        if (hex.length < 6) return ""
        if (isPrivate(hex)) return localized(com.amir.netscout.R.string.ns_122)
        val table = load(ctx)
        return listOf(9, 7, 6).firstNotNullOfOrNull { length ->
            if (hex.length >= length) table[hex.substring(0, length)] else null
        }.orEmpty()
    }

    fun describe(ctx: Context, mac: String): String {
        val hex = mac.filter { it.isLetterOrDigit() }
        if (hex.length < 6) return "Enter a MAC address like AA:BB:CC:DD:EE:FF"
        val v = lookup(ctx, mac)
        return "MAC: $mac\nVendor: " + v.ifEmpty { "not found in the database" } +
            (if (isPrivate(hex)) "\nThis is a randomized address, so the vendor cannot be known." else "")
    }
}

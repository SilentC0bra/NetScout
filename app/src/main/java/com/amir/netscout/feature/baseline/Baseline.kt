package com.amir.netscout.feature.baseline

import com.amir.netscout.Meta
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.util.Locale

internal object Baseline {
    private const val schema = "netscout-trusted-devices-v1"
    private const val maxBytes = 512 * 1024
    private val mac = Regex("[0-9a-f]{2}(:[0-9a-f]{2}){5}")

    fun encode(entries: Map<String, Meta>): ByteArray {
        val devices = JSONArray()
        val seen = mutableSetOf<String>()
        for ((id, meta) in entries) {
            if (!meta.trusted) continue
            val key = normalize(id)
            if (!seen.add(key)) continue
            devices.put(JSONObject().put("id", key).put("label", meta.nick.take(100)).put("note", meta.note.take(400)))
        }
        return JSONObject().put("format", schema).put("devices", devices).toString(2).toByteArray(Charsets.UTF_8)
            .also { require(it.size <= maxBytes) { "Backup is too large" } }
    }

    fun decode(input: InputStream): Map<String, Meta> {
        val bytes = input.readNBytesCompat(maxBytes + 1)
        require(bytes.size <= maxBytes)
        val root = JSONObject(bytes.toString(Charsets.UTF_8))
        require(root.getString("format") == schema)
        val devices = root.getJSONArray("devices")
        require(devices.length() <= 4096)
        val result = linkedMapOf<String, Meta>()
        for (i in 0 until devices.length()) {
            val row = devices.getJSONObject(i)
            val id = normalize(row.getString("id"))
            val label = row.getString("label").also { require(it.length <= 100) }
            val note = row.getString("note").also { require(it.length <= 400) }
            require(id !in result)
            result[id] = Meta(nick = label, note = note, trusted = true, mac = id.takeIf(mac::matches).orEmpty())
        }
        return result
    }

    private fun normalize(id: String): String {
        val value = id.lowercase(Locale.ROOT)
        if (mac.matches(value)) return value
        val components = id.split('.')
        require(components.size == 4 && components.all { it.length in 1..3 && it.all { c -> c in '0'..'9' } && (it.toIntOrNull() ?: -1) in 0..255 })
        return components.joinToString(".") { it.toInt().toString() }
    }

    private fun InputStream.readNBytesCompat(limit: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (output.size() < limit) {
            val size = read(buffer, 0, minOf(buffer.size, limit - output.size()))
            if (size < 0) break
            if (size == 0) continue
            output.write(buffer, 0, size)
        }
        return output.toByteArray()
    }
}

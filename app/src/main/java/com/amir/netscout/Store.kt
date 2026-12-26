package com.amir.netscout

import android.content.Context
import android.content.Intent
import com.amir.netscout.storage.CipherValues
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.graphics.pdf.PdfDocument
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Meta(
    var nick: String = "", var note: String = "", var trusted: Boolean = false,
    var first: Long = 0, var last: Long = 0, var mac: String = "", var alerted: Boolean = false
)

data class SpeedRec(val t: Long, val down: Double, val up: Double, val ping: Long, val networkId: String? = null)

object Store {
    var mode by mutableIntStateOf(0)
    var accent by mutableIntStateOf(0)
    var monitorMin by mutableIntStateOf(0)
    var tick by mutableIntStateOf(0)
    private lateinit var sp: CipherValues
    val meta = linkedMapOf<String, Meta>()
    val speeds = mutableListOf<SpeedRec>()
    val heat = linkedMapOf<String, Map<Int, Int>>()
    val heatSpeed = linkedMapOf<String, Map<Int, Int>>()
    var lastCount = 0
    var lastScan = 0L
    var lastDown = -1f
    private val networkScans = linkedMapOf<String, Long>()

    @Synchronized
    fun init(ctx: Context) {
        if (::sp.isInitialized) return
        val db = CipherValues(ctx, "netscout")
        val records = JSONObject(db.getString("meta", "{}") ?: "{}")
        val nextMeta = records.keys().asSequence().associateWith { id ->
            val m = records.getJSONObject(id)
            Meta(m.optString("n"), m.optString("o"), m.optBoolean("t"), m.optLong("f"), m.optLong("l"),
                m.optString("m"), m.optBoolean("a"))
        }
        val recordsSpeed = JSONArray(db.getString("speeds", "[]") ?: "[]")
        val nextSpeeds = (0 until recordsSpeed.length()).map { index ->
            recordsSpeed.getJSONObject(index).let { SpeedRec(it.getLong("t"), it.getDouble("d"), it.getDouble("u"), it.getLong("p"), it.optString("network").ifEmpty { null }) }
        }
        fun heatGrid(key: String): Map<String, Map<Int, Int>> {
            val record = JSONObject(db.getString(key, "{}") ?: "{}")
            return record.keys().asSequence().associateWith { id ->
                val cells = record.getJSONObject(id)
                cells.keys().asSequence().associate { cell -> cell.toInt() to cells.getInt(cell) }
            }
        }
        val nextHeat = heatGrid("heat")
        val nextHeatSpeed = heatGrid("heatspeed")
        mode = db.getInt("mode", 0); accent = db.getInt("accent", 0); monitorMin = db.getInt("mon", 0)
        lastCount = db.getInt("lc", 0); lastScan = db.getLong("ls", 0L); lastDown = db.getFloat("ld", -1f)
        val scanned = JSONObject(db.getString("networkScans", "{}") ?: "{}")
        scanned.keys().forEach { networkScans[it] = scanned.getLong(it) }
        meta.putAll(nextMeta); speeds.addAll(nextSpeeds); heat.putAll(nextHeat); heatSpeed.putAll(nextHeatSpeed)
        sp = db
    }

    fun save() {
        val o = JSONObject()
        for ((k, m) in meta) {
            o.put(k, JSONObject().put("n", m.nick).put("o", m.note).put("t", m.trusted)
                .put("f", m.first).put("l", m.last).put("m", m.mac).put("a", m.alerted))
        }
        val hj = JSONObject()
        for ((k, m) in heat) {
            val ho = JSONObject()
            for ((c, v) in m) ho.put(c.toString(), v)
            hj.put(k, ho)
        }
        val hs = JSONObject()
        for ((k, m) in heatSpeed) {
            val ho = JSONObject()
            for ((c, v) in m) ho.put(c.toString(), v)
            hs.put(k, ho)
        }
        val a = JSONArray()
        for (s in speeds) a.put(JSONObject().put("t", s.t).put("d", s.down).put("u", s.up).put("p", s.ping).put("network", s.networkId ?: ""))
        sp.edit().putString("meta", o.toString()).putString("heat", hj.toString()).putString("heatspeed", hs.toString()).putString("speeds", a.toString())
            .putInt("mode", mode).putInt("accent", accent).putInt("mon", monitorMin).apply()
    }

    fun touch() { save(); tick++ }

    fun setLast(c: Int, networkId: String? = null) {
        lastCount = c
        lastScan = System.currentTimeMillis()
        if (networkId != null) {
            networkScans.remove(networkId)
            networkScans[networkId] = lastScan
            while (networkScans.size > 100) networkScans.remove(networkScans.keys.first())
        }
        sp.edit().putInt("lc", c).putLong("ls", lastScan).putString("networkScans", JSONObject(networkScans as Map<*, *>).toString()).apply()
        tick++
    }

    fun scanAt(networkId: String?): Long? = networkScans[networkId]

    fun key(d: Device) = scopedDeviceKey(d.networkId, d.mac.ifBlank { d.ip })
    fun metaFor(d: Device): Meta = meta.getOrPut(key(d)) { Meta(first = System.currentTimeMillis()) }
    fun profileEntries(networkId: String): Map<String, Meta> = meta.asSequence()
        .filter { it.key.startsWith("$networkId|") }.associate { it.key.substringAfter('|') to it.value }
    fun baseline(networkId: String?): Boolean = networkId != null && profileEntries(networkId).values.any { it.trusted }

    fun legacyTrusted(): Map<String, Meta> = meta.filter { '|' !in it.key && it.value.trusted }.mapValues { it.value.copy() }

    fun trustAll(ds: List<Device>) {
        for (d in ds) if (d.networkId != null) metaFor(d).trusted = true
        touch()
    }

    /** Records sightings. Returns unknown devices not yet alerted (only once a baseline exists). */
    fun record(ds: List<Device>): List<Device> {
        val now = System.currentTimeMillis()
        val bases = ds.mapNotNull { it.networkId }.distinct().associateWith(::baseline)
        val fresh = mutableListOf<Device>()
        for (d in ds) {
            val m = metaFor(d)
            if (m.first == 0L) m.first = now
            m.last = now
            if (d.mac.isNotEmpty() && m.mac.isEmpty()) m.mac = d.mac
            if (bases[d.networkId] == true && !m.trusted && !m.alerted && !d.isSelf && !d.isGateway) {
                m.alerted = true
                fresh.add(d)
            }
        }
        save()
        return fresh
    }

    fun addSpeed(r: SpeedRec) {
        speeds.add(r)
        lastDown = r.down.toFloat()
        sp.edit().putFloat("ld", lastDown).apply()
        while (speeds.size > 60) speeds.removeAt(0)
        touch()
    }

    fun mergeBaseline(networkId: String, incoming: Map<String, Meta>) {
        val matched = incoming.mapKeys { (id, _) -> scopedDeviceKey(networkId, id) }
        val previous = matched.keys.associateWith { meta[it]?.copy() }
        try {
            for ((id, item) in matched) {
                val current = meta[id]
                if (current == null) meta[id] = item.copy() else {
                    current.trusted = true
                    current.alerted = false
                }
            }
            touch()
        } catch (e: Exception) {
            for ((id, old) in previous) if (old == null) meta.remove(id) else meta[id] = old
            throw e
        }
    }

    // ---- export ----
    private fun fmt(t: Long) = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(t))

    private fun name(d: Device): String = (meta[key(d)]?.nick ?: "").ifBlank { d.host }

    fun csv(ds: List<Device>): String {
        fun q(s: String): String {
            val unsafe = s.trimStart().firstOrNull() in listOf('=', '+', '-', '@') || s.firstOrNull() in listOf('\t', '\r', '\n')
            val value = if (unsafe) "'" + s else s
            return "\"" + value.replace("\"", "\"\"") + "\""
        }
        val sb = StringBuilder("ip,name,mac,vendor,type,ping_ms,known,first_seen,last_seen\n")
        for (d in ds.sortedBy { Net.ipToLong(it.ip) }) {
            val m = meta[key(d)]
            sb.append(listOf(q(d.ip), q(name(d)), q(d.mac), q(d.vendor), q(d.kind), d.pingMs.toString(),
                (m?.trusted == true).toString(), q(fmt(m?.first ?: 0)), q(fmt(m?.last ?: 0))).joinToString(",")).append("\n")
        }
        sb.append("\ntime,download_mbps,upload_mbps,ping_ms\n")
        for (s in speeds) sb.append(String.format(Locale.US, "%s,%.1f,%.1f,%d\n", fmt(s.t), s.down, s.up, s.ping))
        return sb.toString()
    }

    fun lines(ds: List<Device>): List<String> {
        val out = mutableListOf("NetScout report - " + fmt(System.currentTimeMillis()), "", "Devices (${ds.size})")
        for (d in ds.sortedBy { Net.ipToLong(it.ip) }) {
            val m = meta[key(d)]
            out.add(d.ip.padEnd(16) + name(d).take(24).padEnd(26) + d.mac.padEnd(19) + d.kind + (if (m?.trusted == true) "  known" else ""))
        }
        out.add(""); out.add("Speed history")
        for (s in speeds.takeLast(30)) out.add(fmt(s.t) + "  down %.1f  up %.1f Mbps  ping %d ms".format(s.down, s.up, s.ping))
        return out
    }

    fun reports(ctx: Context) = File(ctx.cacheDir, "reports").apply { check(isDirectory || mkdirs()) }

    fun csvFile(ctx: Context, ds: List<Device>): File =
        File(reports(ctx), "netscout-report.csv").also { it.writeText(csv(ds)) }

    fun pdfFile(ctx: Context, ds: List<Device>): File {
        val file = File(reports(ctx), "netscout-report.pdf")
        val ink = 0xff15223a.toInt()
        val accent = 0xff176768.toInt()
        val header = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 28f; typeface = Typeface.DEFAULT_BOLD }
        val label = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; textSize = 15f; typeface = Typeface.DEFAULT_BOLD }
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 11f }
        val fine = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xff4a5c76.toInt(); textSize = 10f }
        val paper = Paint().apply { color = 0xffe7f3f2.toInt() }
        val ordered = ds.sortedBy { Net.ipToLong(it.ip) }
        val stamp = fmt(System.currentTimeMillis())
        val doc = PdfDocument()
        try {
            var count = 0
            var y = 0f
            var page: PdfDocument.Page? = null
            fun finish() {
                val current = page ?: return
                current.canvas.drawText("NetScout  ·  $stamp  ·  ${current.info.pageNumber}", 38f, 808f, fine)
                doc.finishPage(current)
                page = null
            }
            fun next() {
                finish()
                val current = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, ++count).create())
                page = current
                current.canvas.drawRect(0f, 0f, 595f, 105f, paper)
                current.canvas.drawText("NetScout", 38f, 57f, header)
                current.canvas.drawText(stamp, 39f, 81f, fine)
                y = 123f
            }
            fun draw(text: String, paint: TextPaint) {
                val value = text.take(850)
                val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, 515)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build()
                if (y + layout.height > 780) next()
                val canvas = checkNotNull(page).canvas
                canvas.save(); canvas.translate(39f, y); layout.draw(canvas); canvas.restore()
                y += layout.height + 8f
            }
            next()
            draw(localized(com.amir.netscout.R.string.ns_035) + " (${ordered.size})", label)
            if (ordered.isEmpty()) draw(localized(com.amir.netscout.R.string.ns_013), body)
            for (d in ordered) {
                val meta = meta[key(d)]
                val known = if (meta?.trusted == true) "  ·  " + localized(com.amir.netscout.R.string.ns_155) else ""
                draw("${d.ip}  ·  ${name(d).take(100)}  ·  ${kindLabel(d.kind)}$known", body)
                if (d.mac.isNotBlank() || d.vendor.isNotBlank()) draw(listOf(d.mac, d.vendor).filter(String::isNotBlank).joinToString("  ·  "), fine)
            }
            y += 18f
            draw(localized(R.string.ns_041), label)
            for (s in speeds.takeLast(30)) draw(String.format(Locale.US, "%s  ·  ↓ %.1f  ↑ %.1f Mbps  ·  %d ms", fmt(s.t), s.down, s.up, s.ping), body)
            finish()
            file.outputStream().use { doc.writeTo(it) }
        } finally { doc.close() }
        return file
    }

    fun share(ctx: Context, f: File, mime: String) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

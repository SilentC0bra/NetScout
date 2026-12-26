package com.amir.netscout

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.OpenableColumns
import com.amir.netscout.feature.devices.LocalSubnet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.Semaphore

class Incoming(val from: String, val name: String, val size: Long) {
    val decision = CompletableFuture<Boolean>()
}

/** Simple LAN file sharing between NetScout devices. Receiver must accept every file. */
object Share {
    const val PORT = 45454
    const val DISC = 45455
    private const val MAX_FILE_SIZE = 2L * 1024L * 1024L * 1024L
    val peers = ConcurrentHashMap<String, String>()
    @Volatile var pending: Incoming? = null
    val received = CopyOnWriteArrayList<String>()
    @Volatile private var running = false
    private var server: ServerSocket? = null
    private var disc: DatagramSocket? = null
    private var lock: WifiManager.MulticastLock? = null
    private val slots = Semaphore(3)
    private val incomingSockets = ConcurrentHashMap.newKeySet<Socket>()

    private fun onSameLink(info: NetInfo, peer: String): Boolean {
        if (LocalSubnet.forScan(info.ip, info.prefix) == null) return false
        val local = LocalSubnet.parseIp(info.ip) ?: return false
        val remote = LocalSubnet.parseIp(peer) ?: return false
        val shift = 32 - info.prefix
        val suffix = remote and ((1L shl shift) - 1)
        return local ushr shift == remote ushr shift && suffix != 0L && suffix != (1L shl shift) - 1 && local != remote
    }

    fun inbox(ctx: Context): File = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "received").also { it.mkdirs() }

    @Synchronized
    fun start(ctx: Context, info: NetInfo?) {
        if (running || info == null || LocalSubnet.forScan(info.ip, info.prefix) == null) return
        running = true
        val c = ctx.applicationContext
        val myIp = info.ip
        val bcast = Net.broadcast(info)
        try {
            lock = (c.getSystemService(Context.WIFI_SERVICE) as WifiManager).createMulticastLock("ns-share").also { it.acquire() }
        } catch (e: Exception) { }
        Thread {
            try {
                DatagramSocket().use { s ->
                    s.broadcast = true
                    val msg = ("NSHELLO|" + Build.MODEL).toByteArray()
                    while (running) {
                        for (b in listOf(bcast, "255.255.255.255")) {
                            try { s.send(DatagramPacket(msg, msg.size, InetAddress.getByName(b), DISC)) } catch (e: Exception) { }
                        }
                        Thread.sleep(2000)
                    }
                }
            } catch (e: Exception) { }
        }.start()
        Thread {
            try {
                val s = DatagramSocket(null)
                s.reuseAddress = true
                s.bind(InetSocketAddress(DISC))
                disc = s
                val buf = ByteArray(512)
                while (running) {
                    val p = DatagramPacket(buf, buf.size)
                    s.receive(p)
                    val txt = String(p.data, 0, p.length)
                    val ip = p.address.hostAddress ?: continue
                    if (txt.startsWith("NSHELLO|") && onSameLink(info, ip) && (ip in peers.keys || peers.size < 128)) peers[ip] = txt.substring(8).take(100)
                }
            } catch (e: Exception) { }
        }.start()
        Thread {
            try {
                ServerSocket().use { ss ->
                    ss.bind(InetSocketAddress(myIp, PORT), 8)
                    synchronized(this) {
                        if (!running) return@Thread
                        server = ss
                    }
                    while (running) {
                        val s = ss.accept()
                        val ok = synchronized(this) {
                            if (running && onSameLink(info, s.inetAddress.hostAddress.orEmpty()) && slots.tryAcquire()) {
                                incomingSockets.add(s); true
                            } else false
                        }
                        if (!ok) { s.close(); continue }
                        Thread {
                            try { handle(c, s) }
                            finally { incomingSockets.remove(s); slots.release() }
                        }.start()
                    }
                }
            } catch (e: Exception) { }
        }.start()
    }

    @Synchronized
    fun stop() {
        running = false
        pending?.decision?.complete(false)
        for (socket in incomingSockets) runCatching { socket.close() }
        try { server?.close() } catch (e: Exception) { }
        try { disc?.close() } catch (e: Exception) { }
        try { lock?.release() } catch (e: Exception) { }
        server = null
        disc = null
        lock = null
        peers.clear()
    }

    private fun handle(c: Context, s: Socket) {
        var claimed: Incoming? = null
        try {
            s.use { sock ->
                sock.soTimeout = 5000
                val inp = DataInputStream(BufferedInputStream(sock.getInputStream()))
                val out = DataOutputStream(BufferedOutputStream(sock.getOutputStream()))
                val name = File(inp.readUTF()).name.replace(Regex("[^\\p{L}\\p{N}._ -]"), "_")
                    .take(120).trim('.').ifBlank { "file" }
                val size = inp.readLong()
                val inc: Incoming
                synchronized(this) {
                    if (pending != null || size < 0 || size > MAX_FILE_SIZE) {
                        out.writeBoolean(false)
                        out.flush()
                        return
                    }
                    inc = Incoming(sock.inetAddress.hostAddress ?: "?", name, size)
                    pending = inc
                    claimed = inc
                }
                val ok = try { inc.decision.get(60, TimeUnit.SECONDS) } catch (e: Exception) { false }
                out.writeBoolean(ok)
                out.flush()
                if (!ok) {
                    synchronized(this) { if (pending === inc) pending = null }
                    return
                }
                sock.soTimeout = 15_000
                val folder = inbox(c)
                var finalFile = File(folder, name)
                var n = 1
                while (finalFile.exists()) { finalFile = File(folder, (n++).toString() + "_" + name) }
                val tempFile = File(folder, ".${finalFile.name}.part-${System.nanoTime()}")
                try {
                    tempFile.outputStream().use { fo ->
                        val buf = ByteArray(65536)
                        var left = size
                        while (left > 0) {
                            val r = inp.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                            if (r < 0) throw EOFException()
                            fo.write(buf, 0, r)
                            left -= r
                        }
                    }
                    if (!tempFile.renameTo(finalFile)) throw IOException("Could not finalize received file")
                    received.add(0, finalFile.absolutePath)
                    out.writeBoolean(true)
                    out.flush()
                } catch (e: Exception) {
                    tempFile.delete()
                    throw e
                } finally {
                    synchronized(this) { if (pending === inc) pending = null }
                }
            }
        } catch (_: Exception) { }
        finally { synchronized(this) { if (pending === claimed) pending = null } }
    }

    suspend fun send(ctx: Context, ip: String, uri: Uri, onProgress: (Float) -> Unit): String = withContext(Dispatchers.IO) {
        val info = Net.info(ctx) ?: throw IOException("Wi-Fi unavailable")
        if (!onSameLink(info, ip)) throw IOException("The receiver is not on this Wi-Fi link")
        val cr = ctx.contentResolver
        var name = "file"
        var size = -1L
        cr.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val si = c.getColumnIndex(OpenableColumns.SIZE)
                if (ni >= 0) name = c.getString(ni) ?: name
                if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
            }
        }
        var temp: File? = null
        if (size > MAX_FILE_SIZE) throw IOException("File is too large")
        try {
        if (size < 0) {
            val scratch = File.createTempFile("netscout-out-", ".tmp", ctx.cacheDir)
            temp = scratch
            checkNotNull(cr.openInputStream(uri)).use { source -> scratch.outputStream().use { output ->
                val buffer = ByteArray(65536)
                var copied = 0L
                while (true) {
                    val n = source.read(buffer)
                    if (n < 0) break
                    copied += n
                    if (copied > MAX_FILE_SIZE) throw IOException("File is too large")
                    output.write(buffer, 0, n)
                }
            } }
            size = scratch.length()
        }
        val total = size
        (temp?.inputStream() ?: cr.openInputStream(uri) ?: throw IOException("Cannot open file")).use { input ->
            Socket().use { s ->
                s.connect(InetSocketAddress(ip, PORT), 4000)
                s.soTimeout = 70000
                val out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
                val inp = DataInputStream(BufferedInputStream(s.getInputStream()))
                out.writeUTF(name.take(240))
                out.writeLong(total)
                out.flush()
                if (!inp.readBoolean()) throw IOException("Receiver declined or is busy")
                val buf = ByteArray(65536)
                var sent = 0L
                while (sent < total) {
                    val r = input.read(buf, 0, minOf(buf.size.toLong(), total - sent).toInt())
                    if (r < 0) throw EOFException("File size changed")
                    out.write(buf, 0, r)
                    sent += r
                    onProgress(if (total > 0) sent.toFloat() / total else 1f)
                }
                out.flush()
                if (!inp.readBoolean()) throw IOException("Transfer failed")
            }
        }
        name
        } finally { temp?.delete() }
    }
}

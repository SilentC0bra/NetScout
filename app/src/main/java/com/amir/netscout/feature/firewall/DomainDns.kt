package com.amir.netscout.feature.firewall

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Only routes the synthetic IPv4 resolver. It does not inspect or forward unrelated packets. */
internal object DomainDns {
    private const val maxWire = 1232
    private val upstream = URL("https://cloudflare-dns.com/dns-query")

    fun serve(ctx: Context, fd: ParcelFileDescriptor, domains: Set<String>, active: () -> Boolean) {
        val file = fd.fileDescriptor
        val buffer = ByteArray(1500)
        val poll = arrayOf(StructPollfd().apply { this.fd = file; events = OsConstants.POLLIN.toShort() })
        val manager = ctx.getSystemService(ConnectivityManager::class.java)
        while (active()) {
            if (Os.poll(poll, 500) == 0) continue
            if (!active()) break
            val size = try { Os.read(file, buffer, 0, buffer.size) }
            catch (e: ErrnoException) { if (e.errno == OsConstants.EAGAIN) continue else throw e }
            if (size <= 0) break
            val wire = DnsWire.extract(buffer, size) ?: continue
            val question = DnsWire.question(wire) ?: continue
            val response = if (DomainRules.blocks(question.name, domains)) DnsWire.simpleReply(wire, question.end, 3)
            else resolve(manager, wire) ?: DnsWire.simpleReply(wire, question.end, 2)
            if (!active()) break
            val reply = DnsWire.packet(buffer, response)
            try { Os.write(file, reply, 0, reply.size) }
            catch (e: ErrnoException) { if (e.errno != OsConstants.EAGAIN) throw e }
        }
    }

    @Suppress("DEPRECATION")
    private fun resolve(manager: ConnectivityManager, wire: ByteArray): ByteArray? {
        val network = (listOfNotNull(manager.activeNetwork) + manager.allNetworks).firstOrNull {
            val c = manager.getNetworkCapabilities(it)
            c?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) == true &&
                c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } ?: return null
        val connection = try { network.openConnection(upstream) as HttpsURLConnection } catch (_: Exception) { return null }
        return try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 3000
            connection.readTimeout = 4000
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(wire.size)
            connection.setRequestProperty("Content-Type", "application/dns-message")
            connection.setRequestProperty("Accept", "application/dns-message")
            connection.outputStream.use { it.write(wire) }
            if (connection.responseCode != 200 || !connection.contentType.orEmpty().startsWith("application/dns-message")) return null
            val response = ByteArray(maxWire + 1)
            var n = 0
            connection.inputStream.use {
                while (n < response.size) {
                    val read = it.read(response, n, response.size - n)
                    if (read <= 0) break
                    n += read
                }
            }
            if (n !in 12..maxWire || response[0] != wire[0] || response[1] != wire[1] || (response[2].toInt() and 0x80) == 0) null
            else response.copyOf(n)
        } catch (_: Exception) { null }
        finally { connection.disconnect() }
    }
}

internal object DnsWire {
    data class Question(val name: String, val end: Int)
    private fun ByteArray.u(i: Int) = this[i].toInt() and 255
    private fun ByteArray.word(i: Int) = (u(i) shl 8) or u(i + 1)
    private fun ByteArray.setWord(i: Int, n: Int) { this[i] = (n shr 8).toByte(); this[i + 1] = n.toByte() }

    fun extract(ip: ByteArray, size: Int): ByteArray? {
        if (size !in 40..ip.size || ip.u(0) != 0x45 || ip.u(9) != 17 || ip.word(6) and 0x3fff != 0) return null
        if (!(ip.u(16) == 10 && ip.u(17) == 77 && ip.u(18) == 0 && ip.u(19) == 53) || ip.word(22) != 53) return null
        val ipLength = ip.word(2)
        val udp = ip.word(24)
        if (ipLength > size || udp !in 20..1240 || ipLength != 20 + udp) return null
        return ip.copyOfRange(28, ipLength)
    }

    fun question(dns: ByteArray): Question? {
        if (dns.size !in 17..1232 || dns.u(2) and 0xf8 != 0 || dns.word(4) != 1 || dns.word(6) != 0 || dns.word(8) != 0) return null
        val labels = mutableListOf<String>()
        var i = 12
        while (i < dns.size && i <= 266) {
            val n = dns.u(i++)
            if (n == 0) {
                if (labels.isEmpty() || i + 4 > dns.size) return null
                return Question(labels.joinToString("."), i + 4)
            }
            if (n > 63 || i + n > dns.size || (i until i + n).any { x -> dns.u(x) !in 33..126 }) return null
            labels.add(dns.copyOfRange(i, i + n).toString(Charsets.US_ASCII))
            i += n
        }
        return null
    }

    fun simpleReply(query: ByteArray, end: Int, code: Int): ByteArray = query.copyOf(end).apply {
        this[2] = (0x80 or (query.u(2) and 1)).toByte()
        this[3] = (0x80 or code).toByte()
        setWord(6, 0); setWord(8, 0); setWord(10, 0)
    }

    fun packet(request: ByteArray, wire: ByteArray): ByteArray = ByteArray(28 + wire.size).apply {
        this[0] = 0x45; this[8] = 64; this[9] = 17
        setWord(2, size)
        request.copyInto(this, 12, 16, 20)
        request.copyInto(this, 16, 12, 16)
        setWord(10, checksum(this, 20))
        setWord(20, 53); setWord(22, request.word(20)); setWord(24, wire.size + 8)
        wire.copyInto(this, 28)
        // An IPv4 UDP checksum of zero means that it was not supplied.
    }

    private fun checksum(packet: ByteArray, size: Int): Int {
        var sum = 0
        for (i in 0 until size step 2) sum += packet.word(i)
        while (sum ushr 16 != 0) sum = (sum and 0xffff) + (sum ushr 16)
        return sum.inv() and 0xffff
    }
}

package com.amir.netscout.feature.share

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.amir.netscout.Net
import com.amir.netscout.Share
import com.amir.netscout.feature.devices.LocalSubnet
import java.io.*
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.file.Files
import java.security.*
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.UUID
import javax.net.ssl.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal data class QrLink(val host: String, val port: Int, val secret: String, val fingerprint: String) {
    fun encode() = "netscout-transfer-v1:$host:$port:$secret:$fingerprint"
    companion object {
        private val format = Regex("netscout-transfer-v1:([0-9.]{7,15}):([0-9]{1,5}):([0-9a-f]{48}):([0-9a-f]{64})")
        fun parse(text: String): QrLink? {
            if (text.length > 160) return null
            val m = format.matchEntire(text) ?: return null
            val (host, port, secret, fp) = m.destructured
            val n = port.toIntOrNull()?.takeIf { it in 1024..65535 } ?: return null
            if (LocalSubnet.parseIp(host) == null) return null
            return QrLink(host, n, secret, fp)
        }
    }
}

internal object QrTransfer {
    private const val maxFile = 2L * 1024 * 1024 * 1024
    private val random = SecureRandom()
    data class Item(val name: String, val size: Long)
    data class Offer(val link: QrLink, val item: Item)
    private data class Wifi(val network: Network, val ip: String, val prefix: Int)
    private fun wifi(ctx: Context): Wifi {
        val cm = checkNotNull(ctx.getSystemService(ConnectivityManager::class.java))
        val network = checkNotNull(cm.activeNetwork)
        check(cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true)
        val info = checkNotNull(Net.info(ctx))
        check(LocalSubnet.forScan(info.ip, info.prefix) != null)
        return Wifi(network, info.ip, info.prefix)
    }

    private fun sameLink(w: Wifi, other: String): Boolean {
        val ip = LocalSubnet.parseIp(w.ip) ?: return false
        val remote = LocalSubnet.parseIp(other) ?: return false
        if (w.prefix !in 1..30) return false
        val shift = 32 - w.prefix
        val tail = remote and ((1L shl shift) - 1)
        return ip != remote && ip ushr shift == remote ushr shift && tail != 0L && tail != (1L shl shift) - 1
    }

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
    private fun fingerprint(cert: X509Certificate) = MessageDigest.getInstance("SHA-256").digest(cert.encoded).hex()
    private fun safeName(name: String) = File(name).name.replace(Regex("[^\\p{L}\\p{N}._ -]"), "_").take(120).trim('.', ' ').ifBlank { "file" }

    private fun fileInfo(ctx: Context, uri: Uri): Item {
        val item = ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            check(c.moveToFirst())
            val size = c.getColumnIndex(OpenableColumns.SIZE)
            check(size >= 0 && !c.isNull(size))
            Item(safeName(c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) ?: "file"), c.getLong(size))
        } ?: error("No file metadata")
        require(item.size in 0..maxFile)
        return item
    }

    suspend fun send(ctx: Context, uri: Uri, show: suspend (Offer) -> Unit) = withContext(Dispatchers.IO) {
        val w = wifi(ctx)
        val item = fileInfo(ctx, uri)
        val alias = "ns_qr_${UUID.randomUUID()}"
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        try {
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply {
                initialize(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                    .build())
            }.generateKeyPair()
            val chain = arrayOf(ks.getCertificate(alias) as X509Certificate)
            val key = ks.getKey(alias, null) as PrivateKey
            val km = object : X509ExtendedKeyManager() {
                override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null
                override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?): String? = null
                override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = if (keyType == "EC") arrayOf(alias) else null
                override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?) = if (keyType == "EC") alias else null
                override fun getCertificateChain(which: String?) = chain.takeIf { which == alias }
                override fun getPrivateKey(which: String?) = key.takeIf { which == alias }
            }
            val tls = SSLContext.getInstance("TLS").apply { init(arrayOf<KeyManager>(km), null, random) }
            val secret = ByteArray(24).also(random::nextBytes).hex()
            val local = InetAddress.getByName(w.ip)
            val server = tls.serverSocketFactory.createServerSocket(0, 1, local) as SSLServerSocket
            server.use {
                server.soTimeout = 120_000
                server.enabledProtocols = server.supportedProtocols.filter { it == "TLSv1.3" || it == "TLSv1.2" }.toTypedArray()
                show(Offer(QrLink(w.ip, server.localPort, secret, fingerprint(chain[0])), item))
                // Wait briefly in interruptible increments because ServerSocket reads do not always react to interruption on Android.
                val until = android.os.SystemClock.elapsedRealtime() + 120_000
                server.soTimeout = 500
                var client: SSLSocket? = null
                while (client == null && android.os.SystemClock.elapsedRealtime() < until && wifi(ctx) == w) {
                    client = runInterruptible { try { server.accept() as SSLSocket } catch (_: java.net.SocketTimeoutException) { null } }
                }
                checkNotNull(client).use { socket ->
                    check(sameLink(w, socket.inetAddress.hostAddress.orEmpty()) && wifi(ctx) == w)
                    socket.soTimeout = 8_000
                    runInterruptible { socket.startHandshake() }
                    val inp = DataInputStream(BufferedInputStream(socket.inputStream))
                    val out = DataOutputStream(BufferedOutputStream(socket.outputStream))
                    runInterruptible {
                        check(MessageDigest.isEqual(secret.toByteArray(Charsets.US_ASCII), inp.readUTF().toByteArray(Charsets.US_ASCII)))
                        out.writeUTF(item.name); out.writeLong(item.size); out.flush()
                    }
                    socket.soTimeout = 60_000
                    if (!runInterruptible { inp.readBoolean() }) return@withContext false
                    check(wifi(ctx) == w)
                    runInterruptible {
                        checkNotNull(ctx.contentResolver.openInputStream(uri)).use { copyExact(it, out, item.size) }
                        out.flush(); inp.readBoolean()
                    }
                }
            }
        } finally { runCatching { ks.deleteEntry(alias) } }
    }

    suspend fun receive(ctx: Context, link: QrLink, accept: suspend (Item) -> Boolean): File? = withContext(Dispatchers.IO) {
        val w = wifi(ctx)
        require(sameLink(w, link.host))
        val verifier = object : X509TrustManager {
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) { throw CertificateException("Client certificates are not used") }
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                val actual = chain?.singleOrNull() ?: throw CertificateException("Missing QR certificate")
                actual.checkValidity()
                if (!MessageDigest.isEqual(fingerprint(actual).toByteArray(), link.fingerprint.toByteArray())) throw CertificateException("QR certificate mismatch")
            }
        }
        val tls = SSLContext.getInstance("TLS").apply { init(null, arrayOf<TrustManager>(verifier), random) }
        Socket().use { raw ->
            w.network.bindSocket(raw)
            runInterruptible { raw.connect(InetSocketAddress(link.host, link.port), 5_000) }
            (tls.socketFactory.createSocket(raw, link.host, link.port, true) as SSLSocket).use { sock ->
                sock.enabledProtocols = sock.supportedProtocols.filter { it == "TLSv1.3" || it == "TLSv1.2" }.toTypedArray()
                sock.soTimeout = 8_000
                runInterruptible { sock.startHandshake() }
                val input = DataInputStream(BufferedInputStream(sock.inputStream))
                val output = DataOutputStream(BufferedOutputStream(sock.outputStream))
                val item = runInterruptible {
                    output.writeUTF(link.secret); output.flush()
                    Item(safeName(input.readUTF()), input.readLong()).also { require(it.size in 0..maxFile) }
                }
                val ready = withTimeoutOrNull(45_000) { accept(item) } == true && wifi(ctx) == w
                runInterruptible { output.writeBoolean(ready); output.flush() }
                if (!ready) return@withContext null
                val folder = Share.inbox(ctx)
                val dest = folder.resolve(item.name.takeUnless { folder.resolve(it).exists() } ?: "${UUID.randomUUID()}_${item.name}")
                val temp = File.createTempFile("netscout-qr-", ".part", folder)
                try {
                    sock.soTimeout = 20_000
                    runInterruptible {
                        temp.outputStream().buffered().use { copyExact(input, it, item.size) }
                        Files.move(temp.toPath(), dest.toPath())
                        output.writeBoolean(true); output.flush()
                    }
                    dest
                } finally { temp.delete() }
            }
        }
    }

    private fun copyExact(input: InputStream, output: OutputStream, size: Long) {
        val buffer = ByteArray(64 * 1024)
        var left = size
        while (left > 0) {
            if (Thread.currentThread().isInterrupted) throw InterruptedIOException()
            val n = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
            if (n == -1) throw EOFException()
            output.write(buffer, 0, n); left -= n
        }
    }
}

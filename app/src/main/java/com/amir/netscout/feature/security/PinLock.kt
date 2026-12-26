package com.amir.netscout.feature.security

import android.content.Context
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.amir.netscout.storage.CipherValues
import java.security.MessageDigest
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal object PinLock {
    private const val alias = "netscout.pin-verifier.v2"
    private const val format = "android-keystore-hmac-v1"
    private val purpose = "com.amir.netscout:app-pin:v2".toByteArray(Charsets.UTF_8)
    private const val delayMs = 60_000L
    private var untilElapsed = 0L
    enum class Result { OK, WRONG, WAIT }

    fun exists(context: Context) = CipherValues(context, "pin").getString("verifier", null) != null

    @Synchronized
    fun enroll(context: Context, pin: CharArray) {
        require(pin.size in 6..12 && pin.all { it in '0'..'9' })
        val db = CipherValues(context, "pin")
        check(db.getString("verifier", null) == null)
        val salt = ByteArray(32).also(SecureRandom()::nextBytes)
        val hash = tag(pin, salt, true)
        try {
            db.edit().putString("format", format).putString("salt", encode(salt)).putString("verifier", encode(hash)).apply()
        } finally { hash.fill(0) }
    }

    @Synchronized
    fun verify(context: Context, pin: CharArray): Result {
        val db = CipherValues(context, "pin")
        val now = System.currentTimeMillis()
        val until = db.getLong("until", 0L)
        if (SystemClock.elapsedRealtime() < untilElapsed || until > now) return Result.WAIT
        val expected = decode(checkNotNull(db.getString("verifier", null)))
        val salt = decode(checkNotNull(db.getString("salt", null)))
        check(expected.size == 32 && salt.size == 32)
        val storedFormat = db.getString("format", null)
        val candidate = when (storedFormat) {
            format -> tag(pin, salt, false)
            null -> legacyVerifier(pin, salt)
            else -> error("Unsupported PIN verifier")
        }
        val ok = try { MessageDigest.isEqual(expected, candidate) }
        finally { expected.fill(0); candidate.fill(0) }
        if (ok) {
            val editor = db.edit().putInt("failures", 0).putLong("until", 0L)
            if (storedFormat == null) {
                val replacement = tag(pin, salt, true)
                try { editor.putString("format", format).putString("verifier", encode(replacement)) }
                finally { replacement.fill(0) }
            }
            editor.apply()
            return Result.OK
        }
        val count = db.getInt("failures", 0) + 1
        if (count >= 5) {
            untilElapsed = SystemClock.elapsedRealtime() + delayMs
            db.edit().putInt("failures", 0).putLong("until", now + delayMs).apply()
            return Result.WAIT
        }
        db.edit().putInt("failures", count).apply()
        return Result.WRONG
    }

    /** Android Keystore holds a per-install, non-exportable HMAC key. The stored verifier
     * therefore cannot be used for offline PIN guessing without that key. */
    private fun tag(pin: CharArray, salt: ByteArray, allowCreate: Boolean): ByteArray {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = (store.getKey(alias, null) as? SecretKey) ?: run {
            check(allowCreate) { "PIN verifier key unavailable" }
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                    .setKeySize(256).setDigests(KeyProperties.DIGEST_SHA256).build())
            }.generateKey()
        }
        val input = ByteArray(pin.size) { i -> pin[i].code.toByte() }
        return try {
            Mac.getInstance("HmacSHA256").apply { init(key); update(purpose); update(salt) }.doFinal(input)
        } finally { input.fill(0) }
    }

    // Only used to upgrade the pre-release PIN format if a QA install enrolled it.
    private fun legacyVerifier(pin: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin, salt, 600_000, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }

    private fun encode(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun decode(s: String) = Base64.decode(s, Base64.NO_WRAP)
}

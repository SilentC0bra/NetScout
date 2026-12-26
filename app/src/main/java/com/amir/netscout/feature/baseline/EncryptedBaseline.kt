package com.amir.netscout.feature.baseline

import java.io.InputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Versioned, authenticated export. Header, salt and nonce are stored with the file, not the password. */
internal object EncryptedBaseline {
    private val magic = "NetScoutBackup1\n".toByteArray(Charsets.US_ASCII)
    private const val limit = 512 * 1024
    private const val saltSize = 16
    private const val nonceSize = 12
    private const val tagSize = 16
    private const val iterations = 600_000
    private val random = SecureRandom()
    private val overhead = magic.size + saltSize + nonceSize + tagSize

    fun encrypt(input: ByteArray, password: CharArray): ByteArray {
        require(input.size in 1..limit && password.size in 12..128)
        val salt = ByteArray(saltSize).also(random::nextBytes)
        val nonce = ByteArray(nonceSize).also(random::nextBytes)
        val header = magic + salt + nonce
        return header + cipher(Cipher.ENCRYPT_MODE, password, salt, nonce, header).doFinal(input)
    }

    fun decrypt(input: InputStream, password: CharArray): ByteArray {
        require(password.size in 12..128)
        val data = readBounded(input, limit + overhead)
        require(data.size in (overhead + 1)..(limit + overhead))
        require(data.copyOfRange(0, magic.size).contentEquals(magic))
        val nonceStart = magic.size + saltSize
        val dataStart = nonceStart + nonceSize
        return cipher(Cipher.DECRYPT_MODE, password, data.copyOfRange(magic.size, nonceStart),
            data.copyOfRange(nonceStart, dataStart), data.copyOfRange(0, dataStart))
            .doFinal(data, dataStart, data.size - dataStart)
    }

    private fun cipher(mode: Int, password: CharArray, salt: ByteArray, nonce: ByteArray, header: ByteArray): Cipher {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        try {
            val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return try {
                Cipher.getInstance("AES/GCM/NoPadding").apply {
                    init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(tagSize * 8, nonce))
                    updateAAD(header)
                }
            } finally { key.fill(0) }
        } finally { spec.clearPassword() }
    }

    private fun readBounded(input: InputStream, max: Int): ByteArray {
        val buffer = ByteArray(8192)
        val output = java.io.ByteArrayOutputStream()
        while (true) {
            val count = input.read(buffer)
            if (count < 0) return output.toByteArray()
            require(count <= max - output.size())
            output.write(buffer, 0, count)
        }
    }
}

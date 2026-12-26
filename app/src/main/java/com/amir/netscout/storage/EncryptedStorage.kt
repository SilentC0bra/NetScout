package com.amir.netscout.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import net.zetetic.database.sqlcipher.SQLiteDatabase
import org.json.JSONArray
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** SQLCipher holds app data; the Android Keystore wraps its independent, random database key. */
internal object EncryptedStorage {
    private const val alias = "netscout.sqlcipher.wrap.v1"
    private val aad = "com.amir.netscout:database-key:v1".toByteArray(Charsets.UTF_8)
    private val legacy = listOf("netscout", "fw")
    @Volatile private var database: SQLiteDatabase? = null

    @Synchronized
    fun open(context: Context): SQLiteDatabase {
        database?.let { return it }
        val ctx = context.applicationContext
        val file = ctx.getDatabasePath("netscout-v1.cipher")
        check(file.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        System.loadLibrary("sqlcipher")
        val password = key(ctx, file.exists())
        // SQLCipher's connection-pool configuration retains the supplied byte array.
        // Keep the pool's key intact until close; zero it on all failed openings.
        val db = try {
            SQLiteDatabase.openDatabase(file.path, password, null, SQLiteDatabase.CREATE_IF_NECESSARY,
                { _, failure -> throw failure }, null)
        } catch (e: Throwable) {
            password.fill(0)
            throw e
        }
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS app_values (scope TEXT NOT NULL, name TEXT NOT NULL, data TEXT NOT NULL, PRIMARY KEY(scope,name))")
            migrate(ctx, db)
            database = db
            return db
        } catch (e: Throwable) {
            try { db.close() } finally { password.fill(0) }
            throw e
        }
    }

    private fun key(ctx: Context, databaseExists: Boolean): ByteArray {
        val envelope = AtomicFile(File(ctx.noBackupFilesDir, "netscout-key-v1"))
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val wrapped = try { envelope.readFully() } catch (_: FileNotFoundException) { null }
        if (wrapped != null) {
            check(wrapped.size == 61 && wrapped[0] == 1.toByte()) { "Invalid database key envelope" }
            val key = store.getKey(alias, null) as? SecretKey ?: error("Database wrapping key unavailable")
            return Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, wrapped.copyOfRange(1, 13)))
                updateAAD(aad)
            }.doFinal(wrapped, 13, wrapped.size - 13)
        }
        check(!databaseExists) { "Database key envelope unavailable" }
        val key = (store.getKey(alias, null) as? SecretKey) ?: KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore"
        ).apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
        val bytes = ByteArray(32).also(SecureRandom()::nextBytes)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key); updateAAD(aad) }
            check(cipher.iv.size == 12)
            val wrapped = byteArrayOf(1) + cipher.iv + cipher.doFinal(bytes)
            val f = envelope.startWrite()
            try { f.write(wrapped); f.fd.sync(); envelope.finishWrite(f) }
            catch (e: Exception) { envelope.failWrite(f); throw e }
            check(envelope.readFully().contentEquals(wrapped))
            return bytes
        } catch (e: Exception) {
            bytes.fill(0)
            throw e
        }
    }

    private fun migrate(ctx: Context, db: SQLiteDatabase) {
        if (read(db, "internal", "legacy-v1") == null) {
            val rows = legacy.associateWith { scope ->
                ctx.getSharedPreferences(scope, Context.MODE_PRIVATE).all.mapValues { (_, value) ->
                    when (value) {
                        is String, is Int, is Long, is Float, is Boolean -> value.toString()
                        is Set<*> -> JSONArray(value.map { require(it is String); it }).toString()
                        else -> error("Unsupported legacy storage value")
                    }
                }
            }
            db.beginTransaction()
            try {
                for ((scope, values) in rows) for ((name, data) in values) {
                    write(db, scope, name, data)
                    check(read(db, scope, name) == data) { "Migration readback did not match" }
                }
                write(db, "internal", "legacy-v1", "done")
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
        }
        // Only remove obsolete plaintext after SQLCipher's migration transaction commits.
        for (scope in legacy) {
            val old = ctx.getSharedPreferences(scope, Context.MODE_PRIVATE)
            if (old.all.isNotEmpty()) check(ctx.deleteSharedPreferences(scope)) { "Unable to remove legacy plaintext" }
        }
    }

    fun read(db: SQLiteDatabase, scope: String, name: String): String? = db.rawQuery(
        "SELECT data FROM app_values WHERE scope=? AND name=?", arrayOf(scope, name)
    ).use { if (it.moveToFirst()) it.getString(0) else null }

    fun write(db: SQLiteDatabase, scope: String, name: String, data: String) {
        db.execSQL("INSERT OR REPLACE INTO app_values (scope,name,data) VALUES (?,?,?)", arrayOf(scope, name, data))
    }
}

/** Small adapter keeps legacy settings behavior while both namespaces move to SQLCipher. */
internal class CipherValues(context: Context, private val scope: String) {
    private val db = EncryptedStorage.open(context)
    fun getString(key: String, fallback: String?): String? = EncryptedStorage.read(db, scope, key) ?: fallback
    fun getInt(key: String, fallback: Int): Int = getString(key, null)?.toIntOrNull() ?: fallback
    fun getLong(key: String, fallback: Long): Long = getString(key, null)?.toLongOrNull() ?: fallback
    fun getFloat(key: String, fallback: Float): Float = getString(key, null)?.toFloatOrNull() ?: fallback
    fun getBoolean(key: String, fallback: Boolean): Boolean = getString(key, null)?.toBooleanStrictOrNull() ?: fallback
    fun getStringSet(key: String, fallback: Set<String>): Set<String> = getString(key, null)?.let {
        val a = JSONArray(it)
        (0 until a.length()).map(a::getString).toSet()
    } ?: fallback

    fun edit() = Editor()

    inner class Editor {
        private val values = linkedMapOf<String, String>()
        fun putString(k: String, v: String) = apply { values[k] = v }
        fun putInt(k: String, v: Int) = putString(k, v.toString())
        fun putLong(k: String, v: Long) = putString(k, v.toString())
        fun putFloat(k: String, v: Float) = putString(k, v.toString())
        fun putBoolean(k: String, v: Boolean) = putString(k, v.toString())
        fun putStringSet(k: String, v: Set<String>) = putString(k, JSONArray(v.sorted()).toString())
        fun apply() {
            db.beginTransaction()
            try {
                for ((name, value) in values) EncryptedStorage.write(db, scope, name, value)
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
        }
    }
}

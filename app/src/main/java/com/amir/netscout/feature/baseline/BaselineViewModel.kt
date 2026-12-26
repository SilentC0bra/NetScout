package com.amir.netscout.feature.baseline

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amir.netscout.Meta
import com.amir.netscout.Net
import com.amir.netscout.R
import com.amir.netscout.Store
import com.amir.netscout.localized
import com.amir.netscout.t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class BaselineViewModel(private val app: Application) : AndroidViewModel(app) {
    internal data class Target(val id: String, val label: String)
    private data class Pending(val target: Target, val password: CharArray?)
    private var pending: Pending? = null
    private var previewTarget: Target? = null
    var preview by mutableStateOf<Map<String, Meta>?>(null)
        private set
    val previewNetwork: String get() = previewTarget?.label.orEmpty()
    var status by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set

    fun current(): Target? = Net.info(app)?.let { net -> net.networkId?.let { Target(it, net.ssid) } }
    fun prepare(password: CharArray?): Boolean {
        cancelPicker()
        val target = current() ?: run { password?.fill('\u0000'); return false }
        pending = Pending(target, password)
        return true
    }

    fun cancelPicker() { pending?.password?.fill('\u0000'); pending = null }

    fun export(uri: Uri?) {
        val request = pending ?: return
        pending = null
        val password = request.password ?: return
        if (uri == null || busy) { password.fill('\u0000'); return }
        val snapshot = Store.profileEntries(request.target.id).mapValues { it.value.copy() }
        busy = true; status = ""
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val plain = Baseline.encode(snapshot)
                    try {
                        val encrypted = EncryptedBaseline.encrypt(plain, password)
                        checkNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { it.write(encrypted) }
                    } finally { plain.fill(0) }
                }
                status = localized(R.string.ns_127)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = localized(R.string.ns_128) }
            finally { password.fill('\u0000'); busy = false }
        }
    }

    fun previewImport(uri: Uri?) {
        val request = pending ?: return
        pending = null
        if (uri == null || busy) { request.password?.fill('\u0000'); return }
        busy = true; status = ""
        viewModelScope.launch {
            try {
                preview = withContext(Dispatchers.IO) {
                    checkNotNull(app.contentResolver.openInputStream(uri)).use { stream ->
                        if (request.password == null) Baseline.decode(stream)
                        else {
                            val plain = EncryptedBaseline.decrypt(stream, request.password)
                            try { Baseline.decode(plain.inputStream()) } finally { plain.fill(0) }
                        }
                    }
                }
                previewTarget = request.target
                if (preview.isNullOrEmpty()) { dismiss(); status = localized(R.string.ns_129) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { dismiss(); status = if (request.password == null) localized(R.string.ns_130)
                else t("Wrong password or invalid backup.", "كلمة المرور خاطئة أو النسخة غير صالحة.", "Mot de passe incorrect ou sauvegarde invalide.") }
            finally { request.password?.fill('\u0000'); busy = false }
        }
    }

    fun previewLegacy() {
        val target = current() ?: return
        preview = Store.legacyTrusted().takeIf { it.isNotEmpty() }
        previewTarget = target
    }

    fun confirmImport() {
        val data = preview ?: return
        val target = previewTarget ?: return
        status = try {
            check(current()?.id == target.id)
            Store.mergeBaseline(target.id, data)
            localized(R.string.ns_139)
        } catch (_: Exception) { t("Import stopped. Check the current Wi-Fi and try again.", "توقف الاستيراد. تحقق من شبكة الواي فاي وأعد المحاولة.", "Import arrêté. Vérifiez le Wi-Fi actif puis réessayez.") }
        dismiss()
    }

    fun dismiss() { preview = null; previewTarget = null }
    override fun onCleared() { cancelPicker(); super.onCleared() }
}

package com.amir.netscout.feature.baseline

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amir.netscout.Meta
import com.amir.netscout.R
import com.amir.netscout.Store
import com.amir.netscout.localized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The permission result may arrive while the PIN gate is showing. Hold the preview until unlock. */
internal class BaselineViewModel(private val app: Application) : AndroidViewModel(app) {
    var preview by mutableStateOf<Map<String, Meta>?>(null)
        private set
    var status by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set

    fun export(uri: Uri) {
        if (busy) return
        val snapshot = Store.meta.mapValues { it.value.copy() }
        busy = true; status = ""
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val bytes = Baseline.encode(snapshot)
                    checkNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                }
                status = localized(R.string.ns_127)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = localized(R.string.ns_128) }
            finally { busy = false }
        }
    }

    fun previewImport(uri: Uri) {
        if (busy) return
        busy = true; status = ""
        viewModelScope.launch {
            try {
                preview = withContext(Dispatchers.IO) { checkNotNull(app.contentResolver.openInputStream(uri)).use(Baseline::decode) }
                if (preview.isNullOrEmpty()) { preview = null; status = localized(R.string.ns_129) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = localized(R.string.ns_130) }
            finally { busy = false }
        }
    }

    fun confirmImport() {
        val data = preview ?: return
        status = try { Store.mergeBaseline(data); localized(R.string.ns_139) }
        catch (_: Exception) { localized(R.string.ns_140) }
        preview = null
    }

    fun dismiss() { preview = null }
}

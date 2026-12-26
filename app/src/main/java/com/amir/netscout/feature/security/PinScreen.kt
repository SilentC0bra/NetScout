package com.amir.netscout.feature.security

import com.amir.netscout.localized
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.amir.netscout.t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun PinScreen(create: Boolean, generation: Int, onSuccess: (Int) -> Unit, onStorageFailure: () -> Unit) {
    val ctx = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val confirmFocus = remember { FocusRequester() }
    var pin by remember(generation) { mutableStateOf("") }
    var confirm by remember(generation) { mutableStateOf("") }
    var message by remember(generation) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val valid = pin.length in 6..12 && (!create || confirm == pin)
    val title = if (create) localized(com.amir.netscout.R.string.ns_183) else localized(com.amir.netscout.R.string.ns_184)
    fun submit() {
        if (busy || !valid) return
        keyboard?.hide()
        val chars = pin.toCharArray()
        val requestGeneration = generation
        pin = ""; confirm = ""; busy = true; message = ""
        try {
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        if (create) { PinLock.enroll(ctx, chars); PinLock.Result.OK }
                        else PinLock.verify(ctx, chars)
                    }
                    when (result) {
                        PinLock.Result.OK -> onSuccess(requestGeneration)
                        PinLock.Result.WRONG -> message = localized(com.amir.netscout.R.string.ns_185)
                        PinLock.Result.WAIT -> message = localized(com.amir.netscout.R.string.ns_186)
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { onStorageFailure() }
                finally { chars.fill('\u0000'); busy = false }
            }
        } catch (e: Exception) { chars.fill('\u0000'); throw e }
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(24.dp), contentAlignment = Alignment.Center) {
        ElevatedCard(Modifier.widthIn(max = 440.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("NETSCOUT", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                Text(title, style = MaterialTheme.typography.headlineSmall)
                if (create) Text(localized(com.amir.netscout.R.string.ns_187))
                OutlinedTextField(pin, { pin = it.filter { c -> c in '0'..'9' }.take(12) }, Modifier.fillMaxWidth(),
                    singleLine = true, enabled = !busy, label = { Text(localized(com.amir.netscout.R.string.ns_188)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = if (create) ImeAction.Next else ImeAction.Done),
                    keyboardActions = KeyboardActions(onNext = { confirmFocus.requestFocus() }, onDone = { submit() }),
                    visualTransformation = PasswordVisualTransformation())
                if (create) OutlinedTextField(confirm, { confirm = it.filter { c -> c in '0'..'9' }.take(12) }, Modifier.fillMaxWidth().focusRequester(confirmFocus),
                    singleLine = true, enabled = !busy, label = { Text(localized(com.amir.netscout.R.string.ns_189)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }), visualTransformation = PasswordVisualTransformation())
                if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Button(onClick = { submit() }, enabled = valid && !busy, modifier = Modifier.fillMaxWidth()) { Text(title) }
            }
        }
    }
}

package com.amir.netscout.feature.baseline

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.unit.dp
import com.amir.netscout.Store
import com.amir.netscout.t

@Composable
internal fun BaselinePanel() {
    val model: BaselineViewModel = viewModel()
    var mode by remember { mutableStateOf(0) }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var permissionTick by remember { mutableIntStateOf(0) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissionTick++ }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream"), model::export)
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), model::previewImport)
    val target = remember(permissionTick, Store.tick) { model.current() }
    val pickerTypes = arrayOf("application/octet-stream", "application/json", "text/plain", "application/x-netscout-backup")
    fun dismiss() { mode = 0; password = ""; repeat = "" }
    Text(t("Trusted devices by Wi-Fi", "الأجهزة الموثوقة حسب الشبكة", "Appareils de confiance par Wi-Fi"), style = MaterialTheme.typography.titleMedium)
    if (target == null) {
        Text(t("Connect to Wi-Fi and allow location so Android can identify the network.", "اتصل بالواي فاي واسمح بالموقع حتى يتعرّف أندرويد على الشبكة.", "Connectez-vous au Wi-Fi et autorisez la localisation pour identifier le réseau."))
        TextButton(onClick = { permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)) }) {
            Text(t("Allow location access", "السماح بإذن الموقع", "Autoriser la localisation"))
        }
    } else {
        Text(target.label, style = MaterialTheme.typography.labelLarge)
        OutlinedButton(onClick = { mode = 1 }, enabled = !model.busy && Store.baseline(target.id)) {
            Text(t("Export encrypted backup", "تصدير نسخة مشفّرة", "Exporter une sauvegarde chiffrée"))
        }
        OutlinedButton(onClick = { mode = 2 }, enabled = !model.busy) {
            Text(t("Import encrypted backup", "استيراد نسخة مشفّرة", "Importer une sauvegarde chiffrée"))
        }
        TextButton(onClick = { if (model.prepare(null)) import.launch(pickerTypes) }, enabled = !model.busy) {
            Text(t("Import legacy JSON file", "استيراد ملف JSON قديم", "Importer un fichier JSON ancien"))
        }
        if (Store.legacyTrusted().isNotEmpty()) TextButton(onClick = { model.previewLegacy() }, enabled = !model.busy) {
            Text(t("Copy trusted devices from 4.2.1 to this Wi-Fi", "نسخ قائمة 4.2.1 إلى هذه الشبكة", "Copier la liste 4.2.1 vers ce Wi-Fi"))
        }
    }
    if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (model.status.isNotEmpty()) Text(model.status)
    if (mode != 0) AlertDialog(onDismissRequest = ::dismiss,
        title = { Text(t("Backup password", "كلمة مرور النسخة", "Mot de passe de sauvegarde")) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t("Use at least 12 characters. The app PIN cannot recover this backup.", "استعمل 12 حرفاً على الأقل. لا يمكن استرجاع النسخة برمز قفل التطبيق.", "Utilisez au moins 12 caractères. Le code PIN ne permet pas de récupérer la sauvegarde."))
            OutlinedTextField(password, { if (it.length <= 128) password = it }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                label = { Text(t("Password", "كلمة المرور", "Mot de passe")) })
            if (mode == 1) OutlinedTextField(repeat, { if (it.length <= 128) repeat = it }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                label = { Text(t("Repeat password", "تأكيد كلمة المرور", "Confirmer le mot de passe")) })
        } },
        confirmButton = { TextButton(enabled = password.length >= 12 && (mode != 1 || password == repeat), onClick = {
            val exportMode = mode == 1
            val ready = model.prepare(password.toCharArray())
            dismiss()
            if (ready) { if (exportMode) export.launch("netscout-trusted-devices.nsb") else import.launch(pickerTypes) }
        }) { Text(t("Continue", "متابعة", "Continuer")) } },
        dismissButton = { TextButton(onClick = ::dismiss) { Text(t("Cancel", "إلغاء", "Annuler")) } })
    model.preview?.let { items -> AlertDialog(onDismissRequest = model::dismiss,
        title = { Text(t("Import trusted devices?", "استيراد الأجهزة الموثوقة؟", "Importer les appareils de confiance ?")) },
        text = { Text(t("${items.size} devices will be merged into ${model.previewNetwork}; existing notes stay.",
            "سيتم دمج ${items.size} جهازاً في ${model.previewNetwork} مع إبقاء الملاحظات الحالية.",
            "${items.size} appareils seront ajoutés à ${model.previewNetwork} sans écraser les notes.")) },
        confirmButton = { TextButton(onClick = model::confirmImport) { Text(t("Import", "استيراد", "Importer")) } },
        dismissButton = { TextButton(onClick = model::dismiss) { Text(t("Cancel", "إلغاء", "Annuler")) } }) }
}

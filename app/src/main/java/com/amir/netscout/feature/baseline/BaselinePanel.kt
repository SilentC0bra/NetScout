package com.amir.netscout.feature.baseline

import com.amir.netscout.localized
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.unit.dp
import com.amir.netscout.t

@Composable
internal fun BaselinePanel() {
    val model: BaselineViewModel = viewModel()
    var confirmExport by remember { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(model::export)
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(model::previewImport)
    }
    Text(localized(com.amir.netscout.R.string.ns_131), style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { confirmExport = true }, enabled = !model.busy) { Text(localized(com.amir.netscout.R.string.ns_132)) }
        OutlinedButton(onClick = { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, enabled = !model.busy) { Text(localized(com.amir.netscout.R.string.ns_133)) }
    }
    if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (model.status.isNotEmpty()) Text(model.status)
    if (confirmExport) AlertDialog(onDismissRequest = { confirmExport = false },
        title = { Text(localized(com.amir.netscout.R.string.ns_134)) },
        text = { Text(localized(com.amir.netscout.R.string.ns_135)) },
        confirmButton = { TextButton(onClick = { confirmExport = false; export.launch("netscout-trusted-devices.json") }) { Text(localized(com.amir.netscout.R.string.ns_136)) } },
        dismissButton = { TextButton(onClick = { confirmExport = false }) { Text(localized(com.amir.netscout.R.string.ns_137)) } })
    model.preview?.let { entries -> AlertDialog(onDismissRequest = { model.dismiss() },
        title = { Text(if (entries.size == 1) t("Import 1 trusted device?", "استيراد جهاز موثوق واحد؟", "Importer 1 appareil de confiance ?")
            else t("Import ${entries.size} trusted devices?", "استيراد الأجهزة الموثوقة (${entries.size})؟", "Importer ${entries.size} appareils de confiance ?")) },
        text = { Text(localized(com.amir.netscout.R.string.ns_138)) },
        confirmButton = { TextButton(onClick = {
            model.confirmImport()
        }) { Text(localized(com.amir.netscout.R.string.ns_133)) } },
        dismissButton = { TextButton(onClick = { model.dismiss() }) { Text(localized(com.amir.netscout.R.string.ns_137)) } }) }
}

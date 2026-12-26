package com.amir.netscout.feature.share

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.amir.netscout.Store
import com.amir.netscout.t
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

@Composable
internal fun QrSharePanel() {
    val ctx = LocalContext.current
    val session = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var offer by remember { mutableStateOf<QrTransfer.Offer?>(null) }
    var pending by remember { mutableStateOf<Pair<QrTransfer.Item, CompletableDeferred<Boolean>>?>(null) }
    var received by remember { mutableStateOf<File?>(null) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val failure = t("Could not transfer. Keep both devices on the same Wi-Fi and open a fresh QR. Files need a known size and must be 2 GiB or smaller.",
        "التحويل ما خدمش. خلي الجهازين على نفس الواي فاي وافتح كود جديد. لازم حجم الملف يكون معروف وما يفوتش 2 GiB.",
        "Échec du transfert. Gardez les deux appareils sur le même Wi-Fi et créez un nouveau QR. Le fichier doit avoir une taille connue et ne pas dépasser 2 Gio.")
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) {
            busy = true; status = ""; received = null
            job = session.launch {
                try {
                    val sent = QrTransfer.send(ctx, uri) { next -> withContext(Dispatchers.Main) { offer = next } }
                    status = if (sent) t("File sent.", "الملف تبعث.", "Fichier envoyé.") else t("The other device declined.", "الجهاز الثاني رفض.", "L’autre appareil a refusé.")
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { status = failure }
                finally { offer = null; busy = false }
            }
        }
    }
    val scan = rememberLauncherForActivityResult(ScanContract()) { result ->
        val text = result.contents
        if (text != null && !busy) {
            val link = QrLink.parse(text)
            if (link == null) status = t("That is not a NetScout transfer QR.", "هذا ماشي كود إرسال تاع NetScout.", "Ce code n’est pas un QR de transfert NetScout.")
            else {
                busy = true; status = ""; received = null
                job = session.launch {
                    try {
                        val file = QrTransfer.receive(ctx, link) { item ->
                            val decision = CompletableDeferred<Boolean>()
                            withContext(Dispatchers.Main) { pending = item to decision }
                            decision.await()
                        }
                        received = file
                        status = if (file != null) t("File received.", "الملف وصل.", "Fichier reçu.") else t("Transfer declined or expired.", "تلغى التحويل أو فات وقتو.", "Transfert refusé ou expiré.")
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { status = failure }
                    finally { pending = null; busy = false }
                }
            }
        }
    }
    Text(t("Choose a file on one device. On the second device, scan its QR and confirm the name and size before receiving.",
        "اختار ملف في الجهاز الأول. في الجهاز الثاني امسح الكود وأكّد اسم الملف وحجمو قبل الاستلام.",
        "Choisissez un fichier sur un appareil. Sur l’autre, scannez le QR puis confirmez le nom et la taille."))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { pick.launch(arrayOf("*/*")) }, enabled = !busy) { Text(t("Choose file", "اختار ملف", "Choisir un fichier")) }
        OutlinedButton(onClick = {
            scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setBeepEnabled(false)
                .setPrompt(t("Scan NetScout QR", "امسح كود NetScout", "Scanner le QR NetScout")))
        }, enabled = !busy) { Text(t("Scan QR", "امسح الكود", "Scanner le QR")) }
    }
    offer?.let { data ->
        val image = remember(data.link) {
            val matrix = QRCodeWriter().encode(data.link.encode(), BarcodeFormat.QR_CODE, 440, 440)
            val pixels = IntArray(matrix.width * matrix.height) { i -> if (matrix[i % matrix.width, i / matrix.width]) 0xff000000.toInt() else 0xffffffff.toInt() }
            Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
        Text("${data.item.name} · ${data.item.size} B")
        Image(image, t("One-use QR for this file", "كود واحد لهذا الملف", "QR à usage unique pour ce fichier"), Modifier.size(255.dp))
        Text(t("Show this QR only to the intended receiver. It expires in 2 minutes if nobody connects.",
            "ورّي الكود غير للشخص اللي راك تبعثلو. تنتهي صلاحيته بعد دقيقتين إذا لم يتصل أحد.",
            "Montrez ce QR uniquement au destinataire. Il expire après deux minutes sans connexion."))
    }
    pending?.let { (item, decision) ->
        fun answer(value: Boolean) { decision.complete(value); pending = null }
        AlertDialog(onDismissRequest = { answer(false) },
            title = { Text(t("Accept this file?", "تقبل هاذ الملف؟", "Accepter ce fichier ?")) },
            text = { Text("${item.name}\n${item.size} B") },
            confirmButton = { TextButton(onClick = { answer(true) }) { Text(t("Accept", "اقبل", "Accepter")) } },
            dismissButton = { TextButton(onClick = { answer(false) }) { Text(t("Decline", "ارفض", "Refuser")) } })
    }
    if (busy) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        TextButton(onClick = {
            pending?.second?.complete(false); job?.cancel(); pending = null; offer = null
            status = t("Cancelled.", "تلغى.", "Annulé.")
        }) { Text(t("Cancel", "إلغاء", "Annuler")) }
    }
    if (status.isNotEmpty()) Text(status)
    received?.let { f -> OutlinedButton(onClick = { Store.share(ctx, f, "application/octet-stream") }) {
        Text(t("Share received file", "شارك الملف المستلم", "Partager le fichier reçu"))
    } }
}

package com.amir.netscout.feature.maps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.amir.netscout.Net
import com.amir.netscout.Tools
import com.amir.netscout.storage.CipherValues
import com.amir.netscout.t
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

private data class Spot(val x: Float, val y: Float, val rssi: Int)
private data class Wall(val start: Offset, val end: Offset)
private enum class Mode { SAMPLE, DRAW }

private fun savePlanImage(ctx: Context, uri: Uri, file: File): Bitmap = ctx.contentResolver.let { cr ->
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    checkNotNull(cr.openInputStream(uri)).use { BitmapFactory.decodeStream(it, null, opts) }
    require(opts.outWidth in 1..16000 && opts.outHeight in 1..16000)
    val longest = maxOf(opts.outWidth, opts.outHeight)
    val sizeOpts = BitmapFactory.Options().apply {
        inSampleSize = 1
        while (longest / inSampleSize > 1600) inSampleSize *= 2
    }
    val image = checkNotNull(cr.openInputStream(uri)).use { checkNotNull(BitmapFactory.decodeStream(it, null, sizeOpts)) }
    val temp = File(file.parentFile, file.name + ".tmp")
    try {
        temp.outputStream().use { check(image.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
        check(temp.renameTo(file))
    } finally { temp.delete() }
    image
}

@Composable
internal fun FloorPlan() {
    val ctx = LocalContext.current
    val net = Net.info(ctx)
    val network = net?.networkId
    if (network == null) {
        Text(t("Connect to an identifiable Wi-Fi and grant location access before mapping it.",
            "اتصل بشبكة واي فاي معروفة واسمح بإذن الموقع قبل القياس.", "Connectez-vous à un Wi-Fi identifiable et autorisez la localisation."))
        return
    }
    val digest = remember(network) { MessageDigest.getInstance("SHA-256").digest(network.toByteArray()).joinToString("") { "%02x".format(it) } }
    val imageFile = remember(digest) { File(ctx.filesDir, "plans").apply { mkdirs() }.resolve("$digest.jpg") }
    val prefs = remember(digest) { CipherValues(ctx, "floorplan_$digest") }
    val jobs = rememberCoroutineScope()
    var bitmap by remember(digest) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(digest) { bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(imageFile.path) } }
    var spots by remember(digest) { mutableStateOf(runCatching {
        val a = JSONArray(prefs.getString("spots", "[]")); (0 until a.length()).map { i ->
            val v = a.getJSONArray(i); Spot(v.getDouble(0).toFloat(), v.getDouble(1).toFloat(), v.getInt(2))
        }
    }.getOrDefault(emptyList())) }
    var walls by remember(digest) { mutableStateOf(runCatching {
        val a = JSONArray(prefs.getString("walls", "[]")); (0 until a.length()).map { i ->
            val v = a.getJSONArray(i); Wall(Offset(v.getDouble(0).toFloat(), v.getDouble(1).toFloat()), Offset(v.getDouble(2).toFloat(), v.getDouble(3).toFloat()))
        }
    }.getOrDefault(emptyList())) }
    var draft by remember(digest) { mutableStateOf<Offset?>(null) }
    var mode by remember(digest) { mutableStateOf(Mode.SAMPLE) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var clear by remember { mutableStateOf(false) }
    var pendingImage by remember { mutableStateOf<Uri?>(null) }
    fun save() {
        val pointData = JSONArray().apply { spots.forEach { put(JSONArray().put(it.x.toDouble()).put(it.y.toDouble()).put(it.rssi)) } }
        val wallData = JSONArray().apply { walls.forEach { put(JSONArray().put(it.start.x.toDouble()).put(it.start.y.toDouble()).put(it.end.x.toDouble()).put(it.end.y.toDouble())) } }
        prefs.edit().putString("spots", pointData.toString()).putString("walls", wallData.toString()).apply()
    }
    fun import(uri: Uri) {
        jobs.launch {
            busy = true
            try {
                val next = withContext(Dispatchers.IO) { savePlanImage(ctx, uri, imageFile) }
                bitmap = next; spots = emptyList(); walls = emptyList(); draft = null; save()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { status = t("Could not load this image.", "ما قدرناش نفتح هاذ الصورة.", "Impossible de charger cette image.") }
            finally { busy = false }
        }
    }
    val openImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { if (spots.isNotEmpty() || walls.isNotEmpty()) pendingImage = uri else import(uri) }
    }
    Text(net.ssid, style = MaterialTheme.typography.titleMedium)
    Text(t("All plans stay on this device. Put dots where you actually took a reading.", "المخطط يبقى في هذا الجهاز. حطّ النقاط وين قست فعلاً.", "Les plans restent sur cet appareil. Placez les points aux endroits mesurés."))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = { openImage.launch(arrayOf("image/*")) }, enabled = !busy) {
            Text(t("Import plan", "استورد المخطط", "Importer le plan"))
        }
        TextButton(onClick = { clear = true }, enabled = !busy && (walls.isNotEmpty() || spots.isNotEmpty() || bitmap != null)) {
            Text(t("Clear plan", "امسح المخطط", "Effacer le plan"))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(mode == Mode.SAMPLE, { mode = Mode.SAMPLE; draft = null }, { Text(t("Measure", "قِس الإشارة", "Mesurer")) })
        FilterChip(mode == Mode.DRAW, { mode = Mode.DRAW }, { Text(t("Draw wall", "ارسم حيط", "Tracer un mur")) })
    }
    Text(if (mode == Mode.DRAW) t("Tap two endpoints for each wall.", "اضغط على طرفي كل حيط.", "Touchez les deux extrémités du mur.")
        else t("Stand at the spot, then tap its position on the plan.", "وقف في المكان واضغط وين راك على المخطط.", "Placez-vous au point de mesure puis touchez sa position."))
    val border = MaterialTheme.colorScheme.outlineVariant
    val currentTap by rememberUpdatedState<(Offset) -> Unit>({ point ->
        if (!busy) {
            if (mode == Mode.DRAW) {
                val first = draft
                if (first == null) draft = point else { walls = (walls + Wall(first, point)).takeLast(200); draft = null; save() }
            } else {
                busy = true
                jobs.launch {
                    try {
                        val value = Tools.sampleRssi(ctx)
                        if (value != null && Net.info(ctx)?.networkId == network) {
                            spots = (spots + Spot(point.x, point.y, value)).takeLast(200); save(); status = "$value dBm"
                        } else status = t("Wi-Fi changed or no signal reading.", "تبدلت الشبكة أو ما كاش قياس.", "Wi-Fi modifié ou mesure indisponible.")
                    } finally { busy = false }
                }
            }
        }
    })
    val ratio = bitmap?.let { (it.width.toFloat() / it.height).coerceIn(0.6f, 2f) } ?: 1f
    Box(Modifier.fillMaxWidth().aspectRatio(ratio).border(1.dp, border).pointerInput(digest) {
        detectTapGestures { p ->
            currentTap(Offset((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f)))
        }
    }) {
        val composeImage = remember(bitmap) { bitmap?.asImageBitmap() }
        if (composeImage != null) Image(composeImage, t("Floor plan", "مخطط الدار", "Plan du logement"), Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
        Canvas(Modifier.matchParentSize()) {
            fun pos(point: Offset) = Offset(point.x * size.width, point.y * size.height)
            walls.forEach { drawLine(Color.DarkGray, pos(it.start), pos(it.end), 3.dp.toPx()) }
            draft?.let { drawCircle(Color.DarkGray, 4.dp.toPx(), pos(it)) }
            spots.forEach {
                val p = Offset(it.x * size.width, it.y * size.height)
                val c = heatColor(it.rssi.toDouble())
                drawCircle(c.copy(alpha = 0.30f), 20.dp.toPx(), p)
                drawCircle(Color.White, 6.dp.toPx(), p)
                drawCircle(c, 4.dp.toPx(), p)
            }
        }
    }
    val labels = t("Red: weaker · Green: stronger", "أحمر: أضعف · أخضر: أقوى", "Rouge : faible · Vert : fort")
    Text("$labels · ${spots.size}", style = MaterialTheme.typography.labelSmall)
    if (status.isNotBlank()) Text(status)
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (clear || pendingImage != null) AlertDialog(onDismissRequest = { clear = false; pendingImage = null },
        title = { Text(t("Reset this plan and its readings?", "تمسح هذا المخطط والقياسات تاعو؟", "Effacer ce plan et ses mesures ?")) },
        confirmButton = { TextButton(onClick = {
            val next = pendingImage
            clear = false; pendingImage = null
            if (next != null) import(next) else { imageFile.delete(); bitmap = null; spots = emptyList(); walls = emptyList(); draft = null; save() }
        }) { Text(t("Confirm", "أكيد", "Confirmer")) } },
        dismissButton = { TextButton(onClick = { clear = false; pendingImage = null }) { Text(t("Cancel", "إلغاء", "Annuler")) } })
}

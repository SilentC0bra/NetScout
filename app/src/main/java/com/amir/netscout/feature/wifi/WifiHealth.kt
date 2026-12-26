package com.amir.netscout.feature.wifi

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.amir.netscout.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
internal fun WifiHealth(info: NetInfo?, onDiagnosis: () -> Unit) {
    val tick = Store.tick
    val recent = remember(info?.networkId, tick) { Store.speeds.filter { info?.networkId != null && it.networkId == info.networkId }.takeLast(12) }
    val scan = remember(info?.networkId, tick) { Store.scanAt(info?.networkId) }
    val last = recent.lastOrNull()
    Card(Modifier.fillMaxWidth().padding(8.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t("Wi-Fi health", "صحة الواي فاي", "État du Wi-Fi"), style = MaterialTheme.typography.titleMedium)
            Text(if (info == null) t("No active IPv4 Wi-Fi connection", "لا يوجد اتصال واي فاي IPv4 نشط", "Pas de Wi-Fi IPv4 actif")
                else "${info.ssid} · ${info.rssi} dBm · ${info.speedMbps} Mbps")
            Text(t("Last device scan: ", "آخر فحص للأجهزة: ", "Dernière recherche : ") + (scan?.let(::fmtTime) ?: "—"))
            if (last == null) Text(t("No speed history for this Wi-Fi yet.", "ما كاش قياسات سرعة مسجّلة لهاذ الشبكة.", "Pas encore de mesure sur ce Wi-Fi."))
            else {
                Text(String.format(Locale.getDefault(), "↓ %.1f / ↑ %.1f Mbps · %s ms", last.down, last.up, last.ping.takeIf { it >= 0 }?.toString() ?: "—"))
                val speedColor = MaterialTheme.colorScheme.primary
                val delayColor = MaterialTheme.colorScheme.tertiary
                Canvas(Modifier.fillMaxWidth().height(44.dp)) {
                    fun plot(values: List<Double?>, color: androidx.compose.ui.graphics.Color) {
                        val max = (values.filterNotNull().maxOrNull() ?: 1.0).coerceAtLeast(1.0)
                        fun at(index: Int, value: Double) = Offset(size.width * index / (values.size - 1).coerceAtLeast(1),
                            (size.height - 4.dp.toPx()) * (1 - (value / max).toFloat()) + 2.dp.toPx())
                        values.forEachIndexed { i, value ->
                            if (value != null) {
                                val pos = at(i, value)
                                drawCircle(color, 2.5.dp.toPx(), pos)
                                if (i > 0) values[i - 1]?.let { previous -> drawLine(color, at(i - 1, previous), pos, 2.dp.toPx()) }
                            }
                        }
                    }
                    plot(recent.map { it.down }, speedColor)
                    plot(recent.map { it.ping.takeIf { p -> p >= 0 }?.toDouble() }, delayColor)
                }
                Text(t("Download and latency trends (separate scales)", "منحنيات التنزيل وزمن الاستجابة (مقياسان مختلفان)", "Débit descendant et latence (échelles distinctes)"), style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = onDiagnosis) { Text(t("Diagnose connection", "شخّص الاتصال", "Diagnostiquer la connexion")) }
        }
    }
}

private enum class Result { NO_WIFI, PORTAL, DNS, INTERNET, OK, CHANGED, ERROR }

@Composable
internal fun DiagnosePanel() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Result?>(null) }
    Text(t("Checks Android's Wi-Fi status and asks the active network to resolve example.com. It does not scan other devices.",
        "يفحص حالة الواي فاي في أندرويد ويجرب حل اسم example.com. لا يفحص الأجهزة الأخرى.",
        "Vérifie le Wi-Fi Android et résout example.com sur le réseau actif. Ne scanne aucun appareil."))
    Button(enabled = !busy, onClick = {
        busy = true; result = null
        scope.launch {
            try {
                result = withContext(Dispatchers.IO) {
                    val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return@withContext Result.NO_WIFI
                    val net = cm.activeNetwork ?: return@withContext Result.NO_WIFI
                    val caps = cm.getNetworkCapabilities(net) ?: return@withContext Result.NO_WIFI
                    if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return@withContext Result.NO_WIFI
                    if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) return@withContext Result.PORTAL
                    val resolved = runCatching { net.getAllByName("example.com").isNotEmpty() }.getOrDefault(false)
                    if (cm.activeNetwork != net) return@withContext Result.CHANGED
                    val checked = cm.getNetworkCapabilities(net) ?: return@withContext Result.CHANGED
                    when {
                        !resolved -> Result.DNS
                        !checked.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> Result.INTERNET
                        else -> Result.OK
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { result = Result.ERROR }
            finally { busy = false }
        }
    }) { Text(t("Run diagnostics", "ابدأ التشخيص", "Lancer le diagnostic")) }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    val message = when (result) {
        Result.NO_WIFI -> t("No active Wi-Fi. Connect or check the VPN first.", "ما كاش واي فاي نشط. اتصل بشبكة أو تحقق من الـVPN أولاً.", "Pas de Wi-Fi actif. Connectez-vous ou vérifiez le VPN.")
        Result.PORTAL -> t("This Wi-Fi asks you to sign in. Open the Android Wi-Fi prompt first.", "هاذ الشبكة تحتاج تسجيل الدخول. افتح إشعار الواي فاي أولاً.", "Ce Wi-Fi demande une connexion. Ouvrez d’abord la notification Wi-Fi.")
        Result.DNS -> t("Wi-Fi is up, but the DNS check failed. Check Private DNS and the router’s internet status.", "الواي فاي متصل بصح اختبار DNS ما خدمش. تحقق من Private DNS والنت في الراوتر.", "Le Wi-Fi est actif, mais le test DNS a échoué. Vérifiez le DNS privé et le routeur.")
        Result.INTERNET -> t("DNS answered, but Android could not confirm internet access. Check the router or sign-in page.", "DNS جاوب بصح أندرويد ما قدرش يتأكد من النت. تحقق من الراوتر أو صفحة الدخول.", "Le DNS répond, mais Android n’a pas pu confirmer Internet. Vérifiez le routeur ou le portail.")
        Result.OK -> t("Wi-Fi connected, DNS answered, and Android has validated internet access.", "الواي فاي متصل، DNS جاوب، وأندرويد تأكد من النت.", "Wi-Fi connecté, DNS fonctionnel et Internet validé par Android.")
        Result.CHANGED -> t("The network changed during the check. Try again.", "تبدلت الشبكة أثناء التشخيص. أعد المحاولة.", "Le réseau a changé pendant le test. Réessayez.")
        Result.ERROR -> t("Could not check this connection.", "ما قدرناش نشخّص هاذ الاتصال.", "Impossible de vérifier cette connexion.")
        null -> null
    }
    message?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
}

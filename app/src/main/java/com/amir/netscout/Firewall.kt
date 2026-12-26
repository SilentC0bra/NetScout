package com.amir.netscout

import android.Manifest
import com.amir.netscout.storage.CipherValues
import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.pm.ServiceInfo
import androidx.core.content.ContextCompat
import com.amir.netscout.feature.firewall.DailyWindow
import com.amir.netscout.feature.firewall.DomainDns
import kotlinx.coroutines.*
import java.time.LocalDateTime
import java.time.DayOfWeek
import com.amir.netscout.feature.firewall.WeeklyWindows
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.FileInputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.Calendar

data class Attempt(val pkg: String, val dst: String, val count: Int)
data class AppEntry(val pkg: String, val label: String, val system: Boolean)
data class AppUse(val uid: Int, val pkg: String, val label: String, val wifi: Long, val mobile: Long)

object FirewallStore {
    var running by mutableStateOf(false)
    private val log = LinkedHashMap<String, Attempt>()
    var fault by mutableStateOf(false)
    private fun sp(ctx: Context) = CipherValues(ctx, "fw")

    fun blocked(ctx: Context): Set<String> = HashSet(sp(ctx).getStringSet("blocked", emptySet()))
    fun enabled(ctx: Context): Boolean = sp(ctx).getBoolean("enabled", false)
    fun setEnabled(ctx: Context, on: Boolean) { sp(ctx).edit().putBoolean("enabled", on).apply() }
    fun setBlocked(ctx: Context, pkg: String, on: Boolean) {
        val s = blocked(ctx).toMutableSet()
        if (on) s.add(pkg) else s.remove(pkg)
        sp(ctx).edit().putStringSet("blocked", s).apply()
    }

    fun scheduled(ctx: Context): Set<String> = sp(ctx).getStringSet("scheduled", emptySet())
    internal fun windows(ctx: Context): WeeklyWindows {
        val s = sp(ctx)
        val old = runCatching { DailyWindow(s.getInt("scheduleStart", -1), s.getInt("scheduleEnd", -1)) }.getOrNull()
        val days = DayOfWeek.values().mapNotNull { day ->
            val raw = s.getString("schedule_${day.value}", null)
            val window = if (raw == null) old else runCatching {
                val times = raw.split(':')
                DailyWindow(times[0].toInt(), times[1].toInt())
            }.getOrNull()
            window?.let { day to it }
        }.toMap()
        return WeeklyWindows(days)
    }
    internal fun setWindow(ctx: Context, day: DayOfWeek, w: DailyWindow?) {
        sp(ctx).edit().putString("schedule_${day.value}", w?.let { "${it.start}:${it.end}" }.orEmpty()).apply()
    }
    fun setScheduled(ctx: Context, pkg: String, enabled: Boolean) {
        val values = scheduled(ctx).toMutableSet()
        if (enabled) values.add(pkg) else values.remove(pkg)
        sp(ctx).edit().putStringSet("scheduled", values).apply()
    }
    fun domains(ctx: Context): Set<String> = sp(ctx).getStringSet("domains", emptySet())
    fun setDomains(ctx: Context, domains: Set<String>) { sp(ctx).edit().putStringSet("domains", domains).apply() }
    fun dnsMode(ctx: Context) = sp(ctx).getBoolean("dnsMode", false)
    fun setDnsMode(ctx: Context, value: Boolean) { sp(ctx).edit().putBoolean("dnsMode", value).apply() }

    @Synchronized
    fun record(pkg: String, dst: String) {
        val k = "$pkg>$dst"
        val a = log[k]
        log[k] = Attempt(pkg, dst, (a?.count ?: 0) + 1)
        if (log.size > 300) log.remove(log.keys.first())
    }

    @Synchronized
    fun snapshot(): List<Attempt> = log.values.sortedByDescending { it.count }

    @Synchronized
    fun clear() { log.clear() }
}

object Firewall {
    fun apply(ctx: Context): Boolean {
        if (VpnService.prepare(ctx) != null) return false
        return runCatching {
            ContextCompat.startForegroundService(ctx, Intent(ctx, FirewallService::class.java)); true
        }.getOrDefault(false)
    }

    internal const val stopAction = "com.amir.netscout.action.STOP_FIREWALL"

    fun stop(ctx: Context) {
        val intent = Intent(ctx, FirewallService::class.java)
        // Android can keep a VpnService bound after stopService(). Close the TUN explicitly.
        try { ctx.startService(intent.setAction(stopAction)) }
        catch (_: IllegalStateException) { ctx.stopService(intent) }
    }
}

/** A local VPN. Android supports one VPN per profile, so app blocks and DNS-only run in separate modes. */
class FirewallService : VpnService() {
    private var tun: ParcelFileDescriptor? = null
    @Volatile private var session = 0L
    private var watcher: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var currentApps: Set<String>? = null
    private var currentDomains: Set<String>? = null
    private var foreground = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == Firewall.stopAction) {
            shutdown()
            return START_NOT_STICKY
        }
        FirewallStore.fault = false
        try {
            if (!foreground) {
                val manager = getSystemService(NotificationManager::class.java)
                manager.createNotificationChannel(NotificationChannel("firewall", "NetScout Firewall", NotificationManager.IMPORTANCE_LOW))
                val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
                val note = Notification.Builder(this, "firewall").setSmallIcon(R.drawable.ic_tile)
                    .setContentTitle("NetScout").setContentText(localized(com.amir.netscout.R.string.ns_045))
                    .setContentIntent(open).setOngoing(true).setVisibility(Notification.VISIBILITY_SECRET).build()
                if (android.os.Build.VERSION.SDK_INT >= 34) startForeground(310, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
                else startForeground(310, note)
                foreground = true
            }
            watcher?.cancel()
            watcher = scope.launch {
                while (isActive) {
                    try {
                        if (!FirewallStore.enabled(this@FirewallService) || prepare(this@FirewallService) != null) {
                            shutdown(); break
                        }
                        refreshRules()
                    } catch (_: Exception) {
                        FirewallStore.fault = true; shutdown(); break
                    }
                    val remainingMs = 60_000 - System.currentTimeMillis() % 60_000
                    delay(remainingMs.coerceIn(1_000, 60_000))
                }
            }
            return START_STICKY
        } catch (_: Exception) {
            FirewallStore.fault = true
            shutdown()
            return START_NOT_STICKY
        }
    }

    private fun refreshRules() {
        if (FirewallStore.dnsMode(this)) {
            val domains = FirewallStore.domains(this)
            if (domains == currentDomains && (domains.isEmpty() || tun != null)) return
            stopVpn()
            currentApps = null; currentDomains = domains
            if (domains.isEmpty()) return
            val next = Builder().setSession("NetScout DNS filter").setMtu(1500).setBlocking(false)
                .addAddress("10.77.0.1", 32).addDnsServer("10.77.0.53").addRoute("10.77.0.53", 32)
                .allowFamily(android.system.OsConstants.AF_INET6).addDisallowedApplication(packageName).establish()
                ?: error("Could not establish DNS filter")
            runTun(next) { fd, active -> DomainDns.serve(this, fd, domains, active) }
            return
        }
        val windows = FirewallStore.windows(this)
        val now = LocalDateTime.now()
        val blocked = FirewallStore.blocked(this) + if (windows.contains(now.dayOfWeek, now.hour * 60 + now.minute)) FirewallStore.scheduled(this) else emptySet()
        if (blocked == currentApps && (blocked.isEmpty() || tun != null)) return
        stopVpn()
        currentApps = blocked; currentDomains = null
        if (blocked.isEmpty()) return
        val builder = Builder().setSession("NetScout Firewall").setBlocking(false)
            .addAddress("10.77.0.1", 32).addRoute("0.0.0.0", 0)
            .addAddress("fd77:7700::1", 128).addRoute("::", 0)
        var added = 0
        for (pkg in blocked - packageName) {
            try { builder.addAllowedApplication(pkg); added++ } catch (_: PackageManager.NameNotFoundException) { }
        }
        if (added == 0) return
        val next = builder.establish() ?: error("Could not establish app firewall")
        runTun(next, ::drain)
    }

    private fun runTun(fd: ParcelFileDescriptor, reader: (ParcelFileDescriptor, () -> Boolean) -> Unit) {
        tun = fd
        val tag = ++session
        FirewallStore.running = true
        Thread({
            try { reader(fd) { tag == session } }
            catch (_: Exception) { }
            finally {
                scope.launch {
                    if (tag == session) {
                        FirewallStore.fault = true
                        shutdown()
                    }
                }
            }
        }, "NetScout VPN reader").start()
    }

    private fun drain(fd: ParcelFileDescriptor, active: () -> Boolean) {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val file = fd.fileDescriptor
        val poll = arrayOf(android.system.StructPollfd().apply { this.fd = file; events = android.system.OsConstants.POLLIN.toShort() })
        val buf = ByteArray(32767)
        try {
            while (active()) {
                if (android.system.Os.poll(poll, 500) == 0) continue
                val n = try { android.system.Os.read(file, buf, 0, buf.size) }
                catch (e: android.system.ErrnoException) { if (e.errno == android.system.OsConstants.EAGAIN) continue else throw e }
                if (n < 0) break
                if (n < 20 || !active()) continue
                if ((buf[0].toInt() shr 4) != 4) continue
                val ihl = (buf[0].toInt() and 15) * 4
                val proto = buf[9].toInt() and 255
                val src = InetAddress.getByAddress(buf.copyOfRange(12, 16))
                val dst = InetAddress.getByAddress(buf.copyOfRange(16, 20))
                var sp = 0
                var dp = 0
                if ((proto == 6 || proto == 17) && n >= ihl + 4) {
                    sp = ((buf[ihl].toInt() and 255) shl 8) or (buf[ihl + 1].toInt() and 255)
                    dp = ((buf[ihl + 2].toInt() and 255) shl 8) or (buf[ihl + 3].toInt() and 255)
                }
                var pkg = "?"
                if (android.os.Build.VERSION.SDK_INT >= 29 && sp != 0) {
                    try {
                        val uid = cm.getConnectionOwnerUid(proto, InetSocketAddress(src, sp), InetSocketAddress(dst, dp))
                        if (uid >= 0) pkg = packageManager.getPackagesForUid(uid)?.firstOrNull() ?: "uid $uid"
                    } catch (e: Exception) { }
                }
                FirewallStore.record(pkg, dst.hostAddress.orEmpty() + ":" + dp + (if (proto == 17) " UDP" else ""))
            }
        } catch (e: Exception) { }
    }

    private fun stopVpn() {
        session++
        try { tun?.close() } catch (e: Exception) { }
        tun = null
        FirewallStore.running = false
    }

    private fun shutdown() {
        watcher?.cancel(); watcher = null
        stopVpn()
        currentApps = null; currentDomains = null
        if (foreground) { stopForeground(STOP_FOREGROUND_REMOVE); foreground = false }
        stopSelf()
    }

    override fun onRevoke() { shutdown(); super.onRevoke() }
    override fun onDestroy() {
        scope.cancel(); stopVpn()
        if (foreground) stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}

object Apps {
    fun list(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        return pm.getInstalledApplications(0)
            .filter {
                it.packageName != ctx.packageName &&
                    pm.checkPermission(Manifest.permission.INTERNET, it.packageName) == PackageManager.PERMISSION_GRANTED
            }
            .map { AppEntry(it.packageName, pm.getApplicationLabel(it).toString(), (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0) }
            .sortedBy { it.label.lowercase() }
    }
}

/** Per-app data usage from Android's own statistics (needs the "usage access" permission). */
object Usage {
    @Suppress("DEPRECATION")
    fun hasAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun startOfDay(now: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = now
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    @Suppress("DEPRECATION")
    fun query(ctx: Context, days: Int): List<AppUse> {
        val nsm = ctx.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
        val end = System.currentTimeMillis()
        val start = if (days == 0) startOfDay(end) else end - days * 86_400_000L
        val wifi = HashMap<Int, Long>()
        val mob = HashMap<Int, Long>()
        fun add(type: Int, into: HashMap<Int, Long>) {
            try {
                val st = nsm.querySummary(type, null, start, end)
                val b = NetworkStats.Bucket()
                while (st.hasNextBucket()) {
                    st.getNextBucket(b)
                    into[b.uid] = (into[b.uid] ?: 0L) + b.rxBytes + b.txBytes
                }
                st.close()
            } catch (e: Exception) { }
        }
        add(ConnectivityManager.TYPE_WIFI, wifi)
        add(ConnectivityManager.TYPE_MOBILE, mob)
        val pm = ctx.packageManager
        return (wifi.keys + mob.keys).map { uid ->
            val pkg = pm.getPackagesForUid(uid)?.firstOrNull() ?: ""
            val label = try {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            } catch (e: Exception) {
                when (uid) { 1000 -> "Android System"; -4 -> "Removed apps"; -5 -> "Tethering"; else -> "uid $uid" }
            }
            AppUse(uid, pkg, label, wifi[uid] ?: 0L, mob[uid] ?: 0L)
        }.sortedByDescending { it.wifi + it.mobile }.take(60)
    }
}

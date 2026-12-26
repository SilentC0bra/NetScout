package com.amir.netscout.feature.firewall

import com.amir.netscout.localized
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.amir.netscout.R
import com.amir.netscout.Usage
import com.amir.netscout.storage.CipherValues
import com.amir.netscout.t
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

internal object UsageAlerts {
    private const val workName = "netscout-mobile-usage-alert"
    val limits = listOf(0, 250, 500, 1024, 2048)
    fun limit(ctx: Context) = CipherValues(ctx, "usageAlert").getInt("limitMiB", 0)
    fun set(ctx: Context, threshold: Int) {
        require(threshold in limits)
        CipherValues(ctx, "usageAlert").edit().putInt("limitMiB", threshold).apply()
        val wm = WorkManager.getInstance(ctx)
        if (threshold == 0) wm.cancelUniqueWork(workName)
        else wm.enqueueUniquePeriodicWork(workName, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<UsageAlertWorker>(30, TimeUnit.MINUTES).build())
    }
}

class UsageAlertWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    @Suppress("DEPRECATION")
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        return try {
            val threshold = UsageAlerts.limit(ctx)
            if (threshold == 0 || !Usage.hasAccess(ctx)) return Result.success()
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val day = LocalDate.now(zone)
            val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val db = CipherValues(ctx, "usageAlert")
            if (db.getString("lastNotificationDay", null) == day.toString()) return Result.success()
            val stats = ctx.getSystemService(NetworkStatsManager::class.java)
            val bucket = stats.querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, null, start, now)
            if (bucket.rxBytes + bucket.txBytes >= threshold * 1_048_576L) {
                val mgr = ctx.getSystemService(NotificationManager::class.java)
                if (!mgr.areNotificationsEnabled()) return Result.success()
                mgr.createNotificationChannel(NotificationChannel("usage", localized(com.amir.netscout.R.string.ns_158), NotificationManager.IMPORTANCE_DEFAULT))
                mgr.notify(311, Notification.Builder(ctx, "usage").setSmallIcon(R.drawable.ic_tile).setVisibility(Notification.VISIBILITY_SECRET)
                    .setAutoCancel(true).setContentTitle(localized(com.amir.netscout.R.string.ns_159))
                    .setContentText(t("Android reports at least $threshold MiB today.", "أبلغ أندرويد عن $threshold ميبي بايت على الأقل اليوم.", "Android signale au moins $threshold Mio aujourd’hui.")).build())
                db.edit().putString("lastNotificationDay", day.toString()).apply()
            }
            Result.success()
        } catch (e: CancellationException) { throw e }
        catch (_: SecurityException) { Result.success() }
        catch (_: Exception) { Result.failure() }
    }
}

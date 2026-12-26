package com.amir.netscout.feature.internet

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.amir.netscout.Net
import com.amir.netscout.NetWidget
import com.amir.netscout.SpeedRec
import com.amir.netscout.Store
import com.amir.netscout.Tools
import com.amir.netscout.storage.CipherValues
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object SpeedSchedule {
    private const val name = "netscout-speed-scheduled"
    fun hours(ctx: Context) = CipherValues(ctx, "speed").getInt("hours", 0)
    fun set(ctx: Context, hours: Int) {
        require(hours in setOf(0, 6, 24))
        CipherValues(ctx, "speed").edit().putInt("hours", hours).apply()
        val wm = WorkManager.getInstance(ctx)
        if (hours == 0) wm.cancelUniqueWork(name)
        else wm.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<SpeedWorker>(hours.toLong(), TimeUnit.HOURS)
                .setInitialDelay(hours.toLong(), TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build())
                .build())
    }
}

class SpeedWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        return try {
            if (SpeedSchedule.hours(ctx) == 0) return Result.success()
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val network = cm.activeNetwork ?: return Result.success()
            val wifiId = Net.info(ctx)?.networkId
            val c = cm.getNetworkCapabilities(network) ?: return Result.success()
            if (!c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                !c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ||
                !c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return Result.success()
            val latency = Net.tcpLatency("speed.cloudflare.com", network = network)
            val down = Net.downloadMbps(network = network)
            if (cm.activeNetwork != network || SpeedSchedule.hours(ctx) == 0) return Result.success()
            val up = Tools.upMbps(network = network)
            if (down < 0 || up < 0 || cm.activeNetwork != network || SpeedSchedule.hours(ctx) == 0) return Result.success()
            withContext(Dispatchers.IO) { Store.init(ctx) }
            withContext(Dispatchers.Main.immediate) {
                Store.addSpeed(SpeedRec(System.currentTimeMillis(), down, up, latency, wifiId?.takeIf { it == Net.info(ctx)?.networkId }))
                NetWidget.updateAll(ctx)
            }
            Result.success()
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { Result.failure() }
    }
}

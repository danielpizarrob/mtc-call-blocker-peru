package com.danielpizarro.mtccallblocker

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.danielpizarro.mtccallblocker.data.MtcRepository
import com.danielpizarro.mtccallblocker.data.RangesSyncWorker
import java.util.concurrent.TimeUnit

class MtcCallBlockerApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // Pre-warm in-memory repository cache
        MtcRepository.getInstance(this)
        schedulePeriodicRangesSync()
    }

    private fun schedulePeriodicRangesSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<RangesSyncWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            SYNC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        private const val SYNC_WORK_NAME = "mtc_ranges_periodic_sync"
    }
}

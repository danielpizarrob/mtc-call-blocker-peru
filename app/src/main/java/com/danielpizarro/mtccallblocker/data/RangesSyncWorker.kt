package com.danielpizarro.mtccallblocker.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class RangesSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val repository = MtcRepository.getInstance(applicationContext)
        val url = repository.getRemoteJsonUrl()
        val syncResult = repository.updateRangesFromUrl(url)
        return if (syncResult.isSuccess) Result.success() else Result.retry()
    }
}

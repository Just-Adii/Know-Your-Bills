package com.knowyourbills.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.knowyourbills.app.BillsApplication
import java.util.concurrent.TimeUnit

/** Applies due auto-cuts (SIPs, rent, subscriptions) even if the app isn't opened that day. */
class AutoCutWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        (applicationContext as BillsApplication).repository.runMaintenance()
        return Result.success()
    }

    companion object {
        private const val NAME = "auto-cut"

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<AutoCutWorker>(6, TimeUnit.HOURS).build(),
            )
        }
    }
}

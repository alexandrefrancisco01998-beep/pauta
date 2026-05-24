package com.ap.pautaa.offline

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class ReEngagementWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val uid = inputData.getString("uid") ?: return Result.failure()
        ReEngagementManager.maybeSendNotification(applicationContext, uid)
        return Result.success()
    }
}
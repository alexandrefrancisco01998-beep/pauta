
package com.ap.pautaa

import android.content.Context
import androidx.work.*
import com.ap.pautaa.seguir.SeguidoresRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class TokenSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val userId = inputData.getString("userId") ?: return Result.failure()

        return try {
            val repository = SeguidoresRepository(applicationContext)
            withContext(Dispatchers.IO) {
                repository.salvarFcmToken(userId)
            }
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 5) Result.retry()
            else Result.failure()
        }
    }

    companion object {
        fun agendar(context: Context, userId: String) {
            val data = workDataOf("userId" to userId)

            val request = OneTimeWorkRequestBuilder<TokenSyncWorker>()
                .setInputData(data)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    10, TimeUnit.SECONDS
                )
                .addTag("fcm_token_sync")
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "fcm_token_sync_$userId",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
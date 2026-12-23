package com.ap.pautaa

import android.content.Context
import android.util.Log
import androidx.work.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class TokenSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val userId = inputData.getString("userId") ?: return Result.failure()

        return try {
            withContext(Dispatchers.IO) {
                val token = FirebaseMessaging.getInstance().token.await()
                val prefs = applicationContext.getSharedPreferences("token_sync_prefs", Context.MODE_PRIVATE)
                val lastSyncedKey = "last_fcm_token_$userId"
                val lastSyncedToken = prefs.getString(lastSyncedKey, null)

                if (token.isNotBlank() && token == lastSyncedToken) {
                    Log.d("TokenSyncWorker", "Token FCM idêntico ao já sincronizado. Ignorando escrita no Firestore.")
                    return@withContext
                }

                FirebaseFirestore.getInstance().collection("users").document(userId)
                    .set(mapOf("fcmToken" to token), SetOptions.merge())
                    .await()

                prefs.edit().putString(lastSyncedKey, token).apply()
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
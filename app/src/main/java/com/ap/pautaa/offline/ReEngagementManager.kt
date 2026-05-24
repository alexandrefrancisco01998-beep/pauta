package com.ap.pautaa.offline

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit

object ReEngagementManager {

    private const val CHANNEL_ID = "reengagement_channel"
    private const val MAX_NOTIFICATIONS = 3

    private val messages = listOf(
        Pair("Está tudo bem?",     "Há uns dias que não te vemos por aqui. A pauta não se faz sozinha "),
        Pair("Ei, faz falta!",     "Os teus alunos estão à espera. Volta quando puderes "),
        Pair("Última chamada ",  "Esta é a nossa última mensagem. Fica à vontade para voltar quando quiseres.")
    )

    fun onAppOpened(context: Context) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db  = ReEngagementDb(context)
        val now = System.currentTimeMillis()

        val data = db.get(uid) ?: ReEngagementData(uid)

        if (data.notifStopped) return

        // Regista abertura nos logs rotativos
        val label = formatLabel(now)
        val updated = data.copy(
            lastOpen   = now,
            notifCount = 0,
            openLog1   = label,
            openLog2   = data.openLog1,
            openLog3   = data.openLog2
        )
        db.save(updated)

        // Cancela worker anterior e agenda novo
        WorkManager.getInstance(context).cancelAllWorkByTag("reengagement_$uid")
        scheduleWork(context, uid)
    }

    fun maybeSendNotification(context: Context, uid: String) {
        val db   = ReEngagementDb(context)
        val data = db.get(uid) ?: return

        if (data.notifStopped || data.notifCount >= MAX_NOTIFICATIONS) {
            db.save(data.copy(notifStopped = true))
            return
        }

        val msg = messages[data.notifCount]
        sendNotification(context, msg.first, msg.second, data.notifCount)

        val newCount = data.notifCount + 1
        val stopped  = newCount >= MAX_NOTIFICATIONS

        db.save(data.copy(notifCount = newCount, notifStopped = stopped))

        if (!stopped) scheduleWork(context, uid)
    }

    private fun scheduleWork(context: Context, uid: String) {
        val request = OneTimeWorkRequestBuilder<ReEngagementWorker>()
            .setInitialDelay(24, TimeUnit.HOURS)
            .addTag("reengagement_$uid")
            .setInputData(workDataOf("uid" to uid))
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "reengagement_$uid",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun sendNotification(context: Context, title: String, body: String, id: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Lembretes Pautaa", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }

        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pi = PendingIntent.getActivity(
            context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        nm.notify(id + 100, notif)
    }

    private fun formatLabel(ts: Long): String {
        val cal   = java.util.Calendar.getInstance().apply { timeInMillis = ts }
        val week  = cal.get(java.util.Calendar.WEEK_OF_YEAR)
        val year  = cal.get(java.util.Calendar.YEAR)
        val day   = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val month = cal.get(java.util.Calendar.MONTH) + 1
        return "$year-S$week-$day/$month"
    }
}

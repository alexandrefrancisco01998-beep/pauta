package com.ap.pautaa.horario

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.ap.pautaa.R
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

class AulaReceiver : BroadcastReceiver() {

    @OptIn(DelicateCoroutinesApi::class)
    override fun onReceive(context: Context, intent: Intent) {
        val mensagem    = intent.getStringExtra("MENSAGEM") ?: "Hora de aula"
        val requestCode = intent.getIntExtra("REQUEST_CODE", 0)
        val turmaId     = intent.getLongExtra("TURMA_ID", -1L)

        val somUri = Uri.parse(
            "android.resource://${context.packageName}/${R.raw.sino_aula}"
        )

        criarCanalComSom(context, somUri)

        val notification = NotificationCompat.Builder(context, CANAL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Pautaa — Horário")
            .setContentText(mensagem)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(somUri)
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 400, 200, 400))
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(requestCode, notification)

        //  goAsync() mantém o processo vivo enquanto lê a BD e agenda o próximo 
        // Sem isto o Android pode matar o processo antes do agendar() terminar
        if (turmaId != -1L) {
            val pendingResult = goAsync()
            GlobalScope.launch(Dispatchers.IO) {
                try {
                    LembreteDiarioScheduler.agendar(context.applicationContext, turmaId)
                } finally {
                    pendingResult.finish() // liberta o processo
                }
            }
        }
    }

    private fun criarCanalComSom(context: Context, somUri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CANAL_ID) != null) return

            val audioAtributos = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val channel = NotificationChannel(
                CANAL_ID,
                "Lembretes de Aulas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificações de entrada e saída de aulas"
                enableVibration(true)
                setSound(somUri, audioAtributos)
            }

            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CANAL_ID = "pautaa_aulas_v6"
    }
}

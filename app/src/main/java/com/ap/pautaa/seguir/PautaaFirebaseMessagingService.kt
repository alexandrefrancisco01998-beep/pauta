package com.ap.pautaa.seguir

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.ap.pautaa.R
import com.ap.pautaa.TokenSyncWorker
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class PautaaFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        const val CHANNEL_ID = "seguidores_channel_v2"
        const val CHANNEL_NAME = "Seguidores"
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val data = remoteMessage.data
        val type = data["type"]

        if (type == "novo_seguidor") {
            val seguidorId = data["seguidorId"] ?: return
            val seguidorNome = data["seguidorNome"] ?: "Alguem"
            val seguidorFoto = data["seguidorFoto"] ?: ""

            exibirNotificacaoNovoSeguidor(seguidorId, seguidorNome, seguidorFoto)
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM", "Token renovado: $token")

        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        TokenSyncWorker.agendar(applicationContext, userId)
    }

    private fun exibirNotificacaoNovoSeguidor(
        seguidorId: String,
        seguidorNome: String,
        seguidorFoto: String
    ) {
        criarCanal()

        // Intent do botão "Ver perfil" — abre a Activity única (Compose) e leva
        // o ID do professor via extra. App() lê "abrir_perfil_professor" no
        // onCreate/onNewIntent e chama navController.navigate(PerfilProfessor(id)).
        val actionIntent = Intent(this, com.ap.pautaa.main.MainActivity::class.java).apply {
            putExtra("abrir_perfil_professor", seguidorId)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val actionPendingIntent = PendingIntent.getActivity(
            this,
            seguidorId.hashCode() + 1,
            actionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val vibrationPattern = longArrayOf(0, 300, 150, 300)

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_adaptive_fore)
            .setContentTitle("Novo seguidor")
            .setContentText("$seguidorNome comecou a te seguir")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVibrate(vibrationPattern)
            .addAction(0, "Ver perfil", actionPendingIntent) // <- botão
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(seguidorId.hashCode(), notification)
    }

    private fun criarCanal() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val vibrationPattern = longArrayOf(0, 300, 150, 300)

            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificacoes de novos seguidores"
                enableVibration(true)
                this.vibrationPattern = vibrationPattern
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }
}
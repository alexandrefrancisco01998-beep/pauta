package com.ap.pautaa

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.ap.pautaa.backupautmatico.BackupAgendador
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings

class MyApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // ── FIREBASE ──────────────────────────────────────────────────────────
        FirebaseApp.initializeApp(this)

        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )

        FirebaseDatabase.getInstance().setPersistenceEnabled(true)

        FirebaseFirestore.getInstance().firestoreSettings =
            FirebaseFirestoreSettings.Builder()
                .setPersistenceEnabled(true)
                .build()

        // ── BACKUP ────────────────────────────────────────────────────────────
        BackupAgendador.activar(this)

        // ── CANAIS DE NOTIFICAÇÃO ─────────────────────────────────────────────
        criarCanalNotificacao(
            id = "seguidores_channel",
            nome = "Seguidores",
            importancia = NotificationManager.IMPORTANCE_HIGH
        )

        criarCanalNotificacao(
            id = "permuta_channel",
            nome = "Permutas",
            importancia = NotificationManager.IMPORTANCE_HIGH,
            descricao = "Avisos de troca de lugar"
        )

        criarCanalNotificacao(
            id = "pautaa_aulas",
            nome = "Lembretes de Aulas",
            importancia = NotificationManager.IMPORTANCE_HIGH,
            descricao = "Notificações de entrada e saída de aulas"
        )
    }

    private fun criarCanalNotificacao(
        id: String,
        nome: String,
        importancia: Int,
        descricao: String = ""
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(id, nome, importancia).apply {
                if (descricao.isNotEmpty()) {
                    description = descricao
                }
            }

            getSystemService(NotificationManager::class.java)
                ?.createNotificationChannel(canal)
        }
    }
}

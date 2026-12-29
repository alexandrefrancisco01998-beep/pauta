package com.ap.pautaa

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.ap.pautaa.main.theme.AppSettings
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings

class MyApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // ── DEFINIÇÕES DA APLICAÇÃO ───────────────────────────────────────────
        AppSettings.inicializar(this)

        // ── FIREBASE ──────────────────────────────────────────────────────────
        FirebaseApp.initializeApp(this)

        val appCheckProvider = if (BuildConfig.DEBUG) {
            DebugAppCheckProviderFactory.getInstance()
        } else {
            PlayIntegrityAppCheckProviderFactory.getInstance()
        }
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(appCheckProvider)

        FirebaseDatabase.getInstance().setPersistenceEnabled(true)

        FirebaseFirestore.getInstance().firestoreSettings =
            FirebaseFirestoreSettings.Builder()
                .setPersistenceEnabled(true)
                .build()

        // ── PRO STATUS CHECKER ────────────────────────────────────────────────
        ProStatusChecker.init(this)

        // ── BACKUP ────────────────────────────────────────────────────────────
        // Backup automático periódico desativado — backups são acionados apenas manualmente pelo utilizador.


        // ── CANAIS DE NOTIFICAÇÃO ─────────────────────────────────────────────
        criarCanalNotificacao(
            id = "seguidores_channel",
            nome = getString(R.string.channel_seguidores_name),
            importancia = NotificationManager.IMPORTANCE_HIGH
        )

        criarCanalNotificacao(
            id = "permuta_channel",
            nome = getString(R.string.channel_permuta_name),
            importancia = NotificationManager.IMPORTANCE_HIGH,
            descricao = getString(R.string.channel_permuta_desc)
        )

        criarCanalNotificacao(
            id = "pautaa_aulas",
            nome = getString(R.string.channel_aulas_name),
            importancia = NotificationManager.IMPORTANCE_HIGH,
            descricao = getString(R.string.channel_aulas_desc)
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
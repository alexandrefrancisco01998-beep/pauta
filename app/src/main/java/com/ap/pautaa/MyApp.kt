package com.ap.pautaa

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.ap.pautaa.backupautmatico.BackupAgendador
import com.ap.pautaa.configuracoes.AppSettings
import com.ap.pautaa.configuracoes.ThemeController
import com.ap.pautaa.pro.ProStatusChecker
import com.ap.pautaa.repositorio.PresenceManager
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings

class MyApp : Application() {

    private var lastKnownUid: String? = null

    // ── attachBaseContext REMOVIDO ────────────────────────────────────────────
    // O locale é gerido exclusivamente por AppCompatDelegate.setApplicationLocales().
    // Manter attachBaseContext com createConfigurationContext aqui causa conflito
    // com o sistema de per-app language do Android 13+ e impede que a mudança
    // de idioma em ConfiguracoesFragment tenha efeito persistente.
    // ─────────────────────────────────────────────────────────────────────────

    override fun onCreate() {
        super.onCreate()

        // ── IDIOMA — restaura o idioma salvo via API oficial ──────────────────
        val savedLang = AppSettings.getLanguage(this) ?: "pt"
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(savedLang))

        // ── TEMA — restaura o tema salvo (system/light/dark) ──────────────────
        // Sem isto, o AppCompatDelegate volta ao modo padrão (system) toda vez
        // que o processo reinicia ou a Activity é recriada — é isso que fazia
        // o modo escuro "não pegar" ao sair e voltar do ecrã de Configurações.
        ThemeController.applyTheme(AppSettings.getThemeMode(this))

        // ── FIREBASE ──────────────────────────────────────────────────────────
        FirebaseApp.initializeApp(this)

        val firebaseAppCheck = FirebaseAppCheck.getInstance()
        firebaseAppCheck.installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )

        FirebaseDatabase.getInstance().setPersistenceEnabled(true)

        val firestore = FirebaseFirestore.getInstance()
        firestore.firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setPersistenceEnabled(true)
            .build()

        // ── BACKUP ────────────────────────────────────────────────────────────
        BackupAgendador.activar(this)

        // ── CANAIS DE NOTIFICAÇÃO ─────────────────────────────────────────────
        criarCanalNotificacao(
            id          = "seguidores_channel",
            nome        = "Seguidores",
            importancia = NotificationManager.IMPORTANCE_HIGH
        )
        criarCanalNotificacao(
            id          = "permuta_channel",
            nome        = "Permutas",
            importancia = NotificationManager.IMPORTANCE_HIGH,
            descricao   = "Avisos de troca de lugar"
        )
        criarCanalNotificacao(
            id          = "pautaa_aulas",
            nome        = "Lembretes de Aulas",
            importancia = NotificationManager.IMPORTANCE_HIGH,
            descricao   = "Notificações de entrada e saída de aulas"
        )

        // ── PRESENÇA ONLINE ───────────────────────────────────────────────────
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            val uid = auth.currentUser?.uid
            if (uid != null) {
                lastKnownUid = uid
                PresenceManager.iniciar(uid)
            } else {
                lastKnownUid?.let { PresenceManager.parar(it) }
                limparCacheProfessores()
                lastKnownUid = null
            }
        }

        ProStatusChecker.init()
    }

    // ── PRIVADO ───────────────────────────────────────────────────────────────

    private fun limparCacheProfessores() {
        try {
            getSharedPreferences("professores_cache", MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        } catch (_: Exception) {}
    }

    private fun criarCanalNotificacao(
        id: String,
        nome: String,
        importancia: Int,
        descricao: String = ""
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(id, nome, importancia).apply {
                if (descricao.isNotEmpty()) description = descricao
            }
            getSystemService(NotificationManager::class.java)
                ?.createNotificationChannel(canal)
        }
    }
}
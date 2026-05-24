package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.animation.AnimationUtils
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.grid.DiasConsecutivosManager
import com.ap.pautaa.main.MainActivity
import com.ap.pautaa.tutoriais.NavigationActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await

@SuppressLint("CustomSplashScreen")
class SplashScreen : BaseActivity() {

    private val TAG = "SplashScreenProd"
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var textContainer: TextView
    private lateinit var imageView: ImageView
    private lateinit var tvVersion: TextView
    private lateinit var diasConsecutivosManager: DiasConsecutivosManager

    // Lazy getters para evitar inicialização precoce antes do cache
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private val realtimeDatabase by lazy { FirebaseDatabase.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        setContentView(R.layout.activity_splash_screen)

        initializeViews()
        diasConsecutivosManager = DiasConsecutivosManager(this)

        // 1. CONFIGURAÇÃO DE CACHE (Segurança contra IllegalStateException)
        configurarFirebaseCaches()

        // 2. UI E ESTILO
        adjustTheme()
        displayAppVersion()
        startAnimations()

        // 3. FLUXO DE INICIALIZAÇÃO ASSÍNCRONO
        lifecycleScope.launch {
            try {
                // Sincronização em paralelo (Timeout de 8s para não travar o usuário)
                withTimeoutOrNull(8000L) {
                    if (temInternet()) {
                        actualizarDadosProducao()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Falha na inicialização: ${e.message}")
            } finally {
                // Pequeno delay para a animação terminar suavemente
                delay(500)
                verificarDiasConsecutivos()
                irParaProximaTela()
            }
        }
    }

    private fun configurarFirebaseCaches() {
        if (!AppState.realtimeCacheConfigurado) {
            try {
                realtimeDatabase.setPersistenceEnabled(true)
                AppState.realtimeCacheConfigurado = true
            } catch (e: Exception) { Log.w(TAG, "RTDB Cache já ativo") }
        }

        if (!AppState.firestoreCacheConfigurado) {
            try {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setPersistenceEnabled(true)
                    .setCacheSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                    .build()
                firestore.firestoreSettings = settings
                AppState.firestoreCacheConfigurado = true
            } catch (e: Exception) { Log.w(TAG, "Firestore Cache já ativo") }
        }
    }

    /**
     * ESTRATÉGIA DE PRODUÇÃO (CUSTO ZERO):
     * - Sincroniza apenas os dados do próprio usuário (evita baixar o nó "users" inteiro).
     * - Filtra Firestore por ID e Limite (evita cobranças desnecessárias).
     */
    private suspend fun actualizarDadosProducao() {
        val uid = auth.currentUser?.uid ?: return

        withContext(Dispatchers.Main) {
            textContainer.text = "Sincronizando perfil..."
        }

        coroutineScope {
            // Sincroniza apenas o nó do usuário logado no Realtime
            val rtJob = launch {
                realtimeDatabase.reference.child("users").child(uid).keepSynced(true)
                realtimeDatabase.reference.child("subscriptions").child(uid).keepSynced(true)
            }

            // Busca apenas notificações relevantes para este usuário no Firestore
            val fsJob = launch {
                try {
                    firestore.collection("notificacoes")
                        .whereEqualTo("paraUsuarioId", uid)
                        .orderBy("timestamp", Query.Direction.DESCENDING)
                        .limit(15) // Apenas o necessário para o feed inicial
                        .get(Source.SERVER)
                        .await()
                } catch (e: Exception) {
                    Log.e(TAG, "Erro Firestore (Provável falta de índice): ${e.message}")
                }
            }

            rtJob.join()
            fsJob.join()
        }
    }

    private fun irParaProximaTela() {
        // SEGURANÇA: Evita IllegalStateException se o usuário saiu do app durante o load
        if (isFinishing || isDestroyed) return

        val sharedPrefs = getSharedPreferences("splash", MODE_PRIVATE)
        val regrasPreenchidas = sharedPrefs.getBoolean("RegrasPreenchidas", false)

        val intent = if (regrasPreenchidas) {
            Intent(this, MainActivity::class.java)
        } else {
            Intent(this, NavigationActivity::class.java)
        }

        startActivity(intent)
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    // ==================== HELPERS DE APOIO ====================

    private fun initializeViews() {
        textContainer = findViewById(R.id.cache)
        imageView = findViewById(R.id.imageView4)
        tvVersion = findViewById(R.id.b)
    }

    private fun temInternet(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val nw = cm.activeNetwork ?: return false
        val actNw = cm.getNetworkCapabilities(nw) ?: return false
        return actNw.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun displayAppVersion() {
        try {
            val version = packageManager.getPackageInfo(packageName, 0).versionName
            tvVersion.text = "Versão $version"
        } catch (e: Exception) { tvVersion.text = "" }
    }

    private fun adjustTheme() {
        val isLight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_NO
        window.statusBarColor = ContextCompat.getColor(this, R.color.color_accent)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (isLight) View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR else 0
    }

    private fun startAnimations() {
        imageView.startAnimation(AnimationUtils.loadAnimation(this, R.anim.slide_down))
    }

    private fun verificarDiasConsecutivos() {
        try {
            diasConsecutivosManager.verificarEAtualizarDias()
            diasConsecutivosManager.sincronizarComFirebase()
        } catch (e: Exception) { Log.e(TAG, "Erro dias: ${e.message}") }
    }
}

/**
 * Singleton para controle de estado de configuração global
 */
object AppState {
    var realtimeCacheConfigurado = false
    var firestoreCacheConfigurado = false
}




package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.view.animation.AnimationUtils
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.grid.DiasConsecutivosManager
import com.ap.pautaa.main.MainActivity
import com.ap.pautaa.tutoriais.NavigationActivity
import com.ap.pautaa.utils.applySystemBarsPadding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@SuppressLint("CustomSplashScreen")
class SplashScreen : BaseActivity() {

    private lateinit var imageView: ImageView
    private lateinit var tvVersion: TextView
    private lateinit var diasConsecutivosManager: DiasConsecutivosManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        setContentView(R.layout.activity_splash_screen)
        findViewById<View>(R.id.totalContainer)
            .applySystemBarsPadding()
        imageView = findViewById(R.id.imageView4)
        tvVersion = findViewById(R.id.b)
        diasConsecutivosManager = DiasConsecutivosManager(this)

        adjustTheme()
        displayAppVersion()
        imageView.startAnimation(AnimationUtils.loadAnimation(this, R.anim.slide_down))

        lifecycleScope.launch {
            delay(5000L)
            diasConsecutivosManager.verificarEAtualizarDias()
            diasConsecutivosManager.sincronizarComFirebase()
            irParaProximaTela()
        }
    }

    private fun irParaProximaTela() {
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

    private fun displayAppVersion() {
        try {
            tvVersion.text = "Versão ${packageManager.getPackageInfo(packageName, 0).versionName}"
        } catch (e: Exception) { tvVersion.text = "" }
    }

    private fun adjustTheme() {
        val isLight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_NO
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (isLight) View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR else 0
    }
}





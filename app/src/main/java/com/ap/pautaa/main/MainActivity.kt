package com.ap.pautaa.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import com.ap.pautaa.main.navigation.App
import com.ap.pautaa.main.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Edge-to-edge: o conteúdo pode ocupar toda a janela. Os componentes
        // Material 3 aplicam os insets corretos para não cobrir barras do sistema.
        // A status bar fica transparente e mostra a TopAppBar por baixo
        // (mesma cor de fundo da bottom navigation), com ícones escuros
        // porque o tema é claro.
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        setContent {
            AppTheme {
                App()
            }
        }
    }
}

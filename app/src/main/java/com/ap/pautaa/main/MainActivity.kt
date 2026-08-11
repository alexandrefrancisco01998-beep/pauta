package com.ap.pautaa.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ap.pautaa.main.navigation.App
import com.ap.pautaa.main.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Edge-to-edge: o conteúdo pode ocupar toda a janela. Os componentes
        // Material 3 aplicam os insets corretos para não cobrir barras do sistema.
        enableEdgeToEdge()

        setContent {
            AppTheme {
                App()
            }
        }
    }
}

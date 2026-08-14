package com.ap.pautaa.main

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ap.pautaa.main.navigation.App

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Edge-to-edge: o conteúdo ocupa toda a janela. Os componentes
        // Material 3 aplicam os insets corretos para não cobrir barras do
        // sistema.
        //
        // enableEdgeToEdge() sem argumentos deixa a navigation bar do
        // sistema transparente/escura por defeito — por isso ela não
        // acompanhava a cor da BottomBar (surfaceContainerHigh). Aqui
        // passamos SystemBarStyle explícito, com ícones escuros no tema
        // claro e ícones claros no tema escuro (lidos da configuração do
        // sistema, já que isto corre antes do Compose montar e
        // AppTheme usar isSystemInDarkTheme()). É a própria BottomBar
        // (Compose) que pinta o fundo por trás das barras com
        // surfaceContainerHigh, criando o efeito de faixa contínua.
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val barStyle = if (isDark) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        }

        enableEdgeToEdge(
            statusBarStyle = barStyle,
            navigationBarStyle = barStyle
        )

        // O próprio App() envolve o conteúdo em AppTheme, já com a cor de
        // tema escolhida na pílula do Perfil (persistida em TemaPrefs) —
        // ver main/navigation/App.kt.
        setContent {
            App()
        }
    }
}

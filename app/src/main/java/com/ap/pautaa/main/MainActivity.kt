package com.ap.pautaa.main

import android.content.res.Configuration
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ap.pautaa.main.navigation.App
import com.ap.pautaa.update.InAppUpdateManager

class MainActivity : ComponentActivity() {

    // Guarda o professorId vindo da notificação de "novo seguidor" para
    // App() navegar assim que o NavHost estiver pronto. Usa mutableStateOf
    // (não uma val comum) para que onNewIntent também consiga acionar a
    // navegação quando a Activity já está aberta (app em background).
    private var professorIdNotificacao by mutableStateOf<String?>(null)

    // Google Play In-App Updates (modo flexible). Tem de ser criado aqui em
    // onCreate — registerForActivityResult só pode ser chamado enquanto a
    // Activity ainda está CREATED, antes de STARTED. Criar isto dentro de
    // um remember { } no Composable App() falha com
    // "LifecycleOwner ... attempting to register while current state is RESUMED".
    private lateinit var inAppUpdateManager: InAppUpdateManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        professorIdNotificacao = intent?.getStringExtra("abrir_perfil_professor")

        inAppUpdateManager = InAppUpdateManager(this)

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
            App(
                professorIdNotificacao = professorIdNotificacao,
                inAppUpdateManager = inAppUpdateManager
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // App já aberta (background) e o utilizador toca na notificação:
        // atualiza o estado para acionar a navegação (ver LaunchedEffect em App()).
        intent.getStringExtra("abrir_perfil_professor")?.let {
            professorIdNotificacao = it
        }
    }
}

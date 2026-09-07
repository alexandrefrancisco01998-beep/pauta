package com.ap.pautaa.main.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.weight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ap.pautaa.R
import com.ap.pautaa.main.theme.AppSettings
import com.ap.pautaa.main.theme.ThemeMode

/**
 * Tela de boas-vindas mostrada quando o utilizador ainda não tem sessão
 * iniciada. É o primeiro ecrã do fluxo de autenticação: apresenta o app
 * (logo {fata}, ilustração e slogan) e leva ao ecrã de escolha de método
 * de login (email ou Google).
 *
 * O botão no canto superior direito alterna claro/escuro usando o mesmo
 * mecanismo de tema da app (AppSettings/ThemeMode, ver ConfiguracoesScreen.kt),
 * para a escolha ficar persistida e coerente com o resto do app.
 *
 * Não permite avançar para o resto do app sem passar pelo login.
 */
@Composable
fun WelcomeScreen(
    onAlternarIdioma: () -> Unit = {},
    onContinuar: () -> Unit
) {
    val context = LocalContext.current
    val sistemaEscuro = isSystemInDarkTheme()

    // Resolve se a tela está a mostrar-se escura agora, seja porque o
    // utilizador escolheu ESCURO explicitamente, seja porque está em
    // SISTEMA e o sistema está em modo escuro.
    val estaEscuro = when (AppSettings.temaModo) {
        ThemeMode.ESCURO -> true
        ThemeMode.CLARO -> false
        ThemeMode.SISTEMA -> sistemaEscuro
    }

    Box(modifier = Modifier.fillMaxSize()) {
        IconButton(
            onClick = {
                val novoModo = if (estaEscuro) ThemeMode.CLARO else ThemeMode.ESCURO
                AppSettings.definirTema(context, novoModo)
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 4.dp, end = 16.dp)
        ) {
            Icon(
                imageVector = if (estaEscuro) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                contentDescription = if (estaEscuro) "Ativar modo claro" else "Ativar modo escuro"
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_welcome),
                    contentDescription = null,
                    modifier = Modifier.size(220.dp)
                )

                Spacer(Modifier.height(24.dp))

                Text(
                    text = "{fata}",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Savoir faire, pouvoir faire",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Affûte tes compétences techniques avec une méthode scientifiquement prouvée.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            OutlinedButton(
                onClick = onAlternarIdioma,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    "Switch to English",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = onContinuar,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    "Continuer",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.size(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

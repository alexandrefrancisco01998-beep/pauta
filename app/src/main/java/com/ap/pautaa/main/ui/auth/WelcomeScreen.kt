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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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

@Composable
fun WelcomeScreen(
    onAlternarIdioma: () -> Unit = {},
    onContinuar: () -> Unit
) {
    val context = LocalContext.current
    val sistemaEscuro = isSystemInDarkTheme()

    // Observa o estado reativo temaModo vindo diretamente do AppSettings
    val modoAtual = AppSettings.temaModo
    val estaEscuro = when (modoAtual) {
        ThemeMode.ESCURO -> true
        ThemeMode.CLARO -> false
        ThemeMode.SISTEMA -> sistemaEscuro
    }

    val idiomaAtual = AppSettings.idiomaAtual()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(48.dp))

            // Seção de Cabeçalho / Ilustração
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_welcome),
                    contentDescription = null,
                    modifier = Modifier
                        .heightIn(max = 200.dp)
                        .fillMaxWidth(0.6f)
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

            Spacer(Modifier.height(32.dp))

            // Seção de Ações (Botões)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OutlinedButton(
                    onClick = {
                        val proximoIdioma = when (idiomaAtual) {
                            "pt" -> "en"
                            "en" -> "fr"
                            else -> "pt"
                        }
                        AppSettings.definirIdioma(context, proximoIdioma)
                        onAlternarIdioma()
                    },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    val textoBotaoIdioma = when (idiomaAtual) {
                        "pt" -> "Mudar para Inglês"
                        "en" -> "Passer au Français"
                        else -> "Mudar para Português"
                    }
                    Text(
                        text = textoBotaoIdioma,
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
                        text = "Continuer",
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

                Spacer(Modifier.height(24.dp))
            }
        }

        // Botão de alternância de Tema (posicionado no canto superior direito)
        IconButton(
            onClick = {
                val novoModo = if (estaEscuro) ThemeMode.CLARO else ThemeMode.ESCURO
                AppSettings.definirTema(context, novoModo)
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 4.dp, end = 16.dp)
        ) {
            Icon(
                imageVector = if (estaEscuro) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                contentDescription = if (estaEscuro) "Ativar modo claro" else "Ativar modo escuro"
            )
        }
    }
}
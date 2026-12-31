package com.ap.pautaa.main.ui.auth

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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

    val modoAtual = AppSettings.temaModo
    val estaEscuro = when (modoAtual) {
        ThemeMode.ESCURO -> true
        ThemeMode.CLARO -> false
        ThemeMode.SISTEMA -> sistemaEscuro
    }

    val idiomaAtual = AppSettings.idiomaAtual()

    // A demonstração corre uma vez: não repete ao rodar o ecrã nem ao mudar o idioma.
    // Se o utilizador desligou as animações no telefone, vai direto aos botões.
    var demoTerminada by rememberSaveable {
        mutableStateOf(
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        )
    }

    val fundo = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(fundo)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Fundo: as três tabelas. Um toque salta a animação, sem efeito visível.
        DemonstracaoMapa(
            idioma = idiomaAtual,
            terminada = demoTerminada,
            onTerminar = { demoTerminada = true },
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { demoTerminada = true }
                .padding(top = 48.dp)
        )

        // Gradiente e botões, na posição de sempre
        AnimatedVisibility(
            visible = demoTerminada,
            enter = fadeIn(tween(900)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to fundo.copy(alpha = 0f),
                            0.45f to fundo.copy(alpha = 0.94f),
                            1f to fundo
                        )
                    )
                    .padding(start = 24.dp, end = 24.dp, top = 140.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            OutlinedButton(
                onClick = {
                    val proximoIdioma = when (idiomaAtual) {
                        "pt" -> "en"
                        "en" -> "fr"
                        else -> "pt"
                    }
                    AppSettings.definirIdioma(proximoIdioma, context)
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
                Text(
                    text = stringResource(R.string.btn_mudar_idioma),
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
                    text = stringResource(R.string.btn_continuar),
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

        // Alternância de Tema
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
                contentDescription = if (estaEscuro) {
                    stringResource(R.string.cd_modo_claro)
                } else {
                    stringResource(R.string.cd_modo_escuro)
                }
            )
        }
    }

}

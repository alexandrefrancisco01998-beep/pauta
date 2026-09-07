package com.ap.pautaa.main.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Ecrã de escolha do método de login: email/senha ou Google.
 * Vem depois do [WelcomeScreen] e antes do formulário de email
 * (que já existe em LoginScreen.kt).
 */
@Composable
fun LoginChoiceScreen(
    carregandoGoogle: Boolean = false,
    onVoltar: () -> Unit,
    onEscolherEmail: () -> Unit,
    onEscolherGoogle: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        IconButton(
            onClick = onVoltar,
            modifier = Modifier.padding(8.dp)
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Voltar")
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Prepare-se para gerir as suas turmas",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Entre para continuar",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(40.dp))

            Button(
                onClick = onEscolherEmail,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Default.Mail, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(10.dp))
                Text(
                    "Login com Email",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(14.dp))

            OutlinedButton(
                onClick = onEscolherGoogle,
                enabled = !carregandoGoogle,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (carregandoGoogle) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = GoogleIcon,
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        "Login com Google",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

private val GoogleIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "GoogleIconChoice",
        defaultWidth = 20.dp,
        defaultHeight = 20.dp,
        viewportWidth = 48f,
        viewportHeight = 48f
    ).apply {
        path(fill = SolidColor(Color(0xFF4285F4)), pathFillType = PathFillType.NonZero) {
            moveTo(45.12f, 24.5f)
            curveTo(45.12f, 22.83f, 44.98f, 21.17f, 44.68f, 19.54f)
            horizontalLineTo(24f)
            verticalLineTo(28.93f)
            horizontalLineTo(36f)
            curveTo(35.5f, 31.71f, 33.87f, 34.15f, 31.47f, 35.74f)
            verticalLineTo(41.24f)
            horizontalLineTo(38.55f)
            curveTo(42.7f, 37.41f, 45.12f, 31.5f, 45.12f, 24.5f)
            close()
        }
        path(fill = SolidColor(Color(0xFF34A853)), pathFillType = PathFillType.NonZero) {
            moveTo(24f, 46f)
            curveTo(29.94f, 46f, 34.92f, 44.03f, 38.55f, 41.24f)
            lineTo(31.47f, 35.74f)
            curveTo(29.49f, 37.08f, 26.96f, 37.85f, 24f, 37.85f)
            curveTo(18.28f, 37.85f, 13.44f, 33.99f, 11.7f, 28.8f)
            horizontalLineTo(4.4f)
            verticalLineTo(34.47f)
            curveTo(8.02f, 41.66f, 15.44f, 46f, 24f, 46f)
            close()
        }
        path(fill = SolidColor(Color(0xFFFBBC05)), pathFillType = PathFillType.NonZero) {
            moveTo(11.7f, 28.8f)
            curveTo(11.24f, 27.46f, 10.98f, 26.03f, 10.98f, 24.55f)
            curveTo(10.98f, 23.07f, 11.24f, 21.64f, 11.7f, 20.3f)
            verticalLineTo(14.63f)
            horizontalLineTo(4.4f)
            curveTo(2.87f, 17.66f, 2f, 21.0f, 2f, 24.55f)
            curveTo(2f, 28.1f, 2.87f, 31.44f, 4.4f, 34.47f)
            close()
        }
        path(fill = SolidColor(Color(0xFFEA4335)), pathFillType = PathFillType.NonZero) {
            moveTo(24f, 11.25f)
            curveTo(27.24f, 11.25f, 30.14f, 12.36f, 32.42f, 14.53f)
            lineTo(38.71f, 8.25f)
            curveTo(34.91f, 4.71f, 29.93f, 2.55f, 24f, 2.55f)
            curveTo(15.44f, 2.55f, 8.02f, 6.89f, 4.4f, 14.08f)
            lineTo(11.7f, 19.75f)
            curveTo(13.44f, 14.56f, 18.28f, 11.25f, 24f, 11.25f)
            close()
        }
    }.build()
}

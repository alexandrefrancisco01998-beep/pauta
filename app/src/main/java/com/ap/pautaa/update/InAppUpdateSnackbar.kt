package com.ap.pautaa.update

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.ap.pautaa.R

/**
 * Aviso discreto (estilo Snackbar) mostrado quando uma atualização
 * flexível já foi baixada e só falta reiniciar a app para aplicá-la.
 *
 * Usa o ícone da Play Store (ic_play_store) para deixar claro que a
 * origem da atualização é a Google Play, e não uma notificação genérica.
 */
@Composable
fun InAppUpdateSnackbar(
    visivel: Boolean,
    onReiniciar: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visivel,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Ícone oficial da Play Store — deixa claro que a atualização
                // vem da loja, e não de um servidor próprio do Pautaa.
                androidx.compose.foundation.Image(
                    painter = painterResource(id = R.drawable.ic_play_store),
                    contentDescription = "Google Play",
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "Atualização pronta. Reinicia para aplicar.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onReiniciar) {
                    Text("Reiniciar")
                }
            }
        }
    }
}

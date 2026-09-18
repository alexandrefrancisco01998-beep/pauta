package com.ap.pautaa.update

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ap.pautaa.R

/**
 * Banner de atualização In-App flexível.
 *
 * Exibido quando o download da atualização em segundo plano é concluído
 * via Google Play In-App Update API.
 */
@Composable
fun InAppUpdateSnackbar(
    visivel: Boolean,
    onReiniciar: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Evita múltiplos disparos do callback de reinicialização
    var processandoReiniciar by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = visivel,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_play_store),
                    contentDescription = null, // Ícone decorativo, o contexto é dado pelo texto
                    modifier = Modifier.size(24.dp)
                )

                Text(
                    text = stringResource(R.string.update_snackbar_texto),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                TextButton(
                    enabled = !processandoReiniciar,
                    onClick = {
                        processandoReiniciar = true
                        onReiniciar()
                    }
                ) {
                    Text(text = stringResource(R.string.update_snackbar_btn_reiniciar))
                }
            }
        }
    }
}
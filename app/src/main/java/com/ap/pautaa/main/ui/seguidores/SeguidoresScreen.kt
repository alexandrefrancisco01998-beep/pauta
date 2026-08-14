package com.ap.pautaa.main.ui.seguidores

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Ecrã de Seguidores / Seguindo (rota Seguidores), aberto ao tocar nos
 * contadores "Seguidores" ou "Seguindo" no cabeçalho do Perfil. O
 * parâmetro `aba` (0 = Seguidores, 1 = Seguindo) decide qual lista abre
 * primeiro. Placeholder por agora — quando implementado, mostra as duas
 * listas em tabs, cada linha com foto, nome e botão seguir/deixar de
 * seguir.
 */
@Composable
fun SeguidoresScreen(userId: String, aba: Int) {
    val titulo = if (aba == 1) "Seguindo" else "Seguidores"
    val descricao = if (aba == 1) {
        "Lista de professores que este perfil segue."
    } else {
        "Lista de professores que seguem este perfil."
    }

    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.People,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = titulo,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp)
            )
            Text(
                text = descricao,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                text = "Em breve",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

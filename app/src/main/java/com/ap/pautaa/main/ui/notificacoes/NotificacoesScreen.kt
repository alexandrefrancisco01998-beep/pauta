package com.ap.pautaa.main.ui.notificacoes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun NotificacoesScreen(
    onBack: () -> Unit,
    viewModel: NotificacoesViewModel = viewModel()
) {
    val notificacoes by viewModel.notificacoes.collectAsState()
    val carregando by viewModel.carregando.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {

        // Cabeçalho
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar"
                )
            }
            Text(
                text = "Notificações",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        HorizontalDivider()

        when {
            carregando -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(36.dp))
                }
            }
            notificacoes.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EstadoVazio()
                }
            }
            else -> ListaNotificacoes(notificacoes)
        }
    }
}

// ---------------------------------------------------------------------------
// Lista agrupada por tipo
// ---------------------------------------------------------------------------

private val GRUPOS = listOf(
    TipoNotificacao.SEGUIDOR        to "Seguidores",
    TipoNotificacao.FALTA_EXCESSIVA to "Faltas",
    TipoNotificacao.NOTA_NEGATIVA   to "Notas"
)

@Composable
private fun ListaNotificacoes(notificacoes: List<ItemNotificacao>) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        GRUPOS.forEach { (tipo, rotulo) ->
            val itens = notificacoes.filter { it.tipo == tipo }
            if (itens.isNotEmpty()) {
                item {
                    Text(
                        text = rotulo,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            start = 16.dp, end = 16.dp,
                            top = 20.dp, bottom = 4.dp
                        )
                    )
                }
                items(itens, key = { it.id }) { notif ->
                    CartaoNotificacao(notif)
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 72.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ---------------------------------------------------------------------------
// Cartão individual
// ---------------------------------------------------------------------------

@Composable
private fun CartaoNotificacao(item: ItemNotificacao) {
    val (icone, cor) = iconeECor(item.tipo)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (!item.lida) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.surface
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(cor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icone, contentDescription = null, tint = cor, modifier = Modifier.size(22.dp))
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.titulo,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (!item.lida) FontWeight.SemiBold else FontWeight.Normal
            )
            if (item.descricao.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.descricao,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.subtexto.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.subtexto,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
        }

        if (!item.lida) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp, start = 8.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Ícone e cor por tipo
// ---------------------------------------------------------------------------

@Composable
private fun iconeECor(tipo: TipoNotificacao): Pair<ImageVector, Color> = when (tipo) {
    TipoNotificacao.SEGUIDOR        -> Icons.Outlined.PersonAdd   to MaterialTheme.colorScheme.primary
    TipoNotificacao.FALTA_EXCESSIVA -> Icons.Outlined.EventBusy   to MaterialTheme.colorScheme.error
    TipoNotificacao.NOTA_NEGATIVA   -> Icons.Outlined.TrendingDown to MaterialTheme.colorScheme.tertiary
}

// ---------------------------------------------------------------------------
// Estado vazio
// ---------------------------------------------------------------------------

@Composable
private fun EstadoVazio() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(32.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.NotificationsNone,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Sem notificações por agora",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Quando houver novidades sobre as suas turmas, elas aparecem aqui.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

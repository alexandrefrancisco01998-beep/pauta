package com.ap.pautaa.main.ui.notificacoes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest

@Composable
fun NotificacoesScreen(
    onBack: () -> Unit,
    onAbrirProfessor: (String) -> Unit = {},
    viewModel: NotificacoesViewModel = viewModel()
) {
    val notificacoes by viewModel.notificacoes.collectAsState()
    val carregando   by viewModel.carregando.collectAsState()

    // Ao entrar no ecrã, as notificações passam a "vistas" — apaga o badge do sino.
    DisposableEffect(Unit) {
        viewModel.marcarComoVistas()
        onDispose { }
    }

    when {
        carregando -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(36.dp))
        }
        notificacoes.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EstadoVazio()
        }
        else -> ListaNotificacoes(notificacoes, onAbrirProfessor)
    }
}

// ---------------------------------------------------------------------------
// Lista agrupada
// ---------------------------------------------------------------------------

private val GRUPOS = listOf(
    TipoNotificacao.SEGUIDOR        to "Seguidores",
    TipoNotificacao.FALTA_EXCESSIVA to "Faltas",
    TipoNotificacao.NOTA_NEGATIVA   to "Notas"
)

@Composable
private fun ListaNotificacoes(
    notificacoes: List<ItemNotificacao>,
    onAbrirProfessor: (String) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        GRUPOS.forEach { (tipo, rotulo) ->
            val itens = notificacoes.filter { it.tipo == tipo }
            if (itens.isNotEmpty()) {
                item {
                    Text(
                        text = rotulo,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
                    )
                }
                items(itens, key = { it.id }) { notif ->
                    if (notif.tipo == TipoNotificacao.SEGUIDOR) {
                        LinhaSeguidorNotificacao(
                            item = notif,
                            onClick = { onAbrirProfessor(notif.seguidorId) }
                        )
                    } else {
                        CartaoAlerta(notif)
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 56.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ---------------------------------------------------------------------------
// Linha de seguidor — sem card, clicável, abre o perfil (igual à lista de Seguidores)
// ---------------------------------------------------------------------------

@Composable
private fun LinhaSeguidorNotificacao(item: ItemNotificacao, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Linha de resumo: ícone  "Nome seguiu você"  •  "23d"
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Outlined.PersonAdd,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = item.titulo,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.tempoRelativo.isNotBlank()) {
                Text(
                    text = item.tempoRelativo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Perfil resumido — sem borda nem fundo de card, só o conteúdo
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Foto
            if (item.seguidorFotoUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(item.seguidorFotoUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = item.seguidorNome,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                // Username em cima (cinzento, pequeno)
                if (item.seguidorUsername.isNotBlank()) {
                    Text(
                        text = item.seguidorUsername,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Nome a negrito
                Text(
                    text = item.seguidorNome,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // Contadores: turmas + seguidores
                if (item.seguidorContadores.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = item.seguidorContadores,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Cartão alerta (faltas / notas) — linha simples com ícone
// ---------------------------------------------------------------------------

@Composable
private fun CartaoAlerta(item: ItemNotificacao) {
    val (icone, cor) = iconeECor(item.tipo)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(cor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icone, contentDescription = null, tint = cor, modifier = Modifier.size(18.dp))
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.titulo,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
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

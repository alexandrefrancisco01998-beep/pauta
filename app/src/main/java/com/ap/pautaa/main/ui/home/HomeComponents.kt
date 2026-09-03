package com.ap.pautaa.main.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ap.pautaa.entity.Turma as TurmaEntity
import com.ap.pautaa.sala.SalaRef

data class AtalhoTurma(val label: String, val icon: ImageVector, val onClick: () -> Unit)

data class ConteudoCard(
    val titulo: String,
    val subtitulo: String,
    val descricaoExtra: String? = null,
    val iconeTopo: ImageVector?,
    val descricaoIconeTopo: String? = null,
    val onIconeTopoClick: (() -> Unit)? = null
)

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun CardTurmaOuSala(
    conteudo: ConteudoCard,
    atalhos: List<AtalhoTurma>,
    onHorarioClick: (() -> Unit)? = null,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {},
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = conteudo.titulo,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = conteudo.subtitulo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    conteudo.descricaoExtra?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (conteudo.iconeTopo != null) {
                    val clickModifier = if (conteudo.onIconeTopoClick != null) {
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = conteudo.onIconeTopoClick)
                    } else Modifier

                    Icon(
                        imageVector = conteudo.iconeTopo,
                        contentDescription = conteudo.descricaoIconeTopo,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .then(clickModifier)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                atalhos.forEach { atal ->
                    AtalhoBotao(atalho = atal)
                }
            }

            if (onHorarioClick != null) {
                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onHorarioClick),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Horário de Aulas",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CardTurma(
    turma: TurmaEntity,
    onDisciplina: () -> Unit,
    onAlunos: () -> Unit,
    onPauta: () -> Unit,
    onPresenca: () -> Unit,
    onExames: () -> Unit,
    onMapas: () -> Unit,
    onHorario: () -> Unit,
    onLongPress: () -> Unit,
    onBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val atalhos = remember(turma.id) {
        listOf(
            AtalhoTurma("Disciplinas", Icons.Outlined.MenuBook, onDisciplina),
            AtalhoTurma("Alunos", Icons.Outlined.Groups, onAlunos),
            AtalhoTurma("Pauta", Icons.Outlined.Assignment, onPauta),
            AtalhoTurma("Presença", Icons.Outlined.EventAvailable, onPresenca),
            AtalhoTurma("Exames", Icons.Outlined.Quiz, onExames),
            AtalhoTurma("Mapas", Icons.Outlined.Map, onMapas)
        )
    }
    CardTurmaOuSala(
        conteudo = ConteudoCard(
            titulo = turma.nome,
            subtitulo = turma.classe,
            descricaoExtra = turma.descricao,
            iconeTopo = Icons.Outlined.SyncAlt,
            descricaoIconeTopo = "Fazer backup da turma",
            onIconeTopoClick = onBackup
        ),
        atalhos = atalhos,
        onHorarioClick = onHorario,
        onLongClick = onLongPress,
        modifier = modifier
    )
}

@Composable
fun CardSala(
    salaRef: SalaRef,
    onDisciplina: () -> Unit,
    onAlunos: () -> Unit,
    onPauta: () -> Unit,
    onPresenca: () -> Unit,
    onExames: () -> Unit,
    onMapas: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val atalhos = remember(salaRef.salaId) {
        listOf(
            AtalhoTurma("Disciplinas", Icons.Outlined.MenuBook, onDisciplina),
            AtalhoTurma("Alunos", Icons.Outlined.Groups, onAlunos),
            AtalhoTurma("Pauta", Icons.Outlined.Assignment, onPauta),
            AtalhoTurma("Presença", Icons.Outlined.EventAvailable, onPresenca),
            AtalhoTurma("Exames", Icons.Outlined.Quiz, onExames),
            AtalhoTurma("Mapas", Icons.Outlined.Map, onMapas)
        )
    }
    val ehCriador = salaRef.tipo == "criador"
    CardTurmaOuSala(
        conteudo = ConteudoCard(
            titulo = salaRef.nome,
            subtitulo = salaRef.classe,
            iconeTopo = if (ehCriador) Icons.Outlined.WorkspacePremium else Icons.AutoMirrored.Filled.Login,
            descricaoIconeTopo = if (ehCriador) "Sala que criei" else "Sala que entrei"
        ),
        atalhos = atalhos,
        onHorarioClick = null,
        onLongClick = onLongClick,
        modifier = modifier
    )
}

@Composable
fun AtalhoBotao(atalho: AtalhoTurma) {
    Surface(
        modifier = Modifier
            .width(88.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = atalho.onClick),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = atalho.icon,
                contentDescription = atalho.label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = atalho.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class SpeedDialOpcao(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
fun HomeSpeedDial(
    expandido: Boolean,
    onExpandidoChange: (Boolean) -> Unit,
    onEntrarNaTurma: () -> Unit,
    onCriarNaEscola: () -> Unit,
    onCriarLocalmente: () -> Unit,
    modifier: Modifier = Modifier
) {
    val opcoes = remember {
        listOf(
            SpeedDialOpcao("Entrar numa turma", Icons.AutoMirrored.Filled.Login) { onEntrarNaTurma() },
            SpeedDialOpcao("Criar na minha escola", Icons.Outlined.School) { onCriarNaEscola() },
            SpeedDialOpcao("Criar localmente", Icons.Outlined.Smartphone) { onCriarLocalmente() }
        )
    }

    val rotacaoIcone by animateFloatAsState(
        targetValue = if (expandido) 45f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "rotacaoFab"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AnimatedVisibility(
            visible = expandido,
            enter = fadeIn(animationSpec = tween(180)) + scaleIn(
                animationSpec = tween(180),
                transformOrigin = TransformOrigin(1f, 1f)
            ),
            exit = fadeOut(animationSpec = tween(150)) + scaleOut(
                animationSpec = tween(150),
                transformOrigin = TransformOrigin(1f, 1f)
            )
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                opcoes.forEach { opcao ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = opcao.onClick)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = opcao.icon,
                                contentDescription = opcao.label,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = opcao.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { onExpandidoChange(!expandido) },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = if (expandido) "Fechar" else "Adicionar",
                modifier = Modifier
                    .size(24.dp)
                    .rotate(rotacaoIcone)
            )
        }
    }
}

fun <T> LazyListScope.secaoComTitulo(
    titulo: String,
    itens: List<T>,
    key: (T) -> Any,
    content: @Composable (T) -> Unit
) {
    if (itens.isEmpty()) return
    item {
        Text(
            text = titulo,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
    items(itens, key = key) { item -> content(item) }
}
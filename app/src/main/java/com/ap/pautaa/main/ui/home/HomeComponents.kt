package com.ap.pautaa.main.ui.home

import android.content.Context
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Smartphone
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ap.pautaa.Horario
import com.ap.pautaa.HorarioHelper
import com.ap.pautaa.R
import com.ap.pautaa.obterTextoHorarioSimples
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
    horariosTurma: List<Horario> = emptyList(),
    onHorarioClick: (() -> Unit)? = null,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val textoHorarioDinamico = remember(horariosTurma) {
        obterTextoHorarioSimples(context, horariosTurma)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {},
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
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
                    conteudo.descricaoExtra?.takeIf { it.isNotBlank() }?.let { extra ->
                        Text(
                            text = extra,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                conteudo.iconeTopo?.let { icone ->
                    val clickModifier = conteudo.onIconeTopoClick?.let { onClick ->
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onClick)
                    } ?: Modifier

                    Icon(
                        imageVector = icone,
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                atalhos.forEach { atal ->
                    AtalhoBotao(
                        atalho = atal,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            onHorarioClick?.let { onClick ->
                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    onClick = onClick,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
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
                            text = textoHorarioDinamico,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
    onExames: () -> Unit,
    onHorario: () -> Unit,
    onLongPress: () -> Unit,
    onBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val horariosTurma = remember(turma.id) {
        HorarioHelper(context).getHorario(turma.id)
    }

    val atalhos = remember(turma.id, onDisciplina, onAlunos, onPauta) {
        listOf(
            AtalhoTurma("Disciplinas", Icons.Outlined.MenuBook, onDisciplina),
            AtalhoTurma("Alunos", Icons.Outlined.Groups, onAlunos),
            AtalhoTurma("Pauta", Icons.Outlined.Assignment, onPauta)
        )
    }

    CardTurmaOuSala(
        conteudo = ConteudoCard(
            titulo = turma.nome,
            subtitulo = turma.classe,
            descricaoExtra = turma.descricao,
            iconeTopo = Icons.Outlined.CloudDone,
            descricaoIconeTopo = stringResource(R.string.guardar_na_nuvem),
            onIconeTopoClick = onBackup
        ),
        atalhos = atalhos,
        horariosTurma = horariosTurma,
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
    onMapas: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val atalhos = remember(salaRef.salaId, onDisciplina, onAlunos, onMapas) {
        listOf(
            AtalhoTurma("Disciplinas", Icons.Outlined.MenuBook, onDisciplina),
            AtalhoTurma("Alunos", Icons.Outlined.Groups, onAlunos),
            AtalhoTurma("Mapas", Icons.Outlined.Map, onMapas)
        )
    }
    val ehCriador = salaRef.tipo == "criador"

    CardTurmaOuSala(
        conteudo = ConteudoCard(
            titulo = salaRef.nome,
            subtitulo = salaRef.classe,
            iconeTopo = if (ehCriador) Icons.Outlined.WorkspacePremium else Icons.AutoMirrored.Filled.Login,
            descricaoIconeTopo = if (ehCriador) stringResource(R.string.sala_que_criei) else stringResource(R.string.sala_que_entrei)
        ),
        atalhos = atalhos,
        horariosTurma = emptyList(),
        onHorarioClick = null,
        onLongClick = onLongClick,
        modifier = modifier
    )
}

@Composable
fun AtalhoBotao(
    atalho: AtalhoTurma,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = atalho.onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = atalho.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = atalho.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class SpeedDialOpcao(
    val label: String,
    val icon: ImageVector,
    val bloqueada: Boolean,
    val onClick: () -> Unit
)

@Composable
fun HomeSpeedDial(
    expandido: Boolean,
    onExpandidoChange: (Boolean) -> Unit,
    isPro: Boolean,
    podeCriarLocalmente: Boolean = true,
    onEntrarNaTurma: () -> Unit,
    onCriarNaEscola: () -> Unit,
    onCriarLocalmente: () -> Unit,
    onOpcaoBloqueadaClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lblEntrarTurma = stringResource(R.string.entrar_numa_turma)
    val lblCriarEscola = stringResource(R.string.criar_na_minha_escola)
    val lblCriarLocal = stringResource(R.string.criar_localmente)

    val opcoes = remember(
        onEntrarNaTurma, onCriarNaEscola, onCriarLocalmente, onOpcaoBloqueadaClick,
        lblEntrarTurma, lblCriarEscola, lblCriarLocal, isPro, podeCriarLocalmente
    ) {
        listOf(
            SpeedDialOpcao(
                label = lblEntrarTurma,
                icon = Icons.AutoMirrored.Filled.Login,
                bloqueada = !isPro,
                onClick = if (isPro) onEntrarNaTurma else onOpcaoBloqueadaClick
            ),
            SpeedDialOpcao(
                label = lblCriarEscola,
                icon = Icons.Outlined.School,
                bloqueada = !isPro,
                onClick = if (isPro) onCriarNaEscola else onOpcaoBloqueadaClick
            ),
            SpeedDialOpcao(
                label = lblCriarLocal,
                icon = Icons.Outlined.Smartphone,
                bloqueada = !podeCriarLocalmente,
                onClick = if (podeCriarLocalmente) onCriarLocalmente else onOpcaoBloqueadaClick
            )
        )
    }

    val cantoArredondadoFab by animateFloatAsState(
        targetValue = if (expandido) 50f else 18f,
        animationSpec = tween(durationMillis = 200),
        label = "cantoFab"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                opcoes.forEach { opcao ->
                    Surface(
                        onClick = opcao.onClick,
                        shape = RoundedCornerShape(50),
                        color = if (opcao.bloqueada) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        shadowElevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val corConteudo = if (opcao.bloqueada) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onPrimary
                            }
                            Icon(
                                imageVector = opcao.icon,
                                contentDescription = null,
                                tint = corConteudo,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = opcao.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = corConteudo
                            )
                            if (opcao.bloqueada) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = corConteudo,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { onExpandidoChange(!expandido) },
            modifier = Modifier.size(64.dp),
            shape = RoundedCornerShape(cantoArredondadoFab.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            if (expandido) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.fechar_menu_acoes),
                    modifier = Modifier.size(28.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.abrir_menu_acoes),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

fun <T> LazyListScope.secaoSemTitulo(
    itens: List<T>,
    key: (T) -> Any,
    content: @Composable (T) -> Unit
) {
    if (itens.isEmpty()) return
    items(itens, key = key) { item -> content(item) }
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
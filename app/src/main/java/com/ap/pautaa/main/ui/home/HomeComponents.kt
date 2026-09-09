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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Cloud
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

private val LarguraAtalho = 76.dp

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun CardTurmaOuSala(
    conteudo: ConteudoCard,
    atalhos: List<AtalhoTurma>,
    onHorarioClick: (() -> Unit)? = null,
    onPresencaClick: (() -> Unit)? = null,
    onMapasClick: (() -> Unit)? = null,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {}, // Considere mapear para o clique primário da turma/sala se aplicável
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Cabeçalho do Card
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

            // LazyRow com scroll horizontal: cada atalho mantém largura fixa,
            // sem encolher quando há muitos itens (ex: 6 atalhos da turma)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(atalhos, key = { it.label }) { atal ->
                    AtalhoBotao(
                        atalho = atal,
                        modifier = Modifier.width(LarguraAtalho)
                    )
                }
            }

            // Ação de Horário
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
                            text = "Horário de Aulas",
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

            // Card de Presença
            onPresencaClick?.let { onClick ->
                Spacer(modifier = Modifier.height(12.dp))
                CardPresencaInline(onComecaMarcar = onClick)
            }

            // Card de Mapas
            onMapasClick?.let { onClick ->
                Spacer(modifier = Modifier.height(12.dp))
                CardMapasInline(onCriarAgora = onClick)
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
    val atalhos = remember(turma.id, onDisciplina, onAlunos, onPauta, onExames) {
        listOf(
            AtalhoTurma("Disciplinas", Icons.Outlined.MenuBook, onDisciplina),
            AtalhoTurma("Alunos", Icons.Outlined.Groups, onAlunos),
            AtalhoTurma("Pauta", Icons.Outlined.Assignment, onPauta),
            AtalhoTurma("Exames", Icons.Outlined.Quiz, onExames)
        )
    }

    CardTurmaOuSala(
        conteudo = ConteudoCard(
            titulo = turma.nome,
            subtitulo = turma.classe,
            descricaoExtra = turma.descricao,
            iconeTopo = Icons.Outlined.Cloud,
            descricaoIconeTopo = "Guardar na nuvem",
            onIconeTopoClick = onBackup
        ),
        atalhos = atalhos,
        onHorarioClick = onHorario,
        onPresencaClick = onPresenca,
        onMapasClick = onMapas,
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
            descricaoIconeTopo = if (ehCriador) "Sala que criei" else "Sala que entrei"
        ),
        atalhos = atalhos,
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
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = atalho.icon,
                contentDescription = null,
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

@Composable
private fun CardPresencaInline(onComecaMarcar: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.18f))
    ) {
        Column(modifier = androidx.compose.ui.Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Bolha com ícone
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EventAvailable,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = androidx.compose.ui.Modifier.size(22.dp)
                    )
                }
                Column(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                    Text(
                        text = "Marcar presença",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Se precisar marcar presença",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = androidx.compose.ui.Modifier.height(12.dp))

            Surface(
                onClick = onComecaMarcar,
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                modifier = androidx.compose.ui.Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = androidx.compose.ui.Modifier.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = androidx.compose.ui.Modifier.size(18.dp)
                    )
                    Spacer(modifier = androidx.compose.ui.Modifier.width(6.dp))
                    Text(
                        text = "Começar marcar presença",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun CardMapasInline(onCriarAgora: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f))
    ) {
        Column(modifier = androidx.compose.ui.Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Bolha com ícone de mapa
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Map,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = androidx.compose.ui.Modifier.size(22.dp)
                    )
                }
                Column(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                    Text(
                        text = "Mapa trimestral",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Crie o mapa trimestral da turma automaticamente",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = androidx.compose.ui.Modifier.height(12.dp))

            Surface(
                onClick = onCriarAgora,
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = androidx.compose.ui.Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = androidx.compose.ui.Modifier.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = androidx.compose.ui.Modifier.size(18.dp)
                    )
                    Spacer(modifier = androidx.compose.ui.Modifier.width(6.dp))
                    Text(
                        text = "Criar agora",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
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
    val opcoes = remember(onEntrarNaTurma, onCriarNaEscola, onCriarLocalmente) {
        listOf(
            SpeedDialOpcao("Entrar numa turma", Icons.AutoMirrored.Filled.Login, onEntrarNaTurma),
            SpeedDialOpcao("Criar na minha escola", Icons.Outlined.School, onCriarNaEscola),
            SpeedDialOpcao("Criar localmente", Icons.Outlined.Smartphone, onCriarLocalmente)
        )
    }

    // Forma do FAB principal: quadrado com cantos arredondados quando fechado,
    // círculo perfeito (estilo Google Drive/WhatsApp) quando expandido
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
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = opcao.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = opcao.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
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
                    contentDescription = "Fechar menu de ações",
                    modifier = Modifier.size(28.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Abrir menu de ações",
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
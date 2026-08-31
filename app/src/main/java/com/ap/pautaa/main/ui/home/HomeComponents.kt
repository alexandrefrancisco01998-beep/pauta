package com.ap.pautaa.main.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ap.pautaa.entity.Turma as TurmaEntity
import com.ap.pautaa.sala.SalaRef
import java.util.Calendar

// ─────────────────────────────────────────────────────────
//  MODELO COMUM PARA CARD DE TURMA/SALA
// ─────────────────────────────────────────────────────────

data class AtalhoTurma(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/**
 * Representa o que os cards de turma local e sala online têm em comum,
 * permitindo um único Composable de card (CardTurmaOuSala) ao invés de
 * duas implementações quase idênticas (CardTurma / CardSala do arquivo
 * original).
 */
private data class ConteudoCard(
    val titulo: String,
    val subtitulo: String,
    val descricaoExtra: String? = null,
    val iconeTopo: ImageVector?,
    val descricaoIconeTopo: String? = null,
    val onIconeTopoClick: (() -> Unit)? = null
)

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun CardTurmaOuSala(
    conteudo: ConteudoCard,
    atalhos: List<AtalhoTurma>,
    onHorarioClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = onLongClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = conteudo.titulo,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = conteudo.subtitulo,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    conteudo.descricaoExtra?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (conteudo.iconeTopo != null) {
                    val clickModifier = if (conteudo.onIconeTopoClick != null) {
                        Modifier.clickable(onClick = conteudo.onIconeTopoClick)
                    } else Modifier
                    Icon(
                        imageVector = conteudo.iconeTopo,
                        contentDescription = conteudo.descricaoIconeTopo,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp).then(clickModifier)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                atalhos.forEach { AtalhoBotao(it) }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .clickable(onClick = onHorarioClick)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Horário", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
            AtalhoTurma("Disciplinas", Icons.Default.MenuBook, onDisciplina),
            AtalhoTurma("Alunos", Icons.Default.Groups, onAlunos),
            AtalhoTurma("Pauta", Icons.Default.Assignment, onPauta),
            AtalhoTurma("Presença", Icons.Default.EventAvailable, onPresenca),
            AtalhoTurma("Exames", Icons.Default.Quiz, onExames),
            AtalhoTurma("Mapas", Icons.Default.Map, onMapas)
        )
    }
    CardTurmaOuSala(
        conteudo = ConteudoCard(
            titulo = turma.nome,
            subtitulo = turma.classe,
            descricaoExtra = turma.descricao,
            iconeTopo = Icons.Default.SyncAlt,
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
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Atalhos ainda não têm ação real para salas online (SalaRef não é
    // uma TurmaEntity local) — mesmo placeholder do comportamento original.
    val atalhos = remember(salaRef.salaId) {
        listOf(
            AtalhoTurma("Disciplinas", Icons.Default.MenuBook) {},
            AtalhoTurma("Alunos", Icons.Default.Groups) {},
            AtalhoTurma("Pauta", Icons.Default.Assignment) {},
            AtalhoTurma("Presença", Icons.Default.EventAvailable) {},
            AtalhoTurma("Exames", Icons.Default.Quiz) {},
            AtalhoTurma("Mapas", Icons.Default.Map) {}
        )
    }
    val ehCriador = salaRef.tipo == "criador"
    CardTurmaOuSala(
        conteudo = ConteudoCard(
            titulo = salaRef.nome,
            subtitulo = salaRef.classe,
            iconeTopo = if (ehCriador) Icons.Default.WorkspacePremium else Icons.AutoMirrored.Filled.Login,
            descricaoIconeTopo = if (ehCriador) "Sala que criei" else "Sala que entrei"
        ),
        atalhos = atalhos,
        onHorarioClick = {},
        onLongClick = onLongClick,
        modifier = modifier
    )
}

@Composable
fun AtalhoBotao(atalho: AtalhoTurma) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = atalho.onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = atalho.icon,
            contentDescription = atalho.label,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = atalho.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ─────────────────────────────────────────────────────────
//  CABEÇALHO — escola ou saudação por hora do dia
// ─────────────────────────────────────────────────────────

@Composable
fun CabecalhoEscola(escolaNome: String, modifier: Modifier = Modifier) {
    if (escolaNome.isNotBlank()) return

    val hora = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val saudacao = remember(hora) {
        when (hora) {
            in 5..11 -> "Bom dia, senhor professor"
            in 12..17 -> "Boa tarde, senhor professor"
            else -> "Boa noite, senhor professor"
        }
    }

    Column(modifier = modifier) {
        Text(
            text = saudacao,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Defina a sua escola em Configurações",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ─────────────────────────────────────────────────────────
//  SPEED DIAL
// ─────────────────────────────────────────────────────────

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
            SpeedDialOpcao("Criar na minha escola", Icons.Default.School) { onCriarNaEscola() },
            SpeedDialOpcao("Criar localmente", Icons.Default.Smartphone) { onCriarLocalmente() }
        )
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (expandido) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                opcoes.forEach { opcao ->
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable(onClick = opcao.onClick)
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = opcao.icon,
                                contentDescription = opcao.label,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = opcao.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        LargeFloatingActionButton(onClick = { onExpandidoChange(!expandido) }) {
            val rotacao = if (expandido) 45f else 0f
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = if (expandido) "Fechar opções" else "Nova turma",
                modifier = Modifier.rotate(rotacao)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────
//  HELPER: seção com título + lista de itens (evita repetir
//  o bloco "item { Text(...) } + items(...)" 3x na HomeScreen)
// ─────────────────────────────────────────────────────────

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

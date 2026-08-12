package com.ap.pautaa.main.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Dados temporários. Depois podem vir do ViewModel/Room. */
data class Turma(
    val id: String,
    val nome: String,
    val classe: String,
    val periodo: String? = null,
    val membros: Int? = null
)

/** As 6 turmas locais do professor (secção principal, sem título de agrupamento). */
private val turmasLocais = listOf(
    Turma("a", "Turma A", "6ª Classe"),
    Turma("b", "Turma B", "6ª Classe"),
    Turma("c", "Turma C", "5ª Classe"),
    Turma("d", "Turma D", "5ª Classe"),
    Turma("e", "Turma E", "7ª Classe"),
    Turma("f", "Turma F", "7ª Classe")
)

/** Turmas da escola às quais o professor tem acesso partilhado ("Minhas Salas"). */
private val minhasSalas = listOf(
    Turma("sala-2a", "Turma", "2ª Classe", periodo = "Tarde", membros = 0),
    Turma("sala-3a", "Turma", "3ª Classe", periodo = "Manhã", membros = 28)
)

@Composable
fun HomeScreen(
    escolaNome: String = "E.P.Q-Laranjeiras",
    onMenuEscola: () -> Unit = {},
    onCriarTurma: () -> Unit,
    onDisciplina: (Turma) -> Unit,
    onAlunos: (Turma) -> Unit,
    onPauta: (Turma) -> Unit,
    onPresenca: (Turma) -> Unit,
    onExames: (Turma) -> Unit,
    onMapas: (Turma) -> Unit,
    onHorario: (Turma) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ESCOLA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = escolaNome,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onMenuEscola) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Mais opções")
                        }
                    }
                }
            }

            items(turmasLocais, key = { it.id }) { turma ->
                CardTurma(
                    turma = turma,
                    onDisciplina = { onDisciplina(turma) },
                    onAlunos = { onAlunos(turma) },
                    onPauta = { onPauta(turma) },
                    onPresenca = { onPresenca(turma) },
                    onExames = { onExames(turma) },
                    onMapas = { onMapas(turma) },
                    onHorario = { onHorario(turma) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Minhas Salas",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(minhasSalas, key = { it.id }) { turma ->
                CardTurma(
                    turma = turma,
                    onDisciplina = { onDisciplina(turma) },
                    onAlunos = { onAlunos(turma) },
                    onPauta = { onPauta(turma) },
                    onPresenca = { onPresenca(turma) },
                    onExames = { onExames(turma) },
                    onMapas = { onMapas(turma) },
                    onHorario = { onHorario(turma) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        }

        FloatingActionButton(
            onClick = onCriarTurma,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Criar turma")
        }
    }
}

private data class AtalhoTurma(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/**
 * Card fixo de uma turma. O card em si NÃO é clicável — apenas os atalhos
 * internos (Disciplinas, Alunos, Pauta, Presença, Exames, Mapas) e o botão
 * Horário respondem a toques. Os atalhos ficam numa linha com scroll
 * horizontal para caber as 6 opções sem quebrar o layout.
 */
@Composable
private fun CardTurma(
    turma: Turma,
    onDisciplina: () -> Unit,
    onAlunos: () -> Unit,
    onPauta: () -> Unit,
    onPresenca: () -> Unit,
    onExames: () -> Unit,
    onMapas: () -> Unit,
    onHorario: () -> Unit,
    modifier: Modifier = Modifier
) {
    val atalhos = listOf(
        AtalhoTurma("Disciplinas", Icons.Default.MenuBook, onDisciplina),
        AtalhoTurma("Alunos", Icons.Default.Groups, onAlunos),
        AtalhoTurma("Pauta", Icons.Default.Assignment, onPauta),
        AtalhoTurma("Presença", Icons.Default.EventAvailable, onPresenca),
        AtalhoTurma("Exames", Icons.Default.Quiz, onExames),
        AtalhoTurma("Mapas", Icons.Default.Map, onMapas)
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = turma.nome,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = turma.classe,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    turma.periodo?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.SyncAlt,
                    contentDescription = "Sincronizar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (turma.membros != null) {
                    AtalhoNumero(turma.membros, "Membros")
                }
                atalhos.forEach { atalho ->
                    AtalhoBotao(atalho)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .clickable(onClick = onHorario)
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
                Text(
                    text = "Horário",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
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
private fun AtalhoBotao(atalho: AtalhoTurma) {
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

@Composable
private fun AtalhoNumero(valor: Int, label: String) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$valor",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

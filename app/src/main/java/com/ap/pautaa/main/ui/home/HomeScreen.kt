package com.ap.pautaa.main.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.dao.TurmaViewModel
import com.ap.pautaa.entity.Turma as TurmaEntity

/** Dados para apresentação nos cards da HomeScreen. */
data class Turma(
    val id: String,
    val nome: String,
    val classe: String,
    val periodo: String? = null,
    val membros: Int? = null
)

/** Turmas da escola às quais o professor tem acesso partilhado ("Minhas Salas"). */
private val minhasSalas = listOf(
    Turma("sala-2a", "Turma", "2ª Classe", periodo = "Tarde", membros = 0),
    Turma("sala-3a", "Turma", "3ª Classe", periodo = "Manhã", membros = 28)
)

@Composable
fun HomeScreen(
    onEntrarNaTurma: () -> Unit,
    onCriarNaEscola: () -> Unit,
    onCriarLocalmente: () -> Unit,
    onDisciplina: (Turma) -> Unit,
    onAlunos: (Turma) -> Unit,
    onPauta: (Turma) -> Unit,
    onPresenca: (Turma) -> Unit,
    onExames: (Turma) -> Unit,
    onMapas: (Turma) -> Unit,
    onHorario: (Turma) -> Unit
) {
    val context = LocalContext.current
    val viewModel: TurmaViewModel = viewModel(factory = TurmaViewModel.Factory(context))
    val uiState by viewModel.uiState.collectAsState()

    // Estado do diálogo "Criar localmente"
    var mostrarDialogoCriar by remember { mutableStateOf(false) }

    // Converte as TurmaEntity do Room para o modelo de apresentação
    val turmasLocais = uiState.turmas.map { entidade ->
        Turma(
            id = entidade.id.toString(),
            nome = entidade.nome,
            classe = entidade.classe,
            periodo = entidade.descricao.ifBlank { null },
            membros = null
        )
    }

    if (mostrarDialogoCriar) {
        DialogoCriarTurma(
            onConfirmar = { nome, descricao, classe, diretor ->
                viewModel.addTurma(nome, descricao, classe, diretor)
                mostrarDialogoCriar = false
            },
            onDismiss = { mostrarDialogoCriar = false }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
        ) {
            if (turmasLocais.isNotEmpty()) {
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
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 14.dp),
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
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                )
            }
        }

        var speedDialExpandido by remember { mutableStateOf(false) }

        if (speedDialExpandido) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { speedDialExpandido = false }
            )
        }

        HomeSpeedDial(
            expandido = speedDialExpandido,
            onExpandidoChange = { speedDialExpandido = it },
            onEntrarNaTurma = onEntrarNaTurma,
            onCriarNaEscola = onCriarNaEscola,
            onCriarLocalmente = {
                speedDialExpandido = false
                mostrarDialogoCriar = true
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────
//  DIÁLOGO CRIAR TURMA LOCALMENTE
// ─────────────────────────────────────────────────────────

@Composable
private fun DialogoCriarTurma(
    onConfirmar: (nome: String, descricao: String, classe: String, diretor: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nome by remember { mutableStateOf("") }
    var descricao by remember { mutableStateOf("") }
    var classe by remember { mutableStateOf("") }
    var diretor by remember { mutableStateOf("") }
    var erroNome by remember { mutableStateOf(false) }
    var erroClasse by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova turma local") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it; erroNome = false },
                    label = { Text("Nome da turma *") },
                    isError = erroNome,
                    supportingText = if (erroNome) ({ Text("Campo obrigatório") }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = classe,
                    onValueChange = { classe = it; erroClasse = false },
                    label = { Text("Classe *") },
                    isError = erroClasse,
                    supportingText = if (erroClasse) ({ Text("Campo obrigatório") }) else null,
                    singleLine = true,
                    placeholder = { Text("Ex: 6ª Classe") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = descricao,
                    onValueChange = { descricao = it },
                    label = { Text("Período / Descrição") },
                    singleLine = true,
                    placeholder = { Text("Ex: Manhã") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = diretor,
                    onValueChange = { diretor = it },
                    label = { Text("Director de turma") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                erroNome = nome.isBlank()
                erroClasse = classe.isBlank()
                if (!erroNome && !erroClasse) {
                    onConfirmar(nome.trim(), descricao.trim(), classe.trim(), diretor.trim())
                }
            }) {
                Text("Criar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

// ─────────────────────────────────────────────────────────
//  SPEED DIAL
// ─────────────────────────────────────────────────────────

private data class SpeedDialOpcao(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
private fun HomeSpeedDial(
    expandido: Boolean,
    onExpandidoChange: (Boolean) -> Unit,
    onEntrarNaTurma: () -> Unit,
    onCriarNaEscola: () -> Unit,
    onCriarLocalmente: () -> Unit,
    modifier: Modifier = Modifier
) {
    val opcoes = listOf(
        SpeedDialOpcao("Entrar numa turma", Icons.AutoMirrored.Filled.Login) {
            onExpandidoChange(false)
            onEntrarNaTurma()
        },
        SpeedDialOpcao("Criar na minha escola", Icons.Default.School) {
            onExpandidoChange(false)
            onCriarNaEscola()
        },
        SpeedDialOpcao("Criar localmente", Icons.Default.Smartphone) {
            onCriarLocalmente()
        }
    )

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

        LargeFloatingActionButton(
            onClick = { onExpandidoChange(!expandido) }
        ) {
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
//  CARD TURMA
// ─────────────────────────────────────────────────────────

private data class AtalhoTurma(val label: String, val icon: ImageVector, val onClick: () -> Unit)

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

package com.ap.pautaa.main.ui.alunos

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.*

// ─────────────────────────────────────────────────────────────────────────────
//  TELA
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun AlunosScreen(
    turmaId: Long,
    alunoHelper: AlunoHelper,
    onTotalChange: (Int) -> Unit = {},
    onImportPhoto: ((List<Pair<String, String>>) -> Unit) -> Unit,
    onTopBarActionsChange: (AlunosTopBarActions) -> Unit = {},
    onVerCodigoAluno: (Aluno) -> Unit = {},
    onImprimirAluno: (Aluno) -> Unit = {},
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val collator = remember { Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY } }

    var alunos by remember { mutableStateOf<List<Aluno>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var nomeClasse by remember { mutableStateOf("") }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingAluno by remember { mutableStateOf<Aluno?>(null) }
    var deletingAluno by remember { mutableStateOf<Aluno?>(null) }

    fun reload() {
        val lista = alunoHelper.getAlunosByDisciplina(turmaId)
            .sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }
        alunos = lista
        onTotalChange(lista.size)
    }

    LaunchedEffect(turmaId) {
        reload()
        withContext(Dispatchers.IO) {
            val turmaDao = AppDatabase.getDatabase(context).turmaDao()
            val turma = turmaDao.getTurmaById(turmaId)
            nomeClasse = turma?.classe ?: ""
        }
    }

    val filteredAlunos = remember(alunos, searchQuery) {
        if (searchQuery.isBlank()) alunos
        else alunos.filter { it.nome.contains(searchQuery, ignoreCase = true) }
    }

    LaunchedEffect(searchQuery) {
        onTopBarActionsChange(
            AlunosTopBarActions(
                ativo = true,
                searchQuery = searchQuery,
                mostrarBuscaEPdf = true,
                onSearchChange = { searchQuery = it }
            )
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                ExtendedFloatingActionButton(
                    onClick = {
                        onImportPhoto { nomes -> massAddAlunos(alunoHelper, turmaId, nomeClasse, nomes) { reload() } }
                    },
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor   = MaterialTheme.colorScheme.onTertiaryContainer,
                    icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                    text = { Text("Importar foto") }
                )
                Spacer(Modifier.height(12.dp))
                LargeFloatingActionButton(
                    onClick = { showAddDialog = true }
                ) { Icon(Icons.Default.Add, contentDescription = "Adicionar aluno") }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ListaAlunosContent(
                alunos           = filteredAlunos,
                onEditAluno      = { editingAluno = it },
                onDeleteAluno    = { deletingAluno = it },
                onVerCodigoAluno = onVerCodigoAluno,
                onImprimirAluno  = onImprimirAluno
            )
            AnimatedVisibility(
                visible  = filteredAlunos.isEmpty(),
                enter    = fadeIn(tween(300)),
                exit     = fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                EmptyState(isSearching = searchQuery.isNotBlank())
            }
        }
    }

    // ── Diálogos ─────────────────────────────────────────────────────────────
    if (showAddDialog) {
        AlunoFormDialog(
            title     = "Adicionar Aluno",
            initial   = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { nome, genero, idade ->
                alunoHelper.addAluno(Aluno(id = 0, nome = nome, genero = genero, idade = idade, disciplinaId = turmaId))
                reload()
                showAddDialog = false
            }
        )
    }

    editingAluno?.let { aluno ->
        AlunoFormDialog(
            title     = "Editar Aluno",
            initial   = aluno,
            onDismiss = { editingAluno = null },
            onConfirm = { nome, genero, idade ->
                alunoHelper.updateAluno(aluno.copy(nome = nome, genero = genero, idade = idade))
                reload()
                editingAluno = null
            }
        )
    }

    deletingAluno?.let { aluno ->
        AlertDialog(
            onDismissRequest = { deletingAluno = null },
            icon  = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Excluir aluno") },
            text  = { Text("Deseja realmente excluir ${aluno.nome}?") },
            confirmButton = {
                TextButton(onClick = {
                    alunoHelper.deleteAluno(aluno.id)
                    reload()
                    deletingAluno = null
                }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingAluno = null }) { Text("Cancelar") }
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  DIÁLOGO DE ADICIONAR / EDITAR
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun AlunoFormDialog(
    title: String,
    initial: Aluno?,
    onDismiss: () -> Unit,
    onConfirm: (nome: String, genero: String, idade: Int) -> Unit
) {
    var nome by remember { mutableStateOf(initial?.nome ?: "") }
    var genero by remember { mutableStateOf(initial?.genero ?: "H") }
    var idadeText by remember { mutableStateOf(initial?.idade?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it },
                    label = { Text("Nome") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = idadeText,
                    onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) idadeText = it },
                    label = { Text("Idade") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Género", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GenderPill("Masculino", genero == "H") { genero = "H" }
                    GenderPill("Feminino",  genero == "M") { genero = "M" }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = nome.isNotBlank() && idadeText.isNotBlank(),
                onClick  = { onConfirm(nome.trim(), genero, idadeText.toIntOrNull() ?: 0) }
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun GenderPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        tween(200), label = "genderPillBg"
    )
    val fg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(200), label = "genderPillFg"
    )
    Surface(shape = RoundedCornerShape(50), color = bg, modifier = Modifier.clickable { onClick() }) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  IMPORTAÇÃO EM MASSA (botão "Importar foto")
// ─────────────────────────────────────────────────────────────────────────────

private fun massAddAlunos(
    alunoHelper: AlunoHelper,
    turmaId: Long,
    nomeClasse: String,
    nomes: List<Pair<String, String>>,
    onDone: () -> Unit
) {
    val numClasse = Regex("\\d+").find(nomeClasse)?.value?.toIntOrNull() ?: 0
    fun gerarIdade(classe: Int): Int = when (classe) {
        in 1..2  -> (6..8).random()
        in 3..5  -> (9..11).random()
        in 6..7  -> (12..14).random()
        in 8..12 -> (15..19).random()
        else     -> (10..14).random()
    }
    val existentes   = alunoHelper.getAlunosByDisciplina(turmaId).map { it.nome.trim().lowercase() }.toSet()
    val jaAdicionados = mutableSetOf<String>()
    nomes.forEach { (nomeRaw, genero) ->
        val nome  = nomeRaw.trim()
        val lower = nome.lowercase()
        if (lower.isNotEmpty() && lower !in existentes && lower !in jaAdicionados) {
            jaAdicionados += lower
            alunoHelper.addAluno(Aluno(id = 0, nome = nome, idade = gerarIdade(numClasse), genero = genero, disciplinaId = turmaId))
        }
    }
    onDone()
}

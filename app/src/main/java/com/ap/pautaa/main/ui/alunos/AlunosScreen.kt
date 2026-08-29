package com.ap.pautaa.main.ui.alunos

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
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

    // Estado da lista, elevado para cá para os FABs reagirem ao scroll:
    // encolhem (ExtendedFAB vira só ícone) e escondem enquanto o utilizador
    // rola a lista para baixo, voltando a aparecer ao rolar para cima ou ao
    // chegar ao topo.
    val listState = rememberLazyListState()
    var previousIndex by remember { mutableStateOf(0) }
    var previousOffset by remember { mutableStateOf(0) }
    val fabsVisiveis by remember {
        derivedStateOf {
            if (previousIndex != listState.firstVisibleItemIndex) {
                previousIndex > listState.firstVisibleItemIndex
            } else {
                previousOffset >= listState.firstVisibleItemScrollOffset
            }.also {
                previousIndex = listState.firstVisibleItemIndex
                previousOffset = listState.firstVisibleItemScrollOffset
            }
        }
    }
    // Enquanto há qualquer scroll em curso, o ExtendedFAB já encolhe para
    // ícone (reação imediata); só depois, se a direção for para baixo, os
    // dois FABs somem de vez (fabsVisiveis).
    val fabExpandido by remember { derivedStateOf { !listState.isScrollInProgress } }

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
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            AnimatedVisibility(
                visible = fabsVisiveis,
                enter = fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 2 },
                exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 }
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            onImportPhoto { nomes -> massAddAlunos(alunoHelper, turmaId, nomeClasse, nomes) { reload() } }
                        },
                        expanded = fabExpandido,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor   = MaterialTheme.colorScheme.onTertiaryContainer,
                        icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                        text = { Text("Importar foto") }
                    )
                    Spacer(Modifier.height(12.dp))
                    // FAB padrão do Material 3 (56dp) — o tamanho recomendado
                    // para a maioria dos casos; o LargeFloatingActionButton
                    // (96dp) é indicado só para telas grandes/tablets.
                    FloatingActionButton(
                        onClick = { showAddDialog = true }
                    ) { Icon(Icons.Default.Add, contentDescription = "Adicionar aluno") }
                }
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
                onImprimirAluno  = onImprimirAluno,
                listState        = listState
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
            onConfirm = { nome, genero, idade, temDef, tipoDef, ehOrfao, tipoOrfao ->
                alunoHelper.addAluno(
                    Aluno(
                        id = 0, nome = nome, genero = genero, idade = idade, disciplinaId = turmaId,
                        temDeficiencia = temDef, tipoDeficiencia = tipoDef,
                        ehOrfao = ehOrfao, tipoOrfao = tipoOrfao
                    )
                )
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
            onConfirm = { nome, genero, idade, temDef, tipoDef, ehOrfao, tipoOrfao ->
                alunoHelper.updateAluno(
                    aluno.copy(
                        nome = nome, genero = genero, idade = idade,
                        temDeficiencia = temDef, tipoDeficiencia = tipoDef,
                        ehOrfao = ehOrfao, tipoOrfao = tipoOrfao
                    )
                )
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

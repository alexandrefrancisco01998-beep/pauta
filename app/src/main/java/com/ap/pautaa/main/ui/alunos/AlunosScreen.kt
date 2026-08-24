package com.ap.pautaa.main.ui.alunos

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.*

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
    // Sem AppTheme aqui: esta tela já é chamada dentro do AppTheme(darkTheme =
    // temaEscuro, accentColor = perfilCorTema) definido em App.kt. Reaninhar
    // AppTheme() sem argumentos reiniciava darkTheme para isSystemInDarkTheme()
    // (ignorando o modo escuro/claro escolhido pelo utilizador) e accentColor
    // para null — daí o container voltar ao esquema claro em modo escuro.
    AlunosScreenContent(
        turmaId = turmaId,
        alunoHelper = alunoHelper,
        onTotalChange = onTotalChange,
        onImportPhoto = onImportPhoto,
        onTopBarActionsChange = onTopBarActionsChange,
        onVerCodigoAluno = onVerCodigoAluno,
        onImprimirAluno = onImprimirAluno,
        onFinish = onFinish
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlunosScreenContent(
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
    var pendingPdfAction by remember { mutableStateOf<((Uri) -> Unit)?>(null) }
    
    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { pendingPdfAction?.invoke(it) }
        pendingPdfAction = null
    }

    fun requestPdf(fileName: String, action: (Uri) -> Unit) {
        pendingPdfAction = action
        pdfLauncher.launch(fileName)
    }

    val collator = remember { Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY } }

    var alunos by remember { mutableStateOf<List<Aluno>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var currentScreen by remember { mutableStateOf(AlunoScreen.LISTA) }
    var modoExportacao by remember { mutableStateOf(false) }
    var pilhasVisiveis by remember { mutableStateOf(false) }
    var filtroGenero by remember { mutableStateOf(FiltroExportacao.TODOS) }
    var nomeTurma by remember { mutableStateOf("") }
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
            nomeTurma  = turma?.nome ?: ""
            nomeClasse = turma?.classe ?: ""
        }
    }

    val filteredAlunos = remember(alunos, searchQuery, filtroGenero) {
        val porGenero = when (filtroGenero) {
            FiltroExportacao.TODOS      -> alunos
            FiltroExportacao.MASCULINO  -> alunos.filter { it.genero == "H" }
            FiltroExportacao.FEMININO   -> alunos.filter { it.genero != "H" }
        }
        if (searchQuery.isBlank()) porGenero
        else porGenero.filter { it.nome.contains(searchQuery, ignoreCase = true) }
    }

    // ── Estatísticas derivadas ──────────────────────────────────────────
    val totalHomens   = alunos.count { it.genero == "H" }
    val totalMulheres = alunos.count { it.genero != "H" }
    val idadesMap = remember(alunos) {
        val map = (5..60).associateWith { 0 }.toMutableMap()
        alunos.forEach { if (it.idade in 5..60) map[it.idade] = (map[it.idade] ?: 0) + 1 }
        map
    }
    val idadesGeneroMap = remember(alunos) {
        val h = (5..60).associateWith { 0 }.toMutableMap()
        val m = (5..60).associateWith { 0 }.toMutableMap()
        alunos.forEach {
            if (it.idade in 5..60) {
                if (it.genero == "H") h[it.idade] = (h[it.idade] ?: 0) + 1
                else                  m[it.idade] = (m[it.idade] ?: 0) + 1
            }
        }
        h to m
    }
    val orfaosHomens   = remember(alunos) { alunos.filter { it.ehOrfao && it.genero == "H" }.sortedBy { it.numero } }
    val orfaosMulheres = remember(alunos) { alunos.filter { it.ehOrfao && it.genero != "H" }.sortedBy { it.numero } }
    val comDeficiencia = remember(alunos) { alunos.filter { it.temDeficiencia }.sortedBy { it.numero } }

    fun exportarRelatorioCompleto() {
        val fileName = "relatorio_completo_${nomeClasse}_${timestamp()}.pdf"
        requestPdf(fileName) { uri ->
            exportarRelatorioCompletoPdf(
                context, uri, nomeClasse, nomeTurma,
                alunos, totalHomens, totalMulheres, alunos.size,
                idadesMap, idadesGeneroMap,
                orfaosHomens, orfaosMulheres,
                comDeficiencia
            )
        }
    }

    val screenTitle = when (currentScreen) {
        AlunoScreen.LISTA         -> null
        AlunoScreen.ESTATISTICAS  -> "Estatísticas"
        AlunoScreen.ORFAOS        -> "Alunos Órfãos"
        AlunoScreen.DEFICIENCIA   -> "Necessidades Especiais"
    }

    // ── Publica estado para a AppTopBar fixa ────────
    LaunchedEffect(searchQuery, modoExportacao, pilhasVisiveis, currentScreen) {
        onTopBarActionsChange(
            AlunosTopBarActions(
                ativo = true,
                titulo = screenTitle,
                searchQuery = searchQuery,
                modoExportacao = modoExportacao,
                pilhasVisiveis = pilhasVisiveis,
                mostrarBuscaEPdf = currentScreen == AlunoScreen.LISTA,
                onSearchChange = { searchQuery = it },
                onToggleExportacao = { modoExportacao = !modoExportacao },
                onTogglePilulas = { pilhasVisiveis = !pilhasVisiveis },
                onVoltarSubTela = if (currentScreen != AlunoScreen.LISTA) {
                    { currentScreen = AlunoScreen.LISTA }
                } else null
            )
        )
    }
    
    BackHandler(enabled = modoExportacao || currentScreen != AlunoScreen.LISTA) {
        when {
            modoExportacao -> modoExportacao = false
            currentScreen != AlunoScreen.LISTA -> currentScreen = AlunoScreen.LISTA
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            AnimatedVisibility(
                visible = currentScreen == AlunoScreen.LISTA && !modoExportacao,
                enter   = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                exit    = scaleOut() + fadeOut()
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            onImportPhoto { nomes -> handleMassAdd(alunoHelper, turmaId, nomeClasse, nomes) { reload() } }
                        },
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor   = MaterialTheme.colorScheme.onTertiaryContainer,
                        icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                        text = { Text("Importar foto") }
                    )
                    Spacer(Modifier.height(12.dp))
                    LargeFloatingActionButton(
                        onClick = { showAddDialog = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor   = MaterialTheme.colorScheme.onPrimary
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
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    val enterDir = if (forward) 1 else -1
                    (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it * enterDir } + fadeIn(tween(320)))
                        .togetherWith(
                            slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it * enterDir } + fadeOut(tween(220))
                        )
                },
                label = "screenTransition"
            ) { screen ->
                when (screen) {
                    AlunoScreen.LISTA -> ListaAlunosContent(
                        alunos            = filteredAlunos,
                        modoExportacao    = modoExportacao,
                        pilhasVisiveis    = pilhasVisiveis,
                        filtroGenero      = filtroGenero,
                        onFiltroGeneroChange = { filtroGenero = it },
                        onOpenEstatisticas= { currentScreen = AlunoScreen.ESTATISTICAS },
                        onOpenOrfaos      = { currentScreen = AlunoScreen.ORFAOS },
                        onOpenDeficiencia = { currentScreen = AlunoScreen.DEFICIENCIA },
                        onEditAluno       = { editingAluno = it },
                        onDeleteAluno     = { deletingAluno = it },
                        onVerCodigoAluno  = onVerCodigoAluno,
                        onImprimirAluno   = onImprimirAluno,
                        onExport          = { filtro ->
                            val fileName = nomeExportacao(nomeClasse, nomeTurma, filtro)
                            requestPdf(fileName) { uri ->
                                exportarListaPdf(
                                    context, uri, alunos, nomeClasse, nomeTurma, filtro
                                )
                            }
                            modoExportacao = false
                        }
                    )
                    AlunoScreen.ESTATISTICAS -> EstatisticasContent(
                        totalHomens        = totalHomens,
                        totalMulheres      = totalMulheres,
                        totalAlunos        = alunos.size,
                        idadesMap          = idadesMap,
                        idadesGeneroMap    = idadesGeneroMap,
                        onExportPdf        = { exportarRelatorioCompleto() }
                    )
                    AlunoScreen.ORFAOS -> OrfaosContent(
                        orfaosHomens   = orfaosHomens,
                        orfaosMulheres = orfaosMulheres,
                        onExportPdf    = { exportarRelatorioCompleto() }
                    )
                    AlunoScreen.DEFICIENCIA -> DeficienciaContent(
                        alunos      = comDeficiencia,
                        onExportPdf = { exportarRelatorioCompleto() }
                    )
                }
            }

            AnimatedVisibility(
                visible = currentScreen == AlunoScreen.LISTA && filteredAlunos.isEmpty(),
                enter   = fadeIn(tween(300)),
                exit    = fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                EmptyState(
                    isSearching = searchQuery.isNotBlank(),
                )
            }
        }
    }

    // ── Diálogos ─────────────────────────────────────────────────────────
    if (showAddDialog) {
        AlunoFormDialog(
            title   = "Adicionar Aluno",
            initial = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { nome, genero, idade, temDef, tipoDef, ehOrfao, tipoOrfao ->
                val novoAluno = Aluno(
                    id = 0, nome = nome, genero = genero, idade = idade,
                    disciplinaId = turmaId, temDeficiencia = temDef, tipoDeficiencia = tipoDef,
                    ehOrfao = ehOrfao, tipoOrfao = tipoOrfao
                )
                alunoHelper.addAluno(novoAluno)
                reload()
                showAddDialog = false
            }
        )
    }

    editingAluno?.let { aluno ->
        AlunoFormDialog(
            title   = "Editar Aluno",
            initial = aluno,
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

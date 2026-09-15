package com.ap.pautaa.main.ui.alunos

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.foto.DialogImportarFotoCompose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.util.*

// ─────────────────────────────────────────────────────────────────────────────
//  ESTADOS UI
// ─────────────────────────────────────────────────────────────────────────────

private sealed class CodigoAlunoUiState {
    data object Carregando : CodigoAlunoUiState()
    data class Sucesso(val codigo: String, val alunoNome: String) : CodigoAlunoUiState()
    data class Erro(val mensagem: String) : CodigoAlunoUiState()
}

// ─────────────────────────────────────────────────────────────────────────────
//  TELA PRINCIPAL
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun AlunosScreen(
    turmaId: Long,
    alunoHelper: AlunoHelper,
    onTotalChange: (Int) -> Unit = {},
    onAbrirLogin: () -> Unit = {},
    onAbrirPagamento: () -> Unit = {},
    onTopBarActionsChange: (AlunosTopBarActions) -> Unit = {},
    onImprimirAluno: (Aluno) -> Unit = {},
    onPresenca: (() -> Unit)? = null,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val collator = remember {
        Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY }
    }

    // ── Estado da lista ───────────────────────────────────────────────────────
    var alunos by remember { mutableStateOf<List<Aluno>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var buscaAtiva by remember { mutableStateOf(false) }
    var historicoPesquisas by remember(turmaId) {
        mutableStateOf(AlunosSearchHistory.carregar(context, turmaId))
    }
    var nomeClasse by remember { mutableStateOf("") }
    var nomeTurma by remember { mutableStateOf("") }

    // ── Diálogos ──────────────────────────────────────────────────────────────
    var showAddDialog by remember { mutableStateOf(false) }
    var mostrarImportarFoto by remember { mutableStateOf(false) }
    var editingAluno by remember { mutableStateOf<Aluno?>(null) }
    var deletingAluno by remember { mutableStateOf<Aluno?>(null) }
    var codigoAlunoUiState by remember { mutableStateOf<CodigoAlunoUiState?>(null) }
    // Diálogo de Entrada / Saída
    var alunoEntradaSaida by remember { mutableStateOf<Aluno?>(null) }

    // ── Exportação de PDF ─────────────────────────────────────────────────────
    val coroutineScope = rememberCoroutineScope()
    var exportandoPdf by remember { mutableStateOf(false) }
    var filtroPdfPendente by remember { mutableStateOf<FiltroExportacao?>(null) }

    val criarDocumentoPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val filtro = filtroPdfPendente
        filtroPdfPendente = null
        if (uri == null || filtro == null) {
            exportandoPdf = false
            return@rememberLauncherForActivityResult
        }
        coroutineScope.launch {
            try {
                val alunosFiltrados = withContext(Dispatchers.IO) {
                    filtrarAlunosParaExportacao(alunoHelper.getAlunosByDisciplina(turmaId), filtro)
                }
                if (alunosFiltrados.isEmpty()) {
                    Toast.makeText(context, "Nenhum aluno encontrado com esse filtro", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                withContext(Dispatchers.IO) {
                    val arquivoTemp = File.createTempFile("temp_pdf", ".pdf", context.cacheDir)
                    gerarPdfListaAlunos(arquivoTemp, alunosFiltrados, filtro)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        arquivoTemp.inputStream().use { it.copyTo(out) }
                    }
                    arquivoTemp.delete()
                }
                Toast.makeText(context, "PDF exportado com sucesso", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                exportandoPdf = false
            }
        }
    }

    fun exportarPdf(filtro: FiltroExportacao) {
        exportandoPdf = true
        filtroPdfPendente = filtro
        criarDocumentoPdfLauncher.launch(nomeExportacao(nomeClasse, "", filtro))
    }

    var filtroLista by remember { mutableStateOf(FiltroListaAlunos.TODOS) }

    // ── Código do aluno via Firestore ─────────────────────────────────────────
    suspend fun buscarCodigoAluno(aluno: Aluno) {
        codigoAlunoUiState = CodigoAlunoUiState.Carregando
        try {
            // ANTES: buscava em alunos_codigo (coleção GLOBAL, sem escopo
            // por turma) filtrando por codigoTurma + alunoNumero. Como
            // alunoNumero não é garantidamente único dentro da turma (um
            // aluno duplicado pode ter o mesmo número de outro), a busca
            // podia — em tese — retornar o código de um aluno errado.
            //
            // AGORA: lê o código direto do próprio registro do aluno no
            // banco local (aluno.codigoUnicoAluno), gravado ali no
            // momento do backup (ver AlunoHelper.atualizarCodigoUnico).
            // Não depende de nenhum campo ambíguo, não faz round-trip à
            // nuvem, e funciona offline.
            val alunoAtual = withContext(Dispatchers.IO) {
                AlunoHelper(context).getAlunoById(aluno.id)
            } ?: aluno

            val codigo = alunoAtual.codigoUnicoAluno
            codigoAlunoUiState = if (codigo.isNullOrBlank()) {
                CodigoAlunoUiState.Erro(
                    "Código de ${aluno.nome} ainda não foi gerado.\n\nFaça um backup da turma para gerá-lo."
                )
            } else {
                CodigoAlunoUiState.Sucesso(
                    codigo = codigo,
                    alunoNome = alunoAtual.nome
                )
            }
        } catch (e: Exception) {
            codigoAlunoUiState = CodigoAlunoUiState.Erro("Erro ao buscar código: ${e.message}")
        }
    }

    // ── FAB: expande ao rolar para baixo, encolhe ao rolar para cima ──────────
    val listState = rememberLazyListState()
    var fabExpandido by remember { mutableStateOf(true) }

    LaunchedEffect(listState) {
        var ultimoIndice = 0
        var ultimoOffset = 0
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }
            .distinctUntilChanged()
            .collect { (indice, offset) ->
                val rolouParaBaixo = indice > ultimoIndice ||
                        (indice == ultimoIndice && offset > ultimoOffset)
                fabExpandido = rolouParaBaixo   // expande ↓, encolhe ↑
                ultimoIndice = indice
                ultimoOffset = offset
            }
    }

    // ── Recarregar lista ──────────────────────────────────────────────────────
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
            nomeTurma = turma?.nome ?: ""
        }
    }

    // ── Lista filtrada (busca + filtro de categoria) ───────────────────────────
    val filteredAlunos = remember(alunos, searchQuery, filtroLista) {
        val porBusca = if (searchQuery.isBlank()) alunos
                       else alunos.filter { it.nome.contains(searchQuery, ignoreCase = true) }
        when (filtroLista) {
            FiltroListaAlunos.DEFICIENCIA -> porBusca.filter { it.temDeficiencia }
            FiltroListaAlunos.ORFAOS      -> porBusca.filter { it.ehOrfao }
            FiltroListaAlunos.SAIDAS      -> porBusca.filter { it.statusSaida == "saiu" }
            else                          -> porBusca
        }
    }

    // ── Top bar ───────────────────────────────────────────────────────────────
    LaunchedEffect(searchQuery, exportandoPdf, buscaAtiva, historicoPesquisas, alunos, filtroLista) {
        onTopBarActionsChange(
            AlunosTopBarActions(
                ativo = true,
                total = alunos.count { it.statusSaida != "saiu" },
                orfaos = alunos.count { it.ehOrfao },
                deficientes = alunos.count { it.temDeficiencia },
                saidas = alunos.count { it.statusSaida == "saiu" },
                searchQuery = searchQuery,
                mostrarBuscaEPdf = true,
                buscaAtiva = buscaAtiva,
                onBuscaAtivaChange = { buscaAtiva = it },
                onSearchChange = { searchQuery = it },
                historicoPesquisas = historicoPesquisas,
                onSelecionarHistorico = { termo -> searchQuery = termo },
                onGuardarHistorico = { termo ->
                    historicoPesquisas = AlunosSearchHistory.adicionar(context, turmaId, termo)
                },
                exportando = exportandoPdf,
                onExportarPdf = { filtro -> exportarPdf(filtro) },
                filtroLista = filtroLista,
                onFiltroListaChange = { filtroLista = it }
            )
        )
    }

    // ── Mapa da Turma ─────────────────────────────────────────────────────────
    val mapaTurmaEstado = rememberMapaTurmaState(
        turmaId = turmaId,
        alunoHelper = alunoHelper,
        alunosIniciais = alunos
    )
    var exportandoMapa by remember { mutableStateOf(false) }

    val criarDocumentoMapaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri == null) {
            exportandoMapa = false
            return@rememberLauncherForActivityResult
        }
        coroutineScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    exportarMapaCompleto(
                        context = context,
                        uri = uri,
                        nomeTurma = nomeTurma,
                        nomeClasse = nomeClasse,
                        estado = mapaTurmaEstado
                    )
                }
                Toast.makeText(context, "Mapa exportado com sucesso", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                exportandoMapa = false
            }
        }
    }

    fun baixarMapaCompleto() {
        exportandoMapa = true
        criarDocumentoMapaLauncher.launch(nomeMapaCompletoExportacao(nomeClasse, nomeTurma))
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  SCAFFOLD
    // ─────────────────────────────────────────────────────────────────────────

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            when (filtroLista) {
                FiltroListaAlunos.IDADE -> {
                    // Modo mapa — botão único de exportação
                    ExtendedFloatingActionButton(
                        onClick = { if (!exportandoMapa) baixarMapaCompleto() },
                        icon = {
                            if (exportandoMapa) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            }
                        },
                        text = { Text(if (exportandoMapa) "A gerar..." else "Baixar Mapa Completo") }
                    )
                }
                else -> {
                    // Modo lista — FAB duplo com comportamento de scroll
                    Column(horizontalAlignment = Alignment.End) {
                        ExtendedFloatingActionButton(
                            onClick = { mostrarImportarFoto = true },
                            expanded = fabExpandido,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                            text = { Text("Importar foto") }
                        )
                        Spacer(Modifier.height(12.dp))
                        ExtendedFloatingActionButton(
                            onClick = { showAddDialog = true },
                            expanded = fabExpandido,
                            icon = { Icon(Icons.Default.Add, contentDescription = "Adicionar aluno") },
                            text = { Text("Adicionar") }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (filtroLista == FiltroListaAlunos.IDADE) {
                MapaTurmaConteudo(estado = mapaTurmaEstado)
            } else {
                ListaAlunosContent(
                    alunos = filteredAlunos,
                    onEditAluno = { editingAluno = it },
                    onDeleteAluno = { deletingAluno = it },
                    onVerCodigoAluno = { aluno ->
                        coroutineScope.launch { buscarCodigoAluno(aluno) }
                    },
                    onImprimirAluno = onImprimirAluno,
                    onEditarSituacao = { aluno -> alunoEntradaSaida = aluno },
                    onMarcarPresenca = onPresenca,
                    listState = listState
                )
                AnimatedVisibility(
                    visible = filteredAlunos.isEmpty(),
                    enter = fadeIn(tween(300)),
                    exit = fadeOut(tween(150)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    EmptyState(isSearching = searchQuery.isNotBlank())
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  DIÁLOGOS
    // ─────────────────────────────────────────────────────────────────────────

    if (mostrarImportarFoto) {
        DialogImportarFotoCompose(
            disciplinaId = turmaId,
            onDismiss = { mostrarImportarFoto = false },
            onNomesImportados = { nomes ->
                massAddAlunos(alunoHelper, turmaId, nomeClasse, nomes) { reload() }
            },
            onAbrirLogin = onAbrirLogin,
            onAbrirPagamento = onAbrirPagamento
        )
    }

    if (showAddDialog) {
        AlunoFormDialog(
            title = "Adicionar Aluno",
            initial = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { nome, genero, idade, temDef, tipoDef, ehOrfao, tipoOrfao ->
                alunoHelper.addAluno(
                    Aluno(
                        id = 0,
                        nome = nome,
                        genero = genero,
                        idade = idade,
                        disciplinaId = turmaId,
                        temDeficiencia = temDef,
                        tipoDeficiencia = tipoDef,
                        ehOrfao = ehOrfao,
                        tipoOrfao = tipoOrfao
                    )
                )
                reload()
                showAddDialog = false
            }
        )
    }

    editingAluno?.let { aluno ->
        AlunoFormDialog(
            title = "Editar Aluno",
            initial = aluno,
            onDismiss = { editingAluno = null },
            onConfirm = { nome, genero, idade, temDef, tipoDef, ehOrfao, tipoOrfao ->
                alunoHelper.updateAluno(
                    aluno.copy(
                        nome = nome,
                        genero = genero,
                        idade = idade,
                        temDeficiencia = temDef,
                        tipoDeficiencia = tipoDef,
                        ehOrfao = ehOrfao,
                        tipoOrfao = tipoOrfao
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
            icon = {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Excluir aluno") },
            text = { Text("Deseja realmente excluir ${aluno.nome}?") },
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

    codigoAlunoUiState?.let { estado ->
        DialogoCodigoAluno(
            estado = estado,
            onDismiss = { codigoAlunoUiState = null },
            onCopiar = { codigo -> clipboardManager.setText(AnnotatedString(codigo)) }
        )
    }

    // ── Diálogo Entrada / Saída ───────────────────────────────────────────────
    alunoEntradaSaida?.let { aluno ->
        DialogoEntradaSaida(
            aluno = aluno,
            onDismiss = { alunoEntradaSaida = null },
            onSalvarEntrada = {
                // Entrou transferido: marca entrada tardia, limpa saída
                alunoHelper.updateEntradaTardia(aluno.id, entradaTardia = true)
                reload()
            },
            onSalvarSaida = { motivo ->
                // Saiu com motivo escolhido pelo professor
                alunoHelper.updateStatusSaida(aluno.id, status = "saiu", motivo = motivo.label)
                reload()
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  DIÁLOGO DE CÓDIGO DO ALUNO
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun DialogoCodigoAluno(
    estado: CodigoAlunoUiState,
    onDismiss: () -> Unit,
    onCopiar: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.QrCode, contentDescription = null) },
        title = { Text("Código do Aluno") },
        text = {
            when (estado) {
                is CodigoAlunoUiState.Carregando -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("Buscando código...")
                    }
                }
                is CodigoAlunoUiState.Sucesso -> {
                    Column {
                        Text(estado.alunoNome, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            estado.codigo,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                is CodigoAlunoUiState.Erro -> {
                    Text(estado.mensagem)
                }
            }
        },
        confirmButton = {
            if (estado is CodigoAlunoUiState.Sucesso) {
                TextButton(onClick = { onCopiar(estado.codigo); onDismiss() }) {
                    Text("Copiar e Fechar")
                }
            } else {
                TextButton(onClick = onDismiss) { Text("OK") }
            }
        },
        dismissButton = {
            if (estado is CodigoAlunoUiState.Sucesso) {
                TextButton(onClick = onDismiss) { Text("Fechar") }
            }
        }
    )
}

// ─────────────────────────────────────────────────────────────────────────────
//  IMPORTAÇÃO EM MASSA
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

    val existentes = alunoHelper.getAlunosByDisciplina(turmaId)
        .map { it.nome.trim().lowercase() }
        .toSet()
    val jaAdicionados = mutableSetOf<String>()

    nomes.forEach { (nomeRaw, genero) ->
        val nome = nomeRaw.trim()
        val lower = nome.lowercase()
        if (lower.isNotEmpty() && lower !in existentes && lower !in jaAdicionados) {
            jaAdicionados += lower
            alunoHelper.addAluno(
                Aluno(
                    id = 0,
                    nome = nome,
                    idade = gerarIdade(numClasse),
                    genero = genero,
                    disciplinaId = turmaId
                )
            )
        }
    }
    onDone()
}

package com.ap.pautaa.main.ui.alunos

import android.app.Activity
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face3
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.main.theme.AppTheme
import com.ap.pautaa.foto.DialogImportarFoto
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Chunk
import com.itextpdf.text.Document
import com.itextpdf.text.Element
import com.itextpdf.text.Font
import com.itextpdf.text.FontFactory
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.Phrase
import com.itextpdf.text.Rectangle
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import com.itextpdf.text.pdf.draw.LineSeparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* ════════════════════════════════════════════════════════════════════════
 *  MODELOS DE NAVEGAÇÃO INTERNA
 * ════════════════════════════════════════════════════════════════════════ */

private enum class AlunoScreen { LISTA, ESTATISTICAS, ORFAOS, DEFICIENCIA }
private enum class FiltroExportacao { TODOS, MASCULINO, FEMININO }

/* ════════════════════════════════════════════════════════════════════════
 *  ROOT — gerencia estado, dados e navegação entre "telas" internas
 * ════════════════════════════════════════════════════════════════════════ */

/* ════════════════════════════════════════════════════════════════════════
 *  ESTADO PUBLICADO PARA A TOP BAR EXTERNA (AppTopBar)
 *  A barra interna própria foi removida — busca, exportação em PDF e a
 *  visibilidade das pílulas (Estatísticas/Órfãos/Deficiência) agora são
 *  controladas pela AppTopBar fixa, no mesmo padrão de NotasTopBarActions
 *  e PautaTopBarActions.
 * ════════════════════════════════════════════════════════════════════════ */

data class AlunosTopBarActions(
    val ativo: Boolean = false,
    val titulo: String? = null,
    val searchQuery: String = "",
    val modoExportacao: Boolean = false,
    val pilhasVisiveis: Boolean = false,
    val mostrarBuscaEPdf: Boolean = true,
    val onSearchChange: (String) -> Unit = {},
    val onToggleExportacao: () -> Unit = {},
    val onTogglePilulas: () -> Unit = {},
    val onVoltarSubTela: (() -> Unit)? = null
)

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
    AppTheme {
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
    val context = androidx.compose.ui.platform.LocalContext.current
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

    val filteredAlunos = remember(alunos, searchQuery) {
        if (searchQuery.isBlank()) alunos
        else alunos.filter { it.nome.contains(searchQuery, ignoreCase = true) }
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

    val screenTitle = when (currentScreen) {
        AlunoScreen.LISTA         -> null
        AlunoScreen.ESTATISTICAS  -> "Estatísticas"
        AlunoScreen.ORFAOS        -> "Alunos Órfãos"
        AlunoScreen.DEFICIENCIA   -> "Necessidades Especiais"
    }

    // ── Publica estado para a AppTopBar fixa (busca, PDF, pílulas) ────────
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
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onTopBarActionsChange(AlunosTopBarActions(ativo = false)) }
    }

    // ── Voltar do sistema ────────────────────────────────────────────────
    androidx.activity.compose.BackHandler(enabled = modoExportacao || currentScreen != AlunoScreen.LISTA) {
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
                    SmallFloatingActionButton(
                        onClick = {
                            onImportPhoto { nomes -> handleMassAdd(alunoHelper, turmaId, nomeClasse, nomes) { reload() } }
                        },
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor   = MaterialTheme.colorScheme.onTertiaryContainer
                    ) { Icon(Icons.Default.CameraAlt, contentDescription = "Importar foto") }
                    Spacer(Modifier.height(12.dp))
                    FloatingActionButton(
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
            androidx.compose.animation.AnimatedContent(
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
                        onOpenEstatisticas= { currentScreen = AlunoScreen.ESTATISTICAS },
                        onOpenOrfaos      = { currentScreen = AlunoScreen.ORFAOS },
                        onOpenDeficiencia = { currentScreen = AlunoScreen.DEFICIENCIA },
                        onEditAluno       = { editingAluno = it },
                        onDeleteAluno     = { deletingAluno = it },
                        onVerCodigoAluno  = onVerCodigoAluno,
                        onImprimirAluno   = onImprimirAluno,
                        onExport          = { _ ->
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
                            modoExportacao = false
                        }
                    )
                    AlunoScreen.ESTATISTICAS -> EstatisticasContent(
                        totalHomens        = totalHomens,
                        totalMulheres      = totalMulheres,
                        totalAlunos        = alunos.size,
                        idadesMap          = idadesMap,
                        idadesGeneroMap    = idadesGeneroMap,
                        onExportPdf        = {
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
                    )
                    AlunoScreen.ORFAOS -> OrfaosContent(
                        orfaosHomens   = orfaosHomens,
                        orfaosMulheres = orfaosMulheres,
                        onExportPdf    = {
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
                    )
                    AlunoScreen.DEFICIENCIA -> DeficienciaContent(
                        alunos      = comDeficiencia,
                        onExportPdf = {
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
                    )
                }
            }

            // Empty state animado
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

private fun timestamp(): String =
    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())

private fun nomeExportacao(nomeClasse: String, nomeTurma: String, filtro: FiltroExportacao): String {
    val sufixo = when (filtro) {
        FiltroExportacao.TODOS      -> "todos"
        FiltroExportacao.MASCULINO  -> "masculino"
        FiltroExportacao.FEMININO   -> "feminino"
    }
    return "lista_${nomeClasse}_${sufixo}_${timestamp()}.pdf"
}

private fun handleMassAdd(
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
    val existentes = alunoHelper.getAlunosByDisciplina(turmaId).map { it.nome.trim().lowercase() }.toSet()
    val jaAdicionados = mutableSetOf<String>()
    nomes.forEach { (nomeRaw, genero) ->
        val nome = nomeRaw.trim()
        val lower = nome.lowercase()
        if (lower.isNotEmpty() && lower !in existentes && lower !in jaAdicionados) {
            jaAdicionados += lower
            alunoHelper.addAluno(
                Aluno(
                    id = 0, nome = nome, idade = gerarIdade(numClasse), genero = genero,
                    disciplinaId = turmaId
                )
            )
        }
    }
    onDone()
}

/* ════════════════════════════════════════════════════════════════════════
*  TELA: LISTA DE ALUNOS
* ════════════════════════════════════════════════════════════════════════ */

@Composable
private fun ListaAlunosContent(
    alunos: List<Aluno>,
    modoExportacao: Boolean,
    pilhasVisiveis: Boolean,
    onOpenEstatisticas: () -> Unit,
    onOpenOrfaos: () -> Unit,
    onOpenDeficiencia: () -> Unit,
    onEditAluno: (Aluno) -> Unit,
    onDeleteAluno: (Aluno) -> Unit,
    onVerCodigoAluno: (Aluno) -> Unit,
    onImprimirAluno: (Aluno) -> Unit,
    onExport: (FiltroExportacao) -> Unit
) {
    Column(Modifier.fillMaxSize()) {

        AnimatedVisibility(
            visible = modoExportacao,
            enter = expandVertically(tween(250)) + fadeIn(),
            exit  = shrinkVertically(tween(200)) + fadeOut()
        ) {
            ExportChipsRow(onExport = onExport)
        }

        AnimatedVisibility(
            visible = !modoExportacao && pilhasVisiveis,
            enter = expandVertically(tween(250)) + fadeIn(),
            exit  = shrinkVertically(tween(200)) + fadeOut()
        ) {
            ActionChipsRow(
                onOpenEstatisticas = onOpenEstatisticas,
                onOpenOrfaos       = onOpenOrfaos,
                onOpenDeficiencia  = onOpenDeficiencia
            )
        }

        if (alunos.isNotEmpty()) {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, top = 0.dp, end = 12.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                itemsIndexed(alunos, key = { _, a -> a.id }) { index, aluno ->
                    AlunoCard(
                        aluno       = aluno,
                        index       = index,
                        isFirst     = index == 0,
                        isLast      = index == alunos.lastIndex,
                        onEdit      = { onEditAluno(aluno) },
                        onDelete    = { onDeleteAluno(aluno) },
                        onVerCodigo = { onVerCodigoAluno(aluno) },
                        onImprimir  = { onImprimirAluno(aluno) }
                    )
                }
                item { Spacer(Modifier.height(88.dp)) }
            }
        }
    }
}

@Composable
private fun MiniStatCard(modifier: Modifier = Modifier, label: String, value: String, color: Color, container: Color) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = container
    ) {
        Column(
            Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(label, color = color.copy(alpha = 0.8f), fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
        }
    }
}

@Composable
private fun ActionChipsRow(
    onOpenEstatisticas: () -> Unit,
    onOpenOrfaos: () -> Unit,
    onOpenDeficiencia: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ActionChip(
            label = "Estatísticas",
            icon  = Icons.Default.Cake,
            color = MaterialTheme.colorScheme.primary,
            onClick = onOpenEstatisticas
        )
        ActionChip(
            label = "Órfãos",
            icon  = Icons.Default.FamilyRestroom,
            color = MaterialTheme.colorScheme.tertiary,
            onClick = onOpenOrfaos
        )
        ActionChip(
            label = "Deficiência",
            icon  = Icons.Default.AccessibilityNew,
            color = MaterialTheme.colorScheme.secondary,
            onClick = onOpenDeficiencia
        )
    }
}

@Composable
private fun ActionChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(100), label = "chipScale")

    Surface(
        modifier = Modifier
            .scale(scale)
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ExportChipsRow(onExport: (FiltroExportacao) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ExportPill("Todos", MaterialTheme.colorScheme.primary) { onExport(FiltroExportacao.TODOS) }
        ExportPill("Homens", MaterialTheme.colorScheme.secondary) { onExport(FiltroExportacao.MASCULINO) }
        ExportPill("Mulheres", MaterialTheme.colorScheme.error) { onExport(FiltroExportacao.FEMININO) }
    }
}

@Composable
private fun ExportPill(label: String, color: Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(100), label = "pillScale")

    Surface(
        modifier = Modifier
            .scale(scale)
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = color, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun AlunoCard(
    aluno: Aluno,
    index: Int,
    isFirst: Boolean,
    isLast: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onVerCodigo: () -> Unit,
    onImprimir: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val statusColor = when {
        aluno.statusSaida == "saiu" -> MaterialTheme.colorScheme.error
        aluno.temDeficiencia        -> MaterialTheme.colorScheme.tertiary
        aluno.ehOrfao               -> MaterialTheme.colorScheme.secondary
        else                         -> MaterialTheme.colorScheme.primary
    }
    val shape = RoundedCornerShape(
        topStart = if (isFirst) 18.dp else 0.dp,
        topEnd = if (isFirst) 18.dp else 0.dp,
        bottomStart = if (isLast) 18.dp else 0.dp,
        bottomEnd = if (isLast) 18.dp else 0.dp
    )

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (aluno.genero == "H") Icons.Default.Male else Icons.Default.Female,
                        contentDescription = if (aluno.genero == "H") "Homem" else "Mulher",
                        tint = statusColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(Modifier.weight(1f)) {
                    Text(
                        "${index + 1}. ${aluno.nome}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${aluno.idade} anos · ${if (aluno.genero == "H") "M" else "F"}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (aluno.ehOrfao) {
                            Spacer(Modifier.width(6.dp))
                            Badge(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                                Text("Órfão", color = MaterialTheme.colorScheme.onTertiaryContainer, fontSize = 10.sp)
                            }
                        }
                        if (aluno.temDeficiencia) {
                            Spacer(Modifier.width(6.dp))
                            Badge(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                                Text("PCD", color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 10.sp)
                            }
                        }
                    }
                }

                Box {
                    IconButton(onClick = { expanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Mais opções")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Ver código") },
                            leadingIcon = { Icon(Icons.Default.QrCode, contentDescription = null) },
                            onClick = { expanded = false; onVerCodigo() }
                        )
                        DropdownMenuItem(
                            text = { Text("Editar") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = { expanded = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text("Imprimir ficha") },
                            leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                            onClick = { expanded = false; onImprimir() }
                        )
                        DropdownMenuItem(
                            text = { Text("Excluir") },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { expanded = false; onDelete() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(isSearching: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(32.dp)
    ) {
        Icon(
            Icons.Default.Groups,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.outline
        )
        Spacer(Modifier.height(12.dp))
        Text(
            if (isSearching) "Nenhum aluno encontrado" else "Ainda não há alunos nesta turma",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            fontSize = 15.sp
        )
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  TELA: ESTATÍSTICAS (idade / género)
 * ════════════════════════════════════════════════════════════════════════ */

private val ROW_H: Dp = 40.dp
private val LABEL_W: Dp = 92.dp
private val COL_W: Dp = 46.dp

@Composable
private fun EstatisticasContent(
    totalHomens: Int,
    totalMulheres: Int,
    totalAlunos: Int,
    idadesMap: Map<Int, Int>,
    idadesGeneroMap: Pair<Map<Int, Int>, Map<Int, Int>>,
    onExportPdf: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiniStatCard(Modifier.weight(1f), "HOMENS", totalHomens.toString(), MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
            MiniStatCard(Modifier.weight(1f), "MULHERES", totalMulheres.toString(), MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.errorContainer)
            MiniStatCard(Modifier.weight(1f), "TOTAL", totalAlunos.toString(), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 1.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            val idadesComAlunos = remember(idadesMap) { idadesMap.entries.filter { it.value > 0 }.map { it.key }.sorted() }
            if (idadesComAlunos.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Sem dados de idade ainda", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                TabelaIdadesModerna(idadesComAlunos, idadesGeneroMap, totalAlunos)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            ExtendedFloatingActionButton(
                onClick = onExportPdf,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor   = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                text = { Text("Baixar relatório completo") }
            )
        }
    }
}

@Composable
private fun TabelaIdadesModerna(
    idades: List<Int>,
    idadesGeneroMap: Pair<Map<Int, Int>, Map<Int, Int>>,
    totalAlunos: Int
) {
    val (homens, mulheres) = idadesGeneroMap
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val border = MaterialTheme.colorScheme.outlineVariant
    val secondary = MaterialTheme.colorScheme.secondary
    val error = MaterialTheme.colorScheme.error

    Column(
        Modifier
            .verticalScroll(vScroll)
            .horizontalScroll(hScroll)
    ) {
        // Cabeçalho: idades
        Row {
            TabelaCelula("Idade", LABEL_W, ROW_H, primary, onPrimary, negrito = true)
            for (idade in idades) {
                TabelaCelula(
                    if (idade <= 9) "0$idade" else "$idade",
                    COL_W * 2, ROW_H, primary, onPrimary, negrito = true
                )
            }
        }
        // Sub-cabeçalho: H / M
        Row {
            TabelaCelula("Género", LABEL_W, ROW_H * 0.7f, primary.copy(alpha = 0.85f), onPrimary)
            for (idade in idades) {
                TabelaCelula("H", COL_W, ROW_H * 0.7f, primary.copy(alpha = 0.85f), onPrimary, negrito = true)
                TabelaCelula("M", COL_W, ROW_H * 0.7f, primary.copy(alpha = 0.85f), onPrimary, negrito = true)
            }
        }
        // Linha de dados
        Row {
            TabelaCelula("Alunos", LABEL_W, ROW_H, surface, onSurface, negrito = true)
            for (idade in idades) {
                TabelaCelula((homens[idade] ?: 0).toString(), COL_W, ROW_H, surface, secondary)
                TabelaCelula((mulheres[idade] ?: 0).toString(), COL_W, ROW_H, surface, error)
            }
        }
        // Total por idade
        Row {
            TabelaCelula("Total", LABEL_W, ROW_H, primary.copy(alpha = 0.9f), onPrimary, negrito = true)
            for (idade in idades) {
                val soma = (homens[idade] ?: 0) + (mulheres[idade] ?: 0)
                TabelaCelula(soma.toString(), COL_W * 2, ROW_H, primary.copy(alpha = 0.9f), onPrimary, negrito = true)
            }
        }
        // Total geral
        Row {
            TabelaCelula("Total Geral", LABEL_W, ROW_H, primary, onPrimary, negrito = true)
            TabelaCelula(totalAlunos.toString(), COL_W * idades.size * 2, ROW_H, primary, onPrimary, negrito = true)
        }
    }
}

@Composable
private fun TabelaCelula(
    texto: String, largura: Dp, altura: Dp,
    bg: Color, corTexto: Color, negrito: Boolean = false
) {
    Box(
        modifier = Modifier
            .width(largura)
            .height(altura)
            .background(bg)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            texto,
            color = corTexto,
            fontSize = 12.sp,
            fontWeight = if (negrito) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  TELA: ÓRFÃOS
 * ════════════════════════════════════════════════════════════════════════ */

@Composable
private fun OrfaosContent(
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    onExportPdf: () -> Unit
) {
    val total = orfaosHomens.size + orfaosMulheres.size

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiniStatCard(Modifier.weight(1f), "MASCULINO", orfaosHomens.size.toString(), MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
            MiniStatCard(Modifier.weight(1f), "FEMININO", orfaosMulheres.size.toString(), MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.errorContainer)
            MiniStatCard(Modifier.weight(1f), "TOTAL", total.toString(), MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer)
        }

        if (total == 0) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyIconState(Icons.Default.FamilyRestroom, "Nenhum aluno órfão registado")
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (orfaosHomens.isNotEmpty()) {
                    item { SectionLabel("Masculino (${orfaosHomens.size})", MaterialTheme.colorScheme.secondary) }
                    items(orfaosHomens, key = { "H${it.id}" }) { aluno -> OrfaoRow(aluno) }
                }
                if (orfaosMulheres.isNotEmpty()) {
                    item { SectionLabel("Feminino (${orfaosMulheres.size})", MaterialTheme.colorScheme.error) }
                    items(orfaosMulheres, key = { "M${it.id}" }) { aluno -> OrfaoRow(aluno) }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            ExtendedFloatingActionButton(
                onClick = onExportPdf,
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor   = MaterialTheme.colorScheme.onTertiary,
                icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                text = { Text("Baixar relatório completo") }
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String, color: Color) {
    Text(
        text,
        color = color,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
    )
}

@Composable
private fun OrfaoRow(aluno: Aluno) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${aluno.numero}.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(28.dp))
            Column(Modifier.weight(1f)) {
                Text(aluno.nome, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${aluno.idade} anos", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Badge(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                Text(
                    aluno.tipoOrfao.ifEmpty { "N/E" },
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    fontSize = 11.sp
                )
            }
        }
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  TELA: DEFICIÊNCIA
 * ════════════════════════════════════════════════════════════════════════ */

@Composable
private fun DeficienciaContent(
    alunos: List<Aluno>,
    onExportPdf: () -> Unit
) {
    val porTipo = remember(alunos) { alunos.groupBy { it.tipoDeficiencia.ifEmpty { "Não especificado" } } }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            MiniStatCard(
                modifier = Modifier.fillMaxWidth(),
                label = "TOTAL COM NECESSIDADES ESPECIAIS",
                value = alunos.size.toString(),
                color = MaterialTheme.colorScheme.secondary,
                container = MaterialTheme.colorScheme.secondaryContainer
            )
        }

        if (alunos.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyIconState(Icons.Default.AccessibilityNew, "Nenhum aluno com deficiência registado")
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                porTipo.forEach { (tipo, lista) ->
                    item { SectionLabel("$tipo (${lista.size})", MaterialTheme.colorScheme.secondary) }
                    items(lista, key = { it.id }) { aluno -> DeficienciaRow(aluno) }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            ExtendedFloatingActionButton(
                onClick = onExportPdf,
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor   = MaterialTheme.colorScheme.onSecondary,
                icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                text = { Text("Baixar relatório completo") }
            )
        }
    }
}

@Composable
private fun DeficienciaRow(aluno: Aluno) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${aluno.numero}.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(28.dp))
            Column(Modifier.weight(1f)) {
                Text(aluno.nome, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${aluno.idade} anos · ${if (aluno.genero == "H") "Masculino" else "Feminino"}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyIconState(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(10.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  DIÁLOGO: ADICIONAR / EDITAR ALUNO
 * ════════════════════════════════════════════════════════════════════════ */

@Composable
private fun AlunoFormDialog(
    title: String,
    initial: Aluno?,
    onDismiss: () -> Unit,
    onConfirm: (nome: String, genero: String, idade: Int, temDef: Boolean, tipoDef: String, ehOrfao: Boolean, tipoOrfao: String) -> Unit
) {
    var nome by remember { mutableStateOf(initial?.nome ?: "") }
    var genero by remember { mutableStateOf(initial?.genero ?: "H") }
    var idadeText by remember { mutableStateOf(initial?.idade?.toString() ?: "") }
    var temDeficiencia by remember { mutableStateOf(initial?.temDeficiencia ?: false) }
    var tipoDeficiencia by remember { mutableStateOf(initial?.tipoDeficiencia ?: "") }
    var ehOrfao by remember { mutableStateOf(initial?.ehOrfao ?: false) }
    var tipoOrfao by remember { mutableStateOf(initial?.tipoOrfao ?: "") }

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
                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Género", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GenderPill("Masculino", genero == "H") { genero = "H" }
                    GenderPill("Feminino", genero == "M") { genero = "M" }
                }

                ToggleRow("Órfão(ã)", ehOrfao) { ehOrfao = it }
                AnimatedVisibility(visible = ehOrfao) {
                    OutlinedTextField(
                        value = tipoOrfao,
                        onValueChange = { tipoOrfao = it },
                        label = { Text("Órfão de (Pai / Mãe / Ambos)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                ToggleRow("Tem deficiência", temDeficiencia) { temDeficiencia = it }
                AnimatedVisibility(visible = temDeficiencia) {
                    OutlinedTextField(
                        value = tipoDeficiencia,
                        onValueChange = { tipoDeficiencia = it },
                        label = { Text("Tipo de deficiência") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = nome.isNotBlank() && idadeText.isNotBlank(),
                onClick = {
                    onConfirm(
                        nome.trim(), genero, idadeText.toIntOrNull() ?: 0,
                        temDeficiencia, tipoDeficiencia.trim(),
                        ehOrfao, tipoOrfao.trim()
                    )
                }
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
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  GERAÇÃO DE PDF — LISTA (com filtro por género)
 * ════════════════════════════════════════════════════════════════════════ */

private fun exportarListaPdf(
    context: android.content.Context,
    uri: Uri,
    alunos: List<Aluno>,
    nomeClasse: String,
    nomeTurma: String,
    filtro: FiltroExportacao
) {
    try {
        val filtrados = when (filtro) {
            FiltroExportacao.TODOS      -> alunos
            FiltroExportacao.MASCULINO  -> alunos.filter { it.genero == "H" }
            FiltroExportacao.FEMININO   -> alunos.filter { it.genero != "H" }
        }
        val document = Document(PageSize.A4, 36f, 36f, 40f, 36f)
        val out = context.contentResolver.openOutputStream(uri) ?: return
        PdfWriter.getInstance(document, out)
        document.open()

        val primary = BaseColor(0x8E, 0x4D, 0x31)
        val gray    = BaseColor(245, 245, 245)
        val border  = BaseColor(200, 200, 200)

        val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, primary)
        val fSub    = FontFactory.getFont(FontFactory.HELVETICA, 10f, BaseColor.DARK_GRAY)
        val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, BaseColor.WHITE)
        val fCell   = FontFactory.getFont(FontFactory.HELVETICA, 9f, BaseColor.BLACK)

        document.add(Paragraph("Lista de Alunos", fTitulo).apply { spacingAfter = 3f })
        document.add(Paragraph("$nomeClasse — $nomeTurma", fSub).apply { spacingAfter = 12f })

        val table = PdfPTable(4).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(0.6f, 3f, 0.8f, 0.8f))
        }
        listOf("Nº", "Nome", "Idade", "Género").forEach {
            table.addCell(PdfPCell(Phrase(it, fHeader)).apply {
                backgroundColor = primary; horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment = Element.ALIGN_MIDDLE; setPadding(6f)
            })
        }
        filtrados.forEachIndexed { i, aluno ->
            val bg = if (i % 2 == 0) BaseColor.WHITE else gray
            listOf(
                (i + 1).toString(), aluno.nome, aluno.idade.toString(),
                if (aluno.genero == "H") "M" else "F"
            ).forEach { text ->
                table.addCell(PdfPCell(Phrase(text, fCell)).apply {
                    backgroundColor = bg; borderColor = border
                    horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                    setPadding(5f)
                })
            }
        }
        document.add(table)
        document.close()
        out.close()
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  GERAÇÃO DE PDF — RELATÓRIO ÚNICO COMPLETO
 *  (Estatísticas + Órfãos + Deficiência, tudo num único documento/página
 *  lógica contínua, moderno, tabela fiel aos dados)
 * ════════════════════════════════════════════════════════════════════════ */

private fun exportarRelatorioCompletoPdf(
    context: android.content.Context,
    uri: Uri,
    nomeClasse: String,
    nomeTurma: String,
    alunos: List<Aluno>,
    totalHomens: Int,
    totalMulheres: Int,
    totalAlunos: Int,
    idadesMap: Map<Int, Int>,
    idadesGeneroMap: Pair<Map<Int, Int>, Map<Int, Int>>,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    comDeficiencia: List<Aluno>
) {
    try {
        /*
         * Um único documento, uma única página.
         * Fundo branco e cabeçalho institucional, sem páginas adicionais.
         */
        val document = Document(PageSize.A4.rotate(), 18f, 18f, 16f, 16f)
        val out = context.contentResolver.openOutputStream(uri) ?: return
        PdfWriter.getInstance(document, out)

        val primary   = BaseColor(0x8E, 0x4D, 0x31)
        val secondary = BaseColor(0x33, 0x69, 0x40)
        val tertiary  = BaseColor(0x78, 0x5A, 0x0B)
        val border    = BaseColor(225, 225, 225)
        val white     = BaseColor.WHITE
        val black     = BaseColor.BLACK
        val grayText  = BaseColor(90, 90, 90)
        val lightGray = BaseColor(248, 248, 248)

        val fInstitucional = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, black)
        val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14f, primary)
        val fSub = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, grayText)
        val fSecao = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, black)
        val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 6f, white)
        val fCell = FontFactory.getFont(FontFactory.HELVETICA, 5.5f, black)
        val fCellBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 5.5f, black)

        fun cell(
            text: String,
            font: Font = fCell,
            bg: BaseColor = white,
            align: Int = Element.ALIGN_CENTER
        ) = PdfPCell(Phrase(text, font)).apply {
            backgroundColor = bg
            borderColor = border
            horizontalAlignment = align
            verticalAlignment = Element.ALIGN_MIDDLE
            setPadding(2.2f)
        }

        fun header(text: String, color: BaseColor) =
            PdfPCell(Phrase(text, fHeader)).apply {
                backgroundColor = color
                borderColor = color
                horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment = Element.ALIGN_MIDDLE
                setPadding(3f)
            }

        document.open()

        // ── Cabeçalho institucional ───────────────────────────────────────
        val inst = Paragraph().apply {
            alignment = Element.ALIGN_CENTER
            add(Chunk("REPÚBLICA DE MOÇAMBIQUE\n", fInstitucional))
            add(Chunk("DOCUMENTO INSTITUCIONAL DE GESTÃO ESCOLAR\n", fInstitucional))
            add(Chunk("RELATÓRIO DA TURMA", fTitulo))
            spacingAfter = 2f
        }
        document.add(inst)

        document.add(
            Paragraph(
                "$nomeClasse — $nomeTurma   |   Emitido em ${
                    SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "MZ")).format(Date())
                }",
                fSub
            ).apply {
                alignment = Element.ALIGN_CENTER
                spacingAfter = 5f
            }
        )

        // ── Resumo ────────────────────────────────────────────────────────
        val resumo = PdfPTable(4).apply {
            widthPercentage = 100f
            spacingAfter = 4f
        }
        listOf(
            "HOMENS" to totalHomens,
            "MULHERES" to totalMulheres,
            "TOTAL DE ALUNOS" to totalAlunos,
            "NECESSIDADES ESPECIAIS" to comDeficiencia.size
        ).forEach { (label, value) ->
            resumo.addCell(PdfPCell().apply {
                backgroundColor = lightGray
                borderColor = border
                setPadding(4f)
                horizontalAlignment = Element.ALIGN_CENTER
                addElement(
                    Paragraph(
                        value.toString(),
                        FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, primary)
                    ).apply { alignment = Element.ALIGN_CENTER; spacingAfter = 1f }
                )
                addElement(
                    Paragraph(
                        label,
                        FontFactory.getFont(FontFactory.HELVETICA_BOLD, 5.5f, grayText)
                    ).apply { alignment = Element.ALIGN_CENTER }
                )
            })
        }
        document.add(resumo)

        // ── Tabela principal: todos os alunos ─────────────────────────────
        document.add(
            Paragraph("LISTA NOMINAL DOS ALUNOS", fSecao).apply {
                spacingBefore = 1f
                spacingAfter = 2f
            }
        )

        val alunosOrdenados = alunos.sortedBy { it.numero }
        if (alunosOrdenados.isEmpty()) {
            document.add(
                Paragraph("Nenhum aluno registado.", fSub).apply { spacingAfter = 3f }
            )
        } else {
            val colunas = 5
            val lista = PdfPTable(colunas).apply {
                widthPercentage = 100f
                spacingAfter = 4f
                val widths = FloatArray(colunas) { 1f }
                setWidths(widths)
            }
            alunosOrdenados.forEach { aluno ->
                val genero = if (aluno.genero == "H") "M" else "F"
                val linha = "${aluno.numero}. ${aluno.nome}  •  ${aluno.idade} anos  •  $genero"
                lista.addCell(
                    cell(linha, fCell, white, Element.ALIGN_LEFT).apply {
                        setPadding(2f)
                    }
                )
            }
            repeat((colunas - (alunosOrdenados.size % colunas)) % colunas) {
                lista.addCell(cell(""))
            }
            document.add(lista)
        }

        val (homensPorIdade, mulheresPorIdade) = idadesGeneroMap
        val idades = idadesMap.filterValues { it > 0 }.keys.sorted()

        val estat = PdfPTable((idades.size.coerceAtMost(12) * 2) + 4).apply {
            widthPercentage = 100f
            spacingAfter = 4f
        }
        estat.addCell(header("IDADE", primary))
        idades.take(12).forEach { idade -> estat.addCell(header("$idade H", primary)); estat.addCell(header("$idade M", primary)) }
        estat.addCell(header("H", primary))
        estat.addCell(header("M", primary))
        estat.addCell(header("HM", primary))
        estat.addCell(header("ÓRFÃOS", secondary))

        estat.addCell(cell("ALUNOS", fCellBold, lightGray))
        idades.take(12).forEach { idade ->
            estat.addCell(cell((homensPorIdade[idade] ?: 0).toString()))
            estat.addCell(cell((mulheresPorIdade[idade] ?: 0).toString()))
        }
        estat.addCell(cell(totalHomens.toString(), fCellBold, lightGray))
        estat.addCell(cell(totalMulheres.toString(), fCellBold, lightGray))
        estat.addCell(cell(totalAlunos.toString(), fCellBold, lightGray))
        estat.addCell(cell((orfaosHomens.size + orfaosMulheres.size).toString(), fCellBold, lightGray))
        document.add(estat)

        // ── Órfãos ────────────────────────────────────────────────────────
        document.add(
            Paragraph("ALUNOS ÓRFÃOS", fSecao).apply {
                spacingBefore = 1f
                spacingAfter = 2f
            }
        )
        val orfaoResumo = PdfPTable(7).apply {
            widthPercentage = 100f
            spacingAfter = 4f
        }
        listOf(
            "HOMENS" to orfaosHomens.size,
            "MULHERES" to orfaosMulheres.size,
            "TOTAL" to (orfaosHomens.size + orfaosMulheres.size),
            "PAI" to (orfaosHomens + orfaosMulheres).count { it.tipoOrfao == "Pai" },
            "MÃE" to (orfaosHomens + orfaosMulheres).count { it.tipoOrfao == "Mãe" },
            "AMBOS" to (orfaosHomens + orfaosMulheres).count { it.tipoOrfao == "Ambos" },
            "NÃO ESPEC." to (orfaosHomens + orfaosMulheres).count {
                it.tipoOrfao.isBlank() || it.tipoOrfao !in setOf("Pai", "Mãe", "Ambos")
            }
        ).forEach { (label, value) ->
            orfaoResumo.addCell(cell("$label\n$value", fCellBold, white))
        }
        document.add(orfaoResumo)

        // ── Necessidades especiais ────────────────────────────────────────
        document.add(
            Paragraph("NECESSIDADES EDUCATIVAS ESPECIAIS", fSecao).apply {
                spacingBefore = 1f
                spacingAfter = 2f
            }
        )
        if (comDeficiencia.isEmpty()) {
            document.add(
                Paragraph("Nenhum aluno com necessidades educativas especiais registado.", fSub).apply {
                    spacingAfter = 4f
                }
            )
        } else {
            val porTipo = comDeficiencia
                .groupBy { it.tipoDeficiencia.ifEmpty { "Não especificado" } }
                .entries
                .sortedByDescending { it.value.size }

            val def = PdfPTable((porTipo.size.coerceAtMost(8) * 2).coerceAtLeast(2)).apply {
                widthPercentage = 100f
                spacingAfter = 4f
            }
            porTipo.take(8).forEach { (tipo, lista) ->
                def.addCell(cell(tipo, fCellBold, white, Element.ALIGN_LEFT))
                def.addCell(cell(lista.size.toString(), fCellBold, lightGray))
            }
            document.add(def)
        }

        // ── Rodapé institucional ─────────────────────────────────────────
        document.add(
            Chunk(
                LineSeparator(0.5f, 100f, border, Element.ALIGN_CENTER, -1f)
            )
        )
        document.add(
            Paragraph(
                "Documento gerado automaticamente para fins de gestão e acompanhamento escolar.",
                FontFactory.getFont(FontFactory.HELVETICA, 5.5f, grayText)
            ).apply {
                alignment = Element.ALIGN_CENTER
                spacingBefore = 2f
            }
        )

        document.close()
        out.close()
    } catch (e: Exception) {
        e.printStackTrace()
    }
}


@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ap.pautaa.main.ui.pauta

import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.EscolaHelper
import com.ap.pautaa.MTHelper
import com.ap.pautaa.dao.TurmaViewModel
import com.ap.pautaa.repositorio.NotaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * PautaScreen
 *
 * Equivalente em Compose da antiga Activity [Pautas], já adaptado ao NavHost
 * real do projeto (Compose Navigation com rotas `@Serializable`, ver
 * `main/navigation/Routes.kt` e `App.kt`):
 *
 * composable<Pauta> { backStackEntry ->
 *     val pauta: Pauta = backStackEntry.toRoute()
 *     PautaScreen(
 *         turmaId = pauta.turmaId,
 *         onBack  = { navController.popBackStack() }
 *     )
 * }
 *
 * Notas de migração (importante ler):
 * - Os geradores de PDF (A4PdfGenerator, BilhetinhoPdfGenerator, BoletimPdfGenerator,
 *   PautaFrequenciaPdfGenerator, PautaExamesPdfGenerator) foram desacoplados da
 *   classe concreta `Pautas`: agora recebem `ComponentActivity` (não
 *   `AppCompatActivity` — a `MainActivity` deste projeto é `ComponentActivity`)
 *   e `CoroutineScope` em vez de `LifecycleCoroutineScope`. Nenhuma lógica de
 *   geração de PDF foi alterada.
 * - `PautaEditorFragment` deixou de ser um Fragment: agora é
 *   [PautaEditorState] (estado + lógica) + [PautaEditorContent] (UI), ambos
 *   100% Compose, definidos em `PautaEditorScreen.kt`.
 * - `turmaId` chega como `String` (rota `Pauta(val turmaId: String)`) e é
 *   convertido para `Long` aqui dentro, seguindo o mesmo padrão já usado em
 *   `DisciplinasScreen.kt` (`turmaId.toLongOrNull() ?: 0L`).
 * - `nomeTurma`/`classe` já não vêm como parâmetros — a rota só carrega o id.
 *   São obtidos aqui através do `TurmaViewModel` (mesma classe que o
 *   `HomeScreen` usa), filtrando a lista carregada pelo id da turma.
 * - Removi o parâmetro `onAbrirTodosProfessores`: não existe rota equivalente
 *   em `Routes.kt` neste projeto. Se precisares dessa navegação, diz-me para
 *   onde deve apontar e eu adiciono.
 * - Os pares "launcher SAF" + "gerador" têm uma dependência circular,
 *   resolvida com `lateinit var` local (permitido em Kotlin desde 1.2).
 */
/**
 * Ações/título que o editor de pauta em branco expõe para a AppTopBar global
 * (mesmo padrão de `NotasTopBarActions`). Quando `ativo == false`, a
 * AppTopBar mostra o título normal da Pauta ("Pauta de {turma}").
 */
data class PautaTopBarActions(
    val ativo: Boolean = false,
    val titulo: String = "",
    val nomeTurma: String = "",
    val onGerarPdf: () -> Unit = {},
    val onResetar: () -> Unit = {},
    val onFechar: () -> Unit = {}
)

@Composable
fun PautaScreen(
    turmaId: String,
    onBack: () -> Unit,
    onTopBarActionsChange: (PautaTopBarActions) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
        ?: error("PautaScreen precisa de um host ComponentActivity")
    val coroutineScope: CoroutineScope = activity.lifecycle.coroutineScope

    // Converte turmaId (String da nav) para Long — mesmo padrão de DisciplinasScreen.kt
    val turmaIdLong = turmaId.toLongOrNull() ?: 0L

    // ==================== TURMA (nome/classe) via TurmaViewModel ====================
    val turmaViewModel: TurmaViewModel = viewModel(factory = TurmaViewModel.Factory(context))
    val turmaUiState by turmaViewModel.uiState.collectAsState()
    val turmaAtual = remember(turmaUiState.turmas, turmaIdLong) {
        turmaUiState.turmas.firstOrNull { it.id == turmaIdLong }
    }
    val nomeTurma = turmaAtual?.nome ?: "Turma"
    val classeNumer = turmaAtual?.classe ?: ""

    // ==================== HELPERS / REPOSITÓRIOS ====================
    val alunoHelper = remember { AlunoHelper(activity) }
    val disciplinaHelper = remember { DisciplinaHelper(activity) }
    val mtHelper = remember { MTHelper(activity) }
    val notaRepository = remember { NotaRepository(activity) }
    val escolaHelper = remember { EscolaHelper(activity) }
    val nomeEscola = remember { escolaHelper.getNomeEscola() ?: "ESCOLA PRIMÁRIA COMPLETA" }

    // ==================== ESTADO DE UI ====================
    var editorVisivel by remember { mutableStateOf(false) }
    var tituloToolbar by remember { mutableStateOf("Pauta") }
    var dadosPautaBranco by remember { mutableStateOf<PautaBrancoPdfGenerator.DadosPauta?>(null) }

    fun erroTurmaNaoEncontrada() =
        Toast.makeText(context, "Id da turma não encontrado", Toast.LENGTH_SHORT).show()

    // ==================== GERADOR: A4 ====================
    lateinit var a4PdfGenerator: A4PdfGenerator
    val a4Launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { a4PdfGenerator.gerarNoUri(it) } }
    a4PdfGenerator = remember(turmaIdLong) {
        A4PdfGenerator(
            activity = activity,
            lifecycleScope = coroutineScope,
            turmaId = turmaIdLong,
            nomeTurma = nomeTurma,
            classeNumer = classeNumer,
            nomeEscola = nomeEscola,
            alunoHelper = alunoHelper,
            disciplinaHelper = disciplinaHelper,
            mtHelper = mtHelper,
            notaRepository = notaRepository,
            onLaunchA3 = { fileName -> a4Launcher.launch(fileName) }
        )
    }

    // ==================== GERADOR: Pauta com frequência ====================
    lateinit var pautaFrequenciaPdfGenerator: PautaFrequenciaPdfGenerator
    val pautaFrequenciaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { pautaFrequenciaPdfGenerator.gerarNoUri(it) } }
    pautaFrequenciaPdfGenerator = remember(turmaIdLong) {
        PautaFrequenciaPdfGenerator(
            activity = activity,
            lifecycleScope = coroutineScope,
            turmaId = turmaIdLong,
            nomeTurma = nomeTurma,
            nomeEscola = nomeEscola,
            alunoHelper = alunoHelper,
            disciplinaHelper = disciplinaHelper,
            mtHelper = mtHelper,
            notaRepository = notaRepository,
            onLaunchPauta = { fileName -> pautaFrequenciaLauncher.launch(fileName) }
        )
    }

    // ==================== GERADOR: Pauta de exames ====================
    lateinit var pautaExamesPdfGenerator: PautaExamesPdfGenerator
    val pautaExamesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { pautaExamesPdfGenerator.gerarNoUri(it) } }
    pautaExamesPdfGenerator = remember(turmaIdLong) {
        PautaExamesPdfGenerator(
            activity = activity,
            lifecycleScope = coroutineScope,
            turmaId = turmaIdLong,
            nomeTurma = nomeTurma,
            classeNumer = classeNumer,
            nomeEscola = nomeEscola,
            alunoHelper = alunoHelper,
            disciplinaHelper = disciplinaHelper,
            mtHelper = mtHelper,
            notaRepository = notaRepository,
            onLaunchPautaExames = { fileName -> pautaExamesLauncher.launch(fileName) }
        )
    }

    // ==================== GERADOR: Boletim ====================
    lateinit var boletimPdfGenerator: BoletimPdfGenerator
    val boletimLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { boletimPdfGenerator.gerarNoUri(it) } }
    boletimPdfGenerator = remember(turmaIdLong) {
        BoletimPdfGenerator(
            activity = activity,
            lifecycleScope = coroutineScope,
            turmaId = turmaIdLong,
            classeNumer = classeNumer,
            nomeEscola = nomeEscola,
            alunoHelper = alunoHelper,
            disciplinaHelper = disciplinaHelper,
            mtHelper = mtHelper,
            notaRepository = notaRepository,
            onLaunchBoletim = { fileName -> boletimLauncher.launch(fileName) }
        )
    }

    // ==================== GERADOR: Pauta em branco (usado pelo editor) ====================
    lateinit var pautaBrancoPdfGenerator: PautaBrancoPdfGenerator
    val brancosPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        uri?.let { destino ->
            val dados = dadosPautaBranco
            if (dados == null) {
                Toast.makeText(context, "Nenhum dado de pauta disponível", Toast.LENGTH_SHORT).show()
                return@let
            }
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(destino)?.use { out ->
                            pautaBrancoPdfGenerator.gerarNoStream(out, dados)
                        }
                    }
                    Toast.makeText(context, "PDF ${dados.formato} gerado com sucesso", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    pautaBrancoPdfGenerator = remember(turmaIdLong) {
        PautaBrancoPdfGenerator(
            activity = activity,
            nomeEscola = nomeEscola,
            onLaunchBranco = { fileName -> brancosPdfLauncher.launch(fileName) }
        )
    }

    // ==================== ESTADO: Editor de pauta em branco (Compose puro) ====================
    val pautaEditorState = remember(turmaIdLong) {
        PautaEditorState(
            nomeEscolaInicial = nomeEscola,
            onGerarPdf = { dados, fileName ->
                dadosPautaBranco = dados
                brancosPdfLauncher.launch(fileName)
            }
        )
    }

    // ==================== GERADORES: 9 bilhetinhos ====================
    lateinit var bilhetinho1: BilhetinhoPdfGenerator
    lateinit var bilhetinho2: BilhetinhoPdfGenerator
    lateinit var bilhetinho3: BilhetinhoPdfGenerator
    lateinit var bilhetinho4: BilhetinhoPdfGenerator
    lateinit var bilhetinho5: BilhetinhoPdfGenerator
    lateinit var bilhetinho6: BilhetinhoPdfGenerator
    lateinit var bilhetinho7: BilhetinhoPdfGenerator
    lateinit var bilhetinho8: BilhetinhoPdfGenerator
    lateinit var bilhetinho9: BilhetinhoPdfGenerator

    val launcher1 = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> uri?.let { bilhetinho1.gerarNoUri(it) } }
    val launcher2 = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> uri?.let { bilhetinho2.gerarNoUri(it) } }
    val launcher3 = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> uri?.let { bilhetinho3.gerarNoUri(it) } }
    val launcher4 = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> uri?.let { bilhetinho4.gerarNoUri(it) } }
    val launcher5 = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> uri?.let { bilhetinho5.gerarNoUri(it) } }
    val launcher6 = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> uri?.let { bilhetinho6.gerarNoUri(it) } }
    val launcher7 = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> uri?.let { bilhetinho7.gerarNoUri(it) } }
    val launcher8 = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> uri?.let { bilhetinho8.gerarNoUri(it) } }
    val launcher9 = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> uri?.let { bilhetinho9.gerarNoUri(it) } }

    fun criarBilhetinho(
        estilo: BilhetinhoPdfGenerator.TipoEstilo,
        launcher: (String) -> Unit
    ) = BilhetinhoPdfGenerator(
        activity = activity,
        lifecycleScope = coroutineScope,
        turmaId = turmaIdLong,
        nomeTurma = nomeTurma,
        classeNumer = classeNumer,
        alunoHelper = alunoHelper,
        disciplinaHelper = disciplinaHelper,
        mtHelper = mtHelper,
        onLaunchCreatePdf = launcher,
        estiloFixo = estilo
    )

    bilhetinho1 = remember(turmaIdLong) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO1_VERDE) { launcher1.launch(it) } }
    bilhetinho2 = remember(turmaIdLong) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO2_CINZA) { launcher2.launch(it) } }
    bilhetinho3 = remember(turmaIdLong) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO3_FITA) { launcher3.launch(it) } }
    bilhetinho4 = remember(turmaIdLong) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO4_AZUL) { launcher4.launch(it) } }
    bilhetinho5 = remember(turmaIdLong) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO5_ETIQUETA) { launcher5.launch(it) } }
    bilhetinho6 = remember(turmaIdLong) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO6_BEGE) { launcher6.launch(it) } }
    bilhetinho7 = remember(turmaIdLong) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO7_ROXO) { launcher7.launch(it) } }
    bilhetinho8 = remember(turmaIdLong) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO8_LARANJA) { launcher8.launch(it) } }
    bilhetinho9 = remember(turmaIdLong) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO9_ESCURO) { launcher9.launch(it) } }

    // ==================== BACK HANDLING (substitui onBackPressed) ====================
    BackHandler(enabled = editorVisivel) {
        editorVisivel = false
        tituloToolbar = "Pauta"
    }
    BackHandler(enabled = !editorVisivel) {
        onBack()
    }

    // ==================== TOPBAR: reporta título/ações para a AppTopBar global ====================
    // Sem Scaffold/TopAppBar próprio aqui — a barra é só a AppTopBar (App.kt/TopBar.kt),
    // evitando o cabeçalho duplicado. Quando o editor está aberto, expomos os botões de
    // download/resetar/fechar; caso contrário a AppTopBar volta a mostrar "Pauta de {turma}".
    LaunchedEffect(editorVisivel, nomeTurma) {
        onTopBarActionsChange(
            PautaTopBarActions(
                ativo = editorVisivel,
                titulo = "Editar pauta em branco",
                nomeTurma = nomeTurma,
                onGerarPdf = { pautaEditorState.gerarPDF(context) },
                onResetar = { pautaEditorState.resetar(context) },
                onFechar = {
                    editorVisivel = false
                    tituloToolbar = "Pauta"
                }
            )
        )
    }
    DisposableEffect(Unit) {
        onDispose { onTopBarActionsChange(PautaTopBarActions()) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (editorVisivel) {
            // Editor 100% Compose (PautaEditorState + PautaEditorContent) — sem Fragment, sem XML.
            PautaEditorContent(state = pautaEditorState, modifier = Modifier.fillMaxSize())
        } else {
            PautaConteudoPrincipal(
                    nomeTurma = nomeTurma,
                    onGerarA4 = {
                        if (turmaIdLong != 0L) a4PdfGenerator.iniciar() else erroTurmaNaoEncontrada()
                    },
                    onGerarPautaFrequencia = {
                        if (turmaIdLong != 0L) pautaFrequenciaPdfGenerator.iniciar() else erroTurmaNaoEncontrada()
                    },
                    onGerarPautaExames = {
                        if (turmaIdLong != 0L) pautaExamesPdfGenerator.iniciarDialogo() else erroTurmaNaoEncontrada()
                    },
                    onAbrirPautaEmBranco = {
                        editorVisivel = true
                        tituloToolbar = "Editar pauta em branco"
                    },
                    onGerarBoletim = {
                        if (turmaIdLong != 0L) boletimPdfGenerator.iniciar() else erroTurmaNaoEncontrada()
                    },
                    bilhetinhos = listOf(
                        "Resultados" to bilhetinho1,
                        "Aprovados" to bilhetinho2,
                        "Reprovados" to bilhetinho3,
                        "Exame" to bilhetinho4,
                        "Notas Parciais" to bilhetinho5,
                        "Frequência" to bilhetinho6,
                        "Final de Ano" to bilhetinho7,
                        "Média" to bilhetinho8,
                        "Personalizado" to bilhetinho9
                    ),
                    onGerarBilhetinho = { gerador ->
                        if (turmaIdLong != 0L) gerador.iniciar() else erroTurmaNaoEncontrada()
                    }
                )
            }
        }
}

@Composable
private fun PautaConteudoPrincipal(
    nomeTurma: String,
    onGerarA4: () -> Unit,
    onGerarPautaFrequencia: () -> Unit,
    onGerarPautaExames: () -> Unit,
    onAbrirPautaEmBranco: () -> Unit,
    onGerarBoletim: () -> Unit,
    bilhetinhos: List<Pair<String, BilhetinhoPdfGenerator>>,
    onGerarBilhetinho: (BilhetinhoPdfGenerator) -> Unit
) {
    val opcoesPrincipais = listOf(
        "Gerar pauta A4" to onGerarA4,
        "Pauta com frequência" to onGerarPautaFrequencia,
        "Pauta de exames" to onGerarPautaExames,
        "Pauta em branco" to onAbrirPautaEmBranco,
        "Boletim" to onGerarBoletim
    )

    Column(modifier = Modifier.fillMaxSize()) {
        // ---------- Grid em branco, 2 colunas, estilo Google Drive ----------
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(opcoesPrincipais) { (titulo, onClick) ->
                PautaOpcaoCardGrid(titulo = titulo, onClick = onClick)
            }
        }

        Text(
            text = "Bilhetinhos",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 8.dp)
        )

        // ---------- Bilhetinhos: scroll horizontal, capa com título + download ----------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            bilhetinhos.forEachIndexed { index, (nome, gerador) ->
                BilhetinhoCard(
                    titulo = nome,
                    corDestaque = coresBilhetinho[index % coresBilhetinho.size],
                    onClickAbrir = { onGerarBilhetinho(gerador) },
                    onClickDownload = { onGerarBilhetinho(gerador) }
                )
            }
        }
    }
}

/** Card do grid principal (vazio/em branco, sem cor de fundo — só contorno). */
@Composable
private fun PautaOpcaoCardGrid(titulo: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = titulo,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

/** Paleta de destaque das capas dos bilhetinhos (mesma família Capulana do app). */
private val coresBilhetinho = listOf(
    Color(0xFFB9375D), // vinho
    Color(0xFF3A506B), // azul petróleo
    Color(0xFFD8A47F), // terracota claro
    Color(0xFF1B998B), // verde-água
    Color(0xFF6B4226), // castanho
    Color(0xFF4A4E69), // roxo acinzentado
    Color(0xFFE09F3E), // âmbar
    Color(0xFF386641), // verde escuro
    Color(0xFF5C4742)  // marrom escuro
)

/** Card de bilhetinho no carrossel horizontal: imagem/cor ao centro, título por cima, download no canto. */
@Composable
private fun BilhetinhoCard(
    titulo: String,
    corDestaque: Color,
    onClickAbrir: () -> Unit,
    onClickDownload: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(140.dp)
            .height(180.dp)
            .clickable(onClick = onClickAbrir),
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(corDestaque.copy(alpha = 0.85f), corDestaque)
                    )
                )
        ) {
            // Título por cima, centralizado no topo
            Text(
                text = titulo,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 10.dp, vertical = 12.dp)
            )

            // Ícone de download no lugar dos "três pontinhos"
            IconButton(
                onClick = onClickDownload,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.25f))
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = "Baixar $titulo",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

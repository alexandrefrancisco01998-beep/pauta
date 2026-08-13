package com.ap.pautaa.pauta

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.fragment.compose.AndroidFragment
import androidx.fragment.compose.rememberFragmentState
import androidx.lifecycle.coroutineScope
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.EscolaHelper
import com.ap.pautaa.MTHelper
import com.ap.pautaa.repositorio.NotaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * PautaScreen
 *
 * Equivalente em Compose da antiga Activity [Pautas], para ser usado dentro
 * de um NavHost (Compose Navigation), por exemplo:
 *
 * composable(
 *     route = "pauta/{turmaId}/{turmaNome}/{turmaClasse}",
 *     arguments = listOf(
 *         navArgument("turmaId") { type = NavType.LongType },
 *         navArgument("turmaNome") { type = NavType.StringType },
 *         navArgument("turmaClasse") { type = NavType.StringType }
 *     )
 * ) { backStackEntry ->
 *     PautaScreen(
 *         turmaId     = backStackEntry.arguments?.getLong("turmaId") ?: -1L,
 *         nomeTurma   = backStackEntry.arguments?.getString("turmaNome") ?: "Turma",
 *         classeNumer = backStackEntry.arguments?.getString("turmaClasse") ?: "Turma",
 *         onBack      = { navController.popBackStack() },
 *         onAbrirTodosProfessores = { navController.navigate("todos_professores") }
 *     )
 * }
 *
 * Notas de migração (importante ler):
 * - Os geradores de PDF (A4PdfGenerator, BilhetinhoPdfGenerator, BoletimPdfGenerator,
 *   PautaFrequenciaPdfGenerator, PautaExamesPdfGenerator) foram desacoplados da
 *   classe concreta `Pautas`: agora recebem `AppCompatActivity` em vez de `Pautas`,
 *   e `CoroutineScope` em vez de `LifecycleCoroutineScope` — para poderem ser
 *   usados a partir de qualquer host, incluindo uma única Activity com Compose
 *   Navigation. Nenhuma lógica de geração de PDF foi alterada.
 * - `PautaEditorFragment` continua a ser um `Fragment` (usa view binding com XML
 *   próprio, chips/steppers complexos). Foi embutido aqui via `AndroidFragment`
 *   (dependência `androidx.fragment:fragment-compose`). Se quiseres, num passo
 *   seguinte dá para converter esse Fragment para Compose puro também.
 * - `TopProfessoresLoader` não veio incluído no zip enviado, por isso a secção
 *   "top professores" ficou como um cartão simples que navega para a lista
 *   completa. Se me enviares essa classe, integro os avatares tal como no
 *   original (ou converto-a para Compose).
 * - Os pares "launcher SAF" + "gerador" têm uma dependência circular (o
 *   launcher precisa do gerador para tratar o Uri devolvido, e o gerador
 *   precisa do launcher para poder disparar o picker). Isso é resolvido aqui
 *   com `lateinit var` local, permitido em Kotlin desde 1.2 — o launcher é
 *   declarado primeiro, e o gerador é atribuído a seguir; a inicialização
 *   fica garantida antes de qualquer clique do utilizador.
 */
@Composable
fun PautaScreen(
    turmaId: Long,
    nomeTurma: String,
    classeNumer: String,
    onBack: () -> Unit,
    onAbrirTodosProfessores: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? AppCompatActivity
        ?: error("PautaScreen precisa de um host AppCompatActivity")
    val coroutineScope: CoroutineScope = (activity as FragmentActivity).lifecycle.coroutineScope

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
    val fragmentState = rememberFragmentState()
    var dadosPautaBranco by remember { mutableStateOf<PautaBrancoPdfGenerator.DadosPauta?>(null) }
    var editorFragmentRef by remember { mutableStateOf<PautaEditorFragment?>(null) }

    fun erroTurmaNaoEncontrada() =
        Toast.makeText(context, "Id da turma não encontrado", Toast.LENGTH_SHORT).show()

    // ==================== GERADOR: A4 ====================
    lateinit var a4PdfGenerator: A4PdfGenerator
    val a4Launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { a4PdfGenerator.gerarNoUri(it) } }
    a4PdfGenerator = remember(turmaId) {
        A4PdfGenerator(
            activity = activity,
            lifecycleScope = coroutineScope,
            turmaId = turmaId,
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
    pautaFrequenciaPdfGenerator = remember(turmaId) {
        PautaFrequenciaPdfGenerator(
            activity = activity,
            lifecycleScope = coroutineScope,
            turmaId = turmaId,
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
    pautaExamesPdfGenerator = remember(turmaId) {
        PautaExamesPdfGenerator(
            activity = activity,
            lifecycleScope = coroutineScope,
            turmaId = turmaId,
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
    boletimPdfGenerator = remember(turmaId) {
        BoletimPdfGenerator(
            activity = activity,
            lifecycleScope = coroutineScope,
            turmaId = turmaId,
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
    pautaBrancoPdfGenerator = remember(turmaId) {
        PautaBrancoPdfGenerator(
            activity = activity,
            nomeEscola = nomeEscola,
            onLaunchBranco = { fileName -> brancosPdfLauncher.launch(fileName) }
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
        turmaId = turmaId,
        nomeTurma = nomeTurma,
        classeNumer = classeNumer,
        alunoHelper = alunoHelper,
        disciplinaHelper = disciplinaHelper,
        mtHelper = mtHelper,
        onLaunchCreatePdf = launcher,
        estiloFixo = estilo
    )

    bilhetinho1 = remember(turmaId) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO1_VERDE) { launcher1.launch(it) } }
    bilhetinho2 = remember(turmaId) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO2_CINZA) { launcher2.launch(it) } }
    bilhetinho3 = remember(turmaId) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO3_FITA) { launcher3.launch(it) } }
    bilhetinho4 = remember(turmaId) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO4_AZUL) { launcher4.launch(it) } }
    bilhetinho5 = remember(turmaId) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO5_ETIQUETA) { launcher5.launch(it) } }
    bilhetinho6 = remember(turmaId) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO6_BEGE) { launcher6.launch(it) } }
    bilhetinho7 = remember(turmaId) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO7_ROXO) { launcher7.launch(it) } }
    bilhetinho8 = remember(turmaId) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO8_LARANJA) { launcher8.launch(it) } }
    bilhetinho9 = remember(turmaId) { criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO9_ESCURO) { launcher9.launch(it) } }

    // ==================== BACK HANDLING (substitui onBackPressed) ====================
    BackHandler(enabled = editorVisivel) {
        editorVisivel = false
        tituloToolbar = "Pauta"
    }
    BackHandler(enabled = !editorVisivel) {
        onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tituloToolbar) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (editorVisivel) {
                            editorVisivel = false
                            tituloToolbar = "Pauta"
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (editorVisivel) {
                        IconButton(onClick = { editorFragmentRef?.gerarPDF() }) {
                            Icon(Icons.Default.Download, contentDescription = "Baixar PDF")
                        }
                        IconButton(onClick = { editorFragmentRef?.resetar() }) {
                            Icon(Icons.Default.Close, contentDescription = "Resetar")
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            if (editorVisivel) {
                // PautaEditorFragment continua Fragment (view binding + layout próprio complexo).
                AndroidFragment<PautaEditorFragment>(
                    fragmentState = fragmentState,
                    modifier = Modifier.fillMaxSize()
                ) { fragment ->
                    fragment.onGerarPdf = { dados, fileName ->
                        dadosPautaBranco = dados
                        brancosPdfLauncher.launch(fileName)
                    }
                    editorFragmentRef = fragment
                }
            } else {
                PautaConteudoPrincipal(
                    onAbrirTodosProfessores = onAbrirTodosProfessores,
                    onGerarA4 = {
                        if (turmaId != -1L) a4PdfGenerator.iniciar() else erroTurmaNaoEncontrada()
                    },
                    onGerarPautaFrequencia = {
                        if (turmaId != -1L) pautaFrequenciaPdfGenerator.iniciar() else erroTurmaNaoEncontrada()
                    },
                    onGerarPautaExames = {
                        if (turmaId != -1L) pautaExamesPdfGenerator.iniciarDialogo() else erroTurmaNaoEncontrada()
                    },
                    onAbrirPautaEmBranco = {
                        editorVisivel = true
                        tituloToolbar = "Editar pauta em branco"
                    },
                    onGerarBoletim = {
                        if (turmaId != -1L) boletimPdfGenerator.iniciar() else erroTurmaNaoEncontrada()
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
                        if (turmaId != -1L) gerador.iniciar() else erroTurmaNaoEncontrada()
                    }
                )
            }
        }
    }
}

@Composable
private fun PautaConteudoPrincipal(
    onAbrirTodosProfessores: () -> Unit,
    onGerarA4: () -> Unit,
    onGerarPautaFrequencia: () -> Unit,
    onGerarPautaExames: () -> Unit,
    onAbrirPautaEmBranco: () -> Unit,
    onGerarBoletim: () -> Unit,
    bilhetinhos: List<Pair<String, BilhetinhoPdfGenerator>>,
    onGerarBilhetinho: (BilhetinhoPdfGenerator) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { PautaOpcaoCard(titulo = "Gerar pauta A4", onClick = onGerarA4) }
        item { PautaOpcaoCard(titulo = "Pauta com frequência", onClick = onGerarPautaFrequencia) }
        item { PautaOpcaoCard(titulo = "Pauta de exames", onClick = onGerarPautaExames) }
        item { PautaOpcaoCard(titulo = "Pauta em branco", onClick = onAbrirPautaEmBranco) }
        item { PautaOpcaoCard(titulo = "Boletim", onClick = onGerarBoletim) }
        item {
            Text(
                text = "Bilhetinhos",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        items(bilhetinhos) { (nome, gerador) ->
            PautaOpcaoCard(titulo = nome, onClick = { onGerarBilhetinho(gerador) })
        }
        item {
            // Ponte para a secção "top professores" (TopProfessoresLoader não veio no zip).
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onAbrirTodosProfessores)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ver todos os professores")
                }
            }
        }
    }
}

@Composable
private fun PautaOpcaoCard(titulo: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = titulo, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

package com.ap.pautaa.main.ui.pauta

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.CachePolicy
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.EscolaHelper
import com.ap.pautaa.MTHelper
import com.ap.pautaa.R
import com.ap.pautaa.dao.TurmaViewModel
import com.ap.pautaa.repositorio.NotaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PautaTopBarActions(
    val ativo: Boolean = false,
    val titulo: String = "",
    val nomeTurma: String = "",
    val onSalvar: (() -> Unit)? = null,
    val onGerarPdf: () -> Unit = {},
    val onResetar: () -> Unit = {},
    val onFechar: () -> Unit = {}
)

@Composable
fun PautaScreen(
    turmaId: String,
    onBack: () -> Unit,
    onAbrirLancarExames: ((turmaId: String) -> Unit)? = null,
    onTopBarActionsChange: (PautaTopBarActions) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
        ?: error("PautaScreen precisa de um host ComponentActivity")
    val coroutineScope: CoroutineScope = activity.lifecycle.coroutineScope

    val turmaIdLong = turmaId.toLongOrNull() ?: 0L

    val turmaViewModel: TurmaViewModel = viewModel(factory = TurmaViewModel.Factory(context))
    val turmaUiState by turmaViewModel.uiState.collectAsState()
    val turmaAtual = remember(turmaUiState.turmas, turmaIdLong) {
        turmaUiState.turmas.firstOrNull { it.id == turmaIdLong }
    }
    val nomeTurma = turmaAtual?.nome ?: stringResource(R.string.turma)
    val classeNumer = turmaAtual?.classe ?: ""

    val alunoHelper = remember { AlunoHelper(activity) }
    val disciplinaHelper = remember { DisciplinaHelper(activity) }
    val mtHelper = remember { MTHelper(activity) }
    val notaRepository = remember { NotaRepository(activity) }
    val escolaHelper = remember { EscolaHelper(activity) }
    val nomeEscola = remember { escolaHelper.getNomeEscola() ?: "ESCOLA PRIMÁRIA COMPLETA" }

    var editorVisivel by remember { mutableStateOf(false) }
    var tituloToolbar by remember { mutableStateOf("Pauta") }
    var dadosPautaBranco by remember { mutableStateOf<PautaBrancoPdfGenerator.DadosPauta?>(null) }

    val errTurmaNaoEncontrada = stringResource(R.string.id_da_turma_nao_encontrado)
    fun erroTurmaNaoEncontrada() =
        Toast.makeText(context, errTurmaNaoEncontrada, Toast.LENGTH_SHORT).show()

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

    lateinit var pautaBrancoPdfGenerator: PautaBrancoPdfGenerator
    val errNenhumDadoPauta = stringResource(R.string.nenhum_dado_de_pauta_disponivel)
    val brancosPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        uri?.let { destino ->
            val dados = dadosPautaBranco
            if (dados == null) {
                Toast.makeText(context, errNenhumDadoPauta, Toast.LENGTH_SHORT).show()
                return@let
            }
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(destino)?.use { out ->
                            pautaBrancoPdfGenerator.gerarNoStream(out, dados)
                        }
                    }
                    Toast.makeText(context, context.getString(R.string.pdf_gerado_com_sucesso_2), Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(context, context.getString(R.string.erro_ao_gerar_pdf, e.message ?: ""), Toast.LENGTH_LONG).show()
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

    val pautaEditorState = remember(turmaIdLong) {
        PautaEditorState(
            nomeEscolaInicial = nomeEscola,
            onGerarPdf = { dados, fileName ->
                dadosPautaBranco = dados
                brancosPdfLauncher.launch(fileName)
            }
        )
    }

    var geradorBilhetinhoAtual by remember { mutableStateOf<BilhetinhoPdfGenerator?>(null) }
    val bilhetinhoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { geradorBilhetinhoAtual?.gerarNoUri(it) }
    }

    fun criarBilhetinho(estilo: BilhetinhoPdfGenerator.TipoEstilo) = BilhetinhoPdfGenerator(
        activity = activity,
        lifecycleScope = coroutineScope,
        turmaId = turmaIdLong,
        nomeTurma = nomeTurma,
        classeNumer = classeNumer,
        alunoHelper = alunoHelper,
        disciplinaHelper = disciplinaHelper,
        mtHelper = mtHelper,
        onLaunchCreatePdf = { fileName ->
            bilhetinhoLauncher.launch(fileName)
        },
        estiloFixo = estilo
    )

    val bilhetinhos = remember(turmaIdLong, nomeTurma, classeNumer) {
        listOf(
            "Rosa" to criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO1_VERDE),
            "Profissional" to criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO2_CINZA),
            "Ouro" to criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO3_FITA),
            "Azul" to criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO4_AZUL),
            "cinza" to criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO5_ETIQUETA),
            "Moderno" to criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO6_BEGE),
            "Futurista" to criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO7_ROXO),
            "Laranja" to criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO8_LARANJA),
            "Vermelho" to criarBilhetinho(BilhetinhoPdfGenerator.TipoEstilo.ESTILO9_ESCURO)
        )
    }

    var configuracaoVisivel by remember { mutableStateOf(false) }
    var tituloPautaConfigurar by remember { mutableStateOf("") }
    var subTelaConfigAtual by remember { mutableStateOf(SubTelaConfiguracao.PRINCIPAL) }

    var triggerSalvarConfig by remember { mutableIntStateOf(0) }

    val txtTituloPautaTopBar = stringResource(R.string.titulo_pauta_topbar)
    val txtEditarPautaEmBranco = stringResource(R.string.editar_pauta_em_branco)
    val txtDefinicoesPauta = stringResource(R.string.definicoes_da_pauta_titulo)
    val txtParametrosNotas = stringResource(R.string.cfg_subtela_parametros)
    val txtFormatacaoPapel = stringResource(R.string.cfg_subtela_formatacao)

    BackHandler(enabled = configuracaoVisivel) {
        if (subTelaConfigAtual != SubTelaConfiguracao.PRINCIPAL) {
            subTelaConfigAtual = SubTelaConfiguracao.PRINCIPAL
        } else {
            triggerSalvarConfig = 0
            configuracaoVisivel = false
        }
    }
    BackHandler(enabled = editorVisivel && !configuracaoVisivel) {
        editorVisivel = false
        tituloToolbar = txtTituloPautaTopBar
    }
    BackHandler(enabled = !editorVisivel && !configuracaoVisivel) {
        onBack()
    }

    LaunchedEffect(editorVisivel, configuracaoVisivel, subTelaConfigAtual, nomeTurma, tituloPautaConfigurar) {
        if (configuracaoVisivel) {
            val tituloHeader = when (subTelaConfigAtual) {
                SubTelaConfiguracao.PRINCIPAL -> txtDefinicoesPauta
                SubTelaConfiguracao.PARAMETROS_NOTAS -> txtParametrosNotas
                SubTelaConfiguracao.FORMATACAO_WORD_FOLHA -> txtFormatacaoPapel
            }
            onTopBarActionsChange(
                PautaTopBarActions(
                    ativo = true,
                    titulo = tituloHeader,
                    nomeTurma = nomeTurma,
                    onSalvar = { triggerSalvarConfig++ },
                    onFechar = {
                        if (subTelaConfigAtual != SubTelaConfiguracao.PRINCIPAL) {
                            subTelaConfigAtual = SubTelaConfiguracao.PRINCIPAL
                        } else {
                            triggerSalvarConfig = 0
                            configuracaoVisivel = false
                        }
                    }
                )
            )
        } else if (editorVisivel) {
            onTopBarActionsChange(
                PautaTopBarActions(
                    ativo = true,
                    titulo = txtEditarPautaEmBranco,
                    nomeTurma = nomeTurma,
                    onGerarPdf = { pautaEditorState.gerarPDF(context) },
                    onResetar = { pautaEditorState.resetar(context) },
                    onFechar = {
                        editorVisivel = false
                        tituloToolbar = txtTituloPautaTopBar
                    }
                )
            )
        } else {
            onTopBarActionsChange(PautaTopBarActions(nomeTurma = nomeTurma))
        }
    }
    DisposableEffect(Unit) {
        onDispose { onTopBarActionsChange(PautaTopBarActions()) }
    }

    val disciplinasTurma = remember(turmaIdLong) {
        disciplinaHelper.getDisciplinasByTurma(turmaIdLong).map { it.nome }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (configuracaoVisivel) {
            val tipoConfig = when {
                tituloPautaConfigurar.contains("Frequência", ignoreCase = true) -> TipoPautaConfiguracao.PAUTA_FREQUENCIA
                tituloPautaConfigurar.contains("Exames", ignoreCase = true) -> TipoPautaConfiguracao.PAUTA_EXAMES
                else -> TipoPautaConfiguracao.PAUTA_A4
            }
            PautaConfiguracaoScreen(
                tituloPauta = tituloPautaConfigurar,
                tipoPauta = tipoConfig,
                classeNumer = classeNumer,
                disciplinasTurma = disciplinasTurma,
                triggerSalvar = triggerSalvarConfig,
                onBack = {
                    triggerSalvarConfig = 0
                    configuracaoVisivel = false
                },
                onSubTelaChange = { subTelaConfigAtual = it },
                onGuardar = { _ ->
                    triggerSalvarConfig = 0
                    configuracaoVisivel = false
                }
            )
        } else if (editorVisivel) {
            PautaEditorContent(state = pautaEditorState, modifier = Modifier.fillMaxSize())
        } else {
            PautaConteudoPrincipal(
                turmaId = turmaIdLong,
                nomeTurma = nomeTurma,
                classeNumer = classeNumer,
                onAbrirLancarExames = if (onAbrirLancarExames != null) { { onAbrirLancarExames(turmaId) } } else null,
                onGerarA4 = {
                    if (turmaIdLong != 0L) {
                        val config = PautaSettingsPrefs.carregarConfiguracao(context, classeNumer)
                        a4PdfGenerator.iniciar(config)
                    } else erroTurmaNaoEncontrada()
                },
                onAbrirConfiguracaoA4 = {
                    tituloPautaConfigurar = context.getString(R.string.pauta_a4)
                    triggerSalvarConfig = 0
                    configuracaoVisivel = true
                },
                onGerarPautaFrequencia = {
                    if (turmaIdLong != 0L) {
                        val config = PautaSettingsPrefs.carregarConfiguracao(context, classeNumer)
                        pautaFrequenciaPdfGenerator.iniciar(config)
                    } else erroTurmaNaoEncontrada()
                },
                onAbrirConfiguracaoFrequencia = {
                    tituloPautaConfigurar = context.getString(R.string.pauta_com_frequencia)
                    triggerSalvarConfig = 0
                    configuracaoVisivel = true
                },
                onGerarPautaExames = {
                    if (turmaIdLong != 0L) {
                        val config = PautaSettingsPrefs.carregarConfiguracao(context, classeNumer)
                        pautaExamesPdfGenerator.iniciar(config)
                    } else erroTurmaNaoEncontrada()
                },
                onAbrirConfiguracaoExames = {
                    tituloPautaConfigurar = context.getString(R.string.pauta_de_exames)
                    triggerSalvarConfig = 0
                    configuracaoVisivel = true
                },
                onAbrirPautaEmBranco = {
                    editorVisivel = true
                    tituloToolbar = txtEditarPautaEmBranco
                },
                onGerarBoletim = {
                    if (turmaIdLong != 0L) boletimPdfGenerator.iniciar() else erroTurmaNaoEncontrada()
                },
                bilhetinhos = bilhetinhos,
                onGerarBilhetinho = { gerador ->
                    if (turmaIdLong != 0L) {
                        geradorBilhetinhoAtual = gerador
                        gerador.iniciar()
                    } else erroTurmaNaoEncontrada()
                }
            )
        }
    }
}

private data class ItemPauta(
    val chave: String,
    val titulo: String,
    val onClickDownload: () -> Unit,
    val onAbrirConfiguracao: (() -> Unit)? = null,
    val ehEmBranco: Boolean = false
)

private enum class DisposicaoSecao { GRID, HORIZONTAL }

private data class SecaoPauta(
    val titulo: String,
    val itens: List<ItemPauta>,
    val disposicao: DisposicaoSecao = DisposicaoSecao.GRID
)

@Composable
private fun PautaConteudoPrincipal(
    turmaId: Long,
    nomeTurma: String,
    classeNumer: String = "",
    onAbrirLancarExames: (() -> Unit)? = null,
    onGerarA4: () -> Unit,
    onAbrirConfiguracaoA4: () -> Unit,
    onGerarPautaFrequencia: () -> Unit,
    onAbrirConfiguracaoFrequencia: () -> Unit,
    onGerarPautaExames: () -> Unit,
    onAbrirConfiguracaoExames: () -> Unit,
    onAbrirPautaEmBranco: () -> Unit,
    onGerarBoletim: () -> Unit,
    bilhetinhos: List<Pair<String, BilhetinhoPdfGenerator>>,
    onGerarBilhetinho: (BilhetinhoPdfGenerator) -> Unit
) {
    val context = LocalContext.current
    val config = remember(classeNumer) { PautaSettingsPrefs.carregarConfiguracao(context, classeNumer) }

    val txtEmBranco = stringResource(R.string.em_branco)
    val txtPautaA4 = stringResource(R.string.pauta_a4)
    val txtPautaFrequencia = stringResource(R.string.pauta_com_frequencia)
    val txtPautaExames = stringResource(R.string.pauta_de_exames)
    val txtBoletim = stringResource(R.string.boletim)

    val txtMaisUsados = stringResource(R.string.mais_usados)
    val txtPautasExamesSecao = stringResource(R.string.pautas_de_exames)
    val txtBilhetinhos = stringResource(R.string.bilhetinhos)
    val txtMais = stringResource(R.string.mais)

    val itensMaisUsados = remember(onAbrirPautaEmBranco, onGerarA4, onAbrirConfiguracaoA4) {
        listOf(
            ItemPauta(
                chave = "global_branco",
                titulo = txtEmBranco,
                onClickDownload = onAbrirPautaEmBranco,
                onAbrirConfiguracao = null,
                ehEmBranco = true
            ),
            ItemPauta(
                chave = "global_a4",
                titulo = txtPautaA4,
                onClickDownload = onGerarA4,
                onAbrirConfiguracao = onAbrirConfiguracaoA4
            )
        )
    }

    val itensPautasExames = remember(onGerarPautaFrequencia, onAbrirConfiguracaoFrequencia, onGerarPautaExames, onAbrirConfiguracaoExames) {
        listOf(
            ItemPauta(
                chave = "global_frequencia",
                titulo = txtPautaFrequencia,
                onClickDownload = onGerarPautaFrequencia,
                onAbrirConfiguracao = onAbrirConfiguracaoFrequencia
            ),
            ItemPauta(
                chave = "global_exames",
                titulo = txtPautaExames,
                onClickDownload = onGerarPautaExames,
                onAbrirConfiguracao = onAbrirConfiguracaoExames
            )
        )
    }

    val itensBilhetinhos = remember(bilhetinhos, onGerarBilhetinho) {
        bilhetinhos.mapIndexed { index, (nome, gerador) ->
            ItemPauta(
                chave = "global_bilhetinho_$index",
                titulo = nome,
                onClickDownload = { onGerarBilhetinho(gerador) },
                onAbrirConfiguracao = null
            )
        }
    }

    val itensMais = remember(onGerarBoletim) {
        listOf(
            ItemPauta(
                chave = "global_boletim",
                titulo = txtBoletim,
                onClickDownload = onGerarBoletim,
                onAbrirConfiguracao = null
            )
        )
    }

    val secoes = remember(itensMaisUsados, itensPautasExames, itensBilhetinhos, itensMais) {
        listOf(
            SecaoPauta(txtMaisUsados, itensMaisUsados),
            SecaoPauta(txtPautasExamesSecao, itensPautasExames),
            SecaoPauta(txtBilhetinhos, itensBilhetinhos, DisposicaoSecao.HORIZONTAL),
            SecaoPauta(txtMais, itensMais)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (config.turmaTemExames && onAbrirLancarExames != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onAbrirLancarExames() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.btn_lancar_exames),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.cfg_turma_tem_exames_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Button(
                            onClick = onAbrirLancarExames,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Text(stringResource(R.string.btn_lancar_exames))
                        }
                    }
                }
            }
        }

        items(secoes, key = { it.titulo }) { secao ->
            when (secao.disposicao) {
                DisposicaoSecao.GRID -> SecaoPautaGrid(secao)
                DisposicaoSecao.HORIZONTAL -> SecaoPautaHorizontal(secao)
            }
        }
    }
}

@Composable
private fun PautaCardVisualLocal(chaveThumbnail: String, ehEmBranco: Boolean) {
    if (ehEmBranco) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.4f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.comecar_do_zero),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.comecar_do_zero),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        return
    }

    // Cores saturadas e vibrantes para a interface do aplicativo
    val corBarra: Color
    val tagTexto: String
    val icone: ImageVector

    when {
        chaveThumbnail.contains("frequencia") -> {
            corBarra = Color(0xFF0288D1)        // Azul Oceano Saturado
            tagTexto = "FREQUÊNCIA"
            icone = Icons.Default.Analytics
        }
        chaveThumbnail.contains("exames") -> {
            corBarra = Color(0xFF7B1FA2)        // Roxo Nobre Saturado
            tagTexto = "EXAMES"
            icone = Icons.Default.Edit
        }
        chaveThumbnail.contains("a4") -> {
            corBarra = Color(0xFF2E7D32)        // Verde Esmeralda Saturado
            tagTexto = "A4 OFICIAL"
            icone = Icons.Default.ListAlt
        }
        chaveThumbnail.contains("bilhetinho") -> {
            corBarra = Color(0xFFD81B60)        // Rosa Magenta Saturado
            tagTexto = "BILHETINHOS"
            icone = Icons.Default.Description
        }
        chaveThumbnail.contains("boletim") -> {
            corBarra = Color(0xFFE65100)        // Laranja Vibrante Saturado
            tagTexto = "BOLETIM"
            icone = Icons.Default.Description
        }
        else -> {
            corBarra = MaterialTheme.colorScheme.primary
            tagTexto = "PAUTA"
            icone = Icons.Default.Description
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.4f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.5.dp, corBarra.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(corBarra),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp)
                ) {
                    Icon(
                        imageVector = icone,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tagTexto,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 10.sp
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                repeat(4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.22f)
                                .height(7.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(corBarra.copy(alpha = 0.35f))
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.48f)
                                .height(7.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.15f)
                                .height(7.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(corBarra.copy(alpha = 0.6f))
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.15f)
                                .height(7.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(corBarra.copy(alpha = 0.85f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SecaoPautaGrid(secao: SecaoPauta) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TituloSecao(secao.titulo)

        secao.itens.chunked(2).forEach { linha ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                linha.forEach { item ->
                    Box(modifier = Modifier.weight(1f)) {
                        PautaGridCard(
                            titulo = item.titulo,
                            chaveThumbnail = item.chave,
                            ehEmBranco = item.ehEmBranco,
                            onClickDownload = item.onClickDownload,
                            onAbrirConfiguracao = item.onAbrirConfiguracao
                        )
                    }
                }
                if (linha.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SecaoPautaHorizontal(secao: SecaoPauta) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TituloSecao(secao.titulo)

        androidx.compose.foundation.lazy.LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(secao.itens, key = { it.chave }) { item ->
                Box(modifier = Modifier.width(160.dp)) {
                    PautaGridCard(
                        titulo = item.titulo,
                        chaveThumbnail = item.chave,
                        ehEmBranco = item.ehEmBranco,
                        onClickDownload = item.onClickDownload,
                        onAbrirConfiguracao = item.onAbrirConfiguracao
                    )
                }
            }
        }
    }
}

@Composable
private fun TituloSecao(titulo: String) {
    Text(
        text = titulo,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
    Spacer(modifier = Modifier.height(12.dp))
}

@Composable
private fun PautaGridCard(
    titulo: String,
    chaveThumbnail: String,
    ehEmBranco: Boolean = false,
    onClickDownload: () -> Unit,
    onAbrirConfiguracao: (() -> Unit)? = null
) {
    var mostrarMenuOpcoes by remember { mutableStateOf(false) }

    Box {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable {
                    if (ehEmBranco || onAbrirConfiguracao == null) {
                        onClickDownload()
                    } else {
                        mostrarMenuOpcoes = true
                    }
                }
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!ehEmBranco) {
                    if (onAbrirConfiguracao != null) {
                        IconButton(
                            onClick = onAbrirConfiguracao,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Configurações",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = onClickDownload,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = stringResource(R.string.baixar_titulo, titulo),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            PautaCardVisualLocal(chaveThumbnail = chaveThumbnail, ehEmBranco = ehEmBranco)
        }

        DropdownMenu(
            expanded = mostrarMenuOpcoes,
            onDismissRequest = { mostrarMenuOpcoes = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_baixar_pauta)) },
                leadingIcon = {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                },
                onClick = {
                    mostrarMenuOpcoes = false
                    onClickDownload()
                }
            )
            if (onAbrirConfiguracao != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_configurar_pauta)) },
                    leadingIcon = {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                    onClick = {
                        mostrarMenuOpcoes = false
                        onAbrirConfiguracao()
                    }
                )
            }
        }
    }
}
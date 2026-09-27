package com.ap.pautaa.escola.mapas

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await

@Composable
private fun getAbasMapaEscola(): List<String> = listOf(
    stringResource(R.string.estatisticas),
    stringResource(R.string.orfaos),
    stringResource(R.string.deficientes)
)

data class TurmaDadosLocal(
    val turmaId: String,
    val turmaNome: String,
    val classe: String,
    val alunos: List<Aluno>
)

data class MapaEscolaState(
    val escolaNome: String = "",
    val turmas: List<TurmaDadosLocal> = emptyList(),
    val orfaosHomens: List<Aluno> = emptyList(),
    val orfaosMulheres: List<Aluno> = emptyList(),
    val deficientes: List<Aluno> = emptyList()
)

private data class TurmaBasica(
    val id: String,
    val nome: String,
    val classe: String
)

private fun montarEstadoEscola(
    escolaNome: String,
    mapaTurmasAlunos: Map<EstatisticaHelper.TurmaCache, List<Aluno>>
): MapaEscolaState {
    val turmasMapeadas = mapaTurmasAlunos.map { (turmaCache, alunos) ->
        TurmaDadosLocal(
            turmaId  = turmaCache.turmaId,
            turmaNome = turmaCache.nome,
            classe   = turmaCache.classe,
            alunos   = alunos
        )
    }
    val consolidados = turmasMapeadas.flatMap { it.alunos }
    val orfaos = consolidados.filter { it.ehOrfao }
    return MapaEscolaState(
        escolaNome     = escolaNome,
        turmas         = turmasMapeadas,
        orfaosHomens   = orfaos.filter { it.genero.equals("H", true) }.sortedBy { it.nome },
        orfaosMulheres = orfaos.filter { it.genero.equals("M", true) }.sortedBy { it.nome },
        deficientes    = consolidados.filter { it.temDeficiencia }.sortedBy { it.nome }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaEstatisticoScreen(
    escolaId: String,
    onVoltar: () -> Unit,
    onAbrirPagamento: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val firestore = remember { FirebaseFirestore.getInstance() }

    var carregando by remember { mutableStateOf(true) }
    var erroCarregamento by remember { mutableStateOf<String?>(null) }
    var estadoEscola by remember { mutableStateOf(MapaEscolaState()) }
    var tentativa by remember { mutableIntStateOf(0) }
    var mostrarDialogoPro by remember { mutableStateOf(false) }

    val msgSucessoPdf = stringResource(R.string.mapa_exportado_sucesso)
    val msgErroGuardar = stringResource(R.string.erro_guardar_ficheiro)
    val msgErroPdfTemplate = stringResource(R.string.erro_gerar_pdf)
    val msgErroDadosEscola = stringResource(R.string.erro_carregar_dados_escola)
    val msgErroTurmasEscola = stringResource(R.string.erro_carregar_turmas_escola)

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
                val sucesso = withContext(Dispatchers.IO) {
                    exportarMapaEscolaCompleto(context = context, uri = uri, estado = estadoEscola)
                }
                if (sucesso) {
                    Toast.makeText(context, msgSucessoPdf, Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, msgErroGuardar, Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, String.format(msgErroPdfTemplate, e.message ?: ""), Toast.LENGTH_LONG).show()
            } finally {
                exportandoMapa = false
            }
        }
    }

    fun executarBaixarMapa() {
        exportandoMapa = true
        val slug = estadoEscola.escolaNome
            .replace(" ", "_")
            .replace(Regex("[^a-zA-Z0-9_]"), "")
            .take(40)
            .ifBlank { "escola" }
        criarDocumentoMapaLauncher.launch("Mapa_${slug}.pdf")
    }

    fun baixarMapaEscola() {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            Toast.makeText(context, context.getString(R.string.erro_agente), Toast.LENGTH_SHORT).show()
        } else {
            ProStatusChecker.isPro(user.uid) { isPro ->
                if (isPro) {
                    executarBaixarMapa()
                } else {
                    mostrarDialogoPro = true
                }
            }
        }
    }

    DisposableEffect(escolaId, tentativa) {
        val listenersAlunos = mutableListOf<ListenerRegistration>()
        val repository = EstatisticaRepository(EstatisticaHelper(context))
        val efeitoJob   = SupervisorJob()
        val efeitoScope = CoroutineScope(Dispatchers.Main.immediate + efeitoJob)

        carregando = true
        erroCarregamento = null

        efeitoScope.launch {
            val escolaSnap = runCatching {
                firestore.collection("escolas").document(escolaId).get().await()
            }.getOrElse { e ->
                erroCarregamento = e.message ?: msgErroDadosEscola
                carregando = false
                return@launch
            }

            val escolaNome = escolaSnap.getString("nome").orEmpty()
            @Suppress("UNCHECKED_CAST")
            val turmasIds = (escolaSnap.get("turmasIds") as? List<String>).orEmpty().distinct()

            if (turmasIds.isEmpty()) {
                estadoEscola = MapaEscolaState(escolaNome = escolaNome)
                carregando = false
                return@launch
            }

            val turmas = runCatching {
                turmasIds.chunked(30).flatMap { bloco ->
                    firestore.collection("salas")
                        .whereIn(FieldPath.documentId(), bloco)
                        .get().await()
                        .documents.map { doc ->
                            TurmaBasica(
                                id     = doc.id,
                                nome   = doc.getString("nome") ?: "",
                                classe = doc.getString("classe") ?: ""
                            )
                        }
                }
            }.getOrElse { e ->
                erroCarregamento = e.message ?: msgErroTurmasEscola
                carregando = false
                return@launch
            }

            if (turmas.isEmpty()) {
                estadoEscola = MapaEscolaState(escolaNome = escolaNome)
                carregando = false
                return@launch
            }

            turmas.forEach { turma ->
                listenersAlunos.add(
                    repository.escutarTurmaOnline(
                        escolaId      = escolaId,
                        turmaId       = turma.id,
                        nomeTurma     = turma.nome,
                        classe        = turma.classe,
                        externalScope = efeitoScope
                    )
                )
            }

            repository.observarEstatistica(escolaId)
                .onEach { mapaTurmasAlunos ->
                    estadoEscola = montarEstadoEscola(escolaNome, mapaTurmasAlunos)
                    carregando = false
                }
                .launchIn(efeitoScope)

            val cacheInicial = withContext(Dispatchers.IO) { repository.obterEstatistica(escolaId) }
            if (cacheInicial.isNotEmpty()) {
                estadoEscola = montarEstadoEscola(escolaNome, cacheInicial)
                carregando = false
            }
        }

        onDispose {
            listenersAlunos.forEach { it.remove() }
            efeitoJob.cancel()
        }
    }

    val abasMapaEscola = getAbasMapaEscola()
    val pagerState = rememberPagerState(pageCount = { abasMapaEscola.size })

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (!carregando && erroCarregamento == null) {
                ExtendedFloatingActionButton(
                    onClick = { if (!exportandoMapa) baixarMapaEscola() },
                    icon = {
                        if (exportandoMapa) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        }
                    },
                    text = { Text(if (exportandoMapa) stringResource(R.string.a_gerar) else stringResource(R.string.baixar_mapa_completo)) }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                carregando -> CarregandoMapa()
                erroCarregamento != null -> ErroMapa(
                    mensagem          = erroCarregamento.orEmpty(),
                    onTentarNovamente = { tentativa++ },
                    onVoltar          = onVoltar
                )
                else -> Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(
                        selectedTabIndex = pagerState.currentPage,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        abasMapaEscola.forEachIndexed { index, titulo ->
                            Tab(
                                selected = pagerState.currentPage == index,
                                onClick  = { coroutineScope.launch { pagerState.animateScrollToPage(index) } },
                                text     = { Text(titulo) }
                            )
                        }
                    }
                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                        when (page) {
                            0 -> AbaEstatisticasEscola(turmas = estadoEscola.turmas)
                            1 -> AbaOrfaosEscola(turmas = estadoEscola.turmas)
                            2 -> AbaDeficientesEscola(alunos = estadoEscola.deficientes)
                        }
                    }
                }
            }
        }

        if (mostrarDialogoPro) {
            AlertDialog(
                onDismissRequest = { mostrarDialogoPro = false },
                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = { Text(stringResource(R.string.dialogo_pro_titulo)) },
                text = { Text(stringResource(R.string.dialogo_pro_texto)) },
                confirmButton = {
                    Button(onClick = {
                        mostrarDialogoPro = false
                        onAbrirPagamento()
                    }) {
                        Text(stringResource(R.string.btn_obter_pro))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { mostrarDialogoPro = false }) {
                        Text(stringResource(R.string.btn_cancelar))
                    }
                }
            )
        }
    }
}

/* ── TIPOS DE ÓRFÃO ─────────────────────────────────────────────────────── */

private fun tipoOrfaoNormalizado(aluno: Aluno): String =
    when (aluno.tipoOrfao.trim().lowercase()) {
        "pai" -> "Pai"
        "mãe", "mae" -> "Mãe"
        "ambos" -> "Ambos"
        else -> "Ambos"
    }

/* ── ABA 1: ESTATÍSTICAS DA ESCOLA (por idade) ─────────────────────────── */

private val TAB_ROW_H   = 36.dp
private val TAB_LABEL_W = 90.dp
private val TAB_COL_W   = 52.dp

@Composable
private fun AbaEstatisticasEscola(turmas: List<TurmaDadosLocal>) {
    val corTexto        = MaterialTheme.colorScheme.onSurface
    val fundoCabecalho1 = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    val fundoCabecalho2 = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
    val fundoCabecalho3 = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
    val fundoDados      = Color.Transparent

    val idades = remember(turmas) {
        turmas.flatMap { t -> t.alunos.map { it.idade } }.distinct().sorted()
    }

    if (idades.isEmpty()) { EstadoVazioMapa(stringResource(R.string.sem_dados_idade)); return }

    val totalGeral  = remember(turmas) { turmas.sumOf { it.alunos.size } }
    val vertScroll  = rememberScrollState()
    val horizScroll = rememberScrollState()
    val alturaBlocoTurma = TAB_ROW_H * 2
    val alturaCabecalho  = TAB_ROW_H * 3

    Box(Modifier.fillMaxSize()) {
        Column(modifier = Modifier.verticalScroll(vertScroll).horizontalScroll(horizScroll)) {
            Row {
                CelulaMapa(stringResource(R.string.classe).uppercase(), TAB_LABEL_W, alturaCabecalho, fundoCabecalho1, corTexto, true)
                Column {
                    Row { for (idade in idades) CelulaMapa(stringResource(R.string.anos_formato, idade), TAB_COL_W * 2, TAB_ROW_H, fundoCabecalho1, corTexto, true) }
                    Row { for (i in idades.indices) { CelulaMapa(stringResource(R.string.genero_h), TAB_COL_W, TAB_ROW_H, fundoCabecalho2, corTexto, true); CelulaMapa(stringResource(R.string.genero_m), TAB_COL_W, TAB_ROW_H, fundoCabecalho2, corTexto, true) } }
                    Row { for (i in idades.indices) CelulaMapa(stringResource(R.string.genero_hm), TAB_COL_W * 2, TAB_ROW_H, fundoCabecalho3, corTexto, true) }
                }
            }
            for (turma in turmas) {
                val rotulo    = turma.classe.ifBlank { turma.turmaNome }
                val idadesMap = turma.alunos.groupBy { it.idade }
                Row {
                    CelulaMapa(rotulo, TAB_LABEL_W, alturaBlocoTurma, fundoDados, corTexto, true)
                    Column {
                        Row { for (idade in idades) { val lista = idadesMap[idade] ?: emptyList(); CelulaMapa(lista.count { it.genero.equals("H", true) }.toString(), TAB_COL_W, TAB_ROW_H, fundoDados, corTexto); CelulaMapa(lista.count { it.genero.equals("M", true) }.toString(), TAB_COL_W, TAB_ROW_H, fundoDados, corTexto) } }
                        Row { for (idade in idades) CelulaMapa((idadesMap[idade]?.size ?: 0).toString(), TAB_COL_W * 2, TAB_ROW_H, fundoDados, corTexto, true) }
                    }
                }
            }
            Row {
                CelulaMapa(stringResource(R.string.total_geral), TAB_LABEL_W, TAB_ROW_H, fundoCabecalho1, corTexto, true)
                CelulaMapa(totalGeral.toString(), TAB_COL_W * idades.size * 2, TAB_ROW_H, fundoCabecalho1, corTexto, true)
            }
        }
    }
}

/* ── ABA 2: ÓRFÃOS DA ESCOLA ─────────────────────────────────────────────── */

private val ORF_ROW_H   = 40.dp
private val ORF_LABEL_W = 90.dp
private val ORF_COL_W   = 44.dp

@Composable
private fun AbaOrfaosEscola(turmas: List<TurmaDadosLocal>) {
    val corTexto        = MaterialTheme.colorScheme.onSurface
    val fundoCabecalho1 = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    val fundoCabecalho2 = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
    val fundoDados      = Color.Transparent

    val tiposOrfao = listOf(
        stringResource(R.string.orfao_pai),
        stringResource(R.string.orfao_mae),
        stringResource(R.string.orfao_ambos)
    )

    val turmasComOrfaos = remember(turmas) {
        turmas.filter { t -> t.alunos.any { it.ehOrfao } }
    }

    if (turmasComOrfaos.isEmpty()) {
        EstadoVazioMapa(stringResource(R.string.nenhum_aluno_orfao)); return
    }

    val vertScroll  = rememberScrollState()
    val horizScroll = rememberScrollState()
    val alturaCabecalho = ORF_ROW_H * 2

    val tiposChaveOriginal = listOf("Pai", "Mãe", "Ambos")

    val totais = remember(turmasComOrfaos) {
        tiposChaveOriginal.associateWith { tipo ->
            var h = 0; var m = 0
            turmasComOrfaos.forEach { t ->
                t.alunos.filter { it.ehOrfao && tipoOrfaoNormalizado(it) == tipo }.forEach { a ->
                    if (a.genero.equals("H", true)) h++ else if (a.genero.equals("M", true)) m++
                }
            }
            h to m
        }
    }
    val totalGeralH = totais.values.sumOf { it.first }
    val totalGeralM = totais.values.sumOf { it.second }

    Box(Modifier.fillMaxSize()) {
        Column(modifier = Modifier.verticalScroll(vertScroll).horizontalScroll(horizScroll)) {
            Row {
                CelulaMapa(stringResource(R.string.turma).uppercase(), ORF_LABEL_W, alturaCabecalho, fundoCabecalho1, corTexto, true)
                Column {
                    Row {
                        for (tipo in tiposOrfao) CelulaMapa(tipo, ORF_COL_W * 3, ORF_ROW_H, fundoCabecalho1, corTexto, true)
                        CelulaMapa(stringResource(R.string.total).uppercase(), ORF_COL_W * 3, ORF_ROW_H, fundoCabecalho1, corTexto, true)
                    }
                    Row {
                        repeat(tiposOrfao.size + 1) {
                            CelulaMapa(stringResource(R.string.genero_h),  ORF_COL_W, ORF_ROW_H, fundoCabecalho2, corTexto, true)
                            CelulaMapa(stringResource(R.string.genero_m),  ORF_COL_W, ORF_ROW_H, fundoCabecalho2, corTexto, true)
                            CelulaMapa(stringResource(R.string.genero_hm), ORF_COL_W, ORF_ROW_H, fundoCabecalho2, corTexto, true)
                        }
                    }
                }
            }
            for (turma in turmasComOrfaos) {
                val rotulo = turma.classe.ifBlank { turma.turmaNome }
                val orfaosDaTurma = turma.alunos.filter { it.ehOrfao }
                val porTipo = tiposChaveOriginal.associateWith { tipo ->
                    val lista = orfaosDaTurma.filter { tipoOrfaoNormalizado(it) == tipo }
                    val h = lista.count { it.genero.equals("H", true) }
                    val m = lista.count { it.genero.equals("M", true) }
                    h to m
                }
                val turmaTotalH = porTipo.values.sumOf { it.first }
                val turmaTotalM = porTipo.values.sumOf { it.second }
                Row {
                    CelulaMapa(rotulo, ORF_LABEL_W, ORF_ROW_H, fundoDados, corTexto, true)
                    for (tipo in tiposChaveOriginal) {
                        val (h, m) = porTipo[tipo] ?: (0 to 0)
                        CelulaMapa(h.toString(), ORF_COL_W, ORF_ROW_H, fundoDados, corTexto)
                        CelulaMapa(m.toString(), ORF_COL_W, ORF_ROW_H, fundoDados, corTexto)
                        CelulaMapa((h + m).toString(), ORF_COL_W, ORF_ROW_H, fundoDados, corTexto, true)
                    }
                    CelulaMapa(turmaTotalH.toString(), ORF_COL_W, ORF_ROW_H, fundoDados, corTexto, true)
                    CelulaMapa(turmaTotalM.toString(), ORF_COL_W, ORF_ROW_H, fundoDados, corTexto, true)
                    CelulaMapa((turmaTotalH + turmaTotalM).toString(), ORF_COL_W, ORF_ROW_H, fundoDados, corTexto, true)
                }
            }
            Row {
                CelulaMapa(stringResource(R.string.total).uppercase(), ORF_LABEL_W, ORF_ROW_H, fundoCabecalho1, corTexto, true)
                for (tipo in tiposChaveOriginal) {
                    val (h, m) = totais[tipo] ?: (0 to 0)
                    CelulaMapa(h.toString(), ORF_COL_W, ORF_ROW_H, fundoCabecalho1, corTexto, true)
                    CelulaMapa(m.toString(), ORF_COL_W, ORF_ROW_H, fundoCabecalho1, corTexto, true)
                    CelulaMapa((h + m).toString(), ORF_COL_W, ORF_ROW_H, fundoCabecalho1, corTexto, true)
                }
                CelulaMapa(totalGeralH.toString(), ORF_COL_W, ORF_ROW_H, fundoCabecalho1, corTexto, true)
                CelulaMapa(totalGeralM.toString(), ORF_COL_W, ORF_ROW_H, fundoCabecalho1, corTexto, true)
                CelulaMapa((totalGeralH + totalGeralM).toString(), ORF_COL_W, ORF_ROW_H, fundoCabecalho1, corTexto, true)
            }
        }
    }
}

/* ── ABA 3: DEFICIENTES DA ESCOLA ────────────────────────────────────── */

@Composable
private fun AbaDeficientesEscola(alunos: List<Aluno>) {
    if (alunos.isEmpty()) { EstadoVazioMapa(stringResource(R.string.nenhum_aluno_deficiencia)); return }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.total_alunos_deficiencia, alunos.size), fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        val textoNaoEspecificado = stringResource(R.string.nao_especificado)
        TabelaAlunosEscola(alunos) { it.tipoDeficiencia.ifEmpty { textoNaoEspecificado } }
    }
}

/* ── COMPONENTES PARTILHADOS DE UI ────────────────────────────────────── */

@Composable
private fun TabelaAlunosEscola(alunos: List<Aluno>, observacao: (Aluno) -> String) {
    val corTexto       = MaterialTheme.colorScheme.onSurface
    val fundoCabecalho = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    val fundoZebra     = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
    val corBorda       = corTexto.copy(alpha = 0.15f)
    Column {
        Row(Modifier.fillMaxWidth().background(fundoCabecalho).border(0.75.dp, corBorda)) {
            Text(stringResource(R.string.numero_abrev), Modifier.weight(0.1f).padding(8.dp),  color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(stringResource(R.string.nome), Modifier.weight(0.4f).padding(8.dp),  color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(stringResource(R.string.idade), Modifier.weight(0.15f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(stringResource(R.string.tipo), Modifier.weight(0.35f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
        alunos.forEachIndexed { index, aluno ->
            Row(Modifier.fillMaxWidth().background(if (index % 2 == 0) Color.Transparent else fundoZebra).border(0.75.dp, corBorda)) {
                Text((index + 1).toString(), Modifier.weight(0.1f).padding(8.dp),  color = corTexto, fontSize = 12.sp)
                Text(aluno.nome,             Modifier.weight(0.4f).padding(8.dp),  color = corTexto, fontSize = 12.sp)
                Text("${aluno.idade}",       Modifier.weight(0.15f).padding(8.dp), color = corTexto, fontSize = 12.sp)
                Text(observacao(aluno),      Modifier.weight(0.35f).padding(8.dp), color = corTexto, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun CelulaMapa(texto: String, largura: Dp, altura: Dp, bg: androidx.compose.ui.graphics.Color, corTexto: androidx.compose.ui.graphics.Color, negrito: Boolean = false) {
    Box(modifier = Modifier.width(largura).height(altura).background(bg).border(0.75.dp, corTexto.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
        Text(text = texto, color = corTexto, fontSize = 11.sp, fontWeight = if (negrito) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
private fun EstadoVazioMapa(mensagem: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(mensagem, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ErroMapa(mensagem: String, onTentarNovamente: () -> Unit, onVoltar: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(stringResource(R.string.erro_carregar_mapa_estatistico), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(mensagem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Row {
            OutlinedButton(onClick = onVoltar) { Text(stringResource(R.string.voltar)) }
            Spacer(Modifier.width(12.dp))
            Button(onClick = onTentarNovamente) { Text(stringResource(R.string.tentar_novamente)) }
        }
    }
}

@Composable
private fun CarregandoMapa() {
    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text(stringResource(R.string.carregando_mapa_da_escola), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
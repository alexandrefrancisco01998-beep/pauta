package com.ap.pautaa.escola.mapas

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.functions.FirebaseFunctions
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Chunk
import com.itextpdf.text.Document
import com.itextpdf.text.Element
import com.itextpdf.text.FontFactory
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.pdf.PdfWriter
import com.itextpdf.text.pdf.draw.LineSeparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

private val abasMapaEscola = listOf("Estatísticas", "Órfãos", "Deficientes")

data class TurmaDadosLocal(
    val turmaId: String,
    val turmaNome: String,
    val classe: String,
    val alunos: List<Aluno>
)

data class MapaEscolaState(
    val escolaNome: String = "",
    val turmas: List<TurmaDadosLocal> = emptyList(),
    val todosAlunos: List<Aluno> = emptyList(),
    val orfaosHomens: List<Aluno> = emptyList(),
    val orfaosMulheres: List<Aluno> = emptyList(),
    val deficientes: List<Aluno> = emptyList()
)

/**
 * Identificação mínima de uma turma, suficiente para este ecrã escutar o
 * Firestore e rotular a turma. Independente do modelo `Sala` completo usado
 * em `EscolaViewModel`, para que esta tela não dependa daquele ViewModel.
 */
private data class TurmaBasica(
    val id: String,
    val nome: String,
    val classe: String
)

/** Converte o resultado bruto do SQLite (turma -> alunos) no estado consolidado da tela. */
private fun montarEstadoEscola(
    escolaNome: String,
    mapaTurmasAlunos: Map<EstatisticaHelper.TurmaCache, List<Aluno>>
): MapaEscolaState {
    val turmasMapeadas = mapaTurmasAlunos.map { (turmaCache, alunos) ->
        TurmaDadosLocal(
            turmaId = turmaCache.turmaId,
            turmaNome = turmaCache.nome,
            classe = turmaCache.classe,
            alunos = alunos
        )
    }

    val consolidados = turmasMapeadas.flatMap { it.alunos }
    val orfaos = consolidados.filter { it.ehOrfao }

    return MapaEscolaState(
        escolaNome = escolaNome,
        turmas = turmasMapeadas,
        todosAlunos = consolidados,
        orfaosHomens = orfaos.filter { it.genero.equals("H", true) }.sortedBy { it.nome },
        orfaosMulheres = orfaos.filter { it.genero.equals("M", true) }.sortedBy { it.nome },
        deficientes = consolidados.filter { it.temDeficiencia }.sortedBy { it.nome }
    )
}

/**
 * Busca nome da escola (Firestore) e lista de turmas (Cloud Function
 * `buscarDadosEscola`, a mesma usada por `EscolaViewModel`). Esta tela
 * recebe apenas `escolaId` pela rota de navegação, então busca os seus
 * próprios dados em vez de depender do estado de outro ViewModel/tela — o
 * que a torna correta independentemente de como o utilizador chegou até
 * aqui (navegação normal, deep link, restauração de processo, etc.).
 */
@Suppress("UNCHECKED_CAST")
private suspend fun buscarEscolaETurmas(
    functions: FirebaseFunctions,
    escolaId: String
): Pair<String, List<TurmaBasica>> = withContext(Dispatchers.IO) {
    val userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""

    // Nome da escola: leitura direta do documento, a mesma fonte que
    // EscolaViewModel usa para popular o campo "nome" de Escola.
    val escolaNomeDeferred = async {
        runCatching {
            FirebaseFirestore.getInstance()
                .collection("escolas")
                .document(escolaId)
                .get()
                .await()
                .getString("nome")
                .orEmpty()
        }.getOrDefault("")
    }

    // Lista de turmas: mesma Cloud Function que EscolaViewModel chama.
    val resultado = functions
        .getHttpsCallable("buscarDadosEscola")
        .call(mapOf("escolaId" to escolaId, "userId" to userId))
        .await()

    val data = resultado.getData() as? Map<String, Any?> ?: emptyMap()
    val rawTurmas = data["turmas"] as? List<*> ?: emptyList<Any?>()
    val turmas = rawTurmas.mapNotNull { it as? Map<String, Any?> }
        .mapNotNull { map ->
            val id = map["id"] as? String
            if (id.isNullOrEmpty()) return@mapNotNull null
            TurmaBasica(
                id = id,
                nome = map["nome"] as? String ?: "",
                classe = map["classe"] as? String ?: ""
            )
        }

    escolaNomeDeferred.await() to turmas
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaEstatisticoScreen(
    escolaId: String,
    onVoltar: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val functions = remember { FirebaseFunctions.getInstance() }

    var carregando by remember { mutableStateOf(true) }
    var erroCarregamento by remember { mutableStateOf<String?>(null) }
    var estadoEscola by remember { mutableStateOf(MapaEscolaState()) }
    // Incrementar isto força o DisposableEffect a recomeçar (novos listeners,
    // nova busca), servindo como o "tentar novamente" do estado de erro.
    var tentativa by remember { mutableIntStateOf(0) }

    DisposableEffect(escolaId, tentativa) {
        val listeners = mutableListOf<ListenerRegistration>()
        val repository = EstatisticaRepository(EstatisticaHelper(context))

        coroutineScope.launch {
            carregando = true
            erroCarregamento = null

            // Esta tela recebe apenas o escolaId pela rota de navegação, então
            // busca o nome da escola e a lista de turmas diretamente, em vez
            // de depender do estado de um EscolaViewModel de outra tela (que
            // poderia estar vazio se o utilizador chegou aqui sem passar
            // antes por EscolaScreen, ou se aquele ViewModel ainda não tinha
            // terminado de carregar).
            val (escolaNome, turmasBrutas) = runCatching {
                buscarEscolaETurmas(functions, escolaId)
            }.getOrElse { e ->
                erroCarregamento = e.message ?: "Erro ao carregar dados da escola"
                carregando = false
                return@launch
            }

            // Se a escola não tem turmas, não há nada para escutar/observar:
            // sai do loading imediatamente em vez de ficar preso à espera de
            // uma emissão que nunca vai chegar.
            if (turmasBrutas.isEmpty()) {
                estadoEscola = MapaEscolaState(escolaNome = escolaNome)
                carregando = false
                return@launch
            }

            // 1. Escuta cada subcoleção Firestore em tempo real.
            //    Cada snapshot grava (turma + alunos) no SQLite via helper,
            //    e essa gravação emite um sinal em helper.alteracoes.
            turmasBrutas.forEach { sala ->
                val listener = repository.escutarTurmaOnline(
                    escolaId = escolaId,
                    turmaId = sala.id,
                    nomeTurma = sala.nome,
                    classe = sala.classe,
                    externalScope = coroutineScope
                )
                listeners.add(listener)
            }

            // 2. Observa o SQLite de forma reativa: em vez de ler uma única
            //    vez logo após registar os listeners (o que gerava uma corrida
            //    entre a escrita assíncrona do Firestore e a leitura síncrona
            //    local), cada emissão reconstrói o estado da tela.
            repository.observarEstatistica(escolaId)
                .onEach { mapaTurmasAlunos ->
                    estadoEscola = montarEstadoEscola(escolaNome, mapaTurmasAlunos)
                    // A primeira emissão útil já tira a tela do estado de loading.
                    carregando = false
                }
                .launchIn(coroutineScope)

            // 3. Dispara também uma leitura inicial explícita: cobre o caso em
            //    que os dados já estavam no cache SQLite de uma visita
            //    anterior, sem depender de uma nova escrita do Firestore
            //    chegar para popular a tela pela primeira vez.
            val cacheInicial = withContext(Dispatchers.IO) {
                repository.obterEstatistica(escolaId)
            }
            if (cacheInicial.isNotEmpty()) {
                estadoEscola = montarEstadoEscola(escolaNome, cacheInicial)
            }
            carregando = false
        }

        onDispose {
            listeners.forEach { it.remove() }
        }
    }

    val pagerState = rememberPagerState(pageCount = { abasMapaEscola.size })

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                carregando -> CarregandoMapa()
                erroCarregamento != null -> ErroMapa(
                    mensagem = erroCarregamento.orEmpty(),
                    onTentarNovamente = { tentativa++ },
                    onVoltar = onVoltar
                )
                else -> Column(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = estadoEscola.escolaNome.ifEmpty { "Escola" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Total: ${estadoEscola.todosAlunos.size}   Homens: ${estadoEscola.todosAlunos.count { it.genero.equals("H", true) }}   Mulheres: ${estadoEscola.todosAlunos.count { it.genero.equals("M", true) }}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    TabRow(selectedTabIndex = pagerState.currentPage) {
                        abasMapaEscola.forEachIndexed { index, titulo ->
                            Tab(
                                selected = pagerState.currentPage == index,
                                onClick = { coroutineScope.launch { pagerState.animateScrollToPage(index) } },
                                text = { Text(titulo) }
                            )
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (page) {
                            0 -> AbaEstatisticasEscola(turmas = estadoEscola.turmas)
                            1 -> AbaOrfaosEscola(orfaosHomens = estadoEscola.orfaosHomens, orfaosMulheres = estadoEscola.orfaosMulheres)
                            2 -> AbaDeficientesEscola(alunos = estadoEscola.deficientes)
                        }
                    }
                }
            }
        }
    }
}

/* ── ABA 1: ESTATÍSTICAS DA ESCOLA ─────────────────────────────────────── */

private val TabIdadeColorTextSecondary = androidx.compose.ui.graphics.Color(0xFF546E7A)
private val TabIdadeColorSurface       = androidx.compose.ui.graphics.Color(0xFFFFFFFF)
private val TabIdadeColorPrimaryDark   = androidx.compose.ui.graphics.Color(0xFF0D47A1)
private val TabIdadeColorError         = androidx.compose.ui.graphics.Color(0xFFD32F2F)
private val TabIdadeCellBorder         = androidx.compose.ui.graphics.Color(0xFFB0BEC5)

private val TAB_IDADE_ROW_H   = 36.dp
private val TAB_IDADE_LABEL_W = 90.dp
private val TAB_IDADE_COL_W   = 52.dp

@Composable
private fun AbaEstatisticasEscola(turmas: List<TurmaDadosLocal>) {
    val idades = remember(turmas) {
        turmas.flatMap { t -> t.alunos.map { it.idade } }.distinct().sorted()
    }

    if (idades.isEmpty()) {
        EstadoVazioMapa("Sem dados de idade nesta escola")
        return
    }

    val totalGeral = remember(turmas) { turmas.sumOf { it.alunos.size } }
    val vertScroll  = rememberScrollState()
    val horizScroll = rememberScrollState()

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .verticalScroll(vertScroll)
                .horizontalScroll(horizScroll)
        ) {
            Row {
                CelulaIdade("CLASSE", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                CelulaIdade("IDADE DOS ALUNOS EM ANOS", TAB_IDADE_COL_W * idades.size * 2, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
            }
            Row {
                CelulaIdade("", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface)
                for (idade in idades) {
                    CelulaIdade(if (idade <= 9) "0$idade anos" else "$idade anos", TAB_IDADE_COL_W * 2, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                }
            }
            Row {
                CelulaIdade("", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface)
                for (i in idades.indices) {
                    CelulaIdade("H", TAB_IDADE_COL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                    CelulaIdade("M", TAB_IDADE_COL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                }
            }

            for (turma in turmas) {
                val rotulo = turma.classe.ifBlank { turma.turmaNome }
                val idadesMap = turma.alunos.groupBy { it.idade }

                Row {
                    CelulaIdade("ALUNOS\n$rotulo", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, TabIdadeColorSurface, TabIdadeColorTextSecondary, true)
                    for (idade in idades) {
                        val lista = idadesMap[idade] ?: emptyList()
                        val h = lista.count { it.genero.equals("H", true) }
                        val m = lista.count { it.genero.equals("M", true) }
                        CelulaIdade(h.toString(), TAB_IDADE_COL_W, TAB_IDADE_ROW_H, TabIdadeColorSurface, TabIdadeColorPrimaryDark)
                        CelulaIdade(m.toString(), TAB_IDADE_COL_W, TAB_IDADE_ROW_H, TabIdadeColorSurface, TabIdadeColorError)
                    }
                }
                Row {
                    CelulaIdade("TOTAL\n$rotulo", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                    for (idade in idades) {
                        val totalIdade = idadesMap[idade]?.size ?: 0
                        CelulaIdade(totalIdade.toString(), TAB_IDADE_COL_W * 2, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                    }
                }
            }

            Row {
                CelulaIdade("TOTAL GERAL", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                CelulaIdade(totalGeral.toString(), TAB_IDADE_COL_W * idades.size * 2, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
            }
        }
    }
}

/* ── ABA 2: ÓRFÃOS DA ESCOLA ───────────────────────────────────────────── */

@Composable
private fun AbaOrfaosEscola(orfaosHomens: List<Aluno>, orfaosMulheres: List<Aluno>) {
    if (orfaosHomens.isEmpty() && orfaosMulheres.isEmpty()) {
        EstadoVazioMapa("Nenhum aluno órfão registrado nesta escola")
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (orfaosHomens.isNotEmpty()) {
            Text("Órfãos Masculinos (${orfaosHomens.size})", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            TabelaAlunosEscola(orfaosHomens) { it.tipoOrfao.ifEmpty { "Não especificado" } }
            Spacer(Modifier.height(16.dp))
        }
        if (orfaosMulheres.isNotEmpty()) {
            Text("Órfãos Femininos (${orfaosMulheres.size})", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            TabelaAlunosEscola(orfaosMulheres) { it.tipoOrfao.ifEmpty { "Não especificado" } }
        }
    }
}

/* ── ABA 3: DEFICIENTES DA ESCOLA ────────────────────────────────────── */

@Composable
private fun AbaDeficientesEscola(alunos: List<Aluno>) {
    if (alunos.isEmpty()) {
        EstadoVazioMapa("Nenhum aluno com deficiência registrado nesta escola")
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Total de Alunos com Deficiência: ${alunos.size}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        TabelaAlunosEscola(alunos) { it.tipoDeficiencia.ifEmpty { "Não especificado" } }
    }
}

/* ── COMPONENTES PARTILHADOS DE UI ────────────────────────────────────── */

@Composable
private fun TabelaAlunosEscola(alunos: List<Aluno>, observacao: (Aluno) -> String) {
    Column {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Text("Nº", Modifier.weight(0.1f).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Nome", Modifier.weight(0.4f).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Idade", Modifier.weight(0.15f).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Tipo", Modifier.weight(0.35f).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        alunos.forEachIndexed { index, aluno ->
            Row(
                Modifier.fillMaxWidth().background(
                    if (index % 2 == 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Text((index + 1).toString(), Modifier.weight(0.1f).padding(8.dp), fontSize = 12.sp)
                Text(aluno.nome, Modifier.weight(0.4f).padding(8.dp), fontSize = 12.sp)
                Text("${aluno.idade}", Modifier.weight(0.15f).padding(8.dp), fontSize = 12.sp)
                Text(observacao(aluno), Modifier.weight(0.35f).padding(8.dp), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun CelulaIdade(
    texto: String,
    largura: Dp,
    altura: Dp,
    bg: androidx.compose.ui.graphics.Color,
    corTexto: androidx.compose.ui.graphics.Color,
    negrito: Boolean = false
) {
    Box(
        modifier = Modifier
            .width(largura)
            .height(altura)
            .background(bg)
            .border(0.5.dp, TabIdadeCellBorder),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = corTexto,
            fontSize = 11.sp,
            fontWeight = if (negrito) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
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
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Não foi possível carregar o mapa estatístico",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = mensagem,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Row {
            OutlinedButton(onClick = onVoltar) { Text("Voltar") }
            Spacer(Modifier.width(12.dp))
            Button(onClick = onTentarNovamente) { Text("Tentar novamente") }
        }
    }
}

@Composable
private fun CarregandoMapa() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text("Carregando mapa da escola...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/* ════════════════════════════════════════════════════════════════════════
 * GERADOR DE PDF COMPLETO DA ESCOLA
 * ════════════════════════════════════════════════════════════════════════ */

fun exportarMapaEscolaCompleto(
    context: android.content.Context,
    uri: Uri,
    estado: MapaEscolaState
) {
    val arquivoTemp = File.createTempFile("mapa_escola", ".pdf", context.cacheDir)
    gerarPdfEscola(
        arquivo = arquivoTemp,
        escolaNome = estado.escolaNome,
        turmas = estado.turmas,
        orfaosHomens = estado.orfaosHomens,
        orfaosMulheres = estado.orfaosMulheres,
        deficientes = estado.deficientes
    )
    context.contentResolver.openOutputStream(uri)?.use { out ->
        arquivoTemp.inputStream().use { it.copyTo(out) }
    }
    arquivoTemp.delete()
}

private fun gerarPdfEscola(
    arquivo: File,
    escolaNome: String,
    turmas: List<TurmaDadosLocal>,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    deficientes: List<Aluno>
) {
    val margem2cm = 56.7f
    val documento = Document(PageSize.A4, margem2cm, margem2cm, margem2cm, margem2cm)
    val pdfPreto = BaseColor.BLACK
    val pdfCinzaEscuro = BaseColor(100, 100, 100)

    FileOutputStream(arquivo).use { saida ->
        PdfWriter.getInstance(documento, saida)

        val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, pdfPreto)
        val fSubtitulo = FontFactory.getFont(FontFactory.HELVETICA, 11f, pdfPreto)
        val fData = FontFactory.getFont(FontFactory.HELVETICA, 9f, pdfCinzaEscuro)
        val fSecao = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, pdfPreto)

        documento.open()

        documento.add(Paragraph("Mapa Geral da Escola", fTitulo).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 3f })
        documento.add(Paragraph(escolaNome, fSubtitulo).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 3f })
        val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt")).format(java.util.Date())
        documento.add(Paragraph("Gerado em $dataAtual", fData).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 10f })
        documento.add(Chunk(LineSeparator(0.5f, 100f, pdfPreto, Element.ALIGN_CENTER, -2f)))
        documento.add(Paragraph(" "))

        documento.add(Paragraph("Estatísticas por Turma e Idade", fSecao).apply { spacingAfter = 8f })

        documento.close()
    }
}

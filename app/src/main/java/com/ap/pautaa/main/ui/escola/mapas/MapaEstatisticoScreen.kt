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
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Chunk
import com.itextpdf.text.Document
import com.itextpdf.text.Element
import com.itextpdf.text.FontFactory
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.pdf.PdfWriter
import com.itextpdf.text.pdf.draw.LineSeparator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
        orfaosHomens = orfaos.filter { it.genero.equals("H", true) }.sortedBy { it.nome },
        orfaosMulheres = orfaos.filter { it.genero.equals("M", true) }.sortedBy { it.nome },
        deficientes = consolidados.filter { it.temDeficiencia }.sortedBy { it.nome }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaEstatisticoScreen(
    escolaId: String,
    onVoltar: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val firestore = remember { FirebaseFirestore.getInstance() }

    var carregando by remember { mutableStateOf(true) }
    var erroCarregamento by remember { mutableStateOf<String?>(null) }
    var estadoEscola by remember { mutableStateOf(MapaEscolaState()) }
    var tentativa by remember { mutableIntStateOf(0) }

    // ── Exportação PDF ────────────────────────────────────────────────────────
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
                    exportarMapaEscolaCompleto(
                        context = context,
                        uri = uri,
                        estado = estadoEscola
                    )
                }
                if (sucesso) {
                    Toast.makeText(context, "Mapa exportado com sucesso", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Erro ao guardar o ficheiro", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                exportandoMapa = false
            }
        }
    }

    fun baixarMapaEscola() {
        exportandoMapa = true
        val escolaNomeSlug = estadoEscola.escolaNome
            .replace(" ", "_")
            .replace(Regex("[^a-zA-Z0-9_]"), "")
            .take(40)
            .ifBlank { "escola" }
        criarDocumentoMapaLauncher.launch("Mapa_${escolaNomeSlug}.pdf")
    }
    // ─────────────────────────────────────────────────────────────────────────

    DisposableEffect(escolaId, tentativa) {
        val listenersAlunos = mutableListOf<ListenerRegistration>()
        val repository = EstatisticaRepository(EstatisticaHelper(context))
        val efeitoJob = SupervisorJob()
        val efeitoScope = CoroutineScope(Dispatchers.Main.immediate + efeitoJob)

        carregando = true
        erroCarregamento = null

        efeitoScope.launch {
            val escolaSnap = runCatching {
                firestore.collection("escolas").document(escolaId).get().await()
            }.getOrElse { e ->
                erroCarregamento = e.message ?: "Erro ao carregar dados da escola"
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
                        .get()
                        .await()
                        .documents
                        .map { doc ->
                            TurmaBasica(
                                id = doc.id,
                                nome = doc.getString("nome") ?: "",
                                classe = doc.getString("classe") ?: ""
                            )
                        }
                }
            }.getOrElse { e ->
                erroCarregamento = e.message ?: "Erro ao carregar turmas da escola"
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
                        escolaId = escolaId,
                        turmaId = turma.id,
                        nomeTurma = turma.nome,
                        classe = turma.classe,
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

            val cacheInicial = withContext(Dispatchers.IO) {
                repository.obterEstatistica(escolaId)
            }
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

    val pagerState = rememberPagerState(pageCount = { abasMapaEscola.size })

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // ── ExtendedFAB: igual ao padrão de AlunosScreen/MapaTurmaScreen ────
        floatingActionButton = {
            if (!carregando && erroCarregamento == null) {
                ExtendedFloatingActionButton(
                    onClick = { if (!exportandoMapa) baixarMapaEscola() },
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
                    text = {
                        Text(if (exportandoMapa) "A gerar..." else "Baixar Mapa Completo")
                    }
                )
            }
        }
    ) { padding ->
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
                    TabRow(selectedTabIndex = pagerState.currentPage) {
                        abasMapaEscola.forEachIndexed { index, titulo ->
                            Tab(
                                selected = pagerState.currentPage == index,
                                onClick = {
                                    coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                },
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
                            1 -> AbaOrfaosEscola(
                                orfaosHomens = estadoEscola.orfaosHomens,
                                orfaosMulheres = estadoEscola.orfaosMulheres
                            )
                            2 -> AbaDeficientesEscola(alunos = estadoEscola.deficientes)
                        }
                    }
                }
            }
        }
    }
}

/* ── ABA 1: ESTATÍSTICAS DA ESCOLA ─────────────────────────────────────── */

private val TAB_IDADE_ROW_H   = 36.dp
private val TAB_IDADE_LABEL_W = 90.dp
private val TAB_IDADE_COL_W   = 52.dp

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

    if (idades.isEmpty()) {
        EstadoVazioMapa("Sem dados de idade nesta escola")
        return
    }

    val totalGeral  = remember(turmas) { turmas.sumOf { it.alunos.size } }
    val vertScroll  = rememberScrollState()
    val horizScroll = rememberScrollState()

    val alturaBlocoTurma = TAB_IDADE_ROW_H * 2
    val alturaCabecalho  = TAB_IDADE_ROW_H * 3

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .verticalScroll(vertScroll)
                .horizontalScroll(horizScroll)
        ) {
            // ── Cabeçalho ──────────────────────────────────────────────────
            Row {
                CelulaIdade("CLASSE", TAB_IDADE_LABEL_W, alturaCabecalho, fundoCabecalho1, corTexto, true)
                Column {
                    Row {
                        for (idade in idades) {
                            CelulaIdade(
                                if (idade <= 9) "0$idade anos" else "$idade anos",
                                TAB_IDADE_COL_W * 2, TAB_IDADE_ROW_H, fundoCabecalho1, corTexto, true
                            )
                        }
                    }
                    Row {
                        for (i in idades.indices) {
                            CelulaIdade("H", TAB_IDADE_COL_W, TAB_IDADE_ROW_H, fundoCabecalho2, corTexto, true)
                            CelulaIdade("M", TAB_IDADE_COL_W, TAB_IDADE_ROW_H, fundoCabecalho2, corTexto, true)
                        }
                    }
                    Row {
                        for (i in idades.indices) {
                            CelulaIdade("HM", TAB_IDADE_COL_W * 2, TAB_IDADE_ROW_H, fundoCabecalho3, corTexto, true)
                        }
                    }
                }
            }

            // ── Dados por turma ─────────────────────────────────────────────
            for (turma in turmas) {
                val rotulo    = turma.classe.ifBlank { turma.turmaNome }
                val idadesMap = turma.alunos.groupBy { it.idade }

                Row {
                    CelulaIdade(rotulo, TAB_IDADE_LABEL_W, alturaBlocoTurma, fundoDados, corTexto, true)
                    Column {
                        Row {
                            for (idade in idades) {
                                val lista = idadesMap[idade] ?: emptyList()
                                val h = lista.count { it.genero.equals("H", true) }
                                val m = lista.count { it.genero.equals("M", true) }
                                CelulaIdade(h.toString(), TAB_IDADE_COL_W, TAB_IDADE_ROW_H, fundoDados, corTexto)
                                CelulaIdade(m.toString(), TAB_IDADE_COL_W, TAB_IDADE_ROW_H, fundoDados, corTexto)
                            }
                        }
                        Row {
                            for (idade in idades) {
                                val totalIdade = idadesMap[idade]?.size ?: 0
                                CelulaIdade(totalIdade.toString(), TAB_IDADE_COL_W * 2, TAB_IDADE_ROW_H, fundoDados, corTexto, true)
                            }
                        }
                    }
                }
            }

            // ── Totais gerais ───────────────────────────────────────────────
            Row {
                CelulaIdade("TOTAL GERAL", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, fundoCabecalho1, corTexto, true)
                CelulaIdade(
                    totalGeral.toString(),
                    TAB_IDADE_COL_W * idades.size * 2, TAB_IDADE_ROW_H,
                    fundoCabecalho1, corTexto, true
                )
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
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        if (orfaosHomens.isNotEmpty()) {
            Text(
                "Órfãos Masculinos (${orfaosHomens.size})",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            TabelaAlunosEscola(orfaosHomens) { it.tipoOrfao.ifEmpty { "Não especificado" } }
            Spacer(Modifier.height(16.dp))
        }
        if (orfaosMulheres.isNotEmpty()) {
            Text(
                "Órfãos Femininos (${orfaosMulheres.size})",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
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
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            "Total de Alunos com Deficiência: ${alunos.size}",
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        TabelaAlunosEscola(alunos) { it.tipoDeficiencia.ifEmpty { "Não especificado" } }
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
        Row(
            Modifier
                .fillMaxWidth()
                .background(fundoCabecalho)
                .border(0.75.dp, corBorda)
        ) {
            Text("Nº",    Modifier.weight(0.1f).padding(8.dp),  color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Nome",  Modifier.weight(0.4f).padding(8.dp),  color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Idade", Modifier.weight(0.15f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Tipo",  Modifier.weight(0.35f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
        alunos.forEachIndexed { index, aluno ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (index % 2 == 0) Color.Transparent else fundoZebra)
                    .border(0.75.dp, corBorda)
            ) {
                Text((index + 1).toString(), Modifier.weight(0.1f).padding(8.dp),  color = corTexto, fontSize = 12.sp)
                Text(aluno.nome,             Modifier.weight(0.4f).padding(8.dp),  color = corTexto, fontSize = 12.sp)
                Text("${aluno.idade}",       Modifier.weight(0.15f).padding(8.dp), color = corTexto, fontSize = 12.sp)
                Text(observacao(aluno),      Modifier.weight(0.35f).padding(8.dp), color = corTexto, fontSize = 12.sp)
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
    val corBorda = corTexto.copy(alpha = 0.15f)
    Box(
        modifier = Modifier
            .width(largura)
            .height(altura)
            .background(bg)
            .border(0.75.dp, corBorda),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = corTexto,
            fontSize = 11.sp,
            fontWeight = if (negrito) FontWeight.SemiBold else FontWeight.Normal,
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
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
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
        Text(
            "Carregando mapa da escola...",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/* ════════════════════════════════════════════════════════════════════════
 * GERADOR DE PDF COMPLETO DA ESCOLA
 * ════════════════════════════════════════════════════════════════════════ */

fun exportarMapaEscolaCompleto(
    context: android.content.Context,
    uri: Uri,
    estado: MapaEscolaState
): Boolean {
    val arquivoTemp = File.createTempFile("mapa_escola", ".pdf", context.cacheDir)
    return try {
        gerarPdfEscola(
            arquivo        = arquivoTemp,
            escolaNome     = estado.escolaNome,
            turmas         = estado.turmas,
            orfaosHomens   = estado.orfaosHomens,
            orfaosMulheres = estado.orfaosMulheres,
            deficientes    = estado.deficientes
        )
        val destino = context.contentResolver.openOutputStream(uri)
            ?: return false
        destino.use { out ->
            arquivoTemp.inputStream().use { it.copyTo(out) }
        }
        true
    } catch (e: Exception) {
        false
    } finally {
        arquivoTemp.delete()
    }
}

private fun gerarPdfEscola(
    arquivo: File,
    escolaNome: String,
    turmas: List<TurmaDadosLocal>,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    deficientes: List<Aluno>
) {
    val margem2cm    = 56.7f
    val documento    = Document(PageSize.A4, margem2cm, margem2cm, margem2cm, margem2cm)
    val pdfPreto     = BaseColor.BLACK
    val pdfCinzaEscuro = BaseColor(100, 100, 100)

    FileOutputStream(arquivo).use { saida ->
        PdfWriter.getInstance(documento, saida)

        val fTitulo    = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, pdfPreto)
        val fSubtitulo = FontFactory.getFont(FontFactory.HELVETICA, 11f, pdfPreto)
        val fData      = FontFactory.getFont(FontFactory.HELVETICA, 9f, pdfCinzaEscuro)
        val fSecao     = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, pdfPreto)

        documento.open()

        documento.add(Paragraph("Mapa Geral da Escola", fTitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 3f
        })
        documento.add(Paragraph(escolaNome, fSubtitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 3f
        })
        val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt", "MZ")).format(java.util.Date())
        documento.add(Paragraph("Gerado em $dataAtual", fData).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 10f
        })
        documento.add(Chunk(LineSeparator(0.5f, 100f, pdfPreto, Element.ALIGN_CENTER, -2f)))
        documento.add(Paragraph(" "))

        documento.add(Paragraph("Estatísticas por Turma e Idade", fSecao).apply { spacingAfter = 8f })

        documento.close()
    }
}

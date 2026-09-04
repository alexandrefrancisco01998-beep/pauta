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
import com.itextpdf.text.Font
import com.itextpdf.text.FontFactory
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.Phrase
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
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
                    exportarMapaEscolaCompleto(context = context, uri = uri, estado = estadoEscola)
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
        val slug = estadoEscola.escolaNome
            .replace(" ", "_")
            .replace(Regex("[^a-zA-Z0-9_]"), "")
            .take(40)
            .ifBlank { "escola" }
        criarDocumentoMapaLauncher.launch("Mapa_${slug}.pdf")
    }
    // ─────────────────────────────────────────────────────────────────────────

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
                    text = { Text(if (exportandoMapa) "A gerar..." else "Baixar Mapa Completo") }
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
                    TabRow(selectedTabIndex = pagerState.currentPage) {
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

    if (idades.isEmpty()) { EstadoVazioMapa("Sem dados de idade nesta escola"); return }

    val totalGeral  = remember(turmas) { turmas.sumOf { it.alunos.size } }
    val vertScroll  = rememberScrollState()
    val horizScroll = rememberScrollState()
    val alturaBlocoTurma = TAB_IDADE_ROW_H * 2
    val alturaCabecalho  = TAB_IDADE_ROW_H * 3

    Box(Modifier.fillMaxSize()) {
        Column(modifier = Modifier.verticalScroll(vertScroll).horizontalScroll(horizScroll)) {
            Row {
                CelulaIdade("CLASSE", TAB_IDADE_LABEL_W, alturaCabecalho, fundoCabecalho1, corTexto, true)
                Column {
                    Row { for (idade in idades) CelulaIdade(if (idade <= 9) "0$idade anos" else "$idade anos", TAB_IDADE_COL_W * 2, TAB_IDADE_ROW_H, fundoCabecalho1, corTexto, true) }
                    Row { for (i in idades.indices) { CelulaIdade("H", TAB_IDADE_COL_W, TAB_IDADE_ROW_H, fundoCabecalho2, corTexto, true); CelulaIdade("M", TAB_IDADE_COL_W, TAB_IDADE_ROW_H, fundoCabecalho2, corTexto, true) } }
                    Row { for (i in idades.indices) CelulaIdade("HM", TAB_IDADE_COL_W * 2, TAB_IDADE_ROW_H, fundoCabecalho3, corTexto, true) }
                }
            }
            for (turma in turmas) {
                val rotulo    = turma.classe.ifBlank { turma.turmaNome }
                val idadesMap = turma.alunos.groupBy { it.idade }
                Row {
                    CelulaIdade(rotulo, TAB_IDADE_LABEL_W, alturaBlocoTurma, fundoDados, corTexto, true)
                    Column {
                        Row { for (idade in idades) { val lista = idadesMap[idade] ?: emptyList(); CelulaIdade(lista.count { it.genero.equals("H", true) }.toString(), TAB_IDADE_COL_W, TAB_IDADE_ROW_H, fundoDados, corTexto); CelulaIdade(lista.count { it.genero.equals("M", true) }.toString(), TAB_IDADE_COL_W, TAB_IDADE_ROW_H, fundoDados, corTexto) } }
                        Row { for (idade in idades) CelulaIdade((idadesMap[idade]?.size ?: 0).toString(), TAB_IDADE_COL_W * 2, TAB_IDADE_ROW_H, fundoDados, corTexto, true) }
                    }
                }
            }
            Row {
                CelulaIdade("TOTAL GERAL", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, fundoCabecalho1, corTexto, true)
                CelulaIdade(totalGeral.toString(), TAB_IDADE_COL_W * idades.size * 2, TAB_IDADE_ROW_H, fundoCabecalho1, corTexto, true)
            }
        }
    }
}

/* ── ABA 2: ÓRFÃOS DA ESCOLA ───────────────────────────────────────────── */

@Composable
private fun AbaOrfaosEscola(orfaosHomens: List<Aluno>, orfaosMulheres: List<Aluno>) {
    if (orfaosHomens.isEmpty() && orfaosMulheres.isEmpty()) {
        EstadoVazioMapa("Nenhum aluno órfão registrado nesta escola"); return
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
    if (alunos.isEmpty()) { EstadoVazioMapa("Nenhum aluno com deficiência registrado nesta escola"); return }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Total de Alunos com Deficiência: ${alunos.size}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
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
        Row(Modifier.fillMaxWidth().background(fundoCabecalho).border(0.75.dp, corBorda)) {
            Text("Nº",    Modifier.weight(0.1f).padding(8.dp),  color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Nome",  Modifier.weight(0.4f).padding(8.dp),  color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Idade", Modifier.weight(0.15f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Tipo",  Modifier.weight(0.35f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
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
private fun CelulaIdade(texto: String, largura: Dp, altura: Dp, bg: androidx.compose.ui.graphics.Color, corTexto: androidx.compose.ui.graphics.Color, negrito: Boolean = false) {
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
        Text("Não foi possível carregar o mapa estatístico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(mensagem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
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
    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text("Carregando mapa da escola...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/* ════════════════════════════════════════════════════════════════════════
 * GERADOR DE PDF — CORES (mesmas de MapaTurmaScreen)
 * ════════════════════════════════════════════════════════════════════════ */

private val PdfBranco      = BaseColor.WHITE
private val PdfPreto       = BaseColor.BLACK
private val PdfBordaCinza  = BaseColor(200, 200, 200)
private val PdfFundoCinza  = BaseColor(245, 245, 245)
private val PdfCinzaEscuro = BaseColor(100, 100, 100)

/* ════════════════════════════════════════════════════════════════════════
 * EXPORTAÇÃO PÚBLICA (chamada pelo FAB)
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
        val destino = context.contentResolver.openOutputStream(uri) ?: return false
        destino.use { out -> arquivoTemp.inputStream().use { it.copyTo(out) } }
        true
    } catch (e: Exception) {
        false
    } finally {
        arquivoTemp.delete()
    }
}

/* ════════════════════════════════════════════════════════════════════════
 * GERAÇÃO DO PDF — DOCUMENTO COMPLETO
 * ════════════════════════════════════════════════════════════════════════ */

private fun gerarPdfEscola(
    arquivo: File,
    escolaNome: String,
    turmas: List<TurmaDadosLocal>,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    deficientes: List<Aluno>
) {
    val margem2cm = 56.7f
    val documento = Document(PageSize.A4.rotate(), margem2cm, margem2cm, margem2cm, margem2cm)

    FileOutputStream(arquivo).use { saida ->
        PdfWriter.getInstance(documento, saida)

        val fTitulo    = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, PdfPreto)
        val fSubtitulo = FontFactory.getFont(FontFactory.HELVETICA, 11f, PdfPreto)
        val fData      = FontFactory.getFont(FontFactory.HELVETICA, 9f, PdfCinzaEscuro)
        val fSecao     = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, PdfPreto)
        val fRodape    = FontFactory.getFont(FontFactory.HELVETICA, 7f, PdfCinzaEscuro)

        documento.addAuthor("APPauta")
        documento.addCreator("APPauta")
        documento.addTitle("Mapa Geral da Escola")
        documento.open()

        // ── Cabeçalho ──────────────────────────────────────────────────────
        documento.add(Paragraph("Mapa Geral da Escola", fTitulo).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 3f })
        documento.add(Paragraph(escolaNome, fSubtitulo).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 3f })
        val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt", "MZ")).format(java.util.Date())
        documento.add(Paragraph("Gerado em $dataAtual", fData).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 10f })
        documento.add(Chunk(LineSeparator(0.5f, 100f, PdfPreto, Element.ALIGN_CENTER, -2f)))
        documento.add(Paragraph(" "))

        // ── Secção 1: Estatísticas por turma e idade ───────────────────────
        documento.add(Paragraph("Estatísticas por Turma e Idade", fSecao).apply { spacingAfter = 8f })
        adicionarTabelaEstatisticasEscola(documento, turmas)
        documento.add(Paragraph(" "))

        // ── Secção 2: Órfãos ───────────────────────────────────────────────
        documento.add(Paragraph("Órfãos", fSecao).apply { spacingAfter = 8f })
        adicionarSecaoOrfaosEscola(documento, orfaosHomens, orfaosMulheres)
        documento.add(Paragraph(" "))

        // ── Secção 3: Deficientes ──────────────────────────────────────────
        documento.add(Paragraph("Deficientes", fSecao).apply { spacingAfter = 8f })
        adicionarSecaoDeficientesEscola(documento, deficientes)

        // ── Rodapé ─────────────────────────────────────────────────────────
        documento.add(Paragraph(" "))
        documento.add(Chunk(LineSeparator(0.5f, 100f, PdfPreto, Element.ALIGN_CENTER, -2f)))
        documento.add(Paragraph("APPauta  •  Documento gerado automaticamente", fRodape).apply {
            alignment = Element.ALIGN_CENTER; spacingBefore = 4f
        })

        documento.close()
    }
}

/* ════════════════════════════════════════════════════════════════════════
 * SECÇÃO 1 — ESTATÍSTICAS
 * Tabela: linhas = turmas; colunas = idades (H/M/HM) + totais H/M/HM gerais
 * ════════════════════════════════════════════════════════════════════════ */

private fun celulaPdfEscola(
    texto: String,
    fonte: Font,
    negrito: Boolean = false,
    alinhamento: Int = Element.ALIGN_CENTER,
    colspan: Int = 1,
    rowspan: Int = 1
): PdfPCell {
    val f = if (negrito) FontFactory.getFont(FontFactory.HELVETICA_BOLD, fonte.size, PdfPreto) else fonte
    return PdfPCell(Phrase(texto, f)).apply {
        backgroundColor    = PdfBranco
        horizontalAlignment = alinhamento
        verticalAlignment   = Element.ALIGN_MIDDLE
        borderColor         = PdfPreto
        borderWidth         = 0.5f
        setPadding(4f)
        if (colspan > 1) this.colspan = colspan
        if (rowspan > 1) this.rowspan = rowspan
    }
}

private fun adicionarTabelaEstatisticasEscola(documento: Document, turmas: List<TurmaDadosLocal>) {
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7f, PdfPreto)
    val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 7f, PdfPreto)

    // Recolhe todas as idades distintas na escola
    val idades = turmas.flatMap { t -> t.alunos.map { it.idade } }.distinct().sorted()

    if (idades.isEmpty()) {
        documento.add(Paragraph("Sem dados de idade para esta escola.", fDado))
        return
    }

    val numIdades  = idades.size
    // colunas: CLASSE | (H + M por idade) | Total H | Total M | Total HM
    val numColunas = 1 + numIdades * 2 + 3

    val tabela = PdfPTable(numColunas).apply { widthPercentage = 100f; spacingAfter = 10f }
    val larguras = FloatArray(numColunas)
    larguras[0] = 2.2f                                  // coluna CLASSE
    for (i in 1..(numIdades * 2)) larguras[i] = 0.7f   // colunas H/M por idade
    larguras[numColunas - 3] = 1.0f                     // total H
    larguras[numColunas - 2] = 1.0f                     // total M
    larguras[numColunas - 1] = 1.1f                     // total HM
    tabela.setWidths(larguras)

    // Linha 1: CLASSE (rowspan 3) | IDADE DOS ALUNOS EM ANOS | TOTAL
    tabela.addCell(celulaPdfEscola("CLASSE", fHeader, negrito = true, rowspan = 3))
    tabela.addCell(celulaPdfEscola("IDADE DOS ALUNOS EM ANOS", fHeader, negrito = true, colspan = numIdades * 2))
    tabela.addCell(celulaPdfEscola("TOTAL", fHeader, negrito = true, colspan = 3))

    // Linha 2: XX anos (colspan 2) por cada idade
    for (idade in idades) {
        val rotulo = if (idade <= 9) "0$idade anos" else "$idade anos"
        tabela.addCell(celulaPdfEscola(rotulo, fHeader, negrito = true, colspan = 2))
    }
    tabela.addCell(celulaPdfEscola("H",  fHeader, negrito = true))
    tabela.addCell(celulaPdfEscola("M",  fHeader, negrito = true))
    tabela.addCell(celulaPdfEscola("HM", fHeader, negrito = true))

    // Linha 3: H | M por cada idade + células vazias nos totais
    for (i in idades.indices) {
        tabela.addCell(celulaPdfEscola("H", fHeader, negrito = true))
        tabela.addCell(celulaPdfEscola("M", fHeader, negrito = true))
    }
    repeat(3) { tabela.addCell(celulaPdfEscola("", fHeader)) }

    // Linhas de dados — uma por turma (rowspan 2: linha H/M + linha HM)
    var somaEscolaH = 0; var somaEscolaM = 0
    for (turma in turmas) {
        val rotulo    = turma.classe.ifBlank { turma.turmaNome }
        val idadesMap = turma.alunos.groupBy { it.idade }
            .mapValues { (_, lista) ->
                lista.count { it.genero.equals("H", true) } to lista.count { it.genero.equals("M", true) }
            }

        var turmaH = 0; var turmaM = 0

        // Linha A da turma: rótulo (rowspan 2) | H por idade | totais H/M/HM
        tabela.addCell(celulaPdfEscola(rotulo, fDado, negrito = true, rowspan = 2))
        for (idade in idades) {
            val (h, m) = idadesMap[idade] ?: (0 to 0)
            turmaH += h; turmaM += m
            tabela.addCell(celulaPdfEscola(h.toString(), fDado))
            tabela.addCell(celulaPdfEscola(m.toString(), fDado))
        }
        tabela.addCell(celulaPdfEscola(turmaH.toString(), fDado, negrito = true))
        tabela.addCell(celulaPdfEscola(turmaM.toString(), fDado, negrito = true))
        tabela.addCell(celulaPdfEscola((turmaH + turmaM).toString(), fDado, negrito = true))

        somaEscolaH += turmaH; somaEscolaM += turmaM

        // Linha B da turma: HM por idade + total HM da turma (colspan 3)
        for (idade in idades) {
            val (h, m) = idadesMap[idade] ?: (0 to 0)
            tabela.addCell(celulaPdfEscola((h + m).toString(), fDado, negrito = true, colspan = 2))
        }
        tabela.addCell(celulaPdfEscola((turmaH + turmaM).toString(), fDado, negrito = true, colspan = 3))
    }

    // Linha de totais gerais da escola
    tabela.addCell(celulaPdfEscola("TOTAL GERAL", fHeader, negrito = true, rowspan = 2))
    for (idade in idades) {
        val h = turmas.sumOf { t -> t.alunos.count { it.idade == idade && it.genero.equals("H", true) } }
        val m = turmas.sumOf { t -> t.alunos.count { it.idade == idade && it.genero.equals("M", true) } }
        tabela.addCell(celulaPdfEscola(h.toString(), fHeader, negrito = true))
        tabela.addCell(celulaPdfEscola(m.toString(), fHeader, negrito = true))
    }
    tabela.addCell(celulaPdfEscola(somaEscolaH.toString(), fHeader, negrito = true))
    tabela.addCell(celulaPdfEscola(somaEscolaM.toString(), fHeader, negrito = true))
    tabela.addCell(celulaPdfEscola((somaEscolaH + somaEscolaM).toString(), fHeader, negrito = true))

    for (idade in idades) {
        val hm = turmas.sumOf { t -> t.alunos.count { it.idade == idade } }
        tabela.addCell(celulaPdfEscola(hm.toString(), fHeader, negrito = true, colspan = 2))
    }
    tabela.addCell(celulaPdfEscola((somaEscolaH + somaEscolaM).toString(), fHeader, negrito = true, colspan = 3))

    documento.add(tabela)
}

/* ════════════════════════════════════════════════════════════════════════
 * SECÇÃO 2 — ÓRFÃOS
 * Resumo (Pai/Mãe/Ambos × H/M/HM) + tabelas detalhadas por género
 * ════════════════════════════════════════════════════════════════════════ */

private fun celulaOrfaosEscola(
    tabela: PdfPTable,
    texto: String,
    fonte: Font,
    fundo: BaseColor,
    alinhamento: Int = Element.ALIGN_CENTER,
    colspan: Int = 1
) {
    tabela.addCell(PdfPCell(Phrase(texto, fonte)).apply {
        this.colspan        = colspan
        backgroundColor     = fundo
        borderColor         = PdfBordaCinza
        horizontalAlignment = alinhamento
        verticalAlignment   = Element.ALIGN_MIDDLE
        setPadding(4f)
    })
}

private fun adicionarSecaoOrfaosEscola(
    documento: Document,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>
) {
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, PdfPreto)
    val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 8f, PdfPreto)
    val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, PdfPreto)

    if (orfaosHomens.isEmpty() && orfaosMulheres.isEmpty()) {
        documento.add(Paragraph("Nenhum aluno órfão nesta escola.", fDado))
        return
    }

    // Resumo estatístico
    val tabelaResumo = PdfPTable(7).apply { widthPercentage = 100f; spacingAfter = 14f }

    celulaOrfaosEscola(tabelaResumo, "Órfãos só de Pai",  fHeader, PdfFundoCinza, colspan = 3)
    celulaOrfaosEscola(tabelaResumo, "Órfãos só de Mãe",  fHeader, PdfFundoCinza, colspan = 3)
    celulaOrfaosEscola(tabelaResumo, "Órfãos de Ambos",   fHeader, PdfFundoCinza, colspan = 3)
    celulaOrfaosEscola(tabelaResumo, "Total",              fHeader, PdfFundoCinza, colspan = 3)

    // linha H/M/HM × 4 grupos
    repeat(4) {
        celulaOrfaosEscola(tabelaResumo, "H",  fHeader, PdfFundoCinza)
        celulaOrfaosEscola(tabelaResumo, "M",  fHeader, PdfFundoCinza)
        celulaOrfaosEscola(tabelaResumo, "HM", fHeader, PdfFundoCinza)
    }

    // linha de dados
    val pai   = orfaosHomens.count { it.tipoOrfao == "Pai" }   to orfaosMulheres.count { it.tipoOrfao == "Pai" }
    val mae   = orfaosHomens.count { it.tipoOrfao == "Mãe" }   to orfaosMulheres.count { it.tipoOrfao == "Mãe" }
    val ambos = orfaosHomens.count { it.tipoOrfao == "Ambos" } to orfaosMulheres.count { it.tipoOrfao == "Ambos" }
    listOf(pai, mae, ambos).forEach { (h, m) ->
        celulaOrfaosEscola(tabelaResumo, h.toString(), fDado, PdfBranco)
        celulaOrfaosEscola(tabelaResumo, m.toString(), fDado, PdfBranco)
        celulaOrfaosEscola(tabelaResumo, (h + m).toString(), fDado, PdfBranco)
    }
    val totalH = pai.first + mae.first + ambos.first
    val totalM = pai.second + mae.second + ambos.second
    celulaOrfaosEscola(tabelaResumo, totalH.toString(), fDado, PdfBranco)
    celulaOrfaosEscola(tabelaResumo, totalM.toString(), fDado, PdfBranco)
    celulaOrfaosEscola(tabelaResumo, (totalH + totalM).toString(), fDado, PdfBranco)

    documento.add(tabelaResumo)

    // Tabelas detalhadas
    if (orfaosHomens.isNotEmpty()) {
        documento.add(Paragraph("Órfãos Masculinos (${orfaosHomens.size})", fTitulo).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 6f })
        documento.add(tabelaOrfaosDetalheEscola(orfaosHomens, fHeader, fDado))
        documento.add(Paragraph(" "))
    }
    if (orfaosMulheres.isNotEmpty()) {
        documento.add(Paragraph("Órfãos Femininos (${orfaosMulheres.size})", fTitulo).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 6f })
        documento.add(tabelaOrfaosDetalheEscola(orfaosMulheres, fHeader, fDado))
    }
}

private fun tabelaOrfaosDetalheEscola(alunos: List<Aluno>, fHeader: Font, fDado: Font): PdfPTable {
    val tabela = PdfPTable(4).apply {
        widthPercentage = 100f
        setWidths(floatArrayOf(0.1f, 0.5f, 0.15f, 0.25f))
        spacingAfter = 12f
    }
    listOf("Nº", "Nome", "Idade", "Tipo de Órfão").forEach { titulo ->
        tabela.addCell(PdfPCell(Phrase(titulo, fHeader)).apply {
            backgroundColor     = PdfFundoCinza
            borderColor         = PdfBordaCinza
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment   = Element.ALIGN_MIDDLE
            setPadding(4f)
        })
    }
    alunos.forEachIndexed { index, aluno ->
        fun cel(texto: String, alin: Int = Element.ALIGN_CENTER) = PdfPCell(Phrase(texto, fDado)).apply {
            backgroundColor     = PdfBranco
            borderColor         = PdfBordaCinza
            horizontalAlignment = alin
            verticalAlignment   = Element.ALIGN_MIDDLE
            setPadding(4f)
        }
        tabela.addCell(cel((index + 1).toString()))
        tabela.addCell(cel(aluno.nome, Element.ALIGN_LEFT))
        tabela.addCell(cel(aluno.idade.toString()))
        tabela.addCell(cel(aluno.tipoOrfao.ifEmpty { "Não especificado" }, Element.ALIGN_LEFT))
    }
    return tabela
}

/* ════════════════════════════════════════════════════════════════════════
 * SECÇÃO 3 — DEFICIENTES
 * Quadro de alunos + quadro "Número de Alunos por Tipo de Deficiência"
 * ════════════════════════════════════════════════════════════════════════ */

private fun celulaDeficienciaEscola(
    tabela: PdfPTable,
    texto: String,
    fonte: Font,
    fundo: BaseColor,
    alinhamento: Int = Element.ALIGN_CENTER,
    colspan: Int = 1,
    rowspan: Int = 1
) {
    tabela.addCell(PdfPCell(Phrase(texto, fonte)).apply {
        this.colspan        = colspan
        this.rowspan        = rowspan
        backgroundColor     = fundo
        borderColor         = PdfBordaCinza
        horizontalAlignment = alinhamento
        verticalAlignment   = Element.ALIGN_MIDDLE
        setPadding(4f)
    })
}

private fun adicionarSecaoDeficientesEscola(documento: Document, deficientes: List<Aluno>) {
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, PdfPreto)
    val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 8f, PdfPreto)
    val fBold   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, PdfPreto)
    val fSub    = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, PdfPreto)

    if (deficientes.isEmpty()) {
        documento.add(Paragraph("Nenhum aluno com deficiência nesta escola.", fDado))
        return
    }

    // Quadro de alunos
    documento.add(Paragraph("Quadro de Alunos", fSub).apply { alignment = Element.ALIGN_CENTER; spacingAfter = 8f })

    val tabelaAlunos = PdfPTable(5).apply { widthPercentage = 100f }
    try { tabelaAlunos.setWidths(floatArrayOf(0.8f, 3f, 0.8f, 1.2f, 2f)) } catch (_: Exception) { }

    listOf("Nº", "Nome", "Idade", "Gênero", "Tipo de Deficiência").forEach {
        celulaDeficienciaEscola(tabelaAlunos, it, fHeader, PdfFundoCinza)
    }
    deficientes.forEachIndexed { index, aluno ->
        celulaDeficienciaEscola(tabelaAlunos, (index + 1).toString(), fDado, PdfBranco)
        celulaDeficienciaEscola(tabelaAlunos, aluno.nome, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
        celulaDeficienciaEscola(tabelaAlunos, aluno.idade.toString(), fDado, PdfBranco)
        celulaDeficienciaEscola(tabelaAlunos, if (aluno.genero.equals("H", true)) "Masculino" else "Feminino", fDado, PdfBranco)
        celulaDeficienciaEscola(tabelaAlunos, aluno.tipoDeficiencia.ifEmpty { "Não especificado" }, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
    }
    documento.add(tabelaAlunos)
    documento.add(Paragraph("Total de Alunos: ${deficientes.size}", fDado).apply { alignment = Element.ALIGN_RIGHT; spacingBefore = 8f })
    documento.add(Paragraph(" "))

    // Quadro por tipo de deficiência
    documento.add(Paragraph("Número de Alunos por Tipo de Deficiência", fSub).apply { alignment = Element.ALIGN_CENTER; spacingAfter = 8f })

    val tabelaTipos = PdfPTable(5).apply { widthPercentage = 100f }

    celulaDeficienciaEscola(tabelaTipos, "Tipo de Deficiência", fHeader, PdfFundoCinza, rowspan = 2)
    celulaDeficienciaEscola(tabelaTipos, "Escola", fHeader, PdfFundoCinza, colspan = 2)
    celulaDeficienciaEscola(tabelaTipos, "Total", fHeader, PdfFundoCinza, colspan = 2)
    listOf("M", "HM", "M", "HM").forEach { celulaDeficienciaEscola(tabelaTipos, it, fHeader, PdfFundoCinza) }

    val tiposPredefinidos = listOf(
        "Defic. Visual (Cegueira)", "Defic. Auditiva (Surdez)",
        "Defic. Físico-Motora", "Deficiências Intelectuais",
        "Transtornos de Fala", "Hiperatividade",
        "Autismo", "Mais do que uma Deficiência"
    )
    val tiposReais  = deficientes.map { it.tipoDeficiencia }.distinct()
    val todosTipos  = (tiposPredefinidos + tiposReais).distinct()

    todosTipos.forEach { tipo ->
        val feminino = deficientes.count { it.tipoDeficiencia == tipo && it.genero.equals("M", true) }
        val total    = deficientes.count { it.tipoDeficiencia == tipo }
        if (total > 0 || tipo in tiposPredefinidos) {
            celulaDeficienciaEscola(tabelaTipos, tipo, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
            celulaDeficienciaEscola(tabelaTipos, feminino.toString(), fDado, PdfBranco)
            celulaDeficienciaEscola(tabelaTipos, total.toString(), fDado, PdfBranco)
            celulaDeficienciaEscola(tabelaTipos, feminino.toString(), fDado, PdfBranco)
            celulaDeficienciaEscola(tabelaTipos, total.toString(), fDado, PdfBranco)
        }
    }

    val totalFeminino = deficientes.count { it.genero.equals("M", true) }
    val totalGeral    = deficientes.size
    celulaDeficienciaEscola(tabelaTipos, "TOTAL", fBold, PdfFundoCinza)
    listOf(totalFeminino, totalGeral, totalFeminino, totalGeral).forEach {
        celulaDeficienciaEscola(tabelaTipos, it.toString(), fBold, PdfFundoCinza)
    }

    documento.add(tabelaTipos)
}

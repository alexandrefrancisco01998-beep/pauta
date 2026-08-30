package com.ap.pautaa.main.ui.alunos

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/* ════════════════════════════════════════════════════════════════════════
 *  MAPA DA TURMA — Estatísticas | Órfãos | Deficientes
 *  Substitui as antigas TotalsFragment/OrfaosFragment/DeficienciaFragment
 *  (cada uma virava a sua própria tela/Activity com o próprio botão de
 *  exportar PDF). Agora é uma única sub-tela dentro de AlunosScreen, com
 *  abas para cada seção e um único ExtendedFloatingActionButton que baixa
 *  um PDF com as três seções juntas.
 * ════════════════════════════════════════════════════════════════════════ */

private val abasMapaTurma = listOf("Estatísticas", "Órfãos", "Deficientes")

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MapaTurmaScreen(
    turmaId: Long,
    nomeTurma: String,
    nomeClasse: String,
    alunoHelper: AlunoHelper,
    alunosIniciais: List<Aluno> = emptyList()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var alunos by remember { mutableStateOf(alunosIniciais) }
    var carregando by remember { mutableStateOf(alunosIniciais.isEmpty()) }
    var exportandoPdf by remember { mutableStateOf(false) }

    LaunchedEffect(turmaId) {
        if (alunosIniciais.isEmpty()) {
            carregando = true
            alunos = withContext(Dispatchers.IO) { alunoHelper.getAlunosByDisciplina(turmaId) }
            carregando = false
        }
    }

    val homens      = remember(alunos) { alunos.filter { it.genero.equals("H", ignoreCase = true) } }
    val mulheres    = remember(alunos) { alunos.filter { it.genero.equals("M", ignoreCase = true) } }
    val orfaos      = remember(alunos) { alunos.filter { it.ehOrfao } }
    val orfaosH     = remember(orfaos) { orfaos.filter { it.genero.equals("H", ignoreCase = true) }.sortedBy { it.numero } }
    val orfaosM     = remember(orfaos) { orfaos.filter { it.genero.equals("M", ignoreCase = true) }.sortedBy { it.numero } }
    val deficientes = remember(alunos) { alunos.filter { it.temDeficiencia } }

    val criarDocumentoPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri == null) {
            exportandoPdf = false
            return@rememberLauncherForActivityResult
        }
        coroutineScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val arquivoTemp = File.createTempFile("mapa_turma", ".pdf", context.cacheDir)
                    gerarPdfMapaCompleto(
                        arquivo = arquivoTemp,
                        nomeTurma = nomeTurma,
                        nomeClasse = nomeClasse,
                        todosAlunos = alunos,
                        orfaosHomens = orfaosH,
                        orfaosMulheres = orfaosM,
                        deficientes = deficientes
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        arquivoTemp.inputStream().use { it.copyTo(out) }
                    }
                    arquivoTemp.delete()
                }
                Toast.makeText(context, "Mapa exportado com sucesso", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                exportandoPdf = false
            }
        }
    }

    fun baixarMapaCompleto() {
        exportandoPdf = true
        criarDocumentoPdfLauncher.launch(nomeMapaCompletoExportacao(nomeClasse, nomeTurma))
    }

    val pagerState = rememberPagerState(pageCount = { abasMapaTurma.size })

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { if (!exportandoPdf) baixarMapaCompleto() },
                icon = {
                    if (exportandoPdf) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    }
                },
                text = { Text(if (exportandoPdf) "A gerar..." else "Baixar Mapa Completo") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = pagerState.currentPage) {
                abasMapaTurma.forEachIndexed { index, titulo ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = { coroutineScope.launch { pagerState.animateScrollToPage(index) } },
                        text = { Text(titulo) }
                    )
                }
            }

            if (carregando) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (page) {
                        0 -> AbaEstatisticas(
                            homens = homens.size,
                            mulheres = mulheres.size,
                            totalAlunos = alunos.size,
                            alunos = alunos
                        )
                        1 -> AbaOrfaos(orfaosHomens = orfaosH, orfaosMulheres = orfaosM)
                        2 -> AbaDeficientes(alunos = deficientes)
                    }
                }
            }
        }
    }
}

/* ── ABA 1: ESTATÍSTICAS ─────────────────────────────────────────────── */

@Composable
private fun AbaEstatisticas(
    homens: Int,
    mulheres: Int,
    totalAlunos: Int,
    alunos: List<Aluno>
) {
    val idadesGenero = remember(alunos) {
        alunos.groupBy { it.idade }
            .mapValues { (_, lista) ->
                lista.count { it.genero.equals("H", true) } to lista.count { it.genero.equals("M", true) }
            }
    }
    val idadesComAlunos = remember(idadesGenero) { idadesGenero.keys.sorted() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CardTotal(modifier = Modifier.weight(1f), valor = mulheres, label = "MULHERES", cor = MaterialTheme.colorScheme.error)
            CardTotal(modifier = Modifier.weight(1f), valor = homens, label = "HOMENS", cor = MaterialTheme.colorScheme.primary)
        }
        Text(
            "Total de alunos: $totalAlunos",
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        if (idadesComAlunos.isNotEmpty()) {
            Text(
                "Distribuição por idade",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            val horizScroll = rememberScrollState()
            Column(Modifier.horizontalScroll(horizScroll).padding(horizontal = 16.dp)) {
                Row {
                    CelulaTabela("Idade", 90.dp, header = true)
                    idadesComAlunos.forEach { CelulaTabela("$it anos", 70.dp, header = true) }
                }
                Row {
                    CelulaTabela("H", 90.dp, header = true)
                    idadesComAlunos.forEach { CelulaTabela((idadesGenero[it]?.first ?: 0).toString(), 70.dp) }
                }
                Row {
                    CelulaTabela("M", 90.dp, header = true)
                    idadesComAlunos.forEach { CelulaTabela((idadesGenero[it]?.second ?: 0).toString(), 70.dp) }
                }
            }
            Spacer(Modifier.height(24.dp))
        } else {
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CardTotal(modifier: Modifier = Modifier, valor: Int, label: String, cor: Color) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = cor.copy(alpha = 0.1f)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(valor.toString(), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = cor)
            Text(label, fontSize = 12.sp, color = cor, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun CelulaTabela(texto: String, largura: androidx.compose.ui.unit.Dp, header: Boolean = false) {
    Box(
        modifier = Modifier
            .width(largura)
            .padding(2.dp)
            .background(
                if (header) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
                RoundedCornerShape(4.dp)
            )
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            texto,
            fontSize = 12.sp,
            fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center
        )
    }
}

/* ── ABA 2: ÓRFÃOS ────────────────────────────────────────────────────── */

@Composable
private fun AbaOrfaos(orfaosHomens: List<Aluno>, orfaosMulheres: List<Aluno>) {
    if (orfaosHomens.isEmpty() && orfaosMulheres.isEmpty()) {
        EstadoVazioMapa("Nenhum aluno órfão nesta turma")
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (orfaosHomens.isNotEmpty()) {
            Text("Órfãos Masculinos (${orfaosHomens.size})", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            TabelaAlunosSimples(orfaosHomens) { it.tipoOrfao.ifEmpty { "Não especificado" } }
            Spacer(Modifier.height(16.dp))
        }
        if (orfaosMulheres.isNotEmpty()) {
            Text("Órfãos Femininos (${orfaosMulheres.size})", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            TabelaAlunosSimples(orfaosMulheres) { it.tipoOrfao.ifEmpty { "Não especificado" } }
        }
    }
}

/* ── ABA 3: DEFICIENTES ──────────────────────────────────────────────── */

@Composable
private fun AbaDeficientes(alunos: List<Aluno>) {
    if (alunos.isEmpty()) {
        EstadoVazioMapa("Nenhum aluno com deficiência nesta turma")
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Total: ${alunos.size}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        TabelaAlunosSimples(alunos) { it.tipoDeficiencia.ifEmpty { "Não especificado" } }
    }
}

/* ── COMPONENTES PARTILHADOS ─────────────────────────────────────────── */

@Composable
private fun TabelaAlunosSimples(alunos: List<Aluno>, observacao: (Aluno) -> String) {
    Column {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Text("Nº", Modifier.weight(0.15f).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Nome", Modifier.weight(0.45f).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Idade", Modifier.weight(0.15f).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Tipo", Modifier.weight(0.25f).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        alunos.forEachIndexed { index, aluno ->
            Row(
                Modifier.fillMaxWidth().background(
                    if (index % 2 == 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Text(aluno.numero.toString(), Modifier.weight(0.15f).padding(8.dp), fontSize = 12.sp)
                Text(aluno.nome, Modifier.weight(0.45f).padding(8.dp), fontSize = 12.sp)
                Text("${aluno.idade}", Modifier.weight(0.15f).padding(8.dp), fontSize = 12.sp)
                Text(observacao(aluno), Modifier.weight(0.25f).padding(8.dp), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun EstadoVazioMapa(mensagem: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(mensagem, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

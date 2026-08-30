package com.ap.pautaa.main.ui.alunos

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
 *  Substitui as antigas TotalsFragment/OrfaosFragment/DeficienciaFragment.
 *  É conteúdo puro (sem Scaffold/TopBar/FAB próprios) — desenhado dentro
 *  do mesmo container/Scaffold de AlunosScreen quando a pílula "Idade"
 *  está selecionada, para que o cabeçalho (busca + pílulas) permaneça
 *  fixo e nenhuma navegação para outra tela aconteça.
 * ════════════════════════════════════════════════════════════════════════ */

private val abasMapaTurma = listOf("Estatísticas", "Órfãos", "Deficientes")

/**
 * Estado do Mapa da Turma, elevado para AlunosScreen poder controlar o
 * FAB "Baixar Mapa Completo" a partir de fora (o FAB fica no Scaffold de
 * AlunosScreen, não aqui, já que o container/cabeçalho é o mesmo).
 */
@Composable
fun rememberMapaTurmaState(
    turmaId: Long,
    alunoHelper: AlunoHelper,
    alunosIniciais: List<Aluno>
): MapaTurmaState {
    var alunos by remember { mutableStateOf(alunosIniciais) }
    var carregando by remember { mutableStateOf(alunosIniciais.isEmpty()) }

    LaunchedEffect(turmaId) {
        if (alunosIniciais.isEmpty()) {
            carregando = true
            alunos = withContext(Dispatchers.IO) { alunoHelper.getAlunosByDisciplina(turmaId) }
            carregando = false
        }
    }
    LaunchedEffect(alunosIniciais) {
        if (alunosIniciais.isNotEmpty()) alunos = alunosIniciais
    }

    val orfaos      = remember(alunos) { alunos.filter { it.ehOrfao } }
    val orfaosH     = remember(orfaos) { orfaos.filter { it.genero.equals("H", ignoreCase = true) }.sortedBy { it.numero } }
    val orfaosM     = remember(orfaos) { orfaos.filter { it.genero.equals("M", ignoreCase = true) }.sortedBy { it.numero } }
    val deficientes = remember(alunos) { alunos.filter { it.temDeficiencia } }

    return remember(alunos, carregando, orfaosH, orfaosM, deficientes) {
        MapaTurmaState(alunos, carregando, orfaosH, orfaosM, deficientes)
    }
}

data class MapaTurmaState(
    val alunos: List<Aluno>,
    val carregando: Boolean,
    val orfaosHomens: List<Aluno>,
    val orfaosMulheres: List<Aluno>,
    val deficientes: List<Aluno>
)

/** Gera e salva o PDF do mapa completo — chamado pelo FAB em AlunosScreen. */
fun exportarMapaCompleto(
    context: android.content.Context,
    uri: Uri,
    nomeTurma: String,
    nomeClasse: String,
    estado: MapaTurmaState
) {
    val arquivoTemp = File.createTempFile("mapa_turma", ".pdf", context.cacheDir)
    gerarPdfMapaCompleto(
        arquivo = arquivoTemp,
        nomeTurma = nomeTurma,
        nomeClasse = nomeClasse,
        todosAlunos = estado.alunos,
        orfaosHomens = estado.orfaosHomens,
        orfaosMulheres = estado.orfaosMulheres,
        deficientes = estado.deficientes
    )
    context.contentResolver.openOutputStream(uri)?.use { out ->
        arquivoTemp.inputStream().use { it.copyTo(out) }
    }
    arquivoTemp.delete()
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MapaTurmaConteudo(
    estado: MapaTurmaState,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { abasMapaTurma.size })

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = pagerState.currentPage) {
            abasMapaTurma.forEachIndexed { index, titulo ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = { coroutineScope.launch { pagerState.animateScrollToPage(index) } },
                    text = { Text(titulo) }
                )
            }
        }

        if (estado.carregando) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> AbaEstatisticas(alunos = estado.alunos)
                    1 -> AbaOrfaos(orfaosHomens = estado.orfaosHomens, orfaosMulheres = estado.orfaosMulheres)
                    2 -> AbaDeficientes(alunos = estado.deficientes)
                }
            }
        }
    }
}

/* ── ABA 1: ESTATÍSTICAS ─────────────────────────────────────────────── */
/* Tabela de idades reproduzida exatamente como no antigo TotalsFragment
 * (TabelaIdades/Celula), incluindo cores e dimensões fixas do original. */

private val TabIdadeColorTextSecondary = androidx.compose.ui.graphics.Color(0xFF546E7A)
private val TabIdadeColorSurface       = androidx.compose.ui.graphics.Color(0xFFFFFFFF)
private val TabIdadeColorPrimaryDark   = androidx.compose.ui.graphics.Color(0xFF0D47A1)
private val TabIdadeColorError         = androidx.compose.ui.graphics.Color(0xFFD32F2F)
private val TabIdadeCellBorder         = androidx.compose.ui.graphics.Color(0xFFB0BEC5)

private val TAB_IDADE_ROW_H   = 36.dp
private val TAB_IDADE_LABEL_W = 90.dp
private val TAB_IDADE_COL_W   = 52.dp

@Composable
private fun AbaEstatisticas(
    alunos: List<Aluno>
) {
    val idadesGenero = remember(alunos) {
        alunos.groupBy { it.idade }
            .mapValues { (_, lista) ->
                lista.count { it.genero.equals("H", true) } to lista.count { it.genero.equals("M", true) }
            }
    }
    val idades = remember(idadesGenero) { idadesGenero.keys.sorted() }

    if (idades.isEmpty()) {
        EstadoVazioMapa("Sem dados de idade para esta turma")
        return
    }

    val vertScroll  = rememberScrollState()
    val horizScroll = rememberScrollState()

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .verticalScroll(vertScroll)
                .horizontalScroll(horizScroll)
        ) {
            // ── Linha 1: CLASSE | IDADE DOS ALUNOS EM ANOS ──────────────
            Row {
                CelulaIdade(
                    texto = "CLASSE", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
                CelulaIdade(
                    texto = "IDADE DOS ALUNOS EM ANOS", largura = TAB_IDADE_COL_W * idades.size * 2, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
            }
            // ── Linha 2: CLASSE | XX anos (cada idade ocupa 2 colunas) ──
            Row {
                CelulaIdade(
                    texto = "CLASSE", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
                for (idade in idades) {
                    CelulaIdade(
                        texto = if (idade <= 9) "0$idade anos" else "$idade anos",
                        largura = TAB_IDADE_COL_W * 2, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                    )
                }
            }
            // ── Linha 3: vazio | H  M  H  M … ────────────────────────────
            Row {
                CelulaIdade(
                    texto = "", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface
                )
                for (i in idades.indices) {
                    CelulaIdade(
                        texto = "H", largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                    )
                    CelulaIdade(
                        texto = "M", largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                    )
                }
            }
            // ── Linha 4: ALUNOS | valores H / M por idade ────────────────
            Row {
                CelulaIdade(
                    texto = "ALUNOS", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorSurface, corTexto = TabIdadeColorTextSecondary, negrito = true
                )
                for (idade in idades) {
                    val (h, m) = idadesGenero[idade] ?: (0 to 0)
                    CelulaIdade(
                        texto = h.toString(), largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorSurface, corTexto = TabIdadeColorPrimaryDark
                    )
                    CelulaIdade(
                        texto = m.toString(), largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorSurface, corTexto = TabIdadeColorError
                    )
                }
            }
            // ── Linha 5: TOTAL | H+M por idade (cada um ocupa 2 colunas) ─
            Row {
                CelulaIdade(
                    texto = "TOTAL", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
                for (idade in idades) {
                    val (h, m) = idadesGenero[idade] ?: (0 to 0)
                    CelulaIdade(
                        texto = (h + m).toString(), largura = TAB_IDADE_COL_W * 2, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                    )
                }
            }
            // ── Linha 6: TOTAL GERAL | total único abrangendo tudo ───────
            Row {
                CelulaIdade(
                    texto = "TOTAL GERAL", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
                CelulaIdade(
                    texto = alunos.size.toString(), largura = TAB_IDADE_COL_W * idades.size * 2, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
            }
        }
    }
}

@Composable
private fun CelulaIdade(
    texto: String,
    largura: androidx.compose.ui.unit.Dp,
    altura: androidx.compose.ui.unit.Dp,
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

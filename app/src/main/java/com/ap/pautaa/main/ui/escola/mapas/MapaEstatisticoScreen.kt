package com.ap.pautaa.escola.mapas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.escola.EscolaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/* ════════════════════════════════════════════════════════════════════════
 *  MAPA ESTATÍSTICO DA ESCOLA — todas as turmas numa única grelha,
 *  empilhadas (cada turma contribui um par de linhas ALUNOS/TOTAL).
 *
 *  Dados 100% locais: as turmas vêm de EscolaViewModel.obterTurmas()
 *  (já carregadas quando o professor passou por EscolaScreen) e, para
 *  cada turma, os alunos são lidos do SQLite local via
 *  AlunoHelper.getAlunosByDisciplina(turmaId) — o mesmo helper que
 *  AlunosScreen/MapaTurmaScreen já usam. Não há chamada a Cloud
 *  Functions aqui: nenhum PDF/Excel é gerado no servidor, é só a
 *  grelha, montada a partir do que já existe no dispositivo.
 * ════════════════════════════════════════════════════════════════════════ */

private data class LinhaEstatisticaLocal(
    val turmaId: Long,
    val turmaNome: String,
    val classe: String,
    val totalAlunos: Int,
    val idadesGenero: Map<Int, ParIdadeGenero>
)

@Composable
fun MapaEstatisticoScreen(
    escolaId: String,
    onVoltar: () -> Unit,
    escolaViewModel: EscolaViewModel = viewModel()
) {
    val context = LocalContext.current

    var carregando by remember { mutableStateOf(true) }
    var linhas by remember { mutableStateOf<List<LinhaEstatisticaLocal>>(emptyList()) }

    LaunchedEffect(escolaId) {
        carregando = true
        linhas = withContext(Dispatchers.IO) {
            val alunoHelper = AlunoHelper(context)
            escolaViewModel.obterTurmas().mapNotNull { sala ->
                val turmaId = sala.id.toLongOrNull() ?: return@mapNotNull null
                val alunosDaTurma = alunoHelper.getAlunosByDisciplina(turmaId)

                val idadesGenero = alunosDaTurma.groupBy { it.idade }
                    .mapValues { (_, lista) ->
                        ParIdadeGenero(
                            homens = lista.count { it.genero.equals("H", ignoreCase = true) },
                            mulheres = lista.count { it.genero.equals("M", ignoreCase = true) }
                        )
                    }

                LinhaEstatisticaLocal(
                    turmaId = turmaId,
                    turmaNome = sala.nome,
                    classe = sala.classe,
                    totalAlunos = alunosDaTurma.size,
                    idadesGenero = idadesGenero
                )
            }
        }
        carregando = false
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (carregando) {
                CarregandoMapa()
            } else {
                ConteudoMapaEstatistico(
                    escolaNome = escolaViewModel.obterEscolaAtual()?.nome.orEmpty(),
                    turmas = linhas
                )
            }
        }
    }
}

@Composable
private fun ConteudoMapaEstatistico(escolaNome: String, turmas: List<LinhaEstatisticaLocal>) {
    val totalAlunos = remember(turmas) { turmas.sumOf { it.totalAlunos } }
    val totalHomens = remember(turmas) { turmas.sumOf { turma -> turma.idadesGenero.values.sumOf { it.homens } } }
    val totalMulheres = remember(turmas) { turmas.sumOf { turma -> turma.idadesGenero.values.sumOf { it.mulheres } } }

    Column(modifier = Modifier.fillMaxSize()) {
        // ── Cabeçalho: nome da escola + resumo geral ────────────────────
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = escolaNome,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Total: $totalAlunos   Homens: $totalHomens   Mulheres: $totalMulheres",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (turmas.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Nenhuma turma com alunos cadastrados nesta escola.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp)
                )
            }
            return
        }

        // ── Grelha única — todas as turmas da escola empilhadas ─────────
        GrelhaIdadesEscola(turmas = turmas)
    }
}

/* ── GRELHA DE IDADES DA ESCOLA ───────────────────────────────────────────
 * Todas as turmas empilhadas numa única grelha contínua: colunas de idade
 * únicas (união das idades de todas as turmas da escola) e, para cada
 * turma, um par de linhas ALUNOS/TOTAL — mesma estrutura visual da grelha
 * de uma turma só em MapaTurmaScreen.kt, repetida turma após turma, com
 * uma linha TOTAL GERAL ao final somando a escola inteira. ─────────────── */

private val TabIdadeColorTextSecondary = androidx.compose.ui.graphics.Color(0xFF546E7A)
private val TabIdadeColorSurface = androidx.compose.ui.graphics.Color(0xFFFFFFFF)
private val TabIdadeColorPrimaryDark = androidx.compose.ui.graphics.Color(0xFF0D47A1)
private val TabIdadeColorError = androidx.compose.ui.graphics.Color(0xFFD32F2F)
private val TabIdadeCellBorder = androidx.compose.ui.graphics.Color(0xFFB0BEC5)

private val TAB_IDADE_ROW_H = 36.dp
private val TAB_IDADE_LABEL_W = 90.dp
private val TAB_IDADE_COL_W = 52.dp

@Composable
private fun GrelhaIdadesEscola(turmas: List<LinhaEstatisticaLocal>) {
    // União de todas as idades presentes em qualquer turma da escola —
    // as colunas são as mesmas para todas as turmas, mesmo que uma turma
    // não tenha nenhum aluno numa dada idade (célula fica com "0").
    val idades = remember(turmas) {
        turmas.flatMap { it.idadesGenero.keys }.distinct().sorted()
    }

    if (idades.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Sem dados de idade nesta escola",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val totalGeral = remember(turmas) { turmas.sumOf { it.totalAlunos } }

    val vertScroll = rememberScrollState()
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
            // ── Linha 2: vazio | XX anos (cada idade ocupa 2 colunas) ───
            Row {
                CelulaIdade(
                    texto = "", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface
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
            // ── Um par ALUNOS/TOTAL por turma ────────────────────────────
            for (turma in turmas) {
                val rotulo = turma.classe.ifBlank { turma.turmaNome }

                // Linha ALUNOS da turma: valores H / M por idade
                Row {
                    CelulaIdade(
                        texto = "ALUNOS\n$rotulo", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorSurface, corTexto = TabIdadeColorTextSecondary, negrito = true
                    )
                    for (idade in idades) {
                        val par = turma.idadesGenero[idade] ?: ParIdadeGenero()
                        CelulaIdade(
                            texto = par.homens.toString(), largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                            bg = TabIdadeColorSurface, corTexto = TabIdadeColorPrimaryDark
                        )
                        CelulaIdade(
                            texto = par.mulheres.toString(), largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                            bg = TabIdadeColorSurface, corTexto = TabIdadeColorError
                        )
                    }
                }
                // Linha TOTAL da turma: H+M por idade (cada um ocupa 2 colunas)
                Row {
                    CelulaIdade(
                        texto = "TOTAL\n$rotulo", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                    )
                    for (idade in idades) {
                        val par = turma.idadesGenero[idade] ?: ParIdadeGenero()
                        CelulaIdade(
                            texto = (par.homens + par.mulheres).toString(), largura = TAB_IDADE_COL_W * 2, altura = TAB_IDADE_ROW_H,
                            bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                        )
                    }
                }
            }
            // ── Linha final: TOTAL GERAL | soma de todas as turmas ───────
            Row {
                CelulaIdade(
                    texto = "TOTAL GERAL", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
                CelulaIdade(
                    texto = totalGeral.toString(), largura = TAB_IDADE_COL_W * idades.size * 2, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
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
private fun CarregandoMapa() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text("Gerando mapa estatístico...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

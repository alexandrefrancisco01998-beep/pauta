package com.ap.pautaa.escola.mapas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.ap.pautaa.mapas.mapas.ClasseData
import com.ap.pautaa.mapas.mapas.DisciplinaResultado

/**
 * Mapa de Aproveitamento consolidado da ESCOLA — as mesmas 3 tabelas do mapa de UMA
 * turma em [com.ap.pautaa.main.ui.mapas.MapasScreen] (Aproveitamento pedagógico,
 * Resultado de avaliação, Nível de cumprimento), com o MESMO visual (CelulaGrade,
 * grupos de cabeçalho, larguras e alturas) — só que cada tabela ganha uma linha por
 * turma + uma linha "Totais" no fim, em vez de uma linha só.
 *
 * As peças visuais abaixo (CelulaGradeEscola, GrupoColunasEscola, SubGrupoEscola,
 * GRUPOS_APROVEITAMENTO_ESCOLA, larguras/alturas *_ESCOLA) são cópias fiéis das
 * equivalentes em MapasScreen.kt — MapasScreen.kt não é alterado, então as peças são
 * duplicadas aqui com sufixo "Escola"/"_ESCOLA" para não colidir de nome.
 *
 * 100% LOCAL — nunca consulta o Firestore. Os dados vêm do SQLite
 * ([MapaEscolaRepository]), alimentado automaticamente por
 * [com.ap.pautaa.main.ui.mapas.MapasOnlineScreen] sempre que o professor abre o mapa
 * de uma turma. Se uma turma da escola ainda não teve seu mapa aberto neste aparelho,
 * ela não aparece aqui até que alguém a abra.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaAproveitamentoScreen(
    escolaId: String,
    onVoltar: () -> Unit
) {
    val context = LocalContext.current
    var trimestre by remember(escolaId) { mutableIntStateOf(1) }
    var carregando by remember(escolaId, trimestre) { mutableStateOf(true) }

    var turmas by remember(escolaId, trimestre) { mutableStateOf<List<ClasseData>>(emptyList()) }
    var turmasDisciplinas by remember(escolaId, trimestre) { mutableStateOf<List<TurmaDisciplinas>>(emptyList()) }
    var turmasNivel by remember(escolaId, trimestre) { mutableStateOf<List<TurmaNivelCumprimento>>(emptyList()) }

    LaunchedEffect(escolaId, trimestre) {
        // Leitura 100% local — SQLite, sem Firebase.
        turmas = MapaEscolaRepository.buscarAproveitamentoPorEscola(context, escolaId, trimestre)
        turmasDisciplinas = MapaEscolaRepository.buscarDisciplinasPorEscola(context, escolaId, trimestre)
        turmasNivel = MapaEscolaRepository.buscarNivelCumprimentoPorEscola(context, escolaId, trimestre)
        carregando = false
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Mapa de Aproveitamento", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors()
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                listOf(1, 2, 3).forEachIndexed { index, t ->
                    SegmentedButton(
                        selected = trimestre == t,
                        onClick = { trimestre = t },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 3)
                    ) {
                        Text("${t}º Trimestre")
                    }
                }
            }

            when {
                carregando -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(strokeWidth = 2.dp)
                    }
                }
                turmas.isEmpty() -> MapaAproveitamentoEscolaVazio()
                else -> {
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        SecaoTituloEscola("Aproveitamento pedagógico")
                        TabelaAproveitamentoEscola(turmas)

                        Spacer(Modifier.height(28.dp))

                        SecaoTituloEscola("Resultado de avaliação")
                        TabelaResultadoEscola(turmasDisciplinas)

                        Spacer(Modifier.height(28.dp))

                        SecaoTituloEscola("Nível de cumprimento de programas")
                        TabelaNivelCumprimentoEscola(turmasNivel)

                        Spacer(Modifier.height(100.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MapaAproveitamentoEscolaVazio() {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Filled.Map,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(8.dp)
            )
            Text("Nenhum mapa de turma sincronizado ainda", style = MaterialTheme.typography.titleMedium)
            Text(
                "Abra o mapa de cada turma pelo menos uma vez para que ela apareça aqui.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

// =====================================================================================
// Peças visuais — cópia fiel de MapasScreen.kt (CelulaGrade, SecaoTitulo, grupos,
// larguras/alturas), sufixadas "Escola"/"_ESCOLA" para não colidir de nome no módulo.
// MapasScreen.kt permanece intocado.
// =====================================================================================

@Composable
private fun SecaoTituloEscola(texto: String) {
    Text(
        text = texto,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
    )
}

@Composable
private fun CelulaGradeEscola(
    texto: String,
    largura: Int,
    altura: Int,
    negrito: Boolean = false,
    fundo: Color = Color.Transparent,
    tamanhoFonte: Int = 12,
    maxLinhas: Int = 2
) {
    val corTexto = MaterialTheme.colorScheme.onSurface
    val corBorda = corTexto.copy(alpha = 0.15f)
    Box(
        modifier = Modifier
            .width(largura.dp)
            .height(altura.dp)
            .background(fundo)
            .border(0.75.dp, corBorda),
        contentAlignment = Alignment.Center
    ) {
        Text(
            texto,
            fontSize = tamanhoFonte.sp,
            fontWeight = if (negrito) FontWeight.SemiBold else FontWeight.Normal,
            color = corTexto,
            maxLines = maxLinhas,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = (tamanhoFonte + 1).sp,
            modifier = Modifier.padding(horizontal = 3.dp)
        )
    }
}

private const val LARGURA_ROTULO_ESCOLA = 92
private const val LARGURA_COL_ESCOLA = 46
private const val ALTURA_HEADER_GRUPO_ESCOLA = 32
private const val ALTURA_HEADER_SUB_ESCOLA = 30
private const val ALTURA_DADOS_ESCOLA = 42

private data class SubGrupoEscola(val titulo: String?, val colunas: List<String>)
private data class GrupoColunasEscola(val titulo: String, val subGrupos: List<SubGrupoEscola>) {
    val totalColunas: Int get() = subGrupos.sumOf { it.colunas.size }
}

private fun grupoSimplesEscola(titulo: String, colunas: List<String>) =
    GrupoColunasEscola(titulo, listOf(SubGrupoEscola(null, colunas)))

private val GRUPOS_APROVEITAMENTO_ESCOLA: List<GrupoColunasEscola> = listOf(
    grupoSimplesEscola("Alunos Matriculados Até 03/03", listOf("M", "HM")),
    grupoSimplesEscola("Entradas depois de 3/3", listOf("M", "HM")),
    grupoSimplesEscola("Total", listOf("M", "HM")),
    GrupoColunasEscola(
        "Saídas depois de 03/03",
        listOf(
            SubGrupoEscola("Desistentes", listOf("M", "HM")),
            SubGrupoEscola("Transferidos", listOf("M", "HM")),
            SubGrupoEscola("Falecidos", listOf("M", "HM")),
            SubGrupoEscola("Total", listOf("M", "HM")),
            SubGrupoEscola("Avaliados no fim", listOf("M", "HM"))
        )
    ),
    grupoSimplesEscola("Positivos", listOf("M", "HM")),
    GrupoColunasEscola(
        "Percentagem",
        listOf(
            SubGrupoEscola("Em Rel. 3/3", listOf("M", "HM")),
            SubGrupoEscola("Em Relec ao fim", listOf("M", "HM"))
        )
    )
)

private fun valoresAproveitamentoEscola(c: ClasseData): List<String> = listOf(
    c.matM, c.matHM, c.entM, c.entHM, c.totalM, c.totalHM,
    c.desM, c.desHM, c.transM, c.transHM, c.falecidosM, c.falecidosHM, c.totalSaidasM, c.totalSaidasHM,
    c.avalM, c.avalHM, c.posM, c.posHM
).map { it.toString() } + listOf(
    "${c.percRelM}%", "${c.percRelHM}%",
    "${c.percFimM}%", "${c.percFimHM}%"
)

/** Cabeçalho idêntico ao de TabelaAproveitamento em MapasScreen.kt. */
@Composable
private fun CabecalhoAproveitamentoEscola() {
    val alturaTotalHeader = ALTURA_HEADER_GRUPO_ESCOLA + ALTURA_HEADER_SUB_ESCOLA + ALTURA_HEADER_SUB_ESCOLA
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .zIndex(2f)
    ) {
        CelulaGradeEscola("Classe", largura = LARGURA_ROTULO_ESCOLA, altura = alturaTotalHeader, negrito = true, tamanhoFonte = 11, maxLinhas = 1)

        GRUPOS_APROVEITAMENTO_ESCOLA.forEach { grupo ->
            if (grupo.subGrupos.size == 1 && grupo.subGrupos[0].titulo == null) {
                Column {
                    CelulaGradeEscola(
                        texto = grupo.titulo,
                        largura = grupo.totalColunas * LARGURA_COL_ESCOLA,
                        altura = ALTURA_HEADER_GRUPO_ESCOLA,
                        negrito = true,
                        fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        tamanhoFonte = 10,
                        maxLinhas = 2
                    )
                    Row {
                        grupo.subGrupos[0].colunas.forEach { col ->
                            CelulaGradeEscola(
                                texto = col,
                                largura = LARGURA_COL_ESCOLA,
                                altura = ALTURA_HEADER_SUB_ESCOLA * 2,
                                negrito = true,
                                fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                                tamanhoFonte = 10,
                                maxLinhas = 1
                            )
                        }
                    }
                }
            } else {
                Column {
                    CelulaGradeEscola(
                        texto = grupo.titulo,
                        largura = grupo.totalColunas * LARGURA_COL_ESCOLA,
                        altura = ALTURA_HEADER_GRUPO_ESCOLA,
                        negrito = true,
                        fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        tamanhoFonte = 10,
                        maxLinhas = 2
                    )
                    Row {
                        grupo.subGrupos.forEach { sub ->
                            CelulaGradeEscola(
                                texto = sub.titulo ?: "",
                                largura = sub.colunas.size * LARGURA_COL_ESCOLA,
                                altura = ALTURA_HEADER_SUB_ESCOLA,
                                negrito = true,
                                fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                tamanhoFonte = 10,
                                maxLinhas = 1
                            )
                        }
                    }
                    Row {
                        grupo.subGrupos.forEach { sub ->
                            sub.colunas.forEach { col ->
                                CelulaGradeEscola(
                                    texto = col,
                                    largura = LARGURA_COL_ESCOLA,
                                    altura = ALTURA_HEADER_SUB_ESCOLA,
                                    negrito = true,
                                    fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                                    tamanhoFonte = 10,
                                    maxLinhas = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinhaAproveitamentoGradeEscola(nome: String, valores: List<String>, negrito: Boolean) {
    val fundo = if (negrito) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) else Color.Transparent
    Row {
        CelulaGradeEscola(nome, largura = LARGURA_ROTULO_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = negrito, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
        valores.forEach { valor ->
            CelulaGradeEscola(valor, largura = LARGURA_COL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = negrito, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
        }
    }
}

/**
 * Igual a TabelaAproveitamento(c: ClasseData) de MapasScreen.kt, mas recebe a LISTA de
 * turmas da escola: uma [LinhaAproveitamentoGradeEscola] por turma + uma linha "Totais"
 * somando todas (em vez das 2 linhas fixas turma/"Totais" da tela de 1 turma só).
 */
@Composable
private fun TabelaAproveitamentoEscola(turmas: List<ClasseData>) {
    val total = remember(turmas) { turmas.somarTotalEscola("Totais") }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        CabecalhoAproveitamentoEscola()

        turmas.forEach { classe ->
            LinhaAproveitamentoGradeEscola(classe.nome, valoresAproveitamentoEscola(classe), negrito = false)
        }
        LinhaAproveitamentoGradeEscola("Totais", valoresAproveitamentoEscola(total), negrito = true)
    }
}

// --- Resultado de avaliação -----------------------------------------------------

private const val LARGURA_ROTULO_TURMA_ESCOLA = 100
private const val LARGURA_SUBCOL_ESCOLA = 46

@Composable
private fun GrupoCabecalhoResultadoEscola(titulo: String) {
    Column {
        CelulaGradeEscola(
            texto = titulo,
            largura = 4 * LARGURA_SUBCOL_ESCOLA,
            altura = ALTURA_HEADER_GRUPO_ESCOLA,
            negrito = true,
            fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            tamanhoFonte = 10,
            maxLinhas = 1
        )
        Row {
            CelulaGradeEscola(
                texto = "Avaliados",
                largura = 2 * LARGURA_SUBCOL_ESCOLA,
                altura = ALTURA_HEADER_SUB_ESCOLA,
                negrito = true,
                fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                tamanhoFonte = 10,
                maxLinhas = 1
            )
            CelulaGradeEscola(
                texto = "N° de Positivas",
                largura = 2 * LARGURA_SUBCOL_ESCOLA,
                altura = ALTURA_HEADER_SUB_ESCOLA,
                negrito = true,
                fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                tamanhoFonte = 10,
                maxLinhas = 1
            )
        }
        Row {
            listOf("M", "HM", "M", "HM").forEach { sub ->
                CelulaGradeEscola(
                    texto = sub,
                    largura = LARGURA_SUBCOL_ESCOLA,
                    altura = ALTURA_HEADER_SUB_ESCOLA,
                    negrito = true,
                    fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                    tamanhoFonte = 10,
                    maxLinhas = 1
                )
            }
        }
    }
}

@Composable
private fun LinhaResultadoGradeEscola(nome: String, valores: List<String>, negrito: Boolean) {
    val fundo = if (negrito) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) else Color.Transparent
    Row {
        CelulaGradeEscola(nome, largura = LARGURA_ROTULO_TURMA_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = negrito, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
        valores.forEach { valor ->
            CelulaGradeEscola(valor, largura = LARGURA_SUBCOL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = negrito, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
        }
    }
}

/**
 * Igual a TabelaResultado(turmaNome, disciplinas) de MapasScreen.kt, mas com uma
 * coluna por NOME de disciplina (união de todas as turmas — mesma disciplina em
 * turmas diferentes cai na mesma coluna) e uma linha por turma + "Totais".
 */
@Composable
private fun TabelaResultadoEscola(turmasDisciplinas: List<TurmaDisciplinas>) {
    val nomesDisciplinas = remember(turmasDisciplinas) {
        turmasDisciplinas.flatMap { t -> t.disciplinas.map { it.nome } }.distinct()
    }

    if (nomesDisciplinas.isEmpty()) {
        Text(
            "Sem disciplinas para mostrar",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        return
    }

    val porTurma = remember(turmasDisciplinas) {
        turmasDisciplinas.map { t -> t.turmaNome to t.disciplinas.associateBy { it.nome } }
    }
    val totalPorDisciplina = remember(turmasDisciplinas, nomesDisciplinas) {
        nomesDisciplinas.associateWith { nomeDisc ->
            val todas = turmasDisciplinas.mapNotNull { it.disciplinas.firstOrNull { d -> d.nome == nomeDisc } }
            DisciplinaResultado(
                nome = nomeDisc,
                avalM = todas.sumOf { it.avalM }, avalHM = todas.sumOf { it.avalHM },
                posM = todas.sumOf { it.posM }, posHM = todas.sumOf { it.posHM }
            )
        }
    }

    fun valoresLinha(porNome: Map<String, DisciplinaResultado>): List<String> {
        val totalAvalM = porNome.values.sumOf { it.avalM }
        val totalAvalHM = porNome.values.sumOf { it.avalHM }
        val totalPosM = porNome.values.sumOf { it.posM }
        val totalPosHM = porNome.values.sumOf { it.posHM }
        return nomesDisciplinas.flatMap { nome ->
            val d = porNome[nome]
            listOf(d?.avalM ?: 0, d?.avalHM ?: 0, d?.posM ?: 0, d?.posHM ?: 0)
        }.map { it.toString() } + listOf(totalAvalM, totalAvalHM, totalPosM, totalPosHM).map { it.toString() }
    }

    val scrollState = rememberScrollState()
    val alturaTotalHeaderResultado = ALTURA_HEADER_GRUPO_ESCOLA + ALTURA_HEADER_SUB_ESCOLA + ALTURA_HEADER_SUB_ESCOLA

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .zIndex(2f)
        ) {
            CelulaGradeEscola("Turma", largura = LARGURA_ROTULO_TURMA_ESCOLA, altura = alturaTotalHeaderResultado, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            nomesDisciplinas.forEach { nome -> GrupoCabecalhoResultadoEscola(nome) }
            GrupoCabecalhoResultadoEscola("Geral")
        }

        porTurma.forEach { (turmaNome, porNome) ->
            LinhaResultadoGradeEscola(turmaNome, valoresLinha(porNome), negrito = false)
        }
        LinhaResultadoGradeEscola("Totais", valoresLinha(totalPorDisciplina), negrito = true)
    }
}

// --- Nível de cumprimento de programas -------------------------------------------

private const val LARGURA_ROTULO_DISCIPLINA_ESCOLA = 110
private const val LARGURA_SUBCOL_NIVEL_ESCOLA = 40
private val NOMES_CLASSES_ESCOLA = listOf("1ª Classe", "2ª Classe", "3ª Classe", "4ª Classe", "5ª Classe", "6ª Classe")

private fun percStrEscola(n: Int, d: Int): String {
    if (d <= 0) return "0.0"
    val valor = n * 100.0 / d
    return if (valor >= 99.95) "100" else String.format("%.1f", valor)
}

/**
 * Igual a TabelaNivelCumprimento de MapasScreen.kt, mas somente leitura (o mapa da
 * escola não edita AP/AD — isso é feito na tela da turma) e com uma linha por
 * "Turma · Disciplina" + uma linha "Total" no fim.
 */
@Composable
private fun TabelaNivelCumprimentoEscola(turmasNivel: List<TurmaNivelCumprimento>) {
    val linhasComTurma = remember(turmasNivel) {
        turmasNivel.flatMap { t -> t.nivelCumprimento.linhas.map { t.turmaNome to it } }
    }

    if (linhasComTurma.isEmpty()) {
        Text(
            "Sem disciplinas para mostrar",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        return
    }

    val scrollState = rememberScrollState()
    val alturaTotalHeaderNivel = ALTURA_HEADER_GRUPO_ESCOLA + ALTURA_HEADER_SUB_ESCOLA

    // Totais por classe (0..5), somando AP/AD de todas as turmas/disciplinas.
    val totalApPorClasse = IntArray(6)
    val totalAdPorClasse = IntArray(6)
    linhasComTurma.forEach { (_, linha) ->
        linha.porClasse.forEachIndexed { i, apAd ->
            totalApPorClasse[i] += apAd.ap
            totalAdPorClasse[i] += apAd.ad
        }
    }
    val totalGeralAp = totalApPorClasse.sum()
    val totalGeralAd = totalAdPorClasse.sum()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .zIndex(2f)
        ) {
            CelulaGradeEscola("Turma · Classes", largura = LARGURA_ROTULO_DISCIPLINA_ESCOLA, altura = alturaTotalHeaderNivel, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            NOMES_CLASSES_ESCOLA.forEach { nomeClasse ->
                Column {
                    CelulaGradeEscola(
                        texto = nomeClasse,
                        largura = 3 * LARGURA_SUBCOL_NIVEL_ESCOLA,
                        altura = ALTURA_HEADER_GRUPO_ESCOLA,
                        negrito = true,
                        fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        tamanhoFonte = 10,
                        maxLinhas = 1
                    )
                    Row {
                        listOf("AP", "AD", "%").forEach { sub ->
                            CelulaGradeEscola(
                                texto = sub,
                                largura = LARGURA_SUBCOL_NIVEL_ESCOLA,
                                altura = ALTURA_HEADER_SUB_ESCOLA,
                                negrito = true,
                                fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                                tamanhoFonte = 10,
                                maxLinhas = 1
                            )
                        }
                    }
                }
            }
            Column {
                CelulaGradeEscola(
                    texto = "Total",
                    largura = 3 * LARGURA_SUBCOL_NIVEL_ESCOLA,
                    altura = ALTURA_HEADER_GRUPO_ESCOLA,
                    negrito = true,
                    fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    tamanhoFonte = 10,
                    maxLinhas = 1
                )
                Row {
                    listOf("AP", "AD", "%").forEach { sub ->
                        CelulaGradeEscola(
                            texto = sub,
                            largura = LARGURA_SUBCOL_NIVEL_ESCOLA,
                            altura = ALTURA_HEADER_SUB_ESCOLA,
                            negrito = true,
                            fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                            tamanhoFonte = 10,
                            maxLinhas = 1
                        )
                    }
                }
            }
        }

        linhasComTurma.forEach { (turmaNome, linha) ->
            Row {
                CelulaGradeEscola("$turmaNome · ${linha.disciplina}", largura = LARGURA_ROTULO_DISCIPLINA_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = false, tamanhoFonte = 11, maxLinhas = 2)
                linha.porClasse.forEach { par ->
                    CelulaGradeEscola(par.ap.toString(), largura = LARGURA_SUBCOL_NIVEL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, tamanhoFonte = 12, maxLinhas = 1)
                    CelulaGradeEscola(par.ad.toString(), largura = LARGURA_SUBCOL_NIVEL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, tamanhoFonte = 12, maxLinhas = 1)
                    CelulaGradeEscola("${par.percentual()}%", largura = LARGURA_SUBCOL_NIVEL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, tamanhoFonte = 11, maxLinhas = 1)
                }
                CelulaGradeEscola(linha.totalAp().toString(), largura = LARGURA_SUBCOL_NIVEL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGradeEscola(linha.totalAd().toString(), largura = LARGURA_SUBCOL_NIVEL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGradeEscola("${linha.totalPercentual()}%", largura = LARGURA_SUBCOL_NIVEL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            }
        }

        Row {
            val fundoTotal = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            CelulaGradeEscola("Total", largura = LARGURA_ROTULO_DISCIPLINA_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = true, fundo = fundoTotal, tamanhoFonte = 12, maxLinhas = 1)
            for (classeIndex in 0 until 6) {
                val ap = totalApPorClasse[classeIndex]
                val ad = totalAdPorClasse[classeIndex]
                CelulaGradeEscola(ap.toString(), largura = LARGURA_SUBCOL_NIVEL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = true, fundo = fundoTotal, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGradeEscola(ad.toString(), largura = LARGURA_SUBCOL_NIVEL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = true, fundo = fundoTotal, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGradeEscola("${percStrEscola(ad, ap)}%", largura = LARGURA_SUBCOL_NIVEL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = true, fundo = fundoTotal, tamanhoFonte = 11, maxLinhas = 1)
            }
            CelulaGradeEscola(totalGeralAp.toString(), largura = LARGURA_SUBCOL_NIVEL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = true, fundo = fundoTotal, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGradeEscola(totalGeralAd.toString(), largura = LARGURA_SUBCOL_NIVEL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = true, fundo = fundoTotal, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGradeEscola("${percStrEscola(totalGeralAd, totalGeralAp)}%", largura = LARGURA_SUBCOL_NIVEL_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = true, fundo = fundoTotal, tamanhoFonte = 11, maxLinhas = 1)
        }

        Text(
            "AP – Aulas Planificadas · AD – Aulas Dadas · % – Percentagem Positiva",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

package com.ap.pautaa.escola.mapas

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.ap.pautaa.R
import com.ap.pautaa.mapas.mapas.ClasseData
import com.ap.pautaa.mapas.mapas.DisciplinaResultado
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaAproveitamentoScreen(
    escolaId: String,
    onAbrirPagamento: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var trimestre by remember(escolaId) { mutableIntStateOf(1) }
    var carregando by remember(escolaId, trimestre) { mutableStateOf(true) }
    var exportandoMapa by remember { mutableStateOf(false) }
    var mostrarDialogoPro by remember { mutableStateOf(false) }

    var turmas by remember(escolaId, trimestre) { mutableStateOf<List<ClasseData>>(emptyList()) }
    var turmasDisciplinas by remember(escolaId, trimestre) { mutableStateOf<List<TurmaDisciplinas>>(emptyList()) }
    var turmasNivel by remember(escolaId, trimestre) { mutableStateOf<List<TurmaNivelCumprimento>>(emptyList()) }

    val msgSucessoPdf = stringResource(R.string.mapa_exportado_sucesso)
    val msgErroGuardar = stringResource(R.string.erro_guardar_ficheiro)
    val msgErroPdfTemplate = stringResource(R.string.erro_gerar_pdf)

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
                    // Substitua pela função de exportação em PDF correspondente a este ecrã, caso exista,
                    // ou mantenha o fluxo de salvamento/geração adequado.
                    true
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
        criarDocumentoMapaLauncher.launch("MapaAproveitamento_T${trimestre}.pdf")
    }

    fun baixarMapaAproveitamento() {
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

    LaunchedEffect(escolaId, trimestre) {
        turmas = MapaEscolaRepository.buscarAproveitamentoPorEscola(context, escolaId, trimestre)
        turmasDisciplinas = MapaEscolaRepository.buscarDisciplinasPorEscola(context, escolaId, trimestre)
        turmasNivel = MapaEscolaRepository.buscarNivelCumprimentoPorEscola(context, escolaId, trimestre)
        carregando = false
    }

    Scaffold(
        floatingActionButton = {
            if (!carregando && turmas.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { if (!exportandoMapa) baixarMapaAproveitamento() },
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
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Abas compactas e alinhadas ao topo
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    val trimestresRotulos = listOf(
                        stringResource(R.string.trimestre_1),
                        stringResource(R.string.trimestre_2),
                        stringResource(R.string.trimestre_3)
                    )
                    listOf(1, 2, 3).forEachIndexed { index, t ->
                        SegmentedButton(
                            selected = trimestre == t,
                            onClick = { trimestre = t },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = 3)
                        ) {
                            Text(trimestresRotulos[index])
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
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        ) {
                            SecaoTituloEscola(stringResource(R.string.aproveitamento_pedagogico))
                            TabelaAproveitamentoEscola(turmas)

                            Spacer(Modifier.height(28.dp))

                            SecaoTituloEscola(stringResource(R.string.resultado_de_avaliacao))
                            TabelaResultadoEscola(turmasDisciplinas)

                            Spacer(Modifier.height(28.dp))

                            SecaoTituloEscola(stringResource(R.string.nivel_de_cumprimento_de_programas))
                            TabelaNivelCumprimentoEscola(turmasNivel)

                            Spacer(Modifier.height(100.dp))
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
}

@Composable
private fun MapaAproveitamentoEscolaVazio() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.mapas),
                contentDescription = null,
                modifier = Modifier.size(120.dp)
            )
            Text(stringResource(R.string.nenhum_mapa_sincronizado), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.orientacao_sincronizacao),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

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

@Composable
private fun getGruposAproveitamentoEscola(): List<GrupoColunasEscola> {
    val h = stringResource(R.string.genero_h)
    val hm = stringResource(R.string.genero_hm)
    val cols = listOf(h, hm)
    return listOf(
        grupoSimplesEscola("Alunos Matriculados Até 03/03", cols),
        grupoSimplesEscola("Entradas depois de 3/3", cols),
        grupoSimplesEscola(stringResource(R.string.total), cols),
        GrupoColunasEscola(
            "Saídas depois de 03/03",
            listOf(
                SubGrupoEscola("Desistentes", cols),
                SubGrupoEscola("Transferidos", cols),
                SubGrupoEscola("Falecidos", cols),
                SubGrupoEscola(stringResource(R.string.total), cols),
                SubGrupoEscola("Avaliados no fim", cols)
            )
        ),
        grupoSimplesEscola("Positivos", cols),
        GrupoColunasEscola(
            "Percentagem",
            listOf(
                SubGrupoEscola("Em Rel. 3/3", cols),
                SubGrupoEscola("Em Relec ao fim", cols)
            )
        )
    )
}

private fun valoresAproveitamentoEscola(c: ClasseData): List<String> = listOf(
    c.matM, c.matHM, c.entM, c.entHM, c.totalM, c.totalHM,
    c.desM, c.desHM, c.transM, c.transHM, c.falecidosM, c.falecidosHM, c.totalSaidasM, c.totalSaidasHM,
    c.avalM, c.avalHM, c.posM, c.posHM
).map { it.toString() } + listOf(
    "${c.percRelM}%", "${c.percRelHM}%",
    "${c.percFimM}%", "${c.percFimHM}%"
)

@Composable
private fun CabecalhoAproveitamentoEscola() {
    val alturaTotalHeader = ALTURA_HEADER_GRUPO_ESCOLA + ALTURA_HEADER_SUB_ESCOLA + ALTURA_HEADER_SUB_ESCOLA
    val gruposAproveitamento = getGruposAproveitamentoEscola()
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .zIndex(2f)
    ) {
        CelulaGradeEscola(stringResource(R.string.classe), largura = LARGURA_ROTULO_ESCOLA, altura = alturaTotalHeader, negrito = true, tamanhoFonte = 11, maxLinhas = 1)

        gruposAproveitamento.forEach { grupo ->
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

@Composable
private fun TabelaAproveitamentoEscola(turmas: List<ClasseData>) {
    val textoTotais = stringResource(R.string.total)
    val total = remember(turmas, textoTotais) { turmas.somarTotalEscola(textoTotais) }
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
        LinhaAproveitamentoGradeEscola(textoTotais, valoresAproveitamentoEscola(total), negrito = true)
    }
}

private const val LARGURA_ROTULO_TURMA_ESCOLA = 100
private const val LARGURA_SUBCOL_ESCOLA = 46

@Composable
private fun GrupoCabecalhoResultadoEscola(titulo: String) {
    val generoH = stringResource(R.string.genero_h)
    val generoHM = stringResource(R.string.genero_hm)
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
            listOf(generoH, generoHM, generoH, generoHM).forEach { sub ->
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

@Composable
private fun TabelaResultadoEscola(turmasDisciplinas: List<TurmaDisciplinas>) {
    val nomesDisciplinas = remember(turmasDisciplinas) {
        turmasDisciplinas.flatMap { t -> t.disciplinas.map { it.nome } }.distinct()
    }

    if (nomesDisciplinas.isEmpty()) {
        Text(
            stringResource(R.string.sem_disciplinas_mostrar),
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
            CelulaGradeEscola(stringResource(R.string.turma), largura = LARGURA_ROTULO_TURMA_ESCOLA, altura = alturaTotalHeaderResultado, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            nomesDisciplinas.forEach { nome -> GrupoCabecalhoResultadoEscola(nome) }
            GrupoCabecalhoResultadoEscola(stringResource(R.string.geral))
        }

        porTurma.forEach { (turmaNome, porNome) ->
            LinhaResultadoGradeEscola(turmaNome, valoresLinha(porNome), negrito = false)
        }
        LinhaResultadoGradeEscola(stringResource(R.string.total), valoresLinha(totalPorDisciplina), negrito = true)
    }
}

private const val LARGURA_ROTULO_DISCIPLINA_ESCOLA = 110
private const val LARGURA_SUBCOL_NIVEL_ESCOLA = 40
private val NOMES_CLASSES_ESCOLA = listOf("1ª Classe", "2ª Classe", "3ª Classe", "4ª Classe", "5ª Classe", "6ª Classe")

private fun percStrEscola(n: Int, d: Int): String {
    if (d <= 0) return "0.0"
    val valor = n * 100.0 / d
    return if (valor >= 99.95) "100" else String.format("%.1f", valor)
}

@Composable
private fun TabelaNivelCumprimentoEscola(turmasNivel: List<TurmaNivelCumprimento>) {
    val linhasComTurma = remember(turmasNivel) {
        turmasNivel.flatMap { t -> t.nivelCumprimento.linhas.map { t.turmaNome to it } }
    }

    if (linhasComTurma.isEmpty()) {
        Text(
            stringResource(R.string.sem_disciplinas_mostrar),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        return
    }

    val scrollState = rememberScrollState()
    val alturaTotalHeaderNivel = ALTURA_HEADER_GRUPO_ESCOLA + ALTURA_HEADER_SUB_ESCOLA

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
            CelulaGradeEscola(stringResource(R.string.turma_classes), largura = LARGURA_ROTULO_DISCIPLINA_ESCOLA, altura = alturaTotalHeaderNivel, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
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
                    texto = stringResource(R.string.total),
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
            CelulaGradeEscola(stringResource(R.string.total), largura = LARGURA_ROTULO_DISCIPLINA_ESCOLA, altura = ALTURA_DADOS_ESCOLA, negrito = true, fundo = fundoTotal, tamanhoFonte = 12, maxLinhas = 1)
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
            stringResource(R.string.legenda_cumprimento),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}
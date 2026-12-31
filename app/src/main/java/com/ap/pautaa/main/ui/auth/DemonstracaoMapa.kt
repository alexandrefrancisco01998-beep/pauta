package com.ap.pautaa.main.ui.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.R
import com.ap.pautaa.main.ui.mapamanual.LinhaAproveitamentoManual
import com.ap.pautaa.main.ui.mapamanual.NOMES_CLASSES_PADRAO
import com.ap.pautaa.mapas.mapas.ApAd
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val ESCALA = 0.85f
private const val TEMPO_POR_NUMERO = 220L
private const val PAUSA = 600L

// Colunas preenchidas pelo "professor" (as outras são calculadas). "Outros" fica a zero.
private val COLUNAS_APROVEITAMENTO = listOf(0, 1, 2, 3, 6, 7, 8, 9, 14, 15, 16, 17)
private val VALORES_APROVEITAMENTO = listOf(24, 50, 1, 2, 1, 2, 1, 2, 23, 48, 20, 42)
private val VALORES_RESULTADO = listOf(23, 48, 21, 44, 23, 48, 19, 39, 23, 48, 22, 45)
private val VALORES_NIVEL = listOf(60, 57, 60, 54, 36, 36)

@Composable
fun DemonstracaoMapa(
    idioma: String,
    terminada: Boolean,
    onTerminar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val terminar by rememberUpdatedState(onTerminar)
    var n1 by remember { mutableIntStateOf(0) }
    var n2 by remember { mutableIntStateOf(0) }
    var n3 by remember { mutableIntStateOf(0) }
    var f1 by remember { mutableIntStateOf(0) }
    var f2 by remember { mutableIntStateOf(0) }
    var f3 by remember { mutableIntStateOf(0) }

    LaunchedEffect(terminada) {
        if (terminada) {
            n1 = VALORES_APROVEITAMENTO.size
            n2 = VALORES_RESULTADO.size
            n3 = VALORES_NIVEL.size
            f1 = 0; f2 = 0; f3 = 0
            return@LaunchedEffect
        }
        delay(PAUSA)
        VALORES_APROVEITAMENTO.indices.forEach { i ->
            f1 = COLUNAS_APROVEITAMENTO[i]; n1 = i + 1; delay(TEMPO_POR_NUMERO)
        }
        f1 = 21; delay(PAUSA); f1 = 0
        VALORES_RESULTADO.indices.forEach { i ->
            f2 = i; n2 = i + 1; delay(TEMPO_POR_NUMERO)
        }
        f2 = 15; delay(PAUSA); f2 = 0
        VALORES_NIVEL.indices.forEach { i ->
            f3 = (i % 2); n3 = i + 1; delay(TEMPO_POR_NUMERO)
        }
        delay(PAUSA)
        terminar()
    }

    val densidade = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(densidade.density * ESCALA, fontScale = 1f)
    ) {
        Column(modifier.fillMaxWidth()) {
            Aproveitamento(n1, f1)
            Spacer(Modifier.height(16.dp))
            Resultado(idioma, n2, f2)
            Spacer(Modifier.height(16.dp))
            Nivel(idioma, n3, f3)
        }
    }
}

private fun disciplinas(idioma: String) = when (idioma) {
    "en" -> listOf("Portuguese", "Mathematics", "Science")
    "fr" -> listOf("Portugais", "Mathématiques", "Sciences")
    else -> listOf("Português", "Matemática", "Ciências")
}

/** Desliza a tabela suavemente até à coluna que está a ser preenchida. */
@Composable
private fun Deslizante(
    larguraTotal: Int,
    rotulo: Int,
    coluna: Int,
    larguraColuna: Int,
    conteudo: @Composable () -> Unit
) {
    val densidade = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().clipToBounds()) {
        val visivel = maxWidth.value
        val alvo = if (coluna <= 0) 0f else
            (20 + rotulo + (coluna + 0.5f) * larguraColuna - visivel * 0.6f)
                .coerceIn(0f, (larguraTotal + 40 - visivel).coerceAtLeast(0f))
        val posicao = remember { Animatable(0f) }
        LaunchedEffect(alvo) {
            posicao.animateTo(alvo, spring(stiffness = Spring.StiffnessVeryLow))
        }
        Box(
            Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .offset { IntOffset(-with(densidade) { posicao.value.dp.toPx() }.roundToInt(), 0) }
                .padding(horizontal = 20.dp)
        ) { conteudo() }
    }
}

@Composable
private fun Celula(
    texto: String,
    largura: Int,
    altura: Int = 42,
    negrito: Boolean = false,
    fundo: Color = Color.Transparent,
    fonte: Int = 12
) {
    val cor = MaterialTheme.colorScheme.onSurface
    Box(
        Modifier.width(largura.dp).height(altura.dp).background(fundo)
            .border(0.75.dp, cor.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            texto,
            fontSize = fonte.sp,
            lineHeight = (fonte + 1).sp,
            fontWeight = if (negrito) FontWeight.SemiBold else FontWeight.Normal,
            color = cor,
            maxLines = 2,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 3.dp)
        )
    }
}

/** Célula editável do mapa: mostra o "0" esbatido e o número surge por cima. */
@Composable
private fun CelulaNumero(valor: Int, visivel: Boolean, largura: Int) {
    val cor = MaterialTheme.colorScheme.onSurface
    val opacidade by animateFloatAsState(
        targetValue = if (visivel && valor != 0) 1f else 0f,
        animationSpec = tween(450),
        label = "numero"
    )
    Box(
        Modifier.width(largura.dp).height(42.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.06f))
            .border(0.75.dp, cor.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Text("0", fontSize = 12.sp, color = cor.copy(alpha = 0.3f), modifier = Modifier.alpha(1f - opacidade))
        Text(valor.toString(), fontSize = 12.sp, color = cor, modifier = Modifier.alpha(opacidade))
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(
        texto,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
    )
}

@Composable
private fun cabecalho(alpha: Float) = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)

@Composable
private fun Aproveitamento(n: Int, foco: Int) {
    fun v(i: Int) = if (i < n) VALORES_APROVEITAMENTO[i] else 0
    val l = LinhaAproveitamentoManual(
        matM = v(0), matHM = v(1), entM = v(2), entHM = v(3),
        desM = v(4), desHM = v(5), transM = v(6), transHM = v(7),
        avalM = v(8), avalHM = v(9), posM = v(10), posHM = v(11)
    )
    val entradas = listOf(
        l.matM, l.matHM, l.entM, l.entHM, null, null,
        l.desM, l.desHM, l.transM, l.transHM, l.outrosM, l.outrosHM, null, null,
        l.avalM, l.avalHM, l.posM, l.posHM
    )
    val somas = listOf(
        l.matM, l.matHM, l.entM, l.entHM, l.totalM, l.totalHM,
        l.desM, l.desHM, l.transM, l.transHM, l.outrosM, l.outrosHM, l.totalSaidasM, l.totalSaidasHM,
        l.avalM, l.avalHM, l.posM, l.posHM
    )
    val percentagens = listOf(l.percRelM(), l.percRelHM(), l.percFimM(), l.percFimHM()).map { "$it%" }

    Titulo(stringResource(R.string.mapa_secao_aproveitamento))
    Deslizante(92 + 22 * 46, 92, foco, 46) {
        Column {
            Row {
                Celula(stringResource(R.string.mapa_col_classe), 92, 92, true, fonte = 11)
                listOf(
                    R.string.mapa_col_matriculados,
                    R.string.mapa_col_entradas,
                    R.string.mapa_col_total
                ).forEach { titulo ->
                    Column {
                        Celula(stringResource(titulo), 92, 32, true, cabecalho(0.4f), 10)
                        Row { listOf("M", "HM").forEach { Celula(it, 46, 60, true, cabecalho(0.2f), 10) } }
                    }
                }
                Grupo(
                    stringResource(R.string.mapa_col_saidas),
                    listOf(
                        stringResource(R.string.mapa_sub_desistentes),
                        stringResource(R.string.mapa_sub_transferidos),
                        stringResource(R.string.mapa_sub_outros),
                        stringResource(R.string.mapa_col_total),
                        stringResource(R.string.mapa_sub_avaliados_fim)
                    )
                )
                Column {
                    Celula(stringResource(R.string.mapa_col_positivos), 92, 32, true, cabecalho(0.4f), 10)
                    Row { listOf("M", "HM").forEach { Celula(it, 46, 60, true, cabecalho(0.2f), 10) } }
                }
                Grupo(
                    stringResource(R.string.mapa_col_percentagem),
                    listOf(
                        stringResource(R.string.mapa_sub_perc_rel),
                        stringResource(R.string.mapa_sub_perc_fim)
                    )
                )
            }
            Row {
                Celula(NOMES_CLASSES_PADRAO.first(), 92, fonte = 11)
                entradas.forEachIndexed { coluna, valor ->
                    if (valor == null) Celula(somas[coluna].toString(), 46, negrito = true)
                    else CelulaNumero(valor, valor != 0, 46)
                }
                percentagens.forEach { Celula(it, 46, fonte = 11) }
            }
            Row {
                Celula(stringResource(R.string.mapa_totais), 92, negrito = true, fundo = cabecalho(0.3f))
                somas.forEach { Celula(it.toString(), 46, negrito = true, fundo = cabecalho(0.3f)) }
                percentagens.forEach { Celula(it, 46, negrito = true, fundo = cabecalho(0.3f), fonte = 11) }
            }
        }
    }
}

@Composable
private fun Grupo(titulo: String, subTitulos: List<String>) {
    Column {
        Celula(titulo, subTitulos.size * 92, 32, true, cabecalho(0.4f), 10)
        Row { subTitulos.forEach { Celula(it, 92, 30, true, cabecalho(0.3f), 10) } }
        Row {
            repeat(subTitulos.size) {
                Celula("M", 46, 30, true, cabecalho(0.2f), 10)
                Celula("HM", 46, 30, true, cabecalho(0.2f), 10)
            }
        }
    }
}

@Composable
private fun Resultado(idioma: String, n: Int, foco: Int) {
    fun v(i: Int) = if (i < n) VALORES_RESULTADO[i] else 0
    val geral = (0..3).map { c -> v(c) + v(4 + c) + v(8 + c) }

    Titulo(stringResource(R.string.mapa_secao_resultado))
    Deslizante(100 + 16 * 46, 100, foco, 46) {
        Column {
            Row {
                Celula(stringResource(R.string.mapa_col_turma), 100, 92, true, fonte = 11)
                (disciplinas(idioma) + stringResource(R.string.mapa_col_geral)).forEach { nome ->
                    Column {
                        Celula(nome, 184, 32, false, cabecalho(0.4f), 11)
                        Row {
                            Celula(stringResource(R.string.mapa_sub_avaliados), 92, 30, true, cabecalho(0.3f), 10)
                            Celula(stringResource(R.string.mapa_sub_num_positivas), 92, 30, true, cabecalho(0.3f), 10)
                        }
                        Row { listOf("M", "HM", "M", "HM").forEach { Celula(it, 46, 30, true, cabecalho(0.2f), 10) } }
                    }
                }
            }
            Row {
                Celula(NOMES_CLASSES_PADRAO.first(), 100, fonte = 11)
                VALORES_RESULTADO.indices.forEach { CelulaNumero(VALORES_RESULTADO[it], it < n, 46) }
                geral.forEach { Celula(it.toString(), 46, negrito = true) }
            }
            Row {
                Celula(stringResource(R.string.mapa_totais), 100, negrito = true, fundo = cabecalho(0.3f))
                (VALORES_RESULTADO.indices.map { v(it) } + geral).forEach {
                    Celula(it.toString(), 46, negrito = true, fundo = cabecalho(0.3f))
                }
            }
        }
    }
}

@Composable
private fun Nivel(idioma: String, n: Int, foco: Int) {
    fun v(i: Int) = if (i < n) VALORES_NIVEL[i] else 0
    val pares = (0..2).map { ApAd(v(2 * it), v(2 * it + 1)) }
    val soma = ApAd(pares.sumOf { it.ap }, pares.sumOf { it.ad })

    Titulo(stringResource(R.string.mapa_secao_nivel_cumprimento))
    Deslizante(110 + 6 * 40, 110, foco, 40) {
        Column {
            Row {
                Celula(stringResource(R.string.mapa_col_disciplina), 110, 62, true, fonte = 11)
                listOf(NOMES_CLASSES_PADRAO.first(), stringResource(R.string.mapa_col_total)).forEach { titulo ->
                    Column {
                        Celula(titulo, 120, 32, true, cabecalho(0.4f), 10)
                        Row { listOf("AP", "AD", "%").forEach { Celula(it, 40, 30, true, cabecalho(0.2f), 10) } }
                    }
                }
            }
            disciplinas(idioma).forEachIndexed { i, nome ->
                Row {
                    Celula(nome, 110, fonte = 11)
                    CelulaNumero(VALORES_NIVEL[2 * i], 2 * i < n, 40)
                    CelulaNumero(VALORES_NIVEL[2 * i + 1], 2 * i + 1 < n, 40)
                    Celula("${pares[i].percentual()}%", 40, fonte = 11)
                    Celula(pares[i].ap.toString(), 40, negrito = true)
                    Celula(pares[i].ad.toString(), 40, negrito = true)
                    Celula("${pares[i].percentual()}%", 40, negrito = true, fonte = 11)
                }
            }
            Row {
                Celula(stringResource(R.string.mapa_totais), 110, negrito = true, fundo = cabecalho(0.3f))
                repeat(2) {
                    Celula(soma.ap.toString(), 40, negrito = true, fundo = cabecalho(0.3f))
                    Celula(soma.ad.toString(), 40, negrito = true, fundo = cabecalho(0.3f))
                    Celula("${soma.percentual()}%", 40, negrito = true, fundo = cabecalho(0.3f), fonte = 11)
                }
            }
        }
    }
}

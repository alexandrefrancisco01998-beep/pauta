package com.ap.pautaa.main.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
// Ritmo da demonstração (milissegundos). Aumentar = mais lento.
private const val TEMPO_POR_NUMERO = 1500L   // 12 números ≈ 18 segundos
private const val TEMPO_POR_NUMERO_NIVEL = 2500L   // 6 números ≈ 15 segundos
private const val TEMPO_DE_LEITURA = 2500L
private const val TEMPO_TOTAIS = 4000L

private enum class Aviso {
    INICIO, APROVEITAMENTO, TOTAIS, PERCENTAGENS, RESULTADO, TOTAIS_RESULTADO,
    NIVEL, TOTAIS_NIVEL, PERCENTAGENS_NIVEL, FIM
}

private fun textoAviso(aviso: Aviso, idioma: String): String {
    val (pt, en, fr) = when (aviso) {
        Aviso.INICIO -> Triple("Vamos preencher o mapa, um número de cada vez.", "Let's fill in the report, one number at a time.", "Remplissons le tableau, un nombre à la fois.")
        Aviso.APROVEITAMENTO -> Triple("Preencha o aproveitamento da turma.", "Fill in the class performance.", "Saisissez les résultats de la classe.")
        Aviso.TOTAIS -> Triple("Agora vamos aos totais, calculados automaticamente.", "Now the totals, calculated automatically.", "Passons aux totaux, calculés automatiquement.")
        Aviso.PERCENTAGENS -> Triple("E agora as percentagens.", "And now the percentages.", "Et maintenant les pourcentages.")
        Aviso.RESULTADO -> Triple("Segue-se o resultado por disciplina.", "Next, the results by subject.", "Ensuite, les résultats par matière.")
        Aviso.TOTAIS_RESULTADO -> Triple("Vamos aos totais e ao resultado geral.", "Now the totals and overall result.", "Voici les totaux et le résultat général.")
        Aviso.NIVEL -> Triple("Por fim, o nível de cumprimento.", "Finally, the completion level.", "Enfin, le niveau d'exécution.")
        Aviso.TOTAIS_NIVEL -> Triple("Agora os totais de cumprimento.", "Now the completion totals.", "Voici les totaux d'exécution.")
        Aviso.PERCENTAGENS_NIVEL -> Triple("E as percentagens de cumprimento.", "And the completion percentages.", "Et les pourcentages d'exécution.")
        Aviso.FIM -> Triple("Mapa completo, sem fazer contas à mão.", "Report complete, no manual sums.", "Tableau complet, sans calcul manuel.")
    }
    return when (idioma) { "en" -> en; "fr" -> fr; else -> pt }
}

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
    var f1 by remember { mutableIntStateOf(-1) }
    var f2 by remember { mutableIntStateOf(-1) }
    var f3 by remember { mutableIntStateOf(0) }
    // Etapa de cada tabela: 0 = a preencher, 1 = totais, 2 = percentagens
    var e1 by remember { mutableIntStateOf(0) }
    var e2 by remember { mutableIntStateOf(0) }
    var e3 by remember { mutableIntStateOf(0) }
    var seccao by remember { mutableIntStateOf(0) }
    var aviso by remember { mutableStateOf(Aviso.INICIO) }
    val posicoes = remember { mutableStateListOf(0, 0, 0) }
    val rolagem = rememberScrollState()

    LaunchedEffect(terminada) {
        if (terminada) {
            n1 = VALORES_APROVEITAMENTO.size
            n2 = VALORES_RESULTADO.size
            n3 = VALORES_NIVEL.size
            e1 = 2; e2 = 2; e3 = 2
            f1 = 0; f2 = 0; f3 = 0
            seccao = 0
            return@LaunchedEffect
        }
        delay(TEMPO_DE_LEITURA)

        aviso = Aviso.APROVEITAMENTO
        VALORES_APROVEITAMENTO.indices.forEach { i ->
            f1 = COLUNAS_APROVEITAMENTO[i]; delay(700); n1 = i + 1; delay(TEMPO_POR_NUMERO - 700)
        }
        aviso = Aviso.TOTAIS; e1 = 1; f1 = 13; delay(TEMPO_TOTAIS)
        aviso = Aviso.PERCENTAGENS; e1 = 2; f1 = 21; delay(TEMPO_TOTAIS)

        aviso = Aviso.RESULTADO; seccao = 1; delay(TEMPO_DE_LEITURA)
        VALORES_RESULTADO.indices.forEach { i ->
            f2 = i; delay(700); n2 = i + 1; delay(TEMPO_POR_NUMERO - 700)
        }
        aviso = Aviso.TOTAIS_RESULTADO; e2 = 1; f2 = 15; delay(TEMPO_TOTAIS)

        aviso = Aviso.NIVEL; seccao = 2; delay(TEMPO_DE_LEITURA)
        VALORES_NIVEL.indices.forEach { i ->
            f3 = i % 2; delay(700); n3 = i + 1; delay(TEMPO_POR_NUMERO_NIVEL - 700)
        }
        aviso = Aviso.TOTAIS_NIVEL; e3 = 1; f3 = 4; delay(TEMPO_TOTAIS)
        aviso = Aviso.PERCENTAGENS_NIVEL; e3 = 2; f3 = 5; delay(TEMPO_TOTAIS)

        aviso = Aviso.FIM; delay(TEMPO_TOTAIS)
        terminar()
    }

    // Leva suavemente a tabela ativa para o topo
    LaunchedEffect(seccao, posicoes[seccao]) {
        rolagem.animateScrollTo(posicoes[seccao], tween(1000, easing = FastOutSlowInEasing))
    }

    fun marcar(i: Int) = Modifier.onGloballyPositioned {
        posicoes[i] = it.positionInParent().y.roundToInt()
    }

    val densidade = LocalDensity.current
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalDensity provides Density(densidade.density * ESCALA, fontScale = 1f)
        ) {
            Column(Modifier.fillMaxSize().verticalScroll(rolagem)) {
                Column(marcar(0)) { Aproveitamento(n1, f1, e1) }
                Spacer(Modifier.height(16.dp))
                Column(marcar(1)) { Resultado(idioma, n2, f2, e2) }
                Spacer(Modifier.height(16.dp))
                Column(marcar(2)) { Nivel(idioma, n3, f3, e3) }
                Spacer(Modifier.height(180.dp))
            }
        }

        AnimatedVisibility(
            visible = !terminada,
            enter = fadeIn(tween(500)),
            exit = fadeOut(tween(300)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            CartaoAviso(aviso, idioma)
        }
    }
}

@Composable
private fun CartaoAviso(aviso: Aviso, idioma: String) {
    val forma = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(20.dp)
            .background(MaterialTheme.colorScheme.surface, forma)
            .border(1.5.dp, MaterialTheme.colorScheme.primary, forma)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedContent(
            targetState = aviso,
            transitionSpec = { fadeIn(tween(500, delayMillis = 200)) togetherWith fadeOut(tween(200)) },
            label = "aviso"
        ) { atual ->
            Text(
                textoAviso(atual, idioma),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when (idioma) { "en" -> "Tap to skip"; "fr" -> "Touchez pour passer"; else -> "Toque para saltar" },
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        )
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
            posicao.animateTo(alvo, tween(1000, easing = FastOutSlowInEasing))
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

/** Célula editável do mapa: a célula ativa acende e só depois surge o número. */
@Composable
private fun CelulaNumero(valor: Int, visivel: Boolean, largura: Int, ativa: Boolean) {
    val cor = MaterialTheme.colorScheme.onSurface
    val primaria = MaterialTheme.colorScheme.primary
    val opacidade by animateFloatAsState(
        targetValue = if (visivel && valor != 0) 1f else 0f,
        animationSpec = tween(600),
        label = "numero"
    )
    val fundo by animateColorAsState(
        targetValue = primaria.copy(alpha = if (ativa) 0.35f else 0.06f),
        animationSpec = tween(500),
        label = "fundo"
    )
    Box(
        Modifier.width(largura.dp).height(42.dp)
            .background(fundo)
            .border(if (ativa) 1.5.dp else 0.75.dp, if (ativa) primaria else cor.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Text("0", fontSize = 12.sp, color = cor.copy(alpha = 0.3f), modifier = Modifier.alpha(1f - opacidade))
        Text(valor.toString(), fontSize = 12.sp, color = cor, modifier = Modifier.alpha(opacidade))
    }
}

/** Total ou percentagem: fica vazio até ser anunciado. */
@Composable
private fun CelulaCalculada(
    texto: String,
    mostrar: Boolean,
    largura: Int = 46,
    fundo: Color = Color.Transparent,
    fonte: Int = 12
) {
    val cor = MaterialTheme.colorScheme.onSurface
    val opacidade by animateFloatAsState(
        targetValue = if (mostrar) 1f else 0f,
        animationSpec = tween(900),
        label = "calculada"
    )
    Box(
        Modifier.width(largura.dp).height(42.dp).background(fundo)
            .border(0.75.dp, cor.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            texto, fontSize = fonte.sp, fontWeight = FontWeight.SemiBold, color = cor,
            modifier = Modifier.alpha(opacidade)
        )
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
private fun Aproveitamento(n: Int, foco: Int, etapa: Int) {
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
                    if (valor == null) CelulaCalculada(somas[coluna].toString(), etapa >= 1)
                    else CelulaNumero(valor, valor != 0, 46, etapa == 0 && coluna == foco)
                }
                percentagens.forEach { CelulaCalculada(it, etapa >= 2, fonte = 11) }
            }
            Row {
                Celula(stringResource(R.string.mapa_totais), 92, negrito = true, fundo = cabecalho(0.3f))
                somas.forEach { CelulaCalculada(it.toString(), etapa >= 1, fundo = cabecalho(0.3f)) }
                percentagens.forEach { CelulaCalculada(it, etapa >= 2, fundo = cabecalho(0.3f), fonte = 11) }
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
private fun Resultado(idioma: String, n: Int, foco: Int, etapa: Int) {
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
                VALORES_RESULTADO.indices.forEach {
                    CelulaNumero(VALORES_RESULTADO[it], it < n, 46, etapa == 0 && it == foco)
                }
                geral.forEach { CelulaCalculada(it.toString(), etapa >= 1) }
            }
            Row {
                Celula(stringResource(R.string.mapa_totais), 100, negrito = true, fundo = cabecalho(0.3f))
                (VALORES_RESULTADO.indices.map { v(it) } + geral).forEach {
                    CelulaCalculada(it.toString(), etapa >= 1, fundo = cabecalho(0.3f))
                }
            }
        }
    }
}

@Composable
private fun Nivel(idioma: String, n: Int, foco: Int, etapa: Int) {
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
                    CelulaNumero(VALORES_NIVEL[2 * i], 2 * i < n, 40, etapa == 0 && n > 0 && 2 * i == n - 1)
                    CelulaNumero(VALORES_NIVEL[2 * i + 1], 2 * i + 1 < n, 40, etapa == 0 && n > 0 && 2 * i + 1 == n - 1)
                    CelulaCalculada("${pares[i].percentual()}%", etapa >= 2, 40, fonte = 11)
                    CelulaCalculada(pares[i].ap.toString(), etapa >= 1, 40)
                    CelulaCalculada(pares[i].ad.toString(), etapa >= 1, 40)
                    CelulaCalculada("${pares[i].percentual()}%", etapa >= 2, 40, fonte = 11)
                }
            }
            Row {
                Celula(stringResource(R.string.mapa_totais), 110, negrito = true, fundo = cabecalho(0.3f))
                repeat(2) {
                    CelulaCalculada(soma.ap.toString(), etapa >= 1, 40, cabecalho(0.3f))
                    CelulaCalculada(soma.ad.toString(), etapa >= 1, 40, cabecalho(0.3f))
                    CelulaCalculada("${soma.percentual()}%", etapa >= 2, 40, cabecalho(0.3f), 11)
                }
            }
        }
    }
}

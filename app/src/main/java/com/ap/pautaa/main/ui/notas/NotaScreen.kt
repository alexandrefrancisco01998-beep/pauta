package com.ap.pautaa.main.ui.notas

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.rememberNestedScrollInteropConnection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ap.pautaa.Aluno

private val LARGURA_NUM        = 52.dp
private val LARGURA_NOME       = 160.dp
private val LARGURA_CELULA     = 68.dp
private val ALTURA_CABECALHO   = 38.dp
private val ALTURA_LINHA       = 56.dp
private val ROTULOS_TRIMESTRE  = listOf("1ºACS", "2ºACS", "3ºACS", "MACS", "AT", "MT")

private val ITENS_TRIMESTRE = listOf("1º Trimestre", "2º Trimestre", "3º Trimestre")
private val ITENS_CAMPO     = listOf("1ºACS", "2ºACS", "3ºACS", "AT")
private val CAMPO_OFFSETS   = listOf(0, 1, 2, 4)

// Largura fixa da zona de células no modo normal: 18 células (3 trimestres × 6) + MF.
private val LARGURA_TABELA_CELULAS = LARGURA_CELULA * 19

// ─────────────────────────────────────────────────────────────────────────────
// ECRÃ PRINCIPAL
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun NotaScreen(
    alunos: List<Aluno>,
    store: NotasStore,
    mostrarDica: Boolean,
    modoRapido: Boolean,
    onFecharDica: () -> Unit,
    onMTAtualizada: suspend (Long, String, Int, Float?) -> Unit,
    modifier: Modifier = Modifier,
    carregandoAlunos: Boolean = false
) {
    val listState        = rememberLazyListState()
    val scrollHorizontal  = rememberScrollState()
    var alunoResumo      by remember { mutableStateOf<Aluno?>(null) }
    var trimestreRapido  by remember { mutableIntStateOf(1) }
    var campoRapidoIndex by remember { mutableIntStateOf(0) }

    // O cabeçalho da tabela (Nº/Nome/trimestres) fica sempre fixo — nunca
    // encolhe nem desaparece ao rolar, ao contrário da versão anterior.
    // Quem "engole" ao rolar para baixo (e volta ao rolar para cima) é a
    // Toolbar definida no XML: a linha .nestedScroll() abaixo liga o gesto de
    // scroll desta tela ao CoordinatorLayout/AppBarLayout do XML, para que a
    // Toolbar colapse sozinha (comportamento nativo do Android), sem que a
    // tabela em Compose precise de saber nada sobre isso.
    //
    // Do lado do XML é preciso apenas:
    //   <AppBarLayout>
    //     <Toolbar app:layout_scrollFlags="scroll|enterAlways|snap" .../>
    //   </AppBarLayout>
    //   <ComposeView app:layout_behavior="@string/appbar_scrolling_view_behavior" .../>
    val alturaCabecalho = ALTURA_CABECALHO * 2

    val campoRapido = (trimestreRapido - 1) * 6 + CAMPO_OFFSETS[campoRapidoIndex]

    Column(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(rememberNestedScrollInteropConnection())
    ) {

        if (mostrarDica) CartaoDica(onFechar = onFecharDica)

        // Cobre os dois estágios de carregamento: primeiro busca dos alunos
        // (Room, via NotasScreen), depois carregamento das notas em si
        // (store.pronto, via NotasCache). Sem isto, a lista de alunos vazia
        // desenhava só o cabeçalho da tabela, sem nenhum indicador visível.
        if (carregandoAlunos || !store.pronto) {
            EstadoCarregando()
        } else {
            Crossfade(
                targetState   = modoRapido,
                animationSpec = tween(180),
                label         = "modoTabela"
            ) { rapido ->
                if (rapido) {
                    TabelaModoRapido(
                        alunos            = alunos,
                        store             = store,
                        listState         = listState,
                        alturaCabecalho   = alturaCabecalho,
                        trimestreRapido   = trimestreRapido,
                        campoRapidoIndex  = campoRapidoIndex,
                        campoRapido       = campoRapido,
                        onTrimestreChange = { trimestreRapido = it + 1 },
                        onCampoChange     = { campoRapidoIndex = it },
                        onResumoClick     = { alunoResumo = it },
                        onMTAtualizada    = onMTAtualizada
                    )
                } else {
                    TabelaModoNormal(
                        alunos           = alunos,
                        store            = store,
                        listState        = listState,
                        scrollHorizontal = scrollHorizontal,
                        alturaCabecalho  = alturaCabecalho,
                        onResumoClick    = { alunoResumo = it },
                        onMTAtualizada   = onMTAtualizada
                    )
                }
            }
        }

        alunoResumo?.let { aluno ->
            ResumoAlunoSheet(aluno = aluno, store = store, onDismiss = { alunoResumo = null })
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// ESTADO DE CARREGAMENTO
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun EstadoCarregando() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Text(
                text  = "Estou a organizar as notas…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// MODO RÁPIDO — uma única LazyColumn, sem scroll horizontal (não precisa)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TabelaModoRapido(
    alunos: List<Aluno>,
    store: NotasStore,
    listState: LazyListState,
    alturaCabecalho: Dp,
    trimestreRapido: Int,
    campoRapidoIndex: Int,
    campoRapido: Int,
    onTrimestreChange: (Int) -> Unit,
    onCampoChange: (Int) -> Unit,
    onResumoClick: (Aluno) -> Unit,
    onMTAtualizada: suspend (Long, String, Int, Float?) -> Unit
) {
    // Lida uma única vez por composição da tela (em vez de uma vez por
    // LinhaRapida, a cada linha visível) — mesmo padrão já usado para
    // corGrelha em TabelaModoNormal.
    val corTexto = MaterialTheme.colorScheme.onSurface

    Column(modifier = Modifier.fillMaxSize()) {
        CabecalhoRapido(
            alturaTotal       = alturaCabecalho,
            trimestreRapido   = trimestreRapido,
            campoRapidoIndex  = campoRapidoIndex,
            onTrimestreChange = onTrimestreChange,
            onCampoChange     = onCampoChange
        )
        HorizontalDivider()
        LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
            itemsIndexed(items = alunos, key = { _, a -> a.id }) { index, aluno ->
                LinhaRapida(
                    index           = index,
                    aluno           = aluno,
                    store           = store,
                    corTexto        = corTexto,
                    campoRapido     = campoRapido,
                    trimestreRapido = trimestreRapido,
                    onResumoClick   = onResumoClick,
                    onMTAtualizada  = onMTAtualizada
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// MODO NORMAL — coluna congelada (Nº + Nome) + zona de células, com UMA
// ÚNICA LazyColumn vertical para a linha inteira (ver comentário mais abaixo).
// O scroll horizontal de cada linha (e do cabeçalho) partilha o mesmo
// `scrollHorizontal`, por isso avançam sempre juntos como um só bloco.
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TabelaModoNormal(
    alunos: List<Aluno>,
    store: NotasStore,
    listState: LazyListState,
    scrollHorizontal: ScrollState,
    alturaCabecalho: Dp,
    onResumoClick: (Aluno) -> Unit,
    onMTAtualizada: suspend (Long, String, Int, Float?) -> Unit
) {
    val larguraFixa = LARGURA_NUM + LARGURA_NOME

    // Calculadas uma única vez por composição do ecrã (em vez de uma vez por
    // LinhaFixa + uma vez por LinhaCelulas, a cada linha visível), e passadas
    // para baixo — menos trabalho repetido durante o scroll com listas grandes.
    val corGrelha = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val corTexto  = MaterialTheme.colorScheme.onSurface

    // A "pinha" entre Nome e Notas só aparece quando o utilizador começa a
    // arrastar horizontalmente — em repouso (scrollHorizontal.value == 0)
    // fica invisível, para não poluir o ecrã sem necessidade.
    //
    // A leitura de scrollHorizontal.value passa por derivedStateOf para só
    // notificar quando o resultado (true/false) muda, e não a cada pixel
    // arrastado. Ler scrollHorizontal.value diretamente aqui recompunha
    // TabelaModoNormal inteira em cada pixel de scroll horizontal — incluindo
    // a LazyColumn — o que é uma causa provável do scroll "aos saltos".
    val temScrollHorizontal by remember { derivedStateOf { scrollHorizontal.value > 0 } }
    val alphaDivisor by animateFloatAsState(
        targetValue   = if (temScrollHorizontal) 1f else 0f,
        animationSpec = tween(150),
        label         = "alphaDivisor"
    )

    Column(modifier = Modifier.fillMaxSize()) {

        // Cabeçalho: coluna fixa + células, dentro do MESMO ScrollState —
        // arrastar o cabeçalho também desloca as linhas, e vice-versa.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            CabecalhoFixo(alturaTotal = alturaCabecalho)
            VerticalDivider(modifier = Modifier.height(alturaCabecalho).alpha(alphaDivisor))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollHorizontal)
            ) {
                CabecalhoCelulas(alturaTotal = alturaCabecalho)
            }
        }
        HorizontalDivider()

        // ─────────────────────────────────────────────────────────────────
        // UMA ÚNICA LazyColumn para a linha inteira (Nº+Nome e Notas juntos).
        // Arrastar verticalmente em QUALQUER parte da linha move a MESMA
        // lista — já não há duas LazyColumn/duas LazyListState a tentar
        // ficar sincronizadas, por isso não há risco de "desalinhar".
        //
        // O scroll horizontal de cada linha lê o mesmo `scrollHorizontal`
        // (ScrollState) do cabeçalho, por isso todas as linhas visíveis
        // avançam sempre exatamente juntas, tal como no cabeçalho.
        //
        // Como o LazyColumn só compõe as linhas visíveis (normalmente
        // 12-20, nunca mais do que isso, seja qual for o tamanho da lista),
        // isto continua leve mesmo com mil milhões de alunos: nunca existem
        // mil milhões de Composables vivos ao mesmo tempo, só os poucos que
        // cabem no ecrã.
        // ─────────────────────────────────────────────────────────────────
        // O nestedScroll interop com o AppBarLayout do XML (para a Toolbar
        // colapsar) faz o Android aplicar o overscroll "stretch" nativo
        // (Android 12+) ao chegar ao topo/fundo da lista — o efeito elástico
        // que parecia WebView. O modo rápido não mostrava isto de forma tão
        // visível porque não tem scroll horizontal aninhado por linha, mas o
        // efeito de fundo é o mesmo sistema. Desligar o overscroll aqui não
        // afeta o fling nem o nestedScroll com a Toolbar — só remove o
        // esticar visual nas pontas.

        LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
            itemsIndexed(items = alunos, key = { _, a -> a.id }) { index, aluno ->
                Column {
                    Row {
                        LinhaFixa(
                            index         = index,
                            aluno         = aluno,
                            store         = store,
                            corGrelha     = corGrelha,
                            corTexto      = corTexto,
                            onResumoClick = onResumoClick,
                            modifier      = Modifier.width(larguraFixa)
                        )
                        VerticalDivider(modifier = Modifier.height(ALTURA_LINHA).alpha(alphaDivisor))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(scrollHorizontal)
                        ) {
                            LinhaCelulas(
                                aluno          = aluno,
                                store          = store,
                                corGrelha      = corGrelha,
                                onMTAtualizada = onMTAtualizada
                            )
                        }
                    }
                    // Uma só linha divisória para a linha inteira, desenhada FORA
                    // do Box com horizontalScroll. Antes, LinhaFixa e LinhaCelulas
                    // desenhavam cada uma o seu próprio HorizontalDivider — o do
                    // lado das notas ficava dentro da layer que o horizontalScroll
                    // usa para deslocar o conteúdo, e essa layer por vezes corta o
                    // traço de 1dp no fim da célula, o que aparecia como uma risca
                    // branca. Aqui fora ela é desenhada uma única vez, alinhada com
                    // a coluna Nº/Nome, sem esse corte.
                    HorizontalDivider(color = corGrelha)
                }
            }
        }
    }
}


// ─────────────────────────────────────────────────────────────────────────────
// CABEÇALHOS
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CabecalhoRapido(
    alturaTotal      : Dp,
    trimestreRapido  : Int,
    campoRapidoIndex : Int,
    onTrimestreChange: (Int) -> Unit,
    onCampoChange    : (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(alturaTotal)
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ALTURA_CABECALHO)
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DropdownCabecalho(
                itens        = ITENS_TRIMESTRE,
                selecionado  = trimestreRapido - 1,
                onSelecionar = onTrimestreChange,
                modifier     = Modifier.weight(1f)
            )
            DropdownCabecalho(
                itens        = ITENS_CAMPO,
                selecionado  = campoRapidoIndex,
                onSelecionar = onCampoChange,
                modifier     = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(ALTURA_CABECALHO),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CelulaCabecalho("Nº",   LARGURA_NUM)
            CelulaCabecalho("Nome", LARGURA_NOME)
            Box(
                modifier = Modifier.weight(1f).height(ALTURA_CABECALHO),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text       = ITENS_CAMPO[campoRapidoIndex],
                    style      = MaterialTheme.typography.labelMedium,
                    color      = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines   = 1
                )
            }
        }
    }
}

@Composable
private fun CabecalhoFixo(alturaTotal: Dp) {
    Column(modifier = Modifier.width(LARGURA_NUM + LARGURA_NOME).height(alturaTotal)) {
        Row(Modifier.height(ALTURA_CABECALHO)) {
            Box(Modifier.size(width = LARGURA_NUM,  height = ALTURA_CABECALHO))
            Box(Modifier.size(width = LARGURA_NOME, height = ALTURA_CABECALHO))
        }
        Row(Modifier.height(ALTURA_CABECALHO)) {
            CelulaCabecalho("Nº",   LARGURA_NUM)
            CelulaCabecalho("Nome", LARGURA_NOME)
        }
    }
}

@Composable
private fun CabecalhoCelulas(alturaTotal: Dp) {
    // Uma cor tonal do tema por trimestre (primary/secondary/tertiary), para
    // o cabeçalho ficar imediatamente legível ao arrastar horizontalmente
    // (qual bloco de 6 células pertence a qual trimestre) — e acompanhar a
    // cor de destaque escolhida no Perfil e o modo claro/escuro.
    val coresTrimestre = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary
    )
    Column(modifier = Modifier.width(LARGURA_TABELA_CELULAS).height(alturaTotal)) {
        Row(Modifier.width(LARGURA_TABELA_CELULAS).height(ALTURA_CABECALHO)) {
            ITENS_TRIMESTRE.forEachIndexed { i, tri ->
                CelulaCabecalhoTrimestre(texto = tri, largura = LARGURA_CELULA * 6, cor = coresTrimestre[i])
            }
            CelulaCabecalho("MF", LARGURA_CELULA, negrito = true)
        }
        Row(Modifier.width(LARGURA_TABELA_CELULAS).height(ALTURA_CABECALHO)) {
            repeat(3) { ROTULOS_TRIMESTRE.forEach { r -> CelulaCabecalho(r, LARGURA_CELULA) } }
            CelulaCabecalho("", LARGURA_CELULA)
        }
    }
}

/**
 * Célula de cabeçalho de trimestre, com fundo na cor Capulana correspondente
 * (a 15% de opacidade, para não pesar visualmente) e texto centrado — em vez
 * do texto "solto" à direita que [CelulaCabecalho] usa para as sub-colunas.
 */
@Composable
private fun CelulaCabecalhoTrimestre(texto: String, largura: Dp, cor: Color) {
    val corGrelha = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    Box(
        modifier = Modifier
            .size(width = largura, height = ALTURA_CABECALHO)
            .background(cor.copy(alpha = 0.15f))
            .grelhaCelula(corGrelha),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text       = texto,
            style      = MaterialTheme.typography.labelMedium,
            color      = cor,
            fontWeight = FontWeight.Bold
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DROPDOWN DO CABEÇALHO
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun DropdownCabecalho(
    itens       : List<String>,
    selecionado : Int,
    onSelecionar: (Int) -> Unit,
    modifier    : Modifier = Modifier
) {
    var aberto by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ALTURA_CABECALHO - 6.dp)
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication        = ripple(),
                    onClick           = { aberto = true }
                )
                .padding(horizontal = 8.dp),
            verticalAlignment   = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text       = itens[selecionado],
                style      = MaterialTheme.typography.labelMedium,
                color      = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines   = 1,
                overflow   = TextOverflow.Ellipsis,
                modifier   = Modifier.weight(1f)
            )
            Icon(
                imageVector         = Icons.Filled.ArrowDropDown,
                contentDescription  = null,
                tint                = MaterialTheme.colorScheme.onSurface,
                modifier            = Modifier.size(20.dp)
            )
        }

        DropdownMenu(
            expanded = aberto,
            onDismissRequest = { aberto = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh // Aplicação da sua cor específica[span_2](start_span)[span_2](end_span)
        ) {
            itens.forEachIndexed { i, texto ->
                DropdownMenuItem(
                    text    = { Text(texto) },
                    onClick = { onSelecionar(i); aberto = false }
                )
            }
        }

    }
}

// ─────────────────────────────────────────────────────────────────────────────
// CÉLULA DE CABEÇALHO
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CelulaCabecalho(texto: String, largura: Dp, negrito: Boolean = false) {
    val corGrelha = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    Box(
        modifier          = Modifier
            .size(width = largura, height = ALTURA_CABECALHO)
            .grelhaCelula(corGrelha),
        contentAlignment  = Alignment.CenterEnd
    ) {
        Text(
            text       = texto,
            style      = MaterialTheme.typography.labelMedium,
            color      = MaterialTheme.colorScheme.onSurface,
            fontWeight = if (negrito) FontWeight.Bold else FontWeight.SemiBold,
            modifier   = Modifier.padding(end = 4.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// LINHAS
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun LinhaRapida(
    index           : Int,
    aluno           : Aluno,
    store           : NotasStore,
    corTexto        : Color,
    campoRapido     : Int,
    trimestreRapido : Int,
    onResumoClick   : (Aluno) -> Unit,
    onMTAtualizada  : suspend (Long, String, Int, Float?) -> Unit
) {
    val (preenchidos, total) = store.progresso(aluno.id)

    Column {
        Row(
            modifier          = Modifier.fillMaxWidth().height(ALTURA_LINHA),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(LARGURA_NUM, ALTURA_LINHA)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = ripple(bounded = false),
                        onClick           = { onResumoClick(aluno) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AnelProgresso(preenchidos = preenchidos, total = total, modifier = Modifier.size(36.dp))
                Text(text = "${index + 1}", style = MaterialTheme.typography.labelSmall, color = corTexto)
            }

            Text(
                text     = abreviarNome(aluno.nome ?: ""),
                style    = MaterialTheme.typography.bodyMedium,
                color    = corTexto,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .width(LARGURA_NOME)
                    .padding(start = 8.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = ripple(),
                        onClick           = { onResumoClick(aluno) }
                    )
            )

            Box(
                modifier         = Modifier.weight(1f).fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                NotaCell(
                    valor         = store.valor(aluno.id, campoRapido),
                    altura        = ALTURA_LINHA,
                    onValorChange = { novo ->
                        store.editar(aluno.id, aluno.nome ?: "", campoRapido, novo)
                        store.recalcularTrimestre(aluno.id, aluno.nome ?: "", trimestreRapido, onMTAtualizada)
                    }
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
    }
}

/** Só Nº + Nome — coluna congelada, não se move com o scroll horizontal. */
@Composable
private fun LinhaFixa(
    index        : Int,
    aluno        : Aluno,
    store        : NotasStore,
    corGrelha    : Color,
    corTexto     : Color,
    onResumoClick: (Aluno) -> Unit,
    modifier     : Modifier = Modifier
) {
    val (preenchidos, total) = store.progresso(aluno.id)

    // O divisor horizontal desta linha é desenhado pelo chamador (TabelaModoNormal),
    // uma única vez para a linha inteira — ver comentário junto ao itemsIndexed.
    Row(
        modifier          = modifier.height(ALTURA_LINHA),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(LARGURA_NUM, ALTURA_LINHA)
                .grelhaCelula(corGrelha)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication        = ripple(bounded = false),
                    onClick           = { onResumoClick(aluno) }
                ),
            contentAlignment = Alignment.Center
        ) {
            AnelProgresso(preenchidos = preenchidos, total = total, modifier = Modifier.size(36.dp))
            Text(text = "${index + 1}", style = MaterialTheme.typography.labelSmall, color = corTexto)
        }

        Box(
            modifier = Modifier
                .width(LARGURA_NOME)
                .fillMaxHeight()
                .grelhaCelula(corGrelha)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication        = ripple(),
                    onClick           = { onResumoClick(aluno) }
                ),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text     = abreviarNome(aluno.nome ?: ""),
                style    = MaterialTheme.typography.bodyMedium,
                color    = corTexto,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

/**
 * As 18 células + Média Final de uma linha, no modo normal.
 *
 * O `Modifier.horizontalScroll` que desloca este conteúdo vive no Box que
 * embrulha cada linha (em TabelaModoNormal), lendo o MESMO ScrollState
 * partilhado pelo cabeçalho e por todas as outras linhas — por isso todas
 * avançam sempre em sincronia, mesmo havendo um Box por linha em vez de um
 * único Box ancestral. Como só as linhas visíveis existem (LazyColumn
 * recicla), ter um Box por linha não pesa mais nem com biliões de alunos.
 *
 * Não desenha o próprio HorizontalDivider — quem desenha é o chamador
 * (TabelaModoNormal), fora deste Box com horizontalScroll.
 */
@Composable
private fun LinhaCelulas(
    aluno         : Aluno,
    store         : NotasStore,
    corGrelha     : Color,
    onMTAtualizada: suspend (Long, String, Int, Float?) -> Unit
) {
    // O divisor horizontal desta linha é desenhado pelo chamador (TabelaModoNormal),
    // fora do Box com horizontalScroll — ver comentário junto ao itemsIndexed.
    Row(
        modifier          = Modifier.width(LARGURA_TABELA_CELULAS).height(ALTURA_LINHA),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0..17) {
            val isCalculado    = i % 6 == 3 || i % 6 == 5
            val trimestreCampo = i / 6 + 1
            NotaCell(
                valor             = store.valor(aluno.id, i),
                editavel          = !isCalculado,
                destaqueCalculado = isCalculado,
                largura           = LARGURA_CELULA,
                altura            = ALTURA_LINHA,
                onValorChange     = { novo ->
                    store.editar(aluno.id, aluno.nome ?: "", i, novo)
                    store.recalcularTrimestre(aluno.id, aluno.nome ?: "", trimestreCampo, onMTAtualizada)
                }
            )
        }

        // Média Final — cor de fundo plana, sem borda nem sombra
        val mf = store.mediaFinal(aluno.id)
        Box(
            modifier = Modifier
                .size(width = LARGURA_CELULA, height = ALTURA_LINHA)
                .background(
                    when {
                        mf == null -> Color.Transparent
                        mf < 10f   -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                        else       -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
                    }
                )
                .grelhaCelula(corGrelha),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text       = mf?.let { "%.1f".format(it) } ?: "-",
                style      = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color      = when {
                    mf == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    mf < 10f   -> MaterialTheme.colorScheme.error
                    else       -> MaterialTheme.colorScheme.tertiary
                }
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// CARTÃO DE DICA — sem Card/elevação, fundo plano nativo
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CartaoDica(onFechar: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(16.dp)
    ) {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically
        ) {
            Text(
                text       = "Como usar esta tela",
                style      = MaterialTheme.typography.titleSmall,
                color      = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onFechar) {
                Icon(Icons.Filled.Close, contentDescription = "Fechar")
            }
        }
        Text("Preenche os campos ACS e AT de cada trimestre.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface)
        Text("A MACS e a MT são calculadas automaticamente.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface)
        Text("Toca no ícone de progresso circular para ver o resumo individual do aluno.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface)
    }
}

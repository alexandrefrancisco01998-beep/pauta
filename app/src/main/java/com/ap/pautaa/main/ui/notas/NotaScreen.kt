package com.ap.pautaa.main.ui.notas

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import java.util.Locale

private val LARGURA_NUM        = 52.dp
private val LARGURA_NOME       = 160.dp
private val LARGURA_CELULA     = 68.dp
private val ALTURA_CABECALHO   = 38.dp
private val ALTURA_LINHA       = 56.dp
private val ROTULOS_TRIMESTRE  = listOf("1ºACS", "2ºACS", "3ºACS", "MACS", "AT", "MT")

private val ITENS_TRIMESTRE = listOf("1º Trimestre", "2º Trimestre", "3º Trimestre")
private val ITENS_CAMPO     = listOf("1ºACS", "2ºACS", "3ºACS", "AT")
private val CAMPO_OFFSETS   = listOf(0, 1, 2, 4)

private val LARGURA_TABELA_CELULAS = LARGURA_CELULA * 19

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun NotaScreen(
    alunos: List<Aluno>,
    store: INotasStore,
    mostrarDica: Boolean,
    modoRapido: Boolean,
    onFecharDica: () -> Unit,
    onMTAtualizada: suspend (Long, String, Int, Float?) -> Unit,
    modifier: Modifier = Modifier,
    carregandoAlunos: Boolean = false,
    onExamesClick: (() -> Unit)? = null
) {
    val listState        = rememberLazyListState()
    val scrollHorizontal = rememberScrollState()
    var alunoResumo      by remember { mutableStateOf<Aluno?>(null) }
    var trimestreRapido  by remember { mutableIntStateOf(1) }
    var campoRapidoIndex by remember { mutableIntStateOf(0) }
    var nomesOcultos     by remember { mutableStateOf(false) }

    LaunchedEffect(alunos, store) {
        (store as? NotasStore)?.configurarCodigosUnicosAlunos(
            alunos.associate { aluno -> aluno.id to aluno.codigoUnicoAluno }
        )
    }

    val alturaCabecalho = ALTURA_CABECALHO * 2
    val campoRapido = (trimestreRapido - 1) * 6 + CAMPO_OFFSETS[campoRapidoIndex]

    Column(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(rememberNestedScrollInteropConnection())
    ) {
        if (mostrarDica) CartaoDica(onFechar = onFecharDica)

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
                        nomesOcultos      = nomesOcultos,
                        onToggleNomes     = { nomesOcultos = !nomesOcultos },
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
                        nomesOcultos     = nomesOcultos,
                        onToggleNomes    = { nomesOcultos = !nomesOcultos },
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

@Composable
private fun TabelaModoRapido(
    alunos: List<Aluno>,
    store: INotasStore,
    listState: LazyListState,
    alturaCabecalho: Dp,
    trimestreRapido: Int,
    campoRapidoIndex: Int,
    campoRapido: Int,
    nomesOcultos: Boolean,
    onToggleNomes: () -> Unit,
    onTrimestreChange: (Int) -> Unit,
    onCampoChange: (Int) -> Unit,
    onResumoClick: (Aluno) -> Unit,
    onMTAtualizada: suspend (Long, String, Int, Float?) -> Unit
) {
    val corTexto = MaterialTheme.colorScheme.onSurface

    Column(modifier = Modifier.fillMaxSize()) {
        CabecalhoRapido(
            alturaTotal       = alturaCabecalho,
            trimestreRapido   = trimestreRapido,
            campoRapidoIndex  = campoRapidoIndex,
            nomesOcultos      = nomesOcultos,
            onToggleNomes     = onToggleNomes,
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
                    nomesOcultos    = nomesOcultos,
                    onResumoClick   = onResumoClick,
                    onMTAtualizada  = onMTAtualizada
                )
            }
        }
    }
}

@Composable
private fun TabelaModoNormal(
    alunos: List<Aluno>,
    store: INotasStore,
    listState: LazyListState,
    scrollHorizontal: ScrollState,
    alturaCabecalho: Dp,
    nomesOcultos: Boolean,
    onToggleNomes: () -> Unit,
    onResumoClick: (Aluno) -> Unit,
    onMTAtualizada: suspend (Long, String, Int, Float?) -> Unit
) {
    val larguraFixa = if (nomesOcultos) LARGURA_NUM else LARGURA_NUM + LARGURA_NOME
    val corGrelha = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val corTexto  = MaterialTheme.colorScheme.onSurface

    val temScrollHorizontal by remember { derivedStateOf { scrollHorizontal.value > 0 } }
    val alphaDivisor by animateFloatAsState(
        targetValue   = if (temScrollHorizontal) 1f else 0f,
        animationSpec = tween(150),
        label         = "alphaDivisor"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            CabecalhoFixo(
                alturaTotal   = alturaCabecalho,
                nomesOcultos  = nomesOcultos,
                onToggleNomes = onToggleNomes
            )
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
                            nomesOcultos  = nomesOcultos,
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
                    HorizontalDivider(color = corGrelha)
                }
            }
        }
    }
}

@Composable
private fun BotaoAlternarNomes(
    nomesOcultos: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(ALTURA_CABECALHO - 8.dp),
        shape = RoundedCornerShape(8.dp),
        color = if (nomesOcultos) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        border = BorderStroke(
            1.dp,
            if (nomesOcultos) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (nomesOcultos) Icons.Outlined.PersonAddAlt1 else Icons.Outlined.VisibilityOff,
                contentDescription = if (nomesOcultos) "Devolver nomes" else "Dispensar nomes",
                tint = if (nomesOcultos) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.secondary
                },
                modifier = Modifier.size(15.dp)
            )
            if (!nomesOcultos) {
                Text(
                    text = "Dispensar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CabecalhoRapido(
    alturaTotal      : Dp,
    trimestreRapido  : Int,
    campoRapidoIndex : Int,
    nomesOcultos     : Boolean,
    onToggleNomes    : () -> Unit,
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
            BotaoAlternarNomes(nomesOcultos = nomesOcultos, onClick = onToggleNomes)
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(ALTURA_CABECALHO),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CelulaCabecalho("Nº", LARGURA_NUM)
            if (!nomesOcultos) {
                CelulaCabecalho("Nome", LARGURA_NOME)
            }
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
private fun CabecalhoFixo(
    alturaTotal: Dp,
    nomesOcultos: Boolean,
    onToggleNomes: () -> Unit
) {
    val largura = if (nomesOcultos) LARGURA_NUM else LARGURA_NUM + LARGURA_NOME
    Column(modifier = Modifier.width(largura).height(alturaTotal)) {
        Row(
            modifier = Modifier
                .width(largura)
                .height(ALTURA_CABECALHO)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BotaoAlternarNomes(
                nomesOcultos = nomesOcultos,
                onClick = onToggleNomes,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Row(Modifier.height(ALTURA_CABECALHO)) {
            CelulaCabecalho("Nº", LARGURA_NUM)
            if (!nomesOcultos) {
                CelulaCabecalho("Nome", LARGURA_NOME)
            }
        }
    }
}

@Composable
private fun CabecalhoCelulas(alturaTotal: Dp) {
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
                imageVector        = Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint               = MaterialTheme.colorScheme.onSurface,
                modifier           = Modifier.size(20.dp)
            )
        }

        DropdownMenu(
            expanded = aberto,
            onDismissRequest = { aberto = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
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

@Composable
private fun LinhaRapida(
    index           : Int,
    aluno           : Aluno,
    store           : INotasStore,
    corTexto        : Color,
    campoRapido     : Int,
    trimestreRapido : Int,
    nomesOcultos    : Boolean,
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

            if (!nomesOcultos) {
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
            }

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

@Composable
private fun LinhaFixa(
    index        : Int,
    aluno        : Aluno,
    store        : INotasStore,
    corGrelha    : Color,
    corTexto     : Color,
    nomesOcultos : Boolean,
    onResumoClick: (Aluno) -> Unit,
    modifier     : Modifier = Modifier
) {
    val (preenchidos, total) = store.progresso(aluno.id)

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

        if (!nomesOcultos) {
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
}

@Composable
private fun LinhaCelulas(
    aluno         : Aluno,
    store         : INotasStore,
    corGrelha     : Color,
    onMTAtualizada: suspend (Long, String, Int, Float?) -> Unit
) {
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
                text       = mf?.let { String.format(Locale.US, "%.1f", it) } ?: "-",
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
        Text(
            "Preenche os campos ACS e AT de cada trimestre.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            "A MACS e a MT são calculadas automaticamente.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            "Toca no ícone de progresso circular para ver o resumo individual do aluno.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

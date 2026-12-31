package com.ap.pautaa.main.ui.alunos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ap.pautaa.Aluno
import com.ap.pautaa.R

@Composable
private fun iconeGenero(genero: String): ImageVector =
    if (genero == "H") Icons.Default.Male else Icons.Default.Female

@Composable
fun ListaAlunosContent(
    alunos: List<Aluno>,
    onEditAluno: (Aluno) -> Unit,
    onDeleteAluno: (Aluno) -> Unit,
    onVerCodigoAluno: (Aluno) -> Unit,
    onImprimirAluno: (Aluno) -> Unit,
    onEditarSituacao: ((Aluno) -> Unit)? = null,
    onMarcarPresenca: (() -> Unit)? = null,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState()
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // Correção aplicada: O card de presença só aparece se houver função E a lista de alunos não estiver vazia
        if (onMarcarPresenca != null && alunos.isNotEmpty()) {
            item(key = "card_presenca") {
                CardPresencaTopo(
                    onMarcarPresenca = onMarcarPresenca,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
        }

        itemsIndexed(alunos, key = { _, a -> a.id }) { index, aluno ->
            AlunoCard(
                aluno = aluno,
                index = index,
                isFirst = index == 0,
                onEdit = { onEditAluno(aluno) },
                onDelete = { onDeleteAluno(aluno) },
                onVerCodigo = { onVerCodigoAluno(aluno) },
                onImprimir = { onImprimirAluno(aluno) },
                onEditarSituacao = onEditarSituacao?.let { cb -> { cb(aluno) } }
            )
        }

        item { Spacer(Modifier.height(88.dp)) }
    }
}

@Composable
fun CardPresencaTopo(
    onMarcarPresenca: () -> Unit,
    modifier: Modifier = Modifier
) {
    var visivel by rememberSaveable { mutableStateOf(true) }

    AnimatedVisibility(
        visible = visivel,
        exit = shrinkVertically() + fadeOut()
    ) {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(
                        onClick = { visivel = false },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.alunos_fechar_sugestao),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_presenca),
                        contentDescription = stringResource(R.string.alunos_marcar_presenca_titulo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.alunos_marcar_presenca_titulo),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.alunos_marcar_presenca_sub),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Surface(
                    onClick = onMarcarPresenca,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.alunos_comecar_marcar_presenca),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AlunoCard(
    aluno: Aluno,
    index: Int,
    isFirst: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onVerCodigo: () -> Unit,
    onImprimir: () -> Unit,
    onEditarSituacao: (() -> Unit)? = null
) {
    var menuAberto by remember { mutableStateOf(false) }

    val corGenero = when {
        aluno.statusSaida == "saiu" -> MaterialTheme.colorScheme.error
        aluno.genero == "H"         -> MaterialTheme.colorScheme.primary
        else                        -> Color(0xFFB5006B)
    }
    val corLinha = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)

    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                if (!isFirst) {
                    drawLine(
                        color = corLinha,
                        start = Offset(14.dp.toPx(), 0f),
                        end = Offset(size.width - 14.dp.toPx(), 0f),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = iconeGenero(aluno.genero),
                contentDescription = if (aluno.genero == "H") stringResource(R.string.pdf_homens) else stringResource(R.string.pdf_mulheres),
                tint = corGenero,
                modifier = Modifier.size(26.dp)
            )

            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    text = "${index + 1}. ${aluno.nome}",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.alunos_anos_genero, aluno.idade, if (aluno.genero == "H") "M" else "F"),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (aluno.ehOrfao) {
                        AlunoTagBadge(
                            texto = stringResource(R.string.alunos_tag_orfao),
                            containerColor = Color(0xFFF3D9A4),
                            contentColor = Color(0xFF8A5A00)
                        )
                    }
                    if (aluno.temDeficiencia) {
                        AlunoTagBadge(
                            texto = stringResource(R.string.alunos_tag_nee),
                            containerColor = Color(0xFFE0D4EA),
                            contentColor = Color(0xFF5B3A75)
                        )
                    }
                    if (aluno.statusSaida == "saiu") {
                        AlunoTagBadge(
                            texto = aluno.motivoSaida.ifBlank { stringResource(R.string.alunos_tag_saiu) },
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    if (aluno.entradaTardia) {
                        AlunoTagBadge(
                            texto = stringResource(R.string.alunos_tag_entrou),
                            containerColor = Color(0xFFD4EDDA),
                            contentColor = Color(0xFF1A6B35)
                        )
                    }
                }
            }

            Box {
                IconButton(onClick = { menuAberto = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.alunos_mais_opcoes))
                }
                DropdownMenu(
                    expanded = menuAberto,
                    onDismissRequest = { menuAberto = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.alunos_ver_codigo)) },
                        leadingIcon = { Icon(Icons.Default.QrCode, contentDescription = null) },
                        onClick = { menuAberto = false; onVerCodigo() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.alunos_editar)) },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = { menuAberto = false; onEdit() }
                    )
                    if (onEditarSituacao != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.alunos_entrada_saida)) },
                            leadingIcon = { Icon(Icons.Default.EventNote, contentDescription = null) },
                            onClick = { menuAberto = false; onEditarSituacao() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.alunos_imprimir_ficha)) },
                        leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                        onClick = { menuAberto = false; onImprimir() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.alunos_excluir)) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = { menuAberto = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
fun AlunoTagBadge(
    texto: String,
    containerColor: Color,
    contentColor: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = texto,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = contentColor
        )
    }
}

@Composable
fun EmptyState(isSearching: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(32.dp)
    ) {
        Icon(
            Icons.Default.Groups,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.outline
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (isSearching) stringResource(R.string.alunos_nenhum_encontrado)
            else stringResource(R.string.alunos_ainda_nao_ha),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            fontSize = 15.sp
        )
    }
}

@Composable
fun AlunosFiltroPilulas(
    filtroSelecionado: FiltroListaAlunos,
    onFiltroChange: (FiltroListaAlunos) -> Unit,
    total: Int = 0,
    orfaos: Int = 0,
    deficientes: Int = 0,
    saidas: Int = 0
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.TODOS,
            onClick = { onFiltroChange(FiltroListaAlunos.TODOS) },
            label = { Text(stringResource(R.string.alunos_pilula_alunos, total), fontSize = 12.sp) },
            leadingIcon = if (filtroSelecionado == FiltroListaAlunos.TODOS) {
                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
            } else null
        )
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.IDADE,
            onClick = { onFiltroChange(FiltroListaAlunos.IDADE) },
            label = { Text(stringResource(R.string.alunos_pilula_idade), fontSize = 12.sp) }
        )
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.DEFICIENCIA,
            onClick = {
                onFiltroChange(
                    if (filtroSelecionado == FiltroListaAlunos.DEFICIENCIA) FiltroListaAlunos.TODOS
                    else FiltroListaAlunos.DEFICIENCIA
                )
            },
            label = { Text(stringResource(R.string.alunos_pilula_def, deficientes), fontSize = 12.sp) }
        )
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.ORFAOS,
            onClick = {
                onFiltroChange(
                    if (filtroSelecionado == FiltroListaAlunos.ORFAOS) FiltroListaAlunos.TODOS
                    else FiltroListaAlunos.ORFAOS
                )
            },
            label = { Text(stringResource(R.string.alunos_pilula_orfaos, orfaos), fontSize = 12.sp) }
        )
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.SAIDAS,
            onClick = {
                onFiltroChange(
                    if (filtroSelecionado == FiltroListaAlunos.SAIDAS) FiltroListaAlunos.TODOS
                    else FiltroListaAlunos.SAIDAS
                )
            },
            label = { Text(stringResource(R.string.alunos_pilula_saidas, saidas), fontSize = 12.sp) }
        )
    }
}

private enum class BarraEntradaSaida { ALUNO, SAIU, ENTROU }

@Composable
fun DialogoEntradaSaida(
    aluno: Aluno,
    onDismiss: () -> Unit,
    onSalvarEntrada: () -> Unit,
    onSalvarSaida: (MotivoSaida) -> Unit
) {
    var barraAberta by remember { mutableStateOf<BarraEntradaSaida?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                BarraAcordeao(
                    expandido = false,
                    onClickHeader = {},
                    header = {
                        IconeCirculoLinha(icone = Icons.Default.RadioButtonChecked)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = aluno.nome,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                ) {}

                BarraAcordeao(
                    expandido = barraAberta == BarraEntradaSaida.SAIU,
                    onClickHeader = {
                        barraAberta = if (barraAberta == BarraEntradaSaida.SAIU) null
                        else BarraEntradaSaida.SAIU
                    },
                    header = {
                        Text(
                            text = stringResource(R.string.alunos_esse_aluno_saiu),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                ) {
                    OpcaoEntradaSaida(
                        icone = Icons.Default.Block,
                        texto = stringResource(R.string.alunos_motivo_faleceu),
                        onClick = {
                            onSalvarSaida(MotivoSaida.FALECIDO)
                            onDismiss()
                        }
                    )
                    DivisoriaOpcao()
                    OpcaoEntradaSaida(
                        icone = Icons.Default.ExitToApp,
                        texto = stringResource(R.string.alunos_motivo_desistiu),
                        onClick = {
                            onSalvarSaida(MotivoSaida.DESISTENTE)
                            onDismiss()
                        }
                    )
                    DivisoriaOpcao()
                    OpcaoEntradaSaida(
                        icone = Icons.Default.SwapHoriz,
                        texto = stringResource(R.string.alunos_motivo_transferiu),
                        onClick = {
                            onSalvarSaida(MotivoSaida.TRANSFERIDO)
                            onDismiss()
                        }
                    )
                }

                BarraAcordeao(
                    expandido = barraAberta == BarraEntradaSaida.ENTROU,
                    onClickHeader = {
                        barraAberta = if (barraAberta == BarraEntradaSaida.ENTROU) null
                        else BarraEntradaSaida.ENTROU
                    },
                    header = {
                        Text(
                            text = stringResource(R.string.alunos_esse_aluno_entrou),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                ) {
                    OpcaoEntradaSaida(
                        icone = Icons.Default.Check,
                        texto = stringResource(R.string.alunos_sim_entrou),
                        corFundoIcone = Color(0xFFDCF5E1),
                        corIcone = Color(0xFF1A6B35),
                        onClick = {
                            onSalvarEntrada()
                            onDismiss()
                        }
                    )
                    DivisoriaOpcao()
                    OpcaoEntradaSaida(
                        icone = Icons.Default.Close,
                        texto = stringResource(R.string.alunos_nao_entrou),
                        corFundoIcone = Color(0xFFFCE3E1),
                        corIcone = Color(0xFFB3261E),
                        onClick = onDismiss
                    )
                }
            }
        }
    }
}

@Composable
private fun BarraAcordeao(
    expandido: Boolean,
    onClickHeader: () -> Unit,
    header: @Composable RowScope.() -> Unit,
    conteudo: @Composable ColumnScope.() -> Unit
) {
    val corFundo = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
    val raioPill = 28.dp

    Column {
        Surface(
            color = corFundo,
            shape = if (expandido)
                RoundedCornerShape(topStart = raioPill, topEnd = raioPill)
            else
                RoundedCornerShape(raioPill),
            onClick = onClickHeader,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                header()
                Icon(
                    imageVector = if (expandido) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expandido) stringResource(R.string.alunos_recolher) else stringResource(R.string.alunos_expandir),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        AnimatedVisibility(visible = expandido) {
            Surface(
                color = corFundo,
                shape = RoundedCornerShape(bottomStart = raioPill, bottomEnd = raioPill),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(content = conteudo)
            }
        }
    }
}

@Composable
private fun IconeCirculoLinha(icone: ImageVector) {
    Icon(
        imageVector = icone,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp)
    )
}

@Composable
private fun OpcaoEntradaSaida(
    icone: ImageVector,
    texto: String,
    corFundoIcone: Color = Color(0xFFF3E1E6),
    corIcone: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(50))
                .background(corFundoIcone),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icone,
                contentDescription = null,
                tint = corIcone,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = texto,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DivisoriaOpcao() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 20.dp, end = 20.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    )
}
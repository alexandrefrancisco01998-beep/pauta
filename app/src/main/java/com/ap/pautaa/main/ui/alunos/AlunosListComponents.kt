package com.ap.pautaa.main.ui.alunos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ap.pautaa.Aluno
import com.ap.pautaa.R

// ─────────────────────────────────────────────────────────────────────────────
//  ÍCONES DE GÉNERO  (símbolo ♂ / ♀ via ImageVector embutido)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun iconeGenero(genero: String): ImageVector =
    if (genero == "H") Icons.Default.Male else Icons.Default.Female

// ─────────────────────────────────────────────────────────────────────────────
//  LISTA PRINCIPAL
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ListaAlunosContent(
    alunos: List<Aluno>,
    onEditAluno: (Aluno) -> Unit,
    onDeleteAluno: (Aluno) -> Unit,
    onVerCodigoAluno: (Aluno) -> Unit,
    onImprimirAluno: (Aluno) -> Unit,
    // Null = item não aparece no menu; passado pela AlunosScreen
    onEditarSituacao: ((Aluno) -> Unit)? = null,
    // Card de presença no topo — null = não exibe
    onMarcarPresenca: (() -> Unit)? = null,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState()
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        if (onMarcarPresenca != null) {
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

// ─────────────────────────────────────────────────────────────────────────────
//  CARD DE PRESENÇA
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun CardPresencaTopo(
    onMarcarPresenca: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Ocultar temporariamente — volta ao reabrir a tela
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

                // Botão × no canto superior direito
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
                            contentDescription = "Fechar sugestão",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Cabeçalho: imagem + título e descrição
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    // Substitui R.drawable.ic_presenca pelo drawable real do projeto
                    Image(
                        painter = painterResource(id = R.drawable.ic_presenca),
                        contentDescription = "Marcar presença",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Marcar presença",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Se precisar marcar presença",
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
                            text = "Começar marcar presença",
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

// ─────────────────────────────────────────────────────────────────────────────
//  CARD DE ALUNO
// ─────────────────────────────────────────────────────────────────────────────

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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // ── Ícone ♂ / ♀ ──────────────────────────────────────────────
            Icon(
                imageVector = iconeGenero(aluno.genero),
                contentDescription = if (aluno.genero == "H") "Masculino" else "Feminino",
                tint = corGenero,
                modifier = Modifier.size(26.dp)
            )

            Spacer(Modifier.width(12.dp))

            // ── Informação ───────────────────────────────────────────────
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
                        text = "${aluno.idade} anos · ${if (aluno.genero == "H") "M" else "F"}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (aluno.ehOrfao) {
                        AlunoTagBadge(
                            texto = "Órfão",
                            containerColor = Color(0xFFF3D9A4),
                            contentColor = Color(0xFF8A5A00)
                        )
                    }
                    if (aluno.temDeficiencia) {
                        AlunoTagBadge(
                            texto = "NEE",
                            containerColor = Color(0xFFE0D4EA),
                            contentColor = Color(0xFF5B3A75)
                        )
                    }
                    if (aluno.statusSaida == "saiu") {
                        AlunoTagBadge(
                            texto = aluno.motivoSaida.ifBlank { "Saiu" },
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    if (aluno.entradaTardia) {
                        AlunoTagBadge(
                            texto = "Entrou",
                            containerColor = Color(0xFFD4EDDA),
                            contentColor = Color(0xFF1A6B35)
                        )
                    }
                }
            }

            // ── Menu ─────────────────────────────────────────────────────
            Box {
                IconButton(onClick = { menuAberto = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Mais opções")
                }
                DropdownMenu(
                    expanded = menuAberto,
                    onDismissRequest = { menuAberto = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Ver código") },
                        leadingIcon = { Icon(Icons.Default.QrCode, contentDescription = null) },
                        onClick = { menuAberto = false; onVerCodigo() }
                    )
                    DropdownMenuItem(
                        text = { Text("Editar") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = { menuAberto = false; onEdit() }
                    )
                    if (onEditarSituacao != null) {
                        DropdownMenuItem(
                            text = { Text("Entrada/Saída") },
                            leadingIcon = { Icon(Icons.Default.EventNote, contentDescription = null) },
                            onClick = { menuAberto = false; onEditarSituacao() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Imprimir ficha") },
                        leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                        onClick = { menuAberto = false; onImprimir() }
                    )
                    DropdownMenuItem(
                        text = { Text("Excluir") },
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

// ─────────────────────────────────────────────────────────────────────────────
//  BADGE DE TAG
// ─────────────────────────────────────────────────────────────────────────────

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

// ─────────────────────────────────────────────────────────────────────────────
//  ESTADO VAZIO
// ─────────────────────────────────────────────────────────────────────────────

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
            text = if (isSearching) "Nenhum aluno encontrado"
                   else "Ainda não há alunos nesta turma",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            fontSize = 15.sp
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  PÍLULAS DE FILTRO
// ─────────────────────────────────────────────────────────────────────────────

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
            label = { Text("Alunos $total", fontSize = 12.sp) },
            leadingIcon = if (filtroSelecionado == FiltroListaAlunos.TODOS) {
                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
            } else null
        )
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.IDADE,
            onClick = { onFiltroChange(FiltroListaAlunos.IDADE) },
            label = { Text("Idade", fontSize = 12.sp) }
        )
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.DEFICIENCIA,
            onClick = {
                onFiltroChange(
                    if (filtroSelecionado == FiltroListaAlunos.DEFICIENCIA) FiltroListaAlunos.TODOS
                    else FiltroListaAlunos.DEFICIENCIA
                )
            },
            label = { Text("Def. $deficientes", fontSize = 12.sp) }
        )
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.ORFAOS,
            onClick = {
                onFiltroChange(
                    if (filtroSelecionado == FiltroListaAlunos.ORFAOS) FiltroListaAlunos.TODOS
                    else FiltroListaAlunos.ORFAOS
                )
            },
            label = { Text("Órfãos $orfaos", fontSize = 12.sp) }
        )
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.SAIDAS,
            onClick = {
                onFiltroChange(
                    if (filtroSelecionado == FiltroListaAlunos.SAIDAS) FiltroListaAlunos.TODOS
                    else FiltroListaAlunos.SAIDAS
                )
            },
            label = { Text("Saídas $saidas", fontSize = 12.sp) }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  DIÁLOGO DE ENTRADA / SAÍDA — três barras empilhadas, cada uma um
//  acordeão independente (nome do aluno, "Esse aluno saiu?", "Esse aluno
//  entrou?"). Fechada = 1 barra totalmente arredondada (pill). Aberta =
//  expande mostrando as opções internas com divisórias, topo arredondado,
//  meio retangular, base arredondada. Cada opção é uma linha com um ícone
//  emoji à esquerda — não um RadioButton.
// ─────────────────────────────────────────────────────────────────────────────

// Qual das três barras está expandida no momento. Nenhuma → todas fechadas.
private enum class BarraEntradaSaida { ALUNO, SAIU, ENTROU }

@Composable
fun DialogoEntradaSaida(
    aluno: Aluno,
    onDismiss: () -> Unit,
    onSalvarEntrada: () -> Unit,           // entrou transferido — salva sem perguntas
    onSalvarSaida: (MotivoSaida) -> Unit   // saiu — precisa de motivo
) {
    // Barra atualmente aberta — independente entre as três.
    var barraAberta by remember { mutableStateOf<BarraEntradaSaida?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // ── Barra 1: nome do aluno (sempre fechada, só identificação) ──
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

            // ── Barra 2: "Esse aluno saiu?" ─────────────────────────────────
            BarraAcordeao(
                expandido = barraAberta == BarraEntradaSaida.SAIU,
                onClickHeader = {
                    barraAberta = if (barraAberta == BarraEntradaSaida.SAIU) null
                                  else BarraEntradaSaida.SAIU
                },
                header = {
                    Text(
                        text = "Esse aluno saiu?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            ) {
                OpcaoEntradaSaida(
                    emoji = "🕊️",
                    texto = "Faleceu",
                    onClick = {
                        onSalvarSaida(MotivoSaida.FALECIDO)
                        onDismiss()
                    }
                )
                DivisoriaOpcao()
                OpcaoEntradaSaida(
                    emoji = "🚪",
                    texto = "Desistiu",
                    onClick = {
                        onSalvarSaida(MotivoSaida.DESISTENTE)
                        onDismiss()
                    }
                )
                DivisoriaOpcao()
                OpcaoEntradaSaida(
                    emoji = "🔄",
                    texto = "Transferiu",
                    onClick = {
                        onSalvarSaida(MotivoSaida.TRANSFERIDO)
                        onDismiss()
                    }
                )
            }

            // ── Barra 3: "Esse aluno entrou?" ───────────────────────────────
            BarraAcordeao(
                expandido = barraAberta == BarraEntradaSaida.ENTROU,
                onClickHeader = {
                    barraAberta = if (barraAberta == BarraEntradaSaida.ENTROU) null
                                  else BarraEntradaSaida.ENTROU
                },
                header = {
                    Text(
                        text = "Esse aluno entrou?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            ) {
                OpcaoEntradaSaida(
                    emoji = "✅",
                    texto = "Sim, entrou",
                    corFundoIcone = Color(0xFFDCF5E1),
                    onClick = {
                        onSalvarEntrada()
                        onDismiss()
                    }
                )
                DivisoriaOpcao()
                OpcaoEntradaSaida(
                    emoji = "❌",
                    texto = "Não entrou",
                    corFundoIcone = Color(0xFFFCE3E1),
                    // "Não entrou" fecha o diálogo direto, sem salvar nada.
                    onClick = onDismiss
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  BARRA-ACORDEÃO — bloco reutilizável para as três barras do diálogo.
//  Fechado: cantos totalmente arredondados (pill). Aberto: cantos
//  arredondados só no topo (o conteúdo, com cantos arredondados só na
//  base, fecha visualmente o "pill" por baixo).
// ─────────────────────────────────────────────────────────────────────────────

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
        // ── Topo: sempre arredondado ────────────────────────────────────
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
                    contentDescription = if (expandido) "Recolher" else "Expandir",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // ── Corpo: meio retangular, base arredondada ────────────────────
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

// Círculo pequeno à esquerda da barra do nome (ícone neutro de identificação).
@Composable
private fun IconeCirculoLinha(icone: ImageVector) {
    Icon(
        imageVector = icone,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp)
    )
}

// Uma linha de opção dentro de uma barra expandida — círculo com emoji à
// esquerda + texto, sem RadioButton. Toda a linha é clicável e cada
// escolha aplica e fecha o diálogo imediatamente (não há botão Guardar).
@Composable
private fun OpcaoEntradaSaida(
    emoji: String,
    texto: String,
    corFundoIcone: Color = Color(0xFFF3E1E6),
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
            Text(text = emoji, fontSize = 15.sp)
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = texto,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

// Divisória fina e sutil entre as opções de uma mesma barra expandida.
@Composable
private fun DivisoriaOpcao() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 20.dp, end = 20.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    )
}

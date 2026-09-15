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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.semantics.Role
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
//  DIÁLOGO DE ENTRADA / SAÍDA — card único em "acordeão", no espírito do
//  seletor de câmara do Android: header com ícone + nome + chevron, que
//  expande para as opções empilhadas dentro do mesmo card.
// ─────────────────────────────────────────────────────────────────────────────

// Qual grupo de opções está expandido dentro do card. Nenhum → card fechado.
private enum class GrupoEntradaSaida { SAIU, ENTROU }

@Composable
fun DialogoEntradaSaida(
    aluno: Aluno,
    onDismiss: () -> Unit,
    onSalvarEntrada: () -> Unit,           // entrou transferido — salva sem perguntas
    onSalvarSaida: (MotivoSaida) -> Unit   // saiu — precisa de motivo
) {
    // Grupo atualmente aberto (null = card fechado, mostra só o header)
    var grupoAberto by remember { mutableStateOf<GrupoEntradaSaida?>(null) }
    // Resposta dentro do grupo "Entrou": null = nada escolhido ainda
    var entrouConfirmado by remember { mutableStateOf<Boolean?>(null) }
    // Motivo escolhido dentro do grupo "Saiu"
    var motivoSelecionado by remember { mutableStateOf<MotivoSaida?>(null) }

    val corDestaque = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {

                // ── Header: ícone + nome do aluno + chevron ────────────────
                // Clicar aqui alterna o card inteiro aberto/fechado (usa o
                // grupo "Saiu" como estado padrão de abertura, igual ao
                // acordeão de referência).
                val expandido = grupoAberto != null
                Surface(
                    color = corDestaque,
                    shape = if (expandido)
                        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    else
                        RoundedCornerShape(24.dp),
                    onClick = {
                        grupoAberto = if (expandido) null else GrupoEntradaSaida.SAIU
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = aluno.nome,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = if (expandido) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expandido) "Recolher" else "Expandir",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // ── Corpo expansível ────────────────────────────────────────
                AnimatedVisibility(visible = expandido) {
                    Column {

                        // Linha "Saiu" / "Entrou" — os dois grupos alternáveis,
                        // como as linhas de metadados no exemplo.
                        HorizontalDivider()
                        LinhaGrupoAcordeao(
                            texto = "Saiu",
                            selecionado = grupoAberto == GrupoEntradaSaida.SAIU,
                            onClick = {
                                grupoAberto = GrupoEntradaSaida.SAIU
                                entrouConfirmado = null
                            }
                        )
                        AnimatedVisibility(visible = grupoAberto == GrupoEntradaSaida.SAIU) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 32.dp, end = 16.dp, bottom = 12.dp)
                                    .selectableGroup(),
                                verticalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                MotivoSaida.entries.forEach { motivo ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .selectable(
                                                selected = motivoSelecionado == motivo,
                                                onClick = { motivoSelecionado = motivo },
                                                role = Role.RadioButton
                                            )
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = motivoSelecionado == motivo, onClick = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(motivo.label, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }

                        HorizontalDivider()
                        LinhaGrupoAcordeao(
                            texto = "Entrou",
                            selecionado = grupoAberto == GrupoEntradaSaida.ENTROU,
                            onClick = {
                                grupoAberto = GrupoEntradaSaida.ENTROU
                                motivoSelecionado = null
                            }
                        )
                        AnimatedVisibility(visible = grupoAberto == GrupoEntradaSaida.ENTROU) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 32.dp, end = 16.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = entrouConfirmado == true,
                                    onClick = { entrouConfirmado = true }
                                )
                                Text(
                                    "Sim",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.clickable { entrouConfirmado = true }
                                )
                                Spacer(Modifier.width(20.dp))
                                RadioButton(
                                    selected = entrouConfirmado == false,
                                    // "Não" fecha o diálogo na hora, sem salvar nada.
                                    onClick = { entrouConfirmado = false; onDismiss() }
                                )
                                Text(
                                    "Não",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.clickable { entrouConfirmado = false; onDismiss() }
                                )
                            }
                        }

                        HorizontalDivider()

                        // ── Rodapé de ações ─────────────────────────────────
                        // "Entrou" + "Sim" → Guardar confirma entrada transferida.
                        // "Entrou" + "Não" → já fechou direto ao clicar (acima).
                        // "Saiu" com motivo escolhido → Guardar salva o motivo.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onDismiss) { Text("Cancelar") }
                            Spacer(Modifier.width(4.dp))

                            val podeGuardar = when (grupoAberto) {
                                GrupoEntradaSaida.ENTROU -> entrouConfirmado == true
                                GrupoEntradaSaida.SAIU   -> motivoSelecionado != null
                                null                      -> false
                            }

                            Button(
                                enabled = podeGuardar,
                                onClick = {
                                    when (grupoAberto) {
                                        GrupoEntradaSaida.ENTROU -> {
                                            onSalvarEntrada()
                                            onDismiss()
                                        }
                                        GrupoEntradaSaida.SAIU -> {
                                            motivoSelecionado?.let {
                                                onSalvarSaida(it)
                                                onDismiss()
                                            }
                                        }
                                        null -> Unit
                                    }
                                }
                            ) { Text("Guardar") }
                        }
                    }
                }
            }
        }
    }
}

// Linha simples de grupo dentro do acordeão (ex.: "Saiu", "Entrou"), com
// radio à esquerda indicando qual dos dois grupos está ativo no momento.
@Composable
private fun LinhaGrupoAcordeao(texto: String, selecionado: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selecionado, onClick = onClick)
        Spacer(Modifier.width(4.dp))
        Text(
            texto,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
    }
}

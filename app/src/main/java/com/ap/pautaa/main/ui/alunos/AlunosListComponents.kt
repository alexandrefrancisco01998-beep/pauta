package com.ap.pautaa.main.ui.alunos

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno

@Composable
fun ListaAlunosContent(
    alunos: List<Aluno>,
    onEditAluno: (Aluno) -> Unit,
    onDeleteAluno: (Aluno) -> Unit,
    onVerCodigoAluno: (Aluno) -> Unit,
    onImprimirAluno: (Aluno) -> Unit,
    // Opcional: só a tela de Alunos ONLINE passa isto — abre um dialog para editar
    // entradaTardia/statusSaida/motivoSaida, usados pelo Mapa de Aproveitamento
    // Pedagógico. A tela local não passa (default null = item não aparece no menu).
    onEditarSituacao: ((Aluno) -> Unit)? = null,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState()
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, top = 0.dp, end = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        itemsIndexed(alunos, key = { _, a -> a.id }) { index, aluno ->
            AlunoCard(
                aluno = aluno,
                index = index,
                isFirst = index == 0,
                onEdit = { onEditAluno(aluno) },
                onDelete = { onDeleteAluno(aluno) },
                onVerCodigo = { onVerCodigoAluno(aluno) },
                onImprimir = { onImprimirAluno(aluno) },
                onEditarSituacao = onEditarSituacao?.let { callback -> ({ callback(aluno) }) }
            )
        }
        item { Spacer(Modifier.height(88.dp)) }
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
    var expanded by remember { mutableStateOf(false) }
    val statusColor = when {
        aluno.statusSaida == "saiu" -> MaterialTheme.colorScheme.error
        else                         -> MaterialTheme.colorScheme.primary
    }
    val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)

    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                if (!isFirst) {
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, 0f),
                        strokeWidth = 1.dp.toPx()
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
            Icon(
                if (aluno.genero == "H") Icons.Default.Man else Icons.Default.Woman,
                contentDescription = if (aluno.genero == "H") "Homem" else "Mulher",
                tint = statusColor,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${index + 1}. ${aluno.nome}",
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
                        "${aluno.idade} anos · ${if (aluno.genero == "H") "M" else "F"}",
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
                }
            }
            Box {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Mais opções")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Ver código") },
                        leadingIcon = { Icon(Icons.Default.QrCode, contentDescription = null) },
                        onClick = { expanded = false; onVerCodigo() }
                    )
                    DropdownMenuItem(
                        text = { Text("Editar") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = { expanded = false; onEdit() }
                    )
                    if (onEditarSituacao != null) {
                        DropdownMenuItem(
                            text = { Text("Situação na turma") },
                            leadingIcon = { Icon(Icons.Default.EventNote, contentDescription = null) },
                            onClick = { expanded = false; onEditarSituacao() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Imprimir ficha") },
                        leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                        onClick = { expanded = false; onImprimir() }
                    )
                    DropdownMenuItem(
                        text = { Text("Excluir") },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { expanded = false; onDelete() }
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
            if (isSearching) "Nenhum aluno encontrado" else "Ainda não há alunos nesta turma",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            fontSize = 15.sp
        )
    }
}

/**
 * Pílulas de filtro: Alunos (total) / Idade / Def. (deficientes) / Órfãos.
 * Não é mais usada pela TopBar de Alunos — o título ali agora mostra os
 * contadores numa única linha ("Alunos 129 · Def. 7 · Órfãos 3"), com um
 * menu embutido para Def./Órfãos (ver AlunosTituloComContadores em
 * TopBar.kt) e o ícone 📊dedicado para Idade/Mapa da Turma. Mantida aqui
 * caso sirva de filtro secundário dentro de alguma sub-tela.
 */
@Composable
fun AlunosFiltroPilulas(
    filtroSelecionado: FiltroListaAlunos,
    onFiltroChange: (FiltroListaAlunos) -> Unit,
    total: Int = 0,
    orfaos: Int = 0,
    deficientes: Int = 0
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.TODOS,
            onClick = { onFiltroChange(FiltroListaAlunos.TODOS) },
            label = { Text("Alunos $total") },
            leadingIcon = if (filtroSelecionado == FiltroListaAlunos.TODOS) {
                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
            } else null
        )
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.IDADE,
            onClick = { onFiltroChange(FiltroListaAlunos.IDADE) },
            label = { Text("Idade") }
        )
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.DEFICIENCIA,
            onClick = {
                onFiltroChange(
                    if (filtroSelecionado == FiltroListaAlunos.DEFICIENCIA) FiltroListaAlunos.TODOS
                    else FiltroListaAlunos.DEFICIENCIA
                )
            },
            label = { Text("Def. $deficientes") }
        )
        FilterChip(
            selected = filtroSelecionado == FiltroListaAlunos.ORFAOS,
            onClick = {
                onFiltroChange(
                    if (filtroSelecionado == FiltroListaAlunos.ORFAOS) FiltroListaAlunos.TODOS
                    else FiltroListaAlunos.ORFAOS
                )
            },
            label = { Text("Órfãos $orfaos") }
        )
    }
}

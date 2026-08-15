package com.ap.pautaa.main.ui.alunos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno

@Composable
fun ListaAlunosContent(
    alunos: List<Aluno>,
    modoExportacao: Boolean,
    pilhasVisiveis: Boolean,
    filtroGenero: FiltroExportacao,
    onFiltroGeneroChange: (FiltroExportacao) -> Unit,
    onOpenEstatisticas: () -> Unit,
    onOpenOrfaos: () -> Unit,
    onOpenDeficiencia: () -> Unit,
    onEditAluno: (Aluno) -> Unit,
    onDeleteAluno: (Aluno) -> Unit,
    onVerCodigoAluno: (Aluno) -> Unit,
    onImprimirAluno: (Aluno) -> Unit,
    onExport: (FiltroExportacao) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = modoExportacao,
            enter = expandVertically(tween(250)) + fadeIn(),
            exit = shrinkVertically(tween(200)) + fadeOut()
        ) {
            ExportChipsRow(onExport = onExport)
        }

        AnimatedVisibility(
            visible = !modoExportacao && pilhasVisiveis,
            enter = expandVertically(tween(250)) + fadeIn(),
            exit = shrinkVertically(tween(200)) + fadeOut()
        ) {
            ActionChipsRow(
                onOpenEstatisticas = onOpenEstatisticas,
                onOpenOrfaos = onOpenOrfaos,
                onOpenDeficiencia = onOpenDeficiencia
            )
        }

        if (alunos.isNotEmpty()) {
            GeneroFiltroSpinner(
                filtro = filtroGenero,
                onFiltroChange = onFiltroGeneroChange,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 2.dp)
            )

            val listState = rememberLazyListState()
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
                        isLast = index == alunos.lastIndex,
                        onEdit = { onEditAluno(aluno) },
                        onDelete = { onDeleteAluno(aluno) },
                        onVerCodigo = { onVerCodigoAluno(aluno) },
                        onImprimir = { onImprimirAluno(aluno) }
                    )
                }
                item { Spacer(Modifier.height(88.dp)) }
            }
        }
    }
}

@Composable
fun GeneroFiltroSpinner(
    filtro: FiltroExportacao,
    onFiltroChange: (FiltroExportacao) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val label = when (filtro) {
        FiltroExportacao.TODOS     -> "Todos os alunos"
        FiltroExportacao.MASCULINO -> "Só homens"
        FiltroExportacao.FEMININO  -> "Só mulheres"
    }

    Box(modifier) {
        Row(
            modifier = Modifier
                .clickable { expanded = true }
                .padding(vertical = 4.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Group,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Todos os alunos") },
                onClick = { expanded = false; onFiltroChange(FiltroExportacao.TODOS) }
            )
            DropdownMenuItem(
                text = { Text("Só homens") },
                onClick = { expanded = false; onFiltroChange(FiltroExportacao.MASCULINO) }
            )
            DropdownMenuItem(
                text = { Text("Só mulheres") },
                onClick = { expanded = false; onFiltroChange(FiltroExportacao.FEMININO) }
            )
        }
    }
}

@Composable
fun ActionChipsRow(
    onOpenEstatisticas: () -> Unit,
    onOpenOrfaos: () -> Unit,
    onOpenDeficiencia: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ActionChip(
            label = "Estatísticas",
            icon = Icons.Default.Cake,
            color = MaterialTheme.colorScheme.primary,
            onClick = onOpenEstatisticas
        )
        ActionChip(
            label = "Órfãos",
            icon = Icons.Default.FamilyRestroom,
            color = MaterialTheme.colorScheme.tertiary,
            onClick = onOpenOrfaos
        )
        ActionChip(
            label = "Deficiência",
            icon = Icons.Default.AccessibilityNew,
            color = MaterialTheme.colorScheme.secondary,
            onClick = onOpenDeficiencia
        )
    }
}

@Composable
fun ActionChip(label: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(100), label = "chipScale")

    Surface(
        modifier = Modifier
            .scale(scale)
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun ExportChipsRow(onExport: (FiltroExportacao) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ExportPill("Todos", MaterialTheme.colorScheme.primary) { onExport(FiltroExportacao.TODOS) }
        ExportPill("Homens", MaterialTheme.colorScheme.secondary) { onExport(FiltroExportacao.MASCULINO) }
        ExportPill("Mulheres", MaterialTheme.colorScheme.error) { onExport(FiltroExportacao.FEMININO) }
    }
}

@Composable
fun ExportPill(label: String, color: Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(100), label = "pillScale")

    Surface(
        modifier = Modifier
            .scale(scale)
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = color, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun AlunoCard(
    aluno: Aluno,
    index: Int,
    isFirst: Boolean,
    isLast: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onVerCodigo: () -> Unit,
    onImprimir: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val statusColor = when {
        aluno.statusSaida == "saiu" -> MaterialTheme.colorScheme.error
        aluno.temDeficiencia        -> MaterialTheme.colorScheme.tertiary
        aluno.ehOrfao               -> MaterialTheme.colorScheme.secondary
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${aluno.idade} anos · ${if (aluno.genero == "H") "M" else "F"}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (aluno.ehOrfao) {
                        Spacer(Modifier.width(6.dp))
                        Badge(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                            Text("Órfão", color = MaterialTheme.colorScheme.onTertiaryContainer, fontSize = 10.sp)
                        }
                    }
                    if (aluno.temDeficiencia) {
                        Spacer(Modifier.width(6.dp))
                        Badge(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                            Text("PCD", color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 10.sp)
                        }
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

package com.ap.pautaa.main.ui.alunos

import android.app.Application
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face3
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import java.text.Collator
import java.util.Locale

// Modelo de apresentação legado mantido para compatibilidade com a navegação
data class AlunoItem(val id: String, val nome: String, val numero: Int)

private val coresAvatar = listOf(
    0xFF9C7BFF, 0xFF4FC3F7, 0xFF66BB6A, 0xFFEC7FA9, 0xFFFFB74D
).map { Color(it) }

// ─────────────────────────────────────────────────────────
//  ECRÃ PRINCIPAL
// ─────────────────────────────────────────────────────────

@Composable
fun AlunosScreen(
    turmaId: String? = null,
    buscaTexto: String = "",
    onAdicionarAluno: () -> Unit = {},
    onUsarFoto: () -> Unit = {},
    onAbrirMenuAluno: (AlunoItem) -> Unit = {}
) {
    val context = LocalContext.current
    val alunoHelper = remember { AlunoHelper(context) }
    val collator = remember { Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY } }

    val turmaIdLong = turmaId?.toLongOrNull() ?: 0L

    var alunos by remember { mutableStateOf<List<Aluno>>(emptyList()) }
    var mostrarAddSheet by remember { mutableStateOf(false) }
    var editandoAluno by remember { mutableStateOf<Aluno?>(null) }
    var apagandoAluno by remember { mutableStateOf<Aluno?>(null) }

    fun reload() {
        alunos = alunoHelper.getAlunosByDisciplina(turmaIdLong)
            .sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }
    }

    LaunchedEffect(turmaIdLong) { reload() }

    val alunosFiltrados = remember(alunos, buscaTexto) {
        if (buscaTexto.isBlank()) alunos
        else alunos.filter { it.nome.contains(buscaTexto, ignoreCase = true) }
    }

    // Estatísticas derivadas para os chips de resumo
    val totalH = alunos.count { it.genero == "H" }
    val totalM = alunos.count { it.genero != "H" }

    Box(Modifier.fillMaxSize()) {

        Column(Modifier.fillMaxSize()) {

            // ── Chips de resumo (Homens / Mulheres / Órfãos / Deficiência) ──
            if (alunos.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChipResumo(
                        label = "$totalH Homens",
                        icon = Icons.Default.Groups,
                        cor = MaterialTheme.colorScheme.secondary
                    )
                    ChipResumo(
                        label = "$totalM Mulheres",
                        icon = Icons.Default.Face3,
                        cor = MaterialTheme.colorScheme.error
                    )
                    val totalOrfaos = alunos.count { it.ehOrfao }
                    if (totalOrfaos > 0) {
                        ChipResumo(
                            label = "$totalOrfaos Órfãos",
                            icon = Icons.Default.FamilyRestroom,
                            cor = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    val totalDef = alunos.count { it.temDeficiencia }
                    if (totalDef > 0) {
                        ChipResumo(
                            label = "$totalDef NEE",
                            icon = Icons.Default.AccessibilityNew,
                            cor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // ── Lista ──────────────────────────────────────────────────────
            if (alunosFiltrados.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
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
                            if (buscaTexto.isNotBlank()) "Nenhum aluno encontrado"
                            else "Ainda não há alunos nesta turma",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            fontSize = 15.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp)
                ) {
                    itemsIndexed(alunosFiltrados, key = { _, a -> a.id }) { index, aluno ->
                        LinhaAluno(
                            aluno = aluno,
                            index = index,
                            onEditar = { editandoAluno = aluno },
                            onApagar = { apagandoAluno = aluno }
                        )
                    }
                }
            }
        }

        // ── FABs ──────────────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ExtendedFloatingActionButton(
                onClick = onUsarFoto,
                icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                text = { Text("Usar foto") }
            )
            FloatingActionButton(onClick = { mostrarAddSheet = true }) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar aluno")
            }
        }
    }

    // ── BottomSheet: Adicionar ─────────────────────────────────────────────
    if (mostrarAddSheet) {
        AlunoFormSheet(
            titulo = "Adicionar aluno",
            inicial = null,
            onDismiss = { mostrarAddSheet = false },
            onGuardar = { nome, genero, idade, temDef, tipoDef, ehOrfao, tipoOrfao ->
                alunoHelper.addAluno(
                    Aluno(
                        id = 0,
                        nome = nome,
                        genero = genero,
                        idade = idade,
                        disciplinaId = turmaIdLong,
                        temDeficiencia = temDef,
                        tipoDeficiencia = tipoDef,
                        ehOrfao = ehOrfao,
                        tipoOrfao = tipoOrfao
                    )
                )
                reload()
                mostrarAddSheet = false
            }
        )
    }

    // ── BottomSheet: Editar ────────────────────────────────────────────────
    editandoAluno?.let { aluno ->
        AlunoFormSheet(
            titulo = "Editar aluno",
            inicial = aluno,
            onDismiss = { editandoAluno = null },
            onGuardar = { nome, genero, idade, temDef, tipoDef, ehOrfao, tipoOrfao ->
                alunoHelper.updateAluno(
                    aluno.copy(
                        nome = nome, genero = genero, idade = idade,
                        temDeficiencia = temDef, tipoDeficiencia = tipoDef,
                        ehOrfao = ehOrfao, tipoOrfao = tipoOrfao
                    )
                )
                reload()
                editandoAluno = null
            }
        )
    }

    // ── Diálogo: Confirmar apagar ──────────────────────────────────────────
    apagandoAluno?.let { aluno ->
        AlertDialog(
            onDismissRequest = { apagandoAluno = null },
            icon = {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Excluir aluno") },
            text = { Text("Deseja realmente excluir ${aluno.nome}?") },
            confirmButton = {
                TextButton(onClick = {
                    alunoHelper.deleteAluno(aluno.id)
                    reload()
                    apagandoAluno = null
                }) {
                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { apagandoAluno = null }) { Text("Cancelar") }
            }
        )
    }
}

// ─────────────────────────────────────────────────────────
//  BOTTOM SHEET — Formulário (Adicionar / Editar)
//  Cabeçalho fixo com título + botão "Guardar" à direita.
//  Corpo com scroll vertical livre.
// ─────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlunoFormSheet(
    titulo: String,
    inicial: Aluno?,
    onDismiss: () -> Unit,
    onGuardar: (
        nome: String, genero: String, idade: Int,
        temDef: Boolean, tipoDef: String,
        ehOrfao: Boolean, tipoOrfao: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var nome by remember { mutableStateOf(inicial?.nome ?: "") }
    var genero by remember { mutableStateOf(inicial?.genero ?: "H") }
    var idadeTexto by remember { mutableStateOf(inicial?.idade?.toString() ?: "") }
    var temDeficiencia by remember { mutableStateOf(inicial?.temDeficiencia ?: false) }
    var tipoDeficiencia by remember { mutableStateOf(inicial?.tipoDeficiencia ?: "") }
    var ehOrfao by remember { mutableStateOf(inicial?.ehOrfao ?: false) }
    var tipoOrfao by remember { mutableStateOf(inicial?.tipoOrfao ?: "") }

    val podeGuardar = nome.isNotBlank() && idadeTexto.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // Sem dragHandle padrão — o cabeçalho personalizado já tem o handle
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // ── Cabeçalho fixo (não faz parte do scroll) ──────────────────
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Linha do handle manual
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                        )
                    }
                    // Linha título + botão Guardar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = titulo,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                if (podeGuardar) {
                                    onGuardar(
                                        nome.trim(), genero,
                                        idadeTexto.toIntOrNull() ?: 0,
                                        temDeficiencia, tipoDeficiencia.trim(),
                                        ehOrfao, tipoOrfao.trim()
                                    )
                                }
                            },
                            enabled = podeGuardar
                        ) {
                            Text(
                                "Guardar",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // ── Corpo scrollável ───────────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Nome
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it },
                    label = { Text("Nome *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Idade
                OutlinedTextField(
                    value = idadeTexto,
                    onValueChange = {
                        if (it.length <= 2 && it.all(Char::isDigit)) idadeTexto = it
                    },
                    label = { Text("Idade *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                // Género
                Text(
                    "Género",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PilhaGenero("Masculino", genero == "H") { genero = "H" }
                    PilhaGenero("Feminino",  genero == "M") { genero = "M" }
                }

                // Órfão
                LinhaSwitchForm("Órfão(ã)", ehOrfao) { ehOrfao = it }
                AnimatedVisibility(
                    visible = ehOrfao,
                    enter = expandVertically(tween(220)) + fadeIn(),
                    exit  = shrinkVertically(tween(180)) + fadeOut()
                ) {
                    OutlinedTextField(
                        value = tipoOrfao,
                        onValueChange = { tipoOrfao = it },
                        label = { Text("Órfão de (Pai / Mãe / Ambos)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Deficiência
                LinhaSwitchForm("Tem deficiência / NEE", temDeficiencia) { temDeficiencia = it }
                AnimatedVisibility(
                    visible = temDeficiencia,
                    enter = expandVertically(tween(220)) + fadeIn(),
                    exit  = shrinkVertically(tween(180)) + fadeOut()
                ) {
                    OutlinedTextField(
                        value = tipoDeficiencia,
                        onValueChange = { tipoDeficiencia = it },
                        label = { Text("Tipo de deficiência") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Espaço extra para o teclado não cobrir o último campo
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ─────────────────────────────────────────────────────────
//  LINHA DO ALUNO — estilo Contactos
// ─────────────────────────────────────────────────────────

@Composable
private fun LinhaAluno(
    aluno: Aluno,
    index: Int,
    onEditar: () -> Unit,
    onApagar: () -> Unit
) {
    var menuAberto by remember { mutableStateOf(false) }

    val corStatus = when {
        aluno.statusSaida == "saiu" -> MaterialTheme.colorScheme.error
        aluno.temDeficiencia        -> MaterialTheme.colorScheme.tertiary
        aluno.ehOrfao               -> MaterialTheme.colorScheme.secondary
        else                        -> coresAvatar[aluno.nome.hashCode().mod(coresAvatar.size)]
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar circular
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(corStatus.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = aluno.nome.take(1).uppercase(),
                color = corStatus,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${index + 1}. ${aluno.nome}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "${aluno.idade} anos · ${if (aluno.genero == "H") "M" else "F"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (aluno.ehOrfao) {
                    Badge(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                        Text(
                            "Órfão",
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontSize = 10.sp
                        )
                    }
                }
                if (aluno.temDeficiencia) {
                    Badge(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            "NEE",
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        // Menu 3 pontinhos
        Box {
            IconButton(onClick = { menuAberto = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Opções de ${aluno.nome}")
            }
            DropdownMenu(
                expanded = menuAberto,
                onDismissRequest = { menuAberto = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Editar") },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    onClick = { menuAberto = false; onEditar() }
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
                    onClick = { menuAberto = false; onApagar() }
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────
//  COMPONENTES AUXILIARES
// ─────────────────────────────────────────────────────────

@Composable
private fun PilhaGenero(label: String, selecionado: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        if (selecionado) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceVariant,
        tween(200), label = "genderBg"
    )
    val fg by animateColorAsState(
        if (selecionado) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(200), label = "genderFg"
    )
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selecionado) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun LinhaSwitchForm(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ChipResumo(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    cor: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = cor.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(1.dp, cor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = cor, modifier = Modifier.size(15.dp))
            Text(label, color = cor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

package com.ap.pautaa.main.ui.alunos
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.rememberNestedScrollInteropConnection

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Chunk
import com.itextpdf.text.Document
import com.itextpdf.text.Element
import com.itextpdf.text.FontFactory
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.Phrase
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import com.itextpdf.text.pdf.draw.LineSeparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Modelo de apresentação legado mantido para compatibilidade com a navegação
data class AlunoItem(val id: String, val nome: String, val numero: Int)

// ─────────────────────────────────────────────────────────
//  ABAS DO ECRÃ PRINCIPAL — tudo dentro de AlunosScreen
// ─────────────────────────────────────────────────────────

private enum class AbaAlunos(val titulo: String, val icon: ImageVector) {
    LISTA("Alunos", Icons.Default.Groups),
    ESTATISTICAS("Estatísticas", Icons.Default.BarChart),
    ORFAOS("Órfãos", Icons.Default.FamilyRestroom),
    DEFICIENCIA("NEE", Icons.Default.AccessibilityNew)
}

private val opcoesTipoOrfao = listOf("Mãe", "Pai", "Ambos")

private val opcoesTipoDeficiencia = listOf(
    "Deficiência Visual",
    "Deficiência Auditiva",
    "Deficiência Física-Motora",
    "Deficiência Intelectual",
    "Transtornos de Fala",
    "TDAH/Hiperatividade",
    "Transtorno do Espectro Autista",
    "Deficiência Múltipla"
)

private val coresAvatar = listOf(
    0xFF9C7BFF, 0xFF4FC3F7, 0xFF66BB6A, 0xFFEC7FA9, 0xFFFFB74D
).map { Color(it) }

// ─────────────────────────────────────────────────────────
//  ECRÃ PRINCIPAL
// ─────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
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
    var abaSelecionada by remember { mutableStateOf(AbaAlunos.LISTA) }

    val scope = rememberCoroutineScope()
    var nomeTurma by remember { mutableStateOf("") }
    var nomeClasse by remember { mutableStateOf("") }

    fun reload() {
        alunos = alunoHelper.getAlunosByDisciplina(turmaIdLong)
            .sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }
    }

    LaunchedEffect(turmaIdLong) {
        reload()
        withContext(Dispatchers.IO) {
            try {
                val turma = AppDatabase.getDatabase(context).turmaDao().getTurmaById(turmaIdLong)
                nomeTurma = turma?.nome ?: ""
                nomeClasse = turma?.classe ?: ""
            } catch (_: Exception) {
                // Nome da turma é apenas cosmético no cabeçalho do PDF
            }
        }
    }

    val alunosFiltrados = remember(alunos, buscaTexto) {
        if (buscaTexto.isBlank()) alunos
        else alunos.filter { it.nome.contains(buscaTexto, ignoreCase = true) }
    }

    // ── PDF combinado (Alunos + Estatísticas + Órfãos num único ficheiro) ──
    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val listaParaPdf = alunos
        scope.launch(Dispatchers.IO) {
            try {
                gerarPdfCombinadoDaTurma(
                    context = context,
                    uri = uri,
                    alunos = listaParaPdf,
                    nomeTurma = nomeTurma,
                    nomeClasse = nomeClasse
                )
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "PDF salvo com sucesso", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun exportarPdfCombinado() {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        pdfLauncher.launch("relatorio_turma_$timestamp.pdf")
    }

    // ── PDF só da lista de alunos (Todos / Homens / Mulheres) ──────────────
    var mostrarMenuExportLista by remember { mutableStateOf(false) }
    var filtroListaExport by remember { mutableStateOf("todos") }

    val pdfListaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val listaParaPdf = alunos
        val filtro = filtroListaExport
        scope.launch(Dispatchers.IO) {
            try {
                gerarPdfListaAlunos(
                    context = context,
                    uri = uri,
                    alunos = listaParaPdf,
                    filtro = filtro,
                    nomeTurma = nomeTurma,
                    nomeClasse = nomeClasse
                )
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "PDF salvo com sucesso", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun exportarListaAlunos(filtro: String) {
        filtroListaExport = filtro
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val sufixo = when (filtro) {
            "H" -> "homens"
            "M" -> "mulheres"
            else -> "todos"
        }
        pdfListaLauncher.launch("lista_alunos_${sufixo}_$timestamp.pdf")
    }

    var mostrarSeletorAbas by remember { mutableStateOf(false) }
    val abas = remember { AbaAlunos.values() }
    val rotacaoChevron by animateFloatAsState(
        targetValue = if (mostrarSeletorAbas) 180f else 0f,
        label = "rotacaoChevron"
    )

    Box(Modifier.fillMaxSize()) {

        Column(Modifier.fillMaxSize()) {

            // ── Seletor de aba (estilo "Todos os contatos ⌄") + PDF único ───
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .clickable { mostrarSeletorAbas = !mostrarSeletorAbas }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        abaSelecionada.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        abaSelecionada.titulo,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = if (mostrarSeletorAbas) "Fechar opções" else "Mostrar opções",
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(rotacaoChevron),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = { exportarPdfCombinado() },
                    enabled = alunos.isNotEmpty()
                ) {
                    Icon(
                        Icons.Default.PictureAsPdf,
                        contentDescription = "Exportar PDF combinado (Estatísticas, Órfãos e NEE)",
                        tint = if (alunos.isNotEmpty())
                            MaterialTheme.colorScheme.error
                        else
                            MaterialTheme.colorScheme.outline
                    )
                }
            }

            // ── Opções escondidas: só aparecem ao clicar, deslizando de cima ──
            AnimatedVisibility(
                visible = mostrarSeletorAbas,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    abas.filter { it != abaSelecionada }.forEach { aba ->
                        ChipAba(aba = aba) {
                            abaSelecionada = aba
                            mostrarSeletorAbas = false
                        }
                    }
                }
            }

            // ── Conteúdo da aba activa ───────────────────────────────────────
            when (abaSelecionada) {

                AbaAlunos.LISTA -> {
                    Column(modifier = Modifier.weight(1f)) {

                        // ── Exportar lista (Todos / Homens / Mulheres) ──────────
                        if (alunos.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Exportar lista",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Box {
                                    IconButton(onClick = { mostrarMenuExportLista = true }) {
                                        Icon(
                                            Icons.Default.PictureAsPdf,
                                            contentDescription = "Exportar lista de alunos em PDF",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = mostrarMenuExportLista,
                                        onDismissRequest = { mostrarMenuExportLista = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Todos os alunos") },
                                            onClick = {
                                                mostrarMenuExportLista = false
                                                exportarListaAlunos("todos")
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Só Homens") },
                                            onClick = {
                                                mostrarMenuExportLista = false
                                                exportarListaAlunos("H")
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Só Mulheres") },
                                            onClick = {
                                                mostrarMenuExportLista = false
                                                exportarListaAlunos("M")
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (alunosFiltrados.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize().weight(1f),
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
                                modifier = Modifier.fillMaxSize().weight(1f),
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
                }

                AbaAlunos.ESTATISTICAS -> {
                    EstatisticasContent(alunos = alunos, modifier = Modifier.weight(1f))
                }

                AbaAlunos.ORFAOS -> {
                    OrfaosContent(alunos = alunos, modifier = Modifier.weight(1f))
                }

                AbaAlunos.DEFICIENCIA -> {
                    DeficienciaContent(alunos = alunos, modifier = Modifier.weight(1f))
                }
            }
        }

        // ── FABs (apenas na aba "Alunos") ───────────────────────────────────
        if (abaSelecionada == AbaAlunos.LISTA) {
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

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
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

    // Estado de nested scroll: o header fixo reage ao scroll do corpo,
    // mas nunca é "empurrado" para fora — permanece sempre visível.
    val scrollState = rememberScrollState()
    val headerElevado by remember { derivedStateOf { scrollState.value > 0 } }
    val headerElevacao by animateDpAsState(
        if (headerElevado) 4.dp else 0.dp, tween(150), label = "headerElevacao"
    )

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
            // ── Cabeçalho fixo (nested scroll: fora do container scrollável) ──
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = headerElevacao,
                shadowElevation = headerElevacao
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
                                        temDeficiencia, tipoDeficiencia,
                                        ehOrfao, tipoOrfao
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

            // ── Corpo com nested scroll ─────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .nestedScroll(rememberNestedScrollInteropConnection())
                    .verticalScroll(scrollState)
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
                LinhaSwitchForm("Órfão(ã)", ehOrfao) {
                    ehOrfao = it
                    if (!it) tipoOrfao = ""
                }
                AnimatedVisibility(
                    visible = ehOrfao,
                    enter = expandVertically(tween(220)) + fadeIn(),
                    exit  = shrinkVertically(tween(180)) + fadeOut()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Órfão de",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            opcoesTipoOrfao.forEach { opcao ->
                                PilhaSelecionavel(
                                    label = opcao,
                                    selecionado = tipoOrfao == opcao,
                                    onClick = { tipoOrfao = opcao }
                                )
                            }
                        }
                    }
                }

                // Deficiência
                LinhaSwitchForm("Tem deficiência / NEE", temDeficiencia) {
                    temDeficiencia = it
                    if (!it) tipoDeficiencia = ""
                }
                AnimatedVisibility(
                    visible = temDeficiencia,
                    enter = expandVertically(tween(220)) + fadeIn(),
                    exit  = shrinkVertically(tween(180)) + fadeOut()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Tipo de deficiência",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRowSelecionavel(
                            opcoes = opcoesTipoDeficiencia,
                            selecionado = tipoDeficiencia,
                            onSelecionar = { tipoDeficiencia = it }
                        )
                    }
                }

                // Espaço extra para o último campo não ficar colado ao fim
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
private fun PilhaSelecionavel(label: String, selecionado: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        if (selecionado) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceVariant,
        tween(200), label = "chipBg"
    )
    val fg by animateColorAsState(
        if (selecionado) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(200), label = "chipFg"
    )
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selecionado) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FlowRowSelecionavel(
    opcoes: List<String>,
    selecionado: String,
    onSelecionar: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        opcoes.forEach { opcao ->
            PilhaSelecionavel(
                label = opcao,
                selecionado = selecionado == opcao,
                onClick = { onSelecionar(opcao) }
            )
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

// ─────────────────────────────────────────────────────────
//  ABA — ESTATÍSTICAS
// ─────────────────────────────────────────────────────────

@Composable
private fun EstatisticasContent(alunos: List<Aluno>, modifier: Modifier = Modifier) {
    if (alunos.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Icon(
                    Icons.Default.BarChart,
                    contentDescription = null,
                    modifier = Modifier.size(72.dp),
                    tint = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Sem alunos para calcular estatísticas",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    fontSize = 15.sp
                )
            }
        }
        return
    }

    val totalH = alunos.count { it.genero == "H" }
    val totalM = alunos.count { it.genero != "H" }
    val totalOrfaos = alunos.count { it.ehOrfao }
    val totalDef = alunos.count { it.temDeficiencia }

    val idades = remember(alunos) {
        alunos.map { it.idade }.filter { it in 5..60 }.distinct().sorted()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Cartões-resumo
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EstatCard(Modifier.weight(1f), totalH.toString(), "Homens", MaterialTheme.colorScheme.secondary)
            EstatCard(Modifier.weight(1f), totalM.toString(), "Mulheres", MaterialTheme.colorScheme.error)
            EstatCard(Modifier.weight(1f), alunos.size.toString(), "Total", MaterialTheme.colorScheme.primary)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EstatCard(Modifier.weight(1f), totalOrfaos.toString(), "Órfãos", MaterialTheme.colorScheme.tertiary)
            EstatCard(Modifier.weight(1f), totalDef.toString(), "NEE", MaterialTheme.colorScheme.primary)
        }

        // Tabela de distribuição por idade e género
        if (idades.isNotEmpty()) {
            Text(
                "Distribuição por Idade e Género",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            val cabecalho = listOf("") + idades.map { "$it anos" }
            val linhaH = listOf("Homens") + idades.map { idade ->
                alunos.count { it.idade == idade && it.genero == "H" }.toString()
            }
            val linhaM = listOf("Mulheres") + idades.map { idade ->
                alunos.count { it.idade == idade && it.genero != "H" }.toString()
            }
            val linhaTotal = listOf("Total") + idades.map { idade ->
                alunos.count { it.idade == idade }.toString()
            }
            val larguras = listOf(96.dp) + idades.map { 64.dp }

            TabelaProfissional(
                cabecalho = cabecalho,
                linhas = listOf(linhaH, linhaM, linhaTotal),
                largurasColunas = larguras,
                linhaDestaqueIndices = setOf(2)
            )
        } else {
            Text(
                "Sem dados de idade suficientes para gerar a tabela.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        }

        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun EstatCard(modifier: Modifier = Modifier, valor: String, label: String, cor: Color) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = cor.copy(alpha = 0.10f),
        border = androidx.compose.foundation.BorderStroke(1.dp, cor.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(valor, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = cor)
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = cor, textAlign = TextAlign.Center)
        }
    }
}

// ─────────────────────────────────────────────────────────
//  ABA — ÓRFÃOS
// ─────────────────────────────────────────────────────────

@Composable
private fun OrfaosContent(alunos: List<Aluno>, modifier: Modifier = Modifier) {
    val orfaosH = remember(alunos) { alunos.filter { it.ehOrfao && it.genero == "H" }.sortedBy { it.numero } }
    val orfaosM = remember(alunos) { alunos.filter { it.ehOrfao && it.genero != "H" }.sortedBy { it.numero } }

    if (orfaosH.isEmpty() && orfaosM.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Icon(
                    Icons.Default.FamilyRestroom,
                    contentDescription = null,
                    modifier = Modifier.size(72.dp),
                    tint = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Nenhum aluno órfão registado nesta turma",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    fontSize = 15.sp
                )
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        if (orfaosH.isNotEmpty()) {
            SecaoOrfaos("Órfãos Masculinos", orfaosH, MaterialTheme.colorScheme.secondary)
        }
        if (orfaosM.isNotEmpty()) {
            SecaoOrfaos("Órfãos Femininos", orfaosM, MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun SecaoOrfaos(titulo: String, lista: List<Aluno>, cor: Color) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Badge(containerColor = cor.copy(alpha = 0.15f)) {
                Text(lista.size.toString(), color = cor)
            }
            Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        TabelaProfissional(
            cabecalho = listOf("Nº", "Nome", "Idade", "Tipo"),
            linhas = lista.map {
                listOf(it.numero.toString(), it.nome, it.idade.toString(), it.tipoOrfao.ifBlank { "Não especificado" })
            },
            largurasColunas = listOf(48.dp, 180.dp, 70.dp, 140.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────
//  ABA — DEFICIÊNCIA / NEE
// ─────────────────────────────────────────────────────────

@Composable
private fun DeficienciaContent(alunos: List<Aluno>, modifier: Modifier = Modifier) {
    val comDeficiencia = remember(alunos) {
        alunos.filter { it.temDeficiencia }.sortedBy { it.numero }
    }

    if (comDeficiencia.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Icon(
                    Icons.Default.AccessibilityNew,
                    contentDescription = null,
                    modifier = Modifier.size(72.dp),
                    tint = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Nenhum aluno com deficiência / NEE registado nesta turma",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    fontSize = 15.sp
                )
            }
        }
        return
    }

    val porTipo = remember(comDeficiencia) {
        comDeficiencia.groupingBy { it.tipoDeficiencia.ifBlank { "Não especificado" } }
            .eachCount()
            .toList()
            .sortedByDescending { it.second }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Badge(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)) {
                Text(comDeficiencia.size.toString(), color = MaterialTheme.colorScheme.primary)
            }
            Text(
                "Alunos com Deficiência / NEE",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Resumo por tipo de deficiência
        Text("Por tipo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TabelaProfissional(
            cabecalho = listOf("Tipo", "Total"),
            linhas = porTipo.map { (tipo, total) -> listOf(tipo, total.toString()) },
            largurasColunas = listOf(220.dp, 70.dp)
        )

        // Lista detalhada
        Text("Lista detalhada", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TabelaProfissional(
            cabecalho = listOf("Nº", "Nome", "Idade", "Género", "Tipo"),
            linhas = comDeficiencia.map {
                listOf(
                    it.numero.toString(),
                    it.nome,
                    it.idade.toString(),
                    if (it.genero == "H") "M" else "F",
                    it.tipoDeficiencia.ifBlank { "Não especificado" }
                )
            },
            largurasColunas = listOf(48.dp, 160.dp, 60.dp, 60.dp, 180.dp)
        )

        Spacer(Modifier.height(80.dp))
    }
}

// ─────────────────────────────────────────────────────────
//  TABELA PROFISSIONAL GENÉRICA — usada nas abas Estatísticas e Órfãos
// ─────────────────────────────────────────────────────────

@Composable
// ─────────────────────────────────────────────────────────
//  CHIP DE ABA — usado no seletor expansível (estilo Contactos)
// ─────────────────────────────────────────────────────────

@Composable
private fun ChipAba(aba: AbaAlunos, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                aba.icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                aba.titulo,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun TabelaProfissional(
    cabecalho: List<String>,
    linhas: List<List<String>>,
    largurasColunas: List<Dp>? = null,
    linhaDestaqueIndices: Set<Int> = emptySet(),
    modifier: Modifier = Modifier
) {
    val larguras = largurasColunas ?: cabecalho.indices.map { if (it == 0) 110.dp else 90.dp }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            // Cabeçalho
            Row(Modifier.background(MaterialTheme.colorScheme.primary)) {
                cabecalho.forEachIndexed { idx, texto ->
                    Box(
                        modifier = Modifier
                            .width(larguras.getOrElse(idx) { 90.dp })
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            texto,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Linhas de dados
            linhas.forEachIndexed { index, linha ->
                val destaque = index in linhaDestaqueIndices
                val bg = when {
                    destaque -> MaterialTheme.colorScheme.primaryContainer
                    index % 2 == 1 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    else -> MaterialTheme.colorScheme.surface
                }
                Row(Modifier.background(bg)) {
                    linha.forEachIndexed { colIndex, texto ->
                        Box(
                            modifier = Modifier
                                .width(larguras.getOrElse(colIndex) { 90.dp })
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                texto,
                                fontSize = 12.sp,
                                fontWeight = if (destaque || colIndex == 0) FontWeight.SemiBold else FontWeight.Normal,
                                textAlign = if (colIndex == 1) TextAlign.Start else TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (index < linhas.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────
//  PDF DA LISTA DE ALUNOS — Todos / Homens / Mulheres
// ─────────────────────────────────────────────────────────

private fun gerarPdfListaAlunos(
    context: android.content.Context,
    uri: Uri,
    alunos: List<Aluno>,
    filtro: String,
    nomeTurma: String,
    nomeClasse: String
) {
    val outputStream = context.contentResolver.openOutputStream(uri)
        ?: throw java.io.IOException("Não foi possível abrir o ficheiro de destino")

    val listaFiltrada = when (filtro) {
        "H" -> alunos.filter { it.genero == "H" }
        "M" -> alunos.filter { it.genero != "H" }
        else -> alunos
    }.sortedBy { it.numero }

    val tituloFiltro = when (filtro) {
        "H" -> "Lista de Alunos — Homens"
        "M" -> "Lista de Alunos — Mulheres"
        else -> "Lista de Alunos — Todos"
    }

    val document = Document(PageSize.A4, 36f, 36f, 40f, 40f)
    PdfWriter.getInstance(document, outputStream)

    val BLACK = BaseColor.BLACK
    val GRAY = BaseColor(100, 100, 100)
    val WHITE = BaseColor.WHITE
    val LIGHT = BaseColor(245, 245, 245)
    val BORDER = BaseColor(200, 200, 200)
    val ACCENT = BaseColor(25, 118, 210)

    val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18f, BLACK)
    val fSub = FontFactory.getFont(FontFactory.HELVETICA, 11f, GRAY)
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, WHITE)
    val fCell = FontFactory.getFont(FontFactory.HELVETICA, 9f, BLACK)
    val fRodape = FontFactory.getFont(FontFactory.HELVETICA, 7f, GRAY)

    document.addTitle(tituloFiltro)
    document.addAuthor("Caderneta")
    document.addCreationDate()
    document.open()

    val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt")).format(Date())

    document.add(Paragraph(tituloFiltro, fTitulo).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 4f
    })
    val subtitulo = listOf(nomeClasse, nomeTurma).filter { it.isNotBlank() }.joinToString(" - ")
    if (subtitulo.isNotBlank()) {
        document.add(Paragraph(subtitulo, fSub).apply {
            alignment = Element.ALIGN_CENTER; spacingAfter = 3f
        })
    }
    document.add(Paragraph("Gerado em $dataAtual  •  Total: ${listaFiltrada.size}", fSub).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 16f
    })

    fun headerCell(texto: String) = PdfPCell(Phrase(texto, fHeader)).apply {
        backgroundColor = ACCENT
        horizontalAlignment = Element.ALIGN_CENTER
        verticalAlignment = Element.ALIGN_MIDDLE
        borderColor = BORDER
        setPadding(5f)
    }

    fun dataCell(texto: String, bg: BaseColor, esquerda: Boolean = false) =
        PdfPCell(Phrase(texto, fCell)).apply {
            backgroundColor = bg
            horizontalAlignment = if (esquerda) Element.ALIGN_LEFT else Element.ALIGN_CENTER
            verticalAlignment = Element.ALIGN_MIDDLE
            borderColor = BORDER
            setPadding(5f)
        }

    if (listaFiltrada.isEmpty()) {
        document.add(Paragraph("Nenhum aluno encontrado para este filtro.", fCell))
    } else {
        val tabela = PdfPTable(6).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(0.6f, 3f, 0.8f, 1f, 1f, 1f))
        }
        listOf("Nº", "Nome", "Idade", "Género", "Órfão", "NEE").forEach { tabela.addCell(headerCell(it)) }
        listaFiltrada.forEachIndexed { idx, a ->
            val bg = if (idx % 2 == 1) LIGHT else WHITE
            tabela.addCell(dataCell(a.numero.toString(), bg))
            tabela.addCell(dataCell(a.nome, bg, esquerda = true))
            tabela.addCell(dataCell(a.idade.toString(), bg))
            tabela.addCell(dataCell(if (a.genero == "H") "Masculino" else "Feminino", bg))
            tabela.addCell(dataCell(if (a.ehOrfao) a.tipoOrfao.ifBlank { "Sim" } else "-", bg))
            tabela.addCell(dataCell(if (a.temDeficiencia) "Sim" else "-", bg))
        }
        document.add(tabela)
    }

    document.add(Paragraph(" ", fCell))
    document.add(Chunk(LineSeparator(0.5f, 100f, BORDER, Element.ALIGN_CENTER, -2f)))
    document.add(Paragraph("APPauta  •  Documento gerado automaticamente", fRodape).apply {
        alignment = Element.ALIGN_CENTER; spacingBefore = 4f
    })

    document.close()
    outputStream.close()
}

// ─────────────────────────────────────────────────────────
//  PDF ÚNICO — Estatísticas + Órfãos + Deficiência no mesmo documento
// ─────────────────────────────────────────────────────────

private fun gerarPdfCombinadoDaTurma(
    context: android.content.Context,
    uri: Uri,
    alunos: List<Aluno>,
    nomeTurma: String,
    nomeClasse: String
) {
    val outputStream = context.contentResolver.openOutputStream(uri)
        ?: throw java.io.IOException("Não foi possível abrir o ficheiro de destino")

    val document = Document(PageSize.A4, 36f, 36f, 40f, 40f)
    PdfWriter.getInstance(document, outputStream)

    val BLACK = BaseColor.BLACK
    val GRAY = BaseColor(100, 100, 100)
    val WHITE = BaseColor.WHITE
    val LIGHT = BaseColor(245, 245, 245)
    val BORDER = BaseColor(200, 200, 200)
    val ACCENT = BaseColor(25, 118, 210)

    val fTituloCapa = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20f, BLACK)
    val fSubCapa = FontFactory.getFont(FontFactory.HELVETICA, 12f, GRAY)
    val fSecao = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15f, BLACK)
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, WHITE)
    val fCell = FontFactory.getFont(FontFactory.HELVETICA, 9f, BLACK)
    val fCellBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, BLACK)
    val fRodape = FontFactory.getFont(FontFactory.HELVETICA, 7f, GRAY)

    document.addTitle("Relatório da Turma")
    document.addAuthor("Caderneta")
    document.addCreationDate()
    document.open()

    val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt")).format(Date())

    fun linhaSeparadora() = Chunk(LineSeparator(0.75f, 100f, ACCENT, Element.ALIGN_CENTER, -2f))

    fun tituloSecao(texto: String) {
        document.add(Paragraph(texto, fSecao).apply { spacingBefore = 6f; spacingAfter = 8f })
        document.add(linhaSeparadora())
        document.add(Paragraph(" ", fCell).apply { spacingAfter = 6f })
    }

    fun headerCell(texto: String, colspan: Int = 1) = PdfPCell(Phrase(texto, fHeader)).apply {
        backgroundColor = ACCENT
        horizontalAlignment = Element.ALIGN_CENTER
        verticalAlignment = Element.ALIGN_MIDDLE
        borderColor = BORDER
        setPadding(5f)
        if (colspan > 1) this.colspan = colspan
    }

    fun dataCell(texto: String, bold: Boolean = false, bg: BaseColor = WHITE, esquerda: Boolean = false) =
        PdfPCell(Phrase(texto, if (bold) fCellBold else fCell)).apply {
            backgroundColor = bg
            horizontalAlignment = if (esquerda) Element.ALIGN_LEFT else Element.ALIGN_CENTER
            verticalAlignment = Element.ALIGN_MIDDLE
            borderColor = BORDER
            setPadding(5f)
        }

    // ── Capa ─────────────────────────────────────────────────────────────
    document.add(Paragraph("Relatório da Turma", fTituloCapa).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 6f
    })
    val subtitulo = listOf(nomeClasse, nomeTurma).filter { it.isNotBlank() }.joinToString(" - ")
    if (subtitulo.isNotBlank()) {
        document.add(Paragraph(subtitulo, fSubCapa).apply {
            alignment = Element.ALIGN_CENTER; spacingAfter = 4f
        })
    }
    document.add(Paragraph("Gerado em $dataAtual", fSubCapa).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 20f
    })

    // ── Secção 1: Estatísticas ──────────────────────────────────────────
    tituloSecao("1. Estatísticas")
    val totalH = alunos.count { it.genero == "H" }
    val totalM = alunos.count { it.genero != "H" }

    val tabelaResumo = PdfPTable(3).apply {
        widthPercentage = 60f
        horizontalAlignment = Element.ALIGN_LEFT
    }
    tabelaResumo.addCell(headerCell("Homens"))
    tabelaResumo.addCell(headerCell("Mulheres"))
    tabelaResumo.addCell(headerCell("Total"))
    tabelaResumo.addCell(dataCell(totalH.toString(), bold = true))
    tabelaResumo.addCell(dataCell(totalM.toString(), bold = true))
    tabelaResumo.addCell(dataCell(alunos.size.toString(), bold = true))
    document.add(tabelaResumo)
    document.add(Paragraph(" ", fCell).apply { spacingAfter = 10f })

    val idadesComAlunos = alunos.map { it.idade }.filter { it in 5..60 }.distinct().sorted()
    if (idadesComAlunos.isNotEmpty()) {
        document.add(Paragraph("Distribuição por Idade e Género", fCellBold).apply { spacingAfter = 6f })
        val tabelaIdade = PdfPTable(idadesComAlunos.size + 1).apply { widthPercentage = 100f }
        val larguras = FloatArray(idadesComAlunos.size + 1)
        larguras[0] = 1.4f
        for (i in 1..idadesComAlunos.size) larguras[i] = 1f
        tabelaIdade.setWidths(larguras)

        tabelaIdade.addCell(headerCell(""))
        idadesComAlunos.forEach { tabelaIdade.addCell(headerCell(it.toString())) }

        tabelaIdade.addCell(dataCell("Homens", bold = true, bg = LIGHT, esquerda = true))
        idadesComAlunos.forEach { idade ->
            tabelaIdade.addCell(dataCell(alunos.count { it.idade == idade && it.genero == "H" }.toString()))
        }
        tabelaIdade.addCell(dataCell("Mulheres", bold = true, bg = LIGHT, esquerda = true))
        idadesComAlunos.forEach { idade ->
            tabelaIdade.addCell(dataCell(alunos.count { it.idade == idade && it.genero != "H" }.toString()))
        }
        tabelaIdade.addCell(dataCell("Total", bold = true, bg = LIGHT, esquerda = true))
        idadesComAlunos.forEach { idade ->
            tabelaIdade.addCell(dataCell(alunos.count { it.idade == idade }.toString(), bold = true))
        }
        document.add(tabelaIdade)
    } else {
        document.add(Paragraph("Sem dados de idade suficientes.", fCell))
    }

    document.newPage()

    // ── Secção 2: Órfãos ────────────────────────────────────────────────
    tituloSecao("2. Alunos Órfãos")
    val orfaosH = alunos.filter { it.ehOrfao && it.genero == "H" }.sortedBy { it.numero }
    val orfaosM = alunos.filter { it.ehOrfao && it.genero != "H" }.sortedBy { it.numero }

    if (orfaosH.isEmpty() && orfaosM.isEmpty()) {
        document.add(Paragraph("Nenhum aluno órfão registado nesta turma.", fCell))
    } else {
        fun tabelaOrfaos(lista: List<Aluno>, titulo: String) {
            if (lista.isEmpty()) return
            document.add(Paragraph("$titulo (${lista.size})", fCellBold).apply {
                spacingBefore = 6f; spacingAfter = 6f
            })
            val t = PdfPTable(4).apply {
                widthPercentage = 100f
                setWidths(floatArrayOf(0.6f, 3f, 0.8f, 1.4f))
            }
            listOf("Nº", "Nome", "Idade", "Tipo").forEach { t.addCell(headerCell(it)) }
            lista.forEachIndexed { idx, a ->
                val bg = if (idx % 2 == 1) LIGHT else WHITE
                t.addCell(dataCell(a.numero.toString(), bg = bg))
                t.addCell(dataCell(a.nome, bg = bg, esquerda = true))
                t.addCell(dataCell(a.idade.toString(), bg = bg))
                t.addCell(dataCell(a.tipoOrfao.ifBlank { "Não especificado" }, bg = bg))
            }
            document.add(t)
        }
        tabelaOrfaos(orfaosH, "Órfãos Masculinos")
        tabelaOrfaos(orfaosM, "Órfãos Femininos")
    }

    document.newPage()

    // ── Secção 3: Deficiência / NEE ─────────────────────────────────────
    tituloSecao("3. Alunos com Deficiência / NEE")
    val comDeficiencia = alunos.filter { it.temDeficiencia }.sortedBy { it.numero }

    if (comDeficiencia.isEmpty()) {
        document.add(Paragraph("Nenhum aluno com deficiência / NEE registado nesta turma.", fCell))
    } else {
        // Resumo por tipo de deficiência
        val porTipo = comDeficiencia
            .groupingBy { it.tipoDeficiencia.ifBlank { "Não especificado" } }
            .eachCount()
            .toList()
            .sortedByDescending { it.second }

        document.add(Paragraph("Resumo por Tipo", fCellBold).apply { spacingAfter = 6f })
        val tabelaResumoDef = PdfPTable(2).apply {
            widthPercentage = 70f
            horizontalAlignment = Element.ALIGN_LEFT
            setWidths(floatArrayOf(3f, 1f))
        }
        tabelaResumoDef.addCell(headerCell("Tipo de Deficiência"))
        tabelaResumoDef.addCell(headerCell("Total"))
        porTipo.forEachIndexed { idx, (tipo, total) ->
            val bg = if (idx % 2 == 1) LIGHT else WHITE
            tabelaResumoDef.addCell(dataCell(tipo, bg = bg, esquerda = true))
            tabelaResumoDef.addCell(dataCell(total.toString(), bg = bg))
        }
        document.add(tabelaResumoDef)
        document.add(Paragraph(" ", fCell).apply { spacingAfter = 10f })

        // Lista detalhada
        document.add(Paragraph("Lista Detalhada (${comDeficiencia.size})", fCellBold).apply { spacingAfter = 6f })
        val tabelaDef = PdfPTable(5).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(0.6f, 3f, 0.8f, 1f, 2f))
        }
        listOf("Nº", "Nome", "Idade", "Género", "Tipo de Deficiência").forEach { tabelaDef.addCell(headerCell(it)) }
        comDeficiencia.forEachIndexed { idx, a ->
            val bg = if (idx % 2 == 1) LIGHT else WHITE
            tabelaDef.addCell(dataCell(a.numero.toString(), bg = bg))
            tabelaDef.addCell(dataCell(a.nome, bg = bg, esquerda = true))
            tabelaDef.addCell(dataCell(a.idade.toString(), bg = bg))
            tabelaDef.addCell(dataCell(if (a.genero == "H") "Masculino" else "Feminino", bg = bg))
            tabelaDef.addCell(dataCell(a.tipoDeficiencia.ifBlank { "Não especificado" }, bg = bg))
        }
        document.add(tabelaDef)
    }

    document.add(Paragraph(" ", fCell))
    document.add(linhaSeparadora())
    document.add(Paragraph("APPauta  •  Documento gerado automaticamente", fRodape).apply {
        alignment = Element.ALIGN_CENTER; spacingBefore = 4f
    })

    document.close()
    outputStream.close()
}

package com.ap.pautaa.alunos

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DialogAddAluno
import com.ap.pautaa.DialogEditAluno
import com.ap.pautaa.R
import com.ap.pautaa.configuracoes.BaseFragment
import com.ap.pautaa.foto.DialogImportarFoto
import com.ap.pautaa.notas.PautaaTheme
import com.ap.pautaa.sala.PdfExportActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * AlunosListaFragment - Fragment Único para gestão de alunos.
 * Navegação interna entre Lista, Estatísticas, Órfãos e Deficiências via Jetpack Compose.
 */
class AlunosListaFragment : BaseFragment(), DialogImportarFoto.ImportListener {

    enum class ViewMode { LIST, TOTALS, ORPHANS, DEFICIENCY }

    private var turmaId: Long = 0
    private lateinit var alunoHelper: AlunoHelper

    // Estados observáveis
    private var viewMode = mutableStateOf(ViewMode.LIST)
    private var searchQuery = mutableStateOf("")
    private var allAlunos = mutableStateOf<List<Aluno>>(emptyList())
    private var isLoading = mutableStateOf(true)

    companion object {
        private const val ARG_TURMA_ID = "TURMA_ID"
        fun newInstance(turmaId: Long) = AlunosListaFragment().apply {
            arguments = Bundle().apply { putLong(ARG_TURMA_ID, turmaId) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        turmaId = arguments?.getLong(ARG_TURMA_ID) ?: 0L
        alunoHelper = AlunoHelper(requireContext())
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return ComposeView(requireContext()).apply {
            setContent {
                PautaaTheme {
                    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                        AlunosMainScreen()
                    }
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        carregarDados()
    }

    private fun carregarDados() {
        lifecycleScope.launch {
            isLoading.value = true
            val list = withContext(Dispatchers.IO) {
                alunoHelper.getAlunosByDisciplina(turmaId)
            }
            allAlunos.value = list.sortedBy { it.nome }
            isLoading.value = false
            notificarTotalActivity()
        }
    }

    private fun notificarTotalActivity() {
        (activity as? OnTotalAlunosChangedListener)?.onTotalAlunosChanged(allAlunos.value.size)
    }

    @OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
    @Composable
    private fun AlunosMainScreen() {
        val mode by viewMode
        val search by searchQuery
        val loading by isLoading
        val alunos = allAlunos.value

        Scaffold(
            topBar = {
                Surface(
                    tonalElevation = 3.dp,
                    shadowElevation = 4.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column {
                        // Header: Pesquisa ou Título do Modo
                        if (mode == ViewMode.LIST) {
                            SearchBarCompose(search) { searchQuery.value = it }
                        } else {
                            HeaderModeCompose(mode) { viewMode.value = ViewMode.LIST }
                        }

                        // Filtros Integrados
                        FilterChipsCompose(mode) { viewMode.value = it }
                        
                        Divider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            },
            floatingActionButton = {
                if (mode == ViewMode.LIST) {
                    Column(horizontalAlignment = Alignment.End) {
                        FloatingActionButton(
                            onClick = { onFabClick() },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Icon(Icons.Default.Add, "Adicionar Aluno")
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        ExtendedFloatingActionButton(
                            onClick = { onEfabClick() },
                            icon = { Icon(Icons.Default.PhotoCamera, null) },
                            text = { Text("Importar") },
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        ) { padding ->
            Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else {
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "ScreenSwitch"
                    ) { targetMode ->
                        when (targetMode) {
                            ViewMode.LIST -> AlunosListContent(alunos, search)
                            ViewMode.TOTALS -> TotalsContent(alunos)
                            ViewMode.ORPHANS -> FilteredListContent("Alunos Órfãos", alunos.filter { it.ehOrfao })
                            ViewMode.DEFICIENCY -> FilteredListContent("Necessidades Especiais", alunos.filter { it.temDeficiencia })
                        }
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun SearchBarCompose(query: String, onQueryChange: (String) -> Unit) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp, 16.dp, 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Buscar aluno...") },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.primary) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Close, null)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = TextFieldDefaults.outlinedTextFieldColors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(onClick = { openPdfExport() }) {
                Icon(Icons.Default.PictureAsPdf, "PDF", tint = MaterialTheme.colorScheme.error)
            }
        }
    }

    @Composable
    private fun HeaderModeCompose(mode: ViewMode, onBack: () -> Unit) {
        val title = when(mode) {
            ViewMode.TOTALS -> "Estatísticas da Turma"
            ViewMode.ORPHANS -> "Alunos Órfãos"
            ViewMode.DEFICIENCY -> "Necessidades Especiais"
            else -> ""
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }

    @Composable
    private fun FilterChipsCompose(currentMode: ViewMode, onModeChange: (ViewMode) -> Unit) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp, 16.dp, 8.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChipItem("Todos", currentMode == ViewMode.LIST) { onModeChange(ViewMode.LIST) }
            FilterChipItem("Idade", currentMode == ViewMode.TOTALS) { onModeChange(ViewMode.TOTALS) }
            FilterChipItem("Órfãos", currentMode == ViewMode.ORPHANS) { onModeChange(ViewMode.ORPHANS) }
            FilterChipItem("Deficiência", currentMode == ViewMode.DEFICIENCY) { onModeChange(ViewMode.DEFICIENCY) }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun FilterChipItem(label: String, selected: Boolean, onClick: () -> Unit) {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(label) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
            ),
            shape = RoundedCornerShape(12.dp)
        )
    }

    @Composable
    private fun AlunosListContent(alunos: List<Aluno>, query: String) {
        val filtered = remember(query, alunos) {
            alunos.filter { it.nome.contains(query, ignoreCase = true) }
        }

        if (filtered.isEmpty()) {
            EmptyStateCompose(if (query.isEmpty()) "Nenhum aluno nesta turma" else "Nenhum resultado para \"$query\"")
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 80.dp)) {
                itemsIndexed(filtered) { index, aluno ->
                    AlunoItemRow(aluno, index + 1)
                }
            }
        }
    }

    @Composable
    private fun FilteredListContent(title: String, filtered: List<Aluno>) {
        if (filtered.isEmpty()) {
            EmptyStateCompose("Nenhum registro encontrado nesta categoria")
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                itemsIndexed(filtered) { index, aluno ->
                    AlunoItemRow(aluno, index + 1)
                }
            }
        }
    }

    @Composable
    private fun AlunoItemRow(aluno: Aluno, pos: Int) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
        ) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = pos.toString(), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = aluno.nome, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.ExtraBold)
                    Text(text = "${aluno.idade} anos • ${if (aluno.genero == "H") "Masculino" else "Feminino"}", 
                         style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onEditAluno(aluno) }) {
                    Icon(Icons.Default.Edit, "Editar", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    @Composable
    private fun TotalsContent(alunos: List<Aluno>) {
        val idades = remember(alunos) { 
            alunos.map { it.idade }.filter { it in 5..60 }.distinct().sorted() 
        }

        Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
            if (idades.isEmpty()) {
                EmptyStateCompose("Sem dados de idade disponíveis")
            } else {
                TabelaEstatisticaModerna(idades, alunos)
            }
        }
    }

    @Composable
    private fun TabelaEstatisticaModerna(idades: List<Int>, alunos: List<Aluno>) {
        val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, borderColor, RoundedCornerShape(12.dp))
        ) {
            // Header
            Row(modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))) {
                TableCell("Idade", Modifier.weight(1f), true)
                TableCell("H", Modifier.weight(0.5f), true)
                TableCell("M", Modifier.weight(0.5f), true)
                TableCell("Soma", Modifier.weight(0.7f), true)
            }
            // Rows
            idades.forEach { idade ->
                val h = alunos.count { it.idade == idade && it.genero == "H" }
                val m = alunos.count { it.idade == idade && it.genero != "H" }
                Row {
                    TableCell("${idade}a", Modifier.weight(1f))
                    TableCell(h.toString(), Modifier.weight(0.5f), color = MaterialTheme.colorScheme.primary)
                    TableCell(m.toString(), Modifier.weight(0.5f), color = Color(0xFFE91E63))
                    TableCell((h + m).toString(), Modifier.weight(0.7f), true)
                }
            }
            // Footer
            Row(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))) {
                TableCell("TOTAL", Modifier.weight(1f), true)
                TableCell(alunos.count { it.genero == "H" }.toString(), Modifier.weight(0.5f), true)
                TableCell(alunos.count { it.genero != "H" }.toString(), Modifier.weight(0.5f), true)
                TableCell(alunos.size.toString(), Modifier.weight(0.7f), true, MaterialTheme.colorScheme.primary)
            }
        }
    }

    @Composable
    private fun TableCell(text: String, modifier: Modifier, bold: Boolean = false, color: Color = Color.Unspecified) {
        Box(modifier = modifier.height(48.dp).border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
            Text(
                text = text, 
                fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium, 
                fontSize = 14.sp, 
                color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color
            )
        }
    }

    @Composable
    private fun EmptyStateCompose(message: String) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AndroidView(
                factory = { context ->
                    LottieAnimationView(context).apply {
                        setAnimation(R.raw.c)
                        repeatCount = LottieDrawable.INFINITE
                        playAnimation()
                    }
                },
                modifier = Modifier.size(200.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = message, 
                style = MaterialTheme.typography.bodyLarge, 
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, 
                textAlign = TextAlign.Center
            )
        }
    }

    // --- Ações ---

    fun onFabClick() {
        if (!isAdded || childFragmentManager.isStateSaved) return
        DialogAddAluno.newInstance(turmaId, object : DialogAddAluno.AlunoDialogListener {
            override fun onAlunoAdded(aluno: Aluno) { carregarAlunos() }
            override fun updateTotals() { carregarAlunos() }
            override fun updateEmptyState() { carregarAlunos() }
        }).show(childFragmentManager, "AddAluno")
    }

    private fun onEfabClick() {
        if (!isAdded || childFragmentManager.isStateSaved) return
        DialogImportarFoto.newInstance(turmaId, this).show(childFragmentManager, "ImportFoto")
    }

    private fun onEditAluno(aluno: Aluno) {
        if (!isAdded || childFragmentManager.isStateSaved) return
        DialogEditAluno.newInstance(aluno, object : DialogEditAluno.AlunoEditListener {
            override fun onAlunoUpdated(updated: Aluno) { carregarAlunos() }
            override fun updateTotals() { carregarAlunos() }
        }).show(childFragmentManager, "EditAluno")
    }

    private fun openPdfExport() {
        startActivity(Intent(requireContext(), PdfExportActivity::class.java).apply {
            putExtra("TURMA_ID", turmaId)
        })
    }

    override fun onNomesComGeneroImportados(nomes: List<Pair<String, String>>) {
        // Lógica de importação manual simplificada para este exemplo
        carregarAlunos()
    }

    override fun onNomesImportados(nomes: List<String>) { carregarAlunos() }

    // --- API Pública para a Activity ---

    fun setViewMode(mode: ViewMode) { viewMode.value = mode }
    fun getCurrentViewMode(): ViewMode = viewMode.value
    fun setSearchQuery(query: String) { searchQuery.value = query }
    fun handleBack(): Boolean {
        if (viewMode.value != ViewMode.LIST) {
            viewMode.value = ViewMode.LIST
            return true
        }
        return false
    }

    interface OnTotalAlunosChangedListener { fun onTotalAlunosChanged(total: Int) }
}

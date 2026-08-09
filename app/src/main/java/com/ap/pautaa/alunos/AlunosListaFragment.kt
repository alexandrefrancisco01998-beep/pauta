package com.ap.pautaa.alunos

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.with
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.DialogAddAluno
import com.ap.pautaa.DialogEditAluno
import com.ap.pautaa.R
import com.ap.pautaa.configuracoes.BaseFragment
import com.ap.pautaa.foto.DialogImportarFoto
import com.ap.pautaa.notas.PautaaTheme
import com.ap.pautaa.PdfExportActivity
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Document
import com.itextpdf.text.Element
import com.itextpdf.text.Font
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.Phrase
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Fragment Único Profissional para gestão de alunos.
 * Consolida Lista, Estatísticas, Órfãos e Necessidades Especiais.
 * Oferece exportação de PDF ÚNICO para todos os mapas estatísticos.
 */
class AlunosListaFragment : BaseFragment(), DialogImportarFoto.ImportListener {

    enum class ViewMode { LIST, TOTALS, ORPHANS, DEFICIENCY }

    private var turmaId: Long = 0
    private var turmaNome: String = ""
    private lateinit var alunoHelper: AlunoHelper

    // Estados Compose
    private val viewMode = mutableStateOf(ViewMode.LIST)
    private val searchQuery = mutableStateOf("")
    private val allAlunos = mutableStateOf<List<Aluno>>(emptyList())
    private val isLoading = mutableStateOf(true)

    private val pdfLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val uri = result.data?.data
            uri?.let { generateUnifiedMapsPdf(it) }
        }
    }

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
        carregarAlunos()
        carregarDadosTurma()
    }

    private fun carregarDadosTurma() {
        lifecycleScope.launch(Dispatchers.IO) {
            val turma = AppDatabase.getDatabase(requireContext()).turmaDao().getTurmaById(turmaId)
            withContext(Dispatchers.Main) {
                turmaNome = turma?.nome ?: "Turma"
            }
        }
    }

    private fun carregarAlunos() {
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
                Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                    if (mode == ViewMode.LIST) {
                        SearchBarCompose(search) { searchQuery.value = it }
                    } else {
                        HeaderMode(mode) { viewMode.value = ViewMode.LIST }
                    }
                    FilterChipsRow(mode) { viewMode.value = it }
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            },
            floatingActionButton = {
                if (mode == ViewMode.LIST) {
                    FloatingButtons()
                }
            }
        ) { padding ->
            Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else {
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = { fadeIn() with fadeOut() },
                        label = "ScreenTransition"
                    ) { targetMode ->
                        when (targetMode) {
                            ViewMode.LIST -> AlunosListContent(alunos, search)
                            ViewMode.TOTALS -> TotalsContent(alunos)
                            ViewMode.ORPHANS -> OrphansContent(alunos)
                            ViewMode.DEFICIENCY -> DeficiencyContent(alunos)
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
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Buscar aluno...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = null)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(onClick = { onExportPdfClick() }) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = "Exportar Lista", tint = MaterialTheme.colorScheme.error)
            }
        }
    }

    @Composable
    private fun HeaderMode(mode: ViewMode, onBack: () -> Unit) {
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
                Icon(Icons.Default.ArrowBack, contentDescription = "Voltar")
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = { abrirSeletorUnifiedPDF() },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Mapas", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    @Composable
    private fun FilterChipsRow(currentMode: ViewMode, onModeChange: (ViewMode) -> Unit) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ViewModeChip("Lista Geral", currentMode == ViewMode.LIST) { onModeChange(ViewMode.LIST) }
            ViewModeChip("Estatísticas", currentMode == ViewMode.TOTALS) { onModeChange(ViewMode.TOTALS) }
            ViewModeChip("Órfãos", currentMode == ViewMode.ORPHANS) { onModeChange(ViewMode.ORPHANS) }
            ViewModeChip("NEEs", currentMode == ViewMode.DEFICIENCY) { onModeChange(ViewMode.DEFICIENCY) }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ViewModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(label) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        )
    }

    @Composable
    private fun AlunosListContent(alunos: List<Aluno>, query: String) {
        val filtered = remember(query, alunos) {
            alunos.filter { it.nome.contains(query, ignoreCase = true) }
        }
        if (filtered.isEmpty()) {
            EmptyState(if (query.isEmpty()) "Nenhum aluno cadastrado" else "Nenhum resultado para \"$query\"")
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                itemsIndexed(filtered) { index, aluno -> AlunoCard(aluno, index + 1) }
            }
        }
    }

    @Composable
    private fun TotalsContent(alunos: List<Aluno>) {
        val idades = remember(alunos) { 
            alunos.map { it.idade }.filter { it in 5..60 }.distinct().sorted() 
        }
        Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
            Text("Distribuição por Idade e Gênero", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
            if (idades.isEmpty()) {
                EmptyState("Sem dados de idade disponíveis")
            } else {
                TabelaEstatisticaCompose(idades, alunos)
            }
        }
    }

    @Composable
    private fun OrphansContent(alunos: List<Aluno>) {
        val orphans = remember(alunos) { alunos.filter { it.ehOrfao } }
        val stats = remember(orphans) {
            mapOf(
                "Pai" to orphans.count { it.tipoOrfao.equals("Pai", true) },
                "Mãe" to orphans.count { it.tipoOrfao.equals("Mãe", true) },
                "Ambos" to orphans.count { it.tipoOrfao.equals("Ambos", true) }
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            SummaryStatsRow(stats)
            if (orphans.isEmpty()) {
                EmptyState("Nenhum aluno órfão registrado")
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                    itemsIndexed(orphans) { index, aluno -> AlunoCard(aluno, index + 1, showTag = aluno.tipoOrfao) }
                }
            }
        }
    }

    @Composable
    private fun DeficiencyContent(alunos: List<Aluno>) {
        val deficients = remember(alunos) { alunos.filter { it.temDeficiencia } }

        Column(modifier = Modifier.fillMaxSize()) {
            if (deficients.isEmpty()) {
                EmptyState("Nenhum aluno com NEEs registrado")
            } else {
                Text("Total: ${deficients.size} alunos", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                    itemsIndexed(deficients) { index, aluno -> AlunoCard(aluno, index + 1, showTag = aluno.tipoDeficiencia) }
                }
            }
        }
    }

    @Composable
    private fun SummaryStatsRow(stats: Map<String, Int>) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            stats.forEach { (label, count) ->
                Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))) {
                    Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(label, style = MaterialTheme.typography.labelSmall)
                        Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    @Composable
    private fun AlunoCard(aluno: Aluno, pos: Int, showTag: String? = null) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            border = androidx.compose.foundation.BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
        ) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                    Text(text = pos.toString(), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = aluno.nome, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.ExtraBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "${aluno.idade} anos • ${if (aluno.genero == "H") "Masculino" else "Feminino"}", 
                             style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!showTag.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(4.dp)) {
                                Text(showTag, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
                IconButton(onClick = { onEditAluno(aluno) }) {
                    Icon(Icons.Default.Edit, contentDescription = "Editar", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    @Composable
    private fun TabelaEstatisticaCompose(idades: List<Int>, alunos: List<Aluno>) {
        val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, borderColor, RoundedCornerShape(12.dp))) {
            Row(modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))) {
                Celula("Idade", Modifier.weight(1f), true)
                Celula("H", Modifier.weight(0.5f), true)
                Celula("M", Modifier.weight(0.5f), true)
                Celula("Soma", Modifier.weight(0.7f), true)
            }
            idades.forEach { idade ->
                val h = alunos.count { it.idade == idade && it.genero == "H" }
                val m = alunos.count { it.idade == idade && it.genero != "H" }
                Row {
                    Celula("${idade}a", Modifier.weight(1f))
                    Celula(h.toString(), Modifier.weight(0.5f), cor = MaterialTheme.colorScheme.primary)
                    Celula(m.toString(), Modifier.weight(0.5f), cor = Color(0xFFE91E63))
                    Celula((h + m).toString(), Modifier.weight(0.7f), true)
                }
            }
            Row(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))) {
                Celula("TOTAL", Modifier.weight(1f), true)
                Celula(alunos.count { it.genero == "H" }.toString(), Modifier.weight(0.5f), true)
                Celula(alunos.count { it.genero != "H" }.toString(), Modifier.weight(0.5f), true)
                Celula(alunos.size.toString(), Modifier.weight(0.7f), true, MaterialTheme.colorScheme.primary)
            }
        }
    }

    @Composable
    private fun Celula(text: String, modifier: Modifier, bold: Boolean = false, cor: Color = Color.Unspecified) {
        Box(modifier = modifier.height(48.dp).border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
            Text(text = text, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium, fontSize = 14.sp, color = if (cor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else cor)
        }
    }

    @Composable
    private fun EmptyState(message: String) {
        Column(modifier = Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            AndroidView(factory = { context -> LottieAnimationView(context).apply { setAnimation(R.raw.c); repeatCount = LottieDrawable.INFINITE; playAnimation() } }, modifier = Modifier.size(200.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }

    @Composable
    private fun FloatingButtons() {
        Column(horizontalAlignment = Alignment.End) {
            FloatingActionButton(onClick = { onFabClick() }, containerColor = MaterialTheme.colorScheme.primary) { Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary) }
            Spacer(modifier = Modifier.height(16.dp))
            ExtendedFloatingActionButton(onClick = { onEfabClick() }, icon = { Icon(Icons.Default.PhotoCamera, null) }, text = { Text("Importar") }, containerColor = MaterialTheme.colorScheme.secondaryContainer)
        }
    }

    // --- Ações ---

    private fun onFabClick() { DialogAddAluno.newInstance(turmaId, object : DialogAddAluno.AlunoDialogListener { override fun onAlunoAdded(aluno: Aluno) { carregarAlunos() }; override fun updateTotals() { carregarAlunos() }; override fun updateEmptyState() { carregarAlunos() } }).show(childFragmentManager, "AddAluno") }
    private fun onEfabClick() { DialogImportarFoto.newInstance(turmaId, this).show(childFragmentManager, "ImportFoto") }
    private fun onEditAluno(aluno: Aluno) { DialogEditAluno.newInstance(aluno, object : DialogEditAluno.AlunoEditListener { override fun onAlunoUpdated(updated: Aluno) { carregarAlunos() }; override fun updateTotals() { carregarAlunos() } }).show(childFragmentManager, "EditAluno") }
    private fun onExportPdfClick() { startActivity(Intent(requireContext(), PdfExportActivity::class.java).apply { putExtra("TURMA_ID", turmaId); putExtra("TURMA_NOME", turmaNome); putExtra("FILTRO", "T") }) }

    private fun abrirSeletorUnifiedPDF() {
        val fileName = "mapas_estatisticos_${turmaNome.replace(" ", "_")}_${System.currentTimeMillis()}.pdf"
        pdfLauncher.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/pdf"
            putExtra(Intent.EXTRA_TITLE, fileName)
        })
    }

    private fun generateUnifiedMapsPdf(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                requireContext().contentResolver.openOutputStream(uri)?.use { outputStream ->
                    val document = Document(PageSize.A4, 30f, 30f, 30f, 30f)
                    PdfWriter.getInstance(document, outputStream)
                    document.open()
                    
                    // PDF ÚNICO contendo todas as seções
                    addTotalsContent(document)
                    document.newPage()
                    addOrphansContent(document)
                    document.newPage()
                    addDeficiencyContent(document)
                    
                    document.close()
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), getString(R.string.pdf_salvo_com_sucesso), Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e("AlunosListaFragment", "Erro PDF", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Erro ao gerar PDF", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun addTotalsContent(doc: Document) {
        val fontTitle = Font(Font.FontFamily.HELVETICA, 16f, Font.BOLD)
        doc.add(Paragraph("1. MAPA ESTATÍSTICO (IDADE / GÊNERO)", fontTitle).apply { spacingAfter = 10f })
        doc.add(Paragraph("Turma: $turmaNome", Font(Font.FontFamily.HELVETICA, 12f)).apply { spacingAfter = 20f })
        
        val alunos = allAlunos.value
        val idades = alunos.map { it.idade }.filter { it in 5..60 }.distinct().sorted()
        
        val table = PdfPTable(4).apply { widthPercentage = 100f }
        arrayOf("Idade", "Homens (H)", "Mulheres (M)", "Total").forEach { 
            table.addCell(PdfPCell(Phrase(it, Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD))).apply { backgroundColor = BaseColor.LIGHT_GRAY; horizontalAlignment = Element.ALIGN_CENTER; setPadding(8f) })
        }
        
        idades.forEach { idade ->
            val h = alunos.count { it.idade == idade && it.genero == "H" }
            val m = alunos.count { it.idade == idade && it.genero != "H" }
            table.addCell(PdfPCell(Phrase("${idade}a")).apply { horizontalAlignment = Element.ALIGN_CENTER; setPadding(5f) })
            table.addCell(PdfPCell(Phrase(h.toString())).apply { horizontalAlignment = Element.ALIGN_CENTER; setPadding(5f) })
            table.addCell(PdfPCell(Phrase(m.toString())).apply { horizontalAlignment = Element.ALIGN_CENTER; setPadding(5f) })
            table.addCell(PdfPCell(Phrase((h + m).toString(), Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD))).apply { horizontalAlignment = Element.ALIGN_CENTER; setPadding(5f) })
        }
        
        val totalH = alunos.count { it.genero == "H" }
        val totalM = alunos.count { it.genero != "H" }
        arrayOf("TOTAL GERAL", totalH.toString(), totalM.toString(), alunos.size.toString()).forEach {
            table.addCell(PdfPCell(Phrase(it, Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD))).apply { backgroundColor = BaseColor.LIGHT_GRAY; horizontalAlignment = Element.ALIGN_CENTER; setPadding(8f) })
        }
        doc.add(table)
    }

    private fun addOrphansContent(doc: Document) {
        val fontTitle = Font(Font.FontFamily.HELVETICA, 16f, Font.BOLD)
        doc.add(Paragraph("2. RELATÓRIO DE ALUNOS ÓRFÃOS", fontTitle).apply { spacingAfter = 10f })
        doc.add(Paragraph("Turma: $turmaNome", Font(Font.FontFamily.HELVETICA, 12f)).apply { spacingAfter = 20f })
        
        val orphans = allAlunos.value.filter { it.ehOrfao }
        if (orphans.isEmpty()) {
            doc.add(Paragraph("Nenhum aluno órfão registrado nesta turma."))
        } else {
            val table = PdfPTable(4).apply { widthPercentage = 100f }
            table.setWidths(floatArrayOf(0.1f, 0.5f, 0.15f, 0.25f))
            arrayOf("Nº", "Nome Completo", "Idade", "Tipo de Órfão").forEach {
                table.addCell(PdfPCell(Phrase(it, Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD))).apply { backgroundColor = BaseColor.LIGHT_GRAY; horizontalAlignment = Element.ALIGN_CENTER; setPadding(8f) })
            }
            orphans.forEachIndexed { index, a ->
                table.addCell(PdfPCell(Phrase((index + 1).toString())).apply { horizontalAlignment = Element.ALIGN_CENTER; setPadding(5f) })
                table.addCell(PdfPCell(Phrase(a.nome)).apply { setPadding(5f) })
                table.addCell(PdfPCell(Phrase(a.idade.toString())).apply { horizontalAlignment = Element.ALIGN_CENTER; setPadding(5f) })
                table.addCell(PdfPCell(Phrase(a.tipoOrfao)).apply { horizontalAlignment = Element.ALIGN_CENTER; setPadding(5f) })
            }
            doc.add(table)
        }
    }

    private fun addDeficiencyContent(doc: Document) {
        val fontTitle = Font(Font.FontFamily.HELVETICA, 16f, Font.BOLD)
        doc.add(Paragraph("3. ALUNOS COM NECESSIDADES ESPECIAIS (NEEs)", fontTitle).apply { spacingAfter = 10f })
        doc.add(Paragraph("Turma: $turmaNome", Font(Font.FontFamily.HELVETICA, 12f)).apply { spacingAfter = 20f })
        
        val deficients = allAlunos.value.filter { it.temDeficiencia }
        if (deficients.isEmpty()) {
            doc.add(Paragraph("Nenhum aluno com necessidades especiais registrado nesta turma."))
        } else {
            val table = PdfPTable(5).apply { widthPercentage = 100f }
            arrayOf("Nº", "Nome Completo", "Idade", "Gênero", "Tipo Deficiência").forEach {
                table.addCell(PdfPCell(Phrase(it, Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD))).apply { backgroundColor = BaseColor.LIGHT_GRAY; horizontalAlignment = Element.ALIGN_CENTER; setPadding(8f) })
            }
            deficients.forEachIndexed { index, a ->
                table.addCell(PdfPCell(Phrase((index + 1).toString())).apply { horizontalAlignment = Element.ALIGN_CENTER; setPadding(5f) })
                table.addCell(PdfPCell(Phrase(a.nome)).apply { setPadding(5f) })
                table.addCell(PdfPCell(Phrase(a.idade.toString())).apply { horizontalAlignment = Element.ALIGN_CENTER; setPadding(5f) })
                table.addCell(PdfPCell(Phrase(if(a.genero=="H") "Masculino" else "Feminino")).apply { horizontalAlignment = Element.ALIGN_CENTER; setPadding(5f) })
                table.addCell(PdfPCell(Phrase(a.tipoDeficiencia)).apply { horizontalAlignment = Element.ALIGN_CENTER; setPadding(5f) })
            }
            doc.add(table)
        }
    }

    override fun onNomesComGeneroImportados(nomes: List<Pair<String, String>>) { carregarAlunos() }
    override fun onNomesImportados(nomes: List<String>) { carregarAlunos() }

    // --- API Pública ---
    fun setViewMode(mode: ViewMode) { viewMode.value = mode }
    fun getCurrentViewMode() = viewMode.value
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

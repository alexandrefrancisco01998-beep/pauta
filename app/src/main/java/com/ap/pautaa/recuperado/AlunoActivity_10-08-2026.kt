 package com.ap.pautaa
 
 import android.app.Activity
 import android.content.Intent
 import android.net.Uri
 import android.os.Bundle
 import androidx.activity.compose.setContent
 import androidx.activity.result.contract.ActivityResultContracts
 import androidx.compose.animation.AnimatedVisibility
 import androidx.compose.animation.animateColorAsState
 import androidx.compose.animation.core.FastOutSlowInEasing
 import androidx.compose.animation.core.animateFloatAsState
 import androidx.compose.animation.core.tween
 import androidx.compose.animation.core.spring
 import androidx.compose.animation.core.Spring
 import androidx.compose.animation.expandVertically
 import androidx.compose.animation.fadeIn
 import androidx.compose.animation.fadeOut
 import androidx.compose.animation.scaleIn
 import androidx.compose.animation.scaleOut
 import androidx.compose.animation.shrinkVertically
 import androidx.compose.animation.slideInHorizontally
 import androidx.compose.animation.slideOutHorizontally
 import androidx.compose.animation.togetherWith
 import androidx.compose.foundation.background
 import androidx.compose.foundation.border
 import androidx.compose.foundation.clickable
 import androidx.compose.foundation.horizontalScroll
 import androidx.compose.foundation.interaction.MutableInteractionSource
 import androidx.compose.foundation.interaction.collectIsPressedAsState
 import androidx.compose.foundation.isSystemInDarkTheme
 import androidx.compose.foundation.layout.*
 import androidx.compose.foundation.lazy.LazyColumn
 import androidx.compose.foundation.lazy.items
 import androidx.compose.foundation.lazy.itemsIndexed
 import androidx.compose.foundation.lazy.rememberLazyListState
 import androidx.compose.foundation.rememberScrollState
 import androidx.compose.foundation.shape.CircleShape
 import androidx.compose.foundation.shape.RoundedCornerShape
 import androidx.compose.foundation.text.KeyboardOptions
 import androidx.compose.foundation.verticalScroll
 import androidx.compose.material.icons.Icons
 import androidx.compose.material.icons.automirrored.filled.ArrowBack
 import androidx.compose.material.icons.filled.Add
 import androidx.compose.material.icons.filled.AccessibilityNew
 import androidx.compose.material.icons.filled.CameraAlt
 import androidx.compose.material.icons.filled.Cake
 import androidx.compose.material.icons.filled.Check
 import androidx.compose.material.icons.filled.Close
 import androidx.compose.material.icons.filled.Delete
 import androidx.compose.material.icons.filled.Edit
 import androidx.compose.material.icons.filled.Face3
 import androidx.compose.material.icons.filled.FamilyRestroom
 import androidx.compose.material.icons.filled.Groups
 import androidx.compose.material.icons.filled.MoreVert
 import androidx.compose.material.icons.filled.PictureAsPdf
 import androidx.compose.material.icons.filled.Search
 import androidx.compose.material3.*
 import androidx.compose.runtime.*
 import androidx.compose.ui.Alignment
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.draw.clip
 import androidx.compose.ui.draw.scale
 import androidx.compose.ui.graphics.graphicsLayer
 import androidx.compose.ui.graphics.Brush
 import androidx.compose.ui.graphics.Color
 import androidx.compose.ui.graphics.toArgb
 import androidx.compose.ui.platform.LocalView
 import androidx.compose.ui.text.font.FontWeight
 import androidx.compose.ui.text.input.ImeAction
 import androidx.compose.ui.text.style.TextAlign
 import androidx.compose.ui.text.style.TextOverflow
 import androidx.compose.ui.unit.Dp
 import androidx.compose.ui.unit.dp
 import androidx.compose.ui.unit.sp
 import androidx.core.view.WindowCompat
 import com.ap.pautaa.configuracoes.BaseActivity
 import com.ap.pautaa.foto.DialogImportarFoto
 import com.itextpdf.text.BaseColor
 import com.itextpdf.text.Chunk
 import com.itextpdf.text.Document
 import com.itextpdf.text.Element
 import com.itextpdf.text.Font
 import com.itextpdf.text.FontFactory
 import com.itextpdf.text.PageSize
 import com.itextpdf.text.Paragraph
 import com.itextpdf.text.Phrase
 import com.itextpdf.text.Rectangle
 import com.itextpdf.text.pdf.PdfPCell
 import com.itextpdf.text.pdf.PdfPTable
 import com.itextpdf.text.pdf.PdfWriter
 import com.itextpdf.text.pdf.draw.LineSeparator
 import kotlinx.coroutines.Dispatchers
 import kotlinx.coroutines.withContext
 import java.text.Collator
 import java.text.SimpleDateFormat
 import java.util.Date
 import java.util.Locale
 
 /**
  * ════════════════════════════════════════════════════════════════════════
  *  AlunoActivity — versão 100% Jetpack Compose / Material 3
  *  Paleta "Capulana": terracota #8E4D31 · verde #336940 · dourado #785A0B
  *
  *  Consolida em um único ecrã, com navegação interna animada:
  *   • Lista de alunos (antigo AlunosListaFragment)
  *   • Estatísticas por idade/género (antigo TotalsFragment)
  *   • Órfãos (antigo OrfaosFragment)
  *   • Deficiência (antigo DeficienciaFragment)
  *
  *  Um único botão de PDF gera um relatório único e moderno com:
  *   estatísticas → órfãos → deficiência, tudo no mesmo documento.
  * ════════════════════════════════════════════════════════════════════════
  */
 class AlunoActivity : BaseActivity() {
 
     companion object {
         const val EXTRA_TURMA_ID = "TURMA_ID"
         const val RESULT_TOTAL   = "TOTAL_ALUNOS"
     }
 
     private var turmaId: Long = 0
     private lateinit var alunoHelper: AlunoHelper
 
     // Launcher SAF único para o PDF combinado
     private val pdfLauncher = registerForActivityResult(
         ActivityResultContracts.CreateDocument("application/pdf")
     ) { uri -> uri?.let { pendingPdfAction?.invoke(it) } }
 
     private var pendingPdfAction: ((Uri) -> Unit)? = null
 
     override fun onCreate(savedInstanceState: Bundle?) {
         super.onCreate(savedInstanceState)
         WindowCompat.setDecorFitsSystemWindows(window, false)
 
         turmaId = intent.getLongExtra(EXTRA_TURMA_ID, 0)
         if (turmaId == 0L) { finish(); return }
 
         alunoHelper = AlunoHelper(this)
 
         setContent {
             CapulanaTheme {
                 AlunoScreenRoot(
                     turmaId       = turmaId,
                     alunoHelper   = alunoHelper,
                     onTotalChange = { total ->
                         setResult(Activity.RESULT_OK, Intent().putExtra(RESULT_TOTAL, total))
                     },
                     onRequestPdfUri = { fileName, action ->
                         pendingPdfAction = action
                         pdfLauncher.launch(fileName)
                     },
                     onImportPhoto = { onNomesImportados ->
                         DialogImportarFoto.newInstance(
                             disciplinaId = turmaId,
                             listener = object : DialogImportarFoto.ImportListener {
                                 override fun onNomesComGeneroImportados(nomes: List<Pair<String, String>>) {
                                     onNomesImportados(nomes)
                                 }
                                 override fun onNomesImportados(nomes: List<String>) {
                                     onNomesImportados(nomes.map { it to "" })
                                 }
                             }
                         ).show(supportFragmentManager, "DialogImportarFoto")
                     },
                     onFinish = { finish() }
                 )
             }
         }
     }
 }
 
 /* ════════════════════════════════════════════════════════════════════════
  *  PALETA "CAPULANA" — Material 3 ColorScheme
  * ════════════════════════════════════════════════════════════════════════ */
 
 private val CapulanaTerracota      = Color(0xFF8E4D31)
 private val CapulanaTerracotaLight = Color(0xFFB97354)
 private val CapulanaTerracotaDark  = Color(0xFF5F3018)
 private val CapulanaVerde          = Color(0xFF336940)
 private val CapulanaVerdeLight     = Color(0xFF5C8F68)
 private val CapulanaDourado        = Color(0xFF785A0B)
 private val CapulanaDouradoLight   = Color(0xFFA5813A)
 private val CapulanaFundo          = Color(0xFFFFF8F4)
 private val CapulanaFundoEscuro    = Color(0xFF201A15)
 private val CapulanaSuperficie     = Color(0xFFFFFFFF)
 private val CapulanaSuperficieEsc  = Color(0xFF2B241D)
 private val CapulanaErro           = Color(0xFFBA1A1A)
 
 private val LightCapulanaScheme = lightColorScheme(
     primary               = CapulanaTerracota,
     onPrimary             = Color.White,
     primaryContainer      = Color(0xFFFFDBC9),
     onPrimaryContainer    = Color(0xFF34160A),
     secondary             = CapulanaVerde,
     onSecondary           = Color.White,
     secondaryContainer    = Color(0xFFC0EFC7),
     onSecondaryContainer  = Color(0xFF002107),
     tertiary              = CapulanaDourado,
     onTertiary            = Color.White,
     tertiaryContainer     = Color(0xFFFFDEA1),
     onTertiaryContainer   = Color(0xFF271900),
     background            = CapulanaFundo,
     onBackground          = Color(0xFF231913),
     surface               = CapulanaSuperficie,
     onSurface             = Color(0xFF231913),
     surfaceVariant        = Color(0xFFF3DED3),
     onSurfaceVariant      = Color(0xFF52443B),
     error                 = CapulanaErro,
     outline               = Color(0xFF85736A)
 )
 
 private val DarkCapulanaScheme = darkColorScheme(
     primary               = CapulanaTerracotaLight,
     onPrimary             = Color(0xFF4C2210),
     primaryContainer      = Color(0xFF6D3620),
     onPrimaryContainer    = Color(0xFFFFDBC9),
     secondary             = CapulanaVerdeLight,
     onSecondary           = Color(0xFF00390E),
     secondaryContainer    = Color(0xFF1A5127),
     onSecondaryContainer  = Color(0xFFC0EFC7),
     tertiary              = CapulanaDouradoLight,
     onTertiary            = Color(0xFF412D00),
     tertiaryContainer     = Color(0xFF5D4300),
     onTertiaryContainer   = Color(0xFFFFDEA1),
     background            = CapulanaFundoEscuro,
     onBackground          = Color(0xFFEDE0D9),
     surface               = CapulanaSuperficieEsc,
     onSurface             = Color(0xFFEDE0D9),
     surfaceVariant        = Color(0xFF52443B),
     onSurfaceVariant      = Color(0xFFD7C3B7),
     error                 = Color(0xFFFFB4AB),
     outline               = Color(0xFF9F8D82)
 )
 
 @Composable
 private fun CapulanaTheme(content: @Composable () -> Unit) {
     val isDark = isSystemInDarkTheme()
     val scheme = if (isDark) DarkCapulanaScheme else LightCapulanaScheme
 
     val view = LocalView.current
     if (!view.isInEditMode) {
         val statusColor = scheme.primary
         SideEffect {
             val window = (view.context as Activity).window
             window.statusBarColor = statusColor.toArgb()
             WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
         }
     }
     MaterialTheme(colorScheme = scheme, content = content)
 }
 
 /* ════════════════════════════════════════════════════════════════════════
  *  MODELOS DE NAVEGAÇÃO INTERNA
  * ════════════════════════════════════════════════════════════════════════ */
 
 private enum class AlunoScreen { LISTA, ESTATISTICAS, ORFAOS, DEFICIENCIA }
 private enum class FiltroExportacao { TODOS, MASCULINO, FEMININO }
 
 /* ════════════════════════════════════════════════════════════════════════
  *  ROOT — gerencia estado, dados e navegação entre "telas" internas
  * ════════════════════════════════════════════════════════════════════════ */
 
 @OptIn(ExperimentalMaterial3Api::class)
 @Composable
 private fun AlunoScreenRoot(
     turmaId: Long,
     alunoHelper: AlunoHelper,
     onTotalChange: (Int) -> Unit,
     onRequestPdfUri: (String, (Uri) -> Unit) -> Unit,
     onImportPhoto: ((List<Pair<String, String>>) -> Unit) -> Unit,
     onFinish: () -> Unit
 ) {
     val context = androidx.compose.ui.platform.LocalContext.current
     val collator = remember { Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY } }
 
     var alunos by remember { mutableStateOf<List<Aluno>>(emptyList()) }
     var searchQuery by remember { mutableStateOf("") }
     var currentScreen by remember { mutableStateOf(AlunoScreen.LISTA) }
     var modoExportacao by remember { mutableStateOf(false) }
     var nomeTurma by remember { mutableStateOf("") }
     var nomeClasse by remember { mutableStateOf("") }
 
     var showAddDialog by remember { mutableStateOf(false) }
     var editingAluno by remember { mutableStateOf<Aluno?>(null) }
     var deletingAluno by remember { mutableStateOf<Aluno?>(null) }
 
     fun reload() {
         val lista = alunoHelper.getAlunosByDisciplina(turmaId)
             .sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }
         alunos = lista
         onTotalChange(lista.size)
     }
 
     LaunchedEffect(turmaId) {
         reload()
         withContext(Dispatchers.IO) {
             val turmaDao = AppDatabase.getDatabase(context).turmaDao()
             val turma = turmaDao.getTurmaById(turmaId)
             nomeTurma  = turma?.nome ?: ""
             nomeClasse = turma?.classe ?: ""
         }
     }
 
     val filteredAlunos = remember(alunos, searchQuery) {
         if (searchQuery.isBlank()) alunos
         else alunos.filter { it.nome.contains(searchQuery, ignoreCase = true) }
     }
 
     // ── Estatísticas derivadas ──────────────────────────────────────────
     val totalHomens   = alunos.count { it.genero == "H" }
     val totalMulheres = alunos.count { it.genero != "H" }
     val idadesMap = remember(alunos) {
         val map = (5..60).associateWith { 0 }.toMutableMap()
         alunos.forEach { if (it.idade in 5..60) map[it.idade] = (map[it.idade] ?: 0) + 1 }
         map
     }
     val idadesGeneroMap = remember(alunos) {
         val h = (5..60).associateWith { 0 }.toMutableMap()
         val m = (5..60).associateWith { 0 }.toMutableMap()
         alunos.forEach {
             if (it.idade in 5..60) {
                 if (it.genero == "H") h[it.idade] = (h[it.idade] ?: 0) + 1
                 else                  m[it.idade] = (m[it.idade] ?: 0) + 1
             }
         }
         h to m
     }
     val orfaosHomens   = remember(alunos) { alunos.filter { it.ehOrfao && it.genero == "H" }.sortedBy { it.numero } }
     val orfaosMulheres = remember(alunos) { alunos.filter { it.ehOrfao && it.genero != "H" }.sortedBy { it.numero } }
     val comDeficiencia = remember(alunos) { alunos.filter { it.temDeficiencia }.sortedBy { it.numero } }
 
     val screenTitle = when (currentScreen) {
         AlunoScreen.LISTA         -> null
         AlunoScreen.ESTATISTICAS  -> "Estatísticas"
         AlunoScreen.ORFAOS        -> "Alunos Órfãos"
         AlunoScreen.DEFICIENCIA   -> "Necessidades Especiais"
     }
 
     // ── Voltar do sistema ────────────────────────────────────────────────
     androidx.activity.compose.BackHandler(enabled = modoExportacao || currentScreen != AlunoScreen.LISTA) {
         when {
             modoExportacao -> modoExportacao = false
             currentScreen != AlunoScreen.LISTA -> currentScreen = AlunoScreen.LISTA
         }
     }
 
     Scaffold(
         containerColor = MaterialTheme.colorScheme.background,
         topBar = {
             AlunoTopBar(
                 title           = screenTitle,
                 modoExportacao  = modoExportacao,
                 searchQuery     = searchQuery,
                 onSearchChange  = { searchQuery = it },
                 onBack          = {
                     when {
                         modoExportacao -> modoExportacao = false
                         currentScreen != AlunoScreen.LISTA -> currentScreen = AlunoScreen.LISTA
                         else -> onFinish()
                     }
                 },
                 onPdfClick      = { modoExportacao = !modoExportacao },
                 showSearch      = currentScreen == AlunoScreen.LISTA && !modoExportacao,
                 showPdfButton   = currentScreen == AlunoScreen.LISTA
             )
         },
         floatingActionButton = {
             AnimatedVisibility(
                 visible = currentScreen == AlunoScreen.LISTA && !modoExportacao,
                 enter   = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                 exit    = scaleOut() + fadeOut()
             ) {
                 Column(horizontalAlignment = Alignment.End) {
                     SmallFloatingActionButton(
                         onClick = {
                             onImportPhoto { nomes -> handleMassAdd(alunoHelper, turmaId, nomeClasse, nomes) { reload() } }
                         },
                         containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                         contentColor   = MaterialTheme.colorScheme.onTertiaryContainer
                     ) { Icon(Icons.Default.CameraAlt, contentDescription = "Importar foto") }
                     Spacer(Modifier.height(12.dp))
                     FloatingActionButton(
                         onClick = { showAddDialog = true },
                         containerColor = MaterialTheme.colorScheme.primary,
                         contentColor   = MaterialTheme.colorScheme.onPrimary
                     ) { Icon(Icons.Default.Add, contentDescription = "Adicionar aluno") }
                 }
             }
         }
     ) { innerPadding ->
         Box(
             modifier = Modifier
                 .fillMaxSize()
                 .padding(innerPadding)
         ) {
             androidx.compose.animation.AnimatedContent(
                 targetState = currentScreen,
                 transitionSpec = {
                     val forward = targetState.ordinal > initialState.ordinal
                     val enterDir = if (forward) 1 else -1
                     (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it * enterDir } + fadeIn(tween(320)))
                         .togetherWith(
                             slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it * enterDir } + fadeOut(tween(220))
                         )
                 },
                 label = "screenTransition"
             ) { screen ->
                 when (screen) {
                     AlunoScreen.LISTA -> ListaAlunosContent(
                         alunos            = filteredAlunos,
                         totalHomens       = totalHomens,
                         totalMulheres     = totalMulheres,
                         totalAlunos       = alunos.size,
                         modoExportacao    = modoExportacao,
                         onOpenEstatisticas= { currentScreen = AlunoScreen.ESTATISTICAS },
                         onOpenOrfaos      = { currentScreen = AlunoScreen.ORFAOS },
                         onOpenDeficiencia = { currentScreen = AlunoScreen.DEFICIENCIA },
                         onEditAluno       = { editingAluno = it },
                         onDeleteAluno     = { deletingAluno = it },
                         onExport          = { filtro ->
                             val fileName = nomeExportacao(nomeClasse, nomeTurma, filtro)
                             onRequestPdfUri(fileName) { uri ->
                                 exportarListaPdf(context, uri, alunos, nomeClasse, nomeTurma, filtro)
                             }
                             modoExportacao = false
                         }
                     )
                     AlunoScreen.ESTATISTICAS -> EstatisticasContent(
                         totalHomens        = totalHomens,
                         totalMulheres      = totalMulheres,
                         totalAlunos        = alunos.size,
                         idadesMap          = idadesMap,
                         idadesGeneroMap    = idadesGeneroMap,
                         onExportPdf        = {
                             val fileName = "relatorio_completo_${nomeClasse}_${timestamp()}.pdf"
                             onRequestPdfUri(fileName) { uri ->
                                 exportarRelatorioCompletoPdf(
                                     context, uri, nomeClasse, nomeTurma,
                                     totalHomens, totalMulheres, alunos.size,
                                     idadesMap, idadesGeneroMap,
                                     orfaosHomens, orfaosMulheres,
                                     comDeficiencia
                                 )
                             }
                         }
                     )
                     AlunoScreen.ORFAOS -> OrfaosContent(
                         orfaosHomens   = orfaosHomens,
                         orfaosMulheres = orfaosMulheres,
                         onExportPdf    = {
                             val fileName = "relatorio_completo_${nomeClasse}_${timestamp()}.pdf"
                             onRequestPdfUri(fileName) { uri ->
                                 exportarRelatorioCompletoPdf(
                                     context, uri, nomeClasse, nomeTurma,
                                     totalHomens, totalMulheres, alunos.size,
                                     idadesMap, idadesGeneroMap,
                                     orfaosHomens, orfaosMulheres,
                                     comDeficiencia
                                 )
                             }
                         }
                     )
                     AlunoScreen.DEFICIENCIA -> DeficienciaContent(
                         alunos      = comDeficiencia,
                         onExportPdf = {
                             val fileName = "relatorio_completo_${nomeClasse}_${timestamp()}.pdf"
                             onRequestPdfUri(fileName) { uri ->
                                 exportarRelatorioCompletoPdf(
                                     context, uri, nomeClasse, nomeTurma,
                                     totalHomens, totalMulheres, alunos.size,
                                     idadesMap, idadesGeneroMap,
                                     orfaosHomens, orfaosMulheres,
                                     comDeficiencia
                                 )
                             }
                         }
                     )
                 }
             }
 
             // Empty state animado
             AnimatedVisibility(
                 visible = currentScreen == AlunoScreen.LISTA && filteredAlunos.isEmpty(),
                 enter   = fadeIn(tween(300)),
                 exit    = fadeOut(tween(150)),
                 modifier = Modifier.align(Alignment.Center)
             ) {
                 EmptyState(
                     isSearching = searchQuery.isNotBlank(),
                 )
             }
         }
     }
 
     // ── Diálogos ─────────────────────────────────────────────────────────
     if (showAddDialog) {
         AlunoFormDialog(
             title   = "Adicionar Aluno",
             initial = null,
             onDismiss = { showAddDialog = false },
             onConfirm = { nome, genero, idade, temDef, tipoDef, ehOrfao, tipoOrfao ->
                 val novoAluno = Aluno(
                     id = 0, nome = nome, genero = genero, idade = idade,
                     disciplinaId = turmaId, temDeficiencia = temDef, tipoDeficiencia = tipoDef,
                     ehOrfao = ehOrfao, tipoOrfao = tipoOrfao
                 )
                 alunoHelper.addAluno(novoAluno)
                 reload()
                 showAddDialog = false
             }
         )
     }
 
     editingAluno?.let { aluno ->
         AlunoFormDialog(
             title   = "Editar Aluno",
             initial = aluno,
             onDismiss = { editingAluno = null },
             onConfirm = { nome, genero, idade, temDef, tipoDef, ehOrfao, tipoOrfao ->
                 alunoHelper.updateAluno(
                     aluno.copy(
                         nome = nome, genero = genero, idade = idade,
                         temDeficiencia = temDef, tipoDeficiencia = tipoDef,
                         ehOrfao = ehOrfao, tipoOrfao = tipoOrfao
                     )
                 )
                 reload()
                 editingAluno = null
             }
         )
     }
 
     deletingAluno?.let { aluno ->
         AlertDialog(
             onDismissRequest = { deletingAluno = null },
             icon  = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
             title = { Text("Excluir aluno") },
             text  = { Text("Deseja realmente excluir ${aluno.nome}?") },
             confirmButton = {
                 TextButton(onClick = {
                     alunoHelper.deleteAluno(aluno.id)
                     reload()
                     deletingAluno = null
                 }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
             },
             dismissButton = {
                 TextButton(onClick = { deletingAluno = null }) { Text("Cancelar") }
             }
         )
     }
 }
 
 private fun timestamp(): String =
     SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
 
 private fun nomeExportacao(nomeClasse: String, nomeTurma: String, filtro: FiltroExportacao): String {
     val sufixo = when (filtro) {
         FiltroExportacao.TODOS      -> "todos"
         FiltroExportacao.MASCULINO  -> "masculino"
         FiltroExportacao.FEMININO   -> "feminino"
     }
     return "lista_${nomeClasse}_${sufixo}_${timestamp()}.pdf"
 }
 
 private fun handleMassAdd(
     alunoHelper: AlunoHelper,
     turmaId: Long,
     nomeClasse: String,
     nomes: List<Pair<String, String>>,
     onDone: () -> Unit
 ) {
     val numClasse = Regex("\\d+").find(nomeClasse)?.value?.toIntOrNull() ?: 0
     fun gerarIdade(classe: Int): Int = when (classe) {
         in 1..2  -> (6..8).random()
         in 3..5  -> (9..11).random()
         in 6..7  -> (12..14).random()
         in 8..12 -> (15..19).random()
         else     -> (10..14).random()
     }
     val existentes = alunoHelper.getAlunosByDisciplina(turmaId).map { it.nome.trim().lowercase() }.toSet()
     val jaAdicionados = mutableSetOf<String>()
     nomes.forEach { (nomeRaw, genero) ->
         val nome = nomeRaw.trim()
         val lower = nome.lowercase()
         if (lower.isNotEmpty() && lower !in existentes && lower !in jaAdicionados) {
             jaAdicionados += lower
             alunoHelper.addAluno(
                 Aluno(
                     id = 0, nome = nome, idade = gerarIdade(numClasse), genero = genero,
                     disciplinaId = turmaId
                 )
             )
         }
     }
     onDone()
 }
 
 /* ════════════════════════════════════════════════════════════════════════
  *  TOP BAR
  * ════════════════════════════════════════════════════════════════════════ */
 
 @OptIn(ExperimentalMaterial3Api::class)
 @Composable
 private fun AlunoTopBar(
     title: String?,
     modoExportacao: Boolean,
     searchQuery: String,
     onSearchChange: (String) -> Unit,
     onBack: () -> Unit,
     onPdfClick: () -> Unit,
     showSearch: Boolean,
     showPdfButton: Boolean
 ) {
     Surface(
         color = MaterialTheme.colorScheme.primary,
         shadowElevation = 3.dp
     ) {
         Column(Modifier.statusBarsPadding()) {
             Row(
                 modifier = Modifier
                     .fillMaxWidth()
                     .height(60.dp)
                     .padding(horizontal = 4.dp),
                 verticalAlignment = Alignment.CenterVertically
             ) {
                 IconButton(onClick = onBack) {
                     Icon(
                         Icons.AutoMirrored.Filled.ArrowBack,
                         contentDescription = "Voltar",
                         tint = MaterialTheme.colorScheme.onPrimary
                     )
                 }
 
                 Box(modifier = Modifier.weight(1f)) {
                     androidx.compose.animation.AnimatedContent(
                         targetState = when {
                             modoExportacao -> "export"
                             showSearch     -> "search"
                             else           -> "title"
                         },
                         transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                         label = "topBarContent"
                     ) { state ->
                         when (state) {
                             "export" -> Text(
                                 "Exportar lista de alunos",
                                 color = MaterialTheme.colorScheme.onPrimary,
                                 fontSize = 18.sp,
                                 fontWeight = FontWeight.SemiBold
                             )
                             "search" -> SearchField(searchQuery, onSearchChange)
                             else -> Text(
                                 title ?: "Alunos",
                                 color = MaterialTheme.colorScheme.onPrimary,
                                 fontSize = 18.sp,
                                 fontWeight = FontWeight.SemiBold,
                                 maxLines = 1,
                                 overflow = TextOverflow.Ellipsis
                             )
                         }
                     }
                 }
 
                 if (showPdfButton) {
                     IconButton(onClick = onPdfClick) {
                         AnimatedContentIcon(modoExportacao)
                     }
                 }
             }
         }
     }
 }
 
 @Composable
 private fun AnimatedContentIcon(active: Boolean) {
     val rotation by animateFloatAsState(if (active) 90f else 0f, tween(250), label = "pdfIconRotate")
     Icon(
         imageVector = if (active) Icons.Default.Close else Icons.Default.PictureAsPdf,
         contentDescription = "Exportar PDF",
         tint = MaterialTheme.colorScheme.onPrimary,
         modifier = Modifier.graphicsLayer { rotationZ = rotation }
     )
 }
 
 @Composable
 private fun SearchField(value: String, onChange: (String) -> Unit) {
     val focusColor = MaterialTheme.colorScheme.onPrimary
     Row(
         verticalAlignment = Alignment.CenterVertically,
         modifier = Modifier
             .fillMaxWidth()
             .height(40.dp)
             .clip(RoundedCornerShape(20.dp))
             .background(Color.White.copy(alpha = 0.16f))
             .padding(horizontal = 12.dp)
     ) {
         Icon(Icons.Default.Search, contentDescription = null, tint = focusColor.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
         Spacer(Modifier.width(8.dp))
         androidx.compose.foundation.text.BasicTextField(
             value = value,
             onValueChange = onChange,
             singleLine = true,
             textStyle = androidx.compose.ui.text.TextStyle(color = focusColor, fontSize = 15.sp),
             cursorBrush = Brush.verticalGradient(listOf(focusColor, focusColor)),
             keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
             modifier = Modifier.weight(1f),
             decorationBox = { inner ->
                 if (value.isEmpty()) {
                     Text("Pesquisar aluno...", color = focusColor.copy(alpha = 0.6f), fontSize = 15.sp)
                 }
                 inner()
             }
         )
         AnimatedVisibility(visible = value.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
             IconButton(onClick = { onChange("") }, modifier = Modifier.size(28.dp)) {
                 Icon(Icons.Default.Close, contentDescription = "Limpar", tint = focusColor, modifier = Modifier.size(16.dp))
             }
         }
     }
 }
 
 /* ════════════════════════════════════════════════════════════════════════
  *  TELA: LISTA DE ALUNOS
  * ════════════════════════════════════════════════════════════════════════ */
 
 @Composable
 private fun ListaAlunosContent(
     alunos: List<Aluno>,
     totalHomens: Int,
     totalMulheres: Int,
     totalAlunos: Int,
     modoExportacao: Boolean,
     onOpenEstatisticas: () -> Unit,
     onOpenOrfaos: () -> Unit,
     onOpenDeficiencia: () -> Unit,
     onEditAluno: (Aluno) -> Unit,
     onDeleteAluno: (Aluno) -> Unit,
     onExport: (FiltroExportacao) -> Unit
 ) {
     Column(Modifier.fillMaxSize()) {
 
         AnimatedVisibility(
             visible = modoExportacao,
             enter = expandVertically(tween(250)) + fadeIn(),
             exit  = shrinkVertically(tween(200)) + fadeOut()
         ) {
             ExportChipsRow(onExport = onExport)
         }
 
         AnimatedVisibility(
             visible = !modoExportacao,
             enter = expandVertically(tween(250)) + fadeIn(),
             exit  = shrinkVertically(tween(200)) + fadeOut()
         ) {
             Column {
                 StatsSummaryRow(
                     totalHomens   = totalHomens,
                     totalMulheres = totalMulheres,
                     totalAlunos   = totalAlunos
                 )
                 ActionChipsRow(
                     onOpenEstatisticas = onOpenEstatisticas,
                     onOpenOrfaos       = onOpenOrfaos,
                     onOpenDeficiencia  = onOpenDeficiencia
                 )
             }
         }
 
         if (alunos.isNotEmpty()) {
             val listState = rememberLazyListState()
             LazyColumn(
                 state = listState,
                 modifier = Modifier.fillMaxSize(),
                 contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                 verticalArrangement = Arrangement.spacedBy(8.dp)
             ) {
                 itemsIndexed(alunos, key = { _, a -> a.id }) { index, aluno ->
                     AlunoCard(
                         aluno    = aluno,
                         index    = index,
                         onEdit   = { onEditAluno(aluno) },
                         onDelete = { onDeleteAluno(aluno) }
                     )
                 }
                 item { Spacer(Modifier.height(88.dp)) }
             }
         }
     }
 }
 
 @Composable
 private fun StatsSummaryRow(totalHomens: Int, totalMulheres: Int, totalAlunos: Int) {
     Row(
         modifier = Modifier
             .fillMaxWidth()
             .padding(horizontal = 16.dp, vertical = 10.dp),
         horizontalArrangement = Arrangement.spacedBy(10.dp)
     ) {
         MiniStatCard(
             modifier = Modifier.weight(1f),
             label = "HOMENS",
             value = totalHomens.toString(),
             color = MaterialTheme.colorScheme.secondary,
             container = MaterialTheme.colorScheme.secondaryContainer
         )
         MiniStatCard(
             modifier = Modifier.weight(1f),
             label = "MULHERES",
             value = totalMulheres.toString(),
             color = MaterialTheme.colorScheme.error,
             container = MaterialTheme.colorScheme.errorContainer
         )
         MiniStatCard(
             modifier = Modifier.weight(1f),
             label = "TOTAL",
             value = totalAlunos.toString(),
             color = MaterialTheme.colorScheme.primary,
             container = MaterialTheme.colorScheme.primaryContainer
         )
     }
 }
 
 @Composable
 private fun MiniStatCard(modifier: Modifier = Modifier, label: String, value: String, color: Color, container: Color) {
     Surface(
         modifier = modifier,
         shape = RoundedCornerShape(16.dp),
         color = container
     ) {
         Column(
             Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
             horizontalAlignment = Alignment.CenterHorizontally
         ) {
             Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
             Text(label, color = color.copy(alpha = 0.8f), fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
         }
     }
 }
 
 @Composable
 private fun ActionChipsRow(
     onOpenEstatisticas: () -> Unit,
     onOpenOrfaos: () -> Unit,
     onOpenDeficiencia: () -> Unit
 ) {
     Row(
         modifier = Modifier
             .fillMaxWidth()
             .horizontalScroll(rememberScrollState())
             .padding(horizontal = 16.dp, vertical = 4.dp),
         horizontalArrangement = Arrangement.spacedBy(8.dp)
     ) {
         ActionChip(
             label = "Estatísticas",
             icon  = Icons.Default.Cake,
             color = MaterialTheme.colorScheme.primary,
             onClick = onOpenEstatisticas
         )
         ActionChip(
             label = "Órfãos",
             icon  = Icons.Default.FamilyRestroom,
             color = MaterialTheme.colorScheme.tertiary,
             onClick = onOpenOrfaos
         )
         ActionChip(
             label = "Deficiência",
             icon  = Icons.Default.AccessibilityNew,
             color = MaterialTheme.colorScheme.secondary,
             onClick = onOpenDeficiencia
         )
     }
 }
 
 @Composable
 private fun ActionChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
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
 private fun ExportChipsRow(onExport: (FiltroExportacao) -> Unit) {
     Row(
         modifier = Modifier
             .fillMaxWidth()
             .padding(16.dp),
         horizontalArrangement = Arrangement.spacedBy(10.dp)
     ) {
         ExportChip(Modifier.weight(1f), "Todos", MaterialTheme.colorScheme.primary) { onExport(FiltroExportacao.TODOS) }
         ExportChip(Modifier.weight(1f), "Masculino", MaterialTheme.colorScheme.secondary) { onExport(FiltroExportacao.MASCULINO) }
         ExportChip(Modifier.weight(1f), "Feminino", MaterialTheme.colorScheme.error) { onExport(FiltroExportacao.FEMININO) }
     }
 }
 
 @Composable
 private fun ExportChip(modifier: Modifier, label: String, color: Color, onClick: () -> Unit) {
     Button(
         onClick = onClick,
         modifier = modifier,
         shape = RoundedCornerShape(14.dp),
         colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White)
     ) {
         Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
         Spacer(Modifier.width(6.dp))
         Text(label, fontSize = 13.sp)
     }
 }
 
 @Composable
 private fun AlunoCard(aluno: Aluno, index: Int, onEdit: () -> Unit, onDelete: () -> Unit) {
     var expanded by remember { mutableStateOf(false) }
     val statusColor = when {
         aluno.statusSaida == "saiu" -> MaterialTheme.colorScheme.error
         aluno.temDeficiencia        -> MaterialTheme.colorScheme.tertiary
         aluno.ehOrfao               -> MaterialTheme.colorScheme.secondary
         else                         -> MaterialTheme.colorScheme.primary
     }
 
     Surface(
         shape = RoundedCornerShape(18.dp),
         color = MaterialTheme.colorScheme.surface,
         tonalElevation = 1.dp,
         shadowElevation = 1.dp,
         modifier = Modifier.fillMaxWidth()
     ) {
         Column {
             Row(
                 modifier = Modifier
                     .fillMaxWidth()
                     .padding(horizontal = 14.dp, vertical = 12.dp),
                 verticalAlignment = Alignment.CenterVertically
             ) {
                 Box(
                     modifier = Modifier
                         .size(42.dp)
                         .clip(CircleShape)
                         .background(statusColor.copy(alpha = 0.15f)),
                     contentAlignment = Alignment.Center
                 ) {
                     Icon(
                         Icons.Default.Face3,
                         contentDescription = null,
                         tint = statusColor,
                         modifier = Modifier.size(22.dp)
                     )
                 }
 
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
                             text = { Text("Editar") },
                             leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                             onClick = { expanded = false; onEdit() }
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
 }
 
 @Composable
 private fun EmptyState(isSearching: Boolean) {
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
 
 /* ════════════════════════════════════════════════════════════════════════
  *  TELA: ESTATÍSTICAS (idade / género)
  * ════════════════════════════════════════════════════════════════════════ */
 
 private val ROW_H: Dp = 40.dp
 private val LABEL_W: Dp = 92.dp
 private val COL_W: Dp = 46.dp
 
 @Composable
 private fun EstatisticasContent(
     totalHomens: Int,
     totalMulheres: Int,
     totalAlunos: Int,
     idadesMap: Map<Int, Int>,
     idadesGeneroMap: Pair<Map<Int, Int>, Map<Int, Int>>,
     onExportPdf: () -> Unit
 ) {
     Column(Modifier.fillMaxSize()) {
         Row(
             modifier = Modifier
                 .fillMaxWidth()
                 .padding(horizontal = 16.dp, vertical = 12.dp),
             horizontalArrangement = Arrangement.spacedBy(10.dp)
         ) {
             MiniStatCard(Modifier.weight(1f), "HOMENS", totalHomens.toString(), MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
             MiniStatCard(Modifier.weight(1f), "MULHERES", totalMulheres.toString(), MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.errorContainer)
             MiniStatCard(Modifier.weight(1f), "TOTAL", totalAlunos.toString(), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
         }
 
         Surface(
             modifier = Modifier
                 .weight(1f)
                 .fillMaxWidth()
                 .padding(horizontal = 16.dp),
             shape = RoundedCornerShape(16.dp),
             tonalElevation = 1.dp,
             color = MaterialTheme.colorScheme.surface
         ) {
             val idadesComAlunos = remember(idadesMap) { idadesMap.entries.filter { it.value > 0 }.map { it.key }.sorted() }
             if (idadesComAlunos.isEmpty()) {
                 Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                     Text("Sem dados de idade ainda", color = MaterialTheme.colorScheme.onSurfaceVariant)
                 }
             } else {
                 TabelaIdadesModerna(idadesComAlunos, idadesGeneroMap, totalAlunos)
             }
         }
 
         Row(
             modifier = Modifier
                 .fillMaxWidth()
                 .padding(16.dp),
             horizontalArrangement = Arrangement.Center
         ) {
             ExtendedFloatingActionButton(
                 onClick = onExportPdf,
                 containerColor = MaterialTheme.colorScheme.primary,
                 contentColor   = MaterialTheme.colorScheme.onPrimary,
                 icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                 text = { Text("Baixar relatório completo") }
             )
         }
     }
 }
 
 @Composable
 private fun TabelaIdadesModerna(
     idades: List<Int>,
     idadesGeneroMap: Pair<Map<Int, Int>, Map<Int, Int>>,
     totalAlunos: Int
 ) {
     val (homens, mulheres) = idadesGeneroMap
     val vScroll = rememberScrollState()
     val hScroll = rememberScrollState()
     val primary = MaterialTheme.colorScheme.primary
     val onPrimary = MaterialTheme.colorScheme.onPrimary
     val surface = MaterialTheme.colorScheme.surface
     val onSurface = MaterialTheme.colorScheme.onSurface
     val border = MaterialTheme.colorScheme.outlineVariant
     val secondary = MaterialTheme.colorScheme.secondary
     val error = MaterialTheme.colorScheme.error
 
     Column(
         Modifier
             .verticalScroll(vScroll)
             .horizontalScroll(hScroll)
     ) {
         // Cabeçalho: idades
         Row {
             TabelaCelula("Idade", LABEL_W, ROW_H, primary, onPrimary, negrito = true)
             for (idade in idades) {
                 TabelaCelula(
                     if (idade <= 9) "0$idade" else "$idade",
                     COL_W * 2, ROW_H, primary, onPrimary, negrito = true
                 )
             }
         }
         // Sub-cabeçalho: H / M
         Row {
             TabelaCelula("Género", LABEL_W, ROW_H * 0.7f, primary.copy(alpha = 0.85f), onPrimary)
             for (idade in idades) {
                 TabelaCelula("H", COL_W, ROW_H * 0.7f, primary.copy(alpha = 0.85f), onPrimary, negrito = true)
                 TabelaCelula("M", COL_W, ROW_H * 0.7f, primary.copy(alpha = 0.85f), onPrimary, negrito = true)
             }
         }
         // Linha de dados
         Row {
             TabelaCelula("Alunos", LABEL_W, ROW_H, surface, onSurface, negrito = true)
             for (idade in idades) {
                 TabelaCelula((homens[idade] ?: 0).toString(), COL_W, ROW_H, surface, secondary)
                 TabelaCelula((mulheres[idade] ?: 0).toString(), COL_W, ROW_H, surface, error)
             }
         }
         // Total por idade
         Row {
             TabelaCelula("Total", LABEL_W, ROW_H, primary.copy(alpha = 0.9f), onPrimary, negrito = true)
             for (idade in idades) {
                 val soma = (homens[idade] ?: 0) + (mulheres[idade] ?: 0)
                 TabelaCelula(soma.toString(), COL_W * 2, ROW_H, primary.copy(alpha = 0.9f), onPrimary, negrito = true)
             }
         }
         // Total geral
         Row {
             TabelaCelula("Total Geral", LABEL_W, ROW_H, primary, onPrimary, negrito = true)
             TabelaCelula(totalAlunos.toString(), COL_W * idades.size * 2, ROW_H, primary, onPrimary, negrito = true)
         }
     }
 }
 
 @Composable
 private fun TabelaCelula(
     texto: String, largura: Dp, altura: Dp,
     bg: Color, corTexto: Color, negrito: Boolean = false
 ) {
     Box(
         modifier = Modifier
             .width(largura)
             .height(altura)
             .background(bg)
             .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
         contentAlignment = Alignment.Center
     ) {
         Text(
             texto,
             color = corTexto,
             fontSize = 12.sp,
             fontWeight = if (negrito) FontWeight.Bold else FontWeight.Normal,
             textAlign = TextAlign.Center,
             maxLines = 1
         )
     }
 }
 
 /* ════════════════════════════════════════════════════════════════════════
  *  TELA: ÓRFÃOS
  * ════════════════════════════════════════════════════════════════════════ */
 
 @Composable
 private fun OrfaosContent(
     orfaosHomens: List<Aluno>,
     orfaosMulheres: List<Aluno>,
     onExportPdf: () -> Unit
 ) {
     val total = orfaosHomens.size + orfaosMulheres.size
 
     Column(Modifier.fillMaxSize()) {
         Row(
             modifier = Modifier
                 .fillMaxWidth()
                 .padding(horizontal = 16.dp, vertical = 12.dp),
             horizontalArrangement = Arrangement.spacedBy(10.dp)
         ) {
             MiniStatCard(Modifier.weight(1f), "MASCULINO", orfaosHomens.size.toString(), MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
             MiniStatCard(Modifier.weight(1f), "FEMININO", orfaosMulheres.size.toString(), MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.errorContainer)
             MiniStatCard(Modifier.weight(1f), "TOTAL", total.toString(), MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer)
         }
 
         if (total == 0) {
             Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                 EmptyIconState(Icons.Default.FamilyRestroom, "Nenhum aluno órfão registado")
             }
         } else {
             LazyColumn(
                 modifier = Modifier.weight(1f).fillMaxWidth(),
                 contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                 verticalArrangement = Arrangement.spacedBy(8.dp)
             ) {
                 if (orfaosHomens.isNotEmpty()) {
                     item { SectionLabel("Masculino (${orfaosHomens.size})", MaterialTheme.colorScheme.secondary) }
                     items(orfaosHomens, key = { "H${it.id}" }) { aluno -> OrfaoRow(aluno) }
                 }
                 if (orfaosMulheres.isNotEmpty()) {
                     item { SectionLabel("Feminino (${orfaosMulheres.size})", MaterialTheme.colorScheme.error) }
                     items(orfaosMulheres, key = { "M${it.id}" }) { aluno -> OrfaoRow(aluno) }
                 }
                 item { Spacer(Modifier.height(80.dp)) }
             }
         }
 
         Row(
             modifier = Modifier
                 .fillMaxWidth()
                 .padding(16.dp),
             horizontalArrangement = Arrangement.Center
         ) {
             ExtendedFloatingActionButton(
                 onClick = onExportPdf,
                 containerColor = MaterialTheme.colorScheme.tertiary,
                 contentColor   = MaterialTheme.colorScheme.onTertiary,
                 icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                 text = { Text("Baixar relatório completo") }
             )
         }
     }
 }
 
 @Composable
 private fun SectionLabel(text: String, color: Color) {
     Text(
         text,
         color = color,
         fontWeight = FontWeight.Bold,
         fontSize = 13.sp,
         modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
     )
 }
 
 @Composable
 private fun OrfaoRow(aluno: Aluno) {
     Surface(
         shape = RoundedCornerShape(14.dp),
         color = MaterialTheme.colorScheme.surface,
         tonalElevation = 1.dp,
         modifier = Modifier.fillMaxWidth()
     ) {
         Row(
             Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
             verticalAlignment = Alignment.CenterVertically
         ) {
             Text("${aluno.numero}.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(28.dp))
             Column(Modifier.weight(1f)) {
                 Text(aluno.nome, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                 Text("${aluno.idade} anos", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
             }
             Badge(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                 Text(
                     aluno.tipoOrfao.ifEmpty { "N/E" },
                     color = MaterialTheme.colorScheme.onTertiaryContainer,
                     fontSize = 11.sp
                 )
             }
         }
     }
 }
 
 /* ════════════════════════════════════════════════════════════════════════
  *  TELA: DEFICIÊNCIA
  * ════════════════════════════════════════════════════════════════════════ */
 
 @Composable
 private fun DeficienciaContent(
     alunos: List<Aluno>,
     onExportPdf: () -> Unit
 ) {
     val porTipo = remember(alunos) { alunos.groupBy { it.tipoDeficiencia.ifEmpty { "Não especificado" } } }
 
     Column(Modifier.fillMaxSize()) {
         Row(
             modifier = Modifier
                 .fillMaxWidth()
                 .padding(horizontal = 16.dp, vertical = 12.dp)
         ) {
             MiniStatCard(
                 modifier = Modifier.fillMaxWidth(),
                 label = "TOTAL COM NECESSIDADES ESPECIAIS",
                 value = alunos.size.toString(),
                 color = MaterialTheme.colorScheme.secondary,
                 container = MaterialTheme.colorScheme.secondaryContainer
             )
         }
 
         if (alunos.isEmpty()) {
             Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                 EmptyIconState(Icons.Default.AccessibilityNew, "Nenhum aluno com deficiência registado")
             }
         } else {
             LazyColumn(
                 modifier = Modifier.weight(1f).fillMaxWidth(),
                 contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                 verticalArrangement = Arrangement.spacedBy(8.dp)
             ) {
                 porTipo.forEach { (tipo, lista) ->
                     item { SectionLabel("$tipo (${lista.size})", MaterialTheme.colorScheme.secondary) }
                     items(lista, key = { it.id }) { aluno -> DeficienciaRow(aluno) }
                 }
                 item { Spacer(Modifier.height(80.dp)) }
             }
         }
 
         Row(
             modifier = Modifier
                 .fillMaxWidth()
                 .padding(16.dp),
             horizontalArrangement = Arrangement.Center
         ) {
             ExtendedFloatingActionButton(
                 onClick = onExportPdf,
                 containerColor = MaterialTheme.colorScheme.secondary,
                 contentColor   = MaterialTheme.colorScheme.onSecondary,
                 icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                 text = { Text("Baixar relatório completo") }
             )
         }
     }
 }
 
 @Composable
 private fun DeficienciaRow(aluno: Aluno) {
     Surface(
         shape = RoundedCornerShape(14.dp),
         color = MaterialTheme.colorScheme.surface,
         tonalElevation = 1.dp,
         modifier = Modifier.fillMaxWidth()
     ) {
         Row(
             Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
             verticalAlignment = Alignment.CenterVertically
         ) {
             Text("${aluno.numero}.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(28.dp))
             Column(Modifier.weight(1f)) {
                 Text(aluno.nome, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                 Text(
                     "${aluno.idade} anos · ${if (aluno.genero == "H") "Masculino" else "Feminino"}",
                     fontSize = 12.sp,
                     color = MaterialTheme.colorScheme.onSurfaceVariant
                 )
             }
         }
     }
 }
 
 @Composable
 private fun EmptyIconState(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
     Column(horizontalAlignment = Alignment.CenterHorizontally) {
         Icon(icon, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.outline)
         Spacer(Modifier.height(10.dp))
         Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, textAlign = TextAlign.Center)
     }
 }
 
 /* ════════════════════════════════════════════════════════════════════════
  *  DIÁLOGO: ADICIONAR / EDITAR ALUNO
  * ════════════════════════════════════════════════════════════════════════ */
 
 @Composable
 private fun AlunoFormDialog(
     title: String,
     initial: Aluno?,
     onDismiss: () -> Unit,
     onConfirm: (nome: String, genero: String, idade: Int, temDef: Boolean, tipoDef: String, ehOrfao: Boolean, tipoOrfao: String) -> Unit
 ) {
     var nome by remember { mutableStateOf(initial?.nome ?: "") }
     var genero by remember { mutableStateOf(initial?.genero ?: "H") }
     var idadeText by remember { mutableStateOf(initial?.idade?.toString() ?: "") }
     var temDeficiencia by remember { mutableStateOf(initial?.temDeficiencia ?: false) }
     var tipoDeficiencia by remember { mutableStateOf(initial?.tipoDeficiencia ?: "") }
     var ehOrfao by remember { mutableStateOf(initial?.ehOrfao ?: false) }
     var tipoOrfao by remember { mutableStateOf(initial?.tipoOrfao ?: "") }
 
     AlertDialog(
         onDismissRequest = onDismiss,
         title = { Text(title, fontWeight = FontWeight.Bold) },
         text = {
             Column(
                 Modifier
                     .fillMaxWidth()
                     .verticalScroll(rememberScrollState()),
                 verticalArrangement = Arrangement.spacedBy(12.dp)
             ) {
                 OutlinedTextField(
                     value = nome,
                     onValueChange = { nome = it },
                     label = { Text("Nome") },
                     singleLine = true,
                     modifier = Modifier.fillMaxWidth()
                 )
                 OutlinedTextField(
                     value = idadeText,
                     onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) idadeText = it },
                     label = { Text("Idade") },
                     singleLine = true,
                     keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                     modifier = Modifier.fillMaxWidth()
                 )
 
                 Text("Género", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                 Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                     GenderPill("Masculino", genero == "H") { genero = "H" }
                     GenderPill("Feminino", genero == "M") { genero = "M" }
                 }
 
                 ToggleRow("Órfão(ã)", ehOrfao) { ehOrfao = it }
                 AnimatedVisibility(visible = ehOrfao) {
                     OutlinedTextField(
                         value = tipoOrfao,
                         onValueChange = { tipoOrfao = it },
                         label = { Text("Órfão de (Pai / Mãe / Ambos)") },
                         singleLine = true,
                         modifier = Modifier.fillMaxWidth()
                     )
                 }
 
                 ToggleRow("Tem deficiência", temDeficiencia) { temDeficiencia = it }
                 AnimatedVisibility(visible = temDeficiencia) {
                     OutlinedTextField(
                         value = tipoDeficiencia,
                         onValueChange = { tipoDeficiencia = it },
                         label = { Text("Tipo de deficiência") },
                         singleLine = true,
                         modifier = Modifier.fillMaxWidth()
                     )
                 }
             }
         },
         confirmButton = {
             TextButton(
                 enabled = nome.isNotBlank() && idadeText.isNotBlank(),
                 onClick = {
                     onConfirm(
                         nome.trim(), genero, idadeText.toIntOrNull() ?: 0,
                         temDeficiencia, tipoDeficiencia.trim(),
                         ehOrfao, tipoOrfao.trim()
                     )
                 }
             ) { Text("Guardar") }
         },
         dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
     )
 }
 
 @Composable
 private fun GenderPill(label: String, selected: Boolean, onClick: () -> Unit) {
     val bg by animateColorAsState(
         if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
         tween(200), label = "genderPillBg"
     )
     val fg by animateColorAsState(
         if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
         tween(200), label = "genderPillFg"
     )
     Surface(
         shape = RoundedCornerShape(50),
         color = bg,
         modifier = Modifier.clickable { onClick() }
     ) {
         Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
             if (selected) {
                 Icon(Icons.Default.Check, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                 Spacer(Modifier.width(4.dp))
             }
             Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
         }
     }
 }
 
 @Composable
 private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
     Row(
         Modifier
             .fillMaxWidth()
             .clickable { onChange(!checked) },
         verticalAlignment = Alignment.CenterVertically,
         horizontalArrangement = Arrangement.SpaceBetween
     ) {
         Text(label, fontSize = 14.sp)
         Switch(checked = checked, onCheckedChange = onChange)
     }
 }
 
 /* ════════════════════════════════════════════════════════════════════════
  *  GERAÇÃO DE PDF — LISTA (com filtro por género)
  * ════════════════════════════════════════════════════════════════════════ */
 
 private fun exportarListaPdf(
     context: android.content.Context,
     uri: Uri,
     alunos: List<Aluno>,
     nomeClasse: String,
     nomeTurma: String,
     filtro: FiltroExportacao
 ) {
     try {
         val filtrados = when (filtro) {
             FiltroExportacao.TODOS      -> alunos
             FiltroExportacao.MASCULINO  -> alunos.filter { it.genero == "H" }
             FiltroExportacao.FEMININO   -> alunos.filter { it.genero != "H" }
         }
         val document = Document(PageSize.A4, 36f, 36f, 40f, 36f)
         val out = context.contentResolver.openOutputStream(uri) ?: return
         PdfWriter.getInstance(document, out)
         document.open()
 
         val primary = BaseColor(0x8E, 0x4D, 0x31)
         val gray    = BaseColor(245, 245, 245)
         val border  = BaseColor(200, 200, 200)
 
         val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, primary)
         val fSub    = FontFactory.getFont(FontFactory.HELVETICA, 10f, BaseColor.DARK_GRAY)
         val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, BaseColor.WHITE)
         val fCell   = FontFactory.getFont(FontFactory.HELVETICA, 9f, BaseColor.BLACK)
 
         document.add(Paragraph("Lista de Alunos", fTitulo).apply { spacingAfter = 3f })
         document.add(Paragraph("$nomeClasse — $nomeTurma", fSub).apply { spacingAfter = 12f })
 
         val table = PdfPTable(4).apply {
             widthPercentage = 100f
             setWidths(floatArrayOf(0.6f, 3f, 0.8f, 0.8f))
         }
         listOf("Nº", "Nome", "Idade", "Género").forEach {
             table.addCell(PdfPCell(Phrase(it, fHeader)).apply {
                 backgroundColor = primary; horizontalAlignment = Element.ALIGN_CENTER
                 verticalAlignment = Element.ALIGN_MIDDLE; setPadding(6f)
             })
         }
         filtrados.forEachIndexed { i, aluno ->
             val bg = if (i % 2 == 0) BaseColor.WHITE else gray
             listOf(
                 (i + 1).toString(), aluno.nome, aluno.idade.toString(),
                 if (aluno.genero == "H") "M" else "F"
             ).forEach { text ->
                 table.addCell(PdfPCell(Phrase(text, fCell)).apply {
                     backgroundColor = bg; borderColor = border
                     horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                     setPadding(5f)
                 })
             }
         }
         document.add(table)
         document.close()
         out.close()
     } catch (e: Exception) {
         e.printStackTrace()
     }
 }
 
 /* ════════════════════════════════════════════════════════════════════════
  *  GERAÇÃO DE PDF — RELATÓRIO ÚNICO COMPLETO
  *  (Estatísticas + Órfãos + Deficiência, tudo num único documento/página
  *  lógica contínua, moderno, tabela fiel aos dados)
  * ════════════════════════════════════════════════════════════════════════ */
 
 private fun exportarRelatorioCompletoPdf(
     context: android.content.Context,
     uri: Uri,
     nomeClasse: String,
     nomeTurma: String,
     totalHomens: Int,
     totalMulheres: Int,
     totalAlunos: Int,
     idadesMap: Map<Int, Int>,
     idadesGeneroMap: Pair<Map<Int, Int>, Map<Int, Int>>,
     orfaosHomens: List<Aluno>,
     orfaosMulheres: List<Aluno>,
     comDeficiencia: List<Aluno>
 ) {
     try {
         val document = Document(PageSize.A4.rotate(), 32f, 32f, 36f, 32f)
         val out = context.contentResolver.openOutputStream(uri) ?: return
         PdfWriter.getInstance(document, out)
 
         val primary   = BaseColor(0x8E, 0x4D, 0x31)  // terracota
         val secondary = BaseColor(0x33, 0x69, 0x40)  // verde
         val tertiary  = BaseColor(0x78, 0x5A, 0x0B)  // dourado
         val gray      = BaseColor(246, 240, 236)
         val border    = BaseColor(210, 195, 185)
         val white     = BaseColor.WHITE
         val black     = BaseColor.BLACK
 
         val fTitulo   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18f, primary)
         val fData     = FontFactory.getFont(FontFactory.HELVETICA, 9f, BaseColor.GRAY)
         val fSecao    = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13f, white)
         val fHeader   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, white)
         val fCell     = FontFactory.getFont(FontFactory.HELVETICA, 8f, black)
 
         fun darken(c: BaseColor, factor: Float = 0.75f): BaseColor = BaseColor(
             (c.red   * factor).toInt().coerceIn(0, 255),
             (c.green * factor).toInt().coerceIn(0, 255),
             (c.blue  * factor).toInt().coerceIn(0, 255)
         )
 
         fun cellHeader(text: String, bg: BaseColor, colspan: Int = 1, rowspan: Int = 1) =
             PdfPCell(Phrase(text, fHeader)).apply {
                 backgroundColor = bg; horizontalAlignment = Element.ALIGN_CENTER
                 verticalAlignment = Element.ALIGN_MIDDLE; setPadding(5f)
                 if (colspan > 1) this.colspan = colspan
                 if (rowspan > 1) this.rowspan = rowspan
             }
         fun cellData(text: String, bg: BaseColor = white, bold: Boolean = false, colspan: Int = 1) =
             PdfPCell(Phrase(text, if (bold) FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, black) else fCell)).apply {
                 backgroundColor = bg; borderColor = border
                 horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                 setPadding(5f)
                 if (colspan > 1) this.colspan = colspan
             }
         fun sectionHeader(document: Document, title: String, color: BaseColor) {
             val t = PdfPTable(1).apply { widthPercentage = 100f; spacingBefore = 16f; spacingAfter = 8f }
             t.addCell(PdfPCell(Phrase(title, fSecao)).apply {
                 backgroundColor = color; border = Rectangle.NO_BORDER
                 paddingLeft = 10f; paddingTop = 7f; paddingBottom = 7f
             })
             document.add(t)
         }
 
         document.open()
 
         // ── Cabeçalho geral ─────────────────────────────────────────────
         document.add(Paragraph("Relatório Completo da Turma", fTitulo).apply { spacingAfter = 3f })
         document.add(Paragraph(
             "$nomeClasse — $nomeTurma   •   Gerado em ${SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt")).format(Date())}",
             fData
         ).apply { spacingAfter = 4f })
         document.add(Chunk(LineSeparator(0.75f, 100f, primary, Element.ALIGN_CENTER, -2f)))
 
         // ── Resumo geral ─────────────────────────────────────────────────
         val resumo = PdfPTable(4).apply { widthPercentage = 100f; spacingBefore = 12f; spacingAfter = 4f }
         listOf("Homens" to totalHomens, "Mulheres" to totalMulheres, "Total de Alunos" to totalAlunos, "Com Necessidades Especiais" to comDeficiencia.size)
             .forEach { (label, value) ->
                 resumo.addCell(PdfPCell().apply {
                     border = Rectangle.NO_BORDER
                     backgroundColor = gray
                     setPadding(8f)
                     addElement(Paragraph(value.toString(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15f, primary)).apply { alignment = Element.ALIGN_CENTER })
                     addElement(Paragraph(label, FontFactory.getFont(FontFactory.HELVETICA, 8f, BaseColor.DARK_GRAY)).apply { alignment = Element.ALIGN_CENTER })
                 })
             }
         document.add(resumo)
 
         // ── Secção 1: Estatísticas por idade/género ─────────────────────
         sectionHeader(document, "1. Estatísticas por Idade e Género", primary)
         val idadesComAlunos = idadesMap.entries.filter { it.value > 0 }.map { it.key }.sorted()
         if (idadesComAlunos.isEmpty()) {
             document.add(Paragraph("Sem dados de idade registados.", fData))
         } else {
             val (homens, mulheres) = idadesGeneroMap
             val numIdades  = idadesComAlunos.size
             val numColunas = 1 + numIdades * 2 + 3
             val tbl = PdfPTable(numColunas).apply { widthPercentage = 100f }
             val widths = FloatArray(numColunas)
             widths[0] = 1.6f
             for (i in 1..(numIdades * 2)) widths[i] = 0.75f
             widths[numColunas - 3] = 0.95f; widths[numColunas - 2] = 0.95f; widths[numColunas - 1] = 1.05f
             tbl.setWidths(widths)
 
             tbl.addCell(cellHeader("CLASSE", primary, rowspan = 2))
             tbl.addCell(cellHeader("IDADE DOS ALUNOS EM ANOS", primary, colspan = numIdades * 2))
             tbl.addCell(cellHeader("TOTAL", primary, colspan = 3))
             for (idade in idadesComAlunos) tbl.addCell(cellHeader(if (idade <= 9) "0$idade" else "$idade", darken(primary), colspan = 2))
             tbl.addCell(cellHeader("H", darken(primary))); tbl.addCell(cellHeader("M", darken(primary))); tbl.addCell(cellHeader("HM", darken(primary)))
 
             tbl.addCell(cellData("ALUNOS", gray, bold = true))
             var somaH = 0; var somaM = 0
             for (idade in idadesComAlunos) {
                 val h = homens[idade] ?: 0; val m = mulheres[idade] ?: 0
                 somaH += h; somaM += m
                 tbl.addCell(cellData(h.toString()))
                 tbl.addCell(cellData(m.toString()))
             }
             tbl.addCell(cellData(somaH.toString(), gray, bold = true))
             tbl.addCell(cellData(somaM.toString(), gray, bold = true))
             tbl.addCell(cellData((somaH + somaM).toString(), gray, bold = true))
             document.add(tbl)
         }
 
         // ── Secção 2: Órfãos ──────────────────────────────────────────────
         sectionHeader(document, "2. Alunos Órfãos", secondary)
         val totalOrfaos = orfaosHomens.size + orfaosMulheres.size
         if (totalOrfaos == 0) {
             document.add(Paragraph("Nenhum aluno órfão registado.", fData))
         } else {
             val orfaosPai   = orfaosHomens.count { it.tipoOrfao == "Pai" } to orfaosMulheres.count { it.tipoOrfao == "Pai" }
             val orfaosMae   = orfaosHomens.count { it.tipoOrfao == "Mãe" } to orfaosMulheres.count { it.tipoOrfao == "Mãe" }
             val orfaosAmbos = orfaosHomens.count { it.tipoOrfao == "Ambos" } to orfaosMulheres.count { it.tipoOrfao == "Ambos" }
 
             val resumoOrfaos = PdfPTable(13).apply { widthPercentage = 100f; spacingAfter = 10f }
             resumoOrfaos.addCell(cellHeader("Turma", secondary, rowspan = 2))
             resumoOrfaos.addCell(cellHeader("Só de Pai", secondary, colspan = 3))
             resumoOrfaos.addCell(cellHeader("Só de Mãe", secondary, colspan = 3))
             resumoOrfaos.addCell(cellHeader("De Ambos", secondary, colspan = 3))
             resumoOrfaos.addCell(cellHeader("Total", secondary, colspan = 3))
             repeat(4) {
                 resumoOrfaos.addCell(cellHeader("H", darken(secondary)))
                 resumoOrfaos.addCell(cellHeader("M", darken(secondary)))
                 resumoOrfaos.addCell(cellHeader("HM", darken(secondary)))
             }
             resumoOrfaos.addCell(cellData(nomeClasse, gray, bold = true))
             resumoOrfaos.addCell(cellData(orfaosPai.first.toString()))
             resumoOrfaos.addCell(cellData(orfaosPai.second.toString()))
             resumoOrfaos.addCell(cellData((orfaosPai.first + orfaosPai.second).toString(), bold = true))
             resumoOrfaos.addCell(cellData(orfaosMae.first.toString()))
             resumoOrfaos.addCell(cellData(orfaosMae.second.toString()))
             resumoOrfaos.addCell(cellData((orfaosMae.first + orfaosMae.second).toString(), bold = true))
             resumoOrfaos.addCell(cellData(orfaosAmbos.first.toString()))
             resumoOrfaos.addCell(cellData(orfaosAmbos.second.toString()))
             resumoOrfaos.addCell(cellData((orfaosAmbos.first + orfaosAmbos.second).toString(), bold = true))
             val totalH = orfaosPai.first + orfaosMae.first + orfaosAmbos.first
             val totalM = orfaosPai.second + orfaosMae.second + orfaosAmbos.second
             resumoOrfaos.addCell(cellData(totalH.toString(), gray, bold = true))
             resumoOrfaos.addCell(cellData(totalM.toString(), gray, bold = true))
             resumoOrfaos.addCell(cellData((totalH + totalM).toString(), gray, bold = true))
             document.add(resumoOrfaos)
 
             fun tabelaDetalhada(alunos: List<Aluno>, titulo: String) {
                 if (alunos.isEmpty()) return
                 document.add(Paragraph(titulo, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, black)).apply { spacingBefore = 4f; spacingAfter = 4f })
                 val t = PdfPTable(4).apply { widthPercentage = 100f; setWidths(floatArrayOf(0.5f, 3f, 0.8f, 1.4f)); spacingAfter = 8f }
                 listOf("Nº", "Nome", "Idade", "Tipo").forEach { t.addCell(cellHeader(it, secondary)) }
                 alunos.forEach { a ->
                     t.addCell(cellData(a.numero.toString()))
                     t.addCell(cellData(a.nome))
                     t.addCell(cellData(a.idade.toString()))
                     t.addCell(cellData(a.tipoOrfao.ifEmpty { "Não especificado" }))
                 }
                 document.add(t)
             }
             tabelaDetalhada(orfaosHomens, "Masculinos (${orfaosHomens.size})")
             tabelaDetalhada(orfaosMulheres, "Femininos (${orfaosMulheres.size})")
         }
 
         // ── Secção 3: Deficiência ─────────────────────────────────────────
         sectionHeader(document, "3. Necessidades Educativas Especiais", tertiary)
         if (comDeficiencia.isEmpty()) {
             document.add(Paragraph("Nenhum aluno com deficiência registado.", fData))
         } else {
             val t = PdfPTable(5).apply {
                 widthPercentage = 100f
                 setWidths(floatArrayOf(0.5f, 3f, 0.7f, 1f, 2f))
                 spacingAfter = 10f
             }
             listOf("Nº", "Nome", "Idade", "Género", "Tipo de Deficiência").forEach { t.addCell(cellHeader(it, tertiary)) }
             comDeficiencia.forEach { a ->
                 t.addCell(cellData(a.numero.toString()))
                 t.addCell(cellData(a.nome))
                 t.addCell(cellData(a.idade.toString()))
                 t.addCell(cellData(if (a.genero == "H") "Masculino" else "Feminino"))
                 t.addCell(cellData(a.tipoDeficiencia.ifEmpty { "Não especificado" }))
             }
             document.add(t)
 
             document.add(Paragraph("Distribuição por tipo", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, black)).apply { spacingBefore = 6f; spacingAfter = 4f })
             val porTipo = comDeficiencia.groupBy { it.tipoDeficiencia.ifEmpty { "Não especificado" } }
             val tTipo = PdfPTable(2).apply { widthPercentage = 60f; spacingAfter = 8f }
             tTipo.addCell(cellHeader("Tipo", tertiary))
             tTipo.addCell(cellHeader("Quantidade", tertiary))
             porTipo.forEach { (tipo, lista) ->
                 tTipo.addCell(cellData(tipo))
                 tTipo.addCell(cellData(lista.size.toString(), bold = true))
             }
             document.add(tTipo)
         }
 
         // ── Rodapé ──────────────────────────────────────────────────────
         document.add(Chunk(LineSeparator(0.5f, 100f, border, Element.ALIGN_CENTER, -2f)))
         document.add(Paragraph("Pautaa  •  Relatório gerado automaticamente", FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 7f, BaseColor.GRAY)).apply {
             alignment = Element.ALIGN_CENTER; spacingBefore = 4f
         })
 
         document.close()
         out.close()
     } catch (e: Exception) {
         e.printStackTrace()
     }
 }


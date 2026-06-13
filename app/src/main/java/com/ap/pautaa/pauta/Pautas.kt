package com.ap.pautaa.pauta

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.EscolaHelper
import com.ap.pautaa.MTData
import com.ap.pautaa.MTHelper
import com.ap.pautaa.R
import com.ap.pautaa.configuracoes.BaseActivity
import com.ap.pautaa.main.TopProfessoresLoader
import com.ap.pautaa.repositorio.NotaRepository
import com.ap.pautaa.repositorio.TodosProfessoresActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Pautas : BaseActivity() {

    private lateinit var btnGerarPdf: LinearLayout
    private lateinit var pautaexame1: LinearLayout
    private lateinit var pautaexam: LinearLayout
    private lateinit var embraco: LinearLayout

    private lateinit var alunoHelper: AlunoHelper
    private lateinit var disciplinaHelper: DisciplinaHelper
    private lateinit var mtHelper: MTHelper
    private lateinit var notaRepository: NotaRepository
    private var turmaId: Long = -1
    private var nomeTurma: String = ""
    private var classeNumer: String = ""
    private lateinit var escolaHelper: EscolaHelper
    private lateinit var containerTopProfessores: LinearLayout
    private lateinit var imgAvatar1: android.widget.ImageView
    private lateinit var imgAvatar2: android.widget.ImageView
    private lateinit var imgAvatar3: android.widget.ImageView
    private lateinit var txtTotalProfessores: android.widget.TextView
    private lateinit var topProfessoresLoader: TopProfessoresLoader
    var nomeEscola: String = ""

    private lateinit var toolbarTitle: TextView
    private lateinit var btnBaixarPdf: ImageButton
    private lateinit var btnResetarActivity: ImageButton
    private lateinit var toolbarDivider: View

    // ==================== GERADORES PDF (outros) ====================
    private lateinit var a4PdfGenerator: A4PdfGenerator
    private lateinit var pautaFrequenciaPdfGenerator: PautaFrequenciaPdfGenerator
    private lateinit var pautaExamesPdfGenerator: PautaExamesPdfGenerator
    private lateinit var boletimPdfGenerator: BoletimPdfGenerator
    private lateinit var pautaBrancoPdfGenerator: PautaBrancoPdfGenerator

    // ==================== GERADORES BILHETINHO (9 independentes) ====================
    private lateinit var bilhetinho1: BilhetinhoPdfGenerator  // Resultados     → Estilo1 Verde
    private lateinit var bilhetinho2: BilhetinhoPdfGenerator  // Aprovados      → Estilo2 Cinza
    private lateinit var bilhetinho3: BilhetinhoPdfGenerator  // Reprovados     → Estilo3 Fita
    private lateinit var bilhetinho4: BilhetinhoPdfGenerator  // Exame          → Estilo4 Azul
    private lateinit var bilhetinho5: BilhetinhoPdfGenerator  // Notas Parciais → Estilo5 Etiqueta
    private lateinit var bilhetinho6: BilhetinhoPdfGenerator  // Frequência     → Estilo6 Bege
    private lateinit var bilhetinho7: BilhetinhoPdfGenerator  // Final de Ano   → Estilo7 Roxo
    private lateinit var bilhetinho8: BilhetinhoPdfGenerator  // Média          → Estilo8 Laranja
    private lateinit var bilhetinho9: BilhetinhoPdfGenerator  // Personalizado  → Estilo9 Escuro

    // ==================== LAUNCHERS SAF — outros ====================
    private val brancosPdf = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { gerarPdfBrancoNoUri(it) } }

    private val pauta = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { pautaFrequenciaPdfGenerator.gerarNoUri(it) } }

    private val gerarPautaExamesLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { pautaExamesPdfGenerator.gerarNoUri(it) } }

    private val A3 = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { a4PdfGenerator.gerarNoUri(it) } }

    private val gerarBoletimLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? -> uri?.let { boletimPdfGenerator.gerarNoUri(it) } }

    // ==================== LAUNCHERS SAF — 9 bilhetinhos ====================
    private val launcher1 = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { bilhetinho1.gerarNoUri(it) } }

    private val launcher2 = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { bilhetinho2.gerarNoUri(it) } }

    private val launcher3 = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { bilhetinho3.gerarNoUri(it) } }

    private val launcher4 = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { bilhetinho4.gerarNoUri(it) } }

    private val launcher5 = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { bilhetinho5.gerarNoUri(it) } }

    private val launcher6 = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { bilhetinho6.gerarNoUri(it) } }

    private val launcher7 = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { bilhetinho7.gerarNoUri(it) } }

    private val launcher8 = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { bilhetinho8.gerarNoUri(it) } }

    private val launcher9 = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { bilhetinho9.gerarNoUri(it) } }

    // ==================== LIFECYCLE ====================
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        setContentView(R.layout.activity_pautas)

        alunoHelper      = AlunoHelper(this)
        disciplinaHelper = DisciplinaHelper(this)
        mtHelper         = MTHelper(this)
        notaRepository   = NotaRepository(this)

        turmaId      = intent.getLongExtra("TURMA_ID", -1)
        nomeTurma    = intent.getStringExtra("TURMA_NOME") ?: "Turma"
        classeNumer  = intent.getStringExtra("TURMA_CLASSE") ?: "Turma"
        escolaHelper = EscolaHelper(this)
        nomeEscola   = escolaHelper.getNomeEscola() ?: "ESCOLA PRIMÁRIA COMPLETA"

        // Inicializar outros geradores
        a4PdfGenerator = A4PdfGenerator(
            activity         = this,
            lifecycleScope   = lifecycleScope,
            turmaId          = turmaId,
            nomeTurma        = nomeTurma,
            classeNumer      = classeNumer,
            nomeEscola       = nomeEscola,
            alunoHelper      = alunoHelper,
            disciplinaHelper = disciplinaHelper,
            mtHelper         = mtHelper,
            notaRepository   = notaRepository,
            onLaunchA3       = { fileName -> A3.launch(fileName) }
        )

        pautaFrequenciaPdfGenerator = PautaFrequenciaPdfGenerator(
            activity         = this,
            lifecycleScope   = lifecycleScope,
            turmaId          = turmaId,
            nomeTurma        = nomeTurma,
            nomeEscola       = nomeEscola,
            alunoHelper      = alunoHelper,
            disciplinaHelper = disciplinaHelper,
            mtHelper         = mtHelper,
            notaRepository   = notaRepository,
            onLaunchPauta    = { fileName -> pauta.launch(fileName) }
        )

        pautaExamesPdfGenerator = PautaExamesPdfGenerator(
            activity              = this,
            lifecycleScope        = lifecycleScope,
            turmaId               = turmaId,
            nomeTurma             = nomeTurma,
            classeNumer           = classeNumer,
            nomeEscola            = nomeEscola,
            alunoHelper           = alunoHelper,
            disciplinaHelper      = disciplinaHelper,
            mtHelper              = mtHelper,
            notaRepository        = notaRepository,
            onLaunchPautaExames   = { fileName -> gerarPautaExamesLauncher.launch(fileName) }
        )

        boletimPdfGenerator = BoletimPdfGenerator(
            activity         = this,
            lifecycleScope   = lifecycleScope,
            turmaId          = turmaId,
            classeNumer      = classeNumer,
            nomeEscola       = nomeEscola,
            alunoHelper      = alunoHelper,
            disciplinaHelper = disciplinaHelper,
            mtHelper         = mtHelper,
            notaRepository   = notaRepository,
            onLaunchBoletim  = { fileName -> gerarBoletimLauncher.launch(fileName) }
        )

        pautaBrancoPdfGenerator = PautaBrancoPdfGenerator(
            activity        = this,
            nomeEscola      = nomeEscola,
            onLaunchBranco  = { fileName -> brancosPdf.launch(fileName) }
        )

        // Inicializar os 9 bilhetinhos
        inicializarBilhetinhos()

        setupToolbarExtras()
        setupBackStackListener()
        setupButtons()
        setupBilhetinhos()
        initViews()
        setupTopProfessores()


        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightMode()


    }
    private fun isLightMode(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uiMode = resources.configuration.uiMode
            (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) !=
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
        } else {
            true
        }
    }
    // ==================== BILHETINHOS — inicialização ====================

    private fun inicializarBilhetinhos() {
        fun criar(
            estilo: BilhetinhoPdfGenerator.TipoEstilo,
            launcher: (String) -> Unit
        ) = BilhetinhoPdfGenerator(
            activity         = this,
            lifecycleScope   = lifecycleScope,
            turmaId          = turmaId,
            nomeTurma        = nomeTurma,
            classeNumer      = classeNumer,
            alunoHelper      = alunoHelper,
            disciplinaHelper = disciplinaHelper,
            mtHelper         = mtHelper,
            onLaunchCreatePdf = launcher,
            estiloFixo       = estilo
        )

        bilhetinho1 = criar(BilhetinhoPdfGenerator.TipoEstilo.ESTILO1_VERDE)    { launcher1.launch(it) }
        bilhetinho2 = criar(BilhetinhoPdfGenerator.TipoEstilo.ESTILO2_CINZA)    { launcher2.launch(it) }
        bilhetinho3 = criar(BilhetinhoPdfGenerator.TipoEstilo.ESTILO3_FITA)     { launcher3.launch(it) }
        bilhetinho4 = criar(BilhetinhoPdfGenerator.TipoEstilo.ESTILO4_AZUL)     { launcher4.launch(it) }
        bilhetinho5 = criar(BilhetinhoPdfGenerator.TipoEstilo.ESTILO5_ETIQUETA) { launcher5.launch(it) }
        bilhetinho6 = criar(BilhetinhoPdfGenerator.TipoEstilo.ESTILO6_BEGE)     { launcher6.launch(it) }
        bilhetinho7 = criar(BilhetinhoPdfGenerator.TipoEstilo.ESTILO7_ROXO)     { launcher7.launch(it) }
        bilhetinho8 = criar(BilhetinhoPdfGenerator.TipoEstilo.ESTILO8_LARANJA)  { launcher8.launch(it) }
        bilhetinho9 = criar(BilhetinhoPdfGenerator.TipoEstilo.ESTILO9_ESCURO)   { launcher9.launch(it) }
    }

    // ==================== BILHETINHOS — botões ====================

    private fun setupBilhetinhos() {
        val ids = listOf(
            R.id.bilhetinho_resultados,
            R.id.bilhetinho_aprovados,
            R.id.bilhetinho_reprovados,
            R.id.bilhetinho_exame,
            R.id.bilhetinho_notas_parciais,
            R.id.bilhetinho_frequencia,
            R.id.bilhetinho_final_ano,
            R.id.bilhetinho_media,
            R.id.bilhetinho_personalizado
        )
        val geradores = listOf(
            bilhetinho1, bilhetinho2, bilhetinho3,
            bilhetinho4, bilhetinho5, bilhetinho6,
            bilhetinho7, bilhetinho8, bilhetinho9
        )
        ids.zip(geradores).forEach { (id, gerador) ->
            findViewById<LinearLayout>(id).setOnClickListener {
                if (turmaId != -1L) {
                    gerador.iniciar()
                } else {
                    Toast.makeText(
                        this,
                        getString(R.string.erro_id_da_turma_nao_encontrado),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    // ==================== TOOLBAR EXTRAS ====================

    private fun setupToolbarExtras() {
        toolbarTitle       = findViewById(R.id.toolbar_title)
        btnBaixarPdf       = findViewById(R.id.btn_baixar_pdf)
        btnResetarActivity = findViewById(R.id.btn_resetar_activity)
        toolbarDivider     = findViewById(R.id.toolbar_divider)
        mostrarBotoesEditor(false)
    }

    private fun setupBackStackListener() {
        supportFragmentManager.addOnBackStackChangedListener {
            val editorAtivo = supportFragmentManager
                .findFragmentByTag("PAUTA_EDITOR")?.isVisible == true
            mostrarBotoesEditor(editorAtivo)
            toolbarTitle.text = if (editorAtivo) "Criando pauta" else getString(R.string.pauta)
        }
    }

    private fun mostrarBotoesEditor(visivel: Boolean) {
        val vis = if (visivel) View.VISIBLE else View.GONE
        toolbarDivider.visibility     = vis
        btnBaixarPdf.visibility       = vis
        btnResetarActivity.visibility = vis
    }

    // ==================== BOTÕES PRINCIPAIS ====================

    private fun setupButtons() {
        btnGerarPdf = findViewById(R.id.btnGerarPdf)
        btnGerarPdf.setOnClickListener {
            if (turmaId != -1L) a4PdfGenerator.iniciar()
            else Toast.makeText(this, getString(R.string.erro_id_da_turma_nao_encontrado), Toast.LENGTH_SHORT).show()
        }

        pautaexame1 = findViewById(R.id.pautaexame)
        pautaexame1.setOnClickListener {
            if (turmaId != -1L) pautaFrequenciaPdfGenerator.iniciar()
            else Toast.makeText(this, getString(R.string.erro_id_da_turma_nao_encontrado), Toast.LENGTH_SHORT).show()
        }

        pautaexam = findViewById(R.id.pautaexame1)
        pautaexam.setOnClickListener {
            if (turmaId != -1L) pautaExamesPdfGenerator.iniciarDialogo()
            else Toast.makeText(this, getString(R.string.erro_id_da_turma_nao_encontrado), Toast.LENGTH_SHORT).show()
        }

        embraco = findViewById(R.id.embraco)
        embraco.setOnClickListener { abrirPautaEditor() }

        val boletinLayout = findViewById<LinearLayout>(R.id.Boletin)
        boletinLayout.setOnClickListener {
            if (turmaId != -1L) boletimPdfGenerator.iniciar()
            else Toast.makeText(this, getString(R.string.erro_id_da_turma_nao_encontrado), Toast.LENGTH_SHORT).show()
        }
    }

    // ==================== PAUTA EDITOR FRAGMENT ====================

    private fun abrirPautaEditor() {
        val fragmentContainer = findViewById<FrameLayout>(R.id.fragment_container)
        val scrollView        = findViewById<ScrollView>(R.id.scroll_view_main)

        scrollView.visibility        = View.GONE
        fragmentContainer.visibility = View.VISIBLE

        val fragment = PautaEditorFragment.newInstance(nomeEscola)
        fragment.onGerarPdf = { dados, fileName ->
            pautaBrancoPdfGenerator.dadosTemporarios = dados
            brancosPdf.launch(fileName)
        }

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment, "PAUTA_EDITOR")
            .addToBackStack(null)
            .commit()

        toolbarTitle.text = "Editar pauta em branco"
        mostrarBotoesEditor(true)

        btnBaixarPdf.setOnClickListener {
            (supportFragmentManager.findFragmentByTag("PAUTA_EDITOR") as? PautaEditorFragment)
                ?.gerarPDF()
        }
        btnResetarActivity.setOnClickListener {
            (supportFragmentManager.findFragmentByTag("PAUTA_EDITOR") as? PautaEditorFragment)
                ?.resetar()
        }
    }

    // ==================== PDF BRANCO ====================

    private fun gerarPdfBrancoNoUri(uri: Uri) {
        val dados = pautaBrancoPdfGenerator.dadosTemporarios ?: run {
            Toast.makeText(this, getString(R.string.nenhum_dado_de_pauta_disponivel), Toast.LENGTH_SHORT).show()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                contentResolver.openOutputStream(uri)?.use { outputStream ->
                    pautaBrancoPdfGenerator.gerarNoStream(outputStream, dados)
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@Pautas, "PDF ${dados.formato} gerado com sucesso", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@Pautas, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // ==================== VIEWS ====================

    private fun initViews() {
        containerTopProfessores = findViewById(R.id.container_top_professores)
        imgAvatar1              = findViewById(R.id.img_avatar_1)
        imgAvatar2              = findViewById(R.id.img_avatar_2)
        imgAvatar3              = findViewById(R.id.img_avatar_3)
        txtTotalProfessores     = findViewById(R.id.txt_total_professores)

        containerTopProfessores.setOnClickListener {
            startActivity(Intent(this, TodosProfessoresActivity::class.java))
        }
    }

    private fun setupTopProfessores() {
        topProfessoresLoader = TopProfessoresLoader(
            imgAvatar1, imgAvatar2, imgAvatar3, txtTotalProfessores
        )
        topProfessoresLoader.load()
    }

    private fun checkPermission(): Boolean {
        val result = ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        return result == PackageManager.PERMISSION_GRANTED
    }

    // ==================== BACK PRESS ====================

    override fun onBackPressed() {
        val fragmentContainer = findViewById<FrameLayout>(R.id.fragment_container)
        val scrollView        = findViewById<ScrollView>(R.id.scroll_view_main)

        if (fragmentContainer.visibility == View.VISIBLE) {
            scrollView.visibility        = View.VISIBLE
            fragmentContainer.visibility = View.GONE
            supportFragmentManager.popBackStack()
        } else {
            super.onBackPressed()
        }
    }

    // ==================== LEGACY DATA CLASSES ====================

    data class Alunoss(val id: Long = 0, val nome: String = "")
    data class Disciplinass(val id: Long = 0, val nome: String = "")
    data class MTDatass(
        val alunoIdss: Long = 0,
        val disciplinaIdss: Long = 0,
        val mt1: Float? = null,
        val mt2: Float? = null,
        val mt3: Float? = null,
        val mediaFinal: Float? = null
    )

    private fun calcularMediaGeral(
        alunoId: Long,
        disciplinas: List<Disciplinass>,
        mapaMT: Map<String, MTDatass>
    ): Float? {
        val notasFinais = mutableListOf<Float>()
        disciplinas.forEach { disciplina ->
            val chave = "${alunoId}_${disciplina.id}"
            mapaMT[chave]?.mediaFinal?.let { notasFinais.add(it) }
        }
        return if (notasFinais.isNotEmpty()) notasFinais.average().toFloat() else null
    }

    private fun calcularResultado(
        mediaGeral: Float?,
        mapaMTAluno: Map<Long, MTData>
    ): String {
        if (mediaGeral == null) return ""
        val temDisciplinaSemNota = mapaMTAluno.values.any { mtData ->
            !SharedPdfHelpers.temTodasNotasTrimestre(mtData) || mtData.mediaFinal == null
        }
        if (temDisciplinaSemNota) return "REPROVADO"
        return if (mediaGeral >= 10f) "APROVADO" else "REPROVADO"
    }
}




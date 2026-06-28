package com.ap.pautaa.notas

import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.F
import com.ap.pautaa.MTData
import com.ap.pautaa.MTHelper
import com.ap.pautaa.NotaResumoDialog
import com.ap.pautaa.R
import com.ap.pautaa.configuracoes.BaseActivity
import com.ap.pautaa.repositorio.NotaRepository
import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.Collator
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter

class NotaActivity : BaseActivity() {

    // ── Dados ────────────────────────────────────────────────────────
    private lateinit var notaRepository: NotaRepository
    private lateinit var notasCache: NotasCache
    private lateinit var mtHelper: MTHelper
    private lateinit var alunoHelper: AlunoHelper
    private lateinit var alunosList: List<Aluno>

    private var turmaId: Long = -1L
    private var disciplinaId: Long = -1L
    private var disciplinaNome: String = ""

    private val fmt = DecimalFormat("#0.0")

    private val collator = Collator.getInstance(Locale("pt", "MZ")).apply {
        strength = Collator.PRIMARY
    }

    // ── UI ───────────────────────────────────────────────────────────
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: NotaAdapter
    private lateinit var loadingView: View
    private lateinit var tabelaView: View

    // ── Exportação ───────────────────────────────────────────────────
    private var bytesPendentes: ByteArray? = null

    private val escolherLocalPdf = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { exportarPdfParaUri(it) } }

    private val escolherLocalExcel = registerForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri -> uri?.let { gravarBytesNoUri(it, bytesPendentes, "Excel") }; bytesPendentes = null }

    private val escolherLocalWord = registerForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    ) { uri -> uri?.let { gravarBytesNoUri(it, bytesPendentes, "Word") }; bytesPendentes = null }

    // ════════════════════════════════════════════════════════════════
    // LIFECYCLE
    // ════════════════════════════════════════════════════════════════
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_nota_rv)

        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        WindowInsetsControllerCompat(window, window.decorView)
            .isAppearanceLightStatusBars = isLightMode()

        // Extras
        turmaId        = intent.getLongExtra("TURMA_ID", -1L)
        disciplinaId   = intent.getLongExtra("DISCIPLINA_ID", -1L)
        disciplinaNome = intent.getStringExtra("nome") ?: "Disciplina"

        if (turmaId == -1L || disciplinaId == -1L) {
            Toast.makeText(this, getString(R.string.erro_ao_carregar_a_turma_ou_disciplina), Toast.LENGTH_SHORT).show()
            finish(); return
        }

        // Toolbar
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            title = "Notas — $disciplinaNome"
            setDisplayHomeAsUpEnabled(true)
        }

        // ── Lançamento Rápido — overlay ──────────────────────────────
        val overlay = findViewById<View>(R.id.fragmentOverlay)

        findViewById<View>(R.id.btnLancamentoRapido).setOnClickListener {
            overlay.visibility = View.VISIBLE
            supportFragmentManager.beginTransaction()
                .replace(
                    R.id.fragmentOverlay,
                    LancamentoRapidoFragment.newInstance(turmaId, disciplinaId, disciplinaNome)
                )
                .addToBackStack("lancamento_rapido")
                .commit()
        }

        supportFragmentManager.addOnBackStackChangedListener {
            if (supportFragmentManager.backStackEntryCount == 0) {
                overlay.visibility = View.GONE
            }
        }
        // ────────────────────────────────────────────────────────────

        // Repositórios
        notaRepository = NotaRepository(this)
        notasCache     = NotasCache(notaRepository)
        mtHelper       = MTHelper(this)
        alunoHelper    = AlunoHelper(this)

        // Alunos ordenados
        alunosList = alunoHelper.getAlunosByTurma(turmaId)
            .sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }

        // Views
        loadingView   = findViewById(R.id.loadingIndicator)
        tabelaView    = findViewById(R.id.tabelaContainer)
        recyclerView  = findViewById(R.id.recyclerNotas)

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.setHasFixedSize(false)
        recyclerView.itemAnimator  = null

        // Cabeçalho (larguras iguais ao adapter)
        montarCabecalhoFixo()

        // Loading visível, tabela oculta
        loadingView.visibility = View.VISIBLE
        tabelaView.visibility  = View.GONE

        // Pré-carrega todas as notas → depois mostra a tabela
        lifecycleScope.launch {
            notasCache.preCarregar(alunosList.map { it.id }, disciplinaId)

            adapter = NotaAdapter(
                context        = this@NotaActivity,
                alunos         = alunosList,
                cache          = notasCache,
                disciplinaId   = disciplinaId,
                scope          = lifecycleScope,
                onResumoClick  = { aluno -> mostrarResumoAluno(aluno) },
                onMTAtualizada = { alunoId, nome, tri, mt ->
                    mtHelper.atualizarMTTrimestre(
                        alunoId, nome, turmaId, disciplinaId, disciplinaNome, tri, mt
                    )
                }
            )
            recyclerView.adapter = adapter

            // Esconde loading, mostra tabela completa
            loadingView.visibility = View.GONE
            tabelaView.visibility  = View.VISIBLE

            configurarBanner()
        }
    }

    // ════════════════════════════════════════════════════════════════
    // CABEÇALHO FIXO
    // Larguras devem coincidir exatamente com as do NotaAdapter
    // ════════════════════════════════════════════════════════════════
    private fun montarCabecalhoFixo() {
        val headerContainer = findViewById<LinearLayout>(R.id.headerContainer)
        headerContainer.removeAllViews()

        val wNum  = dp(52)
        val wNome = dp(200)
        val wCell = dp(70)
        val hCab  = dp(36)

        // ── Linha 1 — agrupamentos de trimestre ──────────────────────
        val linha1 = LinearLayout(this).apply {
            orientation  = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        linha1.addView(celulaCab("",    wNum,       hCab, R.drawable.top))
        linha1.addView(celulaCab("",    wNome,      hCab, R.drawable.top))
        listOf("1º Trimestre", "2º Trimestre", "3º Trimestre").forEach { tri ->
            linha1.addView(celulaCab(tri, wCell * 6, hCab, R.drawable.pottom, bold = true))
        }
        linha1.addView(celulaCab("", wCell, hCab, R.drawable.top))
        headerContainer.addView(linha1)

        // ── Linha 2 — rótulos das colunas ────────────────────────────
        val linha2 = LinearLayout(this).apply {
            orientation  = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        linha2.addView(celulaCab("Nº",   wNum,  hCab, R.drawable.pottom))
        linha2.addView(celulaCab("Nome", wNome, hCab, R.drawable.pottom))
        repeat(3) {
            listOf("1ºACS", "2ºACS", "3ºACS", "MACS", "AT", "MT").forEach { campo ->
                linha2.addView(celulaCab(campo, wCell, hCab, R.drawable.pottom))
            }
        }
        linha2.addView(celulaCab("MF", wCell, hCab, R.drawable.pottom))
        headerContainer.addView(linha2)
    }

    private fun celulaCab(
        texto: String, largura: Int, altura: Int, bgRes: Int, bold: Boolean = false
    ): TextView = TextView(this).apply {
        text    = texto
        gravity = Gravity.CENTER
        setTypeface(
            ResourcesCompat.getFont(this@NotaActivity, R.font.din_next_for_duolingo_bold),
            if (bold) Typeface.BOLD else Typeface.BOLD
        )
        setTextColor(ContextCompat.getColor(this@NotaActivity, R.color.color_text))
        textSize = 12f
        setBackgroundResource(bgRes)
        layoutParams = LinearLayout.LayoutParams(largura, altura)
    }

    // ════════════════════════════════════════════════════════════════
    // RESUMO INDIVIDUAL — lê do cache, sem IO
    // ════════════════════════════════════════════════════════════════
    private fun mostrarResumoAluno(aluno: Aluno) {
        val notasMap = notasCache.getAluno(aluno.id)
        NotaResumoDialog(
            context        = this,
            aluno          = aluno,
            notasMap       = notasMap,
            mediaFormatada = fmt
        ).show()
    }

    // ════════════════════════════════════════════════════════════════
    // BANNER — só na primeira vez
    // ════════════════════════════════════════════════════════════════
    private fun configurarBanner() {
        val prefs = getSharedPreferences("pautaa_banners_prefs", MODE_PRIVATE)
        if (prefs.getBoolean("banner_nota_activity", false)) return

        val rootView = findViewById<ViewGroup>(android.R.id.content)
        val banner   = layoutInflater.inflate(R.layout.layout_banner_dicas, rootView, false)

        banner.findViewById<TextView>(R.id.tvBannerTitulo).text = "Como usar esta tela"
        banner.findViewById<TextView>(R.id.tvBannerParagrafo1).text =
            "Preenche os campos ACS e AT de cada trimestre."
        banner.findViewById<TextView>(R.id.tvBannerParagrafo2).text =
            "A MACS e a MT são calculadas automaticamente."
        banner.findViewById<TextView>(R.id.tvBannerParagrafo3).text =
            "Toca no ícone de progresso circular para ver o resumo individual do aluno."

        banner.findViewById<ImageView>(R.id.btnFecharBanner).setOnClickListener {
            banner.animate().alpha(0f).translationY(-20f).setDuration(220).withEndAction {
                rootView.removeView(banner)
                prefs.edit().putBoolean("banner_nota_activity", true).apply()
            }.start()
        }
        rootView.addView(banner)
    }

    // ════════════════════════════════════════════════════════════════
    // MENU
    // ════════════════════════════════════════════════════════════════
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_notas, menu)
        menu.findItem(R.id.modo_rapido)?.isVisible = false
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.formulla -> {
                val popup = PopupMenu(this, findViewById(R.id.toolbar))
                popup.menu.add("Ensino Primário")
                popup.menu.add("Ensino Secundário")
                popup.setOnMenuItemClickListener {
                    startActivity(Intent(this, F::class.java)); true
                }
                popup.show()
                return true
            }
            R.id.action_export_pdf -> {
                val popup = PopupMenu(this, findViewById(R.id.toolbar))
                popup.menuInflater.inflate(R.menu.menu_exportar, popup.menu)
                popup.setOnMenuItemClickListener { sub ->
                    when (sub.itemId) {
                        R.id.action_pdf -> {
                            val nome = "Caderneta${disciplinaNome.replace(" ", "")}_${System.currentTimeMillis()}.pdf"
                            escolherLocalPdf.launch(nome); true
                        }
                        R.id.action_word  -> { baixarCadernetaRemota("docx"); true }
                        R.id.action_excel -> { baixarCadernetaRemota("xlsx"); true }
                        else -> false
                    }
                }
                popup.show()
                return true
            }
            android.R.id.home -> { onBackPressedDispatcher.onBackPressed(); return true }
        }
        return super.onOptionsItemSelected(item)
    }

    // ════════════════════════════════════════════════════════════════
    // EXPORTAÇÃO PDF — lê do cache, sem IO extra
    // ════════════════════════════════════════════════════════════════
    private fun exportarPdfParaUri(uri: Uri) {
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val document = Document(PageSize.A4.rotate())
                    contentResolver.openOutputStream(uri)?.use { out ->
                        PdfWriter.getInstance(document, out)
                        document.open()

                        val titleFont = Font(Font.FontFamily.HELVETICA, 18f, Font.BOLD, BaseColor(0, 102, 204))
                        document.add(Paragraph("Notas — $disciplinaNome", titleFont).apply {
                            alignment = Element.ALIGN_CENTER; spacingAfter = 20f
                        })
                        document.add(Paragraph(
                            "Turma: $turmaId  |  ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())}",
                            Font(Font.FontFamily.HELVETICA, 12f)
                        ).apply { alignment = Element.ALIGN_CENTER; spacingAfter = 20f })

                        val table = PdfPTable(21).apply { widthPercentage = 100f }
                        val widths = FloatArray(21).also { w ->
                            w[0] = 0.7f; w[1] = 3.5f
                            for (i in 2..19) w[i] = 0.8f
                            w[20] = 1.2f
                        }
                        table.setWidths(widths)

                        val hFont  = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD,   BaseColor.WHITE)
                        val shFont = Font(Font.FontFamily.HELVETICA, 8f,  Font.BOLD,   BaseColor.WHITE)
                        val nFont  = Font(Font.FontFamily.HELVETICA, 8f,  Font.NORMAL)
                        val bFont  = Font(Font.FontFamily.HELVETICA, 8f,  Font.BOLD)
                        val darkBg = BaseColor(44, 62, 80)
                        val blueBg = BaseColor(52, 152, 219)

                        fun cell(text: String, font: Font, bg: BaseColor, rs: Int = 1, cs: Int = 1) =
                            PdfPCell(Phrase(text, font)).apply {
                                backgroundColor     = bg
                                horizontalAlignment = Element.ALIGN_CENTER
                                verticalAlignment   = Element.ALIGN_MIDDLE
                                rowspan = rs; colspan = cs
                                paddingTop = 8f; paddingBottom = 8f
                            }

                        // Cabeçalho PDF
                        table.addCell(cell("Nº",    hFont, darkBg, rs = 2))
                        table.addCell(cell("Aluno", hFont, darkBg, rs = 2))
                        repeat(3) { i -> table.addCell(cell("${i + 1}º Trimestre", hFont, blueBg, cs = 6)) }
                        table.addCell(cell("MF", hFont, darkBg, rs = 2))
                        repeat(3) {
                            listOf("1ºACS", "2ºACS", "3ºACS", "MACS", "AT", "MT").forEach { c ->
                                table.addCell(PdfPCell(Phrase(c, shFont)).apply {
                                    backgroundColor     = BaseColor(41, 128, 185)
                                    horizontalAlignment = Element.ALIGN_CENTER
                                    verticalAlignment   = Element.ALIGN_MIDDLE
                                    paddingTop = 5f; paddingBottom = 5f
                                })
                            }
                        }

                        // Linhas dos alunos
                        for ((index, aluno) in alunosList.withIndex()) {
                            val notas = notasCache.getAluno(aluno.id)

                            table.addCell(PdfPCell(Phrase("${index + 1}", nFont)).apply {
                                horizontalAlignment = Element.ALIGN_CENTER
                                verticalAlignment   = Element.ALIGN_MIDDLE
                                backgroundColor     = BaseColor(240, 240, 240)
                                paddingTop = 5f; paddingBottom = 5f
                            })
                            table.addCell(PdfPCell(Phrase(aluno.nome, nFont)).apply {
                                horizontalAlignment = Element.ALIGN_LEFT
                                verticalAlignment   = Element.ALIGN_MIDDLE
                                backgroundColor     = BaseColor(240, 240, 240)
                                paddingLeft = 5f; paddingTop = 5f; paddingBottom = 5f
                            })

                            for (i in 0..17) {
                                val nota   = notas[i] ?: ""
                                val isCalc = i % 6 == 3 || i % 6 == 5
                                table.addCell(PdfPCell(Phrase(nota, if (isCalc) bFont else nFont)).apply {
                                    horizontalAlignment = Element.ALIGN_CENTER
                                    verticalAlignment   = Element.ALIGN_MIDDLE
                                    backgroundColor     = if (isCalc) BaseColor(225, 225, 225) else BaseColor.WHITE
                                    paddingTop = 5f; paddingBottom = 5f
                                })
                            }

                            val mts = listOf(5, 11, 17).mapNotNull { idx ->
                                notas[idx]?.replace(",", ".")?.toFloatOrNull()
                            }
                            val (mediaStr, tColor) = if (mts.isNotEmpty()) {
                                val m = mts.average().toFloat()
                                fmt.format(m) to (if (m < 10f) BaseColor.RED else BaseColor(0, 128, 0))
                            } else "-" to BaseColor.BLACK

                            table.addCell(PdfPCell(
                                Phrase(mediaStr, Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, tColor))
                            ).apply {
                                horizontalAlignment = Element.ALIGN_CENTER
                                verticalAlignment   = Element.ALIGN_MIDDLE
                                backgroundColor     = BaseColor(225, 225, 225)
                                paddingTop = 5f; paddingBottom = 5f
                            })
                        }

                        document.add(table)
                        document.close()
                    }
                }
                Toast.makeText(this@NotaActivity, getString(R.string.pdf_exportado_com_sucesso), Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.e("NotaActivity", "Erro PDF", e)
                Toast.makeText(this@NotaActivity, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ════════════════════════════════════════════════════════════════
    // EXPORTAÇÃO WORD / EXCEL via Firebase Functions
    // ════════════════════════════════════════════════════════════════
    private fun baixarCadernetaRemota(formato: String) {
        val ext  = if (formato == "xlsx") "xlsx" else "docx"
        val nome = "Caderneta_${disciplinaNome.replace(" ", "_")}_${
            SimpleDateFormat("ddMMyyyy", Locale.getDefault()).format(Date())
        }.$ext"

        Toast.makeText(this, "A gerar $ext, aguarda…", Toast.LENGTH_SHORT).show()

        lifecycleScope.launch {
            try {
                // Payload do cache — sem IO extra
                val alunosPayload = alunosList.map { aluno ->
                    val notas = notasCache.getAluno(aluno.id)
                    hashMapOf(
                        "nome"  to aluno.nome,
                        "notas" to (0..17).map { idx -> notas[idx] ?: "" }
                    )
                }

                val dados = hashMapOf(
                    "alunos"     to alunosPayload,
                    "disciplina" to disciplinaNome,
                    "turma"      to turmaId.toString(),
                    "formato"    to formato
                )

                val result = Firebase.functions
                    .getHttpsCallable("gerarCaderneta")
                    .call(dados)
                    .await()

                @Suppress("UNCHECKED_CAST")
                val base64 = (result.getData() as Map<String, Any>)["base64"] as String
                bytesPendentes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)

                if (formato == "xlsx") escolherLocalExcel.launch(nome)
                else                   escolherLocalWord.launch(nome)

            } catch (e: Exception) {
                Log.e("NotaActivity", "Erro remoto formato=$formato", e)
                bytesPendentes = null
                Toast.makeText(this@NotaActivity, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun gravarBytesNoUri(uri: Uri, bytes: ByteArray?, tipo: String) {
        if (bytes == null) return
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }
                Toast.makeText(this@NotaActivity, "$tipo guardado!", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.e("NotaActivity", "Erro ao gravar $tipo", e)
                Toast.makeText(this@NotaActivity, "Erro ao guardar: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ════════════════════════════════════════════════════════════════
    // UTILS públicos (usados por outras Activities)
    // ════════════════════════════════════════════════════════════════
    fun obterEstatisticasTurma(): Map<String, Any> =
        mtHelper.obterEstatisticasTurma(turmaId, disciplinaId)

    fun exportarMTParaOutroActivity(): List<MTData> =
        mtHelper.obterMTTurmaDisciplina(turmaId, disciplinaId)

    // ════════════════════════════════════════════════════════════════
    // UTILS privados
    // ════════════════════════════════════════════════════════════════
    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun isLightMode(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uiMode = resources.configuration.uiMode
            (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) !=
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
        } else true
    }
}
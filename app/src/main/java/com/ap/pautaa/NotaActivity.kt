package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.widget.LinearLayout
import android.widget.HorizontalScrollView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.widget.NestedScrollView
import kotlin.math.round
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.annotation.SuppressLint
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.util.Log
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.Toolbar
import android.net.Uri
import android.os.Build
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.repositorio.NotaRepository
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase
import java.text.Collator

class NotaActivity : BaseActivity() {
    private val collator = Collator.getInstance(Locale("pt", "MZ")).apply {
       strength = Collator.PRIMARY   // ignora maiúsculas/minúsculas e acentos secundários
    }

    private fun ordenarAlunos(lista: List<Aluno>): List<Aluno> {
        return lista.sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }
    }
    private lateinit var alunoHelper: AlunoHelper
    private lateinit var headerTable: TableLayout
    private lateinit var contentTable: TableLayout
    private val mediaFormatada = DecimalFormat("#0.0")

    // editTextMap guarda apenas os campos do aluno EXPANDIDO
    private val editTextMap = mutableMapOf<Long, MutableList<EditText>>()
    private lateinit var notaRepository: NotaRepository
    private var turmaId: Long = -1L
    private var disciplinaId: Long = -1L
    private var disciplinaNome: String = ""
    private lateinit var alunosList: List<Aluno>
    private var alunoExpandidoId: Long = -1L
    private lateinit var mtHelper: MTHelper

    companion object {
        private const val PREFS_BANNER = "pautaa_banners_prefs"
        private const val KEY_BANNER_NOTAS = "banner_nota_activity"
        // Tag key para marcar se o container já foi inflado
        private const val TAG_INFLADO = "tag_inflado"
    }

    //  Bytes pendentes enquanto o picker está aberto 
    private var bytesPendentes: ByteArray? = null

    //  Picker — professor escolhe onde guardar o Excel 
    private val escolherLocalExcel = registerForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        uri?.let { gravarBytesNoUri(it, bytesPendentes, "Excel") }
        bytesPendentes = null
    }

    //  Picker — professor escolhe onde guardar o Word 
    private val escolherLocalWord = registerForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    ) { uri ->
        uri?.let { gravarBytesNoUri(it, bytesPendentes, "Word") }
        bytesPendentes = null
    }

    // ================================================================
    // LIFECYCLE
    // ================================================================
    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_boletin)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightMode()

        headerTable  = findViewById(R.id.headerTable)
        contentTable = findViewById(R.id.contentTable)
        notaRepository = NotaRepository(this)
        mtHelper = MTHelper(this)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        turmaId        = intent.getLongExtra("TURMA_ID", -1L)
        disciplinaId   = intent.getLongExtra("DISCIPLINA_ID", -1L)
        disciplinaNome = intent.getStringExtra("nome") ?: "Disciplina"

        supportActionBar?.apply {
            title = "Notas - $disciplinaNome"
            setDisplayHomeAsUpEnabled(true)
        }

        if (turmaId == -1L || disciplinaId == -1L) {
            Toast.makeText(this, getString(R.string.erro_ao_carregar_a_turma_ou_disciplina), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        alunoHelper = AlunoHelper(this)
        // Carrega APENAS os nomes — sem notas neste momento
        alunosList = ordenarAlunos(alunoHelper.getAlunosByTurma(turmaId))

        montarCabecalho()
        montarLinhas(alunosList)

        configurarBanner()
    }

    // ================================================================
    // BANNER (usa o XML existente — layout_banner_dicas)
    // ================================================================
    private fun configurarBanner() {
        val prefs = getSharedPreferences(PREFS_BANNER, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_BANNER_NOTAS, false)) return

        val rootView = findViewById<ViewGroup>(android.R.id.content)
        val banner = LayoutInflater.from(this).inflate(R.layout.layout_banner_dicas, rootView, false)

        banner.findViewById<TextView>(R.id.tvBannerTitulo).text = "Como usar esta tela"
        banner.findViewById<TextView>(R.id.tvBannerParagrafo1).text =
            "Toca no nome de um aluno para expandir e lançar as notas do trimestre."
        banner.findViewById<TextView>(R.id.tvBannerParagrafo2).text =
            "Preenche os campos ACS e AT — a MACS e a MT são calculadas automaticamente."
        banner.findViewById<TextView>(R.id.tvBannerParagrafo3).text =
            "Toca no ícone de progresso circular para ver o resumo individual do aluno."

        banner.findViewById<ImageView>(R.id.btnFecharBanner).setOnClickListener {
            banner.animate()
                .alpha(0f)
                .translationY(-20f)
                .setDuration(220)
                .withEndAction {
                    rootView.removeView(banner)
                    prefs.edit().putBoolean(KEY_BANNER_NOTAS, true).apply()
                }
                .start()
        }
        rootView.addView(banner)
    }

    // ================================================================
    // MENU
    // ================================================================
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_notas, menu)
        menu.findItem(R.id.modo_rapido)?.isVisible = false
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.formulla -> {
                val toolbar = findViewById<View>(R.id.toolbar)
                val popup = PopupMenu(this, toolbar)
                popup.menu.add("Ensino Primário")
                popup.menu.add("Ensino Secundário")
                popup.setOnMenuItemClickListener { subItem ->
                    when (subItem.title) {
                        "Ensino Primário"   -> { startActivity(Intent(this, F::class.java)); true }
                        "Ensino Secundário" -> { startActivity(Intent(this, F::class.java)); true }
                        else -> false
                    }
                }
                popup.show()
                return true
            }

            //  BAIXAR CADERNETA — PDF / Word / Excel 
            R.id.action_export_pdf -> {
                val toolbar = findViewById<View>(R.id.toolbar)
                val popup = PopupMenu(this, toolbar)
                popup.menuInflater.inflate(R.menu.menu_exportar, popup.menu)
                popup.setOnMenuItemClickListener { subItem ->
                    when (subItem.itemId) {
                        R.id.action_pdf   -> { exportarNotasParaPdf(); true }
                        R.id.action_word  -> { baixarCadernetaRemota("docx"); true }
                        R.id.action_excel -> { baixarCadernetaRemota("xlsx"); true }
                        else -> false
                    }
                }
                popup.show()
                return true
            }
            android.R.id.home -> { onBackPressed(); true }
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }

    // ================================================================
    // CABEÇALHO — usa drawables existentes (top, pottom, border)
    // ================================================================
    private fun montarCabecalho() {
        // Linha 1 — agrupamento de trimestres
        val agrupamentoRow = TableRow(this)

        val numeroCab = TextView(this).apply {
            text = ""
            applyTopStyle(this)
            layoutParams = TableRow.LayoutParams(dpToPx(50), dpToPx(44))
        }
        agrupamentoRow.addView(numeroCab)

        val nomeCab = TextView(this).apply {
            text = ""
            applyTopStyle(this)
            layoutParams = TableRow.LayoutParams(dpToPx(200), dpToPx(44))
        }
        agrupamentoRow.addView(nomeCab)

        listOf("1º Trimestre", "2º Trimestre", "3º Trimestre").forEach { tri ->
            val header = TextView(this).apply {
                text = tri
                applyTopStyle(this)
                setTypeface(typeface, Typeface.BOLD)
                layoutParams = TableRow.LayoutParams().apply {
                    span   = 6
                    width  = dpToPx(420)
                    height = dpToPx(44)
                }
            }
            agrupamentoRow.addView(header)
        }

        val mfCab = TextView(this).apply {
            text = ""
            applyTopStyle(this)
            layoutParams = TableRow.LayoutParams(dpToPx(70), dpToPx(44))
        }
        agrupamentoRow.addView(mfCab)
        headerTable.addView(agrupamentoRow)

        // Linha 2 — rótulos das colunas
        val headerRow = TableRow(this)

        val numHeader = TextView(this).apply {
            text = "Nº"
            applyBottomStyle(this)
            layoutParams = TableRow.LayoutParams(dpToPx(50), dpToPx(40))
        }
        headerRow.addView(numHeader)

        val nomeHeader = TextView(this).apply {
            text = "Nome"
            applyBottomStyle(this)
            layoutParams = TableRow.LayoutParams(dpToPx(200), dpToPx(40))
        }
        headerRow.addView(nomeHeader)

        repeat(3) {
            listOf("1ºACS", "2ºACS", "3ºACS", "MACS", "AT", "MT").forEach { campo ->
                val cell = TextView(this).apply {
                    text = campo
                    applyBottomStyle(this)
                    layoutParams = TableRow.LayoutParams(dpToPx(70), dpToPx(40))
                }
                headerRow.addView(cell)
            }
        }

        val mfHeader = TextView(this).apply {
            text = "MF"
            applyBottomStyle(this)
            layoutParams = TableRow.LayoutParams(dpToPx(70), dpToPx(40))
        }
        headerRow.addView(mfHeader)
        headerTable.addView(headerRow)
    }

    // ================================================================
    // LINHAS — apenas NOME visível; campos criados só quando expandido
    // ================================================================
    private fun montarLinhas(alunos: List<Aluno>) {
        contentTable.removeAllViews()
        editTextMap.clear()

        for ((index, aluno) in alunos.withIndex()) {

            val row = TableRow(this).apply {
                tag = "row_${aluno.id}"
                setBackgroundColor(
                    ContextCompat.getColor(
                        this@NotaActivity,
                        if (index % 2 == 0) R.color.color_surface else R.color.color_background
                    )
                )
            }

            //  Coluna Nº + ícone de progresso clicável
            val numeroContainer = FrameLayout(this).apply {
                layoutParams = TableRow.LayoutParams(dpToPx(50), dpToPx(50))
                setBackgroundResource(R.drawable.border)
                isClickable = true
                isFocusable = true
                foreground = ContextCompat.getDrawable(
                    this@NotaActivity,
                    android.R.drawable.list_selector_background
                )
                setOnClickListener { mostrarResumoAluno(aluno) }
            }

            val circularProgress = CircularProgressView(this).apply {
                layoutParams = FrameLayout.LayoutParams(dpToPx(30), dpToPx(30)).apply {
                    gravity = Gravity.CENTER
                }
                tag = "progress_${aluno.id}"
            }

            val numeroTv = TextView(this).apply {
                text = (index + 1).toString()
                gravity = Gravity.CENTER
                setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.BOLD)
                setTextColor(ContextCompat.getColor(context, R.color.color_text))
                textSize = 13f
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                ).apply { gravity = Gravity.CENTER }
                tag = "numero_${aluno.id}"
            }

            numeroContainer.addView(circularProgress)
            numeroContainer.addView(numeroTv)
            row.addView(numeroContainer)

            //  Coluna NOME clicável
            val nomeWrapper = LinearLayout(this).apply {
                orientation  = LinearLayout.HORIZONTAL
                gravity      = Gravity.CENTER_VERTICAL
                layoutParams = TableRow.LayoutParams(dpToPx(200), dpToPx(50))
                setBackgroundResource(R.drawable.border)
                foreground = ContextCompat.getDrawable(
                    this@NotaActivity,
                    android.R.drawable.list_selector_background
                )
                isClickable = true
                isFocusable = true
                setOnClickListener { toggleExpandirAluno(aluno) }
            }

            val nomeTv = TextView(this).apply {
                text = abreviarNomeCompleto(aluno.nome ?: "")
                gravity = Gravity.CENTER_VERTICAL
                setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.NORMAL)
                setPadding(dpToPx(8), 0, dpToPx(4), 0)
                setTextColor(ContextCompat.getColor(context, R.color.color_text))
                textSize = 14f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                maxLines  = 1
                ellipsize = TextUtils.TruncateAt.END
                tag = "nome_${aluno.id}"
            }

            val setaIv = ImageView(this).apply {
                setImageResource(R.drawable.ic_chevron_right)
                imageTintList = ContextCompat.getColorStateList(
                    this@NotaActivity,
                    R.color.color_accent
                )
                layoutParams = LinearLayout.LayoutParams(dpToPx(18), dpToPx(18)).apply {
                    gravity   = Gravity.CENTER_VERTICAL
                    marginEnd = dpToPx(6)
                }
                tag = "seta_${aluno.id}"
            }

            nomeWrapper.addView(nomeTv)
            nomeWrapper.addView(setaIv)
            row.addView(nomeWrapper)

            //  Container das notas — VAZIO, inflado só quando expandido
            val notasContainer = LinearLayout(this).apply {
                orientation  = LinearLayout.HORIZONTAL
                visibility   = View.GONE
                layoutParams = TableRow.LayoutParams(
                    TableRow.LayoutParams.MATCH_PARENT,
                    TableRow.LayoutParams.WRAP_CONTENT
                )
                tag = "container_${aluno.id}"
                // false = campos ainda não criados
                setTag(R.id.tag_inflado, false)
            }

            //  Média geral
            val mediaGeralTv = TextView(this).apply {
                text = "-"
                tag  = "mediaGeral_${aluno.id}"
                applyReadOnlyCellStyle(this)
                layoutParams = TableRow.LayoutParams(dpToPx(70), dpToPx(50))
            }

            row.addView(notasContainer)
            row.addView(mediaGeralTv)
            contentTable.addView(row)
        }
    }

    // ================================================================
    // INFLAR CAMPOS — chamado apenas na primeira expansão do aluno
    // ================================================================
    private fun inflarCamposAluno(aluno: Aluno, container: LinearLayout) {
        val editTextList = mutableListOf<EditText>()
        editTextMap[aluno.id] = editTextList

        for (i in 0..17) {
            val isMacs = i == 3 || i == 9  || i == 15
            val isMt   = i == 5 || i == 11 || i == 17

            if (isMacs || isMt) {
                val tv = TextView(this).apply {
                    tag = "${aluno.id}_$i"
                    applyMacsMtCellStyle(this)
                    layoutParams = TableRow.LayoutParams(dpToPx(70), dpToPx(50))
                }
                container.addView(tv)

                // hidden EditText para manter compatibilidade com cálculo
                val hidden = EditText(this).apply {
                    visibility = View.GONE
                    tag = "hidden_${aluno.id}_$i"
                    addTextChangedListener(createTextWatcher(aluno.id, i))
                }
                editTextList.add(hidden)
            } else {
                val et = EditText(this).apply {
                    applyInputCellStyle(this)
                    tag = "${aluno.id}_$i"
                    addTextChangedListener(createTextWatcher(aluno.id, i))
                    onFocusChangeListener = createFocusChangeListener(aluno.id, i)
                    layoutParams = TableRow.LayoutParams(dpToPx(70), dpToPx(50))
                }
                editTextList.add(et)
                container.addView(et)
            }
        }
    }

    // ================================================================
    // EXPANDIR — cria campos na primeira vez; carrega notas
    // ================================================================
    private fun toggleExpandirAluno(aluno: Aluno) {
        val container = contentTable.findViewWithTag<LinearLayout>("container_${aluno.id}")
        val seta      = contentTable.findViewWithTag<ImageView>("seta_${aluno.id}")

        // Fecha o anterior
        if (alunoExpandidoId != -1L && alunoExpandidoId != aluno.id) {
            contentTable.findViewWithTag<LinearLayout>("container_$alunoExpandidoId")?.visibility = View.GONE
            contentTable.findViewWithTag<ImageView>("seta_$alunoExpandidoId")?.rotation = 0f
        }

        if (container == null) return

        if (container.visibility == View.VISIBLE) {
            container.visibility = View.GONE
            seta?.rotation = 0f
            alunoExpandidoId = -1L
        } else {
            // Inflar campos apenas na primeira vez
            val jaInflado = container.getTag(R.id.tag_inflado) as? Boolean ?: false
            if (!jaInflado) {
                inflarCamposAluno(aluno, container)
                container.setTag(R.id.tag_inflado, true)
            }

            container.visibility = View.VISIBLE
            seta?.rotation = 90f
            alunoExpandidoId = aluno.id
            lifecycleScope.launch { carregarNotasAluno(aluno) }
        }
    }

    // ================================================================
    // RESUMO INDIVIDUAL — abre ao clicar no ícone de progresso
    // ================================================================
    private fun mostrarResumoAluno(aluno: Aluno) {
        lifecycleScope.launch {
            val notasMap = withContext(Dispatchers.IO) {
                notaRepository.getNotasByAlunoAndDisciplina(aluno.id, disciplinaId)
            }
            NotaResumoDialog(
                context        = this@NotaActivity,
                aluno          = aluno,
                notasMap       = notasMap,
                mediaFormatada = mediaFormatada
            ).show()
        }
    }

    // ================================================================
    // CARREGAR NOTAS — só do aluno expandido
    // ================================================================
    private suspend fun carregarNotasAluno(aluno: Aluno) {
        val editTextList = editTextMap[aluno.id] ?: return
        val notasMap = withContext(Dispatchers.IO) {
            notaRepository.getNotasByAlunoAndDisciplina(aluno.id, disciplinaId)
        }

        withContext(Dispatchers.Main) {
            for ((campoIndice, valor) in notasMap) {
                if (campoIndice in 0..17 && campoIndice < editTextList.size) {
                    if (campoIndice in listOf(3, 9, 15, 5, 11, 17)) {
                        contentTable.findViewWithTag<TextView>("${aluno.id}_$campoIndice")?.text = valor
                    }
                    editTextList[campoIndice].setText(valor)
                }
            }
            for (i in 1..3) {
                calcularMACS(aluno.id, i)
                calcularMT(aluno.id, i)
            }
            calcularMediaGeral(aluno.id)
            atualizarProgressBar(aluno.id)
        }
    }

    // ================================================================
    // CÁLCULOS
    // ================================================================
    private fun atualizarProgressBar(alunoId: Long) {
        val editTextList = editTextMap[alunoId] ?: return
        val camposRelevantes = listOf(0, 1, 4, 6, 7, 10, 12, 13, 16)
        var preenchidos = 0
        for (idx in camposRelevantes) {
            if (idx < editTextList.size && editTextList[idx].text.toString().trim().isNotEmpty()) {
                preenchidos++
            }
        }
        contentTable.findViewWithTag<CircularProgressView>("progress_$alunoId")
            ?.setProgress(preenchidos.toFloat(), camposRelevantes.size.toFloat())
    }

    private fun calcularMACS(alunoId: Long, trimestre: Int) {
        val editTextList = editTextMap[alunoId] ?: return
        try {
            val base = (trimestre - 1) * 6
            if (base + 3 >= editTextList.size) return

            val acs1 = editTextList[base].text.toString().toFloatOrNull()
            val acs2 = editTextList[base + 1].text.toString().toFloatOrNull()
            val acs3 = editTextList[base + 2].text.toString().toFloatOrNull()

            var soma = 0f; var cnt = 0
            acs1?.let { soma += it; cnt++ }
            acs2?.let { soma += it; cnt++ }
            acs3?.let { soma += it; cnt++ }

            val resultado = if (cnt > 0) mediaFormatada.format(soma / cnt) else ""
            editTextList[base + 3].setText(resultado)
            contentTable.findViewWithTag<TextView>("${alunoId}_${base + 3}")?.text = resultado
            lifecycleScope.launch { notaRepository.saveNota(alunoId, disciplinaId, base + 3, resultado) }
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun calcularMT(alunoId: Long, trimestre: Int) {
        val editTextList = editTextMap[alunoId] ?: return
        try {
            val base = (trimestre - 1) * 6
            if (base + 5 >= editTextList.size) return

            val macsText = editTextList[base + 3].text.toString().trim()
            val apText   = editTextList[base + 4].text.toString().trim()

            if (macsText.isEmpty() && apText.isEmpty()) {
                editTextList[base + 5].setText("")
                contentTable.findViewWithTag<TextView>("${alunoId}_${base + 5}")?.text = ""
                lifecycleScope.launch {
                    notaRepository.saveNota(alunoId, disciplinaId, base + 5, "")
                    alunosList.find { it.id == alunoId }?.let {
                        mtHelper.atualizarMTTrimestre(alunoId, it.nome, turmaId, disciplinaId, disciplinaNome, trimestre, null)
                    }
                }
                return
            }

            val macs = macsText.replace(",", ".").toFloatOrNull() ?: 0f
            val ap   = apText.replace(",", ".").toFloatOrNull() ?: 0f
            val mt   = round((macs * 2f + ap) / 3f)
            val mtFmt = mediaFormatada.format(mt)

            editTextList[base + 5].setText(mtFmt)
            contentTable.findViewWithTag<TextView>("${alunoId}_${base + 5}")?.text = mtFmt

            lifecycleScope.launch {
                notaRepository.saveNota(alunoId, disciplinaId, base + 5, mtFmt)
                alunosList.find { it.id == alunoId }?.let {
                    mtHelper.atualizarMTTrimestre(alunoId, it.nome, turmaId, disciplinaId, disciplinaNome, trimestre, mt)
                }
            }
            calcularMediaGeral(alunoId)
        } catch (e: Exception) {
            Log.e("NotaActivity", "Erro calcularMT aluno=$alunoId tri=$trimestre", e)
        }
    }

    private fun calcularMediaGeral(alunoId: Long) {
        val editTextList = editTextMap[alunoId] ?: return
        try {
            if (editTextList.size < 18) return

            val mt1t = editTextList[5].text.toString().trim()
            val mt2t = editTextList[11].text.toString().trim()
            val mt3t = editTextList[17].text.toString().trim()

            val mt1 = mt1t.replace(",", ".").toFloatOrNull() ?: 0f
            val mt2 = mt2t.replace(",", ".").toFloatOrNull() ?: 0f
            val mt3 = mt3t.replace(",", ".").toFloatOrNull() ?: 0f

            var div = 0
            if (mt1t.isNotEmpty()) div++
            if (mt2t.isNotEmpty()) div++
            if (mt3t.isNotEmpty()) div++

            val tv = contentTable.findViewWithTag<TextView>("mediaGeral_$alunoId") ?: return
            tv.text = if (div > 0) mediaFormatada.format(round((mt1 + mt2 + mt3) / div)) else "-"
            tv.setTextColor(ContextCompat.getColor(this, R.color.color_text))
        } catch (e: Exception) {
            contentTable.findViewWithTag<TextView>("mediaGeral_$alunoId")?.text = "-"
        }
    }

    // ================================================================
    // ESTATÍSTICAS / EXPORTAÇÃO
    // ================================================================
    fun obterEstatisticasTurma(): Map<String, Any> = mtHelper.obterEstatisticasTurma(turmaId, disciplinaId)
    fun exportarMTParaOutroActivity(): List<MTData> = mtHelper.obterMTTurmaDisciplina(turmaId, disciplinaId)

    // ================================================================
    // LISTENERS
    // ================================================================
    private fun createFocusChangeListener(alunoId: Long, fieldIndex: Int): View.OnFocusChangeListener {
        return View.OnFocusChangeListener { v, hasFocus ->
            if (!hasFocus) {
                val value = (v as EditText).text.toString().trim()
                lifecycleScope.launch {
                    notaRepository.saveNota(alunoId, disciplinaId, fieldIndex, value)
                }
            }
        }
    }

    private fun createTextWatcher(alunoId: Long, fieldIndex: Int): TextWatcher {
        return object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable) {
                try {
                    val trimestre = when {
                        fieldIndex < 6  -> 1
                        fieldIndex < 12 -> 2
                        else            -> 3
                    }
                    val isACS = when (trimestre) {
                        1    -> fieldIndex in 0..2
                        2    -> fieldIndex in 6..8
                        3    -> fieldIndex in 12..14
                        else -> false
                    }
                    val isMACSouAP = when (trimestre) {
                        1    -> fieldIndex in 3..4
                        2    -> fieldIndex in 9..10
                        3    -> fieldIndex in 15..16
                        else -> false
                    }
                    if (isACS) calcularMACS(alunoId, trimestre)
                    if (isMACSouAP) calcularMT(alunoId, trimestre)
                    calcularMediaGeral(alunoId)
                    atualizarProgressBar(alunoId)
                } catch (e: Exception) { e.printStackTrace() }
            }
        }
    }

    // ================================================================
    // PDF — inalterado
    // ================================================================
    private val Caderneta = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { CadernetaNo(it) } }

    private fun exportarNotasParaPdf() {
        val nomeArquivo = "Caderneta${disciplinaNome.replace(" ", "")}_${System.currentTimeMillis()}.pdf"
        Caderneta.launch(nomeArquivo)
    }

    private fun CadernetaNo(uri: Uri) {
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val document = Document(PageSize.A4.rotate())
                    contentResolver.openOutputStream(uri)?.use { outputStream ->
                        PdfWriter.getInstance(document, outputStream)
                        document.open()

                        val titleFont = Font(Font.FontFamily.HELVETICA, 18f, Font.BOLD, BaseColor(0, 102, 204))
                        document.add(Paragraph("Notas - $disciplinaNome", titleFont).apply {
                            alignment    = Element.ALIGN_CENTER
                            spacingAfter = 20f
                        })
                        document.add(Paragraph(
                            "Turma: $turmaId — Data: ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())}",
                            Font(Font.FontFamily.HELVETICA, 12f, Font.NORMAL)
                        ).apply {
                            alignment    = Element.ALIGN_CENTER
                            spacingAfter = 20f
                        })

                        val table = PdfPTable(21).apply { widthPercentage = 100f }
                        val widths = FloatArray(21)
                        widths[0] = 0.7f; widths[1] = 3.5f
                        for (i in 2..19) widths[i] = 0.8f
                        widths[20] = 1.2f
                        table.setWidths(widths)

                        val hFont  = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, BaseColor.WHITE)
                        val shFont = Font(Font.FontFamily.HELVETICA, 8f,  Font.BOLD, BaseColor.WHITE)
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

                        table.addCell(cell("Nº",    hFont, darkBg, rs = 2))
                        table.addCell(cell("Aluno", hFont, darkBg, rs = 2))
                        repeat(3) { i -> table.addCell(cell("${i+1}º Trimestre", hFont, blueBg, cs = 6)) }
                        table.addCell(cell("MF", hFont, darkBg, rs = 2))
                        repeat(3) {
                            listOf("1ºACS","2ºACS","3ºACS","MACS","AT","MT").forEach { c ->
                                table.addCell(PdfPCell(Phrase(c, shFont)).apply {
                                    backgroundColor     = BaseColor(41, 128, 185)
                                    horizontalAlignment = Element.ALIGN_CENTER
                                    verticalAlignment   = Element.ALIGN_MIDDLE
                                    paddingTop = 5f; paddingBottom = 5f
                                })
                            }
                        }

                        for ((index, aluno) in alunosList.withIndex()) {
                            val notasMap = notaRepository.getNotasByAlunoAndDisciplina(aluno.id, disciplinaId)

                            table.addCell(PdfPCell(Phrase("${index+1}", nFont)).apply {
                                horizontalAlignment = Element.ALIGN_CENTER
                                verticalAlignment   = Element.ALIGN_MIDDLE
                                backgroundColor     = BaseColor(240, 240, 240)
                                paddingTop = 5f; paddingBottom = 5f
                            })
                            table.addCell(PdfPCell(Phrase(aluno.nome, nFont)).apply {
                                horizontalAlignment = Element.ALIGN_LEFT
                                verticalAlignment   = Element.ALIGN_MIDDLE
                                backgroundColor     = BaseColor(240, 240, 240)
                                paddingLeft = 5f; paddingTop = 5f; paddingBottom = 5f; paddingRight = 5f
                            })

                            for (i in 0..17) {
                                val nota   = notasMap[i] ?: ""
                                val isCalc = i % 6 == 3 || i % 6 == 5
                                table.addCell(PdfPCell(Phrase(nota, if (isCalc) bFont else nFont)).apply {
                                    horizontalAlignment = Element.ALIGN_CENTER
                                    verticalAlignment   = Element.ALIGN_MIDDLE
                                    backgroundColor     = if (isCalc) BaseColor(225, 225, 225) else BaseColor.WHITE
                                    paddingTop = 5f; paddingBottom = 5f
                                })
                            }

                            val mt1 = notasMap[5]?.replace(",",".")?.toFloatOrNull() ?: 0f
                            val mt2 = notasMap[11]?.replace(",",".")?.toFloatOrNull() ?: 0f
                            val mt3 = notasMap[17]?.replace(",",".")?.toFloatOrNull() ?: 0f
                            var div = 0
                            if (notasMap[5]?.isNotEmpty() == true)  div++
                            if (notasMap[11]?.isNotEmpty() == true) div++
                            if (notasMap[17]?.isNotEmpty() == true) div++

                            val (mediaStr, tColor) = if (div > 0) {
                                val m = (mt1 + mt2 + mt3) / div
                                mediaFormatada.format(m) to (if (m < 10f) BaseColor.RED else BaseColor(0, 128, 0))
                            } else "-" to BaseColor.BLACK

                            table.addCell(PdfPCell(Phrase(mediaStr, Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, tColor))).apply {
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
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@NotaActivity, getString(R.string.pdf_exportado_com_sucesso), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@NotaActivity, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // ================================================================
    // BAIXAR WORD / EXCEL VIA FIREBASE FUNCTIONS
    // Fase 1: chama a Function e recebe os bytes
    // Fase 2: abre o picker para o professor escolher onde guardar
    // ================================================================
    private fun baixarCadernetaRemota(formato: String) {
        val ext = if (formato == "xlsx") "xlsx" else "docx"
        val nomeFicheiro = "Caderneta_${disciplinaNome.replace(" ", "_")}_${
            SimpleDateFormat("ddMMyyyy", Locale.getDefault()).format(Date())
        }.$ext"

        Toast.makeText(this, "A gerar $ext, aguarda...", Toast.LENGTH_SHORT).show()

        lifecycleScope.launch {
            try {
                //  Fase 1: recolher notas e chamar a Function 
                val alunosPayload = withContext(Dispatchers.IO) {
                    alunosList.map { aluno ->
                        val notasMap = notaRepository.getNotasByAlunoAndDisciplina(aluno.id, disciplinaId)
                        hashMapOf(
                            "nome"  to aluno.nome,
                            "notas" to (0..17).map { idx -> notasMap[idx] ?: "" }
                        )
                    }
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
                val map    = result.getData() as Map<String, Any>
                val base64 = map["base64"] as String

                // Guardar bytes em memória antes de abrir o picker
                bytesPendentes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)

                //  Fase 2: picker — professor escolhe onde guardar 
                if (formato == "xlsx") {
                    escolherLocalExcel.launch(nomeFicheiro)
                } else {
                    escolherLocalWord.launch(nomeFicheiro)
                }

            } catch (e: Exception) {
                Log.e("NotaActivity", "Erro baixarCadernetaRemota formato=$formato", e)
                bytesPendentes = null
                Toast.makeText(
                    this@NotaActivity,
                    "Erro ao gerar ficheiro: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    //  Grava os bytes no Uri que o professor escolheu 
    private fun gravarBytesNoUri(uri: Uri, bytes: ByteArray?, tipo: String) {
        if (bytes == null) return
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }
                Toast.makeText(this@NotaActivity, "$tipo guardado com sucesso!", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.e("NotaActivity", "Erro ao gravar $tipo", e)
                Toast.makeText(this@NotaActivity, "Erro ao guardar: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ================================================================
    // ESTILOS — usa text_light para todo texto; drawables existentes
    // ================================================================
    private fun applyTopStyle(tv: TextView) {
        tv.apply {
            gravity = Gravity.CENTER
            setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.BOLD)
            setPadding(dpToPx(8), dpToPx(10), dpToPx(8), dpToPx(10))
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize = 13f
            setBackgroundResource(R.drawable.top)
        }
    }

    private fun applyBottomStyle(tv: TextView) {
        tv.apply {
            gravity = Gravity.CENTER
            setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.BOLD)
            setPadding(dpToPx(8), dpToPx(10), dpToPx(8), dpToPx(10))
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize = 12f
            setBackgroundResource(R.drawable.pottom)
        }
    }

    private fun applyInputCellStyle(et: EditText) {
        et.apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            gravity   = Gravity.CENTER
            setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.NORMAL)
            setPadding(dpToPx(4), dpToPx(8), dpToPx(4), dpToPx(8))
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize = 13f
            setBackgroundResource(R.drawable.border)
            filters = arrayOf(android.text.InputFilter.LengthFilter(4))
        }
    }

    private fun applyMacsMtCellStyle(tv: TextView) {
        tv.apply {
            gravity      = Gravity.CENTER
            setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.BOLD)
            setPadding(0, 0, 0, 0)
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize     = 13f
            isSingleLine = true
            maxLines     = 1
            ellipsize    = TextUtils.TruncateAt.END
            setBackgroundResource(R.drawable.mediasbgborder)
        }
    }

    private fun applyReadOnlyCellStyle(tv: TextView) {
        tv.apply {
            gravity = Gravity.CENTER
            setTypeface(ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold), Typeface.BOLD)
            setPadding(dpToPx(4), dpToPx(8), dpToPx(4), dpToPx(8))
            setTextColor(ContextCompat.getColor(context, R.color.color_text))
            textSize = 13f
            setBackgroundResource(R.drawable.border)
        }
    }

    // ================================================================
    // UTILS
    // ================================================================
    fun abreviarNomeCompleto(nome: String): String {
        val partes = nome.trim().split("\\s+".toRegex())
        return when {
            partes.size <= 2 -> nome
            else -> {
                val primeiro = partes.first()
                val ultimo   = partes.last()
                val meios    = partes.subList(1, partes.size - 1)
                    .joinToString(" ") { it.first().uppercaseChar() + "." }
                "$primeiro $meios $ultimo"
            }
        }
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density + 0.5f).toInt()

    private fun isLightMode(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uiMode = resources.configuration.uiMode
            (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) != android.content.res.Configuration.UI_MODE_NIGHT_YES
        } else {
            true
        }
    }
}
package com.ap.pautaa

import android.content.Intent
import android.widget.LinearLayout
import android.widget.HorizontalScrollView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.widget.NestedScrollView
import kotlin.math.round
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.annotation.SuppressLint
import android.graphics.Color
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
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import android.widget.FrameLayout
import androidx.appcompat.widget.Toolbar
import android.content.res.Configuration
import android.net.Uri
import android.text.TextUtils
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.repositorio.NotaRepository
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import android.view.Window
import android.widget.PopupMenu
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.res.ResourcesCompat

class NotaActivity : AppCompatActivity() {

    private lateinit var alunoHelper: AlunoHelper
    private lateinit var headerTable: TableLayout
    private lateinit var contentTable: TableLayout
    private val mediaFormatada = DecimalFormat("#0.0")
    private val editTextMap = mutableMapOf<Long, MutableList<EditText>>()
    private lateinit var notaRepository: NotaRepository
    private var turmaId: Long = -1L
    private var disciplinaId: Long = -1L
    private var disciplinaNome: String = ""
    private lateinit var alunosList: List<Aluno>
    private var alunoExpandidoId: Long = -1L
    private lateinit var mtHelper: MTHelper

    private var modoLancamentoRapidoAtivo = false
    private var dialogAtual: NotaTopSheetDialog? = null

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.notas_disciplina)

        headerTable = findViewById(R.id.headerTable)
        contentTable = findViewById(R.id.contentTable)
        notaRepository = NotaRepository(this)
        mtHelper = MTHelper(this)
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        turmaId = intent.getLongExtra("TURMA_ID", -1L)
        disciplinaId = intent.getLongExtra("DISCIPLINA_ID", -1L)
        disciplinaNome = intent.getStringExtra("nome") ?: "Disciplina"

        supportActionBar?.apply {
            title = "Notas - $disciplinaNome"
            setDisplayHomeAsUpEnabled(true)
        }

        if (turmaId == -1L || disciplinaId == -1L) {
            Toast.makeText(this, "Erro ao carregar a turma ou disciplina", Toast.LENGTH_SHORT)
                .show()
            finish()
            return
        }

        alunoHelper = AlunoHelper(this)
        val alunos = alunoHelper.getAlunosByTurma(turmaId).sortedBy { it.nome }
        alunosList = alunos

        montarCabecalho()
        montarLinhas(alunos)

        lifecycleScope.launch {
            carregarDadosSalvos(alunos)
        }

        applyThemeToNotaActivity(isLightMode())
        changeStatusBarColor(isLightMode())
    }

    private fun isLightMode(): Boolean {
        val nightModeFlags = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightModeFlags != Configuration.UI_MODE_NIGHT_YES
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_notas, menu)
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
                        "Ensino Primário" -> {
                            val intent = Intent(this, F::class.java)
                            startActivity(intent)
                            true
                        }
                        "Ensino Secundário" -> {
                            val intent = Intent(this, F::class.java)
                            startActivity(intent)
                            true
                        }
                        else -> false
                    }
                }
                popup.show()
                return true
            }
            R.id.modo_rapido -> {
                toggleModoLancamentoRapido()
                true
            }
            R.id.action_export_pdf -> {
                exportarNotasParaPdf()
                true
            }
            android.R.id.home -> {
                onBackPressed()
                true
            }
        }
        return super.onOptionsItemSelected(item)
    }


    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }

    private fun montarCabecalho() {
        val headerRow = TableRow(this)
        headerRow.setBackgroundResource(if (isLightMode()) R.drawable.border else R.drawable.border2)

        val numeroHeader = TextView(this).apply {
            text = "Nº"
            bottom(this, false)
            layoutParams = TableRow.LayoutParams().apply {
                width = dpToPx(50)
            }
        }
        headerRow.addView(numeroHeader)

        val nomeHeader = TextView(this).apply {
            text = "Nome Do Aluno"
            bottom(this, false)
            layoutParams = TableRow.LayoutParams().apply {
                width = dpToPx(200)
            }
        }
        headerRow.addView(nomeHeader)

        repeat(3) {
            val campos = listOf("1ºACS", "2ºACS", "3ºACS", "MACS", "AT", "MT")
            for (campo in campos) {
                val cell = TextView(this).apply {
                    text = campo
                    applyHeaderStyle(this, false)
                    layoutParams = TableRow.LayoutParams().apply {
                        width = dpToPx(70)
                    }
                }
                headerRow.addView(cell)
            }
        }

        val mediaFinal = TextView(this).apply {
            text = "MF"
            bottom(this, false)
            layoutParams = TableRow.LayoutParams().apply {
                width = dpToPx(70)
            }
        }
        headerRow.addView(mediaFinal)

        headerTable.addView(headerRow)
    }

    private fun montarLinhas(alunos: List<Aluno>) {
        contentTable.removeAllViews()
        editTextMap.clear()

        for ((index, aluno) in alunos.withIndex()) {
            val row = TableRow(this).apply {
                id = View.generateViewId()
                tag = "row_${aluno.id}"
                setPadding(0, 0, 0, 0)
                setBackgroundColor(
                    if (index % 2 == 0)
                        ContextCompat.getColor(this@NotaActivity, R.color.mpesaRed)
                    else
                        ContextCompat.getColor(this@NotaActivity, R.color.color_primary)
                )
            }

            // NÚMERO DO ALUNO COM PROGRESSO
            val numeroContainer = FrameLayout(this).apply {
                layoutParams = TableRow.LayoutParams(
                    dpToPx(50),
                    dpToPx(50)
                )
                setBackgroundResource(
                    if (isLightMode()) R.drawable.border else R.drawable.border2
                )
            }

            val circularProgress = CircularProgressView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    dpToPx(30),
                    dpToPx(30)
                ).apply {
                    gravity = Gravity.CENTER
                }
                tag = "progress_${aluno.id}"
            }

            val numeroTextView = TextView(this).apply {
                text = (index + 1).toString()
                gravity = Gravity.CENTER
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
                textSize = 14f
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                ).apply {
                    gravity = Gravity.CENTER
                }
                tag = "numero_${aluno.id}"
            }

            numeroContainer.addView(circularProgress)
            numeroContainer.addView(numeroTextView)
            row.addView(numeroContainer)

            // NOME DO ALUNO
            val nomeTextView = TextView(this).apply {
                text = abreviarNomeCompleto(aluno.nome ?: "")
                applyNameCellStyle(this)
                layoutParams = TableRow.LayoutParams(
                    dpToPx(200),
                    dpToPx(50)
                )
                setOnClickListener {
                    toggleNotasVisibility(aluno.id)
                }
            }
            row.addView(nomeTextView)

            // CONTAINER DAS NOTAS
            val notasContainer = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                visibility = View.GONE
                layoutParams = TableRow.LayoutParams(
                    TableRow.LayoutParams.MATCH_PARENT,
                    TableRow.LayoutParams.WRAP_CONTENT
                )
                tag = "container_${aluno.id}"
            }

            val editTextList = mutableListOf<EditText>()
            editTextMap[aluno.id] = editTextList

            // CAMPOS 0 ATÉ 17
            for (i in 0..17) {
                val isMacs = i == 3 || i == 9 || i == 15
                val isMt = i == 5 || i == 11 || i == 17

                if (isMacs || isMt) {
                    // MACS ou MT (TextView)
                    val textView = TextView(this).apply {
                        tag = "${aluno.id}_$i"
                        if (isMacs) {
                            applyMacsCellStyle(this)
                            isSingleLine = true
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        } else {
                            applyMtCellStyle(this)
                        }
                        layoutParams = TableRow.LayoutParams(
                            dpToPx(70),
                            dpToPx(50)
                        )
                    }
                    notasContainer.addView(textView)

                    // EditText invisível para persistência
                    val hiddenEditText = EditText(this).apply {
                        visibility = View.GONE
                        tag = "hidden_${aluno.id}_$i"
                        addTextChangedListener(createTextWatcher(aluno.id, i))
                    }
                    editTextList.add(hiddenEditText)
                } else {
                    // CAMPOS EDITÁVEIS (ACS, AT, etc)
                    val editText = EditText(this).apply {
                        applyInputCellStyle(this)
                        tag = "${aluno.id}_$i"
                        addTextChangedListener(createTextWatcher(aluno.id, i))
                        onFocusChangeListener = createFocusChangeListener(aluno.id, i)

                        setOnClickListener {
                            if (modoLancamentoRapidoAtivo) {
                                mostrarTopSheet(aluno.id, i)
                            }
                        }
                        layoutParams = TableRow.LayoutParams(
                            dpToPx(70),
                            dpToPx(50)
                        )
                    }
                    editTextList.add(editText)
                    notasContainer.addView(editText)
                }
            }

            // MÉDIA GERAL
            val mediaGeralView = TextView(this).apply {
                text = "-"
                tag = "mediaGeral_${aluno.id}"
                applyReadOnlyCellStyle(this)
                layoutParams = TableRow.LayoutParams(
                    dpToPx(70),
                    dpToPx(50)
                )
            }

            row.addView(notasContainer)
            row.addView(mediaGeralView)
            contentTable.addView(row)
        }
    }

    private fun toggleNotasVisibility(alunoId: Long) {
        if (alunoExpandidoId != -1L && alunoExpandidoId != alunoId) {
            val containerAnterior = contentTable.findViewWithTag<LinearLayout>("container_${alunoExpandidoId}")
            containerAnterior?.visibility = View.GONE
        }

        val notasContainer = contentTable.findViewWithTag<LinearLayout>("container_${alunoId}")
        if (notasContainer != null) {
            if (notasContainer.visibility == View.VISIBLE) {
                notasContainer.visibility = View.GONE
                alunoExpandidoId = -1L
            } else {
                notasContainer.visibility = View.VISIBLE
                alunoExpandidoId = alunoId
            }
        }
    }

    private fun toggleModoLancamentoRapido() {
        modoLancamentoRapidoAtivo = !modoLancamentoRapidoAtivo
        val mensagem = if (modoLancamentoRapidoAtivo) {
            "Modo Lançamento Rápido ATIVADO"
        } else {
            "Modo Lançamento Rápido DESATIVADO"
        }
        Toast.makeText(this, mensagem, Toast.LENGTH_SHORT).show()
    }

    private fun mostrarTopSheet(alunoId: Long, fieldIndex: Int) {
        val indiceTrimestre = fieldIndex % 6
        val isCampoEditavel = indiceTrimestre in listOf(0, 1, 2, 4)
        if (!isCampoEditavel) return

        if (dialogAtual?.isShowing == true) return

        val alunoIndex = alunosList.indexOfFirst { it.id == alunoId }
        if (alunoIndex == -1) return

        val trimestre = when {
            fieldIndex < 6 -> 1
            fieldIndex < 12 -> 2
            else -> 3
        }

        dialogAtual = NotaTopSheetDialog(
            this,
            alunoIndex,
            alunosList,
            trimestre,
            fieldIndex,
            onSaveNota = { alunoIdSave, fieldIdx, valor ->
                lifecycleScope.launch {
                    notaRepository.saveNota(alunoIdSave, disciplinaId, fieldIdx, valor)
                    val editTextList = editTextMap[alunoIdSave]
                    if (editTextList != null && fieldIdx < editTextList.size) {
                        editTextList[fieldIdx].setText(valor)
                    }
                    val trimestreCalc = when {
                        fieldIdx < 6 -> 1
                        fieldIdx < 12 -> 2
                        else -> 3
                    }
                    calcularMACS(alunoIdSave, trimestreCalc)
                    calcularMT(alunoIdSave, trimestreCalc)
                    calcularMediaGeral(alunoIdSave)
                    atualizarProgressBar(alunoIdSave)
                }
            },
            onLoadNota = { alunoIdLoad, fieldIdx ->
                editTextMap[alunoIdLoad]?.getOrNull(fieldIdx)?.text?.toString()
            },
            onDismiss = {
                dialogAtual = null
            }
        )
        dialogAtual?.show()
    }

    private fun createFocusChangeListener(alunoId: Long, fieldIndex: Int): View.OnFocusChangeListener {
        return View.OnFocusChangeListener { v, hasFocus ->
            if (!hasFocus) {
                val editText = v as EditText
                val value = editText.text.toString().trim()
                lifecycleScope.launch {
                    notaRepository.saveNota(alunoId, disciplinaId, fieldIndex, value)
                    Log.d("NotaActivity", "Saved data for aluno $alunoId, disciplina $disciplinaId, field $fieldIndex, value: $value")
                }
            }
        }
    }

    private suspend fun carregarDadosSalvos(alunos: List<Aluno>) {
        for (aluno in alunos) {
            val editTextList = editTextMap[aluno.id] ?: continue
            val notasMap = notaRepository.getNotasByAlunoAndDisciplina(aluno.id, disciplinaId)

            for ((campoIndice, valor) in notasMap) {
                if (campoIndice in 0..17 && campoIndice < editTextList.size) {
                    val editText = editTextList[campoIndice]
                    if (campoIndice in listOf(3, 9, 15, 5, 11, 17)) {
                        val textView = contentTable.findViewWithTag<TextView>("${aluno.id}_$campoIndice")
                        textView?.text = valor
                    }
                    editText.setText(valor)
                }
            }

            for (i in 0..2) {
                calcularMACS(aluno.id, i + 1)
                calcularMT(aluno.id, i + 1)
            }
            calcularMediaGeral(aluno.id)
            atualizarProgressBar(aluno.id)
        }
    }

    private fun createTextWatcher(alunoId: Long, fieldIndex: Int): TextWatcher {
        return object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable) {
                try {
                    val trimestre = when {
                        fieldIndex < 6 -> 1
                        fieldIndex < 12 -> 2
                        else -> 3
                    }

                    val isACS = when (trimestre) {
                        1 -> fieldIndex in 0..2
                        2 -> fieldIndex in 6..8
                        3 -> fieldIndex in 12..14
                        else -> false
                    }

                    val isMACSouAP = when (trimestre) {
                        1 -> fieldIndex in 3..4
                        2 -> fieldIndex in 9..10
                        3 -> fieldIndex in 15..16
                        else -> false
                    }

                    if (isACS) calcularMACS(alunoId, trimestre)
                    if (isMACSouAP) calcularMT(alunoId, trimestre)
                    calcularMediaGeral(alunoId)
                    atualizarProgressBar(alunoId)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private fun atualizarProgressBar(alunoId: Long) {
        val editTextList = editTextMap[alunoId] ?: return
        val camposRelevantes = listOf(0, 1, 4, 6, 7, 10, 12, 13, 16)
        var camposPreenchidos = 0

        for (indice in camposRelevantes) {
            if (indice < editTextList.size) {
                val valor = editTextList[indice].text.toString().trim()
                if (valor.isNotEmpty()) camposPreenchidos++
            }
        }

        val totalCampos = camposRelevantes.size.toFloat()
        val progresso = camposPreenchidos.toFloat()
        val circularProgress = contentTable.findViewWithTag<CircularProgressView>("progress_${alunoId}")
        circularProgress?.setProgress(progresso, totalCampos)
    }

    private fun calcularMACS(alunoId: Long, trimestre: Int) {
        val editTextList = editTextMap[alunoId] ?: return
        try {
            val baseIndex = (trimestre - 1) * 6
            if (baseIndex + 3 >= editTextList.size) return

            val acs1 = editTextList[baseIndex].text.toString().toFloatOrNull()
            val acs2 = editTextList[baseIndex + 1].text.toString().toFloatOrNull()
            val acs3 = editTextList[baseIndex + 2].text.toString().toFloatOrNull()

            var soma = 0f
            var contador = 0
            acs1?.let { soma += it; contador++ }
            acs2?.let { soma += it; contador++ }
            acs3?.let { soma += it; contador++ }

            if (contador > 0) {
                val macs = soma / contador
                val macsFormatado = mediaFormatada.format(macs)
                editTextList[baseIndex + 3].setText(macsFormatado)

                val macsTextView = contentTable.findViewWithTag<TextView>("${alunoId}_${baseIndex + 3}")
                macsTextView?.text = macsFormatado

                lifecycleScope.launch {
                    notaRepository.saveNota(alunoId, disciplinaId, baseIndex + 3, macsFormatado)
                }
            } else {
                editTextList[baseIndex + 3].setText("")
                val macsTextView = contentTable.findViewWithTag<TextView>("${alunoId}_${baseIndex + 3}")
                macsTextView?.text = ""
                lifecycleScope.launch {
                    notaRepository.saveNota(alunoId, disciplinaId, baseIndex + 3, "")
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun calcularMT(alunoId: Long, trimestre: Int) {
        val editTextList = editTextMap[alunoId] ?: return
        try {
            val baseIndex = (trimestre - 1) * 6
            if (baseIndex + 5 >= editTextList.size) return

            val macsText = editTextList[baseIndex + 3].text.toString().trim()
            val apText = editTextList[baseIndex + 4].text.toString().trim()

            val macs = if (macsText.isEmpty()) 0f else {
                try { macsText.replace(",", ".").toFloat() }
                catch (e: NumberFormatException) { Log.e("NotaActivity", "Erro ao converter MACS: $macsText", e); 0f }
            }

            val ap = if (apText.isEmpty()) 0f else {
                try { apText.replace(",", ".").toFloat() }
                catch (e: NumberFormatException) { Log.e("NotaActivity", "Erro ao converter AP: $apText", e); 0f }
            }

            if (macsText.isEmpty() && apText.isEmpty()) {
                editTextList[baseIndex + 5].setText("")
                val mtTextView = contentTable.findViewWithTag<TextView>("${alunoId}_${baseIndex + 5}")
                mtTextView?.text = ""
                lifecycleScope.launch {
                    notaRepository.saveNota(alunoId, disciplinaId, baseIndex + 5, "")
                    val aluno = alunosList.find { it.id == alunoId }
                    aluno?.let {
                        mtHelper.atualizarMTTrimestre(
                            alunoId = alunoId,
                            alunoNome = it.nome,
                            turmaId = turmaId,
                            disciplinaId = disciplinaId,
                            disciplinaNome = disciplinaNome,
                            trimestre = trimestre,
                            valorMT = null
                        )
                    }
                }
                return
            }

            val primeiraParte = macs * 2f
            val segundaParte = ap
            val soma = primeiraParte + segundaParte
            val mt = soma / 3f
            val mtArredondado = round(mt)
            val mtFormatado = mediaFormatada.format(mtArredondado)

            editTextList[baseIndex + 5].setText(mtFormatado)
            val mtTextView = contentTable.findViewWithTag<TextView>("${alunoId}_${baseIndex + 5}")
            mtTextView?.text = mtFormatado

            lifecycleScope.launch {
                notaRepository.saveNota(alunoId, disciplinaId, baseIndex + 5, mtFormatado)
                val aluno = alunosList.find { it.id == alunoId }
                aluno?.let {
                    mtHelper.atualizarMTTrimestre(
                        alunoId = alunoId,
                        alunoNome = it.nome,
                        turmaId = turmaId,
                        disciplinaId = disciplinaId,
                        disciplinaNome = disciplinaNome,
                        trimestre = trimestre,
                        valorMT = mtArredondado
                    )
                }
            }
            calcularMediaGeral(alunoId)
        } catch (e: Exception) {
            Log.e("NotaActivity", "Erro ao calcular MT para aluno $alunoId, trimestre $trimestre", e)
        }
    }

    private fun calcularMediaGeral(alunoId: Long) {
        val editTextList = editTextMap[alunoId] ?: return
        try {
            if (editTextList.size < 18) {
                Log.w("NotaActivity", "Lista de EditText muito pequena para aluno $alunoId: ${editTextList.size} elementos")
                return
            }

            val mt1Text = editTextList[5].text.toString().trim()
            val mt2Text = editTextList[11].text.toString().trim()
            val mt3Text = editTextList[17].text.toString().trim()

            val mt1 = if (mt1Text.isEmpty()) 0f else {
                try { mt1Text.replace(",", ".").toFloat() }
                catch (e: NumberFormatException) { Log.e("NotaActivity", "Erro ao converter MT1: $mt1Text", e); 0f }
            }

            val mt2 = if (mt2Text.isEmpty()) 0f else {
                try { mt2Text.replace(",", ".").toFloat() }
                catch (e: NumberFormatException) { Log.e("NotaActivity", "Erro ao converter MT2: $mt2Text", e); 0f }
            }

            val mt3 = if (mt3Text.isEmpty()) 0f else {
                try { mt3Text.replace(",", ".").toFloat() }
                catch (e: NumberFormatException) { Log.e("NotaActivity", "Erro ao converter MT3: $mt3Text", e); 0f }
            }

            var divisor = 0
            if (mt1Text.isNotEmpty()) divisor += 1
            if (mt2Text.isNotEmpty()) divisor += 1
            if (mt3Text.isNotEmpty()) divisor += 1

            val mediaGeralView = contentTable.findViewWithTag<TextView>("mediaGeral_$alunoId")
            if (mediaGeralView == null) {
                Log.e("NotaActivity", "TextView da média geral não encontrado para aluno $alunoId")
                return
            }

            if (divisor > 0) {
                val mediaGeral = (mt1 + mt2 + mt3) / divisor
                val mediaGeralArredondada = round(mediaGeral)
                val mediaGeralFormatada = mediaFormatada.format(mediaGeralArredondada)
                mediaGeralView.text = mediaGeralFormatada
                mediaGeralView.setTextColor(if (mediaGeralArredondada < 10f) Color.RED else Color.rgb(0, 128, 0))
            } else {
                mediaGeralView.text = "-"
                mediaGeralView.setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            }
        } catch (e: Exception) {
            Log.e("NotaActivity", "Erro ao calcular média geral para aluno $alunoId", e)
            val mediaGeralView = contentTable.findViewWithTag<TextView>("mediaGeral_$alunoId")
            mediaGeralView?.text = "-"
            mediaGeralView?.setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
        }
    }

    private fun applyHeaderStyle(textView: TextView, isPrimary: Boolean) {
        textView.apply {
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setPadding(dpToPx(8), dpToPx(12), dpToPx(8), dpToPx(12))
            setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            typeface = ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold)
            if (isPrimary) {
                setBackgroundResource(if (isLightMode()) R.drawable.border else R.drawable.border2)
                textSize = 14f
            } else {
                setBackgroundResource(if (isLightMode()) R.drawable.border else R.drawable.border2)
                textSize = 12f
            }
        }
    }

    private fun applyNameCellStyle(textView: TextView) {
        textView.apply {
            gravity = Gravity.CENTER_VERTICAL
            setTypeface(null, Typeface.NORMAL)
            setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8))
            setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            typeface = ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold)
            textSize = 14f
            isClickable = true
            isFocusable = true
            setBackgroundResource(if (isLightMode()) R.drawable.border else R.drawable.border2)
        }
    }

    private fun applyInputCellStyle(editText: EditText) {
        editText.apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            gravity = Gravity.CENTER_VERTICAL
            setTypeface(null, Typeface.NORMAL)
            setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8))
            typeface = ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold)
            setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            textSize = 14f
            setBackgroundResource(if (isLightMode()) R.drawable.border else R.drawable.border2)
            filters = arrayOf(android.text.InputFilter.LengthFilter(4))
        }
    }

    private fun applyReadOnlyCellStyle(textView: TextView) {
        textView.apply {
            gravity = Gravity.CENTER
            setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8))
            setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            typeface = ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setBackgroundResource(if (isLightMode()) R.drawable.border else R.drawable.border2)
        }
    }

    private fun applyMacsCellStyle(cell: TextView) {
        cell.apply {
            setBackgroundResource(R.drawable.mediasbgborder)
            setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            setPadding(0, 0, 0, 0)
            gravity = Gravity.CENTER
            isSingleLine = true
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            textSize = 14f
        }
    }

    private fun applyMtCellStyle(cell: TextView) {
        cell.apply {
            setBackgroundResource(R.drawable.mediasbgborder)
            setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            setPadding(0, 0, 0, 0)
            gravity = Gravity.CENTER
            isSingleLine = true
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            textSize = 14f
        }
    }

    private fun top(textView: TextView, isPrimary: Boolean) {
        textView.apply {
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setPadding(dpToPx(8), dpToPx(12), dpToPx(8), dpToPx(12))
            setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            typeface = ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold)
            if (isPrimary) {
                setBackgroundResource(if (isLightMode()) R.drawable.top else R.drawable.topblack)
                textSize = 14f
            } else {
                setBackgroundResource(if (isLightMode()) R.drawable.top else R.drawable.topblack)
                textSize = 12f
            }
        }
    }

    private fun bottom(textView: TextView, isPrimary: Boolean) {
        textView.apply {
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setPadding(dpToPx(8), dpToPx(12), dpToPx(8), dpToPx(12))
            typeface = ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold)
            setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            if (isPrimary) {
                setBackgroundResource(if (isLightMode()) R.drawable.pottom else R.drawable.bottomblack)
                textSize = 14f
            } else {
                setBackgroundResource(if (isLightMode()) R.drawable.pottom else R.drawable.bottomblack)
                textSize = 12f
            }
        }
    }

    private fun dpToPx(dp: Int): Int {
        val scale = resources.displayMetrics.density
        return (dp * scale + 0.5f).toInt()
    }

    private fun applyThemeToNotaActivity(isLightMode: Boolean) {
        val rootLayout = findViewById<ConstraintLayout>(R.id.root_layout)
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        val horizontalScrollView = findViewById<HorizontalScrollView>(R.id.horizontalScrollView)
        val headerTable = findViewById<TableLayout>(R.id.headerTable)
        val verticalScrollView = findViewById<NestedScrollView>(R.id.verticalScrollView)
        val contentTable = findViewById<TableLayout>(R.id.contentTable)

        val backgroundColor = ContextCompat.getColor(this, if (isLightMode) R.color.branco else R.color.black)
        val toolbarColor = ContextCompat.getColor(this, if (isLightMode) R.color.color_primary else R.color.black)
        val headerBgColor = ContextCompat.getColor(this, if (isLightMode) R.color.branco else R.color.black)
        val textColor = ContextCompat.getColor(this, if (isLightMode) R.color.black else R.color.branco)

        rootLayout.setBackgroundColor(backgroundColor)
        toolbar.setBackgroundColor(toolbarColor)
        toolbar.setTitleTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
        horizontalScrollView.setBackgroundColor(backgroundColor)
        verticalScrollView.setBackgroundColor(backgroundColor)
        headerTable.setBackgroundColor(headerBgColor)
        contentTable.setBackgroundColor(backgroundColor)

        updateTableTextColors(headerTable, textColor)
        updateTableTextColors(contentTable, textColor)
    }

    private fun updateTableTextColors(table: TableLayout, textColor: Int) {
        for (i in 0 until table.childCount) {
            val row = table.getChildAt(i)
            if (row is TableRow) {
                for (j in 0 until row.childCount) {
                    val view = row.getChildAt(j)
                    if (view is TextView) {
                        view.setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
                    }
                }
            }
        }
    }

    private fun changeStatusBarColor(isLightMode: Boolean) {
        val window: Window = window
        if (isLightMode) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_primary)
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        } else {
            window.statusBarColor = ContextCompat.getColor(this, R.color.black)
            window.decorView.systemUiVisibility = 0
        }
    }

    private val cadernetaLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { gerarPdfCaderneta(it) }
    }

    private fun exportarNotasParaPdf() {
        val nomeArquivo = "Caderneta${disciplinaNome.replace(" ", "")}_${System.currentTimeMillis()}.pdf"
        cadernetaLauncher.launch(nomeArquivo)
    }

    private fun gerarPdfCaderneta(uri: Uri) {
        lifecycleScope.launch {
            try {
                val document = Document(PageSize.A4.rotate())
                contentResolver.openOutputStream(uri)?.use { outputStream ->
                    val writer = PdfWriter.getInstance(document, outputStream)
                    document.open()

                    val titleFont = Font(Font.FontFamily.HELVETICA, 18f, Font.BOLD, BaseColor(0, 102, 204))
                    val title = Paragraph("Notas - $disciplinaNome", titleFont)
                    title.alignment = Element.ALIGN_CENTER
                    title.spacingAfter = 20f
                    document.add(title)

                    val infoFont = Font(Font.FontFamily.HELVETICA, 12f, Font.NORMAL)
                    val info = Paragraph(
                        "Turma: $turmaId - Data: ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())}",
                        infoFont
                    )
                    info.alignment = Element.ALIGN_CENTER
                    info.spacingAfter = 20f
                    document.add(info)

                    val table = PdfPTable(21)
                    table.widthPercentage = 100f

                    val columnWidths = FloatArray(21)
                    columnWidths[0] = 0.7f
                    columnWidths[1] = 3.5f
                    for (i in 2..19) {
                        columnWidths[i] = 0.8f
                    }
                    columnWidths[20] = 1.2f
                    table.setWidths(columnWidths)

                    val headerFont = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, BaseColor.WHITE)
                    val subHeaderFont = Font(Font.FontFamily.HELVETICA, 8f, Font.BOLD, BaseColor.WHITE)
                    val normalFont = Font(Font.FontFamily.HELVETICA, 8f, Font.NORMAL)
                    val highlightFont = Font(Font.FontFamily.HELVETICA, 8f, Font.BOLD)

                    // Cabeçalho principal
                    val cellNo = PdfPCell(Phrase("Nº", headerFont)).apply {
                        backgroundColor = BaseColor(44, 62, 80)
                        horizontalAlignment = Element.ALIGN_CENTER
                        verticalAlignment = Element.ALIGN_MIDDLE
                        rowspan = 2
                        paddingTop = 8f
                        paddingBottom = 8f
                    }
                    table.addCell(cellNo)

                    val cellNome = PdfPCell(Phrase("Aluno", headerFont)).apply {
                        backgroundColor = BaseColor(44, 62, 80)
                        horizontalAlignment = Element.ALIGN_CENTER
                        verticalAlignment = Element.ALIGN_MIDDLE
                        rowspan = 2
                        paddingTop = 8f
                        paddingBottom = 8f
                    }
                    table.addCell(cellNome)

                    // Trimestres
                    val trimestres = listOf("1º Trimestre", "2º Trimestre", "3º Trimestre")
                    for (trimestre in trimestres) {
                        val cellTri = PdfPCell(Phrase(trimestre, headerFont)).apply {
                            backgroundColor = BaseColor(52, 152, 219)
                            horizontalAlignment = Element.ALIGN_CENTER
                            verticalAlignment = Element.ALIGN_MIDDLE
                            colspan = 6
                            paddingTop = 8f
                            paddingBottom = 8f
                        }
                        table.addCell(cellTri)
                    }

                    val cellMF = PdfPCell(Phrase("MF", headerFont)).apply {
                        backgroundColor = BaseColor(44, 62, 80)
                        horizontalAlignment = Element.ALIGN_CENTER
                        verticalAlignment = Element.ALIGN_MIDDLE
                        rowspan = 2
                        paddingTop = 8f
                        paddingBottom = 8f
                    }
                    table.addCell(cellMF)

                    // Sub-cabeçalho
                    val camposNotas = arrayOf("1ºACS", "2ºACS", "3ºACS", "MACS", "AT", "MT")
                    repeat(3) {
                        for (campo in camposNotas) {
                            val cellSubHeader = PdfPCell(Phrase(campo, subHeaderFont)).apply {
                                backgroundColor = BaseColor(41, 128, 185)
                                horizontalAlignment = Element.ALIGN_CENTER
                                verticalAlignment = Element.ALIGN_MIDDLE
                                paddingTop = 5f
                                paddingBottom = 5f
                            }
                            table.addCell(cellSubHeader)
                        }
                    }

                    // Dados dos alunos
                    for ((index, aluno) in alunosList.withIndex()) {
                        val notasMap = notaRepository.getNotasByAlunoAndDisciplina(aluno.id, disciplinaId)

                        // Número
                        val cellNumero = PdfPCell(Phrase("${index + 1}", normalFont)).apply {
                            horizontalAlignment = Element.ALIGN_CENTER
                            verticalAlignment = Element.ALIGN_MIDDLE
                            backgroundColor = BaseColor(240, 240, 240)
                            paddingTop = 5f
                            paddingBottom = 5f
                        }
                        table.addCell(cellNumero)

                        // Nome
                        val cellAlunoNome = PdfPCell(Phrase(aluno.nome, normalFont)).apply {
                            horizontalAlignment = Element.ALIGN_LEFT
                            verticalAlignment = Element.ALIGN_MIDDLE
                            backgroundColor = BaseColor(240, 240, 240)
                            paddingLeft = 5f
                            paddingTop = 5f
                            paddingBottom = 5f
                            paddingRight = 5f
                        }
                        table.addCell(cellAlunoNome)

                        // Notas
                        for (i in 0..17) {
                            val nota = notasMap[i] ?: ""
                            val isCalculatedField = i % 6 == 3 || i % 6 == 5
                            val cellFont = if (isCalculatedField) highlightFont else normalFont
                            val cellBgColor = if (isCalculatedField) BaseColor(225, 225, 225) else BaseColor.WHITE

                            val cellNota = PdfPCell(Phrase(nota, cellFont)).apply {
                                horizontalAlignment = Element.ALIGN_CENTER
                                verticalAlignment = Element.ALIGN_MIDDLE
                                backgroundColor = cellBgColor
                                paddingTop = 5f
                                paddingBottom = 5f
                            }
                            table.addCell(cellNota)
                        }

                        // Média Geral
                        var mediaGeral = "-"
                        var textColor = BaseColor.BLACK
                        val mt1 = notasMap[5]?.replace(",", ".")?.toFloatOrNull() ?: 0f
                        val mt2 = notasMap[11]?.replace(",", ".")?.toFloatOrNull() ?: 0f
                        val mt3 = notasMap[17]?.replace(",", ".")?.toFloatOrNull() ?: 0f

                        var divisor = 0
                        if (notasMap[5]?.isNotEmpty() == true) divisor += 1
                        if (notasMap[11]?.isNotEmpty() == true) divisor += 1
                        if (notasMap[17]?.isNotEmpty() == true) divisor += 1

                        if (divisor > 0) {
                            val media = (mt1 + mt2 + mt3) / divisor
                            mediaGeral = mediaFormatada.format(media)
                            textColor = if (media < 10f) BaseColor.RED else BaseColor(0, 128, 0)
                        }

                        val mediaFont = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, textColor)
                        val cellMedia = PdfPCell(Phrase(mediaGeral, mediaFont)).apply {
                            horizontalAlignment = Element.ALIGN_CENTER
                            verticalAlignment = Element.ALIGN_MIDDLE
                            backgroundColor = BaseColor(225, 225, 225)
                            paddingTop = 5f
                            paddingBottom = 5f
                        }
                        table.addCell(cellMedia)
                    }

                    document.add(table)
                    document.close()
                }

                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@NotaActivity,
                        "PDF exportado com sucesso!",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@NotaActivity,
                        "Erro ao gerar PDF: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    fun abreviarNomeCompleto(nome: String): String {
        val partes = nome.trim().split("\\s+".toRegex())
        return when {
            partes.size <= 2 -> nome
            else -> {
                val primeiro = partes.first()
                val ultimo = partes.last()
                val meiosAbreviados = partes
                    .subList(1, partes.size - 1)
                    .joinToString(" ") { it.first().uppercaseChar() + "." }
                "$primeiro $meiosAbreviados $ultimo"
            }
        }
    }
}
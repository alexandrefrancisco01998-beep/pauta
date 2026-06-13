package com.ap.pautaa.sala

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
import android.widget.ProgressBar
import android.widget.FrameLayout
import androidx.appcompat.widget.Toolbar
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.text.InputFilter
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
import kotlinx.coroutines.tasks.await
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import android.view.Window
import android.widget.PopupMenu
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ap.pautaa.CircularProgressView
import com.ap.pautaa.F
import com.ap.pautaa.MTHelper
import com.ap.pautaa.R
import com.ap.pautaa.configuracoes.BaseActivity
import com.ap.pautaa.sala.SQL.AlunoHelper
import com.google.firebase.firestore.FirebaseFirestore

class NotaActivity : BaseActivity() {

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
    private lateinit var firestore: FirebaseFirestore
    private var salaId: String = ""
    private var disciplinaFirestoreId: String = ""

    private var modoLancamentoRapidoAtivo = false
    private var dialogAtual: NotaTopSheetDialog? = null

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.notas_disciplina)

        firestore = FirebaseFirestore.getInstance()
        headerTable = findViewById(R.id.headerTable)
        contentTable = findViewById(R.id.contentTable)
        notaRepository = NotaRepository(this)
        mtHelper = MTHelper(this)
        alunoHelper = AlunoHelper(this)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        turmaId = intent.getLongExtra("TURMA_ID", -1L)
        salaId = intent.getStringExtra("SALA_ID") ?: ""
        disciplinaId = intent.getLongExtra("DISCIPLINA_ID", -1L)
        disciplinaFirestoreId = intent.getStringExtra("FIRESTORE_ID") ?: ""
        disciplinaNome = intent.getStringExtra("nome") ?: "Disciplina"

        supportActionBar?.apply {
            title = "Notas - $disciplinaNome"
            setDisplayHomeAsUpEnabled(true)
        }

        applyThemeToNotaActivity(isLightMode())
        montarCabecalho()

        // FIX: bloco duplicado removido — cada ramo executa uma única vez
        if (salaId.isNotEmpty()) {
            carregarAlunosFirestore()
        } else {
            val alunos = alunoHelper.getAlunosBySalaId(salaId).sortedBy { it.nome }
            alunosList = alunos
            montarLinhas(alunos)
            lifecycleScope.launch { carregarDadosSalvos(alunos) }
        }

    }


    // ========== FIRESTORE ==========

    private fun carregarAlunosFirestore() {
        firestore.collection("salas")
            .document(salaId)
            .collection("alunos")
            .orderBy("nome")
            .get()
            .addOnSuccessListener { documents ->
                val alunos = documents.mapNotNull { doc ->
                    try {
                        Aluno(
                            id = doc.id.hashCode().toLong(),
                            nome = doc.getString("nome") ?: "",
                            genero = doc.getString("genero") ?: "Não definido",
                            idade = (doc.getLong("idade") ?: 0).toInt(),
                            turmaId = turmaId,
                            disciplinaId = disciplinaId,
                            firestoreId = doc.id
                        )
                    } catch (e: Exception) { null }
                }
                alunosList = alunos
                if (alunos.isEmpty()) {
                    Toast.makeText(this, "Nenhum aluno encontrado", Toast.LENGTH_SHORT).show()
                }
                montarLinhas(alunos)
                lifecycleScope.launch { carregarNotasFirestore(alunos) }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao carregar alunos: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // FIX: suspend com .await() real — não fica a processar eternamente
    private suspend fun carregarNotasFirestore(alunos: List<Aluno>) {
        for (aluno in alunos) {
            val firestoreId = aluno.firestoreId ?: continue
            try {
                val document = firestore.collection("salas")
                    .document(salaId)
                    .collection("alunos")
                    .document(firestoreId)
                    .collection("notas")
                    .document(disciplinaFirestoreId)
                    .get()
                    .await()

                if (!document.exists()) continue
                val editTextList = editTextMap[aluno.id] ?: continue

                withContext(Dispatchers.Main) {
                    for (i in 0..17) {
                        val valor = document.getString("campo_$i") ?: ""
                        if (valor.isNotEmpty() && i < editTextList.size) {
                            if (i in listOf(3, 9, 15, 5, 11, 17)) {
                                contentTable.findViewWithTag<TextView>("${aluno.id}_$i")?.text = valor
                            }
                            editTextList[i].setText(valor)
                        }
                    }
                    for (t in 1..3) {
                        calcularMACS(aluno.id, t)
                        calcularMT(aluno.id, t)
                    }
                    calcularMediaGeral(aluno.id)
                    atualizarProgressBar(aluno.id)
                }
            } catch (e: Exception) {
                Log.e("NotaActivity", "Erro ao carregar notas do aluno ${aluno.nome}: ${e.message}")
            }
        }
    }

    private fun salvarNotaFirestore(alunoId: Long, fieldIndex: Int, valor: String) {
        val aluno = alunosList.find { it.id == alunoId } ?: return
        val firestoreId = aluno.firestoreId ?: return
        firestore.collection("salas")
            .document(salaId)
            .collection("alunos")
            .document(firestoreId)
            .collection("notas")
            .document(disciplinaFirestoreId)
            .set(hashMapOf("campo_$fieldIndex" to valor), com.google.firebase.firestore.SetOptions.merge())
            .addOnSuccessListener {
                Log.d("NotaActivity", "Nota salva: aluno=$alunoId, campo=$fieldIndex, valor=$valor")
            }
            .addOnFailureListener { e ->
                Log.e("NotaActivity", "Erro ao salvar nota: ${e.message}")
                Toast.makeText(this, "Erro ao salvar nota", Toast.LENGTH_SHORT).show()
            }
    }

    // ========== CABEÇALHO ==========

    private fun montarCabecalho() {
        val agrupamentoRow = TableRow(this)

        agrupamentoRow.addView(TextView(this).apply {
            text = ""
            top(this, true)
            layoutParams = TableRow.LayoutParams().apply { span = 1; width = dpToPx(50) }
        })
        agrupamentoRow.addView(TextView(this).apply {
            text = ""
            top(this, true)
            layoutParams = TableRow.LayoutParams().apply { span = 1; width = dpToPx(200) }
        })
        listOf("1º Trimestre", "2º Trimestre", "3º Trimestre").forEach { tri ->
            agrupamentoRow.addView(TextView(this).apply {
                text = tri
                applyHeaderStyle(this, true)
                layoutParams = TableRow.LayoutParams().apply { span = 6; width = dpToPx(420) }
            })
        }
        agrupamentoRow.addView(TextView(this).apply {
            text = ""
            top(this, true)
            layoutParams = TableRow.LayoutParams().apply { width = dpToPx(70) }
        })
        headerTable.addView(agrupamentoRow)

        val headerRow = TableRow(this)
        headerRow.addView(TextView(this).apply {
            text = "Nº"
            bottom(this, false)
            layoutParams = TableRow.LayoutParams().apply { width = dpToPx(50) }
        })
        headerRow.addView(TextView(this).apply {
            text = "Nome Do Aluno"
            bottom(this, false)
            layoutParams = TableRow.LayoutParams().apply { width = dpToPx(200) }
        })
        repeat(3) {
            listOf("1ºACS", "2ºACS", "3ºACS", "MACS", "AT", "MT").forEach { campo ->
                headerRow.addView(TextView(this).apply {
                    text = campo
                    applyHeaderStyle(this, false)
                    layoutParams = TableRow.LayoutParams().apply { width = dpToPx(70) }
                })
            }
        }
        headerRow.addView(TextView(this).apply {
            text = "MF"
            bottom(this, false)
            layoutParams = TableRow.LayoutParams().apply { width = dpToPx(70) }
        })
        headerTable.addView(headerRow)
    }

    // ========== LINHAS ==========

    private fun montarLinhas(alunos: List<Aluno>) {
        contentTable.removeAllViews()
        editTextMap.clear()

        for ((index, aluno) in alunos.withIndex()) {
            val row = TableRow(this).apply {
                id = View.generateViewId()
                tag = "row_${aluno.id}"
                setPadding(0, 0, 0, 0)
                setBackgroundColor(
                    ContextCompat.getColor(
                        this@NotaActivity,
                        if (index % 2 == 0) R.color.color_surface else R.color.color_surface
                    )
                )
            }

            // Nº + progresso circular
            val numeroContainer = FrameLayout(this).apply {
                layoutParams = TableRow.LayoutParams(dpToPx(50), dpToPx(50))
                setBackgroundResource(if (isLightMode()) R.drawable.border else R.drawable.border2)
            }
            val circularProgress = CircularProgressView(this).apply {
                layoutParams = FrameLayout.LayoutParams(dpToPx(30), dpToPx(30)).apply {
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
                ).apply { gravity = Gravity.CENTER }
                tag = "numero_${aluno.id}"
            }
            numeroContainer.addView(circularProgress)
            numeroContainer.addView(numeroTextView)
            row.addView(numeroContainer)

            // Nome
            val nomeTextView = TextView(this).apply {
                text = abreviarNomeCompleto(aluno.nome ?: "")
                applyNameCellStyle(this)
                layoutParams = TableRow.LayoutParams(dpToPx(200), dpToPx(50))
                setOnClickListener { toggleNotasVisibility(aluno.id) }
            }
            row.addView(nomeTextView)

            // Container das notas (colapsado até clicar no nome)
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

            for (i in 0..17) {
                val isMacs = i == 3 || i == 9 || i == 15
                val isMt   = i == 5 || i == 11 || i == 17

                if (isMacs || isMt) {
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
                        layoutParams = TableRow.LayoutParams(dpToPx(70), dpToPx(50))
                    }
                    notasContainer.addView(textView)

                    val hiddenEditText = EditText(this).apply {
                        visibility = View.GONE
                        tag = "hidden_${aluno.id}_$i"
                        addTextChangedListener(createTextWatcher(aluno.id, i))
                    }
                    editTextList.add(hiddenEditText)

                } else {
                    // Campos editáveis — entrada directa + modo rápido
                    val editText = EditText(this).apply {
                        applyInputCellStyle(this)
                        tag = "${aluno.id}_$i"
                        addTextChangedListener(createTextWatcher(aluno.id, i))
                        onFocusChangeListener = createFocusChangeListener(aluno.id, i)
                        setOnClickListener {
                            if (modoLancamentoRapidoAtivo) mostrarTopSheet(aluno.id, i)
                        }
                        layoutParams = TableRow.LayoutParams(dpToPx(70), dpToPx(50))
                    }
                    editTextList.add(editText)
                    notasContainer.addView(editText)
                }
            }

            val mediaGeralView = TextView(this).apply {
                text = "-"
                tag = "mediaGeral_${aluno.id}"
                applyReadOnlyCellStyle(this)
                layoutParams = TableRow.LayoutParams(dpToPx(70), dpToPx(50))
            }

            row.addView(notasContainer)
            row.addView(mediaGeralView)
            contentTable.addView(row)
        }
    }

    private fun toggleNotasVisibility(alunoId: Long) {
        if (alunoExpandidoId != -1L && alunoExpandidoId != alunoId) {
            contentTable.findViewWithTag<LinearLayout>("container_$alunoExpandidoId")
                ?.visibility = View.GONE
        }
        val notasContainer = contentTable.findViewWithTag<LinearLayout>("container_$alunoId")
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

    // ========== MODO RÁPIDO / TOP SHEET ==========

    private fun toggleModoLancamentoRapido() {
        modoLancamentoRapidoAtivo = !modoLancamentoRapidoAtivo
        val msg = if (modoLancamentoRapidoAtivo)
            "Modo Lançamento Rápido ATIVADO"
        else
            "Modo Lançamento Rápido DESATIVADO"
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun mostrarTopSheet(alunoId: Long, fieldIndex: Int) {
        val indiceTrimestre = fieldIndex % 6
        val isCampoEditavel = indiceTrimestre in listOf(0, 1, 2, 4)
        if (!isCampoEditavel) return
        if (dialogAtual?.isShowing == true) return

        val alunoIndex = alunosList.indexOfFirst { it.id == alunoId }
        if (alunoIndex == -1) return

        val trimestre = when {
            fieldIndex < 6  -> 1
            fieldIndex < 12 -> 2
            else            -> 3
        }

        dialogAtual = NotaTopSheetDialog(
            this,
            alunoIndex,
            alunosList,
            trimestre,
            fieldIndex,
            onSaveNota = { alunoIdSave, fieldIdx, valor ->
                lifecycleScope.launch {
                    if (salaId.isNotEmpty()) {
                        salvarNotaFirestore(alunoIdSave, fieldIdx, valor)
                    } else {
                        notaRepository.saveNota(alunoIdSave, disciplinaId, fieldIdx, valor)
                    }
                    val editTextList = editTextMap[alunoIdSave]
                    if (editTextList != null && fieldIdx < editTextList.size) {
                        editTextList[fieldIdx].setText(valor)
                    }
                    val trimestreCalc = when {
                        fieldIdx < 6  -> 1
                        fieldIdx < 12 -> 2
                        else          -> 3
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
            onDismiss = { dialogAtual = null }
        )
        dialogAtual?.show()
    }

    // ========== LISTENERS ==========

    private fun createFocusChangeListener(alunoId: Long, fieldIndex: Int): View.OnFocusChangeListener {
        return View.OnFocusChangeListener { v, hasFocus ->
            if (!hasFocus) {
                val value = (v as EditText).text.toString().trim()
                lifecycleScope.launch {
                    if (salaId.isNotEmpty()) {
                        salvarNotaFirestore(alunoId, fieldIndex, value)
                    } else {
                        notaRepository.saveNota(alunoId, disciplinaId, fieldIndex, value)
                        Log.d("NotaActivity", "Saved: aluno=$alunoId field=$fieldIndex value=$value")
                    }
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
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    // ========== CÁLCULOS ==========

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

            // FIX: salva no Firestore ou SQLite conforme o modo
            lifecycleScope.launch {
                if (salaId.isNotEmpty()) {
                    salvarNotaFirestore(alunoId, base + 3, resultado)
                } else {
                    notaRepository.saveNota(alunoId, disciplinaId, base + 3, resultado)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun calcularMT(alunoId: Long, trimestre: Int) {
        val editTextList = editTextMap[alunoId] ?: return
        try {
            val base = (trimestre - 1) * 6
            if (base + 5 >= editTextList.size) return

            val macsText = editTextList[base + 3].text.toString().trim()
            val apText   = editTextList[base + 4].text.toString().trim()

            val macs = macsText.replace(",", ".").toFloatOrNull() ?: 0f
            val ap   = apText.replace(",", ".").toFloatOrNull() ?: 0f

            if (macsText.isEmpty() && apText.isEmpty()) {
                editTextList[base + 5].setText("")
                contentTable.findViewWithTag<TextView>("${alunoId}_${base + 5}")?.text = ""
                lifecycleScope.launch {
                    if (salaId.isNotEmpty()) {
                        salvarNotaFirestore(alunoId, base + 5, "")
                    } else {
                        notaRepository.saveNota(alunoId, disciplinaId, base + 5, "")
                    }
                    alunosList.find { it.id == alunoId }?.let {
                        mtHelper.atualizarMTTrimestre(alunoId, it.nome, turmaId, disciplinaId, disciplinaNome, trimestre, null)
                    }
                }
                return
            }

            val mt    = round((macs * 2f + ap) / 3f)
            val mtFmt = mediaFormatada.format(mt)

            editTextList[base + 5].setText(mtFmt)
            contentTable.findViewWithTag<TextView>("${alunoId}_${base + 5}")?.text = mtFmt

            // FIX: salva no Firestore ou SQLite conforme o modo
            lifecycleScope.launch {
                if (salaId.isNotEmpty()) {
                    salvarNotaFirestore(alunoId, base + 5, mtFmt)
                } else {
                    notaRepository.saveNota(alunoId, disciplinaId, base + 5, mtFmt)
                }
                alunosList.find { it.id == alunoId }?.let {
                    mtHelper.atualizarMTTrimestre(alunoId, it.nome, turmaId, disciplinaId, disciplinaNome, trimestre, mt)
                }
            }
            calcularMediaGeral(alunoId)
        } catch (e: Exception) {
            Log.e("NotaActivity", "Erro calcularMT aluno=$alunoId trimestre=$trimestre", e)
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

            val mediaGeralView = contentTable.findViewWithTag<TextView>("mediaGeral_$alunoId") ?: return

            if (div > 0) {
                val media = round((mt1 + mt2 + mt3) / div)
                mediaGeralView.text = mediaFormatada.format(media)
                mediaGeralView.setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            } else {
                mediaGeralView.text = "-"
                mediaGeralView.setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            }
        } catch (e: Exception) {
            Log.e("NotaActivity", "Erro calcularMediaGeral aluno=$alunoId", e)
            contentTable.findViewWithTag<TextView>("mediaGeral_$alunoId")?.text = "-"
        }
    }

    // ========== SQLITE ==========

    private suspend fun carregarDadosSalvos(alunos: List<Aluno>) {
        for (aluno in alunos) {
            val editTextList = editTextMap[aluno.id] ?: continue
            val notasMap = notaRepository.getNotasByAlunoAndDisciplina(aluno.id, disciplinaId)

            for ((campoIndice, valor) in notasMap) {
                if (campoIndice in 0..17 && campoIndice < editTextList.size) {
                    if (campoIndice in listOf(3, 9, 15, 5, 11, 17)) {
                        contentTable.findViewWithTag<TextView>("${aluno.id}_$campoIndice")?.text = valor
                    }
                    editTextList[campoIndice].setText(valor)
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

    // ========== MENU ==========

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
                        "Ensino Primário"   -> { startActivity(Intent(this, F::class.java)); true }
                        "Ensino Secundário" -> { startActivity(Intent(this, F::class.java)); true }
                        else -> false
                    }
                }
                popup.show()
                return true
            }
            R.id.modo_rapido -> {
                toggleModoLancamentoRapido()
                return true
            }
            R.id.action_export_pdf -> {
                exportarNotasParaPdf()
                return true
            }
            android.R.id.home -> {
                onBackPressed()
                return true
            }
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }

    // ========== PDF ==========

    private val Caderneta = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { CadernetaNo(it) } }

    private fun exportarNotasParaPdf() {
        val nome = "Caderneta${disciplinaNome.replace(" ", "")}_${System.currentTimeMillis()}.pdf"
        Caderneta.launch(nome)
    }


    private fun CadernetaNo(uri: Uri) {
        val progressDialog = android.app.ProgressDialog(this).apply {
            setTitle("A criar PDF")
            setMessage("A carregar notas...")
            isIndeterminate = false
            max = alunosList.size + 1
            setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL)
            setCancelable(false)
            show()
        }

        lifecycleScope.launch {
            try {
                // ── 1. Carregar notas ────────────────────────────────────────
                val notasMap = mutableMapOf<Long, List<String>>()

                if (salaId.isNotEmpty()) {
                    for ((i, aluno) in alunosList.withIndex()) {
                        withContext(Dispatchers.Main) {
                            progressDialog.setMessage("A carregar: ${aluno.nome}")
                            progressDialog.progress = i + 1
                        }
                        val firestoreId = aluno.firestoreId ?: continue
                        try {
                            val doc = firestore.collection("salas")
                                .document(salaId)
                                .collection("alunos")
                                .document(firestoreId)
                                .collection("notas")
                                .document(disciplinaFirestoreId)
                                .get()
                                .await()
                            notasMap[aluno.id] = (0..17).map { idx -> doc.getString("campo_$idx") ?: "" }
                        } catch (e: Exception) {
                            Log.e("NotaActivity", "Erro notas PDF aluno=${aluno.nome}", e)
                            notasMap[aluno.id] = List(18) { "" }
                        }
                    }
                } else {
                    for ((i, aluno) in alunosList.withIndex()) {
                        withContext(Dispatchers.Main) {
                            progressDialog.setMessage("A carregar: ${aluno.nome}")
                            progressDialog.progress = i + 1
                        }
                        val notasDb = notaRepository.getNotasByAlunoAndDisciplina(aluno.id, disciplinaId)
                        notasMap[aluno.id] = (0..17).map { idx -> notasDb[idx] ?: "" }
                    }
                }

                // ── 2. Criar PDF ─────────────────────────────────────────────
                withContext(Dispatchers.Main) {
                    progressDialog.setMessage("A criar PDF...")
                    progressDialog.progress = alunosList.size + 1
                }

                val document = Document(PageSize.A4)
                contentResolver.openOutputStream(uri)?.use { outputStream ->
                    PdfWriter.getInstance(document, outputStream)
                    document.open()

                    // ── Margens e fontes ─────────────────────────────────────
                    document.setMargins(30f, 30f, 30f, 30f)

                    val fonteTitulo    = Font(Font.FontFamily.HELVETICA, 16f, Font.BOLD,   BaseColor.BLACK)
                    val fonteSubtitulo = Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL, BaseColor(80, 80, 80))
                    val fonteCabecalho = Font(Font.FontFamily.HELVETICA, 9f,  Font.BOLD,   BaseColor.BLACK)
                    val fonteNormal    = Font(Font.FontFamily.HELVETICA, 8f,  Font.NORMAL, BaseColor.BLACK)
                    val fonteCalc      = Font(Font.FontFamily.HELVETICA, 8f,  Font.BOLD,   BaseColor.BLACK)
                    val fonteMF        = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD,   BaseColor.BLACK)

                    val BRANCO    = BaseColor.WHITE
                    val CINZA_CAB = BaseColor.WHITE
                    val CINZA_LIN = BaseColor.WHITE
                    val CINZA_CALC= BaseColor(235, 235, 235)

                    // ── Cabeçalho do documento ───────────────────────────────
                    // Linha separadora topo
                    val linhaTopo = PdfPTable(1).apply {
                        widthPercentage = 100f
                        addCell(PdfPCell().apply {
                            backgroundColor = BaseColor.BLACK
                            fixedHeight     = 3f
                            border          = PdfPCell.NO_BORDER
                        })
                    }
                    document.add(linhaTopo)

                    document.add(Paragraph("CADERNETA DE NOTAS", fonteTitulo).apply {
                        alignment    = Element.ALIGN_CENTER
                        spacingBefore = 10f
                        spacingAfter  = 4f
                    })
                    document.add(Paragraph(
                        "Disciplina: $disciplinaNome   |   Turma: $turmaId   |   Data: ${
                            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
                        }",
                        fonteSubtitulo
                    ).apply {
                        alignment    = Element.ALIGN_CENTER
                        spacingAfter = 4f
                    })

                    // Linha separadora baixo do cabeçalho
                    val linhaDiv = PdfPTable(1).apply {
                        widthPercentage = 100f
                        addCell(PdfPCell().apply {
                            backgroundColor = BaseColor(180, 180, 180)
                            fixedHeight     = 1f
                            border          = PdfPCell.NO_BORDER
                        })
                    }
                    document.add(linhaDiv)
                    document.add(Chunk.NEWLINE)

                    // ── Tabela de notas ──────────────────────────────────────
                    val table = PdfPTable(21).apply {
                        widthPercentage = 100f
                        val w = FloatArray(21)
                        w[0]  = 0.6f   // Nº
                        w[1]  = 3.2f   // Nome
                        for (i in 2..19) w[i] = 0.75f
                        w[20] = 1.1f   // MF
                        setWidths(w)
                        headerRows = 2
                    }

                    fun celCabecalho(
                        texto: String,
                        rowspan: Int = 1,
                        colspan: Int = 1,
                        bg: BaseColor = CINZA_CAB
                    ) = PdfPCell(Phrase(texto, fonteCabecalho)).apply {
                        backgroundColor     = bg
                        horizontalAlignment = Element.ALIGN_CENTER
                        verticalAlignment   = Element.ALIGN_MIDDLE
                        this.rowspan        = rowspan
                        this.colspan        = colspan
                        paddingTop          = 6f
                        paddingBottom       = 6f
                        borderColor         = BaseColor.BLACK
                        borderWidth         = 0.5f
                    }

                    // Linha 1 cabeçalho
                    table.addCell(celCabecalho("Nº",    rowspan = 2))
                    table.addCell(celCabecalho("Aluno", rowspan = 2))
                    table.addCell(celCabecalho("1º Trimestre", colspan = 6))
                    table.addCell(celCabecalho("2º Trimestre", colspan = 6))
                    table.addCell(celCabecalho("3º Trimestre", colspan = 6))
                    table.addCell(celCabecalho("MF",    rowspan = 2))

                    // Linha 2 cabeçalho
                    repeat(3) {
                        listOf("1ºACS", "2ºACS", "3ºACS", "MACS", "AT", "MT").forEach { campo ->
                            table.addCell(celCabecalho(campo))
                        }
                    }

                    // Linhas de dados
                    for ((index, aluno) in alunosList.withIndex()) {
                        val campos = notasMap[aluno.id] ?: List(18) { "" }
                        fun campo(i: Int) = campos.getOrElse(i) { "" }

                        val bgLinha = if (index % 2 == 0) BRANCO else CINZA_LIN

                        fun celDado(
                            texto: String,
                            fonte: Font = fonteNormal,
                            bg: BaseColor = bgLinha,
                            alinhamento: Int = Element.ALIGN_CENTER
                        ) = PdfPCell(Phrase(texto, fonte)).apply {
                            backgroundColor     = bg
                            horizontalAlignment = alinhamento
                            verticalAlignment   = Element.ALIGN_MIDDLE
                            paddingTop          = 5f
                            paddingBottom       = 5f
                            borderColor         = BaseColor(180, 180, 180)
                            borderWidth         = 0.4f
                        }

                        // Nº
                        table.addCell(celDado("${index + 1}"))

                        // Nome
                        table.addCell(celDado(
                            aluno.nome,
                            alinhamento = Element.ALIGN_LEFT
                        ).apply { paddingLeft = 5f })

                        // 18 campos
                        for (i in 0..17) {
                            val isCalc = i % 6 == 3 || i % 6 == 5
                            table.addCell(celDado(
                                campo(i),
                                fonte = if (isCalc) fonteCalc else fonteNormal,
                                bg    = if (isCalc) CINZA_CALC else bgLinha
                            ))
                        }

                        // MF
                        val mt1t = campo(5);  val mt1 = mt1t.replace(",", ".").toFloatOrNull() ?: 0f
                        val mt2t = campo(11); val mt2 = mt2t.replace(",", ".").toFloatOrNull() ?: 0f
                        val mt3t = campo(17); val mt3 = mt3t.replace(",", ".").toFloatOrNull() ?: 0f
                        var div = 0
                        if (mt1t.isNotEmpty()) div++
                        if (mt2t.isNotEmpty()) div++
                        if (mt3t.isNotEmpty()) div++

                        val (mediaGeral, corMF) = if (div > 0) {
                            val media = Math.round((mt1 + mt2 + mt3) / div).toFloat()
                            mediaFormatada.format(media) to
                                    if (media < 10f) BaseColor.RED else BaseColor(0, 100, 0)
                        } else {
                            "-" to BaseColor.BLACK
                        }

                        table.addCell(PdfPCell(
                            Phrase(mediaGeral, Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, corMF))
                        ).apply {
                            backgroundColor     = CINZA_CALC
                            horizontalAlignment = Element.ALIGN_CENTER
                            verticalAlignment   = Element.ALIGN_MIDDLE
                            paddingTop          = 5f; paddingBottom = 5f
                            borderColor         = BaseColor(180, 180, 180)
                            borderWidth         = 0.4f
                        })
                    }

                    document.add(table)

                    // ── Rodapé ───────────────────────────────────────────────
                    document.add(Chunk.NEWLINE)
                    val linhaRodape = PdfPTable(1).apply {
                        widthPercentage = 100f
                        addCell(PdfPCell().apply {
                            backgroundColor = BaseColor(180, 180, 180)
                            fixedHeight     = 1f
                            border          = PdfPCell.NO_BORDER
                        })
                    }
                    document.add(linhaRodape)
                    document.add(Paragraph(
                        "Documento criado por Pautaa  •  ${SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())}",
                        Font(Font.FontFamily.HELVETICA, 7f, Font.NORMAL, BaseColor(150, 150, 150))
                    ).apply {
                        alignment    = Element.ALIGN_RIGHT
                        spacingBefore = 4f
                    })

                    document.close()
                }

                withContext(Dispatchers.Main) {
                    progressDialog.dismiss()
                    Toast.makeText(this@NotaActivity, "PDF criado com sucesso!", Toast.LENGTH_LONG).show()
                }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    progressDialog.dismiss()
                    Toast.makeText(this@NotaActivity, "Erro ao criar PDF: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    } // ========== ESTILOS ==========

    private fun isLightMode(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uiMode = resources.configuration.uiMode
            (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) !=
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
        } else {
            true
        }
    }

    private fun applyHeaderStyle(textView: TextView, isPrimary: Boolean) {
        textView.apply {
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setPadding(dpToPx(8), dpToPx(12), dpToPx(8), dpToPx(12))
            setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            typeface = ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold)
            textSize = if (isPrimary) 14f else 12f
            setBackgroundResource(if (isLightMode()) R.drawable.border else R.drawable.border2)
        }
    }

    private fun top(textView: TextView, isPrimary: Boolean) {
        textView.apply {
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setPadding(dpToPx(8), dpToPx(12), dpToPx(8), dpToPx(12))
            setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            typeface = ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold)
            textSize = if (isPrimary) 14f else 12f
            setBackgroundResource(if (isLightMode()) R.drawable.top else R.drawable.topblack)
        }
    }

    private fun bottom(textView: TextView, isPrimary: Boolean) {
        textView.apply {
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setPadding(dpToPx(8), dpToPx(12), dpToPx(8), dpToPx(12))
            setTextColor(if (isLightMode()) Color.BLACK else Color.WHITE)
            typeface = ResourcesCompat.getFont(context, R.font.din_next_for_duolingo_bold)
            textSize = if (isPrimary) 14f else 12f
            setBackgroundResource(if (isLightMode()) R.drawable.pottom else R.drawable.bottomblack)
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
            filters = arrayOf(InputFilter.LengthFilter(4))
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

    private fun applyThemeToNotaActivity(isLightMode: Boolean) {
        val rootLayout           = findViewById<ConstraintLayout>(R.id.root_layout)
        val toolbar              = findViewById<Toolbar>(R.id.toolbar)
        val horizontalScrollView = findViewById<HorizontalScrollView>(R.id.horizontalScrollView)
        val headerTable          = findViewById<TableLayout>(R.id.headerTable)
        val verticalScrollView   = findViewById<NestedScrollView>(R.id.verticalScrollView)
        val contentTable         = findViewById<TableLayout>(R.id.contentTable)

        val bgColor      = ContextCompat.getColor(this, R.color.color_background)
        val toolbarColor = ContextCompat.getColor(this, R.color.color_surface)
        val headerBg     = ContextCompat.getColor(this, R.color.color_surface)

        rootLayout.setBackgroundColor(bgColor)
        toolbar.setBackgroundColor(toolbarColor)
        toolbar.setTitleTextColor(if (isLightMode) Color.BLACK else Color.WHITE)
        horizontalScrollView.setBackgroundColor(bgColor)
        verticalScrollView.setBackgroundColor(bgColor)
        headerTable.setBackgroundColor(headerBg)
        contentTable.setBackgroundColor(bgColor)

        updateTableTextColors(headerTable)
        updateTableTextColors(contentTable)
    }

    private fun updateTableTextColors(table: TableLayout) {
        val textColor = if (isLightMode()) Color.BLACK else Color.WHITE
        for (i in 0 until table.childCount) {
            val row = table.getChildAt(i)
            if (row is TableRow) {
                for (j in 0 until row.childCount) {
                    val view = row.getChildAt(j)
                    if (view is TextView) view.setTextColor(textColor)
                }
            }
        }
    }



    // ========== UTILITÁRIOS ==========

    fun abreviarNomeCompleto(nome: String): String {
        val partes = nome.trim().split("\\s+".toRegex())
        return when {
            partes.size <= 2 -> nome
            else -> {
                val primeiro = partes.first()
                val ultimo = partes.last()
                val meios = partes.subList(1, partes.size - 1)
                    .joinToString(" ") { it.first().uppercaseChar() + "." }
                "$primeiro $meios $ultimo"
            }
        }
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density + 0.5f).toInt()

    fun obterEstatisticasTurma(): Map<String, Any> =
        mtHelper.obterEstatisticasTurma(turmaId, disciplinaId)
}
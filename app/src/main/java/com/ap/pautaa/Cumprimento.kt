package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.ceil
import android.content.res.Configuration
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.material.appbar.MaterialToolbar

class Cumprimento : BaseActivity() {

    private var numClasses = 0
    private var numDisciplinas = 0
    private var disciplinaCounter = 1
    private var classeCounter = 1

    private lateinit var layoutEmptyState: LinearLayout
    private lateinit var scrollViewContainer: ScrollView
    private lateinit var layoutHeaderRow1: LinearLayout
    private lateinit var layoutHeaderRow2: LinearLayout
    private lateinit var layoutTableBody: LinearLayout
    private lateinit var layoutTableFooter: LinearLayout
    private lateinit var toolbar: MaterialToolbar
    private val disciplineRows = mutableListOf<LinearLayout>()
    private val classeHeaders = mutableListOf<EditText>()

    //  Helpers de cor que respondem automaticamente ao tema 

    private val isDark: Boolean
        get() = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES

    /** Fundo das células de dados */
    private val cellBg: Int
        get() = ContextCompat.getColor(this, R.color.color_surface)

    /** Texto principal (linhas de dados) */
    private val cellText: Int
        get() = ContextCompat.getColor(this, R.color.color_text)

    /** Hint dos EditTexts de número */
    private val cellHint: Int
        get() = ContextCompat.getColor(this, R.color.color_text_secondary)

    /** Fundo geral da Activity */
    private val activityBg: Int
        get() = ContextCompat.getColor(this, R.color.color_background)

    /** Fundo do ScrollView / tabela */
    private val scrollBg: Int
        get() = ContextCompat.getColor(this, R.color.color_surface)

    /** Cor primária verde — igual nos dois modos */
    private val primaryGreen: Int
        get() = ContextCompat.getColor(this, R.color.color_accent)

    companion object {
        private const val WRITE_EXTERNAL_STORAGE_REQUEST = 1001
    }

    //  Lifecycle 

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cumprimento)

        initViews()
        applyTheme()
        setupToolbar()
        setupClickListeners()

        // Estado inicial: 1 classe + 1 disciplina de exemplo
        addClasse()
        addDisciplina()
    }

    //  Init 

    private fun initViews() {
        layoutEmptyState    = findViewById(R.id.layoutEmptyState)
        scrollViewContainer = findViewById(R.id.scrollViewContainer)
        layoutHeaderRow1    = findViewById(R.id.layoutHeaderRow1)
        layoutHeaderRow2    = findViewById(R.id.layoutHeaderRow2)
        layoutTableBody     = findViewById(R.id.layoutTableBody)
        layoutTableFooter   = findViewById(R.id.layoutTableFooter)
        toolbar             = findViewById(R.id.toolbar)
    }

    private fun setupClickListeners() {
        findViewById<LinearLayout>(R.id.btnAdicionarDisciplina).setOnClickListener { addDisciplina() }
        findViewById<ExtendedFloatingActionButton>(R.id.fabBaixarMapa).setOnClickListener { exportToPDF() }
    }

    //  Tema 

    private fun applyTheme() {
        val statusColor = if (isDark) ContextCompat.getColor(this, R.color.color_primary_dark) else primaryGreen
        window.statusBarColor = statusColor

        // Ícones da status bar: brancos no dark, escuros no light
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = !isDark

        // Fundo geral
        findViewById<View>(R.id.totalContainer).setBackgroundColor(activityBg)

        // Toolbar
        toolbar.setBackgroundColor(statusColor)

        // ScrollView
        scrollViewContainer.setBackgroundColor(scrollBg)
    }

    //  Toolbar 

    private fun setupToolbar() {
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Nível de Cumprimento de Programas de Ensino"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }
    }

    //  Visibilidade da tabela 

    private fun updateTableVisibility() {
        if (numClasses > 0 && numDisciplinas > 0) {
            layoutEmptyState.visibility = View.GONE
            scrollViewContainer.visibility = View.VISIBLE
            calculateAllTotals()
        } else {
            layoutEmptyState.visibility = View.VISIBLE
            scrollViewContainer.visibility = View.GONE
        }
    }

    //  Disciplina 

    private fun addDisciplina() {
        numDisciplinas++
        val newRow = createDisciplinaRow()
        layoutTableBody.addView(newRow)
        disciplineRows.add(newRow)
        disciplinaCounter++
        updateTableVisibility()
    }

    private fun createDisciplinaRow(): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dpToPx(48))
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(cellBg)
        }

        // Célula do nome da disciplina
        val disciplinaContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(dpToPx(150), LinearLayout.LayoutParams.MATCH_PARENT)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(8), 0, dpToPx(4), 0)
            setBackgroundResource(R.drawable.cell_border)
        }
        val disciplinaEdit = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setText("Disciplina $disciplinaCounter")
            textSize = 14f
            setTextColor(cellText)
            setHintTextColor(cellHint)
            background = null
            gravity = Gravity.CENTER_VERTICAL
        }
        val removeButton = ImageButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(dpToPx(28), dpToPx(28))
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            background = null
            setColorFilter(primaryGreen)
            setOnClickListener { removeDisciplina(row) }
        }
        disciplinaContainer.addView(disciplinaEdit)
        disciplinaContainer.addView(removeButton)
        row.addView(disciplinaContainer)

        for (c in 1..numClasses) addClasseCellsToRow(row)
        addTotalCellsToRow(row)
        return row
    }

    private fun addClasseCellsToRow(row: LinearLayout) {
        row.addView(createCellContainer(createNumberEditText(), dpToPx(60)))
        row.addView(createCellContainer(createNumberEditText(), dpToPx(60)))
        row.addView(createCellContainer(TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dpToPx(60), LinearLayout.LayoutParams.MATCH_PARENT)
            text = "0%"; textSize = 14f; setTextColor(cellText)
            gravity = Gravity.CENTER
            // sem background — herda o fundo da linha
        }, dpToPx(60)))
    }

    private fun addTotalCellsToRow(row: LinearLayout) {
        listOf("0", "0", "0%").forEach { v ->
            row.addView(createCellContainer(TextView(this).apply {
                text = v; textSize = 14f; setTextColor(cellText)
                gravity = Gravity.CENTER
                // sem background — herda o fundo da linha
            }, dpToPx(60)))
        }
    }

    private fun createNumberEditText(): EditText = EditText(this).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)
        hint = "0"; textSize = 14f
        setTextColor(cellText); setHintTextColor(cellHint)
        gravity = Gravity.CENTER; background = null
        inputType = android.text.InputType.TYPE_CLASS_NUMBER
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { calculateAllTotals() }
        })
    }

    private fun createCellContainer(view: View, width: Int): LinearLayout = LinearLayout(this).apply {
        layoutParams = LinearLayout.LayoutParams(width, LinearLayout.LayoutParams.MATCH_PARENT)
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
        setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4))
        setBackgroundResource(R.drawable.cell_border)
        addView(view)
    }

    //  Classe 

    private fun addClasse() {
        numClasses++
        createTableHeaders()
        createTotalFooter()
        disciplineRows.forEach { row ->
            for (i in 0 until 3) {
                if (row.childCount > 1 + (numClasses - 1) * 3) row.removeViewAt(row.childCount - 1)
            }
            addClasseCellsToRow(row)
            addTotalCellsToRow(row)
        }
        classeCounter++
        updateTableVisibility()
    }

    //  Cabeçalhos 

    private fun createTableHeaders() {
        // Preserva filho 0 de cada linha (definido no XML):
        //   row1[0] = TextView "Disciplinas"
        //   row2[0] = btnAdicionarDisciplina
        while (layoutHeaderRow1.childCount > 1) layoutHeaderRow1.removeViewAt(layoutHeaderRow1.childCount - 1)
        while (layoutHeaderRow2.childCount > 1) layoutHeaderRow2.removeViewAt(layoutHeaderRow2.childCount - 1)
        classeHeaders.clear()

        //  Uma coluna por classe 
        for (i in 1..numClasses) {
            val isLast = i == numClasses

            // Row1: container HORIZONTAL — ocupa os 180dp da coluna sem altura extra
            val classeContainer = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dpToPx(180), LinearLayout.LayoutParams.MATCH_PARENT)
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(dpToPx(4), 0, dpToPx(2), 0)
                setBackgroundResource(R.drawable.cell_border_header)
            }
            val classeEdit = EditText(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setText("Classe $i"); textSize = 13f
                setTextColor(Color.WHITE)
                setHintTextColor(Color.argb(160, 255, 255, 255))
                background = null; gravity = Gravity.CENTER_VERTICAL
                setSingleLine(true)
            }
            // X pequeno e colado ao nome
            val removeClasseBtn = ImageButton(this).apply {
                layoutParams = LinearLayout.LayoutParams(dpToPx(16), dpToPx(16)).also {
                    it.marginEnd = if (isLast) dpToPx(2) else dpToPx(4)
                }
                setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
                background = null; setColorFilter(Color.WHITE)
                setOnClickListener { removeClasse(i) }
            }
            classeContainer.addView(classeEdit)
            classeContainer.addView(removeClasseBtn)

            // Na última classe: seta → maior, no extremo direito com margem
            if (isLast) {
                val addClasseIcon = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dpToPx(22), dpToPx(22)).also {
                        it.marginEnd = dpToPx(4)
                    }
                    setImageResource(android.R.drawable.arrow_down_float)
                    setColorFilter(Color.WHITE)
                    rotation = -90f
                    isClickable = true; isFocusable = true
                    background = ContextCompat.getDrawable(
                        this@Cumprimento, android.R.drawable.list_selector_background)
                    setOnClickListener { addClasse() }
                }
                classeContainer.addView(addClasseIcon)
            }

            layoutHeaderRow1.addView(classeContainer)
            classeHeaders.add(classeEdit)

            // Row2: AP / AD / % (3 × 60dp = 180dp, alinha com a coluna)
            listOf("AP", "AD", "%").forEach { sub ->
                layoutHeaderRow2.addView(TextView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dpToPx(60), LinearLayout.LayoutParams.MATCH_PARENT)
                    text = sub; textSize = 12f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
                    setBackgroundResource(R.drawable.cell_border_header)
                })
            }
        }

        //  Separador visual entre última classe e TOTAIS 
        fun separador() = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dpToPx(2), LinearLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.argb(80, 255, 255, 255))
        }
        layoutHeaderRow1.addView(separador())
        layoutHeaderRow2.addView(separador())

        //  Coluna TOTAIS 
        layoutHeaderRow1.addView(TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dpToPx(180), LinearLayout.LayoutParams.MATCH_PARENT)
            text = "TOTAIS"; textSize = 14f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; setTypeface(null, Typeface.BOLD)
            setBackgroundResource(R.drawable.cell_border_header)
        })
        listOf("AP", "AD", "%").forEach { sub ->
            layoutHeaderRow2.addView(TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dpToPx(60), LinearLayout.LayoutParams.MATCH_PARENT)
                text = sub; textSize = 12f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.cell_border_header)
            })
        }
    }

    //  Rodapé 

    private fun createTotalFooter() {
        layoutTableFooter.removeAllViews()

        // Label "TOTAIS" — sempre verde/branco
        layoutTableFooter.addView(TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dpToPx(150), LinearLayout.LayoutParams.MATCH_PARENT)
            text = "TOTAIS"; textSize = 14f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; setBackgroundColor(primaryGreen)
        })

        // Células de valor — com cell_border igual às outras linhas
        repeat(numClasses + 1) {
            listOf("0", "0", "0%").forEach { v ->
                layoutTableFooter.addView(TextView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dpToPx(60), LinearLayout.LayoutParams.MATCH_PARENT)
                    text = v; textSize = 14f; setTextColor(cellText)
                    gravity = Gravity.CENTER
                    setBackgroundResource(R.drawable.cell_border)
                })
            }
        }
    }

    //  Remover 

    private fun removeDisciplina(row: LinearLayout) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.confirmar_remocao))
            .setMessage(getString(R.string.tem_certeza_que_deseja_remover_esta_disciplina))
            .setPositiveButton("Sim") { _, _ ->
                layoutTableBody.removeView(row); disciplineRows.remove(row)
                numDisciplinas--; updateTableVisibility()
            }.setNegativeButton("Não", null).show()
    }

    private fun removeClasse(classeIndex: Int) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.confirmar_remocao))
            .setMessage(getString(R.string.tem_certeza_que_deseja_remover_esta_classe))
            .setPositiveButton("Sim") { _, _ ->
                numClasses--
                disciplineRows.forEach { row ->
                    val start = 1 + (classeIndex - 1) * 3
                    for (j in 0 until 3) {
                        if (start < row.childCount - 3) row.removeViewAt(start)
                    }
                }
                createTableHeaders(); createTotalFooter(); calculateAllTotals()
                if (numClasses == 0) updateTableVisibility()
            }.setNegativeButton("Não", null).show()
    }

    //  Cálculo 

    private fun calculateAllTotals() {
        if (numClasses == 0 || numDisciplinas == 0) return
        val colAP = IntArray(numClasses); val colAD = IntArray(numClasses)

        disciplineRows.forEach { row ->
            var rAP = 0; var rAD = 0
            for (c in 0 until numClasses) {
                val ap  = ((row.getChildAt(1 + c * 3)     as LinearLayout).getChildAt(0) as EditText).text.toString().toIntOrNull() ?: 0
                val ad  = ((row.getChildAt(1 + c * 3 + 1) as LinearLayout).getChildAt(0) as EditText).text.toString().toIntOrNull() ?: 0
                val pct = if (ap > 0) ceil(ad.toDouble() / ap * 100).toInt() else 0
                ((row.getChildAt(1 + c * 3 + 2) as LinearLayout).getChildAt(0) as TextView).text = "$pct%"
                rAP += ap; rAD += ad; colAP[c] += ap; colAD[c] += ad
            }
            ((row.getChildAt(row.childCount - 3) as LinearLayout).getChildAt(0) as TextView).text = rAP.toString()
            ((row.getChildAt(row.childCount - 2) as LinearLayout).getChildAt(0) as TextView).text = rAD.toString()
            val rPct = if (rAP > 0) ceil(rAD.toDouble() / rAP * 100).toInt() else 0
            ((row.getChildAt(row.childCount - 1) as LinearLayout).getChildAt(0) as TextView).text = "$rPct%"
        }

        var gAP = 0; var gAD = 0
        for (c in 0 until numClasses) {
            val fAP  = layoutTableFooter.getChildAt(1 + c * 3)     as TextView
            val fAD  = layoutTableFooter.getChildAt(1 + c * 3 + 1) as TextView
            val fPct = layoutTableFooter.getChildAt(1 + c * 3 + 2) as TextView
            fAP.text = colAP[c].toString(); fAD.text = colAD[c].toString()
            val cp = if (colAP[c] > 0) ceil(colAD[c].toDouble() / colAP[c] * 100).toInt() else 0
            fPct.text = "$cp%"
            gAP += colAP[c]; gAD += colAD[c]
        }
        (layoutTableFooter.getChildAt(layoutTableFooter.childCount - 3) as TextView).text = gAP.toString()
        (layoutTableFooter.getChildAt(layoutTableFooter.childCount - 2) as TextView).text = gAD.toString()
        val gPct = if (gAP > 0) ceil(gAD.toDouble() / gAP * 100).toInt() else 0
        (layoutTableFooter.getChildAt(layoutTableFooter.childCount - 1) as TextView).text = "$gPct%"
    }

    //  PDF 

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { generatePDFToUri(it) } }

    private fun exportToPDF() {
        if (numClasses == 0 || numDisciplinas == 0) {
            Toast.makeText(this, getString(R.string.adicione_pelo_menos_uma_classe_e_uma_disciplina), Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            createDocumentLauncher.launch("Nivel_de_cumprimento_$ts.pdf")
        } catch (e: Exception) {
            Toast.makeText(this, "Erro ao iniciar exportação: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun generatePDFToUri(uri: Uri) {
        try {
            contentResolver.openOutputStream(uri)?.use { out ->
                val doc = Document(PageSize.A4.rotate())
                PdfWriter.getInstance(doc, out)
                doc.open()

                val titleFont    = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18f, BaseColor.BLACK)
                val subtitleFont = FontFactory.getFont(FontFactory.HELVETICA,      14f, BaseColor.BLACK)
                val headerFont   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, BaseColor.BLACK)
                val cellFont     = FontFactory.getFont(FontFactory.HELVETICA,       9f, BaseColor.BLACK)
                val totalFont    = FontFactory.getFont(FontFactory.HELVETICA_BOLD,  9f, BaseColor.BLACK)

                doc.add(Paragraph("RELATÓRIO DE CUMPRIMENTO DE PROGRAMAS", titleFont).also {
                    it.alignment = Paragraph.ALIGN_CENTER; it.spacingAfter = 15f })

                val mes = Calendar.getInstance().get(Calendar.MONTH) + 1
                val tri = when { mes <= 4 -> "1º Trimestre"; mes <= 8 -> "2º Trimestre"; else -> "3º Trimestre" }
                doc.add(Paragraph("Ano Letivo ${Calendar.getInstance().get(Calendar.YEAR)} - $tri", subtitleFont).also {
                    it.alignment = Element.ALIGN_CENTER; it.spacingAfter = 20f })

                val cols = 1 + numClasses * 3 + 3
                val table = PdfPTable(cols).also {
                    it.widthPercentage = 100f; it.spacingBefore = 10f; it.spacingAfter = 10f
                    val w = FloatArray(cols) { i -> when { i == 0 -> 25f; i >= cols - 3 -> 12f; else -> 8f } }
                    it.setWidths(w)
                }
                val hColor = BaseColor(200, 230, 201)

                fun hCell(text: String, span: Int = 1, rs: Int = 1) = PdfPCell(Phrase(text, headerFont)).apply {
                    backgroundColor = hColor; horizontalAlignment = Element.ALIGN_CENTER
                    verticalAlignment = Element.ALIGN_MIDDLE
                    if (span > 1) colspan = span; if (rs > 1) rowspan = rs
                    minimumHeight = 35f; paddingTop = 8f; paddingBottom = 8f
                    borderWidth = 1f; borderColor = BaseColor.GRAY
                }
                fun dCell(text: String, font: com.itextpdf.text.Font, bg: BaseColor = BaseColor.WHITE) =
                    PdfPCell(Phrase(text, font)).apply {
                        backgroundColor = bg; horizontalAlignment = Element.ALIGN_CENTER
                        verticalAlignment = Element.ALIGN_MIDDLE
                        minimumHeight = 28f; paddingTop = 6f; paddingBottom = 6f
                        borderWidth = 0.5f; borderColor = BaseColor.LIGHT_GRAY
                    }

                // Cabeçalhos linha 1
                table.addCell(hCell("DISCIPLINAS", rs = 2))
                for (i in 0 until numClasses)
                    table.addCell(hCell(if (i < classeHeaders.size) classeHeaders[i].text.toString() else "Classe ${i+1}", span = 3))
                table.addCell(hCell("TOTAIS", span = 3))

                // Cabeçalhos linha 2
                repeat(numClasses + 1) { listOf("AP","AD","%").forEach { table.addCell(hCell(it)) } }

                // Dados
                disciplineRows.forEach { row ->
                    val name = ((row.getChildAt(0) as LinearLayout).getChildAt(0) as EditText).text.toString()
                    table.addCell(PdfPCell(Phrase(name, cellFont)).apply {
                        backgroundColor = BaseColor.WHITE; horizontalAlignment = Element.ALIGN_LEFT
                        verticalAlignment = Element.ALIGN_MIDDLE
                        paddingLeft = 10f; paddingTop = 6f; paddingBottom = 6f
                        minimumHeight = 28f; borderWidth = 0.5f; borderColor = BaseColor.LIGHT_GRAY
                    })
                    for (c in 0 until numClasses) {
                        val ap  = ((row.getChildAt(1+c*3)   as LinearLayout).getChildAt(0) as EditText).text.toString().ifEmpty{"0"}
                        val ad  = ((row.getChildAt(1+c*3+1) as LinearLayout).getChildAt(0) as EditText).text.toString().ifEmpty{"0"}
                        val pct = ((row.getChildAt(1+c*3+2) as LinearLayout).getChildAt(0) as TextView).text.toString()
                        table.addCell(dCell(ap, cellFont))
                        table.addCell(dCell(ad, cellFont))
                        table.addCell(dCell(pct, cellFont, BaseColor(248,249,250)))
                    }
                    val bg245 = BaseColor(245,245,245)
                    table.addCell(dCell(((row.getChildAt(row.childCount-3) as LinearLayout).getChildAt(0) as TextView).text.toString(), totalFont, bg245))
                    table.addCell(dCell(((row.getChildAt(row.childCount-2) as LinearLayout).getChildAt(0) as TextView).text.toString(), totalFont, bg245))
                    table.addCell(dCell(((row.getChildAt(row.childCount-1) as LinearLayout).getChildAt(0) as TextView).text.toString(), totalFont, bg245))
                }

                // Rodapé
                table.addCell(hCell("TOTAIS"))
                for (c in 0 until numClasses) {
                    table.addCell(hCell((layoutTableFooter.getChildAt(1+c*3)   as TextView).text.toString()))
                    table.addCell(hCell((layoutTableFooter.getChildAt(1+c*3+1) as TextView).text.toString()))
                    table.addCell(hCell((layoutTableFooter.getChildAt(1+c*3+2) as TextView).text.toString()))
                }
                table.addCell(hCell((layoutTableFooter.getChildAt(layoutTableFooter.childCount-3) as TextView).text.toString()))
                table.addCell(hCell((layoutTableFooter.getChildAt(layoutTableFooter.childCount-2) as TextView).text.toString()))
                table.addCell(hCell((layoutTableFooter.getChildAt(layoutTableFooter.childCount-1) as TextView).text.toString()))

                doc.add(table)
                doc.add(Paragraph("\n"))
                val df = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt","BR"))
                doc.add(Paragraph("Relatório gerado em: ${df.format(Date())}",
                    FontFactory.getFont(FontFactory.HELVETICA, 8f, BaseColor.GRAY)).also { it.alignment = Element.ALIGN_LEFT })
                doc.add(Paragraph("\n\n\n"))
                doc.add(Paragraph("_".repeat(50), FontFactory.getFont(FontFactory.HELVETICA, 10f, BaseColor.BLACK)).also { it.alignment = Element.ALIGN_RIGHT })
                doc.add(Paragraph("Assinatura do Responsável", FontFactory.getFont(FontFactory.HELVETICA, 10f, BaseColor.BLACK)).also {
                    it.alignment = Element.ALIGN_RIGHT; it.spacingBefore = 5f })
                doc.close()
                runOnUiThread { Toast.makeText(this, getString(R.string.pdf_salvo_com_sucesso), Toast.LENGTH_SHORT).show() }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            runOnUiThread {
                AlertDialog.Builder(this).setTitle("Erro").setMessage("Erro ao gerar PDF: ${e.message}")
                    .setPositiveButton("OK", null).show()
            }
        }
    }

    //  Util 

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()
}
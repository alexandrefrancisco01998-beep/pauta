package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import java.text.SimpleDateFormat
import java.util.*

class Resultadosdeavaliacao : BaseActivity() {

    private lateinit var tableContainer: LinearLayout
    private lateinit var tableHeader: LinearLayout
    private lateinit var layoutEmptyState: LinearLayout
    private lateinit var tableWrapper: LinearLayout
    private lateinit var toolbar: MaterialToolbar

    private var numClasses = 0
    private var numDisciplinas = 0
    private val disciplinaNames = mutableListOf<String>()
    private val dataRows = mutableListOf<LinearLayout>()

    //  Helpers de cor 

    private val isDark: Boolean
        get() = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES

    private val textLight: Int
        get() = ContextCompat.getColor(this, R.color.color_text)

    private val cellHint: Int
        get() = ContextCompat.getColor(this, R.color.color_text_secondary)

    private val primaryGreen: Int
        get() = ContextCompat.getColor(this, R.color.color_accent)

    private val activityBg: Int
        get() = ContextCompat.getColor(this, R.color.color_background)

    //  PDF launcher 

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { generatePDFToUri(it) } }

    //  Lifecycle 

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_resultadosdeavaliacao)

        initViews()
        applyTheme()
        setupToolbar()
        setupClickListeners()

        // Começa com 1 disciplina e 1 classe por defeito
        addDisciplina()
        addClasse()
    }

    //  Init 

    private fun initViews() {
        tableContainer   = findViewById(R.id.tableContainer)
        tableHeader      = findViewById(R.id.tableHeader)
        layoutEmptyState = findViewById(R.id.layoutEmptyState)
        tableWrapper     = findViewById(R.id.tableWrapper)
        toolbar          = findViewById(R.id.toolbar)
    }

    private fun setupClickListeners() {
        findViewById<ExtendedFloatingActionButton>(R.id.fabBaixarMapa).setOnClickListener {
            generatePDF()
        }
    }

    //  Tema 

    private fun applyTheme() {
        val statusColor = if (isDark) ContextCompat.getColor(this, R.color.color_primary_dark) else primaryGreen
        window.statusBarColor = statusColor
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = !isDark
        findViewById<View>(R.id.totalContainer).setBackgroundColor(activityBg)
        toolbar.setBackgroundColor(statusColor)
    }

    //  Toolbar 

    private fun setupToolbar() {
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Resultados de Avaliação"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }
    }

    //  Visibilidade 

    private fun updateVisibility() {
        val hasData = numDisciplinas > 0 && numClasses > 0
        layoutEmptyState.visibility = if (hasData) View.GONE else View.VISIBLE
        tableWrapper.visibility     = if (hasData) View.VISIBLE else View.GONE
    }

    //  Adicionar Disciplina 

    private fun addDisciplina() {
        numDisciplinas++
        disciplinaNames.add("Disciplina $numDisciplinas")

        if (dataRows.isNotEmpty()) {
            rebuildTable()
        }
        updateVisibility()
    }

    //  Adicionar Classe 

    private fun addClasse() {
        if (disciplinaNames.isEmpty()) {
            Toast.makeText(this, getString(R.string.adicione_pelo_menos_uma_disciplina_primeiro), Toast.LENGTH_SHORT).show()
            return
        }
        numClasses++
        rebuildHeaders()
        val row = createDataRow(numClasses)
        dataRows.add(row)
        tableContainer.addView(row)
        updateVisibility()
    }

    //  Reconstruir cabeçalho 

    private fun rebuildHeaders() {
        tableHeader.removeAllViews()

        // Row1: Classes | Disciplina 1 (span 4) | ... | GERAL (span 4)
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        // Célula "Classes" — só texto, sem ícone, sem clique
        row1.addView(createHeaderCell("Classes", dpToPx(80), dpToPx(40)))

        // Uma célula por disciplina (span visual 160dp = 4×40dp)
        disciplinaNames.forEachIndexed { index, nome ->
            val isLastDisc = index == disciplinaNames.size - 1
            val discCell = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dpToPx(160), dpToPx(40))
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.cell_border_header)
            }
            val discEdit = EditText(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setText(nome); textSize = 11f
                setTextColor(textLight); setHintTextColor(Color.argb(160, 255, 255, 255))
                background = null; gravity = Gravity.CENTER
                setTypeface(null, Typeface.BOLD); setSingleLine(true)
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                    override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                    override fun afterTextChanged(s: Editable?) { disciplinaNames[index] = s.toString() }
                })
            }
            discCell.addView(discEdit)

            // Ícone → apenas na última disciplina para adicionar nova
            if (isLastDisc) {
                discCell.addView(ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dpToPx(14), dpToPx(14)).also {
                        it.marginEnd = dpToPx(2)
                    }
                    setImageResource(android.R.drawable.arrow_down_float)
                    setColorFilter(textLight)
                    rotation = -90f  // → para a direita
                    isClickable = true; isFocusable = true
                    background = ContextCompat.getDrawable(
                        this@Resultadosdeavaliacao,
                        android.R.drawable.list_selector_background
                    )
                    setOnClickListener { addDisciplina() }
                })
            }

            row1.addView(discCell)
        }

        // Célula GERAL — mesmo estilo de cabeçalho
        row1.addView(createHeaderCell("GERAL", dpToPx(160), dpToPx(40)))
        tableHeader.addView(row1)

        // Row2: vazio | Avaliados (span 2) | N° Positivas (span 2) | ...
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(createHeaderCell("", dpToPx(80), dpToPx(40)))
        disciplinaNames.forEach { _ ->
            row2.addView(createHeaderCell("Avaliados",       dpToPx(80), dpToPx(40)))
            row2.addView(createHeaderCell("N° de Positivas", dpToPx(80), dpToPx(40)))
        }
        row2.addView(createHeaderCell("Avaliados",       dpToPx(80), dpToPx(40)))
        row2.addView(createHeaderCell("N° de Positivas", dpToPx(80), dpToPx(40)))
        tableHeader.addView(row2)

        // Row3: célula com ícone ↓ para adicionar classe | M | HM | M | HM por disciplina | GERAL M | HM | M | HM
        val row3 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        // Célula com ícone ↓ para adicionar classe
        val addClasseCell = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dpToPx(80), dpToPx(40))
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = ContextCompat.getDrawable(
                this@Resultadosdeavaliacao,
                R.drawable.cell_border_header
            )
            isClickable = true; isFocusable = true
            setOnClickListener { addClasse() }
        }
        addClasseCell.addView(ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dpToPx(18), dpToPx(18))
            setImageResource(android.R.drawable.arrow_down_float)
            setColorFilter(textLight)
        })
        row3.addView(addClasseCell)

        disciplinaNames.forEach { _ ->
            listOf("M", "HM", "M", "HM").forEach { label ->
                row3.addView(createHeaderCell(label, dpToPx(40), dpToPx(40)))
            }
        }
        listOf("M", "HM", "M", "HM").forEach { label ->
            row3.addView(createHeaderCell(label, dpToPx(40), dpToPx(40)))
        }
        tableHeader.addView(row3)
    }

    private fun createHeaderCell(text: String, width: Int, height: Int): TextView =
        TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(width, height)
            setText(text); textSize = 11f
            setTextColor(textLight)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.cell_border_header)
        }

    //  Linhas de dados 

    private fun createDataRow(classeNum: Int): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        // Célula da classe (editável)
        row.addView(EditText(this).apply {
            setText("${classeNum}ª Classe")
            gravity = Gravity.CENTER
            background = ContextCompat.getDrawable(this@Resultadosdeavaliacao, R.drawable.cell_border)
            textSize = 11f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            layoutParams = LinearLayout.LayoutParams(dpToPx(80), dpToPx(40))
            setPadding(4, 4, 4, 4)
            setTextColor(textLight)
        })

        // 4 células editáveis por disciplina (M Avaliados, HM Avaliados, M Positivas, HM Positivas)
        disciplinaNames.forEach { _ ->
            repeat(4) {
                val cell = createEditableCell("", 40)
                cell.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                    override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                    override fun afterTextChanged(s: Editable?) { updateGeralForRow(row) }
                })
                row.addView(cell)
            }
        }

        // 4 células GERAL (calculadas automaticamente) — mesmo estilo cell_border
        repeat(4) { row.addView(createEditableCell("0", 40)) }

        return row
    }

    private fun createEditableCell(text: String, width: Int): EditText =
        EditText(this).apply {
            setText(text)
            gravity = Gravity.CENTER
            background = ContextCompat.getDrawable(this@Resultadosdeavaliacao, R.drawable.cell_border)
            textSize = 11f
            inputType = InputType.TYPE_CLASS_NUMBER
            layoutParams = LinearLayout.LayoutParams(dpToPx(width), dpToPx(40))
            setPadding(4, 4, 4, 4)
            setTextColor(textLight)
            setHintTextColor(cellHint)
        }

    //  Recalcular GERAL 

    private fun updateGeralForRow(row: LinearLayout) {
        var somaAvaliadosM = 0; var somaAvaliadosHM = 0
        var somaPositivasM = 0; var somaPositivasHM = 0

        for (d in 0 until disciplinaNames.size) {
            val base = 1 + d * 4
            fun get(offset: Int): Int {
                val idx = base + offset
                if (idx >= row.childCount - 4) return 0
                return (row.getChildAt(idx) as? EditText)
                    ?.text?.toString()?.trim()?.toIntOrNull() ?: 0
            }
            somaAvaliadosM  += get(0); somaAvaliadosHM += get(1)
            somaPositivasM  += get(2); somaPositivasHM += get(3)
        }

        val gs = row.childCount - 4
        if (gs >= 0) {
            (row.getChildAt(gs)     as? EditText)?.setText(somaAvaliadosM.toString())
            (row.getChildAt(gs + 1) as? EditText)?.setText(somaAvaliadosHM.toString())
            (row.getChildAt(gs + 2) as? EditText)?.setText(somaPositivasM.toString())
            (row.getChildAt(gs + 3) as? EditText)?.setText(somaPositivasHM.toString())
        }
    }

    //  Reconstruir tabela completa 

    private fun rebuildTable() {
        tableContainer.removeAllViews()
        rebuildHeaders()
        val old = dataRows.toList(); dataRows.clear()
        old.forEachIndexed { index, oldRow ->
            val newRow = createDataRow(index + 1)
            copyDataFromOldRow(oldRow, newRow)
            dataRows.add(newRow)
            tableContainer.addView(newRow)
        }
    }

    private fun copyDataFromOldRow(oldRow: LinearLayout, newRow: LinearLayout) {
        val oldDisc = (oldRow.childCount - 1 - 4) / 4
        var oi = 1; var ni = 1
        for (d in 0 until oldDisc) {
            repeat(4) {
                val oc = oldRow.getChildAt(oi++) as? EditText
                val nc = newRow.getChildAt(ni++) as? EditText
                nc?.setText(oc?.text.toString())
            }
        }
        val newDisc = disciplinaNames.size
        if (newDisc > oldDisc) ni += (newDisc - oldDisc) * 4
        for (i in 0 until 4) {
            val oc = oldRow.getChildAt(oi++) as? EditText
            val nc = newRow.getChildAt(ni++) as? EditText
            nc?.setText(oc?.text.toString())
        }
    }

    //  PDF 

    private fun generatePDF() {
        if (disciplinaNames.isEmpty()) {
            Toast.makeText(this, getString(R.string.adicione_pelo_menos_uma_disciplina_antes_de_gerar), Toast.LENGTH_SHORT).show()
            return
        }
        if (dataRows.isEmpty()) {
            Toast.makeText(this, getString(R.string.adicione_pelo_menos_uma_classe_antes_de_gerar_o_pd), Toast.LENGTH_SHORT).show()
            return
        }
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        createDocumentLauncher.launch("RESULTADO_DE_AVALIACAO_$ts.pdf")
    }

    private fun generatePDFToUri(uri: Uri) {
        try {
            contentResolver.openOutputStream(uri)?.use { out ->
                val document = Document(PageSize.A4.rotate())
                document.setMargins(85f, 57f, 30f, 30f) // esquerda 3cm, direita 2cm, topo/rodapé 30pt
                PdfWriter.getInstance(document, out)
                document.open()

                addDocumentTitle(document)

                val font       = Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL)
                val headerFont = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD)

                val totalCols = 1 + (disciplinaNames.size * 4) + 4
                val table = PdfPTable(totalCols).also {
                    it.widthPercentage = 100f; it.spacingBefore = 20f
                    val w = FloatArray(totalCols)
                    w[0] = 2.5f
                    for (i in 1 until totalCols) w[i] = 1.2f
                    it.setWidths(w)
                }

                addHeaderRow1ToPdf(table, headerFont)
                addHeaderRow2ToPdf(table, headerFont)
                addHeaderRow3ToPdf(table, headerFont)
                addDataRowsToPdf(table, font)

                document.add(table)
                addDocumentFooter(document)
                document.close()

                Toast.makeText(this, getString(R.string.pdf_salvo_com_sucesso), Toast.LENGTH_LONG).show()
                sharePDF(uri)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Erro ao gerar PDF: ${e.localizedMessage ?: "Erro desconhecido"}", Toast.LENGTH_LONG).show()
        }
    }

    private fun sharePDF(uri: Uri) {
        try {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, "Partilhar PDF via"))
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.erro_ao_compartilhar_pdf), Toast.LENGTH_SHORT).show()
        }
    }

    private fun addDocumentTitle(document: Document) {
        val titleFont = Font(Font.FontFamily.HELVETICA, 16f, Font.BOLD)
        document.add(Paragraph("RESULTADO DE AVALIAÇÃO", titleFont).also {
            it.alignment = Element.ALIGN_CENTER; it.spacingAfter = 10f })

        val mes = Calendar.getInstance().get(Calendar.MONTH) + 1
        val tri = when { mes <= 4 -> "1º Trimestre"; mes <= 8 -> "2º Trimestre"; else -> "3º Trimestre" }
        val ano = Calendar.getInstance().get(Calendar.YEAR)
        document.add(Paragraph("Ano Letivo $ano - $tri",
            Font(Font.FontFamily.HELVETICA, 14f, Font.NORMAL)).also {
            it.alignment = Element.ALIGN_CENTER; it.spacingAfter = 10f })
        document.add(Paragraph("_".repeat(100)).also {
            it.alignment = Element.ALIGN_CENTER; it.spacingAfter = 10f })
    }

    private fun addDocumentFooter(document: Document) {
        val rodapeFont = Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC)
        document.add(Paragraph("\n"))
        document.add(Paragraph("_".repeat(50)).also { it.alignment = Element.ALIGN_RIGHT })
        document.add(Paragraph("Assinatura do Responsável", rodapeFont).also { it.alignment = Element.ALIGN_RIGHT })
    }

    private fun addHeaderRow1ToPdf(table: PdfPTable, font: Font) {
        table.addCell(pdfCell("Classes", font, rowspan = 3, isHeader = true))
        disciplinaNames.forEach { nome ->
            table.addCell(pdfCell(nome, font, colspan = 4, isHeader = true))
        }
        table.addCell(pdfCell("GERAL", font, colspan = 4, isHeader = true))
    }

    private fun addHeaderRow2ToPdf(table: PdfPTable, font: Font) {
        disciplinaNames.forEach { _ ->
            table.addCell(pdfCell("Avaliados",       font, colspan = 2, isHeader = true))
            table.addCell(pdfCell("N° de Positivas", font, colspan = 2, isHeader = true))
        }
        table.addCell(pdfCell("Avaliados",       font, colspan = 2, isHeader = true))
        table.addCell(pdfCell("N° de Positivas", font, colspan = 2, isHeader = true))
    }

    private fun addHeaderRow3ToPdf(table: PdfPTable, font: Font) {
        disciplinaNames.forEach { _ ->
            listOf("M", "HM", "M", "HM").forEach { table.addCell(pdfCell(it, font, isHeader = true)) }
        }
        listOf("M", "HM", "M", "HM").forEach { table.addCell(pdfCell(it, font, isHeader = true)) }
    }

    private fun addDataRowsToPdf(table: PdfPTable, font: Font) {
        dataRows.forEach { row ->
            for (i in 0 until row.childCount) {
                val text = (row.getChildAt(i) as? EditText)?.text?.toString()?.trim()
                table.addCell(pdfCell(if (text.isNullOrEmpty()) "-" else text, font))
            }
        }
    }

    private fun pdfCell(
        text: String, font: Font,
        rowspan: Int = 1, colspan: Int = 1,
        isHeader: Boolean = false
    ): PdfPCell = PdfPCell(Phrase(text, font)).apply {
        horizontalAlignment = Element.ALIGN_CENTER
        verticalAlignment   = Element.ALIGN_MIDDLE
        this.rowspan = rowspan; this.colspan = colspan
        setPadding(6f); minimumHeight = 25f
        backgroundColor = if (isHeader) BaseColor(220, 220, 220) else BaseColor.WHITE
        borderWidth = 1f; borderColor = BaseColor.BLACK
    }

    //  Util 

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()
}
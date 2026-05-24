package com.ap.pautaa
import com.ap.pautaa.configuracoes.BaseActivity
import android.app.ProgressDialog
import androidx.coordinatorlayout.widget.CoordinatorLayout
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.material.appbar.AppBarLayout
import android.util.Log
import android.view.View
import android.widget.LinearLayout
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.Toolbar

/**
 * Activity to display students with disabilities
 */
class DeficienciaActivity : BaseActivity() {
    // UI Components
    private lateinit var tableLayout: TableLayout
    private lateinit var txtTotalDeficiencia: TextView
    private lateinit var emptyStateContainer: LinearLayout
    private lateinit var txtEmptyState: TextView
    private lateinit var fabDownloadPdf: FloatingActionButton

    // Data
    private lateinit var alunoHelper: AlunoHelper
    private lateinit var disciplinaNome: String
    private var disciplinaId: Long = 0

    // PDF colors - estilo consistente
    private val white = BaseColor.WHITE
    private val borderGray = BaseColor(200, 200, 200)
    private val lightGray = BaseColor(245, 245, 245)
    private val textBlack = BaseColor.BLACK

    // PDF fonts
    private val fontTitle = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, textBlack)
    private val fontSubtitle = Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, textBlack)
    private val fontHeader = Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD, textBlack)
    private val fontCell = Font(Font.FontFamily.HELVETICA, 8f, Font.NORMAL, textBlack)
    private val fontFooter = Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, textBlack)

    // Variável para armazenar os alunos com deficiência
    private var studentsWithDisabilities: List<Aluno> = listOf()

    // Tag para logs
    private val TAG = "DeficienciaActivity"

    // SAF launcher para criar arquivo PDF
    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let {
            generatePdfToUri(it)
        } ?: run {
            Toast.makeText(this, getString(R.string.operacao_cancelada), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )
        setContentView(R.layout.activity_deficiencia)

        initializeViews()

        disciplinaId = intent.getLongExtra("TURMA_ID", 0)
        disciplinaNome = intent.getStringExtra("TURMA_NOME") ?: "Disciplina"

        alunoHelper = AlunoHelper(this)

        displayStudentsWithDisabilities()


    }

    private fun initializeViews() {
        tableLayout = findViewById(R.id.table_layout)
        txtTotalDeficiencia = findViewById(R.id.toolbar_title)
        emptyStateContainer = findViewById(R.id.empty_state_container)
        txtEmptyState = findViewById(R.id.txt_empty_state)

        fabDownloadPdf = findViewById(R.id.fab_download_pdf)
        fabDownloadPdf.setOnClickListener {
            generatePdf()
        }
    }

    private fun displayStudentsWithDisabilities() {
        try {
            val allStudents = alunoHelper.getAlunosByDisciplina(disciplinaId)

            studentsWithDisabilities = allStudents.filter { it.temDeficiencia }

            txtTotalDeficiencia.text = "Total de Alunos com Deficiência: ${studentsWithDisabilities.size}"

            if (studentsWithDisabilities.isEmpty()) {
                tableLayout.visibility = View.GONE
                emptyStateContainer.visibility = View.VISIBLE
                txtEmptyState.text = "Nenhum aluno com deficiência encontrado"
                fabDownloadPdf.visibility = View.GONE
                return
            }

            tableLayout.visibility = View.VISIBLE
            emptyStateContainer.visibility = View.GONE
            fabDownloadPdf.visibility = View.VISIBLE

            while (tableLayout.childCount > 0) {
                tableLayout.removeAllViews()
            }

            addTableHeader()

            studentsWithDisabilities.forEachIndexed { index, aluno ->
                addStudentRow(aluno, index)
            }

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao exibir alunos com deficiência", e)
            Toast.makeText(this, "Erro ao carregar dados: ${e.message}", Toast.LENGTH_SHORT).show()
            tableLayout.visibility = View.GONE
            emptyStateContainer.visibility = View.VISIBLE
            txtEmptyState.text = "Erro ao carregar dados"
            fabDownloadPdf.visibility = View.GONE
        }
        displayDisabilityStatistics(studentsWithDisabilities)
    }

    private fun addTableHeader() {
        val headerRow = TableRow(this)
        headerRow.setBackgroundColor(ContextCompat.getColor(this, R.color.color_accent))

        val headers = listOf("Nº", "Nome", "Idade", "Gênero", "Tipo de Deficiência")
        headers.forEach { headerText ->
            val textView = TextView(this).apply {
                text = headerText
                setPadding(16, 16, 16, 16)
                setTextColor(ContextCompat.getColor(this@DeficienciaActivity, R.color.color_surface))
                textSize = 16f
            }
            headerRow.addView(textView)
        }

        tableLayout.addView(headerRow)
    }

    private fun addStudentRow(aluno: Aluno, index: Int) {
        val row = TableRow(this)

        val cellData = listOf(
            (index + 1).toString(),
            aluno.nome,
            aluno.idade.toString(),
            if (aluno.genero == "H") "Masculino" else "Feminino",
            aluno.tipoDeficiencia
        )

        cellData.forEach { cellText ->
            val textView = TextView(this).apply {
                text = cellText
                setPadding(16, 16, 16, 16)
                textSize = 14f
            }
            row.addView(textView)
        }

        tableLayout.addView(row)
    }

    private fun displayDisabilityStatistics(studentsWithDisabilities: List<Aluno>) {
        val separatorView = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                2
            )
            setBackgroundColor(ContextCompat.getColor(this@DeficienciaActivity, R.color.color_error))
        }
        tableLayout.addView(separatorView)

        val disabilityGroups = studentsWithDisabilities.groupBy { it.tipoDeficiencia }

        val statsHeaderRow = TableRow(this)
        statsHeaderRow.setBackgroundColor(ContextCompat.getColor(this, R.color.color_accent))

        val statsHeaderView = TextView(this).apply {
            text = "Estatísticas por Tipo de Deficiência"
            setPadding(16, 16, 16, 16)
            setTextColor(ContextCompat.getColor(this@DeficienciaActivity, R.color.color_surface))
            textSize = 16f
            layoutParams = TableRow.LayoutParams().apply {
                span = 5
            }
        }
        statsHeaderRow.addView(statsHeaderView)
        tableLayout.addView(statsHeaderRow)

        disabilityGroups.forEach { (type, students) ->
            val statsRow = TableRow(this)

            val typeCell = TextView(this).apply {
                text = type
                setPadding(16, 16, 16, 16)
                textSize = 14f
                layoutParams = TableRow.LayoutParams().apply {
                    span = 3
                }
            }
            statsRow.addView(typeCell)

            val countCell = TextView(this).apply {
                text = "${students.size} aluno(s)"
                setPadding(16, 16, 16, 16)
                textSize = 14f
                layoutParams = TableRow.LayoutParams().apply {
                    span = 2
                }
            }
            statsRow.addView(countCell)

            tableLayout.addView(statsRow)
        }
    }

    private fun generatePdf() {
        if (studentsWithDisabilities.isEmpty()) {
            Toast.makeText(this, getString(R.string.nao_ha_alunos_com_deficiencia_para_gerar_relatorio), Toast.LENGTH_SHORT).show()
            return
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val safeFileName = disciplinaNome.replace(Regex("[^a-zA-Z0-9]"), "_")
        val filename = "NecessidadesEspeciais_${safeFileName}_$timestamp.pdf"

        createDocumentLauncher.launch(filename)
    }

    private fun generatePdfToUri(uri: android.net.Uri) {
        val progressDialog = ProgressDialog(this).apply {
            setMessage("Criando PDF...")
            setCancelable(false)
            show()
        }

        thread {
            var success = false

            try {
                val outputStream = contentResolver.openOutputStream(uri)
                outputStream?.let { stream ->
                    success = generatePdfContent(stream, studentsWithDisabilities, disciplinaNome)
                    stream.close()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao gerar PDF", e)
                success = false
            }

            runOnUiThread {
                progressDialog.dismiss()

                if (success) {
                    Toast.makeText(
                        this,
                        "PDF gerado com sucesso!",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(this, getString(R.string.erro_ao_gerar_pdf), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun generatePdfContent(outputStream: java.io.OutputStream, studentsWithDisabilities: List<Aluno>, disciplinaNome: String): Boolean {
        try {
            val document = Document(PageSize.A4, 30f, 30f, 30f, 30f)
            val writer = PdfWriter.getInstance(document, outputStream)

            document.open()
            addDocumentContent(document, studentsWithDisabilities, disciplinaNome)
            document.close()
            writer.close()

            return true
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao gerar conteúdo do PDF", e)
            return false
        }
    }

    private fun addDocumentContent(document: Document, studentsWithDisabilities: List<Aluno>, disciplinaNome: String) {
        try {
            // Title
            val title = Paragraph("Relatório de Alunos com Necessidades Educativas Especiais", fontTitle)
            title.alignment = Element.ALIGN_CENTER
            title.spacingAfter = 8f
            document.add(title)

            // Date
            val date = Paragraph("Data: ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())}", fontCell)
            date.alignment = Element.ALIGN_RIGHT
            date.spacingAfter = 15f
            document.add(date)

            // Student details table
            addStudentDetailsTable(document, studentsWithDisabilities)

            // Spacing
            document.add(Paragraph(" ", Font(Font.FontFamily.HELVETICA, 6f)))

            // Disability statistics table
            addDisabilityStatisticsTable(document, studentsWithDisabilities)

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao adicionar conteúdo ao documento", e)
            throw e
        }
    }

    private fun addStudentDetailsTable(document: Document, studentsWithDisabilities: List<Aluno>) {
        try {
            val tableTitle = Paragraph("Quadro de Alunos", fontSubtitle)
            tableTitle.alignment = Element.ALIGN_CENTER
            tableTitle.spacingAfter = 8f
            document.add(tableTitle)

            val table = PdfPTable(5)
            table.widthPercentage = 100f

            try {
                table.setWidths(floatArrayOf(0.8f, 3f, 0.8f, 1.2f, 2f))
            } catch (e: DocumentException) {
                Log.w(TAG, "Erro ao definir larguras da tabela", e)
            }

            // Headers
            val headers = arrayOf("Nº", "Nome", "Idade", "Gênero", "Tipo de Deficiência")
            headers.forEach { header ->
                val cell = PdfPCell(Phrase(header, fontHeader))
                cell.backgroundColor = lightGray
                cell.borderColor = borderGray
                cell.horizontalAlignment = Element.ALIGN_CENTER
                cell.verticalAlignment = Element.ALIGN_MIDDLE
                cell.setPadding(4f)
                table.addCell(cell)
            }

            // Student rows
            studentsWithDisabilities.forEachIndexed { index, aluno ->
                addCellToTable(table, (index + 1).toString())
                addCellToTable(table, aluno.nome)
                addCellToTable(table, aluno.idade.toString())
                addCellToTable(table, if (aluno.genero == "H") "Masculino" else "Feminino")
                addCellToTable(table, aluno.tipoDeficiencia)
            }

            document.add(table)

            val totalInfo = Paragraph("Total de Alunos: ${studentsWithDisabilities.size}", fontCell)
            totalInfo.alignment = Element.ALIGN_RIGHT
            totalInfo.spacingBefore = 8f
            document.add(totalInfo)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao adicionar tabela de detalhes", e)
            document.add(Paragraph("Erro ao gerar tabela de detalhes: ${e.message}", fontCell))
        }
    }

    private fun addDisabilityStatisticsTable(document: Document, studentsWithDisabilities: List<Aluno>) {
        try {
            val tableTitle = Paragraph("Número de Alunos por Tipo de Deficiência", fontSubtitle)
            tableTitle.alignment = Element.ALIGN_CENTER
            tableTitle.spacingAfter = 8f
            document.add(tableTitle)

            val table = PdfPTable(5)
            table.widthPercentage = 100f

            // First row: headers
            val cellDefType = PdfPCell(Phrase("Tipo de Deficiência", fontHeader))
            cellDefType.backgroundColor = lightGray
            cellDefType.borderColor = borderGray
            cellDefType.horizontalAlignment = Element.ALIGN_CENTER
            cellDefType.verticalAlignment = Element.ALIGN_MIDDLE
            cellDefType.rowspan = 2
            cellDefType.setPadding(4f)
            table.addCell(cellDefType)

            val cellClass = PdfPCell(Phrase("Classe", fontHeader))
            cellClass.backgroundColor = lightGray
            cellClass.borderColor = borderGray
            cellClass.horizontalAlignment = Element.ALIGN_CENTER
            cellClass.verticalAlignment = Element.ALIGN_MIDDLE
            cellClass.colspan = 2
            cellClass.setPadding(4f)
            table.addCell(cellClass)

            val cellTotal = PdfPCell(Phrase("Total", fontHeader))
            cellTotal.backgroundColor = lightGray
            cellTotal.borderColor = borderGray
            cellTotal.horizontalAlignment = Element.ALIGN_CENTER
            cellTotal.verticalAlignment = Element.ALIGN_MIDDLE
            cellTotal.colspan = 2
            cellTotal.setPadding(4f)
            table.addCell(cellTotal)

            // Second row: gender headers
            val genders = arrayOf("M", "HM", "M", "HM")
            genders.forEach { gender ->
                val cell = PdfPCell(Phrase(gender, fontHeader))
                cell.backgroundColor = lightGray
                cell.borderColor = borderGray
                cell.horizontalAlignment = Element.ALIGN_CENTER
                cell.verticalAlignment = Element.ALIGN_MIDDLE
                cell.setPadding(4f)
                table.addCell(cell)
            }

            val predefinedTypes = listOf(
                "Defic. Visual (Cegueira)",
                "Defic. Auditiva (Surdez)",
                "Defic. Físico-Motora",
                "Deficiências Intelectuais",
                "Transtornos de Fala",
                "Hiperatividade",
                "Autismo",
                "Mais do que uma Deficiência"
            )

            val actualTypes = studentsWithDisabilities.map { it.tipoDeficiencia }.distinct()
            val allTypes = (predefinedTypes + actualTypes).distinct()

            val countByTypeAndGender = mutableMapOf<String, Pair<Int, Int>>()

            allTypes.forEach { type ->
                val femaleCount = studentsWithDisabilities.count {
                    it.tipoDeficiencia == type && it.genero == "M"
                }
                val totalCount = studentsWithDisabilities.count {
                    it.tipoDeficiencia == type
                }
                countByTypeAndGender[type] = Pair(femaleCount, totalCount)
            }

            allTypes.forEach { type ->
                val counts = countByTypeAndGender[type] ?: Pair(0, 0)

                if (counts.second > 0 || predefinedTypes.contains(type)) {
                    val cellType = PdfPCell(Phrase(type, fontCell))
                    cellType.backgroundColor = white
                    cellType.borderColor = borderGray
                    cellType.horizontalAlignment = Element.ALIGN_LEFT
                    cellType.verticalAlignment = Element.ALIGN_MIDDLE
                    cellType.setPadding(4f)
                    table.addCell(cellType)

                    addStatCell(table, counts.first.toString())
                    addStatCell(table, counts.second.toString())
                    addStatCell(table, counts.first.toString())
                    addStatCell(table, counts.second.toString())
                }
            }

            // Totals row
            val cellTotalType = PdfPCell(Phrase("TOTAL", Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD, textBlack)))
            cellTotalType.backgroundColor = lightGray
            cellTotalType.borderColor = borderGray
            cellTotalType.horizontalAlignment = Element.ALIGN_CENTER
            cellTotalType.verticalAlignment = Element.ALIGN_MIDDLE
            cellTotalType.setPadding(4f)
            table.addCell(cellTotalType)

            val totalFemale = studentsWithDisabilities.count { it.genero == "M" }
            val totalStudents = studentsWithDisabilities.size

            val totalCells = arrayOf(totalFemale, totalStudents, totalFemale, totalStudents)
            totalCells.forEach { total ->
                val cell = PdfPCell(Phrase(total.toString(), Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD, textBlack)))
                cell.backgroundColor = lightGray
                cell.borderColor = borderGray
                cell.horizontalAlignment = Element.ALIGN_CENTER
                cell.verticalAlignment = Element.ALIGN_MIDDLE
                cell.setPadding(4f)
                table.addCell(cell)
            }

            document.add(table)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao adicionar tabela de estatísticas", e)
            document.add(Paragraph("Erro ao gerar tabela de estatísticas: ${e.message}", fontCell))
        }
    }

    private fun addCellToTable(table: PdfPTable, text: String) {
        val cell = PdfPCell(Phrase(text, fontCell))
        cell.backgroundColor = white
        cell.borderColor = borderGray
        cell.horizontalAlignment = Element.ALIGN_CENTER
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(4f)
        table.addCell(cell)
    }

    private fun addStatCell(table: PdfPTable, text: String) {
        val cell = PdfPCell(Phrase(text, fontCell))
        cell.backgroundColor = white
        cell.borderColor = borderGray
        cell.horizontalAlignment = Element.ALIGN_CENTER
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(4f)
        table.addCell(cell)
    }

}
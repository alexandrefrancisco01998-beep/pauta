package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.graphics.Typeface
import android.widget.Toast
import android.widget.TextView
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.TableLayout
import android.widget.TableRow
import androidx.activity.result.contract.ActivityResultContracts
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.core.content.ContextCompat
import com.google.android.material.card.MaterialCardView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import com.ap.pautaa.dao.TurmaDao

/**
 * Activity to display orphan students organized by gender
 */
class OrfaosActivity : BaseActivity() {
    // UI Components
    private lateinit var tableOrfaosHomens: TableLayout
    private lateinit var tableOrfaosMulheres: TableLayout
    private lateinit var toolbar: MaterialToolbar
    private lateinit var cardHomens: MaterialCardView
    private lateinit var cardMulheres: MaterialCardView
    private lateinit var tvTotalOrfaosHomens: TextView
    private lateinit var tvTotalOrfaosMulheres: TextView
    private lateinit var fabExportarPdf: ExtendedFloatingActionButton  // FAB para exportar

    // Data
    private lateinit var alunoHelper: AlunoHelper
    private lateinit var turmaDao: TurmaDao
    private var orfaosHomensIds: LongArray = longArrayOf()
    private var orfaosMulheresIds: LongArray = longArrayOf()
    private var turmaId: Long = 0
    private var totalOrfaosHomens: Int = 0
    private var totalOrfaosMulheres: Int = 0
    private var nomeTurma: String = ""
    private var nomeClasse: String = ""

    // Data for PDF report
    private var orfaosHomens: List<Aluno> = listOf()
    private var orfaosMulheres: List<Aluno> = listOf()

    // SAF launcher for creating documents
    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let {
            try {
                generateAndSavePdfToUri(it)
                Toast.makeText(this, "PDF salvo com sucesso!", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.e("OrfaosActivity", "Erro ao salvar PDF: ${e.message}")
                Toast.makeText(this, "Erro ao salvar PDF: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        setContentView(R.layout.activity_orfaos)

        initializeViews()
        retrieveIntentData()
        setupToolbar()
        setupTables()
        setupFab()
    }

    private fun initializeViews() {
        toolbar = findViewById(R.id.toolbar)
        tableOrfaosHomens = findViewById(R.id.table_orfaos_homens)
        tableOrfaosMulheres = findViewById(R.id.table_orfaos_mulheres)
        cardHomens = findViewById(R.id.card_homens)
        cardMulheres = findViewById(R.id.card_mulheres)
        tvTotalOrfaosHomens = findViewById(R.id.tv_total_orfaos_homens)
        tvTotalOrfaosMulheres = findViewById(R.id.tv_total_orfaos_mulheres)
        fabExportarPdf = findViewById(R.id.fabCriarSala)  // usando o FAB existente
    }

    private fun retrieveIntentData() {
        alunoHelper = AlunoHelper(this)
        turmaDao = AppDatabase.getDatabase(this).turmaDao()

        turmaId = intent.getLongExtra("TURMA_ID", 0)
        orfaosHomensIds = intent.getLongArrayExtra("ORFAOS_HOMENS_IDS") ?: longArrayOf()
        orfaosMulheresIds = intent.getLongArrayExtra("ORFAOS_MULHERES_IDS") ?: longArrayOf()
        totalOrfaosHomens = intent.getIntExtra("TOTAL_ORFAOS_HOMENS", 0)
        totalOrfaosMulheres = intent.getIntExtra("TOTAL_ORFAOS_MULHERES", 0)

        nomeTurma = "Carregando..."
        nomeClasse = "Carregando..."

        CoroutineScope(Dispatchers.Main).launch {
            try {
                val turma = withContext(Dispatchers.IO) {
                    turmaDao.getTurmaById(turmaId)
                }
                if (turma != null) {
                    nomeTurma = turma.nome ?: "Turma Desconhecida"
                    nomeClasse = turma.classe ?: "Classe Desconhecida"
                    supportActionBar?.title = "Órfãos - $nomeClasse ($nomeTurma)"
                } else {
                    nomeTurma = "Turma Desconhecida"
                    nomeClasse = "Classe Desconhecida"
                    supportActionBar?.title = "Alunos Órfãos"
                }
            } catch (e: Exception) {
                Log.e("OrfaosActivity", "Erro ao buscar turma: ${e.message}")
                nomeTurma = "Turma Desconhecida"
                nomeClasse = "Classe Desconhecida"
                supportActionBar?.title = "Alunos Órfãos"
            }
        }
        Log.d("OrfaosActivity", "TURMA_ID recebido: $turmaId")
    }

    private fun setupToolbar() {
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Alunos Órfãos"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }
    }

    private fun setupTables() {
        tvTotalOrfaosHomens.text = "Total: $totalOrfaosHomens"
        tvTotalOrfaosMulheres.text = "Total: $totalOrfaosMulheres"

        if (totalOrfaosHomens == 0) cardHomens.visibility = View.GONE
        if (totalOrfaosMulheres == 0) cardMulheres.visibility = View.GONE

        createTableHeader(tableOrfaosHomens)
        createTableHeader(tableOrfaosMulheres)
        populateTables()
    }

    private fun createTableHeader(table: TableLayout) {
        val headerRow = TableRow(this)
        headerRow.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.MATCH_PARENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )
        headerRow.setBackgroundColor(ContextCompat.getColor(this, R.color.color_accent))

        val headers = listOf("Nº", "Nome", "Idade", "Tipo")
        val widths = listOf(0.1f, 0.4f, 0.2f, 0.3f)
        headers.forEachIndexed { index, header ->
            val textView = TextView(this)
            textView.text = header
            textView.textSize = 16f
            textView.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
            textView.typeface = Typeface.DEFAULT_BOLD
            textView.gravity = Gravity.CENTER
            textView.setPadding(16, 16, 16, 16)
            val params = TableRow.LayoutParams(0, TableRow.LayoutParams.WRAP_CONTENT, widths[index])
            headerRow.addView(textView, params)
        }
        table.addView(headerRow)
    }

    private fun populateTables() {
        val allAlunos = alunoHelper.getAlunosByDisciplina(turmaId)
        orfaosHomens = allAlunos
            .filter { orfaosHomensIds.contains(it.id) }
            .sortedBy { it.numero }
        orfaosMulheres = allAlunos
            .filter { orfaosMulheresIds.contains(it.id) }
            .sortedBy { it.numero }

        orfaosHomens.forEach { addAlunoToTable(tableOrfaosHomens, it) }
        orfaosMulheres.forEach { addAlunoToTable(tableOrfaosMulheres, it) }
    }

    private fun addAlunoToTable(table: TableLayout, aluno: Aluno) {
        val tableRow = TableRow(this)
        tableRow.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.MATCH_PARENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )
        val rowIndex = table.childCount
        if (rowIndex % 2 == 1) {
            tableRow.setBackgroundColor(ContextCompat.getColor(this, R.color.color_background))
        }

        val data = listOf(
            aluno.numero.toString(),
            aluno.nome,
            aluno.idade.toString(),
            aluno.tipoOrfao.ifEmpty { "Não especificado" }
        )
        val widths = listOf(0.1f, 0.4f, 0.2f, 0.3f)

        data.forEachIndexed { index, text ->
            val textView = TextView(this)
            textView.text = text
            textView.textSize = 14f
            textView.setTextColor(ContextCompat.getColor(this, R.color.color_surface))
            textView.gravity = if (index == 1) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.CENTER_VERTICAL
            textView.setPadding(16, 16, 16, 16)
            val params = TableRow.LayoutParams(0, TableRow.LayoutParams.WRAP_CONTENT, widths[index])
            tableRow.addView(textView, params)
        }
        table.addView(tableRow)
    }

    private fun setupFab() {
        fabExportarPdf.setOnClickListener {
            exportPdfUsingSAF()
        }
    }

    private fun exportPdfUsingSAF() {
        if (nomeTurma == "Carregando..." || nomeClasse == "Carregando...") {
            Toast.makeText(this, "Aguarde, carregando informações da turma...", Toast.LENGTH_SHORT).show()
            fabExportarPdf.postDelayed({ exportPdfUsingSAF() }, 500)
            return
        }

        try {
            val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            val timestamp = dateFormat.format(Date())
            val fileName = "orfaos_${nomeClasse}${nomeTurma.replace(" ", "")}_$timestamp.pdf"
            createDocumentLauncher.launch(fileName)
        } catch (e: Exception) {
            Log.e("OrfaosActivity", "Erro ao iniciar SAF: ${e.message}")
            Toast.makeText(this, "Erro ao abrir seletor de arquivos: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun generateAndSavePdfToUri(uri: Uri) {
        try {
            contentResolver.openOutputStream(uri)?.use { outputStream ->
                val document = Document(PageSize.A4.rotate(), 30f, 30f, 30f, 30f)
                PdfWriter.getInstance(document, outputStream)
                document.open()
                addTitlePage(document)
                addSummaryTable(document)
                addDetailedTables(document)
                document.close()
            }
        } catch (e: DocumentException) {
            throw IOException("Erro ao gerar PDF (DocumentException): ${e.message}")
        } catch (e: Exception) {
            throw IOException("Erro ao gerar PDF: ${e.message}")
        }
    }

    private fun addTitlePage(document: Document) {
        val textBlack = BaseColor.BLACK
        val titleFont = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, textBlack)
        val subtitleFont = Font(Font.FontFamily.HELVETICA, 12f, Font.NORMAL, textBlack)
        val infoFont = Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL, textBlack)

        val title = Paragraph("Relatório de Alunos Órfãos", titleFont)
        title.alignment = Element.ALIGN_CENTER
        title.spacingAfter = 5f
        document.add(title)

        val subtitle = Paragraph("$nomeClasse - $nomeTurma", subtitleFont)
        subtitle.alignment = Element.ALIGN_CENTER
        subtitle.spacingAfter = 8f
        document.add(subtitle)

        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val currentDate = dateFormat.format(Date())
        val dateInfo = Paragraph("Criado em: $currentDate", infoFont)
        dateInfo.alignment = Element.ALIGN_CENTER
        dateInfo.spacingAfter = 15f
        document.add(dateInfo)
    }

    private fun addSummaryTable(document: Document) {
        val white = BaseColor.WHITE
        val borderGray = BaseColor(200, 200, 200)
        val lightGray = BaseColor(245, 245, 245)
        val textBlack = BaseColor.BLACK

        val headerFont = Font(Font.FontFamily.HELVETICA, 8f, Font.BOLD, textBlack)
        val bodyFont = Font(Font.FontFamily.HELVETICA, 8f, Font.NORMAL, textBlack)
        val sectionFont = Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD, textBlack)

        val summaryTitle = Paragraph("Resumo Estatístico", sectionFont)
        summaryTitle.alignment = Element.ALIGN_CENTER
        summaryTitle.spacingAfter = 8f
        document.add(summaryTitle)

        val table = PdfPTable(13)
        table.widthPercentage = 100f
        table.spacingAfter = 15f

        addMergedCell(table, "Turma", headerFont, lightGray, borderGray, 1)
        addMergedCell(table, "Órfãos só de Pai", headerFont, lightGray, borderGray, 3)
        addMergedCell(table, "Órfãos só de Mãe", headerFont, lightGray, borderGray, 3)
        addMergedCell(table, "Órfãos de Ambos", headerFont, lightGray, borderGray, 3)
        addMergedCell(table, "Total", headerFont, lightGray, borderGray, 3)

        addCell(table, "", headerFont, lightGray, borderGray)
        repeat(4) {
            addCell(table, "H", headerFont, lightGray, borderGray)
            addCell(table, "M", headerFont, lightGray, borderGray)
            addCell(table, "HM", headerFont, lightGray, borderGray)
        }

        addCell(table, "$nomeClasse", bodyFont, white, borderGray)

        val orfaosPai = orfaosHomens.count { it.tipoOrfao == "Pai" } to orfaosMulheres.count { it.tipoOrfao == "Pai" }
        val orfaosMae = orfaosHomens.count { it.tipoOrfao == "Mãe" } to orfaosMulheres.count { it.tipoOrfao == "Mãe" }
        val orfaosAmbos = orfaosHomens.count { it.tipoOrfao == "Ambos" } to orfaosMulheres.count { it.tipoOrfao == "Ambos" }

        addCell(table, orfaosPai.first.toString(), bodyFont, white, borderGray)
        addCell(table, orfaosPai.second.toString(), bodyFont, white, borderGray)
        addCell(table, (orfaosPai.first + orfaosPai.second).toString(), bodyFont, white, borderGray)

        addCell(table, orfaosMae.first.toString(), bodyFont, white, borderGray)
        addCell(table, orfaosMae.second.toString(), bodyFont, white, borderGray)
        addCell(table, (orfaosMae.first + orfaosMae.second).toString(), bodyFont, white, borderGray)

        addCell(table, orfaosAmbos.first.toString(), bodyFont, white, borderGray)
        addCell(table, orfaosAmbos.second.toString(), bodyFont, white, borderGray)
        addCell(table, (orfaosAmbos.first + orfaosAmbos.second).toString(), bodyFont, white, borderGray)

        val totalH = orfaosPai.first + orfaosMae.first + orfaosAmbos.first
        val totalM = orfaosPai.second + orfaosMae.second + orfaosAmbos.second
        addCell(table, totalH.toString(), bodyFont, white, borderGray)
        addCell(table, totalM.toString(), bodyFont, white, borderGray)
        addCell(table, (totalH + totalM).toString(), bodyFont, white, borderGray)

        document.add(table)
    }

    private fun addDetailedTables(document: Document) {
        val white = BaseColor.WHITE
        val borderGray = BaseColor(200, 200, 200)
        val lightGray = BaseColor(245, 245, 245)
        val textBlack = BaseColor.BLACK

        val headerFont = Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD, textBlack)
        val bodyFont = Font(Font.FontFamily.HELVETICA, 8f, Font.NORMAL, textBlack)
        val titleFont = Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, textBlack)

        if (orfaosHomens.isNotEmpty()) {
            val titleHomens = Paragraph("Órfãos Masculinos (${orfaosHomens.size})", titleFont)
            titleHomens.alignment = Element.ALIGN_LEFT
            titleHomens.spacingAfter = 6f
            document.add(titleHomens)
            document.add(createDetailedTable(orfaosHomens, headerFont, bodyFont, white, borderGray, lightGray))
            document.add(Paragraph(" "))
        }

        if (orfaosMulheres.isNotEmpty()) {
            val titleMulheres = Paragraph("Órfãs Femininas (${orfaosMulheres.size})", titleFont)
            titleMulheres.alignment = Element.ALIGN_LEFT
            titleMulheres.spacingAfter = 6f
            document.add(titleMulheres)
            document.add(createDetailedTable(orfaosMulheres, headerFont, bodyFont, white, borderGray, lightGray))
        }
    }

    private fun createDetailedTable(
        alunos: List<Aluno>,
        headerFont: Font,
        bodyFont: Font,
        white: BaseColor,
        borderGray: BaseColor,
        lightGray: BaseColor
    ): PdfPTable {
        val table = PdfPTable(4)
        table.widthPercentage = 100f
        table.setWidths(floatArrayOf(0.1f, 0.5f, 0.15f, 0.25f))
        table.spacingAfter = 12f

        listOf("Nº", "Nome", "Idade", "Tipo de Órfão").forEach {
            addCell(table, it, headerFont, lightGray, borderGray)
        }

        alunos.forEach { aluno ->
            addCell(table, aluno.numero.toString(), bodyFont, white, borderGray)
            addCell(table, aluno.nome, bodyFont, white, borderGray)
            addCell(table, aluno.idade.toString(), bodyFont, white, borderGray)
            addCell(table, aluno.tipoOrfao.ifEmpty { "Não especificado" }, bodyFont, white, borderGray)
        }
        return table
    }

    private fun addCell(table: PdfPTable, text: String, font: Font, bgColor: BaseColor, borderColor: BaseColor) {
        val cell = PdfPCell(Phrase(text, font))
        cell.backgroundColor = bgColor
        cell.borderColor = borderColor
        cell.horizontalAlignment = Element.ALIGN_CENTER
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(4f)
        table.addCell(cell)
    }

    private fun addMergedCell(table: PdfPTable, text: String, font: Font, bgColor: BaseColor, borderColor: BaseColor, colspan: Int) {
        val cell = PdfPCell(Phrase(text, font))
        cell.colspan = colspan
        cell.backgroundColor = bgColor
        cell.borderColor = borderColor
        cell.horizontalAlignment = Element.ALIGN_CENTER
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(4f)
        table.addCell(cell)
    }
}
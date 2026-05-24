package com.ap.pautaa.alunos

import com.ap.pautaa.configuracoes.BaseFragment
import android.graphics.Typeface
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.material.card.MaterialCardView
import com.google.android.material.appbar.MaterialToolbar
import android.net.Uri
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import com.itextpdf.text.Document
import com.itextpdf.text.DocumentException
import com.itextpdf.text.PageSize
import com.itextpdf.text.pdf.PdfWriter
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.Paragraph
import com.itextpdf.text.Phrase
import com.itextpdf.text.Font
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Element
import com.ap.pautaa.dao.TurmaDao
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton

import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Fragment para exibir alunos órfãos organizados por género.
 * Substitui OrfaosActivity.
 */
class OrfaosFragment : BaseFragment() {

    // UI Components
    private lateinit var tableOrfaosHomens: TableLayout
    private lateinit var tableOrfaosMulheres: TableLayout
    private lateinit var toolbar: MaterialToolbar
    private lateinit var cardHomens: MaterialCardView
    private var orfaosHomensIds: ArrayList<Long>   = arrayListOf()
    private var orfaosMulheresIds: ArrayList<Long> = arrayListOf()

    private lateinit var cardMulheres: MaterialCardView

    private lateinit var btnExportarPDF: ExtendedFloatingActionButton
    private lateinit var tvTotalOrfaosHomens: TextView
    private lateinit var tvTotalOrfaosMulheres: TextView

    // Data
    private lateinit var alunoHelper: AlunoHelper
    private lateinit var turmaDao: TurmaDao
    private var turmaId: Long = 0
    private var totalOrfaosHomens: Int = 0
    private var totalOrfaosMulheres: Int = 0
    private var nomeTurma: String = ""
    private var nomeClasse: String = ""

    // Data for PDF report
    private var orfaosHomens: List<Aluno> = listOf()
    private var orfaosMulheres: List<Aluno> = listOf()

    // SAF launcher para criar documentos PDF
    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let {
            try {
                generateAndSavePdfToUri(it)
                Toast.makeText(requireContext(), getString(R.string.pdf_salvo_com_sucesso), Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao salvar PDF: ${e.message}")
                Toast.makeText(requireContext(), "Erro ao salvar PDF: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    companion object {
        private const val TAG = "OrfaosFragment"

        private const val ARG_TURMA_ID               = "TURMA_ID"
        private const val ARG_ORFAOS_HOMENS_IDS      = "ORFAOS_HOMENS_IDS"
        private const val ARG_ORFAOS_MULHERES_IDS    = "ORFAOS_MULHERES_IDS"
        private const val ARG_TOTAL_ORFAOS_HOMENS    = "TOTAL_ORFAOS_HOMENS"
        private const val ARG_TOTAL_ORFAOS_MULHERES  = "TOTAL_ORFAOS_MULHERES"

        // newInstance
        fun newInstance(
            turmaId: Long,
            orfaosHomensIds: ArrayList<Long>,
            orfaosMulheresIds: ArrayList<Long>,
            totalOrfaosHomens: Int,
            totalOrfaosMulheres: Int
        ): OrfaosFragment {
            val fragment = OrfaosFragment()
            val args = Bundle().apply {
                putLong(ARG_TURMA_ID, turmaId)
                putSerializable(ARG_ORFAOS_HOMENS_IDS, orfaosHomensIds)
                putSerializable(ARG_ORFAOS_MULHERES_IDS, orfaosMulheresIds)
                putInt(ARG_TOTAL_ORFAOS_HOMENS, totalOrfaosHomens)
                putInt(ARG_TOTAL_ORFAOS_MULHERES, totalOrfaosMulheres)
            }
            fragment.arguments = args
            return fragment
        }

    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_orfaos, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initializeViews(view)
        retrieveArgs()
        setupToolbar()
        setupTables()
        setupButtons()
    }

    private fun initializeViews(view: View) {
        toolbar                = view.findViewById(R.id.toolbar)
        tableOrfaosHomens      = view.findViewById(R.id.table_orfaos_homens)
        tableOrfaosMulheres    = view.findViewById(R.id.table_orfaos_mulheres)
        cardHomens             = view.findViewById(R.id.card_homens)
        cardMulheres           = view.findViewById(R.id.card_mulheres)
        btnExportarPDF         = view.findViewById(R.id.btn_exportar_pdf)
        tvTotalOrfaosHomens    = view.findViewById(R.id.tv_total_orfaos_homens)
        tvTotalOrfaosMulheres  = view.findViewById(R.id.tv_total_orfaos_mulheres)
    }

    private fun retrieveArgs() {
        alunoHelper = AlunoHelper(requireContext())
        turmaDao    = AppDatabase.getDatabase(requireContext()).turmaDao()

        val args = requireArguments()
        turmaId              = args.getLong(ARG_TURMA_ID, 0)
        @Suppress("UNCHECKED_CAST")
        orfaosHomensIds   = args.getSerializable(ARG_ORFAOS_HOMENS_IDS)   as? ArrayList<Long> ?: arrayListOf()
        @Suppress("UNCHECKED_CAST")
        orfaosMulheresIds = args.getSerializable(ARG_ORFAOS_MULHERES_IDS) as? ArrayList<Long> ?: arrayListOf()

        totalOrfaosHomens    = args.getInt(ARG_TOTAL_ORFAOS_HOMENS, 0)
        totalOrfaosMulheres  = args.getInt(ARG_TOTAL_ORFAOS_MULHERES, 0)

        nomeTurma  = "Carregando..."
        nomeClasse = "Carregando..."

        CoroutineScope(Dispatchers.Main).launch {
            try {
                val turma = withContext(Dispatchers.IO) { turmaDao.getTurmaById(turmaId) }

                if (turma != null) {
                    nomeTurma  = turma.nome  ?: "Turma Desconhecida"
                    nomeClasse = turma.classe ?: "Classe Desconhecida"
                    toolbar.title = "Órfãos - $nomeClasse ($nomeTurma)"
                } else {
                    nomeTurma  = "Turma Desconhecida"
                    nomeClasse = "Classe Desconhecida"
                    toolbar.title = "Alunos Órfãos"
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao buscar turma: ${e.message}")
                nomeTurma  = "Turma Desconhecida"
                nomeClasse = "Classe Desconhecida"
                toolbar.title = "Alunos Órfãos"
            }
        }

        Log.d(TAG, "TURMA_ID recebido: $turmaId")
    }

    private fun setupToolbar() {
        toolbar.title = "Alunos Órfãos"
        toolbar.setNavigationOnClickListener {
            parentFragmentManager.popBackStack()
        }
    }


    private fun setupTables() {
        tvTotalOrfaosHomens.text   = "Total: $totalOrfaosHomens"
        tvTotalOrfaosMulheres.text = "Total: $totalOrfaosMulheres"

        if (totalOrfaosHomens == 0)   cardHomens.visibility   = View.GONE
        if (totalOrfaosMulheres == 0) cardMulheres.visibility = View.GONE

        createTableHeader(tableOrfaosHomens)
        createTableHeader(tableOrfaosMulheres)
        populateTables()
    }

    private fun createTableHeader(table: TableLayout) {
        val headerRow = TableRow(requireContext())
        headerRow.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.MATCH_PARENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )
        headerRow.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_accent))

        val headers = listOf("Nº", "Nome", "Idade", "Tipo")
        val widths  = listOf(0.1f, 0.4f, 0.2f, 0.3f)

        headers.forEachIndexed { index, header ->
            val textView = TextView(requireContext()).apply {
                text      = header
                textSize  = 16f
                typeface  = Typeface.DEFAULT_BOLD
                gravity   = Gravity.CENTER
                setPadding(16, 16, 16, 16)
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            }
            val params = TableRow.LayoutParams(0, TableRow.LayoutParams.WRAP_CONTENT, widths[index])
            headerRow.addView(textView, params)
        }
        table.addView(headerRow)
    }

    private fun populateTables() {
        val allAlunos = alunoHelper.getAlunosByDisciplina(turmaId)

        orfaosHomens   = allAlunos.filter { aluno -> orfaosHomensIds.contains(aluno.id) }.sortedBy { it.numero }
        orfaosMulheres = allAlunos.filter { aluno -> orfaosMulheresIds.contains(aluno.id) }.sortedBy { it.numero }

        orfaosHomens.forEach   { aluno -> addAlunoToTable(tableOrfaosHomens, aluno) }
        orfaosMulheres.forEach { aluno -> addAlunoToTable(tableOrfaosMulheres, aluno) }
    }

    private fun addAlunoToTable(table: TableLayout, aluno: Aluno) {
        val tableRow = TableRow(requireContext())
        tableRow.layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.MATCH_PARENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )

        val rowIndex = table.childCount
        if (rowIndex % 2 == 1) {
            tableRow.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_background))
        }

        val data   = listOf(aluno.numero.toString(), aluno.nome, aluno.idade.toString(), aluno.tipoOrfao.ifEmpty { "Não especificado" })
        val widths = listOf(0.1f, 0.4f, 0.2f, 0.3f)

        data.forEachIndexed { index, text ->
            val textView = TextView(requireContext()).apply {
                this.text = text
                textSize  = 14f
                gravity   = if (index == 1) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.CENTER_VERTICAL
                setPadding(16, 16, 16, 16)
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            }
            val params = TableRow.LayoutParams(0, TableRow.LayoutParams.WRAP_CONTENT, widths[index])
            tableRow.addView(textView, params)
        }

        table.addView(tableRow)
    }

    private fun setupButtons() {

        btnExportarPDF.setOnClickListener {
            exportPdfUsingSAF()
        }
    }

    private fun exportPdfUsingSAF() {
        if (nomeTurma == "Carregando..." || nomeClasse == "Carregando...") {
            Toast.makeText(requireContext(), getString(R.string.aguarde_carregando_informacoes_da_turma), Toast.LENGTH_SHORT).show()
            btnExportarPDF.postDelayed({ exportPdfUsingSAF() }, 500)
            return
        }

        try {
            val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            val timestamp  = dateFormat.format(Date())
            val fileName   = "orfaos_${nomeClasse}${nomeTurma.replace(" ", "")}_$timestamp.pdf"
            createDocumentLauncher.launch(fileName)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao iniciar SAF: ${e.message}")
            Toast.makeText(requireContext(), "Erro ao abrir seletor de arquivos: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun generateAndSavePdfToUri(uri: Uri) {
        try {
            requireContext().contentResolver.openOutputStream(uri)?.use { outputStream ->
                val document = Document(PageSize.A4.rotate(), 30f, 30f, 30f, 30f)
                val writer   = PdfWriter.getInstance(document, outputStream)

                document.open()
                addTitlePage(document)
                addSummaryTable(document)
                addDetailedTables(document)
                document.close()
                writer.close()
            }
        } catch (e: DocumentException) {
            throw IOException("Erro ao gerar PDF (DocumentException): ${e.message}")
        } catch (e: Exception) {
            throw IOException("Erro ao gerar PDF: ${e.message}")
        }
    }

    private fun addTitlePage(document: Document) {
        val textBlack    = BaseColor.BLACK
        val titleFont    = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD,   textBlack)
        val subtitleFont = Font(Font.FontFamily.HELVETICA, 12f, Font.NORMAL, textBlack)
        val infoFont     = Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL, textBlack)

        val title = Paragraph("Relatório de Alunos Órfãos", titleFont).apply {
            alignment    = Element.ALIGN_CENTER
            spacingAfter = 5f
        }
        document.add(title)

        val subtitle = Paragraph("$nomeClasse - $nomeTurma", subtitleFont).apply {
            alignment    = Element.ALIGN_CENTER
            spacingAfter = 8f
        }
        document.add(subtitle)

        val dateFormat  = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val currentDate = dateFormat.format(Date())
        val dateInfo = Paragraph("Criado em: $currentDate", infoFont).apply {
            alignment    = Element.ALIGN_CENTER
            spacingAfter = 15f
        }
        document.add(dateInfo)
    }

    private fun addSummaryTable(document: Document) {
        val white      = BaseColor.WHITE
        val borderGray = BaseColor(200, 200, 200)
        val lightGray  = BaseColor(245, 245, 245)
        val textBlack  = BaseColor.BLACK

        val headerFont  = Font(Font.FontFamily.HELVETICA, 8f, Font.BOLD,   textBlack)
        val bodyFont    = Font(Font.FontFamily.HELVETICA, 8f, Font.NORMAL, textBlack)
        val sectionFont = Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD,  textBlack)

        val summaryTitle = Paragraph("Resumo Estatístico", sectionFont).apply {
            alignment    = Element.ALIGN_CENTER
            spacingAfter = 8f
        }
        document.add(summaryTitle)

        val table = PdfPTable(13).apply {
            widthPercentage = 100f
            spacingAfter    = 15f
        }

        // Cabeçalho linha 1
        addMergedCell(table, "Turma",            headerFont, lightGray, borderGray, 1)
        addMergedCell(table, "Órfãos só de Pai", headerFont, lightGray, borderGray, 3)
        addMergedCell(table, "Órfãos só de Mãe", headerFont, lightGray, borderGray, 3)
        addMergedCell(table, "Órfãos de Ambos",  headerFont, lightGray, borderGray, 3)
        addMergedCell(table, "Total",            headerFont, lightGray, borderGray, 3)

        // Cabeçalho linha 2
        addCell(table, "", headerFont, lightGray, borderGray)
        repeat(4) {
            addCell(table, "H",  headerFont, lightGray, borderGray)
            addCell(table, "M",  headerFont, lightGray, borderGray)
            addCell(table, "HM", headerFont, lightGray, borderGray)
        }

        // Linha de dados
        addCell(table, nomeClasse, bodyFont, white, borderGray)

        val orfaosPai   = orfaosHomens.count { it.tipoOrfao == "Pai"   } to orfaosMulheres.count { it.tipoOrfao == "Pai"   }
        val orfaosMae   = orfaosHomens.count { it.tipoOrfao == "Mãe"   } to orfaosMulheres.count { it.tipoOrfao == "Mãe"   }
        val orfaosAmbos = orfaosHomens.count { it.tipoOrfao == "Ambos" } to orfaosMulheres.count { it.tipoOrfao == "Ambos" }

        addCell(table, orfaosPai.first.toString(),                        bodyFont, white, borderGray)
        addCell(table, orfaosPai.second.toString(),                       bodyFont, white, borderGray)
        addCell(table, (orfaosPai.first + orfaosPai.second).toString(),   bodyFont, white, borderGray)

        addCell(table, orfaosMae.first.toString(),                        bodyFont, white, borderGray)
        addCell(table, orfaosMae.second.toString(),                       bodyFont, white, borderGray)
        addCell(table, (orfaosMae.first + orfaosMae.second).toString(),   bodyFont, white, borderGray)

        addCell(table, orfaosAmbos.first.toString(),                      bodyFont, white, borderGray)
        addCell(table, orfaosAmbos.second.toString(),                     bodyFont, white, borderGray)
        addCell(table, (orfaosAmbos.first + orfaosAmbos.second).toString(), bodyFont, white, borderGray)

        val totalH = orfaosPai.first  + orfaosMae.first  + orfaosAmbos.first
        val totalM = orfaosPai.second + orfaosMae.second + orfaosAmbos.second
        addCell(table, totalH.toString(),            bodyFont, white, borderGray)
        addCell(table, totalM.toString(),            bodyFont, white, borderGray)
        addCell(table, (totalH + totalM).toString(), bodyFont, white, borderGray)

        document.add(table)
    }

    private fun addDetailedTables(document: Document) {
        val white      = BaseColor.WHITE
        val borderGray = BaseColor(200, 200, 200)
        val lightGray  = BaseColor(245, 245, 245)
        val textBlack  = BaseColor.BLACK

        val headerFont = Font(Font.FontFamily.HELVETICA, 9f,  Font.BOLD,   textBlack)
        val bodyFont   = Font(Font.FontFamily.HELVETICA, 8f,  Font.NORMAL, textBlack)
        val titleFont  = Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD,   textBlack)

        if (orfaosHomens.isNotEmpty()) {
            document.add(Paragraph("Órfãos Masculinos (${orfaosHomens.size})", titleFont).apply {
                alignment    = Element.ALIGN_LEFT
                spacingAfter = 6f
            })
            document.add(createDetailedTable(orfaosHomens, headerFont, bodyFont, white, borderGray, lightGray))
            document.add(Paragraph(" "))
        }

        if (orfaosMulheres.isNotEmpty()) {
            document.add(Paragraph("Órfãos Femininos (${orfaosMulheres.size})", titleFont).apply {
                alignment    = Element.ALIGN_LEFT
                spacingAfter = 6f
            })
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
        val table = PdfPTable(4).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(0.1f, 0.5f, 0.15f, 0.25f))
            spacingAfter = 12f
        }

        listOf("Nº", "Nome", "Idade", "Tipo de Órfão").forEach { headerText ->
            addCell(table, headerText, headerFont, lightGray, borderGray)
        }

        alunos.forEach { aluno ->
            addCell(table, aluno.numero.toString(),                    bodyFont, white, borderGray)
            addCell(table, aluno.nome,                                 bodyFont, white, borderGray)
            addCell(table, aluno.idade.toString(),                     bodyFont, white, borderGray)
            addCell(table, aluno.tipoOrfao.ifEmpty { "Não especificado" }, bodyFont, white, borderGray)
        }

        return table
    }

    private fun addCell(
        table: PdfPTable,
        text: String,
        font: Font,
        bgColor: BaseColor,
        borderColor: BaseColor
    ) {
        val cell = PdfPCell(Phrase(text, font)).apply {
            backgroundColor      = bgColor
            setBorderColor (borderColor)
            horizontalAlignment  = Element.ALIGN_CENTER
            verticalAlignment    = Element.ALIGN_MIDDLE
            setPadding(4f)
        }
        table.addCell(cell)
    }

    private fun addMergedCell(
        table: PdfPTable,
        text: String,
        font: Font,
        bgColor: BaseColor,
        borderColor: BaseColor,
        colspan: Int
    ) {
        val cell = PdfPCell(Phrase(text, font)).apply {
            this.colspan        = colspan
            backgroundColor     = bgColor
            this.borderColor    = borderColor
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment   = Element.ALIGN_MIDDLE
            setPadding(4f)
        }
        table.addCell(cell)
    }
}

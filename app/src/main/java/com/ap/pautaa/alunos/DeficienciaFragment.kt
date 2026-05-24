package com.ap.pautaa.alunos

import com.ap.pautaa.configuracoes.BaseFragment
import android.app.ProgressDialog
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.ap.pautaa.Aluno
import com.ap.pautaa.R
import com.ap.pautaa.AlunoHelper
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

/**
 * Fragment para exibir alunos com necessidades educativas especiais.
 * Substitui DeficienciaActivity.
 */
class DeficienciaFragment : BaseFragment() {

    // UI Components
    private lateinit var tableLayout: TableLayout
    private lateinit var txtTotalDeficiencia: TextView
    private lateinit var emptyStateContainer: LinearLayout
    private lateinit var txtEmptyState: TextView
    private lateinit var fabDownloadPdf: ExtendedFloatingActionButton

    // Data
    private lateinit var alunoHelper: AlunoHelper
    private var disciplinaNome: String = "Disciplina"
    private var disciplinaId: Long = 0

    // PDF colors
    private val white      = BaseColor.WHITE
    private val borderGray = BaseColor(200, 200, 200)
    private val lightGray  = BaseColor(245, 245, 245)
    private val textBlack  = BaseColor.BLACK

    // PDF fonts
    private val fontTitle    = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD,   BaseColor.BLACK)
    private val fontSubtitle = Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD,   BaseColor.BLACK)
    private val fontHeader   = Font(Font.FontFamily.HELVETICA,  9f, Font.BOLD,   BaseColor.BLACK)
    private val fontCell     = Font(Font.FontFamily.HELVETICA,  8f, Font.NORMAL, BaseColor.BLACK)
    private val fontFooter   = Font(Font.FontFamily.HELVETICA,  8f, Font.ITALIC, BaseColor.BLACK)

    private var studentsWithDisabilities: List<Aluno> = listOf()

    private val TAG = "DeficienciaFragment"

    // SAF launcher para criar arquivo PDF
    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let {
            generatePdfToUri(it)
        } ?: run {
            if (isAdded) Toast.makeText(requireContext(), getString(R.string.operacao_cancelada), Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val ARG_TURMA_ID   = "TURMA_ID"
        private const val ARG_TURMA_NOME = "TURMA_NOME"

        fun newInstance(turmaId: Long, turmaNome: String): DeficienciaFragment {
            val fragment = DeficienciaFragment()
            val args = Bundle().apply {
                putLong(ARG_TURMA_ID, turmaId)
                putString(ARG_TURMA_NOME, turmaNome)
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
        return inflater.inflate(R.layout.fragment_deficiencia, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initializeViews(view)

        disciplinaId   = arguments?.getLong(ARG_TURMA_ID, 0) ?: 0
        disciplinaNome = arguments?.getString(ARG_TURMA_NOME) ?: "Disciplina"

        alunoHelper = AlunoHelper(requireContext())

        displayStudentsWithDisabilities()
    }

    private fun initializeViews(view: View) {
        tableLayout           = view.findViewById(R.id.table_layout)
        txtTotalDeficiencia   = view.findViewById(R.id.txt_total_deficiencia)
        emptyStateContainer   = view.findViewById(R.id.empty_state_container)
        txtEmptyState         = view.findViewById(R.id.txt_empty_state)
        fabDownloadPdf        = view.findViewById(R.id.btn_exportar_pdf)

        fabDownloadPdf.setOnClickListener { generatePdf() }
    }

    private fun displayStudentsWithDisabilities() {
        try {
            val allStudents = alunoHelper.getAlunosByDisciplina(disciplinaId)
            studentsWithDisabilities = allStudents.filter { it.temDeficiencia }

            txtTotalDeficiencia.text = "Total de Alunos com Deficiência: ${studentsWithDisabilities.size}"

            if (studentsWithDisabilities.isEmpty()) {
                tableLayout.visibility         = View.GONE
                emptyStateContainer.visibility = View.VISIBLE
                txtEmptyState.text             = "Nenhum aluno com deficiência encontrado"
                fabDownloadPdf.visibility      = View.GONE
                return
            }

            tableLayout.visibility         = View.VISIBLE
            emptyStateContainer.visibility = View.GONE
            fabDownloadPdf.visibility      = View.VISIBLE

            tableLayout.removeAllViews()
            addTableHeader()

            studentsWithDisabilities.forEachIndexed { index, aluno ->
                addStudentRow(aluno, index)
            }

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao exibir alunos com deficiência", e)
            if (isAdded) Toast.makeText(requireContext(), "Erro ao carregar dados: ${e.message}", Toast.LENGTH_SHORT).show()
            tableLayout.visibility         = View.GONE
            emptyStateContainer.visibility = View.VISIBLE
            txtEmptyState.text             = "Erro ao carregar dados"
            fabDownloadPdf.visibility      = View.GONE
        }
        displayDisabilityStatistics(studentsWithDisabilities)
    }

    private fun addTableHeader() {
        val headerRow = TableRow(requireContext())
        headerRow.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_accent))

        listOf("Nº", "Nome", "Idade", "Gênero", "Tipo de Deficiência").forEach { headerText ->
            val textView = TextView(requireContext()).apply {
                text     = headerText
                textSize = 16f
                setPadding(16, 16, 16, 16)
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            }
            headerRow.addView(textView)
        }

        tableLayout.addView(headerRow)
    }

    private fun addStudentRow(aluno: Aluno, index: Int) {
        val row = TableRow(requireContext())

        listOf(
            (index + 1).toString(),
            aluno.nome,
            aluno.idade.toString(),
            if (aluno.genero == "H") "Masculino" else "Feminino",
            aluno.tipoDeficiencia
        ).forEach { cellText ->
            val textView = TextView(requireContext()).apply {
                text     = cellText
                textSize = 14f
                setPadding(16, 16, 16, 16)
            }
            row.addView(textView)
        }

        tableLayout.addView(row)
    }

    private fun displayDisabilityStatistics(studentsWithDisabilities: List<Aluno>) {
        val separatorView = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2)
            setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_error))
        }
        tableLayout.addView(separatorView)

        val disabilityGroups = studentsWithDisabilities.groupBy { it.tipoDeficiencia }

        val statsHeaderRow = TableRow(requireContext())
        statsHeaderRow.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_accent))

        val statsHeaderView = TextView(requireContext()).apply {
            text     = "Estatísticas por Tipo de Deficiência"
            textSize = 16f
            setPadding(16, 16, 16, 16)
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            layoutParams = TableRow.LayoutParams().apply { span = 5 }
        }
        statsHeaderRow.addView(statsHeaderView)
        tableLayout.addView(statsHeaderRow)

        disabilityGroups.forEach { (type, students) ->
            val statsRow = TableRow(requireContext())

            val typeCell = TextView(requireContext()).apply {
                text     = type
                textSize = 14f
                setPadding(16, 16, 16, 16)
                layoutParams = TableRow.LayoutParams().apply { span = 3 }
            }
            statsRow.addView(typeCell)

            val countCell = TextView(requireContext()).apply {
                text     = "${students.size} aluno(s)"
                textSize = 14f
                setPadding(16, 16, 16, 16)
                layoutParams = TableRow.LayoutParams().apply { span = 2 }
            }
            statsRow.addView(countCell)

            tableLayout.addView(statsRow)
        }
    }

    private fun generatePdf() {
        if (studentsWithDisabilities.isEmpty()) {
            Toast.makeText(requireContext(), getString(R.string.nao_ha_alunos_com_deficiencia_para_gerar_relatorio), Toast.LENGTH_SHORT).show()
            return
        }

        val timestamp    = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val safeFileName = disciplinaNome.replace(Regex("[^a-zA-Z0-9]"), "_")
        val filename     = "NecessidadesEspeciais_${safeFileName}_$timestamp.pdf"

        createDocumentLauncher.launch(filename)
    }

    private fun generatePdfToUri(uri: Uri) {
        val progressDialog = ProgressDialog(requireContext()).apply {
            setMessage("Criando PDF...")
            setCancelable(false)
            show()
        }

        thread {
            var success = false

            try {
                val outputStream = requireContext().contentResolver.openOutputStream(uri)
                outputStream?.let { stream ->
                    success = generatePdfContent(stream, studentsWithDisabilities, disciplinaNome)
                    stream.close()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao gerar PDF", e)
                success = false
            }

            requireActivity().runOnUiThread {
                progressDialog.dismiss()
                if (success) {
                    Toast.makeText(requireContext(), getString(R.string.pdf_gerado_com_sucesso), Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(requireContext(), getString(R.string.erro_ao_gerar_pdf), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun generatePdfContent(
        outputStream: java.io.OutputStream,
        studentsWithDisabilities: List<Aluno>,
        disciplinaNome: String
    ): Boolean {
        return try {
            val document = Document(PageSize.A4, 30f, 30f, 30f, 30f)
            val writer   = PdfWriter.getInstance(document, outputStream)
            document.open()
            addDocumentContent(document, studentsWithDisabilities, disciplinaNome)
            document.close()
            writer.close()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao gerar conteúdo do PDF", e)
            false
        }
    }

    private fun addDocumentContent(
        document: Document,
        studentsWithDisabilities: List<Aluno>,
        disciplinaNome: String
    ) {
        try {
            val title = Paragraph("Relatório de Alunos com Necessidades Educativas Especiais", fontTitle).apply {
                alignment    = Element.ALIGN_CENTER
                spacingAfter = 8f
            }
            document.add(title)

            val date = Paragraph("Data: ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())}", fontCell).apply {
                alignment    = Element.ALIGN_RIGHT
                spacingAfter = 15f
            }
            document.add(date)

            addStudentDetailsTable(document, studentsWithDisabilities)
            document.add(Paragraph(" ", Font(Font.FontFamily.HELVETICA, 6f)))
            addDisabilityStatisticsTable(document, studentsWithDisabilities)

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao adicionar conteúdo ao documento", e)
            throw e
        }
    }

    private fun addStudentDetailsTable(document: Document, students: List<Aluno>) {
        try {
            document.add(Paragraph("Quadro de Alunos", fontSubtitle).apply {
                alignment    = Element.ALIGN_CENTER
                spacingAfter = 8f
            })

            val table = PdfPTable(5).apply { widthPercentage = 100f }
            try { table.setWidths(floatArrayOf(0.8f, 3f, 0.8f, 1.2f, 2f)) } catch (e: DocumentException) { Log.w(TAG, e) }

            arrayOf("Nº", "Nome", "Idade", "Gênero", "Tipo de Deficiência").forEach { header ->
                table.addCell(PdfPCell(Phrase(header, fontHeader)).apply {
                    backgroundColor     = lightGray
                    borderColor         = borderGray
                    horizontalAlignment = Element.ALIGN_CENTER
                    verticalAlignment   = Element.ALIGN_MIDDLE
                    setPadding(4f)
                })
            }

            students.forEachIndexed { index, aluno ->
                addCellToTable(table, (index + 1).toString())
                addCellToTable(table, aluno.nome)
                addCellToTable(table, aluno.idade.toString())
                addCellToTable(table, if (aluno.genero == "H") "Masculino" else "Feminino")
                addCellToTable(table, aluno.tipoDeficiencia)
            }

            document.add(table)

            document.add(Paragraph("Total de Alunos: ${students.size}", fontCell).apply {
                alignment    = Element.ALIGN_RIGHT
                spacingBefore = 8f
            })

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao adicionar tabela de detalhes", e)
            document.add(Paragraph("Erro ao gerar tabela de detalhes: ${e.message}", fontCell))
        }
    }

    private fun addDisabilityStatisticsTable(document: Document, students: List<Aluno>) {
        try {
            document.add(Paragraph("Número de Alunos por Tipo de Deficiência", fontSubtitle).apply {
                alignment    = Element.ALIGN_CENTER
                spacingAfter = 8f
            })

            val table = PdfPTable(5).apply { widthPercentage = 100f }

            // Linha 1 de cabeçalho
            table.addCell(PdfPCell(Phrase("Tipo de Deficiência", fontHeader)).apply {
                backgroundColor     = lightGray; borderColor = borderGray
                horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                rowspan = 2; setPadding(4f)
            })
            table.addCell(PdfPCell(Phrase("Classe", fontHeader)).apply {
                backgroundColor     = lightGray; borderColor = borderGray
                horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                colspan = 2; setPadding(4f)
            })
            table.addCell(PdfPCell(Phrase("Total", fontHeader)).apply {
                backgroundColor     = lightGray; borderColor = borderGray
                horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                colspan = 2; setPadding(4f)
            })

            // Linha 2 de cabeçalho (género)
            arrayOf("M", "HM", "M", "HM").forEach { gender ->
                table.addCell(PdfPCell(Phrase(gender, fontHeader)).apply {
                    backgroundColor     = lightGray; borderColor = borderGray
                    horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                    setPadding(4f)
                })
            }

            val predefinedTypes = listOf(
                "Defic. Visual (Cegueira)", "Defic. Auditiva (Surdez)",
                "Defic. Físico-Motora", "Deficiências Intelectuais",
                "Transtornos de Fala", "Hiperatividade",
                "Autismo", "Mais do que uma Deficiência"
            )
            val actualTypes = students.map { it.tipoDeficiencia }.distinct()
            val allTypes    = (predefinedTypes + actualTypes).distinct()

            val countByTypeAndGender = allTypes.associateWith { type ->
                val femaleCount = students.count { it.tipoDeficiencia == type && it.genero == "M" }
                val totalCount  = students.count { it.tipoDeficiencia == type }
                Pair(femaleCount, totalCount)
            }

            allTypes.forEach { type ->
                val counts = countByTypeAndGender[type] ?: Pair(0, 0)
                if (counts.second > 0 || predefinedTypes.contains(type)) {
                    table.addCell(PdfPCell(Phrase(type, fontCell)).apply {
                        backgroundColor     = white; borderColor = borderGray
                        horizontalAlignment = Element.ALIGN_LEFT; verticalAlignment = Element.ALIGN_MIDDLE
                        setPadding(4f)
                    })
                    addStatCell(table, counts.first.toString())
                    addStatCell(table, counts.second.toString())
                    addStatCell(table, counts.first.toString())
                    addStatCell(table, counts.second.toString())
                }
            }

            // Linha de totais
            val boldFont    = Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD, textBlack)
            val totalFemale = students.count { it.genero == "M" }
            val totalAll    = students.size

            table.addCell(PdfPCell(Phrase("TOTAL", boldFont)).apply {
                backgroundColor     = lightGray; borderColor = borderGray
                horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                setPadding(4f)
            })
            arrayOf(totalFemale, totalAll, totalFemale, totalAll).forEach { total ->
                table.addCell(PdfPCell(Phrase(total.toString(), boldFont)).apply {
                    backgroundColor     = lightGray; borderColor = borderGray
                    horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                    setPadding(4f)
                })
            }

            document.add(table)

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao adicionar tabela de estatísticas", e)
            document.add(Paragraph("Erro ao gerar tabela de estatísticas: ${e.message}", fontCell))
        }
    }

    private fun addCellToTable(table: PdfPTable, text: String) {
        table.addCell(PdfPCell(Phrase(text, fontCell)).apply {
            backgroundColor     = white; borderColor = borderGray
            horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
            setPadding(4f)
        })
    }

    private fun addStatCell(table: PdfPTable, text: String) {
        table.addCell(PdfPCell(Phrase(text, fontCell)).apply {
            backgroundColor     = white; borderColor = borderGray
            horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
            setPadding(4f)
        })
    }
}

package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfWriter
import com.itextpdf.text.pdf.draw.LineSeparator
import java.text.SimpleDateFormat
import java.util.*

class Provas : BaseActivity() {

    // Views
    private lateinit var etSchoolName: EditText
    private lateinit var etSubject: EditText
    private lateinit var etClassName: EditText
    private lateinit var etDuration: EditText
    private lateinit var etExamTitle: EditText
    private lateinit var spExamType: Spinner

    // Campos para questões
    private lateinit var etQuestion: EditText
    private lateinit var spQuestionType: Spinner
    private lateinit var etAlternativeA: EditText
    private lateinit var etAlternativeB: EditText
    private lateinit var etAlternativeC: EditText
    private lateinit var etAlternativeD: EditText
    private lateinit var etPoints: EditText
    private lateinit var spCorrectAnswer: Spinner

    // Labels das alternativas
    private lateinit var tvAlternativeA: TextView
    private lateinit var tvAlternativeB: TextView
    private lateinit var tvAlternativeC: TextView
    private lateinit var tvAlternativeD: TextView
    private lateinit var tvCorrectAnswer: TextView

    // Botões
    private lateinit var btnAddQuestion: Button
    private lateinit var btnGeneratePDF: Button
    private lateinit var btnClearAll: Button

    // RecyclerView para questões
    private lateinit var rvQuestions: RecyclerView
    private lateinit var questionAdapter: QuestionAdapter

    // Lista de questões
    private val examQuestions = ArrayList<ExamQuestion>()

    // SAF - Activity Result Launcher para criar arquivo
    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                generatePDFToUri(uri, examQuestions)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_provas)

        initViews()
        setupSpinners()
        setupRecyclerView()
        setupListeners()
    }

    private fun initViews() {
        // Informações da prova
        etSchoolName = findViewById(R.id.etSchoolName)
        etSubject = findViewById(R.id.etSubject)
        etClassName = findViewById(R.id.etClassName)
        etDuration = findViewById(R.id.etDuration)
        etExamTitle = findViewById(R.id.etExamTitle)
        spExamType = findViewById(R.id.spExamType)

        // Campos de questões
        etQuestion = findViewById(R.id.etQuestion)
        spQuestionType = findViewById(R.id.spQuestionType)
        etAlternativeA = findViewById(R.id.etAlternativeA)
        etAlternativeB = findViewById(R.id.etAlternativeB)
        etAlternativeC = findViewById(R.id.etAlternativeC)
        etAlternativeD = findViewById(R.id.etAlternativeD)
        etPoints = findViewById(R.id.etPoints)
        spCorrectAnswer = findViewById(R.id.spCorrectAnswer)

        // Labels
        tvAlternativeA = findViewById(R.id.tvAlternativeA)
        tvAlternativeB = findViewById(R.id.tvAlternativeB)
        tvAlternativeC = findViewById(R.id.tvAlternativeC)
        tvAlternativeD = findViewById(R.id.tvAlternativeD)
        tvCorrectAnswer = findViewById(R.id.tvCorrectAnswer)

        // Botões
        btnAddQuestion = findViewById(R.id.btnAddQuestion)
        btnGeneratePDF = findViewById(R.id.btnGeneratePDF)
        btnClearAll = findViewById(R.id.btnClearAll)

        // RecyclerView
        rvQuestions = findViewById(R.id.rvQuestions)
    }

    private fun setupSpinners() {
        // Spinner tipo de exame
        val examTypes = arrayOf("Exame Final", "Teste", "Exame de Admissão", "Avaliação")
        val examAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, examTypes)
        examAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spExamType.adapter = examAdapter

        // Spinner tipo de questão
        setupQuestionTypeSpinner()

        // Spinner resposta correta
        setupCorrectAnswerSpinner()
    }

    private fun setupQuestionTypeSpinner() {
        val questionTypes = arrayOf(
            "Múltipla Escolha",
            "Verdadeiro/Falso",
            "Resposta Aberta",
            "Completar Lacunas",
            "Associação"
        )

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, questionTypes)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spQuestionType.adapter = adapter

        // Listener para auto-preencher alternativas
        spQuestionType.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                autoFillAlternatives(questionTypes[position])
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun setupCorrectAnswerSpinner() {
        val correctAnswers = arrayOf("A", "B", "C", "D", "V", "F", "Aberta")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, correctAnswers)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spCorrectAnswer.adapter = adapter
    }

    // Função para auto-preencher alternativas baseado no tipo de questão
    private fun autoFillAlternatives(questionType: String) {
        when (questionType) {
            "Verdadeiro/Falso" -> {
                etAlternativeA.setText("Verdadeiro")
                etAlternativeB.setText("Falso")
                etAlternativeC.setText("")
                etAlternativeD.setText("")

                // Mostrar apenas A e B
                etAlternativeA.visibility = View.VISIBLE
                etAlternativeB.visibility = View.VISIBLE
                etAlternativeC.visibility = View.GONE
                etAlternativeD.visibility = View.GONE
                tvAlternativeA.visibility = View.VISIBLE
                tvAlternativeB.visibility = View.VISIBLE
                tvAlternativeC.visibility = View.GONE
                tvAlternativeD.visibility = View.GONE

                // Atualizar spinner de resposta correta
                updateCorrectAnswerSpinner(arrayOf("V", "F"))
                tvCorrectAnswer.visibility = View.VISIBLE
                spCorrectAnswer.visibility = View.VISIBLE
            }

            "Múltipla Escolha" -> {
                // Limpar campos para o usuário preencher
                etAlternativeA.setText("")
                etAlternativeB.setText("")
                etAlternativeC.setText("")
                etAlternativeD.setText("")

                // Mostrar todos os campos
                etAlternativeA.visibility = View.VISIBLE
                etAlternativeB.visibility = View.VISIBLE
                etAlternativeC.visibility = View.VISIBLE
                etAlternativeD.visibility = View.VISIBLE
                tvAlternativeA.visibility = View.VISIBLE
                tvAlternativeB.visibility = View.VISIBLE
                tvAlternativeC.visibility = View.VISIBLE
                tvAlternativeD.visibility = View.VISIBLE

                // Hints para orientar o usuário
                etAlternativeA.hint = "Digite a primeira alternativa"
                etAlternativeB.hint = "Digite a segunda alternativa"
                etAlternativeC.hint = "Digite a terceira alternativa"
                etAlternativeD.hint = "Digite a quarta alternativa"

                // Atualizar spinner de resposta correta
                updateCorrectAnswerSpinner(arrayOf("A", "B", "C", "D"))
                tvCorrectAnswer.visibility = View.VISIBLE
                spCorrectAnswer.visibility = View.VISIBLE
            }

            "Resposta Aberta", "Completar Lacunas" -> {
                // Limpar e ocultar campos de alternativas
                etAlternativeA.setText("")
                etAlternativeB.setText("")
                etAlternativeC.setText("")
                etAlternativeD.setText("")

                etAlternativeA.visibility = View.GONE
                etAlternativeB.visibility = View.GONE
                etAlternativeC.visibility = View.GONE
                etAlternativeD.visibility = View.GONE
                tvAlternativeA.visibility = View.GONE
                tvAlternativeB.visibility = View.GONE
                tvAlternativeC.visibility = View.GONE
                tvAlternativeD.visibility = View.GONE

                // Ocultar spinner de resposta correta
                tvCorrectAnswer.visibility = View.GONE
                spCorrectAnswer.visibility = View.GONE
            }

            "Associação" -> {
                // Mostrar todos os campos para itens de associação
                etAlternativeA.setText("")
                etAlternativeB.setText("")
                etAlternativeC.setText("")
                etAlternativeD.setText("")

                etAlternativeA.visibility = View.VISIBLE
                etAlternativeB.visibility = View.VISIBLE
                etAlternativeC.visibility = View.VISIBLE
                etAlternativeD.visibility = View.VISIBLE
                tvAlternativeA.visibility = View.VISIBLE
                tvAlternativeB.visibility = View.VISIBLE
                tvAlternativeC.visibility = View.VISIBLE
                tvAlternativeD.visibility = View.VISIBLE

                etAlternativeA.hint = "Item 1 para associar"
                etAlternativeB.hint = "Item 2 para associar"
                etAlternativeC.hint = "Item 3 para associar"
                etAlternativeD.hint = "Item 4 para associar"

                // Ocultar spinner de resposta correta para associação
                tvCorrectAnswer.visibility = View.GONE
                spCorrectAnswer.visibility = View.GONE
            }
        }
    }

    private fun updateCorrectAnswerSpinner(options: Array<String>) {
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, options)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spCorrectAnswer.adapter = adapter
    }

    private fun setupRecyclerView() {
        questionAdapter = QuestionAdapter(examQuestions) { position ->
            // Callback para remover questão
            examQuestions.removeAt(position)
            questionAdapter.notifyItemRemoved(position)
            questionAdapter.notifyItemRangeChanged(position, examQuestions.size)
        }

        rvQuestions.layoutManager = LinearLayoutManager(this)
        rvQuestions.adapter = questionAdapter
    }

    private fun setupListeners() {
        btnAddQuestion.setOnClickListener {
            addQuestion()
        }

        btnGeneratePDF.setOnClickListener {
            if (examQuestions.isNotEmpty()) {
                createPDFWithSAF()
            } else {
                Toast.makeText(this, getString(R.string.adicione_pelo_menos_uma_questao), Toast.LENGTH_SHORT).show()
            }
        }

        btnClearAll.setOnClickListener {
            clearAllFields()
        }
    }

    private fun addQuestion() {
        val question = etQuestion.text.toString().trim()
        val questionType = spQuestionType.selectedItem.toString()
        val points = etPoints.text.toString().toIntOrNull() ?: 0

        if (question.isEmpty()) {
            Toast.makeText(this, getString(R.string.digite_a_questao), Toast.LENGTH_SHORT).show()
            return
        }

        if (points <= 0) {
            Toast.makeText(this, getString(R.string.digite_a_pontuacao_da_questao), Toast.LENGTH_SHORT).show()
            return
        }

        val alternatives = listOf(
            etAlternativeA.text.toString().trim(),
            etAlternativeB.text.toString().trim(),
            etAlternativeC.text.toString().trim(),
            etAlternativeD.text.toString().trim()
        )

        val correctAnswer = when (questionType) {
            "Verdadeiro/Falso" -> spCorrectAnswer.selectedItem.toString()
            "Múltipla Escolha" -> spCorrectAnswer.selectedItem.toString()
            else -> ""
        }

        // Validar múltipla escolha
        if (questionType == "Múltipla Escolha") {
            val filledAlternatives = alternatives.count { it.isNotEmpty() }
            if (filledAlternatives < 2) {
                Toast.makeText(this, getString(R.string.preencha_pelo_menos_2_alternativas), Toast.LENGTH_SHORT).show()
                return
            }
        }

        val examQuestion = ExamQuestion(
            question = question,
            type = questionType,
            alternatives = alternatives,
            correctAnswer = correctAnswer,
            points = points
        )

        examQuestions.add(examQuestion)
        questionAdapter.notifyItemInserted(examQuestions.size - 1)

        clearQuestionFields()
        Toast.makeText(this, getString(R.string.questao_adicionada_com_sucesso), Toast.LENGTH_SHORT).show()
    }

    private fun clearQuestionFields() {
        etQuestion.setText("")
        etAlternativeA.setText("")
        etAlternativeB.setText("")
        etAlternativeC.setText("")
        etAlternativeD.setText("")
        etPoints.setText("")
        spQuestionType.setSelection(0)
        spCorrectAnswer.setSelection(0)
    }

    private fun clearAllFields() {
        // Limpar informações da prova
        etSchoolName.setText("")
        etSubject.setText("")
        etClassName.setText("")
        etDuration.setText("")
        etExamTitle.setText("")
        spExamType.setSelection(0)

        // Limpar campos de questão
        clearQuestionFields()

        // Limpar lista de questões
        examQuestions.clear()
        questionAdapter.notifyDataSetChanged()

        Toast.makeText(this, getString(R.string.todos_os_campos_foram_limpos), Toast.LENGTH_SHORT).show()
    }

    // SAF - Função para criar PDF usando Storage Access Framework
    private fun createPDFWithSAF() {
        val fileName = "Prova_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.pdf"

        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/pdf"
            putExtra(Intent.EXTRA_TITLE, fileName)

            // Opcional: definir diretório inicial (se suportado)
            putExtra(DocumentsContract.EXTRA_INITIAL_URI,
                DocumentsContract.buildRootsUri("com.android.externalstorage.documents"))
        }

        createDocumentLauncher.launch(intent)
    }

    // SAF - Gerar PDF para URI específica
    private fun generatePDFToUri(uri: Uri, examQuestions: List<ExamQuestion>) {
        try {
            contentResolver.openOutputStream(uri)?.use { outputStream ->
                val document = Document(PageSize.A4, 50f, 50f, 70f, 50f)
                val writer = PdfWriter.getInstance(document, outputStream)
                document.open()

                // Configurar fontes
                val headerFont = Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD)
                val titleFont = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD)
                val normalFont = Font(Font.FontFamily.HELVETICA, 11f, Font.NORMAL)
                val italicFont = Font(Font.FontFamily.HELVETICA, 10f, Font.ITALIC)
                val smallFont = Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL)
                val boldFont = Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD)

                // Cabeçalho oficial moçambicano
                document.add(Paragraph("República de Moçambique", headerFont).apply {
                    alignment = Element.ALIGN_CENTER
                    spacingAfter = 2f
                })

                document.add(Paragraph("Ministério da Educação", headerFont).apply {
                    alignment = Element.ALIGN_CENTER
                    spacingAfter = 2f
                })

                val schoolName = etSchoolName.text.toString().trim().ifEmpty {
                    "Conselho Nacional de Exames, Certificação e Equivalências"
                }
                document.add(Paragraph(schoolName, headerFont).apply {
                    alignment = Element.ALIGN_CENTER
                    spacingAfter = 10f
                })

                // Informações do exame
                val subject = etSubject.text.toString().trim().ifEmpty { "Matemática" }
                val className = etClassName.text.toString().trim().ifEmpty { "IFP's / IFEA's / EPF's" }
                val duration = etDuration.text.toString().trim().ifEmpty { "120" }
                val year = Calendar.getInstance().get(Calendar.YEAR)

                // Tabela com informações
                val infoTable = PdfPTable(2)
                infoTable.widthPercentage = 100f
                infoTable.setWidths(floatArrayOf(1f, 1f))

                infoTable.addCell(PdfPCell(Phrase("Ano: $year", normalFont)).apply {
                    border = Rectangle.NO_BORDER
                    paddingBottom = 5f
                    horizontalAlignment = Element.ALIGN_LEFT
                })

                infoTable.addCell(PdfPCell(Phrase("Duração: $duration Minutos", normalFont)).apply {
                    border = Rectangle.NO_BORDER
                    paddingBottom = 5f
                    horizontalAlignment = Element.ALIGN_RIGHT
                })

                document.add(infoTable)
                document.add(Paragraph(" ", smallFont))

                // Título do exame
                val title = etExamTitle.text.toString().trim().ifEmpty {
                    "Exame de Admissão de $subject aos $className - Curso Regular"
                }
                document.add(Paragraph(title, titleFont).apply {
                    alignment = Element.ALIGN_CENTER
                    spacingAfter = 15f
                })

                // Instruções baseadas nos tipos de questões
                val questionTypes = examQuestions.map { it.type }.distinct()
                val instructionText = buildInstructionText(questionTypes, examQuestions.size)

                val instructionTable = PdfPTable(1)
                instructionTable.widthPercentage = 100f

                val instructionCell = PdfPCell(Phrase(instructionText, italicFont))
                instructionCell.setPadding(10f)
                instructionCell.border = Rectangle.BOX
                instructionCell.borderWidth = 1f

                instructionTable.addCell(instructionCell)
                document.add(instructionTable)
                document.add(Paragraph(" ", normalFont))

                // Total de valores
                val totalPoints = examQuestions.sumOf { it.points.toDouble() }
                document.add(Paragraph("Total: $totalPoints valores", boldFont).apply {
                    alignment = Element.ALIGN_RIGHT
                    spacingAfter = 15f
                })

                // Adicionar questões com formatação automática
                examQuestions.forEachIndexed { index, question ->
                    addQuestionToPDF(document, question, index + 1, normalFont, smallFont, boldFont)
                }

                // Rodapé
                document.add(Paragraph(" ", normalFont))
                document.add(LineSeparator())
                document.add(Paragraph("FIM", boldFont).apply {
                    alignment = Element.ALIGN_CENTER
                    spacingBefore = 10f
                })

                document.close()

                Toast.makeText(this, getString(R.string.pdf_gerado_com_sucesso), Toast.LENGTH_LONG).show()

                // Abrir o PDF após criação
                openPDFFromUri(uri)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    // SAF - Abrir PDF usando URI
    private fun openPDFFromUri(uri: Uri) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                flags = Intent.FLAG_ACTIVITY_NO_HISTORY or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.pdf_salvo_com_sucesso_use_um_leitor_de_pdf_para_ab), Toast.LENGTH_LONG).show()
        }
    }

    // Função para construir texto de instruções baseado nos tipos de questões
    private fun buildInstructionText(questionTypes: List<String>, totalQuestions: Int): String {
        val instructions = mutableListOf<String>()

        if (questionTypes.contains("Múltipla Escolha")) {
            instructions.add("Para questões de múltipla escolha, escolha a alternativa correcta e RISQUE a letra correspondente.")
        }

        if (questionTypes.contains("Verdadeiro/Falso")) {
            instructions.add("Para questões verdadeiro/falso, marque V para verdadeiro ou F para falso.")
        }

        if (questionTypes.contains("Resposta Aberta")) {
            instructions.add("Para questões abertas, escreva sua resposta completa no espaço fornecido.")
        }

        if (questionTypes.contains("Completar Lacunas")) {
            instructions.add("Para questões de completar, preencha as lacunas com as palavras adequadas.")
        }

        if (questionTypes.contains("Associação")) {
            instructions.add("Para questões de associação, relacione os itens correctamente.")
        }

        return "Este exame contém $totalQuestions questões.\n\n" + instructions.joinToString("\n")
    }

    // Função para adicionar questão ao PDF com formatação automática
    private fun addQuestionToPDF(document: Document, question: ExamQuestion, questionNumber: Int, normalFont: Font, smallFont: Font, boldFont: Font) {
        val pointsText = if (question.points > 0) "(${question.points} valores)" else ""

        // Layout da questão com cotação
        val questionTable = PdfPTable(2)
        questionTable.widthPercentage = 100f
        questionTable.setWidths(floatArrayOf(4f, 1f))

        val questionText = "$questionNumber. ${question.question}"
        val questionCell = PdfPCell(Phrase(questionText, normalFont))
        questionCell.border = Rectangle.NO_BORDER
        questionCell.paddingBottom = 8f
        questionCell.verticalAlignment = Element.ALIGN_TOP

        val pointsCell = PdfPCell(Phrase(pointsText, normalFont))
        pointsCell.border = Rectangle.NO_BORDER
        pointsCell.horizontalAlignment = Element.ALIGN_RIGHT
        pointsCell.verticalAlignment = Element.ALIGN_TOP
        pointsCell.paddingBottom = 8f

        questionTable.addCell(questionCell)
        questionTable.addCell(pointsCell)
        document.add(questionTable)

        // Formatação baseada no tipo de questão
        when (question.type) {
            "Múltipla Escolha" -> {
                question.alternatives.forEachIndexed { altIndex, alternative ->
                    if (alternative.isNotEmpty()) {
                        val optionLetter = ('A' + altIndex).toString()
                        document.add(Paragraph("     $optionLetter) $alternative", normalFont).apply {
                            spacingAfter = 4f
                            indentationLeft = 20f
                        })
                    }
                }
            }

            "Verdadeiro/Falso" -> {
                document.add(Paragraph("      V (Verdadeiro)      F (Falso)", normalFont).apply {
                    spacingAfter = 8f
                    indentationLeft = 20f
                })
            }

            "Resposta Aberta" -> {
                document.add(Paragraph(" ", normalFont))
                document.add(Paragraph("Resposta:", smallFont))
                repeat(4) {
                    document.add(Paragraph("${"_".repeat(80)}", smallFont).apply {
                        spacingAfter = 6f
                    })
                }
            }

            "Completar Lacunas" -> {
                document.add(Paragraph(" ", normalFont))
                document.add(Paragraph("Complete as lacunas:", smallFont))
                repeat(3) {
                    document.add(Paragraph("${"_".repeat(60)}", smallFont).apply {
                        spacingAfter = 8f
                    })
                }
            }

            "Associação" -> {
                document.add(Paragraph("     Associe correctamente:", normalFont).apply {
                    spacingAfter = 4f
                    indentationLeft = 20f
                })
                question.alternatives.forEachIndexed { altIndex, alternative ->
                    if (alternative.isNotEmpty()) {
                        val number = altIndex + 1
                        document.add(Paragraph("     $number. $alternative   (   )", normalFont).apply {
                            spacingAfter = 4f
                            indentationLeft = 30f
                        })
                    }
                }
            }
        }

        document.add(Paragraph(" ", normalFont))
    }
}

// Classe de dados para ExamQuestion
data class ExamQuestion(
    val question: String,
    val type: String,
    val alternatives: List<String>,
    val correctAnswer: String,
    val points: Int
)

// Adapter para RecyclerView
class QuestionAdapter(
    private val questions: List<ExamQuestion>,
    private val onDeleteClick: (Int) -> Unit
) : RecyclerView.Adapter<QuestionAdapter.QuestionViewHolder>() {

    class QuestionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvQuestion: TextView = itemView.findViewById(R.id.tvQuestion)
        val tvQuestionType: TextView = itemView.findViewById(R.id.tvQuestionType)
        val tvPoints: TextView = itemView.findViewById(R.id.tvPoints)
        val btnDelete: Button = itemView.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): QuestionViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_question, parent, false)
        return QuestionViewHolder(view)
    }

    override fun onBindViewHolder(holder: QuestionViewHolder, position: Int) {
        val question = questions[position]

        holder.tvQuestion.text = "${position + 1}. ${question.question}"
        holder.tvQuestionType.text = "Tipo: ${question.type}"
        holder.tvPoints.text = "${question.points} valores"

        holder.btnDelete.setOnClickListener {
            onDeleteClick(position)
        }
    }

    override fun getItemCount() = questions.size
}
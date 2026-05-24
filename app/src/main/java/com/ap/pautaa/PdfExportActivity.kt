package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Document
import com.itextpdf.text.Element
import com.itextpdf.text.Font
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.Phrase
import com.itextpdf.text.pdf.ColumnText
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import com.itextpdf.text.pdf.draw.LineSeparator
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class PdfExportActivity : BaseActivity() {

    private var disciplinaId: Long = -1
    private lateinit var alunoHelper: AlunoHelper
    private var disciplinaNome: String = ""
    private var filtroAtual: String = ""

    private val corPrincipal  = BaseColor(66, 133, 244)
    private val corSecundaria = BaseColor(219, 235, 255)
    private val corHeader     = BaseColor(33, 33, 33)
    private val corZebra      = BaseColor(245, 245, 245)

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) salvarPdfComSAF(uri)
        else { Toast.makeText(this, getString(R.string.operacao_cancelada_2), Toast.LENGTH_SHORT).show(); finish() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        alunoHelper    = AlunoHelper(this)
        disciplinaId   = intent.getLongExtra("TURMA_ID", -1)
        disciplinaNome = intent.getStringExtra("TURMA_NOME") ?: "Turma"

        // Recebe filtro direto e vai logo ao PDF
        val filtroDirecto = intent.getStringExtra("FILTRO")
        if (filtroDirecto != null) {
            iniciarExportacaoSAF(filtroDirecto)
        } else {
            finish()
        }
    }

    private fun iniciarExportacaoSAF(filtro: String) {
        val todosAlunos = alunoHelper.getAlunosByDisciplina(disciplinaId)
        val alunosFiltrados = when (filtro) {
            "H"  -> todosAlunos.filter { it.genero.equals("H", ignoreCase = true) }
            "M"  -> todosAlunos.filter { it.genero.equals("M", ignoreCase = true) }
            else -> todosAlunos
        }

        if (alunosFiltrados.isEmpty()) {
            Toast.makeText(this, getString(R.string.nenhum_aluno_encontrado_com_esse_filtro), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val timestamp  = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val tipoFiltro = when (filtro) { "H" -> "_Masculino"; "M" -> "_Feminino"; else -> "_Todos" }
        filtroAtual = filtro
        createDocumentLauncher.launch("${disciplinaNome.replace(" ", "")}${tipoFiltro}_${timestamp}.pdf")
    }

    private fun salvarPdfComSAF(uri: Uri) {
        val todosAlunos = alunoHelper.getAlunosByDisciplina(disciplinaId)
        val alunosFiltrados = when (filtroAtual) {
            "H"  -> todosAlunos.filter { it.genero.equals("H", ignoreCase = true) }
            "M"  -> todosAlunos.filter { it.genero.equals("M", ignoreCase = true) }
            else -> todosAlunos
        }

        try {
            val arquivoTemp = File.createTempFile("temp_pdf", ".pdf", cacheDir)
            criarPDF(arquivoTemp, alunosFiltrados, filtroAtual)

            contentResolver.openOutputStream(uri)?.use { outputStream ->
                arquivoTemp.inputStream().use { it.copyTo(outputStream) }
            }

            arquivoTemp.delete()
            Toast.makeText(this, getString(R.string.pdf_exportado_com_sucesso), Toast.LENGTH_LONG).show()
            finish()

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun criarPDF(arquivo: File, alunos: List<Aluno>, filtro: String) {
        val documento = Document(PageSize.A4)
        documento.setMargins(36f, 36f, 50f, 50f)

        val writer = PdfWriter.getInstance(documento, FileOutputStream(arquivo))
        writer.setPageEvent(object : com.itextpdf.text.pdf.PdfPageEventHelper() {
            override fun onEndPage(writer: PdfWriter, document: Document) {
                val font   = Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, BaseColor.GRAY)
                val phrase = Phrase("Pagina ${writer.pageNumber}", font)
                val cb     = writer.directContent
                ColumnText.showTextAligned(
                    cb, Element.ALIGN_CENTER, phrase,
                    (document.right() - document.left()) / 2 + document.leftMargin(),
                    document.bottom() - 10, 0f
                )
            }
        })

        documento.open()

        val tipoFiltro = when (filtro) { "H" -> "Masculino"; "M" -> "Feminino"; else -> "Todos" }
        adicionarCabecalho(documento, tipoFiltro)
        adicionarEstatisticas(documento, alunos)
        adicionarLegendas(documento)
        adicionarTabela(documento, alunos)
        adicionarRodape(documento)

        documento.close()
    }

    private fun adicionarCabecalho(documento: Document, filtro: String) {
        documento.add(Paragraph("LISTA DE ALUNOS: $filtro",
            Font(Font.FontFamily.HELVETICA, 24f, Font.BOLD, corPrincipal)).apply {
            alignment    = Element.ALIGN_CENTER
            spacingAfter = 10f
        })
        val dataFormatada = SimpleDateFormat("dd/MM/yyyy 'as' HH:mm", Locale.getDefault()).format(Date())
        documento.add(Paragraph("Relatorio gerado em: $dataFormatada",
            Font(Font.FontFamily.HELVETICA, 10f, Font.ITALIC, BaseColor.GRAY)).apply {
            alignment    = Element.ALIGN_RIGHT
            spacingAfter = 15f
        })
    }

    private fun adicionarEstatisticas(documento: Document, alunos: List<Aluno>) {
        documento.add(Paragraph("ESTATISTICAS",
            Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, corHeader)).apply {
            spacingBefore = 10f; spacingAfter = 10f
        })

        val tabela = PdfPTable(5).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(1f, 1f, 1f, 1f, 1f))
            spacingAfter = 15f
        }

        val fonteH = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, BaseColor.WHITE)
        val fonteV = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, corHeader)

        listOf("Total", "Homens", "Mulheres", "Orfaos", "Deficiencia").forEach { titulo ->
            tabela.addCell(PdfPCell(Paragraph(titulo, fonteH)).apply {
                backgroundColor     = corPrincipal
                horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment   = Element.ALIGN_MIDDLE
                setPadding(8f); borderWidth = 0f
            })
        }

        listOf(
            alunos.size,
            alunos.count { it.genero.equals("H", ignoreCase = true) },
            alunos.count { it.genero.equals("M", ignoreCase = true) },
            alunos.count { it.ehOrfao },
            alunos.count { it.temDeficiencia }
        ).forEach { valor ->
            tabela.addCell(PdfPCell(Paragraph(valor.toString(), fonteV)).apply {
                backgroundColor     = corSecundaria
                horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment   = Element.ALIGN_MIDDLE
                setPadding(10f); borderWidth = 0f
            })
        }
        documento.add(tabela)
    }

    private fun adicionarLegendas(documento: Document) {
        documento.add(Paragraph("LEGENDAS",
            Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD, corHeader)).apply {
            spacingBefore = 10f; spacingAfter = 8f
        })
        val fonte  = Font(Font.FontFamily.HELVETICA, 10f)
        val tabela = PdfPTable(2).apply {
            widthPercentage     = 60f
            setWidths(floatArrayOf(1f, 4f))
            horizontalAlignment = Element.ALIGN_LEFT
            spacingAfter        = 15f
        }
        addCellLegenda(tabela, "H", "Masculino/Homem", fonte)
        addCellLegenda(tabela, "M", "Feminino/Mulher", fonte)
        documento.add(tabela)
    }

    private fun addCellLegenda(tabela: PdfPTable, codigo: String, descricao: String, fonte: Font) {
        tabela.addCell(PdfPCell(Paragraph(codigo,
            Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD))).apply {
            horizontalAlignment = Element.ALIGN_CENTER
            backgroundColor     = corSecundaria
            setPadding(5f); borderWidth = 0.5f; borderColor = BaseColor.LIGHT_GRAY
        })
        tabela.addCell(PdfPCell(Paragraph(descricao, fonte)).apply {
            setPadding(5f); borderWidth = 0.5f; borderColor = BaseColor.LIGHT_GRAY
        })
    }

    private fun adicionarTabela(documento: Document, alunos: List<Aluno>) {
        documento.add(Paragraph("LISTA DETALHADA DE ALUNOS",
            Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, corHeader)).apply {
            spacingBefore = 10f; spacingAfter = 10f
        })

        val tabela = PdfPTable(5).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(0.8f, 3.5f, 1f, 1f, 3f))
            spacingBefore = 5f
        }

        val fonteHeader  = Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, BaseColor.WHITE)
        val fonteNormal  = Font(Font.FontFamily.HELVETICA, 9f)
        val fonteNegrito = Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD)

        listOf("No", "Nome Completo", "Genero", "Idade", "Observacoes").forEach {
            addCellHeader(tabela, it, fonteHeader)
        }

        alunos.forEachIndexed { index, aluno ->
            val corFundo = if (index % 2 == 0) corZebra else BaseColor.WHITE
            addCell(tabela, (index + 1).toString(), fonteNegrito, corFundo, Element.ALIGN_CENTER)
            addCell(tabela, aluno.nome, fonteNormal, corFundo, Element.ALIGN_LEFT)
            addCell(tabela, if (aluno.genero.equals("H", true)) "M" else "F", fonteNegrito, corFundo, Element.ALIGN_CENTER)
            addCell(tabela, "${aluno.idade} anos", fonteNormal, corFundo, Element.ALIGN_CENTER)
            val obs = StringBuilder()
            if (aluno.temDeficiencia) obs.append("Deficiencia: ${aluno.tipoDeficiencia}")
            if (aluno.ehOrfao) { if (obs.isNotEmpty()) obs.append("\n"); obs.append("Orfao: ${aluno.tipoOrfao}") }
            addCell(tabela, obs.toString(), fonteNormal, corFundo, Element.ALIGN_LEFT)
        }
        documento.add(tabela)
    }

    private fun adicionarRodape(documento: Document) {
        documento.add(Paragraph(" ", Font(Font.FontFamily.HELVETICA, 10f)))
        documento.add(LineSeparator(1f, 100f, BaseColor.LIGHT_GRAY, Element.ALIGN_CENTER, -5f))
        documento.add(Paragraph(
            "Este documento foi gerado automaticamente pelo aplicativo PAUTA.\n${Calendar.getInstance().get(Calendar.YEAR)}.",
            Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, BaseColor.GRAY)
        ).apply { alignment = Element.ALIGN_CENTER; spacingBefore = 8f })
    }

    private fun addCellHeader(tabela: PdfPTable, texto: String, fonte: Font) {
        tabela.addCell(PdfPCell(Paragraph(texto, fonte)).apply {
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment   = Element.ALIGN_MIDDLE
            setPadding(8f)
            backgroundColor = corPrincipal
            borderColor     = BaseColor.WHITE
            borderWidth     = 1f
        })
    }

    private fun addCell(tabela: PdfPTable, texto: String, fonte: Font, corFundo: BaseColor, alinhamento: Int) {
        tabela.addCell(PdfPCell(Paragraph(texto, fonte)).apply {
            setPadding(6f)
            backgroundColor     = corFundo
            horizontalAlignment = alinhamento
            verticalAlignment   = Element.ALIGN_MIDDLE
            borderColor         = BaseColor.LIGHT_GRAY
            borderWidth         = 0.5f
        })
    }
}

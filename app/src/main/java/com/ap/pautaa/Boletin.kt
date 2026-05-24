
package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import java.io.ByteArrayOutputStream

class Boletin : BaseActivity() {

    private lateinit var txtStatus: TextView

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        uri?.let {
            gerarBoletimPDF(it)
            txtStatus.visibility = android.view.View.VISIBLE
            txtStatus.text = "PDF gerado com sucesso!"
        } ?: run {
            Toast.makeText(this, getString(R.string.operacao_cancelada), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_boletin)

        val btnGerarPDF = findViewById<Button>(R.id.btnGerarPDF)
        txtStatus = findViewById(R.id.txtStatus)

        btnGerarPDF.setOnClickListener {
            val fileName = "Boletim_Inscricao_Exame_${System.currentTimeMillis()}.pdf"
            createDocumentLauncher.launch(fileName)
        }
    }

    private fun gerarBoletimPDF(uri: Uri) {
        try {
            val document = Document(PageSize.A4)
            document.setMargins(50f, 50f, 40f, 40f)

            val outputStream = contentResolver.openOutputStream(uri)

            if (outputStream == null) {
                Toast.makeText(this, getString(R.string.erro_ao_criar_arquivo), Toast.LENGTH_LONG).show()
                return
            }

            val writer = PdfWriter.getInstance(document, outputStream)
            document.open()

            // Fonts Arial 12
            val fontNormal = FontFactory.getFont(FontFactory.HELVETICA, 12f, BaseColor.BLACK)
            val fontBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, BaseColor.BLACK)
            val fontSmall = FontFactory.getFont(FontFactory.HELVETICA, 10f, BaseColor.BLACK)
            val fontTableHeader = FontFactory.getFont(FontFactory.HELVETICA, 9f, BaseColor.BLACK)
            val fontTable = FontFactory.getFont(FontFactory.HELVETICA, 11f, BaseColor.BLACK)

            // Adicionar brasão
            try {
                val bitmap = android.graphics.BitmapFactory.decodeResource(resources, R.drawable.emblema)
                val stream = ByteArrayOutputStream()
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
                val image = Image.getInstance(stream.toByteArray())

                image.scaleToFit(60f, 60f)
                image.alignment = Element.ALIGN_CENTER
                document.add(image)
            } catch (e: Exception) {
                // Brasão não encontrado
            }

            document.add(Chunk.NEWLINE)

            // Cabeçalho
            addCenteredParagraph(document, "REPÚBLICA DE MOÇAMBIQUE", fontNormal, 1f)
            addCenteredParagraph(document, "Ministério de Educação e Desenvolvimento Humano", fontNormal, 1f)
            addCenteredParagraph(document, "Direcção Nacional do Ensino Básico", fontNormal, 1f)
            addCenteredParagraph(document, "Serviço Distrital de Educação, Juventude e Tecnologia de Monapo", fontNormal, 1f)

            document.add(Chunk.NEWLINE)

            // Título
            addCenteredParagraph(document, "Boletim de Inscrição de Exame", fontBold, 8f)

            // Texto de inscrição com linhas para preencher
            val p1 = Paragraph()
            p1.font = fontNormal
            p1.alignment = Element.ALIGN_JUSTIFIED
            p1.setLeading(14f)
            p1.add("______________________ do sexo ____________ nascido (a) no dia _____ de ___________ ")
            p1.add("de _______ em ____________, Província de _____________, Distrito de ____________ filho (a) de ")
            p1.add("______________________ e de ______________________, residência em _________________ tendo ")
            p1.add("Frequentado a 6.ª Classe do Ensino Primário na Escola Básica de ________________________ no ")
            p1.add("Presente ano, candidata-se a exame.")
            document.add(p1)

            document.add(Paragraph(" ", fontSmall))

            // Data e assinatura do diretor
            val pData = Paragraph()
            pData.font = fontNormal
            pData.alignment = Element.ALIGN_RIGHT
            pData.add("_____________, de _____________ de 20____")
            document.add(pData)

            document.add(Paragraph(" ", fontSmall))

            val pDirector = Paragraph()
            pDirector.font = fontNormal
            pDirector.alignment = Element.ALIGN_RIGHT
            pDirector.add("O /a Director/a")
            pDirector.spacingAfter=8f
            document.add(pDirector)

            val pAssinaturaDir = Paragraph()
            pAssinaturaDir.font = fontNormal
            pAssinaturaDir.alignment = Element.ALIGN_RIGHT
            pAssinaturaDir.add("_________________________________")
            pAssinaturaDir.spacingAfter=18f
            document.add(pAssinaturaDir)

            document.add(Paragraph(" ", fontSmall))

            // Termo de Exame
            addCenteredParagraph(document, "Termo de Exame", fontBold, 5f)

            // Texto do termo de exame
            val p2 = Paragraph()
            p2.font = fontNormal
            p2.alignment = Element.ALIGN_JUSTIFIED
            p2.setLeading(14f)
            p2.add("O indivíduo acima identificado, submeteu – se às provas de exame do Ensino Primário da 6.ª classe na Escola ")
            p2.add("Básica de _________________ nos dias ______________________________ de 20____ e foi (a)____________")
            document.add(p2)

            document.add(Paragraph(" ", fontSmall))

            // Tabela de classificação - COMPACTA
            val table = PdfPTable(5)
            table.widthPercentage = 100f
            table.setWidths(floatArrayOf(3f, 2f, 2.5f, 2.5f, 1.5f))
            table.spacingBefore = 5f
            table.spacingAfter = 5f

            // Cabeçalho da tabela
            addHeaderCell(table, "DISCIPLINAS", fontTableHeader)
            addHeaderCell(table, "MÉDIA DO\nCICLO", fontTableHeader)
            addHeaderCell(table, "NOTA DO\nEXAME ESCRITO", fontTableHeader)
            addHeaderCell(table, "NOTA VOTADA\nEM CONSELHO", fontTableHeader)
            addHeaderCell(table, "OBSERV.", fontTableHeader)

            // Linhas de disciplinas - altura reduzida
            addDisciplinaRow(table, "Português", fontTable)
            addDisciplinaRow(table, "Ciências Naturais", fontTable)
            addDisciplinaRow(table, "Matemática", fontTable)
            addDisciplinaRow(table, "Ciências Sócias", fontTable)
            addDisciplinaRow(table, "Ed. Visual e Ofícios", fontTable)
            addDisciplinaRow(table, "Educação Física", fontTable)

            document.add(table)

            // Média global
            val pMedia = Paragraph()
            pMedia.font = fontNormal
            pMedia.add("Média global: _____________ (______) Valores")
            pMedia.spacingBefore = 8f
            document.add(pMedia)

            // Aprovação
            val pAprovacao = Paragraph()
            pAprovacao.font = fontNormal
            pAprovacao.add("a) Aprovado/a ou Reprovado/a")
            pAprovacao.spacingBefore = 5f
            document.add(pAprovacao)

            document.add(Paragraph(" ", fontSmall))

            // Certificado passado (ESQUERDA) e O Júri (DIREITA) - NA MESMA LINHA
            val tableCertificadoJuri = PdfPTable(2)
            tableCertificadoJuri.widthPercentage = 100f
            tableCertificadoJuri.spacingBefore = 5f

            // Coluna ESQUERDA - Certificado passado em
            val cellEsquerda = PdfPCell()
            cellEsquerda.border = Rectangle.NO_BORDER
            val pCertificado = Paragraph()
            pCertificado.alignment = Element.ALIGN_LEFT
            pCertificado.add(Phrase("Certificado passado em\n", fontNormal))
            pCertificado.add(Phrase("\n_______/_______________/20_____", fontNormal))
            cellEsquerda.addElement(pCertificado)

            // Coluna DIREITA - O Júri
            val cellDireita = PdfPCell()
            cellDireita.border = Rectangle.NO_BORDER
            val pJuri = Paragraph()
            pJuri.alignment = Element.ALIGN_RIGHT
            pJuri.add(Phrase("O Júri\n", fontNormal))
            pJuri.add(Phrase("\n_________________________________", fontNormal))
            cellDireita.addElement(pJuri)

            tableCertificadoJuri.addCell(cellEsquerda)
            tableCertificadoJuri.addCell(cellDireita)

            document.add(tableCertificadoJuri)

            // Segunda linha de assinatura do júri (centralizada embaixo)
            val pJuri2 = Paragraph()
            pJuri2.font = fontNormal
            pJuri2.alignment = Element.ALIGN_RIGHT
            pJuri2.add("\n\n_________________________________")
            pJuri2.spacingBefore = 5f
            document.add(pJuri2)

            document.close()
            outputStream.close()

            Toast.makeText(this, getString(R.string.pdf_gerado_com_sucesso), Toast.LENGTH_LONG).show()

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun addCenteredParagraph(document: Document, text: String, font: Font, spacingAfter: Float = 0f) {
        val paragraph = Paragraph(text, font)
        paragraph.alignment = Element.ALIGN_CENTER
        paragraph.spacingAfter = spacingAfter
        document.add(paragraph)
    }

    private fun addHeaderCell(table: PdfPTable, text: String, font: Font) {
        val cell = PdfPCell(Phrase(text, font))
        cell.horizontalAlignment = Element.ALIGN_CENTER
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(3f)
        cell.borderWidth = 1f
        cell.minimumHeight = 20f
        table.addCell(cell)
    }

    private fun addDisciplinaRow(table: PdfPTable, disciplina: String, font: Font) {
        // Nome da disciplina
        val cell1 = PdfPCell(Phrase(disciplina, font))
        cell1.setPadding(3f)
        cell1.borderWidth = 1f
        cell1.minimumHeight = 18f
        table.addCell(cell1)

        // Células vazias para preenchimento manual - altura reduzida
        for (i in 0..3) {
            val cell = PdfPCell(Phrase("", font))
            cell.setPadding(3f)
            cell.borderWidth = 1f
            cell.minimumHeight = 18f
            table.addCell(cell)
        }
    }
}

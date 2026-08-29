package com.ap.pautaa.main.ui.notas

import android.content.Context
import android.net.Uri
import com.ap.pautaa.Aluno
import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Document
import com.itextpdf.text.Element
import com.itextpdf.text.Font
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.Phrase
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Geração e exportação da caderneta de notas — PDF local (iText) e
 * Word/Excel remoto (Cloud Function `gerarCaderneta`).
 *
 * Antes desta classe, a `NotaActivity` e o `LancamentoRapidoFragment`
 * tinham exatamente a mesma lógica de exportação copiada duas vezes
 * (~150 linhas cada). Ambos passam agora a chamar isto — uma única
 * implementação para manter, com o mesmo comportamento visual/funcional
 * de sempre.
 */
class CadernetaExporter(
    private val context: Context,
    private val notasCache: NotasCache,
    private val alunosList: () -> List<Aluno>,
    private val disciplinaNome: () -> String,
    private val turmaId: () -> Long
) {
    private val fmt = DecimalFormat("#0.0")

    fun nomeArquivoPdf(): String =
        "Caderneta${disciplinaNome().replace(" ", "")}_${System.currentTimeMillis()}.pdf"

    fun nomeArquivoRemoto(formato: String): String {
        val ext = if (formato == "xlsx") "xlsx" else "docx"
        val data = SimpleDateFormat("ddMMyyyy", Locale.getDefault()).format(Date())
        return "Caderneta_${disciplinaNome().replace(" ", "_")}_$data.$ext"
    }

    /** Gera o PDF (21 colunas: Nº, Aluno + 3×[1ºACS,2ºACS,3ºACS,MACS,AT,MT] + MF) no [uri]. */
    suspend fun exportarPdf(uri: Uri): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) {
            val document = Document(PageSize.A4.rotate())
            val destino = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Não foi possível abrir o ficheiro de destino")
            destino.use { out ->
                PdfWriter.getInstance(document, out)
                document.open()
                escreverTabela(document)
                document.close()
            }
        }
    }

    private fun escreverTabela(document: Document) {
        val alunos = alunosList()

        val titleFont = Font(Font.FontFamily.HELVETICA, 18f, Font.BOLD, BaseColor(0, 102, 204))
        document.add(Paragraph("Notas — ${disciplinaNome()}", titleFont).apply {
            alignment = Element.ALIGN_CENTER; spacingAfter = 20f
        })
        document.add(Paragraph(
            "Turma: ${turmaId()}  |  ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())}",
            Font(Font.FontFamily.HELVETICA, 12f)
        ).apply { alignment = Element.ALIGN_CENTER; spacingAfter = 20f })

        val table = PdfPTable(21).apply { widthPercentage = 100f }
        table.setWidths(FloatArray(21).also { w ->
            w[0] = 0.7f; w[1] = 3.5f
            for (i in 2..19) w[i] = 0.8f
            w[20] = 1.2f
        })

        val hFont = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, BaseColor.WHITE)
        val shFont = Font(Font.FontFamily.HELVETICA, 8f, Font.BOLD, BaseColor.WHITE)
        val nFont = Font(Font.FontFamily.HELVETICA, 8f, Font.NORMAL)
        val bFont = Font(Font.FontFamily.HELVETICA, 8f, Font.BOLD)
        val darkBg = BaseColor(44, 62, 80)
        val blueBg = BaseColor(52, 152, 219)

        fun cell(text: String, font: Font, bg: BaseColor, rs: Int = 1, cs: Int = 1) =
            PdfPCell(Phrase(text, font)).apply {
                backgroundColor = bg
                horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment = Element.ALIGN_MIDDLE
                rowspan = rs; colspan = cs
                paddingTop = 8f; paddingBottom = 8f
            }

        table.addCell(cell("Nº", hFont, darkBg, rs = 2))
        table.addCell(cell("Aluno", hFont, darkBg, rs = 2))
        repeat(3) { i -> table.addCell(cell("${i + 1}º Trimestre", hFont, blueBg, cs = 6)) }
        table.addCell(cell("MF", hFont, darkBg, rs = 2))
        repeat(3) {
            listOf("1ºACS", "2ºACS", "3ºACS", "MACS", "AT", "MT").forEach { c ->
                table.addCell(PdfPCell(Phrase(c, shFont)).apply {
                    backgroundColor = BaseColor(41, 128, 185)
                    horizontalAlignment = Element.ALIGN_CENTER
                    verticalAlignment = Element.ALIGN_MIDDLE
                    paddingTop = 5f; paddingBottom = 5f
                })
            }
        }

        for ((index, aluno) in alunos.withIndex()) {
            val notas = notasCache.getAluno(aluno.id)

            table.addCell(PdfPCell(Phrase("${index + 1}", nFont)).apply {
                horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment = Element.ALIGN_MIDDLE
                backgroundColor = BaseColor(240, 240, 240)
                paddingTop = 5f; paddingBottom = 5f
            })
            table.addCell(PdfPCell(Phrase(aluno.nome, nFont)).apply {
                horizontalAlignment = Element.ALIGN_LEFT
                verticalAlignment = Element.ALIGN_MIDDLE
                backgroundColor = BaseColor(240, 240, 240)
                paddingLeft = 5f; paddingTop = 5f; paddingBottom = 5f
            })

            for (i in 0..17) {
                val nota = notas[i] ?: ""
                val isCalc = i % 6 == 3 || i % 6 == 5
                table.addCell(PdfPCell(Phrase(nota, if (isCalc) bFont else nFont)).apply {
                    horizontalAlignment = Element.ALIGN_CENTER
                    verticalAlignment = Element.ALIGN_MIDDLE
                    backgroundColor = if (isCalc) BaseColor(225, 225, 225) else BaseColor.WHITE
                    paddingTop = 5f; paddingBottom = 5f
                })
            }

            val mts = listOf(5, 11, 17).mapNotNull { idx -> notas[idx]?.replace(",", ".")?.toFloatOrNull() }
            val (mediaStr, tColor) = if (mts.isNotEmpty()) {
                val m = mts.average().toFloat()
                fmt.format(m) to (if (m < 10f) BaseColor.RED else BaseColor(0, 128, 0))
            } else "-" to BaseColor.BLACK

            table.addCell(PdfPCell(
                Phrase(mediaStr, Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, tColor))
            ).apply {
                horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment = Element.ALIGN_MIDDLE
                backgroundColor = BaseColor(225, 225, 225)
                paddingTop = 5f; paddingBottom = 5f
            })
        }

        document.add(table)
    }

    /** Chama a Cloud Function `gerarCaderneta` e devolve os bytes do ficheiro gerado. */
    suspend fun gerarCadernetaRemota(formato: String): Result<ByteArray> = runCatching {
        val payload = alunosList().map { aluno ->
            val notas = notasCache.getAluno(aluno.id)
            hashMapOf(
                "nome" to aluno.nome,
                "notas" to (0..17).map { notas[it] ?: "" }
            )
        }
        val result = Firebase.functions.getHttpsCallable("gerarCaderneta")
            .call(
                hashMapOf(
                    "alunos" to payload,
                    "disciplina" to disciplinaNome(),
                    "turma" to turmaId().toString(),
                    "formato" to formato
                )
            ).await()

        @Suppress("UNCHECKED_CAST")
        val base64 = (result.getData() as Map<String, Any>)["base64"] as String
        android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
    }

    /** Grava bytes arbitrários (PDF/Word/Excel já gerados) no [uri] escolhido pelo utilizador. */
    suspend fun gravarBytes(uri: Uri, bytes: ByteArray): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) {
            val destino = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Não foi possível abrir o ficheiro de destino")
            destino.use { it.write(bytes) }
        }
    }
}

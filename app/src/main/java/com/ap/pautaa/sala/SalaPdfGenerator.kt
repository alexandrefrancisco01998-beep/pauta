package com.ap.pautaa.sala

import android.app.ProgressDialog
import android.content.Context
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.LifecycleCoroutineScope
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import com.itextpdf.text.pdf.draw.LineSeparator
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.round

class SalaPdfGenerator(
    private val context: Context,
    private val lifecycleScope: LifecycleCoroutineScope,
    private val sala: Sala
) {

    private val firestore = FirebaseFirestore.getInstance()
    private val mediaFormatada = DecimalFormat("#0.0")

    // ── Dados carregados do Firestore ────────────────────────────────────────
    data class AlunoFirestore(
        val firestoreId: String,
        val nome: String
    )

    data class DisciplinaFirestore(
        val firestoreId: String,
        val nome: String
    )

    // campo_0..17 → índices:
    // 0,1,2 = ACS1,ACS2,ACS3   3=MACS   4=AT   5=MT   (por trimestre × 3)
    data class NotasAluno(
        val campos: List<String>  // tamanho 18
    ) {
        fun campo(i: Int) = campos.getOrElse(i) { "" }
        fun mt(trimestre: Int) = campo((trimestre - 1) * 6 + 5)
            .replace(",", ".").toFloatOrNull()
    }

    // ── Entrada pública ──────────────────────────────────────────────────────

    fun gerar(uri: Uri) {
        val progressDialog = ProgressDialog(context).apply {
            setTitle("A criar Pauta")
            setMessage("A carregar dados...")
            isIndeterminate = false
            setProgressStyle(ProgressDialog.STYLE_HORIZONTAL)
            setCancelable(false)
            show()
        }

        lifecycleScope.launch {
            try {
                // ── 1. Disciplinas ───────────────────────────────────────
                withContext(Dispatchers.Main) {
                    progressDialog.setMessage("A carregar disciplinas...")
                }

                val disciplinas = carregarDisciplinas()
                if (disciplinas.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        progressDialog.dismiss()
                        Toast.makeText(context, "Nenhuma disciplina encontrada", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                // ── 2. Alunos ────────────────────────────────────────────
                withContext(Dispatchers.Main) {
                    progressDialog.setMessage("A carregar alunos...")
                    progressDialog.max = disciplinas.size + 2
                    progressDialog.progress = 1
                }

                val alunos = carregarAlunos()
                if (alunos.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        progressDialog.dismiss()
                        Toast.makeText(context, "Nenhum aluno encontrado", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                // ── 3. Notas por disciplina (em paralelo) ────────────────
                // notasMap[alunoFirestoreId][disciplinaFirestoreId] = NotasAluno
                val notasMap = mutableMapOf<String, MutableMap<String, NotasAluno>>()
                alunos.forEach { notasMap[it.firestoreId] = mutableMapOf() }

                for ((dIdx, disciplina) in disciplinas.withIndex()) {
                    withContext(Dispatchers.Main) {
                        progressDialog.setMessage("A carregar: ${disciplina.nome}")
                        progressDialog.progress = dIdx + 2
                    }

                    // Todos os alunos desta disciplina são buscados em paralelo
                    val jobs = alunos.map { aluno ->
                        lifecycleScope.async(Dispatchers.IO) {
                            try {
                                val doc = firestore.collection("salas")
                                    .document(sala.id)
                                    .collection("alunos")
                                    .document(aluno.firestoreId)
                                    .collection("notas")
                                    .document(disciplina.firestoreId)
                                    .get()
                                    .await()

                                val campos = (0..17).map { i ->
                                    doc.getString("campo_$i") ?: ""
                                }
                                Pair(aluno.firestoreId, NotasAluno(campos))
                            } catch (e: Exception) {
                                Log.e("SalaPdfGenerator", "Erro notas ${aluno.nome}/${disciplina.nome}", e)
                                Pair(aluno.firestoreId, NotasAluno(List(18) { "" }))
                            }
                        }
                    }

                    jobs.awaitAll().forEach { (alunoId, notas) ->
                        notasMap[alunoId]!![disciplina.firestoreId] = notas
                    }
                }

                // ── 4. Criar PDF ─────────────────────────────────────────
                withContext(Dispatchers.Main) {
                    progressDialog.setMessage("A criar PDF...")
                    progressDialog.progress = progressDialog.max
                }

                criarPdf(uri, alunos, disciplinas, notasMap)

                withContext(Dispatchers.Main) {
                    progressDialog.dismiss()
                    Toast.makeText(context, "Pauta criada com sucesso!", Toast.LENGTH_LONG).show()
                }

            } catch (e: Exception) {
                Log.e("SalaPdfGenerator", "Erro geral", e)
                withContext(Dispatchers.Main) {
                    progressDialog.dismiss()
                    Toast.makeText(context, "Erro ao criar pauta: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // ── Firestore ────────────────────────────────────────────────────────────

    private suspend fun carregarDisciplinas(): List<DisciplinaFirestore> {
        return try {
            firestore.collection("salas")
                .document(sala.id)
                .collection("disciplinas")
                .get()
                .await()
                .mapNotNull { doc ->
                    val nome = doc.getString("nome") ?: return@mapNotNull null
                    DisciplinaFirestore(firestoreId = doc.id, nome = nome)
                }
                .sortedBy { it.nome }
        } catch (e: Exception) {
            Log.e("SalaPdfGenerator", "Erro ao carregar disciplinas", e)
            emptyList()
        }
    }

    private suspend fun carregarAlunos(): List<AlunoFirestore> {
        return try {
            firestore.collection("salas")
                .document(sala.id)
                .collection("alunos")
                .orderBy("nome")
                .get()
                .await()
                .mapNotNull { doc ->
                    val nome = doc.getString("nome") ?: return@mapNotNull null
                    AlunoFirestore(firestoreId = doc.id, nome = nome)
                }
        } catch (e: Exception) {
            Log.e("SalaPdfGenerator", "Erro ao carregar alunos", e)
            emptyList()
        }
    }

    // ── PDF ──────────────────────────────────────────────────────────────────

    private suspend fun criarPdf(
        uri: Uri,
        alunos: List<AlunoFirestore>,
        disciplinas: List<DisciplinaFirestore>,
        notasMap: Map<String, Map<String, NotasAluno>>
    ) {
        val disciplinasLimitadas = disciplinas.take(12)
        val anoAtual = Calendar.getInstance().get(Calendar.YEAR)

        // Colunas: Nº + Nome + (4 por disciplina) + MG + Resultado
        val totalColunas = 2 + disciplinasLimitadas.size * 4 + 2

        val document = Document(PageSize.A2.rotate(), 40f, 40f, 40f, 40f)

        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                PdfWriter.getInstance(document, outputStream)
                document.open()

                val PRETO   = BaseColor.BLACK
                val BRANCO  = BaseColor.WHITE
                val CINZA   = BaseColor(235, 235, 235)

                val fonteH1        = Font(Font.FontFamily.TIMES_ROMAN, 22f, Font.BOLD,   PRETO)
                val fonteH2        = Font(Font.FontFamily.TIMES_ROMAN, 14f, Font.BOLD,   PRETO)
                val fonteSubtitulo = Font(Font.FontFamily.TIMES_ROMAN, 12f, Font.BOLD,   PRETO)
                val fonteTitulo    = Font(Font.FontFamily.TIMES_ROMAN, 10f, Font.BOLD,   PRETO)
                val fonteNormal    = Font(Font.FontFamily.TIMES_ROMAN, 9f,  Font.NORMAL, PRETO)
                val fonteItalico   = Font(Font.FontFamily.TIMES_ROMAN, 9f,  Font.ITALIC, PRETO)
                val fontePequena   = Font(Font.FontFamily.TIMES_ROMAN, 8f,  Font.BOLD,   PRETO)
                val fonteHomolog   = Font(Font.FontFamily.TIMES_ROMAN, 9f,  Font.NORMAL, PRETO)
                val fonteHomologB  = Font(Font.FontFamily.TIMES_ROMAN, 9f,  Font.BOLD,   PRETO)
                val fonteRodape    = Font(Font.FontFamily.TIMES_ROMAN, 8f,  Font.NORMAL, BaseColor(100, 100, 100))

                // ── Cabeçalho institucional ──────────────────────────────
                val layoutTable = PdfPTable(3).apply {
                    widthPercentage = 100f
                    setWidths(floatArrayOf(20f, 60f, 20f))
                }

                // Esquerda — vazia
                layoutTable.addCell(PdfPCell().apply {
                    border        = Rectangle.NO_BORDER
                    minimumHeight = 180f
                })

                // Centro — emblema + títulos
                val celulaCentro = PdfPCell().apply {
                    border              = Rectangle.NO_BORDER
                    verticalAlignment   = Element.ALIGN_MIDDLE
                    horizontalAlignment = Element.ALIGN_CENTER
                    minimumHeight       = 180f
                    setPaddingBottom(10f)
                }
                try {
                    val bytes = context.assets.open("emblema.png").readBytes()
                    val logo  = Image.getInstance(bytes).apply {
                        scaleToFit(80f, 80f)
                        alignment    = Element.ALIGN_CENTER
                        spacingAfter = 8f
                    }
                    celulaCentro.addElement(logo)
                } catch (e: Exception) {
                    celulaCentro.addElement(Paragraph("[ EMBLEMA ]", fonteNormal).apply {
                        alignment    = Element.ALIGN_CENTER
                        spacingAfter = 8f
                    })
                }

                celulaCentro.addElement(
                    Chunk(LineSeparator(0.8f, 60f, PRETO, Element.ALIGN_CENTER, -4f))
                )

                fun addCentro(texto: String, fonte: Font, espaco: Float = 5f) {
                    celulaCentro.addElement(Paragraph(texto, fonte).apply {
                        alignment    = Element.ALIGN_CENTER
                        spacingAfter = espaco
                    })
                }

                addCentro("REPÚBLICA DE MOÇAMBIQUE",          fonteH1, 6f)
                addCentro("MINISTÉRIO DA EDUCAÇÃO E CULTURA", fonteH2, 5f)
                addCentro(sala.criadorNome.uppercase(),        fonteH2, 8f)
                addCentro(
                    "PAUTA DE AVALIAÇÃO  –  ${sala.classe}  –  ${sala.nome.uppercase()}  –  ANO LETIVO $anoAtual",
                    fonteSubtitulo, 0f
                )
                layoutTable.addCell(celulaCentro)

                // Direita — homologação
                val celulaDir = PdfPCell().apply {
                    border            = Rectangle.NO_BORDER
                    paddingLeft       = 12f
                    verticalAlignment = Element.ALIGN_MIDDLE
                    minimumHeight     = 180f
                }
                val tblHomolog = PdfPTable(1).apply { widthPercentage = 100f }
                tblHomolog.addCell(PdfPCell().apply {
                    backgroundColor   = BRANCO
                    borderColor       = PRETO
                    borderWidth       = 1f
                    setPadding(12f)
                    minimumHeight     = 160f
                    verticalAlignment = Element.ALIGN_MIDDLE

                    addElement(Paragraph("HOMOLOGAÇÃO DO DIRECTOR", fonteHomologB).apply {
                        alignment    = Element.ALIGN_CENTER
                        spacingAfter = 12f
                    })
                    listOf("1º TRIMESTRE", "2º TRIMESTRE", "3º TRIMESTRE").forEach { tri ->
                        addElement(Paragraph("$tri: ________  Data: ____/____/$anoAtual", fonteHomolog).apply {
                            spacingAfter = 8f
                        })
                    }
                    addElement(Paragraph("Assinatura e Carimbo",
                        Font(Font.FontFamily.TIMES_ROMAN, 7f, Font.ITALIC, PRETO)
                    ).apply { alignment = Element.ALIGN_CENTER })
                })
                celulaDir.addElement(tblHomolog)
                layoutTable.addCell(celulaDir)

                document.add(layoutTable)
                document.add(Paragraph(" "))

                // ── Tabela de dados ──────────────────────────────────────
                val table = PdfPTable(totalColunas).apply {
                    widthPercentage     = 100f
                    horizontalAlignment = Element.ALIGN_CENTER
                    spacingBefore       = 4f
                    headerRows          = 2
                }

                val colWidths = mutableListOf<Float>()
                colWidths.add(2.5f)   // Nº
                colWidths.add(12f)    // Nome
                repeat(disciplinasLimitadas.size) { repeat(4) { colWidths.add(2.4f) } }
                colWidths.add(2.8f)   // MG
                colWidths.add(7f)     // Resultado
                table.setWidths(colWidths.toFloatArray())

                fun celCab(
                    texto: String,
                    fonte: Font = fonteTitulo,
                    rowspan: Int = 1,
                    colspan: Int = 1
                ) = PdfPCell(Phrase(texto, fonte)).apply {
                    this.rowspan        = rowspan
                    this.colspan        = colspan
                    backgroundColor     = BRANCO
                    horizontalAlignment = Element.ALIGN_CENTER
                    verticalAlignment   = Element.ALIGN_MIDDLE
                    borderColor         = PRETO
                    borderWidth         = 0.6f
                    paddingTop          = 6f
                    paddingBottom       = 6f
                    minimumHeight       = 26f
                }

                fun celDado(
                    texto: String,
                    fonte: Font = fonteItalico,
                    alinhamento: Int = Element.ALIGN_CENTER,
                    bg: BaseColor = BRANCO
                ) = PdfPCell(Phrase(texto, fonte)).apply {
                    backgroundColor     = bg
                    horizontalAlignment = alinhamento
                    verticalAlignment   = Element.ALIGN_MIDDLE
                    borderColor         = PRETO
                    borderWidth         = 0.4f
                    paddingTop          = 4f
                    paddingBottom       = 4f
                    minimumHeight       = 20f
                }

                // Linha 1 cabeçalho
                table.addCell(celCab("Nº",            rowspan = 2))
                table.addCell(celCab("NOME COMPLETO", rowspan = 2))
                disciplinasLimitadas.forEach { d ->
                    table.addCell(celCab(d.nome.uppercase(), fontePequena, colspan = 4))
                }
                table.addCell(celCab("MG",        rowspan = 2))
                table.addCell(celCab("RESULTADO", rowspan = 2))

                // Linha 2 cabeçalho
                repeat(disciplinasLimitadas.size) {
                    listOf("1ºT", "2ºT", "3ºT", "NF").forEach { t ->
                        table.addCell(celCab(t, fontePequena))
                    }
                }

                // Linhas de dados
                for ((index, aluno) in alunos.withIndex()) {
                    val notasAluno = notasMap[aluno.firestoreId] ?: emptyMap()

                    // Nº
                    table.addCell(celDado("${index + 1}", fonteNormal))

                    // Nome
                    table.addCell(celDado(aluno.nome, fonteItalico, Element.ALIGN_LEFT)
                        .apply { paddingLeft = 4f })

                    var somaMedias      = 0f
                    var contDisciplinas = 0

                    for (disciplina in disciplinasLimitadas) {
                        val notas = notasAluno[disciplina.firestoreId]

                        val mt1 = notas?.mt(1)
                        val mt2 = notas?.mt(2)
                        val mt3 = notas?.mt(3)

                        table.addCell(celDado(formatarNota(mt1)))
                        table.addCell(celDado(formatarNota(mt2)))
                        table.addCell(celDado(formatarNota(mt3)))

                        // NF — média dos MT disponíveis
                        val nf = calcularNF(mt1, mt2, mt3)
                        table.addCell(celDado(
                            formatarNota(nf),
                            Font(Font.FontFamily.TIMES_ROMAN, 9f, Font.BOLD, PRETO),
                            bg = CINZA
                        ))

                        if (nf != null) { somaMedias += nf; contDisciplinas++ }
                    }

                    // MG
                    val mg = if (contDisciplinas == disciplinasLimitadas.size && contDisciplinas > 0)
                        somaMedias / contDisciplinas else null

                    val corMG = when {
                        mg == null  -> PRETO
                        mg < 10f    -> BaseColor.RED
                        else        -> BaseColor(0, 100, 0)
                    }
                    table.addCell(PdfPCell(
                        Phrase(formatarNota(mg), Font(Font.FontFamily.TIMES_ROMAN, 10f, Font.BOLD, corMG))
                    ).apply {
                        backgroundColor     = CINZA
                        horizontalAlignment = Element.ALIGN_CENTER
                        verticalAlignment   = Element.ALIGN_MIDDLE
                        borderColor         = PRETO
                        borderWidth         = 0.4f
                        paddingTop          = 4f; paddingBottom = 4f
                        minimumHeight       = 20f
                    })

                    // Resultado
                    val resultado = determinarResultado(sala.classe, mg)
                    table.addCell(celDado(resultado, fonteItalico))
                }

                // Linha de assinatura
                listOf("1º TRI. ____/____/$anoAtual",
                    "2º TRI. ____/____/$anoAtual",
                    "3º TRI. ____/____/$anoAtual").forEach { label ->
                    table.addCell(celDado(""))
                    table.addCell(celDado(label, fonteTitulo, Element.ALIGN_LEFT)
                        .apply { paddingLeft = 4f; minimumHeight = 24f })
                    repeat(disciplinasLimitadas.size) {
                        table.addCell(PdfPCell(
                            Phrase("ASS________________", fonteNormal)
                        ).apply {
                            colspan             = 4
                            backgroundColor     = BRANCO
                            horizontalAlignment = Element.ALIGN_CENTER
                            verticalAlignment   = Element.ALIGN_MIDDLE
                            borderColor         = PRETO
                            borderWidth         = 0.4f
                            paddingTop          = 4f; paddingBottom = 4f
                            minimumHeight       = 24f
                        })
                    }
                    table.addCell(celDado(""))
                    table.addCell(celDado(""))
                }

                document.add(table)

                // ── Rodapé ───────────────────────────────────────────────
                repeat(3) { document.add(Paragraph(" ")) }

                val tblRodape = PdfPTable(2).apply {
                    widthPercentage = 100f
                    setWidths(floatArrayOf(55f, 45f))
                }
                tblRodape.addCell(PdfPCell().apply { border = Rectangle.NO_BORDER })

                val celulaRodapeDir = PdfPCell().apply {
                    border              = Rectangle.NO_BORDER
                    horizontalAlignment = Element.ALIGN_CENTER
                    paddingTop          = 6f
                }
                celulaRodapeDir.addElement(
                    Paragraph("O Director Adjunto da Escola",
                        Font(Font.FontFamily.TIMES_ROMAN, 11f, Font.NORMAL, PRETO)
                    ).apply {
                        alignment    = Element.ALIGN_CENTER
                        spacingAfter = 12f
                    }
                )
                repeat(2) {
                    celulaRodapeDir.addElement(Paragraph().apply {
                        alignment    = Element.ALIGN_CENTER
                        spacingAfter = 10f
                        add(Chunk(LineSeparator(0.8f, 100f, PRETO, Element.ALIGN_CENTER, 0f)))
                    })
                }
                celulaRodapeDir.addElement(
                    Paragraph("Aos: ____/____/$anoAtual",
                        Font(Font.FontFamily.TIMES_ROMAN, 10f, Font.NORMAL, PRETO)
                    ).apply { alignment = Element.ALIGN_CENTER }
                )
                tblRodape.addCell(celulaRodapeDir)
                document.add(tblRodape)

                // Linha final
                document.add(Paragraph(" "))
                document.add(Paragraph(
                    "Documento criado por Pautaa  •  ${SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())}",
                    fonteRodape
                ).apply { alignment = Element.ALIGN_RIGHT })

                document.close()
            }
        }
    }

    // ── Cálculos ─────────────────────────────────────────────────────────────

    private fun calcularNF(mt1: Float?, mt2: Float?, mt3: Float?): Float? {
        val valores = listOfNotNull(mt1, mt2, mt3)
        return if (valores.isEmpty()) null
        else round(valores.sum() / valores.size).toFloat()
    }

    private fun formatarNota(valor: Float?): String {
        return if (valor == null) "" else mediaFormatada.format(valor)
    }

    private fun determinarResultado(classe: String, mg: Float?): String {
        if (mg == null) return ""
        val numero = classe.replace(Regex("[^0-9]"), "").toIntOrNull() ?: return ""
        return when (numero) {
            1, 2, 4, 5 -> if (mg >= 10f) "Progride"     else "Não Progride"
            3          -> if (mg >= 10f) "Transita"      else "Não Transita"
            6, 9       -> if (mg >= 10f) "Aprovado"      else "Reprovado"
            7, 8       -> if (mg >= 10f) "Transita"      else "Não Transita"
            10, 11, 12 -> if (mg >= 10f) "Transita"      else "Não Transita"
            else       -> ""
        }
    }
}
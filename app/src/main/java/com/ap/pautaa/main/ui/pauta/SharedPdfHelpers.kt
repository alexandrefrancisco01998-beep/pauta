package com.ap.pautaa.main.ui.pauta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import com.ap.pautaa.Aluno
import com.ap.pautaa.MTData
import com.ap.pautaa.entity.Disciplina
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import java.io.ByteArrayOutputStream
import java.text.DecimalFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Classe com funções auxiliares compartilhadas entre os geradores de PDF.
 */
object SharedPdfHelpers {

    fun drawableToImage(context: Context, drawableId: Int): Image? {
        return try {
            val drawable: Drawable = ContextCompat.getDrawable(context, drawableId) ?: return null

            val bitmap = Bitmap.createBitmap(
                drawable.intrinsicWidth,
                drawable.intrinsicHeight,
                Bitmap.Config.ARGB_8888
            )

            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)

            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            val byteArray = stream.toByteArray()

            Image.getInstance(byteArray)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Arredondar notas (12.45 = 12, 12.65 = 13)
    fun arredondarNota(nota: Float?): String {
        return if (nota == null) {
            ""
        } else {
            nota.roundToInt().toString()
        }
    }

    // Formatar notas dos trimestres (sem arredondamento)
    fun formatarNotaTrimestre(nota: Float?): String {
        return if (nota == null) {
            ""
        } else {
            val df = DecimalFormat("#.#")
            df.format(nota)
        }
    }

    // Verificar se todas as notas trimestrais estão presentes
    fun temTodasNotasTrimestre(mtData: MTData?): Boolean {
        return mtData != null && mtData.mt1 != null && mtData.mt2 != null && mtData.mt3 != null
    }

    // Formatar nota como Double
    fun formatarNota(valor: Double?): String {
        return valor?.let {
            String.format(Locale.US, "%.1f", it)
        } ?: "---"
    }

    // Formatar nota como Float
    fun formatarNota(nota: Float?): String {
        return if (nota != null) {
            String.format("%.1f", nota)
        } else {
            "-"
        }
    }

    // Formatar nome do aluno com abreviações
    fun formatarNomeAluno(nomeCompleto: String): String {
        val partesNome = nomeCompleto.trim().split("\\s+".toRegex())

        return when {
            partesNome.size <= 2 -> {
                nomeCompleto.uppercase()
            }
            partesNome.size == 3 -> {
                val primeiroNome = partesNome[0].uppercase()
                val inicialMeio = partesNome[1].first().uppercase()
                val ultimoNome = partesNome[2].uppercase()
                "$primeiroNome $inicialMeio. $ultimoNome"
            }
            else -> {
                val primeiroNome = partesNome.first().uppercase()
                val ultimoNome = partesNome.last().uppercase()
                val iniciaisMeio = partesNome.subList(1, partesNome.size - 1)
                    .joinToString(" ") { "${it.first().uppercase()}." }
                "$primeiroNome $iniciaisMeio $ultimoNome"
            }
        }
    }

    // Função auxiliar para células profissionais
    fun addCellProfessional(table: PdfPTable, content: String, font: Font, rowspan: Int, colspan: Int, alignment: Int) {
        val cell = PdfPCell(Phrase(content, font))
        cell.rowspan = rowspan
        cell.colspan = colspan
        cell.horizontalAlignment = alignment
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(5f)
        cell.borderWidth = 1f
        cell.borderColor = BaseColor.BLACK

        if (rowspan > 1) {
            cell.backgroundColor = BaseColor(240, 240, 240)
        }

        table.addCell(cell)
    }

    // Função auxiliar para adicionar células com cor de fundo
    fun addCellProfessionalComCor(
        table: PdfPTable,
        texto: String,
        fonte: Font,
        rowspan: Int,
        colspan: Int,
        alinhamentoHorizontal: Int,
        corFundo: BaseColor
    ) {
        val cell = PdfPCell(Phrase(texto, fonte))
        cell.rowspan = rowspan
        cell.colspan = colspan
        cell.horizontalAlignment = alinhamentoHorizontal
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(8f)
        cell.backgroundColor = corFundo
        cell.borderColor = BaseColor.BLACK
        cell.borderWidth = 1f
        table.addCell(cell)
    }

    // Função auxiliar para células simples (pauta branco)
    fun addCell(
        table: PdfPTable,
        text: String,
        font: Font,
        rowspan: Int,
        colspan: Int,
        alignment: Int
    ) {
        val cell = PdfPCell(Phrase(text, font))
        cell.rowspan = rowspan
        cell.colspan = colspan

        cell.backgroundColor = BaseColor.WHITE
        cell.borderColor = BaseColor.BLACK
        cell.borderWidth = 1.5f

        if (rowspan > 1) {
            cell.borderWidth = 2f
        }

        cell.horizontalAlignment = alignment
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(6f)
        cell.minimumHeight = 30f

        table.addCell(cell)
    }

    // Células para bilhetinho
    fun addCellBilhete(table: PdfPTable, content: String, font: Font, alignment: Int, isHeader: Boolean) {
        val cell = PdfPCell(Phrase(content, font))
        cell.horizontalAlignment = alignment
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(3f)
        cell.borderWidth = 0.5f
        cell.borderColor = BaseColor(200, 200, 200)
        cell.backgroundColor = if (isHeader) BaseColor(230, 230, 230) else BaseColor.WHITE
        table.addCell(cell)
    }

    // Células ultra-compactas para bilhetinho
    fun addCellBilheteUltraCompacto(table: PdfPTable, texto: String, fonte: Font, alinhamento: Int, isHeader: Boolean) {
        val cell = PdfPCell(Phrase(texto, fonte))
        cell.horizontalAlignment = alinhamento
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.border = Rectangle.NO_BORDER
        cell.setPadding(0.5f)
        cell.minimumHeight = if (isHeader) 6f else 4f

        if (isHeader) {
            cell.backgroundColor = BaseColor(220, 220, 220)
        }

        table.addCell(cell)
    }

    // Funções auxiliares para criar células da tabela
    fun criarCelulaVazia(): PdfPCell {
        val celula = PdfPCell(Phrase(""))
        celula.horizontalAlignment = Element.ALIGN_CENTER
        celula.verticalAlignment = Element.ALIGN_MIDDLE
        celula.backgroundColor = BaseColor.LIGHT_GRAY
        return celula
    }

    fun criarCelulaCabecalho(texto: String, fonte: Font): PdfPCell {
        val celula = PdfPCell(Phrase(texto, fonte))
        celula.horizontalAlignment = Element.ALIGN_CENTER
        celula.verticalAlignment = Element.ALIGN_MIDDLE
        celula.backgroundColor = BaseColor.LIGHT_GRAY
        return celula
    }

    fun criarCelulaTexto(texto: String, fonte: Font): PdfPCell {
        val celula = PdfPCell(Phrase(texto, fonte))
        celula.horizontalAlignment = Element.ALIGN_CENTER
        celula.verticalAlignment = Element.ALIGN_MIDDLE
        return celula
    }

    /**
     * Retorna a lista de nomes de disciplinas sujeitas a exame de acordo com a classe informada.
     * Suporta qualquer formato de texto de classe (ex: "6", "6ª", "6º", "6ª Classe", "6º Ano", "9ª", "10ª", "12ª").
     */
    fun obterDisciplinasComExame(classeNumer: String): List<String> {
        val numeroClasse = Regex("""\b(\d{1,2})\b""").find(classeNumer)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("""(\d{1,2})""").find(classeNumer)?.groupValues?.get(1)?.toIntOrNull()
            ?: 0

        return when (numeroClasse) {
            5, 6, 7 -> listOf(
                "Português", "Língua Portuguesa", "L.P", "LP", "português", "portugues",
                "Matemática", "Mat", "MAT", "matemática", "matematica",
                "Ciências Sociais", "C.S", "CS", "ciências sociais", "ciencias sociais",
                "Ciências Naturais", "C.N", "CN", "ciências naturais", "ciencias naturais"
            )
            8, 9, 10 -> listOf(
                "Português", "Língua Portuguesa", "L.P", "LP", "português", "portugues",
                "Inglês", "Língua Inglesa", "inglês", "ingles",
                "História", "Historia", "história", "historia",
                "Geografia", "geografia",
                "Matemática", "Mat", "MAT", "matemática", "matematica",
                "Física", "Fisica", "física", "fisica",
                "Química", "Quimica", "química", "quimica",
                "Biologia", "biologia"
            )
            11, 12 -> listOf(
                "Português", "Língua Portuguesa", "L.P", "LP", "português", "portugues",
                "Inglês", "Língua Inglesa", "inglês", "ingles",
                "Francês", "Língua Francesa", "francês", "frances",
                "Filosofia", "filosofia",
                "História", "Historia", "história", "historia",
                "Geografia", "geografia",
                "Matemática", "Mat", "MAT", "matemática", "matematica",
                "Física", "Fisica", "física", "fisica",
                "Química", "Quimica", "química", "quimica",
                "Biologia", "biologia",
                "Geometria Descritiva", "geometria descritiva", "G.D", "GD"
            )
            else -> {
                val c = classeNumer.lowercase()
                when {
                    c.contains("sexta") || c.contains("quinta") || c.contains("sétima") || c.contains("setima") -> listOf(
                        "Português", "Língua Portuguesa", "L.P", "LP",
                        "Matemática", "Mat", "MAT",
                        "Ciências Sociais", "C.S", "CS",
                        "Ciências Naturais", "C.N", "CN"
                    )
                    c.contains("nona") || c.contains("décima") || c.contains("decima") -> listOf(
                        "Português", "Língua Portuguesa", "L.P", "LP",
                        "Inglês", "Língua Inglesa",
                        "História", "Historia",
                        "Geografia",
                        "Matemática", "Mat", "MAT",
                        "Física", "Fisica",
                        "Química", "Quimica",
                        "Biologia"
                    )
                    c.contains("décima segunda") || c.contains("decima segunda") || c.contains("12") -> listOf(
                        "Português", "Língua Portuguesa", "L.P", "LP",
                        "Inglês", "Língua Inglesa",
                        "Francês", "Língua Francesa",
                        "Filosofia",
                        "História", "Historia",
                        "Geografia",
                        "Matemática", "Mat", "MAT",
                        "Física", "Fisica",
                        "Química", "Quimica",
                        "Biologia",
                        "Geometria Descritiva"
                    )
                    else -> emptyList()
                }
            }
        }
    }

    /**
     * Anexa a Tabela de Estatística & Parâmetros de Avaliação completa ao documento PDF
     * de acordo com a estrutura oficial exibida nas pautas em Moçambique.
     */
    fun desenharTabelaEstatisticaCompleta(
        document: Document,
        alunos: List<Aluno>,
        mapaMT: Map<String, MTData>,
        disciplinas: List<Disciplina>
    ) {
        document.newPage()

        val corPreta = BaseColor.BLACK
        val corFundoHeader = BaseColor(220, 230, 245)
        val corFundoPar = BaseColor(245, 248, 252)

        val fonteTituloSecao = Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD, corPreta)
        val fonteHeader = Font(Font.FontFamily.HELVETICA, 8f, Font.BOLD, corPreta)
        val fonteDados = Font(Font.FontFamily.HELVETICA, 8f, Font.BOLD, corPreta)

        val pEstat = Paragraph("Estatística", fonteTituloSecao)
        pEstat.spacingAfter = 6f
        document.add(pEstat)

        // Cálculos dos Dados de Estatística por aluno
        val alunosFemininos = alunos.filter {
            it.genero.contains("M", ignoreCase = true) || it.genero.contains("F", ignoreCase = true)
        }
        val alunosMasculinos = alunos.filter {
            !it.genero.contains("M", ignoreCase = true) && !it.genero.contains("F", ignoreCase = true)
        }

        // Tabela Principal de Estatística (21 colunas)
        val table = PdfPTable(21)
        table.widthPercentage = 100f
        table.setWidths(floatArrayOf(
            15f, 5f,
            4f, 4f, 4f, 4f, 4f, 5f,
            4f, 4f, 4f, 4f, 4f, 5f,
            4f, 4f, 4f, 4f, 4f, 5f,
            5f
        ))

        // Cabeçalhos
        addCellComCor(table, "", fonteHeader, 2, 1, Element.ALIGN_CENTER, corFundoHeader)
        addCellComCor(table, "Sexo", fonteHeader, 2, 1, Element.ALIGN_CENTER, corFundoHeader)
        addCellComCor(table, "I Trimestre", fonteHeader, 1, 6, Element.ALIGN_CENTER, corFundoHeader)
        addCellComCor(table, "II Trimestre", fonteHeader, 1, 6, Element.ALIGN_CENTER, corFundoHeader)
        addCellComCor(table, "III Trimestre", fonteHeader, 1, 6, Element.ALIGN_CENTER, corFundoHeader)
        addCellComCor(table, "MG", fonteHeader, 2, 1, Element.ALIGN_CENTER, corFundoHeader)

        repeat(3) {
            addCellComCor(table, "1ª ACS", fonteHeader, 1, 1, Element.ALIGN_CENTER, corFundoHeader)
            addCellComCor(table, "2ª ACS", fonteHeader, 1, 1, Element.ALIGN_CENTER, corFundoHeader)
            addCellComCor(table, "MAP", fonteHeader, 1, 1, Element.ALIGN_CENTER, corFundoHeader)
            addCellComCor(table, "MACS", fonteHeader, 1, 1, Element.ALIGN_CENTER, corFundoHeader)
            addCellComCor(table, "AT", fonteHeader, 1, 1, Element.ALIGN_CENTER, corFundoHeader)
            addCellComCor(table, "MT", fonteHeader, 1, 1, Element.ALIGN_CENTER, corFundoHeader)
        }

        // Função de preenchimento para as linhas de estatística
        fun calcularEstatistica(subLista: List<Aluno>): Map<String, Int> {
            var avaliados = subLista.size
            var positivos = 0
            var negativos = 0

            subLista.forEach { aluno ->
                var soma = 0f
                var cont = 0
                disciplinas.forEach { d ->
                    val mt = mapaMT["${aluno.id}_${d.id}"]
                    mt?.mediaFinal?.let { soma += it; cont++ }
                }
                val media = if (cont > 0) soma / cont else null
                if (media != null) {
                    if (media >= 10f) positivos++ else negativos++
                }
            }
            return mapOf("avaliados" to avaliados, "positivos" to positivos, "negativos" to negativos)
        }

        val statM = calcularEstatistica(alunosFemininos)
        val statHM = calcularEstatistica(alunos)

        // Linha 1: Avaliados (M e HM)
        addCell(table, "Avaliados", fonteDados, 2, 1, Element.ALIGN_LEFT)
        addCell(table, "M", fonteDados, 1, 1, Element.ALIGN_CENTER)
        repeat(19) { addCell(table, "${statM["avaliados"] ?: 0}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        addCell(table, "HM", fonteDados, 1, 1, Element.ALIGN_CENTER)
        repeat(19) { addCell(table, "${statHM["avaliados"] ?: 0}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        // Linha 2: Alunos em situação positiva (M e HM)
        addCell(table, "Alunos em situação positiva", fonteDados, 2, 1, Element.ALIGN_LEFT)
        addCell(table, "M", fonteDados, 1, 1, Element.ALIGN_CENTER)
        repeat(19) { addCell(table, "${statM["positivos"] ?: 0}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        addCell(table, "HM", fonteDados, 1, 1, Element.ALIGN_CENTER)
        repeat(19) { addCell(table, "${statHM["positivos"] ?: 0}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        // Linha 3: % Positiva
        val pctM = if ((statM["avaliados"] ?: 0) > 0) String.format(Locale.US, "%.1f", (statM["positivos"]!! * 100f / statM["avaliados"]!!)) else "0,0"
        val pctHM = if ((statHM["avaliados"] ?: 0) > 0) String.format(Locale.US, "%.1f", (statHM["positivos"]!! * 100f / statHM["avaliados"]!!)) else "0,0"

        addCell(table, "% Positiva", fonteDados, 2, 1, Element.ALIGN_LEFT)
        addCell(table, "M", fonteDados, 1, 1, Element.ALIGN_CENTER)
        repeat(19) { addCell(table, pctM, fonteDados, 1, 1, Element.ALIGN_CENTER) }

        addCell(table, "HM", fonteDados, 1, 1, Element.ALIGN_CENTER)
        repeat(19) { addCell(table, pctHM, fonteDados, 1, 1, Element.ALIGN_CENTER) }

        // Linha 4: Alunos em situação negativa
        addCell(table, "Alunos em situação negativas", fonteDados, 2, 1, Element.ALIGN_LEFT)
        addCell(table, "M", fonteDados, 1, 1, Element.ALIGN_CENTER)
        repeat(19) { addCell(table, "${statM["negativos"] ?: 0}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        addCell(table, "HM", fonteDados, 1, 1, Element.ALIGN_CENTER)
        repeat(19) { addCell(table, "${statHM["negativos"] ?: 0}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        // Linha 5: % Negativa
        val pctNegM = if ((statM["avaliados"] ?: 0) > 0) String.format(Locale.US, "%.1f", (statM["negativos"]!! * 100f / statM["avaliados"]!!)) else "0,0"
        val pctNegHM = if ((statHM["avaliados"] ?: 0) > 0) String.format(Locale.US, "%.1f", (statHM["negativos"]!! * 100f / statHM["avaliados"]!!)) else "0,0"

        addCell(table, "% Negativa", fonteDados, 2, 1, Element.ALIGN_LEFT)
        addCell(table, "M", fonteDados, 1, 1, Element.ALIGN_CENTER)
        repeat(19) { addCell(table, pctNegM, fonteDados, 1, 1, Element.ALIGN_CENTER) }

        addCell(table, "HM", fonteDados, 1, 1, Element.ALIGN_CENTER)
        repeat(19) { addCell(table, pctNegHM, fonteDados, 1, 1, Element.ALIGN_CENTER) }

        document.add(table)
        document.add(Paragraph(" "))

        // ── 2. PARÂMETRO DE AVALIAÇÃO (Intervalos Qualitativos) ───────────
        val pParam = Paragraph("Parâmetro de Avaliação", fonteTituloSecao)
        pParam.spacingAfter = 6f
        document.add(pParam)

        val tableParam = PdfPTable(21)
        tableParam.widthPercentage = 100f
        tableParam.setWidths(floatArrayOf(
            15f, 5f,
            4f, 4f, 4f, 4f, 4f, 5f,
            4f, 4f, 4f, 4f, 4f, 5f,
            4f, 4f, 4f, 4f, 4f, 5f,
            5f
        ))

        val parametros = listOf(
            Triple("Excelente ( E )", "19 a 20", 19..20),
            Triple("Muito Bom ( MB )", "17 a 18", 17..18),
            Triple("Bom ( B )", "14 a 16", 14..16),
            Triple("Satisfatório ( S )", "10 a 13", 10..13),
            Triple("Não Satisfatório( NS )", "0 a 9", 0..9)
        )

        parametros.forEach { (rotulo, intervaloStr, faixa) ->
            addCell(tableParam, "$rotulo  [$intervaloStr]", fonteDados, 3, 1, Element.ALIGN_LEFT)

            listOf("H", "M", "HM").forEach { sexo ->
                addCell(tableParam, sexo, fonteDados, 1, 1, Element.ALIGN_CENTER)
                val listaAlunosSexo = when (sexo) {
                    "H" -> alunosMasculinos
                    "M" -> alunosFemininos
                    else -> alunos
                }
                val contFaixa = listaAlunosSexo.count { aluno ->
                    var soma = 0f; var cont = 0
                    disciplinas.forEach { d ->
                        mapaMT["${aluno.id}_${d.id}"]?.mediaFinal?.let { soma += it; cont++ }
                    }
                    val media = if (cont > 0) (soma / cont).toInt() else -1
                    media in faixa
                }
                repeat(19) { addCell(tableParam, "$contFaixa", fonteDados, 1, 1, Element.ALIGN_CENTER) }
            }
        }

        document.add(tableParam)
    }

    private fun addCellComCor(
        table: PdfPTable,
        texto: String,
        fonte: Font,
        rowspan: Int,
        colspan: Int,
        alinhamento: Int,
        corFundo: BaseColor
    ) {
        val cell = PdfPCell(Phrase(texto, fonte))
        cell.rowspan = rowspan
        cell.colspan = colspan
        cell.horizontalAlignment = alinhamento
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.backgroundColor = corFundo
        cell.borderColor = BaseColor.BLACK
        cell.borderWidth = 1f
        cell.setPadding(4f)
        table.addCell(cell)
    }
}


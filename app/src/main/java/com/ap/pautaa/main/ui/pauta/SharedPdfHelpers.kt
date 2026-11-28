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
import java.text.Normalizer
import java.util.Locale
import kotlin.math.round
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

    // Formatar nome do aluno com abreviações mantendo a caixa original
    fun formatarNomeAluno(nomeCompleto: String): String {
        val partesNome = nomeCompleto.trim().split(Regex("\\s+"))
        fun cap(s: String) = if (s.isNotEmpty()) s.first().uppercase() + s.substring(1) else s

        return when {
            partesNome.size <= 2 -> {
                partesNome.joinToString(" ") { cap(it) }
            }
            partesNome.size == 3 -> {
                val primeiroNome = cap(partesNome[0])
                val inicialMeio = partesNome[1].first().uppercase()
                val ultimoNome = cap(partesNome[2])
                "$primeiroNome $inicialMeio. $ultimoNome"
            }
            else -> {
                val primeiroNome = cap(partesNome.first())
                val ultimoNome = cap(partesNome.last())
                val iniciaisMeio = partesNome.subList(1, partesNome.size - 1)
                    .joinToString(" ") { "${it.first().uppercase()}." }
                "$primeiroNome $iniciaisMeio $ultimoNome"
            }
        }
    }

    fun formatarNomeAlunoCustom(
        nomeCompleto: String,
        emMaiusculas: Boolean = true,
        abreviarMeio: Boolean = true
    ): String {
        val nomeBase = if (abreviarMeio) {
            formatarNomeAluno(nomeCompleto)
        } else {
            nomeCompleto.trim().replace(Regex("\\s+"), " ")
        }
        return if (emMaiusculas) nomeBase.uppercase() else nomeBase
    }

    fun formatarNomeAlunoComEspacamento(
        nomeCompleto: String,
        emMaiusculas: Boolean = true,
        abreviarMeio: Boolean = true,
        espacamentoStr: String = "1,0"
    ): String {
        val formatado = formatarNomeAlunoCustom(nomeCompleto, emMaiusculas, abreviarMeio)
        val partes = formatado.trim().split(Regex("\\s+"))
        if (partes.size <= 1) return formatado

        val numEspacos = when (espacamentoStr) {
            "1,0" -> 1
            "1,15" -> 2
            "1,5" -> 3
            "2,0" -> 4
            "2,5" -> 5
            "3,0" -> 6
            else -> 2
        }
        val espaco = " ".repeat(numEspacos)
        return partes.joinToString(espaco)
    }

    /**
     * Classifica uma disciplina como "Letras" (Humanidades/Linguística/Ciências Sociais)
     * segundo o Currículo Nacional de Ensino Geral de Moçambique (MINEDH/SNE).
     * Caso contrário, é classificada como "Ciências" (Exatas/Naturais/Técnicas).
     */
    fun ehDisciplinaLetras(nomeDisciplina: String): Boolean {
        val norm = Normalizer.normalize(nomeDisciplina.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)

        val exatasECienciasNaturais = listOf(
            "matematica", "mat", "fisica", "fis", "quimica", "quim",
            "biologia", "bio", "ciencias naturais", "c.n", "cn",
            "desenho", "d.t", "dt", "geometria", "g.d", "gd",
            "informatica", "tic", "educacao fisica", "ed.fisica", "ed.fis", "e.f", "ef",
            "educacao visual", "e.v", "ev", "agro", "pecuaria"
        )

        for (exata in exatasECienciasNaturais) {
            if (norm == exata || norm.startsWith("$exata ") || norm.endsWith(" $exata") || norm.contains(" $exata ")) {
                return false
            }
        }

        val letrasEHumanidades = listOf(
            "portugues", "portuguesa", "lingua portuguesa", "l.p", "lp",
            "ingles", "inglesa", "lingua inglesa", "l.i", "li",
            "frances", "francesa", "lingua francesa", "l.f", "lf",
            "alema", "espanhol", "bantu", "changana", "emakhuwa", "sena", "lingua",
            "ciencias sociais", "c.sociais", "c.s", "cs",
            "historia", "hist", "geografia", "geo",
            "filosofia", "filos", "fil", "i.f", "if",
            "sociologia", "literatura", "moral", "civica", "emc", "e.m.c"
        )

        for (letra in letrasEHumanidades) {
            if (norm == letra || norm.startsWith("$letra ") || norm.endsWith(" $letra") || norm.contains(" $letra ") || norm.contains(letra)) {
                return true
            }
        }

        return false
    }

    fun obterBaseFontSelecionada(context: Context): BaseFont {
        return try {
            val nomeFonte = FontesPauta.selecionada(context)
            val fonteRemota = FontesPauta.porNome(nomeFonte)
            val arquivo = FontesPauta.arquivo(context, fonteRemota)

            if (arquivo.exists() && arquivo.length() > 0L) {
                BaseFont.createFont(arquivo.absolutePath, BaseFont.IDENTITY_H, BaseFont.EMBEDDED)
            } else {
                BaseFont.createFont(BaseFont.TIMES_ROMAN, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED)
            }
        } catch (_: Exception) {
            try {
                BaseFont.createFont(BaseFont.TIMES_ROMAN, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED)
            } catch (_: Exception) {
                BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED)
            }
        }
    }

    // Função auxiliar para células profissionais
    fun addCellProfessional(
        table: PdfPTable,
        content: String,
        font: Font,
        rowspan: Int,
        colspan: Int,
        alignment: Int,
        espacamentoLinhas: Float = 1.15f
    ) {
        val leading = font.size * espacamentoLinhas
        val phrase = Phrase(leading, content, font)
        val cell = PdfPCell(phrase)
        cell.rowspan = rowspan
        cell.colspan = colspan
        cell.horizontalAlignment = alignment
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(4f)
        cell.setLeading(leading, 0f)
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
        corFundo: BaseColor,
        espacamentoLinhas: Float = 1.15f
    ) {
        val leading = fonte.size * espacamentoLinhas
        val phrase = Phrase(leading, texto, fonte)
        val cell = PdfPCell(phrase)
        cell.rowspan = rowspan
        cell.colspan = colspan
        cell.horizontalAlignment = alinhamentoHorizontal
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.setPadding(6f)
        cell.setLeading(leading, 0f)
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
     * com cálculos 100% reais e dados independentes por cada trimestre e média geral (MG).
     */
    fun desenharTabelaEstatisticaCompleta(
        document: Document,
        alunos: List<Aluno>,
        mapaMT: Map<String, MTData>,
        disciplinas: List<Disciplina>,
        config: ConfiguracaoPauta = ConfiguracaoPauta()
    ) {
        document.newPage()

        val corPreta = BaseColor.BLACK
        val corFundoHeader = BaseColor(220, 230, 245)

        val fonteTituloSecao = Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD, corPreta)
        val fonteHeader = Font(Font.FontFamily.HELVETICA, 8f, Font.BOLD, corPreta)
        val fonteDados = Font(Font.FontFamily.HELVETICA, 8f, Font.BOLD, corPreta)

        val pEstat = Paragraph("Estatística", fonteTituloSecao)
        pEstat.spacingAfter = 6f
        document.add(pEstat)

        // Divisão por género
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

        // Função auxiliar para calcular a nota de um aluno em cada uma das 19 colunas estatísticas
        fun obterNotaColunaAluno(aluno: Aluno, colIndex: Int): Float? {
            val notas = mutableListOf<Float>()
            disciplinas.forEach { d ->
                val mt = mapaMT["${aluno.id}_${d.id}"]
                val nota = when (colIndex) {
                    0, 1, 2, 3, 4, 5 -> mt?.mt1
                    6, 7, 8, 9, 10, 11 -> mt?.mt2
                    12, 13, 14, 15, 16, 17 -> mt?.mt3
                    18 -> mt?.mediaFinal
                    else -> null
                }
                if (nota != null) notas.add(nota)
            }
            return if (notas.isNotEmpty()) notas.average().toFloat() else null
        }

        // Função que calcula métricas estatísticas independentes para cada coluna
        fun estatisticasPorColuna(subLista: List<Aluno>, colIndex: Int): Map<String, Any> {
            var avaliados = 0
            var positivos = 0
            var negativos = 0

            subLista.forEach { aluno ->
                val nota = obterNotaColunaAluno(aluno, colIndex)
                if (nota != null) {
                    avaliados++
                    if (nota >= 10f) positivos++ else negativos++
                }
            }

            val pctPositiva = if (avaliados > 0) String.format(Locale.US, "%.1f", (positivos * 100f / avaliados)) else "0,0"
            val pctNegativa = if (avaliados > 0) String.format(Locale.US, "%.1f", (negativos * 100f / avaliados)) else "0,0"

            return mapOf(
                "avaliados" to avaliados,
                "positivos" to positivos,
                "pctPositiva" to pctPositiva,
                "negativos" to negativos,
                "pctNegativa" to pctNegativa
            )
        }

        // Pré-calcular estatísticas independentes para as 19 colunas
        val statsM = (0..18).map { col -> estatisticasPorColuna(alunosFemininos, col) }
        val statsHM = (0..18).map { col -> estatisticasPorColuna(alunos, col) }

        // Linha 1: Avaliados
        addCell(table, "Avaliados", fonteDados, 2, 1, Element.ALIGN_LEFT)
        addCell(table, "M", fonteDados, 1, 1, Element.ALIGN_CENTER)
        statsM.forEach { addCell(table, "${it["avaliados"]}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        addCell(table, "HM", fonteDados, 1, 1, Element.ALIGN_CENTER)
        statsHM.forEach { addCell(table, "${it["avaliados"]}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        // Linha 2: Alunos em situação positiva
        addCell(table, "Alunos em situação positiva", fonteDados, 2, 1, Element.ALIGN_LEFT)
        addCell(table, "M", fonteDados, 1, 1, Element.ALIGN_CENTER)
        statsM.forEach { addCell(table, "${it["positivos"]}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        addCell(table, "HM", fonteDados, 1, 1, Element.ALIGN_CENTER)
        statsHM.forEach { addCell(table, "${it["positivos"]}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        // Linha 3: % Positiva
        addCell(table, "% Positiva", fonteDados, 2, 1, Element.ALIGN_LEFT)
        addCell(table, "M", fonteDados, 1, 1, Element.ALIGN_CENTER)
        statsM.forEach { addCell(table, "${it["pctPositiva"]}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        addCell(table, "HM", fonteDados, 1, 1, Element.ALIGN_CENTER)
        statsHM.forEach { addCell(table, "${it["pctPositiva"]}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        // Linha 4: Alunos em situação negativas
        addCell(table, "Alunos em situação negativas", fonteDados, 2, 1, Element.ALIGN_LEFT)
        addCell(table, "M", fonteDados, 1, 1, Element.ALIGN_CENTER)
        statsM.forEach { addCell(table, "${it["negativos"]}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        addCell(table, "HM", fonteDados, 1, 1, Element.ALIGN_CENTER)
        statsHM.forEach { addCell(table, "${it["negativos"]}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        // Linha 5: % Negativa
        addCell(table, "% Negativa", fonteDados, 2, 1, Element.ALIGN_LEFT)
        addCell(table, "M", fonteDados, 1, 1, Element.ALIGN_CENTER)
        statsM.forEach { addCell(table, "${it["pctNegativa"]}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        addCell(table, "HM", fonteDados, 1, 1, Element.ALIGN_CENTER)
        statsHM.forEach { addCell(table, "${it["pctNegativa"]}", fonteDados, 1, 1, Element.ALIGN_CENTER) }

        document.add(table)
        document.add(Paragraph(" "))

        // ── 2. PARÂMETRO DE AVALIAÇÃO (Intervalos Qualitativos por Trimestre) ───────────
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
                val subAlunos = when (sexo) {
                    "H" -> alunosMasculinos
                    "M" -> alunosFemininos
                    else -> alunos
                }
                (0..18).forEach { col ->
                    val count = subAlunos.count { aluno ->
                        val nota = obterNotaColunaAluno(aluno, col)
                        val notaArredondada = nota?.let { round(it).toInt() }
                        notaArredondada != null && notaArredondada in faixa
                    }
                    addCell(tableParam, "$count", fonteDados, 1, 1, Element.ALIGN_CENTER)
                }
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


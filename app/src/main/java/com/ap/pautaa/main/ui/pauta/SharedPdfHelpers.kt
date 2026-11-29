package com.ap.pautaa.main.ui.pauta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import com.ap.pautaa.Aluno
import com.ap.pautaa.MTData
import com.ap.pautaa.R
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

    /**
     * Resolve o resultado do aluno no bilhetinho respeitando a mesma regra da pauta
     * e a configuração definida pelo professor.
     */
    fun resolverResultadoBilhetinho(
        aluno: Aluno,
        mediaGeral: Float?,
        disciplinas: List<Disciplina>,
        notasAluno: Map<Long, MTData>,
        config: ConfiguracaoPauta,
        context: Context?
    ): String {
        if (aluno.statusSaida == "saiu" || aluno.motivoSaida.isNotBlank()) {
            val motivo = aluno.motivoSaida.lowercase().trim()
            return when {
                motivo.contains("transfer") -> "TRANSFERIDO"
                motivo.contains("desist")   -> "DESISTIDO"
                motivo.contains("falec")    -> "FALECIDO"
                motivo.isNotEmpty()         -> aluno.motivoSaida.uppercase()
                else                        -> "DESISTIDO"
            }
        }

        if (mediaGeral == null) return "-"

        val mediaArredondada = round(mediaGeral).toInt()
        val notaMinimaPassagem = round(config.notaMinimaPassagemClasse).toInt()

        var reprovouObrigatoria = false
        if (config.disciplinasObrigatoriasAdmissao.isNotEmpty()) {
            disciplinas.forEach { disc ->
                val ehObrigatoria = config.disciplinasObrigatoriasAdmissao.any {
                    it.contains(disc.nome, ignoreCase = true) || disc.nome.contains(it, ignoreCase = true)
                }
                if (ehObrigatoria) {
                    val mtData = notasAluno[disc.id]
                    val notaFinalDisc = if (temTodasNotasTrimestre(mtData)) mtData?.mediaFinal else null
                    val notaFinalArred = notaFinalDisc?.let { round(it).toInt() }
                    val minIndividual = (config.notasMinimasPorDisciplina[disc.nome] ?: config.notaMinimaPassagemClasse).let { round(it).toInt() }

                    if (notaFinalArred == null || notaFinalArred < minIndividual) {
                        reprovouObrigatoria = true
                    }
                }
            }
        }

        val textoAprovado = context?.getString(R.string.resultado_aprovado) ?: "APROVADO"
        val textoReprovado = context?.getString(R.string.resultado_reprovado) ?: "REPROVADO"

        return if (!reprovouObrigatoria && mediaArredondada >= notaMinimaPassagem) {
            textoAprovado
        } else {
            textoReprovado
        }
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

    /**
     * Adiciona uma célula de nome de aluno com alinhamento tabular uniforme em colunas:
     * - Coluna 1: Primeiro Nome
     * - Coluna 2: Todos os Nomes do Meio / Iniciais (suporta 3, 4, 5 ou mais nomes)
     * - Coluna 3: Apelido (Último Nome)
     *
     * Mantém o TAMANHO DA FONTE 100% UNIFORME para todos os alunos (padrão profissional).
     * Ajusta proporcionalmente as larguras das colunas para melhor aproveitamento do espaço.
     */
    fun addCellNomeAlinhado(
        table: PdfPTable,
        nomeCompleto: String,
        font: Font,
        emMaiusculas: Boolean = true,
        abreviarMeio: Boolean = true,
        espacamentoStr: String = "1,0",
        borderWidth: Float = 0.5f,
        borderColor: BaseColor = BaseColor.BLACK
    ) {
        val formatado = formatarNomeAlunoCustom(nomeCompleto, emMaiusculas, abreviarMeio)
        val partes = formatado.trim().split(Regex("\\s+"))

        val mult = espacamentoStr.replace(',', '.').toFloatOrNull() ?: 1.15f
        val leading = font.size * mult

        val cell = PdfPCell()
        cell.rowspan = 1
        cell.colspan = 1
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.backgroundColor = BaseColor.WHITE
        cell.borderWidth = borderWidth
        cell.borderColor = borderColor
        cell.setPadding(3f)

        val primeiroNome: String
        val nomesMeio: String
        val apelido: String

        when {
            partes.isEmpty() -> {
                primeiroNome = ""
                nomesMeio = ""
                apelido = ""
            }
            partes.size == 1 -> {
                primeiroNome = partes[0]
                nomesMeio = ""
                apelido = ""
            }
            partes.size == 2 -> {
                // Alunos com 2 nomes (ex: Alexandre Francisco)
                primeiroNome = partes[0]
                nomesMeio = partes[1]
                apelido = ""
            }
            else -> {
                primeiroNome = partes.first()
                nomesMeio = partes.subList(1, partes.size - 1).joinToString(" ")
                apelido = partes.last()
            }
        }

        val l1 = primeiroNome.length.toFloat().coerceAtLeast(1f)
        val l2 = nomesMeio.length.toFloat().coerceAtLeast(1f)
        val l3 = apelido.length.toFloat().coerceAtLeast(1f)
        val lTotal = l1 + l2 + l3

        val w1: Float
        val w2: Float
        val w3: Float

        if (partes.size <= 2) {
            w1 = 48f
            w2 = 50f
            w3 = 2f
        } else {
            val rawW1 = (l1 / lTotal) * 100f
            val rawW3 = (l3 / lTotal) * 100f

            w1 = rawW1.coerceIn(25f, 42f)
            w3 = rawW3.coerceIn(22f, 38f)
            w2 = (100f - w1 - w3).coerceAtLeast(20f)
        }

        val innerTable = PdfPTable(3)
        innerTable.widthPercentage = 100f
        innerTable.setWidths(floatArrayOf(w1, w2, w3))

        fun criarSubCelula(texto: String): PdfPCell {
            val p = Phrase(leading, texto, font)
            val c = PdfPCell(p)
            c.border = Rectangle.NO_BORDER
            c.horizontalAlignment = Element.ALIGN_LEFT
            c.verticalAlignment = Element.ALIGN_MIDDLE
            c.setPadding(0f)
            c.setLeading(leading, 0f)
            return c
        }

        innerTable.addCell(criarSubCelula(primeiroNome))
        innerTable.addCell(criarSubCelula(nomesMeio))
        innerTable.addCell(criarSubCelula(apelido))

        cell.addElement(innerTable)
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
     * Anexa as linhas de Estatística & Parâmetros de Avaliação diretamente no final
     * da tabela da pauta (logo após o último aluno), mantendo a mesma estrutura de colunas.
     */
    fun anexarEstatisticaNaTabela(
        table: PdfPTable,
        alunos: List<Aluno>,
        mapaMT: Map<String, MTData>,
        disciplinas: List<Disciplina>,
        fonteDados: Font,
        fonteHeader: Font,
        numColunasDireitaExtra: Int = 1
    ) {
        val corPreta = BaseColor.BLACK
        val corFundoHeader = BaseColor.WHITE
        val corBorda = BaseColor.BLACK

        val alunosFemininos = alunos.filter {
            it.genero.contains("F", ignoreCase = true) || it.genero.contains("M", ignoreCase = true)
        }
        val alunosMasculinos = alunos.filter {
            !it.genero.contains("F", ignoreCase = true) && !it.genero.contains("M", ignoreCase = true)
        }

        val totalColunasDisciplinas = disciplinas.size * 4
        val totalColunasDados = totalColunasDisciplinas + 1 // +1 para MG
        val totalColunasTabela = 2 + totalColunasDisciplinas + 1 + numColunasDireitaExtra

        fun obterNotaSubcoluna(aluno: Aluno, colIdx: Int): Float? {
            if (colIdx == totalColunasDisciplinas) {
                // MG
                val mts = disciplinas.mapNotNull { d ->
                    val mt = mapaMT["${aluno.id}_${d.id}"]
                    if (temTodasNotasTrimestre(mt)) mt?.mediaFinal else null
                }
                return if (mts.size == disciplinas.size && disciplinas.isNotEmpty()) mts.average().toFloat() else null
            }

            val dIndex = colIdx / 4
            val subIndex = colIdx % 4
            if (dIndex >= disciplinas.size) return null

            val d = disciplinas[dIndex]
            val mt = mapaMT["${aluno.id}_${d.id}"]
            return when (subIndex) {
                0 -> mt?.mt1
                1 -> mt?.mt2
                2 -> mt?.mt3
                3 -> if (temTodasNotasTrimestre(mt)) mt?.mediaFinal else null
                else -> null
            }
        }

        fun calcStats(subAlunos: List<Aluno>, colIdx: Int): Map<String, Any> {
            var avaliados = 0
            var positivos = 0
            var negativos = 0

            subAlunos.forEach { a ->
                val nota = obterNotaSubcoluna(a, colIdx)
                if (nota != null) {
                    avaliados++
                    if (nota >= 10f) positivos++ else negativos++
                }
            }

            val pctPositiva = if (avaliados > 0) String.format(Locale.US, "%.1f", (positivos * 100f / avaliados)).replace('.', ',') else "0,0"
            val pctNegativa = if (avaliados > 0) String.format(Locale.US, "%.1f", (negativos * 100f / avaliados)).replace('.', ',') else "0,0"

            return mapOf(
                "avaliados" to avaliados,
                "positivos" to positivos,
                "pctPositiva" to pctPositiva,
                "negativos" to negativos,
                "pctNegativa" to pctNegativa
            )
        }

        val statsM = (0 until totalColunasDados).map { c -> calcStats(alunosFemininos, c) }
        val statsHM = (0 until totalColunasDados).map { c -> calcStats(alunos, c) }

        fun addCellEst(text: String, font: Font, rowspan: Int = 1, colspan: Int = 1, align: Int = Element.ALIGN_CENTER, bg: BaseColor = BaseColor.WHITE) {
            val cell = PdfPCell(Phrase(text, font))
            cell.rowspan = rowspan
            cell.colspan = colspan
            cell.horizontalAlignment = align
            cell.verticalAlignment = Element.ALIGN_MIDDLE
            cell.backgroundColor = bg
            cell.borderColor = corBorda
            cell.borderWidth = 0.5f
            cell.setPadding(3f)
            table.addCell(cell)
        }

        // ── SEÇÃO 1: ESTATÍSTICA ──────────────────────────────────────────────
        addCellEst("", fonteHeader, 1, 1, Element.ALIGN_CENTER, BaseColor.WHITE)
        addCellEst("Estatística", fonteHeader, 1, 1, Element.ALIGN_LEFT, BaseColor.WHITE)
        addCellEst("", fonteHeader, 1, totalColunasDados + numColunasDireitaExtra, Element.ALIGN_CENTER, BaseColor.WHITE)

        // Métricas
        val metricas = listOf(
            "Avaliados" to "avaliados",
            "Alunos em situação positiva" to "positivos",
            "% Positiva" to "pctPositiva",
            "Alunos em situação negativas" to "negativos",
            "% Negativa" to "pctNegativa"
        )

        metricas.forEach { (titulo, chave) ->
            // Linha M
            addCellEst("M", fonteHeader, 1, 1, Element.ALIGN_CENTER)
            addCellEst(titulo, fonteHeader, 2, 1, Element.ALIGN_LEFT)
            statsM.forEach { addCellEst("${it[chave]}", fonteDados) }
            repeat(numColunasDireitaExtra) { addCellEst("", fonteDados) }

            // Linha HM
            addCellEst("HM", fonteHeader, 1, 1, Element.ALIGN_CENTER)
            statsHM.forEach { addCellEst("${it[chave]}", fonteDados) }
            repeat(numColunasDireitaExtra) { addCellEst("", fonteDados) }
        }

        // ── SEÇÃO 2: PARÂMETRO DE AVALIAÇÃO ───────────────────────────────────
        addCellEst("", fonteHeader, 1, 1, Element.ALIGN_CENTER, BaseColor.WHITE)
        addCellEst("Parâmetro de Avaliação", fonteHeader, 1, 1, Element.ALIGN_LEFT, BaseColor.WHITE)
        addCellEst("", fonteHeader, 1, totalColunasDados + numColunasDireitaExtra, Element.ALIGN_CENTER, BaseColor.WHITE)

        val parametros = listOf(
            Triple("Excelente ( E )", "19 a 20", 19..20),
            Triple("Muito Bom ( MB )", "17 a 18", 17..18),
            Triple("Bom ( B )", "14 a 16", 14..16),
            Triple("Satisfatório ( S )", "10 a 13", 10..13),
            Triple("Não Satisfatório( NS )", "0 a 9", 0..9)
        )

        parametros.forEach { (rotulo, intervaloStr, faixa) ->
            // Linha H
            addCellEst("H", fonteHeader, 1, 1, Element.ALIGN_CENTER)
            addCellEst("$rotulo  $intervaloStr", fonteHeader, 3, 1, Element.ALIGN_LEFT)
            (0 until totalColunasDados).forEach { c ->
                val count = alunosMasculinos.count { a ->
                    val nota = obterNotaSubcoluna(a, c)
                    val notaArred = nota?.let { round(it).toInt() }
                    notaArred != null && notaArred in faixa
                }
                addCellEst("$count", fonteDados)
            }
            repeat(numColunasDireitaExtra) { addCellEst("", fonteDados) }

            // Linha M
            addCellEst("M", fonteHeader, 1, 1, Element.ALIGN_CENTER)
            (0 until totalColunasDados).forEach { c ->
                val count = alunosFemininos.count { a ->
                    val nota = obterNotaSubcoluna(a, c)
                    val notaArred = nota?.let { round(it).toInt() }
                    notaArred != null && notaArred in faixa
                }
                addCellEst("$count", fonteDados)
            }
            repeat(numColunasDireitaExtra) { addCellEst("", fonteDados) }

            // Linha HM
            addCellEst("HM", fonteHeader, 1, 1, Element.ALIGN_CENTER)
            (0 until totalColunasDados).forEach { c ->
                val count = alunos.count { a ->
                    val nota = obterNotaSubcoluna(a, c)
                    val notaArred = nota?.let { round(it).toInt() }
                    notaArred != null && notaArred in faixa
                }
                addCellEst("$count", fonteDados)
            }
            repeat(numColunasDireitaExtra) { addCellEst("", fonteDados) }
        }
    }
}


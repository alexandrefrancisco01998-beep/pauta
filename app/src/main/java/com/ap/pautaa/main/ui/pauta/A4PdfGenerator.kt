package com.ap.pautaa.main.ui.pauta

import androidx.activity.ComponentActivity
import android.net.Uri
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import kotlinx.coroutines.CoroutineScope
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.MTData
import com.ap.pautaa.MTHelper
import com.ap.pautaa.R
import com.ap.pautaa.Aluno
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.perfil.repositorio.ProfessorCaracteristicasEngine
import com.ap.pautaa.repositorio.NotaRepository
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import kotlinx.coroutines.launch
import java.util.Calendar
import java.text.Normalizer
import java.util.Locale
import kotlin.math.round
import kotlin.math.roundToInt

class A4PdfGenerator(
    private val activity: ComponentActivity,
    private val lifecycleScope: CoroutineScope,
    private val turmaId: Long,
    private val nomeTurma: String,
    private val classeNumer: String,
    private val nomeEscola: String,
    private val alunoHelper: AlunoHelper,
    private val disciplinaHelper: DisciplinaHelper,
    private val mtHelper: MTHelper,
    private val notaRepository: NotaRepository,
    private val onLaunchA3: (String) -> Unit
) {

    private val corPreta       = BaseColor(0, 0, 0)
    private val corBordaTabela = BaseColor(0, 0, 0)

    private val fonteH1        = Font(Font.FontFamily.TIMES_ROMAN, 24f, Font.BOLD,   corPreta)
    private val fonteH2        = Font(Font.FontFamily.TIMES_ROMAN, 16f, Font.BOLD,   corPreta)
    private val fonteTitulo    = Font(Font.FontFamily.TIMES_ROMAN, 12f, Font.BOLD,   corPreta)
    private val fonteDados     = Font(Font.FontFamily.TIMES_ROMAN, 12f, Font.BOLD,   corPreta)
    private val fonteDadosItal = Font(Font.FontFamily.TIMES_ROMAN, 12f, Font.BOLD,   corPreta)
    private val fontePequena   = Font(Font.FontFamily.TIMES_ROMAN, 12f, Font.BOLD,   corPreta)
    private val fontePequenaN  = Font(Font.FontFamily.TIMES_ROMAN, 12f, Font.BOLD,   corPreta)
    private val fonteHomolog   = Font(Font.FontFamily.TIMES_ROMAN, 12f, Font.BOLD,   corPreta)
    private val fonteHomologB  = Font(Font.FontFamily.TIMES_ROMAN, 12f, Font.BOLD,   corPreta)

    private val alturaLinhaAluno   = 22f
    private val alturaLinhaAssin   = 26f
    private val paddingCelulaDados = 4f
    private val paddingCelulaTitle = 6f

    private fun ordenarAlunosAlfabeticamente(alunos: List<Aluno>): List<Aluno> {
        fun chaveAlfabetica(nome: String): String {
            val nomeLimpo = nome
                .trim()
                .replace(Regex("\\s+"), " ")

            return Normalizer
                .normalize(nomeLimpo, Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
                .lowercase(Locale.ROOT)
        }

        return alunos.sortedWith(
            compareBy<Aluno> { chaveAlfabetica(it.nome) }
                .thenBy { it.nome.trim().lowercase(Locale.ROOT) }
                .thenBy { it.id }
        )
    }

    private var configuracaoPauta = ConfiguracaoPauta()

    fun iniciar(config: ConfiguracaoPauta? = null) {
        configuracaoPauta = config ?: PautaSettingsPrefs.carregarConfiguracao(activity)
        val nomeArquivo = "PautaA4_${nomeTurma.replace(" ", "")}_${System.currentTimeMillis()}.pdf"
        onLaunchA3(nomeArquivo)
    }

    fun gerarNoUri(uri: Uri) {
        lifecycleScope.launch {
            try {
                ProfessorCaracteristicasEngine.registarGeracaoDocumento(activity, tipoDocumento = "pauta_a4")
                mtHelper.sincronizarMTTurma(turmaId, notaRepository, alunoHelper, disciplinaHelper)

                val alunosOriginais = alunoHelper.getAlunosByTurma(turmaId)
                val alunos = ordenarAlunosAlfabeticamente(alunosOriginais)
                if (alunos.isEmpty()) {
                    Toast.makeText(activity, activity.getString(R.string.nenhum_aluno_encontrado_para_esta_turma), Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val disciplinasCruas = disciplinaHelper.getDisciplinasByTurma(turmaId)
                val disciplinas = if (configuracaoPauta.ordemDisciplinas.isNotEmpty()) {
                    disciplinasCruas.sortedBy { disc ->
                        val idx = configuracaoPauta.ordemDisciplinas.indexOfFirst {
                            SharedPdfHelpers.ehMesmaDisciplina(it, disc.nome)
                        }
                        if (idx == -1) Int.MAX_VALUE else idx
                    }
                } else {
                    disciplinasCruas
                }

                if (disciplinas.isEmpty()) {
                    Toast.makeText(activity, activity.getString(R.string.nenhuma_disciplina_encontrada_para_esta_turma), Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val todosMT = mtHelper.obterMTTurma(turmaId)
                val mapaMT  = mutableMapOf<String, MTData>()
                todosMT.forEach { mt -> mapaMT["${mt.alunoId}_${mt.disciplinaId}"] = mt }

                val disciplinasLimitadas = disciplinas.take(12)
                if (disciplinas.size > 12) {
                    Toast.makeText(activity, activity.getString(R.string.aviso_apenas_as_primeiras_12_disciplinas_serao_inc), Toast.LENGTH_LONG).show()
                }

                val numColunasDisciplinas = disciplinasLimitadas.size * 4
                val totalColunas          = 2 + numColunasDisciplinas + 2

                val baseFont = SharedPdfHelpers.obterBaseFontSelecionada(activity)
                val sz = configuracaoPauta.tamanhoFonteWord.toFloat()
                val scale = when (configuracaoPauta.formatoFolha.uppercase()) {
                    "A3" -> 1.3f
                    "A4" -> 1.0f
                    else -> 1.6f
                }
                val szFinal = sz * scale
                val multEspacamento = configuracaoPauta.espacamentoLinhasWord.replace(',', '.').toFloatOrNull() ?: 1.15f

                val corPreta = BaseColor.BLACK
                val corBordaTabela = BaseColor(180, 180, 180)

                val fonteH1 = Font(baseFont, 16f * scale, Font.BOLD, corPreta)
                val fonteH2 = Font(baseFont, 14f * scale, Font.BOLD, corPreta)
                val fonteDados = Font(baseFont, szFinal, Font.NORMAL, corPreta)
                val fonteDadosBold = Font(baseFont, szFinal, Font.BOLD, corPreta)
                val fonteDadosItal = Font(baseFont, szFinal, Font.BOLD, corPreta)
                val fonteNumero = Font(baseFont, szFinal, Font.BOLD, corPreta)

                val pageSize = when (configuracaoPauta.formatoFolha.uppercase()) {
                    "A3" -> PageSize.A3.rotate()
                    "A4" -> PageSize.A4.rotate()
                    else -> PageSize.A2.rotate()
                }
                val document = Document(pageSize, 50f, 50f, 45f, 45f)

                activity.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    PdfWriter.getInstance(document, outputStream)
                    document.open()

                    val layoutTable = PdfPTable(3)
                    layoutTable.widthPercentage = 100f
                    layoutTable.setWidths(floatArrayOf(22f, 56f, 22f))

                    val celulaEsq = PdfPCell()
                    celulaEsq.border        = Rectangle.NO_BORDER
                    celulaEsq.minimumHeight = 200f
                    layoutTable.addCell(celulaEsq)

                    val celulaCentro = PdfPCell()
                    celulaCentro.border              = Rectangle.NO_BORDER
                    celulaCentro.verticalAlignment   = Element.ALIGN_MIDDLE
                    celulaCentro.horizontalAlignment = Element.ALIGN_CENTER
                    celulaCentro.minimumHeight       = 200f
                    celulaCentro.setPaddingBottom(12f)

                    try {
                        val bytes = activity.assets.open("emblema.png").readBytes()
                        val logo  = Image.getInstance(bytes)
                        logo.scaleToFit(90f, 90f)
                        logo.alignment    = Element.ALIGN_CENTER
                        logo.spacingAfter = 10f
                        celulaCentro.addElement(logo)
                    } catch (e: Exception) {
                        e.printStackTrace()
                        val p = Paragraph(activity.getString(R.string.emblema_de_mocambique), fonteH2)
                        p.alignment    = Element.ALIGN_CENTER
                        p.spacingAfter = 10f
                        celulaCentro.addElement(p)
                    }

                    val separador = com.itextpdf.text.pdf.draw.LineSeparator(
                        0.8f, 60f, corBordaTabela, Element.ALIGN_CENTER, -4f
                    )
                    celulaCentro.addElement(Chunk(separador))

                    fun addTitulo(texto: String, fonte: Font, espacoDepois: Float = 6f) {
                        val p = Paragraph(texto, fonte)
                        p.alignment    = Element.ALIGN_CENTER
                        p.spacingAfter = espacoDepois
                        celulaCentro.addElement(p)
                    }

                    addTitulo(activity.getString(R.string.republica_de_mocambique),         fonteH1, 8f)
                    addTitulo(activity.getString(R.string.ministerio_da_educacao_e_cultura), fonteH2, 6f)
                    addTitulo(nomeEscola.uppercase(),             fonteH2, 10f)

                    val anoAtual        = Calendar.getInstance().get(Calendar.YEAR)
                    val alunosPorPagina = 300
                    val totalPaginas    = (alunos.size + alunosPorPagina - 1) / alunosPorPagina
                    val pagStr          = if (totalPaginas > 1) "  –  $totalPaginas PÁGINAS" else ""

                    addTitulo(
                        "PAUTA DE AVALIAÇÃO  –  $classeNumer, $nomeTurma  –  ANO LETIVO $anoAtual$pagStr",
                        Font(Font.FontFamily.TIMES_ROMAN, 14f, Font.BOLD, corPreta),
                        0f
                    )
                    layoutTable.addCell(celulaCentro)

                    val celulaDir = PdfPCell()
                    celulaDir.border            = Rectangle.NO_BORDER
                    celulaDir.paddingLeft       = 16f
                    celulaDir.verticalAlignment = Element.ALIGN_MIDDLE
                    celulaDir.minimumHeight     = 200f

                    val tblHomolog  = PdfPTable(1)
                    tblHomolog.widthPercentage = 100f

                    val cellHomolog = PdfPCell()
                    cellHomolog.backgroundColor   = BaseColor.WHITE
                    cellHomolog.borderColor       = corBordaTabela
                    cellHomolog.borderWidth       = 1.5f
                    cellHomolog.setPadding(14f)
                    cellHomolog.minimumHeight     = 170f
                    cellHomolog.verticalAlignment = Element.ALIGN_MIDDLE

                    val tituloH = Paragraph(activity.getString(R.string.homologacao_do_diretor), fonteHomologB)
                    tituloH.alignment    = Element.ALIGN_CENTER
                    tituloH.spacingAfter = 14f
                    cellHomolog.addElement(tituloH)

                    listOf("1º TRIMESTRE", "2º TRIMESTRE", "3º TRIMESTRE").forEach { tri ->
                        val p = Paragraph("$tri: ____________  Data: ____/____/$anoAtual", fonteHomolog)
                        p.alignment    = Element.ALIGN_LEFT
                        p.spacingAfter = 10f
                        cellHomolog.addElement(p)
                    }

                    val ass = Paragraph(
                        activity.getString(R.string.assinatura_e_carimbo),
                        Font(Font.FontFamily.TIMES_ROMAN, 8f, Font.ITALIC, corPreta)
                    )
                    ass.alignment = Element.ALIGN_CENTER
                    cellHomolog.addElement(ass)

                    tblHomolog.addCell(cellHomolog)
                    celulaDir.addElement(tblHomolog)
                    layoutTable.addCell(celulaDir)

                    document.add(layoutTable)
                    document.add(Paragraph(" "))

                    for (paginaAtual in 0 until totalPaginas) {
                        if (paginaAtual > 0) document.newPage()

                        val ini          = paginaAtual * alunosPorPagina
                        val fim          = minOf((paginaAtual + 1) * alunosPorPagina, alunos.size)
                        val alunosPagina = alunos.subList(ini, fim)

                        val table = PdfPTable(totalColunas)
                        table.widthPercentage     = 100f
                        table.horizontalAlignment = Element.ALIGN_CENTER
                        table.spacingBefore       = 4f

                        val colWidths = mutableListOf<Float>()
                        colWidths.add(3.2f)
                        colWidths.add(13f)
                        repeat(disciplinasLimitadas.size) { repeat(4) { colWidths.add(2.6f) } }
                        colWidths.add(3f)
                        colWidths.add(8f)
                        table.setWidths(colWidths.toFloatArray())

                        if (paginaAtual == 0) {
                            addCabecalhoColuna(table, "N°",            fonteTitulo, 2, 1)
                            addCabecalhoColuna(table, activity.getString(R.string.nome_completo_upper), fonteTitulo, 2, 1)

                            disciplinasLimitadas.forEach { d ->
                                addCabecalhoColuna(table, d.nome.uppercase(), fontePequena, 1, 4)
                            }

                            addCabecalhoColuna(table, "MG",        fonteTitulo, 2, 1)
                            addCabecalhoColuna(table, activity.getString(R.string.resultado_upper), fonteTitulo, 2, 1)

                            repeat(disciplinasLimitadas.size) {
                                listOf("1°T", "2°T", "3°T", "NF").forEach { t ->
                                    addCabecalhoSubColuna(table, t, fontePequena)
                                }
                            }
                        }

                        alunosPagina.forEachIndexed { indexPag, aluno ->
                            val numAluno = ini + indexPag + 1

                            addCelulaDados(table, numAluno.toString(), fonteNumero, 1, 1, Element.ALIGN_CENTER, multEspacamento)

                            SharedPdfHelpers.addCellNomeAlinhado(
                                table = table,
                                nomeCompleto = aluno.nome,
                                font = fonteDadosBold,
                                emMaiusculas = configuracaoPauta.nomesEmMaiusculas,
                                abreviarMeio = configuracaoPauta.abreviarNomesMeio,
                                espacamentoStr = configuracaoPauta.espacamentoLinhasWord,
                                borderWidth = 0.5f,
                                borderColor = corBordaTabela
                            )

                            val mapaMTAluno     = mutableMapOf<Long, MTData>()
                            var somaMedias      = 0f
                            var contDisciplinas = 0

                            disciplinasLimitadas.forEach { d ->
                                val chave  = "${aluno.id}_${d.id}"
                                val mtData = mapaMT[chave]
                                if (mtData != null) mapaMTAluno[d.id] = mtData

                                addCelulaDados(table, SharedPdfHelpers.formatarNotaTrimestre(mtData?.mt1), fonteDadosItal, 1, 1, Element.ALIGN_CENTER, multEspacamento)
                                addCelulaDados(table, SharedPdfHelpers.formatarNotaTrimestre(mtData?.mt2), fonteDadosItal, 1, 1, Element.ALIGN_CENTER, multEspacamento)
                                addCelulaDados(table, SharedPdfHelpers.formatarNotaTrimestre(mtData?.mt3), fonteDadosItal, 1, 1, Element.ALIGN_CENTER, multEspacamento)

                                val nf = if (SharedPdfHelpers.temTodasNotasTrimestre(mtData)) mtData?.mediaFinal else null
                                val nfArred = nf?.let { round(it) }
                                addCelulaDados(table, SharedPdfHelpers.arredondarNota(nf), fonteDadosItal, 1, 1, Element.ALIGN_CENTER, multEspacamento)

                                if (nfArred != null) { somaMedias += nfArred; contDisciplinas++ }
                            }

                            val mediaGeral = if (contDisciplinas == disciplinasLimitadas.size && contDisciplinas > 0)
                                somaMedias / contDisciplinas else null

                            addCelulaDados(table, SharedPdfHelpers.arredondarNota(mediaGeral), fonteDadosItal, 1, 1, Element.ALIGN_CENTER, multEspacamento)

                            val resultado = resolverResultado(
                                statusSaida = aluno.statusSaida,
                                motivoSaida = aluno.motivoSaida,
                                classe      = classeNumer,
                                mediaGeral  = mediaGeral,
                                mapaMTAluno = mapaMTAluno,
                                disciplinas = disciplinasLimitadas
                            )
                            addCelulaDados(table, resultado, fonteDadosItal, 1, 1, Element.ALIGN_CENTER, multEspacamento)
                        }

                        if (paginaAtual == totalPaginas - 1) {
                            if (configuracaoPauta.anexarEstatistica) {
                                SharedPdfHelpers.anexarEstatisticaNaTabela(
                                    table = table,
                                    alunos = alunos,
                                    mapaMT = mapaMT,
                                    disciplinas = disciplinasLimitadas,
                                    fonteDados = fonteDadosItal,
                                    fonteHeader = fontePequena,
                                    numColunasDireitaExtra = 1
                                )
                            }

                            listOf(
                                "1º TRI. ____/____/$anoAtual",
                                "2º TRI. ____/____/$anoAtual",
                                "3º TRI. ____/____/$anoAtual"
                            ).forEach { label ->
                                addCelulaAssinatura(table, "",    fonteDados,  1, 1, Element.ALIGN_CENTER)
                                addCelulaAssinatura(table, label, fonteTitulo, 1, 1, Element.ALIGN_LEFT)
                                disciplinasLimitadas.forEach { _ ->
                                    addCelulaAssinatura(table, "ASS________________", fontePequenaN, 1, 4, Element.ALIGN_CENTER)
                                }
                                addCelulaAssinatura(table, "", fonteDadosItal, 1, 1, Element.ALIGN_CENTER)
                                addCelulaAssinatura(table, "", fonteDadosItal, 1, 1, Element.ALIGN_CENTER)
                            }
                        }

                        document.add(table)

                        if (paginaAtual == totalPaginas - 1) {
                            repeat(3) { document.add(Paragraph(" ")) }

                            val fonteRodapeTitulo = Font(Font.FontFamily.TIMES_ROMAN, 12f, Font.BOLD, corPreta)
                            val fonteRodapeAos    = Font(Font.FontFamily.TIMES_ROMAN, 12f, Font.BOLD, corPreta)

                            val tblRodape = PdfPTable(2)
                            tblRodape.widthPercentage     = 100f
                            tblRodape.horizontalAlignment = Element.ALIGN_RIGHT
                            tblRodape.setWidths(floatArrayOf(55f, 45f))

                            val celulaVazia = PdfPCell()
                            celulaVazia.border = Rectangle.NO_BORDER
                            tblRodape.addCell(celulaVazia)

                            val celulaDireita = PdfPCell()
                            celulaDireita.border              = Rectangle.NO_BORDER
                            celulaDireita.horizontalAlignment = Element.ALIGN_CENTER
                            celulaDireita.paddingTop          = 6f

                            val pTitulo = Paragraph(activity.getString(R.string.o_director_adjunto_pedagogico), fonteRodapeTitulo)
                            pTitulo.alignment    = Element.ALIGN_CENTER
                            pTitulo.spacingAfter = 12f
                            celulaDireita.addElement(pTitulo)

                            repeat(2) {
                                val separadorAssin = com.itextpdf.text.pdf.draw.LineSeparator(
                                    0.8f, 100f,
                                    corPreta, Element.ALIGN_CENTER, 0f
                                )
                                val pLinha = Paragraph()
                                pLinha.alignment    = Element.ALIGN_CENTER
                                pLinha.spacingAfter = 10f
                                pLinha.add(Chunk(separadorAssin))
                                celulaDireita.addElement(pLinha)
                            }

                            val pAos = Paragraph("Aos:____/____/$anoAtual", fonteRodapeAos)
                            pAos.alignment    = Element.ALIGN_CENTER
                            pAos.spacingAfter = 0f
                            celulaDireita.addElement(pAos)

                            tblRodape.addCell(celulaDireita)
                            document.add(tblRodape)
                        }
                    }

                    document.close()
                }

                Toast.makeText(activity, activity.getString(R.string.pdf_gerado_com_sucesso_2), Toast.LENGTH_SHORT).show()

            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(activity, "Erro ao gerar PDF A2: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun addCabecalhoColuna(
        table: PdfPTable,
        texto: String,
        fonte: Font,
        rowspan: Int,
        colspan: Int
    ) {
        val cell = PdfPCell(Phrase(texto, fonte))
        cell.rowspan             = rowspan
        cell.colspan             = colspan
        cell.horizontalAlignment = Element.ALIGN_CENTER
        cell.verticalAlignment   = Element.ALIGN_MIDDLE
        cell.backgroundColor     = BaseColor.WHITE
        cell.setPadding(paddingCelulaTitle)
        cell.minimumHeight       = 28f
        cell.borderColor         = corBordaTabela
        cell.borderWidth         = 0.5f
        table.addCell(cell)
    }

    private fun addCabecalhoSubColuna(table: PdfPTable, texto: String, fonte: Font) {
        val cell = PdfPCell(Phrase(texto, fonte))
        cell.horizontalAlignment = Element.ALIGN_CENTER
        cell.verticalAlignment   = Element.ALIGN_MIDDLE
        cell.backgroundColor     = BaseColor.WHITE
        cell.setPadding(paddingCelulaTitle - 1f)
        cell.minimumHeight       = 22f
        cell.borderColor         = corBordaTabela
        cell.borderWidth         = 0.5f
        table.addCell(cell)
    }

    private fun addCelulaDados(
        table: PdfPTable,
        texto: String,
        fonte: Font,
        rowspan: Int,
        colspan: Int,
        alinhamento: Int,
        multiplicadorEspacamento: Float = 1.15f
    ) {
        val leading = fonte.size * multiplicadorEspacamento
        val cell = PdfPCell(Phrase(leading, texto, fonte))
        cell.rowspan             = rowspan
        cell.colspan             = colspan
        cell.horizontalAlignment = alinhamento
        cell.verticalAlignment   = Element.ALIGN_MIDDLE
        cell.backgroundColor     = BaseColor.WHITE
        cell.setPadding(paddingCelulaDados)
        cell.setLeading(leading, 0f)
        cell.minimumHeight       = maxOf(alturaLinhaAluno, leading * 1.2f + paddingCelulaDados * 2)
        cell.borderColor         = corBordaTabela
        cell.borderWidth         = 0.5f
        table.addCell(cell)
    }

    private fun addCelulaAssinatura(
        table: PdfPTable,
        texto: String,
        fonte: Font,
        rowspan: Int,
        colspan: Int,
        alinhamento: Int
    ) {
        val cell = PdfPCell(Phrase(texto, fonte))
        cell.rowspan             = rowspan
        cell.colspan             = colspan
        cell.horizontalAlignment = alinhamento
        cell.verticalAlignment   = Element.ALIGN_MIDDLE
        cell.backgroundColor     = BaseColor.WHITE
        cell.setPadding(paddingCelulaDados + 1f)
        cell.minimumHeight       = alturaLinhaAssin
        cell.borderColor         = corBordaTabela
        cell.borderWidth         = 0.5f
        table.addCell(cell)
    }

    private fun resolverResultado(
        statusSaida: String,
        motivoSaida: String,
        classe: String,
        mediaGeral: Float?,
        mapaMTAluno: Map<Long, MTData>,
        disciplinas: List<Disciplina>
    ): String {
        if (statusSaida == "saiu" || motivoSaida.isNotBlank()) {
            val motivo = motivoSaida.lowercase().trim()
            return when {
                motivo.contains("transfer") -> "Transferido"
                motivo.contains("desist")   -> "Desistido"
                motivo.contains("falec")    -> "Falecido"
                motivo.isNotEmpty()         -> motivoSaida.replaceFirstChar { it.uppercase() }
                statusSaida == "saiu"       -> "Desistido"
                else                        -> "Saiu"
            }
        }
        return determinarResultadoPorClasse(classe, mediaGeral, mapaMTAluno, disciplinas)
    }

    private fun determinarResultadoPorClasse(
        classe: String,
        mediaGeral: Float?,
        mapaMTAluno: Map<Long, MTData>,
        disciplinas: List<Disciplina>
    ): String {
        if (mediaGeral == null) return "---"

        // Arredondamento padrão oficial: < 0.5 para baixo, >= 0.5 para cima (ex: 9.4 -> 9, 9.5 -> 10)
        val mediaArredondada = round(mediaGeral).toInt()
        val notaMinimaPassagem = round(configuracaoPauta.notaMinimaPassagemClasse).toInt()

        // Verificação de disciplinas obrigatórias: mesmo com média alta, se reprovar numa obrigatória, REPROVA!
        var reprovouObrigatoria = false
        if (configuracaoPauta.disciplinasObrigatoriasAdmissao.isNotEmpty()) {
            disciplinas.forEach { disciplina ->
                val ehObrigatoria = configuracaoPauta.disciplinasObrigatoriasAdmissao.any {
                    it.contains(disciplina.nome, ignoreCase = true) || disciplina.nome.contains(it, ignoreCase = true)
                }
                if (ehObrigatoria) {
                    val mtData = mapaMTAluno[disciplina.id]
                    val notaFinalDisc = if (SharedPdfHelpers.temTodasNotasTrimestre(mtData)) mtData?.mediaFinal else null
                    val notaFinalArred = notaFinalDisc?.let { round(it).toInt() }
                    val minIndividual = (configuracaoPauta.notasMinimasPorDisciplina[disciplina.nome] ?: configuracaoPauta.notaMinimaPassagemClasse).let { round(it).toInt() }

                    if (notaFinalArred == null || notaFinalArred < minIndividual) {
                        reprovouObrigatoria = true
                    }
                }
            }
        }

        val aprovou = !reprovouObrigatoria && (mediaArredondada >= notaMinimaPassagem)
        val numeroClasse = classe.replace(Regex("[^0-9]"), "").toIntOrNull()

        return when (numeroClasse) {
            1, 2, 4, 5 -> {
                if (aprovou) "Progride" else "Não Progride"
            }
            3, 7, 8, 10, 11 -> {
                if (aprovou) "Transita" else "Não Transita"
            }
            6, 9, 12 -> {
                if (aprovou) "Aprovado" else "Reprovado"
            }
            else -> {
                if (aprovou) "Aprovado" else "Reprovado"
            }
        }
    }
}
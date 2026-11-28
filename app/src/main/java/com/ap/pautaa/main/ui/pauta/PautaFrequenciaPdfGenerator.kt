package com.ap.pautaa.main.ui.pauta

import androidx.activity.ComponentActivity
import android.net.Uri
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import kotlinx.coroutines.CoroutineScope
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.MTData
import com.ap.pautaa.MTHelper
import com.ap.pautaa.R
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.repositorio.NotaRepository
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import kotlinx.coroutines.launch
import java.util.Calendar
import java.text.Normalizer
import java.util.Locale

/**
 * Gerador de PDF para Pauta de Frequência (formato A2 paisagem).
 * Inclui classificação de disciplinas por área (Letras/Ciências).
 */
class PautaFrequenciaPdfGenerator(
    private val activity: ComponentActivity,
    private val lifecycleScope: CoroutineScope,
    private val turmaId: Long,
    private val nomeTurma: String,
    private val nomeEscola: String,
    private val alunoHelper: AlunoHelper,
    private val disciplinaHelper: DisciplinaHelper,
    private val mtHelper: MTHelper,
    private val notaRepository: NotaRepository,
    private val onLaunchPauta: (String) -> Unit
) {

    data class FontesPDF(
        val tituloGrande: Font,
        val tituloMedio: Font,
        val textoNormal: Font,
        val titulo: Font,
        val nomeManuscrito: Font,
        val notaManuscrita: Font,
        val resultadoManuscrito: Font,
        val pequena: Font,
        val numero: Font
    )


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
        val nomeArquivo = "PautaFrequencia_${nomeTurma.replace(" ", "")}_${System.currentTimeMillis()}.pdf"
        onLaunchPauta(nomeArquivo)
    }

    fun gerarNoUri(uri: Uri) {
        lifecycleScope.launch {
            try {
                mtHelper.sincronizarMTTurma(
                    turmaId, notaRepository, alunoHelper, disciplinaHelper
                )

                val alunosOriginais = alunoHelper.getAlunosByTurma(turmaId)
                val alunos = ordenarAlunosAlfabeticamente(alunosOriginais)
                if (alunos.isEmpty()) {
                    Toast.makeText(activity, activity.getString(R.string.nenhum_aluno_encontrado_para_esta_turma), Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val db = AppDatabase.getDatabase(activity)
                val turmaDao = db.turmaDao()
                val turma = turmaDao.getTurmaById(turmaId)
                val classe = turma?.classe ?: return@launch
                val turmaNome = turma?.nome ?: "N/D"

                val disciplinas = disciplinaHelper.getDisciplinasByTurma(turmaId).sortedBy { it.id }
                if (disciplinas.isEmpty()) {
                    Toast.makeText(activity, activity.getString(R.string.nenhuma_disciplina_encontrada_para_esta_turma), Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val todosMT = mtHelper.obterMTTurma(turmaId)
                val mapaMT = mutableMapOf<String, MTData>()
                todosMT.forEach { mt ->
                    val chave = "${mt.alunoId}_${mt.disciplinaId}"
                    mapaMT[chave] = mt
                }

                val disciplinasLimitadas = disciplinas.take(12)
                if (disciplinas.size > 12) {
                    Toast.makeText(activity, activity.getString(R.string.aviso_apenas_as_primeiras_12_disciplinas_serao_inc), Toast.LENGTH_LONG).show()
                }

                val (disciplinasLetras, disciplinasCiencias) = classificarDisciplinasPorClasse(disciplinasLimitadas, classe)

                val numColunasDisciplinas = disciplinasLimitadas.size * 4
                val totalColunas = 2 + numColunasDisciplinas + 1 + 2

                val pageSize = when (configuracaoPauta.formatoFolha.uppercase()) {
                    "A3" -> PageSize.A3.rotate()
                    "A4" -> PageSize.A4.rotate()
                    else -> PageSize.A2.rotate()
                }
                val document = Document(pageSize, 40f, 40f, 40f, 40f)

                activity.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    val writer = PdfWriter.getInstance(document, outputStream)
                    document.open()

                    val fontes = criarFontes()
                    val alunosPorPagina = 300
                    val totalPaginas = (alunos.size + alunosPorPagina - 1) / alunosPorPagina

                    if (totalPaginas > 0) {
                        criarCabecalho(document, fontes, totalPaginas, classe, turmaNome)
                    }

                    for (paginaAtual in 0 until totalPaginas) {
                        if (paginaAtual > 0) {
                            document.newPage()
                            criarCabecalho(document, fontes, totalPaginas, classe, turmaNome)
                        }

                        val inicioAlunos = paginaAtual * alunosPorPagina
                        val fimAlunos = minOf((paginaAtual + 1) * alunosPorPagina, alunos.size)
                        val alunosPagina = alunos.subList(inicioAlunos, fimAlunos)

                        val table = criarTabelaPrincipal(totalColunas, disciplinasLimitadas)
                        adicionarCabecalhoTabela(table, disciplinasLimitadas, fontes)

                        val classeInt = classe.filter { it.isDigit() }.toIntOrNull() ?: return@launch

                        adicionarDadosAlunos(table, alunosPagina, disciplinasLimitadas, disciplinasLetras, disciplinasCiencias, mapaMT, inicioAlunos, fontes, classeInt)

                        if (paginaAtual == totalPaginas - 1) {
                            adicionarLinhasAssinatura(table, disciplinasLimitadas, fontes)
                        }

                        document.add(table)
                        adicionarRodape(document, paginaAtual, totalPaginas, fontes)
                    }

                    if (configuracaoPauta.anexarEstatistica) {
                        SharedPdfHelpers.desenharTabelaEstatisticaCompleta(document, alunos, mapaMT, disciplinasLimitadas, configuracaoPauta)
                    }
                    document.close()
                }

                Toast.makeText(activity, "Sucesso! Alunos: ${alunos.size} | Disciplinas: ${disciplinasLimitadas.size} | Classe: ${classe}ª", Toast.LENGTH_LONG).show()

            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(activity, "Erro ao gerar PDF A2: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun criarFontes(): FontesPDF {
        val baseFont = SharedPdfHelpers.obterBaseFontSelecionada(activity)
        val sz = configuracaoPauta.tamanhoFonteWord.toFloat()
        val corPreta = BaseColor.BLACK

        return FontesPDF(
            tituloGrande = Font(baseFont, 20f, Font.BOLD, corPreta),
            tituloMedio = Font(baseFont, 16f, Font.BOLD, corPreta),
            textoNormal = Font(baseFont, sz, Font.BOLD, corPreta),
            titulo = Font(baseFont, sz, Font.BOLD, corPreta),
            nomeManuscrito = Font(baseFont, sz, Font.BOLD, corPreta),
            notaManuscrita = Font(baseFont, sz, Font.BOLD, corPreta),
            resultadoManuscrito = Font(baseFont, sz, Font.BOLD, corPreta),
            pequena = Font(baseFont, sz, Font.BOLD, corPreta),
            numero = Font(baseFont, sz, Font.BOLD, corPreta)
        )
    }

    private fun criarCabecalho(document: Document, fontes: FontesPDF, totalPaginas: Int, classe: String, turmaNome: String) {
        val layoutTable = PdfPTable(3)
        layoutTable.widthPercentage = 100f
        layoutTable.setWidths(floatArrayOf(25f, 50f, 25f))
        layoutTable.horizontalAlignment = Element.ALIGN_CENTER

        val esquerdaCell = PdfPCell()
        esquerdaCell.border = Rectangle.NO_BORDER
        esquerdaCell.minimumHeight = 180f

        val cabecalhoCell = criarCelulaCabecalhoPrincipal(fontes, totalPaginas, classe, turmaNome)
        val homologacaoCell = criarCelulaHomologacao()

        layoutTable.addCell(esquerdaCell)
        layoutTable.addCell(cabecalhoCell)
        layoutTable.addCell(homologacaoCell)

        document.add(layoutTable)
        document.add(Chunk.NEWLINE)
    }

    private fun criarCelulaCabecalhoPrincipal(fontes: FontesPDF, totalPaginas: Int, classe: String, turmaNome: String): PdfPCell {
        val cell = PdfPCell()
        cell.border = Rectangle.NO_BORDER
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.horizontalAlignment = Element.ALIGN_CENTER
        cell.minimumHeight = 180f

        try {

            val inputStream = activity.assets.open("emblema.png")
            val bytes = inputStream.readBytes()

            val logo = Image.getInstance(bytes)

            logo.scaleToFit(80f, 80f)
            logo.alignment = Element.ALIGN_CENTER

            cell.addElement(logo)

        } catch (e: Exception) {

            e.printStackTrace()

            val logoTexto = Paragraph(
                activity.getString(R.string.emblema_de_mocambique),
                fontes.tituloMedio
            )

            logoTexto.alignment = Element.ALIGN_CENTER
            logoTexto.spacingAfter = 10f

            cell.addElement(logoTexto)
        }

        val paragrafos = listOf(
            Pair(activity.getString(R.string.republica_de_mocambique), fontes.tituloGrande),
            Pair(activity.getString(R.string.ministerio_da_educacao_e_cultura), fontes.tituloMedio),
            Pair(nomeEscola.uppercase(), fontes.textoNormal)
        )

        paragrafos.forEach { (texto, fonte) ->
            val paragrafo = Paragraph(texto, fonte)
            paragrafo.alignment = Element.ALIGN_CENTER
            paragrafo.spacingAfter = 8f
            cell.addElement(paragrafo)
        }

        val paginaTexto = if (totalPaginas > 1) " - $totalPaginas PÁGINAS" else ""
        val classeNumero = classe.filter { it.isDigit() }.firstOrNull() ?: "N/D"
        val anoAtual = Calendar.getInstance().get(Calendar.YEAR)
        val pautaTitulo = Paragraph("PAUTA DE FREQUÊNCIA DA ${classeNumero}ª CLASSE, $turmaNome - ANO LETIVO $anoAtual$paginaTexto", fontes.tituloMedio)
        pautaTitulo.alignment = Element.ALIGN_CENTER
        pautaTitulo.spacingAfter = 10f
        cell.addElement(pautaTitulo)

        return cell
    }

    private fun criarCelulaHomologacao(): PdfPCell {
        val cell = PdfPCell()
        cell.border = Rectangle.NO_BORDER
        cell.paddingLeft = 15f
        cell.verticalAlignment = Element.ALIGN_MIDDLE
        cell.horizontalAlignment = Element.ALIGN_CENTER
        cell.minimumHeight = 180f

        val homologacaoTable = PdfPTable(1)
        homologacaoTable.widthPercentage = 100f
        homologacaoTable.horizontalAlignment = Element.ALIGN_CENTER

        val innerCell = PdfPCell()
        innerCell.backgroundColor = BaseColor(248, 249, 250)
        innerCell.borderColor = BaseColor(200, 200, 200)
        innerCell.borderWidth = 2f
        innerCell.setPadding(15f)
        innerCell.minimumHeight = 140f
        innerCell.verticalAlignment = Element.ALIGN_MIDDLE
        innerCell.horizontalAlignment = Element.ALIGN_CENTER

        val titulo = Paragraph(activity.getString(R.string.homologacao_do_diretor), Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD))
        titulo.alignment = Element.ALIGN_CENTER
        titulo.spacingAfter = 12f
        innerCell.addElement(titulo)

        val anoAtual = Calendar.getInstance().get(Calendar.YEAR)
        val trimestres = listOf(
            "1º TRIMESTRE: _________________ Data: ___/___/$anoAtual",
            "2º TRIMESTRE: _________________ Data: ___/___/$anoAtual",
            "3º TRIMESTRE: _________________ Data: ___/___/$anoAtual"
        )

        trimestres.forEach { texto ->
            val paragrafo = Paragraph(texto, Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL))
            paragrafo.alignment = Element.ALIGN_LEFT
            paragrafo.spacingAfter = 8f
            innerCell.addElement(paragrafo)
        }

        val assinatura = Paragraph(activity.getString(R.string.assinatura_e_carimbo), Font(Font.FontFamily.HELVETICA, 9f, Font.ITALIC))
        assinatura.alignment = Element.ALIGN_CENTER
        innerCell.addElement(assinatura)

        homologacaoTable.addCell(innerCell)
        cell.addElement(homologacaoTable)

        return cell
    }

    private fun criarTabelaPrincipal(totalColunas: Int, disciplinasLimitadas: List<Disciplina>): PdfPTable {
        val table = PdfPTable(totalColunas)
        table.widthPercentage = 100f
        table.horizontalAlignment = Element.ALIGN_CENTER

        val columnWidths = mutableListOf<Float>()
        columnWidths.add(2f)
        columnWidths.add(14f)

        repeat(disciplinasLimitadas.size * 4) {
            columnWidths.add(2.5f)
        }

        columnWidths.add(3f)
        columnWidths.add(5f)
        columnWidths.add(5f)

        table.setWidths(columnWidths.toFloatArray())
        return table
    }

    private fun adicionarCabecalhoTabela(table: PdfPTable, disciplinasLimitadas: List<Disciplina>, fontes: FontesPDF) {
        SharedPdfHelpers.addCellProfessional(table, "N°", fontes.titulo, 2, 1, Element.ALIGN_CENTER)
        SharedPdfHelpers.addCellProfessional(table, activity.getString(R.string.nome_completo_upper), fontes.titulo, 2, 1, Element.ALIGN_CENTER)

        disciplinasLimitadas.forEach { disciplina ->
            SharedPdfHelpers.addCellProfessional(table, disciplina.nome.uppercase(), fontes.pequena, 1, 4, Element.ALIGN_CENTER)
        }

        SharedPdfHelpers.addCellProfessional(table, "MG", fontes.titulo, 2, 1, Element.ALIGN_CENTER)
        SharedPdfHelpers.addCellProfessional(table, activity.getString(R.string.resultado_upper), fontes.titulo, 1, 2, Element.ALIGN_CENTER)

        val trimestres = arrayOf("1°T", "2°T", "3°T", "NF")
        repeat(disciplinasLimitadas.size) {
            trimestres.forEach { trimestre ->
                SharedPdfHelpers.addCellProfessional(table, trimestre, fontes.pequena, 1, 1, Element.ALIGN_CENTER)
            }
        }

        SharedPdfHelpers.addCellProfessional(table, "Letras", fontes.pequena, 1, 1, Element.ALIGN_CENTER)
        SharedPdfHelpers.addCellProfessional(table, "Ciências", fontes.pequena, 1, 1, Element.ALIGN_CENTER)
    }

    private fun adicionarDadosAlunos(
        table: PdfPTable,
        alunosPagina: List<Aluno>,
        disciplinasLimitadas: List<Disciplina>,
        disciplinasLetras: List<Disciplina>,
        disciplinasCiencias: List<Disciplina>,
        mapaMT: Map<String, MTData>,
        inicioAlunos: Int,
        fontes: FontesPDF,
        classe: Int
    ) {
        val multEspacamento = configuracaoPauta.espacamentoLinhasWord.replace(',', '.').toFloatOrNull() ?: 1.15f

        alunosPagina.forEachIndexed { indexPagina, aluno ->
            val numeroAluno = inicioAlunos + indexPagina + 1

            SharedPdfHelpers.addCellProfessional(table, numeroAluno.toString(), fontes.numero, 1, 1, Element.ALIGN_CENTER, multEspacamento)

            val nomeFormatado = SharedPdfHelpers.formatarNomeAlunoComEspacamento(
                nomeCompleto = aluno.nome,
                emMaiusculas = configuracaoPauta.nomesEmMaiusculas,
                abreviarMeio = configuracaoPauta.abreviarNomesMeio,
                espacamentoStr = configuracaoPauta.espacamentoLinhasWord
            )
            SharedPdfHelpers.addCellProfessional(table, nomeFormatado, fontes.nomeManuscrito, 1, 1, Element.ALIGN_LEFT, multEspacamento)

            var somaMedias = 0f
            var contadorDisciplinasComNota = 0
            val mapaMTAluno = mutableMapOf<Long, MTData>()

            disciplinasLimitadas.forEach { disciplina ->
                val chaveMT = "${aluno.id}_${disciplina.id}"
                val mtData = mapaMT[chaveMT]

                if (mtData != null) {
                    mapaMTAluno[disciplina.id] = mtData
                }

                SharedPdfHelpers.addCellProfessional(table, SharedPdfHelpers.formatarNotaTrimestre(mtData?.mt1), fontes.notaManuscrita, 1, 1, Element.ALIGN_CENTER, multEspacamento)
                SharedPdfHelpers.addCellProfessional(table, SharedPdfHelpers.formatarNotaTrimestre(mtData?.mt2), fontes.notaManuscrita, 1, 1, Element.ALIGN_CENTER, multEspacamento)
                SharedPdfHelpers.addCellProfessional(table, SharedPdfHelpers.formatarNotaTrimestre(mtData?.mt3), fontes.notaManuscrita, 1, 1, Element.ALIGN_CENTER, multEspacamento)

                val notaFinal = if (SharedPdfHelpers.temTodasNotasTrimestre(mtData)) mtData?.mediaFinal else null
                SharedPdfHelpers.addCellProfessional(table, SharedPdfHelpers.arredondarNota(notaFinal), fontes.notaManuscrita, 1, 1, Element.ALIGN_CENTER, multEspacamento)

                if (notaFinal != null) {
                    somaMedias += notaFinal
                    contadorDisciplinasComNota++
                }
            }

            val mediaGeral = if (contadorDisciplinasComNota == disciplinasLimitadas.size && contadorDisciplinasComNota > 0) {
                somaMedias / contadorDisciplinasComNota
            } else null
            SharedPdfHelpers.addCellProfessional(table, SharedPdfHelpers.arredondarNota(mediaGeral), fontes.notaManuscrita, 1, 1, Element.ALIGN_CENTER, multEspacamento)

            val resultadoLetras = calcularResultadoPorArea(disciplinasLetras, mapaMTAluno, classe, "LETRAS")
            val resultadoCiencias = calcularResultadoPorArea(disciplinasCiencias, mapaMTAluno, classe, "CIÊNCIAS")

            SharedPdfHelpers.addCellProfessional(table, resultadoLetras, fontes.resultadoManuscrito, 1, 1, Element.ALIGN_CENTER)
            SharedPdfHelpers.addCellProfessional(table, resultadoCiencias, fontes.resultadoManuscrito, 1, 1, Element.ALIGN_CENTER)
        }
    }

    private fun adicionarLinhasAssinatura(table: PdfPTable, disciplinasLimitadas: List<Disciplina>, fontes: FontesPDF) {
        val anoAtual = Calendar.getInstance().get(Calendar.YEAR)
        val trimestres = listOf(
            "1º TRI ___/___/$anoAtual",
            "2º TRI ___/___/$anoAtual",
            "3º TRI ___/___/$anoAtual"
        )

        trimestres.forEach { trimestre ->
            SharedPdfHelpers.addCellProfessional(table, "", fontes.numero, 1, 1, Element.ALIGN_CENTER)
            SharedPdfHelpers.addCellProfessional(table, trimestre, fontes.titulo, 1, 1, Element.ALIGN_LEFT)

            disciplinasLimitadas.forEach {
                SharedPdfHelpers.addCellProfessional(table, "ASS____", fontes.notaManuscrita, 1, 4, Element.ALIGN_CENTER)
            }

            SharedPdfHelpers.addCellProfessional(table, "", fontes.notaManuscrita, 1, 1, Element.ALIGN_CENTER)
            SharedPdfHelpers.addCellProfessional(table, "", fontes.resultadoManuscrito, 1, 1, Element.ALIGN_CENTER)
            SharedPdfHelpers.addCellProfessional(table, "", fontes.resultadoManuscrito, 1, 1, Element.ALIGN_CENTER)
        }
    }

    private fun adicionarRodape(document: Document, paginaAtual: Int, totalPaginas: Int, fontes: FontesPDF) {
        if (paginaAtual == totalPaginas - 1) {
            document.add(Chunk.NEWLINE)
            document.add(Chunk.NEWLINE)
            document.add(Chunk.NEWLINE)

            val tabelaAssinatura = PdfPTable(1)
            tabelaAssinatura.widthPercentage = 100f

            val paragrafoAssinatura = Paragraph()
            paragrafoAssinatura.alignment = Element.ALIGN_RIGHT
            document.add(Paragraph("\n\n"))
            paragrafoAssinatura.add(Chunk.NEWLINE)
            paragrafoAssinatura.add(
                Paragraph(activity.getString(R.string.o_director_adjunto_pedagogico),
                    Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD))
            )
            paragrafoAssinatura.add(Chunk.NEWLINE)
            paragrafoAssinatura.add(Chunk.NEWLINE)
            paragrafoAssinatura.add(
                Paragraph(" _____________________________________",
                    Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL))
            )
            paragrafoAssinatura.add(Chunk.NEWLINE)
            paragrafoAssinatura.add(Chunk.NEWLINE)
            paragrafoAssinatura.add(
                Paragraph(" _____________________________________",
                    Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL))
            )
            paragrafoAssinatura.add(Chunk.NEWLINE)
            paragrafoAssinatura.add(Chunk.NEWLINE)
            paragrafoAssinatura.add(
                Paragraph(" _____________________________________",
                    Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL))
            )

            val celula = PdfPCell(paragrafoAssinatura)
            celula.border = Rectangle.NO_BORDER
            celula.horizontalAlignment = Element.ALIGN_RIGHT

            tabelaAssinatura.addCell(celula)
            document.add(tabelaAssinatura)
        }
    }

    private fun classificarDisciplinasPorClasse(
        disciplinas: List<Disciplina>,
        classe: String
    ): Pair<List<Disciplina>, List<Disciplina>> {
        return when {
            classe.contains("6") -> {
                val disciplinasLetras = disciplinas.filter { isDisciplinaLetras6aClasse(it.nome) }
                val disciplinasCiencias = disciplinas.filter { !isDisciplinaLetras6aClasse(it.nome) }
                Pair(disciplinasLetras, disciplinasCiencias)
            }
            classe.contains("9") -> {
                val disciplinasLetras = disciplinas.filter { isDisciplinaLetras9aClasse(it.nome) }
                val disciplinasCiencias = disciplinas.filter { !isDisciplinaLetras9aClasse(it.nome) }
                Pair(disciplinasLetras, disciplinasCiencias)
            }
            classe.contains("12") -> {
                val disciplinasLetras = disciplinas.filter { isDisciplinaLetras12aClasse(it.nome) }
                val disciplinasCiencias = disciplinas.filter { !isDisciplinaLetras12aClasse(it.nome) }
                Pair(disciplinasLetras, disciplinasCiencias)
            }
            else -> {
                val disciplinasLetras = disciplinas.filter { isDisciplinaLetrasGeral(it.nome) }
                val disciplinasCiencias = disciplinas.filter { !isDisciplinaLetrasGeral(it.nome) }
                Pair(disciplinasLetras, disciplinasCiencias)
            }
        }
    }

    private fun isDisciplinaLetras6aClasse(nomeDisciplina: String): Boolean {
        val disciplinasLetras6 = listOf(
            "português", "portugues", "lingua portuguesa", "língua portuguesa",
            "C.S", "cs", "Ciencias Sociais", "Ciências Sociais"
        )
        return disciplinasLetras6.any { nomeDisciplina.lowercase().contains(it.lowercase()) }
    }

    private fun isDisciplinaLetras9aClasse(nomeDisciplina: String): Boolean {
        val disciplinasLetras9 = listOf(
            "português", "portugues", "lingua portuguesa", "língua portuguesa",
            "inglês", "ingles", "lingua inglesa", "língua inglesa",
            "história", "historia", "geografia"
        )
        return disciplinasLetras9.any { nomeDisciplina.lowercase().contains(it.lowercase()) }
    }

    private fun isDisciplinaLetras12aClasse(nomeDisciplina: String): Boolean {
        val disciplinasLetras12 = listOf(
            "português", "portugues", "lingua portuguesa", "língua portuguesa",
            "inglês", "ingles", "lingua inglesa", "língua inglesa",
            "francês", "frances", "lingua francesa", "língua francesa",
            "filosofia", "história", "historia", "geografia"
        )
        return disciplinasLetras12.any { nomeDisciplina.lowercase().contains(it.lowercase()) }
    }

    private fun isDisciplinaLetrasGeral(nomeDisciplina: String): Boolean {
        val disciplinasLetras = listOf(
            "português", "portugues", "lingua portuguesa", "língua portuguesa",
            "história", "historia", "geografia", "filosofia", "sociologia",
            "literatura", "educação moral e cívica", "educacao moral e civica",
            "inglês", "ingles", "francês", "frances", "Ciências Sociais",
            "Ciências Naturais", "alemao"
        )
        return disciplinasLetras.any { nomeDisciplina.lowercase().contains(it.lowercase()) }
    }

    private fun calcularResultadoPorArea(
        disciplinasArea: List<Disciplina>,
        mapaMTAluno: Map<Long, MTData>,
        classe: Int,
        area: String
    ): String {
        if (disciplinasArea.isEmpty()) return "-"

        val notasFinais = mutableListOf<Float>()

        disciplinasArea.forEach { disciplina ->
            val mtData = mapaMTAluno[disciplina.id]
            if (SharedPdfHelpers.temTodasNotasTrimestre(mtData)) {
                mtData?.mediaFinal?.let { nota ->
                    notasFinais.add(nota)
                }
            }
        }

        if (notasFinais.isEmpty()) return "-"

        val mediaArea = notasFinais.average().toFloat()

        val notaMinimaSecao = if (area.contains("LETRAS", ignoreCase = true)) {
            configuracaoPauta.notaMinimaLetras
        } else {
            configuracaoPauta.notaMinimaCiencias
        }

        var reprovouEmDisciplinasObrigatorias = false
        disciplinasArea.forEach { disciplina ->
            val mtData = mapaMTAluno[disciplina.id]
            mtData?.mediaFinal?.let { nota ->
                val notaMinimaIndividual = configuracaoPauta.notasMinimasPorDisciplina[disciplina.nome] ?: notaMinimaSecao
                val ehObrigatoriaAdmissao = configuracaoPauta.disciplinasObrigatoriasAdmissao.any {
                    it.contains(disciplina.nome, ignoreCase = true) || disciplina.nome.contains(it, ignoreCase = true)
                }
                if (nota < notaMinimaIndividual && (ehObrigatoriaAdmissao || configuracaoPauta.disciplinasObrigatoriasAdmissao.isEmpty())) {
                    reprovouEmDisciplinasObrigatorias = true
                }
            }
        }

        return when {
            reprovouEmDisciplinasObrigatorias || mediaArea < notaMinimaSecao -> "EXCL."
            mediaArea >= notaMinimaSecao -> {
                when (classe) {
                    6, 9, 12 -> "ADMI."
                    else -> "APRO."
                }
            }
            else -> "EXCL."
        }
    }
}
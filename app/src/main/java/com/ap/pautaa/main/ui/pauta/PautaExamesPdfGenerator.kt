package com.ap.pautaa.main.ui.pauta

import androidx.activity.ComponentActivity
import android.net.Uri
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.CoroutineScope
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.ExameHelper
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
import kotlin.math.round

/**
 * Gerador de PDF para Pauta de Exames (formato A2 paisagem).
 * Suporta geração por júri, Educação Física, comportamento e opções para alunos sem exame.
 */
class PautaExamesPdfGenerator(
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
    private val onLaunchPautaExames: (String) -> Unit
) {

    var preferenciasGerarPorJuri = false
    var preferenciasAlunosPorJuri = 0
    var preferenciasEdFisica = false
    var preferenciasComportamento = false
    var preferenciasFaltou = true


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

    fun iniciar(config: ConfiguracaoPauta? = null) {
        configuracaoPauta = config ?: PautaSettingsPrefs.carregarConfiguracao(activity, classeNumer)
        iniciarDialogo()
    }

    fun iniciarDialogo() {
        activity.mostrarDialogoCompose { fecharDialogo ->
            DialogoJuriContent(
                onContinuar = { gerarPorJuri, alunosPorJuri ->
                    fecharDialogo()
                    preferenciasGerarPorJuri = gerarPorJuri
                    preferenciasAlunosPorJuri = alunosPorJuri
                    mostrarDialogoEducacaoFisica()
                },
                onCancelar = fecharDialogo
            )
        }
    }

    private fun mostrarDialogoEducacaoFisica() {
        activity.mostrarDialogoCompose { fecharDialogo ->
            DialogoEducacaoFisicaContent(
                onContinuar = { opcaoEdFisica ->
                    fecharDialogo()
                    mostrarDialogoComportamento(opcaoEdFisica)
                },
                onCancelar = fecharDialogo
            )
        }
    }

    private fun mostrarDialogoComportamento(opcaoEdFisica: Boolean) {
        activity.mostrarDialogoCompose { fecharDialogo ->
            DialogoComportamentoContent(
                onContinuar = { mostrarComportamento ->
                    fecharDialogo()
                    mostrarDialogoAlunosSemExame(opcaoEdFisica, mostrarComportamento)
                },
                onCancelar = fecharDialogo
            )
        }
    }

    private var configuracaoPauta = ConfiguracaoPauta()

    private fun mostrarDialogoAlunosSemExame(opcaoEdFisica: Boolean, mostrarComportamento: Boolean) {
        activity.mostrarDialogoCompose { fecharDialogo ->
            DialogoAlunosSemExameContent(
                onGerarPauta = { opcaoSemExame ->
                    fecharDialogo()
                    executarGeracaoPauta(opcaoEdFisica, mostrarComportamento, opcaoSemExame)
                },
                onCancelar = fecharDialogo
            )
        }
    }

    private fun executarGeracaoPauta(opcaoEdFisica: Boolean, mostrarComportamento: Boolean, opcaoSemExame: Boolean, config: ConfiguracaoPauta? = null) {
        configuracaoPauta = config ?: PautaSettingsPrefs.carregarConfiguracao(activity, classeNumer)
        preferenciasEdFisica = opcaoEdFisica
        preferenciasComportamento = mostrarComportamento
        preferenciasFaltou = opcaoSemExame
        val nomeArquivo = "PautaExames${nomeTurma.replace(" ", "")}_${System.currentTimeMillis()}.pdf"
        onLaunchPautaExames(nomeArquivo)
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

                val disciplinas = disciplinaHelper.getDisciplinasByTurma(turmaId)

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

                val exameHelper = ExameHelper(activity)

                val disciplinasComExameLista = SharedPdfHelpers.obterDisciplinasComExame(classeNumer)
                val selecionadasExame = configuracaoPauta.disciplinasComExame

                val ordemDisciplinas = listOf(
                    "Português", "Língua Portuguesa", "L.P",
                    "Matemática", "Mat",
                    "Inglês", "Língua Inglesa",
                    "Francês", "Língua Francesa",
                    "Física",
                    "Química",
                    "Biologia",
                    "História",
                    "Geografia",
                    "Filosofia",
                    "Ciências Sociais", "C.S",
                    "Ciências Naturais", "C.N",
                    "Geometria Descritiva",
                    "Educação Física", "Ed. Física", "E.F"
                )

                val disciplinasOrdenadas = mutableListOf<Triple<Disciplina, Boolean, Boolean>>()

                disciplinas.forEach { disciplina ->
                    // Classe sem exames -> tudo simples. Com exames -> as marcadas nas definições
                    // e também qualquer disciplina que já tenha nota de exame lançada.
                    val marcadaNasDefinicoes = if (selecionadasExame != null) {
                        selecionadasExame.any { it.equals(disciplina.nome.trim(), ignoreCase = true) }
                    } else {
                        disciplinasComExameLista.isEmpty() ||
                            disciplinasComExameLista.any { disciplina.nome.contains(it, ignoreCase = true) }
                    }
                    val temExameBase = configuracaoPauta.turmaTemExames &&
                        (marcadaNasDefinicoes || exameHelper.obterExamesDisciplina(disciplina.id).isNotEmpty())

                    val isEdFisica = disciplina.nome.contains("Educação Física", ignoreCase = true) ||
                            disciplina.nome.contains("Educacao Fisica", ignoreCase = true) ||
                            disciplina.nome.contains("Ed. Física", ignoreCase = true) ||
                            disciplina.nome.contains("Ed Física", ignoreCase = true) ||
                            disciplina.nome.contains("Ed.Física", ignoreCase = true) ||
                            disciplina.nome.contains("Ed. Fisica", ignoreCase = true) ||
                            disciplina.nome.contains("Ed Fisica", ignoreCase = true) ||
                            disciplina.nome.contains("Ed.Fisica", ignoreCase = true) ||
                            disciplina.nome.contains("E.F", ignoreCase = true) ||
                            disciplina.nome.contains("EF", ignoreCase = true) ||
                            disciplina.nome.replace("\\s+".toRegex(), "").contains("EducaçãoFísica", ignoreCase = true) ||
                            disciplina.nome.replace("\\s+".toRegex(), "").contains("EducacaoFisica", ignoreCase = true)

                    // Marcada como exame = 4 colunas; não marcada = UMA única coluna (Freq)
                    val temExame = temExameBase
                    disciplinasOrdenadas.add(Triple(disciplina, temExame, isEdFisica))
                }

                disciplinasOrdenadas.sortWith(compareByDescending<Triple<Disciplina, Boolean, Boolean>> { it.second }
                    .thenBy { triple ->
                        val disciplina = triple.first
                        ordemDisciplinas.indexOfFirst { ordem ->
                            disciplina.nome.contains(ordem, ignoreCase = true)
                        }.let { index -> if (index == -1) Int.MAX_VALUE else index }
                    })

                val disciplinasLimitadas = disciplinasOrdenadas.take(15)

                if (disciplinas.size > 15) {
                    Toast.makeText(activity, activity.getString(R.string.aviso_apenas_as_primeiras_15_disciplinas_serao_inc), Toast.LENGTH_LONG).show()
                }

                val usarAbreviacoes = disciplinasLimitadas.size > 10

                var totalColunasNumericas = 0
                disciplinasLimitadas.forEach { (_, temExame, _) ->
                    totalColunasNumericas += if (temExame) 4 else 1
                }
                totalColunasNumericas += 2

                if (preferenciasComportamento) {
                    totalColunasNumericas += 1
                }

                val totalColunas = 2 + totalColunasNumericas

                val pageSize = when (configuracaoPauta.formatoFolha.uppercase()) {
                    "A3" -> PageSize.A3.rotate()
                    "A4" -> PageSize.A4.rotate()
                    else -> PageSize.A2.rotate()
                }
                val document = Document(pageSize, 40f, 40f, 40f, 40f)

                activity.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    val writer = PdfWriter.getInstance(document, outputStream)
                    document.open()

                    val corPreta = BaseColor.BLACK
                    val corAzul = BaseColor(41, 128, 185)
                    val corVermelha = BaseColor(200, 0, 0)

                    val baseFont = SharedPdfHelpers.obterBaseFontSelecionada(activity)
                    val sz = configuracaoPauta.tamanhoFonteWord.toFloat()
                    val scale = when (configuracaoPauta.formatoFolha.uppercase()) {
                        "A3" -> 1.3f
                        "A4" -> 1.0f
                        else -> 1.6f
                    }
                    val szFinal = sz * scale
                    val multEspacamento = configuracaoPauta.espacamentoLinhasWord.replace(',', '.').toFloatOrNull() ?: 1.15f

                    val fonteTituloGrande = Font(baseFont, 20f * scale, Font.BOLD, corPreta)
                    val fonteTituloMedio = Font(baseFont, 16f * scale, Font.BOLD, corPreta)
                    val fonteTextoNormal = Font(baseFont, szFinal, Font.BOLD, corPreta)
                    val fonteTitulo = Font(baseFont, szFinal, Font.BOLD, corPreta)
                    val fonteNomeManuscrito = Font(baseFont, szFinal, Font.BOLD, corPreta)
                    val fonteNotaManuscrita = Font(baseFont, maxOf(7.5f, szFinal * 0.75f), Font.BOLD, corPreta)
                    val fonteHeaderPequena = Font(baseFont, maxOf(6.5f, szFinal * 0.65f), Font.BOLD, corPreta)
                    val fontePequena = Font(baseFont, maxOf(7.5f, szFinal * 0.75f), Font.BOLD, corPreta)
                    val fonteNumero = Font(baseFont, szFinal, Font.BOLD, corPreta)
                    val fonteFinal = Font(baseFont, szFinal, Font.BOLD, corAzul)

                    val alunosPorPagina = 300

                    val totalJuris: Int
                    val alunosPorJuriLista: List<List<Any>>

                    if (preferenciasGerarPorJuri && preferenciasAlunosPorJuri > 0) {
                        totalJuris = (alunos.size + preferenciasAlunosPorJuri - 1) / preferenciasAlunosPorJuri
                        alunosPorJuriLista = alunos.chunked(preferenciasAlunosPorJuri)
                    } else {
                        totalJuris = 1
                        alunosPorJuriLista = listOf(alunos)
                    }

                    var numeroPaginaGlobal = 0

                    for (juriIndex in 0 until totalJuris) {
                        val alunosDoJuri = alunosPorJuriLista[juriIndex]
                        val numeroJuri = juriIndex + 1

                        val totalPaginasJuri = (alunosDoJuri.size + alunosPorPagina - 1) / alunosPorPagina

                        for (paginaAtual in 0 until totalPaginasJuri) {
                            if (numeroPaginaGlobal > 0) {
                                document.newPage()
                            }
                            numeroPaginaGlobal++

                            if (paginaAtual == 0) {
                                val layoutTable = PdfPTable(3)
                                layoutTable.widthPercentage = 100f
                                layoutTable.setWidths(floatArrayOf(25f, 50f, 25f))
                                layoutTable.horizontalAlignment = Element.ALIGN_CENTER

                                val esquerdaCell = PdfPCell()
                                esquerdaCell.border = Rectangle.NO_BORDER
                                esquerdaCell.minimumHeight = 180f

                                val cabecalhoCell = PdfPCell()
                                cabecalhoCell.border = Rectangle.NO_BORDER
                                cabecalhoCell.verticalAlignment = Element.ALIGN_MIDDLE
                                cabecalhoCell.horizontalAlignment = Element.ALIGN_CENTER
                                cabecalhoCell.minimumHeight = 180f
                                try {
                                    val inputStream = activity.assets.open("emblema.png")
                                    val bytes = inputStream.readBytes()
                                    val logo = Image.getInstance(bytes)
                                    logo.scaleToFit(80f, 80f)
                                    logo.alignment = Element.ALIGN_CENTER
                                    cabecalhoCell.addElement(logo)
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    val logoTexto = Paragraph(
                                        activity.getString(R.string.emblema_de_mocambique),
                                    )
                                    logoTexto.alignment = Element.ALIGN_CENTER
                                    logoTexto.spacingAfter = 10f
                                    cabecalhoCell.addElement(logoTexto)
                                }
                                val paragrafo1 = Paragraph(activity.getString(R.string.republica_de_mocambique), fonteTituloGrande)
                                paragrafo1.alignment = Element.ALIGN_CENTER; paragrafo1.spacingAfter = 8f
                                cabecalhoCell.addElement(paragrafo1)

                                val paragrafo2 = Paragraph(activity.getString(R.string.ministerio_da_educacao_e_cultura), fonteTituloMedio)
                                paragrafo2.alignment = Element.ALIGN_CENTER; paragrafo2.spacingAfter = 8f
                                cabecalhoCell.addElement(paragrafo2)

                                val paragrafo3 = Paragraph(nomeEscola.uppercase(), fonteTituloMedio)
                                paragrafo3.alignment = Element.ALIGN_CENTER; paragrafo3.spacingAfter = 10f
                                cabecalhoCell.addElement(paragrafo3)

                                val paginaTexto = if (preferenciasGerarPorJuri) {
                                    " - JÚRI $numeroJuri DE $totalJuris"
                                } else if (totalPaginasJuri > 1) {
                                    " - ${totalPaginasJuri} PÁGINAS"
                                } else {
                                    ""
                                }
                                val paragrafo4 = Paragraph("PAUTA DE RESULTADOS DE EXAMES - $classeNumer, $nomeTurma - ANO LETIVO 2026$paginaTexto", fonteTituloMedio)
                                paragrafo4.alignment = Element.ALIGN_CENTER; paragrafo4.spacingAfter = 10f
                                cabecalhoCell.addElement(paragrafo4)

                                val paragrafo5 = Paragraph("Ciclo: __________________,  JÚRI: $numeroJuri", fonteTituloMedio)
                                paragrafo5.alignment = Element.ALIGN_CENTER; paragrafo5.spacingAfter = 10f
                                cabecalhoCell.addElement(paragrafo5)

                                val homologacaoCell = PdfPCell()
                                homologacaoCell.border = Rectangle.NO_BORDER
                                homologacaoCell.paddingLeft = 15f
                                homologacaoCell.verticalAlignment = Element.ALIGN_MIDDLE
                                homologacaoCell.horizontalAlignment = Element.ALIGN_CENTER
                                homologacaoCell.minimumHeight = 180f

                                val homologacaoTable = PdfPTable(1)
                                homologacaoTable.widthPercentage = 100f
                                homologacaoTable.horizontalAlignment = Element.ALIGN_CENTER

                                val homologacaoInnerCell = PdfPCell()
                                homologacaoInnerCell.backgroundColor = BaseColor(248, 249, 250)
                                homologacaoInnerCell.borderColor = BaseColor(200, 200, 200)
                                homologacaoInnerCell.borderWidth = 2f
                                homologacaoInnerCell.setPadding(15f)
                                homologacaoInnerCell.minimumHeight = 140f
                                homologacaoInnerCell.verticalAlignment = Element.ALIGN_MIDDLE
                                homologacaoInnerCell.horizontalAlignment = Element.ALIGN_CENTER

                                val tituloHomologacao = Paragraph(activity.getString(R.string.homologacao_do_diretor),
                                    Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD, corPreta))
                                tituloHomologacao.alignment = Element.ALIGN_CENTER
                                tituloHomologacao.spacingAfter = 12f
                                homologacaoInnerCell.addElement(tituloHomologacao)

                                val anoAtual = Calendar.getInstance().get(Calendar.YEAR)

                                val chamada1 = Paragraph(activity.getString(R.string.chamada_1_data, anoAtual),
                                    Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL, corPreta))
                                chamada1.alignment = Element.ALIGN_LEFT; chamada1.spacingAfter = 10f
                                homologacaoInnerCell.addElement(chamada1)

                                val chamada2 = Paragraph(activity.getString(R.string.chamada_2_data, anoAtual),
                                    Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL, corPreta))
                                chamada2.alignment = Element.ALIGN_LEFT; chamada2.spacingAfter = 15f
                                homologacaoInnerCell.addElement(chamada2)

                                val assinatura = Paragraph(activity.getString(R.string.assinatura_e_carimbo),
                                    Font(Font.FontFamily.HELVETICA, 9f, Font.ITALIC, corPreta))
                                assinatura.alignment = Element.ALIGN_CENTER
                                homologacaoInnerCell.addElement(assinatura)

                                homologacaoTable.addCell(homologacaoInnerCell)
                                homologacaoCell.addElement(homologacaoTable)

                                layoutTable.addCell(esquerdaCell)
                                layoutTable.addCell(cabecalhoCell)
                                layoutTable.addCell(homologacaoCell)

                                document.add(layoutTable)
                                document.add(Chunk.NEWLINE)
                            }

                            val inicioAlunos = paginaAtual * alunosPorPagina
                            val fimAlunos = minOf((paginaAtual + 1) * alunosPorPagina, alunosDoJuri.size)
                            val alunosPagina = alunosDoJuri.subList(inicioAlunos, fimAlunos)

                            val table = PdfPTable(totalColunas)
                            table.widthPercentage = 100f
                            table.horizontalAlignment = Element.ALIGN_CENTER
                            table.keepTogether = false
                            table.spacingAfter = 10f

                            val columnWidths = mutableListOf<Float>()
                            columnWidths.add(2.2f)
                            columnWidths.add(14f)

                            val larguraPorColuna = 2.4f
                            disciplinasLimitadas.forEach { (_, temExame, _) ->
                                if (temExame) {
                                    columnWidths.add(larguraPorColuna)
                                    columnWidths.add(larguraPorColuna)
                                    columnWidths.add(larguraPorColuna)
                                    columnWidths.add(larguraPorColuna)
                                } else {
                                    columnWidths.add(larguraPorColuna)
                                }
                            }

                            columnWidths.add(3f)

                            if (preferenciasComportamento) {
                                columnWidths.add(5.5f)
                            }

                            columnWidths.add(9f)

                            table.setWidths(columnWidths.toFloatArray())
                            table.setHeaderRows(3)

                            // LINHA 1 DO CABEÇALHO
                            SharedPdfHelpers.addCellProfessional(table, "N°", fonteTitulo, 3, 1, Element.ALIGN_CENTER)
                            SharedPdfHelpers.addCellProfessional(table, activity.getString(R.string.nome_completo_upper), fonteTitulo, 3, 1, Element.ALIGN_CENTER)

                            disciplinasLimitadas.forEach { (disciplina, temExame, _) ->
                                val colspan = if (temExame) 4 else 1
                                SharedPdfHelpers.addCellProfessional(table, disciplina.nome.uppercase(), fontePequena, 1, colspan, Element.ALIGN_CENTER)
                            }

                            SharedPdfHelpers.addCellProfessionalComCor(table, "MG", fonteFinal, 3, 1, Element.ALIGN_CENTER, BaseColor.WHITE)

                            if (preferenciasComportamento) {
                                SharedPdfHelpers.addCellProfessionalComCor(table, "COMP.", fonteFinal, 3, 1, Element.ALIGN_CENTER, BaseColor.WHITE)
                            }

                            SharedPdfHelpers.addCellProfessionalComCor(table, activity.getString(R.string.resultado_upper), fonteFinal, 3, 1, Element.ALIGN_CENTER, BaseColor.WHITE)

                            // LINHA 2 DO CABEÇALHO
                            disciplinasLimitadas.forEach { (_, temExame, _) ->
                                if (temExame) {
                                    SharedPdfHelpers.addCellProfessional(table, "Freq", fonteHeaderPequena, 2, 1, Element.ALIGN_CENTER)
                                    SharedPdfHelpers.addCellProfessional(table, "Exame", fonteHeaderPequena, 1, 2, Element.ALIGN_CENTER)
                                    SharedPdfHelpers.addCellProfessional(table, "M", fonteHeaderPequena, 2, 1, Element.ALIGN_CENTER)
                                } else {
                                    SharedPdfHelpers.addCellProfessional(table, "Freq", fonteHeaderPequena, 2, 1, Element.ALIGN_CENTER)
                                }
                            }

                            // LINHA 3 DO CABEÇALHO
                            disciplinasLimitadas.forEach { (_, temExame, _) ->
                                if (temExame) {
                                    SharedPdfHelpers.addCellProfessional(table, "1ªCh", fonteHeaderPequena, 1, 1, Element.ALIGN_CENTER)
                                    SharedPdfHelpers.addCellProfessional(table, "2ªCh", fonteHeaderPequena, 1, 1, Element.ALIGN_CENTER)
                                }
                            }

                            alunosPagina.forEachIndexed { indexPagina, aluno ->
                                @Suppress("UNCHECKED_CAST")
                                aluno as Aluno
                                val numeroAluno = (juriIndex * preferenciasAlunosPorJuri) + inicioAlunos + indexPagina + 1

                                SharedPdfHelpers.addCellProfessional(table, numeroAluno.toString(), fonteNumero, 1, 1, Element.ALIGN_CENTER, multEspacamento)

                                SharedPdfHelpers.addCellNomeAlinhado(
                                    table = table,
                                    nomeCompleto = aluno.nome,
                                    font = fonteNomeManuscrito,
                                    emMaiusculas = configuracaoPauta.nomesEmMaiusculas,
                                    abreviarMeio = configuracaoPauta.abreviarNomesMeio,
                                    espacamentoStr = configuracaoPauta.espacamentoLinhasWord,
                                    borderWidth = 1f,
                                    borderColor = BaseColor.BLACK
                                )

                                val mediasDisciplinasArredondadas = mutableListOf<Double>()
                                var notaPortugues: Double? = null
                                var notaMatematica: Double? = null
                                var faltouExame = false

                                disciplinasLimitadas.forEach { (disciplina, temExame, isEdFisica) ->
                                    val chaveMT = "${aluno.id}_${disciplina.id}"
                                    val mtData = mapaMT[chaveMT]

                                    val frequenciaReal = if (SharedPdfHelpers.temTodasNotasTrimestre(mtData)) {
                                        mtData?.mediaFinal?.toDouble()
                                    } else {
                                        null
                                    }

                                    val frequenciaArredondada = frequenciaReal?.let {
                                        round(it).toInt().toDouble()
                                    }

                                    if (isEdFisica && !temExame) {
                                        // Ed. Física sem exame: UMA única coluna (Freq).
                                        val textoEdFisica = if (preferenciasEdFisica) {
                                            SharedPdfHelpers.formatarNota(frequenciaArredondada)
                                        } else {
                                            when {
                                                frequenciaArredondada == null -> "---"
                                                frequenciaArredondada >= 18 -> "EXCL"
                                                frequenciaArredondada >= 16 -> "M.B"
                                                frequenciaArredondada >= 14 -> "BOM"
                                                frequenciaArredondada >= 10 -> "SUF"
                                                else -> "INSUF"
                                            }
                                        }

                                        if (preferenciasEdFisica && frequenciaArredondada != null) {
                                            mediasDisciplinasArredondadas.add(frequenciaArredondada)
                                        }

                                        SharedPdfHelpers.addCellProfessional(table, textoEdFisica, fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)
                                    } else if (temExame) {
                                        val exame1 = exameHelper.obterExameAluno(aluno.id, disciplina.id, 1)
                                        val exame2 = exameHelper.obterExameAluno(aluno.id, disciplina.id, 2)

                                        val notaExame1 = exame1?.nota?.toDouble()
                                        val notaExame2 = exame2?.nota?.toDouble()

                                        val notaExame = when {
                                            notaExame1 != null && notaExame2 != null -> maxOf(notaExame1, notaExame2)
                                            notaExame1 != null -> notaExame1
                                            notaExame2 != null -> notaExame2
                                            else -> null
                                        }

                                        val notaFinalDisciplinaReal: Double?

                                        when {
                                            frequenciaArredondada == null -> {
                                                notaFinalDisciplinaReal = null
                                            }
                                            frequenciaArredondada >= 10 && notaExame == null -> {
                                                notaFinalDisciplinaReal = (2.0 * frequenciaArredondada) / 3.0
                                                faltouExame = true
                                            }
                                            notaExame != null -> {
                                                notaFinalDisciplinaReal = (2.0 * frequenciaArredondada + notaExame) / 3.0
                                            }
                                            else -> {
                                                notaFinalDisciplinaReal = frequenciaArredondada
                                            }
                                        }

                                        val notaFinalDisciplinaArredondada = notaFinalDisciplinaReal?.let {
                                            round(it).toInt().toDouble()
                                        }

                                        SharedPdfHelpers.addCellProfessional(table, SharedPdfHelpers.formatarNota(frequenciaArredondada), fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)

                                        if (preferenciasFaltou) {
                                            val textoExame1 = if (notaExame1 != null) {
                                                SharedPdfHelpers.formatarNota(notaExame1)
                                            } else if (frequenciaArredondada != null && frequenciaArredondada >= 10 && notaExame2 == null) {
                                                "a)"
                                            } else {
                                                "---"
                                            }
                                            SharedPdfHelpers.addCellProfessional(table, textoExame1, fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)

                                            val textoExame2 = if (notaExame2 != null) {
                                                SharedPdfHelpers.formatarNota(notaExame2)
                                            } else if (frequenciaArredondada != null && frequenciaArredondada >= 10 && notaExame1 == null) {
                                                "a)"
                                            } else {
                                                "---"
                                            }
                                            SharedPdfHelpers.addCellProfessional(table, textoExame2, fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)
                                        } else {
                                            val textoExame1 = if (notaExame1 != null) SharedPdfHelpers.formatarNota(notaExame1) else "---"
                                            SharedPdfHelpers.addCellProfessional(table, textoExame1, fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)

                                            val textoExame2 = if (notaExame2 != null) SharedPdfHelpers.formatarNota(notaExame2) else "---"
                                            SharedPdfHelpers.addCellProfessional(table, textoExame2, fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)
                                        }

                                        SharedPdfHelpers.addCellProfessional(table, SharedPdfHelpers.formatarNota(notaFinalDisciplinaArredondada), fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)

                                        if (notaFinalDisciplinaArredondada != null) {
                                            mediasDisciplinasArredondadas.add(notaFinalDisciplinaArredondada)

                                            if (disciplina.nome.contains("Português", ignoreCase = true) ||
                                                disciplina.nome.contains("Língua Portuguesa", ignoreCase = true) ||
                                                disciplina.nome.contains("L.P", ignoreCase = true)) {
                                                notaPortugues = notaFinalDisciplinaArredondada
                                            }
                                            if (disciplina.nome.contains("Matemática", ignoreCase = true) ||
                                                disciplina.nome.contains("Mat", ignoreCase = true)) {
                                                notaMatematica = notaFinalDisciplinaArredondada
                                            }
                                        }
                                    } else {
                                        SharedPdfHelpers.addCellProfessional(table, SharedPdfHelpers.formatarNota(frequenciaArredondada), fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)

                                        if (frequenciaArredondada != null) {
                                            mediasDisciplinasArredondadas.add(frequenciaArredondada)
                                        }
                                    }
                                }

                                val mediaGeralArredondada = if (mediasDisciplinasArredondadas.isNotEmpty()) {
                                    round(mediasDisciplinasArredondadas.average()).toInt().toDouble()
                                } else {
                                    null
                                }

                                val resultadoCompleto = when {
                                    mediaGeralArredondada == null -> "---"
                                    faltouExame && preferenciasFaltou -> "FALTOU"
                                    faltouExame && !preferenciasFaltou -> "REPROVADO"
                                    mediaGeralArredondada < 10 -> "REPROVADO"
                                    notaPortugues != null && notaPortugues!! < 7 -> "REPROVADO"
                                    notaMatematica != null && notaMatematica!! < 7 -> "REPROVADO"
                                    else -> "APROVADO"
                                }

                                val resultadoTexto = if (aluno.statusSaida == "saiu" || aluno.motivoSaida.isNotBlank()) {
                                    val motivo = aluno.motivoSaida.lowercase().trim()
                                    when {
                                        motivo.contains("transfer") -> if (usarAbreviacoes) "TRANSF." else "TRANSFERIDO"
                                        motivo.contains("desist")   -> if (usarAbreviacoes) "DESIST." else "DESISTIDO"
                                        motivo.contains("falec")    -> if (usarAbreviacoes) "FALEC." else "FALECIDO"
                                        motivo.isNotEmpty()         -> aluno.motivoSaida.uppercase().take(10)
                                        else                        -> if (usarAbreviacoes) "DESIST." else "DESISTIDO"
                                    }
                                } else if (usarAbreviacoes && resultadoCompleto != "---" && resultadoCompleto != "FALTOU") {
                                    when (resultadoCompleto) {
                                        "APROVADO" -> "APR."
                                        "REPROVADO" -> "REPR."
                                        else -> resultadoCompleto
                                    }
                                } else {
                                    resultadoCompleto
                                }

                                val corResultado = when (resultadoCompleto) {
                                    "REPROVADO", "FALTOU" -> corVermelha
                                    else -> corPreta
                                }

                                SharedPdfHelpers.addCellProfessionalComCor(table,
                                    SharedPdfHelpers.formatarNota(mediaGeralArredondada), fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER, BaseColor(248, 255, 252))

                                if (preferenciasComportamento) {
                                    val comportamento = when {
                                        mediaGeralArredondada == null -> "---"
                                        mediaGeralArredondada >= 18 -> "EXCL"
                                        mediaGeralArredondada >= 16 -> "M.BOM"
                                        mediaGeralArredondada >= 14 -> "BOM"
                                        mediaGeralArredondada >= 10 -> "SUF"
                                        else -> "INSUF"
                                    }

                                    val corComportamento = when (comportamento) {
                                        "INSUF" -> corVermelha
                                        else -> corPreta
                                    }

                                    val cellComportamento = PdfPCell(Phrase(comportamento, Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD, corComportamento)))
                                    cellComportamento.horizontalAlignment = Element.ALIGN_CENTER
                                    cellComportamento.verticalAlignment = Element.ALIGN_MIDDLE
                                    cellComportamento.setPadding(8f)
                                    cellComportamento.backgroundColor = BaseColor(248, 252, 255)
                                    cellComportamento.borderColor = BaseColor.BLACK
                                    cellComportamento.borderWidth = 1f
                                    table.addCell(cellComportamento)
                                }

                                val cellResultado = PdfPCell(Phrase(resultadoTexto, Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD, corResultado)))
                                cellResultado.horizontalAlignment = Element.ALIGN_CENTER
                                cellResultado.verticalAlignment = Element.ALIGN_MIDDLE
                                cellResultado.setPadding(8f)
                                cellResultado.backgroundColor = BaseColor(255, 252, 248)
                                cellResultado.borderColor = BaseColor.BLACK
                                cellResultado.borderWidth = 1f
                                table.addCell(cellResultado)
                            }

                            if (paginaAtual == totalPaginasJuri - 1) {
                                val anoAtual = Calendar.getInstance().get(Calendar.YEAR)

                                if (configuracaoPauta.anexarEstatistica) {
                                    SharedPdfHelpers.anexarEstatisticaNaTabela(
                                        table = table,
                                        alunos = alunosDoJuri,
                                        mapaMT = mapaMT,
                                        disciplinas = disciplinasLimitadas.map { it.first },
                                        fonteDados = fonteNotaManuscrita,
                                        fonteHeader = fontePequena,
                                        numColunasDireitaExtra = if (preferenciasComportamento) 2 else 1,
                                        disciplinasComExame = disciplinasLimitadas.map { it.second }
                                    )
                                }

                                SharedPdfHelpers.addCellProfessional(table, "", fonteNumero, 1, 1, Element.ALIGN_CENTER)
                                SharedPdfHelpers.addCellProfessional(table, "1ª CH ___/___/$anoAtual", fonteTitulo, 1, 1, Element.ALIGN_LEFT)

                                disciplinasLimitadas.forEach { (_, temExame, _) ->
                                    if (temExame) {
                                        SharedPdfHelpers.addCellProfessional(table, "ASS________", fonteNotaManuscrita, 1, 4, Element.ALIGN_CENTER)
                                    } else {
                                        SharedPdfHelpers.addCellProfessional(table, "", fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)
                                    }
                                }

                                SharedPdfHelpers.addCellProfessional(table, "", fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)
                                if (preferenciasComportamento) {
                                    SharedPdfHelpers.addCellProfessional(table, "", fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)
                                }
                                SharedPdfHelpers.addCellProfessional(table, "", fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)

                                SharedPdfHelpers.addCellProfessional(table, "", fonteNumero, 1, 1, Element.ALIGN_CENTER)
                                SharedPdfHelpers.addCellProfessional(table, "2ª CH ___/___/$anoAtual", fonteTitulo, 1, 1, Element.ALIGN_LEFT)

                                disciplinasLimitadas.forEach { (_, temExame, _) ->
                                    if (temExame) {
                                        SharedPdfHelpers.addCellProfessional(table, "ASS________", fonteNotaManuscrita, 1, 4, Element.ALIGN_CENTER)
                                    } else {
                                        SharedPdfHelpers.addCellProfessional(table, "", fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)
                                    }
                                }

                                SharedPdfHelpers.addCellProfessional(table, "", fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)
                                if (preferenciasComportamento) {
                                    SharedPdfHelpers.addCellProfessional(table, "", fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)
                                }
                                SharedPdfHelpers.addCellProfessional(table, "", fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)
                            }

                            document.add(table)

                            if (paginaAtual == totalPaginasJuri - 1) {
                                document.add(Chunk.NEWLINE)
                                document.add(Chunk.NEWLINE)

                                val tabelaAssinaturas = PdfPTable(2)
                                tabelaAssinaturas.widthPercentage = 100f
                                tabelaAssinaturas.setWidths(floatArrayOf(50f, 50f))

                                val paragrafoPresidentes = Paragraph()
                                paragrafoPresidentes.alignment = Element.ALIGN_LEFT
                                paragrafoPresidentes.add(Chunk.NEWLINE)
                                paragrafoPresidentes.add(
                                    Paragraph("PRESIDENTE: _____________________________________",
                                        Font(Font.FontFamily.HELVETICA, 11f, Font.NORMAL, corPreta))
                                )
                                paragrafoPresidentes.add(Chunk.NEWLINE)
                                paragrafoPresidentes.add(Chunk.NEWLINE)
                                paragrafoPresidentes.add(Chunk.NEWLINE)
                                paragrafoPresidentes.add(
                                    Paragraph("VOGAL: _____________________________________",
                                        Font(Font.FontFamily.HELVETICA, 11f, Font.NORMAL, corPreta))
                                )

                                val celulaPresidentes = PdfPCell(paragrafoPresidentes)
                                celulaPresidentes.border = Rectangle.NO_BORDER
                                celulaPresidentes.horizontalAlignment = Element.ALIGN_LEFT
                                celulaPresidentes.paddingLeft = 0f

                                val paragrafoPedagogico = Paragraph()
                                paragrafoPedagogico.alignment = Element.ALIGN_RIGHT
                                paragrafoPedagogico.add(Chunk.NEWLINE)
                                paragrafoPedagogico.add(
                                    Paragraph(activity.getString(R.string.o_director_adjunto_pedagogico),
                                        Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, corPreta))
                                )
                                paragrafoPedagogico.add(Chunk.NEWLINE)
                                paragrafoPedagogico.add(Chunk.NEWLINE)
                                paragrafoPedagogico.add(
                                    Paragraph(" _____________________________________ ", Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL, corPreta))
                                )
                                paragrafoPedagogico.add(Chunk.NEWLINE)
                                paragrafoPedagogico.add(Chunk.NEWLINE)
                                paragrafoPedagogico.add(
                                    Paragraph(" _____________________________________ ", Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL, corPreta))
                                )

                                val celulaPedagogico = PdfPCell(paragrafoPedagogico)
                                celulaPedagogico.border = Rectangle.NO_BORDER
                                celulaPedagogico.horizontalAlignment = Element.ALIGN_RIGHT
                                celulaPedagogico.paddingRight = 0f

                                tabelaAssinaturas.addCell(celulaPresidentes)
                                tabelaAssinaturas.addCell(celulaPedagogico)

                                document.add(tabelaAssinaturas)
                            }
                        }
                    }

                    document.close()
                }

                Toast.makeText(activity, activity.getString(R.string.pdf_gerado_com_sucesso_2), Toast.LENGTH_SHORT).show()

            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(activity, "Erro ao gerar Pauta de Exames: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}

// ==================== CONTEÚDO COMPOSE DOS 4 PASSOS DO ASSISTENTE ====================

@Composable
private fun DialogoJuriContent(
    onContinuar: (gerarPorJuri: Boolean, alunosPorJuri: Int) -> Unit,
    onCancelar: () -> Unit
) {
    var gerarPorJuri by remember { mutableStateOf(true) }
    var alunosPorJuriFloat by remember { mutableFloatStateOf(25f) }
    val numeroAlunosInt = alunosPorJuriFloat.toInt()
    var numeroAlunosTexto by remember(numeroAlunosInt) { mutableStateOf(numeroAlunosInt.toString()) }
    var erro by remember { mutableStateOf<String?>(null) }
    val keyboardController = LocalSoftwareKeyboardController.current

    Column(Modifier.padding(24.dp)) {
        Text(stringResource(R.string.pauta_de_exames), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.deseja_gerar_a_pauta_organizada_por_juri))
        Spacer(Modifier.height(8.dp))

        RadioOpcao(texto = stringResource(R.string.sim), selecionado = gerarPorJuri) { gerarPorJuri = true }
        RadioOpcao(texto = stringResource(R.string.nao), selecionado = !gerarPorJuri) { gerarPorJuri = false }

        if (gerarPorJuri) {
            Spacer(Modifier.height(16.dp))

            Text(
                text = "${stringResource(R.string.n_de_alunos_por_juri)}: $numeroAlunosInt",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(8.dp))

            // Barra Progressiva (Slider) de 5 a 100 alunos por júri
            Slider(
                value = alunosPorJuriFloat,
                onValueChange = {
                    alunosPorJuriFloat = it
                    erro = null
                },
                valueRange = 5f..100f,
                steps = 94,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("5", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("25", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("50", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("100", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = numeroAlunosTexto,
                onValueChange = { input ->
                    val limpo = input.filter { it.isDigit() }
                    numeroAlunosTexto = limpo
                    val valorInt = limpo.toIntOrNull()
                    if (valorInt != null && valorInt in 1..200) {
                        alunosPorJuriFloat = valorInt.toFloat().coerceIn(5f, 100f)
                        erro = null
                    }
                },
                label = { Text(stringResource(R.string.n_de_alunos_por_juri)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        keyboardController?.hide()
                    }
                ),
                isError = erro != null,
                supportingText = { erro?.let { Text(it) } },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = {
                keyboardController?.hide()
                onCancelar()
            }) { Text(stringResource(R.string.cancelar)) }
            Spacer(Modifier.width(8.dp))
            val errNumValidoJuri = stringResource(R.string.informe_um_numero_valido_de_alunos_por_juri)
            Button(onClick = {
                keyboardController?.hide()
                if (gerarPorJuri) {
                    val n = numeroAlunosTexto.toIntOrNull() ?: numeroAlunosInt
                    if (n <= 0) {
                        erro = errNumValidoJuri
                        return@Button
                    }
                    onContinuar(true, n)
                } else {
                    onContinuar(false, 0)
                }
            }) { Text(stringResource(R.string.continuar)) }
        }
    }
}

@Composable
private fun DialogoEducacaoFisicaContent(
    onContinuar: (opcaoNotasNumericas: Boolean) -> Unit,
    onCancelar: () -> Unit
) {
    var notasNumericas by remember { mutableStateOf(true) }

    Column(Modifier.padding(24.dp)) {
        Text(stringResource(R.string.educacao_fisica), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.como_pretende_registar_a_nota_de_educacao_fisica))
        Spacer(Modifier.height(8.dp))

        RadioOpcao(texto = stringResource(R.string.notas_numericas), selecionado = notasNumericas) { notasNumericas = true }
        RadioOpcao(texto = stringResource(R.string.qualidades_mb_b_s), selecionado = !notasNumericas) { notasNumericas = false }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onCancelar) { Text(stringResource(R.string.cancelar)) }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onContinuar(notasNumericas) }) { Text(stringResource(R.string.continuar)) }
        }
    }
}

@Composable
private fun DialogoComportamentoContent(
    onContinuar: (mostrarComportamento: Boolean) -> Unit,
    onCancelar: () -> Unit
) {
    var mostrarComportamento by remember { mutableStateOf(true) }

    Column(Modifier.padding(24.dp)) {
        Text(stringResource(R.string.comportamento), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.deseja_incluir_a_coluna_de_comportamento_na_pauta))
        Spacer(Modifier.height(8.dp))

        RadioOpcao(texto = stringResource(R.string.sim), selecionado = mostrarComportamento) { mostrarComportamento = true }
        RadioOpcao(texto = stringResource(R.string.nao), selecionado = !mostrarComportamento) { mostrarComportamento = false }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onCancelar) { Text(stringResource(R.string.cancelar)) }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onContinuar(mostrarComportamento) }) { Text(stringResource(R.string.continuar)) }
        }
    }
}

@Composable
private fun DialogoAlunosSemExameContent(
    onGerarPauta: (marcarComoFaltou: Boolean) -> Unit,
    onCancelar: () -> Unit
) {
    var marcarComoFaltou by remember { mutableStateOf(true) }

    Column(
        Modifier
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(stringResource(R.string.alunos_sem_exame), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.como_tratar_disciplinas_sem_exame_marcado_para_um_aluno))
        Spacer(Modifier.height(8.dp))

        RadioOpcao(texto = stringResource(R.string.trancar_a_celula), selecionado = !marcarComoFaltou) { marcarComoFaltou = false }
        RadioOpcao(texto = stringResource(R.string.marcar_como_faltou), selecionado = marcarComoFaltou) { marcarComoFaltou = true }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onCancelar) { Text(stringResource(R.string.cancelar)) }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onGerarPauta(marcarComoFaltou) }) { Text(stringResource(R.string.gerar_pauta)) }
        }
    }
}

@Composable
private fun RadioOpcao(texto: String, selecionado: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        RadioButton(selected = selecionado, onClick = onClick)
        Spacer(Modifier.width(4.dp))
        Text(texto)
    }
}
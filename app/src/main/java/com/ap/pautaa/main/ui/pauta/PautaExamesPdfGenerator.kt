package com.ap.pautaa.pauta

import androidx.appcompat.app.AppCompatActivity
import android.net.Uri
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import kotlinx.coroutines.CoroutineScope
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.ExameHelper
import com.ap.pautaa.MTData
import com.ap.pautaa.MTHelper
import com.ap.pautaa.R
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.repositorio.NotaRepository   // 👈 import adicionado
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.round

/**
 * Gerador de PDF para Pauta de Exames (formato A2 paisagem).
 * Suporta geração por júri, Educação Física, comportamento e opções para alunos sem exame.
 */
class PautaExamesPdfGenerator(
    private val activity: AppCompatActivity,
    private val lifecycleScope: CoroutineScope,
    private val turmaId: Long,
    private val nomeTurma: String,
    private val classeNumer: String,
    private val nomeEscola: String,
    private val alunoHelper: AlunoHelper,
    private val disciplinaHelper: DisciplinaHelper,
    private val mtHelper: MTHelper,
    private val notaRepository: NotaRepository,   // 👈 novo parâmetro
    private val onLaunchPautaExames: (String) -> Unit
) {

    var preferenciasGerarPorJuri = false
    var preferenciasAlunosPorJuri = 0
    var preferenciasEdFisica = false
    var preferenciasComportamento = false
    var preferenciasFaltou = true

    fun iniciarDialogo() {
        val dialogView0 = activity.layoutInflater.inflate(R.layout.dialog_juri, null)
        val radioGroupJuri = dialogView0.findViewById<RadioGroup>(R.id.radioGroupJuri)
        val editNumeroAlunos = dialogView0.findViewById<EditText>(R.id.editNumeroAlunosPorJuri)
        val layoutNumeroAlunos = dialogView0.findViewById<LinearLayout>(R.id.layoutNumeroAlunos)

        radioGroupJuri.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId == R.id.radioJuriSim) {
                layoutNumeroAlunos.visibility = View.VISIBLE
            } else {
                layoutNumeroAlunos.visibility = View.GONE
            }
        }

        val dialog0 = AlertDialog.Builder(activity)
            .setView(dialogView0)
            .setCancelable(false)
            .create()

        dialogView0.findViewById<Button>(R.id.btnContinuarJuri).setOnClickListener {
            val gerarPorJuri = radioGroupJuri.checkedRadioButtonId == R.id.radioJuriSim
            var alunosPorJuri = 0

            if (gerarPorJuri) {
                val numeroTexto = editNumeroAlunos.text.toString()
                if (numeroTexto.isEmpty() || numeroTexto.toIntOrNull() == null || numeroTexto.toInt() <= 0) {
                    Toast.makeText(activity, activity.getString(R.string.por_favor_informe_um_numero_valido_de_alunos_por_j), Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                alunosPorJuri = numeroTexto.toInt()
            }

            dialog0.dismiss()
            preferenciasGerarPorJuri = gerarPorJuri
            preferenciasAlunosPorJuri = alunosPorJuri
            mostrarDialogoEducacaoFisica()
        }

        dialogView0.findViewById<Button>(R.id.btnCancelarJuri).setOnClickListener {
            dialog0.dismiss()
        }

        dialog0.show()
    }

    private fun mostrarDialogoEducacaoFisica() {
        val dialogView1 = activity.layoutInflater.inflate(R.layout.dialog_educacao_fisica, null)
        val radioGroup1 = dialogView1.findViewById<RadioGroup>(R.id.radioGroupEdFisica)

        val dialog1 = AlertDialog.Builder(activity)
            .setView(dialogView1)
            .setCancelable(false)
            .create()

        dialogView1.findViewById<Button>(R.id.btnContinuar).setOnClickListener {
            val opcaoEdFisica = when (radioGroup1.checkedRadioButtonId) {
                R.id.radioNotasNumericas -> true
                R.id.radioQualidades -> false
                else -> false
            }

            dialog1.dismiss()

            val dialogView2 = activity.layoutInflater.inflate(R.layout.dialog_comportamento, null)
            val radioGroup2 = dialogView2.findViewById<RadioGroup>(R.id.radioGroupComportamento)

            val dialog2 = AlertDialog.Builder(activity)
                .setView(dialogView2)
                .setCancelable(false)
                .create()

            dialogView2.findViewById<Button>(R.id.btnContinuar2).setOnClickListener {
                val mostrarComportamento = when (radioGroup2.checkedRadioButtonId) {
                    R.id.radioComportamentoSim -> true
                    R.id.radioComportamentoNao -> false
                    else -> false
                }

                dialog2.dismiss()

                val dialogView3 = activity.layoutInflater.inflate(R.layout.dialog_alunos_sem_exame, null)
                val radioGroup3 = dialogView3.findViewById<RadioGroup>(R.id.radioGroupSemExame)

                val dialog3 = AlertDialog.Builder(activity)
                    .setView(dialogView3)
                    .setCancelable(false)
                    .create()

                dialogView3.findViewById<Button>(R.id.btnGerarPauta).setOnClickListener {
                    val opcaoSemExame = when (radioGroup3.checkedRadioButtonId) {
                        R.id.radioTrancar -> false
                        R.id.radioMarcarA -> true
                        else -> true
                    }

                    dialog3.dismiss()

                    preferenciasEdFisica = opcaoEdFisica
                    preferenciasComportamento = mostrarComportamento
                    preferenciasFaltou = opcaoSemExame

                    val nomeArquivo = "PautaExames${nomeTurma.replace(" ", "")}_${System.currentTimeMillis()}.pdf"
                    onLaunchPautaExames(nomeArquivo)
                }

                dialogView3.findViewById<Button>(R.id.btnCancelar3).setOnClickListener {
                    dialog3.dismiss()
                }

                dialog3.show()
            }

            dialogView2.findViewById<Button>(R.id.btnCancelar2).setOnClickListener {
                dialog2.dismiss()
            }

            dialog2.show()
        }

        dialogView1.findViewById<Button>(R.id.btnCancelar1).setOnClickListener {
            dialog1.dismiss()
        }

        dialog1.show()
    }

    fun gerarNoUri(uri: Uri) {
        lifecycleScope.launch {
            try {
                // 🔁 Sincroniza os dados antes de gerar o PDF
                mtHelper.sincronizarMTTurma(
                    turmaId, notaRepository, alunoHelper, disciplinaHelper
                )

                val alunos = alunoHelper.getAlunosByTurma(turmaId)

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

                val disciplinasComExame = when (classeNumer) {
                    "6ª Classe","6ª classe" ,"6 Classe" ,"6 classe" ,"6ª" -> listOf(
                        "Português", "Língua Portuguesa","L.P",
                        "Matemática","Mat",
                        "Ciências Sociais", "C.S",
                        "Ciências Naturais", "C.N"
                    )
                    "9ª Classe","9ª classe" ,"9 Classe" ,"9 classe" ,"9ª"  -> listOf(
                        "Português", "Língua Portuguesa",
                        "Inglês", "Língua Inglesa",
                        "História",
                        "Geografia",
                        "Matemática",
                        "Física",
                        "Química",
                        "Biologia"
                    )
                    "12ª Classe","12ª classe" ,"12 Classe" ,"12 classe" ,"12ª"  -> listOf(
                        "Português", "Língua Portuguesa",
                        "Inglês", "Língua Inglesa",
                        "Francês", "Língua Francesa",
                        "Filosofia",
                        "História","Historia",
                        "Geografia",  "geografia",
                        "Matemática","Matematica", "matemática","matematica",
                        "Física","Fisica","física","fisica",
                        "Química", "Quimica", "química", "quimica",
                        "Biologia",
                        "Geometria Descritiva"
                    )
                    else -> emptyList()
                }

                if (disciplinasComExame.isEmpty()) {
                    Toast.makeText(activity, activity.getString(R.string.esta_classe_nao_possui_exames_configurados), Toast.LENGTH_LONG).show()
                    return@launch
                }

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
                    val temExame = disciplinasComExame.any {
                        disciplina.nome.contains(it, ignoreCase = true)
                    }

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

                val document = Document(PageSize.A2.rotate(), 40f, 40f, 40f, 40f)

                activity.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    val writer = PdfWriter.getInstance(document, outputStream)
                    document.open()

                    val corPreta = BaseColor.BLACK
                    val corAzul = BaseColor(41, 128, 185)
                    val corVerde = BaseColor(0, 150, 0)
                    val corVermelha = BaseColor(200, 0, 0)
                    val corLaranja = BaseColor(255, 140, 0)

                    val fonteTituloGrande = Font(Font.FontFamily.HELVETICA, 20f, Font.BOLD, corPreta)
                    val fonteTituloMedio = Font(Font.FontFamily.HELVETICA, 16f, Font.BOLD, corPreta)
                    val fonteTextoNormal = Font(Font.FontFamily.HELVETICA, 14f, Font.NORMAL, corPreta)
                    val fonteTitulo = Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD, corPreta)
                    val fonteNomeManuscrito = Font(Font.FontFamily.HELVETICA, 11f, Font.ITALIC, corPreta)
                    val fonteNotaManuscrita = Font(Font.FontFamily.HELVETICA, 11f, Font.ITALIC, corPreta)
                    val fontePequena = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, corPreta)
                    val fonteNumero = Font(Font.FontFamily.HELVETICA, 11f, Font.NORMAL, corPreta)
                    val fonteFinal = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, corAzul)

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
                                        "EMBLEMA DE MOÇAMBIQUE",
                                    )

                                    logoTexto.alignment = Element.ALIGN_CENTER
                                    logoTexto.spacingAfter = 10f

                                    cabecalhoCell.addElement(logoTexto)
                                }
                                val paragrafo1 = Paragraph("REPÚBLICA DE MOÇAMBIQUE", fonteTituloGrande)
                                paragrafo1.alignment = Element.ALIGN_CENTER; paragrafo1.spacingAfter = 8f
                                cabecalhoCell.addElement(paragrafo1)

                                val paragrafo2 = Paragraph("MINISTÉRIO DA EDUCAÇÃO E CULTURA", fonteTituloMedio)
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

                                val tituloHomologacao = Paragraph("HOMOLOGAÇÃO DO DIRETOR",
                                    Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD, corPreta))
                                tituloHomologacao.alignment = Element.ALIGN_CENTER
                                tituloHomologacao.spacingAfter = 12f
                                homologacaoInnerCell.addElement(tituloHomologacao)

                                val anoAtual = Calendar.getInstance().get(Calendar.YEAR)

                                val chamada1 = Paragraph("1ª CHAMADA: _________________ Data: ___/___/$anoAtual",
                                    Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL, corPreta))
                                chamada1.alignment = Element.ALIGN_LEFT; chamada1.spacingAfter = 10f
                                homologacaoInnerCell.addElement(chamada1)

                                val chamada2 = Paragraph("2ª CHAMADA: _________________ Data: ___/___/$anoAtual",
                                    Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL, corPreta))
                                chamada2.alignment = Element.ALIGN_LEFT; chamada2.spacingAfter = 15f
                                homologacaoInnerCell.addElement(chamada2)

                                val assinatura = Paragraph("Assinatura e Carimbo",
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
                            columnWidths.add(2f)
                            columnWidths.add(12f)

                            val larguraPorColuna = 2.5f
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
                                columnWidths.add(6.5f)
                            }

                            columnWidths.add(8.5f)

                            table.setWidths(columnWidths.toFloatArray())

                            SharedPdfHelpers.addCellProfessional(table, "N°", fonteTitulo, 3, 1, Element.ALIGN_CENTER)
                            SharedPdfHelpers.addCellProfessional(table, "NOME COMPLETO", fonteTitulo, 3, 1, Element.ALIGN_CENTER)

                            disciplinasLimitadas.forEach { (disciplina, temExame, _) ->
                                val colspan = if (temExame) 4 else 1
                                SharedPdfHelpers.addCellProfessional(table, disciplina.nome.uppercase(), fontePequena, 1, colspan, Element.ALIGN_CENTER)
                            }

                            SharedPdfHelpers.addCellProfessionalComCor(table, "MG", fonteFinal, 3, 1, Element.ALIGN_CENTER, BaseColor(230, 255, 240))

                            if (preferenciasComportamento) {
                                SharedPdfHelpers.addCellProfessionalComCor(table, "COMP.", fonteFinal, 3, 1, Element.ALIGN_CENTER, BaseColor(230, 240, 255))
                            }

                            SharedPdfHelpers.addCellProfessionalComCor(table, "RESULTADO", fonteFinal, 3, 1, Element.ALIGN_CENTER, BaseColor(255, 240, 230))

                            disciplinasLimitadas.forEach { (_, temExame, _) ->
                                if (temExame) {
                                    SharedPdfHelpers.addCellProfessional(table, "Freq", fontePequena, 2, 1, Element.ALIGN_CENTER)
                                    SharedPdfHelpers.addCellProfessional(table, "Exame", fontePequena, 1, 2, Element.ALIGN_CENTER)
                                    SharedPdfHelpers.addCellProfessional(table, "M", fontePequena, 2, 1, Element.ALIGN_CENTER)
                                } else {
                                    SharedPdfHelpers.addCellProfessional(table, "M", fontePequena, 2, 1, Element.ALIGN_CENTER)
                                }
                            }

                            disciplinasLimitadas.forEach { (_, temExame, _) ->
                                if (temExame) {
                                    SharedPdfHelpers.addCellProfessional(table, "1ªCh", fontePequena, 1, 1, Element.ALIGN_CENTER)
                                    SharedPdfHelpers.addCellProfessional(table, "2ªCh", fontePequena, 1, 1, Element.ALIGN_CENTER)
                                }
                            }

                            alunosPagina.forEachIndexed { indexPagina, aluno ->
                                @Suppress("UNCHECKED_CAST")
                                aluno as Aluno
                                val numeroAluno = (juriIndex * preferenciasAlunosPorJuri) + inicioAlunos + indexPagina + 1

                                SharedPdfHelpers.addCellProfessional(table, numeroAluno.toString(), fonteNumero, 1, 1, Element.ALIGN_CENTER)

                                val nomeFormatado = SharedPdfHelpers.formatarNomeAluno(aluno.nome)
                                SharedPdfHelpers.addCellProfessional(table, nomeFormatado, fonteNomeManuscrito, 1, 1, Element.ALIGN_LEFT)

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

                                    if (isEdFisica) {
                                        if (preferenciasEdFisica) {
                                            SharedPdfHelpers.addCellProfessional(table, SharedPdfHelpers.formatarNota(frequenciaArredondada), fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)
                                            if (frequenciaArredondada != null) {
                                                mediasDisciplinasArredondadas.add(frequenciaArredondada)
                                            }
                                        } else {
                                            val qualidade = when {
                                                frequenciaArredondada == null -> "---"
                                                frequenciaArredondada >= 18 -> "EXCL"
                                                frequenciaArredondada >= 16 -> "M.B"
                                                frequenciaArredondada >= 14 -> "BOM"
                                                frequenciaArredondada >= 10 -> "SUF"
                                                else -> "INSUF"
                                            }
                                            SharedPdfHelpers.addCellProfessional(table, qualidade, fonteNotaManuscrita, 1, 1, Element.ALIGN_CENTER)
                                        }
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

                                val resultadoTexto = if (usarAbreviacoes && resultadoCompleto != "---" && resultadoCompleto != "FALTOU") {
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
                                    Paragraph("O DIRECTOR ADJUNTO PEDAGÓGICO",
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

                val disciplinasComExameCount = disciplinasLimitadas.count { it.second }
                val disciplinasSemExameCount = disciplinasLimitadas.count { !it.second }
                Toast.makeText(activity, "Pauta de Exames gerada! Alunos: ${alunos.size} | Com Exame: $disciplinasComExameCount | Sem Exame: $disciplinasSemExameCount", Toast.LENGTH_LONG).show()

            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(activity, "Erro ao gerar Pauta de Exames: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
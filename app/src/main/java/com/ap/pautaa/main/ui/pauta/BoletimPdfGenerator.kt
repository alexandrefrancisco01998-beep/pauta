package com.ap.pautaa.main.ui.pauta

import android.net.Uri
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ap.pautaa.perfil.repositorio.ProfessorCaracteristicasEngine
import kotlinx.coroutines.CoroutineScope
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.round
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.MTData
import com.ap.pautaa.MTHelper
import com.ap.pautaa.Aluno
import com.ap.pautaa.ExameHelper
import com.ap.pautaa.R
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.repositorio.NotaRepository

/**
 * Gerador de PDF para Boletim de Inscrição de Exame (por aluno, formato A4).
 */
class BoletimPdfGenerator(
    private val activity: ComponentActivity,
    private val lifecycleScope: CoroutineScope,
    private val turmaId: Long,
    private val classeNumer: String,
    private val nomeEscola: String,
    private val alunoHelper: AlunoHelper,
    private val disciplinaHelper: DisciplinaHelper,
    private val mtHelper: MTHelper,
    private val notaRepository: NotaRepository,
    private val onLaunchBoletim: (String) -> Unit
) {

    data class TamanhoFontes(
        val tituloGrande: Float,
        val tituloMedio: Float,
        val textoNormal: Float,
        val titulo: Float,
        val nomeManuscrito: Float,
        val notaManuscrita: Float,
        val pequena: Float,
        val larguraNome: Float,
        val larguraPorDisciplina: Float,
        val logoSize: Float
    )

    data class FormatoPapel(
        val nome: String,
        val pageSize: Rectangle,
        val maxDisciplinas: Int,
        val margem: Float,
        val tamanhoFontes: TamanhoFontes
    )

    data class OpcoesFormato(
        val icone: Int,
        val titulo: String,
        val descricao: String,
        val formato: FormatoPapel
    )

    var alunoParaBoletim: Aluno? = null

    fun iniciar() {
        lifecycleScope.launch {
            try {
                val alunos = alunoHelper.getAlunosByTurma(turmaId)

                val candidatosElegiveis = alunos.filter { aluno ->
                    val motivo = aluno.motivoSaida.lowercase().trim()
                    val saiu = aluno.statusSaida == "saiu"
                    val ehDesistenteOuSaida = saiu || motivo.contains("desist") ||
                            motivo.contains("transfer") || motivo.contains("falec") ||
                            motivo.isNotEmpty()
                    !ehDesistenteOuSaida
                }.sortedBy { it.nome.trim() }

                if (candidatosElegiveis.isEmpty()) {
                    Toast.makeText(activity, activity.getString(R.string.nenhum_candidato_encontrado), Toast.LENGTH_SHORT).show()
                    return@launch
                }

                activity.mostrarDialogoCompose(cancelable = true) { fecharDialogo ->
                    CandidatosExamesDialogContent(
                        candidatos = candidatosElegiveis,
                        onSelecionarCandidato = { alunoSelecionado ->
                            fecharDialogo()
                            alunoParaBoletim = alunoSelecionado
                            val nomeArquivo = "Boletim_${alunoSelecionado.nome.replace(" ", "_")}_${System.currentTimeMillis()}.pdf"
                            onLaunchBoletim(nomeArquivo)
                        },
                        onCancelar = fecharDialogo
                    )
                }

            } catch (e: Exception) {
                Toast.makeText(activity, "Erro ao carregar alunos: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun gerarNoUri(uri: Uri) {
        val aluno = alunoParaBoletim ?: return

        lifecycleScope.launch {
            try {
                ProfessorCaracteristicasEngine.registarGeracaoDocumento(activity, tipoDocumento = "boletim")
                mtHelper.sincronizarMTTurma(
                    turmaId, notaRepository, alunoHelper, disciplinaHelper
                )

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

                val configBoletim = PautaSettingsPrefs.carregarConfiguracao(activity, classeNumer)
                val disciplinasComExameLista = SharedPdfHelpers.obterDisciplinasComExame(classeNumer)
                val disciplinasComExame = if (configBoletim.turmaTemExames || disciplinasComExameLista.isEmpty()) {
                    disciplinas.map { it.nome }
                } else {
                    disciplinasComExameLista
                }

                gerarBoletimComDados(uri, aluno, disciplinas, mapaMT, disciplinasComExame, exameHelper)

                Toast.makeText(activity, "Boletim de ${aluno.nome} gerado com sucesso!", Toast.LENGTH_LONG).show()

            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(activity, "Erro ao gerar boletim: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun gerarBoletimComDados(
        uri: Uri,
        aluno: Aluno,
        disciplinas: List<Disciplina>,
        mapaMT: Map<String, MTData>,
        disciplinasComExame: List<String>,
        exameHelper: ExameHelper
    ) {
        val document = Document(PageSize.A4)
        document.setMargins(50f, 50f, 40f, 40f)

        val outputStream = activity.contentResolver.openOutputStream(uri) ?: return

        val writer = PdfWriter.getInstance(document, outputStream)
        document.open()

        val fontNormal = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, BaseColor.BLACK)
        val fontBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, BaseColor.BLACK)
        val fontSmall = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, BaseColor.BLACK)
        val fontTableHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, BaseColor.BLACK)
        val fontTable = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, BaseColor.BLACK)

        try {
            val bitmap = android.graphics.BitmapFactory.decodeResource(activity.resources, R.drawable.emblema)
            val stream = ByteArrayOutputStream()
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
            val image = Image.getInstance(stream.toByteArray())
            image.scaleToFit(60f, 60f)
            image.alignment = Element.ALIGN_CENTER
            document.add(image)
        } catch (e: Exception) {
        }

        document.add(Chunk.NEWLINE)

        addCenteredParagraph(document, activity.getString(R.string.republica_de_mocambique), fontNormal, 1f)
        addCenteredParagraph(document, "Ministério de Educação e Desenvolvimento Humano", fontNormal, 1f)
        addCenteredParagraph(document, "Direcção Nacional do Ensino Básico", fontNormal, 1f)
        addCenteredParagraph(document, "Serviço Distrital de Educação, Juventude e Tecnologia de _________", fontNormal, 1f)

        document.add(Chunk.NEWLINE)

        addCenteredParagraph(document, "Boletim de Inscrição de Exame", fontBold, 8f)

        val alunoNomeCompleto = aluno.nome.uppercase()

        val p1 = Paragraph()
        p1.font = fontNormal
        p1.alignment = Element.ALIGN_JUSTIFIED
        p1.setLeading(14f)
        p1.add("$alunoNomeCompleto do sexo ____________ nascido (a) no dia _____ de ___________ ")
        p1.add("de _______ em ____________, Província de _____________, Distrito de ____________ filho (a) de ")
        p1.add("______________________ e de ______________________, residência em _________________ tendo ")
        p1.add("Frequentado a $classeNumer na $nomeEscola no ")
        p1.add("Presente ano, candidata-se a exame.")
        document.add(p1)

        document.add(Paragraph(" ", fontSmall))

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
        pDirector.spacingAfter = 8f
        document.add(pDirector)

        val pAssinaturaDir = Paragraph()
        pAssinaturaDir.font = fontNormal
        pAssinaturaDir.alignment = Element.ALIGN_RIGHT
        pAssinaturaDir.add("_________________________________")
        pAssinaturaDir.spacingAfter = 18f
        document.add(pAssinaturaDir)

        document.add(Paragraph(" ", fontSmall))

        addCenteredParagraph(document, "Termo de Exame", fontBold, 5f)

        val p2 = Paragraph()
        p2.font = fontNormal
        p2.alignment = Element.ALIGN_JUSTIFIED
        p2.setLeading(14f)
        p2.add("O indivíduo acima identificado, submeteu – se às provas de exame do Ensino Primário da $classeNumer na ")
        p2.add("$nomeEscola nos dias ______________________________ de 20____ e foi (a)____________")
        document.add(p2)

        document.add(Paragraph(" ", fontSmall))

        val table = PdfPTable(5)
        table.widthPercentage = 100f
        table.setWidths(floatArrayOf(3f, 2f, 2.5f, 2.5f, 1.5f))
        table.spacingBefore = 5f
        table.spacingAfter = 5f

        addHeaderCell(table, "DISCIPLINAS", fontTableHeader)
        addHeaderCell(table, "MÉDIA DO\nCICLO", fontTableHeader)
        addHeaderCell(table, "NOTA DO\nEXAME ESCRITO", fontTableHeader)
        addHeaderCell(table, "NOTA VOTADA\nEM CONSELHO", fontTableHeader)
        addHeaderCell(table, "OBSERV.", fontTableHeader)

        val mediasDisciplinasArredondadas = mutableListOf<Double>()
        var notaPortugues: Double? = null
        var notaMatematica: Double? = null

        disciplinas.forEach { disciplina ->
            val temExame = disciplinasComExame.any {
                disciplina.nome.contains(it, ignoreCase = true)
            }

            val chaveMT = "${aluno.id}_${disciplina.id}"
            val mtData = mapaMT[chaveMT]

            val frequenciaReal = if (temTodasNotasTrimestreBoletim(mtData)) {
                mtData?.mediaFinal?.toDouble()
            } else {
                null
            }

            val frequenciaArredondada = frequenciaReal?.let {
                round(it).toInt().toDouble()
            }

            if (temExame) {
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

                val notaFinalDisciplinaReal: Double? = when {
                    frequenciaArredondada == null -> null
                    frequenciaArredondada >= 10 && notaExame == null -> (2.0 * frequenciaArredondada) / 3.0
                    notaExame != null -> (2.0 * frequenciaArredondada + notaExame) / 3.0
                    else -> frequenciaArredondada
                }

                val notaFinalDisciplinaArredondada = notaFinalDisciplinaReal?.let {
                    round(it).toInt().toDouble()
                }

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

                addDisciplinaRow(
                    table,
                    disciplina.nome,
                    formatarNotaBoletim(frequenciaArredondada),
                    formatarNotaBoletim(notaExame),
                    "",
                    fontTable
                )
            } else {
                addDisciplinaRow(
                    table,
                    disciplina.nome,
                    formatarNotaBoletim(frequenciaArredondada),
                    "---",
                    "",
                    fontTable
                )

                if (frequenciaArredondada != null) {
                    mediasDisciplinasArredondadas.add(frequenciaArredondada)
                }
            }
        }

        document.add(table)

        val mediaGeralArredondada = if (mediasDisciplinasArredondadas.isNotEmpty()) {
            round(mediasDisciplinasArredondadas.average()).toInt().toDouble()
        } else {
            null
        }

        val pMedia = Paragraph()
        pMedia.font = fontNormal
        pMedia.add("Média global: ${formatarNotaBoletim(mediaGeralArredondada)} (${extensoPorExtensoBoletim(mediaGeralArredondada)}) Valores")
        pMedia.spacingBefore = 8f
        document.add(pMedia)

        val resultadoCompleto = when {
            mediaGeralArredondada == null -> "---"
            mediaGeralArredondada < 10 -> "Reprovado/a"
            notaPortugues != null && notaPortugues!! < 7 -> "Reprovado/a"
            notaMatematica != null && notaMatematica!! < 7 -> "Reprovado/a"
            else -> "Aprovado/a"
        }

        val pAprovacao = Paragraph()
        pAprovacao.font = fontBold
        pAprovacao.add("a) $resultadoCompleto")
        pAprovacao.spacingBefore = 5f
        document.add(pAprovacao)

        document.add(Paragraph(" ", fontSmall))

        val tableCertificadoJuri = PdfPTable(2)
        tableCertificadoJuri.widthPercentage = 100f
        tableCertificadoJuri.spacingBefore = 5f

        val cellEsquerda = PdfPCell()
        cellEsquerda.border = Rectangle.NO_BORDER
        val pCertificado = Paragraph()
        pCertificado.alignment = Element.ALIGN_LEFT
        pCertificado.add(Phrase("Certificado passado em\n", fontNormal))
        pCertificado.add(Phrase("\n_______/_______________/20_____", fontNormal))
        cellEsquerda.addElement(pCertificado)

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

        val pJuri2 = Paragraph()
        pJuri2.font = fontNormal
        pJuri2.alignment = Element.ALIGN_RIGHT
        pJuri2.add("\n\n_________________________________")
        pJuri2.spacingBefore = 5f
        document.add(pJuri2)

        document.close()
        outputStream.close()
    }

    private fun temTodasNotasTrimestreBoletim(mtData: MTData?): Boolean {
        if (mtData == null) return false
        return mtData.mt1 != null && mtData.mt1 != 0f &&
                mtData.mt2 != null && mtData.mt2 != 0f &&
                mtData.mt3 != null && mtData.mt3 != 0f
    }

    private fun formatarNotaBoletim(valor: Double?): String {
        return valor?.let {
            String.format(Locale.US, "%.0f", it)
        } ?: "---"
    }

    private fun extensoPorExtensoBoletim(valor: Double?): String {
        if (valor == null) return "---"

        val extensos = mapOf(
            0.0 to "zero", 1.0 to "um", 2.0 to "dois", 3.0 to "três", 4.0 to "quatro",
            5.0 to "cinco", 6.0 to "seis", 7.0 to "sete", 8.0 to "oito", 9.0 to "nove",
            10.0 to "dez", 11.0 to "onze", 12.0 to "doze", 13.0 to "treze", 14.0 to "catorze",
            15.0 to "quinze", 16.0 to "dezasseis", 17.0 to "dezassete", 18.0 to "dezoito",
            19.0 to "dezanove", 20.0 to "vinte"
        )

        return extensos[valor] ?: valor.toInt().toString()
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

    private fun addDisciplinaRow(
        table: PdfPTable,
        disciplina: String,
        mediaCiclo: String,
        notaExame: String,
        notaVotada: String,
        font: Font
    ) {
        val cell1 = PdfPCell(Phrase(disciplina, font))
        cell1.setPadding(3f); cell1.borderWidth = 1f; cell1.minimumHeight = 18f
        table.addCell(cell1)

        val cell2 = PdfPCell(Phrase(mediaCiclo, font))
        cell2.setPadding(3f); cell2.borderWidth = 1f; cell2.minimumHeight = 18f
        cell2.horizontalAlignment = Element.ALIGN_CENTER
        table.addCell(cell2)

        val cell3 = PdfPCell(Phrase(notaExame, font))
        cell3.setPadding(3f); cell3.borderWidth = 1f; cell3.minimumHeight = 18f
        cell3.horizontalAlignment = Element.ALIGN_CENTER
        table.addCell(cell3)

        val cell4 = PdfPCell(Phrase(notaVotada, font))
        cell4.setPadding(3f); cell4.borderWidth = 1f; cell4.minimumHeight = 18f
        cell4.horizontalAlignment = Element.ALIGN_CENTER
        table.addCell(cell4)

        val cell5 = PdfPCell(Phrase("", font))
        cell5.setPadding(3f); cell5.borderWidth = 1f; cell5.minimumHeight = 18f
        table.addCell(cell5)
    }

    fun mostrarModalFormatoPapel(callback: (FormatoPapel) -> Unit) {
        val formatoA4 = FormatoPapel(
            nome = "A4",
            pageSize = PageSize.A4.rotate(),
            maxDisciplinas = 4,
            margem = 15f,
            tamanhoFontes = TamanhoFontes(
                tituloGrande = 14f, tituloMedio = 10f, textoNormal = 8f,
                titulo = 8f, nomeManuscrito = 9f, notaManuscrita = 8f,
                pequena = 6f, larguraNome = 15f, larguraPorDisciplina = 3f, logoSize = 80f
            )
        )

        val formatoA3 = FormatoPapel(
            nome = "A3",
            pageSize = PageSize.A3.rotate(),
            maxDisciplinas = 8,
            margem = 25f,
            tamanhoFontes = TamanhoFontes(
                tituloGrande = 16f, tituloMedio = 12f, textoNormal = 10f,
                titulo = 10f, nomeManuscrito = 11f, notaManuscrita = 10f,
                pequena = 8f, larguraNome = 12f, larguraPorDisciplina = 2f, logoSize = 100f
            )
        )

        val formatoA2 = FormatoPapel(
            nome = "A2",
            pageSize = PageSize.A2.rotate(),
            maxDisciplinas = 12,
            margem = 35f,
            tamanhoFontes = TamanhoFontes(
                tituloGrande = 18f, tituloMedio = 14f, textoNormal = 12f,
                titulo = 12f, nomeManuscrito = 13f, notaManuscrita = 12f,
                pequena = 10f, larguraNome = 10f, larguraPorDisciplina = 1.8f, logoSize = 120f
            )
        )

        val opcoesFormatos = listOf(
            OpcoesFormato(R.drawable.ic_a4, "A4 - Compacto", "Formato menor, ideal para impressão doméstica (4 disciplinas)", formatoA4),
            OpcoesFormato(R.drawable.ic_a4, "A3 - Padrão", "Formato recomendado, boa visualização (8 disciplinas)", formatoA3),
            OpcoesFormato(R.drawable.ic_a4, "A2 - Expandido", "Formato grande, máximo de disciplinas (12 disciplinas)", formatoA2)
        )

        activity.mostrarDialogoCompose(cancelable = true) { fecharDialogo ->
            DialogoFormatoPapelContent(
                opcoes = opcoesFormatos,
                onFechar = fecharDialogo,
                onSelecionar = { formatoSelecionado ->
                    fecharDialogo()
                    callback(formatoSelecionado.formato)
                }
            )
        }
    }

    fun getFormatoPadraoA3(): FormatoPapel {
        return FormatoPapel(
            nome = "A3",
            pageSize = PageSize.A3.rotate(),
            maxDisciplinas = 8,
            margem = 25f,
            tamanhoFontes = TamanhoFontes(
                tituloGrande = 16f, tituloMedio = 12f, textoNormal = 10f,
                titulo = 10f, nomeManuscrito = 11f, notaManuscrita = 10f,
                pequena = 8f, larguraNome = 12f, larguraPorDisciplina = 2f, logoSize = 100f
            )
        )
    }
}

// ==================== CONTEÚDO COMPOSE DO SELETOR DE FORMATO ====================

@Composable
private fun DialogoFormatoPapelContent(
    opcoes: List<BoletimPdfGenerator.OpcoesFormato>,
    onFechar: () -> Unit,
    onSelecionar: (BoletimPdfGenerator.OpcoesFormato) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.escolha_o_formato_do_boletim), style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = onFechar) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.fechar))
            }
        }
        Spacer(Modifier.height(12.dp))

        opcoes.forEach { opcao ->
            val destaque = opcao.formato.nome == "A3"
            Card(
                onClick = { onSelecionar(opcao) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                border = BorderStroke(
                    width = if (destaque) 2.dp else 1.dp,
                    color = if (destaque) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Icon(
                        painter = painterResource(id = opcao.icone),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(opcao.titulo, style = MaterialTheme.typography.titleMedium)
                        Text(
                            opcao.descricao,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// ==================== CONTEÚDO COMPOSE DOS CANDIDATOS AOS EXAMES ====================

@Composable
private fun CandidatosExamesDialogContent(
    candidatos: List<Aluno>,
    onSelecionarCandidato: (Aluno) -> Unit,
    onCancelar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.candidatos_aos_exames),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.candidatos_elegiveis, candidatos.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onCancelar) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.onboarding_btn_fechar)
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        if (candidatos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.nenhum_candidato_encontrado),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(candidatos, key = { _, item -> item.id }) { index, candidato ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelecionarCandidato(candidato) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = candidato.nome,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val infoGen = if (candidato.genero.contains("F", ignoreCase = true)) "Feminino" else "Masculino"
                                val infoIdade = if (candidato.idade > 0) " • ${candidato.idade} anos" else ""
                                Text(
                                    text = "$infoGen$infoIdade",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
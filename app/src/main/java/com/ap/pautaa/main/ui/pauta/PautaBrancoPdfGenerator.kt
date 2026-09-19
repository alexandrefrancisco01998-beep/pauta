@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ap.pautaa.main.ui.pauta

import android.net.Uri
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ap.pautaa.R
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream

/**
 * Gerador de PDF para Pauta em Branco (Embraco).
 *
 * Expõe dois métodos de geração:
 *  - [gerarNoUri]    → escreve num Uri SAF (picker individual)
 *  - [gerarNoStream] → escreve num OutputStream (usado pelo ZIP da Activity)
 */
class PautaBrancoPdfGenerator(
    private val activity: ComponentActivity,
    private val nomeEscola: String,
    private val onLaunchBranco: (String) -> Unit
) {

    data class DadosPauta(
        val numAlunos: Int,
        val numDisciplinas: Int,
        val nomeTurmaCustom: String,
        val classe: String,
        val formato: String,
        val temExames: Boolean = false,
        val numDisciplinasComExame: Int = 0,
        val numDisciplinasSemExame: Int = 0
    )

    var dadosTemporarios: DadosPauta? = null

    fun mostrarDialogoEmbraco() {
        activity.mostrarDialogoCompose { fecharDialogo ->
            DialogoEmbracoContent(
                onContinuar = { formato, numAlunos, numDisciplinas, nomeTurmaCustom, classe ->
                    fecharDialogo()
                    perguntarSobreExames(formato, numAlunos, numDisciplinas, nomeTurmaCustom, classe)
                },
                onCancelar = fecharDialogo
            )
        }
    }

    private fun perguntarSobreExames(
        formato: String, numAlunos: Int, numDisciplinas: Int, nomeTurma: String, classe: String
    ) {
        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.configuracao_de_exames))
            .setMessage(activity.getString(R.string.esta_turma_possui_disciplinas_com_exames))
            .setPositiveButton(activity.getString(R.string.sim_tem_exames)) { _, _ ->
                mostrarDialogoExames(formato, numAlunos, numDisciplinas, nomeTurma, classe)
            }
            .setNegativeButton(activity.getString(R.string.nao_sem_exames)) { _, _ ->
                dadosTemporarios = DadosPauta(numAlunos, numDisciplinas, nomeTurma, classe, formato, false, 0, numDisciplinas)
                val fileName = "pauta_branco_${formato}${classe.replace(" ", "")}${nomeTurma.replace(" ", "")}${numAlunos}alunos${numDisciplinas}disc_${System.currentTimeMillis()}.pdf"
                onLaunchBranco(fileName)
            }
            .setCancelable(false)
            .show()
    }

    private fun mostrarDialogoExames(
        formato: String, numAlunos: Int, numDisciplinas: Int, nomeTurma: String, classe: String
    ) {
        activity.mostrarDialogoCompose { fecharDialogo ->
            DialogoExamesContent(
                numDisciplinas = numDisciplinas,
                onConfirmar = { comExame, semExame ->
                    fecharDialogo()
                    dadosTemporarios = DadosPauta(
                        numAlunos, numDisciplinas, nomeTurma, classe, formato,
                        true, comExame, semExame
                    )
                    val fileName = "pauta_branco_${formato}${classe.replace(" ", "")}${nomeTurma.replace(" ", "")}${numAlunos}alunos${numDisciplinas}disc_${System.currentTimeMillis()}.pdf"
                    onLaunchBranco(fileName)
                },
                onCancelar = fecharDialogo
            )
        }
    }

    //  Geração no Uri SAF
    fun gerarNoUri(uri: Uri) {
        val dados = dadosTemporarios ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val outputStream = activity.contentResolver.openOutputStream(uri)
                    ?: throw Exception(activity.getString(R.string.nao_foi_possivel_abrir_stream_saida))
                escreverPdf(outputStream, dados, fecharAoFinalizar = true)
                withContext(Dispatchers.Main) {
                    Toast.makeText(activity, activity.getString(R.string.pdf_gerado_com_sucesso_2), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(activity, activity.getString(R.string.erro_ao_gerar_pdf, e.message ?: ""), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun gerarNoStream(outputStream: OutputStream, dados: DadosPauta) {
        escreverPdf(outputStream, dados, fecharAoFinalizar = false)
    }

    private fun escreverPdf(
        outputStream: OutputStream,
        dados: DadosPauta,
        fecharAoFinalizar: Boolean
    ) {
        val tamanho = when (dados.formato) {
            "A1" -> PageSize.A1.rotate()
            "A2" -> PageSize.A2.rotate()
            "A3" -> PageSize.A3.rotate()
            "A5" -> PageSize.A5.rotate()
            else -> PageSize.A4.rotate()
        }

        val streamWrapper = if (fecharAoFinalizar) outputStream else object : java.io.FilterOutputStream(outputStream) {
            override fun close() { }
        }

        val document = Document(tamanho, 20f, 20f, 20f, 20f)
        val writer = PdfWriter.getInstance(document, streamWrapper)
        document.open()

        val fontes = criarFontes()
        adicionarCabecalho(document, dados, fontes)
        adicionarTabela(document, dados, fontes)
        adicionarRodape(document, dados, fontes, dados.temExames)

        document.close()
        writer.close()

        if (fecharAoFinalizar) {
            try { outputStream.close() } catch (_: Exception) {}
        }
    }

    private fun criarFontes(): Map<String, Font> {
        val corPreta = BaseColor.BLACK
        val corBranca = BaseColor.WHITE
        return mapOf(
            "tituloGrande" to Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, corPreta),
            "tituloMedio"  to Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, corPreta),
            "textoNormal"  to Font(Font.FontFamily.HELVETICA,  9f, Font.NORMAL, corPreta),
            "textoBranco"  to Font(Font.FontFamily.HELVETICA,  8f, Font.BOLD, corBranca),
            "textoMiudo"   to Font(Font.FontFamily.HELVETICA,  7f, Font.NORMAL, corPreta),
            "textoMiudoB"  to Font(Font.FontFamily.HELVETICA,  7f, Font.BOLD, corPreta)
        )
    }

    private fun adicionarTabela(document: Document, dados: DadosPauta, fontes: Map<String, Font>) {
        if (dados.temExames) adicionarTabelaComExames(document, dados, fontes)
        else adicionarTabelaSemExames(document, dados, fontes)
    }

    private fun adicionarTabelaSemExames(document: Document, dados: DadosPauta, fontes: Map<String, Font>) {
        val totalCols = 2 + dados.numDisciplinas * 4 + 2
        val table = PdfPTable(totalCols)
        table.widthPercentage = 100f

        val colWidths = FloatArray(totalCols)
        colWidths[0] = 1f
        colWidths[1] = 5f
        for (i in 2 until 2 + dados.numDisciplinas * 4) colWidths[i] = 1.2f
        colWidths[totalCols - 2] = 1.2f
        colWidths[totalCols - 1] = 2f
        table.setWidths(colWidths)

        val azulEscuro  = BaseColor(31, 56, 100)
        val azulMedio   = BaseColor(44, 78, 138)
        val verdeEscuro = BaseColor(55, 86, 35)

        val fontBranco = fontes["textoBranco"]!!
        val fontMiudo  = fontes["textoMiudo"]!!
        val fontMiudoB = fontes["textoMiudoB"]!!

        SharedPdfHelpers.addCellProfessionalComCor(table, "N°", fontBranco, 2, 1, Element.ALIGN_CENTER, azulEscuro)
        SharedPdfHelpers.addCellProfessionalComCor(table, activity.getString(R.string.nome_completo_upper), fontBranco, 2, 1, Element.ALIGN_LEFT, azulEscuro)
        for (i in 0 until dados.numDisciplinas) {
            SharedPdfHelpers.addCellProfessionalComCor(table, "D${i + 1}", fontBranco, 1, 4, Element.ALIGN_CENTER, azulEscuro)
        }
        SharedPdfHelpers.addCellProfessionalComCor(table, "MG", fontBranco, 2, 1, Element.ALIGN_CENTER, verdeEscuro)
        SharedPdfHelpers.addCellProfessionalComCor(table, activity.getString(R.string.resultado_upper), fontBranco, 2, 1, Element.ALIGN_CENTER, azulEscuro)

        repeat(dados.numDisciplinas) {
            listOf("1°T", "2°T", "3°T", "NF").forEach { t ->
                SharedPdfHelpers.addCellProfessionalComCor(table, t, fontMiudo, 1, 1, Element.ALIGN_CENTER, azulMedio)
            }
        }

        val cinzaClaro = BaseColor(220, 230, 241)
        for (r in 1..dados.numAlunos) {
            val bg = if (r % 2 == 0) cinzaClaro else BaseColor.WHITE
            addDataCell(table, "$r", fontMiudoB, bg, Element.ALIGN_CENTER)
            addDataCell(table, "", fontMiudo, bg, Element.ALIGN_LEFT)
            repeat(dados.numDisciplinas * 4) { addDataCell(table, "", fontMiudo, bg, Element.ALIGN_CENTER) }
            addDataCell(table, "", fontMiudo, BaseColor(226, 239, 218), Element.ALIGN_CENTER)
            addDataCell(table, "", fontMiudo, bg, Element.ALIGN_CENTER)
        }

        document.add(table)
    }

    private fun adicionarTabelaComExames(document: Document, dados: DadosPauta, fontes: Map<String, Font>) {
        val ce = dados.numDisciplinasComExame
        val se = dados.numDisciplinasSemExame
        val totalCols = 2 + ce * 4 + se + 3
        val table = PdfPTable(totalCols)
        table.widthPercentage = 100f

        val colWidths = FloatArray(totalCols)
        colWidths[0] = 1f
        colWidths[1] = 5f
        var col = 2
        repeat(ce) { repeat(4) { colWidths[col++] = 1.2f } }
        repeat(se) { colWidths[col++] = 0.9f }
        colWidths[col++] = 1.2f
        colWidths[col++] = 1.2f
        colWidths[col]   = 2f
        table.setWidths(colWidths)

        val azulEscuro  = BaseColor(31, 56, 100)
        val azulMedio   = BaseColor(44, 78, 138)
        val verdeEscuro = BaseColor(55, 86, 35)
        val amareloEsc  = BaseColor(127, 96, 0)

        val fontBranco = fontes["textoBranco"]!!
        val fontMiudo  = fontes["textoMiudo"]!!
        val fontMiudoB = fontes["textoMiudoB"]!!

        SharedPdfHelpers.addCellProfessionalComCor(table, "N°", fontBranco, 3, 1, Element.ALIGN_CENTER, azulEscuro)
        SharedPdfHelpers.addCellProfessionalComCor(table, activity.getString(R.string.nome_completo_upper), fontBranco, 3, 1, Element.ALIGN_LEFT, azulEscuro)
        repeat(ce) { i ->
            SharedPdfHelpers.addCellProfessionalComCor(table, "D${i + 1}", fontBranco, 1, 4, Element.ALIGN_CENTER, azulEscuro)
        }
        repeat(se) { j ->
            SharedPdfHelpers.addCellProfessionalComCor(table, "D${ce + j + 1}", fontBranco, 3, 1, Element.ALIGN_CENTER, azulEscuro)
        }
        SharedPdfHelpers.addCellProfessionalComCor(table, "COMP.", fontBranco, 3, 1, Element.ALIGN_CENTER, verdeEscuro)
        SharedPdfHelpers.addCellProfessionalComCor(table, "MG",    fontBranco, 3, 1, Element.ALIGN_CENTER, amareloEsc)
        SharedPdfHelpers.addCellProfessionalComCor(table, activity.getString(R.string.resultado_upper), fontBranco, 3, 1, Element.ALIGN_CENTER, azulEscuro)

        repeat(ce) {
            SharedPdfHelpers.addCellProfessionalComCor(table, "Freq",  fontMiudo, 2, 1, Element.ALIGN_CENTER, azulMedio)
            SharedPdfHelpers.addCellProfessionalComCor(table, "Exame", fontMiudo, 1, 2, Element.ALIGN_CENTER, azulMedio)
            SharedPdfHelpers.addCellProfessionalComCor(table, "M",     fontMiudo, 2, 1, Element.ALIGN_CENTER, azulMedio)
        }
        repeat(ce) {
            SharedPdfHelpers.addCellProfessionalComCor(table, "1ªCh", fontMiudo, 1, 1, Element.ALIGN_CENTER, azulMedio)
            SharedPdfHelpers.addCellProfessionalComCor(table, "2ªCh", fontMiudo, 1, 1, Element.ALIGN_CENTER, azulMedio)
        }

        val cinzaClaro   = BaseColor(220, 230, 241)
        val verdeClaroo  = BaseColor(226, 239, 218)
        val amareloClaro = BaseColor(255, 242, 204)

        for (r in 1..dados.numAlunos) {
            val bg = if (r % 2 == 0) cinzaClaro else BaseColor.WHITE
            addDataCell(table, "$r", fontMiudoB, bg, Element.ALIGN_CENTER)
            addDataCell(table, "", fontMiudo, bg, Element.ALIGN_LEFT)
            repeat(ce * 4) { addDataCell(table, "", fontMiudo, bg, Element.ALIGN_CENTER) }
            repeat(se)     { addDataCell(table, "", fontMiudo, bg, Element.ALIGN_CENTER) }
            addDataCell(table, "", fontMiudo, verdeClaroo, Element.ALIGN_CENTER)
            addDataCell(table, "", fontMiudo, amareloClaro, Element.ALIGN_CENTER)
            addDataCell(table, "", fontMiudo, bg, Element.ALIGN_CENTER)
        }

        document.add(table)
    }

    private fun adicionarCabecalho(document: Document, dados: DadosPauta, fontes: Map<String, Font>) {
        val corPreta = BaseColor.BLACK

        val layoutTable = PdfPTable(3)
        layoutTable.widthPercentage = 100f
        layoutTable.setWidths(floatArrayOf(1f, 3f, 1f))

        val esquerdaCell = PdfPCell().apply {
            border = Rectangle.NO_BORDER
            paddingRight = 15f
            verticalAlignment = Element.ALIGN_MIDDLE
            horizontalAlignment = Element.ALIGN_CENTER
        }

        val cabecalhoCell = PdfPCell().apply {
            border = Rectangle.NO_BORDER
            verticalAlignment = Element.ALIGN_MIDDLE
            horizontalAlignment = Element.ALIGN_CENTER
        }

        try {
            val logo = SharedPdfHelpers.drawableToImage(activity, R.drawable.emblema)
            if (logo != null) {
                logo.scaleToFit(80f, 80f)
                logo.alignment = Element.ALIGN_CENTER
                cabecalhoCell.addElement(logo)
            }
        } catch (e: Exception) {
            cabecalhoCell.addElement(Paragraph(activity.getString(R.string.emblema_de_mocambique)).apply {
                alignment = Element.ALIGN_CENTER
                spacingAfter = 10f
            })
        }

        listOf(
            activity.getString(R.string.republica_de_mocambique) to fontes["tituloGrande"]!!,
            activity.getString(R.string.ministerio_da_educacao_e_cultura) to fontes["tituloMedio"]!!,
            nomeEscola.uppercase() to fontes["textoNormal"]!!,
            activity.getString(R.string.pauta_de_avaliacao_classe_turma, dados.classe.uppercase(), dados.nomeTurmaCustom.uppercase()) to fontes["tituloMedio"]!!
        ).forEach { (text, font) ->
            cabecalhoCell.addElement(Paragraph(text, font).apply {
                alignment = Element.ALIGN_CENTER
                spacingAfter = 5f
            })
        }

        val homologacaoCell = PdfPCell().apply {
            border = Rectangle.NO_BORDER
            paddingLeft = 15f
            verticalAlignment = Element.ALIGN_MIDDLE
            horizontalAlignment = Element.ALIGN_CENTER
            minimumHeight = 180f
        }

        val homologacaoTable = PdfPTable(1).apply { widthPercentage = 100f }
        val innerCell = PdfPCell().apply {
            backgroundColor = BaseColor(248, 249, 250)
            borderColor = BaseColor(200, 200, 200)
            borderWidth = 2f
            setPadding(15f)
            minimumHeight = 140f
            verticalAlignment = Element.ALIGN_MIDDLE
            horizontalAlignment = Element.ALIGN_CENTER
        }

        val anoAtual = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        innerCell.addElement(Paragraph(activity.getString(R.string.homologacao_do_diretor),
            Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD, corPreta)).apply {
            alignment = Element.ALIGN_CENTER
            spacingAfter = 12f
        })
        innerCell.addElement(Paragraph(activity.getString(R.string.chamada_1_data, anoAtual),
            Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL, corPreta)).apply {
            alignment = Element.ALIGN_LEFT
            spacingAfter = 10f
        })
        innerCell.addElement(Paragraph(activity.getString(R.string.chamada_2_data, anoAtual),
            Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL, corPreta)).apply {
            alignment = Element.ALIGN_LEFT
            spacingAfter = 15f
        })
        innerCell.addElement(Paragraph(activity.getString(R.string.assinatura_e_carimbo),
            Font(Font.FontFamily.HELVETICA, 9f, Font.ITALIC, corPreta)).apply {
            alignment = Element.ALIGN_CENTER
        })

        homologacaoTable.addCell(innerCell)
        homologacaoCell.addElement(homologacaoTable)

        layoutTable.addCell(esquerdaCell)
        layoutTable.addCell(cabecalhoCell)
        layoutTable.addCell(homologacaoCell)

        document.add(layoutTable)
        document.add(Chunk.NEWLINE)
    }

    private fun adicionarRodape(document: Document, dados: DadosPauta, fontes: Map<String, Font>, comExames: Boolean) {
        document.add(Chunk.NEWLINE)
        document.add(Chunk.NEWLINE)
        document.add(Chunk.NEWLINE)

        val tabelaAssinatura = PdfPTable(1).apply { widthPercentage = 100f }
        val paragrafo = Paragraph().apply { alignment = Element.ALIGN_RIGHT }

        paragrafo.add(Paragraph(activity.getString(R.string.o_director_adjunto_pedagogico),
            Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD)))
        paragrafo.add(Chunk.NEWLINE)
        paragrafo.add(Chunk.NEWLINE)
        paragrafo.add(Paragraph(" _____________________________________", Font(Font.FontFamily.HELVETICA, 10f)))
        paragrafo.add(Chunk.NEWLINE)
        paragrafo.add(Chunk.NEWLINE)
        paragrafo.add(Paragraph(" _____________________________________", Font(Font.FontFamily.HELVETICA, 10f)))

        tabelaAssinatura.addCell(PdfPCell(paragrafo).apply {
            border = Rectangle.NO_BORDER
            horizontalAlignment = Element.ALIGN_RIGHT
        })
        document.add(tabelaAssinatura)
    }

    private fun addDataCell(
        table: PdfPTable, content: String, font: Font,
        bg: BaseColor, alignment: Int
    ) {
        val cell = PdfPCell(Phrase(content, font)).apply {
            backgroundColor = bg
            horizontalAlignment = alignment
            verticalAlignment = Element.ALIGN_MIDDLE
            minimumHeight = 18f
            setPadding(2f)
        }
        table.addCell(cell)
    }
}

// ==================== CONTEÚDO COMPOSE DOS DIÁLOGOS ====================

private val FORMATOS_PAUTA_BRANCO = listOf("A1", "A2", "A3", "A4", "A5")
private val LIMITES_ALUNOS = mapOf("A1" to 500, "A2" to 250, "A3" to 150, "A4" to 50, "A5" to 25)
private val LIMITES_DISCIPLINAS = mapOf("A1" to 20, "A2" to 15, "A3" to 12, "A4" to 10, "A5" to 8)

@Composable
private fun DialogoEmbracoContent(
    onContinuar: (formato: String, numAlunos: Int, numDisciplinas: Int, nomeTurma: String, classe: String) -> Unit,
    onCancelar: () -> Unit
) {
    var formatoSelecionado by remember { mutableStateOf(FORMATOS_PAUTA_BRANCO[2]) }
    var menuFormatoAberto by remember { mutableStateOf(false) }
    var numAlunosTexto by remember { mutableStateOf("") }
    var numDisciplinasTexto by remember { mutableStateOf("") }
    var nomeTurmaTexto by remember { mutableStateOf("") }
    var classeTexto by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }

    Column(Modifier.padding(24.dp)) {
        Text(stringResource(R.string.pauta_em_branco), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))

        ExposedDropdownMenuBox(
            expanded = menuFormatoAberto,
            onExpandedChange = { menuFormatoAberto = it }
        ) {
            OutlinedTextField(
                value = formatoSelecionado,
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.formato)) },
                trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor()
            )
            ExposedDropdownMenu(
                expanded = menuFormatoAberto,
                onDismissRequest = { menuFormatoAberto = false }
            ) {
                FORMATOS_PAUTA_BRANCO.forEach { fmt ->
                    DropdownMenuItem(
                        text = { Text(fmt) },
                        onClick = { formatoSelecionado = fmt; menuFormatoAberto = false }
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(
                R.string.formato_limites,
                formatoSelecionado,
                LIMITES_ALUNOS[formatoSelecionado] ?: 50,
                LIMITES_DISCIPLINAS[formatoSelecionado] ?: 10
            ),
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = numAlunosTexto,
            onValueChange = { numAlunosTexto = it; erro = null },
            label = { Text(stringResource(R.string.numero_de_alunos)) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = numDisciplinasTexto,
            onValueChange = { numDisciplinasTexto = it; erro = null },
            label = { Text(stringResource(R.string.numero_de_disciplinas)) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = nomeTurmaTexto,
            onValueChange = { nomeTurmaTexto = it },
            label = { Text(stringResource(R.string.nome_da_turma_opcional)) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = classeTexto,
            onValueChange = { classeTexto = it },
            label = { Text(stringResource(R.string.classe_opcional)) },
            modifier = Modifier.fillMaxWidth()
        )

        erro?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onCancelar) { Text(stringResource(R.string.cancelar)) }
            Spacer(Modifier.width(8.dp))
            val errNumValidos = stringResource(R.string.por_favor_insira_numeros_validos)
            val errMaxAlunos = stringResource(R.string.maximo_de_alunos_para_formato, LIMITES_ALUNOS[formatoSelecionado] ?: 50, formatoSelecionado)
            val errMaxDisc = stringResource(R.string.maximo_de_disciplinas_para_formato, LIMITES_DISCIPLINAS[formatoSelecionado] ?: 10, formatoSelecionado)
            Button(onClick = {
                val numAlunos = numAlunosTexto.toIntOrNull() ?: 0
                val numDisciplinas = numDisciplinasTexto.toIntOrNull() ?: 0
                val maxAlunos = LIMITES_ALUNOS[formatoSelecionado] ?: 50
                val maxDisciplinas = LIMITES_DISCIPLINAS[formatoSelecionado] ?: 10

                if (numAlunos <= 0 || numDisciplinas <= 0) {
                    erro = errNumValidos
                    return@Button
                }
                if (numAlunos > maxAlunos) {
                    erro = errMaxAlunos
                    return@Button
                }
                if (numDisciplinas > maxDisciplinas) {
                    erro = errMaxDisc
                    return@Button
                }

                onContinuar(
                    formatoSelecionado,
                    numAlunos,
                    numDisciplinas,
                    nomeTurmaTexto.ifEmpty { "TURMA" },
                    classeTexto.ifEmpty { "1ª CLASSE" }
                )
            }) { Text(stringResource(R.string.continuar)) }
        }
    }
}

@Composable
private fun DialogoExamesContent(
    numDisciplinas: Int,
    onConfirmar: (comExame: Int, semExame: Int) -> Unit,
    onCancelar: () -> Unit
) {
    var comExameTexto by remember { mutableStateOf("") }
    var semExameTexto by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }

    Column(Modifier.padding(24.dp)) {
        Text(stringResource(R.string.configuracao_de_disciplinas_com_exames), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.total_de_disciplinas, numDisciplinas))

        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = comExameTexto,
            onValueChange = { comExameTexto = it; erro = null },
            label = { Text(stringResource(R.string.quantas_disciplinas_tem_exames)) },
            placeholder = { Text(stringResource(R.string.ex_4)) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = semExameTexto,
            onValueChange = { semExameTexto = it; erro = null },
            label = { Text(stringResource(R.string.quantas_disciplinas_nao_tem_exames)) },
            placeholder = { Text(stringResource(R.string.ex_6)) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        erro?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onCancelar) { Text(stringResource(R.string.cancelar)) }
            Spacer(Modifier.width(8.dp))
            val errSoma = stringResource(R.string.a_soma_deve_ser_igual_a_disciplinas, numDisciplinas)
            Button(onClick = {
                val comExame = comExameTexto.toIntOrNull() ?: 0
                val semExame = semExameTexto.toIntOrNull() ?: 0
                if (comExame + semExame != numDisciplinas) {
                    erro = errSoma
                    return@Button
                }
                onConfirmar(comExame, semExame)
            }) { Text(stringResource(R.string.confirmar)) }
        }
    }
}
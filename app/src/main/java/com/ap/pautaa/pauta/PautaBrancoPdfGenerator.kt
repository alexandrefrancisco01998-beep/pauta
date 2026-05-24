package com.ap.pautaa.pauta

import android.net.Uri
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.ap.pautaa.R
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream

import com.itextpdf.text.factories.GreekAlphabetFactory.getString
/**
 * Gerador de PDF para Pauta em Branco (Embraco).
 *
 * Expõe dois métodos de geração:
 *  - [gerarNoUri]    → escreve num Uri SAF (picker individual)
 *  - [gerarNoStream] → escreve num OutputStream (usado pelo ZIP da Activity)
 */
class PautaBrancoPdfGenerator(
    private val activity: AppCompatActivity,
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
        val builder = AlertDialog.Builder(activity)
        val dialogView = activity.layoutInflater.inflate(R.layout.dialog_pauta_branco, null)

        val spinnerFormato    = dialogView.findViewById<Spinner>(R.id.spinnerFormato)
        val etNumAlunos       = dialogView.findViewById<EditText>(R.id.etNumAlunos)
        val etNumDisciplinas  = dialogView.findViewById<EditText>(R.id.etNumDisciplinas)
        val etNomeTurma       = dialogView.findViewById<EditText>(R.id.etNomeTurma)
        val etClasse          = dialogView.findViewById<EditText>(R.id.etClasse)
        val tvLimites         = dialogView.findViewById<TextView>(R.id.tvLimites)

        val formatos = arrayOf("A1", "A2", "A3", "A4", "A5")
        val adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_item, formatos)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerFormato.adapter = adapter

        val limitesAlunos      = mapOf("A1" to 500, "A2" to 250, "A3" to 150, "A4" to 50, "A5" to 25)
        val limitesDisciplinas = mapOf("A1" to 20,  "A2" to 15,  "A3" to 12,  "A4" to 10, "A5" to 8)

        spinnerFormato.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val fmt = formatos[position]
                tvLimites.text = "Formato $fmt:\nMáx. ${limitesAlunos[fmt]} alunos | Máx. ${limitesDisciplinas[fmt]} disciplinas"
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        spinnerFormato.setSelection(2)

        builder.setView(dialogView)
            .setPositiveButton("Continuar") { _, _ ->
                val formatoSelecionado = spinnerFormato.selectedItem.toString()
                val numAlunos         = etNumAlunos.text.toString().toIntOrNull() ?: 0
                val numDisciplinas    = etNumDisciplinas.text.toString().toIntOrNull() ?: 0
                val nomeTurmaCustom   = etNomeTurma.text.toString().ifEmpty { "TURMA" }
                val classe            = etClasse.text.toString().ifEmpty { "1ª CLASSE" }

                val maxAlunos      = limitesAlunos[formatoSelecionado] ?: 50
                val maxDisciplinas = limitesDisciplinas[formatoSelecionado] ?: 10

                if (numAlunos <= 0 || numDisciplinas <= 0) {
                    Toast.makeText(activity, getString(R.string.por_favor_insira_numeros_validos), Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (numAlunos > maxAlunos) {
                    Toast.makeText(activity, "Máximo de $maxAlunos alunos para formato $formatoSelecionado", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                if (numDisciplinas > maxDisciplinas) {
                    Toast.makeText(activity, "Máximo de $maxDisciplinas disciplinas para formato $formatoSelecionado", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }

                perguntarSobreExames(formatoSelecionado, numAlunos, numDisciplinas, nomeTurmaCustom, classe)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun perguntarSobreExames(
        formato: String, numAlunos: Int, numDisciplinas: Int, nomeTurma: String, classe: String
    ) {
        AlertDialog.Builder(activity)
            .setTitle(getString(R.string.configuracao_de_exames))
            .setMessage(getString(R.string.esta_turma_possui_disciplinas_com_exames))
            .setPositiveButton(getString(R.string.sim_tem_exames)) { _, _ ->
                mostrarDialogoExames(formato, numAlunos, numDisciplinas, nomeTurma, classe)
            }
            .setNegativeButton(getString(R.string.nao_sem_exames)) { _, _ ->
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
        val layout = android.widget.LinearLayout(activity).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(40, 20, 40, 20)
        }

        layout.addView(TextView(activity).apply {
            text = "Configuração de Disciplinas com Exames"
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 20)
        })

        layout.addView(TextView(activity).apply {
            text = "Total de disciplinas: $numDisciplinas"
            textSize = 14f
            setPadding(0, 0, 0, 20)
        })

        layout.addView(TextView(activity).apply {
            text = "Quantas disciplinas TÊM exames?"
            textSize = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 8)
        })

        val etComExame = EditText(activity).apply {
            hint = "Ex: 4"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setPadding(20, 20, 20, 20)
            setBackgroundResource(R.drawable.rounded_white_bg)
        }
        layout.addView(etComExame)

        layout.addView(android.view.View(activity).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 20
            )
        })

        layout.addView(TextView(activity).apply {
            text = "Quantas disciplinas NÃO têm exames?"
            textSize = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 8)
        })

        val etSemExame = EditText(activity).apply {
            hint = "Ex: 6"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setPadding(20, 20, 20, 20)
            setBackgroundResource(R.drawable.rounded_white_bg)
        }
        layout.addView(etSemExame)

        AlertDialog.Builder(activity)
            .setTitle(getString(R.string.configuracao_de_exames))
            .setView(layout)
            .setPositiveButton("Confirmar") { _, _ ->
                val comExame = etComExame.text.toString().toIntOrNull() ?: 0
                val semExame = etSemExame.text.toString().toIntOrNull() ?: 0

                if (comExame + semExame != numDisciplinas) {
                    Toast.makeText(
                        activity,
                        "A soma deve ser igual a $numDisciplinas disciplinas",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setPositiveButton
                }

                dadosTemporarios = DadosPauta(
                    numAlunos, numDisciplinas, nomeTurma, classe, formato,
                    true, comExame, semExame
                )
                val fileName = "pauta_branco_${formato}${classe.replace(" ", "")}${nomeTurma.replace(" ", "")}${numAlunos}alunos${numDisciplinas}disc_${System.currentTimeMillis()}.pdf"
                onLaunchBranco(fileName)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    //  Geração no Uri SAF (picker individual — mantido para compatibilidade) 
    fun gerarNoUri(uri: Uri) {
        val dados = dadosTemporarios ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val outputStream = activity.contentResolver.openOutputStream(uri)
                    ?: throw Exception("Não foi possível abrir o stream de saída")
                escreverPdf(outputStream, dados, fecharAoFinalizar = true)
                withContext(Dispatchers.Main) {
                    Toast.makeText(activity, getString(R.string.pdf_gerado_com_sucesso_2), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(activity, "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    /**
     * Escreve o PDF directamente num [OutputStream] sem abrir picker.
     * Usado pelo ZIP da [Pautas] Activity — NÃO fecha o stream (o ZipOutputStream
     * gere o fecho de cada entrada).
     */
    fun gerarNoStream(outputStream: OutputStream, dados: DadosPauta) {
        escreverPdf(outputStream, dados, fecharAoFinalizar = false)
    }

    //  Núcleo de geração iText 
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

        // Wrapper que impede o iText de fechar o stream externo (ex: ZipOutputStream)
        val streamWrapper = if (fecharAoFinalizar) outputStream else object : java.io.FilterOutputStream(outputStream) {
            override fun close() { /* não fechar — o caller gere o fecho */ }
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

    //  Fontes 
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

    //  Tabela principal 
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
        SharedPdfHelpers.addCellProfessionalComCor(table, "NOME COMPLETO", fontBranco, 2, 1, Element.ALIGN_LEFT, azulEscuro)
        for (i in 0 until dados.numDisciplinas) {
            SharedPdfHelpers.addCellProfessionalComCor(table, "D${i + 1}", fontBranco, 1, 4, Element.ALIGN_CENTER, azulEscuro)
        }
        SharedPdfHelpers.addCellProfessionalComCor(table, "MG", fontBranco, 2, 1, Element.ALIGN_CENTER, verdeEscuro)
        SharedPdfHelpers.addCellProfessionalComCor(table, "RESULTADO", fontBranco, 2, 1, Element.ALIGN_CENTER, azulEscuro)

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
        SharedPdfHelpers.addCellProfessionalComCor(table, "NOME COMPLETO", fontBranco, 3, 1, Element.ALIGN_LEFT, azulEscuro)
        repeat(ce) { i ->
            SharedPdfHelpers.addCellProfessionalComCor(table, "D${i + 1}", fontBranco, 1, 4, Element.ALIGN_CENTER, azulEscuro)
        }
        repeat(se) { j ->
            SharedPdfHelpers.addCellProfessionalComCor(table, "D${ce + j + 1}", fontBranco, 3, 1, Element.ALIGN_CENTER, azulEscuro)
        }
        SharedPdfHelpers.addCellProfessionalComCor(table, "COMP.", fontBranco, 3, 1, Element.ALIGN_CENTER, verdeEscuro)
        SharedPdfHelpers.addCellProfessionalComCor(table, "MG",    fontBranco, 3, 1, Element.ALIGN_CENTER, amareloEsc)
        SharedPdfHelpers.addCellProfessionalComCor(table, "RESULTADO", fontBranco, 3, 1, Element.ALIGN_CENTER, azulEscuro)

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

    //  Cabeçalho 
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
            cabecalhoCell.addElement(Paragraph("EMBLEMA DE MOÇAMBIQUE").apply {
                alignment = Element.ALIGN_CENTER
                spacingAfter = 10f
            })
        }

        listOf(
            "REPÚBLICA DE MOÇAMBIQUE"                                                  to fontes["tituloGrande"]!!,
            "MINISTÉRIO DA EDUCAÇÃO E CULTURA"                                         to fontes["tituloMedio"]!!,
            nomeEscola.uppercase()                                                     to fontes["textoNormal"]!!,
            "PAUTA DE AVALIAÇÃO — ${dados.classe.uppercase()}, TURMA ${dados.nomeTurmaCustom.uppercase()}" to fontes["tituloMedio"]!!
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
        innerCell.addElement(Paragraph("HOMOLOGAÇÃO DO DIRETOR",
            Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD, corPreta)).apply {
            alignment = Element.ALIGN_CENTER
            spacingAfter = 12f
        })
        innerCell.addElement(Paragraph("1ª CHAMADA: _____________ Data: ___/___/$anoAtual",
            Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL, corPreta)).apply {
            alignment = Element.ALIGN_LEFT
            spacingAfter = 10f
        })
        innerCell.addElement(Paragraph("2ª CHAMADA: _____________ Data: ___/___/$anoAtual",
            Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL, corPreta)).apply {
            alignment = Element.ALIGN_LEFT
            spacingAfter = 15f
        })
        innerCell.addElement(Paragraph("Assinatura e Carimbo",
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

    //  Rodapé 
    private fun adicionarRodape(document: Document, dados: DadosPauta, fontes: Map<String, Font>, comExames: Boolean) {
        document.add(Chunk.NEWLINE)
        document.add(Chunk.NEWLINE)
        document.add(Chunk.NEWLINE)

        val tabelaAssinatura = PdfPTable(1).apply { widthPercentage = 100f }
        val paragrafo = Paragraph().apply { alignment = Element.ALIGN_RIGHT }

        paragrafo.add(Paragraph("O DIRECTOR ADJUNTO PEDAGÓGICO",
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

    //  Helper de célula de dados 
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
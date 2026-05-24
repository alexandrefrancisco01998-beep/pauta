
package com.ap.pautaa.alunos

import com.ap.pautaa.configuracoes.BaseFragment
import android.app.ProgressDialog

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.R
import com.google.android.material.appbar.MaterialToolbar
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import com.itextpdf.text.pdf.draw.LineSeparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class EstatisticasFragment : BaseFragment() {

    // UI
    private lateinit var tableLayout: TableLayout
    private lateinit var tvTotalHomens: TextView
    private lateinit var tvTotalMulheres: TextView
    private lateinit var toolbartotal: MaterialToolbar
    private lateinit var btnGerarPDF: ImageView

    // Dados recebidos via arguments
    private var totalHomens: Int = 0
    private var totalMulheres: Int = 0
    private var totalAlunos: Int = 0
    private var disciplinaId: Long = 0
    private var idadesBundle: Bundle? = null
    private var idadesGeneroBundle: Bundle? = null

    private lateinit var createDocumentLauncher: ActivityResultLauncher<String>

    companion object {
        fun newInstance(
            totalHomens: Int,
            totalMulheres: Int,
            totalAlunos: Int,
            disciplinaId: Long,
            idadesBundle: Bundle,
            idadesGeneroBundle: Bundle
        ): EstatisticasFragment {
            return EstatisticasFragment().apply {
                arguments = Bundle().apply {
                    putInt("TOTAL_HOMENS", totalHomens)
                    putInt("TOTAL_MULHERES", totalMulheres)
                    putInt("TOTAL_ALUNOS", totalAlunos)
                    putLong("DISCIPLINA_ID", disciplinaId)
                    putBundle("IDADES_BUNDLE", idadesBundle)
                    putBundle("IDADES_GENERO_BUNDLE", idadesGeneroBundle)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        arguments?.let {
            totalHomens        = it.getInt("TOTAL_HOMENS", 0)
            totalMulheres      = it.getInt("TOTAL_MULHERES", 0)
            totalAlunos        = it.getInt("TOTAL_ALUNOS", 0)
            disciplinaId       = it.getLong("DISCIPLINA_ID", 0)
            idadesBundle       = it.getBundle("IDADES_BUNDLE")
            idadesGeneroBundle = it.getBundle("IDADES_GENERO_BUNDLE")
        }

        // SAF launcher substituindo startActivityForResult
        createDocumentLauncher = registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/pdf")
        ) { uri ->
            uri?.let { criarPDFNoUri(it) }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_estatisticas, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initializeViews(view)
        preencherDados()
        setupBotoes()
        aplicarTema()
    }

    //  API pública chamada pela Activity quando os dados mudam 

    fun atualizarDados(
        totalHomens: Int,
        totalMulheres: Int,
        totalAlunos: Int,
        idades: Map<Int, Int>
    ) {
        this.totalHomens   = totalHomens
        this.totalMulheres = totalMulheres
        this.totalAlunos   = totalAlunos

        // Reconstruir bundles a partir do map recebido
        idadesBundle = Bundle().also { b ->
            idades.forEach { (idade, count) -> b.putInt(idade.toString(), count) }
        }
        idadesGeneroBundle = Bundle() // sem detalhe H/M neste caminho — expande se necessário

        if (isAdded) {
            preencherDados()
        }
    }

    //  Init 

    private fun initializeViews(view: View) {
        tableLayout      = view.findViewById(R.id.idade_table)
        btnGerarPDF      = view.findViewById(R.id.btn_exportar_pdf)
    }

    private fun preencherDados() {
        toolbartotal.title  = "Alunos Matriculados: $totalAlunos"
        tvTotalHomens.text  = "$totalHomens"
        tvTotalMulheres.text = "$totalMulheres"

        tableLayout.removeAllViews()

        if (idadesBundle != null && idadesGeneroBundle != null) {
            preencherTabelaIdades(tableLayout, idadesBundle!!, idadesGeneroBundle!!)
        }
    }

    private fun setupBotoes() {
        btnGerarPDF.setOnClickListener { gerarPDF() }
    }

    //  Tabela de idades 

    private fun preencherTabelaIdades(
        tableLayout: TableLayout,
        idadesBundle: Bundle,
        idadesGeneroBundle: Bundle
    ) {
        tableLayout.setStretchAllColumns(true)
        tableLayout.setPadding(1, 1, 1, 1)
        tableLayout.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_surface))

        val idadesComAlunos = mutableListOf<Int>()
        for (i in 5..60) {
            if (idadesBundle.getInt(i.toString(), 0) > 0) idadesComAlunos.add(i)
        }
        idadesComAlunos.sort()
        if (idadesComAlunos.isEmpty()) return

        val categorias = agrupamentoIdades(idadesComAlunos)

        criarCabecalhoPrincipal(tableLayout, categorias)
        criarCabecalhoHM(tableLayout, categorias)

        // Linha de dados
        val dadosRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT)
        }

        val classeCell = TextView(requireContext()).apply {
            text = "ALUNOS"
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            setPadding(16, 16, 16, 16)
            gravity = Gravity.CENTER
            background = createCellBackground(R.color.color_surface)
        }
        dadosRow.addView(classeCell)

        for (categoria in categorias) {
            adicionarCelulaDados(dadosRow, idadesGeneroBundle.getInt("${categoria}_H", 0).toString(), R.color.color_primary_dark)
            adicionarCelulaDados(dadosRow, idadesGeneroBundle.getInt("${categoria}_M", 0).toString(), R.color.color_error)
        }
        tableLayout.addView(dadosRow)

        // Linha de totais por categoria
        val totaisRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT)
        }

        val totalCell = TextView(requireContext()).apply {
            text = "TOTAL"
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            setPadding(16, 16, 16, 16)
            gravity = Gravity.CENTER
            background = createCellBackground(R.color.color_text_secondary)
            setTypeface(null, Typeface.BOLD)
        }
        totaisRow.addView(totalCell)

        for (categoria in categorias) {
            val totalH = idadesGeneroBundle.getInt("${categoria}_H", 0)
            val totalM = idadesGeneroBundle.getInt("${categoria}_M", 0)

            val totalCategoriaCell = TextView(requireContext()).apply {
                text = (totalH + totalM).toString()
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
                setPadding(16, 16, 16, 16)
                gravity = Gravity.CENTER
                background = createCellBackground(R.color.color_text_secondary)
                setTypeface(null, Typeface.BOLD)
                layoutParams = TableRow.LayoutParams(
                    TableRow.LayoutParams.WRAP_CONTENT,
                    TableRow.LayoutParams.WRAP_CONTENT
                ).apply { span = 2 }
            }
            totaisRow.addView(totalCategoriaCell)
        }
        tableLayout.addView(totaisRow)

        // Linha de total geral
        val totalGeralRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT)
        }

        val totalGeralCell = TextView(requireContext()).apply {
            text = "TOTAL GERAL"
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            setPadding(16, 16, 16, 16)
            gravity = Gravity.CENTER
            background = createCellBackground(R.color.color_text_secondary)
            setTypeface(null, Typeface.BOLD)
        }
        totalGeralRow.addView(totalGeralCell)

        val totalGeralValorCell = TextView(requireContext()).apply {
            text = totalAlunos.toString()
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            setPadding(16, 16, 16, 16)
            gravity = Gravity.CENTER
            background = createCellBackground(R.color.color_text_secondary)
            setTypeface(null, Typeface.BOLD)
            layoutParams = TableRow.LayoutParams(
                TableRow.LayoutParams.WRAP_CONTENT,
                TableRow.LayoutParams.WRAP_CONTENT
            ).apply { span = categorias.size * 2 }
        }
        totalGeralRow.addView(totalGeralValorCell)
        tableLayout.addView(totalGeralRow)
    }

    //  Helpers de UI 

    private fun createCellBackground(colorResId: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(ContextCompat.getColor(requireContext(), colorResId))
            setStroke(1, ContextCompat.getColor(requireContext(), R.color.color_surface))
        }
    }

    private fun createHeaderCellBackground(): GradientDrawable {
        return GradientDrawable().apply {
            setColor(ContextCompat.getColor(requireContext(), R.color.color_text_secondary))
            setStroke(1, ContextCompat.getColor(requireContext(), R.color.color_text_secondary))
        }
    }

    private fun cabeca(): GradientDrawable {
        return GradientDrawable().apply {
            setColor(ContextCompat.getColor(requireContext(), R.color.color_text_secondary))
            setStroke(1, ContextCompat.getColor(requireContext(), R.color.color_text_secondary))
        }
    }

    private fun agrupamentoIdades(idades: List<Int>): List<Int> = idades

    private fun criarCabecalhoPrincipal(tableLayout: TableLayout, categorias: List<Int>) {
        val headerRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT)
        }

        headerRow.addView(TextView(requireContext()).apply {
            text = " "
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            setPadding(16, 16, 16, 16)
            gravity = Gravity.CENTER
            background = cabeca()
        })

        headerRow.addView(TextView(requireContext()).apply {
            text = "IDADE DOS ALUNOS EM ANOS"
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            setPadding(16, 16, 16, 16)
            gravity = Gravity.CENTER
            background = createHeaderCellBackground()
            layoutParams = TableRow.LayoutParams(
                TableRow.LayoutParams.WRAP_CONTENT,
                TableRow.LayoutParams.WRAP_CONTENT
            ).apply { span = categorias.size * 2 }
        })
        tableLayout.addView(headerRow)

        val idadesRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT)
        }

        idadesRow.addView(TextView(requireContext()).apply {
            text = "CLASSE\n"
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            setPadding(16, 16, 16, 16)
            gravity = Gravity.CENTER
            background = cabeca()
        })

        for (categoria in categorias) {
            idadesRow.addView(TextView(requireContext()).apply {
                text = if (categoria <= 9) "0$categoria anos" else "$categoria anos"
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
                setPadding(16, 16, 16, 16)
                gravity = Gravity.CENTER
                background = createHeaderCellBackground()
                layoutParams = TableRow.LayoutParams(
                    TableRow.LayoutParams.WRAP_CONTENT,
                    TableRow.LayoutParams.WRAP_CONTENT
                ).apply { span = 2 }
            })
        }
        tableLayout.addView(idadesRow)
    }

    private fun criarCabecalhoHM(tableLayout: TableLayout, categorias: List<Int>) {
        val hmRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT)
        }

        hmRow.addView(TextView(requireContext()).apply {
            text = ""
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            setPadding(16, 16, 16, 16)
            background = cabeca()
        })

        for (i in categorias.indices) {
            hmRow.addView(TextView(requireContext()).apply {
                text = "H"
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
                setPadding(16, 16, 16, 16)
                gravity = Gravity.CENTER
                background = createHeaderCellBackground()
            })
            hmRow.addView(TextView(requireContext()).apply {
                text = "M"
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
                setPadding(16, 16, 16, 16)
                gravity = Gravity.CENTER
                background = createHeaderCellBackground()
            })
        }
        tableLayout.addView(hmRow)

        val hmCombinadoRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT)
        }

        hmCombinadoRow.addView(TextView(requireContext()).apply {
            text = ""
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            setPadding(16, 16, 16, 16)
            background = cabeca()
        })

        for (i in categorias.indices) {
            hmCombinadoRow.addView(TextView(requireContext()).apply {
                text = "HM"
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
                setPadding(16, 16, 16, 16)
                gravity = Gravity.CENTER
                background = createHeaderCellBackground()
                layoutParams = TableRow.LayoutParams(
                    TableRow.LayoutParams.WRAP_CONTENT,
                    TableRow.LayoutParams.WRAP_CONTENT
                ).apply { span = 2 }
            })
        }
        tableLayout.addView(hmCombinadoRow)
    }

    private fun adicionarCelulaDados(row: TableRow, text: String, colorResId: Int) {
        row.addView(TextView(requireContext()).apply {
            this.text = text
            setTextColor(ContextCompat.getColor(requireContext(), colorResId))
            setPadding(16, 16, 16, 16)
            gravity = Gravity.CENTER
            background = createCellBackground(R.color.color_surface)
        })
    }

    //  Tema 

    private fun aplicarTema() {
        if (!isAdded) return
        val bgtotais = view?.findViewById<LinearLayout>(R.id.bgtotais) ?: return

        val isLightMode = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_NO

        if (isLightMode) {
            bgtotais.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            toolbartotal.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_accent))

        } else {
            bgtotais.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_primary_dark))
            toolbartotal.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_primary_dark))

        }
    }

    //  PDF 

    private fun gerarPDF() {
        try {
            val fileName = "estatisticas_turma_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.pdf"
            createDocumentLauncher.launch(fileName)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(requireContext(), "Erro ao iniciar criação do PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun criarPDFNoUri(uri: android.net.Uri) {
        val progressDialog = ProgressDialog(requireContext()).apply {
            setTitle("Criando PDF")
            setMessage("Por favor, aguarde...")
            setCancelable(false)
            show()
        }

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val outputStream = requireContext().contentResolver.openOutputStream(uri)

                if (outputStream != null) {
                    val document = Document(PageSize.A4.rotate())
                    PdfWriter.getInstance(document, outputStream)

                    criarConteudoDocumento(
                        document,
                        totalHomens, totalMulheres, totalAlunos,
                        idadesBundle, idadesGeneroBundle
                    )

                    outputStream.close()

                    withContext(Dispatchers.Main) {
                        progressDialog.dismiss()
                        Toast.makeText(requireContext(), getString(R.string.pdf_salvo_com_sucesso), Toast.LENGTH_LONG).show()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        progressDialog.dismiss()
                        Toast.makeText(requireContext(), getString(R.string.erro_nao_foi_possivel_abrir_o_local_para_escrita), Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    progressDialog.dismiss()
                    Toast.makeText(requireContext(), "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun criarConteudoDocumento(
        document: Document,
        totalHomens: Int,
        totalMulheres: Int,
        totalAlunos: Int,
        idadesBundle: Bundle?,
        idadesGeneroBundle: Bundle?
    ) {
        val margin2cm = 56.7f
        document.setMargins(margin2cm, margin2cm, margin2cm, margin2cm)

        val BLACK  = BaseColor.BLACK
        val GRAY   = BaseColor(100, 100, 100)
        val BORDER = BaseColor.BLACK
        val WHITE  = BaseColor.WHITE

        val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, BLACK)
        val fData   = FontFactory.getFont(FontFactory.HELVETICA,       9f, GRAY)
        val fSecao  = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, BLACK)
        val fBold   = FontFactory.getFont(FontFactory.HELVETICA_BOLD,  8f, BLACK)
        val fDado   = FontFactory.getFont(FontFactory.HELVETICA,       8f, BLACK)
        val fRodape = FontFactory.getFont(FontFactory.HELVETICA,       7f, GRAY)

        document.addAuthor("Caderneta")
        document.addCreator("Caderneta")
        document.addTitle("Estatísticas da Turma")
        document.addSubject("Relatório de distribuição de alunos por idade e género")
        document.addCreationDate()

        document.open()

        // Título + data
        document.add(Paragraph("Estatísticas da Turma", fTitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 3f
        })
        val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt")).format(Date())
        document.add(Paragraph("Gerado em $dataAtual", fData).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 12f
        })

        val linhaSep = LineSeparator(0.5f, 100f, BORDER, Element.ALIGN_CENTER, -2f)
        document.add(Chunk(linhaSep))
        document.add(Paragraph(" ", fDado))

        if (idadesBundle == null || idadesGeneroBundle == null) { document.close(); return }

        val idadesComAlunos = (5..60).filter { idadesBundle.getInt(it.toString(), 0) > 0 }.sorted()
        if (idadesComAlunos.isEmpty()) { document.close(); return }

        document.add(Paragraph("Distribuição por Idade e Género", fSecao).apply {
            spacingBefore = 8f; spacingAfter = 5f
        })

        val numIdades  = idadesComAlunos.size
        val numColunas = 1 + numIdades * 2 + 3
        val tblIdades  = PdfPTable(numColunas).apply { widthPercentage = 100f }

        val widths = FloatArray(numColunas)
        widths[0] = 2.0f
        for (i in 1..(numIdades * 2)) widths[i] = 0.85f
        widths[numColunas - 3] = 1.1f
        widths[numColunas - 2] = 1.1f
        widths[numColunas - 1] = 1.2f
        tblIdades.setWidths(widths)

        fun celulaHeader(texto: String, colspan: Int = 1, rowspan: Int = 1) = PdfPCell(Phrase(texto, fBold)).apply {
            backgroundColor = WHITE; horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment = Element.ALIGN_MIDDLE; borderColor = BORDER; borderWidth = 0.5f; setPadding(5f)
            if (colspan > 1) this.colspan = colspan
            if (rowspan > 1) this.rowspan = rowspan
        }

        fun celulaDado(texto: String, negrito: Boolean = false, colspan: Int = 1, rowspan: Int = 1) =
            PdfPCell(Phrase(texto, if (negrito) fBold else fDado)).apply {
                backgroundColor = WHITE; horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment = Element.ALIGN_MIDDLE; borderColor = BORDER; borderWidth = 0.5f; setPadding(5f)
                if (colspan > 1) this.colspan = colspan
                if (rowspan > 1) this.rowspan = rowspan
            }

        tblIdades.addCell(celulaHeader("CLASSE", rowspan = 3))
        tblIdades.addCell(celulaHeader("IDADE DOS ALUNOS EM ANOS", colspan = numIdades * 2))
        tblIdades.addCell(celulaHeader("TOTAL", colspan = 3))

        for (idade in idadesComAlunos) {
            tblIdades.addCell(celulaHeader(if (idade <= 9) "0$idade anos" else "$idade anos", colspan = 2))
        }
        tblIdades.addCell(celulaHeader("H"))
        tblIdades.addCell(celulaHeader("M"))
        tblIdades.addCell(celulaHeader("HM"))

        for (i in idadesComAlunos.indices) {
            tblIdades.addCell(celulaHeader("H"))
            tblIdades.addCell(celulaHeader("M"))
        }
        tblIdades.addCell(celulaHeader(""))
        tblIdades.addCell(celulaHeader(""))
        tblIdades.addCell(celulaHeader(""))

        tblIdades.addCell(celulaDado("ALUNOS", negrito = true, rowspan = 2))

        var somaH = 0; var somaM = 0
        for (idade in idadesComAlunos) {
            val h = idadesGeneroBundle.getInt("${idade}_H", 0)
            val m = idadesGeneroBundle.getInt("${idade}_M", 0)
            somaH += h; somaM += m
            tblIdades.addCell(celulaDado(h.toString()))
            tblIdades.addCell(celulaDado(m.toString()))
        }
        tblIdades.addCell(celulaDado(somaH.toString(), negrito = true))
        tblIdades.addCell(celulaDado(somaM.toString(), negrito = true))
        tblIdades.addCell(celulaDado((somaH + somaM).toString(), negrito = true))

        for (idade in idadesComAlunos) {
            val h = idadesGeneroBundle.getInt("${idade}_H", 0)
            val m = idadesGeneroBundle.getInt("${idade}_M", 0)
            tblIdades.addCell(celulaDado((h + m).toString(), negrito = true, colspan = 2))
        }
        tblIdades.addCell(celulaDado(totalAlunos.toString(), negrito = true, colspan = 3))

        document.add(tblIdades)

        document.add(Paragraph(" ", fDado))
        document.add(Chunk(linhaSep))
        document.add(Paragraph("APPauta  •  Documento gerado automaticamente", fRodape).apply {
            alignment = Element.ALIGN_CENTER; spacingBefore = 4f
        })

        document.close()
    }
}

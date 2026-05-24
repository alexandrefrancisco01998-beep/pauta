package com.ap.pautaa.alunos

import com.ap.pautaa.configuracoes.BaseFragment
import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.LinearLayout
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.ap.pautaa.R
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import com.itextpdf.text.pdf.draw.LineSeparator
import java.text.SimpleDateFormat
import java.util.*

/**
 * Fragment para exibir estatísticas da turma.
 * Substitui TotalsActivity.
 */
class TotalsFragment : BaseFragment() {

    private lateinit var tableLayout: TableLayout

    private var totalHomens: Int  = 0
    private var totalMulheres: Int = 0
    private var totalAlunos: Int   = 0
    private var idadesBundle: Bundle? = null
    private var idadesGeneroBundle: Bundle? = null

    companion object {
        private const val ARG_TOTAL_HOMENS         = "TOTAL_HOMENS"
        private const val ARG_TOTAL_MULHERES        = "TOTAL_MULHERES"
        private const val ARG_TOTAL_ALUNOS          = "TOTAL_ALUNOS"
        private const val ARG_DISCIPLINA_ID         = "DISCIPLINA_ID"
        private const val ARG_IDADES_BUNDLE         = "IDADES_BUNDLE"
        private const val ARG_IDADES_GENERO_BUNDLE  = "IDADES_GENERO_BUNDLE"

        private const val CREATE_PDF_REQUEST_CODE = 1001

        fun newInstance(
            totalHomens: Int,
            totalMulheres: Int,
            totalAlunos: Int,
            disciplinaId: Long,
            idadesBundle: Bundle,
            idadesGeneroBundle: Bundle
        ): TotalsFragment {
            val fragment = TotalsFragment()
            val args = Bundle().apply {
                putInt(ARG_TOTAL_HOMENS, totalHomens)
                putInt(ARG_TOTAL_MULHERES, totalMulheres)
                putInt(ARG_TOTAL_ALUNOS, totalAlunos)
                putLong(ARG_DISCIPLINA_ID, disciplinaId)
                putBundle(ARG_IDADES_BUNDLE, idadesBundle)
                putBundle(ARG_IDADES_GENERO_BUNDLE, idadesGeneroBundle)
            }
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_totals, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Carregar argumentos
        val args = requireArguments()
        totalHomens        = args.getInt(ARG_TOTAL_HOMENS, 0)
        totalMulheres      = args.getInt(ARG_TOTAL_MULHERES, 0)
        totalAlunos        = args.getInt(ARG_TOTAL_ALUNOS, 0)
        idadesBundle       = args.getBundle(ARG_IDADES_BUNDLE)
        idadesGeneroBundle = args.getBundle(ARG_IDADES_GENERO_BUNDLE)

        val tvTotalHomens  = view.findViewById<TextView>(R.id.tv_total_homens)
        val tvTotalMulheres= view.findViewById<TextView>(R.id.tv_total_mulheres)
        val toolbartotal   = view.findViewById<MaterialToolbar>(R.id.toolbartotal)
        tableLayout        = view.findViewById(R.id.idade_table)
        val btnGerarPDF    = view.findViewById<ExtendedFloatingActionButton>(R.id.btn_exportar_pdf)

        toolbartotal.title  = "Alunos Matriculados: $totalAlunos"
        tvTotalHomens.text  = "$totalHomens"
        tvTotalMulheres.text = "$totalMulheres"

        if (idadesBundle != null && idadesGeneroBundle != null) {
            preencherTabelaIdades(tableLayout, idadesBundle!!, idadesGeneroBundle!!)
        }
        btnGerarPDF.setOnClickListener { gerarPDF() }

        val isLightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_NO
        changeStatusBarColor(view, isLightMode)
    }

    private fun preencherTabelaIdades(tableLayout: TableLayout, idadesBundle: Bundle, idadesGeneroBundle: Bundle) {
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
            text     = "ALUNOS"
            gravity  = Gravity.CENTER
            setPadding(16, 16, 16, 16)
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            background = createCellBackground(R.color.color_surface)
        }
        dadosRow.addView(classeCell)

        for (categoria in categorias) {
            adicionarCelulaDados(dadosRow, idadesGeneroBundle.getInt("${categoria}_H", 0).toString(), R.color.color_primary_dark)
            adicionarCelulaDados(dadosRow, idadesGeneroBundle.getInt("${categoria}_M", 0).toString(), R.color.color_error)
        }
        tableLayout.addView(dadosRow)

        // Linha de totais
        val totaisRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT)
        }
        val totalCell = TextView(requireContext()).apply {
            text     = "TOTAL"
            gravity  = Gravity.CENTER
            setPadding(16, 16, 16, 16)
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            background = createCellBackground(R.color.color_text_secondary)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        totaisRow.addView(totalCell)

        for (categoria in categorias) {
            val totalH = idadesGeneroBundle.getInt("${categoria}_H", 0)
            val totalM = idadesGeneroBundle.getInt("${categoria}_M", 0)

            val totalCategoriaCell = TextView(requireContext()).apply {
                text     = (totalH + totalM).toString()
                gravity  = Gravity.CENTER
                setPadding(16, 16, 16, 16)
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
                background = createCellBackground(R.color.color_text_secondary)
                setTypeface(null, android.graphics.Typeface.BOLD)
                layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.WRAP_CONTENT, TableRow.LayoutParams.WRAP_CONTENT).apply {
                    span = 2
                }
            }
            totaisRow.addView(totalCategoriaCell)
        }
        tableLayout.addView(totaisRow)

        // Linha do total geral
        val totalGeralRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT)
        }
        val totalGeralCell = TextView(requireContext()).apply {
            text     = "TOTAL GERAL"
            gravity  = Gravity.CENTER
            setPadding(16, 16, 16, 16)
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            background = createCellBackground(R.color.color_text_secondary)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        totalGeralRow.addView(totalGeralCell)

        val totalGeralValorCell = TextView(requireContext()).apply {
            text     = totalAlunos.toString()
            gravity  = Gravity.CENTER
            setPadding(16, 16, 16, 16)
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            background = createCellBackground(R.color.color_text_secondary)
            setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.WRAP_CONTENT, TableRow.LayoutParams.WRAP_CONTENT).apply {
                span = categorias.size * 2
            }
        }
        totalGeralRow.addView(totalGeralValorCell)
        tableLayout.addView(totalGeralRow)
    }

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

        val classeCell = TextView(requireContext()).apply {
            text       = " "
            gravity    = Gravity.CENTER
            setPadding(16, 16, 16, 16)
            background = cabeca()
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
        }
        headerRow.addView(classeCell)

        val idadesCell = TextView(requireContext()).apply {
            text       = "IDADE DOS ALUNOS EM ANOS"
            gravity    = Gravity.CENTER
            setPadding(16, 16, 16, 16)
            background = createHeaderCellBackground()
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.WRAP_CONTENT, TableRow.LayoutParams.WRAP_CONTENT).apply {
                span = categorias.size * 2
            }
        }
        headerRow.addView(idadesCell)
        tableLayout.addView(headerRow)

        val idadesRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT)
        }

        val espacoCell = TextView(requireContext()).apply {
            text       = "CLASSE\n"
            gravity    = Gravity.CENTER
            setPadding(16, 16, 16, 16)
            background = cabeca()
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
        }
        idadesRow.addView(espacoCell)

        for (categoria in categorias) {
            val idadeCell = TextView(requireContext()).apply {
                text     = if (categoria <= 9) "0$categoria anos" else "$categoria anos"
                gravity  = Gravity.CENTER
                setPadding(16, 16, 16, 16)
                background = createHeaderCellBackground()
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
                layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.WRAP_CONTENT, TableRow.LayoutParams.WRAP_CONTENT).apply {
                    span = 2
                }
            }
            idadesRow.addView(idadeCell)
        }
        tableLayout.addView(idadesRow)
    }

    private fun criarCabecalhoHM(tableLayout: TableLayout, categorias: List<Int>) {
        val hmRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT)
        }

        val espacoCell = TextView(requireContext()).apply {
            text       = ""
            setPadding(16, 16, 16, 16)
            background = cabeca()
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
        }
        hmRow.addView(espacoCell)

        for (i in categorias.indices) {
            val hCell = TextView(requireContext()).apply {
                text     = "H"; gravity = Gravity.CENTER
                setPadding(16, 16, 16, 16); background = createHeaderCellBackground()
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            }
            hmRow.addView(hCell)
            val mCell = TextView(requireContext()).apply {
                text     = "M"; gravity = Gravity.CENTER
                setPadding(16, 16, 16, 16); background = createHeaderCellBackground()
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            }
            hmRow.addView(mCell)
        }
        tableLayout.addView(hmRow)

        val hmCombinadoRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT)
        }
        val espacoCell2 = TextView(requireContext()).apply {
            text       = ""
            setPadding(16, 16, 16, 16); background = cabeca()
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
        }
        hmCombinadoRow.addView(espacoCell2)

        for (i in categorias.indices) {
            val hmCell = TextView(requireContext()).apply {
                text     = "HM"; gravity = Gravity.CENTER
                setPadding(16, 16, 16, 16); background = createHeaderCellBackground()
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
                layoutParams = TableRow.LayoutParams(TableRow.LayoutParams.WRAP_CONTENT, TableRow.LayoutParams.WRAP_CONTENT).apply {
                    span = 2
                }
            }
            hmCombinadoRow.addView(hmCell)
        }
        tableLayout.addView(hmCombinadoRow)
    }

    private fun adicionarCelulaDados(row: TableRow, text: String, colorResId: Int) {
        val cell = TextView(requireContext()).apply {
            this.text = text
            gravity   = Gravity.CENTER
            setPadding(16, 16, 16, 16)
            setTextColor(ContextCompat.getColor(requireContext(), colorResId))
            background = createCellBackground(R.color.color_surface)
        }
        row.addView(cell)
    }

    private fun changeStatusBarColor(view: View, isLightMode: Boolean) {
        val bgtotais     = view.findViewById<LinearLayout>(R.id.bgtotais)
        val mulhe        = view.findViewById<LinearLayout>(R.id.mulhe)
        val home         = view.findViewById<LinearLayout>(R.id.home)
        val toolbartotal = view.findViewById<MaterialToolbar>(R.id.toolbartotal)
        val window: Window = requireActivity().window

        if (isLightMode) {
            window.statusBarColor = ContextCompat.getColor(requireContext(), R.color.color_accent)
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            bgtotais.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            toolbartotal.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_accent))
            mulhe.setBackgroundResource(R.drawable.circular_gradient_overlay)
            home.setBackgroundResource(R.drawable.percentage_card)
        } else {
            window.statusBarColor = ContextCompat.getColor(requireContext(), R.color.color_primary_dark)
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = 0
            bgtotais.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_primary_dark))
            toolbartotal.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_primary_dark))
            mulhe.setBackgroundResource(R.drawable.digas)
            home.setBackgroundResource(R.drawable.gradient_profile_bg)
        }
    }

    private fun gerarPDF() {
        try {
            val fileName = "estatisticas_turma_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.pdf"

            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/pdf"
                putExtra(Intent.EXTRA_TITLE, fileName)
            }

            @Suppress("DEPRECATION")
            startActivityForResult(intent, CREATE_PDF_REQUEST_CODE)

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(requireContext(), "Erro ao iniciar criação do PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == CREATE_PDF_REQUEST_CODE && resultCode == Activity.RESULT_OK) {
            data?.data?.let { uri -> criarPDFNoUri(uri) }
        }
    }

    private fun criarPDFNoUri(uri: Uri) {
        try {
            val fonteTitulo       = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20f, BaseColor.DARK_GRAY)
            val fonteSubtitulo    = FontFactory.getFont(FontFactory.HELVETICA, 14f, BaseColor.GRAY)
            val fonteNormal       = FontFactory.getFont(FontFactory.HELVETICA, 12f)
            val fonteBold         = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f)
            val fonteTabela       = FontFactory.getFont(FontFactory.HELVETICA, 10f)
            val fonteTabelaHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, BaseColor.WHITE)

            val document     = Document(PageSize.A4.rotate())
            val outputStream = requireContext().contentResolver.openOutputStream(uri)

            if (outputStream != null) {
                PdfWriter.getInstance(document, outputStream)

                criarConteudoDocumento(
                    document, fonteTitulo, fonteSubtitulo, fonteNormal,
                    fonteBold, fonteTabela, fonteTabelaHeader,
                    totalHomens, totalMulheres, totalAlunos,
                    idadesBundle, idadesGeneroBundle
                )

                outputStream.close()
                Toast.makeText(requireContext(), getString(R.string.pdf_salvo_com_sucesso_no_local_escolhido), Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(requireContext(), getString(R.string.erro_nao_foi_possivel_abrir_o_local_para_escrita), Toast.LENGTH_LONG).show()
            }

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(requireContext(), "Erro ao gerar PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    // ============================================================
    // GERAÇÃO DO PDF — SEM RESUMO, SEM BACKGROUND, APENAS BORDAS
    // ============================================================
    private fun criarConteudoDocumento(
        document: Document,
        fonteTitulo: Font,
        fonteSubtitulo: Font,
        fonteNormal: Font,
        fonteBold: Font,
        fonteTabela: Font,
        fonteTabelaHeader: Font,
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
        val fData   = FontFactory.getFont(FontFactory.HELVETICA, 9f, GRAY)
        val fSecao  = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, BLACK)
        val fBold   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, BLACK)
        val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 8f, BLACK)
        val fRodape = FontFactory.getFont(FontFactory.HELVETICA, 7f, GRAY)

        document.addAuthor("Caderneta")
        document.addCreator("Caderneta")
        document.addTitle("Estatísticas da Turma")
        document.addSubject("Relatório de distribuição de alunos por idade e género")
        document.addCreationDate()

        document.open()

        // Título
        val titulo = Paragraph("Estatísticas da Turma", fTitulo).apply {
            alignment    = Element.ALIGN_LEFT
            spacingAfter = 3f
        }
        document.add(titulo)

        val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt")).format(Date())
        val dataP = Paragraph("Gerado em $dataAtual", fData).apply {
            alignment    = Element.ALIGN_LEFT
            spacingAfter = 12f
        }
        document.add(dataP)

        val linhaSep = LineSeparator(0.5f, 100f, BORDER, Element.ALIGN_CENTER, -2f)
        document.add(Chunk(linhaSep))
        document.add(Paragraph(" ", fDado))

        if (idadesBundle == null || idadesGeneroBundle == null) {
            document.close()
            return
        }

        val idadesComAlunos = (5..60).filter { idadesBundle.getInt(it.toString(), 0) > 0 }.sorted()
        if (idadesComAlunos.isEmpty()) {
            document.close()
            return
        }

        document.add(Paragraph("Distribuição por Idade e Género", fSecao).apply {
            spacingBefore = 8f
            spacingAfter  = 5f
        })

        val numIdades  = idadesComAlunos.size
        val numColunas = 1 + numIdades * 2 + 3

        val tblIdades = PdfPTable(numColunas).apply { widthPercentage = 100f }

        val widths = FloatArray(numColunas)
        widths[0] = 2.0f
        for (i in 1..(numIdades * 2)) widths[i] = 0.85f
        widths[numColunas - 3] = 1.1f
        widths[numColunas - 2] = 1.1f
        widths[numColunas - 1] = 1.2f
        tblIdades.setWidths(widths)

        fun celulaHeader(texto: String, colspan: Int = 1, rowspan: Int = 1): PdfPCell {
            return PdfPCell(Phrase(texto, fBold)).apply {
                backgroundColor     = WHITE
                horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment   = Element.ALIGN_MIDDLE
                borderColor         = BORDER
                borderWidth         = 0.5f
                setPadding(5f)
                if (colspan > 1) this.colspan = colspan
                if (rowspan > 1) this.rowspan = rowspan
            }
        }

        fun celulaDado(texto: String, negrito: Boolean = false, colspan: Int = 1, rowspan: Int = 1): PdfPCell {
            val fonte = if (negrito) fBold else fDado
            return PdfPCell(Phrase(texto, fonte)).apply {
                backgroundColor     = WHITE
                horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment   = Element.ALIGN_MIDDLE
                borderColor         = BORDER
                borderWidth         = 0.5f
                setPadding(5f)
                if (colspan > 1) this.colspan = colspan
                if (rowspan > 1) this.rowspan = rowspan
            }
        }

        // Linha 1
        tblIdades.addCell(celulaHeader("CLASSE", rowspan = 3))
        tblIdades.addCell(celulaHeader("IDADE DOS ALUNOS EM ANOS", colspan = numIdades * 2))
        tblIdades.addCell(celulaHeader("TOTAL", colspan = 3))

        // Linha 2
        for (idade in idadesComAlunos) {
            val label = if (idade <= 9) "0$idade anos" else "$idade anos"
            tblIdades.addCell(celulaHeader(label, colspan = 2))
        }
        tblIdades.addCell(celulaHeader("H"))
        tblIdades.addCell(celulaHeader("M"))
        tblIdades.addCell(celulaHeader("HM"))

        // Linha 3
        for (i in idadesComAlunos.indices) {
            tblIdades.addCell(celulaHeader("H"))
            tblIdades.addCell(celulaHeader("M"))
        }
        tblIdades.addCell(celulaHeader(""))
        tblIdades.addCell(celulaHeader(""))
        tblIdades.addCell(celulaHeader(""))

        // Linha de dados
        tblIdades.addCell(celulaDado("ALUNOS", negrito = true, rowspan = 2))

        var somaH = 0
        var somaM = 0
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

        // Linha de subtotais HM
        for (idade in idadesComAlunos) {
            val h = idadesGeneroBundle.getInt("${idade}_H", 0)
            val m = idadesGeneroBundle.getInt("${idade}_M", 0)
            tblIdades.addCell(celulaDado((h + m).toString(), negrito = true, colspan = 2))
        }
        tblIdades.addCell(celulaDado(totalAlunos.toString(), negrito = true, colspan = 3))

        document.add(tblIdades)

        // Rodapé
        document.add(Paragraph(" ", fDado))
        document.add(Chunk(linhaSep))
        document.add(Paragraph("Caderneta  •  Documento gerado automaticamente", fRodape).apply {
            alignment    = Element.ALIGN_CENTER
            spacingBefore = 4f
        })

        document.close()
    }
}
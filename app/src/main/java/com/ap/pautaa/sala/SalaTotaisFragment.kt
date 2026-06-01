package com.ap.pautaa.sala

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
import android.widget.ProgressBar
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.ap.pautaa.R
import com.ap.pautaa.configuracoes.BaseFragment
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.firebase.firestore.FirebaseFirestore
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import com.itextpdf.text.pdf.draw.LineSeparator
import java.text.SimpleDateFormat
import java.util.*

/**
 * Fragment de estatísticas (idades × género) de uma Sala.
 * Equivalente a [com.ap.pautaa.alunos.TotalsFragment], mas busca
 * os alunos directamente do Firestore em vez de receber Bundles pré-calculados.
 *
 * Estrutura Firestore esperada:
 *   salas/{salaId}/alunos/{alunoId}
 *     ├── idade  : Int   (ou Long / String — tratado nos dois casos)
 *     └── sexo   : String ("H" | "M")
 */
class SalaTotaisFragment : BaseFragment() {

    // ── Views ──────────────────────────────────────────────────
    private lateinit var toolbarTotal: MaterialToolbar
    private lateinit var tvTotalHomens: TextView
    private lateinit var tvTotalMulheres: TextView
    private lateinit var tableLayout: TableLayout
    private lateinit var btnExportarPdf: ExtendedFloatingActionButton
    private lateinit var progressBar: ProgressBar
    private lateinit var emptyState: TextView

    // ── Estado calculado ───────────────────────────────────────
    private var totalHomens   = 0
    private var totalMulheres = 0
    private var totalAlunos   = 0
    /** idade (Int) → contagem total */
    private var idadesCounts        = mutableMapOf<Int, Int>()
    /** "idade_H" / "idade_M" → contagem */
    private var idadesGeneroCounts  = mutableMapOf<String, Int>()

    // ── Args ───────────────────────────────────────────────────
    private var salaId: String = ""

    companion object {
        private const val ARG_SALA_ID            = "SALA_ID"
        private const val CREATE_PDF_REQUEST_CODE = 2001

        fun newInstance(salaId: String): SalaTotaisFragment {
            return SalaTotaisFragment().apply {
                arguments = Bundle().apply { putString(ARG_SALA_ID, salaId) }
            }
        }
    }

    // ── Ciclo de vida ──────────────────────────────────────────

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_totals, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        salaId = arguments?.getString(ARG_SALA_ID) ?: ""

        bindViews(view)
        setupStaticUi(view)
        carregarAlunos()
    }

    // ── Binding ────────────────────────────────────────────────

    private fun bindViews(view: View) {
        toolbarTotal     = view.findViewById(R.id.toolbartotal)
        tvTotalHomens    = view.findViewById(R.id.tv_total_homens)
        tvTotalMulheres  = view.findViewById(R.id.tv_total_mulheres)
        tableLayout      = view.findViewById(R.id.idade_table)
        btnExportarPdf   = view.findViewById(R.id.btn_exportar_pdf)

        // ProgressBar e empty-state reutilizam views já existentes no layout,
        // ou podem ser adicionados via <include>. Usamos tags genéricas com
        // fallback seguro (findViewById pode devolver null se o layout não tiver).
        progressBar = view.findViewById(R.id.progress_bar)
            ?: ProgressBar(requireContext()).also { it.visibility = View.GONE }
        emptyState  = view.findViewById(R.id.tvMensagemVazia)
            ?: TextView(requireContext()).also { it.visibility = View.GONE }
    }

    private fun setupStaticUi(view: View) {
        toolbarTotal.title = getString(R.string.statistics_title)
        tvTotalHomens.text  = "—"
        tvTotalMulheres.text = "—"

        btnExportarPdf.setOnClickListener { iniciarCriacaoPdf() }
        btnExportarPdf.isEnabled = false   // activa após carregamento

        val isLightMode = (resources.configuration.uiMode
                and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_NO
        aplicarCoresStatusBar(view, isLightMode)
    }

    // ── Firebase ───────────────────────────────────────────────

    private fun carregarAlunos() {
        if (salaId.isBlank()) {
            mostrarErro(getString(R.string.erro_sala_nao_identificada))
            return
        }

        mostrarCarregando(true)

        FirebaseFirestore.getInstance()
            .collection("salas")
            .document(salaId)
            .collection("alunos")
            .get()
            .addOnSuccessListener { snapshot ->
                if (!isAdded) return@addOnSuccessListener

                calcularEstatisticas(snapshot.documents.mapNotNull { it.data })
                mostrarCarregando(false)

                if (totalAlunos == 0) {
                    mostrarEstadoVazio()
                } else {
                    preencherUi()
                }
            }
            .addOnFailureListener { e ->
                if (!isAdded) return@addOnFailureListener
                mostrarCarregando(false)
                mostrarErro("${getString(R.string.download_iniciado)}: ${e.message}")
            }
    }

    /**
     * Processa a lista de documentos Firestore e preenche
     * [totalHomens], [totalMulheres], [idadesCounts] e [idadesGeneroCounts].
     */
    private fun calcularEstatisticas(docs: List<Map<String, Any?>>) {
        totalHomens          = 0
        totalMulheres        = 0
        idadesCounts         = mutableMapOf()
        idadesGeneroCounts   = mutableMapOf()

        for (doc in docs) {
            // --- Sexo ---
            val sexo = (doc["sexo"] as? String)?.uppercase(Locale.ROOT)?.trim() ?: ""

            when (sexo) {
                "H"  -> totalHomens++
                "M"  -> totalMulheres++
                // Valores inesperados são ignorados mas o aluno conta no total
            }

            // --- Idade ---
            val idadeRaw = doc["idade"]
            val idade: Int? = when (idadeRaw) {
                is Long   -> idadeRaw.toInt()
                is Int    -> idadeRaw
                is Double -> idadeRaw.toInt()
                is String -> idadeRaw.toIntOrNull()
                else      -> null
            }

            if (idade != null && idade in 1..99) {
                idadesCounts[idade] = (idadesCounts[idade] ?: 0) + 1

                val generoKey = when (sexo) {
                    "H"  -> "${idade}_H"
                    "M"  -> "${idade}_M"
                    else -> null
                }
                if (generoKey != null) {
                    idadesGeneroCounts[generoKey] =
                        (idadesGeneroCounts[generoKey] ?: 0) + 1
                }
            }
        }

        totalAlunos = totalHomens + totalMulheres
    }

    // ── UI ─────────────────────────────────────────────────────

    private fun preencherUi() {
        toolbarTotal.title  = "Alunos Matriculados: $totalAlunos"
        tvTotalHomens.text  = "$totalHomens"
        tvTotalMulheres.text = "$totalMulheres"

        tableLayout.removeAllViews()

        val idadesComAlunos = idadesCounts.keys.sorted()
        val idadesBundle       = Bundle().apply {
            idadesComAlunos.forEach { putInt(it.toString(), idadesCounts[it] ?: 0) }
        }
        val idadesGeneroBundle = Bundle().apply {
            idadesGeneroCounts.forEach { (k, v) -> putInt(k, v) }
        }

        preencherTabelaIdades(tableLayout, idadesBundle, idadesGeneroBundle)
        btnExportarPdf.isEnabled = true
    }

    private fun mostrarCarregando(a: Boolean) {
        progressBar.visibility = if (a) View.VISIBLE else View.GONE
        tableLayout.visibility = if (a) View.GONE    else View.VISIBLE
    }

    private fun mostrarEstadoVazio() {
        emptyState.text       = getString(R.string.no_students_found)
        emptyState.visibility = View.VISIBLE
        tableLayout.visibility = View.GONE
    }

    private fun mostrarErro(msg: String) {
        if (isAdded) Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
    }

    // ── Tabela (idêntica ao TotalsFragment) ───────────────────

    private fun preencherTabelaIdades(
        tableLayout: TableLayout,
        idadesBundle: Bundle,
        idadesGeneroBundle: Bundle
    ) {
        tableLayout.setStretchAllColumns(true)
        tableLayout.setPadding(1, 1, 1, 1)
        tableLayout.setBackgroundColor(
            ContextCompat.getColor(requireContext(), R.color.color_surface)
        )

        val idadesComAlunos = (5..60)
            .filter { idadesBundle.getInt(it.toString(), 0) > 0 }
            .sorted()

        if (idadesComAlunos.isEmpty()) return

        criarCabecalhoPrincipal(tableLayout, idadesComAlunos)
        criarCabecalhoHM(tableLayout, idadesComAlunos)

        // ── Linha ALUNOS ───────────────────────────────────────
        val dadosRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(
                TableRow.LayoutParams.MATCH_PARENT,
                TableRow.LayoutParams.WRAP_CONTENT
            )
        }
        dadosRow.addView(textCell("ALUNOS", R.color.color_surface, R.color.color_surface))

        for (cat in idadesComAlunos) {
            adicionarCelulaDados(
                dadosRow,
                idadesGeneroBundle.getInt("${cat}_H", 0).toString(),
                R.color.color_primary_dark
            )
            adicionarCelulaDados(
                dadosRow,
                idadesGeneroBundle.getInt("${cat}_M", 0).toString(),
                R.color.color_error
            )
        }
        tableLayout.addView(dadosRow)

        // ── Linha TOTAL ────────────────────────────────────────
        val totaisRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(
                TableRow.LayoutParams.MATCH_PARENT,
                TableRow.LayoutParams.WRAP_CONTENT
            )
        }
        totaisRow.addView(
            textCell("TOTAL", R.color.color_surface, R.color.color_text_secondary, bold = true)
        )

        for (cat in idadesComAlunos) {
            val totalH = idadesGeneroBundle.getInt("${cat}_H", 0)
            val totalM = idadesGeneroBundle.getInt("${cat}_M", 0)
            val cell = TextView(requireContext()).apply {
                text     = (totalH + totalM).toString()
                gravity  = Gravity.CENTER
                setPadding(16, 16, 16, 16)
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
                background = cellBg(R.color.color_text_secondary)
                setTypeface(null, android.graphics.Typeface.BOLD)
                layoutParams = TableRow.LayoutParams(
                    TableRow.LayoutParams.WRAP_CONTENT,
                    TableRow.LayoutParams.WRAP_CONTENT
                ).apply { span = 2 }
            }
            totaisRow.addView(cell)
        }
        tableLayout.addView(totaisRow)

        // ── Linha TOTAL GERAL ──────────────────────────────────
        val totalGeralRow = TableRow(requireContext()).apply {
            layoutParams = TableRow.LayoutParams(
                TableRow.LayoutParams.MATCH_PARENT,
                TableRow.LayoutParams.WRAP_CONTENT
            )
        }
        totalGeralRow.addView(
            textCell("TOTAL GERAL", R.color.color_surface, R.color.color_text_secondary, bold = true)
        )
        val totalGeralValorCell = TextView(requireContext()).apply {
            text     = totalAlunos.toString()
            gravity  = Gravity.CENTER
            setPadding(16, 16, 16, 16)
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            background = cellBg(R.color.color_text_secondary)
            setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = TableRow.LayoutParams(
                TableRow.LayoutParams.WRAP_CONTENT,
                TableRow.LayoutParams.WRAP_CONTENT
            ).apply { span = idadesComAlunos.size * 2 }
        }
        totalGeralRow.addView(totalGeralValorCell)
        tableLayout.addView(totalGeralRow)
    }

    // ── Cabeçalhos da tabela ───────────────────────────────────

    private fun criarCabecalhoPrincipal(tableLayout: TableLayout, categorias: List<Int>) {
        // Linha 1: " " | "IDADE DOS ALUNOS EM ANOS" (span)
        val headerRow = tableRow()
        headerRow.addView(textCell(" ", R.color.color_surface, R.color.color_text_secondary))
        headerRow.addView(
            spanCell(
                "IDADE DOS ALUNOS EM ANOS",
                span = categorias.size * 2,
                textColor = R.color.color_surface,
                bgColor   = R.color.color_text_secondary
            )
        )
        tableLayout.addView(headerRow)

        // Linha 2: "CLASSE" | "XX anos" (span=2 cada)
        val idadesRow = tableRow()
        idadesRow.addView(textCell("CLASSE\n", R.color.color_surface, R.color.color_text_secondary))
        for (cat in categorias) {
            val label = if (cat <= 9) "0$cat anos" else "$cat anos"
            idadesRow.addView(
                spanCell(label, span = 2, textColor = R.color.color_surface, bgColor = R.color.color_text_secondary)
            )
        }
        tableLayout.addView(idadesRow)
    }

    private fun criarCabecalhoHM(tableLayout: TableLayout, categorias: List<Int>) {
        // Linha 3: "" | H M  H M  …
        val hmRow = tableRow()
        hmRow.addView(textCell("", R.color.color_surface, R.color.color_text_secondary))
        for (i in categorias.indices) {
            hmRow.addView(textCell("H", R.color.color_surface, R.color.color_text_secondary))
            hmRow.addView(textCell("M", R.color.color_surface, R.color.color_text_secondary))
        }
        tableLayout.addView(hmRow)

        // Linha 4: "" | HM (span=2) …
        val hmCombinadoRow = tableRow()
        hmCombinadoRow.addView(textCell("", R.color.color_surface, R.color.color_text_secondary))
        for (i in categorias.indices) {
            hmCombinadoRow.addView(
                spanCell("HM", span = 2, textColor = R.color.color_surface, bgColor = R.color.color_text_secondary)
            )
        }
        tableLayout.addView(hmCombinadoRow)
    }

    // ── Helpers de células ─────────────────────────────────────

    private fun tableRow() = TableRow(requireContext()).apply {
        layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.MATCH_PARENT,
            TableRow.LayoutParams.WRAP_CONTENT
        )
    }

    private fun textCell(
        text: String,
        @androidx.annotation.ColorRes textColor: Int,
        @androidx.annotation.ColorRes bgColor: Int,
        bold: Boolean = false
    ): TextView = TextView(requireContext()).apply {
        this.text = text
        gravity   = Gravity.CENTER
        setPadding(16, 16, 16, 16)
        setTextColor(ContextCompat.getColor(requireContext(), textColor))
        background = cellBg(bgColor)
        if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
    }

    private fun spanCell(
        text: String,
        span: Int,
        @androidx.annotation.ColorRes textColor: Int,
        @androidx.annotation.ColorRes bgColor: Int
    ): TextView = TextView(requireContext()).apply {
        this.text = text
        gravity   = Gravity.CENTER
        setPadding(16, 16, 16, 16)
        setTextColor(ContextCompat.getColor(requireContext(), textColor))
        background = cellBg(bgColor)
        layoutParams = TableRow.LayoutParams(
            TableRow.LayoutParams.WRAP_CONTENT,
            TableRow.LayoutParams.WRAP_CONTENT
        ).apply { this.span = span }
    }

    private fun adicionarCelulaDados(
        row: TableRow,
        text: String,
        @androidx.annotation.ColorRes textColor: Int
    ) {
        row.addView(TextView(requireContext()).apply {
            this.text = text
            gravity   = Gravity.CENTER
            setPadding(16, 16, 16, 16)
            setTextColor(ContextCompat.getColor(requireContext(), textColor))
            background = cellBg(R.color.color_surface)
        })
    }

    private fun cellBg(@androidx.annotation.ColorRes colorRes: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(ContextCompat.getColor(requireContext(), colorRes))
            setStroke(1, ContextCompat.getColor(requireContext(), R.color.color_surface))
        }

    // ── Status bar ─────────────────────────────────────────────

    private fun aplicarCoresStatusBar(view: View, isLightMode: Boolean) {
        val bgtotais     = view.findViewById<LinearLayout>(R.id.bgtotais)     ?: return
        val mulhe        = view.findViewById<LinearLayout>(R.id.mulhe)        ?: return
        val home         = view.findViewById<LinearLayout>(R.id.home)         ?: return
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

    // ── PDF ────────────────────────────────────────────────────

    private fun iniciarCriacaoPdf() {
        val fileName = "estatisticas_sala_${
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        }.pdf"

        try {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/pdf"
                putExtra(Intent.EXTRA_TITLE, fileName)
            }
            @Suppress("DEPRECATION")
            startActivityForResult(intent, CREATE_PDF_REQUEST_CODE)
        } catch (e: Exception) {
            mostrarErro("Erro ao iniciar criação do PDF: ${e.message}")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == CREATE_PDF_REQUEST_CODE && resultCode == Activity.RESULT_OK) {
            data?.data?.let { uri -> gerarPdfNoUri(uri) }
        }
    }

    private fun gerarPdfNoUri(uri: Uri) {
        try {
            val outputStream = requireContext().contentResolver.openOutputStream(uri)
                ?: run { mostrarErro(getString(R.string.erro_nao_foi_possivel_abrir_o_local_para_escrita)); return }

            val document = Document(PageSize.A4.rotate())
            PdfWriter.getInstance(document, outputStream)

            criarConteudoPdf(document)

            outputStream.close()
            Toast.makeText(
                requireContext(),
                getString(R.string.pdf_salvo_com_sucesso_no_local_escolhido),
                Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            mostrarErro("Erro ao gerar PDF: ${e.message}")
        }
    }

    private fun criarConteudoPdf(document: Document) {
        val margin2cm = 56.7f
        document.setMargins(margin2cm, margin2cm, margin2cm, margin2cm)

        val BLACK = BaseColor.BLACK
        val GRAY  = BaseColor(100, 100, 100)
        val WHITE = BaseColor.WHITE

        val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, BLACK)
        val fData   = FontFactory.getFont(FontFactory.HELVETICA, 9f, GRAY)
        val fSecao  = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, BLACK)
        val fBold   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, BLACK)
        val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 8f, BLACK)
        val fRodape = FontFactory.getFont(FontFactory.HELVETICA, 7f, GRAY)

        document.open()

        // Título + data
        document.add(Paragraph("Estatísticas da Sala", fTitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 3f
        })
        val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt")).format(Date())
        document.add(Paragraph("Gerado em $dataAtual", fData).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 12f
        })

        val linhaSep = LineSeparator(0.5f, 100f, BLACK, Element.ALIGN_CENTER, -2f)
        document.add(Chunk(linhaSep))
        document.add(Paragraph(" ", fDado))

        // Tabela de idades
        val idadesComAlunos = idadesCounts.keys.sorted()
        if (idadesComAlunos.isEmpty()) {
            document.close(); return
        }

        document.add(Paragraph("Distribuição por Idade e Género", fSecao).apply {
            spacingBefore = 8f; spacingAfter = 5f
        })

        val numIdades  = idadesComAlunos.size
        val numColunas = 1 + numIdades * 2 + 3

        val tbl = PdfPTable(numColunas).apply { widthPercentage = 100f }
        val widths = FloatArray(numColunas)
        widths[0] = 2.0f
        for (i in 1..(numIdades * 2)) widths[i] = 0.85f
        widths[numColunas - 3] = 1.1f
        widths[numColunas - 2] = 1.1f
        widths[numColunas - 1] = 1.2f
        tbl.setWidths(widths)

        fun header(texto: String, colspan: Int = 1, rowspan: Int = 1) = PdfPCell(
            Phrase(texto, fBold)
        ).apply {
            backgroundColor     = WHITE
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment   = Element.ALIGN_MIDDLE
            borderColor         = BLACK
            borderWidth         = 0.5f
            setPadding(5f)
            if (colspan > 1) this.colspan = colspan
            if (rowspan > 1) this.rowspan = rowspan
        }

        fun dado(texto: String, negrito: Boolean = false, colspan: Int = 1) = PdfPCell(
            Phrase(texto, if (negrito) fBold else fDado)
        ).apply {
            backgroundColor     = WHITE
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment   = Element.ALIGN_MIDDLE
            borderColor         = BLACK
            borderWidth         = 0.5f
            setPadding(5f)
            if (colspan > 1) this.colspan = colspan
        }

        // Linha 1: cabeçalho principal
        tbl.addCell(header("CLASSE", rowspan = 3))
        tbl.addCell(header("IDADE DOS ALUNOS EM ANOS", colspan = numIdades * 2))
        tbl.addCell(header("TOTAL", colspan = 3))

        // Linha 2: idades individuais
        for (idade in idadesComAlunos) {
            tbl.addCell(header(if (idade <= 9) "0$idade anos" else "$idade anos", colspan = 2))
        }
        tbl.addCell(header("H"))
        tbl.addCell(header("M"))
        tbl.addCell(header("HM"))

        // Linha 3: H / M por cada idade + colunas totais (vazias, já cobertas pelo rowspan)
        for (i in idadesComAlunos.indices) {
            tbl.addCell(header("H"))
            tbl.addCell(header("M"))
        }
        tbl.addCell(header(""))
        tbl.addCell(header(""))
        tbl.addCell(header(""))

        // Linha de dados
        tbl.addCell(dado("ALUNOS", negrito = true, colspan = 1).also { it.rowspan = 2 })
        var somaH = 0; var somaM = 0
        for (idade in idadesComAlunos) {
            val h = idadesGeneroCounts["${idade}_H"] ?: 0
            val m = idadesGeneroCounts["${idade}_M"] ?: 0
            somaH += h; somaM += m
            tbl.addCell(dado(h.toString()))
            tbl.addCell(dado(m.toString()))
        }
        tbl.addCell(dado(somaH.toString(), negrito = true))
        tbl.addCell(dado(somaM.toString(), negrito = true))
        tbl.addCell(dado((somaH + somaM).toString(), negrito = true))

        // Linha de subtotais HM
        for (idade in idadesComAlunos) {
            val h = idadesGeneroCounts["${idade}_H"] ?: 0
            val m = idadesGeneroCounts["${idade}_M"] ?: 0
            tbl.addCell(dado((h + m).toString(), negrito = true, colspan = 2))
        }
        tbl.addCell(dado(totalAlunos.toString(), negrito = true, colspan = 3))

        document.add(tbl)

        // Rodapé
        document.add(Paragraph(" ", fDado))
        document.add(Chunk(linhaSep))
        document.add(Paragraph("Caderneta  •  Documento gerado automaticamente", fRodape).apply {
            alignment = Element.ALIGN_CENTER; spacingBefore = 4f
        })

        document.close()
    }
}
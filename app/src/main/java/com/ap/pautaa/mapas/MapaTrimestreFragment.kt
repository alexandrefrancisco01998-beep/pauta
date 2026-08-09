package com.ap.pautaa.mapas

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.R
import com.ap.pautaa.databinding.FragmentMapaTrimestreBinding
import com.ap.pautaa.mapas.mapas.AproveitamentoPedagogico
import com.ap.pautaa.mapas.mapas.ClasseData
import com.ap.pautaa.mapas.mapas.DisciplinaResultado
import com.ap.pautaa.mapas.mapas.ResultadoAvaliacao
import com.ap.pautaa.repositorio.NotaRepository
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class MapaTrimestreFragment : Fragment() {

    private var _binding: FragmentMapaTrimestreBinding? = null
    private val binding get() = _binding!!

    private var turmaId   = -1L
    private var turmaNome = ""
    private var trimestre = 1



    // ── resultado calculado pelos helpers externos ─────────────────────────────
    private var classeCalculada:       ClasseData?             = null
    private var disciplinasCalculadas: List<DisciplinaResultado>? = null
    // ─── carregamento — delega nos helpers externos ───────────────────────────
// remover mtHelper
    private lateinit var alunoHelper:      AlunoHelper
    private lateinit var disciplinaHelper: DisciplinaHelper
    private lateinit var notaRepository:   NotaRepository



    private val criarPdfLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { gerarPdfNoUri(it) } }

    // ─── companion ────────────────────────────────────────────────────────────
    companion object {
        private const val ARG_TURMA_ID   = "turma_id"
        private const val ARG_TURMA_NOME = "turma_nome"
        private const val ARG_TRIMESTRE  = "trimestre"

        fun newInstance(turmaId: Long, turmaNome: String, trimestre: Int) =
            MapaTrimestreFragment().apply {
                arguments = Bundle().apply {
                    putLong(ARG_TURMA_ID, turmaId)
                    putString(ARG_TURMA_NOME, turmaNome)
                    putInt(ARG_TRIMESTRE, trimestre)
                }
            }
    }

    // ─── lifecycle ────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        turmaId   = arguments?.getLong(ARG_TURMA_ID,   -1L) ?: -1L
        turmaNome = arguments?.getString(ARG_TURMA_NOME)    ?: ""
        trimestre = arguments?.getInt(ARG_TRIMESTRE,     1) ?: 1
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMapaTrimestreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        notaRepository   = NotaRepository(requireContext())
        alunoHelper      = AlunoHelper(requireContext())
        disciplinaHelper = DisciplinaHelper(requireContext())

        binding.fabDownloadPdf.setOnClickListener {
            if (classeCalculada == null || disciplinasCalculadas == null) {
                Toast.makeText(requireContext(), "Aguarde o carregamento dos dados.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val ts       = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val nomeTrim = when (trimestre) { 1 -> "T1"; 2 -> "T2"; 3 -> "T3"; else -> "Final" }
            criarPdfLauncher.launch("MapaCompleto_${turmaNome.replace(" ", "_")}_${nomeTrim}_$ts.pdf")
        }

        carregarDados()
    }

    override fun onResume() {
        super.onResume()
        carregarDados()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }


    // em carregarDados()
    private fun carregarDados() {
        lifecycleScope.launch(Dispatchers.IO) {

            disciplinasCalculadas = ResultadoAvaliacao.calcular(
                turmaId, trimestre, alunoHelper, notaRepository, disciplinaHelper
            )

            classeCalculada = AproveitamentoPedagogico.calcular(
                turmaId, trimestre, turmaNome, alunoHelper, disciplinasCalculadas!!
            )

            withContext(Dispatchers.Main) {
                if (_binding == null) return@withContext
                construirTabelaAproveitamento(classeCalculada!!)
                construirTabelaResultado(disciplinasCalculadas!!)
            }
        }
    }

    // ─── helper de célula UI ──────────────────────────────────────────────────
    private fun celulaUI(
        ctx:     android.content.Context,
        texto:   String,
        largura: Int,
        altura:  Int = 36,
        negrito: Boolean = false,
        wrap:    Boolean = false
    ): TextView {
        fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
        return TextView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(largura), dp(altura))
            text      = texto
            textSize  = 9f
            gravity   = Gravity.CENTER
            setTypeface(null, if (negrito) Typeface.BOLD else Typeface.NORMAL)
            setTextColor(ContextCompat.getColor(ctx, R.color.color_text))
            if (wrap) { maxLines = 2; setSingleLine(false) }
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(ContextCompat.getColor(ctx, R.color.color_text_secondary))
                setStroke(1, ContextCompat.getColor(ctx, R.color.color_text_secondary))
            }
            setPadding(2, 2, 2, 2)
        }
    }

    // ─── UI: tabela Aproveitamento Pedagógico ─────────────────────────────────
    private fun construirTabelaAproveitamento(c: ClasseData) {
        val container = binding.layoutTabelaAproveitamento
        container.removeAllViews()
        val ctx = requireContext()

        fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

        val wClasse = dp(72)
        val wCol    = dp(30)
        val wPerc   = dp(38)

        val colWidths = intArrayOf(
            wClasse,
            wCol, wCol, wCol, wCol, wCol, wCol,
            wCol, wCol, wCol, wCol, wCol, wCol, wCol, wCol,
            wCol, wCol, wCol, wCol,
            wPerc, wPerc, wPerc, wPerc
        )

        val alturaHeader1 = dp(40)
        val alturaHeader2 = dp(40)
        val alturaDados   = dp(28)

        // Paleta ativa da app (ver colors.xml, Secção 2/3): accent azul para os
        // cabeçalhos de grupo, escuro para a linha de siglas, verde claro para
        // a linha de TOTAIS, e branco/divider para os dados normais.
        fun celulaFixa(
            texto:      String,
            colStart:   Int,
            colSpan:    Int     = 1,
            negrito:    Boolean = false,
            altura:     Int     = alturaDados,
            corFundoRes: Int    = R.color.celula_bg,
            corTextoRes: Int    = R.color.color_text
        ): View {
            val largura = (colStart until colStart + colSpan).sumOf { colWidths[it] }
            return TextView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(largura, altura)
                text      = texto
                textSize  = 8f
                gravity   = Gravity.CENTER
                setSingleLine(false); maxLines = 3
                setTypeface(null, if (negrito) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(ContextCompat.getColor(ctx, corTextoRes))
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(ContextCompat.getColor(ctx, corFundoRes))
                    setStroke(1, ContextCompat.getColor(ctx, R.color.color_divider))
                }
                setPadding(2, 2, 2, 2)
            }
        }

        fun lin() = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }

        // ── Linha 1 (cabeçalho de grupo) ────────────────────────────────────────
        val r1 = lin()
        r1.addView(celulaFixa("CLASSE",                   0,  1, true,  alturaHeader1, R.color.color_accent, R.color.branco))
        r1.addView(celulaFixa("MATRÍCULAS\naté 03/03",    1,  2, true,  alturaHeader1, R.color.color_accent, R.color.branco))
        r1.addView(celulaFixa("ENTRADAS\ndepois 03/03",   3,  2, true,  alturaHeader1, R.color.color_accent, R.color.branco))
        r1.addView(celulaFixa("TOTAL",                    5,  2, true,  alturaHeader1, R.color.color_accent, R.color.branco))
        r1.addView(celulaFixa("SAÍDAS depois de 03/03",   7,  8, true,  alturaHeader1, R.color.color_accent, R.color.branco))
        r1.addView(celulaFixa("AVALIADOS",               15,  2, true,  alturaHeader1, R.color.color_accent, R.color.branco))
        r1.addView(celulaFixa("POSITIVOS",               17,  2, true,  alturaHeader1, R.color.color_accent, R.color.branco))
        r1.addView(celulaFixa("% Rel.03/03\n(Aval/Mat)", 19,  2, true,  alturaHeader1, R.color.color_accent, R.color.branco))
        r1.addView(celulaFixa("% Fim\n(Pos/Aval)",       21,  2, true,  alturaHeader1, R.color.color_accent, R.color.branco))
        container.addView(r1)

        // ── Linha 2 (siglas M / HM) ──────────────────────────────────────────────
        val r2 = lin()
        r2.addView(celulaFixa("",             0,  1, false, alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("M",            1,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("HM",           2,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("M",            3,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("HM",           4,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("M",            5,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("HM",           6,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("Desist.\nM",   7,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("Desist.\nHM",  8,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("Transf.\nM",   9,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("Transf.\nHM", 10,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("Outros\nM",   11,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("Outros\nHM",  12,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("Total\nM",    13,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("Total\nHM",   14,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("M",           15,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("HM",          16,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("M",           17,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("HM",          18,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("M",           19,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("HM",          20,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("M",           21,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        r2.addView(celulaFixa("HM",          22,  1, true,  alturaHeader2, R.color.color_primary_dark, R.color.branco))
        container.addView(r2)

        // ── Linhas de dados ───────────────────────────────────────────────────
        fun linDados(classe: ClasseData, bold: Boolean) = lin().also { r ->
            val corFundo = if (bold) R.color.color_primary_light else R.color.celula_bg
            r.addView(celulaFixa(classe.nome,                      0,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.matM.toString(),           1,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.matHM.toString(),          2,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.entM.toString(),           3,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.entHM.toString(),          4,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.totalM.toString(),         5,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.totalHM.toString(),        6,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.desM.toString(),           7,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.desHM.toString(),          8,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.transM.toString(),         9,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.transHM.toString(),       10,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.outrosM.toString(),       11,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.outrosHM.toString(),      12,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.totalSaidasM.toString(),  13,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.totalSaidasHM.toString(), 14,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.avalM.toString(),         15,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.avalHM.toString(),        16,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.posM.toString(),          17,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa(classe.posHM.toString(),         18,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa("${classe.percRelM}%",           19,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa("${classe.percRelHM}%",          20,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa("${classe.percFimM}%",           21,  1, bold, corFundoRes = corFundo))
            r.addView(celulaFixa("${classe.percFimHM}%",          22,  1, bold, corFundoRes = corFundo))
        }

        container.addView(linDados(c, false))
        container.addView(linDados(c.copy(nome = "TOTAIS"), true))
    }

    // ─── UI: tabela Resultado de Avaliação ────────────────────────────────────
    private fun construirTabelaResultado(disciplinas: List<DisciplinaResultado>) {
        val container = binding.layoutTabelaResultado
        container.removeAllViews()
        if (disciplinas.isEmpty()) return

        val ctx    = requireContext()
        val wNome  = 80
        val wSub   = 36
        val hCab   = 36
        val hDados = 36

        fun lin() = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }

        val totalAvalM  = disciplinas.sumOf { it.avalM }
        val totalAvalHM = disciplinas.sumOf { it.avalHM }
        val totalPosM   = disciplinas.sumOf { it.posM }
        val totalPosHM  = disciplinas.sumOf { it.posHM }

        // ── Linha 1 ───────────────────────────────────────────────────────────
        val r1 = lin()
        r1.addView(celulaUI(ctx, "TURMA", wNome, hCab, true))
        disciplinas.forEach { d ->
            r1.addView(celulaUI(ctx, d.nome.uppercase(), wSub * 4, hCab, true, true))
        }
        r1.addView(celulaUI(ctx, "GERAL", wSub * 4, hCab, true))
        container.addView(r1)

        // ── Linha 2 ───────────────────────────────────────────────────────────
        val r2 = lin()
        r2.addView(celulaUI(ctx, "", wNome, hCab))
        repeat(disciplinas.size + 1) {
            r2.addView(celulaUI(ctx, "Avaliados",    wSub * 2, hCab, true))
            r2.addView(celulaUI(ctx, "N° Positivas", wSub * 2, hCab, true))
        }
        container.addView(r2)

        // ── Linha 3 ───────────────────────────────────────────────────────────
        val r3 = lin()
        r3.addView(celulaUI(ctx, "", wNome, hCab))
        repeat(disciplinas.size + 1) {
            listOf("M", "HM", "M", "HM").forEach { label ->
                r3.addView(celulaUI(ctx, label, wSub, hCab, true))
            }
        }
        container.addView(r3)

        // ── Linhas de dados ───────────────────────────────────────────────────
        fun linDados(
            nome:   String,
            discs:  List<DisciplinaResultado>,
            gAvalM: Int, gAvalHM: Int,
            gPosM:  Int, gPosHM:  Int,
            bold:   Boolean
        ) = lin().also { r ->
            r.addView(celulaUI(ctx, nome, wNome, hDados, bold))
            discs.forEach { d ->
                r.addView(celulaUI(ctx, d.avalM.toString(),  wSub, hDados, bold))
                r.addView(celulaUI(ctx, d.avalHM.toString(), wSub, hDados, bold))
                r.addView(celulaUI(ctx, d.posM.toString(),   wSub, hDados, bold))
                r.addView(celulaUI(ctx, d.posHM.toString(),  wSub, hDados, bold))
            }
            r.addView(celulaUI(ctx, gAvalM.toString(),  wSub, hDados, bold))
            r.addView(celulaUI(ctx, gAvalHM.toString(), wSub, hDados, bold))
            r.addView(celulaUI(ctx, gPosM.toString(),   wSub, hDados, bold))
            r.addView(celulaUI(ctx, gPosHM.toString(),  wSub, hDados, bold))
        }

        container.addView(linDados(turmaNome, disciplinas,
            totalAvalM, totalAvalHM, totalPosM, totalPosHM, false))
        container.addView(linDados("TOTAIS", disciplinas,
            totalAvalM, totalAvalHM, totalPosM, totalPosHM, true))
    }

    // ─── PDF ──────────────────────────────────────────────────────────────────
    private fun gerarPdfNoUri(uri: android.net.Uri) {
        val c     = classeCalculada       ?: return
        val discs = disciplinasCalculadas ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                requireContext().contentResolver.openOutputStream(uri)?.use { out ->
                    val document = Document(PageSize.A4.rotate())
                    document.setMargins(36f, 36f, 36f, 36f)
                    PdfWriter.getInstance(document, out)
                    document.open()

                    val anoAtual      = Calendar.getInstance().get(Calendar.YEAR)
                    val nomeTrimestre = when (trimestre) {
                        1 -> "1º Trimestre"; 2 -> "2º Trimestre"
                        3 -> "3º Trimestre"; else -> "Avaliação Final"
                    }
                    val fTitulo = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD,   BaseColor.BLACK)
                    val fSub    = Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL, BaseColor.BLACK)

                    // ── Tabela 1: Aproveitamento ──────────────────────────────
                    Paragraph("MAPA DE APROVEITAMENTO PEDAGÓGICO", fTitulo).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 4f
                        document.add(this)
                    }
                    Paragraph("Turma: $turmaNome   |   Ano Lectivo $anoAtual   |   $nomeTrimestre", fSub).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 10f
                        document.add(this)
                    }

                    val tbl1 = PdfPTable(23).apply {
                        widthPercentage = 100f
                        setWidths(floatArrayOf(
                            8f,
                            3f,3f, 3f,3f, 3f,3f,
                            3f,3f, 3f,3f, 3f,3f, 3f,3f,
                            3f,3f, 3f,3f,
                            4f,4f, 4f,4f
                        ))
                    }
                    adicionarCabecalhoPDF(tbl1)
                    adicionarLinhaDadosPDF(tbl1, c, false)
                    adicionarLinhaDadosPDF(tbl1, c.copy(nome = "TOTAIS"), true)
                    document.add(tbl1)

                    document.add(Paragraph("\n"))

                    // ── Tabela 2: Resultado ───────────────────────────────────
                    Paragraph("RESULTADO DE AVALIAÇÃO", fTitulo).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 4f
                        document.add(this)
                    }
                    Paragraph("Turma: $turmaNome   |   Ano Lectivo $anoAtual   |   $nomeTrimestre", fSub).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 10f
                        document.add(this)
                    }

                    val numCols2 = 1 + discs.size * 4 + 4
                    val tbl2 = PdfPTable(numCols2).apply {
                        widthPercentage = 100f
                        val w = FloatArray(numCols2)
                        w[0] = 6f
                        for (i in 1 until numCols2) w[i] = 2.5f
                        setWidths(w)
                    }
                    adicionarCabecalhoResultadoPDF(tbl2, discs)
                    adicionarLinhaResultadoPDF(tbl2, turmaNome, discs, false)
                    adicionarLinhaResultadoPDF(tbl2, "TOTAIS",  discs, true)
                    document.add(tbl2)

                    document.close()
                }
                withContext(Dispatchers.Main) {
                    if (_binding == null) return@withContext
                    Toast.makeText(requireContext(), "PDF gerado com sucesso.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (_binding == null) return@withContext
                    Toast.makeText(requireContext(), "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // ─── PDF: cabeçalho Aproveitamento ────────────────────────────────────────
    private fun adicionarCabecalhoPDF(table: PdfPTable) {
        val fH = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.WHITE)
        val fS = Font(Font.FontFamily.HELVETICA, 6f, Font.BOLD, BaseColor.WHITE)

        table.addCell(celula("CLASSE",                    fH, colspan=1, rowspan=2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celula("MATRÍCULAS\naté 03/03",     fH, colspan=2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celula("ENTRADAS\ndepois de 03/03", fH, colspan=2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celula("TOTAL",                     fH, colspan=2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celula("SAÍDAS depois de 03/03",    fH, colspan=8, fundo = CorPdfHeaderPrimaria))
        table.addCell(celula("AVALIADOS",                 fH, colspan=2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celula("POSITIVOS",                 fH, colspan=2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celula("% Rel.03/03\n(Aval/Mat)",   fH, colspan=2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celula("% Fim\n(Pos/Aval)",         fH, colspan=2, fundo = CorPdfHeaderPrimaria))

        listOf("M","HM","M","HM","M","HM",
            "Desist.\nM","Desist.\nHM","Transf.\nM","Transf.\nHM",
            "Outros\nM","Outros\nHM","Total\nM","Total\nHM",
            "M","HM","M","HM","M","HM","M","HM"
        ).forEach { table.addCell(celula(it, fS, fundo = CorPdfHeaderSecundaria)) }
    }

    // ─── PDF: linha dados Aproveitamento ──────────────────────────────────────
    private fun adicionarLinhaDadosPDF(table: PdfPTable, c: ClasseData, bold: Boolean) {
        val estilo = if (bold) Font.BOLD else Font.NORMAL
        val f = Font(Font.FontFamily.HELVETICA, 7f, estilo, BaseColor.BLACK)
        val fundoLinha = if (bold) CorPdfLinhaTotais else BaseColor.WHITE
        table.addCell(celula(c.nome, f, alinhamento = Element.ALIGN_LEFT, fundo = fundoLinha))
        listOf(
            c.matM, c.matHM, c.entM, c.entHM, c.totalM, c.totalHM,
            c.desM, c.desHM, c.transM, c.transHM, c.outrosM, c.outrosHM,
            c.totalSaidasM, c.totalSaidasHM, c.avalM, c.avalHM,
            c.posM, c.posHM
        ).forEach { table.addCell(celula(it.toString(), f, fundo = fundoLinha)) }
        listOf("${c.percRelM}%","${c.percRelHM}%","${c.percFimM}%","${c.percFimHM}%")
            .forEach { table.addCell(celula(it, f, fundo = fundoLinha)) }
    }

    // ─── PDF: cabeçalho Resultado ─────────────────────────────────────────────
    private fun adicionarCabecalhoResultadoPDF(table: PdfPTable, discs: List<DisciplinaResultado>) {
        val fH = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.BLACK)
        val fS = Font(Font.FontFamily.HELVETICA, 6f, Font.BOLD, BaseColor.BLACK)

        table.addCell(celula("TURMA", fH, rowspan = 3))
        discs.forEach { d -> table.addCell(celula(d.nome.uppercase(), fH, colspan = 4)) }
        table.addCell(celula("GERAL", fH, colspan = 4))

        repeat(discs.size + 1) {
            table.addCell(celula("Avaliados",       fH, colspan = 2))
            table.addCell(celula("N° de Positivas", fH, colspan = 2))
        }
        repeat(discs.size + 1) {
            listOf("M","HM","M","HM").forEach { table.addCell(celula(it, fS)) }
        }
    }

    // ─── PDF: linha Resultado ─────────────────────────────────────────────────
    private fun adicionarLinhaResultadoPDF(
        table: PdfPTable, nome: String,
        discs: List<DisciplinaResultado>, bold: Boolean
    ) {
        val estilo = if (bold) Font.BOLD else Font.NORMAL
        val f = Font(Font.FontFamily.HELVETICA, 7f, estilo, BaseColor.BLACK)
        table.addCell(celula(nome, f, alinhamento = Element.ALIGN_LEFT))
        discs.forEach { d ->
            table.addCell(celula(d.avalM.toString(),  f))
            table.addCell(celula(d.avalHM.toString(), f))
            table.addCell(celula(d.posM.toString(),   f))
            table.addCell(celula(d.posHM.toString(),  f))
        }
        table.addCell(celula(discs.sumOf { it.avalM  }.toString(), f))
        table.addCell(celula(discs.sumOf { it.avalHM }.toString(), f))
        table.addCell(celula(discs.sumOf { it.posM   }.toString(), f))
        table.addCell(celula(discs.sumOf { it.posHM  }.toString(), f))
    }

    // ─── célula PDF universal ─────────────────────────────────────────────────
    private fun celula(
        texto:       String,
        font:        Font,
        colspan:     Int = 1,
        rowspan:     Int = 1,
        alinhamento: Int = Element.ALIGN_CENTER,
        fundo:       BaseColor = BaseColor.WHITE
    ) = PdfPCell(Phrase(texto, font)).apply {
        horizontalAlignment = alinhamento
        verticalAlignment   = Element.ALIGN_MIDDLE
        this.colspan        = colspan
        this.rowspan        = rowspan
        setPadding(3f)
        backgroundColor     = fundo
        borderWidth         = 0.5f
        borderColor         = BaseColor.BLACK
    }
}

// ── Cores do PDF (iText) — paleta ativa da app (ver colors.xml, Secção 2/3) ──
private val CorPdfHeaderPrimaria = BaseColor(0x34, 0x98, 0xDB)   // color_accent #3498DB
private val CorPdfHeaderSecundaria = BaseColor(0x0D, 0x17, 0x17) // color_primary_dark #0D1717
private val CorPdfLinhaTotais = BaseColor(0xE8, 0xF5, 0xE9)      // color_primary_light #E8F5E9
package com.ap.pautaa.notas

import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.MenuHost
import androidx.core.view.MenuProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.CircularProgressView
import com.ap.pautaa.F
import com.ap.pautaa.MTHelper
import com.ap.pautaa.NotaResumoDialog
import com.ap.pautaa.R
import com.ap.pautaa.repositorio.NotaRepository
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Document
import com.itextpdf.text.Element
import com.itextpdf.text.Font
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.Phrase
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.Collator
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.round

class LancamentoRapidoFragment : Fragment() {

    companion object {
        private const val ARG_TURMA_ID      = "TURMA_ID"
        private const val ARG_DISCIPLINA_ID = "DISCIPLINA_ID"
        private const val ARG_NOME          = "nome"

        fun newInstance(turmaId: Long, disciplinaId: Long, disciplinaNome: String) =
            LancamentoRapidoFragment().apply {
                arguments = Bundle().apply {
                    putLong(ARG_TURMA_ID, turmaId)
                    putLong(ARG_DISCIPLINA_ID, disciplinaId)
                    putString(ARG_NOME, disciplinaNome)
                }
            }
    }

    private lateinit var notaRepository: NotaRepository
    private lateinit var notasCache: NotasCache
    private lateinit var mtHelper: MTHelper
    private lateinit var alunoHelper: AlunoHelper
    private lateinit var alunosList: List<Aluno>

    private var turmaId: Long = -1L
    private var disciplinaId: Long = -1L
    private var disciplinaNome: String = ""

    private var trimestreSelecionado: Int = 1   // 1, 2 ou 3
    private var campoSelecionado: Int     = 0   // offset dentro do trimestre: 0,1,2,4

    // índices actuais dos dropdowns — para evitar recarregamentos duplos no arranque
    private var indexTrimestre: Int = 0
    private var indexCampo: Int     = 0

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: LancamentoRapidoAdapter
    private lateinit var loadingView: View
    private lateinit var tabelaView: View

    // ── MaterialAutoCompleteTextView (declaradas aqui para acesso no listener) ──
    private lateinit var autoTrimestre: MaterialAutoCompleteTextView
    private lateinit var autoCampo: MaterialAutoCompleteTextView

    private val fmt      = DecimalFormat("#0.0")
    private val collator = Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY }

    // offsets dentro do trimestre: ACS1=0, ACS2=1, ACS3=2, AT=4
    private val campoOffsets = listOf(0, 1, 2, 4)

    // ── exportação ───────────────────────────────────────────────────
    private var bytesPendentes: ByteArray? = null

    private val escolherLocalPdf = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { exportarPdfParaUri(it) } }

    private val escolherLocalExcel = registerForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri -> uri?.let { gravarBytesNoUri(it, bytesPendentes, "Excel") }; bytesPendentes = null }

    private val escolherLocalWord = registerForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    ) { uri -> uri?.let { gravarBytesNoUri(it, bytesPendentes, "Word") }; bytesPendentes = null }

    // ════════════════════════════════════════════════════════════════
    // LIFECYCLE
    // ════════════════════════════════════════════════════════════════
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        turmaId        = arguments?.getLong(ARG_TURMA_ID, -1L) ?: -1L
        disciplinaId   = arguments?.getLong(ARG_DISCIPLINA_ID, -1L) ?: -1L
        disciplinaNome = arguments?.getString(ARG_NOME) ?: "Disciplina"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.activity_lancamento_rapido, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (turmaId == -1L || disciplinaId == -1L) {
            Toast.makeText(requireContext(), getString(R.string.erro_ao_carregar_a_turma_ou_disciplina), Toast.LENGTH_SHORT).show()
            parentFragmentManager.popBackStack()
            return
        }

        // ── Registo do menu (formulla / exportar) ─────────────────────
        val menuHost: MenuHost = requireActivity()
        menuHost.addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.menu_notas, menu)
                menu.findItem(R.id.modo_rapido)?.isVisible = false
            }

            override fun onMenuItemSelected(item: MenuItem): Boolean {
                when (item.itemId) {
                    R.id.formulla -> {
                        val popup = PopupMenu(requireContext(), view.findViewById(R.id.btnFecharLancamento))
                        popup.menu.add("Ensino Primário")
                        popup.menu.add("Ensino Secundário")
                        popup.setOnMenuItemClickListener {
                            startActivity(Intent(requireContext(), F::class.java)); true
                        }
                        popup.show(); return true
                    }
                    R.id.action_export_pdf -> {
                        val popup = PopupMenu(requireContext(), view.findViewById(R.id.btnFecharLancamento))
                        popup.menuInflater.inflate(R.menu.menu_exportar, popup.menu)
                        popup.setOnMenuItemClickListener { sub ->
                            when (sub.itemId) {
                                R.id.action_pdf -> {
                                    escolherLocalPdf.launch(
                                        "Caderneta${disciplinaNome.replace(" ", "")}_${System.currentTimeMillis()}.pdf"
                                    ); true
                                }
                                R.id.action_word  -> { baixarCadernetaRemota("docx"); true }
                                R.id.action_excel -> { baixarCadernetaRemota("xlsx"); true }
                                else -> false
                            }
                        }
                        popup.show(); return true
                    }
                }
                return false
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)

        // ── Botão fechar ──────────────────────────────────────────────
        view.findViewById<ImageButton>(R.id.btnFecharLancamento).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        notaRepository = NotaRepository(requireContext())
        notasCache     = NotasCache(notaRepository)
        mtHelper       = MTHelper(requireContext())
        alunoHelper    = AlunoHelper(requireContext())

        alunosList = alunoHelper.getAlunosByTurma(turmaId)
            .sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }

        loadingView  = view.findViewById(R.id.loadingIndicator)
        tabelaView   = view.findViewById(R.id.tabelaContainer)
        recyclerView = view.findViewById(R.id.recyclerLancamento)

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.setHasFixedSize(false)
        recyclerView.itemAnimator  = null

        // ── MaterialAutoCompleteTextView — Trimestre ─────────────────
        autoTrimestre = view.findViewById(R.id.spinnerTrimestre)
        val itensTrimestre = listOf("1º Trimestre", "2º Trimestre", "3º Trimestre")
        val adapterTrimestre = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            itensTrimestre
        )
        autoTrimestre.setAdapter(adapterTrimestre)
        autoTrimestre.setText(itensTrimestre[0], false)   // valor inicial sem disparar filtro

        // ── MaterialAutoCompleteTextView — Campo ─────────────────────
        autoCampo = view.findViewById(R.id.spinnerCampo)
        val itensCampo = listOf("1ºACS", "2ºACS", "3ºACS", "AT")
        val adapterCampo = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            itensCampo
        )
        autoCampo.setAdapter(adapterCampo)
        autoCampo.setText(itensCampo[0], false)

        // ── Listeners de selecção ─────────────────────────────────────
        autoTrimestre.setOnItemClickListener { _, _, position, _ ->
            if (position != indexTrimestre) {
                indexTrimestre       = position
                trimestreSelecionado = position + 1
                recarregar(view)
            }
        }

        autoCampo.setOnItemClickListener { _, _, position, _ ->
            if (position != indexCampo) {
                indexCampo       = position
                campoSelecionado = campoOffsets[position]
                recarregar(view)
            }
        }

        montarCabecalho(view)
        recarregar(view)
    }

    // ════════════════════════════════════════════════════════════════
    // RECARREGAR — troca trimestre ou campo
    // ════════════════════════════════════════════════════════════════
    private fun recarregar(root: View) {
        loadingView.visibility = View.VISIBLE
        tabelaView.visibility  = View.GONE

        viewLifecycleOwner.lifecycleScope.launch {
            notasCache.preCarregar(alunosList.map { it.id }, disciplinaId)

            val base = (trimestreSelecionado - 1) * 6  // offset do trimestre

            adapter = LancamentoRapidoAdapter(
                context          = requireContext(),
                alunos           = alunosList,
                cache            = notasCache,
                base             = base,
                campoOffset      = campoSelecionado,
                disciplinaId     = disciplinaId,
                fmt              = fmt,
                scope            = viewLifecycleOwner.lifecycleScope,
                onResumoClick    = { aluno -> mostrarResumo(aluno) },
                onSave           = { alunoId, campo, valor ->
                    notasCache.set(alunoId, disciplinaId, campo, valor)
                },
                onMTAtualizada   = { alunoId, nome, mt ->
                    mtHelper.atualizarMTTrimestre(
                        alunoId, nome, turmaId, disciplinaId,
                        disciplinaNome, trimestreSelecionado, mt
                    )
                }
            )
            recyclerView.adapter   = adapter
            loadingView.visibility = View.GONE
            tabelaView.visibility  = View.VISIBLE
        }
    }

    // ════════════════════════════════════════════════════════════════
    // CABEÇALHO
    // ════════════════════════════════════════════════════════════════
    private fun montarCabecalho(root: View) {
        val header = root.findViewById<LinearLayout>(R.id.headerContainer)
        header.removeAllViews()

        val wNum  = dp(52)
        val wNome = dp(0)
        val wCell = dp(80)
        val h     = dp(40)

        val linha = LinearLayout(requireContext()).apply {
            orientation  = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        fun cel(txt: String, w: Int, peso: Float = 0f) = TextView(requireContext()).apply {
            text = txt
            gravity = Gravity.CENTER
            setTypeface(ResourcesCompat.getFont(requireContext(),
                R.font.din_next_for_duolingo_bold), Typeface.BOLD)
            setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text))
            textSize = 12f
            setPadding(dp(4), dp(8), dp(4), dp(8))
            setBackgroundResource(R.drawable.top)
            layoutParams = if (peso > 0f)
                LinearLayout.LayoutParams(w, h, peso)
            else
                LinearLayout.LayoutParams(w, h)
        }

        linha.addView(cel("Nº",    wNum))
        linha.addView(cel("Nome",  wNome, 1f))
        linha.addView(cel("Nota",  wCell))
        header.addView(linha)
    }

    // ════════════════════════════════════════════════════════════════
    // RESUMO
    // ════════════════════════════════════════════════════════════════
    private fun mostrarResumo(aluno: Aluno) {
        val notasMap = notasCache.getAluno(aluno.id)
        NotaResumoDialog(
            context = requireContext(),
            aluno = aluno,
            notasMap = notasMap,
            mediaFormatada = fmt
        ).show()
    }

    // ════════════════════════════════════════════════════════════════
    // EXPORTAÇÃO PDF
    // ════════════════════════════════════════════════════════════════
    private fun exportarPdfParaUri(uri: Uri) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val document = Document(PageSize.A4.rotate())
                    requireContext().contentResolver.openOutputStream(uri)?.use { out ->
                        PdfWriter.getInstance(document, out)
                        document.open()
                        val titleFont =
                            Font(Font.FontFamily.HELVETICA, 18f, Font.BOLD, BaseColor(0, 102, 204))
                        document.add(Paragraph("Notas — $disciplinaNome", titleFont).apply {
                            alignment = Element.ALIGN_CENTER; spacingAfter = 20f
                        })
                        val table = PdfPTable(21).apply { widthPercentage = 100f }
                        val widths = FloatArray(21).also { w ->
                            w[0] = 0.7f; w[1] = 3.5f
                            for (i in 2..19) w[i] = 0.8f; w[20] = 1.2f
                        }
                        table.setWidths(widths)
                        val hFont  = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, BaseColor.WHITE)
                        val shFont = Font(Font.FontFamily.HELVETICA, 8f,  Font.BOLD, BaseColor.WHITE)
                        val nFont  = Font(Font.FontFamily.HELVETICA, 8f,  Font.NORMAL)
                        val bFont  = Font(Font.FontFamily.HELVETICA, 8f,  Font.BOLD)
                        fun cell(text: String, font: Font, bg: BaseColor, rs: Int = 1, cs: Int = 1) =
                            PdfPCell(Phrase(text, font)).apply {
                                backgroundColor = bg; horizontalAlignment = Element.ALIGN_CENTER
                                verticalAlignment = Element.ALIGN_MIDDLE; rowspan = rs; colspan = cs
                                paddingTop = 8f; paddingBottom = 8f
                            }
                        table.addCell(cell("Nº",    hFont, BaseColor(44,62,80), rs=2))
                        table.addCell(cell("Aluno", hFont, BaseColor(44,62,80), rs=2))
                        repeat(3) { i -> table.addCell(cell("${i+1}º Trimestre", hFont, BaseColor(52,152,219), cs=6)) }
                        table.addCell(cell("MF", hFont, BaseColor(44,62,80), rs=2))
                        repeat(3) {
                            listOf("1ºACS","2ºACS","3ºACS","MACS","AT","MT").forEach { c ->
                                table.addCell(PdfPCell(Phrase(c, shFont)).apply {
                                    backgroundColor = BaseColor(41,128,185)
                                    horizontalAlignment = Element.ALIGN_CENTER
                                    verticalAlignment = Element.ALIGN_MIDDLE
                                    paddingTop = 5f; paddingBottom = 5f
                                })
                            }
                        }
                        for ((index, aluno) in alunosList.withIndex()) {
                            val notas = notasCache.getAluno(aluno.id)
                            table.addCell(PdfPCell(Phrase("${index+1}", nFont)).apply {
                                horizontalAlignment = Element.ALIGN_CENTER
                                backgroundColor = BaseColor(240,240,240)
                                paddingTop = 5f; paddingBottom = 5f
                            })
                            table.addCell(PdfPCell(Phrase(aluno.nome, nFont)).apply {
                                horizontalAlignment = Element.ALIGN_LEFT
                                backgroundColor = BaseColor(240,240,240)
                                paddingLeft = 5f; paddingTop = 5f; paddingBottom = 5f
                            })
                            for (i in 0..17) {
                                val nota = notas[i] ?: ""
                                val isCalc = i % 6 == 3 || i % 6 == 5
                                table.addCell(PdfPCell(Phrase(nota, if (isCalc) bFont else nFont)).apply {
                                    horizontalAlignment = Element.ALIGN_CENTER
                                    backgroundColor = if (isCalc) BaseColor(225,225,225) else BaseColor.WHITE
                                    paddingTop = 5f; paddingBottom = 5f
                                })
                            }
                            val mts = listOf(5,11,17).mapNotNull { notas[it]?.replace(",",".")?.toFloatOrNull() }
                            val (ms, tc) = if (mts.isNotEmpty()) {
                                val m = mts.average().toFloat()
                                fmt.format(m) to (if (m < 10f) BaseColor.RED else BaseColor(0,128,0))
                            } else "-" to BaseColor.BLACK
                            table.addCell(PdfPCell(Phrase(ms, Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, tc))).apply {
                                horizontalAlignment = Element.ALIGN_CENTER
                                backgroundColor = BaseColor(225,225,225)
                                paddingTop = 5f; paddingBottom = 5f
                            })
                        }
                        document.add(table); document.close()
                    }
                }
                Toast.makeText(requireContext(), getString(R.string.pdf_exportado_com_sucesso), Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Erro: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun baixarCadernetaRemota(formato: String) {
        val ext  = if (formato == "xlsx") "xlsx" else "docx"
        val nome = "Caderneta_${disciplinaNome.replace(" ","_")}_${
            SimpleDateFormat("ddMMyyyy", Locale.getDefault()).format(Date())}.$ext"
        Toast.makeText(requireContext(), "A gerar $ext…", Toast.LENGTH_SHORT).show()
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val payload = alunosList.map { aluno ->
                    val notas = notasCache.getAluno(aluno.id)
                    hashMapOf("nome" to aluno.nome, "notas" to (0..17).map { notas[it] ?: "" })
                }
                val result = Firebase.functions.getHttpsCallable("gerarCaderneta")
                    .call(hashMapOf("alunos" to payload, "disciplina" to disciplinaNome,
                        "turma" to turmaId.toString(), "formato" to formato)).await()
                @Suppress("UNCHECKED_CAST")
                bytesPendentes = android.util.Base64.decode(
                    (result.getData() as Map<String,Any>)["base64"] as String, android.util.Base64.DEFAULT)
                if (formato == "xlsx") escolherLocalExcel.launch(nome) else escolherLocalWord.launch(nome)
            } catch (e: Exception) {
                bytesPendentes = null
                Toast.makeText(requireContext(), "Erro: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun gravarBytesNoUri(uri: Uri, bytes: ByteArray?, tipo: String) {
        if (bytes == null) return
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    requireContext().contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }
                Toast.makeText(requireContext(), "$tipo guardado!", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Erro: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()
}
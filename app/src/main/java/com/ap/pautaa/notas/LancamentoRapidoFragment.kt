package com.ap.pautaa.notas

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.MenuHost
import androidx.core.view.MenuProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.F
import com.ap.pautaa.MTHelper
import com.ap.pautaa.R
import com.ap.pautaa.repositorio.NotaRepository
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale

/**
 * Ecrã de Lançamento Rápido — Fragment separado, aberto por cima da
 * NotaActivity (fragmentOverlay), como no design original. O corpo é um
 * ComposeView (LancamentoRapidoScreen) envolvido em [PautaaTheme].
 *
 * A exportação (PDF/Word/Excel) foi extraída para [CadernetaExporter],
 * partilhada com a [NotaActivity] — deixou de estar duplicada aqui.
 */
class LancamentoRapidoFragment : Fragment() {

    companion object {
        private const val ARG_TURMA_ID = "TURMA_ID"
        private const val ARG_DISCIPLINA_ID = "DISCIPLINA_ID"
        private const val ARG_NOME = "nome"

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
    private lateinit var store: NotasStore
    private lateinit var exportador: CadernetaExporter

    private var turmaId: Long = -1L
    private var disciplinaId: Long = -1L
    private var disciplinaNome: String = ""

    private val collator = Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY }

    // ── exportação ───────────────────────────────────────────────────
    private var bytesPendentes: ByteArray? = null

    private val escolherLocalPdf = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { exportarPdf(it) } }

    private val escolherLocalExcel = registerForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri -> uri?.let { gravarPendentes(it, "Excel") } }

    private val escolherLocalWord = registerForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    ) { uri -> uri?.let { gravarPendentes(it, "Word") } }

    // ════════════════════════════════════════════════════════════════
    // LIFECYCLE
    // ════════════════════════════════════════════════════════════════
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        turmaId = arguments?.getLong(ARG_TURMA_ID, -1L) ?: -1L
        disciplinaId = arguments?.getLong(ARG_DISCIPLINA_ID, -1L) ?: -1L
        disciplinaNome = arguments?.getString(ARG_NOME) ?: "Disciplina"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (turmaId == -1L || disciplinaId == -1L) {
            Toast.makeText(requireContext(), getString(R.string.erro_ao_carregar_a_turma_ou_disciplina), Toast.LENGTH_SHORT).show()
            parentFragmentManager.popBackStack()
            return
        }

        // ── Registo do menu (fórmula / exportar) ──────────────────────
        val menuHost: MenuHost = requireActivity()
        menuHost.addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.menu_notas, menu)
                menu.findItem(R.id.modo_rapido)?.isVisible = false
            }

            override fun onMenuItemSelected(item: MenuItem): Boolean {
                when (item.itemId) {
                    R.id.formulla -> {
                        val popup = PopupMenu(requireContext(), view)
                        popup.menu.add("Ensino Primário")
                        popup.menu.add("Ensino Secundário")
                        popup.setOnMenuItemClickListener {
                            startActivity(Intent(requireContext(), F::class.java)); true
                        }
                        popup.show(); return true
                    }
                    R.id.action_export_pdf -> {
                        val popup = PopupMenu(requireContext(), view)
                        popup.menuInflater.inflate(R.menu.menu_exportar, popup.menu)
                        popup.setOnMenuItemClickListener { sub ->
                            when (sub.itemId) {
                                R.id.action_pdf -> { escolherLocalPdf.launch(exportador.nomeArquivoPdf()); true }
                                R.id.action_word -> { baixarCadernetaRemota("docx"); true }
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

        notaRepository = NotaRepository(requireContext())
        notasCache = NotasCache(notaRepository)
        mtHelper = MTHelper(requireContext())
        alunoHelper = AlunoHelper(requireContext())
        store = NotasStore(notasCache, disciplinaId, viewLifecycleOwner.lifecycleScope)
        exportador = CadernetaExporter(
            context = requireContext(),
            notasCache = notasCache,
            alunosList = { alunosList },
            disciplinaNome = { disciplinaNome },
            turmaId = { turmaId }
        )

        alunosList = alunoHelper.getAlunosByTurma(turmaId)
            .sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }

        // Uma única pré-carga — trocar trimestre/campo não recarrega nada.
        viewLifecycleOwner.lifecycleScope.launch {
            store.carregar(alunosList.map { it.id })
        }

        (view as ComposeView).setContent {
            PautaaTheme {
                LancamentoRapidoScreen(
                    alunos = alunosList,
                    store = store,
                    onMTAtualizada = { alunoId, nome, tri, mt ->
                        mtHelper.atualizarMTTrimestre(
                            alunoId, nome, turmaId, disciplinaId, disciplinaNome, tri, mt
                        )
                    }
                )
            }
        }
    }

    // ════════════════════════════════════════════════════════════════
    // EXPORTAÇÃO — delega em CadernetaExporter (partilhado com NotaActivity)
    // ════════════════════════════════════════════════════════════════
    private fun exportarPdf(uri: Uri) {
        viewLifecycleOwner.lifecycleScope.launch {
            exportador.exportarPdf(uri)
                .onSuccess {
                    Toast.makeText(requireContext(), getString(R.string.pdf_exportado_com_sucesso), Toast.LENGTH_LONG).show()
                }
                .onFailure { e ->
                    Toast.makeText(requireContext(), "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun baixarCadernetaRemota(formato: String) {
        val ext = if (formato == "xlsx") "xlsx" else "docx"
        Toast.makeText(requireContext(), "A gerar $ext…", Toast.LENGTH_SHORT).show()
        viewLifecycleOwner.lifecycleScope.launch {
            exportador.gerarCadernetaRemota(formato)
                .onSuccess { bytes ->
                    bytesPendentes = bytes
                    val nome = exportador.nomeArquivoRemoto(formato)
                    if (formato == "xlsx") escolherLocalExcel.launch(nome) else escolherLocalWord.launch(nome)
                }
                .onFailure { e ->
                    bytesPendentes = null
                    Toast.makeText(requireContext(), "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun gravarPendentes(uri: Uri, tipo: String) {
        val bytes = bytesPendentes ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            exportador.gravarBytes(uri, bytes)
                .onSuccess {
                    Toast.makeText(requireContext(), "$tipo guardado!", Toast.LENGTH_LONG).show()
                }
                .onFailure { e ->
                    Toast.makeText(requireContext(), "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                }
            bytesPendentes = null
        }
    }
}

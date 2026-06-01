package com.ap.pautaa.sala

import com.ap.pautaa.configuracoes.BaseFragment
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.airbnb.lottie.LottieAnimationView
import com.ap.pautaa.R
import com.ap.pautaa.foto.DialogImportarFoto
import com.google.android.material.chip.Chip
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class SalaAlunosListaFragment : BaseFragment(), DialogImportarFoto.ImportListener {

    // ── Views ──────────────────────────────────────────────────
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyStateContainer: FrameLayout
    private lateinit var lottieEmptyState: LottieAnimationView
    private lateinit var txtEmptyState: TextView


    // ── Estado ─────────────────────────────────────────────────
    private lateinit var alunoAdapter: AlunoAdapter
    private val alunoList: MutableList<Aluno> = mutableListOf()
    private var salaId: String = ""
    private var isScrollVisible = true

    // ── Firebase ───────────────────────────────────────────────
    private val firestore = FirebaseFirestore.getInstance()
    private val auth      = FirebaseAuth.getInstance()

    // ── SAF ────────────────────────────────────────────────────
    private lateinit var createDocumentLauncher: ActivityResultLauncher<String>

    companion object {
        private const val ARG_SALA_ID = "SALA_ID"

        fun newInstance(salaId: String) = SalaAlunosListaFragment().apply {
            arguments = Bundle().apply { putString(ARG_SALA_ID, salaId) }
        }
    }

    // ── Interface para Activity ────────────────────────────────
    interface OnTotalAlunosChangedListener {
        fun onTotalAlunosChanged(total: Int)
    }

    // ── Ciclo de vida ──────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        salaId = arguments?.getString(ARG_SALA_ID) ?: ""
        createDocumentLauncher = registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/pdf")
        ) { uri ->
            uri?.let {
                if (::alunoAdapter.isInitialized) alunoAdapter.handleSafResult(it)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_alunos_list, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initViews(view)
        setupRecyclerView()
        setupScrollListener()
        setupEmptyState()
        carregarAlunos()
    }

    override fun onDestroyView() {
        super.onDestroyView()

    }

    // ── Init ───────────────────────────────────────────────────

    private fun initViews(view: View) {
        recyclerView           = view.findViewById(R.id.recyclerView)
        emptyStateContainer    = view.findViewById(R.id.empty_state_container)
        lottieEmptyState       = view.findViewById(R.id.lottie_empty_state)
        txtEmptyState          = view.findViewById(R.id.txt_empty_state)

        view.findViewById<View>(R.id.btn_show_totals)?.visibility = View.GONE
        view.findViewById<View>(R.id.btn_show_orfaos)?.visibility = View.GONE
        view.findViewById<View>(R.id.cb_deficiencia)?.visibility  = View.GONE
        view.findViewById<View>(R.id.alunospdf)?.visibility       = View.GONE
        view.findViewById<View>(R.id.total_container)?.visibility = View.GONE
        view.findViewById<View>(R.id.btn_close_stats)?.visibility = View.GONE
    }

    private fun setupRecyclerView() {
        alunoAdapter = AlunoAdapter(
            requireContext(),
            alunoList,
            0L,
            { aluno -> deleteAluno(aluno) },
            { aluno -> editAluno(aluno) }
        )
        alunoAdapter.setCreateDocumentLauncher(createDocumentLauncher)
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter       = alunoAdapter
    }

    // ── Dados (Firestore) ──────────────────────────────────────

    private fun carregarAlunos() {
        if (salaId.isEmpty()) return

        firestore.collection("salas")
            .document(salaId)
            .collection("alunos")
            .orderBy("nome")
            .addSnapshotListener { snapshot, error ->
                if (!isAdded) return@addSnapshotListener
                if (error != null || snapshot == null) return@addSnapshotListener

                alunoList.clear()
                for (doc in snapshot.documents) {
                    alunoList.add(
                        Aluno(
                            id               = doc.id.hashCode().toLong(),
                            nome             = doc.getString("nome") ?: continue,
                            idade            = doc.getLong("idade")?.toInt() ?: 0,
                            genero           = doc.getString("genero") ?: "M",
                            disciplinaId     = 0L,
                            turmaId          = 0L,
                            numero           = 0,
                            temDeficiencia   = doc.getBoolean("temDeficiencia") ?: false,
                            tipoDeficiencia  = doc.getString("tipoDeficiencia") ?: "",
                            ehOrfao          = doc.getBoolean("ehOrfao") ?: false,
                            tipoOrfao        = doc.getString("tipoOrfao") ?: "",
                            media            = 0.0,
                            notas            = MutableList(12) { null },
                            codigoUnicoAluno = null,
                            firestoreId      = doc.id
                        )
                    )
                }

                alunoAdapter.syncOriginalList()
                alunoAdapter.notifyDataSetChanged()
                setupEmptyState()
                notificarTotalActivity()
            }
    }

    private fun deleteAluno(aluno: Aluno) {
        val fid = aluno.firestoreId ?: return
        firestore.collection("salas")
            .document(salaId)
            .collection("alunos")
            .document(fid)
            .delete()
    }

    private fun editAluno(aluno: Aluno) {
        if (!isAdded || childFragmentManager.isStateSaved) return
        DialogEditAluno(
            context        = requireContext(),
            salaId         = salaId,
            aluno          = aluno,
            alunoList      = alunoList,
            alunoAdapter   = alunoAdapter,
            onAlunoUpdated = { notificarTotalActivity() }
        ).show(childFragmentManager, "EditAluno")
    }

    // ── ImportListener ─────────────────────────────────────────

    override fun onNomesImportados(nomes: List<String>) {
        // Tratado por onNomesComGeneroImportados — não é necessário aqui
    }

    override fun onNomesComGeneroImportados(nomes: List<Pair<String, String>>) {
        val user = auth.currentUser ?: return

        nomes.forEach { (nome, genero) ->
            val dados = hashMapOf(
                "nome"            to nome,
                "genero"          to genero.ifEmpty { "M" },
                "idade"           to 0,
                "temDeficiencia"  to false,
                "tipoDeficiencia" to "",
                "ehOrfao"         to false,
                "tipoOrfao"       to "",
                "criadoPor"       to user.uid,
                "dataCriacao"     to Timestamp.now()
            )
            firestore.collection("salas")
                .document(salaId)
                .collection("alunos")
                .add(dados)
            // snapshotListener actualiza a lista automaticamente
        }
    }

    // ── Empty state ────────────────────────────────────────────

    fun setupEmptyState() {
        if (!isAdded) return
        if (alunoList.isEmpty()) {
            recyclerView.visibility        = View.GONE
            emptyStateContainer.visibility = View.VISIBLE
            lottieEmptyState.playAnimation()
            txtEmptyState.text = getString(R.string.no_students_found)
        } else {
            recyclerView.visibility        = View.VISIBLE
            emptyStateContainer.visibility = View.GONE
            lottieEmptyState.pauseAnimation()
        }
    }

    // ── Scroll ─────────────────────────────────────────────────

    private fun setupScrollListener() {
        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val lm  = recyclerView.layoutManager as? LinearLayoutManager ?: return
                val pos = lm.findFirstVisibleItemPosition()

                if (pos != RecyclerView.NO_POSITION && alunoList.isNotEmpty()) {
                    val letra = alunoList.getOrNull(pos)
                        ?.nome?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: return

                }

                if (dy > 0 && isScrollVisible)       hideButtons()
                else if (dy < 0 && !isScrollVisible) showButtons()
            }
        })
    }


    private fun hideButtons() {
        isScrollVisible = false
   }

    private fun showButtons() {
        isScrollVisible = true

    }

    // ── API pública para a Activity ────────────────────────────

    fun filterTodos()                { alunoAdapter.clearFilter() }
    fun filterByQuery(query: String) { alunoAdapter.filterByName(query) }

    fun onFabClick() {
        if (!isAdded || childFragmentManager.isStateSaved) return
        DialogAddAluno(
            context      = requireContext(),
            salaId       = salaId,
            alunoList    = alunoList,
            alunoAdapter = alunoAdapter,
            onAlunoAdded = { setupEmptyState(); notificarTotalActivity() }
        ).show(childFragmentManager, "AddAluno")
    }

    fun onEfabClick() {
        if (!isAdded || childFragmentManager.isStateSaved) return
        DialogImportarFoto.newInstance(
            disciplinaId = 0L,
            listener     = this
        ).show(childFragmentManager, "DialogImportarFoto")
    }

    fun exportarPdf(filtro: String) {
        alunoAdapter.openPdfExportActivity()
    }

    // ── Dados para sub-fragmentos ──────────────────────────────

    data class IdadesBundles(
        val totalHomens: Int,
        val totalMulheres: Int,
        val totalAlunos: Int,
        val idadesBundle: Bundle,
        val idadesGeneroBundle: Bundle
    )

    fun buildIdadesBundles(): IdadesBundles {
        val idadesBundle       = Bundle()
        val idadesGeneroBundle = Bundle()

        alunoList.forEach { aluno ->
            val idade = aluno.idade
            if (idade in 5..60) {
                idadesBundle.putInt(
                    idade.toString(),
                    idadesBundle.getInt(idade.toString(), 0) + 1
                )
                val key = if (aluno.genero == "H") "${idade}_H" else "${idade}_M"
                idadesGeneroBundle.putInt(key, idadesGeneroBundle.getInt(key, 0) + 1)
            }
        }

        return IdadesBundles(
            totalHomens        = alunoList.count { it.genero == "H" },
            totalMulheres      = alunoList.count { it.genero != "H" },
            totalAlunos        = alunoList.size,
            idadesBundle       = idadesBundle,
            idadesGeneroBundle = idadesGeneroBundle
        )
    }

    fun getOrfaosHomensIds(): ArrayList<Long> =
        ArrayList(alunoList.filter { it.ehOrfao && it.genero == "H" }.map { it.id })

    fun getOrfaosMulheresIds(): ArrayList<Long> =
        ArrayList(alunoList.filter { it.ehOrfao && it.genero != "H" }.map { it.id })

    // ── Utilitário ─────────────────────────────────────────────

    private fun notificarTotalActivity() {
        (activity as? OnTotalAlunosChangedListener)?.onTotalAlunosChanged(alunoList.size)
    }
}



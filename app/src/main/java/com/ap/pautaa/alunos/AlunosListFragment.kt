
package com.ap.pautaa.alunos

import com.ap.pautaa.configuracoes.BaseFragment
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.os.Bundle
import android.preference.PreferenceManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ImageView
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.airbnb.lottie.LottieAnimationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.floatingactionbutton.FloatingActionButton
import uk.co.samuelwall.materialtaptargetprompt.MaterialTapTargetPrompt
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.Toolbar
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoActivity
import com.ap.pautaa.AlunoAdapter
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.DialogAddAluno
import com.ap.pautaa.DialogEditAluno
import com.ap.pautaa.R
import com.ap.pautaa.foto.DialogImportarFoto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

class AlunosListaFragment : BaseFragment(), DialogImportarFoto.ImportListener {

    //  Collator 
    private val collator = Collator.getInstance(Locale("pt", "MZ")).apply {
        strength = Collator.PRIMARY
    }

    private fun ordenarLista() {
        alunoList.sortWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }
    }

    //  Views 
    private lateinit var fab: FloatingActionButton
    private lateinit var btnShowTotals: MaterialButton
    private lateinit var btnShowOrfaos: MaterialButton
    private lateinit var recyclerView: RecyclerView
    private lateinit var totalHomens: TextView
    private lateinit var totalMulheres: TextView
    private lateinit var totalAlunos: TextView
    private lateinit var totalContainer: NestedScrollView
    private lateinit var currentLetterIndicator: Chip
    private lateinit var emptyStateContainer: FrameLayout
    private lateinit var lottieEmptyState: LottieAnimationView
    private lateinit var txtEmptyState: TextView
    private lateinit var btnCloseStats: MaterialButton
    private lateinit var idadeContainer: LinearLayout
    private lateinit var btnShowDeficiencia: MaterialButton
    private lateinit var alunospdfButton: ImageView
    private lateinit var toolbar: Toolbar

    //  Estado 
    private lateinit var alunoAdapter: AlunoAdapter
    private lateinit var alunoHelper: AlunoHelper
    private var alunoList: MutableList<Aluno> = mutableListOf()
    private var disciplinaId: Long = 0
    private var nomeClasse: String = ""
    private var isVisible = true
    private lateinit var createDocumentLauncher: ActivityResultLauncher<String>

    companion object {
        private const val ARG_TURMA_ID = "TURMA_ID"

        fun newInstance(turmaId: Long): AlunosListaFragment {
            return AlunosListaFragment().apply {
                arguments = Bundle().apply { putLong(ARG_TURMA_ID, turmaId) }
            }
        }
    }

    //  ImportListener 
    override fun onNomesComGeneroImportados(nomes: List<Pair<String, String>>) {
        handleMassAddComGenero(nomes)
    }

    override fun onNomesImportados(nomes: List<String>) {
        handleMassAddComGenero(nomes.map { Pair(it, "") })
    }

    //  Ciclo de vida 
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupSAFLauncher()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_alunos_list, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        try {
            initializeViews(view)
            initializeHelpers()
            setupRecyclerView()
            alunoAdapter.setCreateDocumentLauncher(createDocumentLauncher)
            setupButtonClickListeners()
            setupFabButton()
            setupScrollListener()
            setupEmptyState()
            retornarTotalAlunos()
        } catch (e: Exception) {
            e.printStackTrace()
            parentFragmentManager.popBackStack()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (::currentLetterIndicator.isInitialized) {
            currentLetterIndicator.removeCallbacks(hideLetterIndicatorRunnable)
        }
    }

    //  SAF 
    private fun setupSAFLauncher() {
        createDocumentLauncher = registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/pdf")
        ) { uri ->
            uri?.let {
                if (::alunoAdapter.isInitialized) alunoAdapter.handleSafResult(it)
            }
        }
    }

    //  Inicialização 
    private fun initializeViews(view: View) {
        try {
            alunospdfButton        = view.findViewById(R.id.alunospdf)
            recyclerView           = view.findViewById(R.id.recyclerView)
            totalAlunos            = view.findViewById(R.id.total_alunos)
            totalHomens            = view.findViewById(R.id.total_homens)
            totalMulheres          = view.findViewById(R.id.total_mulheres)
            fab                    = view.findViewById(R.id.fab_adicionar_aluno)
            btnShowTotals          = view.findViewById(R.id.btn_show_totals)
            btnShowOrfaos          = view.findViewById(R.id.btn_show_orfaos)
            totalContainer         = view.findViewById(R.id.total_container)
            currentLetterIndicator = view.findViewById(R.id.current_letter_indicator)
            emptyStateContainer    = view.findViewById(R.id.empty_state_container)
            lottieEmptyState       = view.findViewById(R.id.lottie_empty_state)
            txtEmptyState          = view.findViewById(R.id.txt_empty_state)
            btnCloseStats          = view.findViewById(R.id.btn_close_stats)
            idadeContainer         = view.findViewById(R.id.idade_container)
            btnShowDeficiencia     = view.findViewById(R.id.cb_deficiencia)
            toolbar                = view.findViewById(R.id.toolbar)
        } catch (e: Exception) {
            throw IllegalStateException("Falha ao inicializar views.", e)
        }
    }

    private fun initializeHelpers() {
        alunoHelper  = AlunoHelper(requireContext())
        disciplinaId = arguments?.getLong(ARG_TURMA_ID) ?: 0L

        if (disciplinaId == 0L) {
            parentFragmentManager.popBackStack()
            return
        }

        val turmaDao = AppDatabase.getDatabase(requireContext()).turmaDao()
        CoroutineScope(Dispatchers.Main).launch {
            val turma = withContext(Dispatchers.IO) { turmaDao.getTurmaById(disciplinaId) }
            nomeClasse = turma?.classe ?: ""
        }

        alunoList = alunoHelper.getAlunosByDisciplina(disciplinaId).toMutableList()
        ordenarLista()
    }

    private fun setupRecyclerView() {
        alunoAdapter = AlunoAdapter(
            requireContext(),
            alunoList,
            disciplinaId,
            { aluno -> deleteAluno(aluno) },
            { aluno -> editAluno(aluno) }
        )
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter       = alunoAdapter
        updateTotals()
    }

    //  Botoes 
    private fun setupButtonClickListeners() {
        btnShowTotals.setOnClickListener      { alunoAdapter.openTotalsActivity() }
        btnShowOrfaos.setOnClickListener      { alunoAdapter.openOrfaosActivity() }
        btnCloseStats.setOnClickListener      { totalContainer.visibility = View.GONE }
        btnShowDeficiencia.setOnClickListener { alunoAdapter.openDeficienciaActivity() }
        alunospdfButton.setOnClickListener    { alunoAdapter.openPdfExportActivity() }
    }

    private fun setupFabButton() {
        fab.setOnClickListener {
            if (!isAdded || childFragmentManager.isStateSaved) return@setOnClickListener
            abrirDialogAddAluno()
        }
        showFabPrompt(fab, getString(R.string.aluno), getString(R.string.alunod))
    }

    //  Scroll 
    private fun setupScrollListener() {
        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)

                val layoutManager            = recyclerView.layoutManager as? LinearLayoutManager
                val firstVisibleItemPosition = layoutManager?.findFirstVisibleItemPosition()
                    ?: RecyclerView.NO_POSITION

                if (firstVisibleItemPosition != RecyclerView.NO_POSITION && alunoList.isNotEmpty()) {
                    val currentLetter = alunoList.getOrNull(firstVisibleItemPosition)
                        ?.nome?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: return

                    currentLetterIndicator.text = currentLetter
                    currentLetterIndicator.visibility = View.VISIBLE
                    currentLetterIndicator.removeCallbacks(hideLetterIndicatorRunnable)
                    currentLetterIndicator.postDelayed(hideLetterIndicatorRunnable, 6000)
                }

                if (dy > 0 && isVisible)       hideButtons()
                else if (dy < 0 && !isVisible) showButtons()
            }
        })
    }

    private val hideLetterIndicatorRunnable = Runnable {
        if (isAdded && ::currentLetterIndicator.isInitialized) {
            currentLetterIndicator.visibility = View.GONE
        }
    }

    //  Empty state 
    private fun setupEmptyState() {
        if (!isAdded || !::emptyStateContainer.isInitialized) return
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

    //  Editar / Apagar 
    private fun editAluno(aluno: Aluno) {
        if (!isAdded || childFragmentManager.isStateSaved) return
        val bottomSheet = DialogEditAluno.newInstance(
            aluno,
            object : DialogEditAluno.AlunoEditListener {
                override fun onAlunoUpdated(updatedAluno: Aluno) {
                    val index = alunoList.indexOfFirst { it.id == updatedAluno.id }
                    if (index != -1) {
                        alunoList[index] = updatedAluno
                        alunoAdapter.syncOriginalList()
                        ordenarLista()
                        alunoAdapter.notifyDataSetChanged()
                    }
                }
                override fun updateTotals() {
                    this@AlunosListaFragment.updateTotals()
                }
            }
        )
        bottomSheet.show(childFragmentManager, "DialogEditAlunoBottomSheet")
    }

    private fun deleteAluno(aluno: Aluno) {
        alunoHelper.deleteAluno(aluno.id)
        alunoList.remove(aluno)
        ordenarLista()
        alunoAdapter.syncOriginalList()
        alunoAdapter.notifyDataSetChanged()
        updateTotals()
        retornarTotalAlunos()
    }

    //  Adicionar aluno manualmente 
    private fun abrirDialogAddAluno() {
        val bottomSheet = DialogAddAluno.newInstance(
            disciplinaId,
            object : DialogAddAluno.AlunoDialogListener {
                override fun onAlunoAdded(aluno: Aluno) {
                    alunoList.add(aluno)
                    ordenarLista()
                    alunoAdapter.syncOriginalList()
                    alunoAdapter.notifyDataSetChanged()
                    updateTotals()
                    retornarTotalAlunos()
                }
                override fun updateTotals() {
                    this@AlunosListaFragment.updateTotals()
                }
                override fun updateEmptyState() {
                    setupEmptyState()
                }
            }
        )
        bottomSheet.show(childFragmentManager, "DialogAddAlunoBottomSheet")
    }

    //  Gerar idade por grupos 
    private fun gerarIdade(classe: Int): Int {
        return when (classe) {
            in 1..2  -> (6..8).random()
            in 3..5  -> (9..11).random()
            in 6..7  -> (12..14).random()
            in 8..12 -> (15..19).random()
            else     -> (10..14).random()
        }
    }

    //  Importacao via foto 
    private fun handleMassAddComGenero(nomes: List<Pair<String, String>>) {
        val nomesExistentesAntes = alunoList.map { it.nome.trim().lowercase() }.toSet()

        val nomesNoLote       = mutableListOf<Pair<String, String>>()
        val duplicadosNaTurma = mutableListOf<String>()
        val duplicadosNoLote  = mutableListOf<String>()

        for ((nome, genero) in nomes) {
            val nomeNorm  = nome.trim()
            val nomeLower = nomeNorm.lowercase()
            when {
                nomesExistentesAntes.contains(nomeLower) ->
                    duplicadosNaTurma.add(nomeNorm)
                nomesNoLote.map { it.first.lowercase() }.contains(nomeLower) ->
                    duplicadosNoLote.add(nomeNorm)
                else ->
                    nomesNoLote.add(Pair(nomeNorm, genero))
            }
        }

        val numClasse = Regex("\\d+").find(nomeClasse)?.value?.toIntOrNull() ?: 0

        nomesNoLote.forEach { (nome, genero) ->
            val aluno = Aluno(
                id              = 0,
                nome            = nome,
                idade           = gerarIdade(numClasse),
                genero          = genero,
                disciplinaId    = disciplinaId,
                temDeficiencia  = false,
                tipoDeficiencia = "",
                ehOrfao         = false,
                tipoOrfao       = "",
                media           = 0.0,
                notas           = MutableList(12) { null }
            )
            val novoId = alunoHelper.addAluno(aluno)
            if (novoId > 0) alunoList.add(aluno.copy(id = novoId))
        }

        ordenarLista()
        alunoAdapter.syncOriginalList()
        alunoAdapter.notifyDataSetChanged()
        updateTotals()
        setupEmptyState()
        retornarTotalAlunos()

        val ctx = context ?: return

        if (duplicadosNoLote.isNotEmpty()) {
            AlertDialog.Builder(ctx)
                .setTitle(getString(R.string.nomes_repetidos_no_lote))
                .setMessage(
                    "Os seguintes nomes apareceram mais de uma vez e foram adicionados apenas uma vez:\n\n" +
                            duplicadosNoLote.joinToString("\n")
                )
                .setPositiveButton("OK", null)
                .show()
        }

        if (duplicadosNaTurma.isNotEmpty()) {
            AlertDialog.Builder(ctx)
                .setTitle(getString(R.string.ja_existem_na_turma))
                .setMessage(
                    "Os seguintes nomes ja existem na turma e foram ignorados:\n\n" +
                            duplicadosNaTurma.joinToString("\n")
                )
                .setPositiveButton("OK", null)
                .show()
        }
    }

    //  Distribuicao de idades 
    private fun updateAgeDistribution() {
        if (!isAdded || !::idadeContainer.isInitialized) return
        idadeContainer.removeAllViews()

        calculateAgeMap().entries
            .filter { it.value > 0 }
            .sortedBy { it.key }
            .forEach { (idade, count) ->
                val ageView  = layoutInflater.inflate(R.layout.item_idade, idadeContainer, false)
                val txtIdade = ageView.findViewById<TextView>(R.id.txt_idade)
                val txtCount = ageView.findViewById<TextView>(R.id.txt_count)
                txtIdade.text = getString(R.string.age_format, idade)
                txtCount.text = count.toString()
                idadeContainer.addView(ageView)
            }
    }

    private fun updateAgeDistributionInActivity() {
        val container = (activity as? AlunoActivity)?.getIdadeContainer() ?: return
        container.removeAllViews()

        val ageMap = calculateAgeMap().filter { it.value > 0 }.toSortedMap()

        val txtEmpty = (activity as? AlunoActivity)
            ?.findViewById<TextView>(R.id.txt_empty_idades)
        if (ageMap.isEmpty()) { txtEmpty?.visibility = View.VISIBLE; return }
        txtEmpty?.visibility = View.GONE

        val maxCount = ageMap.values.maxOrNull() ?: 1
        ageMap.forEach { (idade, count) ->
            val ageView     = layoutInflater.inflate(R.layout.item_idade, container, false)
            val txtIdade    = ageView.findViewById<TextView>(R.id.txt_idade)
            val txtCount    = ageView.findViewById<TextView>(R.id.txt_count)
            val progressBar = ageView.findViewById<com.google.android.material.progressindicator.LinearProgressIndicator>(R.id.progress_idade)
            txtIdade.text        = getString(R.string.age_format, idade)
            txtCount.text        = count.toString()
            progressBar.progress = ((count.toFloat() / maxCount) * 100).toInt()
            container.addView(ageView)
        }
    }

    private fun calculateAgeMap(): Map<Int, Int> {
        val idadeMap = (5..60).associateWith { 0 }.toMutableMap()
        alunoList.forEach { aluno ->
            if (aluno.idade in 5..60)
                idadeMap[aluno.idade] = (idadeMap[aluno.idade] ?: 0) + 1
        }
        return idadeMap
    }

    //  Totais 
    private fun countMen(): Int   = alunoList.count { it.genero == "H" }
    private fun countWomen(): Int = alunoList.count { it.genero != "H" }

    private fun updateTotals() {
        if (!isAdded || !::totalHomens.isInitialized) return
        totalHomens.text   = getString(R.string.total_homens_format, countMen())
        totalMulheres.text = getString(R.string.total_mulheres_format, countWomen())
        totalAlunos.text   = getString(R.string.total_alunos_format, alunoList.size)
        updateAgeDistribution()
        setupEmptyState()
    }

    private fun retornarTotalAlunos() {
        (activity as? OnTotalAlunosChangedListener)?.onTotalAlunosChanged(alunoList.size)
    }

    //  Animacoes botoes 
    private fun hideButtons() {
        if (!isAdded) return
        isVisible = false
        fab.hide()
        val translation = btnShowTotals.height.toFloat() + 50
        btnShowTotals.animate().translationY(translation).alpha(0f).setDuration(300).start()
        btnShowOrfaos.animate().translationY(translation).alpha(0f).setDuration(300).start()
        btnShowDeficiencia.animate().translationY(translation).alpha(0f).setDuration(300).start()
        alunospdfButton.animate().translationY(translation).alpha(0f).setDuration(300).start()
    }

    private fun showButtons() {
        if (!isAdded) return
        isVisible = true
        fab.show()
        btnShowTotals.animate().translationY(0f).alpha(1f).setDuration(300).start()
        btnShowOrfaos.animate().translationY(0f).alpha(1f).setDuration(300).start()
        btnShowDeficiencia.animate().translationY(0f).alpha(1f).setDuration(300).start()
        alunospdfButton.animate().translationY(0f).alpha(1f).setDuration(300).start()
    }

    //  Tutorial 
    private fun showFabPrompt(target: FloatingActionButton, primaryText: String, secondaryText: String) {
        val ctx = context ?: return
        val prefManager = PreferenceManager.getDefaultSharedPreferences(ctx)
        if (!prefManager.getBoolean("didShowPrompt_second", false)) {
            MaterialTapTargetPrompt.Builder(requireActivity())
                .setTarget(target)
                .setPrimaryText(primaryText)
                .setSecondaryText(secondaryText)
                .setBackButtonDismissEnabled(true)
                .setPromptStateChangeListener { _, state ->
                    if (state == MaterialTapTargetPrompt.STATE_FOCAL_PRESSED ||
                        state == MaterialTapTargetPrompt.STATE_NON_FOCAL_PRESSED) {
                        prefManager.edit().putBoolean("didShowPrompt_second", true).apply()
                    }
                }
                .show()
        }
    }

    //  API publica para AlunoActivity 
    fun filterTodos()                    { alunoAdapter.clearFilter() }
    fun filterByQuery(query: String)     { alunoAdapter.filterByName(query) }
    fun openDeficienciaView()            { (activity as? AlunoActivity)?.openDeficiencia() }
    fun openOrfaosView()                 { (activity as? AlunoActivity)?.openOrfaos() }

    fun filterPorIdade() {
        updateAgeDistributionInActivity()
        (activity as? AlunoActivity)?.showBottomSheet()
    }

    fun onFabClick() {
        if (!isAdded || childFragmentManager.isStateSaved) return
        abrirDialogAddAluno()
    }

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
        val idadesHomens       = mutableMapOf<Int, Int>()
        val idadesMulheres     = mutableMapOf<Int, Int>()

        for (i in 5..60) { idadesHomens[i] = 0; idadesMulheres[i] = 0 }

        alunoList.forEach { aluno ->
            val idade = aluno.idade
            if (idade in 5..60) {
                idadesBundle.putInt(idade.toString(), idadesBundle.getInt(idade.toString(), 0) + 1)
                if (aluno.genero == "H") idadesHomens[idade] = idadesHomens[idade]!! + 1
                else                    idadesMulheres[idade] = idadesMulheres[idade]!! + 1
            }
        }

        for (i in 5..60) {
            if (idadesHomens[i]!! > 0)   idadesGeneroBundle.putInt("${i}_H", idadesHomens[i]!!)
            if (idadesMulheres[i]!! > 0) idadesGeneroBundle.putInt("${i}_M", idadesMulheres[i]!!)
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

    //  Interface para Activity pai 
    interface OnTotalAlunosChangedListener {
        fun onTotalAlunosChanged(total: Int)
    }
}
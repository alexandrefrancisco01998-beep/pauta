
package com.ap.pautaa.sala

import com.ap.pautaa.configuracoes.BaseActivity

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Intent
import android.os.Bundle
import android.preference.PreferenceManager
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.Toolbar
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.widget.NestedScrollView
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
import com.ap.pautaa.R
import com.ap.pautaa.sala.SQL.AlunoHelper
import com.ap.pautaa.sala.SQL.DatabaseHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AlunoActivity : BaseActivity() {
    // UI Components
    private lateinit var fab: FloatingActionButton
    private lateinit var btnShowTotals: MaterialButton
    private lateinit var btnShowOrfaos: MaterialButton
    private lateinit var recyclerView: RecyclerView
    private lateinit var totalHomens: TextView
    private lateinit var totalMulheres: TextView
    private lateinit var totalAlunos: TextView
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var totalContainer: NestedScrollView
    private lateinit var currentLetterIndicator: Chip
    private lateinit var emptyStateContainer: FrameLayout
    private lateinit var lottieEmptyState: LottieAnimationView
    private lateinit var txtEmptyState: TextView
    private lateinit var btnCloseStats: MaterialButton
    private lateinit var idadeContainer: LinearLayout
    private lateinit var alunosRoot: CoordinatorLayout
    private lateinit var btnShowDeficiencia: MaterialButton
    private lateinit var alunospdfButton: ImageView
    private lateinit var toolbar: Toolbar

    // Data and State
    private lateinit var alunoAdapter: AlunoAdapter
    private lateinit var alunoHelper: AlunoHelper
    private lateinit var dbHelper: DatabaseHelper
    private var alunoList: MutableList<Aluno> = mutableListOf()
    private var salaId: String = ""
    private var isVisible = true
    private lateinit var createDocumentLauncher: ActivityResultLauncher<String>

    // Firebase
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        setContentView(R.layout.activity_aluno_sala)

        initializeViews()
        initializeHelpers()
        setupRecyclerView()
        setupFabButton()
        setupScrollListener()
        setupEmptyState()
        setupButtonListeners()
        setupSAFLauncher()

        alunoAdapter.setCreateDocumentLauncher(createDocumentLauncher)

        // ✅ Carregar do cache local primeiro, depois sincronizar
        carregarAlunosComCache()

        retornarTotalAlunos()
    }

    private fun initializeViews() {
        alunospdfButton = findViewById(R.id.alunospdf)
        recyclerView = findViewById(R.id.recyclerView)
        totalAlunos = findViewById(R.id.total_alunos)
        totalHomens = findViewById(R.id.total_homens)
        totalMulheres = findViewById(R.id.total_mulheres)
        fab = findViewById(R.id.fab_adicionar_aluno)
        btnShowTotals = findViewById(R.id.btn_show_totals)
        btnShowOrfaos = findViewById(R.id.btn_show_orfaos)
        alunosRoot = findViewById(R.id.alunos_root)
        totalContainer = findViewById(R.id.total_container)
        currentLetterIndicator = findViewById(R.id.current_letter_indicator)
        emptyStateContainer = findViewById(R.id.algum_id)
        lottieEmptyState = findViewById(R.id.lottie_empty_state)
        txtEmptyState = findViewById(R.id.txt_empty_state)
        btnCloseStats = findViewById(R.id.btn_close_stats)
        idadeContainer = findViewById(R.id.idade_container)
        btnShowDeficiencia = findViewById(R.id.cb_deficiencia)
        toolbar = findViewById(R.id.toolbar)
        swipeRefresh = findViewById(R.id.swipe_refresh)
    }

    private fun initializeHelpers() {
        alunoHelper = AlunoHelper(this)
        dbHelper = DatabaseHelper(this)

        salaId = intent.getStringExtra("SALA_ID") ?: ""

        if (salaId.isEmpty()) {
            Toast.makeText(this, "Erro: ID da sala inválido", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        getSharedPreferences("pautaa_prefs", MODE_PRIVATE)
            .edit()
            .putString("current_sala_id", salaId)
            .apply()

        alunoList = mutableListOf()
    }

    private fun setupRecyclerView() {
        alunoAdapter = AlunoAdapter(
            this,
            alunoList,
            0L,
            { aluno -> deleteAluno(aluno) },
            { aluno -> editAluno(aluno) }
        )

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = alunoAdapter
        updateTotals()
    }

    private fun setupButtonListeners() {
        btnShowTotals.setOnClickListener {
            alunoAdapter.openTotalsActivity()
        }

        btnShowOrfaos.setOnClickListener {
            alunoAdapter.openOrfaosActivity()
        }

        btnCloseStats.setOnClickListener {
            totalContainer.visibility = View.GONE
        }

        btnShowDeficiencia.setOnClickListener {
            alunoAdapter.openDeficienciaActivity()
        }

        alunospdfButton.setOnClickListener {
            alunoAdapter.openPdfExportActivity()
        }

        swipeRefresh.setOnRefreshListener {
            sincronizarComFirestore()
        }
    }

    private fun setupFabButton() {
        fab.setOnClickListener {
            val bottomSheet = DialogAddAluno(
                this,
                0L,
                0L,
                alunoList,
                alunoAdapter,
                totalHomens,
                totalMulheres
            )
            bottomSheet.show(supportFragmentManager, "DialogAddAlunoBottomSheet")
        }

        showFabPrompt(fab, getString(R.string.aluno), getString(R.string.alunod))
    }

    private fun setupSAFLauncher() {
        createDocumentLauncher = registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/pdf")
        ) { uri ->
            alunoAdapter.handleSafResult(uri)
        }
    }

    /**
     * ✅ CARREGA ALUNOS DO CACHE LOCAL PRIMEIRO, DEPOIS SINCRONIZA COM FIRESTORE
     */
    private fun carregarAlunosComCache() {
        // 1. Carregar do cache local primeiro (rápido, funciona offline)
        carregarAlunosDoCache()

        // 2. Tentar sincronizar com Firestore em background
        sincronizarComFirestore()
    }

    /**
     * ✅ Carrega alunos do banco de dados local (SQLite)
     */
    private fun carregarAlunosDoCache() {
        try {
            val alunosCache = alunoHelper.getAlunosBySalaId(salaId)

            if (alunosCache.isNotEmpty()) {
                alunoList.clear()
                alunoList.addAll(alunosCache)
                alunoList.sortBy { it.nome }

                runOnUiThread {
                    alunoAdapter.notifyDataSetChanged()
                    updateTotals()
                    setupEmptyState()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * ✅ MÉTODO PARA GARANTIR QUE A SALA EXISTE NO BANCO LOCAL
     * VERSÃO SIMPLIFICADA - Só insere os campos MÍNIMOS necessários
     */
    private fun garantirSalaExiste(salaId: String, onComplete: () -> Unit) {
        firestore.collection("salas")
            .document(salaId)
            .get()
            .addOnSuccessListener { document ->
                val dbInsert = dbHelper.writableDatabase

                try {
                    val values = ContentValues().apply {
                        put("firestoreId", salaId)

                        if (document.exists()) {
                            put("nome", document.getString("nome") ?: "Sala")
                            put("professorId", document.getString("professorId") ?: auth.currentUser?.uid ?: "")
                        } else {
                            put("nome", "Sala Temporária")
                            put("professorId", auth.currentUser?.uid ?: "")
                        }
                    }

                    // ✅ INSERT OR IGNORE: Se já existir, ignora sem erro
                    val result = dbInsert.insertWithOnConflict(
                        "salas",
                        null,
                        values,
                        android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE
                    )

                    if (result == -1L) {
                        android.util.Log.d("AlunoActivity", "Sala já existe, usando registro existente")
                    } else {
                        android.util.Log.d("AlunoActivity", "✅ Sala inserida com sucesso: $result")
                    }

                } catch (e: Exception) {
                    android.util.Log.e("AlunoActivity", "Erro ao inserir sala: ${e.message}")
                    e.printStackTrace()
                } finally {
                    dbInsert.close()
                }

                onComplete()
            }
            .addOnFailureListener { e ->
                android.util.Log.e("AlunoActivity", "Falha ao buscar sala: ${e.message}")

                // ✅ Criar sala temporária em caso de erro
                val dbInsert = dbHelper.writableDatabase

                try {
                    val values = ContentValues().apply {
                        put("firestoreId", salaId)
                        put("nome", "Sala Temporária")
                        put("professorId", auth.currentUser?.uid ?: "")
                    }

                    dbInsert.insertWithOnConflict(
                        "salas",
                        null,
                        values,
                        android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE
                    )

                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    dbInsert.close()
                }

                onComplete()
            }
    }
    /**
     * ✅ Sincroniza com o Firestore (apenas quando há internet)
     */
    private fun sincronizarComFirestore() {
        swipeRefresh.isRefreshing = true

        val professorId = auth.currentUser?.uid
        if (professorId == null) {
            swipeRefresh.isRefreshing = false
            Toast.makeText(this, "Modo offline: usando dados salvos", Toast.LENGTH_SHORT).show()
            return
        }

        // ✅ PRIMEIRO: Garantir que a sala existe no banco local
        garantirSalaExiste(salaId) {
            // ✅ DEPOIS: Sincronizar os alunos
            firestore.collection("salas")
                .document(salaId)
                .collection("alunos")
                .orderBy("nome")
                .get()
                .addOnSuccessListener { snapshot ->
                    // Limpar cache antigo
                    alunoHelper.deleteAllAlunosBySalaId(salaId)

                    alunoList.clear()

                    for (doc in snapshot.documents) {
                        try {
                            val nome = doc.getString("nome") ?: continue
                            val idade = doc.getLong("idade")?.toInt() ?: 0
                            val genero = doc.getString("genero") ?: "M"
                            val temDeficiencia = doc.getBoolean("temDeficiencia") ?: false
                            val tipoDeficiencia = doc.getString("tipoDeficiencia") ?: ""
                            val ehOrfao = doc.getBoolean("ehOrfao") ?: false
                            val tipoOrfao = doc.getString("tipoOrfao") ?: ""

                            val aluno = Aluno(
                                id = doc.id.hashCode().toLong(),
                                nome = nome,
                                idade = idade,
                                genero = genero,
                                disciplinaId = 0L,
                                turmaId = 0L,
                                numero = 0,
                                temDeficiencia = temDeficiencia,
                                tipoDeficiencia = tipoDeficiencia,
                                ehOrfao = ehOrfao,
                                tipoOrfao = tipoOrfao,
                                media = 0.0,
                                notas = MutableList(12) { null },
                                codigoUnicoAluno = null,
                                firestoreId = doc.id
                            )

                            // ✅ Salvar no cache local (agora a sala existe!)
                            try {
                                alunoHelper.addAlunoWithFirestoreId(aluno, salaId)
                                alunoList.add(aluno)
                            } catch (e: Exception) {
                                android.util.Log.e("AlunoActivity", "Erro ao adicionar aluno ${aluno.nome}: ${e.message}")
                                e.printStackTrace()
                            }

                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    alunoList.sortBy { it.nome }

                    runOnUiThread {
                        alunoAdapter.notifyDataSetChanged()
                        updateTotals()
                        setupEmptyState()
                        swipeRefresh.isRefreshing = false
                    }

                    Toast.makeText(this, "Dados sincronizados: ${alunoList.size} alunos", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener { e ->
                    // ✅ Se falhar (sem internet), usa o cache que já foi carregado
                    swipeRefresh.isRefreshing = false
                    Toast.makeText(this, "Modo offline: usando dados salvos", Toast.LENGTH_SHORT).show()
                    e.printStackTrace()
                }
        }
    }

    private fun setupScrollListener() {
        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)

                val firstVisibleItemPosition = (recyclerView.layoutManager as LinearLayoutManager)
                    .findFirstVisibleItemPosition()

                if (firstVisibleItemPosition != RecyclerView.NO_POSITION && alunoList.isNotEmpty()) {
                    val currentLetter = alunoList[firstVisibleItemPosition].nome.first()
                        .uppercaseChar().toString()
                    currentLetterIndicator.text = currentLetter
                    currentLetterIndicator.visibility = View.VISIBLE

                    currentLetterIndicator.postDelayed({
                        currentLetterIndicator.visibility = View.GONE
                    }, 6000)
                }

                if (dy > 0 && isVisible) {
                    hideButtons()
                } else if (dy < 0 && !isVisible) {
                    showButtons()
                }
            }
        })
    }

    fun setupEmptyState() {
        if (alunoList.isEmpty()) {
            recyclerView.visibility = View.GONE
            emptyStateContainer.visibility = View.VISIBLE
            lottieEmptyState.playAnimation()
            txtEmptyState.text = getString(R.string.no_students_found)
        } else {
            recyclerView.visibility = View.VISIBLE
            emptyStateContainer.visibility = View.GONE
            lottieEmptyState.pauseAnimation()
        }
    }

    private fun editAluno(aluno: Aluno) {
        val bottomSheet = DialogEditAluno(
            context = this,
            aluno = aluno,
            alunoList = alunoList,
            alunoAdapter = alunoAdapter,
            totalHomens = totalHomens,
            totalMulheres = totalMulheres
        )
        bottomSheet.show(supportFragmentManager, "DialogEditAlunoBottomSheet")
    }

    private fun deleteAluno(aluno: Aluno) {
        if (aluno.firestoreId.isNullOrEmpty()) {
            Toast.makeText(this, "Erro: Aluno sem ID do Firestore", Toast.LENGTH_SHORT).show()
            return
        }

        // ✅ Deletar do Firestore
        firestore.collection("salas")
            .document(salaId)
            .collection("alunos")
            .document(aluno.firestoreId)
            .delete()
            .addOnSuccessListener {
                // ✅ Deletar do cache local
                alunoHelper.deleteAlunoByFirestoreId(aluno.firestoreId)

                alunoList.remove(aluno)
                alunoList.sortBy { it.nome }
                alunoAdapter.notifyDataSetChanged()
                updateTotals()
                setupEmptyState()
                Toast.makeText(this, "Aluno deletado", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao deletar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateTotals() {
        val homens = countMen()
        val mulheres = countWomen()

        totalHomens.text = "Homens: $homens"
        totalMulheres.text = "Mulheres: $mulheres"

        val total = alunoList.size
        totalAlunos.text = "Alunos Matriculados: $total"

        updateAgeDistribution()
        setupEmptyState()
    }

    private fun updateAgeDistribution() {
        idadeContainer.removeAllViews()
        val ageMap = calculateAgeMap()

        ageMap.entries
            .filter { it.value > 0 }
            .sortedBy { it.key }
            .forEach { (idade, count) ->
                val ageView = layoutInflater.inflate(R.layout.item_idade, idadeContainer, false)
                val txtIdade = ageView.findViewById<TextView>(R.id.txt_idade)
                val txtCount = ageView.findViewById<TextView>(R.id.txt_count)

                txtIdade.text = "$idade anos"
                txtCount.text = count.toString()

                idadeContainer.addView(ageView)
            }
    }

    private fun countMen(): Int = alunoList.count { it.genero == "H" }
    private fun countWomen(): Int = alunoList.count { it.genero != "H" }

    private fun calculateAgeMap(): Map<Int, Int> {
        val idadeMap = mutableMapOf<Int, Int>()
        for (i in 5..60) idadeMap[i] = 0

        alunoList.forEach { aluno ->
            if (aluno.idade in 5..60) {
                idadeMap[aluno.idade] = idadeMap[aluno.idade]?.plus(1) ?: 1
            }
        }
        return idadeMap
    }

    private fun hideButtons() {
        isVisible = false
        fab.hide()
        btnShowTotals.animate().translationY(btnShowTotals.height.toFloat() + 50).alpha(0f).setDuration(300).start()
        btnShowOrfaos.animate().translationY(btnShowOrfaos.height.toFloat() + 50).alpha(0f).setDuration(300).start()
        btnShowDeficiencia.animate().translationY(btnShowDeficiencia.height.toFloat() + 50).alpha(0f).setDuration(300).start()
        alunospdfButton.animate().translationY(alunospdfButton.height.toFloat() + 50).alpha(0f).setDuration(300).start()
    }

    private fun showButtons() {
        isVisible = true
        fab.show()
        btnShowTotals.animate().translationY(0f).alpha(1f).setDuration(300).start()
        btnShowOrfaos.animate().translationY(0f).alpha(1f).setDuration(300).start()
        btnShowDeficiencia.animate().translationY(0f).alpha(1f).setDuration(300).start()
        alunospdfButton.animate().translationY(0f).alpha(1f).setDuration(300).start()
    }

    private fun showFabPrompt(target: FloatingActionButton, primaryText: String, secondaryText: String) {
        val prefManager = PreferenceManager.getDefaultSharedPreferences(this)

        if (!prefManager.getBoolean("didShowPrompt_second", false)) {
            MaterialTapTargetPrompt.Builder(this)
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

    private fun retornarTotalAlunos() {
        val totalAlunos = alunoList.size
        val resultIntent = Intent().apply {
            putExtra("TOTAL_ALUNOS", totalAlunos)
        }
        setResult(RESULT_OK, resultIntent)
    }

    override fun onResume() {
        super.onResume()
        carregarAlunosComCache()
    }
}


package com.ap.pautaa.sala

import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.os.Bundle
import android.graphics.drawable.ColorDrawable
import androidx.core.content.ContextCompat
import androidx.coordinatorlayout.widget.CoordinatorLayout
import android.view.Menu
import android.view.MenuItem
import android.view.Window
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import android.content.res.Configuration
import com.ap.pautaa.R
import com.ap.pautaa.R.layout.activity_disciplinas_firebase
import com.ap.pautaa.sala.SQL.DisciplinaDatabaseHelper
import com.google.firebase.firestore.FirebaseFirestore

class DisciplinaActivity : BaseActivity() {

    // UI Components
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var adapter: DisciplinaAdapter
    private lateinit var adapterGrid: DisciplinaGridAdapter

    // Data
    private lateinit var dbHelper: DisciplinaDatabaseHelper
    private lateinit var firestore: FirebaseFirestore

    private var turmaId: Long = -1L
    private var turmaNome: String = ""
    private var salaId: String = ""

    // View Mode
    private var isGridMode = false
    private var menuItemToggle: MenuItem? = null

    // SharedPreferences
    private val PREFS_NAME = "DisciplinaPrefs"
    private val KEY_VIEW_MODE = "view_mode_grid"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(activity_disciplinas_firebase)

        firestore = FirebaseFirestore.getInstance()
        dbHelper = DisciplinaDatabaseHelper(this)

        loadViewModePreference()
        getIntentData()
        setupToolbar()
        initializeViews()
        setupRecyclerView()

        loadDisciplinas()
    }

    private fun loadViewModePreference() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        isGridMode = prefs.getBoolean(KEY_VIEW_MODE, false)
    }

    private fun saveViewModePreference() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_VIEW_MODE, isGridMode).apply()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_disciplina_view, menu)
        menuItemToggle = menu?.findItem(R.id.action_toggle_view)
        updateMenuIcon()
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_toggle_view -> {
                toggleViewMode()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun toggleViewMode() {
        isGridMode = !isGridMode
        saveViewModePreference()
        setupRecyclerView()
        loadDisciplinas()
        updateMenuIcon()

        val message = if (isGridMode) "Visualização em grade" else "Visualização em lista"
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun updateMenuIcon() {
        menuItemToggle?.setIcon(
            if (isGridMode) R.drawable.ic_view_list else R.drawable.ic_view_grid
        )
    }

    override fun onResume() {
        super.onResume()
        loadDisciplinas()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }

    override fun onDestroy() {
        super.onDestroy()
        dbHelper.close()
    }

    private fun getIntentData() {
        turmaId = intent.getLongExtra("TURMA_ID", -1L)
        turmaNome = intent.getStringExtra("TURMA_NOME") ?: "Turma"
        salaId = intent.getStringExtra("SALA_ID") ?: ""

        if (turmaId == -1L && salaId.isEmpty()) {
            Toast.makeText(this, getString(R.string.erro_dados_invalidos), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
    }

    private fun setupToolbar() {
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        supportActionBar?.apply {
            title = "Disciplinas - $turmaNome"
            setDisplayHomeAsUpEnabled(true)
        }
    }

    private fun initializeViews() {
        recyclerView = findViewById(R.id.recyclerDisciplinas)
        emptyView = findViewById(R.id.txtSemDisciplinas)

        val fabAdd: FloatingActionButton = findViewById(R.id.fabAdicionarDisciplina)
        fabAdd.setOnClickListener {
            showAddDisciplinaDialog()
        }
    }

    private fun setupRecyclerView() {
        if (isGridMode) {
            adapterGrid = DisciplinaGridAdapter(
                onItemClick = { disciplina ->
                    navigateToNotaActivity(disciplina)
                },
                onEditClick = { disciplina ->
                    showEditDisciplinaDialog(disciplina)
                },
                onDeleteClick = { disciplina ->
                    showDeleteConfirmationDialog(disciplina)
                }
            )
            recyclerView.layoutManager = GridLayoutManager(this, 3)
            recyclerView.adapter = adapterGrid
        } else {
            adapter = DisciplinaAdapter(
                onItemClick = { disciplina ->
                    navigateToNotaActivity(disciplina)
                },
                onEditClick = { disciplina ->
                    showEditDisciplinaDialog(disciplina)
                },
                onDeleteClick = { disciplina ->
                    showDeleteConfirmationDialog(disciplina)
                }
            )
            recyclerView.layoutManager = LinearLayoutManager(this)
            recyclerView.adapter = adapter
        }
    }

    private fun loadDisciplinas() {
        if (salaId.isNotEmpty()) {
            // Carrega do cache primeiro (offline-first)
            loadDisciplinasFromSQLite()
            // Depois tenta sincronizar do Firestore
            syncDisciplinasFromFirestore()
        } else {
            loadDisciplinasFromSQLite()
        }
    }

    private fun loadDisciplinasFromSQLite() {
        val disciplinas = dbHelper.getDisciplinasByTurmaId(turmaId)
        updateUIWithDisciplinas(disciplinas)
    }

    /**
     * Sincroniza disciplinas do Firestore para o SQLite
     * Mantém a funcionalidade offline
     */
    private fun syncDisciplinasFromFirestore() {
        firestore.collection("salas")
            .document(salaId)
            .collection("disciplinas")
            .get()
            .addOnSuccessListener { documents ->
                val disciplinasFirestore = documents.mapNotNull { doc ->
                    try {
                        Disciplina(
                            id = doc.id.hashCode().toLong(),
                            nome = doc.getString("nome") ?: "",
                            prof = doc.getString("professor") ?: "",
                            nomecarga = doc.getString("cargaHoraria") ?: "",
                            descricao = doc.getString("descricao") ?: "",
                            turmaId = turmaId,
                            firestoreId = doc.id
                        )
                    } catch (e: Exception) {
                        null
                    }
                }

                // Sincroniza com o banco local
                sincronizarComBancoLocal(disciplinasFirestore)

                // Atualiza a UI com os dados mais recentes
                updateUIWithDisciplinas(disciplinasFirestore)
            }
            .addOnFailureListener { e ->
                // Em caso de erro (sem internet), usa os dados locais
                Toast.makeText(this, getString(R.string.modo_offline_usando_dados_salvos), Toast.LENGTH_SHORT).show()
            }
    }

    /**
     * Sincroniza os dados do Firestore com o banco SQLite local
     */
    private fun sincronizarComBancoLocal(disciplinasFirestore: List<Disciplina>) {
        // Obter disciplinas locais da turma
        val disciplinasLocais = dbHelper.getDisciplinasByTurmaId(turmaId)

        // Criar mapa de disciplinas locais por firestoreId
        val disciplinasLocaisMap = disciplinasLocais
            .filter { it.firestoreId != null }
            .associateBy { it.firestoreId }

        // Atualizar ou inserir disciplinas do Firestore
        disciplinasFirestore.forEach { disciplinaFirestore ->
            val disciplinaLocal = disciplinasLocaisMap[disciplinaFirestore.firestoreId]

            if (disciplinaLocal != null) {
                // Atualizar disciplina existente
                val disciplinaAtualizada = disciplinaFirestore.copy(id = disciplinaLocal.id)
                dbHelper.updateDisciplina(disciplinaAtualizada)
            } else {
                // Inserir nova disciplina
                dbHelper.insertDisciplina(disciplinaFirestore)
            }
        }

        // Remover disciplinas locais que não existem mais no Firestore
        val firestoreIds = disciplinasFirestore.mapNotNull { it.firestoreId }.toSet()
        disciplinasLocais.forEach { disciplinaLocal ->
            if (disciplinaLocal.firestoreId != null &&
                !firestoreIds.contains(disciplinaLocal.firestoreId)) {
                dbHelper.deleteDisciplina(disciplinaLocal.id)
            }
        }
    }

    private fun updateUIWithDisciplinas(disciplinas: List<Disciplina>) {
        if (isGridMode) {
            adapterGrid.updateDisciplinas(disciplinas)
        } else {
            adapter.updateDisciplinas(disciplinas)
        }

        if (disciplinas.isEmpty()) {
            recyclerView.visibility = View.GONE
            emptyView.visibility = View.VISIBLE
        } else {
            recyclerView.visibility = View.VISIBLE
            emptyView.visibility = View.GONE
        }
    }

    private fun navigateToNotaActivity(disciplina: Disciplina) {
        val intent = Intent(this, NotaProf::class.java).apply {
            putExtra("TURMA_ID", turmaId)
            putExtra("DISCIPLINA_ID", disciplina.id)
            putExtra("nome", disciplina.nome)
            putExtra("descricao", disciplina.descricao)
            putExtra("SALA_ID", salaId)
            putExtra("FIRESTORE_ID", disciplina.firestoreId)
        }
        startActivity(intent)
    }

    private fun showAddDisciplinaDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_disciplina, null)
        val editNome = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.edtNomeDisciplina)
        val edtProfessor = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.edtProfessor)
        val edtCargaHoraria = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.edtCargaHoraria)
        val edtDescricao = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.edtDescricao)

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.adicionar_disciplina))
            .setView(dialogView)
            .setPositiveButton("Adicionar") { _, _ ->
                val nome = editNome.text.toString().trim()
                val prof = edtProfessor.text.toString().trim()
                val cargaHoraria = edtCargaHoraria.text.toString().trim()
                val descricao = edtDescricao.text.toString().trim()

                if (nome.isEmpty()) {
                    Toast.makeText(this, getString(R.string.nome_e_obrigatorio), Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val novaDisciplina = Disciplina(
                    nome = nome,
                    nomecarga = cargaHoraria,
                    prof = prof,
                    descricao = descricao,
                    turmaId = turmaId
                )

                if (salaId.isNotEmpty()) {
                    salvarDisciplinaFirestoreESQLite(novaDisciplina)
                } else {
                    val id = dbHelper.insertDisciplina(novaDisciplina)
                    if (id > 0) {
                        Toast.makeText(this, getString(R.string.disciplina_adicionada), Toast.LENGTH_SHORT).show()
                        loadDisciplinas()
                    } else {
                        Toast.makeText(this, getString(R.string.erro_ao_adicionar), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showEditDisciplinaDialog(disciplina: Disciplina) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_disciplina, null)

        val edtNomeDisciplina = dialogView.findViewById<EditText>(R.id.edtNomeDisciplina)
        val edtProfessor = dialogView.findViewById<EditText>(R.id.edtProfessor)
        val edtCargaHoraria = dialogView.findViewById<EditText>(R.id.edtCargaHoraria)
        val edtDescricao = dialogView.findViewById<EditText>(R.id.edtDescricao)

        edtNomeDisciplina.setText(disciplina.nome)
        edtProfessor.setText(disciplina.prof)
        edtCargaHoraria.setText(disciplina.nomecarga)
        edtDescricao.setText(disciplina.descricao)

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.editar_disciplina))
            .setView(dialogView)
            .setPositiveButton("Atualizar") { _, _ ->
                val nome = edtNomeDisciplina.text.toString().trim()
                val professor = edtProfessor.text.toString().trim()
                val cargaHoraria = edtCargaHoraria.text.toString().trim()
                val descricao = edtDescricao.text.toString().trim()

                if (nome.isEmpty()) {
                    Toast.makeText(this, getString(R.string.nome_e_obrigatorio), Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val disciplinaAtualizada = disciplina.copy(
                    nome = nome,
                    prof = professor,
                    nomecarga = cargaHoraria,
                    descricao = descricao
                )

                if (salaId.isNotEmpty() && disciplina.firestoreId != null) {
                    atualizarDisciplinaFirestoreESQLite(disciplinaAtualizada)
                } else {
                    val updated = dbHelper.updateDisciplina(disciplinaAtualizada)
                    if (updated > 0) {
                        Toast.makeText(this, getString(R.string.disciplina_atualizada), Toast.LENGTH_SHORT).show()
                        loadDisciplinas()
                    } else {
                        Toast.makeText(this, getString(R.string.erro_ao_atualizar), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showDeleteConfirmationDialog(disciplina: Disciplina) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.excluir_disciplina))
            .setMessage(String.format(getString(R.string.tem_certeza_que_deseja_excluir), disciplina.nome))
            .setPositiveButton(getString(R.string.sim)) { _, _ ->
                if (salaId.isNotEmpty() && disciplina.firestoreId != null) {
                    deletarDisciplinaFirestoreESQLite(disciplina)
                } else {
                    val deleted = dbHelper.deleteDisciplina(disciplina.id)
                    if (deleted > 0) {
                        Toast.makeText(this, getString(R.string.disciplina_excluida), Toast.LENGTH_SHORT).show()
                        loadDisciplinas()
                    } else {
                        Toast.makeText(this, getString(R.string.erro_ao_excluir), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(getString(R.string.nao), null)
            .show()
    }

    /**
     * Salva no Firestore e no SQLite simultaneamente
     */
    private fun salvarDisciplinaFirestoreESQLite(disciplina: Disciplina) {
        // Primeiro salva no SQLite (garantia offline)
        val localId = dbHelper.insertDisciplina(disciplina)

        if (localId > 0) {
            // Depois tenta salvar no Firestore
            val data = hashMapOf(
                "nome" to disciplina.nome,
                "professor" to disciplina.prof,
                "cargaHoraria" to disciplina.nomecarga,
                "descricao" to disciplina.descricao,
                "criadoEm" to System.currentTimeMillis()
            )

            firestore.collection("salas")
                .document(salaId)
                .collection("disciplinas")
                .add(data)
                .addOnSuccessListener { docRef ->
                    // Atualiza o SQLite com o firestoreId
                    val disciplinaComFirestoreId = disciplina.copy(
                        id = localId,
                        firestoreId = docRef.id
                    )
                    dbHelper.updateDisciplina(disciplinaComFirestoreId)

                    Toast.makeText(this, getString(R.string.disciplina_criada_online), Toast.LENGTH_SHORT).show()
                    loadDisciplinas()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, getString(R.string.disciplina_salva_offline), Toast.LENGTH_SHORT).show()
                    loadDisciplinas()
                }
        } else {
            Toast.makeText(this, getString(R.string.erro_ao_adicionar), Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Atualiza no Firestore e no SQLite simultaneamente
     */
    private fun atualizarDisciplinaFirestoreESQLite(disciplina: Disciplina) {
        // Primeiro atualiza no SQLite
        val updated = dbHelper.updateDisciplina(disciplina)

        if (updated > 0) {
            Toast.makeText(this, getString(R.string.disciplina_atualizada_offline), Toast.LENGTH_SHORT).show()
            loadDisciplinas()

            // Depois tenta atualizar no Firestore
            if (disciplina.firestoreId != null) {
                val data = hashMapOf(
                    "nome" to disciplina.nome,
                    "professor" to disciplina.prof,
                    "cargaHoraria" to disciplina.nomecarga,
                    "descricao" to disciplina.descricao
                )

                firestore.collection("salas")
                    .document(salaId)
                    .collection("disciplinas")
                    .document(disciplina.firestoreId)
                    .update(data as Map<String, Any>)
                    .addOnSuccessListener {
                        Toast.makeText(this, getString(R.string.sincronizado_com_servidor), Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        // Falha silenciosa - já foi salvo localmente
                    }
            }
        } else {
            Toast.makeText(this, getString(R.string.erro_ao_atualizar), Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Deleta do Firestore e do SQLite simultaneamente
     */
    private fun deletarDisciplinaFirestoreESQLite(disciplina: Disciplina) {
        // Primeiro deleta do SQLite
        val deleted = dbHelper.deleteDisciplina(disciplina.id)

        if (deleted > 0) {
            Toast.makeText(this, getString(R.string.disciplina_excluida_offline), Toast.LENGTH_SHORT).show()
            loadDisciplinas()

            // Depois tenta deletar do Firestore
            if (disciplina.firestoreId != null) {
                firestore.collection("salas")
                    .document(salaId)
                    .collection("disciplinas")
                    .document(disciplina.firestoreId)
                    .delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, getString(R.string.sincronizado_com_servidor), Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        // Falha silenciosa - já foi deletado localmente
                    }
            }
        } else {
            Toast.makeText(this, getString(R.string.erro_ao_excluir), Toast.LENGTH_SHORT).show()
        }
    }
}
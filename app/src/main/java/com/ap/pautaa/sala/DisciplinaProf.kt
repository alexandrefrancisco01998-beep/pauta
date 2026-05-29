package com.ap.pautaa.sala

import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.os.Bundle
import android.graphics.drawable.ColorDrawable
import androidx.core.content.ContextCompat
import androidx.coordinatorlayout.widget.CoordinatorLayout
import android.view.Window
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import android.content.res.Configuration
import com.ap.pautaa.R
import com.ap.pautaa.sala.SQL.DisciplinaDatabaseHelper
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.FirebaseAuth
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class DisciplinaProf : BaseActivity() {

    // UI Components
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var adapter: DisciplinaAdapter

    // Data
    private lateinit var dbHelper: DisciplinaDatabaseHelper
    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private var turmaId: Long = -1L
    private var turmaNome: String = ""
    private var salaId: String = ""
    private var currentUserId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_disciplina)

        // Initialize Firebase
        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
        currentUserId = auth.currentUser?.uid ?: ""

        // Initialize SQLite
        dbHelper = DisciplinaDatabaseHelper(this)

        // Get data from intent
        getIntentData()

        // Initialize UI components
        setupToolbar()
        initializeViews()
        setupRecyclerView()

        // Apply theme styles
        val isLightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_NO
        applyThemeStyles(isLightMode)

        // Load data
        loadDisciplinas()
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

    // ========== INITIALIZATION ==========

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
            // ===== VALIDAÇÃO DE LIMITE ANTES DE ABRIR O DIALOG =====
            if (salaId.isNotEmpty()) {
                verificarLimiteAntesDeAdicionar()
            } else {
                showAddDisciplinaDialog()
            }
        }
    }

    private fun setupRecyclerView() {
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

    // ========== VALIDAÇÃO DE LIMITE ==========

    private fun verificarLimiteAntesDeAdicionar() {
        currentUserId = auth.currentUser?.uid ?: ""

        if (currentUserId.isEmpty()) {
            Toast.makeText(this, getString(R.string.usuario_nao_autenticado), Toast.LENGTH_SHORT).show()
            return
        }

        firestore.collection("salas")
            .document(salaId)
            .get()
            .addOnSuccessListener { salaDoc ->
                if (!salaDoc.exists()) {
                    Toast.makeText(this, getString(R.string.sala_nao_encontrada), Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                val criadorId = salaDoc.getString("criadorId")

                // Criador não tem limite
                if (currentUserId == criadorId) {
                    showAddDisciplinaDialog()
                    return@addOnSuccessListener
                }

                // ✅ Busca na subcoleção correta
                firestore.collection("salas")
                    .document(salaId)
                    .collection("membros")
                    .document(currentUserId)
                    .get()
                    .addOnSuccessListener { membroDoc ->
                        if (!membroDoc.exists()) {
                            Toast.makeText(this, getString(R.string.voce_nao_e_membro_desta_sala), Toast.LENGTH_SHORT).show()
                            return@addOnSuccessListener
                        }

                        val limiteDisciplinas = (membroDoc.getLong("limiteDisciplinas"))?.toInt()

                        when {
                            limiteDisciplinas == null -> showAddDisciplinaDialog() // sem limite
                            limiteDisciplinas == 0 -> mostrarDialogBloqueado()
                            else -> contarDisciplinasDoUsuario(limiteDisciplinas)
                        }
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Erro ao verificar membro: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao verificar limite: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }
    private fun contarDisciplinasDoUsuario(limite: Int) {
        firestore.collection("salas")
            .document(salaId)
            .collection("disciplinas")
            .whereEqualTo("criadorId", currentUserId)
            .get()
            .addOnSuccessListener { documents ->
                val totalCriadas = documents.size()

                if (totalCriadas >= limite) {
                    // Atingiu o limite
                    mostrarDialogLimiteAtingido(totalCriadas, limite)
                } else {
                    // Pode adicionar
                    showAddDisciplinaDialog()
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao contar disciplinas: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun mostrarDialogBloqueado() {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.adicao_bloqueada))
            .setMessage(getString(R.string.o_administrador_da_sala_bloqueou_sua_capacidade_de))
            .setPositiveButton("Entendi", null)
            .setIcon(android.R.drawable.ic_dialog_alert)
            .show()
    }

    private fun mostrarDialogLimiteAtingido(atual: Int, limite: Int) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.limite_atingido))
            .setMessage("Você atingiu o limite de disciplinas!\n\n Suas disciplinas: $atual/$limite\n\nPara adicionar mais disciplinas, remova alguma existente ou solicite ao administrador que aumente seu limite.")
            .setPositiveButton("Entendi", null)
            .setNeutralButton(getString(R.string.ver_minhas_disciplinas)) { _, _ ->
                // Já está na tela de disciplinas
            }
            .setIcon(android.R.drawable.ic_dialog_info)
            .show()
    }

    // ========== DATA LOADING ==========

    private fun loadDisciplinas() {
        if (salaId.isNotEmpty()) {
            loadDisciplinasFromFirestore()
        } else {
            loadDisciplinasFromSQLite()
        }
    }

    private fun loadDisciplinasFromSQLite() {
        val disciplinas = dbHelper.getDisciplinasByTurmaId(turmaId)
        updateUIWithDisciplinas(disciplinas)
    }

    private fun loadDisciplinasFromFirestore() {
        if (currentUserId.isEmpty()) {
            Toast.makeText(this, getString(R.string.usuario_nao_autenticado), Toast.LENGTH_SHORT).show()
            updateUIWithDisciplinas(emptyList())
            return
        }

        firestore.collection("salas")
            .document(salaId)
            .collection("disciplinas")
            .whereEqualTo("criadorId", currentUserId)
            .get()
            .addOnSuccessListener { documents ->
                val disciplinas = documents.mapNotNull { doc ->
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

                if (disciplinas.isEmpty()) {
                    updateUIWithDisciplinas(emptyList())
                } else {
                    updateUIWithDisciplinas(disciplinas)
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao carregar: ${e.message}", Toast.LENGTH_SHORT).show()
                updateUIWithDisciplinas(emptyList())
            }
    }

    private fun updateUIWithDisciplinas(disciplinas: List<Disciplina>) {
        adapter.updateDisciplinas(disciplinas)

        if (disciplinas.isEmpty()) {
            recyclerView.visibility = View.GONE
            emptyView.visibility = View.VISIBLE
            if (salaId.isNotEmpty()) {
                emptyView.text = "Nenhuma disciplina criada ainda.\nToque no + para adicionar sua primeira disciplina!"
            } else {
                emptyView.text = "Nenhuma disciplina cadastrada"
            }
        } else {
            recyclerView.visibility = View.VISIBLE
            emptyView.visibility = View.GONE
        }
    }

    // ========== NAVIGATION ==========

    private fun navigateToNotaActivity(disciplina: Disciplina) {
        val intent = Intent(this, NotaActivity::class.java).apply {
            putExtra("TURMA_ID", turmaId)
            putExtra("DISCIPLINA_ID", disciplina.id)
            putExtra("nome", disciplina.nome)
            putExtra("descricao", disciplina.descricao)
            putExtra("SALA_ID", salaId)
            putExtra("FIRESTORE_ID", disciplina.firestoreId)
        }
        startActivity(intent)
    }

    // ========== DIALOGS ==========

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
                    salvarDisciplinaFirestore(novaDisciplina)
                } else {
                    val id = dbHelper.insertDisciplina(novaDisciplina)
                    if (id > 0) {
                        Toast.makeText(this, getString(R.string.disciplina_adicionada_2), Toast.LENGTH_SHORT).show()
                        loadDisciplinas()
                    } else {
                        Toast.makeText(this, getString(R.string.erro_ao_adicionar_2), Toast.LENGTH_SHORT).show()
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
                    atualizarDisciplinaFirestore(disciplinaAtualizada)
                } else {
                    val updated = dbHelper.updateDisciplina(disciplinaAtualizada)
                    if (updated > 0) {
                        Toast.makeText(this, getString(R.string.disciplina_atualizada_2), Toast.LENGTH_SHORT).show()
                        loadDisciplinas()
                    } else {
                        Toast.makeText(this, getString(R.string.erro_ao_atualizar_2), Toast.LENGTH_SHORT).show()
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
                    deletarDisciplinaFirestore(disciplina)
                } else {
                    val deleted = dbHelper.deleteDisciplina(disciplina.id)
                    if (deleted > 0) {
                        Toast.makeText(this, getString(R.string.disciplina_excluida_2), Toast.LENGTH_SHORT).show()
                        loadDisciplinas()
                    } else {
                        Toast.makeText(this, getString(R.string.erro_ao_excluir_2), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(getString(R.string.nao), null)
            .show()
    }

    // ========== FIRESTORE OPERATIONS ==========

    private fun salvarDisciplinaFirestore(disciplina: Disciplina) {
        val data = hashMapOf(
            "nome" to disciplina.nome,
            "professor" to disciplina.prof,
            "cargaHoraria" to disciplina.nomecarga,
            "descricao" to disciplina.descricao,
            "criadorId" to currentUserId,
            "criadoEm" to System.currentTimeMillis()
        )

        firestore.collection("salas")
            .document(salaId)
            .collection("disciplinas")
            .add(data)
            .addOnSuccessListener {
                Toast.makeText(this, getString(R.string.disciplina_criada_no_firestore), Toast.LENGTH_SHORT).show()
                loadDisciplinas()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, " Erro: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun atualizarDisciplinaFirestore(disciplina: Disciplina) {
        val data = hashMapOf(
            "nome" to disciplina.nome,
            "professor" to disciplina.prof,
            "cargaHoraria" to disciplina.nomecarga,
            "descricao" to disciplina.descricao
        )

        firestore.collection("salas")
            .document(salaId)
            .collection("disciplinas")
            .document(disciplina.firestoreId!!)
            .update(data as Map<String, Any>)
            .addOnSuccessListener {
                Toast.makeText(this, getString(R.string.disciplina_atualizada_2), Toast.LENGTH_SHORT).show()
                loadDisciplinas()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, " Erro: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun deletarDisciplinaFirestore(disciplina: Disciplina) {
        firestore.collection("salas")
            .document(salaId)
            .collection("disciplinas")
            .document(disciplina.firestoreId!!)
            .delete()
            .addOnSuccessListener {
                Toast.makeText(this, getString(R.string.disciplina_excluida_2), Toast.LENGTH_SHORT).show()
                loadDisciplinas()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, " Erro: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // ========== THEME ==========

    private fun applyThemeStyles(isLightMode: Boolean) {
        changeStatusBarColor(isLightMode)
        updateUIForTheme(isLightMode)
    }

    private fun updateUIForTheme(isLightMode: Boolean) {
        val coordinatorLayout = findViewById<CoordinatorLayout>(R.id.coordinatorLayout)
        val toolbar = findViewById<Toolbar>(R.id.toolbar)

        val backgroundColor = if (isLightMode) {
            ContextCompat.getColor(this, R.color.color_surface)
        } else {
            ContextCompat.getColor(this, R.color.color_surface)
        }
        coordinatorLayout.setBackgroundColor(backgroundColor)

        toolbar.background = ColorDrawable(
            if (isLightMode) {
                ContextCompat.getColor(this, R.color.color_accent)
            } else {
                ContextCompat.getColor(this, R.color.color_primary_dark)
            }
        )
    }

    private fun changeStatusBarColor(isLightMode: Boolean) {
        val window: Window = window

        if (isLightMode) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_accent)
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        } else {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_primary_dark)
            window.decorView.systemUiVisibility = 0
        }
    }
}
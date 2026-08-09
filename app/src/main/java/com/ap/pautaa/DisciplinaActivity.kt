package com.ap.pautaa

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
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.repositorio.DisciplinaRepository
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.launch
import android.content.res.Configuration
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.WindowInsetsControllerCompat
import com.ap.pautaa.configuracoes.BaseActivity
import com.ap.pautaa.notas.NotaActivity
import com.ap.pautaa.repositorio.ProfileRedirectHelper

class DisciplinaActivity : BaseActivity() {

    // UI Components
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var adapter: DisciplinaAdapter

    // Data
    private lateinit var disciplinaRepository: DisciplinaRepository
    private lateinit var viewModel: DisciplinaViewModel
    private var turmaId: Long = -1L
    private var turmaNome: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_disciplina)
        AppCompatDelegate.setDefaultNightMode(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )
        // Get data from intent
        getIntentData()

        // Initialize UI components
        setupToolbar()
        initializeViews()
        setupRecyclerView()

        // Initialize data components
        initializeViewModel()
        initializeRepository()




        // Load data
        observeViewModel()

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightMode()


    }
    private fun isLightMode(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uiMode = resources.configuration.uiMode
            (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) !=
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
        } else {
            true
        }
    }
    override fun onResume() {
        super.onResume()
        loadDisciplinas()
        ProfileRedirectHelper.verificarPerfilCompleto(this)
    }

    // Navigation
    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }



    // Initialization methods
    private fun getIntentData() {
        turmaId = intent.getLongExtra("TURMA_ID", -1L)
        turmaNome = intent.getStringExtra("SALA_NOME") ?: "Turma"

        if (turmaId == -1L) {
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

    private fun initializeViewModel() {
        viewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        ).get(DisciplinaViewModel::class.java)
    }

    private fun initializeRepository() {
        disciplinaRepository = DisciplinaRepository(this)
    }

    private fun observeViewModel() {
        viewModel.buscarDisciplinasPorTurmaId(turmaId).observe(this) { lista ->
            updateUIWithDisciplinas(lista)
        }
    }

    // Data operations
    private fun loadDisciplinas() {
        // Observe the LiveData from ViewModel or Repository
        viewModel.buscarDisciplinasPorTurmaId(turmaId).observe(this) { disciplinas ->
            // Atualiza a UI quando as disciplinas forem carregadas
            updateUIWithDisciplinas(disciplinas)
        }
    }


    private fun updateUIWithDisciplinas(disciplinas: List<Disciplina>) {
        adapter.updateDisciplinas(disciplinas)

        if (disciplinas.isEmpty()) {
            recyclerView.visibility = View.GONE
            emptyView.visibility = View.VISIBLE
        } else {
            recyclerView.visibility = View.VISIBLE
            emptyView.visibility = View.GONE
        }
    }

    // Navigation helpers
    private fun navigateToNotaActivity(disciplina: Disciplina) {
        val intent = Intent(this, NotaActivity::class.java).apply {
            putExtra("TURMA_ID", turmaId)
            putExtra("TURMA_NOME", turmaNome)
            putExtra("DISCIPLINA_ID", disciplina.id)
            putExtra("nome", disciplina.nome)
            putExtra("descricao", disciplina.descricao)
            putExtra("PROFESSOR_NOME", disciplina.prof)
        }
        startActivity(intent)
    }

    // Dialog management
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
                val nomecarga = edtCargaHoraria.text.toString().trim()
                val descricao = edtDescricao.text.toString().trim()

                if (nome.isNotEmpty()) {
                    val novaDisciplina = Disciplina(
                        nome = nome,
                        nomecarga = nomecarga,
                        prof = prof,
                        descricao = descricao,
                        turmaId = turmaId
                    )

                    lifecycleScope.launch {
                        disciplinaRepository.saveDisciplina(novaDisciplina)
                        loadDisciplinas()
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

        // Preencher campos com dados da disciplina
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

                if (nome.isNotEmpty()) {
                    val disciplinaAtualizada = disciplina.copy(
                        nome = nome,
                        prof = professor,
                        nomecarga = cargaHoraria,
                        descricao = descricao
                    )

                    lifecycleScope.launch {
                        viewModel.atualizarDisciplina(disciplinaAtualizada)

                        // Recarregar a lista após atualização para atualizar a UI
                        loadDisciplinas()

                        runOnUiThread {
                            Toast.makeText(this@DisciplinaActivity, getString(R.string.disciplina_atualizada_com_sucesso), Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    Toast.makeText(this, getString(R.string.o_nome_da_disciplina_e_obrigatorio), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showDeleteConfirmationDialog(disciplina: Disciplina) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.excluir_disciplina))
            .setMessage(String.format(getString(R.string.tem_certeza_que_deseja_excluir_a_disciplina), disciplina.nome))
            .setPositiveButton(getString(R.string.sim)) { _, _ ->
                lifecycleScope.launch {
                    viewModel.deletarDisciplina(disciplina)
                    loadDisciplinas()
                    Toast.makeText(this@DisciplinaActivity, getString(R.string.disciplina_excluida_com_sucesso), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(getString(R.string.nao), null)
            .show()
    }
}




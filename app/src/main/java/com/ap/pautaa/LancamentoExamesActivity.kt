package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.text.InputType
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem

import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.dao.DisciplinaDao
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LancamentoExamesActivity : BaseActivity() {

    private lateinit var mtHelper: MTHelper
    private lateinit var exameHelper: ExameHelper
    private lateinit var alunoHelper: AlunoHelper
    private lateinit var disciplinaDao: DisciplinaDao

    private lateinit var toolbar: androidx.appcompat.widget.Toolbar
    private lateinit var cardSelecao: View
    private lateinit var spinnerDisciplinas: Spinner
    private lateinit var spinnerChamada: Spinner
    private lateinit var recyclerViewAlunos: RecyclerView
    private lateinit var tvTotalAlunos: TextView
    private lateinit var tvRealizados: TextView
    private lateinit var tvPendentes: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvStatusSalvamento: TextView

    private var turmaId: Long = -1
    private var turmaNome: String = ""
    private val disciplinas = mutableListOf<DisciplinaSimples>()
    private val alunos = mutableListOf<AlunoExame>()
    private lateinit var adapter: ExamesAdapter

    private var isCardVisible = false
    private var allowTextInput = false // false = apenas números, true = aceita texto

    private var menuNumericOnly: MenuItem? = null
    private var menuAllowText: MenuItem? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )
        setContentView(R.layout.activity_lancamento_exames)

        toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Lançamento de Exames"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        turmaId = intent.getLongExtra("TURMA_ID", -1)
        turmaNome = intent.getStringExtra("TURMA_NOME") ?: "Turma"

        if (turmaId == -1L) {
            Toast.makeText(this, getString(R.string.erro_turma_nao_identificada), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        mtHelper = MTHelper(this)
        exameHelper = ExameHelper(this)
        alunoHelper = AlunoHelper(this)
        disciplinaDao = AppDatabase.getDatabase(this).disciplinaDao()

        initViews()
        setupRecyclerView()
        carregarDisciplinas()
        setupListeners()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_lancamento_exames, menu)

        menuNumericOnly = menu?.findItem(R.id.input_numeric_only)
        menuAllowText = menu?.findItem(R.id.input_allow_text)

        updateInputMenuState()

        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_toggle_filters -> {
                toggleCardVisibility()
                item.setIcon(
                    if (isCardVisible)
                        android.R.drawable.ic_menu_close_clear_cancel
                    else
                        android.R.drawable.ic_menu_close_clear_cancel
                )
                true
            }
            R.id.input_numeric_only -> {
                if (allowTextInput) {
                    allowTextInput = false
                    updateInputMenuState()
                    adapter.notifyDataSetChanged()
                    Toast.makeText(this, getString(R.string.modo_apenas_numeros_0_20), Toast.LENGTH_SHORT).show()
                }
                true
            }
            R.id.input_allow_text -> {
                if (!allowTextInput) {
                    allowTextInput = true
                    updateInputMenuState()
                    adapter.notifyDataSetChanged()
                    Toast.makeText(this, getString(R.string.modo_aceita_texto_livre), Toast.LENGTH_SHORT).show()
                }
                true
            }
            R.id.action_statistics -> {
                mostrarEstatisticas()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun updateInputMenuState() {
        menuNumericOnly?.isChecked = !allowTextInput
        menuAllowText?.isChecked = allowTextInput
    }

    private fun toggleCardVisibility() {
        if (isCardVisible) {
            val slideUp = AnimationUtils.loadAnimation(this, R.anim.slide_up)
            cardSelecao.startAnimation(slideUp)
            cardSelecao.visibility = View.GONE
        } else {
            cardSelecao.visibility = View.VISIBLE
            val slideDown = AnimationUtils.loadAnimation(this, R.anim.slide_down)
            cardSelecao.startAnimation(slideDown)
        }
        isCardVisible = !isCardVisible
    }

    private fun initViews() {
        cardSelecao = findViewById(R.id.cardSelecao)
        spinnerDisciplinas = findViewById(R.id.spinnerDisciplinas)
        spinnerChamada = findViewById(R.id.spinnerChamada)
        recyclerViewAlunos = findViewById(R.id.recyclerViewAlunos)
        tvTotalAlunos = findViewById(R.id.tvTotalAlunos)
        tvRealizados = findViewById(R.id.tvRealizados)
        tvPendentes = findViewById(R.id.tvPendentes)
        progressBar = findViewById(R.id.progressBar)
        tvStatusSalvamento = findViewById(R.id.tvStatusSalvamento)

        cardSelecao.visibility = View.GONE

        val chamadas = arrayOf("1ª Chamada", "2ª Chamada")
        spinnerChamada.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            chamadas
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
    }

    private fun setupRecyclerView() {
        adapter = ExamesAdapter(
            context = this,
            alunos = alunos,
            isEducacaoFisica = ::isEducacaoFisica,
            getAllowTextInput = ::getAllowTextInput,
            onNotaChanged = { posicao, nota ->
                alunos[posicao].notaExame = nota
                atualizarContadores()
            },
            onFocusLost = { posicao ->
                salvarNotaAutomaticamente(posicao)
            }
        )

        recyclerViewAlunos.layoutManager = LinearLayoutManager(this)
        recyclerViewAlunos.adapter = adapter
    }

    private fun isEducacaoFisica(): Boolean {
        val disciplinaSelecionada = spinnerDisciplinas.selectedItemPosition
        if (disciplinaSelecionada < 0 || disciplinaSelecionada >= disciplinas.size) return false

        val nomeDisciplina = disciplinas[disciplinaSelecionada].nome.trim()
        val nomeNormalizado = nomeDisciplina
            .replace(".", "", ignoreCase = true)
            .replace(" ", "", ignoreCase = true)
            .lowercase()

        return nomeNormalizado.contains("educacaofisica") ||
                nomeNormalizado.contains("edfisica") ||
                nomeNormalizado.contains("edf") ||
                nomeNormalizado == "educacaofisica" ||
                nomeNormalizado == "edcfisica" ||
                nomeNormalizado == "E.F" ||
                nomeNormalizado == "Ed.Fisica" ||
                nomeNormalizado.startsWith("edf")
    }

    private fun getAllowTextInput(): Boolean {
        return allowTextInput
    }

    private fun setupListeners() {
        spinnerDisciplinas.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (disciplinas.isNotEmpty()) {
                    adapter.notifyDataSetChanged()
                    carregarAlunosDisciplina()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        spinnerChamada.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (disciplinas.isNotEmpty()) {
                    carregarAlunosDisciplina()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun carregarDisciplinas() {
        lifecycleScope.launch {
            progressBar.visibility = View.VISIBLE

            val disciplinasCarregadas = withContext(Dispatchers.IO) {
                val disciplinasList = disciplinaDao.buscarPorTurmaIdSync(turmaId)
                disciplinasList.map {
                    DisciplinaSimples(it.id, it.nome)
                }
            }

            disciplinas.clear()
            disciplinas.addAll(disciplinasCarregadas)

            if (disciplinas.isEmpty()) {
                Toast.makeText(
                    this@LancamentoExamesActivity,
                    "Nenhuma disciplina encontrada para esta turma",
                    Toast.LENGTH_LONG
                ).show()
                progressBar.visibility = View.GONE
                return@launch
            }

            val nomeDisciplinas = disciplinas.map { it.nome }
            spinnerDisciplinas.adapter = ArrayAdapter(
                this@LancamentoExamesActivity,
                android.R.layout.simple_spinner_item,
                nomeDisciplinas
            ).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }

            if (disciplinas.isNotEmpty()) {
                carregarAlunosDisciplina()
            }

            progressBar.visibility = View.GONE
        }
    }

    private fun carregarAlunosDisciplina() {
        val disciplinaSelecionada = spinnerDisciplinas.selectedItemPosition
        if (disciplinaSelecionada < 0 || disciplinaSelecionada >= disciplinas.size) return

        val disciplinaId = disciplinas[disciplinaSelecionada].id
        val chamada = spinnerChamada.selectedItemPosition + 1

        lifecycleScope.launch {
            progressBar.visibility = View.VISIBLE

            val alunosCarregados = withContext(Dispatchers.IO) {
                val todosAlunos = alunoHelper.getAlunosByTurma(turmaId)

                todosAlunos.mapNotNull { aluno ->
                    val mtRegistro = mtHelper.obterMTAluno(aluno.id, turmaId, disciplinaId)

                    if (chamada == 2) {
                        val fezPrimeiraChamada = exameHelper.obterExameAluno(
                            aluno.id,
                            disciplinaId,
                            1
                        ) != null

                        if (fezPrimeiraChamada) {
                            return@mapNotNull null
                        }
                    }

                    val exameExistente = exameHelper.obterExameAluno(
                        aluno.id,
                        disciplinaId,
                        chamada
                    )

                    AlunoExame(
                        alunoId = aluno.id,
                        alunoNome = aluno.nome,
                        mediaFinal = mtRegistro?.mediaFinal,
                        notaExame = exameExistente?.nota,
                        podeRealizarExame = true
                    )
                }.sortedBy { it.alunoNome }
            }

            alunos.clear()
            alunos.addAll(alunosCarregados)
            adapter.notifyDataSetChanged()

            atualizarContadores()
            progressBar.visibility = View.GONE

            if (chamada == 2 && alunos.isEmpty()) {
                Toast.makeText(
                    this@LancamentoExamesActivity,
                    "Todos os alunos já realizaram a 1ª chamada",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun atualizarContadores() {
        val total = alunos.size
        val realizados = alunos.count { it.notaExame != null }
        val pendentes = alunos.count { it.notaExame == null }

        tvTotalAlunos.post { tvTotalAlunos.text = "$total" }
        tvRealizados.post { tvRealizados.text = "$realizados" }
        tvPendentes.post { tvPendentes.text = "$pendentes" }
    }

    private fun salvarNotaAutomaticamente(posicao: Int) {
        if (alunos.isEmpty()) {
            tvStatusSalvamento.text = "Lista vazia, ignorando salvamento"
            tvStatusSalvamento.setTextColor(0xFFFF9800.toInt())
            tvStatusSalvamento.visibility = View.VISIBLE
            Handler(Looper.getMainLooper()).postDelayed({
                tvStatusSalvamento.visibility = View.GONE
            }, 1500)
            return
        }

        if (posicao < 0 || posicao >= alunos.size) {
            tvStatusSalvamento.text = "Índice inválido"
            tvStatusSalvamento.setTextColor(0xFFF44336.toInt())
            tvStatusSalvamento.visibility = View.VISIBLE
            Handler(Looper.getMainLooper()).postDelayed({
                tvStatusSalvamento.visibility = View.GONE
            }, 1500)
            return
        }

        val disciplinaSelecionada = spinnerDisciplinas.selectedItemPosition
        if (disciplinaSelecionada < 0 || disciplinaSelecionada >= disciplinas.size) return

        val aluno = alunos[posicao]
        val nota = aluno.notaExame

        val disciplinaId = disciplinas[disciplinaSelecionada].id
        val chamada = spinnerChamada.selectedItemPosition + 1

        lifecycleScope.launch {
            withContext(Dispatchers.Main) {
                tvStatusSalvamento.text = if (nota == null) "Removendo..." else "Salvando..."
                tvStatusSalvamento.visibility = View.VISIBLE
            }

            val sucesso = withContext(Dispatchers.IO) {
                if (nota == null) {
                    exameHelper.removerExame(
                        alunoId = aluno.alunoId,
                        disciplinaId = disciplinaId,
                        chamada = chamada
                    )
                } else {
                    val notaParaSalvar: Any = when (nota) {
                        is Float -> nota
                        is String -> {
                            // Tenta converter para Float, se falhar salva como String
                            nota.toFloatOrNull() ?: nota
                        }
                        else -> nota
                    }

                    // Se for Float, salvar como Float, senão salvar como String
                    val notaFloat = when (notaParaSalvar) {
                        is Float -> notaParaSalvar
                        is String -> notaParaSalvar.toFloatOrNull() ?: 0f
                        else -> 0f
                    }

                    exameHelper.lancarExame(
                        alunoId = aluno.alunoId,
                        disciplinaId = disciplinaId,
                        nota = notaFloat,
                        chamada = chamada
                    )
                }
            }

            withContext(Dispatchers.Main) {
                if (sucesso) {
                    tvStatusSalvamento.text = if (nota == null) "Removido com sucesso" else "Salvo com sucesso"
                    tvStatusSalvamento.setTextColor(0xFF4CAF50.toInt())
                } else {
                    tvStatusSalvamento.text = if (nota == null) "Erro ao remover" else "Erro ao salvar"
                    tvStatusSalvamento.setTextColor(0xFFF44336.toInt())
                }

                Handler(Looper.getMainLooper()).postDelayed({
                    tvStatusSalvamento.visibility = View.GONE
                }, 2000)

                if (posicao < alunos.size) adapter.notifyItemChanged(posicao)
                atualizarContadores()
            }
        }
    }

    private fun mostrarEstatisticas() {
        val disciplinaSelecionada = spinnerDisciplinas.selectedItemPosition
        if (disciplinaSelecionada < 0) {
            Toast.makeText(this, getString(R.string.selecione_uma_disciplina), Toast.LENGTH_SHORT).show()
            return
        }

        val disciplinaId = disciplinas[disciplinaSelecionada].id
        val disciplinaNome = disciplinas[disciplinaSelecionada].nome
        val chamada = spinnerChamada.selectedItemPosition + 1

        lifecycleScope.launch {
            progressBar.visibility = View.VISIBLE

            val stats = withContext(Dispatchers.IO) {
                exameHelper.obterEstatisticas(disciplinaId, chamada)
            }

            progressBar.visibility = View.GONE

            val mensagem = buildString {
                append("Estatísticas de Exames\n\n")
                append("Disciplina: $disciplinaNome\n")
                append("Chamada: ${chamada}ª\n\n")

                if (isEducacaoFisica() || allowTextInput) {
                    append("Total Realizados: ${stats["total_realizados"] ?: 0}\n\n")
                    append("Estatísticas numéricas não disponíveis\n")
                    append("(Modo texto ativado ou Educação Física)")
                } else {
                    append("Total Realizados: ${stats["total_realizados"] ?: 0}\n")
                    append("Média: ${String.format("%.2f", stats["media_exames"] ?: 0.0)}\n")
                    append("Menor Nota: ${String.format("%.2f", stats["menor_nota"] ?: 0.0)}\n")
                    append("Maior Nota: ${String.format("%.2f", stats["maior_nota"] ?: 0.0)}\n")
                    append("Aprovados: ${stats["aprovados"] ?: 0}\n")
                    append("Reprovados: ${stats["reprovados"] ?: 0}")
                }
            }

            AlertDialog.Builder(this@LancamentoExamesActivity)
                .setTitle("Estatísticas")
                .setMessage(mensagem)
                .setPositiveButton("OK", null)
                .show()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }

    // ==================== DATA CLASSES ====================

    data class DisciplinaSimples(
        val id: Long,
        val nome: String
    )

    data class AlunoExame(
        val alunoId: Long,
        val alunoNome: String,
        val mediaFinal: Float?,
        var notaExame: Any?,
        val podeRealizarExame: Boolean
    )

    // ==================== ADAPTER ====================
    class ExamesAdapter(
        private val context: android.content.Context,
        private val alunos: List<AlunoExame>,
        private val isEducacaoFisica: () -> Boolean,
        private val getAllowTextInput: () -> Boolean,
        private val onNotaChanged: (posicao: Int, nota: Any?) -> Unit,
        private val onFocusLost: (posicao: Int) -> Unit
    ) : RecyclerView.Adapter<ExamesAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvNomeAluno: TextView = view.findViewById(R.id.tvNomeAluno)
            val tvMediaFinal: TextView = view.findViewById(R.id.tvMediaFinal)
            val etNotaExame: EditText = view.findViewById(R.id.etNotaExame)
            val tvStatus: TextView = view.findViewById(R.id.tvStatus)
            val materialCardView: LinearLayout = view.findViewById(R.id.cardview)

            var textWatcher: TextWatcher? = null
            var focusChangeListener: View.OnFocusChangeListener? = null
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_aluno_exame, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val currentPosition = holder.adapterPosition
            if (currentPosition == RecyclerView.NO_POSITION) return

            val aluno = alunos[currentPosition]
            val isEdFisica = isEducacaoFisica()
            val allowText = getAllowTextInput()

            holder.tvNomeAluno.text = aluno.alunoNome
            holder.tvMediaFinal.text = "MF: ${aluno.mediaFinal?.let { String.format("%.2f", it) } ?: "-"}"

            // Configurar tipo de input
            when {
                isEdFisica -> {
                    // Ed. Física sempre aceita texto
                    holder.etNotaExame.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                    holder.etNotaExame.hint = "Bom/Suficiente/Insuficiente"
                }
                allowText -> {
                    // Modo texto livre ativado
                    holder.etNotaExame.inputType = InputType.TYPE_CLASS_TEXT
                    holder.etNotaExame.hint = "Texto livre"
                }
                else -> {
                    // Modo numérico (padrão)
                    holder.etNotaExame.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                    holder.etNotaExame.hint = "0-20"
                }
            }

            holder.tvStatus.text = when {
                aluno.notaExame != null -> "Lançado"
                else -> "Pendente"
            }

            holder.etNotaExame.isEnabled = true

            holder.textWatcher?.let { holder.etNotaExame.removeTextChangedListener(it) }
            holder.focusChangeListener?.let { holder.etNotaExame.onFocusChangeListener = null }

            holder.etNotaExame.setText(
                when (val nota = aluno.notaExame) {
                    is Float -> nota.toString()
                    is String -> nota
                    else -> ""
                }
            )

            val newTextWatcher = object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

                override fun afterTextChanged(s: Editable?) {
                    val pos = holder.adapterPosition
                    if (pos == RecyclerView.NO_POSITION || pos >= alunos.size) return

                    val texto = s?.toString()?.trim() ?: ""

                    if (texto.isEmpty()) {
                        onNotaChanged(pos, null)
                        holder.etNotaExame.error = null
                        return
                    }

                    // Ed. Física ou modo texto livre: aceita qualquer texto
                    if (isEdFisica || allowText) {
                        holder.etNotaExame.error = null
                        onNotaChanged(pos, texto)
                        return
                    }

                    // Modo numérico: valida número
                    val nota = texto.toFloatOrNull()


                    if (nota == null) {
                        holder.etNotaExame.error = context.getString(R.string.digite_um_numero_valido)
                        onNotaChanged(pos, null)
                        return
                    }

                    if (nota < 0 || nota > 20) {
                        holder.etNotaExame.error = context.getString(R.string.nota_deve_estar_entre_0_e_20)
                        onNotaChanged(pos, null)
                        return
                    }

                    holder.etNotaExame.error = null
                    onNotaChanged(pos, nota)
                }
            }

            val newFocusListener = View.OnFocusChangeListener { _, hasFocus ->
                if (!hasFocus) {
                    val pos = holder.adapterPosition
                    if (pos == RecyclerView.NO_POSITION || pos >= alunos.size) return@OnFocusChangeListener

                    val texto = holder.etNotaExame.text.toString().trim()

                    // Salvar quando vazio (remover), é Ed. Física/texto livre, ou é número válido
                    if (texto.isEmpty() || isEdFisica || allowText || texto.toFloatOrNull() != null) {
                        onFocusLost(pos)
                    }
                }
            }

            holder.textWatcher = newTextWatcher
            holder.focusChangeListener = newFocusListener

            holder.etNotaExame.addTextChangedListener(newTextWatcher)
            holder.etNotaExame.onFocusChangeListener = newFocusListener
        }

        override fun getItemCount() = alunos.size

        override fun getItemId(position: Int): Long {
            return alunos[position].alunoId
        }
    }
}




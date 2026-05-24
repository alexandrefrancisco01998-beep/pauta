package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.app.ProgressDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.*
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * Activity para Encarregados consultarem notas usando código do aluno
 * Sistema PAUTAA - Ministério da Educação
 */
class ConsultaNotasEncarregadoActivity : BaseActivity() {

    private lateinit var inputCodigoLayout: EditText
    private lateinit var inputCodigo: EditText
    private lateinit var btnConsultar: Button
    private lateinit var layoutResultado: LinearLayout
    private lateinit var cardInfoAluno: LinearLayout
    private lateinit var txtNomeAluno: TextView
    private lateinit var txtNumeroAluno: TextView
    private lateinit var txtTurma: TextView
    private lateinit var recyclerDisciplinas: RecyclerView
    private lateinit var btnNovaConsulta: Button
    private lateinit var progressDialog: ProgressDialog
    private lateinit var backupManager: BackupManager

    private var dadosAluno: DadosConsultaAluno? = null

    companion object {
        private const val TAG = "ConsultaEncarregado"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_consulta_notas_encarregado)

        initializeViews()
        setupToolbar()
        setupListeners()
        changeStatusBarColor()
    }

    private fun initializeViews() {
        // Área de input
        inputCodigoLayout = findViewById(R.id.inputCodigo)
        inputCodigo = findViewById(R.id.inputCodigo)
        btnConsultar = findViewById(R.id.btnConsultar)

        // Área de resultado
        layoutResultado = findViewById(R.id.layoutResultado)
        cardInfoAluno = findViewById(R.id.cardInfoAluno)
        txtNomeAluno = findViewById(R.id.txtNomeAluno)
        txtNumeroAluno = findViewById(R.id.txtNumeroAluno)
        txtTurma = findViewById(R.id.txtTurma)
        recyclerDisciplinas = findViewById(R.id.recyclerDisciplinas)
        btnNovaConsulta = findViewById(R.id.btnNovaConsulta)

        // Configurar RecyclerView
        recyclerDisciplinas.layoutManager = LinearLayoutManager(this)

        // Inicializar BackupManager
        val appDatabase = AppDatabase.getDatabase(this)
        val alunoHelper = AlunoHelper(this)
        val googleDriveHelper = GoogleDriveHelper(this)

        backupManager = BackupManager(this, appDatabase, alunoHelper,googleDriveHelper)



        backupManager = BackupManager(this, appDatabase, alunoHelper, googleDriveHelper)

        // Ocultar resultado inicialmente
        layoutResultado.visibility = View.GONE
    }

    private fun setupToolbar() {
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            title = "Consultar Notas do Aluno"
            setDisplayHomeAsUpEnabled(true)
        }
    }

    private fun setupListeners() {
        btnConsultar.setOnClickListener {
            realizarConsulta()
        }

        btnNovaConsulta.setOnClickListener {
            resetarFormulario()
        }

        // Formatar input automaticamente (XXX-XXX)
        inputCodigo.addTextChangedListener(object : android.text.TextWatcher {
            private var isFormatting = false
            private var deletingHyphen = false
            private var hyphenStart = 0

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                if (isFormatting) return

                if (count == 1 && after == 0 && s?.getOrNull(start) == '-') {
                    deletingHyphen = true
                    hyphenStart = start
                }
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: android.text.Editable?) {
                if (isFormatting) return

                isFormatting = true

                val text = s.toString().replace("-", "").uppercase()

                if (text.length > 6) {
                    s?.replace(0, s.length, text.substring(0, 6))
                } else if (text.isNotEmpty()) {
                    val formatted = if (text.length > 3) {
                        "${text.substring(0, 3)}-${text.substring(3)}"
                    } else {
                        text
                    }

                    if (formatted != s.toString()) {
                        s?.replace(0, s.length, formatted)
                    }
                }

                isFormatting = false
            }
        })
    }

    private fun realizarConsulta() {
        val codigo = inputCodigo.text.toString().trim()

        // Validação
        if (codigo.isEmpty()) {
            inputCodigoLayout.error = getString(R.string.digite_o_codigo_do_aluno)
            return
        }

        val codigoLimpo = codigo.replace("-", "")
        if (codigoLimpo.length != 6) {
            inputCodigoLayout.error = getString(R.string.o_codigo_deve_ter_6_caracteres_formato_xxx_xxx)
            return
        }

        inputCodigoLayout.error = null

        // Mostrar progress dialog
        progressDialog = ProgressDialog(this).apply {
            setMessage("Buscando informações do aluno...")
            setCancelable(false)
            show()
        }

        // Realizar consulta via BackupManager
        backupManager.consultarNotasPorCodigoAluno(
            codigoAluno = codigo,
            onSucesso = { dados ->
                progressDialog.dismiss()
                dadosAluno = dados
                exibirResultado(dados)
            },
            onErro = { mensagem ->
                progressDialog.dismiss()
                Toast.makeText(
                    this,
                    "Erro ao consultar: $mensagem",
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }

    private fun exibirResultado(dados: DadosConsultaAluno) {
        // Ocultar área de input
        findViewById<LinearLayout>(R.id.sectionInput).visibility = View.GONE

        // Exibir área de resultado
        layoutResultado.visibility = View.VISIBLE

        // Preencher informações do aluno
        txtNomeAluno.text = dados.alunoNome
        txtNumeroAluno.text = "Nº ${dados.alunoNumero}"
        txtTurma.text = dados.turmaNome

        // Configurar adapter do RecyclerView
        val adapter = DisciplinasAdapter(
            disciplinas = dados.disciplinas,
            onClick = { disciplina ->
                abrirDetalhesNota(disciplina)
            }
        )
        recyclerDisciplinas.adapter = adapter

        // Animação suave
        layoutResultado.alpha = 0f
        layoutResultado.animate().alpha(1f).setDuration(300).start()
    }

    private fun abrirDetalhesNota(disciplina: DisciplinaComNotas) {
        // Preparar dados para passar para EtudiantsActivity
        val intent = Intent(this, DetalhesNotaEncarregadoActivity::class.java).apply {
            putExtra("aluno_nome", dadosAluno?.alunoNome)
            putExtra("aluno_numero", dadosAluno?.alunoNumero)
            putExtra("turma_nome", dadosAluno?.turmaNome)
            putExtra("disciplina_nome", disciplina.nomeDisciplina)
            putExtra("disciplina_professor", disciplina.professor)

            // Passar notas como array
            val notasArray = ArrayList<Pair<String, String>>()
            disciplina.notas.forEach { (campo, valor) ->
                notasArray.add(Pair(campo, valor))
            }
            putExtra("notas", notasArray)
        }
        startActivity(intent)
    }

    private fun resetarFormulario() {
        findViewById<LinearLayout>(R.id.sectionInput).visibility = View.GONE
        layoutResultado.visibility = View.GONE
        inputCodigo.text?.clear()
        inputCodigoLayout.error = null
        dadosAluno = null
    }

    private fun changeStatusBarColor() {
        val window: Window = window
        window.statusBarColor = ContextCompat.getColor(this, R.color.color_accent)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}
class DisciplinasAdapter(
    private val disciplinas: List<DisciplinaComNotas>,
    private val onClick: (DisciplinaComNotas) -> Unit
) : RecyclerView.Adapter<DisciplinasAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtNomeDisciplina: TextView = view.findViewById(R.id.txtNomeDisciplina)
        val txtProfessor: TextView = view.findViewById(R.id.txtProfessor)
        val txtNota1: TextView = view.findViewById(R.id.txtNota1)
        val txtNota2: TextView = view.findViewById(R.id.txtNota2)
        val txtNota3: TextView = view.findViewById(R.id.txtNota3)
        val txtMediaFinal: TextView = view.findViewById(R.id.txtMediaFinal)
        val iconStatus: ImageView = view.findViewById(R.id.iconStatus)
        val itemDisciplina: LinearLayout = view.findViewById(R.id.itemDisciplina)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_disciplina_encarregado, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val disciplina = disciplinas[position]

        holder.txtNomeDisciplina.text = disciplina.nomeDisciplina
        holder.txtProfessor.text = "Prof. ${disciplina.professor}"

        // Notas dos trimestres
        val notas = disciplina.notas
        holder.txtNota1.text = notas["campo_5"] ?: "--"
        holder.txtNota2.text = notas["campo_11"] ?: "--"
        holder.txtNota3.text = notas["campo_17"] ?: "--"

        // Calcular média final (apenas exemplo)
        val medias = listOfNotNull(
            notas["campo_5"]?.replace(",", ".")?.toDoubleOrNull(),
            notas["campo_11"]?.replace(",", ".")?.toDoubleOrNull(),
            notas["campo_17"]?.replace(",", ".")?.toDoubleOrNull()
        )

        val mediaFinal = if (medias.isNotEmpty()) {
            (medias.sum() / medias.size)
        } else null

        if (mediaFinal != null) {
            // Mostrar valor arredondado com vírgula
            holder.txtMediaFinal.text = String.format("%.1f", mediaFinal).replace(".", ",")
        } else {
            holder.txtMediaFinal.text = "--"
        }

        // Se média >= 10 -> verde e ícone visível
        if (mediaFinal != null && mediaFinal >= 10) {
            holder.iconStatus.visibility = View.VISIBLE

        } else {
            holder.iconStatus.visibility = View.GONE
        }

        // Clique em todo o item
        holder.itemDisciplina.setOnClickListener {
            onClick(disciplina)
        }
    }

    override fun getItemCount() = disciplinas.size
}


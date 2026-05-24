package com.ap.pautaa

import com.ap.pautaa.extensions.logScreenView
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import android.view.animation.AnimationUtils


class DialogAddAluno : BottomSheetDialogFragment() {

    //  Interface 
    interface AlunoDialogListener {
        fun onAlunoAdded(aluno: Aluno)
        fun updateTotals()
        fun updateEmptyState()
    }

    private var listener: AlunoDialogListener? = null
    private var disciplinaId: Long = 0

    //  Views 
    private lateinit var edtNome: TextInputEditText
    private lateinit var edtIdade: TextInputEditText
    private lateinit var rgGenero: RadioGroup
    private lateinit var rbMasculino: RadioButton
    private lateinit var rbFeminino: RadioButton
    private lateinit var cbDeficiencia: CheckBox
    private lateinit var containerTipoDeficiencia: LinearLayout
    private lateinit var rgTipoDeficiencia: RadioGroup
    private lateinit var cbOrfao: CheckBox
    private lateinit var containerTipoOrfao: LinearLayout
    private lateinit var rgTipoOrfao: RadioGroup
    private lateinit var btnSalvar: MaterialButton
    private lateinit var alunoHelper: AlunoHelper

    //  Companion 
    companion object {
        private const val ARG_DISCIPLINA_ID = "disciplina_id"

        fun newInstance(disciplinaId: Long, listener: AlunoDialogListener): DialogAddAluno {
            return DialogAddAluno().apply {
                arguments = Bundle().apply { putLong(ARG_DISCIPLINA_ID, disciplinaId) }
                this.listener = listener
            }
        }
    }

    //  Ciclo de vida 
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disciplinaId = arguments?.getLong(ARG_DISCIPLINA_ID) ?: 0
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.dialog_add_aluno, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        alunoHelper = AlunoHelper(requireContext())
        initializeViews(view)
        setupListeners()
    }

    override fun onDetach() {
        super.onDetach()
        listener = null
    }

    //  Inicialização 
    private fun initializeViews(view: View) {
        edtNome                  = view.findViewById(R.id.edt_nome)
        edtIdade                 = view.findViewById(R.id.edt_idade)
        rgGenero                 = view.findViewById(R.id.rg_genero)
        rbMasculino              = view.findViewById(R.id.rb_masculino)
        rbFeminino               = view.findViewById(R.id.rb_feminino)
        cbDeficiencia            = view.findViewById(R.id.cb_deficiencia)
        containerTipoDeficiencia = view.findViewById(R.id.container_tipo_deficiencia)
        rgTipoDeficiencia        = view.findViewById(R.id.rg_tipo_deficiencia)
        cbOrfao                  = view.findViewById(R.id.cb_orfao)
        containerTipoOrfao       = view.findViewById(R.id.container_tipo_orfao)
        rgTipoOrfao              = view.findViewById(R.id.rg_tipo_orfao)
        btnSalvar                = view.findViewById(R.id.btn_salvar)
    }

    //  Listeners 
    private fun setupListeners() {

        cbDeficiencia.setOnCheckedChangeListener { _, isChecked ->
            containerTipoDeficiencia.visibility = if (isChecked) View.VISIBLE else View.GONE
            if (!isChecked) rgTipoDeficiencia.clearCheck()
        }

        cbOrfao.setOnCheckedChangeListener { _, isChecked ->
            containerTipoOrfao.visibility = if (isChecked) View.VISIBLE else View.GONE
            if (!isChecked) rgTipoOrfao.clearCheck()
        }

        btnSalvar.setOnClickListener {
            validarENomeEDuplicar()
        }
    }

    //  Validação e duplicidade 
    private fun validarENomeEDuplicar() {
        val nome = edtNome.text.toString().trim()

        if (nome.isEmpty()) {
            Toast.makeText(requireContext(), getString(R.string.por_favor_insira_um_nome), Toast.LENGTH_SHORT).show()
            return
        }

        if (alunoHelper.alunoComNomeExiste(nome, disciplinaId)) {
            showDuplicarDialog(nome)
        } else {
            salvarAluno(nome)
        }
    }

    private fun showDuplicarDialog(nome: String) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(
            R.layout.fragment_confirmation_bottom_sheet, null
        )

        val txtNomeRepetido = dialogView.findViewById<TextView>(R.id.txt_nome_repetido)
        txtNomeRepetido.text = nome
        txtNomeRepetido.startAnimation(
            AnimationUtils.loadAnimation(requireContext(), R.anim.blink)
        )

        val alertDialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .create()
            .also { it.setCanceledOnTouchOutside(false) }

        dialogView.findViewById<Button>(R.id.btn_sim).setOnClickListener {
            alertDialog.dismiss()
            salvarAluno(nome)
        }
        dialogView.findViewById<Button>(R.id.btn_nao).setOnClickListener {
            alertDialog.dismiss()
        }

        alertDialog.show()
    }

    //  Salvar aluno manual 
    private fun salvarAluno(nome: String) {
        val idadeText = edtIdade.text.toString().trim()
        if (idadeText.isEmpty()) {
            Toast.makeText(requireContext(), getString(R.string.por_favor_insira_a_idade), Toast.LENGTH_SHORT).show()
            return
        }

        val idade = try {
            idadeText.toInt().also { if (it < 5 || it > 100) throw NumberFormatException() }
        } catch (e: NumberFormatException) {
            Toast.makeText(requireContext(), getString(R.string.idade_invalida_5_100), Toast.LENGTH_SHORT).show()
            return
        }

        if (rgGenero.checkedRadioButtonId == -1) {
            Toast.makeText(requireContext(), getString(R.string.por_favor_selecione_o_genero), Toast.LENGTH_SHORT).show()
            return
        }
        val genero = if (rbMasculino.isChecked) "H" else "M"

        val temDeficiencia = cbDeficiencia.isChecked
        val tipoDeficiencia: String
        if (temDeficiencia) {
            if (rgTipoDeficiencia.checkedRadioButtonId == -1) {
                Toast.makeText(requireContext(), getString(R.string.por_favor_selecione_o_tipo_de_deficiencia), Toast.LENGTH_SHORT).show()
                return
            }
            tipoDeficiencia = when (rgTipoDeficiencia.checkedRadioButtonId) {
                R.id.rb_deficiencia_fisica         -> "Física-Motora"
                R.id.rb_deficiencia_visual         -> "Visual (Cegueira)"
                R.id.rb_deficiencia_auditiva       -> "Auditiva (Surdez)"
                R.id.rb_deficiencia_intelectual    -> "Intelectual"
                R.id.rb_deficiencia_fala           -> "Transtornos de Fala"
                R.id.rb_deficiencia_hiperatividade -> "Hiperatividade"
                R.id.rb_deficiencia_autismo        -> "Autismo"
                R.id.rb_deficiencia_multipla       -> "Mais do que uma Deficiência"
                else                               -> ""
            }
        } else {
            tipoDeficiencia = ""
        }

        val ehOrfao = cbOrfao.isChecked
        val tipoOrfao: String
        if (ehOrfao) {
            if (rgTipoOrfao.checkedRadioButtonId == -1) {
                Toast.makeText(requireContext(), getString(R.string.por_favor_selecione_o_tipo_de_orfandade), Toast.LENGTH_SHORT).show()
                return
            }
            tipoOrfao = when (rgTipoOrfao.checkedRadioButtonId) {
                R.id.rb_orfao_pai   -> "Pai"
                R.id.rb_orfao_mae   -> "Mãe"
                R.id.rb_orfao_ambos -> "Ambos"
                else                -> ""
            }
        } else {
            tipoOrfao = ""
        }

        val aluno = Aluno(
            id              = 0,
            nome            = nome,
            idade           = idade,
            genero          = genero,
            disciplinaId    = disciplinaId,
            temDeficiencia  = temDeficiencia,
            tipoDeficiencia = tipoDeficiencia,
            ehOrfao         = ehOrfao,
            tipoOrfao       = tipoOrfao,
            media           = 0.0,
            notas           = MutableList(12) { null }
        )

        val novoId = alunoHelper.addAluno(aluno)

        if (novoId > 0) {
            listener?.onAlunoAdded(aluno.copy(id = novoId))
            listener?.updateTotals()
            listener?.updateEmptyState()
            dismiss()
            Toast.makeText(requireContext(), getString(R.string.aluno_adicionado_com_sucesso), Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(requireContext(), getString(R.string.erro_ao_adicionar_aluno), Toast.LENGTH_SHORT).show()
        }
    }
    override fun onResume() {
        super.onResume()
        logScreenView(this::class.java.simpleName)
    }

}

package com.ap.pautaa

import com.ap.pautaa.extensions.logScreenView
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.textfield.TextInputEditText

class DialogEditAluno : BottomSheetDialogFragment() {

    interface AlunoEditListener {
        fun onAlunoUpdated(updatedAluno: Aluno)
        fun updateTotals()
    }

    private var listener: AlunoEditListener? = null
    private var aluno: Aluno? = null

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
    private lateinit var btnSalvar: Button
    private lateinit var txtTitulo: TextView
    private lateinit var alunoHelper: AlunoHelper

    companion object {
        private const val ARG_ALUNO = "aluno"

        fun newInstance(aluno: Aluno, listener: AlunoEditListener): DialogEditAluno {
            return DialogEditAluno().apply {
                arguments = Bundle().apply {
                    putParcelable(ARG_ALUNO, aluno)

                }
                this.listener = listener
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        aluno = arguments?.getParcelable(ARG_ALUNO)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.dialog_edit_aluno, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initializeViews(view)
        alunoHelper = AlunoHelper(requireContext())

        txtTitulo.text = "Editar Aluno"

        aluno?.let { preencherDados(it) }
        setupListeners()
    }

    private fun initializeViews(view: View) {
        txtTitulo = view.findViewById(R.id.txt_titulo)
        edtNome = view.findViewById(R.id.edt_nome)
        edtIdade = view.findViewById(R.id.edt_idade)
        rgGenero = view.findViewById(R.id.rg_genero)
        rbMasculino = view.findViewById(R.id.rb_masculino)
        rbFeminino = view.findViewById(R.id.rb_feminino)
        cbDeficiencia = view.findViewById(R.id.cb_deficiencia)
        containerTipoDeficiencia = view.findViewById(R.id.container_tipo_deficiencia)
        rgTipoDeficiencia = view.findViewById(R.id.rg_tipo_deficiencia)
        cbOrfao = view.findViewById(R.id.cb_orfao)
        containerTipoOrfao = view.findViewById(R.id.container_tipo_orfao)
        rgTipoOrfao = view.findViewById(R.id.rg_tipo_orfao)
        btnSalvar = view.findViewById(R.id.btn_salvar)
    }

    private fun setupListeners() {
        cbDeficiencia.setOnCheckedChangeListener { _, isChecked ->
            containerTipoDeficiencia.visibility = if (isChecked) View.VISIBLE else View.GONE
        }

        cbOrfao.setOnCheckedChangeListener { _, isChecked ->
            containerTipoOrfao.visibility = if (isChecked) View.VISIBLE else View.GONE
        }

        btnSalvar.setOnClickListener {
            validarENomeEDuplicar()
        }
    }

    private fun preencherDados(aluno: Aluno) {
        edtNome.setText(aluno.nome)
        edtIdade.setText(aluno.idade.toString())

        if (aluno.genero == "H") {
            rbMasculino.isChecked = true
        } else {
            rbFeminino.isChecked = true
        }

        if (aluno.temDeficiencia) {
            cbDeficiencia.isChecked = true
            containerTipoDeficiencia.visibility = View.VISIBLE

            val radioButtonId = when (aluno.tipoDeficiencia) {
                "Física-Motora" -> R.id.rb_deficiencia_fisica
                "Visual (Cegueira)" -> R.id.rb_deficiencia_visual
                "Auditiva (Surdez)" -> R.id.rb_deficiencia_auditiva
                "Intelectual" -> R.id.rb_deficiencia_intelectual
                "Transtornos de Fala" -> R.id.rb_deficiencia_fala
                "Hiperatividade" -> R.id.rb_deficiencia_hiperatividade
                "Autismo" -> R.id.rb_deficiencia_autismo
                "Mais do que uma Deficiência" -> R.id.rb_deficiencia_multipla
                else -> -1
            }

            if (radioButtonId != -1) {
                rgTipoDeficiencia.check(radioButtonId)
            }
        }

        if (aluno.ehOrfao) {
            cbOrfao.isChecked = true
            containerTipoOrfao.visibility = View.VISIBLE

            val radioButtonId = when (aluno.tipoOrfao) {
                "Pai" -> R.id.rb_orfao_pai
                "Mãe" -> R.id.rb_orfao_mae
                "Ambos" -> R.id.rb_orfao_ambos
                else -> -1
            }

            if (radioButtonId != -1) {
                rgTipoOrfao.check(radioButtonId)
            }
        }
    }

    private fun validarENomeEDuplicar() {
        val nome = edtNome.text.toString().trim()
        val alunoAtual = aluno ?: return

        if (nome.isEmpty()) {
            Toast.makeText(requireContext(), getString(R.string.por_favor_insira_um_nome), Toast.LENGTH_SHORT).show()
            return
        }

        val alunoJaExiste = alunoHelper.alunoComNomeExiste(nome, alunoAtual.disciplinaId)

        if (alunoJaExiste && alunoAtual.nome != nome) {
            showDuplicarDialog(nome)
        } else {
            atualizarAluno(nome)
        }
    }

    private fun showDuplicarDialog(nome: String) {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.aluno_ja_existe))
            .setMessage(getString(R.string.ja_existe_um_aluno_com_esse_nome_deseja_salvar_com))
            .setPositiveButton("Sim") { _, _ -> atualizarAluno(nome) }
            .setNegativeButton("Não", null)
            .show()
    }

    private fun atualizarAluno(nome: String) {
        val alunoAtual = aluno ?: return
        val idadeText = edtIdade.text.toString().trim()

        if (idadeText.isEmpty()) {
            Toast.makeText(requireContext(), getString(R.string.por_favor_insira_a_idade), Toast.LENGTH_SHORT).show()
            return
        }

        val idade = try {
            idadeText.toInt()
        } catch (e: NumberFormatException) {
            Toast.makeText(requireContext(), getString(R.string.idade_invalida), Toast.LENGTH_SHORT).show()
            return
        }

        if (rgGenero.checkedRadioButtonId == -1) {
            Toast.makeText(requireContext(), getString(R.string.por_favor_selecione_o_genero), Toast.LENGTH_SHORT).show()
            return
        }

        val genero = if (rbMasculino.isChecked) "H" else "M"

        val temDeficiencia = cbDeficiencia.isChecked
        var tipoDeficiencia = ""

        if (temDeficiencia) {
            val radioButtonId = rgTipoDeficiencia.checkedRadioButtonId

            if (radioButtonId == -1) {
                Toast.makeText(requireContext(), getString(R.string.por_favor_selecione_o_tipo_de_deficiencia), Toast.LENGTH_SHORT).show()
                return
            }

            tipoDeficiencia = when (radioButtonId) {
                R.id.rb_deficiencia_fisica -> "Física-Motora"
                R.id.rb_deficiencia_visual -> "Visual (Cegueira)"
                R.id.rb_deficiencia_auditiva -> "Auditiva (Surdez)"
                R.id.rb_deficiencia_intelectual -> "Intelectual"
                R.id.rb_deficiencia_fala -> "Transtornos de Fala"
                R.id.rb_deficiencia_hiperatividade -> "Hiperatividade"
                R.id.rb_deficiencia_autismo -> "Autismo"
                R.id.rb_deficiencia_multipla -> "Mais do que uma Deficiência"
                else -> ""
            }
        }

        val ehOrfao = cbOrfao.isChecked
        var tipoOrfao = ""

        if (ehOrfao) {
            val radioButtonId = rgTipoOrfao.checkedRadioButtonId

            if (radioButtonId == -1) {
                Toast.makeText(requireContext(), getString(R.string.por_favor_selecione_o_tipo_de_orfandade), Toast.LENGTH_SHORT).show()
                return
            }

            tipoOrfao = when (radioButtonId) {
                R.id.rb_orfao_pai -> "Pai"
                R.id.rb_orfao_mae -> "Mãe"
                R.id.rb_orfao_ambos -> "Ambos"
                else -> ""
            }
        }

        val alunoAtualizado = alunoAtual.copy(
            nome = nome,
            idade = idade,
            genero = genero,
            temDeficiencia = temDeficiencia,
            tipoDeficiencia = tipoDeficiencia,
            ehOrfao = ehOrfao,
            tipoOrfao = tipoOrfao
        )

        val success = alunoHelper.updateAluno(alunoAtualizado) > 0

        if (success) {
            listener?.onAlunoUpdated(alunoAtualizado)
            listener?.updateTotals()
            dismiss()
            Toast.makeText(requireContext(), getString(R.string.aluno_atualizado_com_sucesso), Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(requireContext(), getString(R.string.erro_ao_atualizar_aluno), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDetach() {
        super.onDetach()
        listener = null
    }
    override fun onResume() {
        super.onResume()
        logScreenView(this::class.java.simpleName)
    }

}

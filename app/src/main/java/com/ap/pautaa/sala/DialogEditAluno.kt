package com.ap.pautaa.sala

import com.ap.pautaa.extensions.logScreenView
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.textfield.TextInputEditText
import android.view.animation.AnimationUtils
import com.ap.pautaa.R
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class DialogEditAluno(
    private val context: Context,
    private val aluno: Aluno,
    private val alunoList: MutableList<Aluno>,
    private val alunoAdapter: AlunoAdapter,
    private val totalHomens: TextView,
    private val totalMulheres: TextView
) : BottomSheetDialogFragment() {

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

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    companion object {
        private const val TAG = "DialogEditAluno"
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

        txtTitulo.text = "Editar Aluno"
        btnSalvar.text = "Atualizar"

        preencherDados()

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

    private fun preencherDados() {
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

        if (nome.isEmpty()) {
            Toast.makeText(requireContext(), getString(R.string.por_favor_insira_um_nome), Toast.LENGTH_SHORT).show()
            return
        }

        if (nome.equals(aluno.nome, ignoreCase = true)) {
            atualizarAluno(nome)
            return
        }

        verificarDuplicataFirestore(nome)
    }

    private fun verificarDuplicataFirestore(nome: String) {
        val salaId = context.getSharedPreferences("pautaa_prefs", Context.MODE_PRIVATE)
            .getString("current_sala_id", null)

        if (salaId == null) {
            Toast.makeText(requireContext(), getString(R.string.erro_sala_nao_identificada), Toast.LENGTH_SHORT).show()
            return
        }

        firestore.collection("salas")
            .document(salaId)
            .collection("alunos")
            .whereEqualTo("nome", nome)
            .get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.isEmpty) {
                    atualizarAluno(nome)
                } else {
                    showDuplicarDialog(nome)
                }
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), getString(R.string.erro_ao_verificar_nome), Toast.LENGTH_SHORT).show()
            }
    }

    private fun showDuplicarDialog(nome: String) {
        val dialogView = LayoutInflater.from(context)
            .inflate(R.layout.fragment_confirmation_bottom_sheet, null)

        val txtNomeRepetido = dialogView.findViewById<TextView>(R.id.txt_nome_repetido)
        txtNomeRepetido.text = nome
        txtNomeRepetido.startAnimation(AnimationUtils.loadAnimation(context, R.anim.blink))

        val builder = AlertDialog.Builder(requireContext())
        builder.setView(dialogView)

        val alertDialog = builder.create()
        alertDialog.setCanceledOnTouchOutside(false)

        dialogView.findViewById<Button>(R.id.btn_sim).setOnClickListener {
            alertDialog.dismiss()
            atualizarAluno(nome)
        }

        dialogView.findViewById<Button>(R.id.btn_nao).setOnClickListener {
            alertDialog.dismiss()
        }

        alertDialog.show()
    }

    private fun atualizarAluno(nome: String) {
        val idadeText = edtIdade.text.toString().trim()

        if (idadeText.isEmpty()) {
            Toast.makeText(requireContext(), getString(R.string.por_favor_insira_a_idade), Toast.LENGTH_SHORT).show()
            return
        }

        val idade = try {
            val value = idadeText.toInt()
            if (value < 5 || value > 100) {
                throw NumberFormatException()
            }
            value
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
                Toast.makeText(requireContext(), getString(R.string.selecione_o_tipo_de_deficiencia), Toast.LENGTH_SHORT).show()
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
                Toast.makeText(requireContext(), getString(R.string.selecione_o_tipo_de_orfandade), Toast.LENGTH_SHORT).show()
                return
            }

            tipoOrfao = when (radioButtonId) {
                R.id.rb_orfao_pai -> "Pai"
                R.id.rb_orfao_mae -> "Mãe"
                R.id.rb_orfao_ambos -> "Ambos"
                else -> ""
            }
        }

        btnSalvar.isEnabled = false
        btnSalvar.text = "Atualizando..."

        lifecycleScope.launch {
            try {
                val success = atualizarAlunoNoFirestore(nome, idade, genero, temDeficiencia, tipoDeficiencia, ehOrfao, tipoOrfao)

                if (success) {
                    val alunoAtualizado = Aluno(
                        id = aluno.id,
                        nome = nome,
                        idade = idade,
                        genero = genero,
                        disciplinaId = aluno.disciplinaId,
                        turmaId = aluno.turmaId,
                        numero = aluno.numero,
                        temDeficiencia = temDeficiencia,
                        tipoDeficiencia = tipoDeficiencia,
                        ehOrfao = ehOrfao,
                        tipoOrfao = tipoOrfao,
                        media = aluno.media,
                        notas = aluno.notas,
                        codigoUnicoAluno = aluno.codigoUnicoAluno,
                        firestoreId = aluno.firestoreId
                    )

                    val position = alunoList.indexOfFirst { it.id == aluno.id }
                    if (position != -1) {
                        alunoList[position] = alunoAtualizado
                        alunoList.sortBy { it.nome }
                        alunoAdapter.notifyDataSetChanged()
                    }

                    updateTotals()

                    dismiss()
                    Toast.makeText(requireContext(), getString(R.string.aluno_atualizado_com_sucesso_2), Toast.LENGTH_SHORT).show()
                } else {
                    btnSalvar.isEnabled = true
                    btnSalvar.text = "Atualizar"
                    Toast.makeText(requireContext(), getString(R.string.erro_ao_atualizar_aluno_2), Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao atualizar aluno: ${e.message}", e)
                btnSalvar.isEnabled = true
                btnSalvar.text = "Atualizar"
                Toast.makeText(requireContext(), " Erro: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     *  Atualiza aluno diretamente na sala
     */
    private suspend fun atualizarAlunoNoFirestore(
        nome: String,
        idade: Int,
        genero: String,
        temDeficiencia: Boolean,
        tipoDeficiencia: String,
        ehOrfao: Boolean,
        tipoOrfao: String
    ): Boolean {
        return try {
            val currentUser = auth.currentUser ?: return false

            if (aluno.firestoreId.isNullOrEmpty()) {
                Log.w(TAG, "Aluno não tem firestoreId")
                return false
            }

            val salaId = context.getSharedPreferences("pautaa_prefs", Context.MODE_PRIVATE)
                .getString("current_sala_id", null) ?: return false

            val alunoData = hashMapOf(
                "nome" to nome,
                "idade" to idade,
                "genero" to genero,
                "temDeficiencia" to temDeficiencia,
                "tipoDeficiencia" to tipoDeficiencia,
                "ehOrfao" to ehOrfao,
                "tipoOrfao" to tipoOrfao,
                "ultimaEdicao" to Timestamp.now(),
                "editadoPor" to currentUser.uid
            )

            firestore.collection("salas")
                .document(salaId)
                .collection("alunos")
                .document(aluno.firestoreId)
                .update(alunoData as Map<String, Any>)
                .await()

            Log.d(TAG, " Aluno atualizado no Firestore: $nome")
            true

        } catch (e: Exception) {
            Log.e(TAG, " Erro ao atualizar no Firestore: ${e.message}", e)
            false
        }
    }

    private fun updateTotals() {
        val homens = alunoList.count { it.genero == "H" }
        val mulheres = alunoList.size - homens

        totalHomens.text = "Homens: $homens"
        totalMulheres.text = "Mulheres: $mulheres"
    }
    override fun onResume() {
        super.onResume()
        logScreenView(this::class.java.simpleName)
    }

}
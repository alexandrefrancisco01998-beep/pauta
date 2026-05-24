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
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class DialogAddAluno(
    private val context: Context,
    private val disciplinaId: Long, // Não usado quando vem de sala
    private val turmaId: Long, // Não usado quando vem de sala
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

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    companion object {
        private const val TAG = "DialogAddAluno"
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

    private fun validarENomeEDuplicar() {
        val nome = edtNome.text.toString().trim()

        if (nome.isEmpty()) {
            Toast.makeText(requireContext(), getString(R.string.por_favor_insira_um_nome), Toast.LENGTH_SHORT).show()
            return
        }

        //  Verificar duplicata no Firestore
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
                    salvarAluno(nome)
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
            salvarAluno(nome)
        }

        dialogView.findViewById<Button>(R.id.btn_nao).setOnClickListener {
            alertDialog.dismiss()
        }

        alertDialog.show()
    }

    private fun salvarAluno(nome: String) {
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
        btnSalvar.text = "Salvando..."

        lifecycleScope.launch {
            try {
                val firestoreId = salvarAlunoNoFirestore(nome, idade, genero, temDeficiencia, tipoDeficiencia, ehOrfao, tipoOrfao)

                if (firestoreId != null) {
                    val aluno = Aluno(
                        id = firestoreId.hashCode().toLong(),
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
                        firestoreId = firestoreId
                    )

                    alunoList.add(aluno)
                    alunoList.sortBy { it.nome }
                    alunoAdapter.notifyDataSetChanged()

                    val homens = alunoList.count { it.genero == "H" }
                    val mulheres = alunoList.size - homens
                    totalHomens.text = "Homens: $homens"
                    totalMulheres.text = "Mulheres: $mulheres"

                    if (context is AlunoActivity) {
                        (context as AlunoActivity).runOnUiThread {
                            (context as AlunoActivity).setupEmptyState()
                        }
                    }

                    dismiss()
                    Toast.makeText(requireContext(), " Aluno adicionado! Total: ${alunoList.size}", Toast.LENGTH_SHORT).show()
                } else {
                    btnSalvar.isEnabled = true
                    btnSalvar.text = "Salvar"
                    Toast.makeText(requireContext(), getString(R.string.erro_ao_adicionar_aluno_2), Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao salvar aluno: ${e.message}", e)
                btnSalvar.isEnabled = true
                btnSalvar.text = "Salvar"
                Toast.makeText(requireContext(), " Erro: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     *  Salva aluno diretamente na sala
     */
    private suspend fun salvarAlunoNoFirestore(
        nome: String,
        idade: Int,
        genero: String,
        temDeficiencia: Boolean,
        tipoDeficiencia: String,
        ehOrfao: Boolean,
        tipoOrfao: String
    ): String? {
        return try {
            val currentUser = auth.currentUser ?: return null

            val salaId = context.getSharedPreferences("pautaa_prefs", Context.MODE_PRIVATE)
                .getString("current_sala_id", null) ?: return null

            val alunoData = hashMapOf(
                "nome" to nome,
                "idade" to idade,
                "genero" to genero,
                "temDeficiencia" to temDeficiencia,
                "tipoDeficiencia" to tipoDeficiencia,
                "ehOrfao" to ehOrfao,
                "tipoOrfao" to tipoOrfao,
                "criadoPor" to currentUser.uid,
                "dataCriacao" to Timestamp.now()
            )

            val docRef = firestore.collection("salas")
                .document(salaId)
                .collection("alunos")
                .add(alunoData)
                .await()

            // Atualizar contador
            firestore.collection("salas")
                .document(salaId)
                .update("totalAlunos", FieldValue.increment(1))
                .await()

            Log.d(TAG, " Aluno salvo no Firestore: $nome")
            docRef.id

        } catch (e: Exception) {
            Log.e(TAG, " Erro ao salvar no Firestore: ${e.message}", e)
            null
        }
    }
    override fun onResume() {
        super.onResume()
        logScreenView(this::class.java.simpleName)
    }

}
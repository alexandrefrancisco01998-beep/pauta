package com.ap.pautaa.escola

import com.ap.pautaa.extensions.logScreenView
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.widget.AppCompatButton
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.R
import com.ap.pautaa.escola.escola.Escola
import com.ap.pautaa.escola.escola.EscolaManager
import com.ap.pautaa.paga.PagasimpledActivity
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * CriarEscolaBottomSheet — criação de escola via Firebase Function.
 *
 * A verificação de status Premium e a gravação no Firestore são
 * feitas inteiramente na Function [criarEscola].
 * O BottomSheet apenas coleta o nome, chama o EscolaManager
 * (que delega à Function) e notifica o Fragment pai.
 *
 * 
 * POR QUE SEM LAMBDA NO CONSTRUTOR?
 * 
 * O Android recria Fragments via construtor padrão sem argumentos.
 * Lambdas não são serializáveis → InstantiationException.
 * A Activity/Fragment implementa [OnEscolaCriadaListener] e o
 * Fragment reconecta via onAttach() após qualquer recriação.
 * 
 */
class CriarEscolaBottomSheet : BottomSheetDialogFragment() {

    //  INTERFACE DE CALLBACK 

    interface OnEscolaCriadaListener {
        fun onEscolaCriada(escola: Escola)
    }

    //  ESTADO 

    private var listener: OnEscolaCriadaListener? = null

    private lateinit var escolaManager: EscolaManager
    private lateinit var etNomeEscola: EditText
    private lateinit var btnCriar: AppCompatButton

    //  LIFECYCLE 

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (listener == null && context is OnEscolaCriadaListener) {
            listener = context
        }
    }

    override fun onDetach() {
        super.onDetach()
        listener = null
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.bottom_sheet_criar_escola, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        escolaManager = EscolaManager(requireContext())
        etNomeEscola = view.findViewById(R.id.etNomeEscola)
        btnCriar = view.findViewById(R.id.btnCriarEscola)
        btnCriar.setOnClickListener { criarEscola() }
    }

    // 
    //  CRIAÇÃO VIA FUNCTION
    // 

    /**
     * 1. Valida o nome.
     * 2. Confirma autenticação.
     * 3. Chama EscolaManager.criarEscola → Function [criarEscola].
     *    A Function verifica Premium internamente — sem chamada extra ao RTDB.
     * 4. Notifica o listener com o objeto Escola retornado.
     */
    private fun criarEscola() {
        val nomeEscola = etNomeEscola.text.toString().trim()

        if (nomeEscola.isEmpty()) {
            mostrarToast("Digite o nome da escola")
            return
        }

        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null) {
            mostrarToast("Usuário não autenticado")
            return
        }

        lifecycleScope.launch {
            try {
                setBotaoEstado(habilitado = false, texto = "Criando escola...")

                val novaEscola = Escola(
                    nome = nomeEscola,
                    pedagogicoId = currentUser.uid,
                    pedagogicoNome = currentUser.displayName ?: "Pedagógico",
                    professoresIds = emptyList()
                )

                val resultado = escolaManager.criarEscola(novaEscola)

                if (resultado.isSuccess) {
                    val escolaCriada = novaEscola.copy(id = resultado.getOrThrow())
                    mostrarToast(" Escola '$nomeEscola' criada com sucesso!")
                    notificarEscolaCriada(escolaCriada)
                } else {
                    val msg = resultado.exceptionOrNull()?.message ?: "Erro desconhecido"
                    // A Function retorna mensagem específica quando premium inativo
                    if (msg.contains("premium", ignoreCase = true) ||
                        msg.contains("assinatura", ignoreCase = true)
                    ) {
                        setBotaoEstado(habilitado = true, texto = "Criar Escola")
                        showPremiumRequiredDialog()
                    } else {
                        mostrarToast(" Erro: $msg")
                        setBotaoEstado(habilitado = true, texto = "Criar Escola")
                    }
                }

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao criar escola", e)
                mostrarToast(" Erro: ${e.message}")
                setBotaoEstado(habilitado = true, texto = "Criar Escola")
            }
        }
    }

    //  DIÁLOGO PREMIUM 

    private fun showPremiumRequiredDialog() {
        if (!isAdded) return

        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_premium_required, null)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogView)
            .setCancelable(false)
            .create()

        dialogView.findViewById<MaterialButton>(R.id.btnSubscribe).setOnClickListener {
            dialog.dismiss()
            startActivity(Intent(requireContext(), PagasimpledActivity::class.java))
            dismissAllowingStateLoss()
        }

        dialogView.findViewById<MaterialButton>(R.id.btnCancel).setOnClickListener {
            dialog.dismiss()
            dismissAllowingStateLoss()
        }

        dialog.show()
    }

    //  HELPERS 

    private fun notificarEscolaCriada(escola: Escola) {
        if (!isAdded) return
        listener?.onEscolaCriada(escola)
        dismissAllowingStateLoss()
    }

    private fun setBotaoEstado(habilitado: Boolean, texto: String) {
        if (!isAdded) return
        btnCriar.isEnabled = habilitado
        btnCriar.text = texto
    }

    private fun mostrarToast(mensagem: String) {
        if (!isAdded) return
        Toast.makeText(requireContext(), mensagem, Toast.LENGTH_SHORT).show()
    }

    //  COMPANION 

    companion object {
        private const val TAG = "CriarEscolaBottomSheet"

        fun newInstance(): CriarEscolaBottomSheet = CriarEscolaBottomSheet()
    }

    fun setListener(listener: OnEscolaCriadaListener) {
        this.listener = listener
    }
    override fun onResume() {
        super.onResume()
        logScreenView(this::class.java.simpleName)
    }

}
package com.ap.pautaa.escola

import com.ap.pautaa.extensions.logScreenView
import android.content.Context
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
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class CriarEscolaBottomSheet : BottomSheetDialogFragment() {

    // ── Interface de callback ─────────────────────────────────────────────────

    interface OnEscolaCriadaListener {
        fun onEscolaCriada(escola: Escola)
    }

    // ── Estado ────────────────────────────────────────────────────────────────

    private var listener: OnEscolaCriadaListener? = null

    private lateinit var escolaManager: EscolaManager
    private lateinit var etNomeEscola: EditText
    private lateinit var btnCriar: AppCompatButton

    // ── Lifecycle ─────────────────────────────────────────────────────────────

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

    override fun onResume() {
        super.onResume()
        logScreenView(this::class.java.simpleName)
    }

    // ── Criação ───────────────────────────────────────────────────────────────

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
                    mostrarToast("Escola '$nomeEscola' criada com sucesso!")
                    notificarEscolaCriada(escolaCriada)
                } else {
                    val msg = resultado.exceptionOrNull()?.message ?: "Erro desconhecido"
                    mostrarToast("Erro: $msg")
                    setBotaoEstado(habilitado = true, texto = "Criar Escola")
                }

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao criar escola", e)
                mostrarToast("Erro: ${e.message}")
                setBotaoEstado(habilitado = true, texto = "Criar Escola")
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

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

    // ── Companion ─────────────────────────────────────────────────────────────

    companion object {
        private const val TAG = "CriarEscolaBottomSheet"

        fun newInstance(): CriarEscolaBottomSheet = CriarEscolaBottomSheet()
    }

    fun setListener(listener: OnEscolaCriadaListener) {
        this.listener = listener
    }
}
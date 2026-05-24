
package com.ap.pautaa.escola.credenciacis

import com.ap.pautaa.extensions.logScreenView
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class ListaCredenciaisFragment : BottomSheetDialogFragment() {

    private lateinit var rvMembros: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvSemMembros: TextView
    private lateinit var tvNomeEscola: TextView
    private lateinit var tvTotalMembros: TextView

    private lateinit var membrosAdapter: CredenciaisAdapter
    private val membrosList = mutableListOf<MembroDaEscola>()

    private val db        = FirebaseFirestore.getInstance()
    private val auth      = FirebaseAuth.getInstance()
    private val functions = FirebaseFunctions.getInstance()

    private var escolaId    : String  = ""
    private var escolaNome  : String  = ""
    private var isPedagogico: Boolean = false

    // -------------------------------------------------------------------------
    // Companion object
    // -------------------------------------------------------------------------
    companion object {
        private const val ARG_ESCOLA_ID   = "ESCOLA_ID"
        private const val ARG_ESCOLA_NOME = "ESCOLA_NOME"

        fun newInstance(escolaId: String, escolaNome: String): ListaCredenciaisFragment {
            return ListaCredenciaisFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_ESCOLA_ID,   escolaId)
                    putString(ARG_ESCOLA_NOME, escolaNome)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // BottomSheet expandido por padrão
    // -------------------------------------------------------------------------
    override fun onCreateDialog(savedInstanceState: Bundle?): BottomSheetDialog {
        val dialog = super.onCreateDialog(savedInstanceState) as BottomSheetDialog
        dialog.setOnShowListener {
            val bottomSheet = dialog.findViewById<View>(
                com.google.android.material.R.id.design_bottom_sheet
            )
            bottomSheet?.let {
                val behavior = BottomSheetBehavior.from(it)
                behavior.state         = BottomSheetBehavior.STATE_EXPANDED
                behavior.skipCollapsed = true
            }
        }
        return dialog
    }

    // -------------------------------------------------------------------------
    // Ciclo de vida
    // -------------------------------------------------------------------------
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        escolaId   = arguments?.getString(ARG_ESCOLA_ID)   ?: ""
        escolaNome = arguments?.getString(ARG_ESCOLA_NOME) ?: ""
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.activity_lista_credenciais, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (escolaId.isEmpty()) {
            Toast.makeText(requireContext(), getString(R.string.erro_escola_nao_identificada), Toast.LENGTH_SHORT).show()
            dismiss()
            return
        }

        inicializarViews(view)
        verificarPermissoes()
        configurarRecyclerView()
        carregarMembros()
    }

    // -------------------------------------------------------------------------
    // Inicialização
    // -------------------------------------------------------------------------
    private fun inicializarViews(view: View) {
        rvMembros      = view.findViewById(R.id.rvMembros)
        progressBar    = view.findViewById(R.id.progressBar)
        tvSemMembros   = view.findViewById(R.id.tvSemMembros)
        tvNomeEscola   = view.findViewById(R.id.tvNomeEscola)
        tvTotalMembros = view.findViewById(R.id.tvTotalMembros)

        tvNomeEscola.text = escolaNome

        view.findViewById<View>(R.id.btnVoltar).setOnClickListener { dismiss() }
    }

    private fun verificarPermissoes() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val userId = auth.currentUser?.uid ?: return@launch

                val escolaDoc = db.collection("escolas")
                    .document(escolaId)
                    .get()
                    .await()

                val pedagogicosIds = escolaDoc.get("pedagogicosIds") as? List<*>
                isPedagogico = pedagogicosIds?.contains(userId) == true

            } catch (e: Exception) {
                android.util.Log.e("ListaMembros", "Erro ao verificar permissões: ${e.message}")
            }
        }
    }

    private fun configurarRecyclerView() {
        membrosAdapter = CredenciaisAdapter(
            membros        = membrosList,
            isPedagogico   = isPedagogico,
            escolaId       = escolaId,
            onRemoverClick = { membro -> confirmarRemocao(membro) }
        )

        rvMembros.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter        = membrosAdapter
            setHasFixedSize(true)
        }
    }

    // -------------------------------------------------------------------------
    // Carregamento de dados
    // -------------------------------------------------------------------------
    private fun carregarMembros() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                progressBar.visibility  = View.VISIBLE
                tvSemMembros.visibility = View.GONE
                rvMembros.visibility    = View.GONE

                val escolaDoc = db.collection("escolas")
                    .document(escolaId)
                    .get()
                    .await()

                val membrosVinculadosIds = escolaDoc.get("membrosVinculadosIds") as? List<String> ?: emptyList()
                val professoresIds       = escolaDoc.get("professoresIds")       as? List<String> ?: emptyList()
                val pedagogicoId         = escolaDoc.getString("pedagogicoId")   ?: ""

                membrosList.clear()

                val todosIds = (listOfNotNull(pedagogicoId.ifEmpty { null }) + professoresIds + membrosVinculadosIds).toSet()

                todosIds.chunked(10).forEach { lote ->
                    lote.forEach { membroId ->
                        try {
                            val userDoc = db.collection("users")
                                .document(membroId)
                                .get()
                                .await()

                            if (userDoc.exists()) {
                                val ehPedagogico  = membroId == pedagogicoId
                                val ehCoordenador = !ehPedagogico && professoresIds.contains(membroId)
                                val ehProfessor   = !ehPedagogico && !ehCoordenador

                                membrosList.add(
                                    MembroDaEscola(
                                        id            = membroId,
                                        nome          = userDoc.getString("name")           ?: "Sem nome",
                                        foto          = userDoc.getString("photoUrl")        ?: "",
                                        email         = userDoc.getString("email")           ?: "",
                                        isPedagogico  = ehPedagogico,
                                        isCoordenador = ehCoordenador,
                                        isProfessor   = ehProfessor,
                                        dataVinculo   = userDoc.getLong("dataVinculoEscola") ?: 0L
                                    )
                                )
                            }
                        } catch (e: Exception) {
                            android.util.Log.e("ListaMembros", "Erro ao buscar membro $membroId: ${e.message}")
                        }
                    }
                }

                membrosList.sortWith(
                    compareBy<MembroDaEscola> { !it.isPedagogico }
                        .thenBy { !it.isCoordenador }
                        .thenBy { it.nome }
                )

                progressBar.visibility = View.GONE

                if (membrosList.isEmpty()) {
                    tvSemMembros.visibility = View.VISIBLE
                    rvMembros.visibility    = View.GONE
                } else {
                    tvSemMembros.visibility = View.GONE
                    rvMembros.visibility    = View.VISIBLE
                    tvTotalMembros.text     = "${membrosList.size} membros"
                    membrosAdapter.atualizarPermissao(isPedagogico)
                    membrosAdapter.notifyDataSetChanged()
                }

            } catch (e: Exception) {
                progressBar.visibility  = View.GONE
                tvSemMembros.visibility = View.VISIBLE
                Toast.makeText(
                    requireContext(),
                    "Erro ao carregar membros: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // -------------------------------------------------------------------------
    // Remoção via Cloud Function
    // -------------------------------------------------------------------------
    private fun confirmarRemocao(membro: MembroDaEscola) {
        if (!isPedagogico) {
            Toast.makeText(requireContext(), getString(R.string.apenas_o_pedagogico_pode_remover_membros), Toast.LENGTH_SHORT).show()
            return
        }
        if (membro.isPedagogico) {
            Toast.makeText(requireContext(), getString(R.string.o_criador_da_escola_nao_pode_ser_removido), Toast.LENGTH_SHORT).show()
            return
        }

        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.remover_membro))
            .setMessage("Deseja remover ${membro.nome} da escola?\n\nEsta ação não pode ser desfeita.")
            .setPositiveButton("Remover") { _, _ -> removerMembro(membro) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun removerMembro(membro: MembroDaEscola) {
        progressBar.visibility = View.VISIBLE

        val data = hashMapOf(
            "escolaId"    to escolaId,
            "professorId" to membro.id
        )

        functions.getHttpsCallable("removerProfessor")
            .call(data)
            .addOnSuccessListener {
                membrosList.remove(membro)
                membrosAdapter.notifyDataSetChanged()
                tvTotalMembros.text = "${membrosList.size} membros"
                progressBar.visibility = View.GONE

                Toast.makeText(
                    requireContext(),
                    "${membro.nome} removido(a) com sucesso",
                    Toast.LENGTH_SHORT
                ).show()

                if (membrosList.isEmpty()) {
                    tvSemMembros.visibility = View.VISIBLE
                    rvMembros.visibility    = View.GONE
                }
            }
            .addOnFailureListener { e ->
                progressBar.visibility = View.GONE
                Toast.makeText(
                    requireContext(),
                    "Erro ao remover membro: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    // -------------------------------------------------------------------------
    // Data class
    // -------------------------------------------------------------------------
    data class MembroDaEscola(
        val id            : String  = "",
        val nome          : String  = "",
        val foto          : String  = "",
        val email         : String  = "",
        val isPedagogico  : Boolean = false,
        val isCoordenador : Boolean = false,
        val isProfessor   : Boolean = false,
        val dataVinculo   : Long    = 0L
    )
    override fun onResume() {
        super.onResume()
        logScreenView(this::class.java.simpleName)
    }

}
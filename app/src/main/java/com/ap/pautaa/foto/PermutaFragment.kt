package com.ap.pautaa.bottomnavapp.fragments

import com.ap.pautaa.configuracoes.BaseFragment

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.google.firebase.functions.functions
import com.ap.pautaa.databinding.FragmentPermutaBinding
import com.ap.pautaa.databinding.ItemMensagemIaBinding
import com.ap.pautaa.databinding.ItemMensagemUserBinding
import com.ap.pautaa.databinding.ItemCandidatoBinding
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.ktx.functions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

// 
//  MODELOS DE DADOS
// 

data class MensagemChat(
    val role: String,       // "user" | "assistant"
    val content: String,
    val hora: String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
)

data class CandidatoPermuta(
    val pedidoId: String,
    val score: Int,
    val nome: String,
    val distritoAtual: String,
    val distritoDesejado: String,
    val whatsapp: String,
    val matchPerfeito: Boolean
)

// 
//  ADAPTER — Mensagens do chat
// 

class MensagensAdapter(
    private val mensagens: MutableList<MensagemChat> = mutableListOf()
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TIPO_IA   = 0
        private const val TIPO_USER = 1
    }

    inner class VhIa(val b: ItemMensagemIaBinding) : RecyclerView.ViewHolder(b.root)
    inner class VhUser(val b: ItemMensagemUserBinding) : RecyclerView.ViewHolder(b.root)

    override fun getItemViewType(pos: Int) =
        if (mensagens[pos].role == "assistant") TIPO_IA else TIPO_USER

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inf = LayoutInflater.from(parent.context)
        return if (viewType == TIPO_IA)
            VhIa(ItemMensagemIaBinding.inflate(inf, parent, false))
        else
            VhUser(ItemMensagemUserBinding.inflate(inf, parent, false))
    }

    override fun getItemCount() = mensagens.size

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, pos: Int) {
        val msg = mensagens[pos]
        when (holder) {
            is VhIa   -> {
                holder.b.tvMensagem.text = msg.content
                holder.b.tvHora.text    = msg.hora
            }
            is VhUser -> {
                holder.b.tvMensagem.text = msg.content
                holder.b.tvHora.text    = msg.hora
            }
        }
    }

    fun adicionar(msg: MensagemChat) {
        mensagens.add(msg)
        notifyItemInserted(mensagens.size - 1)
    }

    fun toGroqList(): List<Map<String, String>> =
        mensagens.map { mapOf("role" to it.role, "content" to it.content) }
}

// 
//  ADAPTER — Candidatos na sidebar
// 

class CandidatosAdapter(
    private val candidatos: MutableList<CandidatoPermuta> = mutableListOf()
) : RecyclerView.Adapter<CandidatosAdapter.Vh>() {

    inner class Vh(val b: ItemCandidatoBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Vh(ItemCandidatoBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = candidatos.size

    override fun onBindViewHolder(holder: Vh, pos: Int) {
        val c = candidatos[pos]
        holder.b.apply {
            tvBadge.text = if (c.matchPerfeito) " Combinação perfeita!" else "${c.score}% compatível"
            tvRota.text  = "${c.distritoAtual} → ${c.distritoDesejado}"
            tvNome.text  = c.nome

            btnWhatsapp.setOnClickListener {
                val numero = c.whatsapp.replace(Regex("\\D"), "").let {
                    if (it.startsWith("258")) it else "258$it"
                }
                val intent = Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://wa.me/$numero"))
                root.context.startActivity(intent)
            }

            // destaque visual para match perfeito
            root.setBackgroundResource(
                if (c.matchPerfeito) R.drawable.skeleton_card
                else R.drawable.percentage_card_final
            )
        }
    }

    fun atualizar(novos: List<CandidatoPermuta>) {
        candidatos.clear()
        candidatos.addAll(novos)
        notifyDataSetChanged()
    }
}

// 
//  FRAGMENT PRINCIPAL
// 

class PermutaFragment : BaseFragment() {

    //  Binding 
    private var _b: FragmentPermutaBinding? = null
    private val b get() = _b!!

    //  Firebase 
    private val functions: FirebaseFunctions by lazy { Firebase.functions("us-central1") }
    private val firestore: FirebaseFirestore  by lazy { FirebaseFirestore.getInstance() }
    private val auth: FirebaseAuth            by lazy { FirebaseAuth.getInstance() }

    //  Estado 
    private val adapterMensagens  = MensagensAdapter()
    private val adapterCandidatos = CandidatosAdapter()
    private var snapshotListener: ListenerRegistration? = null
    private var enviando = false

    private val userId: String
        get() = auth.currentUser?.uid
            ?: requireContext().getSharedPreferences("permuta", 0)
                .getString("anon_id", null)
            ?: UUID.randomUUID().toString().also { id ->
                requireContext().getSharedPreferences("permuta", 0)
                    .edit().putString("anon_id", id).apply()
            }

    private val sessionId: String by lazy {
        requireContext().getSharedPreferences("permuta", 0)
            .getString("session_id", null)
            ?: UUID.randomUUID().toString().also { id ->
                requireContext().getSharedPreferences("permuta", 0)
                    .edit().putString("session_id", id).apply()
            }
    }

    // 
    //  LIFECYCLE
    // 

    override fun onCreateView(inf: LayoutInflater, container: ViewGroup?, saved: Bundle?): View {
        _b = FragmentPermutaBinding.inflate(inf, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, saved: Bundle?) {
        super.onViewCreated(view, saved)
        configurarRecyclerViews()
        configurarInput()
        iniciarConversa()
        iniciarSnapshotCandidatos()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        snapshotListener?.remove()
        _b = null
    }

    // 
    //  SETUP
    // 

    private fun configurarRecyclerViews() {
        b.rvMensagens.apply {
            layoutManager = LinearLayoutManager(context).apply { stackFromEnd = true }
            adapter = adapterMensagens
        }
        b.rvCandidatos.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = adapterCandidatos
        }
    }

    private fun configurarInput() {
        b.etMensagem.addTextChangedListener {
            b.btnEnviar.isEnabled = it?.isNotBlank() == true && !enviando
        }

        b.etMensagem.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                enviarMensagem()
                true
            } else false
        }

        b.btnEnviar.setOnClickListener { enviarMensagem() }
    }

    private fun iniciarConversa() {
        val saudacao = "Olá!  Sou o assistente do PermutaMoz.\n\n" +
                "Estou aqui para ajudar professores a encontrar colegas para troca de " +
                "postos entre distritos de Moçambique.\n\nComo posso ajudá-lo hoje?"
        adicionarMensagemIa(saudacao)
    }

    // 
    //  ENVIAR MENSAGEM
    // 

    private fun enviarMensagem() {
        val texto = b.etMensagem.text?.toString()?.trim() ?: return
        if (texto.isBlank() || enviando) return

        b.etMensagem.setText("")
        adicionarMensagemUser(texto)
        mostrarTyping(true)

        enviando = true
        b.btnEnviar.isEnabled = false

        val payload = hashMapOf(
            "messages"  to adapterMensagens.toGroqList(),
            "userId"    to userId,
            "sessionId" to sessionId
        )

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val result = functions
                    .getHttpsCallable("chatPermuta")
                    .call(payload)
                    .await()

                @Suppress("UNCHECKED_CAST")
                val data     = result.getData() as Map<String, Any>
                val resposta = data["resposta"] as? String ?: "Não consegui responder agora."

                mostrarTyping(false)
                adicionarMensagemIa(resposta)

                // Verificar se a IA acabou de registar um pedido
                atualizarCandidatos()

            } catch (e: Exception) {
                mostrarTyping(false)
                adicionarMensagemIa("Desculpe, houve um problema de ligação. Por favor tente novamente.")
            } finally {
                enviando = false
                b.btnEnviar.isEnabled = b.etMensagem.text?.isNotBlank() == true
            }
        }
    }

    // 
    //  MENSAGENS UI
    // 

    private fun adicionarMensagemIa(texto: String) {
        adapterMensagens.adicionar(MensagemChat("assistant", texto))
        b.rvMensagens.scrollToPosition(adapterMensagens.itemCount - 1)
    }

    private fun adicionarMensagemUser(texto: String) {
        adapterMensagens.adicionar(MensagemChat("user", texto))
        b.rvMensagens.scrollToPosition(adapterMensagens.itemCount - 1)
    }

    private fun mostrarTyping(sim: Boolean) {
        b.layoutTyping.isVisible = sim
        if (sim) b.rvMensagens.scrollToPosition(adapterMensagens.itemCount - 1)
    }

    // 
    //  CANDIDATOS — Snapshot em tempo real
    // 

    private fun iniciarSnapshotCandidatos() {
        snapshotListener = firestore.collection("permuta_requests")
            .whereEqualTo("userId", userId)
            .whereIn("status", listOf("pendente", "com_candidatos"))
            .addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener

                if (!snap.isEmpty) {
                    val pedido = snap.documents.first()
                    val status = pedido.getString("status") ?: ""
                    val score  = (pedido.getLong("melhorScore") ?: 0L).toInt()

                    // Actualizar header do pedido
                    val atual   = pedido.getString("distritoAtual") ?: ""
                    val desejado = pedido.getString("distritoDesejado") ?: ""
                    b.tvPedidoRota.text = "$atual → $desejado"
                    b.layoutPedidoActivo.isVisible = true

                    if (status == "com_candidatos" && score > 0) {
                        b.tvPedidoStatus.text = "Encontrámos alguém compatível!"
                        Toast.makeText(
                            requireContext(),
                            " Encontrámos um possível parceiro para si!",
                            Toast.LENGTH_LONG
                        ).show()
                        atualizarCandidatos()
                    } else {
                        b.tvPedidoStatus.text = "A procurar parceiro..."
                    }
                } else {
                    b.layoutPedidoActivo.isVisible = false
                }
            }
    }

    private fun atualizarCandidatos() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val result = functions
                    .getHttpsCallable("buscarCandidatos")
                    .call(hashMapOf("userId" to userId))
                    .await()

                @Suppress("UNCHECKED_CAST")
                val data = result.getData() as? Map<String, Any> ?: return@launch
                val temPedido = data["temPedido"] as? Boolean ?: false
                if (!temPedido) return@launch

                @Suppress("UNCHECKED_CAST")
                val lista = data["candidatos"] as? List<Map<String, Any>> ?: emptyList()

                val candidatos = lista.map { c ->
                    CandidatoPermuta(
                        pedidoId      = c["pedidoId"] as? String  ?: "",
                        score         = ((c["score"] as? Number)?.toInt()) ?: 0,
                        nome          = c["nome"] as? String          ?: "Professor(a)",
                        distritoAtual   = c["distritoAtual"] as? String   ?: "",
                        distritoDesejado = c["distritoDesejado"] as? String ?: "",
                        whatsapp      = c["whatsapp"] as? String      ?: "",
                        matchPerfeito = c["matchPerfeito"] as? Boolean ?: false
                    )
                }

                adapterCandidatos.atualizar(candidatos)
                b.rvCandidatos.isVisible       = candidatos.isNotEmpty()
                b.tvSemCandidatos.isVisible    = candidatos.isEmpty()
                b.sectionCandidatos.isVisible  = true

            } catch (e: Exception) {
                // silencioso — sidebar é secundária
            }
        }
    }

    // 
    //  ACÇÕES DIRECTAS (chamadas pela IA ou botões)
    // 

    fun submeterPermuta(
        distritoAtual: String,
        distritoDesejado: String,
        whatsapp: String,
        nome: String = auth.currentUser?.displayName ?: "Professor(a)"
    ) {
        val payload = hashMapOf(
            "userId"           to userId,
            "nome"             to nome,
            "distritoAtual"    to distritoAtual,
            "distritoDesejado" to distritoDesejado,
            "whatsapp"         to whatsapp
        )
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                functions.getHttpsCallable("submeterPermuta").call(payload).await()
                atualizarCandidatos()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), getString(R.string.erro_ao_registar_pedido), Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun cancelarPermuta() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                functions.getHttpsCallable("cancelarPermuta")
                    .call(hashMapOf("userId" to userId))
                    .await()
                b.layoutPedidoActivo.isVisible = false
                b.sectionCandidatos.isVisible  = false
                adapterCandidatos.atualizar(emptyList())
                adicionarMensagemIa("O seu pedido foi cancelado. Se quiser, pode submeter um novo a qualquer altura.")
            } catch (e: Exception) {
                Toast.makeText(requireContext(), getString(R.string.erro_ao_cancelar_pedido), Toast.LENGTH_SHORT).show()
            }
        }
    }
}

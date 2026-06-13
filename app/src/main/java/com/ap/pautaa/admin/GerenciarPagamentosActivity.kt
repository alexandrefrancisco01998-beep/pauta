package com.ap.pautaa.admin

import com.ap.pautaa.configuracoes.BaseFragment
import com.ap.pautaa.configuracoes.BaseActivity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatButton
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.ap.pautaa.R
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import com.google.firebase.database.*
import java.text.SimpleDateFormat
import java.util.*

// 
//  Activity principal — 5 tabs
//
//  0 → Pendentes   : aguardam aprovação
//  1 → Aprovados   : válidos, dentro da validade
//  2 → Rejeitados  : rejeitados pelo admin
//  3 → Expirados   : aprovados cuja data_expiracao já passou (PRO revogado)
//  4 → Ativos      : lista de emails dos aprovados ainda válidos
//
//   Integração com DialogBloqueioApoiante 
//
//  O nó "vips/{emailSanitizado}: true" é gerido AUTOMATICAMENTE:
//
//   • Aprovar pagamento  → adiciona email ao nó "vips"  
//   • Expirar pagamento  → remove email do nó "vips"    
//   • Rejeitar pagamento → não toca no nó "vips"
//
//  Sanitização: "prof.joao@escola.mz" → "prof_joao_escola_mz"
//  (igual à função sanitizarEmail do DialogBloqueioApoiante)
//
// 
class GerenciarPagamentosActivity : BaseActivity() {

    private lateinit var tabLayout: TabLayout
    private lateinit var viewPager: ViewPager2

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gerenciar_pagamentos)

        findViewById<ImageView>(R.id.btn_back).setOnClickListener { finish() }

        tabLayout = findViewById(R.id.tab_layout)
        viewPager = findViewById(R.id.view_pager)

        viewPager.adapter = PagamentosViewPagerAdapter(this)

        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            tab.text = when (position) {
                0 -> "Pendentes"
                1 -> "Aprovados"
                2 -> "Rejeitados"
                3 -> "Expirados"
                4 -> "Ativos"
                else -> ""
            }
        }.attach()
    }
}

// 
//  ViewPager Adapter — 5 fragments
// 
class PagamentosViewPagerAdapter(fragmentActivity: FragmentActivity) :
    FragmentStateAdapter(fragmentActivity) {

    override fun getItemCount(): Int = 5

    override fun createFragment(position: Int): Fragment = when (position) {
        0 -> PagamentosFragment.newInstance("pendente")
        1 -> PagamentosFragment.newInstance("aprovado")
        2 -> PagamentosFragment.newInstance("rejeitado")
        3 -> ExpiradosFragment()
        4 -> AtivosFragment()
        else -> PagamentosFragment.newInstance("pendente")
    }
}

// 
//  Utilitário central de VIPs
//
//  Centraliza toda a lógica de escrita no nó "vips" para que tanto a
//  aprovação como a expiração usem exactamente a mesma sanitização
//  que o DialogBloqueioApoiante usa ao ler.
// 
object VipsManager {

    private const val DB_NODE_VIPS = "vips"
    private val db = FirebaseDatabase.getInstance("https://mapasepauta-default-rtdb.firebaseio.com")

    /**
     * Sanitiza o email para chave Firebase — idêntico ao
     * DialogBloqueioApoiante.sanitizarEmail().
     *
     * "prof.joao@escola.mz" → "prof_joao_escola_mz"
     */
    fun sanitizarEmail(email: String): String =
        email.lowercase()
            .replace("@", "_")
            .replace(".", "_")
            .replace("#", "_")
            .replace("$", "_")
            .replace("[", "_")
            .replace("]", "_")

    /**
     * Adiciona o email ao nó "vips" → professor passa a ser PRO.
     * Chamado automaticamente ao APROVAR um pagamento.
     */
    fun adicionarVip(email: String) {
        if (email.isBlank()) return
        val emailKey = sanitizarEmail(email)
        db.getReference(DB_NODE_VIPS).child(emailKey).setValue(true)
            .addOnSuccessListener {
                android.util.Log.d("VipsManager", " VIP adicionado: $email → $emailKey")
            }
            .addOnFailureListener { e ->
                android.util.Log.e("VipsManager", " Erro ao adicionar VIP: ${e.message}")
            }
    }

    /**
     * Remove o email do nó "vips" → professor perde o PRO.
     * Chamado automaticamente ao EXPIRAR um pagamento.
     */
    fun removerVip(email: String) {
        if (email.isBlank()) return
        val emailKey = sanitizarEmail(email)
        db.getReference(DB_NODE_VIPS).child(emailKey).removeValue()
            .addOnSuccessListener {
                android.util.Log.d("VipsManager", " VIP removido: $email → $emailKey")
            }
            .addOnFailureListener { e ->
                android.util.Log.e("VipsManager", " Erro ao remover VIP: ${e.message}")
            }
    }
}

// 
//  Fragment genérico: Pendentes / Aprovados / Rejeitados
// 
class PagamentosFragment : BaseFragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var txtEmpty: TextView
    private lateinit var database: FirebaseDatabase
    private lateinit var statusFiltro: String
    private val listaPagamentos = mutableListOf<PagamentoModel>()
    private lateinit var adapter: PagamentosAdapter

    companion object {
        private const val ARG_STATUS = "status"
        fun newInstance(status: String) = PagamentosFragment().apply {
            arguments = Bundle().apply { putString(ARG_STATUS, status) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        statusFiltro = arguments?.getString(ARG_STATUS) ?: "pendente"
        database = FirebaseDatabase.getInstance()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_pagamentos, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recyclerView = view.findViewById(R.id.recycler_pagamentos)
        progressBar  = view.findViewById(R.id.progress_bar)
        txtEmpty     = view.findViewById(R.id.txt_empty)

        adapter = PagamentosAdapter(listaPagamentos, statusFiltro) { pagamento, acao ->
            when (acao) {
                "aprovar"  -> mostrarDialogoAprovacao(pagamento)
                "rejeitar" -> mostrarDialogoRejeicao(pagamento)
                "detalhes" -> mostrarDetalhes(pagamento)
            }
        }

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = adapter

        carregarPagamentos()
    }

    private fun carregarPagamentos() {
        progressBar.visibility = View.VISIBLE
        txtEmpty.visibility = View.GONE

        database.getReference("pagantes_professores")
            .orderByChild("status").equalTo(statusFiltro)
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    listaPagamentos.clear()
                    for (child in snapshot.children) {
                        listaPagamentos.add(child.toPagamentoModel())
                    }
                    listaPagamentos.sortByDescending { it.dataEnvio }
                    progressBar.visibility = View.GONE

                    if (listaPagamentos.isEmpty()) {
                        txtEmpty.visibility = View.VISIBLE
                        txtEmpty.text = when (statusFiltro) {
                            "pendente"  -> "Nenhum pagamento pendente"
                            "aprovado"  -> "Nenhum pagamento aprovado"
                            "rejeitado" -> "Nenhum pagamento rejeitado"
                            else        -> "Nenhum pagamento encontrado"
                        }
                    } else {
                        txtEmpty.visibility = View.GONE
                    }
                    adapter.notifyDataSetChanged()
                }

                override fun onCancelled(error: DatabaseError) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(requireContext(), "Erro: ${error.message}", Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun mostrarDialogoAprovacao(pagamento: PagamentoModel) {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.aprovar_pagamento))
            .setMessage(
                "Aprovar pagamento de ${pagamento.emailUsuario}?\n\n" +
                        "Valor: ${String.format("%.2f", pagamento.valor)} MT\n" +
                        "Plano: ${pagamento.plano}"
            )
            .setPositiveButton("Aprovar") { _, _ -> aprovarPagamento(pagamento) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun mostrarDialogoRejeicao(pagamento: PagamentoModel) {
        val editText = EditText(requireContext()).apply {
            hint = "Motivo da rejeição"
            setPadding(50, 30, 50, 30)
        }

        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.rejeitar_pagamento))
            .setMessage(getString(R.string.informe_o_motivo_da_rejeicao))
            .setView(editText)
            .setPositiveButton("Rejeitar") { _, _ ->
                val motivo = editText.text.toString().trim()
                if (motivo.isEmpty()) {
                    Toast.makeText(requireContext(), getString(R.string.informe_o_motivo), Toast.LENGTH_SHORT).show()
                } else {
                    rejeitarPagamento(pagamento, motivo)
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
    private fun aprovarPagamento(pagamento: PagamentoModel) {
        val ref = database.getReference("pagantes_professores")
            .child(pagamento.id)

        val now = Calendar.getInstance()
        val dataValidacao = SimpleDateFormat(
            "yyyy-MM-dd HH:mm:ss",
            Locale.getDefault()
        ).format(now.time)

        ref.updateChildren(
            hashMapOf<String, Any>(
                "status" to "aprovado",
                "data_validacao" to dataValidacao,
                "timestamp_validacao" to now.timeInMillis
            )
        ).addOnSuccessListener {
            atualizarPerfilUsuario(pagamento.emailUsuario, pagamento, ativo = true)
            Toast.makeText(requireContext(), getString(R.string.pagamento_aprovado), Toast.LENGTH_SHORT).show()
        }.addOnFailureListener { e ->
            Toast.makeText(requireContext(), "Erro: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun rejeitarPagamento(pagamento: PagamentoModel, motivo: String) {
        val ref = database.getReference("pagantes_professores")
            .child(pagamento.id)

        val dataValidacao = SimpleDateFormat(
            "yyyy-MM-dd HH:mm:ss",
            Locale.getDefault()
        ).format(Date())

        ref.updateChildren(
            hashMapOf<String, Any>(
                "status" to "rejeitado",
                "data_validacao" to dataValidacao,
                "motivo_rejeicao" to motivo
            )
        ).addOnSuccessListener {
            // Rejeição NÃO altera o nó "vips" — apenas regista o motivo
            Toast.makeText(requireContext(), getString(R.string.pagamento_rejeitado), Toast.LENGTH_SHORT).show()
        }.addOnFailureListener { e ->
            Toast.makeText(requireContext(), "Erro: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun atualizarPerfilUsuario(email: String, pagamento: PagamentoModel, ativo: Boolean) {
        database.getReference("usuarios")
            .orderByChild("email").equalTo(email)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    for (child in snapshot.children) {
                        val userId = child.key ?: continue
                        val updates: HashMap<String, Any> = if (ativo) {
                            hashMapOf(
                                "plano_ativo"          to true,
                                "tipo_plano"           to pagamento.plano,
                                "data_expiracao_plano" to pagamento.dataExpiracao
                            )
                        } else {
                            hashMapOf(
                                "plano_ativo"          to false,
                                "tipo_plano"           to "",
                                "data_expiracao_plano" to ""
                            )
                        }
                        database.getReference("usuarios").child(userId).updateChildren(updates)
                    }
                }
                override fun onCancelled(error: DatabaseError) { /* silencioso */ }
            })
    }

    private fun mostrarDetalhes(pagamento: PagamentoModel) {
        val detalhes = """
            Email: ${pagamento.emailUsuario}
            
            Código: ${pagamento.codigoTransacao}
            Tipo: ${pagamento.tipoPagamento.uppercase()}
            Valor: ${String.format("%.2f", pagamento.valor)} MT
            Plano: ${pagamento.plano}
            Validade: ${pagamento.diasValidade} dias
            
            Data Envio: ${pagamento.dataEnvio}
            Data Expiração: ${pagamento.dataExpiracao}
            ${if (pagamento.dataValidacao.isNotEmpty()) "Data Validação: ${pagamento.dataValidacao}" else ""}
            ${if (pagamento.motivoRejeicao.isNotEmpty()) "\nMotivo Rejeição: ${pagamento.motivoRejeicao}" else ""}
            
            SMS Completo:
            ${pagamento.smsCompleto}
        """.trimIndent()

        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.detalhes_do_pagamento))
            .setMessage(detalhes)
            .setPositiveButton("OK", null)
            .show()
    }
}

// 
//  Tab EXPIRADOS
//
//  Ao carregar:
//   1. Varre todos os status = "aprovado" com data_expiracao ultrapassada
//   2. Migra para status = "expirado"
//   3. Remove do nó "vips"  ← professor perde acesso PRO automaticamente
//   4. Revoga plano_ativo no perfil
//   5. Lista todos os status = "expirado"
// 
class ExpiradosFragment : BaseFragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var txtEmpty: TextView
    private val listaExpirados = mutableListOf<PagamentoModel>()
    private lateinit var adapter: ExpiradosAdapter
    private val database = FirebaseDatabase.getInstance()
    private val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_pagamentos, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recyclerView = view.findViewById(R.id.recycler_pagamentos)
        progressBar  = view.findViewById(R.id.progress_bar)
        txtEmpty     = view.findViewById(R.id.txt_empty)

        adapter = ExpiradosAdapter(listaExpirados)
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = adapter

        // Detecta e migra expirados ANTES de carregar a lista
        detetarEMigrarExpirados {
            carregarExpirados()
        }
    }

    /**
     * Varre aprovados com data_expiracao ultrapassada e:
     *  → muda status para "expirado"
     *  → remove do nó "vips"   ← perde acesso no DialogBloqueioApoiante
     *  → revoga plano_ativo no perfil
     */
    private fun detetarEMigrarExpirados(onConcluido: () -> Unit) {
        val agora = System.currentTimeMillis()

        database.getReference("pagantes_professores")
            .orderByChild("status").equalTo("aprovado")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val total = snapshot.childrenCount.toInt()
                    if (total == 0) { onConcluido(); return }

                    var processados = 0

                    for (child in snapshot.children) {
                        val dataExpiracaoStr = child.child("data_expiracao")
                            .getValue(String::class.java) ?: ""

                        val expirou = try {
                            dataExpiracaoStr.isNotEmpty() &&
                                    sdf.parse(dataExpiracaoStr)!!.time < agora
                        } catch (e: Exception) { false }

                        if (expirou) {

                            val id = child.key
                            if (id == null) {
                                processados++
                                if (processados == total) onConcluido()
                                continue
                            }
                            val email = child.child("email_usuario").getValue(String::class.java) ?: ""

                            database.getReference("pagantes_professores")
                                .child(id)
                                .updateChildren(
                                    hashMapOf<String, Any>(
                                        "status" to "expirado"
                                    )
                                )
                            // 2.  Remove do nó "vips" → perde acesso PRO
                            VipsManager.removerVip(email)

                            // 3. Revoga plano_ativo no perfil do utilizador
                            revogarProUsuario(email)

                            android.util.Log.d("ExpiradosFragment", "Expirado + VIP removido: $email")
                        }

                        processados++
                        if (processados == total) onConcluido()
                    }
                }

                override fun onCancelled(error: DatabaseError) { onConcluido() }
            })
    }

    private fun revogarProUsuario(email: String) {
        if (email.isBlank()) return

        database.getReference("usuarios")
            .orderByChild("email").equalTo(email)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    for (child in snapshot.children) {
                        val userId = child.key ?: continue

                        val updates: Map<String, Any> = mapOf(
                            "plano_ativo" to false,
                            "tipo_plano" to "",
                            "data_expiracao_plano" to ""
                        )

                        database.getReference("usuarios")
                            .child(userId)
                            .updateChildren(updates)
                    }
                }

                override fun onCancelled(error: DatabaseError) { }
            })
    }
    private fun carregarExpirados() {
        progressBar.visibility = View.VISIBLE

        database.getReference("pagantes_professores")
            .orderByChild("status").equalTo("expirado")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    listaExpirados.clear()
                    for (child in snapshot.children) {
                        listaExpirados.add(child.toPagamentoModel())
                    }
                    listaExpirados.sortByDescending { it.dataExpiracao }
                    progressBar.visibility = View.GONE

                    txtEmpty.visibility = if (listaExpirados.isEmpty()) {
                        txtEmpty.text = "Nenhum pagamento expirado"
                        View.VISIBLE
                    } else View.GONE

                    adapter.notifyDataSetChanged()
                }

                override fun onCancelled(error: DatabaseError) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(requireContext(), "Erro: ${error.message}", Toast.LENGTH_SHORT).show()
                }
            })
    }
}

// 
//  Tab ATIVOS
//
//  Lista todos os emails com status = "aprovado" ainda dentro da validade.
//  Estes emails já estão no nó "vips" (foi adicionado ao aprovar).
//  Ordena por expiração mais próxima primeiro.
// 
class AtivosFragment : BaseFragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var txtEmpty: TextView
    private lateinit var txtContagem: TextView
    private val listaAtivos = mutableListOf<PagamentoModel>()
    private lateinit var adapter: AtivosAdapter
    private val database = FirebaseDatabase.getInstance()
    private val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_ativos, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recyclerView = view.findViewById(R.id.recycler_pagamentos)
        progressBar  = view.findViewById(R.id.progress_bar)
        txtEmpty     = view.findViewById(R.id.txt_empty)
        txtContagem  = view.findViewById(R.id.txt_contagem)

        adapter = AtivosAdapter(listaAtivos)
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = adapter

        carregarAtivos()
    }

    private fun carregarAtivos() {
        progressBar.visibility = View.VISIBLE
        val agora = System.currentTimeMillis()

        database.getReference("pagantes_professores")
            .orderByChild("status").equalTo("aprovado")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    listaAtivos.clear()

                    for (child in snapshot.children) {
                        val pagamento = child.toPagamentoModel()

                        // Inclui apenas os ainda dentro da validade
                        val aindaValido = try {
                            pagamento.dataExpiracao.isEmpty() ||
                                    sdf.parse(pagamento.dataExpiracao)!!.time >= agora
                        } catch (e: Exception) { true }

                        if (aindaValido) listaAtivos.add(pagamento)
                    }

                    // Ordena por expiração mais próxima (alerta visual)
                    listaAtivos.sortBy { it.dataExpiracao }

                    progressBar.visibility = View.GONE

                    if (listaAtivos.isEmpty()) {
                        txtEmpty.visibility = View.VISIBLE
                        txtEmpty.text = "Nenhum utilizador PRO activo"
                        txtContagem.visibility = View.GONE
                    } else {
                        txtEmpty.visibility = View.GONE
                        txtContagem.visibility = View.VISIBLE
                        txtContagem.text = " ${listaAtivos.size} utilizador(es) PRO activo(s) · presentes no nó vips"
                    }

                    adapter.notifyDataSetChanged()
                }

                override fun onCancelled(error: DatabaseError) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(requireContext(), "Erro: ${error.message}", Toast.LENGTH_SHORT).show()
                }
            })
    }
}

// 
//  Adapters
// 

class PagamentosAdapter(
    private val lista: List<PagamentoModel>,
    private val status: String,
    private val onAction: (PagamentoModel, String) -> Unit
) : RecyclerView.Adapter<PagamentosAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtEmail: TextView           = view.findViewById(R.id.txt_email)
        val txtValor: TextView           = view.findViewById(R.id.txt_valor)
        val txtPlano: TextView           = view.findViewById(R.id.txt_plano)
        val txtData: TextView            = view.findViewById(R.id.txt_data)
        val txtCodigo: TextView          = view.findViewById(R.id.txt_codigo)
        val btnAprovar: Button           = view.findViewById(R.id.btn_aprovar)
        val btnRejeitar: AppCompatButton = view.findViewById(R.id.btn_rejeitar)
        val btnDetalhes: AppCompatButton = view.findViewById(R.id.btn_detalhes)
        val layoutAcoes: LinearLayout    = view.findViewById(R.id.layout_acoes)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_pagamento, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val p = lista[position]
        holder.txtEmail.text  = p.emailUsuario
        holder.txtValor.text  = "${String.format("%.2f", p.valor)} MT"
        holder.txtPlano.text  = "Plano: ${p.plano} (${p.diasValidade} dias)"
        holder.txtData.text   = "Enviado: ${p.dataEnvio}"
        holder.txtCodigo.text = "Cód: ${p.codigoTransacao}"

        holder.layoutAcoes.visibility = if (status == "pendente") View.VISIBLE else View.GONE

        if (status == "pendente") {
            holder.btnAprovar.setOnClickListener  { onAction(p, "aprovar") }
            holder.btnRejeitar.setOnClickListener { onAction(p, "rejeitar") }
        }
        holder.btnDetalhes.setOnClickListener { onAction(p, "detalhes") }
    }

    override fun getItemCount() = lista.size
}

class ExpiradosAdapter(
    private val lista: List<PagamentoModel>
) : RecyclerView.Adapter<ExpiradosAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtEmail: TextView        = view.findViewById(R.id.txt_email)
        val txtValor: TextView        = view.findViewById(R.id.txt_valor)
        val txtPlano: TextView        = view.findViewById(R.id.txt_plano)
        val txtData: TextView         = view.findViewById(R.id.txt_data)
        val txtCodigo: TextView       = view.findViewById(R.id.txt_codigo)
        val layoutAcoes: LinearLayout = view.findViewById(R.id.layout_acoes)
        val btnDetalhes: AppCompatButton = view.findViewById(R.id.btn_detalhes)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_pagamento, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val p = lista[position]
        holder.txtEmail.text  = p.emailUsuario
        holder.txtValor.text  = "${String.format("%.2f", p.valor)} MT"
        holder.txtPlano.text  = " Expirado · Plano: ${p.plano}"
        holder.txtData.text   = "Expirou: ${p.dataExpiracao}"
        holder.txtCodigo.text = "Cód: ${p.codigoTransacao}"

        // Sem acções — apenas leitura
        holder.layoutAcoes.visibility = View.GONE
        holder.btnDetalhes.visibility = View.GONE
    }

    override fun getItemCount() = lista.size
}

class AtivosAdapter(
    private val lista: List<PagamentoModel>
) : RecyclerView.Adapter<AtivosAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtEmail: TextView  = view.findViewById(R.id.txt_email_ativo)
        val txtExpira: TextView = view.findViewById(R.id.txt_expira_em)
        val txtPlano: TextView  = view.findViewById(R.id.txt_plano_ativo)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_ativo, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val p = lista[position]
        holder.txtEmail.text  = p.emailUsuario
        holder.txtPlano.text  = "Plano: ${p.plano}"
        holder.txtExpira.text = if (p.dataExpiracao.isNotEmpty())
            "Expira: ${p.dataExpiracao}"
        else
            "Sem data de expiração"
    }

    override fun getItemCount() = lista.size
}

// 
//  Extensão: DataSnapshot → PagamentoModel
// 
fun DataSnapshot.toPagamentoModel() = PagamentoModel(
    id              = key ?: "",
    emailUsuario    = child("email_usuario").getValue(String::class.java) ?: "",
    codigoTransacao = child("codigo_transacao").getValue(String::class.java) ?: "",
    tipoPagamento   = child("tipo_pagamento").getValue(String::class.java) ?: "",
    valor           = child("valor").getValue(Double::class.java) ?: 0.0,
    plano           = child("plano").getValue(String::class.java) ?: "",
    diasValidade    = child("dias_validade").getValue(Int::class.java) ?: 0,
    smsCompleto     = child("sms_completo").getValue(String::class.java) ?: "",
    status          = child("status").getValue(String::class.java) ?: "",
    dataEnvio       = child("data_envio").getValue(String::class.java) ?: "",
    dataExpiracao   = child("data_expiracao").getValue(String::class.java) ?: "",
    dataValidacao   = child("data_validacao").getValue(String::class.java) ?: "",
    motivoRejeicao  = child("motivo_rejeicao").getValue(String::class.java) ?: ""
)

// 
//  Model
// 
data class PagamentoModel(
    val id: String = "",
    val emailUsuario: String = "",
    val codigoTransacao: String = "",
    val tipoPagamento: String = "",
    val valor: Double = 0.0,
    val plano: String = "",
    val diasValidade: Int = 0,
    val smsCompleto: String = "",
    val status: String = "",
    val dataEnvio: String = "",
    val dataExpiracao: String = "",
    val dataValidacao: String = "",
    val motivoRejeicao: String = ""
)





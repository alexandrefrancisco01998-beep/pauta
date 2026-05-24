package com.ap.pautaa.sala

import com.ap.pautaa.configuracoes.BaseActivity
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class MembrosActivity : BaseActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: MembrosAdapter
    private lateinit var layoutLoading: View
    private lateinit var layoutEmpty: View
    private lateinit var txtTotalMembros: TextView
    private lateinit var toolbar: MaterialToolbar

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val membrosList = mutableListOf<Membro>()

    private var salaId: String? = null
    private var salaNome: String? = null
    private var criadorId: String? = null
    private var isUserCriador = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )
        setContentView(R.layout.activity_membros)

        salaId = intent.getStringExtra("SALA_ID")
        salaNome = intent.getStringExtra("SALA_NOME")

        if (salaId == null) {
            Toast.makeText(this, getString(R.string.erro_sala_nao_encontrada), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        inicializarViews()
        verificarCriadorSala()
        configurarToolbar()
        configurarRecyclerView()
        carregarMembros()
    }

    private fun verificarCriadorSala() {
        firestore.collection("salas")
            .document(salaId!!)
            .get()
            .addOnSuccessListener { doc ->
                criadorId = doc.getString("criadorId")
                isUserCriador = criadorId == auth.currentUser?.uid
                adapter.notifyDataSetChanged()
            }
    }

    private fun inicializarViews() {
        toolbar = findViewById(R.id.toolbarMembros)
        recyclerView = findViewById(R.id.recyclerViewMembros)
        layoutLoading = findViewById(R.id.progressBarMembros)
        layoutEmpty = findViewById(R.id.txtEmptyMembros)
        txtTotalMembros = findViewById(R.id.txtTotalMembros)
    }

    private fun configurarToolbar() {
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            title = "Membros"
            subtitle = salaNome ?: ""
        }

        toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun configurarRecyclerView() {
        adapter = MembrosAdapter(
            membros = membrosList,
            isUserCriador = { isUserCriador },
            criadorId = { criadorId },
            currentUserId = auth.currentUser?.uid ?: "",
            onMembroClick = { membro ->
                if (isUserCriador && membro.userId != criadorId) {
                    mostrarDialogOpcoesMembro(membro)
                }
            }
        )

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
    }

    private fun mostrarDialogOpcoesMembro(membro: Membro) {
        val opcoes = arrayOf(
            "Editar limite de disciplinas",
            "Remover membro"
        )

        MaterialAlertDialogBuilder(this)
            .setTitle("Gerenciar: ${membro.nome}")
            .setItems(opcoes) { _, which ->
                when (which) {
                    0 -> mostrarDialogEditarLimite(membro)
                    1 -> confirmarRemocaoMembro(membro)
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun mostrarDialogEditarLimite(membro: Membro) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_editar_limite, null)
        val inputLimite = dialogView.findViewById<TextInputEditText>(R.id.inputLimiteDisciplinas)

        inputLimite.setText(membro.limiteDisciplinas?.toString() ?: "")

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.limite_de_disciplinas))
            .setMessage("Defina quantas disciplinas ${membro.nome} pode adicionar")
            .setView(dialogView)
            .setPositiveButton("Salvar") { _, _ ->
                val limite = inputLimite.text.toString().toIntOrNull()
                if (limite != null && limite >= 0) {
                    atualizarLimiteMembro(membro, limite)
                } else {
                    Toast.makeText(this, getString(R.string.digite_um_numero_valido), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun atualizarLimiteMembro(membro: Membro, novoLimite: Int) {
        mostrarLoading(true)

        firestore.collection("salas")
            .document(salaId!!)
            .update("membros.${membro.userId}.limiteDisciplinas", novoLimite)
            .addOnSuccessListener {
                Toast.makeText(
                    this,
                    "Limite atualizado para $novoLimite disciplinas",
                    Toast.LENGTH_SHORT
                ).show()
                carregarMembros()
            }
            .addOnFailureListener { e ->
                mostrarLoading(false)
                Toast.makeText(
                    this,
                    "Erro ao atualizar: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun confirmarRemocaoMembro(membro: Membro) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.remover_membro))
            .setMessage("Tem certeza que deseja remover ${membro.nome} da sala?\n\nEsta ação não pode ser desfeita.")
            .setPositiveButton("Remover") { _, _ ->
                removerMembro(membro)
            }
            .setNegativeButton("Cancelar", null)
            .setIcon(android.R.drawable.ic_dialog_alert)
            .show()
    }

    private fun removerMembro(membro: Membro) {
        mostrarLoading(true)

        val updates = hashMapOf<String, Any>(
            "membros.${membro.userId}" to FieldValue.delete(),
            "totalMembros" to FieldValue.increment(-1)
        )

        firestore.collection("salas")
            .document(salaId!!)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(
                    this,
                    "${membro.nome} foi removido da sala",
                    Toast.LENGTH_SHORT
                ).show()
                carregarMembros()
            }
            .addOnFailureListener { e ->
                mostrarLoading(false)
                Toast.makeText(
                    this,
                    "Erro ao remover: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun carregarMembros() {
        mostrarLoading(true)

        firestore.collection("salas")
            .document(salaId!!)
            .get()
            .addOnSuccessListener { document ->
                membrosList.clear()

                if (!document.exists()) {
                    mostrarEmpty(true)
                    mostrarLoading(false)
                    atualizarContador(0)
                    return@addOnSuccessListener
                }

                val membrosMap = document.get("membros") as? Map<*, *>

                if (membrosMap.isNullOrEmpty()) {
                    mostrarEmpty(true)
                    mostrarLoading(false)
                    atualizarContador(0)
                    return@addOnSuccessListener
                }

                for ((_, value) in membrosMap) {
                    val data = value as Map<*, *>

                    val membro = Membro(
                        id = data["userId"] as? String ?: "",
                        userId = data["userId"] as? String ?: "",
                        nome = data["nome"] as? String ?: "Sem nome",
                        fotoUrl = data["foto"] as? String,
                        cargo = data["tipo"] as? String ?: "membro",
                        dataEntrada = data["dataEntrada"] as? com.google.firebase.Timestamp,
                        limiteDisciplinas = (data["limiteDisciplinas"] as? Long)?.toInt()
                    )

                    membrosList.add(membro)
                }

                finalizarCarregamento()
            }
            .addOnFailureListener {
                mostrarLoading(false)
                mostrarEmpty(true)
            }
    }

    private fun finalizarCarregamento() {
        membrosList.sortWith(
            compareBy<Membro> {
                when(it.cargo.lowercase()) {
                    "admin" -> 0
                    "professor" -> 1
                    else -> 2
                }
            }.thenBy { it.nome }
        )

        adapter.notifyDataSetChanged()
        mostrarLoading(false)
        mostrarEmpty(membrosList.isEmpty())
        atualizarContador(membrosList.size)
    }

    private fun atualizarContador(total: Int) {
        txtTotalMembros.text = "$total"
    }

    private fun mostrarLoading(show: Boolean) {
        layoutLoading.visibility = if (show) View.VISIBLE else View.GONE
        recyclerView.visibility = if (show) View.GONE else View.VISIBLE
    }

    private fun mostrarEmpty(show: Boolean) {
        layoutEmpty.visibility = if (show) View.VISIBLE else View.GONE
        recyclerView.visibility = if (show) View.GONE else View.VISIBLE
    }
}

data class Membro(
    val id: String = "",
    val userId: String = "",
    val nome: String = "",
    val email: String = "",
    val fotoUrl: String? = null,
    val cargo: String = "membro",
    val dataEntrada: com.google.firebase.Timestamp? = null,
    val limiteDisciplinas: Int? = null
)




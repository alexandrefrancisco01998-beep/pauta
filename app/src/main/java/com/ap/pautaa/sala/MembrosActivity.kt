package com.ap.pautaa.sala

import android.os.Build
import com.ap.pautaa.configuracoes.BaseActivity
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MembrosActivity : BaseActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: MembrosAdapter
    private lateinit var layoutLoading: View
    private lateinit var layoutEmpty: View
    private lateinit var txtTotalMembros: TextView
    private lateinit var toolbar: MaterialToolbar

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private lateinit var salaManager: SalaManager
    private val membrosList = mutableListOf<Membro>()

    private var salaId: String? = null
    private var salaNome: String? = null
    private var criadorId: String? = null
    private var isUserCriador = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        setContentView(R.layout.activity_membros)

        salaId = intent.getStringExtra("SALA_ID")
        salaNome = intent.getStringExtra("SALA_NOME")

        if (salaId == null) {
            Toast.makeText(this, getString(R.string.erro_sala_nao_encontrada), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        salaManager = SalaManager(this)

        inicializarViews()
        configurarToolbar()
        configurarRecyclerView()
        carregarSalaEMembros()
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightMode()


    }
    private fun isLightMode(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uiMode = resources.configuration.uiMode
            (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) !=
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
        } else {
            true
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
        toolbar.setNavigationOnClickListener { finish() }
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

    // Busca a sala (para pegar o criadorId) e os membros em paralelo
    private fun carregarSalaEMembros() {
        mostrarLoading(true)

        lifecycleScope.launch {
            // Busca sala para obter criadorId
            salaManager.buscarSala(salaId!!).onSuccess { sala ->
                criadorId = sala.criadorId
                isUserCriador = criadorId == auth.currentUser?.uid
            }

            // Busca membros da sub-coleção correta: salas/{salaId}/membros
            salaManager.buscarMembros(salaId!!).onSuccess { membrosFirestore ->
                membrosList.clear()

                membrosFirestore.forEach { membroSala ->
                    membrosList.add(
                        Membro(
                            id = membroSala.userId,
                            userId = membroSala.userId,
                            nome = membroSala.nome,
                            fotoUrl = membroSala.foto,
                            cargo = membroSala.tipo,
                            dataEntrada = membroSala.dataEntrada
                            // limiteDisciplinas não existe em MembroSala ainda
                        )
                    )
                }

                finalizarCarregamento()

            }.onFailure {
                mostrarLoading(false)
                mostrarEmpty(true)
                Toast.makeText(
                    this@MembrosActivity,
                    "Erro ao carregar membros: ${it.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun mostrarDialogOpcoesMembro(membro: Membro) {
        val opcoes = arrayOf("Editar limite de disciplinas", "Remover membro")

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

    // limiteDisciplinas fica em salas/{salaId}/membros/{userId}
    private fun atualizarLimiteMembro(membro: Membro, novoLimite: Int) {
        mostrarLoading(true)

        firestore.collection("salas")
            .document(salaId!!)
            .collection("membros")
            .document(membro.userId)
            .update("limiteDisciplinas", novoLimite)
            .addOnSuccessListener {
                Toast.makeText(this, "Limite atualizado para $novoLimite disciplinas", Toast.LENGTH_SHORT).show()
                carregarSalaEMembros()
            }
            .addOnFailureListener { e ->
                mostrarLoading(false)
                Toast.makeText(this, "Erro ao atualizar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun confirmarRemocaoMembro(membro: Membro) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.remover_membro))
            .setMessage("Tem certeza que deseja remover ${membro.nome} da sala?\n\nEsta ação não pode ser desfeita.")
            .setPositiveButton("Remover") { _, _ -> removerMembro(membro) }
            .setNegativeButton("Cancelar", null)
            .setIcon(android.R.drawable.ic_dialog_alert)
            .show()
    }

    private fun removerMembro(membro: Membro) {
        mostrarLoading(true)

        lifecycleScope.launch {
            salaManager.removerMembro(salaId!!, membro.userId)
                .onSuccess {
                    Toast.makeText(
                        this@MembrosActivity,
                        "${membro.nome} foi removido da sala",
                        Toast.LENGTH_SHORT
                    ).show()
                    carregarSalaEMembros()
                }
                .onFailure { e ->
                    mostrarLoading(false)
                    Toast.makeText(
                        this@MembrosActivity,
                        "Erro ao remover: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
        }
    }

    private fun finalizarCarregamento() {
        membrosList.sortWith(
            compareBy<Membro> {
                when (it.cargo.lowercase()) {
                    "criador" -> 0
                    "admin"   -> 1
                    else      -> 2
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
        recyclerView.visibility  = if (show) View.GONE   else View.VISIBLE
    }

    private fun mostrarEmpty(show: Boolean) {
        layoutEmpty.visibility  = if (show) View.VISIBLE else View.GONE
        recyclerView.visibility = if (show) View.GONE    else View.VISIBLE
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




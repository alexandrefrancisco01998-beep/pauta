package com.ap.pautaa.bottomnavapp.fragments.home

import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.isVisible
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.sala.AlunoActivity
import com.ap.pautaa.sala.BackupSalaManager
import com.ap.pautaa.sala.DisciplinaActivity
import com.ap.pautaa.sala.DisciplinaProf
import com.ap.pautaa.sala.MembrosActivity
import com.ap.pautaa.sala.Sala
import com.ap.pautaa.sala.SalaAdapter
import com.ap.pautaa.sala.SalaManager
import com.ap.pautaa.sala.SalaRef
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

class SalasDelegate(
    private val context: Context,
    private val lifecycleScope: LifecycleCoroutineScope,
    private val view: View,
    private val backgroundContainer: CoordinatorLayout,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val salaManager: SalaManager,
    private val backupManager: BackupSalaManager,
    private val onPautaClick: (Sala) -> Unit,
    private val isAdded: () -> Boolean
) {

    companion object {
        private const val TAG         = "SalasDelegate"
        private const val MAX_RETRIES = 3
    }

    var tambemMembroIds: Set<String>    = emptySet()
    var tiposPorSala: Map<String, String> = emptyMap()

    val salasList   = mutableListOf<Sala>()
    val salasMinhas = mutableListOf<Sala>()

    lateinit var salaAdapter:  SalaAdapter
    lateinit var salaAdapter2: SalaAdapter

    private var carregarSalasJob: Job? = null

    // -----------------------------------------------------------------------------------------
    // Setup RecyclerViews
    // -----------------------------------------------------------------------------------------

    fun setupRecyclerViewSalas(rvSalas: RecyclerView) {
        val uid = auth.currentUser?.uid ?: ""
        salaAdapter = SalaAdapter(
            salas              = salasList,
            onSalaLongClick    = { sala -> mostrarOpcoesSalaMembro(sala) },
            onMembrosClick     = { sala -> abrirMembrosActivity(sala) },
            onAlunosClick      = { sala -> abrirAlunoActivity(sala) },
            onDisciplinasClick = { sala -> abrirDisciplinaProf(sala) },
            currentUid         = uid,
            onBackupClick      = { sala -> fazerBackupManual(sala) },
            onSairClick        = { sala -> sairDaSala(sala) },
            onPautaClick       = { sala -> onPautaClick(sala) }
        )
        rvSalas.layoutManager = LinearLayoutManager(context)
        rvSalas.adapter       = salaAdapter
    }

    fun setupRecyclerViewSalas2(rvSalas2: RecyclerView) {
        val uid = auth.currentUser?.uid ?: ""
        salaAdapter2 = SalaAdapter(
            salas              = salasMinhas,
            onSalaLongClick    = { sala -> mostrarOpcoesSalaCriador(sala) },
            onMembrosClick     = { sala -> abrirMembrosActivity(sala) },
            onAlunosClick      = { sala -> abrirAlunoActivity(sala) },
            onDisciplinasClick = { sala -> abrirDisciplinasActivity(sala) },
            currentUid         = uid,
            onBackupClick      = { sala -> fazerBackupManual(sala) },
            onSairClick        = { sala -> sairDaSala(sala) },
            onPautaClick       = { sala -> onPautaClick(sala) }
        )
        rvSalas2.layoutManager = LinearLayoutManager(context)
        rvSalas2.adapter       = salaAdapter2
    }

    // -----------------------------------------------------------------------------------------
    // Carregamento
    // -----------------------------------------------------------------------------------------

    fun carregarMinhasSalas() {
        val uid = auth.currentUser?.uid ?: return
        carregarSalasJob?.cancel()
        carregarSalasJob = lifecycleScope.launch {
            buscarSalasFirestore(uid)
        }
    }

    fun cancelarCarregamento() {
        carregarSalasJob?.cancel()
    }

    private suspend fun buscarSalasFirestore(uid: String) {
        mostrarLoadingSalas(true)
        var ultimoErro: Exception? = null

        repeat(MAX_RETRIES) { tentativa ->
            try {
                val refsSnapshot = firestore
                    .collection("users").document(uid)
                    .collection("minhasSalas")
                    .get().await()

                val refs = refsSnapshot.documents.mapNotNull { doc ->
                    runCatching {
                        SalaRef(
                            salaId          = doc.id,
                            nome            = doc.getString("nome") ?: "",
                            classe          = doc.getString("classe") ?: "",
                            codigo          = doc.getString("codigo") ?: "",
                            cor             = doc.getString("cor") ?: "",
                            tipo            = doc.getString("tipo") ?: "membro",
                            tambemEMembro   = doc.getBoolean("tambemEMembro") ?: false,
                            ultimaAtividade = doc.getTimestamp("ultimaAtividade") ?: Timestamp.now(),
                            estaNaSala      = doc.getBoolean("estaNaSala") ?: true
                        )
                    }.getOrNull()
                }

                tiposPorSala    = refs.associate { it.salaId to it.tipo }
                tambemMembroIds = refs.filter { it.tambemEMembro }.map { it.salaId }.toSet()

                val salas = coroutineScope {
                    refs.map { ref ->
                        async {
                            runCatching {
                                val doc = firestore
                                    .collection("salas")
                                    .document(ref.salaId)
                                    .get().await()

                                if (!doc.exists()) return@runCatching null
                                val ativa = doc.getBoolean("ativa") ?: true
                                if (!ativa) return@runCatching null

                                Sala(
                                    id              = doc.id,
                                    codigo          = doc.getString("codigo") ?: ref.codigo,
                                    nome            = doc.getString("nome") ?: ref.nome,
                                    classe          = doc.getString("classe") ?: ref.classe,
                                    descricao       = doc.getString("descricao") ?: "",
                                    criadorId       = doc.getString("criadorId") ?: "",
                                    criadorNome     = doc.getString("criadorNome") ?: "",
                                    criadorFoto     = doc.getString("criadorFoto") ?: "",
                                    totalMembros    = (doc.getLong("totalMembros") ?: 0L).toInt(),
                                    categoria       = doc.getString("categoria") ?: "Geral",
                                    ultimaAtividade = doc.getTimestamp("ultimaAtividade") ?: Timestamp.now(),
                                    ativa           = true,
                                    cor             = doc.getString("cor") ?: ref.cor
                                )
                            }
                                .onFailure { Log.e(TAG, "Erro ao buscar sala ${ref.salaId}", it) }
                                .getOrNull()
                        }
                    }.map { it.await() }.filterNotNull()
                }

                withContext(Dispatchers.Main) {
                    if (!isAdded()) return@withContext
                    mostrarSalasNaUI(salas)
                    mostrarLoadingSalas(false)
                }
                return

            } catch (e: CancellationException) {
                withContext(Dispatchers.Main) { mostrarLoadingSalas(false) }
                return
            } catch (e: Exception) {
                ultimoErro = e
                Log.w(TAG, "Tentativa ${tentativa + 1}/$MAX_RETRIES falhou: ${e.message}")
                if (tentativa < MAX_RETRIES - 1) delay(1000L * (1 shl tentativa))
            }
        }

        Log.e(TAG, "Todas as tentativas falharam", ultimoErro)
        withContext(Dispatchers.Main) {
            if (!isAdded()) return@withContext
            mostrarLoadingSalas(false)
            mostrarSalasNaUI(emptyList())
            com.google.android.material.snackbar.Snackbar.make(
                backgroundContainer,
                "Sem conexão. Verifique a internet e tente novamente.",
                com.google.android.material.snackbar.Snackbar.LENGTH_LONG
            ).setAction("Tentar novamente") { carregarMinhasSalas() }.show()
        }
    }

    private fun mostrarSalasNaUI(salas: List<Sala>) {
        val minhas = salas.filter { tiposPorSala[it.id] == "criador" || tiposPorSala[it.id] == "admin" }
        val membro = salas.filter { tiposPorSala[it.id] == "membro"  || tambemMembroIds.contains(it.id) }

        salasList.clear(); salasList.addAll(membro)
        if (::salaAdapter.isInitialized) salaAdapter.notifyDataSetChanged()
        view.findViewById<View>(R.id.sectionSalas)?.visibility =
            if (membro.isEmpty()) View.GONE else View.VISIBLE

        salasMinhas.clear(); salasMinhas.addAll(minhas)
        if (::salaAdapter2.isInitialized) salaAdapter2.notifyDataSetChanged()
        view.findViewById<View>(R.id.sectionSalas2)?.visibility =
            if (minhas.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun mostrarLoadingSalas(show: Boolean) {
        val progress = view.findViewById<ProgressBar>(R.id.progressSalas)
        if (progress != null) {
            progress.isVisible = show
        } else if (show) {
            com.google.android.material.snackbar.Snackbar
                .make(backgroundContainer, "A carregar salas...", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT)
                .show()
        }
    }

    // -----------------------------------------------------------------------------------------
    // Criar / Entrar
    // -----------------------------------------------------------------------------------------

    fun mostrarDialogoCriarSala() {
        val dialogView  = LayoutInflater.from(context).inflate(R.layout.dialog_criar_sala, null)
        val etNome      = dialogView.findViewById<EditText>(R.id.etNomeSala)
        val etClasse    = dialogView.findViewById<EditText>(R.id.etClasseSala)
        val etDescricao = dialogView.findViewById<EditText>(R.id.etDescricaoSala)
        val btnCriar    = dialogView.findViewById<Button>(R.id.btnCriar)
        val btnCancelar = dialogView.findViewById<TextView>(R.id.btnCancelar)

        val dialog = AlertDialog.Builder(context).setView(dialogView).setCancelable(true).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        btnCancelar.setOnClickListener { dialog.dismiss() }

        btnCriar.setOnClickListener {
            val nome      = etNome.text.toString().trim()
            val classe    = etClasse.text.toString().trim()
            val descricao = etDescricao.text.toString().trim()

            if (nome.isEmpty())   { Toast.makeText(context, context.getString(R.string.digite_um_nome_para_a_sala), Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            if (classe.isEmpty()) { Toast.makeText(context, context.getString(R.string.digite_a_classe_ex_7_classe), Toast.LENGTH_SHORT).show(); return@setOnClickListener }

            btnCriar.isEnabled = false
            btnCriar.text = "Criando..."

            lifecycleScope.launch {
                val result = salaManager.criarSala(nome = nome, classe = classe, descricao = descricao)
                result.onSuccess { sala ->
                    if (!isAdded()) return@onSuccess
                    Toast.makeText(context, "Sala criada! Código: ${sala.codigo}", Toast.LENGTH_LONG).show()
                    mostrarCodigoSala(sala)
                    dialog.dismiss()
                    carregarMinhasSalas()
                }
                result.onFailure { erro ->
                    if (!isAdded()) return@onFailure
                    Toast.makeText(context, "Erro: ${erro.message}", Toast.LENGTH_LONG).show()
                    btnCriar.isEnabled = true; btnCriar.text = "Criar Sala"
                }
            }
        }
        dialog.show()
    }

    fun mostrarDialogoEntrarSala() {
        val dialogView  = LayoutInflater.from(context).inflate(R.layout.dialog_entrar_sala, null)
        val etCodigo    = dialogView.findViewById<EditText>(R.id.etCodigoSala)
        val btnEntrar   = dialogView.findViewById<Button>(R.id.btnEntrar)
        val btnCancelar = dialogView.findViewById<TextView>(R.id.btnCancelar)

        val dialog = AlertDialog.Builder(context).setView(dialogView).setCancelable(true).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        btnCancelar.setOnClickListener { dialog.dismiss() }

        btnEntrar.setOnClickListener {
            val codigo = etCodigo.text.toString().trim().uppercase()
            if (codigo.isEmpty()) { Toast.makeText(context, "Digite o código", Toast.LENGTH_SHORT).show(); return@setOnClickListener }

            btnEntrar.isEnabled = false; btnEntrar.text = "Entrando..."

            lifecycleScope.launch {
                val result = salaManager.entrarNaSala(codigo)
                result.onSuccess { sala ->
                    if (!isAdded()) return@onSuccess
                    Toast.makeText(context, "Bem-vindo à sala ${sala.nome}!", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    carregarMinhasSalas()
                }
                result.onFailure { erro ->
                    if (!isAdded()) return@onFailure
                    Toast.makeText(context, "Erro: ${erro.message}", Toast.LENGTH_LONG).show()
                    btnEntrar.isEnabled = true; btnEntrar.text = "Entrar"
                }
            }
        }
        dialog.show()
    }

    // -----------------------------------------------------------------------------------------
    // Opções — Membro (rvSalas)
    // -----------------------------------------------------------------------------------------

    private fun mostrarOpcoesSalaMembro(sala: Sala) {
        val opcoes = arrayOf("Ver Código", "Informações", "Sair da Sala")

        AlertDialog.Builder(context)
            .setTitle("${sala.nome} - ${sala.classe}")
            .setItems(opcoes) { _, i ->
                when (i) {
                    0 -> mostrarCodigo(sala)
                    1 -> mostrarInfoSala(sala)
                    2 -> sairDaSala(sala)
                }
            }
            .show()
    }

    // -----------------------------------------------------------------------------------------
    // Opções — Criador / Admin (rvSalas2)
    // -----------------------------------------------------------------------------------------

    private fun mostrarOpcoesSalaCriador(sala: Sala) {
        val opcoes = arrayOf("Ver Código", "Informações", "Editar Sala", "Deletar Sala")

        AlertDialog.Builder(context)
            .setTitle("${sala.nome} - ${sala.classe}")
            .setItems(opcoes) { _, i ->
                when (i) {
                    0 -> mostrarCodigo(sala)
                    1 -> mostrarInfoSala(sala)
                    2 -> editarSala(sala)
                    3 -> deletarSala(sala)
                }
            }
            .show()
    }

    // -----------------------------------------------------------------------------------------
    // Diálogos de informação
    // -----------------------------------------------------------------------------------------

    private fun mostrarCodigo(sala: Sala) {
        AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.codigo_da_sala))
            .setMessage("${sala.nome}\nClasse: ${sala.classe}\n\nCódigo:\n${sala.codigo}")
            .setPositiveButton("Copiar") { _, _ -> copiarParaClipboard(sala.codigo) }
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun mostrarInfoSala(sala: Sala) {
        AlertDialog.Builder(context)
            .setTitle(sala.nome)
            .setMessage(
                "Criador: ${sala.criadorNome}\n\n" +
                        "Descrição: ${sala.descricao.ifBlank { "Sem descrição" }}\n\n" +
                        "Código: ${sala.codigo}\nMembros: ${sala.totalMembros}"
            )
            .setPositiveButton("Copiar Código") { _, _ -> copiarParaClipboard(sala.codigo) }
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun mostrarCodigoSala(sala: Sala) {
        AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.sala_criada))
            .setMessage(
                "Nome: ${sala.nome}\nClasse: ${sala.classe}\n\n" +
                        "Código de Acesso:\n${sala.codigo}\n\n" +
                        "Compartilhe este código com outros professores!"
            )
            .setPositiveButton(context.getString(R.string.copiar_codigo)) { _, _ -> copiarParaClipboard(sala.codigo) }
            .setNegativeButton("OK", null)
            .show()
    }

    // -----------------------------------------------------------------------------------------
    // Editar / Deletar / Sair
    // -----------------------------------------------------------------------------------------

    private fun editarSala(sala: Sala) {
        val dialogView  = LayoutInflater.from(context).inflate(R.layout.dialog_criar_sala, null)
        val etNome      = dialogView.findViewById<EditText>(R.id.etNomeSala).also      { it.setText(sala.nome) }
        val etClasse    = dialogView.findViewById<EditText>(R.id.etClasseSala).also    { it.setText(sala.classe) }
        val etDescricao = dialogView.findViewById<EditText>(R.id.etDescricaoSala).also { it.setText(sala.descricao) }
        val btnCriar    = dialogView.findViewById<Button>(R.id.btnCriar).also          { it.text = "Salvar" }
        val btnCancelar = dialogView.findViewById<TextView>(R.id.btnCancelar)

        val dialog = AlertDialog.Builder(context).setView(dialogView).setCancelable(true).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        btnCancelar.setOnClickListener { dialog.dismiss() }

        btnCriar.setOnClickListener {
            val nome      = etNome.text.toString().trim()
            val classe    = etClasse.text.toString().trim()
            val descricao = etDescricao.text.toString().trim()

            if (nome.isEmpty())   { Toast.makeText(context, context.getString(R.string.digite_um_nome_para_a_sala), Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            if (classe.isEmpty()) { Toast.makeText(context, context.getString(R.string.digite_a_classe), Toast.LENGTH_SHORT).show(); return@setOnClickListener }

            btnCriar.isEnabled = false; btnCriar.text = "Salvando..."

            lifecycleScope.launch {
                val result = salaManager.editarSala(sala.id, nome, classe, descricao)
                result.onSuccess {
                    if (!isAdded()) return@onSuccess
                    Toast.makeText(context, context.getString(R.string.sala_atualizada), Toast.LENGTH_SHORT).show()
                    dialog.dismiss(); carregarMinhasSalas()
                }
                result.onFailure { erro ->
                    if (!isAdded()) return@onFailure
                    Toast.makeText(context, "Erro: ${erro.message}", Toast.LENGTH_SHORT).show()
                    btnCriar.isEnabled = true; btnCriar.text = "Salvar"
                }
            }
        }
        dialog.show()
    }

    private fun deletarSala(sala: Sala) {
        AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.deletar_sala))
            .setMessage("Esta ação não pode ser desfeita!\n\nDeseja deletar '${sala.nome} - ${sala.classe}'?")
            .setPositiveButton("Deletar") { _, _ ->
                lifecycleScope.launch {
                    val result = salaManager.deletarSala(sala.id)
                    result.onSuccess {
                        if (!isAdded()) return@onSuccess
                        Toast.makeText(context, context.getString(R.string.sala_deletada), Toast.LENGTH_SHORT).show()
                        carregarMinhasSalas()
                    }
                    result.onFailure { erro ->
                        if (!isAdded()) return@onFailure
                        Toast.makeText(context, "Erro: ${erro.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun sairDaSala(sala: Sala) {
        AlertDialog.Builder(context)
            .setTitle("Sair da Sala")
            .setMessage("Deseja realmente sair de '${sala.nome}'?")
            .setPositiveButton("Sair") { _, _ ->
                lifecycleScope.launch {
                    val result = salaManager.sairDaSala(sala.id)
                    result.onSuccess {
                        if (!isAdded()) return@onSuccess
                        Toast.makeText(context, "Você saiu da sala com sucesso", Toast.LENGTH_SHORT).show()
                        carregarMinhasSalas()
                    }
                    result.onFailure { erro ->
                        Log.e(TAG, "Erro ao sair da sala", erro)
                        if (!isAdded()) return@onFailure
                        Toast.makeText(context, "Erro ao sair: ${erro.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // -----------------------------------------------------------------------------------------
    // Backup
    // -----------------------------------------------------------------------------------------

    fun fazerBackupManual(sala: Sala) {
        backupManager.fazerBackupSala(
            salaId    = sala.id,
            salaNome  = sala.nome,
            onSucesso = { _, _ ->
                if (!isAdded()) return@fazerBackupSala
                Toast.makeText(context, context.getString(R.string.backup_concluido_3), Toast.LENGTH_SHORT).show()
            },
            onErro = { erro ->
                if (!isAdded()) return@fazerBackupSala
                Toast.makeText(context, "Erro: $erro", Toast.LENGTH_LONG).show()
            }
        )
    }

    // -----------------------------------------------------------------------------------------
    // Navegação
    // -----------------------------------------------------------------------------------------

    private fun abrirMembrosActivity(sala: Sala) {
        context.startActivity(
            Intent(context, MembrosActivity::class.java)
                .putExtra("SALA_ID", sala.id)
                .putExtra("SALA_NOME", sala.nome)
                .putExtra("SALA_CLASSE", sala.classe)
        )
    }

    private fun abrirAlunoActivity(sala: Sala) {
        context.startActivity(
            Intent(context, AlunoActivity::class.java)
                .putExtra("SALA_ID", sala.id)
                .putExtra("SALA_NOME", sala.nome)
                .putExtra("SALA_CLASSE", sala.classe)
        )
    }

    private fun abrirDisciplinasActivity(sala: Sala) {
        context.startActivity(
            Intent(context, DisciplinaActivity::class.java)
                .putExtra("SALA_ID", sala.id)
                .putExtra("SALA_NOME", sala.nome)
                .putExtra("PROFESSOR_MODE", true)
        )
    }

    private fun abrirDisciplinaProf(sala: Sala) {
        context.startActivity(
            Intent(context, DisciplinaProf::class.java)
                .putExtra("SALA_ID", sala.id)
                .putExtra("SALA_NOME", sala.nome)
                .putExtra("PROFESSOR_MODE", true)
        )
    }

    // -----------------------------------------------------------------------------------------
    // Clipboard
    // -----------------------------------------------------------------------------------------

    private fun copiarParaClipboard(texto: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Código da Sala", texto))
        Toast.makeText(context, context.getString(R.string.codigo_copiado_3), Toast.LENGTH_SHORT).show()
    }
}
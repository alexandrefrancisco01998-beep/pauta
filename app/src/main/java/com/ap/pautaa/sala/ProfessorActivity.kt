package com.ap.pautaa.sala

import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContentProviderCompat.requireContext
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.squareup.picasso.Picasso
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class ProfessorActivity : BaseActivity() {

    // ========== VIEWS ==========
    private lateinit var rvSalas: RecyclerView
    private var salaSeleccionada: Sala? = null
    private lateinit var fabEntrarCodigo: FloatingActionButton
    private lateinit var btnVoltar: ImageView
    private lateinit var ivProfilePhoto: ShapeableImageView
    private lateinit var tvUserName: TextView

    // ========== ADAPTER & DATA ==========
    private lateinit var salaAdapter: SalaAdapter
    private val salasList = mutableListOf<Sala>()

    // ========== FIREBASE ==========
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // ========== CONTROLE DE ESTADO ==========
    private var isLoading = false

    companion object {
        private const val TAG = "ProfessorActivity"
    }

    private val pautaLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->

        uri?.let { pdfUri ->

//         '   salaSeleccionada?.let { sala ->
//
//                SalaPdfGenerator(
//                    requireContext(),
//                    lifecycleScope,
//                    sala
//                ).gerar(pdfUri)
//
//            }'
        }
    }

    // ========================================
    // LIFECYCLE
    // ========================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configurarStatusBar()
        setContentView(R.layout.professor)

        initViews()
        setupRecyclerView()
        setupFab()
        carregarDadosUsuario()
        carregarMinhasSalas()
    }

    override fun onResume() {
        super.onResume()
        carregarMinhasSalas()
    }

    // ========================================
    // CONFIGURAÇÃO INICIAL
    // ========================================

    private fun configurarStatusBar() {
        window.apply {
            statusBarColor = Color.TRANSPARENT
            decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    )

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                decorView.systemUiVisibility = decorView.systemUiVisibility and
                        View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            }
        }
    }

    private fun initViews() {
        rvSalas = findViewById(R.id.rvSalas)
        fabEntrarCodigo = findViewById(R.id.fabEntrarCodigo)
        btnVoltar = findViewById(R.id.btnVoltar)
        ivProfilePhoto = findViewById(R.id.ivProfilePhoto)
        tvUserName = findViewById(R.id.tvUserName)

        btnVoltar.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
    }


    private fun setupRecyclerView() {
        val uid = auth.currentUser?.uid ?: ""
        salaAdapter = SalaAdapter(
            salas = salasList,
            onSalaLongClick = { sala -> mostrarOpcoes(sala) },
            onMembrosClick = { sala -> abrirMembrosActivity(sala) },
            onAlunosClick = { sala -> abrirAlunoActivity(sala) },
            onDisciplinasClick = { sala -> abrirDisciplinasActivity(sala) },
            currentUid         = uid,
            onSairClick = { sala ->
                sairDaSala(sala)
            },
            onPautaClick = { sala ->
                salaSeleccionada = sala
                val nome = "Pauta_${sala.nome.replace(" ", "")}_${System.currentTimeMillis()}.pdf"
                pautaLauncher.launch(nome)
            }
        )

        rvSalas.apply {
            layoutManager = LinearLayoutManager(this@ProfessorActivity)
            adapter = salaAdapter
        }
    }

    private fun setupFab() {
        fabEntrarCodigo.setOnClickListener {
            mostrarDialogoEntrarCodigo()
        }
    }

    // ========================================
    // CARREGAMENTO DE DADOS DO USUÁRIO
    // ========================================

    private fun carregarDadosUsuario() {
        val uid = auth.currentUser?.uid ?: return

        lifecycleScope.launch {
            try {
                val userDoc = firestore.collection("users")
                    .document(uid)
                    .get()
                    .await()

                val userName = userDoc.getString("nome")
                    ?: userDoc.getString("name")
                    ?: auth.currentUser?.displayName
                    ?: "Professor"

                val photoUrl = userDoc.getString("photoUrl")
                    ?: userDoc.getString("photo")
                    ?: auth.currentUser?.photoUrl?.toString()

                tvUserName.text = userName

                if (!photoUrl.isNullOrEmpty()) {
                    Picasso.get()
                        .load(photoUrl)
                        .placeholder(R.drawable.ic_person)
                        .error(R.drawable.ic_person)
                        .fit()
                        .centerCrop()
                        .into(ivProfilePhoto)
                } else {
                    ivProfilePhoto.setImageResource(R.drawable.ic_person)
                }

                // Usa email do FirebaseAuth directamente — sem lookup adicional
                val email = auth.currentUser?.email ?: ""
                applyProBorderWithCache(uid, email)

                Log.d(TAG, "Dados do usuario carregados: $userName")

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao carregar dados do usuario", e)
                tvUserName.text = auth.currentUser?.displayName ?: "Professor"
                ivProfilePhoto.setImageResource(R.drawable.ic_person)
                ivProfilePhoto.strokeColor = ColorStateList.valueOf(Color.parseColor("#808080"))
            }
        }
    }

    private fun applyProBorderWithCache(userId: String, email: String) {
        val prefs = getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)
        val cacheDuration = 15 * 60 * 1000L

        // 1. SharedPreferences
        val savedColor = prefs.getInt("${userId}_color", -1)
        val savedTimestamp = prefs.getLong("${userId}_timestamp", 0)

        if (savedColor != -1 && !isCacheExpired(savedTimestamp, cacheDuration)) {
            ivProfilePhoto.strokeColor = ColorStateList.valueOf(savedColor)
            Log.d(TAG, "Borda carregada do cache")
            return
        }

        // 2. Rede — verifica PRO via pagantes_professores
        ProStatusChecker.isPro(email) { isPro ->
            val borderColor = if (isPro) {
                Color.parseColor("#A855F7")
            } else {
                Color.parseColor("#808080")
            }

            prefs.edit()
                .putInt("${userId}_color", borderColor)
                .putLong("${userId}_timestamp", System.currentTimeMillis())
                .apply()

            ivProfilePhoto.strokeColor = ColorStateList.valueOf(borderColor)

            Log.d(TAG, "Borda aplicada: ${if (isPro) "PRO (Roxo)" else "Padrao (Cinza)"}")
        }
    }

    private fun isCacheExpired(timestamp: Long, duration: Long): Boolean {
        return System.currentTimeMillis() - timestamp > duration
    }

    // ========================================
    // CARREGAMENTO DE SALAS
    // ========================================

    private fun carregarMinhasSalas() {
        val uid = auth.currentUser?.uid ?: return

        if (isLoading) {
            Log.d(TAG, "Ja esta carregando, aguarde...")
            return
        }

        isLoading = true

        lifecycleScope.launch {
            try {
                Log.d(TAG, "Buscando todas as salas do usuario: $uid")

                salasList.clear()
                salaAdapter.notifyDataSetChanged()

                val snapshot = firestore.collection("salas")
                    .get()
                    .await()

                val salasUnicas = LinkedHashSet<String>()
                val salasTemp = mutableListOf<Sala>()

                for (doc in snapshot.documents) {
                    if (salasUnicas.contains(doc.id)) {
                        Log.w(TAG, "Sala duplicada ignorada: ${doc.id}")
                        continue
                    }

                    val membrosRaw = doc.get("membros") as? Map<*, *>
                    if (membrosRaw == null || !membrosRaw.containsKey(uid)) {
                        continue
                    }

                    salasUnicas.add(doc.id)

                    val criadorId = doc.getString("criadorId") ?: ""
                    val criadorDoc = firestore.collection("users")
                        .document(criadorId)
                        .get()
                        .await()

                    val criadorNome = criadorDoc.getString("nome")
                        ?: criadorDoc.getString("name")
                        ?: "Desconhecido"

                    val criadorFoto = criadorDoc.getString("photoUrl")
                        ?: criadorDoc.getString("photo")
                        ?: ""

                    // Email do criador para verificação PRO no SalaAdapter
                    val criadorEmail = criadorDoc.getString("email") ?: ""

                    val membrosMap = membrosRaw.entries.associate { entry ->
                        val memberId = entry.key.toString()
                        val data = entry.value as? Map<*, *> ?: emptyMap<String, Any>()

                        memberId to MembroSala(
                            userId = memberId,
                            nome = data["nome"] as? String ?: "",
                            foto = data["foto"] as? String ?: "",
                            tipo = data["tipo"] as? String ?: "membro",
                            dataEntrada = data["dataEntrada"] as? Timestamp ?: Timestamp.now()
                        )
                    }

                    salasTemp.add(
                        Sala(
                            id = doc.id,
                            codigo = doc.getString("codigo") ?: "",
                            nome = doc.getString("nome") ?: "",
                            descricao = doc.getString("descricao") ?: "",
                            criadorId = criadorId,
                            criadorNome = criadorNome,
                            criadorFoto = criadorFoto,
                            criadorEmail = criadorEmail,
                            membros = membrosMap,
                            totalMembros = doc.getLong("totalMembros")?.toInt()
                                ?: membrosMap.size,
                            categoria = doc.getString("categoria") ?: "Geral",
                            privacidade = doc.getString("privacidade") ?: "publica",
                            dataCriacao = doc.getTimestamp("dataCriacao")
                                ?: Timestamp.now(),
                            ultimaAtividade = doc.getTimestamp("ultimaAtividade")
                                ?: Timestamp.now(),
                            cor = doc.getString("cor") ?: "bottom_nav_glow",
                            ativa = doc.getBoolean("ativa") ?: true
                        )
                    )
                }

                salasTemp.sortByDescending { it.ultimaAtividade.toDate().time }

                salasList.clear()
                salasList.addAll(salasTemp)

                Log.d(TAG, "${salasList.size} salas unicas carregadas")
                salaAdapter.notifyDataSetChanged()

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao carregar salas", e)
                toast("Erro ao carregar salas")
            } finally {
                isLoading = false
            }
        }
    }

    // ========================================
    // DIÁLOGO ENTRAR EM SALA POR CÓDIGO
    // ========================================

    private fun mostrarDialogoEntrarCodigo() {
        val dialogView = LayoutInflater.from(this)
            .inflate(R.layout.dialog_entrar_sala, null)

        val etCodigo = dialogView.findViewById<EditText>(R.id.etCodigoSala)
        val btnEntrar = dialogView.findViewById<Button>(R.id.btnEntrar)
        val btnCancelar = dialogView.findViewById<TextView>(R.id.btnCancelar)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        btnCancelar.setOnClickListener { dialog.dismiss() }

        btnEntrar.setOnClickListener {
            val codigo = etCodigo.text.toString().trim().uppercase()

            if (codigo.isEmpty()) {
                toast("Digite o codigo")
                return@setOnClickListener
            }

            btnEntrar.isEnabled = false
            btnEntrar.text = "Entrando..."

            lifecycleScope.launch {
                try {
                    val uid = auth.currentUser?.uid ?: run {
                        toast("Usuario nao autenticado")
                        resetBotao(btnEntrar)
                        return@launch
                    }

                    val query = firestore.collection("salas")
                        .whereEqualTo("codigo", codigo)
                        .whereEqualTo("ativa", true)
                        .limit(1)
                        .get()
                        .await()

                    if (query.isEmpty) {
                        toast("Codigo invalido")
                        resetBotao(btnEntrar)
                        return@launch
                    }

                    val doc = query.documents.first()
                    val membros = doc.get("membros") as? Map<String, Any> ?: emptyMap()

                    if (membros.containsKey(uid)) {
                        toast("Voce ja esta nesta sala")
                        dialog.dismiss()
                        carregarMinhasSalas()
                        return@launch
                    }

                    val userDoc = firestore.collection("users")
                        .document(uid)
                        .get()
                        .await()

                    val userName = userDoc.getString("nome")
                        ?: userDoc.getString("name")
                        ?: auth.currentUser?.displayName
                        ?: "Professor"

                    val userPhoto = userDoc.getString("photoUrl")
                        ?: userDoc.getString("photo")
                        ?: ""

                    val membro = mapOf(
                        "userId" to uid,
                        "nome" to userName,
                        "foto" to userPhoto,
                        "tipo" to "membro",
                        "dataEntrada" to Timestamp.now()
                    )

                    doc.reference.update(
                        mapOf(
                            "membros.$uid" to membro,
                            "totalMembros" to FieldValue.increment(1),
                            "ultimaAtividade" to Timestamp.now()
                        )
                    ).await()

                    toast("Bem-vindo a sala!")
                    dialog.dismiss()
                    carregarMinhasSalas()

                } catch (e: Exception) {
                    Log.e(TAG, "Erro ao entrar na sala", e)
                    toast("Erro: ${e.message}")
                    resetBotao(btnEntrar)
                }
            }
        }

        dialog.show()
    }

    // ========================================
    // NAVEGAÇÃO
    // ========================================

    private fun abrirMembrosActivity(sala: Sala) {
        Log.d(TAG, "Abrindo MembrosActivity para sala: ${sala.nome}")
        startActivity(
            Intent(this, MembrosActivity::class.java)
                .putExtra("SALA_ID", sala.id)
                .putExtra("SALA_NOME", sala.nome)
        )
    }

    private fun abrirAlunoActivity(sala: Sala) {
        Log.d(TAG, "Abrindo AlunoActivity para sala: ${sala.nome}")
        startActivity(
            Intent(this, AlunoActivity::class.java)
                .putExtra("SALA_ID", sala.id)
                .putExtra("SALA_NOME", sala.nome)
        )
    }

    private fun abrirDisciplinasActivity(sala: Sala) {
        Log.d(TAG, "Abrindo DisciplinaProf para sala: ${sala.nome}")
        startActivity(
            Intent(this, DisciplinaProf::class.java)
                .putExtra("SALA_ID", sala.id)
                .putExtra("SALA_NOME", sala.nome)
                .putExtra("PROFESSOR_MODE", true)
        )
    }

    // ========================================
    // OPÇÕES DA SALA
    // ========================================

    private fun mostrarOpcoes(sala: Sala) {
        val opcoes = arrayOf("Informacoes", "Sair da Sala")

        AlertDialog.Builder(this)
            .setTitle(sala.nome)
            .setItems(opcoes) { _, i ->
                when (i) {
                    0 -> mostrarInfo(sala)
                    1 -> sairDaSala(sala)
                }
            }
            .show()
    }

    private fun mostrarInfo(sala: Sala) {
        AlertDialog.Builder(this)
            .setTitle(sala.nome)
            .setMessage(
                "Criador: ${sala.criadorNome}\n\n" +
                        "Descricao: ${sala.descricao.ifBlank { "Sem descricao" }}\n\n" +
                        "Codigo: ${sala.codigo}\n" +
                        "Membros: ${sala.totalMembros}"
            )
            .setPositiveButton(getString(R.string.copiar_codigo_2)) { _, _ ->
                copiarCodigo(sala.codigo)
            }
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun sairDaSala(sala: Sala) {
        val uid = auth.currentUser?.uid ?: return

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.sair_da_sala))
            .setMessage("Deseja realmente sair de '${sala.nome}'?")
            .setPositiveButton("Sair") { _, _ ->
                lifecycleScope.launch {
                    try {
                        firestore.collection("salas")
                            .document(sala.id)
                            .update(
                                mapOf(
                                    "membros.$uid" to FieldValue.delete(),
                                    "totalMembros" to FieldValue.increment(-1),
                                    "ultimaAtividade" to Timestamp.now()
                                )
                            )
                            .await()

                        toast("Voce saiu da sala")
                        carregarMinhasSalas()

                    } catch (e: Exception) {
                        Log.e(TAG, "Erro ao sair da sala", e)
                        toast("Erro ao sair: ${e.message}")
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ========================================
    // UTILITÁRIOS
    // ========================================

    private fun copiarCodigo(codigo: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val clip = android.content.ClipData.newPlainText("Codigo da Sala", codigo)
        clipboard.setPrimaryClip(clip)
        toast("Codigo copiado!")
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun resetBotao(btn: Button) {
        btn.isEnabled = true
        btn.text = "Entrar"
    }
}
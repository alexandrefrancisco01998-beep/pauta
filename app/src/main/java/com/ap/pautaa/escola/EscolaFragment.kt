package com.ap.pautaa.escola

import com.ap.pautaa.configuracoes.BaseFragment
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.escola.credenciacis.ListaCredenciaisFragment
import com.ap.pautaa.escola.escola.Escola
import com.ap.pautaa.escola.escola.EscolaManager
import com.ap.pautaa.repositorio.AmigoActivity
import com.ap.pautaa.repositorio.PerfilActivity
import com.ap.pautaa.sala.DisciplinaActivity
import com.ap.pautaa.sala.ProfessorActivity
import com.ap.pautaa.sala.Sala
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.functions.FirebaseFunctions
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.facebook.shimmer.ShimmerFrameLayout
import com.squareup.picasso.Picasso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * EscolaFragment — dados carregados exclusivamente via Firebase Functions.
 *
 * Otimizações:
 * - Busca secreta em background sem bloquear UI
 * - Cache persistente de 24 horas
 * - Busca única por sessão (com intervalo mínimo de 5 minutos)
 * - Sincronização silenciosa
 */
class EscolaFragment : BaseFragment(),
    CriarEscolaBottomSheet.OnEscolaCriadaListener {

    // ==================== UTILIDADES ====================

    private val mainHandler = Handler(Looper.getMainLooper())
    private val isFirstLoad = AtomicBoolean(true)
    private val isSyncing = AtomicBoolean(false)
    private var listenerConfigurado = false // FIX: evitar múltiplos listeners

    // ==================== CACHE ====================

    private lateinit var cachePrefs: SharedPreferences
    private val gson = Gson()
    private val cacheExpirationTime: Long = TimeUnit.HOURS.toMillis(24) // 24 horas de cache
    private val syncIntervalMs: Long = TimeUnit.MINUTES.toMillis(5)    // FIX: 5 minutos

    // ==================== MANAGERS ====================

    private lateinit var escolaManager: EscolaManager

    // ==================== VIEWS ====================

    private lateinit var rootLayout: ViewGroup
    private lateinit var rvStories: RecyclerView
    private lateinit var rvTurmas: RecyclerView
    private lateinit var btnNotification: ImageView
    private lateinit var btnAdicionarProfessor: MaterialButton
    private lateinit var tvNomeEscola: TextView
    private lateinit var etComment: ImageView
    private lateinit var ivUserAvatar: ShapeableImageView
    private lateinit var layoutSemEscola: View
    private lateinit var tabLayout: TabLayout
    private lateinit var fabCriarTurma: ExtendedFloatingActionButton
    private lateinit var progressBar: ProgressBar
    private lateinit var shimmerStories: ShimmerFrameLayout
    private lateinit var shimmerTurmas: ShimmerFrameLayout

    // ==================== DADOS DO USUÁRIO ====================

    private var userName: String = ""
    private var userPhotoUrl: String = ""
    private var userId: String = ""

    // ==================== DADOS DA ESCOLA ====================

    private val professoresList = mutableListOf<ProfessorStory>()
    private val turmasListCompleta = mutableListOf<Sala>()
    private val turmasListFiltrada = mutableListOf<Sala>()
    private var escolaAtual: Escola? = null
    private var classeAtualSelecionada: Int? = null

    // ==================== PAPÉIS ====================

    private var isPedagogico: Boolean = false
    private var isCoordenador: Boolean = false
    private var isProfessor: Boolean = false

    // ==================== ADAPTERS ====================

    private lateinit var storiesAdapter: StoriesAdapter
    private lateinit var turmasAdapter: TurmasAdapter

    // ==================== FIREBASE ====================

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val functions = FirebaseFunctions.getInstance()

    private var escolaListener: ListenerRegistration? = null

    // ==================== LAUNCHER ====================

    private val seletorProfessoresLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                iniciarBuscaSecreta()
            }
        }

    // ==================== LIFECYCLE ====================

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.activity_escola, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        inicializarCache()
        inicializarManagers()
        inicializarViews(view)
        configurarRecyclerViews()
        configurarListeners()
        configurarTabs()

        carregarDadosUsuario()

        // Busca única em background (apenas na criação)
        if (isFirstLoad.compareAndSet(true, false)) {
            iniciarBuscaSecreta(force = false)
        } else {
            carregarDadosDoCacheSilencioso()
        }
    }

    override fun onResume() {
        super.onResume()
        // FIX: Ao retornar para o fragment, verifica se o cache está fresco.
        // Se não estiver, sincroniza silenciosamente.
        if (userId.isNotEmpty() && !isCacheFresh()) {
            iniciarBuscaSecreta(force = false)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        escolaListener?.remove()
        escolaListener = null
        listenerConfigurado = false
    }

    // ==================== CALLBACK BOTTOMSHEET ====================

    override fun onEscolaCriada(escola: Escola) {
        isPedagogico = true
        limparCache()
        iniciarBuscaSecreta(force = true)
    }

    // ==================== CONFIGURAÇÃO INICIAL ====================

    private fun inicializarCache() {
        cachePrefs = requireContext().getSharedPreferences("escola_cache_secreto", Context.MODE_PRIVATE)
    }

    private fun inicializarManagers() {
        escolaManager = EscolaManager(requireContext())
    }

    private fun inicializarViews(view: View) {
        rootLayout              = view.findViewById(R.id.rootLayout)
        rvStories               = view.findViewById(R.id.rvStories)
        rvTurmas                = view.findViewById(R.id.rvTurmas)
        btnNotification         = view.findViewById(R.id.btnNotification)
        btnAdicionarProfessor   = view.findViewById(R.id.btnAdicionarProfessor)
        tvNomeEscola            = view.findViewById(R.id.tvNomeEscola)
        etComment               = view.findViewById(R.id.etComment)
        ivUserAvatar            = view.findViewById(R.id.ivUserAvatar)
        layoutSemEscola         = view.findViewById(R.id.layoutSemEscola)
        tabLayout               = view.findViewById(R.id.tabLayout)
        fabCriarTurma           = view.findViewById(R.id.fabCriarTurma)
        progressBar             = view.findViewById(R.id.progressBar)
        shimmerStories          = view.findViewById(R.id.shimmerStories)
        shimmerTurmas           = view.findViewById(R.id.shimmerTurmas)

        progressBar.isVisible = false
    }

    // ==================== BUSCA SECRETA OTIMIZADA ====================

    private fun iniciarBuscaSecreta(force: Boolean = false) {
        if (userId.isEmpty()) {
            mainHandler.postDelayed({ iniciarBuscaSecreta(force) }, 500)
            return
        }

        lifecycleScope.launch {
            // Carrega cache rapidamente (já oculta shimmer se houver dados)
            val temCache = carregarDadosDoCacheRapido()

            if (force || !isCacheFresh()) {
                if (!isSyncing.get()) {
                    isSyncing.set(true)
                    buscarDadosEmBackground()
                }
            }
        }
    }

    private fun isCacheFresh(): Boolean {
        val lastSync = cachePrefs.getLong("last_sync_$userId", 0)
        return System.currentTimeMillis() - lastSync < syncIntervalMs
    }

    private suspend fun carregarDadosDoCacheRapido(): Boolean {
        var hasData = false

        withContext(Dispatchers.Main) {
            try {
                // Carrega escola
                carregarEscolaDoCache()?.let { escola ->
                    escolaAtual = escola
                    tvNomeEscola.text = escola.nome
                    layoutSemEscola.isVisible = false
                    hasData = true
                }

                // Carrega turmas
                carregarTurmasDoCache()?.let { turmas ->
                    turmasListCompleta.clear()
                    turmasListCompleta.addAll(turmas)
                    atualizarTabsVisiveis()
                    filtrarTurmasPorClasse(null)
                    hasData = true
                }

                // Carrega professores
                carregarProfessoresDoCache()?.let { professores ->
                    professoresList.clear()
                    professoresList.addAll(professores)
                    storiesAdapter.notifyDataSetChanged()
                    hasData = true
                }

                // Carrega papéis
                carregarPapeisDoCache()?.let { papeis ->
                    isPedagogico = papeis.first
                    isCoordenador = papeis.second
                    isProfessor = papeis.third
                    atualizarVisibilidadeBotoes()
                }

                if (hasData) {
                    // FIX: Oculta shimmer imediatamente ao mostrar dados do cache
                    ocultarShimmers()
                    rvStories.isVisible = true
                    rvTurmas.isVisible = true
                } else {
                    mostrarSemEscola()
                }

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao carregar cache rápido", e)
            }
        }

        return hasData
    }

    private suspend fun buscarDadosEmBackground() {
        try {
            // 1. Buscar escola do usuário (silencioso)
            val escolaResultado = withContext(Dispatchers.IO) {
                runCatching {
                    functions
                        .getHttpsCallable("buscarEscolaDoUsuario")
                        .call(mapOf("userId" to userId))
                        .await()
                }
            }

            escolaResultado.onSuccess { result ->
                @Suppress("UNCHECKED_CAST")
                val data = result.getData() as? Map<String, Any>

                if (data != null) {
                    val escolaMap = data["escola"] as? Map<String, Any>

                    if (escolaMap != null) {
                        val escola = mapToEscola(escolaMap)
                        isPedagogico = data["isPedagogico"] as? Boolean ?: false

                        salvarEscolaNoCache(escola)
                        salvarPapeisNoCache(isPedagogico, isCoordenador, isProfessor)

                        withContext(Dispatchers.Main) {
                            if (isAdded) {
                                escolaAtual = escola
                                tvNomeEscola.text = escola.nome
                                layoutSemEscola.isVisible = false
                                atualizarVisibilidadeBotoes()
                                // Já tem dados do cache, mas atualiza nome se necessário
                            }
                        }

                        buscarDadosEscolaEmBackground(escola.id)
                        configurarListenerEscola(escola.id)

                    } else {
                        withContext(Dispatchers.Main) {
                            if (isAdded && layoutSemEscola.isVisible == false) {
                                mostrarSemEscola()
                            }
                        }
                    }
                }
            }

            escolaResultado.onFailure { e ->
                Log.w(TAG, "Erro ao buscar escola em background: ${e.message}")
            }

        } catch (e: Exception) {
            Log.e(TAG, "Erro na busca em background", e)
        } finally {
            isSyncing.set(false)
        }
    }

    private suspend fun buscarDadosEscolaEmBackground(escolaId: String) {
        try {
            val resultado = withContext(Dispatchers.IO) {
                runCatching {
                    functions
                        .getHttpsCallable("buscarDadosEscola")
                        .call(mapOf("escolaId" to escolaId, "userId" to userId))
                        .await()
                }
            }

            resultado.onSuccess { result ->
                @Suppress("UNCHECKED_CAST")
                val data = result.getData() as? Map<String, Any>

                if (data != null) {
                    val turmas = parseTurmasList(data)
                    val professores = parseProfessoresList(data)
                    val novoCoordenador = data["isCoordenador"] as? Boolean ?: false
                    val novoProfessor = data["isProfessor"] as? Boolean ?: false

                    salvarTurmasNoCache(turmas)
                    salvarProfessoresNoCache(professores)
                    salvarPapeisNoCache(isPedagogico, novoCoordenador, novoProfessor)

                    withContext(Dispatchers.Main) {
                        if (isAdded) {
                            isCoordenador = novoCoordenador
                            isProfessor = novoProfessor

                            turmasListCompleta.clear()
                            turmasListCompleta.addAll(turmas)

                            professoresList.clear()
                            professoresList.addAll(professores)

                            storiesAdapter.notifyDataSetChanged()
                            atualizarTabsVisiveis()
                            filtrarTurmasPorClasse(classeAtualSelecionada)
                            atualizarVisibilidadeBotoes()

                            ocultarShimmers()
                        }
                    }

                    atualizarTimestampSync()
                }
            }

            resultado.onFailure { e ->
                Log.w(TAG, "Erro ao buscar dados da escola em background: ${e.message}")
                withContext(Dispatchers.Main) {
                    ocultarShimmers()
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao buscar dados escola", e)
            withContext(Dispatchers.Main) {
                ocultarShimmers()
            }
        }
    }

    private fun ocultarShimmers() {
        if (!isAdded) return
        shimmerStories.stopShimmer()
        shimmerStories.isVisible = false
        shimmerTurmas.stopShimmer()
        shimmerTurmas.isVisible = false
        rvStories.isVisible = true
        rvTurmas.isVisible = true
    }

    private fun carregarDadosDoCacheSilencioso() {
        lifecycleScope.launch {
            carregarDadosDoCacheRapido()
        }
    }

    // ==================== CACHE LOCAL ====================

    private fun salvarEscolaNoCache(escola: Escola) {
        runCatching {
            cachePrefs.edit()
                .putString("escola_$userId", gson.toJson(escola))
                .putLong("escola_timestamp_$userId", System.currentTimeMillis())
                .apply()
        }.onFailure { Log.e(TAG, "Erro ao salvar escola no cache", it) }
    }

    private fun carregarEscolaDoCache(): Escola? = runCatching {
        val json = cachePrefs.getString("escola_$userId", null) ?: return null
        val ts = cachePrefs.getLong("escola_timestamp_$userId", 0)
        if (System.currentTimeMillis() - ts > cacheExpirationTime) return null
        gson.fromJson(json, Escola::class.java)
    }.getOrNull()

    private fun salvarTurmasNoCache(turmas: List<Sala>) {
        runCatching {
            cachePrefs.edit()
                .putString("turmas_$userId", gson.toJson(turmas))
                .putLong("turmas_timestamp_$userId", System.currentTimeMillis())
                .apply()
        }.onFailure { Log.e(TAG, "Erro ao salvar turmas no cache", it) }
    }

    private fun carregarTurmasDoCache(): List<Sala>? = runCatching {
        val json = cachePrefs.getString("turmas_$userId", null) ?: return null
        val ts = cachePrefs.getLong("turmas_timestamp_$userId", 0)
        if (System.currentTimeMillis() - ts > cacheExpirationTime) return null
        gson.fromJson<List<Sala>>(json, object : TypeToken<List<Sala>>() {}.type)
    }.getOrNull()

    private fun salvarProfessoresNoCache(professores: List<ProfessorStory>) {
        runCatching {
            cachePrefs.edit()
                .putString("professores_$userId", gson.toJson(professores))
                .putLong("professores_timestamp_$userId", System.currentTimeMillis())
                .apply()
        }.onFailure { Log.e(TAG, "Erro ao salvar professores no cache", it) }
    }


    private fun carregarProfessoresDoCache(): List<ProfessorStory>? = runCatching {
        val json = cachePrefs.getString("professores_$userId", null) ?: return null
        val ts = cachePrefs.getLong("professores_timestamp_$userId", 0)
        if (System.currentTimeMillis() - ts > cacheExpirationTime) return null
        gson.fromJson<List<ProfessorStory>>(json, object : TypeToken<List<ProfessorStory>>() {}.type)
    }.getOrNull()

    private fun salvarPapeisNoCache(pedagogico: Boolean, coordenador: Boolean, professor: Boolean) {
        cachePrefs.edit()
            .putBoolean("papel_pedagogico_$userId", pedagogico)
            .putBoolean("papel_coordenador_$userId", coordenador)
            .putBoolean("papel_professor_$userId", professor)
            .putLong("papeis_timestamp_$userId", System.currentTimeMillis())
            .apply()
    }

    private fun carregarPapeisDoCache(): Triple<Boolean, Boolean, Boolean>? {
        val ts = cachePrefs.getLong("papeis_timestamp_$userId", 0)
        if (System.currentTimeMillis() - ts > cacheExpirationTime) return null
        return Triple(
            cachePrefs.getBoolean("papel_pedagogico_$userId", false),
            cachePrefs.getBoolean("papel_coordenador_$userId", false),
            cachePrefs.getBoolean("papel_professor_$userId", false)
        )
    }

    private fun limparCache() {
        cachePrefs.edit()
            .remove("escola_$userId")
            .remove("escola_timestamp_$userId")
            .remove("turmas_$userId")
            .remove("turmas_timestamp_$userId")
            .remove("professores_$userId")
            .remove("professores_timestamp_$userId")
            .remove("papel_pedagogico_$userId")
            .remove("papel_coordenador_$userId")
            .remove("papel_professor_$userId")
            .remove("papeis_timestamp_$userId")
            .apply()
    }

    private fun atualizarTimestampSync() {
        cachePrefs.edit().putLong("last_sync_$userId", System.currentTimeMillis()).apply()
    }

    // ==================== DADOS DO USUÁRIO ====================

    private fun carregarDadosUsuario() {
        val currentUser = auth.currentUser ?: run {
            userName = "Usuário"
            userPhotoUrl = ""
            userId = ""
            return
        }
        userId = currentUser.uid
        userName = currentUser.displayName ?: "Usuário"
        userPhotoUrl = currentUser.photoUrl?.toString() ?: ""
        carregarFotoUsuario()

        lifecycleScope.launch {
            runCatching {
                val userDoc = withContext(Dispatchers.IO) {
                    db.collection("users").document(userId).get().await()
                }
                userName = userDoc.getString("nome") ?: currentUser.displayName ?: "Usuário"
                userPhotoUrl = userDoc.getString("foto") ?: currentUser.photoUrl?.toString() ?: ""
                withContext(Dispatchers.Main) { carregarFotoUsuario() }
            }
        }
    }

    private fun carregarFotoUsuario() {
        if (!isAdded) return
        if (userPhotoUrl.isNotEmpty()) {
            Picasso.get().load(userPhotoUrl)
                .placeholder(R.drawable.user)
                .error(R.drawable.user)
                .into(ivUserAvatar)
        } else {
            ivUserAvatar.setImageResource(R.drawable.user)
        }
    }

    // ==================== RECYCLERVIEW ====================

    private fun configurarRecyclerViews() {
        storiesAdapter = StoriesAdapter(professoresList) { abrirPerfilProfessor(it) }
        rvStories.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = storiesAdapter
            setHasFixedSize(true)
            isNestedScrollingEnabled = false
        }

        turmasAdapter = TurmasAdapter(turmasListFiltrada) { selecionarTurma(it) }
        rvTurmas.apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = turmasAdapter
            setHasFixedSize(true)
            isNestedScrollingEnabled = false
        }
    }

    // ==================== TABS ====================

    private fun configurarTabs() {
        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) = filtrarTurmasPorClasse(tab?.tag as? Int)
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    private fun atualizarTabsVisiveis() {
        if (!isAdded) return
        tabLayout.removeAllTabs()
        val classes = turmasListCompleta.mapNotNull { extrairClasseDaTurma(it) }.toSet().sorted()
        if (classes.isEmpty()) {
            tabLayout.isVisible = false
            return
        }
        tabLayout.isVisible = true
        val tabTodas = tabLayout.newTab().apply { text = "Todas"; tag = null }
        tabLayout.addTab(tabTodas)
        classes.forEach {
            tabLayout.addTab(tabLayout.newTab().apply { text = "${it}ª Classe"; tag = it })
        }
        tabLayout.selectTab(tabTodas)
    }

    private fun extrairClasseDaTurma(turma: Sala): Int? {
        return "(\\d+)".toRegex()
            .find(turma.classe.ifEmpty { return null })
            ?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun filtrarTurmasPorClasse(classe: Int?) {
        if (!isAdded) return
        classeAtualSelecionada = classe
        turmasListFiltrada.clear()
        turmasListFiltrada.addAll(
            if (classe == null) turmasListCompleta
            else turmasListCompleta.filter { extrairClasseDaTurma(it) == classe }
        )
        turmasAdapter.notifyDataSetChanged()
    }

    // ==================== LISTENERS DE UI ====================

    private fun configurarListeners() {
        btnAdicionarProfessor.setOnClickListener {
            if (isPedagogico) abrirSeletorProfessores()
            else mostrarToast("Apenas o criador da escola pode adicionar professores")
        }

        etComment.setOnClickListener {
            if (isPedagogico) abrirListaCredenciais()
            else mostrarToast("Apenas o criador da escola pode ver credenciais")
        }


        ivUserAvatar.setOnClickListener {
            startActivity(Intent(requireContext(), PerfilActivity::class.java))
        }

        fabCriarTurma.setOnClickListener {
            if (escolaAtual == null) mostrarBottomSheetCriarEscola()
            else mostrarBottomSheetCriarTurma()
        }
    }

    private fun abrirListaCredenciais() {
        if (!isAdded) return
        val escola = escolaAtual ?: return
        ListaCredenciaisFragment.newInstance(
            escolaId = escola.id,
            escolaNome = escola.nome
        ).show(childFragmentManager, "lista_credenciais")
    }

    // ==================== ESCOLA SEM CADASTRO ====================

    private fun mostrarSemEscola() {
        if (!isAdded) return
        ocultarShimmers() // FIX: esconde shimmer também neste estado
        layoutSemEscola.isVisible = true
        rvStories.isVisible = false
        rvTurmas.isVisible = false
        btnAdicionarProfessor.isVisible = false
        etComment.isVisible = false
        tabLayout.isVisible = false
        fabCriarTurma.isVisible = true
        tvNomeEscola.text = "Criar Minha Escola"
    }

    private fun atualizarVisibilidadeBotoes() {
        if (!isAdded) return
        val v = if (isPedagogico) View.VISIBLE else View.GONE
        btnAdicionarProfessor.isVisible = (v == View.VISIBLE)
        etComment.isVisible = (v == View.VISIBLE)
        fabCriarTurma.isVisible = false
    }

    private fun mostrarBottomSheetCriarEscola() {
        if (!isAdded) return
        CriarEscolaBottomSheet.newInstance()
            .also { it.setListener(this) }
            .show(childFragmentManager, "CriarEscolaBottomSheet")
    }

    private fun mostrarBottomSheetCriarTurma() {
        if (!isAdded) return
        val sheet = BottomSheetDialog(requireContext())
        val view = layoutInflater.inflate(R.layout.bottom_sheet_criar_escola, null)
        sheet.setContentView(view)
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.show()
    }

    // ==================== NAVEGAÇÃO ====================

    private fun abrirSeletorProfessores() {
        if (!isAdded) return
        val escola = escolaAtual ?: run {
            mostrarToast("Escola ainda a carregar...")
            return
        }

        val view = layoutInflater.inflate(R.layout.activity_seletor_professores, null)
        val edtEmail = view.findViewById<EditText>(R.id.edt_search)
        val progressBarDialog = view.findViewById<ProgressBar>(R.id.progressBar)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Adicionar Professor")
            .setView(view)
            .setPositiveButton("Adicionar", null)
            .setNegativeButton("Cancelar", null)
            .create()

        dialog.setOnShowListener {
            val btnAdicionar = dialog.getButton(AlertDialog.BUTTON_POSITIVE)

            btnAdicionar.setOnClickListener {
                val email = edtEmail.text.toString().trim()
                if (email.isEmpty()) {
                    edtEmail.error = "Digite um email"
                    return@setOnClickListener
                }

                btnAdicionar.isEnabled = false
                progressBarDialog.isVisible = true

                lifecycleScope.launch {
                    runCatching {
                        val resultado = withContext(Dispatchers.IO) {
                            functions
                                .getHttpsCallable("adicionarProfessor")
                                .call(mapOf(
                                    "escolaId" to escola.id,
                                    "email" to email
                                ))
                                .await()
                        }

                        val response = resultado.getData() as? Map<*, *>
                        val mensagem = response?.get("message") as? String ?: "Professor adicionado!"

                        withContext(Dispatchers.Main) {
                            if (isAdded) {
                                mostrarMensagemSucesso(mensagem)
                                dialog.dismiss()
                                iniciarBuscaSecreta(force = true)
                            }
                        }
                    }.onFailure { e ->
                        withContext(Dispatchers.Main) {
                            if (isAdded) {
                                mostrarErro(e.message ?: "Erro ao adicionar professor")
                                btnAdicionar.isEnabled = true
                                progressBarDialog.isVisible = false
                            }
                        }
                    }
                }
            }
        }

        dialog.show()
    }

    private fun abrirPerfilProfessor(professor: ProfessorStory) {
        if (!isAdded) return
        val intent = if (professor.id == userId)
            Intent(requireContext(), PerfilActivity::class.java).apply { putExtra("USER_ID", professor.id) }
        else
            Intent(requireContext(), AmigoActivity::class.java).apply { putExtra("AMIGO_ID", professor.id) }
        startActivity(intent)
    }

    private fun selecionarTurma(turma: Sala) {
        if (!isAdded) return
        startActivity(Intent(requireContext(), DisciplinaActivity::class.java).apply {
            putExtra("SALA_ID", turma.id)
            putExtra("SALA_NOME", turma.nome)
            putExtra("CRIADOR_ID", turma.criadorId)
        })
    }

    // ==================== LISTENER FIRESTORE ====================

    private fun configurarListenerEscola(escolaId: String) {
        if (listenerConfigurado) return // FIX: evita múltiplos listeners
        escolaListener?.remove()
        escolaListener = db.collection("escolas").document(escolaId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener

                val escola = snapshot.toObject(Escola::class.java)?.copy(id = snapshot.id) ?: return@addSnapshotListener

                lifecycleScope.launch {
                    salvarEscolaNoCache(escola)
                    if (escolaAtual?.professoresIds != escola.professoresIds) {
                        escolaAtual = escola
                        if (!isSyncing.get()) {
                            isSyncing.set(true)
                            buscarDadosEscolaEmBackground(escola.id)
                            isSyncing.set(false)
                        }
                    }
                }
            }
        listenerConfigurado = true
    }

    // ==================== PARSERS ====================

    @Suppress("UNCHECKED_CAST")
    private fun mapToEscola(map: Map<String, Any>): Escola = Escola(
        id = map["id"] as? String ?: "",
        nome = map["nome"] as? String ?: "",
        pedagogicoId = map["pedagogicoId"] as? String ?: "",
        pedagogicoNome = map["pedagogicoNome"] as? String ?: "",
        professoresIds = (map["professoresIds"] as? List<String>) ?: emptyList(),
        pedagogicosIds = (map["pedagogicosIds"] as? List<String>) ?: emptyList(),
        membrosVinculadosIds = (map["membrosVinculadosIds"] as? List<String>) ?: emptyList(),
        ultimaSincronizacao = (map["ultimaSincronizacao"] as? Number)?.toLong(),
        dataCriacao = (map["dataCriacao"] as? Number)?.toLong() ?: System.currentTimeMillis()
    )

    @Suppress("UNCHECKED_CAST")
    private fun parseTurmasList(data: Map<String, Any>): List<Sala> {
        val rawList = data["turmas"] as? List<*> ?: return emptyList()
        val turmasMap = rawList.mapNotNull { it as? Map<String, Any> }

        return turmasMap.mapNotNull { map ->
            try {
                val id = map["id"] as? String
                if (id.isNullOrEmpty()) return@mapNotNull null

                Sala(
                    id = id,
                    nome = map["nome"] as? String ?: "",
                    codigo = map["codigo"] as? String ?: "",
                    descricao = map["descricao"] as? String ?: "",
                    classe = map["classe"] as? String ?: "",
                    criadorId = map["criadorId"] as? String ?: "",
                    criadorNome = map["criadorNome"] as? String ?: "",
                    criadorFoto = map["criadorFoto"] as? String ?: "",
                    categoria = map["categoria"] as? String ?: "Geral",
                    privacidade = map["privacidade"] as? String ?: "publica",
                    escolaId = map["escolaId"] as? String ?: "",
                    cor = map["cor"] as? String ?: "bottom_nav_glow",
                    ativa = map["ativa"] as? Boolean ?: true,
                    totalMembros = when (val value = map["totalMembros"]) {
                        is Number -> value.toInt()
                        is String -> value.toIntOrNull() ?: 0
                        else -> 0
                    }
                )
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao parsear turma", e)
                null
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseProfessoresList(data: Map<String, Any>): List<ProfessorStory> {
        val raw = data["professores"] as? List<Map<String, Any>> ?: return emptyList()
        return raw.mapNotNull { map ->
            runCatching {
                val id = map["id"] as? String ?: return@mapNotNull null
                ProfessorStory(
                    id = id,
                    nome = map["nome"] as? String ?: "",
                    foto = map["foto"] as? String ?: "",
                    turma = map["turma"] as? String ?: "",
                    email = map["email"] as? String ?: "",
                    vinculadoEscola = map["vinculadoEscola"] as? Boolean ?: false
                )
            }.onFailure { Log.e(TAG, "Erro ao parsear professor", it) }.getOrNull()
        }
    }

    // ==================== UI HELPERS ====================

    private fun mostrarMensagemSucesso(mensagem: String) {
        if (!isAdded) return
        Snackbar.make(rootLayout, mensagem, Snackbar.LENGTH_SHORT)
            .setBackgroundTint(resources.getColor(R.color.color_primary, null))
            .show()
    }

    private fun mostrarToast(mensagem: String) {
        if (context != null) {
            Toast.makeText(requireContext(), mensagem, Toast.LENGTH_SHORT).show()
        }
    }

    private fun mostrarErro(mensagem: String) {
        if (!isAdded) return
        Snackbar.make(rootLayout, mensagem, Snackbar.LENGTH_LONG)
            .setBackgroundTint(resources.getColor(R.color.color_error, null))
            .show()
    }

    // ==================== MÉTODOS PÚBLICOS ====================

    fun forcarAtualizacao() {
        if (isAdded) {
            limparCache()
            iniciarBuscaSecreta(force = true)
        }
    }

    fun obterEscolaAtual(): Escola? = escolaAtual
    fun obterTurmas(): List<Sala> = turmasListCompleta.toList()
    fun obterProfessores(): List<ProfessorStory> = professoresList.toList()

    // ==================== COMPANION ====================

    companion object {
        private const val TAG = "EscolaFragment"

        fun newInstance(forceRefresh: Boolean = false) = EscolaFragment().apply {
            arguments = Bundle().apply { putBoolean("FORCE_REFRESH", forceRefresh) }
        }
    }
}



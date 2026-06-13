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
import com.ap.pautaa.databinding.ActivityEscolaBinding
import com.ap.pautaa.escola.credenciacis.ListaCredenciaisFragment
import com.ap.pautaa.escola.escola.Escola
import com.ap.pautaa.escola.escola.EscolaManager
import com.ap.pautaa.repositorio.AmigoActivity
import com.ap.pautaa.repositorio.PerfilActivity
import com.ap.pautaa.sala.DisciplinaActivity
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
    private var listenerConfigurado = false

    // ==================== CACHE ====================

    private lateinit var cachePrefs: SharedPreferences
    private val gson = Gson()
    private val cacheExpirationTime: Long = TimeUnit.HOURS.toMillis(24)
    private val syncIntervalMs: Long = TimeUnit.MINUTES.toMillis(5)

    // ==================== MANAGERS ====================

    private lateinit var escolaManager: EscolaManager

    // ==================== VIEW BINDING ====================

    private lateinit var binding: ActivityEscolaBinding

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
        binding = ActivityEscolaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        inicializarCache()
        inicializarManagers()
        configurarRecyclerViews()
        configurarListeners()
        configurarTabs()

        carregarDadosUsuario()

        if (isFirstLoad.compareAndSet(true, false)) {
            iniciarBuscaSecreta(force = false)
        } else {
            carregarDadosDoCacheSilencioso()
        }
    }

    override fun onResume() {
        super.onResume()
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

    // ==================== BUSCA SECRETA OTIMIZADA ====================

    private fun iniciarBuscaSecreta(force: Boolean = false) {
        if (userId.isEmpty()) {
            mainHandler.postDelayed({ iniciarBuscaSecreta(force) }, 500)
            return
        }

        lifecycleScope.launch {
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
                carregarEscolaDoCache()?.let { escola ->
                    escolaAtual = escola
                    binding.tvNomeEscola.text = escola.nome
                    binding.layoutSemEscola.isVisible = false
                    hasData = true
                }

                carregarTurmasDoCache()?.let { turmas ->
                    turmasListCompleta.clear()
                    turmasListCompleta.addAll(turmas)
                    atualizarTabsVisiveis()
                    filtrarTurmasPorClasse(null)
                    hasData = true
                }

                carregarProfessoresDoCache()?.let { professores ->
                    professoresList.clear()
                    professoresList.addAll(professores)
                    storiesAdapter.notifyDataSetChanged()
                    hasData = true
                }

                carregarPapeisDoCache()?.let { papeis ->
                    isPedagogico = papeis.first
                    isCoordenador = papeis.second
                    isProfessor = papeis.third
                    atualizarVisibilidadeBotoes()
                }

                if (hasData) {
                    ocultarShimmers()
                    binding.rvStories.isVisible = true
                    binding.rvTurmas.isVisible = true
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
                                binding.tvNomeEscola.text = escola.nome
                                binding.layoutSemEscola.isVisible = false
                                atualizarVisibilidadeBotoes()
                            }
                        }

                        buscarDadosEscolaEmBackground(escola.id)
                        configurarListenerEscola(escola.id)

                    } else {
                        withContext(Dispatchers.Main) {
                            if (isAdded && binding.layoutSemEscola.isVisible == false) {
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
        binding.shimmerStories.stopShimmer()
        binding.shimmerStories.isVisible = false
        binding.shimmerTurmas.stopShimmer()
        binding.shimmerTurmas.isVisible = false
        binding.rvStories.isVisible = true
        binding.rvTurmas.isVisible = true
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
                .into(binding.ivUserAvatar)
        } else {
            binding.ivUserAvatar.setImageResource(R.drawable.user)
        }
    }

    // ==================== RECYCLERVIEW ====================

    private fun configurarRecyclerViews() {
        storiesAdapter = StoriesAdapter(professoresList) { abrirPerfilProfessor(it) }
        binding.rvStories.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = storiesAdapter
            setHasFixedSize(true)
            isNestedScrollingEnabled = false
        }

        turmasAdapter = TurmasAdapter(turmasListFiltrada) { selecionarTurma(it) }
        binding.rvTurmas.apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = turmasAdapter
            setHasFixedSize(true)
            isNestedScrollingEnabled = false
        }
    }

    // ==================== TABS ====================

    private fun configurarTabs() {
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) = filtrarTurmasPorClasse(tab?.tag as? Int)
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    private fun atualizarTabsVisiveis() {
        if (!isAdded) return
        binding.tabLayout.removeAllTabs()
        val classes = turmasListCompleta.mapNotNull { extrairClasseDaTurma(it) }.toSet().sorted()
        if (classes.isEmpty()) {
            binding.tabLayout.isVisible = false
            return
        }
        binding.tabLayout.isVisible = true
        val tabTodas = binding.tabLayout.newTab().apply { text = "Todas"; tag = null }
        binding.tabLayout.addTab(tabTodas)
        classes.forEach {
            binding.tabLayout.addTab(binding.tabLayout.newTab().apply { text = "${it}ª Classe"; tag = it })
        }
        binding.tabLayout.selectTab(tabTodas)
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
        // Os quatro layouts de estatísticas agora mostram um diálogo informativo
        binding.statProfessores.setOnClickListener {
            mostrarDialogoListaProfessores()
        }

        binding.statAlunos.setOnClickListener {
            mostrarDialogoMapasEstatisticos()
        }
        binding.statAulas.setOnClickListener {
            mostrarDialogoMapasGerais()
        }


        binding.ivUserAvatar.setOnClickListener {
            startActivity(Intent(requireContext(), PerfilActivity::class.java))
        }

        binding.fabCriarTurma.setOnClickListener {
            if (escolaAtual == null) mostrarBottomSheetCriarEscola()
            else mostrarBottomSheetCriarTurma()
        }
    }

    private fun mostrarDialogoMapasGerais() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Mapas Gerais da Escola")
            .setMessage("Só depois da escola apoiar o projeto.")
            .setPositiveButton("Apoiar", null)
            .show()
    }

    private fun mostrarDialogoListaProfessores() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Lista de Professores")
            .setMessage("Só depois da escola apoiar o projeto.")
            .setPositiveButton("Apoiar", null)
            .show()
    }
    private fun mostrarDialogoMapasEstatisticos() {
        // Diálogo de loading com Lottie
        val loadingView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_lottie_loading, null)
        val lottieView = loadingView.findViewById<com.airbnb.lottie.LottieAnimationView>(R.id.lottie_loading)
        lottieView.setAnimation("loading.json")
        lottieView.playAnimation()

        val loadingDialog = MaterialAlertDialogBuilder(requireContext())
            .setView(loadingView)
            .setCancelable(false)
            .create()
        loadingDialog.show()

        val totalSalas = turmasListCompleta.size
        val totalProfessores = turmasListCompleta
            .flatMap { it.membros.values }
            .distinctBy { it.userId }
            .size
        val salaIds = turmasListCompleta.map { it.id }

        if (salaIds.isEmpty()) {
            loadingDialog.dismiss()
            exibirDialogoEstatisticas(totalSalas, totalProfessores, 0, 0, 0)
            return
        }

        var totalAlunos = 0
        var homens = 0
        var mulheres = 0
        var pendentes = salaIds.size

        salaIds.forEach { salaId ->
            db.collection("salas")
                .document(salaId)
                .collection("alunos")
                .get()
                .addOnSuccessListener { snapshot ->
                    totalAlunos += snapshot.size()
                    homens      += snapshot.count { it.getString("genero") == "H" }
                    mulheres    += snapshot.count { it.getString("genero") == "M" }
                    pendentes--
                    if (pendentes == 0) {
                        loadingDialog.dismiss()
                        exibirDialogoEstatisticas(totalSalas, totalProfessores, totalAlunos, homens, mulheres)
                    }
                }
                .addOnFailureListener {
                    pendentes--
                    if (pendentes == 0) {
                        loadingDialog.dismiss()
                        exibirDialogoEstatisticas(totalSalas, totalProfessores, totalAlunos, homens, mulheres)
                    }
                }
        }
    }

    private fun exibirDialogoEstatisticas(
        totalSalas: Int,
        totalProfessores: Int,
        totalAlunos: Int,
        homens: Int,
        mulheres: Int
    ) {
        if (!isAdded) return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Estatísticas da Escola")
            .setMessage(buildString {
                appendLine("Salas activas:   $totalSalas")
                appendLine("Professores:     $totalProfessores")
                appendLine()
                appendLine("Total alunos:    $totalAlunos")
                appendLine("  Homens:        $homens")
                appendLine("  Mulheres:      $mulheres")
            })
            .setPositiveButton("OK", null)
            .setNegativeButton("Baixar Mapa PDF") { _, _ ->
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Mapa Geral da escola")
                    .setMessage("Só depois da escola apoiar o projeto")
                    .setPositiveButton("OK", null)
                    .show()
            }
            .show()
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
        ocultarShimmers()
        binding.layoutSemEscola.isVisible = true
        binding.rvStories.isVisible = false
        binding.rvTurmas.isVisible = false
        binding.statProfessores.isVisible = false
        binding.tabLayout.isVisible = false
        binding.fabCriarTurma.isVisible = true
        binding.tvNomeEscola.text = "Criar Minha Escola"
    }

    private fun atualizarVisibilidadeBotoes() {
        if (!isAdded) return
        val v = if (isPedagogico) View.VISIBLE else View.GONE
        binding.statProfessores.isVisible = (v == View.VISIBLE)
        binding.fabCriarTurma.isVisible = false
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
        if (listenerConfigurado) return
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
        Snackbar.make(binding.root, mensagem, Snackbar.LENGTH_SHORT)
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
        Snackbar.make(binding.root, mensagem, Snackbar.LENGTH_LONG)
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
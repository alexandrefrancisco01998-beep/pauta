package com.ap.pautaa.bottomnavapp.fragments

import com.ap.pautaa.configuracoes.BaseFragment
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatButton
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.BackupManager
import com.ap.pautaa.R
import com.ap.pautaa.Feed
import com.ap.pautaa.GoogleDriveHelper
import com.ap.pautaa.RedesActivity
import com.ap.pautaa.TurmaAdapter
import com.ap.pautaa.TurmaOnlineManager
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.main.MainActivity
import com.ap.pautaa.pro.ProStatusChecker
import com.ap.pautaa.repositorio.*

import com.ap.pautaa.sala.AlunoActivity
import com.ap.pautaa.sala.BackupSalaManager
import com.ap.pautaa.sala.DisciplinaActivity
import com.ap.pautaa.sala.DisciplinaProf
import com.ap.pautaa.sala.MembrosActivity
import com.ap.pautaa.sala.Sala
import com.ap.pautaa.sala.SalaAdapter
import com.ap.pautaa.sala.SalaManager
import com.ap.pautaa.sala.SalaPdfGenerator
import com.ap.pautaa.sala.SalaRef

import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import uk.co.samuelwall.materialtaptargetprompt.MaterialTapTargetPrompt
import java.text.SimpleDateFormat
import java.util.*

class HomeFragment : BaseFragment() {

    // -----------------------------------------------------------------------------------------
    // Companion / Constants
    // -----------------------------------------------------------------------------------------


    companion object {
        private var tambemMembroIds: Set<String> = emptySet()

        private var tiposPorSala: Map<String, String> = emptyMap()
        private var salaSeleccionada: Sala? = null

        private const val TAG                = "HomeFragment"
        private const val PREF_NAME          = "main_activity_prefs"
        private const val KEY_TUTORIAL_SHOWN = "tutorial_shown"

        private const val PREFS_NAME         = "digas1_prefs"
        private const val KEY_BANNER_VISTO   = "banner_visto"

        private const val PREFS_SALAS_CACHE  = "salas_cache_prefs"
        private const val KEY_SALAS_JSON     = "salas_json"
        private const val KEY_LAST_FETCH     = "last_fetch_ms"
        private const val CACHE_VALIDITY_MS  = 5 * 60 * 1000L
    }

    // -----------------------------------------------------------------------------------------
    // Views – Turmas (locais)
    // -----------------------------------------------------------------------------------------

    private lateinit var fabAddTurma:         FloatingActionButton
    private lateinit var rvTurmas:            RecyclerView
    private lateinit var backgroundContainer: CoordinatorLayout
    private lateinit var textEscola:          TextView
    private lateinit var turmaAdapter:        TurmaAdapter
    private val turmaList = mutableListOf<Turma>()
    private lateinit var turmaRepository:     TurmaRepository

    // -----------------------------------------------------------------------------------------
    // Views – Salas que participo (membro, não criador)
    // -----------------------------------------------------------------------------------------

    private lateinit var rvSalas:     RecyclerView
    private lateinit var salaAdapter: SalaAdapter
    private val salasList = mutableListOf<Sala>()

    // -----------------------------------------------------------------------------------------
    // Views – Minhas Salas (criador)
    // -----------------------------------------------------------------------------------------

    private lateinit var rvSalas2:     RecyclerView
    private lateinit var salaAdapter2: SalaAdapter
    private val salasMinhas = mutableListOf<Sala>()

    // -----------------------------------------------------------------------------------------
    // Firebase / Utilitários
    // -----------------------------------------------------------------------------------------

    private val firestore = FirebaseFirestore.getInstance()
    private val auth      = FirebaseAuth.getInstance()
    private val gson      = Gson()

    private lateinit var salaManager:  SalaManager
    private lateinit var backupManager: BackupSalaManager

    private var isLoadingSalas = false

    // -----------------------------------------------------------------------------------------
    // Acesso seguro à MainActivity
    // -----------------------------------------------------------------------------------------

    private val mainActivity get() = activity as? MainActivity

    // -----------------------------------------------------------------------------------------
    // Setup – PDF Launcher
    // -----------------------------------------------------------------------------------------

    private val pautaLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { pdfUri ->
            salaSeleccionada?.let { sala ->
                SalaPdfGenerator(
                    requireContext(),
                    lifecycleScope,
                    sala
                ).gerar(pdfUri)
            }
        }
    }

    // -----------------------------------------------------------------------------------------
    // Lifecycle
    // -----------------------------------------------------------------------------------------

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.a, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        backgroundContainer = view.findViewById(R.id.bg)
        fabAddTurma         = view.findViewById(R.id.fabAddTurma)
        textEscola          = view.findViewById(R.id.trendsTitle)

        salaManager   = SalaManager(requireContext())
        backupManager = BackupSalaManager(requireContext())

        // RecyclerView Turmas
        val recycler = view.findViewById<RecyclerView>(R.id.rvTurmas)
        if (recycler == null) {
            Log.e(TAG, "RecyclerView rvTurmas NAO encontrado no layout!")
            return
        }
        rvTurmas        = recycler
        turmaRepository = TurmaRepository(requireContext())

        // RecyclerView Salas que participo
        val recyclerSalas = view.findViewById<RecyclerView>(R.id.rvSalas)
        if (recyclerSalas != null) {
            rvSalas = recyclerSalas
            setupRecyclerViewSalas()
        } else {
            Log.w(TAG, "RecyclerView rvSalas não encontrado")
        }

        // RecyclerView Minhas Salas (criador)
        val recyclerSalas2 = view.findViewById<RecyclerView>(R.id.rvSalas2)
        if (recyclerSalas2 != null) {
            rvSalas2 = recyclerSalas2
            setupRecyclerViewSalas2()
        } else {
            Log.w(TAG, "RecyclerView rvSalas2 não encontrado")
        }

        setupRecyclerView()
        setupFab()
        setupScrollBehavior()
        setupMenuButton(view)
        carregarNomeDaEscola()
        loadTurmas()
        carregarMinhasSalas()
        configurarBanner(view, requireContext())
    }

    override fun onResume() {
        super.onResume()
        if (!isAdded) return
        if (!::turmaRepository.isInitialized) return
        loadTurmas()
        carregarNomeDaEscola()
        carregarMinhasSalas()
    }

    // -----------------------------------------------------------------------------------------
    // Setup – Turmas
    // -----------------------------------------------------------------------------------------

    private fun setupRecyclerView() {
        if (!::rvTurmas.isInitialized) { Log.e(TAG, "RecyclerView nao inicializado"); return }
        turmaAdapter = TurmaAdapter(
            turmas      = turmaList,
            onLongClick = { turma -> showTurmaOptionsDialog(turma) },
            appDatabase = AppDatabase.getDatabase(requireContext()),
            alunoHelper = AlunoHelper(requireContext())
        )
        rvTurmas.layoutManager = LinearLayoutManager(requireContext())
        rvTurmas.adapter       = turmaAdapter
    }

    private fun setupFab() {
        fabAddTurma.setOnClickListener { showAddTurmaDialog() }
    }

    private fun setupScrollBehavior() {
        var isVisible = true
        rvTurmas.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 10 && isVisible) {
                    fabAddTurma.animate().alpha(0f).rotation(180f).setDuration(200).start()
                    isVisible = false
                } else if (dy < -10 && !isVisible) {
                    fabAddTurma.animate().alpha(1f).rotation(0f).setDuration(200).start()
                    isVisible = true
                }
            }
        })
    }

    private fun setupMenuButton(view: View) {
        view.findViewById<ImageView>(R.id.fabAddTurma1).setOnClickListener { showAvatarPopupMenu(it) }
    }

    // -----------------------------------------------------------------------------------------
    // Setup – Salas que participo (membro)
    // -----------------------------------------------------------------------------------------

    private fun setupRecyclerViewSalas() {
        val uid = auth.currentUser?.uid ?: ""

        salaAdapter = SalaAdapter(
            salas              = salasList,
            onSalaLongClick    = { sala -> mostrarOpcoesSala(sala) },
            onMembrosClick     = { sala -> abrirMembrosActivity(sala) },
            onAlunosClick      = { sala -> fazerBackupAntesDeAbrirAlunos(sala) },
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
        rvSalas.layoutManager = LinearLayoutManager(requireContext())
        rvSalas.adapter       = salaAdapter
    }

    private fun setupRecyclerViewSalas2() {
        val uid = auth.currentUser?.uid ?: ""

        salaAdapter2 = SalaAdapter(
            salas              = salasMinhas,
            onSalaLongClick    = { sala -> mostrarOpcoesSala(sala) },
            onMembrosClick     = { sala -> abrirMembrosActivity(sala) },
            onAlunosClick      = { sala -> fazerBackupAntesDeAbrirAlunos(sala) },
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
        rvSalas2.layoutManager = LinearLayoutManager(requireContext())
        rvSalas2.adapter       = salaAdapter2
    }

    // -----------------------------------------------------------------------------------------
    // Escola / Saudação
    // -----------------------------------------------------------------------------------------

    fun carregarNomeDaEscola() {
        val activity   = mainActivity ?: return
        val nomeEscola = activity.escolaHelper.getNomeEscola()
        textEscola.text = if (!nomeEscola.isNullOrEmpty()) {
            abreviarNomeEscola(nomeEscola)
        } else {
            "${obterSaudacao()}, professor!"
        }
    }

    private fun abreviarNomeEscola(nomeCompleto: String): String {
        val palavras   = nomeCompleto.trim().split(" ").filter { it.isNotEmpty() }
        if (palavras.size < 3) return nomeCompleto
        val conectores = setOf("de", "da", "do", "dos", "das")
        var indiceFinal = palavras.size - 1
        for (i in palavras.indices.reversed()) {
            if (conectores.contains(palavras[i].lowercase())) { indiceFinal = i + 1; break }
        }
        val abreviacao = palavras
            .subList(0, minOf(indiceFinal, palavras.size - 1))
            .filter { !conectores.contains(it.lowercase()) }
            .joinToString(".") { it.first().uppercase() }
        val nomeFinal = palavras.subList(indiceFinal, palavras.size).joinToString(" ")
        return "$abreviacao-$nomeFinal"
    }

    private fun obterSaudacao(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 0..11  -> "Bom dia"
        in 12..17 -> "Boa tarde"
        else      -> "Boa noite"
    }

    // -----------------------------------------------------------------------------------------
    // Turmas – Load / Add / Edit / Delete / Color
    // -----------------------------------------------------------------------------------------

    private fun loadTurmas() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val turmas = turmaRepository.getAllTurmas()
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    turmaList.clear()
                    turmaList.addAll(turmas)
                    if (::turmaAdapter.isInitialized) turmaAdapter.notifyDataSetChanged()
                    if (shouldShowTutorial()) showFabTutorial()
                }
            } catch (e: CancellationException) {
                // silencioso
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao carregar turmas", e)
            }
        }
    }

    private fun addTurma(
        nome: String,
        descricao: String,
        classe: String,
        diretor: String,
        onComplete: (Boolean) -> Unit
    ) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                turmaRepository.addTurma(nome, descricao, classe, diretor, "rounded_white_bg")
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    loadTurmas()
                    Toast.makeText(requireContext(), "Turma '$nome' adicionada!", Toast.LENGTH_SHORT).show()
                    onComplete(true)
                }
            } catch (e: CancellationException) {
                withContext(Dispatchers.Main) { if (!isAdded) return@withContext; onComplete(false) }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    Toast.makeText(requireContext(), "Erro ao adicionar turma", Toast.LENGTH_LONG).show()
                    onComplete(false)
                }
            }
        }
    }

    private fun updateTurmaColor(turma: Turma) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                turmaRepository.updateTurma(turma)
                withContext(Dispatchers.Main) { if (!isAdded) return@withContext; loadTurmas() }
            } catch (e: CancellationException) {
                // silencioso
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    Toast.makeText(requireContext(), "Erro ao alterar cor", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun deleteTurma(turma: Turma) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                turmaRepository.deleteTurma(turma.id)
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    loadTurmas()
                    Snackbar.make(backgroundContainer, "Turma '${turma.nome}' excluida!", Snackbar.LENGTH_SHORT)
                        .setAnchorView(fabAddTurma).show()
                }
            } catch (e: CancellationException) {
                // silencioso
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    Snackbar.make(backgroundContainer, "Erro ao excluir turma", Snackbar.LENGTH_LONG)
                        .setBackgroundTint(ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark))
                        .setAnchorView(fabAddTurma).show()
                }
            }
        }
    }

    private fun copiarCodigoTurma(turma: Turma) {
        val codigo = turma.codigo_unico
        if (codigo.isNullOrEmpty()) {
            Toast.makeText(requireContext(), "Esta turma nao possui codigo unico", Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Codigo", codigo))
        Snackbar.make(backgroundContainer, "Codigo copiado: $codigo", Snackbar.LENGTH_LONG).setAction("OK") {}.show()
    }

    // -----------------------------------------------------------------------------------------
    // Salas – Carregamento com cache (Versão Otimizada de 2 Queries)
    // -----------------------------------------------------------------------------------------

    private fun carregarMinhasSalas() {
        if (!::rvSalas.isInitialized && !::rvSalas2.isInitialized) return
        val uid = auth.currentUser?.uid ?: return
        if (isLoadingSalas) return

        val cacheSalas = carregarSalasDoCache()
        val cacheValido = !isCacheExpirado()

        if (cacheSalas != null && cacheValido) {
            mostrarSalasNaUI(cacheSalas)
            if (deveAtualizarBackground()) {
                lifecycleScope.launch { buscarSalasFirestore(uid, mostrarCarregamento = false) }
            }
            return
        }

        val mostrarLoading = (cacheSalas == null)
        isLoadingSalas = true
        lifecycleScope.launch { buscarSalasFirestore(uid, mostrarCarregamento = mostrarLoading) }
    }

    private fun carregarSalasDoCache(): List<Sala>? {
        val prefs = requireContext().getSharedPreferences(PREFS_SALAS_CACHE, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_SALAS_JSON, null) ?: return null
        return try {
            gson.fromJson(json, object : TypeToken<List<Sala>>() {}.type)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao desserializar cache", e)
            null
        }
    }

    private fun isCacheExpirado(): Boolean {
        val prefs = requireContext().getSharedPreferences(PREFS_SALAS_CACHE, Context.MODE_PRIVATE)
        val lastFetch = prefs.getLong(KEY_LAST_FETCH, 0)
        return System.currentTimeMillis() - lastFetch > CACHE_VALIDITY_MS
    }

    private fun deveAtualizarBackground(): Boolean {
        val prefs = requireContext().getSharedPreferences(PREFS_SALAS_CACHE, Context.MODE_PRIVATE)
        val lastFetch = prefs.getLong(KEY_LAST_FETCH, 0)
        val elapsed = System.currentTimeMillis() - lastFetch
        return elapsed > (CACHE_VALIDITY_MS * 0.7)
    }

    /**
     * Busca salas em duas queries separadas:
     * 1. users/{uid}/minhasSalas  → salas criadas + entradas por código (SalaRef leves)
     * 2. N leituras paralelas com async/awaitAll em salas/{salaId}
     *
     * Desta forma nunca faz full-scan na colecção "salas".
     */




    private suspend fun buscarSalasFirestore(uid: String, mostrarCarregamento: Boolean) {
        if (mostrarCarregamento) withContext(Dispatchers.Main) { mostrarLoadingSalas(true) }
        try {
            // 1. Lê refs leves de users/{uid}/minhasSalas
            val refsSnapshot = firestore
                .collection("users").document(uid)
                .collection("minhasSalas")
                .get()
                .await()
            // Adiciona no companion object

// Em buscarSalasFirestore, ao mapear refs
            val refs = refsSnapshot.documents.mapNotNull { doc ->
                runCatching {
                    SalaRef(
                        salaId          = doc.id,
                        nome            = doc.getString("nome") ?: "",
                        classe          = doc.getString("classe") ?: "",
                        codigo          = doc.getString("codigo") ?: "",
                        cor             = doc.getString("cor") ?: "",
                        tipo            = doc.getString("tipo") ?: "membro",
                        tambemEMembro   = doc.getBoolean("tambemEMembro") ?: false,  // ← novo
                        ultimaAtividade = doc.getTimestamp("ultimaAtividade") ?: Timestamp.now(),
                        estaNaSala      = doc.getBoolean("estaNaSala") ?: true
                    )
                }.getOrNull()
            }

            tiposPorSala   = refs.associate { it.salaId to it.tipo }
            tambemMembroIds = refs.filter { it.tambemEMembro }.map { it.salaId }.toSet()  // ← novo
            // Guarda tipo e estaNaSala de cada sala para separação correta na UI
            tiposPorSala   = refs.associate { it.salaId to it.tipo }

            // 2. Busca documentos completos em paralelo
            val salas = coroutineScope {
                refs.map { ref ->
                    async {
                        runCatching {
                            val doc = firestore.collection("salas").document(ref.salaId).get().await()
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
                                ultimaAtividade = doc.getTimestamp("ultimaAtividade")
                                    ?: com.google.firebase.Timestamp.now(),
                                ativa           = true,
                                cor             = doc.getString("cor") ?: ref.cor
                            )
                        }
                            .onFailure { Log.e(TAG, "Erro ao buscar sala ${ref.salaId}", it) }
                            .getOrNull()
                    }
                }.map { it.await() }.filterNotNull()
            }

            salvarSalasNoCache(salas)

            withContext(Dispatchers.Main) {
                if (!isAdded) return@withContext
                mostrarSalasNaUI(salas)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao buscar salas", e)
            withContext(Dispatchers.Main) {
                if (!isAdded) return@withContext
                Toast.makeText(requireContext(), "Erro ao carregar salas online", Toast.LENGTH_SHORT).show()
                if (carregarSalasDoCache() == null) mostrarSalasNaUI(emptyList())
            }
        } finally {
            if (mostrarCarregamento) withContext(Dispatchers.Main) { mostrarLoadingSalas(false) }
            isLoadingSalas = false
        }
    }
    private fun salvarSalasNoCache(salas: List<Sala>) {
        val prefs = requireContext().getSharedPreferences(PREFS_SALAS_CACHE, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_SALAS_JSON, gson.toJson(salas))
            .putLong(KEY_LAST_FETCH, System.currentTimeMillis())
            .apply()
    }

    /**
     * Separa a lista completa em duas secções:
     * - salasList   → salas onde sou MEMBRO (entrei por código)  → sectionSalas  / rvSalas
     * - salasMinhas → salas que CRIEI                            → sectionSalas2 / rvSalas2
     */

    private fun mostrarSalasNaUI(salas: List<Sala>) {
        val salasMinhasLista = salas.filter {
            tiposPorSala[it.id] == "criador" || tiposPorSala[it.id] == "admin"
        }

        val salasMembro = salas.filter {
            tiposPorSala[it.id] == "membro" || tambemMembroIds.contains(it.id)  // ← novo
        }

        salasList.clear()
        salasList.addAll(salasMembro)
        if (::salaAdapter.isInitialized) salaAdapter.notifyDataSetChanged()
        view?.findViewById<View>(R.id.sectionSalas)?.visibility =
            if (salasMembro.isEmpty()) View.GONE else View.VISIBLE

        salasMinhas.clear()
        salasMinhas.addAll(salasMinhasLista)
        if (::salaAdapter2.isInitialized) salaAdapter2.notifyDataSetChanged()
        view?.findViewById<View>(R.id.sectionSalas2)?.visibility =
            if (salasMinhasLista.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun mostrarLoadingSalas(show: Boolean) {
        val progress = view?.findViewById<ProgressBar>(R.id.progressSalas)
        if (progress != null) {
            progress.isVisible = show
        } else if (show) {
            Snackbar.make(backgroundContainer, "A carregar salas...", Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun limparCacheSalas() {
        requireContext()
            .getSharedPreferences(PREFS_SALAS_CACHE, Context.MODE_PRIVATE)
            .edit().remove(KEY_SALAS_JSON).remove(KEY_LAST_FETCH).apply()
    }

    // -----------------------------------------------------------------------------------------
    // Salas – Criar
    // -----------------------------------------------------------------------------------------

    private fun mostrarDialogoCriarSala() {
        val dialogView  = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_criar_sala, null)
        val etNome      = dialogView.findViewById<EditText>(R.id.etNomeSala)
        val etClasse    = dialogView.findViewById<EditText>(R.id.etClasseSala)
        val etDescricao = dialogView.findViewById<EditText>(R.id.etDescricaoSala)
        val btnCriar    = dialogView.findViewById<Button>(R.id.btnCriar)
        val btnCancelar = dialogView.findViewById<TextView>(R.id.btnCancelar)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCancelar.setOnClickListener { dialog.dismiss() }

        btnCriar.setOnClickListener {
            val nome      = etNome.text.toString().trim()
            val classe    = etClasse.text.toString().trim()
            val descricao = etDescricao.text.toString().trim()

            if (nome.isEmpty()) {
                Toast.makeText(requireContext(), getString(R.string.digite_um_nome_para_a_sala), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (classe.isEmpty()) {
                Toast.makeText(requireContext(), getString(R.string.digite_a_classe_ex_7_classe), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnCriar.isEnabled = false
            btnCriar.text = "Criando..."

            lifecycleScope.launch {
                val result = salaManager.criarSala(nome = nome, classe = classe, descricao = descricao)

                result.onSuccess { sala ->
                    if (!isAdded) return@onSuccess
                    Toast.makeText(requireContext(), "Sala criada! Código: ${sala.codigo}", Toast.LENGTH_LONG).show()
                    mostrarCodigoSala(sala)
                    dialog.dismiss()
                    limparCacheSalas()
                    carregarMinhasSalas()
                }

                result.onFailure { erro ->
                    if (!isAdded) return@onFailure
                    Toast.makeText(requireContext(), "Erro: ${erro.message}", Toast.LENGTH_LONG).show()
                    btnCriar.isEnabled = true
                    btnCriar.text = "Criar Sala"
                }
            }
        }

        dialog.show()
    }

    private fun mostrarCodigoSala(sala: Sala) {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.sala_criada))
            .setMessage(
                "Nome: ${sala.nome}\nClasse: ${sala.classe}\n\n" +
                        "Código de Acesso:\n${sala.codigo}\n\n" +
                        "Compartilhe este código com outros professores!"
            )
            .setPositiveButton(getString(R.string.copiar_codigo)) { _, _ ->
                copiarParaClipboard(sala.codigo)
            }
            .setNegativeButton("OK", null)
            .show()
    }

    // -----------------------------------------------------------------------------------------
    // Salas – Entrar por código (CORRIGIDO: usa SalaManager para garantir SalaRef)
    // -----------------------------------------------------------------------------------------

    private fun mostrarDialogoEntrarSala() {
        val dialogView  = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_entrar_sala, null)
        val etCodigo    = dialogView.findViewById<EditText>(R.id.etCodigoSala)
        val btnEntrar   = dialogView.findViewById<Button>(R.id.btnEntrar)
        val btnCancelar = dialogView.findViewById<TextView>(R.id.btnCancelar)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCancelar.setOnClickListener { dialog.dismiss() }

        btnEntrar.setOnClickListener {
            val codigo = etCodigo.text.toString().trim().uppercase()

            if (codigo.isEmpty()) {
                Toast.makeText(requireContext(), "Digite o código", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnEntrar.isEnabled = false
            btnEntrar.text      = "Entrando..."

            lifecycleScope.launch {
                // Usa o SalaManager que cria corretamente (batch atômico):
                // salas/{salaId}/membros/{uid}     ← subcoleção
                // users/{uid}/minhasSalas/{salaId} ← SalaRef com tipo = "membro"
                // Garante que a sala aparece no RecyclerView correto (rvSalas)
                val result = salaManager.entrarNaSala(codigo)

                result.onSuccess { sala ->
                    if (!isAdded) return@onSuccess
                    Toast.makeText(
                        requireContext(),
                        "Bem-vindo à sala ${sala.nome}!",
                        Toast.LENGTH_SHORT
                    ).show()
                    dialog.dismiss()
                    limparCacheSalas()
                    carregarMinhasSalas()
                }

                result.onFailure { erro ->
                    if (!isAdded) return@onFailure
                    Toast.makeText(
                        requireContext(),
                        "Erro: ${erro.message}",
                        Toast.LENGTH_LONG
                    ).show()
                    resetBotaoEntrar(btnEntrar)
                }
            }
        }

        dialog.show()
    }

    private fun resetBotaoEntrar(btn: Button) {
        btn.isEnabled = true
        btn.text      = "Entrar"
    }

    // -----------------------------------------------------------------------------------------
    // Salas – Opções (Long Click)
    // -----------------------------------------------------------------------------------------

    private fun mostrarOpcoesSala(sala: Sala) {
        val uid = auth.currentUser?.uid ?: ""
        val ehCriador = sala.criadorId == uid
        val ehMembroTambem = tambemMembroIds.contains(sala.id)

        val opcoes = when {
            ehCriador && ehMembroTambem -> arrayOf(
                "Ver Código",
                "Informações",
                "Fazer Backup Manual",
                "Sair da Sala"
            )
            // É só criador
            ehCriador -> arrayOf(
                "Ver Código",
                "Informações",
                "Editar Sala",
                "Fazer Backup Manual",
                "Deletar Sala"
            )
            // É só membro
            else -> arrayOf(
                "Ver Código",
                "Informações",
                "Fazer Backup Manual",
                "Sair da Sala"
            )
        }

        AlertDialog.Builder(requireContext())
            .setTitle("${sala.nome} - ${sala.classe}")
            .setItems(opcoes) { _, i ->
                when {
                    ehCriador && ehMembroTambem -> when (i) {
                        0 -> mostrarCodigo(sala)
                        1 -> mostrarInfoSala(sala)
                        2 -> editarSala(sala)
                        3 -> fazerBackupManual(sala)
                        4 -> deletarSala(sala)
                        5 -> sairDaSala(sala)  // sai como membro
                    }
                    ehCriador -> when (i) {
                        0 -> mostrarCodigo(sala)
                        1 -> mostrarInfoSala(sala)
                        2 -> editarSala(sala)
                        3 -> fazerBackupManual(sala)
                        4 -> deletarSala(sala)
                    }
                    else -> when (i) {
                        0 -> mostrarCodigo(sala)
                        1 -> mostrarInfoSala(sala)
                        2 -> fazerBackupManual(sala)
                        3 -> sairDaSala(sala)
                    }
                }
            }
            .show()
    }
    private fun mostrarCodigo(sala: Sala) {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.codigo_da_sala))
            .setMessage("${sala.nome}\nClasse: ${sala.classe}\n\nCódigo:\n${sala.codigo}")
            .setPositiveButton("Copiar") { _, _ -> copiarParaClipboard(sala.codigo) }
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun mostrarInfoSala(sala: Sala) {
        AlertDialog.Builder(requireContext())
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

    // -----------------------------------------------------------------------------------------
    // Salas – Editar
    // -----------------------------------------------------------------------------------------

    private fun editarSala(sala: Sala) {
        val dialogView  = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_criar_sala, null)
        val etNome      = dialogView.findViewById<EditText>(R.id.etNomeSala)
        val etClasse    = dialogView.findViewById<EditText>(R.id.etClasseSala)
        val etDescricao = dialogView.findViewById<EditText>(R.id.etDescricaoSala)
        val btnCriar    = dialogView.findViewById<Button>(R.id.btnCriar)
        val btnCancelar = dialogView.findViewById<TextView>(R.id.btnCancelar)

        etNome.setText(sala.nome)
        etClasse.setText(sala.classe)
        etDescricao.setText(sala.descricao)
        btnCriar.text = "Salvar"

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCancelar.setOnClickListener { dialog.dismiss() }

        btnCriar.setOnClickListener {
            val nome      = etNome.text.toString().trim()
            val classe    = etClasse.text.toString().trim()
            val descricao = etDescricao.text.toString().trim()

            if (nome.isEmpty()) {
                Toast.makeText(requireContext(), getString(R.string.digite_um_nome_para_a_sala), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (classe.isEmpty()) {
                Toast.makeText(requireContext(), getString(R.string.digite_a_classe), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnCriar.isEnabled = false
            btnCriar.text      = "Salvando..."

            lifecycleScope.launch {
                val result = salaManager.editarSala(sala.id, nome, classe, descricao)

                result.onSuccess {
                    if (!isAdded) return@onSuccess
                    Toast.makeText(requireContext(), getString(R.string.sala_atualizada), Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    limparCacheSalas()
                    carregarMinhasSalas()
                }

                result.onFailure { erro ->
                    if (!isAdded) return@onFailure
                    Toast.makeText(requireContext(), "Erro: ${erro.message}", Toast.LENGTH_SHORT).show()
                    btnCriar.isEnabled = true
                    btnCriar.text      = "Salvar"
                }
            }
        }

        dialog.show()
    }

    // -----------------------------------------------------------------------------------------
    // Salas – Deletar
    // -----------------------------------------------------------------------------------------

    private fun deletarSala(sala: Sala) {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.deletar_sala))
            .setMessage("Esta ação não pode ser desfeita!\n\nDeseja deletar '${sala.nome} - ${sala.classe}'?")
            .setPositiveButton("Deletar") { _, _ ->
                lifecycleScope.launch {
                    val result = salaManager.deletarSala(sala.id)

                    result.onSuccess {
                        if (!isAdded) return@onSuccess
                        Toast.makeText(requireContext(), getString(R.string.sala_deletada), Toast.LENGTH_SHORT).show()
                        limparCacheSalas()
                        carregarMinhasSalas()
                    }

                    result.onFailure { erro ->
                        if (!isAdded) return@onFailure
                        Toast.makeText(requireContext(), "Erro: ${erro.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // -----------------------------------------------------------------------------------------
    // Salas – Sair (membro) - Atualizado para sincronização de nós
    // -----------------------------------------------------------------------------------------

    private fun sairDaSala(sala: Sala) {
        AlertDialog.Builder(requireContext())
            .setTitle("Sair da Sala")
            .setMessage("Deseja realmente sair de '${sala.nome}'?")
            .setPositiveButton("Sair") { _, _ ->
                lifecycleScope.launch {
                    // Utiliza o manager que limpa corretamente tanto o subnó do utilizador quanto o documento global da sala
                    val result = salaManager.sairDaSala(sala.id)

                    result.onSuccess {
                        if (!isAdded) return@onSuccess
                        Toast.makeText(requireContext(), "Você saiu da sala com sucesso", Toast.LENGTH_SHORT).show()
                        limparCacheSalas()
                        carregarMinhasSalas()
                    }

                    result.onFailure { erro ->
                        Log.e(TAG, "Erro ao sair da sala", erro)
                        if (!isAdded) return@onFailure
                        Toast.makeText(requireContext(), "Erro ao sair: ${erro.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // -----------------------------------------------------------------------------------------
    // Salas – Backup
    // -----------------------------------------------------------------------------------------

    private fun fazerBackupAntesDeAbrirAlunos(sala: Sala) {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.backup_da_sala))
            .setMessage(getString(R.string.deseja_fazer_backup_dos_dados_antes_de_acessar_os))
            .setPositiveButton(getString(R.string.sim_fazer_backup)) { _, _ ->
                backupManager.fazerBackupSala(
                    salaId   = sala.id,
                    salaNome = sala.nome,
                    onSucesso = { _, _ -> abrirAlunoActivity(sala) },
                    onErro    = { erro ->
                        Toast.makeText(requireContext(), "Erro no backup: $erro", Toast.LENGTH_SHORT).show()
                        AlertDialog.Builder(requireContext())
                            .setTitle(getString(R.string.erro_no_backup))
                            .setMessage(getString(R.string.o_backup_falhou_deseja_abrir_os_alunos_mesmo_assim))
                            .setPositiveButton("Sim") { _, _ -> abrirAlunoActivity(sala) }
                            .setNegativeButton("Não", null)
                            .show()
                    }
                )
            }
            .setNegativeButton(getString(R.string.nao_apenas_abrir)) { _, _ -> abrirAlunoActivity(sala) }
            .setNeutralButton("Cancelar", null)
            .show()
    }

    private fun fazerBackupManual(sala: Sala) {
        backupManager.fazerBackupSala(
            salaId   = sala.id,
            salaNome = sala.nome,
            onSucesso = { _, _ ->
                if (!isAdded) return@fazerBackupSala
                Toast.makeText(requireContext(), getString(R.string.backup_concluido_3), Toast.LENGTH_SHORT).show()
            },
            onErro = { erro ->
                if (!isAdded) return@fazerBackupSala
                Toast.makeText(requireContext(), "Erro: $erro", Toast.LENGTH_LONG).show()
            }
        )
    }

    // -----------------------------------------------------------------------------------------
    // Salas – Navegação
    // -----------------------------------------------------------------------------------------

    private fun abrirMembrosActivity(sala: Sala) {
        startActivity(
            Intent(requireContext(), MembrosActivity::class.java)
                .putExtra("SALA_ID", sala.id)
                .putExtra("SALA_NOME", sala.nome)
                .putExtra("SALA_CLASSE", sala.classe)
        )
    }

    private fun abrirAlunoActivity(sala: Sala) {
        startActivity(
            Intent(requireContext(), AlunoActivity::class.java)
                .putExtra("SALA_ID", sala.id)
                .putExtra("SALA_NOME", sala.nome)
                .putExtra("SALA_CLASSE", sala.classe)
        )
    }

    private fun abrirDisciplinasActivity(sala: Sala) {
        startActivity(
            Intent(requireContext(), DisciplinaProf::class.java)
                .putExtra("SALA_ID", sala.id)
                .putExtra("SALA_NOME", sala.nome)
                .putExtra("PROFESSOR_MODE", true)
        )
    }

    // -----------------------------------------------------------------------------------------
    // Utilitários de Sala
    // -----------------------------------------------------------------------------------------

    private fun copiarParaClipboard(texto: String) {
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Código da Sala", texto))
        Toast.makeText(requireContext(), getString(R.string.codigo_copiado_3), Toast.LENGTH_SHORT).show()
    }

    // -----------------------------------------------------------------------------------------
    // Dialogs – Turma
    // -----------------------------------------------------------------------------------------

    private fun showAddTurmaDialog() {
        val dialogView   = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_turma, null)
        val etNome       = dialogView.findViewById<TextInputEditText>(R.id.etDialogNome)
        val etDescricao  = dialogView.findViewById<TextInputEditText>(R.id.etDialogDescricao)
        val etClasse     = dialogView.findViewById<TextInputEditText>(R.id.etDialogClasse)
        val etDiretor    = dialogView.findViewById<TextInputEditText>(R.id.etDialogDiretor)
        val btnCancelar  = dialogView.findViewById<Button>(R.id.btnCancelar)
        val btnAdicionar = dialogView.findViewById<TextView>(R.id.btnAdicionar)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(false)
            .create()

        btnCancelar.setOnClickListener { dialog.dismiss() }

        btnAdicionar.setOnClickListener {
            val nome      = etNome.text.toString().trim()
            val descricao = etDescricao.text.toString().trim()
            val classe    = etClasse.text.toString().trim()
            val diretor   = etDiretor.text.toString().trim()

            if (nome.isEmpty())   { etNome.error = "Informe o nome";    return@setOnClickListener }
            if (classe.isEmpty()) { etClasse.error = "Informe a classe"; return@setOnClickListener }

            btnAdicionar.isEnabled = false
            btnAdicionar.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(requireContext(), R.color.color_divider))
            btnAdicionar.text = "Adicionando..."

            addTurma(nome, descricao, classe, diretor) { success ->
                if (success) {
                    dialog.dismiss()
                } else {
                    btnAdicionar.isEnabled = true
                    btnAdicionar.backgroundTintList = ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.color_primary))
                    btnAdicionar.text = "Adicionar"
                }
            }
        }

        dialog.show()
    }

    private fun showEditTurmaDialog(turma: Turma) {
        val view        = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_edit_turma, null)
        val etNome      = view.findViewById<EditText>(R.id.etNomeTurma).also      { it.setText(turma.nome) }
        val etDescricao = view.findViewById<EditText>(R.id.etDescricaoTurma).also { it.setText(turma.descricao) }
        val etClasse    = view.findViewById<EditText>(R.id.etClasseTurma).also    { it.setText(turma.classe) }
        val etDiretor   = view.findViewById<EditText>(R.id.etDiretorTurma).also   { it.setText(turma.diretor) }
        AlertDialog.Builder(requireContext())
            .setTitle("Editar Turma")
            .setView(view)
            .setPositiveButton("Salvar") { _, _ ->
                val novoNome = etNome.text.toString().trim()
                if (novoNome.isBlank()) {
                    Toast.makeText(requireContext(), "Nome nao pode estar vazio", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        turmaRepository.updateTurma(turma.copy(
                            nome      = novoNome,
                            descricao = etDescricao.text.toString().trim(),
                            classe    = etClasse.text.toString().trim(),
                            diretor   = etDiretor.text.toString().trim()
                        ))
                        withContext(Dispatchers.Main) { if (!isAdded) return@withContext; loadTurmas() }
                    } catch (e: CancellationException) { /* silencioso */ }
                    catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            if (!isAdded) return@withContext
                            Toast.makeText(requireContext(), "Erro ao atualizar", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showTurmaOptionsDialog(turma: Turma) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_turma_options, null)
        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        dialogView.findViewById<TextView>(R.id.txt_nome_turma).text = turma.nome

        dialogView.findViewById<LinearLayout>(R.id.option_editar)
            .setOnClickListener { dialog.dismiss(); showEditTurmaDialog(turma) }

        dialogView.findViewById<LinearLayout>(R.id.option_mudar_cor)
            .setOnClickListener { dialog.dismiss(); showChangeTurmaColorDialog(turma) }

        dialogView.findViewById<LinearLayout?>(R.id.option_copiar_codigo)
            ?.setOnClickListener { dialog.dismiss(); copiarCodigoTurma(turma) }

        dialogView.findViewById<LinearLayout?>(R.id.option_gerir_online)
            ?.setOnClickListener { dialog.dismiss(); mostrarDialogoGerirOnline(turma) }

        dialogView.findViewById<LinearLayout>(R.id.option_excluir)
            .setOnClickListener { dialog.dismiss(); showDeleteTurmaDialog(turma) }

        dialogView.findViewById<TextView>(R.id.btnCancelar)
            .setOnClickListener { dialog.dismiss() }

        dialog.show()
    }

    private fun mostrarDialogoGerirOnline(turma: Turma) {
        AlertDialog.Builder(requireContext(), R.style.CustomAlertDialog)
            .setTitle("Gerir Online")
            .setMessage("Tem certeza que deseja publicar esta turma online? Os Colegas poderão acessá-la através da sua escola.")
            .setPositiveButton("Publicar") { _, _ -> publicarTurmaOnline(turma) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun publicarTurmaOnline(turma: Turma) {
        val manager = TurmaOnlineManager(
            context     = requireContext(),
            appDatabase = AppDatabase.getDatabase(requireContext()),
            alunoHelper = AlunoHelper(requireContext())
        )
        manager.publicarTurma(
            turma     = turma,
            onSucesso = { codigoSala ->
                if (!isAdded) return@publicarTurma
                mostrarDialogoSucesso(codigoSala)
                limparCacheSalas()
                carregarMinhasSalas()
            },
            onErro = { mensagem ->
                if (!isAdded) return@publicarTurma
                mostrarDialogoErro(mensagem)
            }
        )
    }

    private fun mostrarDialogoSucesso(codigoSala: String) {
        AlertDialog.Builder(requireContext(), R.style.CustomAlertDialog)
            .setTitle("Sucesso")
            .setMessage("Turma publicada com sucesso")
            .setPositiveButton("Copiar Código") { _, _ -> copiarParaClipboard(codigoSala) }
            .setNeutralButton("Fechar", null)
            .show()
    }

    private fun mostrarDialogoErro(mensagem: String) {
        AlertDialog.Builder(requireContext(), R.style.CustomAlertDialog)
            .setTitle("Erro")
            .setMessage(mensagem)
            .setPositiveButton("Fechar", null)
            .show()
    }

    private fun showChangeTurmaColorDialog(turma: Turma) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_change_color, null)
        val dialog = AlertDialog.Builder(requireContext()).setView(dialogView).setCancelable(true).create()
        dialogView.findViewById<TextView>(R.id.txt_nome_turma).text = turma.nome
        mapOf(
            R.id.c1 to "bottom_nav_glow",
            R.id.c2 to "bg_modern_item",
            R.id.c3 to "stp3",
            R.id.c4 to "stb",
            R.id.c5 to "option_item_bg",
            R.id.c6 to "option_item_bg_dark",
            R.id.c7 to "rounded_white_bg",
            R.id.c8 to "header"
        ).forEach { (id, cor) ->
            dialogView.findViewById<LinearLayout>(id).setOnClickListener {
                updateTurmaColor(turma.copy(cor = cor))
                dialog.dismiss()
            }
        }
        dialogView.findViewById<TextView>(R.id.btnCancelar).setOnClickListener { dialog.dismiss() }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showDeleteTurmaDialog(turma: Turma) {
        val dialogView = layoutInflater.inflate(R.layout.apagar_turma, null)
        val dialog = AlertDialog.Builder(requireContext()).setView(dialogView).setCancelable(true).create()
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        dialogView.findViewById<LinearLayout>(R.id.containerDelete)
            .setBackgroundResource(if (isDark) R.drawable.option_item_bg_dark else R.drawable.option_item_bg)
        dialogView.findViewById<TextView>(R.id.txt_mensagem).text = "Deseja realmente excluir a turma '${turma.nome}'?"
        dialogView.findViewById<TextView>(R.id.btnCancelar).setOnClickListener { dialog.dismiss() }
        dialogView.findViewById<TextView>(R.id.btnExcluir).setOnClickListener  { deleteTurma(turma); dialog.dismiss() }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    // -----------------------------------------------------------------------------------------
    // Dialog – PRO
    // -----------------------------------------------------------------------------------------

    private fun verificarStatusProEExecutar(acao: () -> Unit) {
        val email = FirebaseAuth.getInstance().currentUser?.email ?: return
        ProStatusChecker.isPro(email) { isPro ->
            if (isPro) acao() else mostrarDialogoPro(0)
        }
    }

    private fun mostrarDialogoPro(partilhasAtuais: Int) {
        val view         = layoutInflater.inflate(R.layout.dialog_pro, null)
        val btnSerPro    = view.findViewById<AppCompatButton>(R.id.btnSerPro) ?: return
        val editSmsTexto = view.findViewById<EditText>(R.id.edit_sms_texto) ?: return

        val dialog = AlertDialog.Builder(requireContext()).setView(view).setCancelable(true).create()

        btnSerPro.setOnClickListener {
            val smsTexto = editSmsTexto.text.toString().trim()
            if (smsTexto.isEmpty()) {
                Toast.makeText(requireContext(), "Cole a mensagem do M-Pesa ou e-Mola", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            btnSerPro.isEnabled = false
            btnSerPro.text = "Enviando..."

            val user = FirebaseAuth.getInstance().currentUser
            if (user == null) {
                Toast.makeText(requireContext(), "Precisa estar autenticado", Toast.LENGTH_SHORT).show()
                btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                return@setOnClickListener
            }

            val tipoPagamento = when {
                smsTexto.contains("ID da transacao", ignoreCase = true) -> "emola"
                smsTexto.contains("Confirmado",       ignoreCase = true) -> "mpesa"
                else -> {
                    Toast.makeText(requireContext(), "Mensagem invalida. Use M-Pesa ou e-Mola", Toast.LENGTH_LONG).show()
                    btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                    return@setOnClickListener
                }
            }

            val valorRegex = Regex("""(\d+(?:\.\d+)?)MT""")
            val valor = valorRegex.findAll(smsTexto)
                .map { it.groupValues[1].toDoubleOrNull() ?: 0.0 }
                .filter { it > 1.0 }.firstOrNull()

            if (valor == null) {
                Toast.makeText(requireContext(), "Nao foi possivel extrair o valor.", Toast.LENGTH_LONG).show()
                btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                return@setOnClickListener
            }

            val (plano, partilhas) = when {
                valor in 24.0..26.0     -> Pair("Mensal", 5)
                valor in 199.0..201.0   -> Pair("Mensal", 20)
                valor in 249.0..251.0   -> Pair("Anual", 5)
                valor in 1999.0..2001.0 -> Pair("Anual", 20)
                else -> {
                    Toast.makeText(requireContext(), "Valor invalido. Use 25MT, 200MT, 250MT ou 2000MT", Toast.LENGTH_LONG).show()
                    btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                    return@setOnClickListener
                }
            }

            val codigoTransacao =
                Regex("""Confirmado\s+([A-Z0-9]+)""").find(smsTexto)?.groupValues?.get(1)
                    ?: Regex("""ID da transacao\s+([A-Z0-9.]+)""").find(smsTexto)?.groupValues?.get(1)

            if (codigoTransacao == null) {
                Toast.makeText(requireContext(), "Nao foi possivel extrair o codigo.", Toast.LENGTH_LONG).show()
                btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                return@setOnClickListener
            }

            val ref = FirebaseDatabase.getInstance().getReference("pagantes_professores")
            ref.orderByChild("codigo_transacao").equalTo(codigoTransacao)
                .addListenerForSingleValueEvent(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        if (snapshot.exists()) {
                            Toast.makeText(requireContext(), "Este codigo ja foi utilizado.", Toast.LENGTH_LONG).show()
                            btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"; return
                        }
                        val calendar       = Calendar.getInstance()
                        val sdf            = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                        val dataEnvio      = sdf.format(calendar.time)
                        val timestampEnvio = calendar.timeInMillis
                        val diasExpiracao  = if (plano == "Anual") 365 else 30
                        calendar.add(Calendar.DAY_OF_YEAR, diasExpiracao)
                        val dataExpiracao      = sdf.format(calendar.time)
                        val timestampExpiracao = calendar.timeInMillis

                        val dadosPagamento = hashMapOf(
                            "email_usuario"       to (user.email ?: ""),
                            "codigo_transacao"    to codigoTransacao,
                            "tipo_pagamento"      to tipoPagamento,
                            "valor"               to valor,
                            "plano"               to plano,
                            "partilhas"           to partilhas,
                            "dias_validade"       to diasExpiracao,
                            "sms_completo"        to smsTexto,
                            "status"              to "pendente",
                            "data_envio"          to dataEnvio,
                            "data_expiracao"      to dataExpiracao,
                            "timestamp_envio"     to timestampEnvio,
                            "timestamp_expiracao" to timestampExpiracao,
                            "data_validacao"      to "",
                            "timestamp_validacao" to 0
                        )

                        ref.push().setValue(dadosPagamento)
                            .addOnSuccessListener {
                                if (!isAdded) return@addOnSuccessListener
                                dialog.dismiss()
                                Toast.makeText(requireContext(), "Enviado! Aguarde a validacao.", Toast.LENGTH_LONG).show()
                            }
                            .addOnFailureListener { e ->
                                if (!isAdded) return@addOnFailureListener
                                Toast.makeText(requireContext(), "Erro ao enviar: ${e.message}", Toast.LENGTH_LONG).show()
                                btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                            }
                    }
                    override fun onCancelled(error: DatabaseError) {
                        if (!isAdded) return
                        Toast.makeText(requireContext(), "Erro: ${error.message}", Toast.LENGTH_SHORT).show()
                        btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                    }
                })
        }
        dialog.show()
    }

    // -----------------------------------------------------------------------------------------
    // Backup
    // -----------------------------------------------------------------------------------------

    private fun verificarBackupFirebase() {
        if (temInternet()) mainActivity?.backupManager?.mostrarDialogoRestaurar { loadTurmas() }
    }

    private fun verificarBackupDrive() {
        if (temInternet()) mainActivity?.backupManager?.mostrarDialogoRestaurarDrive { loadTurmas() }
    }

    // -----------------------------------------------------------------------------------------
    // Menu / Popup
    // -----------------------------------------------------------------------------------------

    private fun showAvatarPopupMenu(view: View) {
        val popupMenu = PopupMenu(requireContext(), view)
        popupMenu.menuInflater.inflate(R.menu.menu_avatar, popupMenu.menu)
        try {
            val field = PopupMenu::class.java.getDeclaredField("mPopup")
            field.isAccessible = true
            field.get(popupMenu).javaClass
                .getDeclaredMethod("setForceShowIcon", Boolean::class.java)
                .invoke(field.get(popupMenu), true)
        } catch (e: Exception) {
            Log.e(TAG, "Erro icones menu", e)
        }
        popupMenu.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.firebase        -> { verificarStatusProEExecutar { verificarBackupFirebase() }; true }
                R.id.drive           -> { mostrarMenuSalas(); true }
                R.id.menu_mudar_foto -> { startActivity(Intent(requireContext(), Feed::class.java)); true }
                R.id.Plano           -> {
                    startActivity(Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://drive.google.com/file/d/19SgjytWxY5MiYbKHhm2XphIPAKybQsKR/view?usp=drivesdk")))
                    true
                }
                R.id.cliente         -> { showContactBottomSheet(); true }
                else                 -> false
            }
        }
        popupMenu.show()
    }

    private fun mostrarMenuSalas() {
        val opcoes = arrayOf("Criar Sala", "Entrar por Código")
        AlertDialog.Builder(requireContext())
            .setTitle("Salas Online")
            .setItems(opcoes) { _, i ->
                when (i) {
                    0 -> mostrarDialogoCriarSala()
                    1 -> mostrarDialogoEntrarSala()
                }
            }
            .show()
    }

    // -----------------------------------------------------------------------------------------
    // Contact Bottom Sheet
    // -----------------------------------------------------------------------------------------

    fun showContactBottomSheet() {
        val dialog = BottomSheetDialog(requireContext(), R.style.ModernBottomSheet)
        val view   = layoutInflater.inflate(R.layout.bottom_sheet_contacts, null)
        dialog.setContentView(view)
        view.findViewById<LinearLayout>(R.id.itemPhone).setOnClickListener {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:258849431020")))
            dialog.dismiss()
        }
        view.findViewById<LinearLayout>(R.id.itemWhatsApp).setOnClickListener {
            val url = "https://wa.me/258849431020?text=${Uri.encode("Ola! Gostaria de mais informacoes.")}"
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            dialog.dismiss()
        }
        dialog.show()
    }

    // -----------------------------------------------------------------------------------------
    // Banner
    // -----------------------------------------------------------------------------------------

    fun configurarBanner(view: View, context: Context) {
        val prefs     = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val banner    = view.findViewById<LinearLayout>(R.id.bannerDicas)
        val btnFechar = view.findViewById<ImageView>(R.id.btnFecharBanner)
        if (prefs.getBoolean(KEY_BANNER_VISTO, false)) { banner.visibility = View.GONE; return }
        banner.visibility = View.VISIBLE
        btnFechar.setOnClickListener {
            banner.animate().alpha(0f).translationY(-20f).setDuration(220).withEndAction {
                banner.visibility = View.GONE
                prefs.edit().putBoolean(KEY_BANNER_VISTO, true).apply()
            }.start()
        }
    }

    // -----------------------------------------------------------------------------------------
    // Tutorial
    // -----------------------------------------------------------------------------------------

    private fun shouldShowTutorial(): Boolean =
        !requireContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_TUTORIAL_SHOWN, false) && turmaList.isEmpty()

    private fun showFabTutorial() {
        try {
            MaterialTapTargetPrompt.Builder(requireActivity())
                .setTarget(fabAddTurma)
                .setPrimaryText(getString(R.string.turma))
                .setSecondaryText(getString(R.string.turmad))
                .setBackButtonDismissEnabled(true)
                .setPromptStateChangeListener { _, state ->
                    if (state == MaterialTapTargetPrompt.STATE_FOCAL_PRESSED ||
                        state == MaterialTapTargetPrompt.STATE_NON_FOCAL_PRESSED) {
                        requireContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                            .edit().putBoolean(KEY_TUTORIAL_SHOWN, true).apply()
                    }
                }.show()
        } catch (e: Exception) {
            Log.e(TAG, "Erro tutorial", e)
        }
    }

    // -----------------------------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------------------------

    private fun customizeInputFields(vararg fields: TextInputEditText) {
        fields.forEach { et ->
            et.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_light))
            et.setHintTextColor(ContextCompat.getColor(requireContext(), R.color.text_light))
            val parent = et.parent.parent
            if (parent is TextInputLayout) {
                parent.setBoxStrokeColorStateList(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.text_light)))
                parent.setHintTextColor(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.text_light)))
            }
        }
    }

    private fun temInternet(): Boolean {
        val cm = requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        return cm.activeNetworkInfo?.isConnected == true
    }
}
s
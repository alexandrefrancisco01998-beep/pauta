package com.ap.pautaa.repositorio

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.ActivityOptionsCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.MainActivityHelper
import com.ap.pautaa.R
import com.ap.pautaa.configuracoes.BaseActivity
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resumeWithException

class TodosProfessoresActivity : BaseActivity() {

    //  Views principais
    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var shimmerLayout: ShimmerFrameLayout
    private lateinit var btnBack: ImageView
    private lateinit var composeSearch: ComposeView

    // Query atual da pesquisa (substitui edtSearch.text)
    private var searchQuery: String = ""
    private var isSearchFocused: Boolean = false
    private val clearFocusTrigger = mutableStateOf(0)

    //  Firebase
    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase
    private lateinit var firestore: FirebaseFirestore

    //  Dados
    private val professoresList = mutableListOf<Professor>()
    private val followingIds    = mutableSetOf<String>()

    //  Presença online (lista principal)
    private val onlineStatusMap = mutableMapOf<String, Boolean>()
    private val statusListeners = mutableMapOf<String, ValueEventListener>()

    //  Presença online (carrossel de ativos)
    private var ativosStatusListener: ValueEventListener? = null

    //  Adapters
    private lateinit var adapter: ProfessoresListAdapter
    private lateinit var ativosAdapter: ProfessoresAtivosAdapter
    private lateinit var headerAdapter: HeaderCarrosselAdapter

    private lateinit var mainActivityHelper: MainActivityHelper

    //  Jobs
    private var loadJob: Job? = null
    private var searchJob: Job? = null

    //  Constantes
    companion object {
        private const val PREFS_NAME           = "professores_cache"
        private const val KEY_PROFESSORES      = "todos_professores"
        private const val KEY_TIMESTAMP        = "timestamp_"
        private const val CACHE_DURATION       = 15 * 60 * 1000L
        private const val SEARCH_DEBOUNCE      = 300L
        private const val MAX_ONLINE_LISTENERS = 50
        private const val MAX_ATIVOS_CARDS     = 10
        private const val MAX_LIST_SIZE         = 50

        /**
         * Tempo máximo desde lastActive para considerar alguém no carrossel
         * de "ativos recentemente". Apenas utilizadores com isOnline=true OU
         * com lastActive nos últimos 30 minutos aparecem no carrossel.
         *
         * ANTES era 2 horas — causava falsos "ativos" durante horas.
         */
        private const val ATIVO_THRESHOLD_MS   = 30 * 60 * 1000L  // 30 minutos
    }

    // =========================================================================
    // LIFECYCLE
    // =========================================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_todos_professores)

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightMode()

        initializeFirebase()
        initializeViews()
        setupAdapters()
        setupListeners()

        loadAllProfessores()
    }

    override fun onResume() {
        super.onResume()
        val currentUserId = auth.currentUser?.uid
        if (currentUserId != null && professoresList.isNotEmpty()) {
            refreshSingleProfessor(currentUserId)
        }
        ProfileRedirectHelper.verificarPerfilCompleto(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        loadJob?.cancel()
        searchJob?.cancel()
        adapter.destroy()

        removerListenersOnline()
        removerListenerAtivos()
    }

    // =========================================================================
    // INICIALIZAÇÃO
    // =========================================================================

    private fun initializeFirebase() {
        auth      = FirebaseAuth.getInstance()
        database  = FirebaseDatabase.getInstance()
        firestore = FirebaseFirestore.getInstance()
        mainActivityHelper = MainActivityHelper(this)
    }

    private fun initializeViews() {
        recyclerView = findViewById(R.id.recycler_professores)
        progressBar  = findViewById(R.id.progress_bar)
        btnBack       = findViewById(R.id.btn_back)
        composeSearch = findViewById(R.id.compose_search)

        shimmerLayout = findViewById(R.id.shimmerLayout)
    }

    private fun setupAdapters() {
        adapter = ProfessoresListAdapter(
            onProfessorClick = ::onProfessorClick,
            onFollowClick    = ::onFollowButtonClick,
            showFollowButton = true,
            currentUserId    = auth.currentUser?.uid,
            lifecycleScope   = lifecycleScope
        )

        ativosAdapter = ProfessoresAtivosAdapter(
            currentUserId    = auth.currentUser?.uid,
            onProfessorClick = ::onProfessorClick,
            onConectarClick  = ::onFollowButtonClick
        )

        headerAdapter = HeaderCarrosselAdapter(ativosAdapter)

        recyclerView.apply {
            layoutManager = LinearLayoutManager(this@TodosProfessoresActivity)
            setHasFixedSize(false)
            itemAnimator?.changeDuration = 0
            adapter = ConcatAdapter(
                ConcatAdapter.Config.Builder()
                    .setIsolateViewTypes(true)
                    .build(),
                headerAdapter,
                this@TodosProfessoresActivity.adapter
            )
        }
    }

    // =========================================================================
    // LISTENERS DE UI
    // =========================================================================

    private fun setupListeners() {
        btnBack.setOnClickListener {
            if (isSearchFocused) clearFocusTrigger.value++ else finish()
        }

        setupSearch()
    }

    private fun setupSearch() {
        composeSearch.setContent {
            var query by mutableStateOf(searchQuery)

            SearchBarGoogleStyle(
                query = query,
                onQueryChange = { newQuery ->
                    query = newQuery
                    onSearchQueryChanged(newQuery)
                },
                onClear = {
                    query = ""
                    onSearchQueryChanged("")
                },
                onShareClick = { mainActivityHelper.mostrarModalNome() },
                onFocusChanged = { focused -> onSearchFocusChanged(focused) },
                clearFocusSignal = clearFocusTrigger.value,
                placeholder = getString(R.string.encontre_seu_colega)
            )
        }
    }

    private fun onSearchFocusChanged(focused: Boolean) {
        isSearchFocused = focused
        btnBack.visibility = if (focused) View.VISIBLE else View.GONE

        if (focused && searchQuery.isEmpty()) {
            showFollowingShortcut()
        } else if (!focused) {
            filterProfessores(searchQuery)
        }
    }

    private fun showFollowingShortcut() {
        val seguindo = professoresList
            .filter { it.isFollowing }
            .take(MAX_LIST_SIZE)
        updateUI(seguindo)
    }

    private fun onSearchQueryChanged(rawQuery: String) {
        val query = rawQuery.trim()
        searchQuery = query

        searchJob?.cancel()
        searchJob = lifecycleScope.launch {
            delay(SEARCH_DEBOUNCE)
            if (query.isEmpty() && isSearchFocused) {
                showFollowingShortcut()
            } else {
                filterProfessores(query)
            }
        }
    }

    // =========================================================================
    // FILTRO E UI
    // =========================================================================

    private fun filterProfessores(query: String) {
        if (query.isEmpty()) {
            // Lista geral: apenas quem o utilizador NÃO segue, máximo 50
            val naoSeguidos = professoresList
                .filter { !it.isFollowing }
                .take(MAX_LIST_SIZE)
            updateUI(naoSeguidos)
        } else {
            // Durante a pesquisa mostra todos (seguidos e não-seguidos) que batem
            val filtered = professoresList.filter { p ->
                p.name.contains(query, ignoreCase = true) ||
                        p.specialty.contains(query, ignoreCase = true)
            }
            updateUI(filtered)
        }
    }

    private fun updateUI(list: List<Professor>) {

        val lm          = recyclerView.layoutManager as? LinearLayoutManager
        val scrollState = lm?.onSaveInstanceState()

        adapter.submitList(list.map { it.copy() }) {
            scrollState?.let { lm.onRestoreInstanceState(it) }
        }
    }



    private fun showLoading(show: Boolean) {
        if (show) {
            shimmerLayout.startShimmer()
            shimmerLayout.visibility = View.VISIBLE
            recyclerView.visibility  = View.GONE
        } else {
            shimmerLayout.stopShimmer()
            shimmerLayout.visibility = View.GONE
            recyclerView.visibility  = View.VISIBLE
        }
        progressBar.visibility = View.GONE // já não precisas do ProgressBar
    }

    private fun showAtivos(lista: List<Professor>) {
        // FIX: aplica followingIds antes de submeter ao carrossel
        // Garante que pessoas seguidas há muito tempo aparecem com "Seguindo"
        val listaComFollow = lista.map { prof ->
            if (prof.id in followingIds && !prof.isFollowing) {
                prof.also { it.isFollowing = true }
            } else {
                prof
            }
        }
        ativosAdapter.submitList(listaComFollow)
        headerAdapter.esconderShimmer(listaVazia = listaComFollow.isEmpty())
    }

    // =========================================================================
    // CARREGAR PROFESSORES
    // =========================================================================

    private fun loadAllProfessores() {
        val currentUserId = auth.currentUser?.uid
        if (currentUserId == null) {
            Toast.makeText(this, getString(R.string.erro_usuario_nao_autenticado), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadJob?.cancel()

        loadJob = lifecycleScope.launch {
            try {
                val cachedData = withContext(Dispatchers.IO) { loadFromCache() }

                if (cachedData.isNotEmpty() && !isCacheExpired()) {
                    professoresList.clear()
                    professoresList.addAll(cachedData)
                    sortProfessoresWithFollowingFirst()
                    loadFollowingStatus()
                } else {
                    showLoading(true)
                }

                loadFromFirestore(currentUserId)

            } catch (e: CancellationException) {
                // silencioso
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { handleLoadError(e) }
            }
        }
    }

    private suspend fun loadFromFirestore(currentUserId: String) = withContext(Dispatchers.IO) {
        try {
            val documents = firestore.collection("users").get().await()

            val newList = documents.mapNotNull { document ->
                val userId = document.id
                if (userId == currentUserId) return@mapNotNull null

                Professor(
                    id             = userId,
                    name           = document.getString("name")      ?: getString(R.string.usuario_padrao),
                    specialty      = document.getString("specialty") ?: getString(R.string.especialidade_padrao),
                    photoUrl       = document.getString("photoUrl")  ?: getString(R.string.photo_url_padrao),
                    email          = document.getString("email")     ?: getString(R.string.email_padrao),
                    role           = document.getString("role")      ?: getString(R.string.professor_padrao),
                    followersCount = document.getLong("followersCount")?.toInt()  ?: 0,
                    materiaisCount = document.getLong("materiaisCount")?.toInt()  ?: 0,
                    dicasCount     = document.getLong("dicasCount")?.toInt()      ?: 0,
                    recursosCount  = document.getLong("recursosCount")?.toInt()   ?: 0,
                    isFollowing    = false
                )
            }

            withContext(Dispatchers.Main) {
                professoresList.clear()
                professoresList.addAll(newList)
                saveToCache(newList)
                loadFollowingStatus()
            }

        } catch (e: Exception) {
            withContext(Dispatchers.Main) { handleLoadError(e) }
        }
    }

    private fun loadFollowingStatus() {
        val currentUserId = auth.currentUser?.uid ?: return

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val snapshot = database.getReference("users")
                    .child(currentUserId).child("following").get().await()

                val following = mutableSetOf<String>()
                snapshot.children.forEach { child -> child.key?.let { following.add(it) } }

                withContext(Dispatchers.Main) {
                    followingIds.clear()
                    followingIds.addAll(following)
                    professoresList.forEach { it.isFollowing = followingIds.contains(it.id) }
                    finalizarCarregamento()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) { finalizarCarregamento() }
            }
        }
    }

    private fun finalizarCarregamento() {
        showLoading(false)
        sortProfessoresWithFollowingFirst()
        updateUI(professoresList)

        observarStatusOnline(professoresList.take(MAX_ONLINE_LISTENERS))
        observarAtivosOnline()
    }

    /**
     * Ordena a lista principal:
     *  1º — quem o utilizador NÃO segue (aparecem primeiro na lista geral)
     *  2º — ordem por followersCount DESC (mais populares primeiro, sem alfabeto)
     * Os seguidos ficam no fim, também por popularidade.
     */
    private fun sortProfessoresWithFollowingFirst() {
        professoresList.sortWith(
            compareBy<Professor> { it.isFollowing }   // não-seguidos primeiro (false < true)
                .thenByDescending { it.followersCount } // mais populares primeiro
        )
    }


    private fun handleLoadError(e: Exception) {
        showLoading(false)
        headerAdapter.esconderShimmer(listaVazia = true)

        val cachedData = loadFromCache()
        if (cachedData.isNotEmpty()) {
            professoresList.clear()
            professoresList.addAll(cachedData)
            sortProfessoresWithFollowingFirst()
            updateUI(professoresList)
            Toast.makeText(this, getString(R.string.modo_offline), Toast.LENGTH_SHORT).show()
        } else {
            showLoading(false)
            updateUI(emptyList())
            Toast.makeText(this, getString(R.string.erro_carregar_professores), Toast.LENGTH_SHORT).show()
        }
    }

    // =========================================================================
    // PRESENÇA ONLINE — LISTA PRINCIPAL (top 50, listener por professor)
    // =========================================================================

    private fun observarStatusOnline(lista: List<Professor>) {
        removerListenersOnline()

        lista.forEach { professor ->
            // FIX: escuta o nó completo "status/{id}" para ter acesso a isOnline E lastActive
            val ref = database.getReference("status/${professor.id}")

            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    // Lê isOnline diretamente do servidor — fonte única de verdade
                    val isOnline = snapshot.child("isOnline")
                        .getValue(Boolean::class.java) ?: false

                    if (onlineStatusMap[professor.id] != isOnline) {
                        onlineStatusMap[professor.id] = isOnline

                        // Atualiza o objeto na lista principal SEM mutar o original partilhado
                        // (a lista de adapters usa .copy(), por isso a mutação aqui é segura
                        //  mas apenas para o campo isOnline que é usado nos listeners)
                        professoresList.find { it.id == professor.id }?.isOnline = isOnline

                        adapter.updateFollowStatus(professor.id, isOnline)
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            }

            ref.addValueEventListener(listener)
            statusListeners[professor.id] = listener
        }
    }

    private fun removerListenersOnline() {
        statusListeners.forEach { (userId, listener) ->
            database.getReference("status/$userId").removeEventListener(listener)
        }
        statusListeners.clear()
        onlineStatusMap.clear()
    }

    // =========================================================================
    // PRESENÇA ONLINE — CARROSSEL DE ATIVOS
    // =========================================================================
    private fun observarAtivosOnline() {
        removerListenerAtivos()

        val statusRef = database.getReference("status")

        ativosStatusListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val agora = System.currentTimeMillis()

                // Mapa userId → (isOnline, lastActive) para uso rápido abaixo
                data class StatusEntry(val isOnline: Boolean, val lastActive: Long)
                val statusMap = mutableMapOf<String, StatusEntry>()

                snapshot.children.forEach { userSnap ->
                    val userId     = userSnap.key ?: return@forEach
                    val isOnline   = userSnap.child("isOnline").getValue(Boolean::class.java) ?: false
                    val lastActive = userSnap.child("lastActive").getValue(Long::class.java) ?: 0L
                    statusMap[userId] = StatusEntry(isOnline, lastActive)
                }

                // Filtra ativos (online agora OU ativo nas últimas 2h)
                val idsAtivos = statusMap
                    .filter { (_, s) -> s.isOnline || (agora - s.lastActive) < ATIVO_THRESHOLD_MS }
                    .keys

                val ativosLista = professoresList
                    .filter { it.id in idsAtivos }
                    .map { professor ->
                        val entry = statusMap[professor.id]
                        professor.isOnline    = entry?.isOnline   ?: false
                        professor.lastActive  = entry?.lastActive ?: 0L
                        professor
                    }
                    .sortedWith(compareBy<Professor> { !it.isOnline }.thenBy { it.name.lowercase() })
                    .take(MAX_ATIVOS_CARDS)

                // Atualiza o adapter do carrossel com isOnline + lastActive
                ativosLista.forEach { professor ->
                    val entry = statusMap[professor.id]
                    ativosAdapter.updateOnlineStatus(
                        userId       = professor.id,
                        isOnline     = professor.isOnline,
                        lastActiveMs = entry?.lastActive ?: 0L
                    )

                    // Atualiza também a lista principal
                    if (onlineStatusMap[professor.id] != professor.isOnline) {
                        onlineStatusMap[professor.id] = professor.isOnline
                        adapter.updateFollowStatus(professor.id, professor.isOnline)
                    }
                }

                showAtivos(ativosLista)
            }

            override fun onCancelled(error: DatabaseError) {
                headerAdapter.esconderShimmer(listaVazia = true)
            }
        }

        statusRef.addValueEventListener(ativosStatusListener!!)
    }

    private fun removerListenerAtivos() {
        ativosStatusListener?.let {
            database.getReference("status").removeEventListener(it)
            ativosStatusListener = null
        }
    }

    // =========================================================================
    // FOLLOW / UNFOLLOW
    // =========================================================================

    private fun onFollowButtonClick(professor: Professor) {
        val currentUserId = auth.currentUser?.uid ?: return

        lifecycleScope.launch {
            try {
                if (professor.isFollowing) unfollowProfessor(currentUserId, professor.id)
                else followProfessor(currentUserId, professor.id)
            } catch (e: Exception) {
                Toast.makeText(this@TodosProfessoresActivity,
                    getString(R.string.erro_follow_prefix) + e.message,
                    Toast.LENGTH_SHORT).show()
            }
        }
    }

    private suspend fun followProfessor(currentUserId: String, targetUserId: String) =
        withContext(Dispatchers.IO) {
            val updates = hashMapOf<String, Any>(
                "users/$currentUserId/following/$targetUserId" to true,
                "users/$targetUserId/followers/$currentUserId" to true
            )
            database.reference.updateChildren(updates).await()

            withContext(Dispatchers.Main) {
                updateLocalFollowStatus(targetUserId, true, 1)
                updateFirestoreFollowCount(targetUserId, 1)
                Toast.makeText(this@TodosProfessoresActivity,
                    getString(R.string.seguindo),
                    Toast.LENGTH_SHORT).show()
            }
        }

    private suspend fun unfollowProfessor(currentUserId: String, targetUserId: String) =
        withContext(Dispatchers.IO) {
            database.reference.child("users").child(currentUserId)
                .child("following").child(targetUserId).removeValue().await()
            database.reference.child("users").child(targetUserId)
                .child("followers").child(currentUserId).removeValue().await()

            withContext(Dispatchers.Main) {
                updateLocalFollowStatus(targetUserId, false, -1)
                updateFirestoreFollowCount(targetUserId, -1)
                Toast.makeText(this@TodosProfessoresActivity,
                    getString(R.string.deixou_de_seguir),
                    Toast.LENGTH_SHORT).show()
            }
        }

    private fun updateLocalFollowStatus(userId: String, isFollowing: Boolean, followDelta: Int) {
        professoresList.find { it.id == userId }?.let { professor ->
            professor.isFollowing    = isFollowing
            professor.followersCount = maxOf(0, professor.followersCount + followDelta)
        }
        if (isFollowing) followingIds.add(userId) else followingIds.remove(userId)

        adapter.updateFollowStatus(userId, isFollowing)

        // FIX: usa updateFollowStatus do ativosAdapter (com payload + set local)
        // em vez de mutar currentList diretamente e chamar notifyItemChanged sem payload
        ativosAdapter.updateFollowStatus(userId, isFollowing)

        saveToCache(professoresList)
    }

    private fun updateFirestoreFollowCount(userId: String, delta: Int) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val doc      = firestore.collection("users").document(userId).get().await()
                val newCount = maxOf(0, (doc.getLong("followersCount")?.toInt() ?: 0) + delta)
                firestore.collection("users").document(userId)
                    .update("followersCount", newCount).await()
            } catch (e: Exception) {}
        }
    }

    // =========================================================================
    // CLICK NO PROFESSOR
    // =========================================================================

    private fun onProfessorClick(professor: Professor, sharedImage: ShapeableImageView) {
        // Próprio perfil: sem transição de imagem, é outra tela
        if (professor.id == auth.currentUser?.uid) {
            startActivity(Intent(this, AmigoActivity::class.java).apply {
                putExtra("USER_ID", professor.id)
            })
            return
        }

        // Nome único para a View — evita colidir com o mesmo professor
        // aparecendo simultaneamente no carrossel e na lista
        val transitionName = "foto_${professor.id}_${System.identityHashCode(sharedImage)}"
        ViewCompat.setTransitionName(sharedImage, transitionName)

        val intent = Intent(this, AmigoActivity::class.java).apply {
            putExtra("AMIGO_ID", professor.id)
            putExtra("TRANSITION_NAME", transitionName)
        }

        val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
            this, sharedImage, transitionName
        )
        startActivity(intent, options.toBundle())
    }

    // =========================================================================
    // CACHE
    // =========================================================================

    private fun saveToCache(lista: List<Professor>) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val prefs     = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val jsonArray = JSONArray()
                lista.forEach { p ->
                    jsonArray.put(JSONObject().apply {
                        put("id",             p.id)
                        put("name",           p.name)
                        put("specialty",      p.specialty)
                        put("photoUrl",       p.photoUrl)
                        put("followersCount", p.followersCount)
                        put("isFollowing",    p.isFollowing)
                        put("role",           p.role)
                        put("materiaisCount", p.materiaisCount)
                        put("dicasCount",     p.dicasCount)
                        put("recursosCount",  p.recursosCount)
                        // isOnline NÃO é guardado em cache — é sempre lido ao vivo do RTDB
                    })
                }
                prefs.edit().apply {
                    putString(KEY_PROFESSORES, jsonArray.toString())
                    putLong(KEY_TIMESTAMP + KEY_PROFESSORES, System.currentTimeMillis())
                    apply()
                }
            } catch (e: Exception) {}
        }
    }

    private fun loadFromCache(): List<Professor> {
        return try {
            val prefs      = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val jsonString = prefs.getString(KEY_PROFESSORES, null) ?: return emptyList()
            val jsonArray  = JSONArray(jsonString)
            (0 until jsonArray.length()).map { i ->
                val json = jsonArray.getJSONObject(i)
                Professor(
                    id             = json.getString("id"),
                    name           = json.getString("name"),
                    specialty      = json.optString("specialty", getString(R.string.especialidade_padrao)),
                    photoUrl       = json.optString("photoUrl", getString(R.string.photo_url_padrao)),
                    followersCount = json.optInt("followersCount", 0),
                    isFollowing    = json.optBoolean("isFollowing", false),
                    role           = json.optString("role", getString(R.string.professor_padrao)),
                    materiaisCount = json.optInt("materiaisCount", 0),
                    dicasCount     = json.optInt("dicasCount", 0),
                    recursosCount  = json.optInt("recursosCount", 0),
                    // isOnline arranca sempre como false — RTDB atualiza em tempo real
                    isOnline       = false
                )
            }
        } catch (e: Exception) { emptyList() }
    }

    private fun isCacheExpired(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return System.currentTimeMillis() - prefs.getLong(KEY_TIMESTAMP + KEY_PROFESSORES, 0L) > CACHE_DURATION
    }

    // =========================================================================
    // REFRESH PRÓPRIO PERFIL
    // =========================================================================

    private fun refreshSingleProfessor(userId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val doc = firestore.collection("users").document(userId).get().await()
                withContext(Dispatchers.Main) {
                    professoresList.find { it.id == userId }?.let { professor ->
                        professor.name           = doc.getString("name")      ?: professor.name
                        professor.specialty      = doc.getString("specialty") ?: professor.specialty
                        professor.photoUrl       = doc.getString("photoUrl")  ?: professor.photoUrl
                        professor.followersCount = doc.getLong("followersCount")?.toInt() ?: professor.followersCount
                        filterProfessores(searchQuery)
                        adapter.invalidateCache(userId)
                    }
                }
            } catch (e: Exception) {}
        }
    }

    // =========================================================================
    // EXTENSÃO Task.await()
    // =========================================================================

    private suspend fun <T> com.google.android.gms.tasks.Task<T>.await(): T {
        return suspendCancellableCoroutine { cont ->
            addOnSuccessListener { result -> cont.resume(result) {} }
            addOnFailureListener { exception -> cont.resumeWithException(exception) }
        }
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
}
package com.ap.pautaa.main.ui.professores

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class ProfessorItem(
    val id: String = "",
    val name: String = "",
    val specialty: String = "",
    val photoUrl: String = "",
    var isOnline: Boolean = false,
    var lastActive: Long = 0L,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val isFollowing: Boolean = false,
    val isPro: Boolean = false
)

const val ATIVO_THRESHOLD_MS = 30 * 60 * 1000L // 30 minutos

fun ProfessorItem.estaAtivo(agora: Long = System.currentTimeMillis()): Boolean {
    if (lastActive <= 0L) return false
    val decorrido = agora - lastActive
    return decorrido in 0..ATIVO_THRESHOLD_MS
}

// ---------------------------------------------------------------------------
// Relevance scoring
//
// Score contínuo: evita comparadores encadeados frágeis e permite gradações
// reais entre critérios — ex: "seguindo + inativo" pode perder para
// "não seguindo + muito ativo + popular".
//
// Pesos assimétricos deliberados:
//   W_FOLLOWING  — sinal social duro: o usuário já escolheu essa pessoa
//   W_ACTIVITY   — decay exponencial: online agora >> ativo há 1h >> inativo
//   W_POPULARITY — log-scale: diferença entre 0→100 importa; 10k→100k quase não
//   PRO_BOOST    — multiplicativo suave: não substitui relevância, apenas desempata
// ---------------------------------------------------------------------------

private const val W_FOLLOWING  = 1000.0
private const val W_ACTIVITY   =  400.0
private const val W_POPULARITY =  200.0
private const val PRO_BOOST    =    1.08   // 8% lift multiplicativo
private const val ACTIVITY_HALF_LIFE_MS = 15 * 60 * 1000.0   // meia-vida: 15 min
private const val ACTIVITY_CUTOFF_MS    =  3 * 60 * 60 * 1000L  // irrelevante após 3h
private const val POPULARITY_SOFT_CAP   = 50_000.0  // normalização do log

private fun activityScore(lastActive: Long, now: Long): Double {
    if (lastActive <= 0L) return 0.0
    val elapsed = (now - lastActive).coerceAtLeast(0L)
    if (elapsed > ACTIVITY_CUTOFF_MS) return 0.0
    // e^( -elapsed * ln2 / halfLife ) → 1.0 agora, 0.5 em 15min, ~0 em 3h
    return Math.exp(-elapsed / ACTIVITY_HALF_LIFE_MS * Math.log(2.0))
}

private fun popularityScore(followers: Int): Double =
    Math.log1p(followers.coerceAtLeast(0).toDouble()) /
    Math.log1p(POPULARITY_SOFT_CAP)   // [0 .. ~1]

private fun ProfessorItem.relevanceScore(now: Long): Double {
    val base =
        (if (isFollowing) W_FOLLOWING else 0.0) +
        W_ACTIVITY   * activityScore(lastActive, now) +
        W_POPULARITY * popularityScore(followersCount)
    return if (isPro) base * PRO_BOOST else base
}

private fun List<ProfessorItem>.sortedByRelevance(
    now: Long = System.currentTimeMillis()
): List<ProfessorItem> =
    sortedWith(
        compareByDescending<ProfessorItem> { it.relevanceScore(now) }
            .thenBy { it.name.lowercase() }   // desempate final estável
    )

// ---------------------------------------------------------------------------

const val TAMANHO_PAGINA = 30
private const val MAX_HISTORICO_ITEMS = 6

data class TodosProfessoresUiState(
    val carregando: Boolean = true,
    val professores: List<ProfessorItem> = emptyList(),
    val query: String = "",
    val quantidadeVisivel: Int = TAMANHO_PAGINA,
    val carregandoMais: Boolean = false,
    val historicoBusca: List<String> = emptyList()
)

class TodosProfessoresViewModel(application: Application) : AndroidViewModel(application) {

    private val firestore = FirebaseFirestore.getInstance()
    private val database = FirebaseDatabase.getInstance()
    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    private val _uiState = MutableStateFlow(TodosProfessoresUiState())
    val uiState: StateFlow<TodosProfessoresUiState> = _uiState.asStateFlow()

    private var statusListener: ValueEventListener? = null
    private val statusRef = database.getReference("status")
    private var carregouUmaVez = false

    private val prefs by lazy {
        getApplication<Application>().getSharedPreferences("todos_professores_cache", Context.MODE_PRIVATE)
    }

    init {
        carregarHistoricoBusca()
    }

    fun carregarSeNecessario() {
        if (carregouUmaVez) return
        carregouUmaVez = true

        val uid = currentUserId
        if (uid == null) {
            _uiState.update { it.copy(carregando = false) }
            return
        }

        lerCache(uid)?.let { cache ->
            _uiState.update { it.copy(professores = cache) }
        }

        viewModelScope.launch {
            try {
                val documentosDeferred = coroutineScope {
                    val docs = async { firestore.collection("users").get().await() }
                    val following = async {
                        try {
                            database.getReference("users/$uid/following")
                                .get().await().children.mapNotNull { it.key }.toSet()
                        } catch (e: Exception) {
                            emptySet()
                        }
                    }
                    docs.await() to following.await()
                }
                val (documentos, meuFollowingIds) = documentosDeferred

                val lista = documentos.mapNotNull { doc ->
                    val id = doc.id
                    if (id == uid) return@mapNotNull null

                    ProfessorItem(
                        id = id,
                        name = doc.getString("name") ?: "Usuário",
                        specialty = doc.getString("specialty") ?: "Professor",
                        photoUrl = doc.getString("photoUrl") ?: "",
                        followersCount = doc.getLong("followersCount")?.toInt() ?: 0,
                        followingCount = doc.getLong("followingCount")?.toInt() ?: 0,
                        isFollowing = meuFollowingIds.contains(id),
                        isPro = ProStatusChecker.isPro(id)
                    )
                }.sortedByRelevance()

                _uiState.update { it.copy(professores = lista) }
                salvarCache(uid, lista)
            } catch (_: Exception) {
            } finally {
                _uiState.update { it.copy(carregando = false) }
            }

            observarPresenca()
        }
    }

    fun carregarMais(tamanhoListaFiltrada: Int) {
        val estadoAtual = _uiState.value
        if (estadoAtual.carregandoMais) return
        if (estadoAtual.quantidadeVisivel >= tamanhoListaFiltrada) return

        _uiState.update { it.copy(carregandoMais = true) }
        viewModelScope.launch {
            delay(350)
            _uiState.update {
                it.copy(
                    quantidadeVisivel = it.quantidadeVisivel + TAMANHO_PAGINA,
                    carregandoMais = false
                )
            }
        }
    }

    fun alternarFollow(professor: ProfessorItem) {
        val uid = currentUserId ?: return
        val novoEstado = !professor.isFollowing

        fun aplicar(lista: List<ProfessorItem>, seguindo: Boolean) = lista
            .map {
                if (it.id == professor.id) {
                    it.copy(
                        isFollowing = seguindo,
                        followersCount = (it.followersCount + if (seguindo) 1 else -1).coerceAtLeast(0)
                    )
                } else it
            }
            .sortedByRelevance()  // seguido agora entra no band W_FOLLOWING; deixado de seguir sai

        _uiState.update {
            val novaLista = aplicar(it.professores, novoEstado)
            salvarCache(uid, novaLista)
            it.copy(professores = novaLista)
        }

        viewModelScope.launch {
            try {
                withTimeout(8000L) {
                    val ref = database.reference
                    if (novoEstado) {
                        ref.child("users/$uid/following/${professor.id}").setValue(true).await()
                        ref.child("users/${professor.id}/followers/$uid").setValue(true).await()
                    } else {
                        ref.child("users/$uid/following/${professor.id}").removeValue().await()
                        ref.child("users/${professor.id}/followers/$uid").removeValue().await()
                    }
                }
                firestore.collection("users").document(professor.id)
                    .update("followersCount", FieldValue.increment(if (novoEstado) 1L else -1L))
                    .await()
            } catch (e: Exception) {
                _uiState.update {
                    val listaRevertida = aplicar(it.professores, !novoEstado)
                    salvarCache(uid, listaRevertida)
                    it.copy(professores = listaRevertida)
                }
            }
        }
    }

    private fun observarPresenca() {
        if (statusListener != null) return
        statusListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val now = System.currentTimeMillis()
                _uiState.update { estado ->
                    estado.copy(
                        professores = estado.professores
                            .map { professor ->
                                val userSnap = snapshot.child(professor.id)
                                val isOnline = userSnap.child("isOnline").getValue(Boolean::class.java) ?: false
                                val lastActive = userSnap.child("lastActive").getValue(Long::class.java) ?: 0L
                                professor.copy(isOnline = isOnline, lastActive = lastActive)
                            }
                            .sortedByRelevance(now)  // reordena: quem ficou ativo sobe, quem saiu desce
                    )
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        statusRef.addValueEventListener(statusListener!!)
    }

    fun onQueryChange(novaQuery: String) {
        _uiState.update { it.copy(query = novaQuery, quantidadeVisivel = TAMANHO_PAGINA) }
    }

    fun registrarNoHistorico(termo: String) {
        val termoLimpo = termo.trim()
        if (termoLimpo.isEmpty()) return

        val historicoAtual = _uiState.value.historicoBusca.toMutableList()
        historicoAtual.removeAll { it.equals(termoLimpo, ignoreCase = true) }
        historicoAtual.add(0, termoLimpo)
        if (historicoAtual.size > MAX_HISTORICO_ITEMS) {
            historicoAtual.removeAt(historicoAtual.lastIndex)
        }

        _uiState.update { it.copy(historicoBusca = historicoAtual) }
        salvarHistoricoBusca(historicoAtual)
    }

    fun limparHistoricoBusca() {
        _uiState.update { it.copy(historicoBusca = emptyList()) }
        prefs.edit().remove("historico_busca_colegas").apply()
    }

    private fun salvarHistoricoBusca(historico: List<String>) {
        val jsonArray = JSONArray(historico)
        prefs.edit().putString("historico_busca_colegas", jsonArray.toString()).apply()
    }

    private fun carregarHistoricoBusca() {
        val json = prefs.getString("historico_busca_colegas", null) ?: return
        try {
            val array = JSONArray(json)
            val lista = (0 until array.length()).map { array.getString(it) }
            _uiState.update { it.copy(historicoBusca = lista) }
        } catch (_: Exception) { }
    }

    private fun chaveCache(userId: String) = "lista_professores_$userId"

    private fun salvarCache(userId: String, lista: List<ProfessorItem>) {
        try {
            val array = JSONArray()
            lista.forEach { item ->
                val obj = JSONObject()
                obj.put("id", item.id)
                obj.put("name", item.name)
                obj.put("specialty", item.specialty)
                obj.put("photoUrl", item.photoUrl)
                obj.put("followersCount", item.followersCount)
                obj.put("followingCount", item.followingCount)
                obj.put("isFollowing", item.isFollowing)
                obj.put("isPro", item.isPro)
                array.put(obj)
            }
            prefs.edit().putString(chaveCache(userId), array.toString()).apply()
        } catch (_: Exception) { }
    }

    private fun lerCache(userId: String): List<ProfessorItem>? {
        val json = prefs.getString(chaveCache(userId), null) ?: return null
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                ProfessorItem(
                    id = obj.getString("id"),
                    name = obj.optString("name", "Usuário"),
                    specialty = obj.optString("specialty", "Professor"),
                    photoUrl = obj.optString("photoUrl", ""),
                    followersCount = obj.optInt("followersCount", 0),
                    followingCount = obj.optInt("followingCount", 0),
                    isFollowing = obj.optBoolean("isFollowing", false),
                    isPro = obj.optBoolean("isPro", false)
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        statusListener?.let { statusRef.removeEventListener(it) }
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TodosProfessoresViewModel(application) as T
                }
            }
    }
}

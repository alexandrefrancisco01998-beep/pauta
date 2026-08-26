package com.ap.pautaa.main.ui.seguidores

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

/**
 * Um seguidor/seguido na tela de Seguidores (Compose). Equivalente ao
 * antigo `Seguidor` (com.ap.pautaa.seguir), mas como data class imutável
 * no padrão do resto do módulo Compose (ex.: ProfessorItem).
 */
data class SeguidorItem(
    val id: String = "",
    val name: String = "",
    val specialty: String = "",
    val photoUrl: String = "",
    val followersCount: Int = 0,
    val isFollowing: Boolean = false,
    val isOnline: Boolean = false
)

data class SeguidoresUiState(
    val carregandoSeguidores: Boolean = true,
    val carregandoSeguindo: Boolean = true,
    val seguidores: List<SeguidorItem> = emptyList(),
    val seguindo: List<SeguidorItem> = emptyList(),
    // true quando a busca falhou/expirou e o que está na lista (se houver
    // algo) veio só da cache local, não do Firebase. A UI usa isto para
    // mostrar um aviso discreto com opção de tentar de novo, em vez de
    // ficar girando o loading para sempre ou mostrar "sem seguidores"
    // como se fosse um fato confirmado.
    val erroSeguidores: Boolean = false,
    val erroSeguindo: Boolean = false
)

/**
 * ViewModel da tela de Seguidores/Seguindo (rota Seguidores) — escopado à
 * entry da rota no NavHost (App.kt), assim como o TodosProfessoresViewModel.
 * Isso mantém a lista carregada (mesma posição de scroll, sem "piscar" de
 * loading) ao voltar do perfil de um seguidor/seguido: o ViewModel só é
 * destruído quando a rota sai mesmo do back stack.
 *
 * Busca as duas listas ("followers" e "following" no Realtime Database)
 * em paralelo, resolve os dados de cada pessoa no Firestore e observa
 * presença online em "status", igual ao antigo SeguidoresRepository.
 *
 * Duas mudanças em relação à versão anterior, para resolver telas que
 * ficavam presas no loading quando o Firebase demorava ou falhava:
 *
 * 1. Cache local (SharedPreferences, por userId) — ao abrir a tela, o
 *    último resultado bem-sucedido aparece imediatamente, sem esperar
 *    rede nenhuma. A busca ao Firebase continua acontecendo por trás e
 *    atualiza a lista quando chegar; se o utilizador já tinha aberto essa
 *    tela antes (incluindo a de seguidores dele mesmo), ela nunca fica em
 *    branco só porque a rede está lenta.
 * 2. Timeout — cada busca ao Firebase tem um limite de tempo; se
 *    estourar, a tela sai do estado de carregando e mostra o que tiver em
 *    cache (ou o estado de erro/vazio), em vez de girar para sempre.
 */
class SeguidoresViewModel(application: Application) : AndroidViewModel(application) {

    private val database = FirebaseDatabase.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    private val _uiState = MutableStateFlow(SeguidoresUiState())
    val uiState: StateFlow<SeguidoresUiState> = _uiState.asStateFlow()

    private var statusListener: ValueEventListener? = null
    private val statusRef = database.getReference("status")

    // Listeners de tempo real ativos por ref — removidos no onCleared
    private val realtimeListeners = mutableMapOf<String, ValueEventListener>()

    private var userIdCarregado: String? = null

    private val prefs by lazy {
        getApplication<Application>().getSharedPreferences("seguidores_cache", Context.MODE_PRIVATE)
    }

    /**
     * Chamado a partir de um LaunchedEffect(userId) na composable. Só busca
     * de novo se o userId mudar (ex.: abrir Seguidores de outro perfil) —
     * revisitar a mesma rota com o mesmo userId (voltar do perfil de um
     * seguidor) reaproveita o que já está no uiState.
     */
    fun carregarSeNecessario(userId: String) {
        if (userIdCarregado == userId) return
        userIdCarregado = userId

        // Mostra a cache local instantaneamente (se existir) — a tela
        // nunca abre em branco por causa da rede, mesmo que o Firebase
        // ainda não tenha respondido.
        val seguidoresCache = lerCache(userId, "followers")
        val seguindoCache = lerCache(userId, "following")

        _uiState.update {
            it.copy(
                seguidores = seguidoresCache ?: it.seguidores,
                seguindo = seguindoCache ?: it.seguindo,
                carregandoSeguidores = true,
                carregandoSeguindo = true,
                erroSeguidores = false,
                erroSeguindo = false
            )
        }

        carregarLista(
            userId = userId,
            ref = "users/$userId/followers",
            tipo = "followers"
        ) { lista, erro ->
            _uiState.update {
                it.copy(
                    seguidores = lista ?: it.seguidores,
                    carregandoSeguidores = false,
                    erroSeguidores = erro
                )
            }
        }

        carregarLista(
            userId = userId,
            ref = "users/$userId/following",
            tipo = "following"
        ) { lista, erro ->
            _uiState.update {
                it.copy(
                    seguindo = lista ?: it.seguindo,
                    carregandoSeguindo = false,
                    erroSeguindo = erro
                )
            }
        }
    }

    /** Chamado pela UI (botão "Tentar novamente") quando uma lista falhou. */
    fun tentarNovamente(userId: String, aba: Int) {
        if (aba == 0) {
            _uiState.update { it.copy(carregandoSeguidores = true, erroSeguidores = false) }
            carregarLista(userId, "users/$userId/followers", "followers") { lista, erro ->
                _uiState.update {
                    it.copy(seguidores = lista ?: it.seguidores, carregandoSeguidores = false, erroSeguidores = erro)
                }
            }
        } else {
            _uiState.update { it.copy(carregandoSeguindo = true, erroSeguindo = false) }
            carregarLista(userId, "users/$userId/following", "following") { lista, erro ->
                _uiState.update {
                    it.copy(seguindo = lista ?: it.seguindo, carregandoSeguindo = false, erroSeguindo = erro)
                }
            }
        }
    }

    private fun carregarLista(
        userId: String,
        ref: String,
        tipo: String,
        onResultado: (lista: List<SeguidorItem>?, erro: Boolean) -> Unit
    ) {
        // Remove listener anterior para este ref (ex.: tentarNovamente)
        realtimeListeners.remove(ref)?.let { database.getReference(ref).removeEventListener(it) }

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                // Cada disparo do listener (novo seguidor, unfollow, etc.)
                // resolve os perfis em paralelo no Firestore — mesmo padrão
                // da versão original com addValueEventListener, mas usando
                // async/awaitAll em vez de callbacks aninhados.
                viewModelScope.launch {
                    try {
                        val ids = snapshot.children.mapNotNull { it.key }

                        if (ids.isEmpty()) {
                            salvarCache(userId, tipo, emptyList())
                            onResultado(emptyList(), false)
                            return@launch
                        }

                        val meuFollowingIds = if (currentUserId != null) {
                            try {
                                database.getReference("users/$currentUserId/following")
                                    .get().await().children.mapNotNull { it.key }.toSet()
                            } catch (e: Exception) {
                                android.util.Log.w("SeguidoresVM", "Falha ao ler meuFollowingIds: ${e.message}")
                                emptySet()
                            }
                        } else {
                            emptySet()
                        }

                        // Todos os perfis do Firestore são buscados em paralelo —
                        // reduz o tempo total de (N × latência) para (1 × latência).
                        // Se um item falhar individualmente, só ele é ignorado.
                        val lista = ids.map { id ->
                            async {
                                try {
                                    val doc = firestore.collection("users").document(id).get().await()
                                    if (!doc.exists()) return@async null
                                    SeguidorItem(
                                        id = id,
                                        name = doc.getString("name") ?: "Usuário",
                                        specialty = doc.getString("specialty") ?: "",
                                        photoUrl = doc.getString("photoUrl") ?: "",
                                        followersCount = doc.getLong("followersCount")?.toInt() ?: 0,
                                        isFollowing = meuFollowingIds.contains(id)
                                    )
                                } catch (e: Exception) {
                                    android.util.Log.w("SeguidoresVM", "Ignorando item $id em $tipo: ${e.javaClass.simpleName} - ${e.message}")
                                    null
                                }
                            }
                        }.awaitAll().filterNotNull()

                        salvarCache(userId, tipo, lista)
                        onResultado(lista, false)
                        observarPresenca()
                    } catch (e: Exception) {
                        android.util.Log.e("SeguidoresVM", "Erro ao processar $tipo: ${e.message}")
                        onResultado(null, true)
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                android.util.Log.e("SeguidoresVM", "Listener $tipo cancelado: ${error.message}")
                onResultado(null, true)
            }
        }

        realtimeListeners[ref] = listener
        database.getReference(ref).addValueEventListener(listener)
    }

    private fun observarPresenca() {
        if (statusListener != null) return
        statusListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                _uiState.update { estado ->
                    estado.copy(
                        seguidores = estado.seguidores.map { it.comPresenca(snapshot) },
                        seguindo = estado.seguindo.map { it.comPresenca(snapshot) }
                    )
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        statusRef.addValueEventListener(statusListener!!)
    }

    private fun SeguidorItem.comPresenca(snapshot: DataSnapshot): SeguidorItem {
        val isOnline = snapshot.child(id).child("isOnline").getValue(Boolean::class.java) ?: false
        return if (isOnline == this.isOnline) this else copy(isOnline = isOnline)
    }

    fun alternarFollow(seguidor: SeguidorItem) {
        val uid = currentUserId ?: return
        val novoEstado = !seguidor.isFollowing

        fun aplicarEm(lista: List<SeguidorItem>) = lista.map {
            if (it.id == seguidor.id) it.copy(isFollowing = novoEstado) else it
        }

        _uiState.update {
            it.copy(
                seguidores = aplicarEm(it.seguidores),
                seguindo = aplicarEm(it.seguindo)
            )
        }

        viewModelScope.launch {
            try {
                withTimeout(TIMEOUT_MS) {
                    val ref = database.reference
                    if (novoEstado) {
                        ref.child("users/$uid/following/${seguidor.id}").setValue(true).await()
                        ref.child("users/${seguidor.id}/followers/$uid").setValue(true).await()
                    } else {
                        ref.child("users/$uid/following/${seguidor.id}").removeValue().await()
                        ref.child("users/${seguidor.id}/followers/$uid").removeValue().await()
                    }
                }
                atualizarContador(seguidor.id, if (novoEstado) 1 else -1)
            } catch (e: Exception) {
                fun reverter(lista: List<SeguidorItem>) = lista.map {
                    if (it.id == seguidor.id) it.copy(isFollowing = !novoEstado) else it
                }
                _uiState.update {
                    it.copy(
                        seguidores = reverter(it.seguidores),
                        seguindo = reverter(it.seguindo)
                    )
                }
            }
        }
    }

    private suspend fun atualizarContador(userId: String, delta: Int) {
        try {
            withTimeout(TIMEOUT_MS) {
                val doc = firestore.collection("users").document(userId).get().await()
                val atual = doc.getLong("followersCount")?.toInt() ?: 0
                firestore.collection("users").document(userId)
                    .update("followersCount", maxOf(0, atual + delta)).await()
            }
        } catch (_: Exception) {
            // contador é apenas informativo; ignora falha
        }
    }

    // ---------- Cache local (SharedPreferences) ----------
    // Guarda só os campos essenciais para desenhar a lista instantaneamente
    // na próxima abertura; isFollowing/isOnline são recalculados na busca
    // seguinte, então não precisam ser perfeitamente atuais na cache.

    private fun chaveCache(userId: String, tipo: String) = "lista_${tipo}_$userId"

    private fun salvarCache(userId: String, tipo: String, lista: List<SeguidorItem>) {
        try {
            val array = JSONArray()
            lista.forEach { item ->
                val obj = JSONObject()
                obj.put("id", item.id)
                obj.put("name", item.name)
                obj.put("specialty", item.specialty)
                obj.put("photoUrl", item.photoUrl)
                obj.put("followersCount", item.followersCount)
                obj.put("isFollowing", item.isFollowing)
                array.put(obj)
            }
            prefs.edit().putString(chaveCache(userId, tipo), array.toString()).apply()
        } catch (_: Exception) {
            // cache é só uma otimização de UX; ignora falha ao gravar
        }
    }

    private fun lerCache(userId: String, tipo: String): List<SeguidorItem>? {
        val json = prefs.getString(chaveCache(userId, tipo), null) ?: return null
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                SeguidorItem(
                    id = obj.getString("id"),
                    name = obj.optString("name", "Usuário"),
                    specialty = obj.optString("specialty", ""),
                    photoUrl = obj.optString("photoUrl", ""),
                    followersCount = obj.optInt("followersCount", 0),
                    isFollowing = obj.optBoolean("isFollowing", false)
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        statusListener?.let { statusRef.removeEventListener(it) }
        realtimeListeners.forEach { (ref, listener) ->
            database.getReference(ref).removeEventListener(listener)
        }
        realtimeListeners.clear()
    }

    companion object {
        /** Tempo máximo para operações de escrita/contador no Firebase. */
        private const val TIMEOUT_MS = 8000L

        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SeguidoresViewModel(application) as T
                }
            }
    }
}

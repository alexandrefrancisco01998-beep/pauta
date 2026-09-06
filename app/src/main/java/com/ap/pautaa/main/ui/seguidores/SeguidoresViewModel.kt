package com.ap.pautaa.main.ui.seguidores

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
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

data class SeguidorItem(
    val id: String = "",
    val name: String = "",
    val specialty: String = "",
    val photoUrl: String = "",
    val followersCount: Int = 0,
    val isFollowing: Boolean = false,
    val isOnline: Boolean = false,
    val isPro: Boolean = false
)

data class SeguidoresUiState(
    val carregandoSeguidores: Boolean = true,
    val carregandoSeguindo: Boolean = true,
    val seguidores: List<SeguidorItem> = emptyList(),
    val seguindo: List<SeguidorItem> = emptyList(),
    val erroSeguidores: Boolean = false,
    val erroSeguindo: Boolean = false
)

class SeguidoresViewModel(application: Application) : AndroidViewModel(application) {

    private val database = FirebaseDatabase.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    private val _uiState = MutableStateFlow(SeguidoresUiState())
    val uiState: StateFlow<SeguidoresUiState> = _uiState.asStateFlow()

    private var statusListener: ValueEventListener? = null
    private val statusRef = database.getReference("status")

    private val realtimeListeners = ConcurrentHashMap<String, ValueEventListener>()

    private var userIdCarregado: String? = null

    private val prefs by lazy {
        getApplication<Application>().getSharedPreferences("seguidores_cache", Context.MODE_PRIVATE)
    }

    fun carregarSeNecessario(userId: String) {
        if (userIdCarregado == userId) return
        userIdCarregado = userId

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
        realtimeListeners.remove(ref)?.let { database.getReference(ref).removeEventListener(it) }

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                viewModelScope.launch {
                    try {
                        val ids = snapshot.children.mapNotNull { it.key }

                        if (ids.isEmpty()) {
                            salvarCache(userId, tipo, emptyList())
                            onResultado(emptyList(), false)
                            return@launch
                        }

                        // Busca paralela: lista de quem o usuário logado segue
                        val meuFollowingDeferred = async {
                            if (currentUserId != null) {
                                try {
                                    database.getReference("users/$currentUserId/following")
                                        .get().await().children.mapNotNull { it.key }.toSet()
                                } catch (e: Exception) {
                                    emptySet()
                                }
                            } else {
                                emptySet()
                            }
                        }

                        // Otimização: Consulta o Firestore em lotes de 30 (Batch Queries com whereIn)
                        val lotesDeIds = ids.chunked(30)
                        val consultasLoteDeferred = lotesDeIds.map { lote ->
                            async {
                                try {
                                    firestore.collection("users")
                                        .whereIn(FieldPath.documentId(), lote)
                                        .get().await().documents
                                } catch (e: Exception) {
                                    emptyList()
                                }
                            }
                        }

                        val todosDocumentos = consultasLoteDeferred.awaitAll().flatten()
                        val meuFollowingIds = meuFollowingDeferred.await()

                        // Mapeia os documentos preservando a ordem original dos IDs
                        val documentoPorId = todosDocumentos.associateBy { it.id }
                        val lista = ids.mapNotNull { id ->
                            val doc = documentoPorId[id] ?: return@mapNotNull null
                            SeguidorItem(
                                id = id,
                                name = doc.getString("name") ?: "Usuário",
                                specialty = doc.getString("specialty") ?: "",
                                photoUrl = doc.getString("photoUrl") ?: "",
                                followersCount = doc.getLong("followersCount")?.toInt() ?: 0,
                                isFollowing = meuFollowingIds.contains(id),
                                isPro = ProStatusChecker.isPro(id)
                            )
                        }

                        salvarCache(userId, tipo, lista)
                        onResultado(lista, false)
                        observarPresenca()
                    } catch (e: Exception) {
                        onResultado(null, true)
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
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
            val novosSeguidores = aplicarEm(it.seguidores)
            val novosSeguindo = aplicarEm(it.seguindo)
            
            // Atualiza a cache imediatamente com a mudança otimista
            userIdCarregado?.let { targetId ->
                salvarCache(targetId, "followers", novosSeguidores)
                salvarCache(targetId, "following", novosSeguindo)
            }

            it.copy(
                seguidores = novosSeguidores,
                seguindo = novosSeguindo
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
                atualizarContador(seguidor.id, if (novoEstado) 1L else -1L)
            } catch (e: Exception) {
                // Em caso de erro na rede, reverte o estado na memória e na cache
                fun reverter(lista: List<SeguidorItem>) = lista.map {
                    if (it.id == seguidor.id) it.copy(isFollowing = !novoEstado) else it
                }
                _uiState.update {
                    val listaSeguidoresRevertida = reverter(it.seguidores)
                    val listaSeguindoRevertida = reverter(it.seguindo)

                    userIdCarregado?.let { targetId ->
                        salvarCache(targetId, "followers", listaSeguidoresRevertida)
                        salvarCache(targetId, "following", listaSeguindoRevertida)
                    }

                    it.copy(
                        seguidores = listaSeguidoresRevertida,
                        seguindo = listaSeguindoRevertida
                    )
                }
            }
        }
    }

    private suspend fun atualizarContador(userId: String, delta: Long) {
        try {
            withTimeout(TIMEOUT_MS) {
                // Atualização atômica para evitar condição de corrida (Race Condition)
                firestore.collection("users").document(userId)
                    .update("followersCount", FieldValue.increment(delta)).await()
            }
        } catch (_: Exception) {
            // Falha silenciosa: a contagem é um dado informativo no perfil
        }
    }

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
                obj.put("isPro", item.isPro)
                array.put(obj)
            }
            prefs.edit().putString(chaveCache(userId, tipo), array.toString()).apply()
        } catch (_: Exception) {
            // Ignora exceções de escrita na cache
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
        realtimeListeners.forEach { (ref, listener) ->
            database.getReference(ref).removeEventListener(listener)
        }
        realtimeListeners.clear()
    }

    companion object {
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



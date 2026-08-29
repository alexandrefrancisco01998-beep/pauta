package com.ap.pautaa.main.ui.professores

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

/**
 * Presença de um professor na tela de "Todos os Professores".
 */
data class ProfessorItem(
    val id: String = "",
    val name: String = "",
    val specialty: String = "",
    val photoUrl: String = "",
    val followersCount: Int = 0,
    var isFollowing: Boolean = false,
    var isOnline: Boolean = false,
    var lastActive: Long = 0L
)

const val ATIVO_THRESHOLD_MS = 30 * 60 * 1000L // 30 minutos

data class TodosProfessoresUiState(
    val carregando: Boolean = true,
    val professores: List<ProfessorItem> = emptyList(),
    val query: String = ""
)

/**
 * ViewModel da tela "Todos os Professores" — escopado à entry da rota
 * TodosProfessores no NavHost (App.kt), não à composable em si.
 *
 * Isto é o que resolve o "buscar de novo toda hora": o Compose Navigation
 * descompõe a tela quando se navega para o perfil de um professor
 * (PerfilProfessor), então qualquer `remember`/`DisposableEffect` dentro da
 * própria composable é perdido e volta a rodar do zero ao voltar. Um
 * ViewModel obtido com o `NavBackStackEntry` da rota, em vez de dentro da
 * composable, só é destruído quando essa entry sai mesmo do back stack
 * (ex.: o usuário volta até sair da tela) — enquanto ela ficar lá (ida e
 * volta até o perfil do amigo), os dados carregados aqui continuam vivos e
 * a UI só precisa reler o último estado, sem nova consulta ao Firestore.
 */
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

    /**
     * Chamado a partir de um LaunchedEffect(Unit) na composable. Só busca no
     * Firestore da primeira vez que este ViewModel existe — se a tela for
     * revisitada com a mesma instância (ex.: voltar do perfil do amigo),
     * não refaz a consulta; a lista e o estado do campo de busca já estão
     * no uiState tal como a pessoa deixou.
     */
    fun carregarSeNecessario() {
        if (carregouUmaVez) return
        carregouUmaVez = true

        val uid = currentUserId
        if (uid == null) {
            _uiState.update { it.copy(carregando = false) }
            return
        }

        // Mesmo padrão do SeguidoresViewModel: lê a cache local primeiro e
        // publica de imediato, para a lista aparecer na hora (sem spinner
        // de tela cheia) mesmo antes do Firestore responder. A busca de
        // rede continua a seguir e substitui a lista quando terminar.
        lerCache(uid)?.let { cache ->
            _uiState.update { it.copy(professores = cache) }
        }

        viewModelScope.launch {
            try {
                val documentos = firestore.collection("users").get().await()
                val following = database.getReference("users")
                    .child(uid).child("following").get().await()
                val followingIds = following.children.mapNotNull { it.key }.toSet()

                val lista = documentos.mapNotNull { doc ->
                    val id = doc.id
                    if (id == uid) return@mapNotNull null
                    ProfessorItem(
                        id = id,
                        name = doc.getString("name") ?: "Usuário",
                        specialty = doc.getString("specialty") ?: "Professor",
                        photoUrl = doc.getString("photoUrl") ?: "",
                        followersCount = doc.getLong("followersCount")?.toInt() ?: 0,
                        isFollowing = followingIds.contains(id)
                    )
                }.sortedWith(
                    compareBy<ProfessorItem> { it.isFollowing }
                        .thenByDescending { it.followersCount }
                )

                _uiState.update { it.copy(professores = lista) }
                salvarCache(uid, lista)
            } catch (e: Exception) {
                // falha na rede: mantém o que já estava (cache ou lista anterior)
            } finally {
                _uiState.update { it.copy(carregando = false) }
            }

            observarPresenca()
        }
    }

    private fun observarPresenca() {
        if (statusListener != null) return
        statusListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                _uiState.update { estado ->
                    estado.copy(
                        professores = estado.professores.map { professor ->
                            val userSnap = snapshot.child(professor.id)
                            val isOnline = userSnap.child("isOnline").getValue(Boolean::class.java) ?: false
                            val lastActive = userSnap.child("lastActive").getValue(Long::class.java) ?: 0L
                            professor.copy(isOnline = isOnline, lastActive = lastActive)
                        }
                    )
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        statusRef.addValueEventListener(statusListener!!)
    }

    fun onQueryChange(novaQuery: String) {
        _uiState.update { it.copy(query = novaQuery) }
    }

    fun alternarFollow(professor: ProfessorItem) {
        val uid = currentUserId ?: return
        val novoEstado = !professor.isFollowing

        _uiState.update { estado ->
            val novaLista = estado.professores.map {
                if (it.id == professor.id) it.copy(isFollowing = novoEstado) else it
            }
            salvarCache(uid, novaLista)
            estado.copy(professores = novaLista)
        }

        viewModelScope.launch {
            try {
                val ref = database.reference
                if (novoEstado) {
                    ref.child("users/$uid/following/${professor.id}").setValue(true).await()
                    ref.child("users/${professor.id}/followers/$uid").setValue(true).await()
                } else {
                    ref.child("users/$uid/following/${professor.id}").removeValue().await()
                    ref.child("users/${professor.id}/followers/$uid").removeValue().await()
                }
            } catch (e: Exception) {
                // reverte em caso de erro
                _uiState.update { estado ->
                    val listaRevertida = estado.professores.map {
                        if (it.id == professor.id) it.copy(isFollowing = !novoEstado) else it
                    }
                    salvarCache(uid, listaRevertida)
                    estado.copy(professores = listaRevertida)
                }
            }
        }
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
                obj.put("isFollowing", item.isFollowing)
                array.put(obj)
            }
            prefs.edit().putString(chaveCache(userId), array.toString()).apply()
        } catch (_: Exception) {
            // ignora exceções de escrita na cache
        }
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

package com.ap.pautaa.main.ui.seguidores

import android.app.Application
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
    val seguindo: List<SeguidorItem> = emptyList()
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
 */
class SeguidoresViewModel(application: Application) : AndroidViewModel(application) {

    private val database = FirebaseDatabase.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    private val _uiState = MutableStateFlow(SeguidoresUiState())
    val uiState: StateFlow<SeguidoresUiState> = _uiState.asStateFlow()

    private var statusListener: ValueEventListener? = null
    private val statusRef = database.getReference("status")

    private var userIdCarregado: String? = null

    /**
     * Chamado a partir de um LaunchedEffect(userId) na composable. Só busca
     * de novo se o userId mudar (ex.: abrir Seguidores de outro perfil) —
     * revisitar a mesma rota com o mesmo userId (voltar do perfil de um
     * seguidor) reaproveita o que já está no uiState.
     */
    fun carregarSeNecessario(userId: String) {
        if (userIdCarregado == userId) return
        userIdCarregado = userId

        _uiState.update {
            it.copy(carregandoSeguidores = true, carregandoSeguindo = true)
        }

        carregarLista(
            userId = userId,
            ref = "users/$userId/followers"
        ) { lista ->
            _uiState.update { it.copy(seguidores = lista, carregandoSeguidores = false) }
        }

        carregarLista(
            userId = userId,
            ref = "users/$userId/following"
        ) { lista ->
            _uiState.update { it.copy(seguindo = lista, carregandoSeguindo = false) }
        }
    }

    private fun carregarLista(
        userId: String,
        ref: String,
        onResultado: (List<SeguidorItem>) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val snapshot = database.getReference(ref).get().await()
                val ids = snapshot.children.mapNotNull { it.key }

                if (ids.isEmpty()) {
                    onResultado(emptyList())
                    return@launch
                }

                val meuFollowingIds = if (currentUserId != null) {
                    database.getReference("users/$currentUserId/following")
                        .get().await().children.mapNotNull { it.key }.toSet()
                } else {
                    emptySet()
                }

                val lista = ids.mapNotNull { id ->
                    val doc = firestore.collection("users").document(id).get().await()
                    if (!doc.exists()) return@mapNotNull null
                    SeguidorItem(
                        id = id,
                        name = doc.getString("name") ?: "Usuário",
                        specialty = doc.getString("specialty") ?: "",
                        photoUrl = doc.getString("photoUrl") ?: "",
                        followersCount = doc.getLong("followersCount")?.toInt() ?: 0,
                        isFollowing = meuFollowingIds.contains(id)
                    )
                }

                onResultado(lista)
                observarPresenca()
            } catch (e: Exception) {
                onResultado(emptyList())
            }
        }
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
                val ref = database.reference
                if (novoEstado) {
                    ref.child("users/$uid/following/${seguidor.id}").setValue(true).await()
                    ref.child("users/${seguidor.id}/followers/$uid").setValue(true).await()
                } else {
                    ref.child("users/$uid/following/${seguidor.id}").removeValue().await()
                    ref.child("users/${seguidor.id}/followers/$uid").removeValue().await()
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
            val doc = firestore.collection("users").document(userId).get().await()
            val atual = doc.getLong("followersCount")?.toInt() ?: 0
            firestore.collection("users").document(userId)
                .update("followersCount", maxOf(0, atual + delta)).await()
        } catch (_: Exception) {
            // contador é apenas informativo; ignora falha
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
                    return SeguidoresViewModel(application) as T
                }
            }
    }
}

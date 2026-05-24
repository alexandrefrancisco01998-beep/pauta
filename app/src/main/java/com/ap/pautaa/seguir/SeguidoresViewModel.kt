package com.ap.pautaa.seguir


import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class SeguidoresViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SeguidoresRepository(application)
    private val auth = FirebaseAuth.getInstance()

    private val _seguidores = MutableLiveData<List<Seguidor>>()
    val seguidores: LiveData<List<Seguidor>> = _seguidores

    private val _seguindo = MutableLiveData<List<Seguidor>>()
    val seguindo: LiveData<List<Seguidor>> = _seguindo

    private val _loading = MutableLiveData<Boolean>()
    val loading: LiveData<Boolean> = _loading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _fromCache = MutableLiveData<Boolean>()
    val fromCache: LiveData<Boolean> = _fromCache

    fun loadSeguidores(userId: String) {
        viewModelScope.launch {
            _loading.value = true

            repository.getSeguidores(userId).collect { result ->
                _loading.value = false

                result.onSuccess { lista ->
                    // Verifica status de following
                    val currentUserId = auth.currentUser?.uid
                    if (currentUserId != null && lista.isNotEmpty()) {
                        val followingStatus = repository.checkFollowingStatus(lista.map { it.id })
                        lista.forEach { it.isFollowing = followingStatus[it.id] ?: false }
                    }
                    _seguidores.value = lista
                    _error.value = null
                }.onFailure { e ->
                    _error.value = e.message
                }
            }
        }
    }

    fun loadSeguindo(userId: String) {
        viewModelScope.launch {
            _loading.value = true

            repository.getSeguindo(userId).collect { result ->
                _loading.value = false

                result.onSuccess { lista ->
                    _seguindo.value = lista
                    _error.value = null
                }.onFailure { e ->
                    _error.value = e.message
                }
            }
        }
    }

    fun followUser(targetUserId: String) {
        val currentUserId = auth.currentUser?.uid ?: return

        viewModelScope.launch {
            repository.followUser(currentUserId, targetUserId).onSuccess {
                // Atualiza localmente
                _seguidores.value = _seguidores.value?.map {
                    if (it.id == targetUserId) it.copy(isFollowing = true) else it
                }
            }.onFailure { e ->
                _error.value = "Erro ao seguir: ${e.message}"
            }
        }
    }

    fun unfollowUser(targetUserId: String) {
        val currentUserId = auth.currentUser?.uid ?: return

        viewModelScope.launch {
            repository.unfollowUser(currentUserId, targetUserId).onSuccess {
                // Atualiza localmente
                _seguidores.value = _seguidores.value?.map {
                    if (it.id == targetUserId) it.copy(isFollowing = false) else it
                }
            }.onFailure { e ->
                _error.value = "Erro ao deixar de seguir: ${e.message}"
            }
        }
    }
}

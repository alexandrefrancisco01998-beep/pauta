package com.ap.pautaa.main.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.sala.Sala
import com.ap.pautaa.sala.SalaManager
import com.ap.pautaa.sala.SalaRef
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Responsável por toda a comunicação com Firestore para salas online:
 * carregar "minhasSalas"/"salasComoMembro", criar, entrar, editar,
 * deletar e sair de sala. Extraído do HomeScreen original para permitir
 * teste isolado da lógica de retry/backoff e para que o Composable não
 * precise instanciar Firestore/Auth diretamente.
 *
 * A interface de repositório (SalaRepository) pode ser extraída depois
 * se for necessário mockar em testes de unidade sem depender do SDK
 * do Firebase.
 */
class SalasOnlineViewModel(
    private val salaManager: SalaManager,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val _salasUiState = MutableStateFlow<SalasUiState>(SalasUiState.Sucesso())
    val salasUiState: StateFlow<SalasUiState> = _salasUiState.asStateFlow()

    private val _operacaoUiState = MutableStateFlow<OperacaoSalaUiState>(OperacaoSalaUiState.Ociosa)
    val operacaoUiState: StateFlow<OperacaoSalaUiState> = _operacaoUiState.asStateFlow()

    private val _infoSala = MutableStateFlow<Sala?>(null)
    val infoSala: StateFlow<Sala?> = _infoSala.asStateFlow()

    fun carregarMinhasSalas() {
        viewModelScope.launch {
            _salasUiState.value = SalasUiState.Carregando
            val uid = auth.currentUser?.uid
            if (uid == null) {
                _salasUiState.value = SalasUiState.Erro("Utilizador não autenticado")
                return@launch
            }
            val resultado = buscarSalasFirestore(uid)
            _salasUiState.value = resultado ?: SalasUiState.Erro(
                "Sem conexão. Verifique a internet e tente novamente."
            )
        }
    }

    /**
     * Mesma lógica do HomeScreen original: lê "minhasSalas" (criador) e
     * "salasComoMembro" (entrei por código) em paralelo, busca os
     * documentos completos de "salas/{id}", filtra inativas, com retry
     * e backoff exponencial (até 3 tentativas).
     */
    private suspend fun buscarSalasFirestore(uid: String): SalasUiState.Sucesso? {
        val maxRetries = 3
        repeat(maxRetries) { tentativa ->
            try {
                val (criadorSnap, membroSnap) = buscarReferenciasDoUsuario(uid)

                val criadorIds = criadorSnap.documents.map { it.id }
                val membroIds = membroSnap.documents.map { it.id }
                val todoIds = (criadorIds + membroIds).distinct()

                val salasDocs = buscarDocumentosDasSalas(todoIds, criadorIds)

                return SalasUiState.Sucesso(
                    criador = criadorIds.distinct().mapNotNull { salasDocs[it] },
                    membro = membroIds.distinct().mapNotNull { salasDocs[it] }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w(
                    "SalasOnlineViewModel",
                    "Tentativa ${tentativa + 1}/$maxRetries falhou: ${e.message}"
                )
                if (tentativa < maxRetries - 1) delay(1000L * (1 shl tentativa))
            }
        }
        return null
    }

    private suspend fun buscarReferenciasDoUsuario(
        uid: String
    ): Pair<QuerySnapshot, QuerySnapshot> = coroutineScope {
        val criador = async {
            firestore.collection("users").document(uid)
                .collection("minhasSalas").get().await()
        }
        val membro = async {
            firestore.collection("users").document(uid)
                .collection("salasComoMembro").get().await()
        }
        Pair(criador.await(), membro.await())
    }

    private suspend fun buscarDocumentosDasSalas(
        todoIds: List<String>,
        criadorIds: List<String>
    ): Map<String, SalaRef> = coroutineScope {
        todoIds.map { salaId ->
            async {
                runCatching {
                    val doc = firestore.collection("salas").document(salaId).get().await()
                    if (!doc.exists()) return@runCatching null
                    if (doc.getBoolean("ativa") == false) return@runCatching null
                    salaId to SalaRef(
                        salaId = doc.id,
                        nome = doc.getString("nome") ?: "",
                        classe = doc.getString("classe") ?: "",
                        codigo = doc.getString("codigo") ?: "",
                        cor = doc.getString("cor") ?: "",
                        tipo = if (salaId in criadorIds) "criador" else "membro",
                        ultimaAtividade = doc.getTimestamp("ultimaAtividade") ?: Timestamp.now()
                    )
                }.onFailure { e ->
                    if (e is CancellationException) throw e
                    android.util.Log.e("SalasOnlineViewModel", "Erro ao buscar sala $salaId", e)
                }.getOrNull()
            }
        }.map { it.await() }.filterNotNull().toMap()
    }

    fun criarSala(
        nome: String,
        classe: String,
        descricao: String,
        onSucesso: (codigo: String) -> Unit
    ) {
        viewModelScope.launch {
            _operacaoUiState.value = OperacaoSalaUiState.EmProgresso
            salaManager.criarSala(nome = nome, classe = classe, descricao = descricao)
                .onSuccess { sala ->
                    _operacaoUiState.value = OperacaoSalaUiState.SucessoCriar(sala.codigo)
                    onSucesso(sala.codigo)
                    carregarMinhasSalas()
                }
                .onFailure { erro ->
                    _operacaoUiState.value = OperacaoSalaUiState.Falha(erro.message ?: "Erro desconhecido")
                }
        }
    }

    fun entrarNaSala(codigo: String, onSucesso: (nomeSala: String) -> Unit) {
        viewModelScope.launch {
            _operacaoUiState.value = OperacaoSalaUiState.EmProgresso
            salaManager.entrarNaSala(codigo)
                .onSuccess { sala ->
                    _operacaoUiState.value = OperacaoSalaUiState.Ociosa
                    onSucesso(sala.nome)
                    carregarMinhasSalas()
                }
                .onFailure { erro ->
                    _operacaoUiState.value = OperacaoSalaUiState.Falha(erro.message ?: "Erro desconhecido")
                }
        }
    }

    fun editarSala(
        salaId: String,
        nome: String,
        classe: String,
        descricao: String,
        onSucesso: () -> Unit
    ) {
        viewModelScope.launch {
            _operacaoUiState.value = OperacaoSalaUiState.EmProgresso
            salaManager.editarSala(salaId, nome, classe, descricao)
                .onSuccess {
                    _operacaoUiState.value = OperacaoSalaUiState.Ociosa
                    onSucesso()
                    carregarMinhasSalas()
                }
                .onFailure { erro ->
                    _operacaoUiState.value = OperacaoSalaUiState.Falha(erro.message ?: "Erro desconhecido")
                }
        }
    }

    fun deletarSala(salaId: String, onSucesso: () -> Unit) {
        viewModelScope.launch {
            _operacaoUiState.value = OperacaoSalaUiState.EmProgresso
            salaManager.deletarSala(salaId)
                .onSuccess {
                    _operacaoUiState.value = OperacaoSalaUiState.Ociosa
                    onSucesso()
                    carregarMinhasSalas()
                }
                .onFailure { erro ->
                    _operacaoUiState.value = OperacaoSalaUiState.Falha(erro.message ?: "Erro desconhecido")
                }
        }
    }

    fun sairDaSala(salaId: String, onSucesso: () -> Unit, onErro: (String) -> Unit) {
        viewModelScope.launch {
            salaManager.sairDaSala(salaId)
                .onSuccess {
                    onSucesso()
                    carregarMinhasSalas()
                }
                .onFailure { erro -> onErro(erro.message ?: "Erro desconhecido") }
        }
    }

    fun buscarInfoSala(salaId: String, onErro: (String) -> Unit) {
        viewModelScope.launch {
            _infoSala.value = null
            salaManager.buscarSala(salaId)
                .onSuccess { _infoSala.value = it }
                .onFailure { erro -> onErro(erro.message ?: "Erro desconhecido") }
        }
    }

    fun limparInfoSala() {
        _infoSala.value = null
    }

    fun resetarOperacao() {
        _operacaoUiState.value = OperacaoSalaUiState.Ociosa
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SalasOnlineViewModel(salaManager = SalaManager(context.applicationContext)) as T
        }
    }
}

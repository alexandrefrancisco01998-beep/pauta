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

/**
 * Presença de um professor na tela de "Todos os Professores".
 *
 * followersCount/followingCount/isFollowing voltaram (design em cartão
 * estilo "Colleagues": foto retangular + contadores + botão
 * Follow/Following à direita, a pedido).
 */
data class ProfessorItem(
    val id: String = "",
    val name: String = "",
    val specialty: String = "",
    val photoUrl: String = "",
    var isOnline: Boolean = false,
    var lastActive: Long = 0L,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val isFollowing: Boolean = false
)

const val ATIVO_THRESHOLD_MS = 30 * 60 * 1000L // 30 minutos

/**
 * "Ativo agora" deixou de ser o valor cru de isOnline vindo do Firebase.
 * Esse campo pisca sozinho — reconexões, app indo/voltando do segundo
 * plano por um instante — e cada piscada fazia a bolinha verde e o
 * carrossel de "ativos" tremerem na tela.
 *
 * Em vez de refletir o Firebase em tempo real, a tela só considera o
 * professor "ativo" (online agora OU ativo recentemente) quando essa
 * presença já dura pelo menos [ATIVO_THRESHOLD_MS] — ou seja, ativo por
 * alguns minutos seguidos, não apenas "ativo neste instante".
 */
fun ProfessorItem.estaAtivo(agora: Long = System.currentTimeMillis()): Boolean {
    if (lastActive <= 0L) return false
    val decorrido = agora - lastActive
    return decorrido in 0..ATIVO_THRESHOLD_MS
}

/** Quantos professores a lista revela por "página" ao rolar — mesmo
 *  número tanto no primeiro carregamento quanto em cada carregamento
 *  seguinte, a pedido (30 de cada vez). */
const val TAMANHO_PAGINA = 30

data class TodosProfessoresUiState(
    val carregando: Boolean = true,
    val professores: List<ProfessorItem> = emptyList(),
    val query: String = "",
    // Paginação client-side: a lista completa já está em `professores`
    // (uma única leitura ao Firestore), mas a UI só renderiza os
    // primeiros `quantidadeVisivel` itens da lista filtrada — o resto
    // só aparece conforme a pessoa rola até perto do fim. Evita montar
    // de uma vez uma LazyColumn com centenas de linhas (cada uma com
    // AsyncImage) quando a escola tem muitos professores.
    val quantidadeVisivel: Int = TAMANHO_PAGINA,
    val carregandoMais: Boolean = false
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
                // Busca em paralelo: todos os utilizadores + a lista de quem
                // o próprio utilizador já segue (mesmo padrão do
                // SeguidoresViewModel) — precisa dos dois para saber que
                // botão mostrar (Follow / Following) em cada linha.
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
                        isFollowing = meuFollowingIds.contains(id)
                    )
                }.sortedBy { it.name.lowercase() }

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

    /**
     * Revela mais [TAMANHO_PAGINA] itens da lista já carregada. Chamada
     * pela UI quando o scroll chega perto do fim — não faz nova consulta
     * ao Firestore (os dados já estão todos em `professores`), só amplia
     * quantos itens a LazyColumn renderiza. O `carregandoMais` liga um
     * spinner breve no rodapé para dar feedback de que "está a carregar
     * mais", como pedido, mesmo sendo uma operação local e rápida.
     */
    fun carregarMais(tamanhoListaFiltrada: Int) {
        val estadoAtual = _uiState.value
        if (estadoAtual.carregandoMais) return
        if (estadoAtual.quantidadeVisivel >= tamanhoListaFiltrada) return

        _uiState.update { it.copy(carregandoMais = true) }
        viewModelScope.launch {
            delay(350) // spinner curto, só para feedback visual
            _uiState.update {
                it.copy(
                    quantidadeVisivel = it.quantidadeVisivel + TAMANHO_PAGINA,
                    carregandoMais = false
                )
            }
        }
    }

    /** Segue/deixa de seguir um professor a partir da lista — otimista
     *  (atualiza a UI e a cache na hora, reverte se a escrita falhar),
     *  mesmo padrão do SeguidoresViewModel. */
    fun alternarFollow(professor: ProfessorItem) {
        val uid = currentUserId ?: return
        val novoEstado = !professor.isFollowing

        fun aplicar(lista: List<ProfessorItem>, seguindo: Boolean) = lista.map {
            if (it.id == professor.id) {
                it.copy(
                    isFollowing = seguindo,
                    followersCount = (it.followersCount + if (seguindo) 1 else -1).coerceAtLeast(0)
                )
            } else it
        }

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
        // Nova busca = nova lista filtrada, então a paginação volta à
        // primeira página — senão uma busca que reduz muito os
        // resultados poderia, por acidente, já "revelar" mais itens do
        // que o normal, ou uma busca mais ampla ficar presa mostrando
        // poucos itens da página anterior.
        _uiState.update { it.copy(query = novaQuery, quantidadeVisivel = TAMANHO_PAGINA) }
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
                    followingCount = obj.optInt("followingCount", 0),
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
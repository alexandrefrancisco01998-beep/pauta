package com.ap.pautaa.main.ui.perfil

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.ap.pautaa.pro.ProStatusChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// ─────────────────────────────────────────────────────────
//  MODELOS
// ─────────────────────────────────────────────────────────

enum class PerfilTab { DESTAQUES, AULAS, MATERIAIS }

data class Professor(
    val id: String = "",
    val name: String = "",
    val specialty: String = "",
    val photoUrl: String = "",
    val followersCount: Int = 0
)

data class Publicacao(
    val id: String = "",
    val titulo: String = "",
    val descricao: String = "",
    val imageUrl: String? = null,
    val documentUrl: String? = null,
    val documentName: String? = null,
    val timestamp: Long = 0L,
    val tipo: String = "material",
    val materia: String = ""
)

data class PerfilUiState(
    val carregando: Boolean = true,
    val precisaLogin: Boolean = false,
    val donoDoPerfil: Boolean = true,
    val userId: String? = null,
    val nome: String = "",
    val especialidade: String = "",
    val sobre: String = "",
    val fotoUrl: String = "",
    val isPro: Boolean = false,
    val seguidores: Int = 0,
    val seguindo: Int = 0,
    val aSeguir: Boolean = false,
    val abaSelecionada: PerfilTab = PerfilTab.DESTAQUES,
    val publicacoes: List<Publicacao> = emptyList(),
    val professores: List<Professor> = emptyList(),
    val materiaisRecentes: List<Publicacao> = emptyList(),
    val mensagem: String? = null
) {
    val nomeFormatado: String
        get() = nome.trim()
}

// ─────────────────────────────────────────────────────────
//  VIEWMODEL
// ─────────────────────────────────────────────────────────

class PerfilViewModel(application: Application) : AndroidViewModel(application) {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()

    private val prefs by lazy {
        getApplication<Application>().getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
    }

    private val _uiState = MutableStateFlow(PerfilUiState())
    val uiState: StateFlow<PerfilUiState> = _uiState.asStateFlow()

    private var publicacoesListener: ValueEventListener? = null
    private var followingListener: ValueEventListener? = null
    private var observedUserId: String? = null

    /** Deve ser chamado assim que a tela souber de quem é o perfil (nulo = utilizador atual). */
    fun iniciar(userIdArg: String?) {
        val uid = userIdArg ?: auth.currentUser?.uid

        if (uid == null) {
            // Sem sessão ativa e nenhum userId explícito: mostra tela de login em vez
            // de ficar preso em "carregando" para sempre.
            observedUserId = null
            _uiState.update { PerfilUiState(carregando = false, precisaLogin = true) }
            return
        }

        if (uid == observedUserId) return
        observedUserId = uid

        _uiState.update {
            PerfilUiState(userId = uid, donoDoPerfil = auth.currentUser?.uid == uid)
        }

        carregarCache(uid)
        carregarPerfil(uid)
        carregarSeguindo(uid)
        carregarProfessores()
        carregarMateriaisRecentes(uid)
        verificarPro(uid)
    }

    override fun onCleared() {
        super.onCleared()
        limparListeners()
    }

    private fun limparListeners() {
        val uid = observedUserId
        publicacoesListener?.let {
            uid?.let { id -> database.getReference("userPublicacoes").child(id).removeEventListener(it) }
        }
        publicacoesListener = null

        followingListener?.let {
            val currentUserId = auth.currentUser?.uid
            if (currentUserId != null && uid != null) {
                database.getReference("users").child(currentUserId)
                    .child("following").child(uid).removeEventListener(it)
            }
        }
        followingListener = null
    }

    // ── CACHE LOCAL ──────────────────────────────────────────────────────

    private fun carregarCache(userId: String) {
        val cachedUserId = prefs.getString("cached_user_id", null)
        if (cachedUserId != userId) return

        _uiState.update {
            it.copy(
                nome = prefs.getString("teacher_name", "") ?: "",
                especialidade = prefs.getString("teacher_specialty", "") ?: "",
                fotoUrl = prefs.getString("teacher_photo", "") ?: "",
                seguidores = prefs.getInt("followers_count", 0),
                seguindo = prefs.getInt("following_count", 0)
            )
        }
    }

    private fun salvarCache(sobre: String) {
        val s = _uiState.value
        prefs.edit().apply {
            putString("cached_user_id", s.userId)
            putString("teacher_name", s.nome)
            putString("teacher_specialty", s.especialidade)
            putString("teacher_photo", s.fotoUrl)
            putString("teacher_about", sobre)
            putInt("followers_count", s.seguidores)
            putInt("following_count", s.seguindo)
            apply()
        }
    }

    // ── DADOS DO PERFIL ──────────────────────────────────────────────────

    private fun carregarPerfil(userId: String) {
        _uiState.update { it.copy(carregando = true) }

        firestore.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                if (observedUserId != userId) return@addOnSuccessListener

                if (document.exists()) {
                    val nome = document.getString("name") ?: "Nome não disponível"
                    val especialidade = document.getString("specialty") ?: "Especialidade não definida"
                    val fotoUrl = document.getString("photoUrl") ?: ""
                    val sobre = document.getString("about") ?: "Nenhuma informação disponível"

                    _uiState.update {
                        it.copy(
                            carregando = false,
                            nome = nome,
                            especialidade = especialidade,
                            fotoUrl = fotoUrl,
                            sobre = sobre
                        )
                    }

                    contarSeguidoresESeguindo(userId)
                    salvarCache(sobre)
                    if (!_uiState.value.donoDoPerfil) verificarSeSegue(userId)
                } else {
                    criarPerfilBasicoSeNecessario(userId)
                }
            }
            .addOnFailureListener { e ->
                if (observedUserId != userId) return@addOnFailureListener
                _uiState.update { it.copy(carregando = false, mensagem = "Erro: ${e.message}") }
            }
    }

    private fun criarPerfilBasicoSeNecessario(userId: String) {
        val currentUser = auth.currentUser
        if (currentUser == null || currentUser.uid != userId) {
            _uiState.update { it.copy(carregando = false, mensagem = "Perfil não encontrado") }
            return
        }

        val perfilBasico = hashMapOf(
            "name" to (currentUser.displayName ?: "Usuário"),
            "email" to (currentUser.email ?: ""),
            "specialty" to "Não definida",
            "about" to "",
            "photoUrl" to (currentUser.photoUrl?.toString() ?: ""),
            "followersCount" to 0,
            "followingCount" to 0,
            "createdAt" to FieldValue.serverTimestamp()
        )

        firestore.collection("users").document(userId).set(perfilBasico)
            .addOnSuccessListener {
                if (observedUserId != userId) return@addOnSuccessListener
                _uiState.update { it.copy(mensagem = "Perfil criado. Complete suas informações") }
                carregarPerfil(userId)
            }
            .addOnFailureListener { e ->
                if (observedUserId != userId) return@addOnFailureListener
                _uiState.update { it.copy(carregando = false, mensagem = "Erro ao criar perfil: ${e.message}") }
            }
    }

    fun recarregarFotoESeguidores() {
        val userId = observedUserId ?: return
        val cachedPhoto = prefs.getString("teacher_photo", "")
        if (!cachedPhoto.isNullOrEmpty()) {
            _uiState.update { it.copy(fotoUrl = cachedPhoto) }
        }

        firestore.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                if (observedUserId != userId || !document.exists()) return@addOnSuccessListener
                val fotoUrl = document.getString("photoUrl") ?: ""
                if (fotoUrl.isNotEmpty() && fotoUrl != _uiState.value.fotoUrl) {
                    _uiState.update { it.copy(fotoUrl = fotoUrl) }
                    prefs.edit().putString("teacher_photo", fotoUrl).apply()
                }
            }

        reloadFollowCounts(userId)
    }

    // ── SEGUIDORES / SEGUINDO ────────────────────────────────────────────

    private fun contarSeguidoresESeguindo(userId: String) {
        val userRef = database.getReference("users").child(userId)

        userRef.child("followers").get().addOnSuccessListener { snapshot ->
            if (observedUserId != userId) return@addOnSuccessListener
            val count = snapshot.childrenCount.toInt()
            _uiState.update { it.copy(seguidores = count) }
            firestore.collection("users").document(userId).update("followersCount", count)
        }

        userRef.child("following").get().addOnSuccessListener { snapshot ->
            if (observedUserId != userId) return@addOnSuccessListener
            val count = snapshot.childrenCount.toInt()
            _uiState.update { it.copy(seguindo = count) }
            firestore.collection("users").document(userId).update("followingCount", count)
            salvarCache(_uiState.value.sobre)
        }
    }

    private fun reloadFollowCounts(userId: String) {
        val userRef = database.getReference("users").child(userId)

        userRef.child("followers").get().addOnSuccessListener { snapshot ->
            if (observedUserId != userId) return@addOnSuccessListener
            val count = snapshot.childrenCount.toInt()
            if (count != _uiState.value.seguidores) {
                _uiState.update { it.copy(seguidores = count) }
                firestore.collection("users").document(userId).update("followersCount", count)
            }
        }

        userRef.child("following").get().addOnSuccessListener { snapshot ->
            if (observedUserId != userId) return@addOnSuccessListener
            val count = snapshot.childrenCount.toInt()
            if (count != _uiState.value.seguindo) {
                _uiState.update { it.copy(seguindo = count) }
                firestore.collection("users").document(userId).update("followingCount", count)
            }
            salvarCache(_uiState.value.sobre)
        }
    }

    private fun verificarSeSegue(userId: String) {
        val currentUserId = auth.currentUser?.uid ?: return
        followingListener?.let {
            database.getReference("users").child(currentUserId)
                .child("following").child(userId).removeEventListener(it)
        }

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (observedUserId != userId) return
                _uiState.update { it.copy(aSeguir = snapshot.exists()) }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        followingListener = listener
        database.getReference("users").child(currentUserId)
            .child("following").child(userId)
            .addValueEventListener(listener)
    }

    private fun carregarSeguindo(userId: String) {
        if (auth.currentUser?.uid == userId) return
        verificarSeSegue(userId)
    }

    fun alternarSeguir() {
        val userId = observedUserId ?: return
        val currentUserId = auth.currentUser?.uid ?: return
        if (_uiState.value.aSeguir) desseguir(currentUserId, userId) else seguir(currentUserId, userId)
    }

    private fun seguir(currentUserId: String, userId: String) {
        val updates = hashMapOf<String, Any>(
            "users/$currentUserId/following/$userId" to true,
            "users/$userId/followers/$currentUserId" to true
        )
        database.reference.updateChildren(updates)
            .addOnSuccessListener {
                if (observedUserId != userId) return@addOnSuccessListener
                contarSeguidoresESeguindo(userId)
                _uiState.update { it.copy(aSeguir = true, mensagem = "Você está seguindo ${it.nome}") }
            }
            .addOnFailureListener { e ->
                _uiState.update { it.copy(mensagem = "Erro ao seguir: ${e.message}") }
            }
    }

    private fun desseguir(currentUserId: String, userId: String) {
        database.reference.child("users").child(currentUserId).child("following").child(userId).removeValue()
        database.reference.child("users").child(userId).child("followers").child(currentUserId).removeValue()
            .addOnSuccessListener {
                if (observedUserId != userId) return@addOnSuccessListener
                contarSeguidoresESeguindo(userId)
                _uiState.update { it.copy(aSeguir = false, mensagem = "Você deixou de seguir ${it.nome}") }
            }
            .addOnFailureListener { e ->
                _uiState.update { it.copy(mensagem = "Erro ao deixar de seguir: ${e.message}") }
            }
    }

    // ── PRO ──────────────────────────────────────────────────────────────

    private fun verificarPro(userId: String) {
        // Fonte de verdade: ProStatusChecker (sincronizado com
        // "pagantes_professores" no Realtime Database, com validação de
        // expiração). Se já estiver carregado, aplica na hora; caso
        // contrário usa o fallback assíncrono (RTDB direto -> Cloud Function).
        if (ProStatusChecker.isLoaded) {
            _uiState.update { it.copy(isPro = ProStatusChecker.isPro(userId)) }
            return
        }
        ProStatusChecker.isPro(userId) { isPro ->
            if (observedUserId != userId) return@isPro
            _uiState.update { it.copy(isPro = isPro) }
        }
    }

    // ── OUTROS PROFESSORES ───────────────────────────────────────────────

    private fun carregarProfessores() {
        firestore.collection("users").limit(5).get()
            .addOnSuccessListener { documents ->
                val lista = documents.mapNotNull { document ->
                    try {
                        Professor(
                            id = document.id,
                            name = document.getString("name") ?: "Sem nome",
                            specialty = document.getString("specialty") ?: "Sem especialidade",
                            photoUrl = document.getString("photoUrl") ?: "",
                            followersCount = document.getLong("followersCount")?.toInt() ?: 0
                        )
                    } catch (e: Exception) { null }
                }
                _uiState.update { it.copy(professores = lista) }
            }
    }

    // ── MATERIAIS / PUBLICAÇÕES ──────────────────────────────────────────

    private fun carregarMateriaisRecentes(userId: String) {
        database.getReference("userPublicacoes").child(userId).limitToLast(4)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (observedUserId != userId) return
                    val lista = snapshot.children.mapNotNull { child ->
                        try { parsePublicacao(child) } catch (e: Exception) { null }
                    }.sortedByDescending { it.timestamp }
                    _uiState.update { it.copy(materiaisRecentes = lista) }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun parsePublicacao(snapshot: DataSnapshot): Publicacao {
        return Publicacao(
            id = snapshot.key ?: "",
            titulo = snapshot.child("titulo").getValue(String::class.java)
                ?: snapshot.child("descricao").getValue(String::class.java) ?: "Sem título",
            descricao = snapshot.child("descricao").getValue(String::class.java) ?: "",
            imageUrl = snapshot.child("imageUrl").getValue(String::class.java),
            documentUrl = snapshot.child("documentUrl").getValue(String::class.java),
            documentName = snapshot.child("documentName").getValue(String::class.java),
            timestamp = snapshot.child("timestamp").getValue(Long::class.java) ?: 0L,
            tipo = snapshot.child("tipo").getValue(String::class.java) ?: "material",
            materia = snapshot.child("materia").getValue(String::class.java) ?: ""
        )
    }

    fun selecionarAba(tab: PerfilTab) {
        _uiState.update { it.copy(abaSelecionada = tab) }
        if (tab == PerfilTab.MATERIAIS) carregarPublicacoes()
    }

    private fun carregarPublicacoes() {
        val userId = observedUserId ?: return
        _uiState.update { it.copy(carregando = true) }

        publicacoesListener?.let {
            database.getReference("userPublicacoes").child(userId).removeEventListener(it)
        }

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (observedUserId != userId) return
                val lista = snapshot.children.mapNotNull { child ->
                    try { parsePublicacao(child) } catch (e: Exception) { null }
                }.sortedByDescending { it.timestamp }
                _uiState.update { it.copy(carregando = false, publicacoes = lista) }
            }
            override fun onCancelled(error: DatabaseError) {
                if (observedUserId != userId) return
                _uiState.update { it.copy(carregando = false) }
            }
        }
        publicacoesListener = listener
        database.getReference("userPublicacoes").child(userId).addValueEventListener(listener)
    }

    fun consumirMensagem() {
        _uiState.update { it.copy(mensagem = null) }
    }

    /** Chamado pela LoginScreen após autenticação bem-sucedida, para carregar o perfil recém-logado. */
    fun aoLogar() {
        val uid = auth.currentUser?.uid ?: return
        observedUserId = null // força reinício mesmo que já tenha sido observado antes do logout
        iniciar(uid)
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    PerfilViewModel(application) as T
            }
    }
}

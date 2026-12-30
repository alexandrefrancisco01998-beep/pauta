package com.ap.pautaa.main.ui.perfil

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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
    val email: String = "",
    val telefone: String = "",
    val genero: String = "",
    val aniversario: String = "",
    val escola: String = "",
    val provincia: String = "",
    val distrito: String = "",
    val zip: String = "",
    val formacaoProfessores: String = "",
    val licenciaturaInstituicao: String = "",
    val licenciaturaCurso: String = "",
    val licenciaturaNota: String = "",
    val licenciaturaAno: String = "",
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

    fun iniciar(userIdArg: String?) {
        val uid = userIdArg ?: auth.currentUser?.uid

        if (uid == null) {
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

    private var firestoreListener: ListenerRegistration? = null

    private fun limparListeners() {
        firestoreListener?.remove()
        firestoreListener = null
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

    private fun carregarPerfil(userId: String) {
        _uiState.update { it.copy(carregando = true) }

        firestoreListener?.remove()
        firestoreListener = firestore.collection("users").document(userId)
            .addSnapshotListener { document, e ->
                if (observedUserId != userId) return@addSnapshotListener

                if (document != null && document.exists()) {
                    val context = getApplication<Application>()
                    val nome = document.getString("name") ?: context.getString(R.string.usuario_padrao)
                    val email = document.getString("email") ?: ""
                    val telefone = document.getString("telefone") ?: document.getString("phone") ?: ""
                    val genero = document.getString("gender") ?: document.getString("genero") ?: ""
                    val aniversario = document.getString("birthday") ?: document.getString("aniversario") ?: ""
                    val escola = document.getString("school") ?: document.getString("escola") ?: document.getString("nomeEscola") ?: ""
                    val provincia = document.getString("provincia") ?: document.getString("province") ?: ""
                    val distrito = document.getString("distrito") ?: document.getString("district") ?: ""
                    val zip = document.getString("zip") ?: ""
                    val formacaoProfessores = document.getString("formacao_professores") ?: ""
                    val licenciaturaInstituicao = document.getString("licenciatura_instituicao") ?: ""
                    val licenciaturaCurso = document.getString("licenciatura_curso") ?: ""
                    val licenciaturaNota = document.getString("licenciatura_nota") ?: ""
                    val licenciaturaAno = document.getString("licenciatura_ano") ?: ""
                    val especialidade = document.getString("specialty") ?: context.getString(R.string.perfil_especialidade_nao_definida)
                    val fotoUrl = document.getString("photoUrl") ?: ""
                    val sobre = document.getString("about") ?: context.getString(R.string.perfil_sem_informacao)

                    _uiState.update {
                        it.copy(
                            carregando = false,
                            nome = nome,
                            email = email,
                            telefone = telefone,
                            genero = genero,
                            aniversario = aniversario,
                            escola = escola,
                            provincia = provincia,
                            distrito = distrito,
                            zip = zip,
                            formacaoProfessores = formacaoProfessores,
                            licenciaturaInstituicao = licenciaturaInstituicao,
                            licenciaturaCurso = licenciaturaCurso,
                            licenciaturaNota = licenciaturaNota,
                            licenciaturaAno = licenciaturaAno,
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
    }

    private fun criarPerfilBasicoSeNecessario(userId: String) {
        val currentUser = auth.currentUser
        val context = getApplication<Application>()
        if (currentUser == null || currentUser.uid != userId) {
            _uiState.update { it.copy(carregando = false, mensagem = context.getString(R.string.msg_perfil_nao_encontrado)) }
            return
        }

        val perfilBasico = hashMapOf(
            "name" to (currentUser.displayName ?: context.getString(R.string.usuario_padrao)),
            "email" to (currentUser.email ?: ""),
            "specialty" to context.getString(R.string.perfil_especialidade_nao_definida),
            "about" to "",
            "photoUrl" to (currentUser.photoUrl?.toString() ?: ""),
            "followersCount" to 0,
            "followingCount" to 0,
            "createdAt" to FieldValue.serverTimestamp()
        )

        firestore.collection("users").document(userId).set(perfilBasico)
            .addOnSuccessListener {
                if (observedUserId != userId) return@addOnSuccessListener
                _uiState.update { it.copy(mensagem = context.getString(R.string.msg_perfil_criado)) }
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

    private fun contarSeguidoresESeguindo(userId: String) {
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

    fun alternarSeguir(context: Context) {
        val userId = observedUserId ?: return
        val currentUserId = auth.currentUser?.uid ?: return
        if (_uiState.value.aSeguir) desseguir(currentUserId, userId, context) else seguir(currentUserId, userId, context)
    }

    private fun seguir(currentUserId: String, userId: String, context: Context) {
        val updates = hashMapOf<String, Any>(
            "users/$currentUserId/following/$userId" to true,
            "users/$userId/followers/$currentUserId" to true
        )
        database.reference.updateChildren(updates)
            .addOnSuccessListener {
                if (observedUserId != userId) return@addOnSuccessListener
                contarSeguidoresESeguindo(userId)
                val msg = context.getString(R.string.msg_seguindo_usuario, _uiState.value.nome)
                _uiState.update { it.copy(aSeguir = true, mensagem = msg) }
            }
            .addOnFailureListener { e ->
                _uiState.update { it.copy(mensagem = "Erro ao seguir: ${e.message}") }
            }
    }

    private fun desseguir(currentUserId: String, userId: String, context: Context) {
        database.reference.child("users").child(currentUserId).child("following").child(userId).removeValue()
        database.reference.child("users").child(userId).child("followers").child(currentUserId).removeValue()
            .addOnSuccessListener {
                if (observedUserId != userId) return@addOnSuccessListener
                contarSeguidoresESeguindo(userId)
                val msg = context.getString(R.string.msg_deixou_de_seguir, _uiState.value.nome)
                _uiState.update { it.copy(aSeguir = false, mensagem = msg) }
            }
            .addOnFailureListener { e ->
                _uiState.update { it.copy(mensagem = "Erro ao deixar de seguir: ${e.message}") }
            }
    }

    private fun verificarPro(userId: String) {
        if (ProStatusChecker.isLoaded) {
            _uiState.update { it.copy(isPro = ProStatusChecker.isPro(userId)) }
            return
        }
        ProStatusChecker.isPro(userId) { isPro ->
            if (observedUserId != userId) return@isPro
            _uiState.update { it.copy(isPro = isPro) }
        }
    }

    private fun carregarProfessores() {
        firestore.collection("users").limit(5).get()
            .addOnSuccessListener { documents ->
                val context = getApplication<Application>()
                val lista = documents.mapNotNull { document ->
                    try {
                        Professor(
                            id = document.id,
                            name = document.getString("name") ?: context.getString(R.string.usuario_padrao),
                            specialty = document.getString("specialty") ?: context.getString(R.string.perfil_sem_especialidade),
                            photoUrl = document.getString("photoUrl") ?: "",
                            followersCount = document.getLong("followersCount")?.toInt() ?: 0
                        )
                    } catch (e: Exception) { null }
                }
                _uiState.update { it.copy(professores = lista) }
            }
    }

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

    fun aoLogar() {
        val uid = auth.currentUser?.uid ?: return
        observedUserId = null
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
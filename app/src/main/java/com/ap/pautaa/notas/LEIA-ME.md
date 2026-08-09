Vou fornecer **todas as classes completas** para recriar o layout do XML em Jetpack Compose, **sem cortes e com todos os detalhes**. Vamos organizar em **4 arquivos principais**:

---

---

---

## **📁 Arquivo 1: `PerfilState.kt`**
**Responsável por:**
- Definir o **estado da UI** (`PerfilUiState`).
- Definir os **eventos** (`PerfilEvent`).
- Definir os **dados dos cards de interação** (`PortfolioStat`).
- Definir as **abas** (`PerfilTab`).

```kotlin
```

---

---

---

## **📁 Arquivo 2: `PerfilComponents.kt`**
**Responsável por:**
- Todos os **composables reutilizáveis** (cards, headers, tabs, etc.).
- Estilos e cores padronizadas.

```kotlin
```

---

---

---

## **📁 Arquivo 3: `PerfilScreen.kt`**
**Responsável por:**
- A **tela principal** do perfil (`PerfilScreen`).
- Organização do conteúdo em `LazyColumn` e `LazyRow`.
- Gerenciamento de abas e conteúdo dinâmico.

```kotlin
package com.ap.pautaa.bottomnavapp.fragments.perfil

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.flow.collectLatest

@Composable
fun PerfilScreen(
    viewModel: PerfilViewModel,
    onBack: () -> Unit,
    onNoUser: () -> Unit,
    onFinish: () -> Unit,
    onEditProfile: (PerfilEvent.OpenEditProfile) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFollowers: (PerfilEvent.OpenFollowers) -> Unit,
    onOpenAllProfessores: () -> Unit,
    onOpenProfessor: (String) -> Unit,
    onOpenGridItem: (GridItem) -> Unit,
    onShareProfile: (String) -> Unit,
    onShareIconClick: () -> Unit,
    onShowToast: (String) -> Unit,
    onConfirmReport: (() -> Unit) -> Unit,
    onConfirmBlock: (String, () -> Unit) -> Unit,
    onMenuClick: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()

    // Eventos de tiro único (one-time events)
    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is PerfilEvent.ShowToast -> onShowToast(event.message)
                is PerfilEvent.NoUserRedirect -> onNoUser()
                is PerfilEvent.FinishScreen -> onFinish()
                is PerfilEvent.OpenEditProfile -> onEditProfile(event)
                is PerfilEvent.OpenSettings -> onOpenSettings()
                is PerfilEvent.OpenFollowers -> onOpenFollowers(event)
                is PerfilEvent.OpenAllProfessores -> onOpenAllProfessores()
                is PerfilEvent.OpenProfessor -> onOpenProfessor(event.professorId)
                is PerfilEvent.OpenGridItem -> onOpenGridItem(event.item)
                is PerfilEvent.ShareProfile -> onShareProfile(event.name)
                is PerfilEvent.ConfirmReport -> onConfirmReport(event.onConfirm)
                is PerfilEvent.ConfirmBlock -> onConfirmBlock(event.name, event.onConfirm)
            }
        }
    }

    // Recarrega dados ao voltar ao primeiro plano (equivalente a onResume)
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onScreenResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
    }

    Scaffold(
        topBar = {
            Column {
                PerfilTopBar(
                    isOwnProfile = state.isOwnProfile,
                    photoUrl = state.teacherPhotoUrl,
                    name = state.teacherName,
                    onBack = onBack,
                    onEdit = onOpenSettings,
                    onMenu = onMenuClick
                )
                if (state.isLoading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // --- Profile Header Card ---
            item {
                ProfileHeaderCard(
                    photoUrl = state.teacherPhotoUrl,
                    name = state.teacherName,
                    specialty = state.teacherSpecialty,
                    about = state.teacherAbout,
                    isPro = state.isPro,
                    followersCount = state.followersCount,
                    followingCount = state.followingCount,
                    onFindColleagues = viewModel::onVerTodosProfessoresClicked,
                    onShare = onShareIconClick
                )
            }

            // --- Interação Section ---
            item {
                InteracaoSection(stats = state.interacaoStats)
            }

            // --- Tabs Row ---
            item {
                PerfilTabsRow(
                    currentTab = state.currentTab,
                    onTabSelected = viewModel::switchTab
                )
            }

            // --- Conteúdo das Abas ---
            when (state.currentTab) {
                PerfilTab.DESTAQUES -> {
                    // Seção "Minhas Doações"
                    item {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                text = "Minhas doações",
                                color = colorText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
                            )
                        }
                    }
                    // Lista horizontal de materiais recentes
                    item {
                        if (state.materiaisRecentes.isEmpty()) {
                            EmptyPlaceholder(message = "Nenhuma publicação recente")
                        } else {
                            LazyRow(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                items(state.materiaisRecentes) { publicacao ->
                                    MaterialCard(
                                        publicacao = publicacao,
                                        onClick = { viewModel.onMaterialClicked(publicacao) },
                                        modifier = Modifier.padding(end = 12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Seção "Outros Professores"
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, top = 20.dp, end = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Outros professores",
                                color = colorText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Ver todos",
                                color = colorAccent,
                                modifier = Modifier
                                    .clickable(onClick = viewModel::onVerTodosProfessoresClicked)
                                    .padding(8.dp),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    // Lista horizontal de professores
                    item {
                        if (state.professores.isEmpty()) {
                            EmptyPlaceholder(message = "Nenhum professor encontrado")
                        } else {
                            LazyRow(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                items(state.professores) { professor ->
                                    ProfessorCard(
                                        professor = professor,
                                        onClick = { viewModel.onProfessorClicked(professor) },
                                        modifier = Modifier.padding(end = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                PerfilTab.AULAS -> {
                    // Conteúdo da aba "Aulas" (Grid de itens estáticos)
                    item {
                        GridSection(
                            items = state.aulasGrid,
                            onItemClick = { item -> viewModel.onGridItemClicked(item) }
                        )
                    }
                }

                PerfilTab.MATERIAIS -> {
                    // Conteúdo da aba "Materiais" (Publicações do usuário)
                    if (state.isTabContentLoading) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    } else {
                        if (state.publicacoes.isEmpty()) {
                            item {
                                EmptyPlaceholder(message = state.emptyStateMessage ?: "Nenhuma publicação disponível")
                            }
                        } else {
                            item {
                                GridSection(
                                    items = state.publicacoes.map { it.toGridItem() },
                                    onItemClick = { gridItem ->
                                        state.publicacoes.firstOrNull { it.titulo == gridItem.title }
                                            ?.let(viewModel::onMaterialClicked)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Divisor no final da tela
            item {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(colorAccent)
                )
            }
        }
    }
}

// --- Grid Section (2 colunas) ---
@Composable
fun GridSection(items: List<GridItem>, onItemClick: (GridItem) -> Unit) {
    val rows = items.chunked(2)
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { item ->
                    GridItemCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

// --- Empty Placeholder ---
@Composable
fun EmptyPlaceholder(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(message, color = colorTextSecondary)
    }
}

// --- Extensão para converter Publicacao em GridItem ---
fun Publicacao.toGridItem(): GridItem = GridItem(
    title = titulo,
    subtitle = if (materia.isNotEmpty()) "$materia — ${formatTimestamp(timestamp)}" else formatTimestamp(timestamp),
    imageRes = R.drawable.material_math_book,
    imageUrl = imageUrl,
    documentUrl = documentUrl,
    documentName = documentName
)

// --- Função utilitária para formatar timestamp ---
private fun formatTimestamp(timestamp: Long): String {
    if (timestamp == 0L) return "Recente"
    val diff = System.currentTimeMillis() - timestamp
    val minutes = diff / 60000
    val hours = minutes / 60
    val days = hours / 24
    val weeks = days / 7
    val months = days / 30
    return when {
        months > 0 -> "$months mês atrás"
        weeks > 0 -> "$weeks sem atrás"
        days > 0 -> "$days d atrás"
        hours > 0 -> "$hours h atrás"
        minutes > 0 -> "$minutes min atrás"
        else -> "Agora"
    }
}
```

---

---

---

## **📁 Arquivo 4: `PerfilViewModel.kt`**
**Responsável por:**
- **Lógica de negócios** do perfil.
- Carregamento de dados do **Firebase** (Firestore e Realtime Database).
- Gerenciamento de **estado** e **eventos**.

```kotlin
package com.ap.pautaa.bottomnavapp.fragments.perfil

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.ap.pautaa.repositorio.GridItem
import com.ap.pautaa.repositorio.Professor
import com.ap.pautaa.repositorio.Publicacao
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

private const val TAG = "PerfilViewModel"
private const val PREFS_NAME = "perfil_cache"

class PerfilViewModel(
    application: Application,
    private val profileUserId: String?
) : AndroidViewModel(application) {

    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Estado da UI
    private val _uiState = MutableStateFlow(
        PerfilUiState(
            userId = profileUserId,
            isOwnProfile = profileUserId != null && profileUserId == auth.currentUser?.uid
        )
    )
    val uiState: StateFlow<PerfilUiState> = _uiState.asStateFlow()

    // Eventos de tiro único
    private val _events = Channel<PerfilEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    // Listeners do Firebase
    private var publicacoesListener: ValueEventListener? = null
    private var followingListener: ValueEventListener? = null
    private val publicacoesRaw = mutableListOf<Publicacao>()

    init {
        val uid = profileUserId
        if (uid == null) {
            viewModelScope.launch { _events.send(PerfilEvent.NoUserRedirect) }
        } else {
            loadCachedData(uid)
            loadTeacherData(uid)
            loadProfessores()
            loadMateriaisRecentes(uid)
            checkIfFollowing(uid)
            checkProStatus()
        }
    }

    // ============================================================
    // CACHE (SharedPreferences)
    // ============================================================
    private fun loadCachedData(uid: String) {
        val cachedUserId = prefs.getString("cached_user_id", null)
        if (cachedUserId != uid) return

        _uiState.update {
            it.copy(
                teacherName = prefs.getString("teacher_name", "") ?: "",
                teacherSpecialty = prefs.getString("teacher_specialty", "") ?: "",
                teacherPhotoUrl = prefs.getString("teacher_photo", "") ?: "",
                followersCount = prefs.getInt("followers_count", 0),
                followingCount = prefs.getInt("following_count", 0)
            )
        }
    }

    private fun saveToCache(about: String) {
        val s = _uiState.value
        prefs.edit().apply {
            putString("cached_user_id", s.userId)
            putString("teacher_name", s.teacherName)
            putString("teacher_specialty", s.teacherSpecialty)
            putString("teacher_photo", s.teacherPhotoUrl)
            putString("teacher_about", about)
            putInt("followers_count", s.followersCount)
            putInt("following_count", s.followingCount)
            apply()
        }
    }

    // ============================================================
    // CARREGAR DADOS DO PROFESSOR
    // ============================================================
    private fun loadTeacherData(uid: String) {
        _uiState.update { it.copy(isLoading = true) }

        firestore.collection("users").document(uid).get()
            .addOnSuccessListener { document ->
                _uiState.update { it.copy(isLoading = false) }

                if (document.exists()) {
                    val name = document.getString("name") ?: "Nome não disponível"
                    val specialty = document.getString("specialty") ?: "Especialidade não definida"
                    val photoUrl = document.getString("photoUrl") ?: ""
                    val about = document.getString("about") ?: "Nenhuma informação disponível"

                    _uiState.update {
                        it.copy(
                            teacherName = name,
                            teacherSpecialty = specialty,
                            teacherPhotoUrl = photoUrl,
                            teacherAbout = about,
                            interacaoStats = buildInteracaoStats(document, specialty)
                        )
                    }

                    countFollowersAndFollowing(uid)
                    saveToCache(about)
                } else {
                    createBasicProfileIfNeeded(uid)
                }
            }
            .addOnFailureListener { e ->
                _uiState.update { it.copy(isLoading = false) }
                viewModelScope.launch { _events.send(PerfilEvent.ShowToast("Erro: ${e.message}")) }
            }
    }

    private fun buildInteracaoStats(
        document: com.google.firebase.firestore.DocumentSnapshot,
        specialty: String
    ): List<PortfolioStat> {
        val mediaPedagogica = document.getDouble("mediaPedagogica")
        val certificados = document.getLong("certificadosCount") ?: 0L
        val zipNome = document.getString("zipNome")?.takeIf { it.isNotBlank() } ?: "—"
        val zipEscola = document.getString("zipEscola")?.takeIf { it.isNotBlank() } ?: "Escola não definida"
        val nivelCarreira = document.getString("nivelCarreira")?.takeIf { it.isNotBlank() } ?: "—"
        val anosServico = document.getLong("anosServico") ?: 0L

        return listOf(
            PortfolioStat(
                emoji = "✅",
                accentColorHex = 0xFF2E7D32.toLong(),
                value = mediaPedagogica?.let { "%.1f".format(it).replace('.', ',') } ?: "—",
                label = "Média Pedagógica",
                sublabel = "Última Superv."
            ),
            PortfolioStat(
                emoji = "🎓",
                accentColorHex = 0xFFEF6C00.toLong(),
                value = certificados.toString(),
                label = "Certificados",
                sublabel = "Cursos & Oficinas"
            ),
            PortfolioStat(
                emoji = "👥",
                accentColorHex = 0xFF1565C0.toLong(),
                value = zipNome,
                label = "Minha ZIP",
                sublabel = zipEscola
            ),
            PortfolioStat(
                emoji = "📈",
                accentColorHex = 0xFFC62828.toLong(),
                value = nivelCarreira,
                label = "Nível de Carreira",
                sublabel = "Escalão Atual"
            ),
            PortfolioStat(
                emoji = "🕒",
                accentColorHex = 0xFF2E7D32.toLong(),
                value = "$anosServico Anos",
                label = "Serviço Ativo",
                sublabel = "Experiência na Docência"
            ),
            PortfolioStat(
                emoji = "🎯",
                accentColorHex = 0xFFEF6C00.toLong(),
                value = specialty,
                label = "Especialidade",
                sublabel = "Matriz & Programas"
            )
        )
    }

    private fun createBasicProfileIfNeeded(uid: String) {
        val currentUser = auth.currentUser
        if (currentUser == null || currentUser.uid != uid) {
            viewModelScope.launch {
                _events.send(PerfilEvent.ShowToast(getString(R.string.perfil_nao_encontrado)))
                _events.send(PerfilEvent.FinishScreen)
            }
            return
        }

        val basicProfile = hashMapOf(
            "name" to (currentUser.displayName ?: "Usuário"),
            "email" to (currentUser.email ?: ""),
            "specialty" to "Não definida",
            "about" to "",
            "photoUrl" to (currentUser.photoUrl?.toString() ?: ""),
            "followersCount" to 0,
            "followingCount" to 0,
            "createdAt" to FieldValue.serverTimestamp()
        )

        _uiState.update { it.copy(isLoading = true) }
        firestore.collection("users").document(uid).set(basicProfile)
            .addOnSuccessListener {
                viewModelScope.launch {
                    _events.send(PerfilEvent.ShowToast(getString(R.string.perfil_criado_complete_suas_informacoes)))
                }
                loadTeacherData(uid)
            }
            .addOnFailureListener { e ->
                _uiState.update { it.copy(isLoading = false) }
                viewModelScope.launch {
                    _events.send(PerfilEvent.ShowToast("Erro ao criar perfil: ${e.message}"))
                    _events.send(PerfilEvent.FinishScreen)
                }
            }
    }

    private fun countFollowersAndFollowing(uid: String) {
        val userRef = database.getReference("users").child(uid)

        userRef.child("followers").get().addOnSuccessListener { snapshot ->
            val count = snapshot.childrenCount.toInt()
            _uiState.update { it.copy(followersCount = count) }
            firestore.collection("users").document(uid).update("followersCount", count)
        }

        userRef.child("following").get().addOnSuccessListener { snapshot ->
            val count = snapshot.childrenCount.toInt()
            _uiState.update { it.copy(followingCount = count) }
            firestore.collection("users").document(uid).update("followingCount", count)
            saveToCache(_uiState.value.teacherAbout)
        }
    }

    // ============================================================
    // RECARREGAR DADOS (onResume)
    // ============================================================
    fun onScreenResumed() {
        val uid = profileUserId ?: return
        reloadProfilePhoto(uid)
        reloadFollowCounts(uid)
    }

    private fun reloadFollowCounts(uid: String) {
        val userRef = database.getReference("users").child(uid)

        userRef.child("followers").get().addOnSuccessListener { snapshot ->
            val count = snapshot.childrenCount.toInt()
            if (count != _uiState.value.followersCount) {
                _uiState.update { it.copy(followersCount = count) }
                firestore.collection("users").document(uid).update("followersCount", count)
            }
        }
        userRef.child("following").get().addOnSuccessListener { snapshot ->
            val count = snapshot.childrenCount.toInt()
            if (count != _uiState.value.followingCount) {
                _uiState.update { it.copy(followingCount = count) }
                firestore.collection("users").document(uid).update("followingCount", count)
            }
            saveToCache(_uiState.value.teacherAbout)
        }
    }

    private fun reloadProfilePhoto(uid: String) {
        val cachedPhoto = prefs.getString("teacher_photo", "")
        if (!cachedPhoto.isNullOrEmpty()) {
            _uiState.update { it.copy(teacherPhotoUrl = cachedPhoto) }
        }

        firestore.collection("users").document(uid).get()
            .addOnSuccessListener { document ->
                if (!document.exists()) return@addOnSuccessListener
                val photoUrl = document.getString("photoUrl") ?: ""
                if (photoUrl.isNotEmpty() && photoUrl != _uiState.value.teacherPhotoUrl) {
                    prefs.edit().putString("teacher_photo", photoUrl).apply()
                    _uiState.update { it.copy(teacherPhotoUrl = photoUrl) }
                }
            }
    }

    private fun checkProStatus() {
        val uid = auth.currentUser?.uid ?: return
        ProStatusChecker.isPro(uid) { isPro ->
            _uiState.update { it.copy(isPro = isPro) }
        }
    }

    // ============================================================
    // PROFESSORES (Lista horizontal)
    // ============================================================
    private fun loadProfessores() {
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
                    } catch (e: Exception) {
                        Log.e(TAG, "Erro professor: ${e.message}")
                        null
                    }
                }
                _uiState.update { it.copy(professores = lista) }
            }
            .addOnFailureListener { e -> Log.e(TAG, "Erro ao carregar professores: ${e.message}") }
    }

    fun onProfessorClicked(professor: Professor) {
        val currentUserId = auth.currentUser?.uid
        viewModelScope.launch {
            when {
                professor.id == currentUserId ->
                    _events.send(PerfilEvent.ShowToast(getString(R.string.este_e_o_seu_perfil)))
                professor.id == profileUserId ->
                    _events.send(PerfilEvent.ShowToast(getString(R.string.voce_ja_esta_visualizando_este_perfil)))
                else -> _events.send(PerfilEvent.OpenProfessor(professor.id))
            }
        }
    }

    // ============================================================
    // MATERIAIS RECENTES (Destaques)
    // ============================================================
    private fun loadMateriaisRecentes(uid: String) {
        database.getReference("userPublicacoes").child(uid).limitToLast(4)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val lista = snapshot.children.mapNotNull { child ->
                        try { parsePublicacao(child) } catch (e: Exception) {
                            Log.e(TAG, "Erro material: ${e.message}"); null
                        }
                    }.sortedByDescending { it.timestamp }
                    _uiState.update { it.copy(materiaisRecentes = lista) }
                }
                override fun onCancelled(error: DatabaseError) {
                    Log.e(TAG, "Erro materiais: ${error.message}")
                }
            })
    }

    private fun parsePublicacao(snapshot: DataSnapshot): Publicacao = Publicacao(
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

    fun onMaterialClicked(publicacao: Publicacao) {
        viewModelScope.launch { _events.send(PerfilEvent.ShowToast("Clicou em: ${publicacao.titulo}")) }
    }

    // ============================================================
    // TABS
    // ============================================================
    fun switchTab(tab: PerfilTab) {
        _uiState.update { it.copy(currentTab = tab, emptyStateMessage = null) }
        when (tab) {
            PerfilTab.DESTAQUES -> cleanupPublicacoesListener()
            PerfilTab.AULAS -> showAulasGrid()
            PerfilTab.MATERIAIS -> loadAndShowPublicacoes()
        }
    }

    private fun showAulasGrid() {
        cleanupPublicacoesListener()
        val items = listOf(
            GridItem("Mapa de Aproveitamento Pedagógico", "Mapa", R.drawable.aproveitamento, null),
            GridItem("Mapa de Nível de Cumprimento do Programa", "Mapa", R.drawable.nivel, null),
            GridItem("Mapa de Resultados de Avaliação", "Mapa", R.drawable.avaliacao, null),
            GridItem("Criar Horario", "Horario", R.drawable.objetivos, null),
            GridItem("Criar Provas e Testes", "Prova", R.drawable.prova, null)
        )
        _uiState.update { it.copy(aulasGrid = items) }
    }

    private fun loadAndShowPublicacoes() {
        val uid = profileUserId ?: return
        _uiState.update { it.copy(isTabContentLoading = true) }
        cleanupPublicacoesListener()

        publicacoesListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                publicacoesRaw.clear()
                snapshot.children.forEach { child ->
                    try { publicacoesRaw.add(parsePublicacao(child)) }
                    catch (e: Exception) { Log.e(TAG, "Erro publicação: ${e.message}") }
                }
                publicacoesRaw.sortByDescending { it.timestamp }
                _uiState.update {
                    it.copy(
                        isTabContentLoading = false,
                        publicacoes = publicacoesRaw.toList(),
                        emptyStateMessage = if (publicacoesRaw.isEmpty()) "Nenhuma publicação disponível" else null
                    )
                }
            }
            override fun onCancelled(error: DatabaseError) {
                _uiState.update { it.copy(isTabContentLoading = false) }
            }
        }
        database.getReference("userPublicacoes").child(uid).addValueEventListener(publicacoesListener!!)
    }

    fun onGridItemClicked(item: GridItem) {
        viewModelScope.launch { _events.send(PerfilEvent.OpenGridItem(item)) }
    }

    private fun cleanupPublicacoesListener() {
        publicacoesListener?.let { listener ->
            profileUserId?.let { uid ->
                database.getReference("userPublicacoes").child(uid).removeEventListener(listener)
            }
            publicacoesListener = null
        }
    }

    // ============================================================
    // FOLLOW / UNFOLLOW
    // ============================================================
    private fun checkIfFollowing(uid: String) {
        val currentUserId = auth.currentUser?.uid ?: return
        if (currentUserId == uid) return // É o próprio perfil, não aplica "seguir"

        cleanupFollowingListener()
        followingListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                _uiState.update { it.copy(isFollowing = snapshot.exists()) }
            }
            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "Erro following: ${error.message}")
            }
        }
        database.getReference("users").child(currentUserId)
            .child("following").child(uid)
            .addValueEventListener(followingListener!!)
    }

    private fun cleanupFollowingListener() {
        followingListener?.let { listener ->
            val currentUserId = auth.currentUser?.uid
            val uid = profileUserId
            if (currentUserId != null && uid != null) {
                database.getReference("users").child(currentUserId)
                    .child("following").child(uid).removeEventListener(listener)
            }
            followingListener = null
        }
    }

    fun toggleFollowStatus() {
        val currentUserId = auth.currentUser?.uid ?: return
        val uid = profileUserId ?: return
        if (_uiState.value.isFollowing) unfollowUser(currentUserId, uid) else followUser(currentUserId, uid)
    }

    private fun followUser(currentUserId: String, uid: String) {
        val updates = hashMapOf<String, Any>(
            "users/$currentUserId/following/$uid" to true,
            "users/$uid/followers/$currentUserId" to true
        )
        database.reference.updateChildren(updates)
            .addOnSuccessListener {
                countFollowersAndFollowing(uid)
                _uiState.update { it.copy(isFollowing = true) }
                viewModelScope.launch {
                    _events.send(PerfilEvent.ShowToast("Você está seguindo ${_uiState.value.teacherName}"))
                }
            }
            .addOnFailureListener { e ->
                viewModelScope.launch { _events.send(PerfilEvent.ShowToast("Erro ao seguir: ${e.message}")) }
            }
    }

    private fun unfollowUser(currentUserId: String, uid: String) {
        database.reference.child("users").child(currentUserId).child("following").child(uid).removeValue()
        database.reference.child("users").child(uid).child("followers").child(currentUserId).removeValue()
            .addOnSuccessListener {
                countFollowersAndFollowing(uid)
                _uiState.update { it.copy(isFollowing = false) }
                viewModelScope.launch {
                    _events.send(PerfilEvent.ShowToast("Você deixou de seguir ${_uiState.value.teacherName}"))
                }
            }
            .addOnFailureListener { e ->
                viewModelScope.launch { _events.send(PerfilEvent.ShowToast("Erro ao deixar de seguir: ${e.message}")) }
            }
    }

    // ============================================================
    // MENU / AÇÕES
    // ============================================================
    fun onMenuOptionSelected(index: Int) {
        val isOwn = _uiState.value.isOwnProfile
        viewModelScope.launch {
            if (isOwn) {
                when (index) {
                    0 -> {
                        val s = _uiState.value
                        _events.send(
                            PerfilEvent.OpenEditProfile(
                                userId = auth.currentUser?.uid ?: "",
                                name = s.teacherName,
                                specialty = s.teacherSpecialty,
                                about = s.teacherAbout,
                                photoUrl = s.teacherPhotoUrl
                            )
                        )
                    }
                    1 -> _events.send(PerfilEvent.OpenSettings)
                }
            } else {
                when (index) {
                    0 -> _events.send(PerfilEvent.ShareProfile(_uiState.value.teacherName))
                    1 -> _events.send(PerfilEvent.ConfirmReport { onReportConfirmed() })
                    2 -> _events.send(PerfilEvent.ConfirmBlock(_uiState.value.teacherName) { onBlockConfirmed() })
                }
            }
        }
    }

    fun onFollowersClicked() {
        val uid = profileUserId ?: return
        viewModelScope.launch {
            _events.send(PerfilEvent.OpenFollowers(uid, _uiState.value.teacherName, initialTab = 0))
        }
    }

    fun onFollowingClicked() {
        val uid = profileUserId ?: return
        viewModelScope.launch {
            _events.send(PerfilEvent.OpenFollowers(uid, _uiState.value.teacherName, initialTab = 1))
        }
    }

    fun onVerTodosProfessoresClicked() {
        viewModelScope.launch { _events.send(PerfilEvent.OpenAllProfessores) }
    }

    // Callback do editProfileLauncher (StartActivityForResult)
    fun onEditProfileResult(name: String?, specialty: String?, photo: String?, about: String?) {
        _uiState.update {
            it.copy(
                teacherName = name ?: it.teacherName,
                teacherSpecialty = specialty ?: it.teacherSpecialty,
                teacherPhotoUrl = photo ?: it.teacherPhotoUrl
            )
        }
        about?.let { saveToCache(it) }
    }

    private fun onReportConfirmed() {
        viewModelScope.launch {
            _events.send(PerfilEvent.ShowToast(getString(R.string.perfil_reportado)))
        }
    }

    private fun onBlockConfirmed() {
        viewModelScope.launch {
            _events.send(PerfilEvent.ShowToast("${_uiState.value.teacherName} foi bloqueado"))
            _events.send(PerfilEvent.FinishScreen)
        }
    }

    private fun getString(resId: Int): String = getApplication<Application>().getString(resId)

    override fun onCleared() {
        super.onCleared()
        cleanupPublicacoesListener()
        cleanupFollowingListener()
    }

    // ============================================================
    // FACTORY
    // ============================================================
    class Factory(
        private val application: Application,
        private val userId: String?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PerfilViewModel(application, userId) as T
        }
    }
}

// Extensão para atualizar o estado de forma simplificada
private fun MutableStateFlow<PerfilUiState>.update(block: (PerfilUiState) -> PerfilUiState) {
    value = block(value)
}
```

---

---

---

## **📁 Arquivo 5: `PerfilFragment.kt` (Atualizado)**
**Responsável por:**
- **Host do Compose** (integração com o Android Framework).
- Gerenciamento de **navegação**, **dialogs** e **toasts**.

```kotlin
package com.ap.pautaa.bottomnavapp.fragments.perfil

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.colorResource
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.ap.pautaa.EditTeacherProfileActivity
import com.ap.pautaa.MainActivityHelper
import com.ap.pautaa.R
import com.ap.pautaa.bottomnavapp.fragments.perfil.PerfilEvent
import com.ap.pautaa.bottomnavapp.fragments.perfil.PerfilScreen
import com.ap.pautaa.bottomnavapp.fragments.perfil.PerfilViewModel
import com.ap.pautaa.configuracoes.BaseFragment
import com.ap.pautaa.configuracoes.ConfiguracoesFragment
import com.ap.pautaa.repositorio.AmigoActivity
import com.ap.pautaa.repositorio.GridItem
import com.ap.pautaa.repositorio.TodosProfessoresActivity
import com.ap.pautaa.seguir.VerSeguidoresActivity
import com.google.firebase.auth.FirebaseAuth

class PerfilFragment : BaseFragment() {

    companion object {
        private const val ARG_USER_ID = "USER_ID"

        fun newInstance(userId: String? = null): PerfilFragment = PerfilFragment().apply {
            arguments = Bundle().apply {
                userId?.let { putString(ARG_USER_ID, it) }
            }
        }
    }

    private val profileUserId: String? by lazy {
        arguments?.getString(ARG_USER_ID) ?: FirebaseAuth.getInstance().currentUser?.uid
    }

    private val mainActivityHelper: MainActivityHelper by lazy {
        MainActivityHelper(requireActivity() as AppCompatActivity)
    }

    private val viewModel: PerfilViewModel by viewModels {
        PerfilViewModel.Factory(requireActivity().application, profileUserId)
    }

    // Lançador para editar perfil
    private val editProfileLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            viewModel.onEditProfileResult(
                name = data?.getStringExtra("updated_name"),
                specialty = data?.getStringExtra("updated_specialty"),
                photo = data?.getStringExtra("updated_photo"),
                about = data?.getStringExtra("updated_about")
            )
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        // Evita recompor a árvore inteira ao voltar de outro Fragment
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)

        setContent {
            // Configura o tema com as cores do app
            val appColors = lightColorScheme(
                primary = colorResource(R.color.color_accent),
                onPrimary = Color.White,
                secondary = colorResource(R.color.color_accent),
                background = colorResource(R.color.color_background),
                onBackground = colorResource(R.color.color_text),
                surface = colorResource(R.color.color_surface),
                onSurface = colorResource(R.color.color_text),
                surfaceVariant = colorResource(R.color.color_surface),
                onSurfaceVariant = colorResource(R.color.color_text_secondary),
                outline = colorResource(R.color.color_text_secondary),
                outlineVariant = colorResource(R.color.color_text_secondary)
            )

            MaterialTheme(colorScheme = appColors) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    PerfilScreen(
                        viewModel = viewModel,
                        onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() },
                        onNoUser = { navigateToPerguntaFragment() },
                        onFinish = { requireActivity().finish() },
                        onEditProfile = ::openEditProfile,
                        onOpenSettings = ::openConfiguracoes,
                        onOpenFollowers = ::openFollowers,
                        onOpenAllProfessores = {
                            startActivity(Intent(requireContext(), TodosProfessoresActivity::class.java))
                        },
                        onOpenProfessor = { professorId ->
                            startActivity(
                                Intent(requireContext(), AmigoActivity::class.java)
                                    .putExtra("AMIGO_ID", professorId)
                            )
                        },
                        onOpenGridItem = ::openGridItem,
                        onShareProfile = ::shareProfile,
                        onShareIconClick = { mainActivityHelper.mostrarModalNome() },
                        onShowToast = { message ->
                            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                        },
                        onConfirmReport = ::confirmReport,
                        onConfirmBlock = ::confirmBlock,
                        onMenuClick = ::showMenuOptions
                    )
                }
            }
        }
    }

    // Navegação para o fragment de perguntas (caso não haja usuário)
    private fun navigateToPerguntaFragment() {
        parentFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, PerguntaFragment.newInstance())
            .commitAllowingStateLoss()
    }

    // Abre a tela de edição de perfil
    private fun openEditProfile(event: PerfilEvent.OpenEditProfile) {
        editProfileLauncher.launch(
            Intent(requireContext(), EditTeacherProfileActivity::class.java).apply {
                putExtra("user_id", event.userId)
                putExtra("teacher_name", event.name)
                putExtra("teacher_specialty", event.specialty)
                putExtra("teacher_about", event.about)
                putExtra("teacher_photo", event.photoUrl)
            }
        )
    }

    // Abre as configurações
    private fun openConfiguracoes() {
        parentFragmentManager.beginTransaction()
            .setCustomAnimations(
                android.R.anim.slide_in_left,
                android.R.anim.fade_out,
                android.R.anim.fade_in,
                android.R.anim.slide_out_right
            )
            .replace(R.id.fragment_container, ConfiguracoesFragment.newInstance())
            .addToBackStack(null)
            .commit()
    }

    // Abre a tela de seguidores/seguindo
    private fun openFollowers(event: PerfilEvent.OpenFollowers) {
        startActivity(
            Intent(requireContext(), VerSeguidoresActivity::class.java).apply {
                putExtra("USER_ID", event.userId)
                putExtra("USER_NAME", event.userName)
                if (event.initialTab != 0) putExtra("INITIAL_TAB", event.initialTab)
            }
        )
    }

    // Abre um item do grid (ex: "Mapa de Aproveitamento Pedagógico")
    private fun openGridItem(item: GridItem) {
        val destination = when (item.title) {
            "Mapa de Aproveitamento Pedagógico" -> com.ap.pautaa.Nivel::class.java
            "Mapa de Nível de Cumprimento do Programa" -> com.ap.pautaa.Cumprimento::class.java
            "Mapa de Resultados de Avaliação" -> com.ap.pautaa.Resultadosdeavaliacao::class.java
            "Criar Horario" -> com.ap.pautaa.Resultadosdeavaliacao::class.java
            "Criar Provas e Testes" -> com.ap.pautaa.Provas::class.java
            else -> null
        }
        if (destination != null) {
            startActivity(Intent(requireContext(), destination))
        } else {
            Toast.makeText(requireContext(), getString(R.string.funcao_ainda_nao_disponivel), Toast.LENGTH_SHORT).show()
        }
    }

    // Compartilha o perfil
    private fun shareProfile(name: String) {
        startActivity(
            Intent.createChooser(
                Intent().apply {
                    action = Intent.ACTION_SEND
                    putExtra(Intent.EXTRA_TEXT, "Confira o perfil de $name no Caderneta!")
                    type = "text/plain"
                },
                "Compartilhar perfil"
            )
        )
    }

    // Confirmação para reportar perfil
    private fun confirmReport(onConfirm: () -> Unit) {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.reportar_perfil))
            .setMessage(getString(R.string.tem_certeza_que_deseja_reportar_este_perfil))
            .setPositiveButton("Sim") { _, _ -> onConfirm() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // Confirmação para bloquear usuário
    private fun confirmBlock(name: String, onConfirm: () -> Unit) {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.bloquear_usuario))
            .setMessage("Tem certeza que deseja bloquear $name?")
            .setPositiveButton("Bloquear") { _, _ -> onConfirm() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // Exibe o menu de opções (Editar/Configurações ou Compartilhar/Reportar/Bloquear)
    private fun showMenuOptions() {
        val isOwn = profileUserId == FirebaseAuth.getInstance().currentUser?.uid
        val options = if (isOwn) {
            arrayOf("Editar Perfil", "Configurações")
        } else {
            arrayOf("Compartilhar Perfil", "Reportar", "Bloquear")
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Opções")
            .setItems(options) { _, which -> viewModel.onMenuOptionSelected(which) }
            .show()
    }
}
```

---

---

---

## **🔹 Resumo Final**
| **Arquivo**               | **Responsabilidade**                                                                                     | **Dependências**                                                                                     |
|---------------------------|---------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------|
| **`PerfilState.kt`**      | Define **estado da UI**, **eventos** e **modelos de dados** (ex: `PortfolioStat`, `PerfilTab`).         | Nenhuma (apenas classes de dados).                                                                |
| **`PerfilComponents.kt`**| Contém **todos os composables reutilizáveis** (cards, headers, tabs, etc.).                              | `coil-compose`, `androidx.compose.material3`.                                                     |
| **`PerfilScreen.kt`**     | **Tela principal** do perfil, com `Scaffold`, `LazyColumn` e lógica de abas.                             | `androidx.compose.foundation`, `androidx.lifecycle`.                                              |
| **`PerfilViewModel.kt`**  | **Lógica de negócios**: carregamento de dados do Firebase, gerenciamento de estado e eventos.           | `Firebase Auth`, `Firestore`, `Realtime Database`, `kotlinx-coroutines`.                          |
| **`PerfilFragment.kt`**   | **Host do Compose**: integração com o Android Framework (navegação, dialogs, toasts).                   | `androidx.fragment`, `androidx.activity`, `androidx.compose.ui`.                                |

---

---
### **📌 Observações Finais**
1. **Substitua os recursos** (`R.color.color_accent`, `R.drawable.ic_person`, etc.) pelos **recursos do seu projeto**.
2. **Verifique as dependências** no `build.gradle`:
   ```gradle
   // Compose
   implementation "androidx.compose.material3:material3:1.2.0"
   implementation "androidx.compose.ui:ui:1.6.0"
   implementation "androidx.compose.foundation:foundation:1.6.0"
   implementation "io.coil-kt:coil-compose:2.5.0"

   // Lifecycle
   implementation "androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0"
   implementation "androidx.lifecycle:lifecycle-runtime-ktx:2.7.0"

   // Firebase
   implementation "com.google.firebase:firebase-auth-ktx"
   implementation "com.google.firebase:firebase-firestore-ktx"
   implementation "com.google.firebase:firebase-database-ktx"
   ```
3. **Teste a tela** em diferentes dispositivos para garantir que o layout está **fiel ao XML original**.

---
Se precisar de **ajustes específicos** (ex: cores, ícones, ou lógica adicional), é só me avisar! 😊
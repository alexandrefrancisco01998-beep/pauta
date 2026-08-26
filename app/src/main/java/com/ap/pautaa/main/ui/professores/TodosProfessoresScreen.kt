package com.ap.pautaa.main.ui.professores

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Presença de um professor na tela de "Todos os Professores".
 */
private data class ProfessorItem(
    val id: String = "",
    val name: String = "",
    val specialty: String = "",
    val photoUrl: String = "",
    val followersCount: Int = 0,
    var isFollowing: Boolean = false,
    var isOnline: Boolean = false,
    var lastActive: Long = 0L
)

private const val ATIVO_THRESHOLD_MS = 30 * 60 * 1000L // 30 minutos

/** Keys dos elementos partilhados com PerfilProfessorScreen — mesmo padrão de
 *  key nos dois lados (foto/nome) é o que faz o Compose animar a transição. */
private fun fotoKey(id: String) = "foto_professor_$id"
private fun nomeKey(id: String) = "nome_professor_$id"

/**
 * Ecrã "Todos os Professores" (rota TodosProfessores), aberto a partir do
 * botão "Encontrar Colegas" no cabeçalho do Perfil e do link "Ver todos"
 * da secção "Outros Professores".
 *
 * Mostra, no topo, um carrossel dos colegas ativos/online agora (ou
 * ativos nos últimos 30 minutos) e, abaixo, a lista completa de
 * professores da escola com busca e botão seguir/deixar de seguir.
 * Ao tocar num professor, a foto e o nome fazem uma transição de
 * elemento partilhado até o cabeçalho do perfil dele
 * (PerfilProfessorScreen), em vez de trocar de tela de forma abrupta.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun TodosProfessoresScreen(
    onVoltar: () -> Unit = {},
    onAbrirProfessor: (String) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null
) {
    val currentUserId = remember { FirebaseAuth.getInstance().currentUser?.uid }
    val firestore = remember { FirebaseFirestore.getInstance() }
    val database = remember { FirebaseDatabase.getInstance() }
    val scope = rememberCoroutineScope()

    var carregando by remember { mutableStateOf(true) }
    var professores by remember { mutableStateOf(listOf<ProfessorItem>()) }
    var query by remember { mutableStateOf("") }

    // Carrega todos os professores do Firestore + status de "seguindo"
    DisposableEffect(currentUserId) {
        var statusListener: ValueEventListener? = null
        val statusRef = database.getReference("status")

        val job: Job = scope.launch {
            if (currentUserId == null) {
                carregando = false
                return@launch
            }
            try {
                val documentos = firestore.collection("users").get().await()
                val following = database.getReference("users")
                    .child(currentUserId).child("following").get().await()
                val followingIds = following.children.mapNotNull { it.key }.toSet()

                val lista = documentos.mapNotNull { doc ->
                    val id = doc.id
                    if (id == currentUserId) return@mapNotNull null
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

                professores = lista
            } catch (e: Exception) {
                // mantém lista vazia em caso de erro
            } finally {
                carregando = false
            }

            // Observa presença online em tempo real para todos os professores carregados
            statusListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val novaLista = professores.map { professor ->
                        val userSnap = snapshot.child(professor.id)
                        val isOnline = userSnap.child("isOnline").getValue(Boolean::class.java) ?: false
                        val lastActive = userSnap.child("lastActive").getValue(Long::class.java) ?: 0L
                        professor.copy(isOnline = isOnline, lastActive = lastActive)
                    }
                    professores = novaLista
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            statusRef.addValueEventListener(statusListener!!)
        }

        onDispose {
            job.cancel()
            statusListener?.let { statusRef.removeEventListener(it) }
        }
    }

    val ativos = professores
        .filter { it.isOnline || (System.currentTimeMillis() - it.lastActive) < ATIVO_THRESHOLD_MS }
        .sortedWith(compareBy<ProfessorItem> { !it.isOnline }.thenBy { it.name.lowercase() })
        .take(10)

    val listaFiltrada = remember(query, professores) {
        if (query.isBlank()) {
            professores.filter { !it.isFollowing }
        } else {
            professores.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.specialty.contains(query, ignoreCase = true)
            }
        }
    }

    fun alternarFollow(professor: ProfessorItem) {
        val uid = currentUserId ?: return
        val novoEstado = !professor.isFollowing

        professores = professores.map {
            if (it.id == professor.id) it.copy(isFollowing = novoEstado) else it
        }

        scope.launch {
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
                professores = professores.map {
                    if (it.id == professor.id) it.copy(isFollowing = !novoEstado) else it
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        topBar = {
            Column {
                TopAppBar(
                    // Sem título de texto — fica só a seta de voltar aqui em
                    // cima; o input de busca abaixo é o elemento principal
                    // da barra.
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = onVoltar) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                )

                // Input de pesquisa Material 3 — OutlinedTextField com ícone de
                // busca e botão de limpar, no padrão M3 (não uma barra custom).
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Encontre seu colega") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        AnimatedVisibility(visible = query.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpar")
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent
                    )
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                carregando -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                professores.isEmpty() -> {
                    EstadoVazioProfessores()
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        if (query.isBlank() && ativos.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Colegas ativos agora",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp)
                                )
                                CarrosselAtivos(
                                    ativos = ativos,
                                    onProfessorClick = onAbrirProfessor,
                                    onFollowClick = ::alternarFollow,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedContentScope = animatedContentScope
                                )
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    text = "Todos os professores",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 16.dp, bottom = 4.dp)
                                )
                            }
                        }

                        if (listaFiltrada.isEmpty()) {
                            item { EstadoVazioBusca(query) }
                        } else {
                            items(listaFiltrada, key = { it.id }) { professor ->
                                LinhaProfessor(
                                    professor = professor,
                                    onClick = { onAbrirProfessor(professor.id) },
                                    onFollowClick = { alternarFollow(professor) },
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedContentScope = animatedContentScope
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun CarrosselAtivos(
    ativos: List<ProfessorItem>,
    onProfessorClick: (String) -> Unit,
    onFollowClick: (ProfessorItem) -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedContentScope: AnimatedContentScope?
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        items(ativos, key = { it.id }) { professor ->
            CardAtivo(
                professor = professor,
                onClick = { onProfessorClick(professor.id) },
                onFollowClick = { onFollowClick(professor) },
                sharedTransitionScope = sharedTransitionScope,
                animatedContentScope = animatedContentScope
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun CardAtivo(
    professor: ProfessorItem,
    onClick: () -> Unit,
    onFollowClick: () -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedContentScope: AnimatedContentScope?
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .width(120.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(12.dp)
        ) {
            Box {
                FotoCircular(
                    fotoUrl = professor.photoUrl,
                    tamanho = 56.dp,
                    sharedKey = fotoKey(professor.id),
                    sharedTransitionScope = sharedTransitionScope,
                    animatedContentScope = animatedContentScope
                )
                if (professor.isOnline) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(androidx.compose.ui.graphics.Color(0xFF4CAF50))
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            NomeComTransicao(
                nome = professor.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                sharedKey = nomeKey(professor.id),
                sharedTransitionScope = sharedTransitionScope,
                animatedContentScope = animatedContentScope
            )
            Text(
                text = if (professor.isOnline) "Online" else "Ativo recentemente",
                style = MaterialTheme.typography.labelSmall,
                color = if (professor.isOnline)
                    androidx.compose.ui.graphics.Color(0xFF4CAF50)
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )

            if (!professor.isFollowing) {
                Spacer(Modifier.height(6.dp))
                IconButton(
                    onClick = onFollowClick,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.Default.PersonAdd,
                        contentDescription = "Seguir",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun LinhaProfessor(
    professor: ProfessorItem,
    onClick: () -> Unit,
    onFollowClick: () -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedContentScope: AnimatedContentScope?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Box {
            FotoCircular(
                fotoUrl = professor.photoUrl,
                tamanho = 48.dp,
                sharedKey = fotoKey(professor.id),
                sharedTransitionScope = sharedTransitionScope,
                animatedContentScope = animatedContentScope
            )
            if (professor.isOnline) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(androidx.compose.ui.graphics.Color(0xFF4CAF50))
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            NomeComTransicao(
                nome = professor.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Start,
                sharedKey = nomeKey(professor.id),
                sharedTransitionScope = sharedTransitionScope,
                animatedContentScope = animatedContentScope
            )
            Text(
                text = professor.specialty,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        if (professor.isFollowing) {
            Text(
                text = "Seguindo",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.clickable(onClick = onFollowClick)
            ) {
                Text(
                    text = "Seguir",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * Foto circular do professor. Quando os escopos de shared transition são
 * fornecidos, marca a foto como elemento partilhado (sharedElement) com a
 * key indicada — o par com a mesma key em PerfilProfessorScreen faz o
 * Compose animar a foto "voando" de um sítio para o outro em vez de
 * simplesmente aparecer/desaparecer.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun FotoCircular(
    fotoUrl: String,
    tamanho: androidx.compose.ui.unit.Dp,
    sharedKey: String? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null
) {
    var modifier = Modifier
        .size(tamanho)
        .clip(CircleShape)

    if (sharedKey != null && sharedTransitionScope != null && animatedContentScope != null) {
        with(sharedTransitionScope) {
            modifier = modifier.sharedElement(
                sharedTransitionScope.rememberSharedContentState(key = sharedKey),
                animatedVisibilityScope = animatedContentScope
            )
        }
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (fotoUrl.isNotEmpty()) {
            AsyncImage(
                model = fotoUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Default.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(tamanho / 2)
            )
        }
    }
}

/**
 * Nome do professor com o mesmo tratamento de sharedElement — usa
 * sharedBounds (em vez de sharedElement) porque o estilo de texto muda
 * de tamanho entre a lista e o cabeçalho do perfil; sharedBounds anima a
 * caixa delimitadora de forma suave mesmo quando o conteúdo interno muda
 * de escala, evitando qualquer salto ou "piscada".
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun NomeComTransicao(
    nome: String,
    style: androidx.compose.ui.text.TextStyle,
    fontWeight: FontWeight,
    textAlign: TextAlign,
    sharedKey: String,
    sharedTransitionScope: SharedTransitionScope?,
    animatedContentScope: AnimatedContentScope?
) {
    var modifier: Modifier = Modifier

    if (sharedTransitionScope != null && animatedContentScope != null) {
        with(sharedTransitionScope) {
            modifier = modifier.sharedBounds(
                sharedTransitionScope.rememberSharedContentState(key = sharedKey),
                animatedVisibilityScope = animatedContentScope
            )
        }
    }

    Text(
        text = nome,
        style = style,
        fontWeight = fontWeight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        modifier = modifier
    )
}

@Composable
private fun EstadoVazioProfessores() {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Groups,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = "Nenhum professor encontrado",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

@Composable
private fun EstadoVazioBusca(query: String) {
    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            text = if (query.isBlank()) "Você já segue todos os professores disponíveis."
            else "Nenhum resultado para \"$query\".",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

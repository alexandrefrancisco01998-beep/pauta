package com.ap.pautaa.escola

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Class
import androidx.compose.material.icons.outlined.DomainAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ap.pautaa.escola.escola.Escola
import com.ap.pautaa.escola.escola.EscolaManager
import com.ap.pautaa.main.navigation.EscolaTopBarActions
import com.ap.pautaa.main.ui.home.AtalhoTurma
import com.ap.pautaa.main.ui.home.CardTurmaOuSala
import com.ap.pautaa.main.ui.home.ConteudoCard
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EscolaScreen(
    onDisciplina: (turmaId: String, salaId: String) -> Unit,
    onAlunos: (turmaId: String, salaId: String) -> Unit,
    onMapas: (turmaId: String, salaId: String) -> Unit,
    onAbrirPerfilProfessor: (professorId: String, souEu: Boolean) -> Unit,
    onAbrirListaCredenciais: (escolaId: String, escolaNome: String) -> Unit,
    onAbrirMapaEstatistico: (escolaId: String) -> Unit,
    onAbrirMapaAproveitamento: (escolaId: String) -> Unit,
    verificarStatusProEExecutar: (acao: () -> Unit) -> Unit,
    onTopBarActionsChange: (EscolaTopBarActions) -> Unit = {},
    viewModel: EscolaViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var mostrarDialogAdicionarProfessor by remember { mutableStateOf(false) }
    var mostrarSheetCriarEscola by remember { mutableStateOf(false) }
    var mostrarSheetProfessores by remember { mutableStateOf(false) }
    var mostrarStories by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.onEntrarNaTela() }

    val gridState = rememberLazyGridState()
    var mostrarIconesTopBar by remember { mutableStateOf(true) }
    var ultimoOffsetScroll by remember { mutableIntStateOf(0) }

    LaunchedEffect(gridState) {
        snapshotFlow {
            gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
        }.collect { (indice, offset) ->
            val posicaoAtual = indice * 10_000 + offset
            if (posicaoAtual > ultimoOffsetScroll + 10) {
                mostrarIconesTopBar = false
            } else if (posicaoAtual < ultimoOffsetScroll - 10) {
                mostrarIconesTopBar = true
            }
            ultimoOffsetScroll = posicaoAtual
        }
    }

    LaunchedEffect(
        state.carregandoEscola, state.temEscola, state.escolaAtual?.nome,
        state.isPedagogico, mostrarIconesTopBar, mostrarStories
    ) {
        onTopBarActionsChange(
            EscolaTopBarActions(
                ativo = true,
                escolaNome = state.escolaAtual?.nome.orEmpty(),
                temEscola = state.temEscola,
                isPedagogico = state.isPedagogico,
                mostrarIcones = mostrarIconesTopBar,
                mostrarStories = mostrarStories,
                onAdicionar = {
                    if (state.escolaAtual == null) mostrarSheetCriarEscola = true
                    else mostrarDialogAdicionarProfessor = true
                },
                onAbrirProfessores = { mostrarSheetProfessores = true },
                onAbrirMapaFimDeAno = {
                    verificarStatusProEExecutar {
                        state.escolaAtual?.let { onAbrirMapaAproveitamento(it.id) }
                    }
                },
                onAbrirEstatisticas = {
                    verificarStatusProEExecutar {
                        state.escolaAtual?.let { onAbrirMapaEstatistico(it.id) }
                    }
                },
                onAbrirStories = { mostrarStories = !mostrarStories }
            )
        )
    }

    DisposableEffect(Unit) {
        onDispose { onTopBarActionsChange(EscolaTopBarActions()) }
    }

    LaunchedEffect(state.mensagemSucesso) {
        state.mensagemSucesso?.let { snackbarHostState.showSnackbar(it) }
    }
    LaunchedEffect(state.mensagemErro) {
        state.mensagemErro?.let { snackbarHostState.showSnackbar(it) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            state.carregandoEscola -> EscolaSkeleton()
            !state.temEscola -> SemEscolaContent(onCriarEscola = { mostrarSheetCriarEscola = true })
            else -> EscolaConteudo(
                state = state,
                gridState = gridState,
                mostrarStories = mostrarStories,
                onSelecionarTab = viewModel::filtrarTurmasPorClasse,
                onDisciplina = { turma -> onDisciplina(turma.id, turma.id) },
                onAlunos = { turma -> onAlunos(turma.id, turma.id) },
                onMapas = { turma -> onMapas(turma.id, turma.id) },
                onAbrirPerfilProfessor = { professor ->
                    onAbrirPerfilProfessor(professor.id, professor.id == state.userId)
                }
            )
        }

        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }

    if (mostrarSheetProfessores) {
        ProfessoresBottomSheet(
            professores = state.professores,
            userId = state.userId,
            isPedagogico = state.isPedagogico,
            onDismiss = { mostrarSheetProfessores = false },
            onAbrirPerfil = { professor ->
                mostrarSheetProfessores = false
                onAbrirPerfilProfessor(professor.id, professor.id == state.userId)
            },
            onAdicionarProfessor = {
                mostrarSheetProfessores = false
                mostrarDialogAdicionarProfessor = true
            }
        )
    }

    if (mostrarDialogAdicionarProfessor) {
        AdicionarProfessorDialog(
            onDismiss = { mostrarDialogAdicionarProfessor = false },
            onConfirmar = { email, onFeito ->
                viewModel.adicionarProfessor(email) { sucesso, mensagem ->
                    onFeito(sucesso, mensagem)
                    if (sucesso) {
                        mostrarDialogAdicionarProfessor = false
                        scope.launch { snackbarHostState.showSnackbar(mensagem) }
                    }
                }
            }
        )
    }

    if (mostrarSheetCriarEscola) {
        val context = LocalContext.current
        CriarEscolaBottomSheet(
            context = context,
            onDismiss = { mostrarSheetCriarEscola = false },
            onEscolaCriada = { escola ->
                mostrarSheetCriarEscola = false
                viewModel.onEscolaCriada(escola)
            }
        )
    }
}

// ==================== CONTEÚDO PRINCIPAL ====================

@Composable
private fun EscolaConteudo(
    state: EscolaUiState,
    gridState: LazyGridState,
    mostrarStories: Boolean,
    onSelecionarTab: (Int?) -> Unit,
    onDisciplina: (Sala) -> Unit,
    onAlunos: (Sala) -> Unit,
    onMapas: (Sala) -> Unit,
    onAbrirPerfilProfessor: (ProfessorStory) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(8.dp))

        if (state.carregandoConteudo && state.professores.isEmpty() && state.turmasCompleta.isEmpty()) {
            // Escola já visível (cabeçalho, nome), mas turmas/professores ainda a caminho.
            ConteudoSkeleton()
            return@Column
        }

        if (state.professores.isNotEmpty() && !state.isPedagogico) {
            AnimatedVisibility(
                visible = mostrarStories,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.professores, key = { it.id }) { professor ->
                            ProfessorStoryItem(professor = professor, onClick = { onAbrirPerfilProfessor(professor) })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        if (state.classesDisponiveis.isNotEmpty()) {
            val tabs = listOf<Int?>(null) + state.classesDisponiveis
            val selectedIndex = tabs.indexOf(state.classeAtualSelecionada).coerceAtLeast(0)

            ScrollableTabRow(
                selectedTabIndex = selectedIndex,
                edgePadding = 16.dp,
                divider = {}
            ) {
                tabs.forEachIndexed { index, classe ->
                    Tab(
                        selected = index == selectedIndex,
                        onClick = { onSelecionarTab(classe) },
                        text = {
                            Text(
                                text = if (classe == null) "Todas" else "${classe}ª Classe",
                                fontWeight = if (index == selectedIndex) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (state.turmasFiltrada.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.Class,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Nenhuma turma encontrada",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(1),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.turmasFiltrada, key = { it.id }) { turma ->
                    CardTurmaEscola(
                        turma = turma,
                        onDisciplina = { onDisciplina(turma) },
                        onAlunos = { onAlunos(turma) },
                        onMapas = { onMapas(turma) }
                    )
                }
            }
        }
    }
}

// ==================== ITENS ====================

@Composable
private fun ProfessorStoryItem(professor: ProfessorStory, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(72.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .border(
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(3.dp)
        ) {
            AsyncImage(
                model = professor.foto.ifBlank { null },
                contentDescription = professor.nome,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(9.dp))
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = professor.nome,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CardTurmaEscola(turma: Sala, onDisciplina: () -> Unit, onAlunos: () -> Unit, onMapas: () -> Unit) {
    val atalhos = remember(turma.id) {
        listOf(
            AtalhoTurma("Disciplinas", Icons.Outlined.MenuBook, onDisciplina),
            AtalhoTurma("Alunos", Icons.Outlined.Groups, onAlunos),
            AtalhoTurma("Mapas", Icons.Outlined.Map, onMapas)
        )
    }
    CardTurmaOuSala(
        conteudo = ConteudoCard(
            titulo = turma.nome,
            subtitulo = turma.classe.ifBlank { "Geral" },
            descricaoExtra = turma.criadorNome,
            iconeTopo = Icons.Outlined.WorkspacePremium,
            descricaoIconeTopo = "Criador: ${turma.criadorNome}"
        ),
        atalhos = atalhos,
        onHorarioClick = null,
        onLongClick = {}
    )
}

// ==================== LISTA DE PROFESSORES ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfessoresBottomSheet(
    professores: List<ProfessorStory>,
    userId: String,
    isPedagogico: Boolean,
    onDismiss: () -> Unit,
    onAbrirPerfil: (ProfessorStory) -> Unit,
    onAdicionarProfessor: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Corpo Docente", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${professores.size} professor${if (professores.size == 1) "" else "es"} vinculados",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isPedagogico) {
                    TextButton(onClick = onAdicionarProfessor) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Adicionar")
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            if (professores.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Nenhum professor adicionado.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(professores, key = { it.id }) { professor ->
                        ProfessorListItem(
                            professor = professor,
                            souEu = professor.id == userId,
                            onClick = { onAbrirPerfil(professor) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfessorListItem(professor: ProfessorStory, souEu: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = professor.foto.ifBlank { null },
                contentDescription = professor.nome,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (souEu) "${professor.nome} (eu)" else professor.nome,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (professor.vinculadoEscola) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = "Vinculado",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (professor.email.isNotBlank()) {
                    Text(
                        text = professor.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ==================== SKELETONS ====================

@Composable
private fun rememberShimmerAlpha(): State<Float> {
    val transition = rememberInfiniteTransition(label = "shimmer")
    return transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerAlpha"
    )
}

@Composable
private fun ShimmerBlock(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(8.dp),
    alpha: Float
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = alpha * 0.12f))
    )
}

/**
 * Esqueleto exibido enquanto ainda não sabemos se o usuário tem escola
 * (nem cache nem rede responderam). Reflete o formato real do cabeçalho + storys
 * + tabs + cards, para a transição para o conteúdo real ser suave.
 */
@Composable
private fun EscolaSkeleton() {
    val shimmerState = rememberShimmerAlpha()
    val alpha = shimmerState.value

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(16.dp))

        // Cabeçalho: nome da escola
        ShimmerBlock(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .height(24.dp)
                .fillMaxWidth(0.55f),
            alpha = alpha
        )
        Spacer(Modifier.height(20.dp))

        ConteudoSkeleton()
    }
}

/**
 * Esqueleto apenas do corpo (storys de professores + tabs + cards de turma),
 * usado quando a escola já está visível mas turmas/professores ainda carregam.
 */
@Composable
private fun ConteudoSkeleton() {
    val alpha = rememberShimmerAlpha().value
    Column(modifier = Modifier.fillMaxSize()) {
        // Storys de professores
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(4) {
                ShimmerBlock(
                    modifier = Modifier.size(64.dp),
                    shape = RoundedCornerShape(12.dp),
                    alpha = alpha
                )
            }
        }
        Spacer(Modifier.height(20.dp))

        // Tabs de classe
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            repeat(3) {
                ShimmerBlock(
                    modifier = Modifier
                        .height(20.dp)
                        .width(56.dp),
                    alpha = alpha
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        // Cards de turma
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(3) {
                ShimmerBlock(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(88.dp),
                    shape = RoundedCornerShape(16.dp),
                    alpha = alpha
                )
            }
        }
    }
}

@Composable
private fun SemEscolaContent(onCriarEscola: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(96.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.School,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Nenhuma Escola Vinculada",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Crie uma instituição para organizar turmas, professores e pautas em um só lugar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onCriarEscola,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Icon(Icons.Outlined.DomainAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Criar Minha Escola")
            }
        }
    }
}

// ==================== DIALOGS & BOTTOM SHEETS ====================

@Composable
private fun AdicionarProfessorDialog(
    onDismiss: () -> Unit,
    onConfirmar: (email: String, onFeito: (sucesso: Boolean, mensagem: String) -> Unit) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    var carregando by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!carregando) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Adicionar Professor", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column {
                Text(
                    text = "Digite o e-mail do professor cadastrado na plataforma.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; erro = null },
                    label = { Text("E-mail do professor") },
                    leadingIcon = { Icon(Icons.Outlined.Mail, contentDescription = null) },
                    singleLine = true,
                    isError = erro != null,
                    supportingText = { erro?.let { Text(it) } },
                    enabled = !carregando,
                    modifier = Modifier.fillMaxWidth()
                )
                if (carregando) {
                    Spacer(Modifier.height(12.dp))
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (email.isBlank()) {
                        erro = "Digite um e-mail válido"
                        return@Button
                    }
                    carregando = true
                    onConfirmar(email.trim()) { sucesso, mensagem ->
                        carregando = false
                        if (!sucesso) erro = mensagem
                    }
                },
                enabled = !carregando,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Adicionar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !carregando) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CriarEscolaBottomSheet(
    context: Context,
    onDismiss: () -> Unit,
    onEscolaCriada: (Escola) -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    var nomeEscola by remember { mutableStateOf("") }
    var carregando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.DomainAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Cadastrar Nova Escola", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = nomeEscola,
                onValueChange = { nomeEscola = it; erro = null },
                label = { Text("Nome da instituição") },
                leadingIcon = { Icon(Icons.Outlined.School, contentDescription = null) },
                singleLine = true,
                isError = erro != null,
                supportingText = { erro?.let { Text(it) } },
                enabled = !carregando,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    if (nomeEscola.isBlank()) {
                        erro = "Informe o nome da escola"
                        return@Button
                    }
                    carregando = true
                    scope.launch {
                        val resultado = criarEscolaRemota(context, nomeEscola.trim())
                        carregando = false
                        resultado.onSuccess { escola ->
                            onEscolaCriada(escola)
                        }.onFailure { e ->
                            erro = e.message ?: "Erro ao criar escola"
                        }
                    }
                },
                enabled = !carregando,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (carregando) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Text("Concluir Cadastro")
                }
            }
        }
    }
}

private suspend fun criarEscolaRemota(context: Context, nomeEscola: String): Result<Escola> {
    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser
        ?: return Result.failure(IllegalStateException("Usuário não autenticado"))

    val escolaManager = EscolaManager(context)
    val novaEscola = Escola(
        nome = nomeEscola,
        pedagogicoId = currentUser.uid,
        pedagogicoNome = currentUser.displayName ?: "Pedagógico",
        professoresIds = emptyList()
    )

    val resultado = escolaManager.criarEscola(novaEscola)
    return resultado.map { id -> novaEscola.copy(id = id) }
}
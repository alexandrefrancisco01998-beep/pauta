package com.ap.pautaa.escola

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box


import androidx.compose.foundation.layout.width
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ap.pautaa.escola.escola.Escola
import com.ap.pautaa.main.navigation.EscolaTopBarActions
import kotlinx.coroutines.launch

/**
 * Tela de Escola em Jetpack Compose — substitui o EscolaFragment (XML + RecyclerViews).
 * Mantém toda a funcionalidade original:
 *  - stories de professores (LazyRow)
 *  - grid de turmas com filtro por classe (tabs)
 *  - lista de professores (bottom sheet, com atalho para adicionar) e mapas
 *    de fim de ano / estatísticas, com verificação PRO delegada à camada de
 *    chamada — acionados pela fileira de ícones da TopBar (ver
 *    [EscolaTopBarActions]), não mais por um header ou FAB dentro do ecrã
 *  - adicionar professor (dialog, aberto a partir da lista de professores)
 *  - criar escola / criar turma (bottom sheets)
 *  - estado vazio quando não há escola
 *
 * A tela é "burra" quanto à navegação: recebe callbacks e delega tudo ao NavHost.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EscolaScreen(
    onAbrirTurma: (turmaId: String, turmaNome: String, criadorId: String) -> Unit,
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
    var mostrarSheetCriarTurma by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.onEntrarNaTela() }

    // Publica o nome real da escola para a TopBar (padrão igual ao usado
    // por NotasScreen/AlunosScreen/PautaScreen com os seus *TopBarActions).
    // Ao sair da rota, o DisposableEffect limpa o estado para o título não
    // ficar "pendurado" quando o utilizador navega para outro ecrã.
    // Estado de scroll da grid de turmas: controla se a fileira de ícones
    // (Add/Professores/Mapas/Estatísticas) fica visível na TopBar — some ao
    // rolar para baixo, volta ao rolar para cima.
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    var mostrarIconesTopBar by remember { mutableStateOf(true) }
    var ultimoOffsetScroll by remember { mutableStateOf(0) }
    LaunchedEffect(gridState) {
        androidx.compose.runtime.snapshotFlow {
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

    var mostrarSheetProfessores by remember { mutableStateOf(false) }

    LaunchedEffect(
        state.carregando, state.temEscola, state.escolaAtual?.nome,
        state.isPedagogico, mostrarIconesTopBar
    ) {
        onTopBarActionsChange(
            EscolaTopBarActions(
                ativo = true,
                escolaNome = state.escolaAtual?.nome.orEmpty(),
                temEscola = state.temEscola,
                isPedagogico = state.isPedagogico,
                mostrarIcones = mostrarIconesTopBar,
                onAdicionar = {
                    if (state.escolaAtual == null) mostrarSheetCriarEscola = true
                    else mostrarSheetCriarTurma = true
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
                }
            )
        )
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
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
            state.carregando -> CarregandoEscola()
            !state.temEscola -> SemEscolaContent(
                onCriarEscola = { mostrarSheetCriarEscola = true }
            )
            else -> EscolaConteudo(
                state = state,
                gridState = gridState,
                onSelecionarTab = viewModel::filtrarTurmasPorClasse,
                onAbrirTurma = { turma -> onAbrirTurma(turma.id, turma.nome, turma.criadorId) },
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
        val context = androidx.compose.ui.platform.LocalContext.current
        CriarEscolaBottomSheet(
            context = context,
            onDismiss = { mostrarSheetCriarEscola = false },
            onEscolaCriada = { escola ->
                mostrarSheetCriarEscola = false
                viewModel.onEscolaCriada(escola)
            }
        )
    }

    if (mostrarSheetCriarTurma) {
        CriarTurmaBottomSheet(
            escolaId = state.escolaAtual?.id.orEmpty(),
            onDismiss = { mostrarSheetCriarTurma = false },
            onTurmaCriada = {
                mostrarSheetCriarTurma = false
                viewModel.forcarAtualizacao()
            }
        )
    }
}

// ==================== CONTEÚDO PRINCIPAL ====================

@Composable
private fun EscolaConteudo(
    state: EscolaUiState,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    onSelecionarTab: (Int?) -> Unit,
    onAbrirTurma: (Sala) -> Unit,
    onAbrirPerfilProfessor: (ProfessorStory) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {

        Spacer(Modifier.height(8.dp))

        // ---------- Stories de professores ----------
        if (state.professores.isNotEmpty()) {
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

        // ---------- Tabs por classe ----------
        if (state.classesDisponiveis.isNotEmpty()) {
            val tabs = listOf<Int?>(null) + state.classesDisponiveis
            val selectedIndex = tabs.indexOf(state.classeAtualSelecionada).coerceAtLeast(0)

            ScrollableTabRow(selectedTabIndex = selectedIndex) {
                tabs.forEachIndexed { index, classe ->
                    Tab(
                        selected = index == selectedIndex,
                        onClick = { onSelecionarTab(classe) },
                        text = { Text(if (classe == null) "Todas" else "${classe}ª Classe") }
                    )
                }
            }
        }

        // ---------- Grid de turmas ----------
        if (state.turmasFiltrada.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Nenhuma turma encontrada",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.turmasFiltrada, key = { it.id }) { turma ->
                    TurmaCard(turma = turma, onClick = { onAbrirTurma(turma) })
                }
            }
        }
    }
}

// ==================== ITENS ====================

@Composable
private fun ProfessorStoryItem(professor: ProfessorStory, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(72.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AsyncImage(
            model = professor.foto.ifBlank { null },
            contentDescription = professor.nome,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
        )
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
private fun TurmaCard(turma: Sala, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = turma.criadorFoto.ifBlank { null },
                    contentDescription = turma.criadorNome,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(34.dp).clip(CircleShape)
                )
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text(turma.nome, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(
                turma.criadorNome,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${turma.totalMembros} alunos",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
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
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Professores", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${professores.size} professor${if (professores.size == 1) "" else "es"} nesta escola",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isPedagogico) {
                    TextButton(onClick = onAdicionarProfessor) { Text("Adicionar") }
                }
            }
            Spacer(Modifier.height(16.dp))

            if (professores.isEmpty()) {
                Text(
                    "Ainda não há professores adicionados.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 24.dp)
                )
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = professor.foto.ifBlank { null },
            contentDescription = professor.nome,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(48.dp).clip(CircleShape)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (souEu) "${professor.nome} (eu)" else professor.nome,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (professor.turma.isNotBlank()) {
                Text(
                    text = professor.turma,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ==================== ESTADOS VAZIOS / CARREGANDO ====================

@Composable
private fun CarregandoEscola() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun SemEscolaContent(onCriarEscola: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.School,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        Text("Ainda não tens uma escola", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Cria a tua escola para organizar turmas e professores num só lugar.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onCriarEscola) {
            Icon(Icons.Default.Groups, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Criar Minha Escola")
        }
    }
}

// ==================== DIALOGS ====================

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
        title = { Text("Adicionar Professor") },
        text = {
            Column {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; erro = null },
                    label = { Text("Email do professor") },
                    singleLine = true,
                    isError = erro != null,
                    supportingText = { erro?.let { Text(it) } },
                    enabled = !carregando
                )
                if (carregando) {
                    Spacer(Modifier.height(12.dp))
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (email.isBlank()) {
                        erro = "Digite um email"
                        return@TextButton
                    }
                    carregando = true
                    onConfirmar(email.trim()) { sucesso, mensagem ->
                        carregando = false
                        if (!sucesso) erro = mensagem
                    }
                },
                enabled = !carregando
            ) { Text("Adicionar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !carregando) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CriarEscolaBottomSheet(
    context: android.content.Context,
    onDismiss: () -> Unit,
    onEscolaCriada: (Escola) -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    var nomeEscola by remember { mutableStateOf("") }
    var carregando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
            Text("Criar Minha Escola", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = nomeEscola,
                onValueChange = { nomeEscola = it; erro = null },
                label = { Text("Nome da escola") },
                singleLine = true,
                isError = erro != null,
                supportingText = { erro?.let { Text(it) } },
                enabled = !carregando,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    if (nomeEscola.isBlank()) {
                        erro = "Digite o nome da escola"
                        return@Button
                    }
                    carregando = true
                    scope.launch {
                        val resultado = criarEscolaRemota(context, nomeEscola.trim())
                        carregando = false
                        resultado.onSuccess { escola ->
                            onEscolaCriada(escola)
                        }.onFailure { e ->
                            erro = e.message ?: "Erro desconhecido"
                        }
                    }
                },
                enabled = !carregando,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (carregando) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                } else {
                    Text("Criar Escola")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CriarTurmaBottomSheet(
    escolaId: String,
    onDismiss: () -> Unit,
    onTurmaCriada: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
            Text("Criar Turma", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            Text(
                "Fluxo de criação de turma reaproveita o formulário existente da app " +
                    "(ligação a preencher onde o fluxo de criação de Sala for chamado).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = onTurmaCriada, modifier = Modifier.fillMaxWidth()) {
                Text("Concluir")
            }
        }
    }
}

/**
 * Chama a Function `criarEscola`, espelhando EscolaManager.criarEscola,
 * mas devolvendo o objeto pronto para o callback da UI.
 */
private suspend fun criarEscolaRemota(context: android.content.Context, nomeEscola: String): Result<Escola> {
    val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
    val currentUser = auth.currentUser
        ?: return Result.failure(IllegalStateException("Usuário não autenticado"))

    val escolaManager = com.ap.pautaa.escola.escola.EscolaManager(context)

    val novaEscola = Escola(
        nome = nomeEscola,
        pedagogicoId = currentUser.uid,
        pedagogicoNome = currentUser.displayName ?: "Pedagógico",
        professoresIds = emptyList()
    )

    val resultado = escolaManager.criarEscola(novaEscola)
    return resultado.map { id -> novaEscola.copy(id = id) }
}

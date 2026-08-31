package com.ap.pautaa.main.ui.perfil

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ap.pautaa.perfil.repositorio.PerfilProfessorData
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PerfilScreen(
    userId: String? = null,
    onAbrirSeguidores: (aba: Int) -> Unit = {},
    onAbrirTodosProfessores: () -> Unit = {},
    onAbrirProfessor: (String) -> Unit = {},
    onAbrirMapa: (String) -> Unit = {},
    onAbrirMaterial: (Publicacao) -> Unit = {},
    onLoginStateChange: (precisaLogin: Boolean, modoCadastro: Boolean) -> Unit = { _, _ -> },
    onNomeChange: (String) -> Unit = {},
    onFotoUrlChange: (String) -> Unit = {},
    onScrollChange: (Boolean) -> Unit = {},
    onAbrirConfiguracoes: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null
) {
    val context = LocalContext.current
    val viewModel: PerfilViewModel = viewModel(
        factory = PerfilViewModel.factory(context.applicationContext as android.app.Application)
    )
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val perfilInteracaoViewModel: PerfilInteracaoViewModel = viewModel()

    val perfilUserId = userId ?: FirebaseAuth.getInstance().currentUser?.uid.orEmpty()

    var cardInteracaoSelecionado by remember { mutableStateOf<CardInteracao?>(null) }
    var perfilProfessorData by remember { mutableStateOf(PerfilProfessorData()) }
    var fotoAmpliadaVisivel by remember { mutableStateOf(false) }

    LaunchedEffect(userId) { viewModel.iniciar(userId) }

    LaunchedEffect(uiState.precisaLogin) {
        onLoginStateChange(uiState.precisaLogin, false)
    }

    LaunchedEffect(uiState.mensagem) {
        uiState.mensagem?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumirMensagem()
        }
    }

    if (uiState.precisaLogin) {
        LoginScreen(
            onAutenticado = { viewModel.aoLogar() },
            onModoCadastroChange = { modoCadastro ->
                onLoginStateChange(true, modoCadastro)
            }
        )
        return
    }

    val scrollState = rememberScrollState()

    LaunchedEffect(uiState.nome) { onNomeChange(uiState.nome.trim()) }
    LaunchedEffect(uiState.fotoUrl) { onFotoUrlChange(uiState.fotoUrl) }

    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.value > 24 }
            .distinctUntilChanged()
            .collect { onScrollChange(it) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                // Seção 1 — Cabeçalho
                PerfilCabecalho(
                    uiState = uiState,
                    perfilUserId = perfilUserId,
                    onSeguirClick = { viewModel.alternarSeguir() },
                    onSeguidoresClick = { onAbrirSeguidores(0) },
                    onSeguindoClick = { onAbrirSeguidores(1) },
                    onEncontrarColegas = onAbrirTodosProfessores,
                    onFotoClick = { fotoAmpliadaVisivel = true },
                    sharedTransitionScope = sharedTransitionScope,
                    animatedContentScope = animatedContentScope
                )

                Spacer(Modifier.height(PerfilSpacing.secao))

                // Seção 2 — Vitrine Profissional (Cards Interativos)
                InteracaoCard(
                    userId = perfilUserId,
                    onAbrirCard = { card, data ->
                        perfilProfessorData = data
                        cardInteracaoSelecionado = card
                    }
                )

                Spacer(Modifier.height(PerfilSpacing.secao))

                // Seção 3 — Tabs + Conteúdo Fluído
                PerfilTabs(
                    abaSelecionada = uiState.abaSelecionada,
                    onAbaSelecionada = { viewModel.selecionarAba(it) }
                )

                Spacer(Modifier.height(PerfilSpacing.padrao))

                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    when (uiState.abaSelecionada) {
                        PerfilTab.DESTAQUES -> ConteudoDestaques(
                            uiState = uiState,
                            onAbrirTodosProfessores = onAbrirTodosProfessores,
                            onAbrirProfessor = onAbrirProfessor,
                            onAbrirMaterial = onAbrirMaterial
                        )
                        PerfilTab.AULAS -> ConteudoAulas(onAbrirMapa = onAbrirMapa)
                        PerfilTab.MATERIAIS -> ConteudoMateriais(
                            carregando = uiState.carregando,
                            publicacoes = uiState.publicacoes,
                            onAbrirMaterial = onAbrirMaterial
                        )
                    }
                }

                Spacer(Modifier.height(32.dp))
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
        )

        if (fotoAmpliadaVisivel) {
            FotoPerfilAmpliadaDialog(
                fotoUrl = uiState.fotoUrl,
                onDismiss = { fotoAmpliadaVisivel = false }
            )
        }

        when (cardInteracaoSelecionado) {
            CardInteracao.ULTIMA_AVALIACAO -> UltimaAvaliacaoBottomSheet(
                userId = perfilUserId,
                ehDono = uiState.donoDoPerfil,
                onDismiss = { cardInteracaoSelecionado = null }
            )
            CardInteracao.CERTIFICADOS -> CertificadosBottomSheet(
                userId = perfilUserId,
                ehDono = uiState.donoDoPerfil,
                onDismiss = { cardInteracaoSelecionado = null }
            )
            CardInteracao.ZIP -> MinhaZipBottomSheet(
                userId = perfilUserId,
                ehDono = uiState.donoDoPerfil,
                onDismiss = { cardInteracaoSelecionado = null }
            )
            CardInteracao.ESCALAO -> EscalaoBottomSheet(
                userId = perfilUserId,
                escalaoAtual = perfilProfessorData.escalaoAtual,
                ehDono = uiState.donoDoPerfil,
                onDismiss = { cardInteracaoSelecionado = null }
            )
            CardInteracao.ANOS_SERVICO -> AnosServicoBottomSheet(
                anosAtuais = perfilProfessorData.anoInicioServico.toIntOrNull() ?: 0,
                onGuardar = { novosAnos ->
                    perfilInteracaoViewModel.salvarAnoInicioServico(
                        userId = perfilUserId,
                        ano = novosAnos.toString(),
                        privado = perfilProfessorData.anoInicioServicoPrivado
                    ) {}
                    cardInteracaoSelecionado = null
                },
                fechar = { cardInteracaoSelecionado = null }
            )
            CardInteracao.ESPECIALIDADE -> EspecialidadeBottomSheet(
                userId = perfilUserId,
                especialidadeAtual = perfilProfessorData.especialidade,
                ehDono = uiState.donoDoPerfil,
                onDismiss = { cardInteracaoSelecionado = null }
            )
            null -> Unit
        }
    }
}

// ─────────────────────────────────────────────────────────
//  CABEÇALHO
// ─────────────────────────────────────────────────────────

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun PerfilCabecalho(
    uiState: PerfilUiState,
    perfilUserId: String,
    onSeguirClick: () -> Unit,
    onSeguidoresClick: () -> Unit,
    onSeguindoClick: () -> Unit,
    onEncontrarColegas: () -> Unit,
    onFotoClick: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null
) {
    val fotoSharedKey = "foto_professor_$perfilUserId"
    val nomeSharedKey = "nome_professor_$perfilUserId"

    var fotoModifier: Modifier = Modifier
    var nomeModifier: Modifier = Modifier
    if (sharedTransitionScope != null && animatedContentScope != null) {
        with(sharedTransitionScope) {
            fotoModifier = fotoModifier.sharedElement(
                sharedTransitionScope.rememberSharedContentState(key = fotoSharedKey),
                animatedVisibilityScope = animatedContentScope
            )
            nomeModifier = nomeModifier.sharedBounds(
                sharedTransitionScope.rememberSharedContentState(key = nomeSharedKey),
                animatedVisibilityScope = animatedContentScope
            )
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                FotoPerfil(
                    fotoUrl = uiState.fotoUrl,
                    tamanho = 84.dp,
                    borda = uiState.isPro,
                    modifier = fotoModifier.let {
                        if (uiState.fotoUrl.isNotEmpty()) it.clickable(onClick = onFotoClick) else it
                    }
                )
                if (uiState.isPro) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = "Pro",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(2.dp)
                    )
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = nomeModifier) {
                    Text(
                        text = uiState.nomeFormatado,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState.isPro) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "Verificado",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = uiState.especialidade.ifBlank { "Especialidade não definida" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(PerfilSpacing.padrao))

        Row {
            ContadorTexto(valor = uiState.seguidores, label = "Seguidores", onClick = onSeguidoresClick)
            Spacer(Modifier.width(24.dp))
            ContadorTexto(valor = uiState.seguindo, label = "Seguindo", onClick = onSeguindoClick)
        }

        if (uiState.sobre.isNotBlank()) {
            Spacer(Modifier.height(PerfilSpacing.entreItens))
            Text(
                text = uiState.sobre,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(PerfilSpacing.padrao))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (uiState.donoDoPerfil) {
                Button(
                    onClick = onEncontrarColegas,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Encontrar Colegas")
                }
            } else if (uiState.aSeguir) {
                OutlinedButton(
                    onClick = onSeguirClick,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Seguindo")
                }
            } else {
                Button(
                    onClick = onSeguirClick,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large
                ) {
                    Text("Seguir")
                }
            }

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(onClick = { }) {
                    Icon(Icons.Default.Share, contentDescription = "Compartilhar perfil")
                }
            }
        }
    }
    }
}

@Composable
private fun ContadorTexto(valor: Int, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = formatarContador(valor), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(4.dp))
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatarContador(count: Int): String = when {
    count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000.0)
    count >= 1_000 -> String.format("%.1fK", count / 1_000.0)
    else -> "$count"
}

// ─────────────────────────────────────────────────────────
//  TABS E CONTEÚDO (Sem LazyVerticalGrid hardcoded)
// ─────────────────────────────────────────────────────────

@Composable
private fun PerfilTabs(abaSelecionada: PerfilTab, onAbaSelecionada: (PerfilTab) -> Unit) {
    val abas = listOf(
        PerfilTab.DESTAQUES to "Destaques",
        PerfilTab.AULAS to "Aulas",
        PerfilTab.MATERIAIS to "Materiais"
    )
    val indiceSelecionado = abas.indexOfFirst { it.first == abaSelecionada }.coerceAtLeast(0)

    TabRow(selectedTabIndex = indiceSelecionado) {
        abas.forEach { (tab, label) ->
            Tab(
                selected = tab == abaSelecionada,
                onClick = { onAbaSelecionada(tab) },
                text = { Text(label, fontWeight = if (tab == abaSelecionada) FontWeight.Bold else FontWeight.Normal) }
            )
        }
    }
}

@Composable
private fun ConteudoDestaques(
    uiState: PerfilUiState,
    onAbrirTodosProfessores: () -> Unit,
    onAbrirProfessor: (String) -> Unit,
    onAbrirMaterial: (Publicacao) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = PerfilSpacing.padrao)) {
        Text("Meus Materiais", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(PerfilSpacing.entreItens))

        if (uiState.materiaisRecentes.isEmpty()) {
            EstadoVazio(texto = "Nenhum material publicado ainda")
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(uiState.materiaisRecentes, key = { it.id }) { publicacao ->
                    CardMaterial(publicacao = publicacao, onClick = { onAbrirMaterial(publicacao) })
                }
            }
        }

        Spacer(Modifier.height(PerfilSpacing.secao))

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Outros Professores", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = onAbrirTodosProfessores)
            ) {
                Text(
                    "Ver todos",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(PerfilSpacing.entreItens))

        if (uiState.professores.isEmpty()) {
            EstadoVazio(texto = "Nenhum professor encontrado", icon = Icons.Default.Person)
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                items(uiState.professores, key = { it.id }) { professor ->
                    CardProfessor(
                        professor = professor,
                        onClick = { onAbrirProfessor(professor.id) }
                    )
                }
            }
        }
    }
}

private data class ItemAula(
    val titulo: String,
    val icon: ImageVector,
    val id: String,
    val cor: Color
)

private val itensAulas = listOf(
    ItemAula("Mapa de Aproveitamento Pedagógico", Icons.Default.Assignment, "aproveitamento", Color(0xFF2E9BF7)),
    ItemAula("Mapa de Nível de Cumprimento do Programa", Icons.Default.Bolt, "cumprimento", Color(0xFFE0A82E)),
    ItemAula("Mapa de Resultados de Avaliação", Icons.Default.Star, "avaliacao", Color(0xFFD64550)),
    ItemAula("Criar Horário", Icons.Default.Schedule, "horario", Color(0xFF8E5AC9)),
    ItemAula("Criar Provas e Testes", Icons.Default.Quiz, "provas", Color(0xFF3EAD6E))
)

/**
 * ABA AULAS (Refatorada): Usa arranjos manuais de Rows que fluem 
 * dinamicamente no scroll pai sem travar nem limitar a altura.
 */
@Composable
private fun ConteudoAulas(onAbrirMapa: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Ferramentas",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Default.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                itensAulas.chunked(2).forEach { parDeItens ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        parDeItens.forEach { (titulo, icon, id, cor) ->
                            FerramentaItem(
                                modifier = Modifier.weight(1f),
                                icon = icon,
                                iconTint = cor,
                                titulo = titulo,
                                onClick = { onAbrirMapa(id) }
                            )
                        }
                        if (parDeItens.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FerramentaItem(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    iconTint: Color,
    titulo: String,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            titulo,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * ABA MATERIAIS (Refatorada): Layout fluido adaptativo de 2 colunas.
 */
@Composable
private fun ConteudoMateriais(
    carregando: Boolean,
    publicacoes: List<Publicacao>,
    onAbrirMaterial: (Publicacao) -> Unit
) {
    if (carregando) {
        MateriaisSkeleton()
        return
    }

    if (publicacoes.isEmpty()) {
        EstadoVazio(texto = "Nenhuma publicação disponível", modifier = Modifier.padding(top = 16.dp))
        return
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Materiais Publicados",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                publicacoes.chunked(2).forEach { parDeMateriais ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        parDeMateriais.forEach { publicacao ->
                            Box(modifier = Modifier.weight(1f)) {
                                CardMaterialCompleto(publicacao = publicacao, onClick = { onAbrirMaterial(publicacao) })
                            }
                        }
                        if (parDeMateriais.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** Alpha animado em loop — mesmo princípio de shimmer usado em
 *  SeguidoresScreen/TodosProfessoresScreen no lugar do spinner central. */
@Composable
private fun rememberShimmerAlpha(): Float {
    val transicao = rememberInfiniteTransition(label = "shimmer")
    val alpha by transicao.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerAlpha"
    )
    return alpha
}

@Composable
private fun MateriaisSkeleton() {
    val alpha = rememberShimmerAlpha()
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                repeat(2) {
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha))
                        )
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .fillMaxWidth(0.7f)
                                .height(12.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha))
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────
//  CARDS E UTILS
// ─────────────────────────────────────────────────────────

@Composable
private fun CardMaterial(publicacao: Publicacao, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(168.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            if (!publicacao.imageUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = publicacao.imageUrl,
                    contentDescription = publicacao.titulo,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            publicacao.titulo,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            publicacao.materia.ifBlank { "Documento" },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CardProfessor(professor: Professor, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(84.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FotoProfessorPilula(fotoUrl = professor.photoUrl, largura = 76.dp, altura = 56.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            professor.name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            professor.specialty.ifBlank { "Sem especialidade" },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CardMaterialCompleto(publicacao: Publicacao, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (!publicacao.imageUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = publicacao.imageUrl,
                        contentDescription = publicacao.titulo,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    publicacao.titulo,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (publicacao.materia.isNotEmpty()) "${publicacao.materia} — ${formatarTempoAtras(publicacao.timestamp)}"
                    else formatarTempoAtras(publicacao.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!publicacao.documentUrl.isNullOrEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = onClick,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Baixar PDF", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

private fun formatarTempoAtras(timestamp: Long): String {
    if (timestamp == 0L) return "Recente"
    val diff = System.currentTimeMillis() - timestamp
    val minutos = diff / 60000
    val horas = minutos / 60
    val dias = horas / 24
    val semanas = dias / 7
    val meses = dias / 30
    return when {
        meses > 0 -> "${meses}m atrás"
        semanas > 0 -> "${semanas}sem atrás"
        dias > 0 -> "${dias}d atrás"
        horas > 0 -> "${horas}h atrás"
        minutos > 0 -> "${minutos}min atrás"
        else -> "Agora"
    }
}

@Composable
private fun FotoPerfil(
    fotoUrl: String,
    tamanho: Dp,
    borda: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(tamanho)
            .clip(CircleShape)
            .then(
                if (borda) Modifier.border(2.dp, MaterialTheme.colorScheme.tertiary, CircleShape)
                else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            )
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (fotoUrl.isNotEmpty()) {
            AsyncImage(
                model = fotoUrl,
                contentDescription = "Foto de perfil",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Default.Person,
                contentDescription = "Foto de perfil",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(tamanho / 2)
            )
        }
    }
}

@Composable
private fun FotoPerfilAmpliadaDialog(
    fotoUrl: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            if (fotoUrl.isNotEmpty()) {
                AsyncImage(
                    model = fotoUrl,
                    contentDescription = "Foto de perfil ampliada",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Icon(
                    Icons.Default.Person,
                    contentDescription = "Foto de perfil",
                    tint = Color.White,
                    modifier = Modifier.size(120.dp)
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Fechar",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun FotoProfessorPilula(fotoUrl: String, largura: Dp, altura: Dp) {
    Box(
        modifier = Modifier
            .width(largura)
            .height(altura)
            .clip(RoundedCornerShape(percent = 50))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (fotoUrl.isNotEmpty()) {
            AsyncImage(
                model = fotoUrl,
                contentDescription = "Foto de perfil",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Default.Person,
                contentDescription = "Foto de perfil",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(altura / 2)
            )
        }
    }
}

private object PerfilSpacing {
    val iconeInterno = 4.dp
    val entreItens = 8.dp
    val padrao = 16.dp
    val secao = 24.dp
}

val CoresTemaPerfil = listOf(
    Color(0xFF4497F7), // Paleta padrão do app
    Color(0xFF8F4A50),
    Color(0xFF2E6B4F),
    Color(0xFF2E5A8B),
    Color(0xFFB8860B),
    Color(0xFF6B2E8B)
)

@Composable
fun PerfilPill(
    fotoUrl: String,
    nome: String,
    visivel: Boolean,
    corSelecionada: Color,
    onCorSelecionada: (Color) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visivel,
        enter = fadeIn(animationSpec = tween(220)) +
            slideInVertically(
                animationSpec = tween(220),
                initialOffsetY = { -it / 2 }
            ) +
            expandHorizontally(animationSpec = tween(220)),
        exit = fadeOut(animationSpec = tween(150)) +
            shrinkHorizontally(animationSpec = tween(150)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(percent = 50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.height(40.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(
                    start = PerfilSpacing.iconeInterno,
                    end = PerfilSpacing.entreItens,
                    top = PerfilSpacing.iconeInterno,
                    bottom = PerfilSpacing.iconeInterno
                )
            ) {
                FotoPerfil(fotoUrl = fotoUrl, tamanho = 32.dp)

                Spacer(Modifier.width(PerfilSpacing.entreItens))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CoresTemaPerfil.forEach { cor ->
                        val selecionada = cor == corSelecionada
                        val escala by animateFloatAsState(
                            targetValue = if (selecionada) 1f else 0.72f,
                            animationSpec = tween(180),
                            label = "escalaCorTema"
                        )
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .clickable { onCorSelecionada(cor) },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp * escala)
                                    .clip(CircleShape)
                                    .background(cor)
                                    .then(
                                        if (selecionada) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EstadoVazio(
    texto: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.AutoMirrored.Filled.MenuBook,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().height(80.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

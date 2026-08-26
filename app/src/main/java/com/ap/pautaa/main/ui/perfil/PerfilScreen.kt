package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.ap.pautaa.perfil.repositorio.PerfilProfessorData
// CardInteracao, InteracaoCard, FullScreenBottomSheet e os *BottomSheet
// (UltimaAvaliacao, Certificados, MinhaZip, Escalao, AnosServico,
// Especialidade) vivem agora no mesmo pacote deste ficheiro
// (main/ui/perfil) — não precisam de import.

/**
 * Ecrã de Perfil em Compose puro (rota do NavHost novo, main/navigation/App.kt).
 *
 * Layout inspirado nas referências enviadas pelo Miguel (header que colapsa
 * ao rolar mostrando foto+nome na topbar, card de métricas "Interação",
 * tabs com indicador, grids de conteúdo) — mas com os dados reais do
 * Pautaa: perfil do professor no Firestore, seguidores/seguindo no Realtime
 * Database, mapas pedagógicos, publicações e outros professores.
 *
 * Depende de coil-compose (AsyncImage) para carregar fotoUrl/imageUrl.
 * Se o módulo ainda não tiver a dependência, adicionar:
 *   implementation("io.coil-kt:coil-compose:2.6.0")
 */
@Composable
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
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
    // Escopos de shared element transition — só vêm preenchidos quando este
    // ecrã é aberto a partir de um card na lista de Todos os Professores ou
    // no carrossel de ativos (rota PerfilProfessor). No próprio perfil
    // (rota Perfil) ficam nulos e o cabeçalho é desenhado normalmente, sem
    // nenhuma transição — a foto e o nome só "voam" quando há, do outro
    // lado da navegação, um elemento com a mesma key para animar até ele.
    sharedTransitionScope: androidx.compose.animation.SharedTransitionScope? = null,
    animatedContentScope: androidx.compose.animation.AnimatedContentScope? = null
) {
    val context = LocalContext.current
    val viewModel: PerfilViewModel = viewModel(
        factory = PerfilViewModel.factory(context.applicationContext as android.app.Application)
    )
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // Id do perfil sendo visto: o passado por parâmetro (perfil de outro
    // professor) ou, na ausência dele, o do utilizador autenticado (o
    // próprio perfil) — necessário para o InteracaoCard/vitrine e seus
    // bottom sheets, que trabalham diretamente com o userId.
    val perfilUserId = userId ?: FirebaseAuth.getInstance().currentUser?.uid.orEmpty()

    // Controla qual bottom sheet da vitrine profissional está aberto
    // (Última Avaliação, Certificados, Zip, Escalão, Anos de Serviço,
    // Especialidade) e guarda os dados atuais devolvidos pelo InteracaoCard
    // para pré-preencher esses sheets.
    var cardInteracaoSelecionado by remember { mutableStateOf<CardInteracao?>(null) }
    var perfilProfessorData by remember { mutableStateOf(PerfilProfessorData()) }

    // Controla o visualizador de foto em tela cheia, aberto ao tocar na
    // foto do cabeçalho (a mesma foto pequena que "voa" desde a lista de
    // Todos os Professores via shared element, quando aplicável).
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

    // Sem utilizador autenticado: mostra só o login, sem Header nenhum.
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

    LaunchedEffect(uiState.nome) {
        onNomeChange(uiState.nome.trim())
    }

    LaunchedEffect(uiState.fotoUrl) {
        onFotoUrlChange(uiState.fotoUrl)
    }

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
                // Seção 1 — Cabeçalho: foto, nome, contadores, ação principal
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

                // Seção 2 — Vitrine profissional: última avaliação, certificados,
                // zip, escalão, anos de serviço e especialidade — cada card abre
                // o respetivo bottom sheet com o histórico completo.
                InteracaoCard(
                    userId = perfilUserId,
                    onAbrirCard = { card, data ->
                        perfilProfessorData = data
                        cardInteracaoSelecionado = card
                    }
                )

                Spacer(Modifier.height(PerfilSpacing.secao))

                // Seção 3 — Tabs + conteúdo da aba selecionada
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

        // Bottom sheets da vitrine — um por card do InteracaoCard.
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
                userId = perfilUserId,
                anoInicioAtual = perfilProfessorData.anoInicioServico,
                ehDono = uiState.donoDoPerfil,
                onDismiss = { cardInteracaoSelecionado = null }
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
//  CABEÇALHO — foto grande, nome, especialidade, seguidores/seguindo
// ─────────────────────────────────────────────────────────

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
private fun PerfilCabecalho(
    uiState: PerfilUiState,
    perfilUserId: String,
    onSeguirClick: () -> Unit,
    onSeguidoresClick: () -> Unit,
    onSeguindoClick: () -> Unit,
    onEncontrarColegas: () -> Unit,
    onFotoClick: () -> Unit = {},
    sharedTransitionScope: androidx.compose.animation.SharedTransitionScope? = null,
    animatedContentScope: androidx.compose.animation.AnimatedContentScope? = null
) {
    // Mesmo formato de key usado em TodosProfessoresScreen (fotoKey/nomeKey)
    // — precisa bater exatamente dos dois lados da navegação para o
    // Compose reconhecer o par e animar a transição entre eles.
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

    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                FotoPerfil(
                    fotoUrl = uiState.fotoUrl,
                    tamanho = 84.dp,
                    borda = uiState.isPro,
                    // Ver a foto de perfil em tela cheia — só ativa quando há
                    // foto de facto; sem foto, não há o que ampliar.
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
            } else {
                Button(
                    onClick = onSeguirClick,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large,
                    colors = if (uiState.aSeguir) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    }
                ) {
                    Text(if (uiState.aSeguir) "Seguindo" else "Seguir")
                }
            }

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(onClick = { }) {
                    Icon(Icons.Default.Share, contentDescription = "Compartilhar perfil")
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
//  TABS — Destaques / Aulas / Materiais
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

// ─────────────────────────────────────────────────────────
//  ABA DESTAQUES — materiais recentes + outros professores
// ─────────────────────────────────────────────────────────

@Composable
private fun ConteudoDestaques(
    uiState: PerfilUiState,
    onAbrirTodosProfessores: () -> Unit,
    onAbrirProfessor: (String) -> Unit,
    onAbrirMaterial: (Publicacao) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = PerfilSpacing.padrao)) {
        // Grupo — Meus Materiais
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

        // Grupo — Outros Professores (separado do grupo anterior com respiro de secao)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Outros Professores", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                "Ver todos",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onAbrirTodosProfessores)
            )
        }
        Spacer(Modifier.height(PerfilSpacing.entreItens))

        if (uiState.professores.isEmpty()) {
            EstadoVazio(texto = "Nenhum professor encontrado")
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

@Composable
private fun CardMaterial(publicacao: Publicacao, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(168.dp)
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

// ─────────────────────────────────────────────────────────
//  ABA AULAS — grid de mapas pedagógicos e ferramentas
// ─────────────────────────────────────────────────────────

private val itensAulas = listOf(
    Triple("Mapa de Aproveitamento Pedagógico", Icons.Default.Assignment, "aproveitamento"),
    Triple("Mapa de Nível de Cumprimento do Programa", Icons.Default.Bolt, "cumprimento"),
    Triple("Mapa de Resultados de Avaliação", Icons.Default.Star, "avaliacao"),
    Triple("Criar Horário", Icons.Default.Schedule, "horario"),
    Triple("Criar Provas e Testes", Icons.Default.Quiz, "provas")
)

@Composable
private fun ConteudoAulas(onAbrirMapa: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxWidth().height(420.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp)
    ) {
        items(itensAulas) { (titulo, icon, id) ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onAbrirMapa(id) },
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(14.dp).height(110.dp)) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.weight(1f))
                    Text(
                        titulo,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────
//  ABA MATERIAIS — publicações do professor (com download)
// ─────────────────────────────────────────────────────────

@Composable
private fun ConteudoMateriais(
    carregando: Boolean,
    publicacoes: List<Publicacao>,
    onAbrirMaterial: (Publicacao) -> Unit
) {
    if (carregando) {
        Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (publicacoes.isEmpty()) {
        EstadoVazio(texto = "Nenhuma publicação disponível", modifier = Modifier.padding(top = 24.dp))
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxWidth().height(560.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp)
    ) {
        items(publicacoes, key = { it.id }) { publicacao ->
            CardMaterialCompleto(publicacao = publicacao, onClick = { onAbrirMaterial(publicacao) })
        }
    }
}

@Composable
private fun CardMaterialCompleto(publicacao: Publicacao, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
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
                    Button(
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

// ─────────────────────────────────────────────────────────
//  COMPONENTES REUTILIZÁVEIS
// ─────────────────────────────────────────────────────────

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
                else Modifier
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

/**
 * Visualizador de foto de perfil em tela cheia — aberto ao tocar na foto
 * do cabeçalho. Diálogo simples (Dialog + Box preto), sem depender de
 * nenhum bottom sheet existente: fecha ao tocar em qualquer parte da tela
 * ou no botão de fechar.
 */
@Composable
private fun FotoPerfilAmpliadaDialog(
    fotoUrl: String,
    onDismiss: () -> Unit
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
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

/**
 * Foto do professor em formato pílula/cápsula — largura maior que altura,
 * cantos totalmente arredondados (RoundedCornerShape percent 50), o mesmo
 * formato do indicador selecionado da Bottom Navigation. Usada só nos
 * cards de "Outros Professores"; o resto da app continua com FotoPerfil
 * circular (cabeçalho do perfil, pílula da TopAppBar).
 */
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

// ─────────────────────────────────────────────────────────
//  PÍLULA DE PERFIL — aparece na TopAppBar quando o cabeçalho
//  rola para fora de vista. Formato cápsula (não circular),
//  com a foto do usuário à esquerda e um seletor de 5 cores de
//  tema à direita, revelado com animação. Espaçamentos seguem
//  a grade 4dp/8dp do Material Design (ver PerfilSpacing).
// ─────────────────────────────────────────────────────────

/** Constantes de espaçamento — grade oficial Material Design (4dp base, 8dp componentes). */
private object PerfilSpacing {
    val iconeInterno = 4.dp        // grade fina: ícones dentro de toolbars
    val entreItens = 8.dp          // grade padrão entre elementos relacionados
    val padrao = 16.dp             // margem de conteúdo / borda de tela
    val secao = 24.dp              // respiro entre blocos maiores
    val alvoToqueMinimo = 48.dp    // alvo de toque mínimo recomendado
}

/** As 5 cores de tema que o usuário pode escolher, tocando na pílula. */
val CoresTemaPerfil = listOf(
    Color(0xFF8B2E2E), // vermelho terracota (Capulana)
    Color(0xFF2E6B4F), // verde
    Color(0xFF2E5A8B), // azul
    Color(0xFFB8860B), // dourado/mostarda
    Color(0xFF6B2E8B)  // roxo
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
    androidx.compose.animation.AnimatedVisibility(
        visible = visivel,
        enter = androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(220)) +
            androidx.compose.animation.slideInVertically(
                animationSpec = androidx.compose.animation.core.tween(220),
                initialOffsetY = { -it / 2 }
            ) +
            androidx.compose.animation.expandHorizontally(animationSpec = androidx.compose.animation.core.tween(220)),
        exit = androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(150)) +
            androidx.compose.animation.shrinkHorizontally(animationSpec = androidx.compose.animation.core.tween(150)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(percent = 50), // formato pílula/cápsula — nunca círculo
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                        val escala by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (selecionada) 1f else 0.72f,
                            animationSpec = androidx.compose.animation.core.tween(180),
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
private fun EstadoVazio(texto: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().height(80.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

package com.ap.pautaa.main.ui.perfil
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.PerfilProfessorData
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.distinctUntilChanged

private val GradienteBordaPro = Brush.linearGradient(
    colors = listOf(Color(0xFF7C3AED), Color(0xFFDB2777), Color(0xFFF59E0B))
)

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
                    onSeguirClick = { viewModel.alternarSeguir(context) },
                    onSeguidoresClick = { onAbrirSeguidores(0) },
                    onSeguindoClick = { onAbrirSeguidores(1) },
                    onEncontrarColegas = onAbrirTodosProfessores,
                    onFotoClick = { fotoAmpliadaVisivel = true },
                    sharedTransitionScope = sharedTransitionScope,
                    animatedContentScope = animatedContentScope
                )

                Spacer(Modifier.height(PerfilSpacing.secao))

                // Seção 2 — Painel do professor
                PerfilPainel(
                    userId = perfilUserId,
                    isDono = uiState.donoDoPerfil,
                    onAbrirCard = { card, data ->
                        perfilProfessorData = data
                        cardInteracaoSelecionado = card
                    }
                )

                Spacer(Modifier.height(PerfilSpacing.secao))

                Spacer(Modifier.height(32.dp))
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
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
                        privado = false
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
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                FotoPerfil(
                    fotoUrl = uiState.fotoUrl,
                    tamanho = 84.dp,
                    ehPro = uiState.isPro,
                    modifier = fotoModifier.let {
                        if (uiState.fotoUrl.isNotEmpty()) it.clickable(onClick = onFotoClick) else it
                    }
                )
                if (uiState.isPro) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .clip(RoundedCornerShape(4.dp))
                            .background(GradienteBordaPro)
                    ) {
                        Text(
                            text = "PRO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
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
                            contentDescription = stringResource(R.string.perfil_verificado),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                // Escola do Professor (Apenas a Escola, abreviada)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val escolaOriginal = uiState.escola.ifBlank { "Escola Primária de Ramique" }
                    val escolaAbreviada = abreviarNomeEscola(escolaOriginal)
                    LogoInstituicaoImage(escolaOriginal, tamanho = 20.dp)
                    Text(
                        text = escolaAbreviada,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(PerfilSpacing.padrao))

        Row {
            ContadorTexto(valor = uiState.seguidores, label = stringResource(R.string.perfil_seguidores), onClick = onSeguidoresClick)
            Spacer(Modifier.width(24.dp))
            ContadorTexto(valor = uiState.seguindo, label = stringResource(R.string.perfil_seguindo), onClick = onSeguindoClick)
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

        val shapeBotao = RoundedCornerShape(5.dp)
        val paddingBotao = PaddingValues(vertical = 10.dp)

        when {
            uiState.donoDoPerfil -> {
                OutlinedButton(
                    onClick = onEncontrarColegas,
                    modifier = Modifier.fillMaxWidth(),
                    shape = shapeBotao,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = paddingBotao,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.perfil_btn_encontrar_colegas),
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }
            }
            uiState.aSeguir -> {
                OutlinedButton(
                    onClick = onSeguirClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = shapeBotao,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = paddingBotao,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.perfil_btn_seguindo),
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }
            }
            else -> {
                Button(
                    onClick = onSeguirClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = shapeBotao,
                    contentPadding = paddingBotao,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.perfil_btn_seguir),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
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
        Text(
            text = formatarContador(valor),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatarContador(count: Int): String = when {
    count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000.0)
    count >= 1_000 -> String.format("%.1fK", count / 1_000.0)
    else -> "$count"
}

@Composable
private fun PerfilTabs(abaSelecionada: PerfilTab, onAbaSelecionada: (PerfilTab) -> Unit) {
    val abas = listOf(
        PerfilTab.DESTAQUES to stringResource(R.string.perfil_tab_destaques),
        PerfilTab.AULAS to stringResource(R.string.perfil_tab_aulas),
        PerfilTab.MATERIAIS to stringResource(R.string.perfil_tab_materiais)
    )
    val indiceSelecionado = abas.indexOfFirst { it.first == abaSelecionada }.coerceAtLeast(0)

    TabRow(selectedTabIndex = indiceSelecionado) {
        abas.forEach { (tab, label) ->
            Tab(
                selected = tab == abaSelecionada,
                onClick = { onAbaSelecionada(tab) },
                text = {
                    Text(
                        text = label,
                        fontWeight = if (tab == abaSelecionada) FontWeight.Bold else FontWeight.Normal
                    )
                }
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
        Text(stringResource(R.string.perfil_meus_materiais), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(PerfilSpacing.entreItens))

        if (uiState.materiaisRecentes.isEmpty()) {
            EstadoVazio(texto = stringResource(R.string.perfil_nenhum_material))
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(uiState.materiaisRecentes, key = { it.id }) { publicacao ->
                    CardMaterial(publicacao = publicacao, onClick = { onAbrirMaterial(publicacao) })
                }
            }
        }

        Spacer(Modifier.height(PerfilSpacing.secao))

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.perfil_outros_professores),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = onAbrirTodosProfessores)
            ) {
                Text(
                    text = stringResource(R.string.perfil_ver_todos),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(PerfilSpacing.entreItens))

        if (uiState.professores.isEmpty()) {
            EstadoVazio(texto = stringResource(R.string.perfil_nenhum_professor), icon = Icons.Default.Person)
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
private fun ConteudoAulas(onAbrirMapa: (String) -> Unit) {
    val itensAulas = listOf(
        Triple(stringResource(R.string.aula_mapa_aproveitamento), Icons.Default.Assignment, "aproveitamento"),
        Triple(stringResource(R.string.aula_mapa_cumprimento), Icons.Default.Bolt, "cumprimento"),
        Triple(stringResource(R.string.aula_mapa_resultados), Icons.Default.Star, "avaliacao"),
        Triple(stringResource(R.string.aula_criar_horario), Icons.Default.Schedule, "horario"),
        Triple(stringResource(R.string.aula_criar_provas), Icons.Default.Quiz, "provas")
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itensAulas.chunked(2).forEach { parDeItens ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                parDeItens.forEach { (titulo, icon, id) ->
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.large)
                            .clickable { onAbrirMapa(id) },
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp).height(110.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = titulo,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (parDeItens.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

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
        EstadoVazio(texto = stringResource(R.string.perfil_nenhuma_publicacao), modifier = Modifier.padding(top = 16.dp))
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = publicacao.titulo,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = publicacao.materia.ifBlank { stringResource(R.string.perfil_documento_padrao) },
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
            text = professor.name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = professor.specialty.ifBlank { stringResource(R.string.perfil_sem_especialidade) },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CardMaterialCompleto(publicacao: Publicacao, onClick: () -> Unit) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = null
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
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = publicacao.titulo,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val tempoAtrasStr = formatarTempoAtras(context, publicacao.timestamp)
                Text(
                    text = if (publicacao.materia.isNotEmpty()) "${publicacao.materia} — $tempoAtrasStr"
                    else tempoAtrasStr,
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
                        Text(stringResource(R.string.perfil_baixar_pdf), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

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

@Composable
private fun FotoPerfil(
    fotoUrl: String,
    tamanho: Dp,
    ehPro: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(tamanho * 0.22f)

    Box(
        modifier = modifier
            .size(tamanho)
            .clip(shape)
            .then(
                if (ehPro) Modifier.border(2.dp, GradienteBordaPro, shape)
                else Modifier.border(2.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            )
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (fotoUrl.isNotEmpty()) {
            AsyncImage(
                model = fotoUrl,
                contentDescription = stringResource(R.string.perfil_foto_descricao),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = stringResource(R.string.perfil_foto_descricao),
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
                    contentDescription = stringResource(R.string.perfil_foto_ampliada),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = stringResource(R.string.perfil_foto_descricao),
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
                    contentDescription = stringResource(R.string.perfil_fechar),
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
                contentDescription = stringResource(R.string.perfil_foto_descricao),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = stringResource(R.string.perfil_foto_descricao),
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
    Color(0xFF4497F7),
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
    icon: ImageVector = Icons.AutoMirrored.Filled.MenuBook,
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
        Text(
            text = texto,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatarTempoAtras(context: android.content.Context, timestamp: Long): String {
    if (timestamp == 0L) return context.getString(R.string.tempo_recente)
    val diff = System.currentTimeMillis() - timestamp
    val minutos = diff / 60000
    val horas = minutos / 60
    val dias = horas / 24
    val semanas = dias / 7
    val meses = dias / 30
    return when {
        meses > 0 -> context.getString(R.string.tempo_m_atras, meses)
        semanas > 0 -> context.getString(R.string.tempo_sem_atras, semanas)
        dias > 0 -> context.getString(R.string.tempo_d_atras, dias)
        horas > 0 -> context.getString(R.string.tempo_h_atras, horas)
        minutos > 0 -> context.getString(R.string.tempo_min_atras, minutos)
        else -> context.getString(R.string.tempo_agora)
    }
}

fun abreviarNomeEscola(nomeEscola: String): String {
    if (nomeEscola.isBlank()) return ""
    var res = nomeEscola.trim()
        .replace("Escola Primária Completa", "EPC")
        .replace("Escola Primária do 1º e 2º Grau", "EPC")
        .replace("Escola Primária do 1 e 2 Grau", "EPC")
        .replace("Escola Primária", "EP")
        .replace("Escola Básica", "EB")
        .replace("Escola Secundária Geral", "ESG")
        .replace("Escola Secundária", "ES")
        .replace("Instituto Politécnico", "IP")
    if (res.length > 28) {
        val partes = res.split(" ")
        if (partes.size > 3) {
            res = "${partes.first()} ${partes.subList(1, partes.size - 1).joinToString(" ") { if (it.length > 3) "${it.first()}." else it }} ${partes.last()}"
        }
    }
    return res
}
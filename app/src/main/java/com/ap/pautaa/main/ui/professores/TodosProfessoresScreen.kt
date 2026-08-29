package com.ap.pautaa.main.ui.professores

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage

/** Keys dos elementos partilhados com PerfilProfessorScreen — mesmo padrão de
 *  key nos dois lados (foto/nome) é o que faz o Compose animar a transição. */
private fun fotoKey(id: String) = "foto_professor_$id"
private fun nomeKey(id: String) = "nome_professor_$id"

/** Mesmo verde de marca do Google usado em SeguidoresScreen — consistência
 *  entre as duas telas em vez do verde genérico do Material. */
private val CorOnline = Color(0xFF34A853)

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
 *
 * Sem seta de voltar na barra: o campo de busca é o único elemento da
 * TopAppBar, sem nada disputando toque ao lado dele.
 *
 * Os dados (lista de professores, quem já segue, presença online) vivem
 * num TodosProfessoresViewModel escopado à entry desta rota no NavHost —
 * não dentro da composable. Isso é o que faz a tela reaparecer do jeito
 * que a pessoa deixou (mesma lista, mesma busca, sem "piscar" de
 * carregando) ao voltar do perfil de um colega: o ViewModel continua vivo
 * enquanto a rota estiver no back stack, então `carregarSeNecessario()` só
 * busca no Firestore uma vez, na primeira entrada.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun TodosProfessoresScreen(
    onAbrirProfessor: (String) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null
) {
    val context = LocalContext.current
    val viewModel: TodosProfessoresViewModel = viewModel(
        factory = TodosProfessoresViewModel.factory(context.applicationContext as android.app.Application)
    )
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) { viewModel.carregarSeNecessario() }

    val professores = uiState.professores
    val query = uiState.query

    val ativos = remember(professores) {
        professores
            .filter { it.isOnline || (System.currentTimeMillis() - it.lastActive) < ATIVO_THRESHOLD_MS }
            .sortedWith(compareBy<ProfessorItem> { !it.isOnline }.thenBy { it.name.lowercase() })
            .take(10)
    }

    val listaFiltrada = remember(query, professores) {
        if (query.isBlank()) {
            // Antes filtrava fora quem já era seguido — fazia o professor
            // "sumir" da lista assim que você seguia. Agora ele continua
            // visível, só o badge muda de "Seguir" para "Seguindo" (e dá
            // pra deixar de seguir ali mesmo, ver BadgeSeguir).
            professores
        } else {
            professores.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.specialty.contains(query, ignoreCase = true)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        // Mesmo tratamento de insets do Scaffold externo (App.kt): sem isso,
        // este Scaffold interno tenta desenhar por trás da status bar/barra
        // de navegação por conta própria, ignorando o container arredondado
        // + margem que o ecrã pai já aplica a todas as rotas.
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                // Só o input de busca — sem seta de voltar e sem título:
                // o campo de busca é o único elemento da barra, em paz.
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = viewModel::onQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Encontre seu colega") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.extraLarge,
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            AnimatedVisibility(visible = query.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                                IconButton(onClick = { viewModel.onQueryChange("") }) {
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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                // Só mostra o skeleton quando ainda não há nada para exibir
                // (nem cache, nem busca anterior) — mesmo critério usado em
                // SeguidoresScreen. Se já existe uma lista vinda da cache
                // local, ela aparece na hora e a atualização do Firestore
                // acontece em segundo plano.
                uiState.carregando && professores.isEmpty() -> {
                    ListaProfessoresSkeleton()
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
                                CabecalhoSecao(
                                    texto = "Colegas ativos agora",
                                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 10.dp)
                                )
                                CarrosselAtivos(
                                    ativos = ativos,
                                    onProfessorClick = onAbrirProfessor,
                                    onFollowClick = viewModel::alternarFollow,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedContentScope = animatedContentScope
                                )
                                Spacer(Modifier.height(20.dp))
                                CabecalhoSecao(
                                    texto = "Todos os professores",
                                    modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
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
                                    onFollowClick = { viewModel.alternarFollow(professor) },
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

/** Título de seção em caixa alta com leve espaçamento entre letras — o
 *  tratamento "eyebrow" que Google Photos/Contacts usam para separar
 *  blocos de conteúdo, em vez de um titleMedium em negrito genérico. */
@Composable
private fun CabecalhoSecao(texto: String, modifier: Modifier = Modifier) {
    Text(
        text = texto.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
}

/** Alpha animado em loop para os blocos do skeleton — mesmo princípio do
 *  "shimmer" usado em SeguidoresScreen no lugar do spinner central. */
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
private fun ListaProfessoresSkeleton() {
    val alpha = rememberShimmerAlpha()
    Column(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        repeat(7) { LinhaProfessorSkeleton(alpha) }
    }
}

@Composable
private fun LinhaProfessorSkeleton(alpha: Float) {
    val corBase = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(corBase)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(14.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(corBase)
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.28f)
                    .height(11.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(corBase)
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(28.dp)
                .clip(MaterialTheme.shapes.large)
                .background(corBase)
        )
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
                            .background(CorOnline)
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
                color = if (professor.isOnline) CorOnline else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )

            Spacer(Modifier.height(6.dp))
            IconButton(
                onClick = onFollowClick,
                modifier = Modifier.size(28.dp)
            ) {
                if (professor.isFollowing) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Deixar de seguir",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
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
                        .background(CorOnline)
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

        BadgeSeguir(seguindo = professor.isFollowing, onClick = onFollowClick)
    }
}

/** Mesmo chip seguir/seguindo do SeguidoresScreen — pill sólido na cor
 *  primária quando ainda não segue, contorno discreto com check quando já
 *  segue, em vez do texto cinza plano / Surface com primaryContainer que
 *  a lista tinha antes. */
@Composable
private fun BadgeSeguir(seguindo: Boolean, onClick: () -> Unit) {
    if (seguindo) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = Color.Transparent,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.clickable(onClick = onClick)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Seguindo",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onClick)
        ) {
            Text(
                text = "Seguir",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
            )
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
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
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
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(88.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            Text(
                text = "Nenhum professor encontrado",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp)
            )
            Text(
                text = "Assim que houver colegas na escola, eles aparecem aqui.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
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

package com.ap.pautaa.main.ui.seguidores

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ap.pautaa.R
import com.ap.pautaa.util.TimeUtils
import com.google.firebase.auth.FirebaseAuth

private val CorOnline = Color(0xFF34A853)

private val CoresAvatarSemFoto = listOf(
    Color(0xFFB9E4C9),
    Color(0xFFF8C9CE),
    Color(0xFFFFE0A3),
    Color(0xFFC9DFF8),
    Color(0xFFE3C9F8),
    Color(0xFFF8DCC9)
)

private fun corAvatarPara(id: String): Color {
    if (id.isEmpty()) return CoresAvatarSemFoto.first()
    val indice = (id.hashCode() and Int.MAX_VALUE) % CoresAvatarSemFoto.size
    return CoresAvatarSemFoto[indice]
}

private fun inicialPara(nome: String): String =
    nome.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

private val LarguraBordaAvatar = 3.dp
private val CorBordaAvatar = Color(0xFFE0E0E0)

private val LarguraBordaPro = 3.dp
private val GradienteBordaPro = Brush.linearGradient(
    colors = listOf(Color(0xFF7C3AED), Color(0xFFDB2777), Color(0xFFF59E0B))
)

private fun fotoKey(id: String) = "foto_professor_$id"
private fun nomeKey(id: String) = "nome_professor_$id"

data class SeguidoresTopBarActions(
    val ativo: Boolean = false,
    val titulo: String = ""
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SeguidoresScreen(
    userId: String,
    aba: Int,
    onAbrirProfessor: (String) -> Unit = {},
    onBack: () -> Unit = {},
    onTopBarActionsChange: (SeguidoresTopBarActions) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null
) {
    val context = LocalContext.current
    val viewModel: SeguidoresViewModel = viewModel(
        factory = SeguidoresViewModel.factory(context.applicationContext as android.app.Application)
    )
    val uiState by viewModel.uiState.collectAsState()
    val currentUserId = remember { FirebaseAuth.getInstance().currentUser?.uid }

    val userIdResolvido = remember(userId, currentUserId) {
        if (userId == "me") currentUserId ?: userId else userId
    }

    LaunchedEffect(userIdResolvido) { viewModel.carregarSeNecessario(userIdResolvido) }

    var abaSelecionada by remember { mutableIntStateOf(aba) }
    val titulos = listOf(
        stringResource(R.string.seguidores_aba_seguidores),
        stringResource(R.string.seguidores_aba_seguindo)
    )

    LaunchedEffect(abaSelecionada, titulos) {
        onTopBarActionsChange(SeguidoresTopBarActions(ativo = true, titulo = titulos[abaSelecionada]))
    }
    DisposableEffect(Unit) {
        onDispose { onTopBarActionsChange(SeguidoresTopBarActions(ativo = false)) }
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        TabRow(
            selectedTabIndex = abaSelecionada,
            containerColor = Color.Transparent
        ) {
            titulos.forEachIndexed { index, titulo ->
                Tab(
                    selected = abaSelecionada == index,
                    onClick = { abaSelecionada = index },
                    text = { Text(titulo) }
                )
            }
        }

        val carregando = if (abaSelecionada == 0) uiState.carregandoSeguidores else uiState.carregandoSeguindo
        val lista = if (abaSelecionada == 0) uiState.seguidores else uiState.seguindo
        val comErro = if (abaSelecionada == 0) uiState.erroSeguidores else uiState.erroSeguindo

        when {
            carregando && lista.isEmpty() -> {
                ListaSeguidoresSkeleton()
            }
            lista.isEmpty() && comErro -> {
                EstadoErroSeguidores(
                    onTentarNovamente = { viewModel.tentarNovamente(userIdResolvido, abaSelecionada) }
                )
            }
            lista.isEmpty() -> {
                EstadoVazioSeguidores(seguindo = abaSelecionada == 1)
            }
            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (comErro) {
                        AvisoDadosDesatualizados(
                            onTentarNovamente = { viewModel.tentarNovamente(userIdResolvido, abaSelecionada) }
                        )
                    }
                    val listaOrdenada = remember(lista) {
                        lista.sortedWith(
                            compareByDescending<SeguidorItem> { it.isOnline }
                                .thenByDescending { it.lastActive }
                                .thenBy { it.name }
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(listaOrdenada, key = { it.id }) { seguidor ->
                            LinhaSeguidor(
                                seguidor = seguidor,
                                mostrarBotaoSeguir = seguidor.id != currentUserId,
                                onClick = { onAbrirProfessor(seguidor.id) },
                                onFollowClick = { viewModel.alternarFollow(seguidor) },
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
private fun ListaSeguidoresSkeleton() {
    val alpha = rememberShimmerAlpha()
    Column(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        repeat(7) { LinhaSeguidorSkeleton(alpha) }
    }
}

@Composable
private fun LinhaSeguidorSkeleton(alpha: Float) {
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

@Composable
private fun AvisoDadosDesatualizados(onTentarNovamente: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.seguidores_aviso_desatualizado),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.tentar_novamente),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.clickable(onClick = onTentarNovamente)
            )
        }
    }
}

@Composable
private fun EstadoErroSeguidores(onTentarNovamente: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.size(80.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.seguidores_erro_titulo),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp)
            )
            Text(
                text = stringResource(R.string.seguidores_erro_subtitulo),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
            Button(
                onClick = onTentarNovamente,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.padding(top = 20.dp)
            ) {
                Text(stringResource(R.string.seguidores_btn_tentar_novamente))
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun LinhaSeguidor(
    seguidor: SeguidorItem,
    mostrarBotaoSeguir: Boolean,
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
            FotoRetangular(
                fotoUrl = seguidor.photoUrl,
                nome = seguidor.name,
                id = seguidor.id,
                tamanho = 48.dp,
                sharedKey = fotoKey(seguidor.id),
                sharedTransitionScope = sharedTransitionScope,
                animatedContentScope = animatedContentScope,
                ehPro = seguidor.isPro
            )
            if (seguidor.isOnline) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(CorOnline)
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        val statusTexto = TimeUtils.formatarTempoOnline(seguidor.isOnline, seguidor.lastActive)
        val especialidade = seguidor.specialty.ifEmpty { stringResource(R.string.professores_professor_padrao) }
        Column(modifier = Modifier.weight(1f)) {
            NomeComTransicao(
                nome = seguidor.name,
                sharedKey = nomeKey(seguidor.id),
                sharedTransitionScope = sharedTransitionScope,
                animatedContentScope = animatedContentScope
            )
            Text(
                text = "$especialidade • $statusTexto",
                style = MaterialTheme.typography.bodySmall,
                color = if (seguidor.isOnline) CorOnline else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        if (mostrarBotaoSeguir && !seguidor.isFollowing) {
            BadgeSeguir(seguindo = false, onClick = onFollowClick)
        } else if (mostrarBotaoSeguir) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private val FormatoBotaoSeguir = RoundedCornerShape(10.dp)

@Composable
private fun BadgeSeguir(seguindo: Boolean, onClick: () -> Unit) {
    Surface(
        shape = FormatoBotaoSeguir,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = Icons.Default.PersonAdd,
            contentDescription = stringResource(R.string.seguir),
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .padding(10.dp)
                .size(20.dp)
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun FotoRetangular(
    fotoUrl: String,
    nome: String,
    id: String,
    tamanho: androidx.compose.ui.unit.Dp,
    sharedKey: String? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null,
    ehPro: Boolean = false
) {
    val formato = RoundedCornerShape(16.dp)
    var modifier = Modifier
        .size(tamanho)
        .clip(formato)
        .then(
            if (ehPro) {
                Modifier.border(LarguraBordaPro, GradienteBordaPro, formato)
            } else {
                Modifier.border(LarguraBordaAvatar, CorBordaAvatar, formato)
            }
        )

    if (sharedKey != null && sharedTransitionScope != null && animatedContentScope != null) {
        with(sharedTransitionScope) {
            modifier = modifier.sharedElement(
                sharedTransitionScope.rememberSharedContentState(key = sharedKey),
                animatedVisibilityScope = animatedContentScope
            )
        }
    }

    if (fotoUrl.isNotEmpty()) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = fotoUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        Box(
            modifier = modifier.background(corAvatarPara(id)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = inicialPara(nome),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.Black.copy(alpha = 0.6f)
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun NomeComTransicao(
    nome: String,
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
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Start,
        modifier = modifier
    )
}

@Composable
private fun EstadoVazioSeguidores(seguindo: Boolean) {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(88.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Default.People,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            Text(
                text = if (seguindo) {
                    stringResource(R.string.seguidores_vazio_seguindo_titulo)
                } else {
                    stringResource(R.string.seguidores_vazio_seguidores_titulo)
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp)
            )
            Text(
                text = if (seguindo) {
                    stringResource(R.string.seguidores_vazio_seguindo_subtitulo)
                } else {
                    stringResource(R.string.seguidores_vazio_seguidores_subtitulo)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
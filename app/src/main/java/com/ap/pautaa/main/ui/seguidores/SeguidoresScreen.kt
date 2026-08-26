package com.ap.pautaa.main.ui.seguidores

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth

/** Mesmo padrão de key usado em TodosProfessoresScreen/PerfilProfessorScreen
 *  — é o que faz a foto e o nome "voarem" de um ecrã para o outro em vez de
 *  simplesmente trocar de tela. */
private fun fotoKey(id: String) = "foto_professor_$id"
private fun nomeKey(id: String) = "nome_professor_$id"

/**
 * Ações/estado publicados pela SeguidoresScreen para a AppTopBar global
 * desenhar o título e o toggle Seguidores/Seguindo — o mesmo padrão usado
 * por AlunosTopBarActions, NotasTopBarActions etc. Esta tela deixou de ter
 * TopAppBar própria: título e botão de voltar agora vêm todos da AppTopBar
 * única em TopBar.kt, como em qualquer outra rota do app.
 */
data class SeguidoresTopBarActions(
    val ativo: Boolean = false,
    val titulo: String = "Seguidores"
)

/**
 * Ecrã de Seguidores / Seguindo (rota Seguidores), aberto ao tocar nos
 * contadores "Seguidores" ou "Seguindo" no cabeçalho do Perfil. O
 * parâmetro `aba` (0 = Seguidores, 1 = Seguindo) decide qual lista abre
 * primeiro.
 *
 * Ao tocar num seguidor, foto e nome fazem a mesma transição de elemento
 * partilhado usada em TodosProfessoresScreen — mesma key
 * ("foto_professor_<id>" / "nome_professor_<id>") — até o cabeçalho do
 * perfil dele (PerfilProfessorScreen), e voltam exatamente à mesma lista,
 * na mesma aba e posição de scroll, porque o SeguidoresViewModel é
 * escopado à rota (sobrevive enquanto ela ficar no back stack).
 */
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
    // "me" é o valor usado pelo Perfil ao navegar a partir do próprio
    // cabeçalho (App.kt: Seguidores(userId = "me", aba = aba)); resolve
    // para o uid real antes de consultar o Realtime Database.
    val userIdResolvido = remember(userId, currentUserId) {
        if (userId == "me") currentUserId ?: userId else userId
    }

    LaunchedEffect(userIdResolvido) { viewModel.carregarSeNecessario(userIdResolvido) }

    var abaSelecionada by remember { mutableIntStateOf(aba) }
    val titulos = listOf("Seguidores", "Seguindo")

    // Publica o título atual para a AppTopBar — substitui a TopAppBar
    // própria que esta tela tinha antes. Ao sair da rota (ou trocar de
    // aba), a AppTopBar acompanha automaticamente.
    LaunchedEffect(abaSelecionada) {
        onTopBarActionsChange(SeguidoresTopBarActions(ativo = true, titulo = titulos[abaSelecionada]))
    }
    DisposableEffect(Unit) {
        onDispose { onTopBarActionsChange(SeguidoresTopBarActions(ativo = false)) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        TabRow(
            selectedTabIndex = abaSelecionada,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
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
            // Só mostra o spinner de tela cheia quando ainda não há nada
            // para exibir (nem cache, nem busca anterior). Se já existe
            // uma lista — mesmo vinda só da cache local — ela aparece na
            // hora e a atualização acontece em segundo plano.
            carregando && lista.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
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
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(lista, key = { it.id }) { seguidor ->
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

/** Faixa discreta acima da lista quando a busca mais recente falhou, mas
 *  ainda há dados (da cache ou de uma busca anterior) para mostrar —
 *  deixa claro que a lista pode estar desatualizada, sem esconder o que
 *  já se sabe. */
@Composable
private fun AvisoDadosDesatualizados(onTentarNovamente: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Não foi possível atualizar agora. Mostrando dados salvos.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Tentar de novo",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.clickable(onClick = onTentarNovamente)
        )
    }
}

@Composable
private fun EstadoErroSeguidores(onTentarNovamente: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.People,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = "Não foi possível carregar agora",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp)
            )
            Text(
                text = "Verifique a sua ligação e tente novamente.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
            Button(onClick = onTentarNovamente, modifier = Modifier.padding(top = 16.dp)) {
                Text("Tentar novamente")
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
            FotoCircular(
                fotoUrl = seguidor.photoUrl,
                tamanho = 48.dp,
                sharedKey = fotoKey(seguidor.id),
                sharedTransitionScope = sharedTransitionScope,
                animatedContentScope = animatedContentScope
            )
            if (seguidor.isOnline) {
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
                nome = seguidor.name,
                sharedKey = nomeKey(seguidor.id),
                sharedTransitionScope = sharedTransitionScope,
                animatedContentScope = animatedContentScope
            )
            Text(
                text = seguidor.specialty.ifEmpty { "Professor" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        if (mostrarBotaoSeguir) {
            if (seguidor.isFollowing) {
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
}

/** Mesma implementação de FotoCircular usada em TodosProfessoresScreen —
 *  quando os escopos de shared transition são fornecidos, marca a foto
 *  como sharedElement com a key indicada. */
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

/** Mesma implementação de NomeComTransicao usada em TodosProfessoresScreen
 *  (sharedBounds, não sharedElement — o estilo do texto muda de tamanho
 *  entre a lista e o cabeçalho do perfil). */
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
            Icon(
                imageVector = Icons.Default.People,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = if (seguindo) "Ainda não segue ninguém" else "Ainda sem seguidores",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

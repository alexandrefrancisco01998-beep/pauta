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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth

/** Keys dos elementos partilhados com PerfilProfessorScreen — mesmo padrão de
 *  key nos dois lados (foto/nome) é o que faz o Compose animar a transição. */
private fun fotoKey(id: String) = "foto_professor_$id"
private fun nomeKey(id: String) = "nome_professor_$id"

/** Mesmo verde de marca do Google usado em SeguidoresScreen — consistência
 *  entre as duas telas em vez do verde genérico do Material. */
private val CorOnline = Color(0xFF34A853)

/** Paleta de cores leves para o avatar de quem não tem foto — mesmo
 *  princípio da lista de contactos do WhatsApp: cada pessoa sem foto cai
 *  numa cor pastel diferente (derivada do id), com a inicial do nome por
 *  cima, em vez de um ícone cinza de "pessoa" genérico e igual para todos. */
private val CoresAvatarSemFoto = listOf(
    Color(0xFFB9E4C9), // verde
    Color(0xFFF8C9CE), // rosa
    Color(0xFFFFE0A3), // amarelo
    Color(0xFFC9DFF8), // azul
    Color(0xFFE3C9F8), // lilás
    Color(0xFFF8DCC9)  // pêssego
)

private fun corAvatarPara(id: String): Color {
    if (id.isEmpty()) return CoresAvatarSemFoto.first()
    val indice = (id.hashCode() and Int.MAX_VALUE) % CoresAvatarSemFoto.size
    return CoresAvatarSemFoto[indice]
}

/** Borda cinza discreta em volta das fotos dos colegas — separa o avatar
 *  do fundo sem chamar atenção, igual a qualquer lista de contactos. */
private val LarguraBordaAvatar = 1.5.dp
private val CorBordaAvatar = Color(0xFFE0E0E0)

/** Borda em gradiente colorido reservada só para a própria pessoa
 *  (usuário logado) na lista — o mesmo truque visual do "anel de story"
 *  do Instagram/WhatsApp para destacar "este sou eu" entre os colegas. */
private val LarguraBordaUsuario = 2.dp
private val GradienteBordaUsuario = Brush.linearGradient(
    colors = listOf(Color(0xFF6366F1), Color(0xFFEC4899), Color(0xFFF59E0B))
)

/** Cores do selo "PRO" — dourado/âmbar, o mesmo tom usado em qualquer
 *  selo de assinatura premium, para destoar do resto da paleta neutra
 *  da tela e ser reconhecido de imediato. */
private val GradientePro = Brush.linearGradient(
    colors = listOf(Color(0xFFF6C453), Color(0xFFE0A125))
)
private val CorTextoPro = Color(0xFF6B4A00)

/** Selo "PRO" em pill, mostrado ao lado do nome na lista principal de
 *  colegas — só para quem tem assinatura ativa segundo o
 *  [ProStatusChecker]. */
@Composable
private fun BadgePro(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color.Transparent,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(GradientePro)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                tint = CorTextoPro,
                modifier = Modifier.size(10.dp)
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = "PRO",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = CorTextoPro
            )
        }
    }
}

/** Versão compacta do selo "PRO" — só a estrela num círculo dourado,
 *  sobreposta no canto do avatar circular do carrossel de "Colegas
 *  ativos agora", onde não há espaço para o pill com texto. */
@Composable
private fun BadgeProMini(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(1.5.dp)
            .clip(CircleShape)
            .background(GradientePro),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Star,
            contentDescription = "Pro",
            tint = CorTextoPro,
            modifier = Modifier.size(9.dp)
        )
    }
}

private fun inicialPara(nome: String): String =
    nome.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

/**
 * Estado "pro" de um professor, lido do [ProStatusChecker]. Enquanto o
 * cache local (`proUids`) ainda não terminou de carregar (`isLoaded ==
 * false`), cai no fallback assíncrono do próprio checker (RTDB direto →
 * Cloud Function) e atualiza assim que a resposta chega — sem isso, a
 * primeira renderização da lista sempre mostraria "não é pro" para todo
 * mundo, mesmo para quem é, só porque o listener do RTDB ainda não
 * tinha respondido.
 */
@Composable
private fun rememberEhPro(uid: String): Boolean {
    var ehPro by remember(uid) { mutableStateOf(ProStatusChecker.isPro(uid)) }
    LaunchedEffect(uid, ProStatusChecker.isLoaded) {
        if (ProStatusChecker.isLoaded) {
            ehPro = ProStatusChecker.isPro(uid)
        } else {
            ProStatusChecker.isPro(uid) { resultado -> ehPro = resultado }
        }
    }
    return ehPro
}

/**
 * Ecrã "Todos os Professores" (rota TodosProfessores), aberto a partir do
 * botão "Encontrar Colegas" no cabeçalho do Perfil e do link "Ver todos"
 * da secção "Outros Professores".
 *
 * Mostra, no topo, um carrossel dos colegas ativos agora (ou ativos nos
 * últimos 30 minutos, de forma estável — ver [estaAtivo]) e, abaixo, a
 * lista completa de professores da escola com busca. Ao tocar num
 * professor, a foto e o nome fazem uma transição de elemento partilhado
 * até o cabeçalho do perfil dele (PerfilProfessorScreen), em vez de
 * trocar de tela de forma abrupta.
 *
 * Seta de voltar fixa à esquerda da busca — mesmo layout da lista de
 * contactos do WhatsApp (seta + campo "Pesquisar..." na mesma barra, sem
 * título separado).
 *
 * Os dados (lista de professores, presença online) vivem num
 * TodosProfessoresViewModel escopado à entry desta rota no NavHost — não
 * dentro da composable. Isso é o que faz a tela reaparecer do jeito que a
 * pessoa deixou (mesma lista, mesma busca, sem "piscar" de carregando) ao
 * voltar do perfil de um colega: o ViewModel continua vivo enquanto a
 * rota estiver no back stack, então `carregarSeNecessario()` só busca no
 * Firestore uma vez, na primeira entrada.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun TodosProfessoresScreen(
    onAbrirProfessor: (String) -> Unit = {},
    onVoltar: () -> Unit = {},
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

    // Id do professor logado — usado só para destacar o próprio avatar
    // com a borda em gradiente na lista de colegas.
    val meuUserId = remember { FirebaseAuth.getInstance().currentUser?.uid }

    // Modo de pesquisa: a TopBar começa mostrando só "Colegas" + lupa;
    // ao tocar na lupa, ela vira um campo de busca com histórico — mesmo
    // padrão de "pesquisa expansível" do Instagram/Play Store, em vez do
    // campo de texto sempre visível.
    var buscaAtiva by remember { mutableStateOf(false) }
    val historicoPesquisas = remember { mutableStateListOf<String>() }

    fun registrarNoHistorico(termo: String) {
        val termoLimpo = termo.trim()
        if (termoLimpo.isEmpty()) return
        historicoPesquisas.removeAll { it.equals(termoLimpo, ignoreCase = true) }
        historicoPesquisas.add(0, termoLimpo)
        while (historicoPesquisas.size > 6) historicoPesquisas.removeAt(historicoPesquisas.lastIndex)
    }

    fun fecharBusca() {
        if (query.isNotBlank()) registrarNoHistorico(query)
        buscaAtiva = false
        viewModel.onQueryChange("")
    }

    val ativos = remember(professores) {
        professores
            .filter { it.estaAtivo() }
            .sortedWith(compareBy<ProfessorItem> { !it.isOnline }.thenBy { it.name.lowercase() })
            .take(10)
    }

    val listaFiltrada = remember(query, professores) {
        if (query.isBlank()) {
            professores
        } else {
            professores.filter {
                it.name.contains(query, ignoreCase = true) ||
                        it.specialty.contains(query, ignoreCase = true)
            }
        }
    }

    // Paginação: só os primeiros `quantidadeVisivel` da lista (já
    // filtrada) são de facto renderizados na LazyColumn.
    val quantidadeVisivel = uiState.quantidadeVisivel
    val listaPaginada = remember(listaFiltrada, quantidadeVisivel) {
        if (listaFiltrada.size <= quantidadeVisivel) listaFiltrada
        else listaFiltrada.take(quantidadeVisivel)
    }
    val temMaisParaCarregar = listaPaginada.size < listaFiltrada.size

    val listState = rememberLazyListState()

    // Dispara carregarMais() quando o item visível mais próximo do fim
    // já está a poucas posições do fim da lista renderizada — mesmo
    // princípio de "infinite scroll" do Play Store/Instagram: a próxima
    // página começa a preparar-se antes da pessoa bater no fundo, para
    // o scroll nunca parecer travar.
    LaunchedEffect(listState, temMaisParaCarregar, listaPaginada.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { ultimoIndiceVisivel ->
                if (temMaisParaCarregar && ultimoIndiceVisivel >= listState.layoutInfo.totalItemsCount - 5) {
                    viewModel.carregarMais(listaFiltrada.size)
                }
            }
    }

    Scaffold(
        containerColor = Color.Transparent,
        // Mesmo tratamento de insets do Scaffold externo (App.kt): sem isso,
        // este Scaffold interno tenta desenhar por trás da status bar/barra
        // de navegação por conta própria, ignorando o container arredondado
        // + margem que o ecrã pai já aplica a todas as rotas.
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            if (buscaAtiva) {
                // Modo busca: seta volta a fechar a pesquisa (não a tela),
                // e o título vira o campo de busca com borda cinza. Usa
                // TopAppBar normal (não centralizado) para o campo ocupar
                // toda a largura disponível, em vez de ficar espremido
                // pela lógica de centralização do CenterAlignedTopAppBar.
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { fecharBusca() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Fechar pesquisa")
                        }
                    },
                    title = {
                        CampoBuscaColegas(
                            value = query,
                            onChange = viewModel::onQueryChange,
                            onBuscar = { termo -> registrarNoHistorico(termo) }
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    )
                )
            } else {
                // Modo normal: título "Colegas" centrado + lupa de
                // pesquisa à direita — igual ao ecrã "Colleagues" de
                // referência, em vez do campo de texto sempre visível.
                CenterAlignedTopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onVoltar) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                        }
                    },
                    title = {
                        Text(
                            text = "Colegas",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        IconButton(onClick = { buscaAtiva = true }) {
                            Icon(Icons.Default.Search, contentDescription = "Pesquisar")
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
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
                // Campo de busca aberto e ainda sem texto digitado: mostra
                // o histórico de pesquisas recentes no lugar da lista —
                // mesmo comportamento do campo de busca do Play Store.
                buscaAtiva && query.isBlank() -> {
                    HistoricoBuscaColegas(
                        itens = historicoPesquisas,
                        onSelecionar = { termo ->
                            viewModel.onQueryChange(termo)
                            registrarNoHistorico(termo)
                        },
                        onLimpar = { historicoPesquisas.clear() }
                    )
                }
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
                        state = listState,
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
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedContentScope = animatedContentScope,
                                    meuUserId = meuUserId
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
                            items(listaPaginada, key = { it.id }) { professor ->
                                LinhaProfessor(
                                    professor = professor,
                                    onClick = { onAbrirProfessor(professor.id) },
                                    onFollowClick = { viewModel.alternarFollow(professor) },
                                    mostrarBotaoSeguir = true,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedContentScope = animatedContentScope,
                                    ehUsuarioAtual = professor.id.isNotEmpty() && professor.id == meuUserId
                                )
                            }
                            if (uiState.carregandoMais) {
                                item { RodapeCarregandoMais() }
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

/** Spinner discreto no fim da lista enquanto a próxima página de 30
 *  professores é revelada — mesmo espírito do "carregando mais" do feed
 *  do Instagram/Play Store: pequeno, centrado, sem tirar o foco de quem
 *  já está visível na tela. */
@Composable
private fun RodapeCarregandoMais() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            strokeWidth = 2.5.dp,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun ListaProfessoresSkeleton() {
    val alpha = rememberShimmerAlpha()
    Column(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        repeat(7) { LinhaProfessorSkeleton(alpha) }
    }
}

/** Skeleton no formato do cartão final (foto retangular + 3 linhas de
 *  texto + pill de botão) — para o "salto" entre carregando e carregado
 *  ser mínimo, em vez de skeleton circular virando cartão retangular. */
@Composable
private fun LinhaProfessorSkeleton(alpha: Float) {
    val corBase = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(corBase)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .height(15.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(corBase)
            )
            Spacer(Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.32f)
                    .height(12.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(corBase)
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.4f)
                    .height(10.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(corBase)
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(30.dp)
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
    sharedTransitionScope: SharedTransitionScope?,
    animatedContentScope: AnimatedContentScope?,
    meuUserId: String?
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        items(ativos, key = { it.id }) { professor ->
            CardAtivo(
                professor = professor,
                onClick = { onProfessorClick(professor.id) },
                sharedTransitionScope = sharedTransitionScope,
                animatedContentScope = animatedContentScope,
                ehUsuarioAtual = professor.id.isNotEmpty() && professor.id == meuUserId
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun CardAtivo(
    professor: ProfessorItem,
    onClick: () -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedContentScope: AnimatedContentScope?,
    ehUsuarioAtual: Boolean = false
) {
    val ehPro = rememberEhPro(professor.id)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .width(96.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(12.dp)
        ) {
            Box {
                FotoCircular(
                    fotoUrl = professor.photoUrl,
                    nome = professor.name,
                    id = professor.id,
                    tamanho = 56.dp,
                    sharedKey = fotoKey(professor.id),
                    sharedTransitionScope = sharedTransitionScope,
                    animatedContentScope = animatedContentScope,
                    ehUsuarioAtual = ehUsuarioAtual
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
                if (ehPro) {
                    BadgeProMini(modifier = Modifier.align(Alignment.TopEnd))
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
        }
    }
}

/** Formata contagens grandes como "1.2K" — mesmo padrão do card de
 *  referência ("1.2K Followers"), em vez do número cru "1200". */
private fun formatarContagem(valor: Int): String = when {
    valor >= 1_000_000 -> "%.1fM".format(valor / 1_000_000.0).replace(".0M", "M")
    valor >= 1_000 -> "%.1fK".format(valor / 1_000.0).replace(".0K", "K")
    else -> valor.toString()
}

/**
 * Cartão de professor no estilo "Colleagues": foto retangular à
 * esquerda, nome + especialidade + contadores de Followers/Following ao
 * centro, e um botão Follow/Following à direita — reproduz o design de
 * referência fornecido. Diferente da versão anterior (WhatsApp-style com
 * avatar circular), aqui a linha tem duas ações: tocar no cartão abre o
 * perfil, tocar no botão alterna seguir/deixar de seguir, sem abrir o
 * perfil (mesmo padrão de BadgeSeguir em SeguidoresScreen).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun LinhaProfessor(
    professor: ProfessorItem,
    onClick: () -> Unit,
    onFollowClick: () -> Unit,
    mostrarBotaoSeguir: Boolean,
    sharedTransitionScope: SharedTransitionScope?,
    animatedContentScope: AnimatedContentScope?,
    ehUsuarioAtual: Boolean = false
) {
    val ehPro = rememberEhPro(professor.id)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Box {
                FotoRetangular(
                    fotoUrl = professor.photoUrl,
                    nome = professor.name,
                    id = professor.id,
                    tamanho = 64.dp,
                    sharedKey = fotoKey(professor.id),
                    sharedTransitionScope = sharedTransitionScope,
                    animatedContentScope = animatedContentScope,
                    ehUsuarioAtual = ehUsuarioAtual
                )
                if (professor.isOnline) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 2.dp)
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(CorOnline)
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NomeComTransicao(
                        nome = professor.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Start,
                        sharedKey = nomeKey(professor.id),
                        sharedTransitionScope = sharedTransitionScope,
                        animatedContentScope = animatedContentScope,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (ehPro) {
                        Spacer(Modifier.width(6.dp))
                        BadgePro()
                    }
                }
                Text(
                    text = professor.specialty,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp)
                )
                Text(
                    text = "${formatarContagem(professor.followersCount)} Followers  •  " +
                            "${formatarContagem(professor.followingCount)} Following",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }

            if (mostrarBotaoSeguir) {
                Spacer(Modifier.width(8.dp))
                BotaoSeguir(seguindo = professor.isFollowing, onClick = onFollowClick)
            }
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            modifier = Modifier.padding(start = 94.dp)
        )
    }
}

/** Botão Follow/Following do cartão — pill preto sólido "Follow" quando
 *  ainda não segue, pill cinza claro "Following" (com check) quando já
 *  segue, no mesmo espírito visual do card de referência. */
@Composable
private fun BotaoSeguir(seguindo: Boolean, onClick: () -> Unit) {
    if (seguindo) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.clickable(onClick = onClick)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Following",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.clickable(onClick = onClick)
        ) {
            Text(
                text = "Follow",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
            )
        }
    }
}

/**
 * Foto retangular (cantos arredondados) do professor, usada na lista
 * principal — reproduz o formato do card de referência ("Colleagues"),
 * em vez do avatar circular usado no carrossel de ativos. Mesma lógica
 * de shared transition e de fallback (cor pastel + inicial) de
 * [FotoCircular], só muda o formato do clip.
 */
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
    ehUsuarioAtual: Boolean = false
) {
    val formato = RoundedCornerShape(16.dp)
    var modifier = Modifier
        .size(tamanho)
        .clip(formato)
        .then(
            if (ehUsuarioAtual) {
                Modifier.border(LarguraBordaUsuario, GradienteBordaUsuario, formato)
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
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.Black.copy(alpha = 0.6f)
            )
        }
    }
}

/**
 * Foto circular do professor, usada no carrossel de "Colegas ativos
 * agora" no topo da lista. Quando os escopos de shared transition são
 * fornecidos, marca a foto como elemento partilhado (sharedElement) com a
 * key indicada — o par com a mesma key em PerfilProfessorScreen faz o
 * Compose animar a foto "voando" de um sítio para o outro em vez de
 * simplesmente aparecer/desaparecer.
 *
 * Sem foto: em vez do ícone cinza de "pessoa" (igual para todo mundo),
 * usa uma cor pastel derivada do id + a inicial do nome — o mesmo
 * tratamento que a lista de contactos do WhatsApp dá a quem não tem foto
 * de perfil.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun FotoCircular(
    fotoUrl: String,
    nome: String,
    id: String,
    tamanho: androidx.compose.ui.unit.Dp,
    sharedKey: String? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null,
    ehUsuarioAtual: Boolean = false
) {
    var modifier = Modifier
        .size(tamanho)
        .clip(CircleShape)
        .then(
            if (ehUsuarioAtual) {
                Modifier.border(LarguraBordaUsuario, GradienteBordaUsuario, CircleShape)
            } else {
                Modifier.border(LarguraBordaAvatar, CorBordaAvatar, CircleShape)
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
    animatedContentScope: AnimatedContentScope?,
    modifier: Modifier = Modifier
) {
    var modifierFinal: Modifier = modifier

    if (sharedTransitionScope != null && animatedContentScope != null) {
        with(sharedTransitionScope) {
            modifierFinal = modifierFinal.sharedBounds(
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
        modifier = modifierFinal
    )
}

/**
 * Campo de busca mostrado dentro da TopAppBar quando o modo pesquisa está
 * ativo. Borda cinza fixa (foco ou não) — pedido explícito de design, em
 * vez do destaque colorido padrão do Material ao focar. Ganha foco
 * automático assim que aparece, para o teclado abrir sozinho.
 */
@Composable
private fun CampoBuscaColegas(
    value: String,
    onChange: (String) -> Unit,
    onBuscar: (String) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val teclado = LocalSoftwareKeyboardController.current

    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
        placeholder = { Text("Encontre seu colega") },
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            AnimatedVisibility(visible = value.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Limpar")
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            onBuscar(value)
            teclado?.hide()
        }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            focusedBorderColor = CorBordaAvatar,
            unfocusedBorderColor = CorBordaAvatar
        )
    )

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}

/**
 * Histórico de pesquisas recentes, mostrado no lugar da lista de colegas
 * enquanto o campo de busca está aberto e vazio — mesmo padrão do campo
 * de busca do Play Store: toca num termo antigo para repetir a pesquisa.
 */
@Composable
private fun HistoricoBuscaColegas(
    itens: List<String>,
    onSelecionar: (String) -> Unit,
    onLimpar: () -> Unit
) {
    if (itens.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "As suas pesquisas recentes aparecem aqui.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)
        ) {
            CabecalhoSecao(texto = "Pesquisas recentes", modifier = Modifier.weight(1f))
            Text(
                text = "Limpar",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onLimpar)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        itens.forEach { termo ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelecionar(termo) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Icon(
                    Icons.Default.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    text = termo,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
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
            text = if (query.isBlank()) "Nenhum professor disponível no momento."
            else "Nenhum resultado para \"$query\".",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
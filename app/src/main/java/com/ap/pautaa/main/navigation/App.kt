package com.ap.pautaa.main.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R
import com.ap.pautaa.escola.EscolaScreen
import com.ap.pautaa.escola.mapas.MapaAproveitamentoScreen
import com.ap.pautaa.escola.mapas.MapaEstatisticoScreen
import com.ap.pautaa.main.backup.RestaurarBackupHost
import com.ap.pautaa.main.backup.RestaurarBackupViewModel
import com.ap.pautaa.main.backup.RestaurarBackupViewModelFactory
import com.ap.pautaa.main.theme.AppSettings
import com.ap.pautaa.main.theme.AppTheme
import com.ap.pautaa.main.theme.TemaPrefs
import com.ap.pautaa.main.theme.ThemeMode
import com.ap.pautaa.main.ui.alunos.AlunosScreen
import com.ap.pautaa.main.ui.alunos.AlunosSalaOnlineScreen
import com.ap.pautaa.main.ui.auth.WelcomeScreen
import com.ap.pautaa.main.ui.configuracoes.ConfiguracoesScreen
import com.ap.pautaa.main.ui.configuracoes.ContaScreen
import com.ap.pautaa.main.ui.configuracoes.EscolaTrabalhoScreen
import com.ap.pautaa.main.ui.configuracoes.InformacoesAcademicasScreen
import com.ap.pautaa.main.ui.configuracoes.PerfilPublicoScreen
import com.ap.pautaa.main.ui.configuracoes.ServicoScreen
import com.ap.pautaa.main.ui.configuracoes.carregarPerfilDoFirestore
import com.ap.pautaa.main.ui.disciplinas.DisciplinasScreen
import com.ap.pautaa.main.ui.disciplinas.DisciplinasSalaOnlineScreen
import com.ap.pautaa.main.ui.exames.ExamesScreen
import com.ap.pautaa.main.ui.home.HomeScreen
import com.ap.pautaa.main.ui.horario.HorarioScreen
import com.ap.pautaa.main.ui.mapamanual.MapaManualScreen
import com.ap.pautaa.main.ui.mapamanual.MapaManualTopBarActions
import com.ap.pautaa.main.ui.mapas.MapasOnlineScreen
import com.ap.pautaa.main.ui.mapas.MapasScreen
import com.ap.pautaa.main.ui.notas.NotasOnlineScreen
import com.ap.pautaa.main.ui.notas.NotasScreen
import com.ap.pautaa.main.ui.notificacoes.NotificacoesScreen
import com.ap.pautaa.main.ui.onboarding.OnboardingScreen
import com.ap.pautaa.main.ui.pauta.PautaScreen
import com.ap.pautaa.main.ui.perfil.CoresTemaPerfil
import com.ap.pautaa.main.ui.perfil.LoginScreen
import com.ap.pautaa.main.ui.perfil.PerfilScreen
import com.ap.pautaa.main.ui.presenca.PresencaScreen
import com.ap.pautaa.main.ui.professores.PerfilProfessorScreen
import com.ap.pautaa.main.ui.professores.TodosProfessoresScreen
import com.ap.pautaa.main.ui.seguidores.SeguidoresScreen
import com.ap.pautaa.pro.ProStatusChecker
import com.ap.pautaa.update.InAppUpdateManager
import com.ap.pautaa.update.InAppUpdateSnackbar
import com.google.firebase.auth.FirebaseAuth

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
fun App(
    professorIdNotificacao: String? = null,
    inAppUpdateManager: InAppUpdateManager? = null
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    LaunchedEffect(professorIdNotificacao) {
        if (professorIdNotificacao != null) {
            navController.navigate(PerfilProfessor(professorIdNotificacao))
        }
    }

    DisposableEffect(inAppUpdateManager) {
        inAppUpdateManager?.registrar()
        inAppUpdateManager?.verificarAtualizacao()
        onDispose { inAppUpdateManager?.limpar() }
    }

    val topBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val isPerfil = currentDestination?.hasRoute<Perfil>() == true
    val isNotificacoes = currentDestination?.hasRoute<Notificacoes>() == true
    val isConfigOuSub = currentDestination?.hasRoute<Configuracoes>() == true ||
            currentDestination?.hasRoute<ConfigPerfilPublico>() == true ||
            currentDestination?.hasRoute<ConfigInfoContacto>() == true ||
            currentDestination?.hasRoute<ConfigDadosPessoais>() == true ||
            currentDestination?.hasRoute<ConfigEscolaTrabalho>() == true ||
            currentDestination?.hasRoute<ConfigServico>() == true ||
            currentDestination?.hasRoute<ConfigConta>() == true
    val isTodosProfessores = currentDestination?.hasRoute<TodosProfessores>() == true
    val isAuthFlow = currentDestination?.hasRoute<Welcome>() == true ||
            currentDestination?.hasRoute<Login>() == true ||
            currentDestination?.hasRoute<Onboarding>() == true

    val context = LocalContext.current
    AppSettings.inicializar(context)

    val startDestination = remember {
        if (FirebaseAuth.getInstance().currentUser != null) Home else Welcome
    }

    var perfilPrecisaLogin by remember {
        mutableStateOf(FirebaseAuth.getInstance().currentUser == null)
    }
    var perfilModoCadastro by remember { mutableStateOf(false) }
    var perfilNome by remember { mutableStateOf("") }
    var perfilFotoUrl by remember { mutableStateOf(PerfilFotoPrefs.ler(context)) }
    var perfilRolado by remember { mutableStateOf(false) }

    val sistemaEscuro = isSystemInDarkTheme()
    val temaEscuro = when (AppSettings.temaModo) {
        ThemeMode.CLARO -> false
        ThemeMode.ESCURO -> true
        ThemeMode.SISTEMA -> sistemaEscuro
    }
    var perfilCorTema by remember {
        mutableStateOf(
            TemaPrefs.ler(
                context,
                CoresTemaPerfil[1]
            )
        )
    }

    var notasActions by remember { mutableStateOf(NotasTopBarActions()) }
    var pautaActions by remember { mutableStateOf(com.ap.pautaa.main.ui.pauta.PautaTopBarActions()) }
    var alunosActions by remember { mutableStateOf(com.ap.pautaa.main.ui.alunos.AlunosTopBarActions()) }
    var seguidoresActions by remember { mutableStateOf(com.ap.pautaa.main.ui.seguidores.SeguidoresTopBarActions()) }
    var escolaActions by remember { mutableStateOf(EscolaTopBarActions()) }
    var mapasActions by remember { mutableStateOf(com.ap.pautaa.main.ui.mapas.MapasTopBarActions()) }
    var presencaActions by remember { mutableStateOf(com.ap.pautaa.main.ui.presenca.PresencaTopBarActions()) }
    var mapaManualActions by remember { mutableStateOf(MapaManualTopBarActions()) }

    var mapaTrimestre by remember { mutableStateOf(1) }
    var mapaAbrirRegras by remember { mutableStateOf(false) }

    var escolaNome by remember {
        mutableStateOf(com.ap.pautaa.EscolaHelper(context).getNomeEscola().orEmpty())
    }

    var mostrarDialogoProRestaurar by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        carregarPerfilDoFirestore { doc ->
            val novaEscola = doc.getString("nomeEscola") ?: escolaNome
            if (novaEscola.isNotBlank() && novaEscola != escolaNome) {
                escolaNome = novaEscola
                com.ap.pautaa.EscolaHelper(context).salvarNomeEscola(novaEscola)
            }
        }
    }

    var apoioTecnicoAberto by remember { mutableStateOf(false) }
    var turmasRestauradasVersion by remember { mutableStateOf(0) }

    val restaurarBackupViewModel: RestaurarBackupViewModel = viewModel(
        factory = RestaurarBackupViewModelFactory(
            context = context,
            appDatabase = AppDatabase.getDatabase(context),
            alunoHelper = AlunoHelper(context)
        )
    )

    // Partilhado com o topo (badge do sino) e com o ecrã de Notificações.
    // O listener de seguidores é do RTDB (push, não polling) e o próprio
    // ViewModel evita reler perfis já em cache — ver NotificacoesViewModel.
    val notificacoesViewModel: com.ap.pautaa.main.ui.notificacoes.NotificacoesViewModel = viewModel()
    val temNovaNotificacao by notificacoesViewModel.temNovaNotificacao.collectAsState()

    AppTheme(darkTheme = temaEscuro, accentColor = perfilCorTema) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    if (!isTodosProfessores && !isAuthFlow) {
                        Box {
                            AppTopBar(
                                navController = navController,
                                currentDestination = currentDestination,
                                scrollBehavior = topBarScrollBehavior,
                                escolaNome = escolaNome,
                                escolaActions = escolaActions,
                                notasActions = notasActions,
                                pautaActions = pautaActions,
                                alunosActions = alunosActions,
                                seguidoresActions = seguidoresActions,
                                perfilPrecisaLogin = isPerfil && perfilPrecisaLogin,
                                perfilModoCadastro = perfilModoCadastro,
                                perfilNome = perfilNome,
                                perfilFotoUrl = perfilFotoUrl,
                                perfilRolado = perfilRolado,
                                perfilCorTema = perfilCorTema,
                                onPerfilCorTemaChange = { novaCor ->
                                    perfilCorTema = novaCor
                                    TemaPrefs.guardar(context, novaCor)
                                },
                                onRestaurarTurmas = {
                                    val user = FirebaseAuth.getInstance().currentUser
                                    if (user == null) {
                                        navController.navigate(Perfil)
                                    } else {
                                        ProStatusChecker.isPro(user.uid) { isPro ->
                                            if (isPro) {
                                                restaurarBackupViewModel.pedirConfirmacao()
                                            } else {
                                                mostrarDialogoProRestaurar = true
                                            }
                                        }
                                    }
                                },
                                onAbrirApoioTecnico = { apoioTecnicoAberto = true },
                                onAbrirPerfil = { navController.navigate(Perfil) },
                                onAbrirConfiguracoes = { navController.navigate(Configuracoes) },
                                onAbrirNotificacoes = { navController.navigate(Notificacoes) },
                                temNovaNotificacao = temNovaNotificacao,
                                mapasActions = mapasActions,
                                presencaActions = presencaActions,
                                mapaManualActions = mapaManualActions
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!(isPerfil && perfilPrecisaLogin) && !isNotificacoes && !isConfigOuSub && !isTodosProfessores && !isAuthFlow) {
                        AppBottomBar(navController, currentDestination, perfilFotoUrl)
                    }
                }
            ) { paddingValues ->

                Box(
                    modifier = if ((isPerfil && perfilPrecisaLogin) || isAuthFlow) {
                        Modifier
                            .padding(paddingValues)
                            .fillMaxSize()
                    } else {
                        Modifier
                            .padding(paddingValues)
                            .fillMaxSize()
                            .padding(horizontal = 4.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.background)
                    }
                ) {
                    SharedTransitionLayout {
                        NavHost(
                            navController = navController,
                            startDestination = startDestination,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable<Welcome> {
                                WelcomeScreen(
                                    onContinuar = { navController.navigate(Login) }
                                )
                            }

                            composable<Login> {
                                val loginViewModel: com.ap.pautaa.main.ui.perfil.LoginViewModel = viewModel()

                                LoginScreen(
                                    viewModel = loginViewModel,
                                    onVoltar = { navController.popBackStack() },
                                    onAutenticado = { _ ->
                                        navController.navigate(Home) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable<Onboarding> {
                                OnboardingScreen(
                                    onConcluido = {
                                        navController.navigate(Home) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable<Home> {
                                HomeScreen(
                                    escolaNome = escolaNome,
                                    turmasRestauradasVersion = turmasRestauradasVersion,
                                    onIniciarOnboarding = { navController.navigate(Onboarding) },
                                    onEntrarNaTurma = { navController.navigate(Escola) },
                                    onCriarNaEscola = { navController.navigate(Escola) },
                                    onCriarLocalmente = { navController.navigate(Escola) },
                                    onDisciplina = { turma -> navController.navigate(Disciplinas(turma.id.toString())) },
                                    onAlunos = { turma -> navController.navigate(AlunosDaTurma(turma.id.toString())) },
                                    onPauta = { turma -> navController.navigate(Pauta(turma.id.toString())) },
                                    onExames = { turma -> navController.navigate(Exames(turma.id.toString())) },
                                    onHorario = { turma -> navController.navigate(Horario(turma.id.toString())) },
                                    onDisciplinaSala = { salaId ->
                                        navController.navigate(Disciplinas(turmaId = "-1", salaId = salaId))
                                    },
                                    onAlunosSala = { salaId ->
                                        navController.navigate(AlunosDaTurma(turmaId = "-1", salaId = salaId))
                                    },
                                    onAbrirPagamento = { navController.navigate(Payment) }
                                )
                            }

                            composable<Escola> {
                                EscolaScreen(
                                    onDisciplina = { turmaId, salaId ->
                                        navController.navigate(Disciplinas(turmaId = turmaId, salaId = salaId))
                                    },
                                    onAlunos = { turmaId, salaId ->
                                        navController.navigate(AlunosDaTurma(turmaId = turmaId, salaId = salaId))
                                    },
                                    onMapas = { turmaId, salaId ->
                                        navController.navigate(MapaTurma(turmaId = turmaId, salaId = salaId))
                                    },
                                    onAbrirPerfilProfessor = { professorId, souEu ->
                                        if (souEu) {
                                            navController.navigate(Perfil)
                                        } else {
                                            navController.navigate(PerfilProfessor(professorId))
                                        }
                                    },
                                    onAbrirListaCredenciais = { _, _ -> },
                                    onAbrirMapaEstatistico = { escolaId -> navController.navigate(MapaEstatistico(escolaId)) },
                                    onAbrirMapaAproveitamento = { escolaId -> navController.navigate(MapaAproveitamento(escolaId)) },
                                    verificarStatusProEExecutar = { acao -> acao() },
                                    onTopBarActionsChange = { escolaActions = it }
                                )
                            }

                            composable<MapaEstatistico> { backStackEntry ->
                                val rota: MapaEstatistico = backStackEntry.toRoute()
                                MapaEstatisticoScreen(escolaId = rota.escolaId, onVoltar = { navController.popBackStack() })
                            }

                            composable<MapaAproveitamento> { backStackEntry ->
                                val rota: MapaAproveitamento = backStackEntry.toRoute()
                                MapaAproveitamentoScreen(escolaId = rota.escolaId)
                            }
                            
                            composable<MapaManual> {
                                MapaManualScreen(
                                    onTopBarActionsChange = { mapaManualActions = it },
                                    onAbrirPagamento = { navController.navigate(Payment) }
                                )
                            }

                            composable<Horario> { backStackEntry ->
                                val horario: Horario = backStackEntry.toRoute()
                                HorarioScreen(turmaId = horario.turmaId.toLongOrNull() ?: 0L)
                            }

                            composable<Presenca> { backStackEntry ->
                                val presenca: Presenca = backStackEntry.toRoute()
                                PresencaScreen(turmaId = presenca.turmaId, onTopBarActionsChange = { presencaActions = it })
                            }

                            composable<Exames> { backStackEntry ->
                                val exames: Exames = backStackEntry.toRoute()
                                val turmaIdLong = exames.turmaId.toLongOrNull() ?: 0L

                                val examesViewModel: com.ap.pautaa.main.ui.exames.ExamesViewModel = viewModel(
                                    factory = com.ap.pautaa.main.ui.exames.ExamesViewModel.Factory(
                                        application = context.applicationContext as android.app.Application,
                                        turmaId = turmaIdLong
                                    )
                                )

                                ExamesScreen(viewModel = examesViewModel)
                            }
                            
                            composable<Mapas> {
                                MapasScreen(
                                    trimestre = mapaTrimestre,
                                    abrirRegras = mapaAbrirRegras,
                                    onRegrasAbertas = { mapaAbrirRegras = false },
                                    onTopBarActionsChange = { actions ->
                                        mapasActions = actions.copy(
                                            onTrimestreChange = { novoTrimestre -> mapaTrimestre = novoTrimestre },
                                            onAbrirRegras = { mapaAbrirRegras = true }
                                        )
                                    },
                                    onAbrirPagamento = { navController.navigate(Payment) }
                                )
                            }

                            composable<MapaTurma> { backStackEntry ->
                                val mapaTurma: MapaTurma = backStackEntry.toRoute()

                                if (mapaTurma.salaId.isNotBlank()) {
                                    MapasOnlineScreen(
                                        salaId = mapaTurma.salaId,
                                        trimestre = mapaTrimestre,
                                        abrirRegras = mapaAbrirRegras,
                                        onRegrasAbertas = { mapaAbrirRegras = false },
                                        onTopBarActionsChange = { actions ->
                                            mapasActions = actions.copy(
                                                onTrimestreChange = { novoTrimestre -> mapaTrimestre = novoTrimestre },
                                                onAbrirRegras = { mapaAbrirRegras = true }
                                            )
                                        }
                                    )
                                } else {
                                    MapasScreen(
                                        turmaId = mapaTurma.turmaId,
                                        trimestre = mapaTrimestre,
                                        abrirRegras = mapaAbrirRegras,
                                        onRegrasAbertas = { mapaAbrirRegras = false },
                                        onTopBarActionsChange = { actions ->
                                            mapasActions = actions.copy(
                                                onTrimestreChange = { novoTrimestre -> mapaTrimestre = novoTrimestre },
                                                onAbrirRegras = { mapaAbrirRegras = true }
                                            )
                                        },
                                        onAbrirPagamento = { navController.navigate(Payment) }
                                    )
                                }
                            }

                            composable<AlunosDaTurma> { backStackEntry ->
                                val alunosRoute: AlunosDaTurma = backStackEntry.toRoute()

                                if (alunosRoute.salaId.isNotBlank()) {
                                    AlunosSalaOnlineScreen(
                                        salaId = alunosRoute.salaId,
                                        onAbrirLogin = { navController.navigate(Perfil) },
                                        onAbrirPagamento = { navController.navigate(Payment) },
                                        onTopBarActionsChange = { alunosActions = it }
                                    )
                                } else {
                                    AlunosScreen(
                                        turmaId = alunosRoute.turmaId.toLong(),
                                        alunoHelper = remember { AlunoHelper(context) },
                                        onTotalChange = { },
                                        onAbrirLogin = { navController.navigate(Perfil) },
                                        onAbrirPagamento = { navController.navigate(Payment) },
                                        onTopBarActionsChange = { alunosActions = it },
                                        onPresenca = {
                                            navController.navigate(Presenca(alunosRoute.turmaId))
                                        },
                                        onFinish = { navController.popBackStack() }
                                    )
                                }
                            }

                            composable<Pauta> { backStackEntry ->
                                val pauta: Pauta = backStackEntry.toRoute()
                                PautaScreen(
                                    turmaId = pauta.turmaId,
                                    onBack = { navController.popBackStack() },
                                    onAbrirLancarExames = { id -> navController.navigate(Exames(turmaId = id)) },
                                    onTopBarActionsChange = { pautaActions = it }
                                )
                            }

                            composable<Disciplinas> { backStackEntry ->
                                val disciplinasRoute: Disciplinas = backStackEntry.toRoute()

                                if (disciplinasRoute.salaId.isNotBlank()) {
                                    DisciplinasSalaOnlineScreen(
                                        salaId = disciplinasRoute.salaId,
                                        onAbrirDisciplina = { _, disciplinaNome, firestoreId ->
                                            navController.navigate(
                                                NotasOnline(
                                                    salaId = disciplinasRoute.salaId,
                                                    disciplinaFirestoreId = firestoreId,
                                                    disciplinaNome = disciplinaNome
                                                )
                                            )
                                        }
                                    )
                                } else {
                                    DisciplinasScreen(
                                        turmaId = disciplinasRoute.turmaId,
                                        onAdicionarDisciplina = { },
                                        onAbrirDisciplina = { disciplinaId, disciplinaNome ->
                                            navController.navigate(
                                                Notas(
                                                    turmaId = disciplinasRoute.turmaId,
                                                    disciplinaId = disciplinaId,
                                                    disciplinaNome = disciplinaNome
                                                )
                                            )
                                        },
                                        onMapas = {
                                            navController.navigate(MapaTurma(disciplinasRoute.turmaId))
                                        }
                                    )
                                }
                            }

                            composable<Notas> { backStackEntry ->
                                val notas: Notas = backStackEntry.toRoute()
                                NotasScreen(
                                    turmaId = notas.turmaId,
                                    disciplinaId = notas.disciplinaId,
                                    disciplinaNome = notas.disciplinaNome,
                                    onTopBarActionsChange = { notasActions = it },
                                    onExamesClick = { navController.navigate(Exames(notas.turmaId)) }
                                )
                            }

                            composable<NotasOnline> { backStackEntry ->
                                val notasOnline: NotasOnline = backStackEntry.toRoute()
                                NotasOnlineScreen(
                                    salaId = notasOnline.salaId,
                                    disciplinaFirestoreId = notasOnline.disciplinaFirestoreId,
                                    disciplinaNome = notasOnline.disciplinaNome,
                                    turmaNome = notasOnline.turmaNome,
                                    onTopBarActionsChange = { notasActions = it }
                                )
                            }

                            composable<Perfil> {
                                PerfilScreen(
                                    onLoginStateChange = { precisaLogin, modoCadastro ->
                                        perfilPrecisaLogin = precisaLogin
                                        perfilModoCadastro = modoCadastro
                                    },
                                    onNomeChange = { perfilNome = it },
                                    onFotoUrlChange = { novaUrl ->
                                        perfilFotoUrl = novaUrl
                                        PerfilFotoPrefs.guardar(context, novaUrl)
                                    },
                                    onScrollChange = { perfilRolado = it },
                                    onAbrirConfiguracoes = { navController.navigate(Configuracoes) },
                                    onAbrirTodosProfessores = { navController.navigate(TodosProfessores) },
                                    onAbrirProfessor = { professorId -> navController.navigate(PerfilProfessor(professorId)) },
                                    onAbrirSeguidores = { aba ->
                                        val meuUserId = FirebaseAuth.getInstance().currentUser?.uid
                                        if (meuUserId != null) {
                                            navController.navigate(Seguidores(userId = meuUserId, aba = aba))
                                        }
                                    }
                                )
                            }

                            composable<Configuracoes> {
                                ConfiguracoesScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenPublicProfile = { navController.navigate(ConfigPerfilPublico) },
                                    onOpenAcademicInfo = { navController.navigate(ConfigDadosPessoais) },
                                    onOpenSchoolWork = { navController.navigate(ConfigEscolaTrabalho) },
                                    onOpenService = { navController.navigate(ConfigServico) },
                                    onOpenAccount = { navController.navigate(ConfigConta) }
                                )
                            }

                            composable<ConfigPerfilPublico> {
                                PerfilPublicoScreen(onBack = { navController.popBackStack() })
                            }

                            composable<ConfigDadosPessoais> {
                                InformacoesAcademicasScreen(onBack = { navController.popBackStack() })
                            }

                            composable<ConfigEscolaTrabalho> {
                                EscolaTrabalhoScreen(
                                    onBack = { navController.popBackStack() },
                                    onEscolaAlterada = { novoNome -> escolaNome = novoNome }
                                )
                            }

                            composable<ConfigServico> {
                                ServicoScreen(onBack = { navController.popBackStack() })
                            }

                            composable<ConfigConta> {
                                ContaScreen(
                                    onBack = { navController.popBackStack() },
                                    onSessaoTerminada = {
                                        navController.navigate(Welcome) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable<TodosProfessores> {
                                TodosProfessoresScreen(
                                    onAbrirProfessor = { professorId -> navController.navigate(PerfilProfessor(professorId)) },
                                    onVoltar = { navController.popBackStack() },
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedContentScope = this
                                )
                            }

                            composable<PerfilProfessor> { backStackEntry ->
                                val perfilProfessor: PerfilProfessor = backStackEntry.toRoute()
                                PerfilProfessorScreen(
                                    professorId = perfilProfessor.professorId,
                                    onAbrirSeguidores = { aba -> navController.navigate(Seguidores(userId = perfilProfessor.professorId, aba = aba)) },
                                    onAbrirProfessor = { outroId -> navController.navigate(PerfilProfessor(outroId)) },
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedContentScope = this
                                )
                            }

                            composable<Seguidores> { backStackEntry ->
                                val seguidores: Seguidores = backStackEntry.toRoute()
                                SeguidoresScreen(
                                    userId = seguidores.userId,
                                    aba = seguidores.aba,
                                    onAbrirProfessor = { professorId -> navController.navigate(PerfilProfessor(professorId)) },
                                    onBack = { navController.popBackStack() },
                                    onTopBarActionsChange = { seguidoresActions = it },
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedContentScope = this
                                )
                            }

                            composable<Payment> {
                                com.ap.pautaa.payment.ui.PaymentScreen(onBack = { navController.popBackStack() })
                            }

                            composable<Notificacoes> {
                                NotificacoesScreen(
                                    onBack = { navController.popBackStack() },
                                    onAbrirProfessor = { professorId -> navController.navigate(PerfilProfessor(professorId)) },
                                    viewModel = notificacoesViewModel
                                )
                            }
                        }
                    }
                }
            }

            RestaurarBackupHost(
                viewModel = restaurarBackupViewModel,
                onConcluido = { turmasRestauradasVersion++ }
            )

            if (mostrarDialogoProRestaurar) {
                AlertDialog(
                    onDismissRequest = { mostrarDialogoProRestaurar = false },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    title = { Text(stringResource(R.string.dialogo_pro_titulo)) },
                    text = { Text(stringResource(R.string.dialogo_pro_texto)) },
                    confirmButton = {
                        Button(onClick = {
                            mostrarDialogoProRestaurar = false
                            navController.navigate(Payment)
                        }) {
                            Text(stringResource(R.string.btn_obter_pro))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { mostrarDialogoProRestaurar = false }) {
                            Text(stringResource(R.string.btn_cancelar))
                        }
                    }
                )
            }

            if (apoioTecnicoAberto) {
                ModalBottomSheet(onDismissRequest = { apoioTecnicoAberto = false }) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        Text(
                            text = stringResource(R.string.apoio_tecnico_titulo),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable {
                                    val intent = android.content.Intent(
                                        android.content.Intent.ACTION_DIAL,
                                        android.net.Uri.parse("tel:${context.getString(R.string.apoio_tecnico_num_ligar)}")
                                    )
                                    context.startActivity(intent)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Call, contentDescription = null)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(stringResource(R.string.apoio_tecnico_ligar), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(R.string.apoio_tecnico_num_ligar),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable {
                                    val intent = android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse("https://wa.me/258${context.getString(R.string.apoio_tecnico_num_whatsapp)}")
                                    )
                                    context.startActivity(intent)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(stringResource(R.string.apoio_tecnico_whatsapp), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(R.string.apoio_tecnico_num_whatsapp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }

            if (inAppUpdateManager != null) {
                InAppUpdateSnackbar(
                    visivel = inAppUpdateManager.downloadConcluido,
                    onReiniciar = { inAppUpdateManager.completarAtualizacao() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 72.dp)
                )
            }
        }
    }
}

@Composable
private fun AppBottomBar(
    navController: NavHostController,
    currentDestination: NavDestination?,
    perfilFotoUrl: String = ""
) {
    NavigationBar(
        windowInsets = WindowInsets.navigationBars,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp
    ) {
        bottomNavItems.forEach { item ->
            val selected = currentDestination?.hierarchy?.any {
                it.hasRoute(item.routeClass)
            } == true
            val ehPerfil = item.routeClass == Perfil::class
            val itemLabel = stringResource(item.labelResId)

            NavigationBarItem(
                selected = selected,
                onClick = {
                    navController.navigate(item.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = {
                    if (ehPerfil && perfilFotoUrl.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(perfilFotoUrl)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .build(),
                            contentDescription = itemLabel,
                            contentScale = ContentScale.Crop,
                            error = rememberVectorPainter(item.icon),
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .then(
                                    if (selected) {
                                        Modifier.border(
                                            1.5.dp,
                                            MaterialTheme.colorScheme.onSurface,
                                            CircleShape
                                        )
                                    } else Modifier
                                )
                        )
                    } else {
                        Icon(item.icon, contentDescription = itemLabel)
                    }
                },
                label = { Text(itemLabel) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.background,
                    selectedIconColor = MaterialTheme.colorScheme.onSurface,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

/**
 * Objeto público de leitura e escrita da foto de perfil.
 */
object PerfilFotoPrefs {
    private const val PREFS = "perfil_foto_prefs"
    private const val CHAVE_URL = "perfil_foto_url"

    fun ler(context: android.content.Context): String {
        return context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .getString(CHAVE_URL, "") ?: ""
    }

    fun guardar(context: android.content.Context, url: String) {
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit()
            .putString(CHAVE_URL, url)
            .apply()
    }
}
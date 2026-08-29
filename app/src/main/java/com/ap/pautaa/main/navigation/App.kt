package com.ap.pautaa.main.navigation
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.runtime.LaunchedEffect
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
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.BackupManager
import com.ap.pautaa.main.ui.alunos.AlunosScreen
import com.ap.pautaa.main.ui.disciplinas.DisciplinasScreen
import com.ap.pautaa.main.ui.exames.ExamesScreen
import com.ap.pautaa.main.ui.home.HomeScreen
import com.ap.pautaa.main.ui.horario.HorarioScreen
import com.ap.pautaa.main.ui.notas.NotasScreen
import com.ap.pautaa.main.ui.pauta.PautaScreen
import com.ap.pautaa.main.ui.perfil.PerfilScreen
import com.ap.pautaa.main.ui.mapas.MapasScreen
import com.ap.pautaa.main.ui.mapamanual.MapaManualScreen
import com.ap.pautaa.main.ui.mapamanual.MapaManualTopBarActions
import com.ap.pautaa.main.ui.presenca.PresencaScreen
import com.ap.pautaa.escola.EscolaScreen
import com.ap.pautaa.escola.mapas.MapaEstatisticoScreen
import com.ap.pautaa.escola.mapas.MapaAproveitamentoScreen
import com.ap.pautaa.main.ui.configuracoes.ConfiguracoesScreen
import com.ap.pautaa.main.ui.professores.TodosProfessoresScreen
import com.ap.pautaa.main.ui.professores.PerfilProfessorScreen
import com.ap.pautaa.main.ui.seguidores.SeguidoresScreen
import com.ap.pautaa.main.ui.notificacoes.NotificacoesScreen
import com.google.firebase.auth.FirebaseAuth
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.ap.pautaa.main.theme.AppTheme
import com.ap.pautaa.main.theme.AppSettings
import com.ap.pautaa.main.theme.ThemeMode
import com.ap.pautaa.main.theme.TemaPrefs
import com.ap.pautaa.main.ui.configuracoes.PerfilPublicoScreen
import com.ap.pautaa.main.ui.configuracoes.InfoContactoScreen
import com.ap.pautaa.main.ui.configuracoes.DadosPessoaisScreen
import com.ap.pautaa.main.ui.configuracoes.EscolaTrabalhoScreen
import com.ap.pautaa.main.ui.configuracoes.ContaScreen
import androidx.compose.foundation.isSystemInDarkTheme

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
fun App(professorIdNotificacao: String? = null) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // Clique em "Ver perfil" na notificação de novo seguidor: navega assim
    // que o NavHost estiver pronto (onCreate) ou sempre que o valor mudar
    // (app já aberta, notificação tocada de novo — ver onNewIntent em
    // MainActivity).
    LaunchedEffect(professorIdNotificacao) {
        if (professorIdNotificacao != null) {
            navController.navigate(PerfilProfessor(professorIdNotificacao))
        }
    }

    // Topbar fixa: não esconde ao rolar o conteúdo, só muda de cor/elevação
    // quando há conteúdo por baixo dela.
    val topBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val isPerfil = currentDestination?.hasRoute<Perfil>() == true
    val isNotificacoes = currentDestination?.hasRoute<Notificacoes>() == true
    // Configurações e os seus sub-ecrãs (Perfil Público, Info Contacto,
    // Dados Pessoais, Escola e Trabalho, Conta) — sem bottom navigation,
    // tal como Notificações.
    val isConfigOuSub = currentDestination?.hasRoute<Configuracoes>() == true ||
            currentDestination?.hasRoute<ConfigPerfilPublico>() == true ||
            currentDestination?.hasRoute<ConfigInfoContacto>() == true ||
            currentDestination?.hasRoute<ConfigDadosPessoais>() == true ||
            currentDestination?.hasRoute<ConfigEscolaTrabalho>() == true ||
            currentDestination?.hasRoute<ConfigConta>() == true
    // Todos os Professores tem a sua própria TopAppBar (com o input de
    // busca M3) — esconde a AppTopBar global, tal como Configurações e
    // Notificações. Perfil de Professor (o "Amigo") usa a AppTopBar e a
    // bottom navigation normalmente, como qualquer outro ecrã do grafo.
    val isTodosProfessores = currentDestination?.hasRoute<TodosProfessores>() == true

    var perfilPrecisaLogin by remember {
        mutableStateOf(FirebaseAuth.getInstance().currentUser == null)
    }
    var perfilModoCadastro by remember { mutableStateOf(false) }
    var perfilNome by remember { mutableStateOf("") }
    var perfilFotoUrl by remember { mutableStateOf("") }
    var perfilRolado by remember { mutableStateOf(false) }

    val context = LocalContext.current

    // Inicializar uma vez — carrega o modo guardado (claro/escuro/sistema)
    AppSettings.inicializar(context)

    // Resolve se a app fica escura ou clara consoante a preferência
    val sistemaEscuro = isSystemInDarkTheme()
    val temaEscuro = when (AppSettings.temaModo) {
        ThemeMode.CLARO  -> false
        ThemeMode.ESCURO -> true
        ThemeMode.SISTEMA -> sistemaEscuro
    }

    var perfilCorTema by remember {
        mutableStateOf(
            TemaPrefs.ler(
                context,
                com.ap.pautaa.main.ui.perfil.CoresTemaPerfil.first()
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

    // Trimestre selecionado nas telas de Mapas do trimestre — controlado
    // pelo dropdown na AppTopBar (o MapasScreen não desenha mais tabs
    // próprias, só mostra o conteúdo do trimestre recebido aqui).
    var mapaTrimestre by remember { mutableStateOf(1) }

    // A engrenagem da AppTopBar, nas telas de Mapas do trimestre, abre o
    // dialog de "Regras de avaliação da turma" que vivia antes na topbar
    // própria do MapasScreen (removida — ver MapasScreen.kt).
    var mapaAbrirRegras by remember { mutableStateOf(false) }

    // Nome da escola — lido do EscolaHelper ao arrancar e atualizado quando
    // o utilizador o altera em Configurações > Escola e Trabalho. Vazio
    // quando não há escola configurada, para a TopBar mostrar a saudação
    // dinâmica (Bom dia/Boa tarde/Boa noite) em vez de um nome fictício.
    var escolaNome by remember {
        mutableStateOf(
            com.ap.pautaa.EscolaHelper(context).getNomeEscola().orEmpty()
        )
    }

    // Menu dos "3 pontinhos" na Home (Restaurar turmas / Apoio técnico) e o
    // bottom sheet de apoio técnico que ele abre — vivem aqui porque
    // precisam de desenhar por cima da Scaffold inteira.
    var menuHomeAberto by remember { mutableStateOf(false) }
    var apoioTecnicoAberto by remember { mutableStateOf(false) }

    val backupManager = remember {
        BackupManager(
            context = context,
            appDatabase = AppDatabase.getDatabase(context),
            alunoHelper = AlunoHelper(context)
        )
    }

    AppTheme(darkTheme = temaEscuro, accentColor = perfilCorTema) {
        Scaffold(
            modifier = Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (!isTodosProfessores) {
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
                            onMenuEscola = { menuHomeAberto = true },
                            onAbrirConfiguracoes = {
                                navController.navigate(Configuracoes)
                            },
                            onAbrirNotificacoes = {
                                navController.navigate(Notificacoes)
                            },
                            mapasActions = mapasActions,
                            presencaActions = presencaActions,
                            mapaManualActions = mapaManualActions
                        )
                        DropdownMenu(
                            expanded = menuHomeAberto,
                            onDismissRequest = { menuHomeAberto = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Restaurar turmas") },
                                leadingIcon = { Icon(Icons.Default.Restore, contentDescription = null) },
                                onClick = {
                                    menuHomeAberto = false
                                    backupManager.mostrarDialogoRestaurar()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Apoio técnico") },
                                leadingIcon = { Icon(Icons.Default.HelpOutline, contentDescription = null) },
                                onClick = {
                                    menuHomeAberto = false
                                    apoioTecnicoAberto = true
                                }
                            )
                        }
                    }
                }
            },
            bottomBar = {
                if (!(isPerfil && perfilPrecisaLogin) && !isNotificacoes && !isConfigOuSub &&
                    !isTodosProfessores
                ) {
                    AppBottomBar(navController, currentDestination)
                }
            }
        ) { paddingValues ->

            Box(
                modifier = if (isPerfil && perfilPrecisaLogin) {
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
                // SharedTransitionLayout envolve o NavHost inteiro para permitir
                // que a foto + nome do professor "voem" suavemente do card na
                // lista (TodosProfessoresScreen / carrossel de ativos) até o
                // cabeçalho do perfil (PerfilProfessorScreen) ao navegar —
                // em vez de trocar de tela de forma abrupta.
                SharedTransitionLayout {
                    NavHost(
                        navController = navController,
                        startDestination = Home,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<Home> {
                            HomeScreen(
                                escolaNome = escolaNome,
                                onEntrarNaTurma = {
                                    navController.navigate(Escola)
                                },
                                onCriarNaEscola = {
                                    navController.navigate(Escola)
                                },
                                onCriarLocalmente = {
                                    navController.navigate(Escola)
                                },
                                onDisciplina = { turma ->
                                    navController.navigate(
                                        Disciplinas(turma.id.toString())
                                    )
                                },
                                onAlunos = { turma ->
                                    navController.navigate(
                                        AlunosDaTurma(turma.id.toString())
                                    )
                                },
                                onPauta = { turma ->
                                    navController.navigate(
                                        Pauta(turma.id.toString())
                                    )
                                },
                                onPresenca = { turma ->
                                    navController.navigate(
                                        Presenca(turma.id.toString())
                                    )
                                },
                                onExames = { turma ->
                                    navController.navigate(
                                        Exames(turma.id.toString())
                                    )
                                },
                                onMapas = { turma ->
                                    navController.navigate(
                                        MapaTurma(turma.id.toString())
                                    )
                                },
                                onHorario = { turma ->
                                    navController.navigate(
                                        Horario(turma.id.toString())
                                    )
                                }
                            )
                        }

                        composable<Escola> {
                            EscolaScreen(
                                onAbrirTurma = { turmaId, _, _ ->
                                    navController.navigate(Disciplinas(turmaId))
                                },
                                onAbrirPerfilProfessor = { professorId, souEu ->
                                    if (souEu) {
                                        navController.navigate(Perfil)
                                    } else {
                                        navController.navigate(PerfilProfessor(professorId))
                                    }
                                },
                                onAbrirListaCredenciais = { _, _ ->
                                    // TODO: ligar à tela/lista de credenciais de
                                    // professores quando essa rota existir no NavHost.
                                },
                                onAbrirMapaEstatistico = { escolaId ->
                                    navController.navigate(MapaEstatistico(escolaId))
                                },
                                onAbrirMapaAproveitamento = { escolaId ->
                                    navController.navigate(MapaAproveitamento(escolaId))
                                },
                                verificarStatusProEExecutar = { acao ->
                                    // TODO: ligar ao ProDelegate real do projeto
                                    // (com.ap.pautaa.bottomnavapp.fragments.home.ProDelegate)
                                    acao()
                                },
                                onTopBarActionsChange = {
                                    escolaActions = it
                                }
                            )
                        }

                        composable<MapaEstatistico> { backStackEntry ->
                            val rota: MapaEstatistico = backStackEntry.toRoute()
                            MapaEstatisticoScreen(
                                escolaId = rota.escolaId,
                                onVoltar = { navController.popBackStack() }
                            )
                        }

                        composable<MapaAproveitamento> { backStackEntry ->
                            val rota: MapaAproveitamento = backStackEntry.toRoute()
                            MapaAproveitamentoScreen(
                                escolaId = rota.escolaId,
                                onVoltar = { navController.popBackStack() }
                            )
                        }

                        composable<MapaManual> {
                            MapaManualScreen(
                                onTopBarActionsChange = { mapaManualActions = it }
                            )
                        }

                        composable<Horario> { backStackEntry ->
                            val horario: Horario = backStackEntry.toRoute()
                            HorarioScreen(turmaId = horario.turmaId)
                        }

                        composable<Presenca> { backStackEntry ->
                            val presenca: Presenca = backStackEntry.toRoute()
                            PresencaScreen(
                                turmaId = presenca.turmaId,
                                onTopBarActionsChange = { presencaActions = it }
                            )
                        }

                        composable<Exames> { backStackEntry ->
                            val exames: Exames = backStackEntry.toRoute()
                            ExamesScreen(turmaId = exames.turmaId)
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
                                }
                            )
                        }

                        composable<MapaTurma> { backStackEntry ->
                            val mapaTurma: MapaTurma = backStackEntry.toRoute()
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
                                }
                            )
                        }

                        composable<AlunosDaTurma> { backStackEntry ->
                            val alunos: AlunosDaTurma = backStackEntry.toRoute()
                            val turmaIdLong = alunos.turmaId.toLong()

                            AlunosScreen(
                                turmaId = turmaIdLong,
                                alunoHelper = remember { com.ap.pautaa.AlunoHelper(context) },
                                onTotalChange = { /* total de alunos, se precisar exibir em algum lugar */ },
                                onTopBarActionsChange = {
                                    alunosActions = it
                                },
                                onImportPhoto = { onResultado ->
                                    val activity = context as androidx.fragment.app.FragmentActivity
                                    com.ap.pautaa.foto.DialogImportarFoto.newInstance(
                                        turmaIdLong,
                                        object : com.ap.pautaa.foto.DialogImportarFoto.ImportListener {
                                            override fun onNomesImportados(nomes: List<String>) {
                                                onResultado(nomes.map { it to "" })
                                            }
                                            override fun onNomesComGeneroImportados(
                                                nomes: List<Pair<String, String>>
                                            ) {
                                                onResultado(nomes)
                                            }
                                        }
                                    ).apply {
                                        onAbrirPagamento = {
                                            navController.navigate(Payment)
                                        }
                                        onAbrirLogin = {
                                            navController.navigate(Perfil)
                                        }
                                    }.show(activity.supportFragmentManager, "DialogImportarFoto")
                                },
                                onFinish = {
                                    navController.popBackStack()
                                }
                            )
                        }

                        // ALTERADO SOMENTE ESTE BLOCO
                        composable<Pauta> { backStackEntry ->
                            val pauta: Pauta = backStackEntry.toRoute()

                            PautaScreen(
                                turmaId = pauta.turmaId,
                                onBack = {
                                    navController.popBackStack()
                                },
                                onTopBarActionsChange = {
                                    pautaActions = it
                                }
                            )
                        }

                        composable<Disciplinas> { backStackEntry ->
                            val disciplinas: Disciplinas = backStackEntry.toRoute()

                            DisciplinasScreen(
                                turmaId = disciplinas.turmaId,
                                onAdicionarDisciplina = { nova ->
                                    /* nova.nome, nova.professor,
                                       nova.cargaHoraria, nova.detalhes —
                                       ligar ao Firestore/Room aqui */
                                },
                                onAbrirDisciplina = { disciplinaId, disciplinaNome ->
                                    navController.navigate(
                                        Notas(
                                            disciplinas.turmaId,
                                            disciplinaId,
                                            disciplinaNome
                                        )
                                    )
                                }
                            )
                        }

                        composable<Notas> { backStackEntry ->
                            val notas: Notas = backStackEntry.toRoute()

                            NotasScreen(
                                turmaId = notas.turmaId,
                                disciplinaId = notas.disciplinaId,
                                disciplinaNome = notas.disciplinaNome,
                                onTopBarActionsChange = {
                                    notasActions = it
                                }
                            )
                        }

                        composable<Perfil> {
                            PerfilScreen(
                                onLoginStateChange = { precisaLogin, modoCadastro ->
                                    perfilPrecisaLogin = precisaLogin
                                    perfilModoCadastro = modoCadastro
                                },
                                onNomeChange = {
                                    perfilNome = it
                                },
                                onFotoUrlChange = {
                                    perfilFotoUrl = it
                                },
                                onScrollChange = {
                                    perfilRolado = it
                                },
                                onAbrirConfiguracoes = {
                                    navController.navigate(Configuracoes)
                                },
                                onAbrirTodosProfessores = {
                                    navController.navigate(TodosProfessores)
                                },
                                onAbrirProfessor = { professorId ->
                                    navController.navigate(PerfilProfessor(professorId))
                                },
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
                                onOpenContactInfo   = { navController.navigate(ConfigInfoContacto) },
                                onOpenPersonalData  = { navController.navigate(ConfigDadosPessoais) },
                                onOpenSchoolWork    = { navController.navigate(ConfigEscolaTrabalho) },
                                onOpenAccount       = { navController.navigate(ConfigConta) }
                            )
                        }

                        composable<ConfigPerfilPublico> {
                            PerfilPublicoScreen(onBack = { navController.popBackStack() })
                        }

                        composable<ConfigInfoContacto> {
                            InfoContactoScreen(onBack = { navController.popBackStack() })
                        }

                        composable<ConfigDadosPessoais> {
                            DadosPessoaisScreen(onBack = { navController.popBackStack() })
                        }

                        composable<ConfigEscolaTrabalho> {
                            EscolaTrabalhoScreen(
                                onBack = { navController.popBackStack() },
                                onEscolaAlterada = { novoNome -> escolaNome = novoNome }
                            )
                        }

                        composable<ConfigConta> {
                            ContaScreen(
                                onBack = { navController.popBackStack() },
                                onSessaoTerminada = {
                                    // Volta ao topo da pilha (rota Perfil), onde o
                                    // PerfilViewModel já reage ao signOut() sozinho
                                    // e passa a mostrar LoginScreen.
                                    navController.popBackStack(Perfil, inclusive = false)
                                }
                            )
                        }

                        composable<TodosProfessores> {
                            TodosProfessoresScreen(
                                onAbrirProfessor = { professorId ->
                                    navController.navigate(PerfilProfessor(professorId))
                                },
                                onVoltar = { navController.popBackStack() },
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedContentScope = this
                            )
                        }

                        composable<PerfilProfessor> { backStackEntry ->
                            val perfilProfessor: PerfilProfessor = backStackEntry.toRoute()
                            PerfilProfessorScreen(
                                professorId = perfilProfessor.professorId,
                                onAbrirSeguidores = { aba ->
                                    navController.navigate(
                                        Seguidores(userId = perfilProfessor.professorId, aba = aba)
                                    )
                                },
                                onAbrirProfessor = { outroId ->
                                    navController.navigate(PerfilProfessor(outroId))
                                },
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedContentScope = this
                            )
                        }

                        composable<Seguidores> { backStackEntry ->
                            val seguidores: Seguidores = backStackEntry.toRoute()
                            SeguidoresScreen(
                                userId = seguidores.userId,
                                aba = seguidores.aba,
                                onAbrirProfessor = { professorId ->
                                    navController.navigate(PerfilProfessor(professorId))
                                },
                                onBack = { navController.popBackStack() },
                                onTopBarActionsChange = { seguidoresActions = it },
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedContentScope = this
                            )
                        }

                        composable<Payment> {
                            com.ap.pautaa.payment.ui.PaymentScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<Notificacoes> {
                            NotificacoesScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }

        if (apoioTecnicoAberto) {
            ModalBottomSheet(onDismissRequest = { apoioTecnicoAberto = false }) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text(
                        text = "Apoio técnico",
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
                                    android.net.Uri.parse("tel:849431020")
                                )
                                context.startActivity(intent)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null)
                        androidx.compose.foundation.layout.Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Ligar", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "849431020",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable {
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://wa.me/258879431020")
                                )
                                context.startActivity(intent)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                        androidx.compose.foundation.layout.Spacer(Modifier.width(12.dp))
                        Column {
                            Text("WhatsApp", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "879431020",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun AppBottomBar(
    navController: NavHostController,
    currentDestination: NavDestination?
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

            NavigationBarItem(
                selected = selected,
                onClick = {
                    navController.navigate(item.route) {
                        popUpTo(
                            navController.graph.findStartDestination().id
                        ) {
                            saveState = false
                            inclusive = true
                        }

                        launchSingleTop = true
                        restoreState = false
                    }
                },
                icon = {
                    Icon(
                        item.icon,
                        contentDescription = item.label
                    )
                },
                label = {
                    Text(item.label)
                },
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
package com.ap.pautaa.main.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.ap.pautaa.main.ui.alunos.AlunosScreen
import com.ap.pautaa.main.ui.disciplinas.DisciplinasScreen
import com.ap.pautaa.main.ui.exames.ExamesScreen
import com.ap.pautaa.main.ui.home.HomeScreen
import com.ap.pautaa.main.ui.horario.HorarioScreen
import com.ap.pautaa.main.ui.notas.NotasScreen
import com.ap.pautaa.main.ui.pauta.PautaScreen
import com.ap.pautaa.main.ui.perfil.PerfilScreen
import com.ap.pautaa.main.ui.mapas.MapasScreen
import com.ap.pautaa.main.ui.presenca.PresencaScreen
import com.ap.pautaa.main.ui.turmas.TurmasScreen
import com.google.firebase.auth.FirebaseAuth
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.ap.pautaa.main.theme.AppTheme
import com.ap.pautaa.main.theme.TemaPrefs

@Composable
fun App() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isPerfil = currentDestination?.hasRoute<Perfil>() == true

    // O Perfil informa ao App quando está no fluxo de autenticação. Assim,
    // durante Login/Criar conta, a Bottom Navigation e o container arredondado
    // da área principal desaparecem completamente.
    var perfilPrecisaLogin by remember {
        mutableStateOf(FirebaseAuth.getInstance().currentUser == null)
    }
    var perfilModoCadastro by remember { mutableStateOf(false) }
    var perfilNome by remember { mutableStateOf("") }
    var perfilFotoUrl by remember { mutableStateOf("") }
    var perfilRolado by remember { mutableStateOf(false) }

    // Cor de tema escolhida na pílula do Perfil: lida do disco uma única
    // vez ao arrancar (TemaPrefs) e reaplicada de imediato ao AppTheme lá
    // em baixo — é isso que faz a escolha trocar o tema da app inteira,
    // não só a pílula. Cada toque numa cor nova também persiste, para a
    // escolha sobreviver a reinícios da app.
    val context = LocalContext.current
    var perfilCorTema by remember {
        mutableStateOf(TemaPrefs.ler(context, com.ap.pautaa.main.ui.perfil.CoresTemaPerfil.first()))
    }

    // Estado da busca de alunos vive aqui porque é lido pela TopBar (campo
    // de pesquisa) e pela AlunosScreen (filtro da lista) ao mesmo tempo.
    var buscaAluno by remember { mutableStateOf("") }
    val isAlunos = currentDestination?.hasRoute<Alunos>() == true ||
        currentDestination?.hasRoute<AlunosDaTurma>() == true
    if (!isAlunos && buscaAluno.isNotEmpty()) {
        // Sai da tela de Alunos com texto pendente: limpa para a próxima
        // visita começar sempre do zero, igual às outras abas raiz.
        buscaAluno = ""
    }

    // Ações da TopBar específicas de Notas (Lançamento Rápido/Exportar):
    // a própria NotasScreen preenche isto via callback; a TopBar só lê.
    var notasActions by remember { mutableStateOf(NotasTopBarActions()) }

    // A partir daqui, MaterialTheme.colorScheme já reflete a cor escolhida
    // na pílula do Perfil (primary/secondary/containers derivados dela) —
    // ver aplicarCorDeTema em main/theme/Theme.kt.
    AppTheme(accentColor = perfilCorTema) {
    Scaffold(
        // Camada externa (status bar, moldura lateral, navigation bar do
        // sistema) usa a mesma cor da TopBar/BottomBar (surfaceContainerHigh),
        // para tudo ficar num único tom por trás do Main Content Container.
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        // A janela inteira fica disponível. TopAppBar e NavigationBar
        // tratam os próprios insets do sistema.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AppTopBar(
                navController = navController,
                currentDestination = currentDestination,
                buscaAlunoTexto = buscaAluno,
                onBuscaAlunoChange = { buscaAluno = it },
                notasActions = notasActions,
                perfilPrecisaLogin = isPerfil && perfilPrecisaLogin,
                perfilModoCadastro = perfilModoCadastro,
                perfilNome = perfilNome,
                perfilFotoUrl = perfilFotoUrl,
                perfilRolado = perfilRolado,
                perfilCorTema = perfilCorTema,
                onPerfilCorTemaChange = { novaCor ->
            composable<Pauta> { backStackEntry ->
                val pauta: Pauta = backStackEntry.toRoute()
                PautaScreen(
                    turmaId = pauta.turmaId,
                    onBack = { navController.popBackStack() }
                )
            }
            if (!(isPerfil && perfilPrecisaLogin)) {
                AppBottomBar(navController, currentDestination)
            }
        }
    ) { paddingValues ->
        // Main Content Container (Material 3 Expressive): não ocupa a
        // largura toda — só padding horizontal, deixando o
        // surfaceContainerHigh do Scaffold como moldura lateral. Cantos
        // arredondados só no topo; embaixo fica quadrado e encostado na
        // BottomBar, sem espaço vertical entre eles — por isso só há
        // padding(paddingValues) (top/bottom, vindo da TopBar/BottomBar) e
        // padding horizontal extra, nunca padding vertical extra.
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
        NavHost(
            navController = navController,
            startDestination = Home,
            modifier = Modifier.fillMaxSize()
        ) {
            composable<Home> {
                HomeScreen(
                    onEntrarNaTurma = { navController.navigate(Turmas) },
                    onCriarNaEscola = { navController.navigate(Turmas) },
                    onCriarLocalmente = { navController.navigate(Turmas) },
                    onDisciplina = { turma -> navController.navigate(Disciplinas(turma.id.toString())) },
                    onAlunos = { turma -> navController.navigate(AlunosDaTurma(turma.id.toString())) },
                    onPauta = { turma -> navController.navigate(Pauta(turma.id.toString())) },
                    onPresenca = { turma -> navController.navigate(Presenca(turma.id.toString())) },
                    onExames = { turma -> navController.navigate(Exames(turma.id.toString())) },
                    onMapas = { turma -> navController.navigate(MapaTurma(turma.id.toString())) },
                    onHorario = { turma -> navController.navigate(Horario(turma.id.toString())) }
                )
            }
            composable<Turmas> {
                TurmasScreen(
                    onCriarTurma = { navController.navigate(Turmas) },
                    onAbrirTurma = { turmaId -> navController.navigate(Disciplinas(turmaId)) },
                    onAbrirAlunos = { navController.navigate(Alunos) }
                )
            }
            composable<Alunos> {
                AlunosScreen(
                    buscaTexto = buscaAluno,
                    onAdicionarAluno = { /* abrir formulário de novo aluno */ },
                    onUsarFoto = { /* abrir câmara/galeria para reconhecimento via Gemini */ },
                    onAbrirMenuAluno = { /* abrir menu de opções do aluno (editar, remover, ...) */ }
                )
            }
            composable<Mapas> {
                MapasScreen()
            }
            composable<Horario> { backStackEntry ->
                val horario: Horario = backStackEntry.toRoute()
                HorarioScreen(turmaId = horario.turmaId)
            }
            composable<Presenca> { backStackEntry ->
                val presenca: Presenca = backStackEntry.toRoute()
                PresencaScreen(turmaId = presenca.turmaId)
            }
            composable<Exames> { backStackEntry ->
                val exames: Exames = backStackEntry.toRoute()
                ExamesScreen(turmaId = exames.turmaId)
            }
            composable<MapaTurma> { backStackEntry ->
                val mapaTurma: MapaTurma = backStackEntry.toRoute()
                MapasScreen(turmaId = mapaTurma.turmaId)
            }
            composable<AlunosDaTurma> { backStackEntry ->
                val alunos: AlunosDaTurma = backStackEntry.toRoute()
                AlunosScreen(
                    turmaId = alunos.turmaId,
                    buscaTexto = buscaAluno,
                    onAdicionarAluno = { /* abrir formulário de novo aluno */ },
                    onUsarFoto = { /* abrir câmara/galeria para reconhecimento via Gemini */ },
                    onAbrirMenuAluno = { /* abrir menu de opções do aluno (editar, remover, ...) */ }
                )
            }
            composable<Pauta> { backStackEntry ->
                val pauta: Pauta = backStackEntry.toRoute()
                PautaScreen(
                    turmaId = pauta.turmaId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable<Disciplinas> { backStackEntry ->
                val disciplinas: Disciplinas = backStackEntry.toRoute()
                DisciplinasScreen(
                    turmaId = disciplinas.turmaId,
                    onAdicionarDisciplina = { nova -> /* nova.nome, nova.professor, nova.cargaHoraria, nova.detalhes — ligar ao Firestore/Room aqui */ },
                    onAbrirDisciplina = { disciplinaId, disciplinaNome ->
                        navController.navigate(Notas(disciplinas.turmaId, disciplinaId, disciplinaNome))
                    }
                )
            }
            composable<Notas> { backStackEntry ->
                val notas: Notas = backStackEntry.toRoute()
                NotasScreen(
                    turmaId = notas.turmaId,
                    disciplinaId = notas.disciplinaId,
                    disciplinaNome = notas.disciplinaNome,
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
                    onFotoUrlChange = { perfilFotoUrl = it },
                    onScrollChange = { perfilRolado = it },
                    onAbrirConfiguracoes = {
                        // Ligar à tela de configurações quando a rota estiver disponível.
                    }
                )
            }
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
    // windowInsets = a própria altura da navigation bar do sistema (em vez
    // do padding automático do NavigationBarDefaults) para que o
    // containerColor pinte também por trás dela — é isso que faz a
    // navigation bar do sistema ficar com a mesma cor da BottomBar em vez
    // de transparente/escura (ver enableEdgeToEdge com SystemBarStyle
    // transparente na MainActivity).
    NavigationBar(
        windowInsets = WindowInsets.navigationBars,
        // Mesma cor da TopAppBar (surfaceContainerHigh), para que status bar,
        // topo, bottom navigation e a barra de navegação do sistema fiquem
        // todos com o mesmo tom, sem costura visível entre eles.
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp
    ) {
        bottomNavItems.forEach { item ->
            val selected = currentDestination?.hierarchy?.any {
                it.route == item.route
            } == true

            // Nenhum separador restaura estado: ao tocar em Home, Escola,
            // Mapas ou Perfil, a tela correspondente aparece sempre do zero
            // (topo, sem scroll ou seleção anterior), independentemente de
            // onde o utilizador estava antes. O popUpTo inclusive limpa a
            // entrada anterior dessa aba do stack antes de recriá-la.
            NavigationBarItem(
                selected = selected,
                onClick = {
                    navController.navigate(item.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = false
                            inclusive = true
                        }
                        launchSingleTop = true
                        restoreState = false
                    }
                },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label) },
                colors = NavigationBarItemDefaults.colors(
                    // Pílula do item selecionado: precisa de contraste real
                    // contra o containerColor da barra (surfaceContainerHigh),
                    // por isso usa "background" (o tom mais claro do tema) em
                    // vez de secondaryContainer — que ficaria pouco visível
                    // sobre surfaceContainerHigh. Ícone/texto do item
                    // selecionado usam onSurface para não ficarem apagados
                    // dentro da pílula clara.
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

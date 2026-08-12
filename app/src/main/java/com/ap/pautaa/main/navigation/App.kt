package com.ap.pautaa.main.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp

@Composable
fun App() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // A janela inteira fica disponível. TopAppBar e NavigationBar
        // tratam os próprios insets do sistema.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AppTopBar(
                navController = navController,
                currentDestination = currentDestination
            )
        },
        bottomBar = {
            AppBottomBar(navController, currentDestination)
        }
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = Home,
            modifier = Modifier.padding(paddingValues)
        ) {
            composable<Home> {
                HomeScreen(
                    onEntrarNaTurma = { navController.navigate(Turmas) },
                    onCriarNaEscola = { navController.navigate(Turmas) },
                    onCriarLocalmente = { navController.navigate(Turmas) },
                    onDisciplina = { turma -> navController.navigate(Disciplinas(turma.id)) },
                    onAlunos = { turma -> navController.navigate(AlunosDaTurma(turma.id)) },
                    onPauta = { turma -> navController.navigate(Pauta(turma.id)) },
                    onPresenca = { turma -> navController.navigate(Presenca(turma.id)) },
                    onExames = { turma -> navController.navigate(Exames(turma.id)) },
                    onMapas = { turma -> navController.navigate(MapaTurma(turma.id)) },
                    onHorario = { turma -> navController.navigate(Horario(turma.id)) }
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
                    onAdicionarAluno = { /* abrir formulário de novo aluno */ },
                    onUsarFoto = { /* abrir câmara/galeria para reconhecimento via Gemini */ }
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
                    onAdicionarAluno = { /* abrir formulário de novo aluno */ },
                    onUsarFoto = { /* abrir câmara/galeria para reconhecimento via Gemini */ }
                )
            }
            composable<Pauta> { backStackEntry ->
                val pauta: Pauta = backStackEntry.toRoute()
                PautaScreen(turmaId = pauta.turmaId) { disciplinaId ->
                    navController.navigate(Notas(pauta.turmaId, disciplinaId))
                }
            }
            composable<Disciplinas> { backStackEntry ->
                val disciplinas: Disciplinas = backStackEntry.toRoute()
                DisciplinasScreen(
                    turmaId = disciplinas.turmaId,
                    onAdicionarDisciplina = { nova -> /* nova.nome, nova.professor, nova.cargaHoraria, nova.detalhes — ligar ao Firestore/Room aqui */ },
                    onAbrirDisciplina = { disciplinaId ->
                        navController.navigate(Notas(disciplinas.turmaId, disciplinaId))
                    }
                )
            }
            composable<Notas> { backStackEntry ->
                val notas: Notas = backStackEntry.toRoute()
                NotasScreen(
                    turmaId = notas.turmaId,
                    disciplinaId = notas.disciplinaId
                )
            }
            composable<Perfil> {
                PerfilScreen()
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
        windowInsets = NavigationBarDefaults.windowInsets,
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
                label = { Text(item.label) }
            )
        }
    }
}

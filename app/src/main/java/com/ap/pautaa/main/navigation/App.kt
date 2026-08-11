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
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.ap.pautaa.main.ui.alunos.AlunosScreen
import com.ap.pautaa.main.ui.disciplinas.DisciplinasScreen
import com.ap.pautaa.main.ui.home.HomeScreen
import com.ap.pautaa.main.ui.notas.NotasScreen
import com.ap.pautaa.main.ui.mapas.MapasScreen
import com.ap.pautaa.main.ui.pauta.PautaScreen
import com.ap.pautaa.main.ui.perfil.PerfilScreen
import com.ap.pautaa.main.ui.turma.TurmaScreen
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
            if (currentDestination?.hasRoute<Alunos>() != true && currentDestination?.hasRoute<AlunosDaTurma>() != true) {
                AppTopBar(
                    navController = navController,
                    currentDestination = currentDestination
                )
            }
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
                    onCriarTurma = { navController.navigate(Turmas) },
                    onAbrirTurma = { turma ->
                        navController.navigate(Turma(turma.id))
                    }
                )
            }
            composable<Turmas> {
                TurmasScreen(
                    onCriarTurma = { navController.navigate(Turmas) },
                    onAbrirTurma = { turmaId -> navController.navigate(Turma(turmaId)) }
                )
            }
            composable<Mapas> {
                MapasScreen()
            }
            composable<Alunos> {
                AlunosScreen()
            }
            composable<Turma> { backStackEntry ->
                val turma: Turma = backStackEntry.toRoute()
                TurmaScreen(
                    turmaId = turma.turmaId,
                    onDisciplinas = {
                        navController.navigate(Disciplinas(turma.turmaId))
                    },
                    onAlunos = {
                        navController.navigate(AlunosDaTurma(turma.turmaId))
                    },
                    onNotas = {
                        navController.navigate(Pauta(turma.turmaId))
                    }
                )
            }
            composable<AlunosDaTurma> { backStackEntry ->
                val alunos: AlunosDaTurma = backStackEntry.toRoute()
                AlunosScreen(turmaId = alunos.turmaId)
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
                    onAdicionarDisciplina = { },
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
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label) }
            )
        }
    }
}

package com.ap.pautaa.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.ap.pautaa.ui.alunos.AlunosScreen
import com.ap.pautaa.ui.disciplinas.DisciplinasScreen
import com.ap.pautaa.ui.home.HomeScreen
import com.ap.pautaa.ui.notas.NotasScreen
import com.ap.pautaa.ui.perfil.PerfilScreen
import com.ap.pautaa.ui.turma.TurmaScreen
import com.ap.pautaa.ui.turmas.TurmasScreen

@Composable
fun App() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    Scaffold(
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
            modifier = androidx.compose.ui.Modifier.padding(paddingValues)
        ) {
            composable<Home> {
                HomeScreen(
                    onCriarTurma = { navController.navigate(Turmas) }
                )
            }
            composable<Turmas> {
                TurmasScreen(
                    onCriarTurma = { navController.navigate(Turmas) },
                    onAbrirTurma = { turmaId -> navController.navigate(Turma(turmaId)) }
                )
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
                    }
                )
            }
            composable<Disciplinas> { backStackEntry ->
                val disciplinas: Disciplinas = backStackEntry.toRoute()
                DisciplinasScreen(
                    turmaId = disciplinas.turmaId,
                    onAdicionarDisciplina = {
                        // Placeholder: aqui entraria um diálogo/tela de criação de disciplina
                    },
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
    navController: androidx.navigation.NavHostController,
    currentDestination: androidx.navigation.NavDestination?
) {
    NavigationBar {
        bottomNavItems.forEach { item ->
            val selected = currentDestination?.hierarchy?.any {
                it.hasRoute(item.routeClass)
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

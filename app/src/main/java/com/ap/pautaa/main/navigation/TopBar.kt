package com.ap.pautaa.main.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController

/**
 * Cada destino define seu próprio título e um ícone de ação à direita,
 * do mesmo jeito que o Google Drive troca a ação da TopAppBar conforme
 * a pasta/tela em que você está (busca na raiz, "+" numa lista, etc.).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    navController: NavHostController,
    currentDestination: NavDestination?
) {
    val podeVoltar = navController.previousBackStackEntry != null

    val (titulo, icone, onAcaoClick) = when {
        currentDestination?.hasRoute<Home>() == true ->
            Triple("Início", Icons.Filled.Notifications) { /* notificações */ }

        currentDestination?.hasRoute<Turmas>() == true ->
            Triple("Turmas", Icons.Filled.Search) { /* buscar turma */ }

        currentDestination?.hasRoute<Alunos>() == true ->
            Triple("Alunos", Icons.Filled.Search) { /* buscar aluno */ }

        currentDestination?.hasRoute<Perfil>() == true ->
            Triple("Perfil", Icons.Filled.Settings) { /* configurações */ }

        currentDestination?.hasRoute<Turma>() == true ->
            Triple("Turma", Icons.Filled.Settings) { /* configurar turma */ }

        currentDestination?.hasRoute<Disciplinas>() == true ->
            Triple("Disciplinas", Icons.Filled.Add) { /* atalho: adicionar disciplina */ }

        currentDestination?.hasRoute<Notas>() == true ->
            Triple("Notas", Icons.Filled.CalendarMonth) { /* trocar período/trimestre */ }

        else -> Triple("Pautaa", Icons.Filled.Search) { }
    }

    TopAppBar(
        title = { Text(titulo) },
        navigationIcon = {
            if (podeVoltar) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                }
            }
        },
        actions = {
            IconButton(onClick = onAcaoClick) {
                Icon(icone, contentDescription = null)
            }
        }
    )
}

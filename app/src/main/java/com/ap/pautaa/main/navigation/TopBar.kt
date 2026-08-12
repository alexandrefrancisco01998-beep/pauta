package com.ap.pautaa.main.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AppTopBar(
    navController: NavHostController,
    currentDestination: NavDestination?
) {
    val isHome = currentDestination?.hasRoute<Home>() == true
    val isRoot = isHome ||
        currentDestination?.hasRoute<Turmas>() == true ||
        currentDestination?.hasRoute<Mapas>() == true ||
        currentDestination?.hasRoute<Perfil>() == true

    TopAppBar(
        title = {
            if (isHome) {
                // Na Home, a própria tela desenha o cabeçalho "ESCOLA / Nome"
                // igual ao card de topo da imagem de referência, então a
                // TopAppBar fica sem título para não duplicar o texto.
            } else if (isRoot) {
                Text(
                    text = "Escola Primária de Ramique",
                    style = MaterialTheme.typography.titleLarge
                )
            } else {
                Text(
                    text = childTitle(currentDestination),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        navigationIcon = {
            if (!isRoot && navController.previousBackStackEntry != null) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
                }
            }
        },
        actions = {
            if (!isHome) {
                IconButton(onClick = { }) {
                    Icon(Icons.Default.Notifications, contentDescription = "Notificações")
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        windowInsets = TopAppBarDefaults.windowInsets
    )
}

private fun childTitle(destination: NavDestination?): String = when {
    destination?.hasRoute<Disciplinas>() == true -> "Disciplinas"
    destination?.hasRoute<Pauta>() == true -> "Pauta"
    destination?.hasRoute<Notas>() == true -> "Notas"
    destination?.hasRoute<Horario>() == true -> "Horário"
    destination?.hasRoute<Presenca>() == true -> "Presença"
    destination?.hasRoute<Exames>() == true -> "Exames"
    destination?.hasRoute<MapaTurma>() == true -> "Mapas"
    destination?.hasRoute<AlunosDaTurma>() == true -> "Alunos"
    else -> "Escola Primária de Ramique"
}

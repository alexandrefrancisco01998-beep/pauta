package com.ap.pautaa.main.navigation

import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AppTopBar(
    navController: NavHostController,
    currentDestination: NavDestination?,
    escolaNome: String = "E.P.Q-Laranjeiras",
    onMenuEscola: () -> Unit = {}
) {
    val isHome = currentDestination?.hasRoute<Home>() == true
    val isRoot = isHome ||
        currentDestination?.hasRoute<Turmas>() == true ||
        currentDestination?.hasRoute<Mapas>() == true ||
        currentDestination?.hasRoute<Perfil>() == true

    TopAppBar(
        title = {
            if (isHome) {
                // O cabeçalho "ESCOLA / Nome" vive na própria TopAppBar,
                // igual ao card de topo da imagem de referência — assim fica
                // sempre visível e no lugar correto, mesmo com a lista de
                // turmas rolando por baixo.
                Column {
                    Text(
                        text = "ESCOLA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = escolaNome,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
            if (isHome) {
                IconButton(onClick = onMenuEscola) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Mais opções")
                }
            } else {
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

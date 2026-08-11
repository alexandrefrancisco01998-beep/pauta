package com.ap.pautaa.main.navigation
import androidx.compose.ui.Modifier

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
    val isRoot = currentDestination?.hasRoute<Home>() == true ||
        currentDestination?.hasRoute<Turmas>() == true ||
        currentDestination?.hasRoute<Alunos>() == true ||
        currentDestination?.hasRoute<Perfil>() == true ||
        currentDestination?.hasRoute<Mapas>() == true

    TopAppBar(
        title = {
            if (isRoot) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ESCOLA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Escola Primária de Ramique",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1
                        )
                    }
                }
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
            IconButton(onClick = { }) {
                Icon(Icons.Default.Notifications, contentDescription = "Notificações")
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
    destination?.hasRoute<Turma>() == true -> "Turma"
    destination?.hasRoute<Disciplinas>() == true -> "Disciplinas"
    destination?.hasRoute<Pauta>() == true -> "Pauta"
    destination?.hasRoute<Notas>() == true -> "Notas"
    else -> "Escola Primária de Ramique"
}

package com.ap.pautaa.sala

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable

/**
 * Rota tipada para SalaTotaisScreen (Navigation Compose 2.8+).
 * Requer dependência: androidx.navigation:navigation-compose + kotlinx-serialization-json
 */
@Serializable
data class SalaTotaisRoute(val salaId: String)

fun NavGraphBuilder.salaTotaisScreen(onBack: () -> Unit) {
    composable<SalaTotaisRoute> { backStackEntry ->
        val route: SalaTotaisRoute = backStackEntry.toRoute()
        SalaTotaisScreen(
            salaId = route.salaId,
            onBack = onBack
        )
    }
}

// Exemplo de navegação a partir de outra tela:
// navController.navigate(SalaTotaisRoute(salaId = sala.id))

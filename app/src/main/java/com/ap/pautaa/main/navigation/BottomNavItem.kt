package com.ap.pautaa.main.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.School
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.reflect.KClass

data class BottomNavItem(
    val label: String,
    val icon: ImageVector,
    val route: Any,
    val routeClass: KClass<*>
)

/** Navegação principal. Alunos e Perfil pertencem às rotas superiores. */
val bottomNavItems = listOf(
    BottomNavItem("Home", Icons.Outlined.Home, Home, Home::class),
    BottomNavItem("Escola", Icons.Outlined.School, Escola, Escola::class),
    BottomNavItem("Mapas", Icons.Outlined.EditNote, MapaManual, MapaManual::class),
    BottomNavItem("Notificações", Icons.Outlined.Notifications, Notificacoes, Notificacoes::class)
)
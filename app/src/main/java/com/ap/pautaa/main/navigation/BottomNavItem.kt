package com.ap.pautaa.main.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.reflect.KClass

data class BottomNavItem(
    val label: String,
    val icon: ImageVector,
    val route: Any,
    val routeClass: KClass<*>
)

/** Navegação principal. Alunos pertence à área Escola e não ao menu inferior. */
val bottomNavItems = listOf(
    BottomNavItem("Home", Icons.Filled.Home, Home, Home::class),
    BottomNavItem("Escola", Icons.Filled.School, Turmas, Turmas::class),
    BottomNavItem("Mapas", Icons.Filled.Map, Mapas, Mapas::class),
    BottomNavItem("Perfil", Icons.Filled.Person, Perfil, Perfil::class)
)

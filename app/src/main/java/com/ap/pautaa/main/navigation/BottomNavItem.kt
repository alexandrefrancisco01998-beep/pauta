package com.ap.pautaa.main.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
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

val bottomNavItems = listOf(
    BottomNavItem("Início", Icons.Filled.Home, Home, Home::class),
    BottomNavItem("Turmas", Icons.Filled.List, Turmas, Turmas::class),
    BottomNavItem("Alunos", Icons.Filled.School, Alunos, Alunos::class),
    BottomNavItem("Perfil", Icons.Filled.Person, Perfil, Perfil::class)
)

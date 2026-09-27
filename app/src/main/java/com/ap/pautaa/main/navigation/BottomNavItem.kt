package com.ap.pautaa.main.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.ui.graphics.vector.ImageVector
import com.ap.pautaa.R
import kotlin.reflect.KClass

data class BottomNavItem(
    val labelResId: Int,
    val icon: ImageVector,
    val route: Any,
    val routeClass: KClass<*>
)

/** Navegação principal. Notificações passou para a topbar. */
val bottomNavItems = listOf(
    BottomNavItem(R.string.bottom_nav_home, Icons.Outlined.Home, Home, Home::class),
    BottomNavItem(R.string.bottom_nav_escola, Icons.Outlined.School, Escola, Escola::class),
    BottomNavItem(R.string.bottom_nav_mapas, Icons.Outlined.EditNote, MapaManual, MapaManual::class),
    BottomNavItem(R.string.bottom_nav_perfil, Icons.Outlined.Person, Perfil, Perfil::class)
)
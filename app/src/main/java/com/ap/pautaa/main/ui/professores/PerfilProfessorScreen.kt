package com.ap.pautaa.main.ui.professores

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import com.ap.pautaa.main.ui.perfil.PerfilScreen
import com.ap.pautaa.main.ui.perfil.Publicacao

/**
 * Ecrã de perfil público de outro professor (rota PerfilProfessor),
 * aberto ao tocar num CardProfessor na secção "Outros Professores" do
 * Perfil, no carrossel de colegas ativos, ou na lista de Todos os
 * Professores.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PerfilProfessorScreen(
    professorId: String,
    onAbrirSeguidores: (aba: Int) -> Unit = {},
    onAbrirProfessor: (String) -> Unit = {},
    onAbrirMapa: (String) -> Unit = {},
    onAbrirMaterial: (Publicacao) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null
) {
    PerfilScreen(
        userId = professorId,
        onAbrirSeguidores = onAbrirSeguidores,
        onAbrirProfessor = onAbrirProfessor,
        onAbrirMapa = onAbrirMapa,
        onAbrirMaterial = onAbrirMaterial,
        sharedTransitionScope = sharedTransitionScope,
        animatedContentScope = animatedContentScope
    )
}
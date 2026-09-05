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
 *
 * Reutiliza o mesmo PerfilScreen do próprio utilizador, passando o
 * professorId como userId — o PerfilViewModel já sabe carregar os
 * dados de outro professor a partir disso e o próprio PerfilScreen já
 * esconde as ações exclusivas do dono do perfil (ex.: "Encontrar
 * Colegas") quando `donoDoPerfil` é falso.
 *
 * Usa a TopAppBar e a bottom navigation globais normalmente (não é uma
 * tela "isolada" como Configurações/Notificações) — só a tela de login
 * (rota Perfil sem sessão) esconde a barra própria do Perfil, o que já
 * é tratado no App.kt e não se aplica aqui.
 *
 * sharedTransitionScope/animatedContentScope, quando vindos do NavHost
 * (App.kt), fazem a foto e o nome do professor continuarem a animação
 * de elemento partilhado iniciada no card de origem (lista ou
 * carrossel de ativos) — mesma key ("foto_professor_<id>" /
 * "nome_professor_<id>") dos dois lados da navegação.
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

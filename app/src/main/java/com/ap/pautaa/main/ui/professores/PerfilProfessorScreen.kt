package com.ap.pautaa.main.ui.professores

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
 */
@Composable
fun PerfilProfessorScreen(
    professorId: String,
    onAbrirSeguidores: (aba: Int) -> Unit = {},
    onAbrirProfessor: (String) -> Unit = {},
    onAbrirMapa: (String) -> Unit = {},
    onAbrirMaterial: (Publicacao) -> Unit = {}
) {
    PerfilScreen(
        userId = professorId,
        onAbrirSeguidores = onAbrirSeguidores,
        onAbrirProfessor = onAbrirProfessor,
        onAbrirMapa = onAbrirMapa,
        onAbrirMaterial = onAbrirMaterial
    )
}

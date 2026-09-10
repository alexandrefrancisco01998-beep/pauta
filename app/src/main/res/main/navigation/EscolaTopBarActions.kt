package com.ap.pautaa.main.navigation

/**
 * Ponte entre a EscolaScreen (que sabe o nome real da escola, vindo do
 * EscolaViewModel/Firestore, e sabe fazer as ações) e a TopBar (que só
 * sabe desenhar título e botões). O App.kt guarda uma instância disto em
 * estado; a EscolaScreen atualiza-a sempre que algo relevante muda e a
 * limpa (`EscolaTopBarActions()`) ao sair da rota, para o título e os
 * ícones não ficarem "pendurados" ao navegar para outro ecrã.
 *
 * A fileira de ícones (Add / Professores / Mapas / Estatísticas) só é
 * mostrada quando `isPedagogico` é true — substitui o antigo FAB e o
 * antigo cabeçalho interno da EscolaScreen. `mostrarIcones` é publicado
 * pela EscolaScreen a partir do scroll da grid de turmas: esconde a
 * fileira ao rolar para baixo e volta a mostrá-la ao rolar para cima.
 *
 * `onAbrirStories` alimenta o ícone que a TopBar mostra no lugar da
 * fileira de ícones quando o utilizador é um simples professor (não
 * pedagógico): alterna (toggle) a visualização das stories dos colegas
 * na EscolaScreen, em vez de as mostrar sempre. `mostrarStories` reflete
 * o estado atual desse toggle, para a TopBar poder destacar o ícone
 * quando as stories estão visíveis.
 */
data class EscolaTopBarActions(
    val ativo: Boolean = false,
    val escolaNome: String = "",
    val temEscola: Boolean = false,
    val isPedagogico: Boolean = false,
    val mostrarIcones: Boolean = true,
    val mostrarStories: Boolean = false,
    val onAdicionar: () -> Unit = {},
    val onAbrirProfessores: () -> Unit = {},
    val onAbrirMapaFimDeAno: () -> Unit = {},
    val onAbrirEstatisticas: () -> Unit = {},
    val onAbrirStories: () -> Unit = {}
)

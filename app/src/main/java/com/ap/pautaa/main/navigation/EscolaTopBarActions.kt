package com.ap.pautaa.main.navigation

/**
 * Ponte entre a EscolaScreen (que sabe o nome real da escola, vindo do
 * EscolaViewModel/Firestore) e a TopBar (que só sabe desenhar título).
 * O App.kt guarda uma instância disto em estado; a EscolaScreen atualiza-a
 * sempre que o nome da escola muda e a limpa (`EscolaTopBarActions()`) ao
 * sair da rota, para o título não ficar "pendurado" ao navegar para outro ecrã.
 */
data class EscolaTopBarActions(
    val ativo: Boolean = false,
    val escolaNome: String = "",
    val temEscola: Boolean = false
)

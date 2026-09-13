package com.ap.pautaa.main.navigation

import kotlinx.serialization.Serializable

// Rotas do fluxo de login obrigatório, mostrado quando não há sessão
// iniciada (FirebaseAuth.currentUser == null). Seguem o mesmo padrão
// type-safe das demais rotas já existentes neste pacote (ex: Home, Perfil).
//
// Welcome -> Login -> Onboarding (somente se ehContaNova). O antigo
// LoginChoiceScreen foi eliminado: a escolha entre email e Google agora
// vive dentro do próprio LoginScreen, e o formulário de email abre num
// diálogo por cima dele (sem sub-rota).

@Serializable
object Welcome

@Serializable
object Login

// Mostrado uma única vez, logo após Login concluir um CADASTRO NOVO
// (LoginViewModel.ehContaNova == true). Nunca aparece para quem apenas faz
// login numa conta já existente, mesmo em um aparelho novo — ver App.kt
// (composable<Login>) e OnboardingScreen.kt para a decisão de arquitetura
// do wizard (turma -> disciplina -> aluno) em tela única.
@Serializable
object Onboarding

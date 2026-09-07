package com.ap.pautaa.main.navigation

import kotlinx.serialization.Serializable

// Rotas do fluxo de login obrigatório, mostrado quando não há sessão
// iniciada (FirebaseAuth.currentUser == null). Seguem o mesmo padrão
// type-safe das demais rotas já existentes neste pacote (ex: Home, Perfil).

@Serializable
object Welcome

@Serializable
object LoginChoice

@Serializable
object LoginEmail

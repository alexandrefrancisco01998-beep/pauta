package com.ap.pautaa.main.navigation

import kotlinx.serialization.Serializable

@Serializable
object Home

@Serializable
object Turmas

@Serializable
object Alunos

@Serializable
object Mapas

@Serializable
data class AlunosDaTurma(val turmaId: String)

@Serializable
data class Turma(val turmaId: String)

@Serializable
data class Disciplinas(val turmaId: String)

@Serializable
data class Pauta(val turmaId: String)

@Serializable
data class Notas(val turmaId: String, val disciplinaId: String)

@Serializable
object Perfil

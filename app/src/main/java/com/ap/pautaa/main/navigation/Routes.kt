package com.ap.pautaa.main.navigation

import kotlinx.serialization.Serializable

@Serializable
object Home

@Serializable
object Escola

@Serializable
object Mapas

@Serializable
data class MapaEstatistico(val escolaId: String)

@Serializable
data class MapaAproveitamento(val escolaId: String)

@Serializable
object Alunos

@Serializable
object MapaManual

@Serializable
data class AlunosDaTurma(
    val turmaId: String,
    val salaId: String = "" // Suporta o ID da sala no Firestore
)

@Serializable
data class Disciplinas(
    val turmaId: String,
    val salaId: String = "" // Suporte a Salas Online do Firestore
)

@Serializable
data class Pauta(val turmaId: String)

@Serializable
data class Notas(val turmaId: String, val disciplinaId: String, val disciplinaNome: String = "")

@Serializable
data class NotasOnline(
    val salaId: String,
    val disciplinaFirestoreId: String,
    val disciplinaNome: String = "",
    val turmaNome: String = ""
)

@Serializable
data class Horario(val turmaId: String)

@Serializable
data class Presenca(val turmaId: String)

@Serializable
data class Exames(val turmaId: String)

@Serializable
data class MapaTurma(
    val turmaId: String,
    val salaId: String = "" // Suporte a Salas Online do Firestore
)

@Serializable
object Perfil

@Serializable
object Configuracoes

@Serializable
object ConfigPerfilPublico

@Serializable
object ConfigInfoContacto

@Serializable
object ConfigDadosPessoais

@Serializable
object ConfigEscolaTrabalho

@Serializable
object ConfigServico

@Serializable
object ConfigConta

@Serializable
object Notificacoes

@Serializable
object TodosProfessores

@Serializable
data class PerfilProfessor(val professorId: String)

@Serializable
data class Seguidores(val userId: String, val aba: Int = 0)

@Serializable
object Payment
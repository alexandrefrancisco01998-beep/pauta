package com.ap.pautaa.escola

import com.ap.pautaa.sala.Disciplina
import com.google.firebase.Timestamp

data class Sala(
    val id: String = "",
    val codigo: String = "",
    val nome: String = "",
    val descricao: String = "",
    val disciplinas: List<Disciplina> = emptyList(),
    val criadorId: String = "",
    val criadorNome: String = "",
    val criadorFoto: String = "",
    val criadorEmail: String = "",
    val membros: Map<String, MembroSala> = emptyMap(),
    val totalMembros: Int = 0,
    val categoria: String = "Geral",
    val privacidade: String = "publica",

    val dataCriacao: Timestamp = Timestamp.now(),
    val ultimaAtividade: Timestamp = Timestamp.now(),
    val escolaId: String = "",

    // NOTA: campo em falta no ficheiro original — usado em EscolaFragment
    // (extrairClasseDaTurma, parseTurmasList) e no EscolaManager.mapToEscola,
    // mas nunca declarado no data class. Adicionado aqui para o código compilar
    // e o filtro de tabs por classe funcionar como esperado.
    val classe: String = "",

    val cor: String = "bottom_nav_glow",
    val ativa: Boolean = true
)

data class MembroSala(
    val userId: String = "",
    val nome: String = "",
    val foto: String = "",
    val email: String = "",
    val tipo: String = "membro", // criador, moderador, membro
    val dataEntrada: Timestamp = Timestamp.now()
)

data class MensagemSala(
    val id: String = "",
    val salaId: String = "",
    val autorId: String = "",
    val autorNome: String = "",
    val autorFoto: String = "",
    val mensagem: String = "",
    val tipo: String = "texto", // texto, imagem, arquivo, turma_compartilhada
    val timestamp: Timestamp = Timestamp.now(),
    val editada: Boolean = false,
    val reactions: Map<String, List<String>> = emptyMap(), // emoji -> List<userId>

    // Para compartilhamento de turmas
    val turmaCompartilhada: TurmaCompartilhada? = null
)

data class TurmaCompartilhada(
    val turmaId: Long = 0,
    val nome: String = "",
    val classe: String = "",
    val totalAlunos: Int = 0,
    val criadorId: String = ""
)

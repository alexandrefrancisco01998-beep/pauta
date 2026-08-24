package com.ap.pautaa.sala

import com.google.firebase.Timestamp

/**
 *  ATUALIZADO: Adicionado campo 'classe' para identificar a classe da sala (ex: "7ª classe")
 */
data class Sala(
    val id: String = "",
    val codigo: String = "",
    val nome: String = "",
    val classe: String = "", //  NOVO CAMPO: ex: "7ª classe", "10ª classe", etc.
    val descricao: String = "",
    val criadorId: String = "",
    val criadorEmail: String = "",
    val criadorNome: String = "",
    val criadorFoto: String = "",

    val membros: Map<String, MembroSala> = emptyMap(),
    val totalMembros: Int = 0,
    val totalAlunos: Int = 0,

    val escolaId: String = "",
    val categoria: String = "Geral",
    val privacidade: String = "publica",

    val dataCriacao: Timestamp = Timestamp.now(),
    val ultimaAtividade: Timestamp = Timestamp.now(),

    val cor: String = "#2196F3",
    val ativa: Boolean = true
)

data class MembroSala(
    val userId: String = "",
    val nome: String = "",
    val foto: String = "",
    val tipo: String = "membro", // criador, moderador, membro
    val dataEntrada: Timestamp = Timestamp.now(),
    val limiteDisciplinas: Int? = null // null = sem limite, 0 = bloqueado, N = limite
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
data class SalaRef(
    val salaId: String = "",
    val nome: String = "",
    val classe: String = "",
    val codigo: String = "",
    val cor: String = "",
    val tipo: String = "membro",
    val tambemEMembro: Boolean = false,  // ← novo
    val ultimaAtividade: Timestamp = Timestamp.now(),
    val estaNaSala: Boolean = true
)

data class TurmaCompartilhada(
    val turmaId: Long = 0,
    val nome: String = "",
    val classe: String = "",
    val totalAlunos: Int = 0,
    val criadorId: String = ""
)



// ─────────────────────────────────────────────────────────────────────────────
// DATA MODELS
// ─────────────────────────────────────────────────────────────────────────────

package com.ap.pautaa.repositorio

/**
 * Modelo de dados do Professor.
 *
 * Novos campos:
 *  - isOnline        → presença em tempo real (RTDB)
 *  - lastActive      → último timestamp de atividade (RTDB)
 *  - scoreAtividade  → pontuação calculada para ordenação (mais ativos primeiro)
 *  - role            → "Professor" / "Aluno" (Firestore)
 *  - materiaisCount  → "+15 materiais compartilhados"
 *  - dicasCount      → "+3 dicas"
 *  - recursosCount   → "+8 recursos"
 */
data class Professor(
    val id: String = "",
    var name: String = "",
    var specialty: String = "",
    var photoUrl: String = "",
    val email: String = "",
    var followersCount: Int = 0,
    var isFollowing: Boolean = false,

    // Presença online — populado pelo RTDB em tempo real
    var isOnline: Boolean = false,

    // Último timestamp de atividade (milissegundos) — do RTDB
    var lastActive: Long = 0L,

    // Pontuação calculada para ordenação (mais ativos primeiro)
    var scoreAtividade: Int = 0,

    // Papel do utilizador
    var role: String = "Professor",

    // Campos de engajamento
    var materiaisCount: Int = 0,
    var dicasCount: Int = 0,
    var recursosCount: Int = 0
) {
    /**
     * Cria uma cópia profunda do Professor
     * Útil para DiffCallback do RecyclerView
     */
    fun copy(): Professor = Professor(
        id = id,
        name = name,
        specialty = specialty,
        photoUrl = photoUrl,
        email = email,
        followersCount = followersCount,
        isFollowing = isFollowing,
        isOnline = isOnline,
        lastActive = lastActive,
        scoreAtividade = scoreAtividade,
        role = role,
        materiaisCount = materiaisCount,
        dicasCount = dicasCount,
        recursosCount = recursosCount
    )

    /**
     * Verifica se o usuário está ativo (online ou atividade recente)
     * @param thresholdMs Tempo limite em milissegundos (ex: 2 minutos = 120000)
     */
    fun isAtivo(thresholdMs: Long = 120000): Boolean {
        return if (isOnline) {
            true
        } else {
            val agora = System.currentTimeMillis()
            (agora - lastActive) < thresholdMs
        }
    }

    /**
     * Calcula e atualiza a pontuação de atividade baseada no momento atual
     * @param agora Timestamp atual em milissegundos
     * @return Pontuação calculada (quanto maior, mais ativo)
     */
    fun calcularScoreAtividade(agora: Long = System.currentTimeMillis()): Int {
        val tempoDesdeAtivo = agora - lastActive

        scoreAtividade = when {
            isOnline -> 100                                    // Online agora
            tempoDesdeAtivo < 5 * 60 * 1000L -> 80            // Ativo há < 5 minutos
            tempoDesdeAtivo < 30 * 60 * 1000L -> 60           // Ativo há < 30 minutos
            tempoDesdeAtivo < 2 * 60 * 60 * 1000L -> 40       // Ativo há < 2 horas
            tempoDesdeAtivo < 24 * 60 * 60 * 1000L -> 20      // Ativo hoje
            else -> 0                                          // Inativo
        }

        return scoreAtividade
    }

    /**
     * Verifica se dois professores são iguais (ignorando campos mutáveis)
     * Útil para DiffCallback
     */
    fun contentEquals(other: Professor): Boolean {
        return id == other.id &&
                name == other.name &&
                specialty == other.specialty &&
                photoUrl == other.photoUrl &&
                followersCount == other.followersCount &&
                isFollowing == other.isFollowing &&
                isOnline == other.isOnline &&
                role == other.role &&
                materiaisCount == other.materiaisCount &&
                dicasCount == other.dicasCount &&
                recursosCount == other.recursosCount
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as Professor

        return id == other.id
    }

    override fun hashCode(): Int {
        return id.hashCode()
    }

    override fun toString(): String {
        return "Professor(id='$id', name='$name', specialty='$specialty', isOnline=$isOnline, scoreAtividade=$scoreAtividade)"
    }
}

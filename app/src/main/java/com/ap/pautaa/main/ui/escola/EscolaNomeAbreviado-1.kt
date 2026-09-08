package com.ap.pautaa.escola

private val PALAVRAS_LIGACAO = setOf("de", "da", "do", "das", "dos", "e")

private val PREFIXOS_TIPO = mapOf(
    "escola" to "E",
    "instituto" to "I",
    "colegio" to "C",
    "colégio" to "C",
    "universidade" to "U",
    "academia" to "A"
)

private val QUALIFICADORES = mapOf(
    "primaria" to "P",
    "primária" to "P",
    "secundaria" to "S",
    "secundária" to "S",
    "tecnica" to "T",
    "técnica" to "T",
    "tecnico" to "T",
    "técnico" to "T",
    "media" to "M",
    "média" to "M",
    "medio" to "M",
    "médio" to "M",
    "completa" to "C",
    "geral" to "G",
    "profissional" to "P"
)

fun abreviarNomeEscola(nomeOriginal: String): String {
    val nome = nomeOriginal.trim()
    if (nome.isEmpty()) return nome

    val palavras = nome.split(Regex("\\s+"))
    if (palavras.size < 2) return nome.uppercase()

    fun normalizar(p: String) = p.trim().trimEnd(',', '.').lowercase()

    val primeira = normalizar(palavras[0])
    val prefixoLetra = PREFIXOS_TIPO[primeira] ?: return nome.uppercase()

    val siglas = mutableListOf(prefixoLetra)
    var indice = 1

    while (indice < palavras.size) {
        val palavraNormalizada = normalizar(palavras[indice])
        val letraQualificador = QUALIFICADORES[palavraNormalizada] ?: break
        siglas += letraQualificador
        indice++
    }

    while (indice < palavras.size && normalizar(palavras[indice]) in PALAVRAS_LIGACAO) {
        indice++
    }

    val nomeProprio = palavras.drop(indice).joinToString(" ").trim()
    if (nomeProprio.isEmpty()) return nome.uppercase()

    return siglas.joinToString(".") + "." + nomeProprio.uppercase()
}
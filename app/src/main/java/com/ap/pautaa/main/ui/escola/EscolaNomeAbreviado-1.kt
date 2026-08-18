package com.ap.pautaa.escola

/**
 * Abrevia o nome de uma escola para caber na TopBar sem cortar o essencial.
 *
 * Regras (case-insensitive na deteção do prefixo, saída sempre em maiúsculas):
 *  "Escola Primária de Ramique"           -> "E.P.RAMIQUE"
 *  "Escola Secundária de Malhampsene"     -> "E.S.MALHAMPSENE"
 *  "Escola Primária Completa da Munhava"  -> "E.P.C.MUNHAVA"
 *  "Escola Técnica de Beira"              -> "E.T.BEIRA"
 *  "Instituto Médio de..."                -> "I.M...."
 *
 * Palavras de ligação ("de", "da", "do", "das", "dos") são descartadas.
 * Se o nome não seguir o padrão "<Tipo> <Qualificadores> [de] <Nome>",
 * devolve o nome original (trim), sem inventar abreviação.
 */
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

    // Consome qualificadores conhecidos em sequência (ex.: "Primária Completa")
    while (indice < palavras.size) {
        val palavraNormalizada = normalizar(palavras[indice])
        val letraQualificador = QUALIFICADORES[palavraNormalizada] ?: break
        siglas += letraQualificador
        indice++
    }

    // Salta palavras de ligação antes do nome próprio da escola
    while (indice < palavras.size && normalizar(palavras[indice]) in PALAVRAS_LIGACAO) {
        indice++
    }

    val nomeProprio = palavras.drop(indice).joinToString(" ").trim()
    if (nomeProprio.isEmpty()) return nome.uppercase()

    return siglas.joinToString(".") + "." + nomeProprio.uppercase()
}

package com.ap.pautaa.perfil.repositorio

/**
 * Representa uma avaliação pedagógica registada (Nota + Ano + PDF).
 * Usado no card "Última Avaliação".
 */
data class ArquivoAvaliacao(
    val id: String = "",
    val nota: String = "",
    val ano: String = "",
    val documentUrl: String = "",
    val documentName: String = "",
    val timestamp: Long = 0L,
    val privado: Boolean
)

data class Certificado(
    val id: String = "",
    val curso: String = "",
    val instituicao: String = "",
    val nota: String = "",
    val ano: String = "",
    val documentUrl: String = "",
    val documentName: String = "",
    val timestamp: Long = 0L,
    val privado: Boolean = false
)

data class ZipRegisto(
    val id: String = "",
    val nomeZip: String = "",
    val nomeEscola: String = "",
    val ano: String = "",
    val duracao: String = "",
    val timestamp: Long = 0L,
    val privado: Boolean
)

data class MudancaEscalao(
    val id: String = "",
    val categoria: String = "",
    val data: String = "",
    val observacao: String = "",
    val timestamp: Long = 0L,
    val privado: Boolean
)

data class ComprovativoServico(
    val id: String = "",
    val titulo: String = "",
    val ano: String = "",
    val documentUrl: String = "",
    val documentName: String = "",
    val timestamp: Long = 0L,
    val privado: Boolean = true
)

data class PerfilProfessorData(
    val ultimaAvaliacaoNota: String = "",
    val ultimaAvaliacaoAno: String = "",
    val totalCertificados: Int = 0,
    val nomeZip: String = "",
    val nomeEscola: String = "",
    val escalaoAtual: String = "",
    val anoInicioServico: String = "",
    val especialidade: String = "",
    val provincia: String = "",
    val distrito: String = "",
    val formacaoProfessores: String = "",
    val licenciaturaInstituicao: String = "",
    val licenciaturaCurso: String = "",
    val anoInicioServicoPrivado: Boolean = true,
    val especialidadePrivada: Boolean = true
)

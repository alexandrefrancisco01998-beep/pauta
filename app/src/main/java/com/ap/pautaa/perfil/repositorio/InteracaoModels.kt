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

/**
 * Representa um certificado registado (Curso + Nota + Ano + PDF).
 * Usado no card "Certificados", fluxo próprio "Novo certificado".
 */
data class Certificado(
    val id: String = "",
    val curso: String = "",
    val nota: String = "",
    val ano: String = "",
    val documentUrl: String = "",
    val documentName: String = "",
    val timestamp: Long = 0L,
    val privado: Boolean
)

/**
 * Um registo de ZIP (Zona de Influência Pedagógica) atribuído ao professor:
 * nome da ZIP, escola, ano e duração.
 */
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

/**
 * Documento comprovativo de anos de serviço (com nome de ficheiro e URL
 * para poder ser visualizado/aberto, não apenas listado por título).
 */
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
    val anoInicioServicoPrivado: Boolean = true,
    val especialidadePrivada: Boolean = true
)

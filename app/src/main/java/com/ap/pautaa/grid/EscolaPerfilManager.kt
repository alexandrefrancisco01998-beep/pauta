package com.ap.pautaa.escola

import android.content.Context
import com.ap.pautaa.escola.escola.Escola
import com.ap.pautaa.sala.Sala
import com.ap.pautaa.sala.SalaManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class EscolaPerfilManager(private val context: Context) {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val salaManager = SalaManager(context)

    // ==================== DATA CLASSES ====================

    data class PerfilUsuario(
        val userId: String,
        val nome: String,
        val foto: String = "",
        val papelPrincipal: String,
        val escolaNome: String,
        val escolaId: String,
        val papeis: List<Papel>,
        val isPedagogico: Boolean = false,
        val isCoordenador: Boolean = false,
        val isProfessor: Boolean = false,
        val turmasComoProfessor: List<String> = emptyList(),
        val turmasComoCoordenador: List<String> = emptyList()
    )

    data class Papel(
        val tipo: TipoPapel,
        val descricao: String,
        val escolaNome: String = "",
        val turmaNome: String = "",
        val dataAtribuicao: Long = System.currentTimeMillis()
    )

    enum class TipoPapel(val displayName: String) {
        PEDAGOGICO("Pedagógico"),
        COORDENADOR("Coordenador"),
        PROFESSOR("Professor")
    }

    data class DadosExibicaoPerfil(
        val temEscola: Boolean,
        val nome: String = "",
        val foto: String = "",
        val papelPrincipal: String = "",
        val escolaNome: String = "",
        val informacoesCompletas: String = "",
        val mensagem: String = "",
        val isPedagogico: Boolean = false,
        val isCoordenador: Boolean = false,
        val isProfessor: Boolean = false,
        val quantidadeTurmas: Int = 0
    )

    data class TurmaInfo(
        val nome: String,
        val papel: String
    )

    // ==================== MÉTODOS PRINCIPAIS ====================

    suspend fun carregarPerfilCompleto(userId: String? = null): Result<PerfilUsuario> {
        return try {
            val targetUserId = userId ?: auth.currentUser?.uid
            ?: return Result.failure(Exception("Usuário não autenticado"))

            val userDoc = db.collection("users")
                .document(targetUserId)
                .get()
                .await()

            val nome = userDoc.getString("nome") ?: "Usuário"
            val foto = userDoc.getString("foto") ?: ""
            val escolaId = userDoc.getString("escolaVinculadaId") ?: ""
            val escolaNome = userDoc.getString("escolaVinculadaNome") ?: "Sem escola"

            val papeis = mutableListOf<Papel>()
            var isPedagogico = false
            var isCoordenador = false
            var isProfessor = false
            val turmasComoProfessor = mutableListOf<String>()
            val turmasComoCoordenador = mutableListOf<String>()

            // Verificar se é pedagógico (CRIADOR DA ESCOLA)
            if (escolaId.isNotEmpty()) {
                val escola = buscarEscola(escolaId)
                if (escola != null && escola.pedagogicoId == targetUserId) {
                    isPedagogico = true
                    papeis.add(Papel(
                        tipo = TipoPapel.PEDAGOGICO,
                        descricao = "Gestão pedagógica e supervisão",
                        escolaNome = escola.nome
                    ))
                }
            }

            // Verificar papéis nas salas
            val resultado = salaManager.buscarSalasPublicas(limite = 200)
            if (resultado.isSuccess) {
                val salas = resultado.getOrThrow()

                salas.forEach { sala ->
                    // Verificar se é coordenador
                    if (sala.criadorId == targetUserId) {
                        if (!isCoordenador) {
                            isCoordenador = true
                            papeis.add(Papel(
                                tipo = TipoPapel.COORDENADOR,
                                descricao = "Coordenação de turmas",
                                escolaNome = escolaNome,
                                turmaNome = sala.nome
                            ))
                        }
                        turmasComoCoordenador.add(sala.nome)
                    }

                    // Verificar se é professor
                    if (sala.membros.containsKey(targetUserId)) {
                        if (!isProfessor) {
                            isProfessor = true
                            papeis.add(Papel(
                                tipo = TipoPapel.PROFESSOR,
                                descricao = "Planeamento e atividades",
                                escolaNome = escolaNome,
                                turmaNome = sala.nome
                            ))
                        }
                        turmasComoProfessor.add(sala.nome)
                    }
                }
            }

            // Determinar papel principal (SEMPRE O GRAU MAIS ELEVADO)
            val papelPrincipal = when {
                isPedagogico -> TipoPapel.PEDAGOGICO.displayName  // 1º - Mais alto
                isCoordenador -> TipoPapel.COORDENADOR.displayName  // 2º - Médio
                isProfessor -> TipoPapel.PROFESSOR.displayName  // 3º - Base
                else -> "Membro"
            }

            salvarPerfilCache(targetUserId, papelPrincipal, escolaNome, escolaId)

            val perfil = PerfilUsuario(
                userId = targetUserId,
                nome = nome,
                foto = foto,
                papelPrincipal = papelPrincipal,
                escolaNome = escolaNome,
                escolaId = escolaId,
                papeis = papeis,
                isPedagogico = isPedagogico,
                isCoordenador = isCoordenador,
                isProfessor = isProfessor,
                turmasComoProfessor = turmasComoProfessor,
                turmasComoCoordenador = turmasComoCoordenador
            )

            Result.success(perfil)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun buscarEscola(escolaId: String): Escola? {
        return try {
            val escolaDoc = db.collection("escolas")
                .document(escolaId)
                .get()
                .await()

            val escola = escolaDoc.toObject(Escola::class.java)?.copy(id = escolaDoc.id)

            // Adicionar criadorId se não existir no objeto
            if (escola != null && escolaDoc.contains("criadorId")) {
                escola.copy(pedagogicoId = escolaDoc.getString("criadorId") ?: "")
            } else {
                escola
            }
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun salvarPerfilCache(
        userId: String,
        papelPrincipal: String,
        escolaNome: String,
        escolaId: String
    ) {
        try {
            db.collection("users")
                .document(userId)
                .update(mapOf(
                    "papelPrincipal" to papelPrincipal,
                    "escolaVinculadaNome" to escolaNome,
                    "escolaVinculadaId" to escolaId,
                    "ultimaAtualizacaoPerfil" to System.currentTimeMillis()
                ))
                .await()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun obterDadosParaExibicao(userId: String? = null): Result<DadosExibicaoPerfil> {
        return try {
            val targetUserId = userId ?: auth.currentUser?.uid
            ?: return Result.failure(Exception("Usuário não autenticado"))

            val perfil = carregarPerfilCompleto(targetUserId)

            if (perfil.isFailure) {
                return Result.failure(perfil.exceptionOrNull()!!)
            }

            val perfilUsuario = perfil.getOrThrow()

            if (perfilUsuario.escolaId.isEmpty()) {
                return Result.success(DadosExibicaoPerfil(
                    temEscola = false,
                    mensagem = "Ainda não pertence a nenhuma escola",
                    nome = perfilUsuario.nome,
                    foto = perfilUsuario.foto
                ))
            }

            val informacoes = buildString {
                // Adicionar turmas se houver
                if (perfilUsuario.turmasComoCoordenador.isNotEmpty()) {
                    appendLine("Coordenador em:")
                    perfilUsuario.turmasComoCoordenador.take(3).forEach { turma ->
                        appendLine("  • $turma")
                    }
                    if (perfilUsuario.turmasComoCoordenador.size > 3) {
                        appendLine("  e mais ${perfilUsuario.turmasComoCoordenador.size - 3}...")
                    }
                }

                if (perfilUsuario.turmasComoProfessor.isNotEmpty()) {
                    if (isNotEmpty()) appendLine()
                    appendLine("Professor em:")
                    perfilUsuario.turmasComoProfessor.take(3).forEach { turma ->
                        if (!perfilUsuario.turmasComoCoordenador.contains(turma)) {
                            appendLine("  • $turma")
                        }
                    }
                    val turmasUnicas = perfilUsuario.turmasComoProfessor.filterNot {
                        perfilUsuario.turmasComoCoordenador.contains(it)
                    }
                    if (turmasUnicas.size > 3) {
                        appendLine("  e mais ${turmasUnicas.size - 3}...")
                    }
                }
            }

            Result.success(DadosExibicaoPerfil(
                temEscola = true,
                nome = perfilUsuario.nome,
                foto = perfilUsuario.foto,
                papelPrincipal = perfilUsuario.papelPrincipal,
                escolaNome = perfilUsuario.escolaNome,
                informacoesCompletas = informacoes.trim(),
                isPedagogico = perfilUsuario.isPedagogico,
                isCoordenador = perfilUsuario.isCoordenador,
                isProfessor = perfilUsuario.isProfessor,
                quantidadeTurmas = perfilUsuario.turmasComoCoordenador.size +
                        perfilUsuario.turmasComoProfessor.filterNot {
                            perfilUsuario.turmasComoCoordenador.contains(it)
                        }.size
            ))

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pertenceAEscola(userId: String): Result<Boolean> {
        return try {
            val userDoc = db.collection("users")
                .document(userId)
                .get()
                .await()

            val escolaId = userDoc.getString("escolaVinculadaId")
            Result.success(!escolaId.isNullOrEmpty())

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun carregarPapelPrincipal(userId: String? = null): Result<String> {
        return try {
            val targetUserId = userId ?: auth.currentUser?.uid
            ?: return Result.failure(Exception("Usuário não autenticado"))

            val userDoc = db.collection("users")
                .document(targetUserId)
                .get()
                .await()

            val papelCached = userDoc.getString("papelPrincipal")

            if (!papelCached.isNullOrEmpty()) {
                return Result.success(papelCached)
            }

            val perfil = carregarPerfilCompleto(targetUserId)
            if (perfil.isSuccess) {
                Result.success(perfil.getOrThrow().papelPrincipal)
            } else {
                Result.success("Membro")
            }

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun temPapel(userId: String, tipoPapel: TipoPapel): Result<Boolean> {
        return try {
            val perfil = carregarPerfilCompleto(userId)
            if (perfil.isFailure) {
                return Result.success(false)
            }

            val perfilUsuario = perfil.getOrThrow()
            val temPapel = when (tipoPapel) {
                TipoPapel.PEDAGOGICO -> perfilUsuario.isPedagogico
                TipoPapel.COORDENADOR -> perfilUsuario.isCoordenador
                TipoPapel.PROFESSOR -> perfilUsuario.isProfessor
            }

            Result.success(temPapel)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun listarTurmasDoUsuario(userId: String): Result<List<TurmaInfo>> {
        return try {
            val perfil = carregarPerfilCompleto(userId)
            if (perfil.isFailure) {
                return Result.success(emptyList())
            }

            val perfilUsuario = perfil.getOrThrow()
            val turmas = mutableListOf<TurmaInfo>()

            perfilUsuario.turmasComoCoordenador.forEach { turmaNome ->
                turmas.add(TurmaInfo(
                    nome = turmaNome,
                    papel = TipoPapel.COORDENADOR.displayName
                ))
            }

            perfilUsuario.turmasComoProfessor.forEach { turmaNome ->
                if (turmas.none { it.nome == turmaNome }) {
                    turmas.add(TurmaInfo(
                        nome = turmaNome,
                        papel = TipoPapel.PROFESSOR.displayName
                    ))
                }
            }

            Result.success(turmas)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

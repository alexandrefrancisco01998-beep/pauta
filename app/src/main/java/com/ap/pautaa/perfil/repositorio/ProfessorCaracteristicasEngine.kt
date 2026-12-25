package com.ap.pautaa.perfil.repositorio

import android.content.Context
import android.util.Log
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.entity.ProfessorCaracteristicasEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Motor de cálculo e sincronização do Perfil / Gamificação do Professor.
 *
 * REGRAS CRÍTICAS:
 * - Sem valores falsos ou aleatórios: se o professor não realizou ações, é 0%.
 * - Cache offline primeiro (SQLite Room via [com.ap.pautaa.dao.ProfessorCaracteristicasDao]).
 * - Envia e sincroniza com o Firebase Realtime Database (`userCaracteristicas/{uid}`).
 * - Calcula 6 eixos reais:
 *   1. Gestão da Turma (turmas criadas e alunos matriculados)
 *   2. Avaliações (notas preenchidas ACS1/2/3 e AT)
 *   3. Prazos (cumprimento e conclusão tempestiva de notas/relatórios)
 *   4. Acompanhamento dos Alunos (médias calculadas e relatórios de alunos)
 *   5. Assiduidade (chamadas e registo de presenças efetuados)
 *   6. Planificação (materiais/publicações disponibilizados)
 */
object ProfessorCaracteristicasEngine {

    private const val TAG = "CaracteristicasEngine"

    /**
     * Recalcula as características reais do professor a partir dos dados do banco SQLite
     * local, salva no Room (cache offline) e envia para o Firebase Realtime Database.
     */
    suspend fun recalcularEGuardar(context: Context, targetUserId: String? = null): ProfessorCaracteristicasEntity =
        withContext(Dispatchers.IO) {
            val uid = targetUserId?.takeIf { it.isNotBlank() }
                ?: FirebaseAuth.getInstance().currentUser?.uid
                ?: "local_user"

            val db = AppDatabase.getDatabase(context)
            val dao = db.professorCaracteristicasDao()
            val alunoHelper = AlunoHelper(context)

            // 1. Obter dados existentes para preservar contadores cumulativos (ex: documentos)
            val existente = dao.getCaracteristicas(uid) ?: ProfessorCaracteristicasEntity(userId = uid)

            // 2. Calcular Gestão da Turma (0..100)
            val turmas = db.turmaDao().getAllTurmas()
            val totalTurmas = turmas.size
            var totalAlunos = 0
            for (t in turmas) {
                totalAlunos += alunoHelper.getAlunosByTurma(t.id).size
            }
            val gestaoVal = when {
                totalTurmas == 0 -> 0f
                else -> ((totalTurmas * 20f) + (totalAlunos * 2f)).coerceIn(0f, 100f)
            }

            // 3. Calcular Avaliações (0..100)
            val totalNotas = db.notaDao().getQuantidadeNotasPreenchidas()
            val notasEsperadas = (totalAlunos * 18).coerceAtLeast(1)
            val avaliacoesVal = when {
                totalAlunos == 0 || totalNotas == 0 -> 0f
                else -> ((totalNotas.toFloat() / notasEsperadas) * 100f).coerceIn(0f, 100f)
            }

            // 4. Calcular Assiduidade (0..100)
            val prefsPresenca = context.getSharedPreferences("pautaa_presencas_stats", Context.MODE_PRIVATE)
            val chamadasRealizadas = prefsPresenca.getInt("chamadas_total_$uid", 0)
            val assiduidadeVal = when {
                chamadasRealizadas == 0 -> 0f
                else -> (chamadasRealizadas * 10f).coerceIn(0f, 100f)
            }

            // 5. Calcular Planificação (0..100)
            val publicacoesCount = try {
                db.publicacaoDao().getAllPublicacoes().size
            } catch (e: Exception) {
                0
            }
            val planificacaoVal = when {
                publicacoesCount == 0 -> 0f
                else -> (publicacoesCount * 25f).coerceIn(0f, 100f)
            }

            // 6. Calcular Acompanhamento dos Alunos (0..100)
            val acompanhamentoVal = when {
                totalAlunos == 0 -> 0f
                else -> {
                    val fatorNotas = (avaliacoesVal * 0.6f)
                    val fatorDocs = (existente.documentosGeradosCount * 5f).coerceAtMost(40f)
                    (fatorNotas + fatorDocs).coerceIn(0f, 100f)
                }
            }

            // 7. Calcular Cumprimento de Prazos (0..100)
            val prazosVal = when {
                totalTurmas == 0 -> 0f
                else -> {
                    val fatorNotasCompletas = if (avaliacoesVal >= 50f) avaliacoesVal else avaliacoesVal * 0.8f
                    val fatorUso = if (existente.documentosGeradosCount > 0) 20f else 0f
                    (fatorNotasCompletas * 0.8f + fatorUso).coerceIn(0f, 100f)
                }
            }

            // Gamificação
            val pontosBase = (gestaoVal + avaliacoesVal + prazosVal + acompanhamentoVal + assiduidadeVal + planificacaoVal).toInt() * 4
            val pontosDocs = existente.documentosGeradosCount * 50
            val totalPontos = pontosBase + pontosDocs
            val nivel = (totalPontos / 250) + 1

            val entidadeAtualizada = ProfessorCaracteristicasEntity(
                userId = uid,
                gestao = gestaoVal,
                avaliacoes = avaliacoesVal,
                prazos = prazosVal,
                acompanhamento = acompanhamentoVal,
                assiduidade = assiduidadeVal,
                planificacao = planificacaoVal,
                documentosGeradosCount = existente.documentosGeradosCount,
                pontosGamificacao = totalPontos,
                nivelGamificacao = nivel,
                ultimaAtualizacao = System.currentTimeMillis()
            )

            // Salva na cache offline local (Room SQLite)
            dao.insertOrUpdate(entidadeAtualizada)

            // Envia para o Firebase Realtime Database
            if (uid != "local_user") {
                try {
                    val ref = FirebaseDatabase.getInstance().getReference("userCaracteristicas").child(uid)
                    val payload = hashMapOf<String, Any>(
                        "gestao" to gestaoVal,
                        "avaliacoes" to avaliacoesVal,
                        "prazos" to prazosVal,
                        "acompanhamento" to acompanhamentoVal,
                        "assiduidade" to assiduidadeVal,
                        "planificacao" to planificacaoVal,
                        "documentosGeradosCount" to existente.documentosGeradosCount,
                        "pontosGamificacao" to totalPontos,
                        "nivelGamificacao" to nivel,
                        "ultimaAtualizacao" to System.currentTimeMillis()
                    )
                    ref.setValue(payload)
                } catch (e: Exception) {
                    Log.e(TAG, "Erro ao enviar caracteristicas para o Firebase Realtime Database", e)
                }
            }

            entidadeAtualizada
        }

    /**
     * Regista uma chamada realizada de assiduidade dos alunos e recalcula.
     */
    suspend fun registarChamadaRealizada(context: Context, targetUserId: String? = null) {
        withContext(Dispatchers.IO) {
            val uid = targetUserId?.takeIf { it.isNotBlank() }
                ?: FirebaseAuth.getInstance().currentUser?.uid
                ?: "local_user"
            val prefs = context.getSharedPreferences("pautaa_presencas_stats", Context.MODE_PRIVATE)
            val atual = prefs.getInt("chamadas_total_$uid", 0)
            prefs.edit().putInt("chamadas_total_$uid", atual + 1).apply()
            recalcularEGuardar(context, uid)
        }
    }

    /**
     * Regista a geração de um documento (PDF, Word, Excel, Boletim, Pauta, Bilhetinho)
     * adicionando pontos ao perfil do professor e atualizando os contadores.
     */
    suspend fun registarGeracaoDocumento(context: Context, targetUserId: String? = null, tipoDocumento: String = "geral") {
        withContext(Dispatchers.IO) {
            val uid = targetUserId?.takeIf { it.isNotBlank() }
                ?: FirebaseAuth.getInstance().currentUser?.uid
                ?: "local_user"

            val db = AppDatabase.getDatabase(context)
            val dao = db.professorCaracteristicasDao()
            val existente = dao.getCaracteristicas(uid) ?: ProfessorCaracteristicasEntity(userId = uid)

            val novoCount = existente.documentosGeradosCount + 1
            val entidadeAtualizada = existente.copy(
                documentosGeradosCount = novoCount,
                ultimaAtualizacao = System.currentTimeMillis()
            )
            dao.insertOrUpdate(entidadeAtualizada)

            recalcularEGuardar(context, uid)
            Log.d(TAG, "Documento gerado ($tipoDocumento). Total de documentos: $novoCount")
        }
    }
}

package com.ap.pautaa.perfil.repositorio

import android.content.Context
import android.text.format.DateFormat
import android.util.Log
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.entity.ProfessorCaracteristicasEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * Motor de cálculo e sincronização do Perfil / Características do Professor.
 *
 * REGRAS CRÍTICAS DE RIGOR E COMPROMISSO:
 * - Sem valores falsos ou aleatórios: se o professor não realizou ações, é 0%.
 * - Impossível atingir 100% em apenas 1 semana: exige persistência e dias de compromisso (mínimo de 30 dias de uso ativo sustentado).
 * - Redução gradual e lenta em caso de inatividade.
 * - Acompanhamento de alunos exige notas totalmente sincronizadas.
 * - Cache offline primeiro (SQLite Room) + Sincronização com Firebase Realtime Database.
 */
object ProfessorCaracteristicasEngine {

    private const val TAG = "CaracteristicasEngine"

    suspend fun recalcularEGuardar(context: Context, targetUserId: String? = null): ProfessorCaracteristicasEntity =
        withContext(Dispatchers.IO) {
            val uid = targetUserId?.takeIf { it.isNotBlank() }
                ?: FirebaseAuth.getInstance().currentUser?.uid
                ?: "local_user"

            val db = AppDatabase.getDatabase(context)
            val dao = db.professorCaracteristicasDao()
            val alunoHelper = AlunoHelper(context)

            val prefs = context.getSharedPreferences("pautaa_app_activity", Context.MODE_PRIVATE)
            val agora = System.currentTimeMillis()
            val ultimoUso = prefs.getLong("last_open_$uid", agora)
            
            // Registo de dias distintos de compromisso/atividade
            val hojeStr = DateFormat.format("yyyyMMdd", Calendar.getInstance()).toString()
            val ultimoDiaAtivo = prefs.getString("last_active_day_$uid", "")
            var diasAtivoCount = prefs.getInt("dias_ativo_count_$uid", 1)
            if (hojeStr != ultimoDiaAtivo) {
                diasAtivoCount += 1
                prefs.edit()
                    .putString("last_active_day_$uid", hojeStr)
                    .putInt("dias_ativo_count_$uid", diasAtivoCount)
                    .apply()
            }
            prefs.edit().putLong("last_open_$uid", agora).apply()

            val diasInativo = ((agora - ultimoUso) / (1000 * 60 * 60 * 24)).coerceAtLeast(0L)
            // Redução lenta e gradual por inatividade
            val fatorDecaimento = if (diasInativo > 3) (1.0 - (diasInativo - 3) * 0.03).coerceIn(0.4, 1.0) else 1.0
            
            // Fator de Persistência e Compromisso: exige pelo menos 30 dias de atividade real para atingir 100%
            val fatorCompromisso = (diasAtivoCount / 30f).coerceIn(0.15f, 1.0f)

            val existente = dao.getCaracteristicas(uid) ?: ProfessorCaracteristicasEntity(userId = uid)

            // 1. Gestão de Turmas
            val turmas = db.turmaDao().getAllTurmas()
            val totalTurmas = turmas.size
            var totalAlunos = 0
            for (t in turmas) {
                totalAlunos += alunoHelper.getAlunosByTurma(t.id).size
            }
            val gestaoVal = when {
                totalTurmas == 0 -> 0f
                else -> (((totalTurmas * 25f) + (totalAlunos * 2f)).coerceIn(0f, 100f) * fatorDecaimento * fatorCompromisso).toFloat()
            }

            // 2. Avaliações
            val totalNotas = db.notaDao().getQuantidadeNotasPreenchidas()
            val notasEsperadas = (totalAlunos * 18).coerceAtLeast(1)
            val avaliacoesVal = when {
                totalAlunos == 0 || totalNotas == 0 -> 0f
                else -> (((totalNotas.toFloat() / notasEsperadas) * 100f).coerceIn(0f, 100f) * fatorDecaimento * fatorCompromisso).toFloat()
            }

            // 3. Assiduidade
            val prefsPresenca = context.getSharedPreferences("pautaa_presencas_stats", Context.MODE_PRIVATE)
            val chamadasRealizadas = prefsPresenca.getInt("chamadas_total_$uid", 0)
            val assiduidadeVal = when {
                chamadasRealizadas == 0 -> 0f
                else -> ((chamadasRealizadas * 15f).coerceIn(0f, 100f) * fatorDecaimento * fatorCompromisso).toFloat()
            }

            // 4. Planificação
            val publicacoesCount = try {
                db.publicacaoDao().getAllPublicacoes().size
            } catch (e: Exception) {
                0
            }
            val planificacaoVal = when {
                publicacoesCount == 0 -> 0f
                else -> ((publicacoesCount * 30f).coerceIn(0f, 100f) * fatorDecaimento * fatorCompromisso).toFloat()
            }

            // 5. Acompanhamento dos Alunos (exige notas sincronizadas)
            val pendentesCount = try {
                db.notaPendenteDao().getQuantidadePendentes()
            } catch (e: Exception) {
                0
            }
            val acompanhamentoVal = when {
                totalAlunos == 0 -> 0f
                else -> {
                    val penalizacaoSync = if (pendentesCount > 0) 0.5f else 1.0f
                    val fatorNotas = (avaliacoesVal * 0.7f)
                    val fatorDocs = (existente.documentosGeradosCount * 5f).coerceAtMost(30f)
                    ((fatorNotas + fatorDocs) * penalizacaoSync * fatorDecaimento * fatorCompromisso).toFloat().coerceIn(0f, 100f)
                }
            }

            // 6. Cumprimento de Prazos
            val prazosVal = when {
                totalTurmas == 0 -> 0f
                else -> {
                    val fatorNotasCompletas = if (avaliacoesVal >= 60f) avaliacoesVal else avaliacoesVal * 0.7f
                    val fatorUso = if (existente.documentosGeradosCount > 0) 25f else 0f
                    ((fatorNotasCompletas * 0.75f + fatorUso) * fatorDecaimento * fatorCompromisso).toFloat().coerceIn(0f, 100f)
                }
            }

            val pontosBase = (gestaoVal + avaliacoesVal + prazosVal + acompanhamentoVal + assiduidadeVal + planificacaoVal).toInt() * 3
            val pontosDocs = existente.documentosGeradosCount * 40
            val totalPontos = pontosBase + pontosDocs
            val nivel = (totalPontos / 300) + 1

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

            dao.insertOrUpdate(entidadeAtualizada)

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
                    Log.e(TAG, "Erro ao enviar caracteristicas para o Firebase", e)
                }
            }

            entidadeAtualizada
        }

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
        }
    }
}

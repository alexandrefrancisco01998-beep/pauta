package com.ap.pautaa.worker

import android.content.Context
import android.util.Log
import androidx.work.*
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.main.backup.BackupTurmaEnviador
import com.ap.pautaa.main.ui.notas.NotaPendente
import com.ap.pautaa.main.ui.notas.NotasSyncRemoto
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class NotasSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null || !ProStatusChecker.isPro(currentUser.uid)) {
            Log.d(TAG, "Usuário sem plano PRO ativo — cancelando envio de notas para a nuvem.")
            val db = AppDatabase.getDatabase(applicationContext)
            db.notaPendenteDao().deleteByIds(db.notaPendenteDao().getTodasPendentes().map { it.id })
            return@withContext Result.success()
        }

        val db = AppDatabase.getDatabase(applicationContext)
        val pendentesDao = db.notaPendenteDao()
        val pendentes = pendentesDao.getTodasPendentes()

        if (pendentes.isEmpty()) {
            Log.d(TAG, "Nenhuma nota pendente para sincronizar.")
            return@withContext Result.success()
        }

        Log.d(TAG, "Iniciando sincronização de ${pendentes.size} notas pendentes...")

        val syncRemoto = NotasSyncRemoto()
        val alunoHelper = AlunoHelper(applicationContext)

        // Agrupa por turmaId e disciplinaId
        val grupos = pendentes.groupBy {
            val turma = it.codigoUnicoTurma?.takeIf { codigo -> codigo.isNotBlank() }
                ?: it.turmaId.toString()
            val disciplina =
                it.codigoUnicoDisciplina?.takeIf { codigo -> codigo.isNotBlank() }
                    ?: it.disciplinaId.toString()
            "$turma:$disciplina"
        }
        val idsSucesso = mutableListOf<Long>()
        var teveErro = false

        for ((_, notasDoGrupo) in grupos) {
            val primeira = notasDoGrupo.first()
            var codigoTurma = primeira.codigoUnicoTurma
            var codigoDisc = primeira.codigoUnicoDisciplina

            // Tenta obter códigos do DB local se estiverem em falta
            if (codigoTurma.isNullOrBlank()) {
                val turmaLocal = db.turmaDao().getTurmaById(primeira.turmaId)
                codigoTurma = turmaLocal?.codigo_unico
            }
            if (codigoDisc.isNullOrBlank()) {
                val discLocal = db.disciplinaDao().buscarPorId(primeira.disciplinaId)
                codigoDisc = discLocal?.codigo_unico
            }

            // Se ainda não existirem códigos na nuvem (turma/disciplina recém-criada localmente),
            // executa o BackupTurmaEnviador para registar a turma/disciplinas no Firebase e obter os códigos.
            if (codigoTurma.isNullOrBlank() || codigoDisc.isNullOrBlank()) {
                val turmaLocal = db.turmaDao().getTurmaById(primeira.turmaId)
                if (turmaLocal != null) {
                    val res = BackupTurmaEnviador.enviar(
                        context = applicationContext,
                        appDatabase = db,
                        alunoHelper = alunoHelper,
                        turma = turmaLocal
                    )
                    if (res is BackupTurmaEnviador.Resultado.Sucesso) {
                        codigoTurma = res.codigoTurma
                        val discAtualizada = db.disciplinaDao().buscarPorId(primeira.disciplinaId)
                        codigoDisc = discAtualizada?.codigo_unico
                    }
                }
            }

            if (codigoTurma.isNullOrBlank() || codigoDisc.isNullOrBlank()) {
                Log.w(TAG, "Não foi possível obter código único para turma ${primeira.turmaId} / disciplina ${primeira.disciplinaId}")
                teveErro = true
                continue
            }

            val payloadNotas = notasDoGrupo.map { p ->
                // Atualiza código único do aluno se estiver em falta
                var codAluno = p.codigoUnicoAluno
                if (codAluno.isNullOrBlank()) {
                    val aluno = alunoHelper.getAlunoById(p.alunoId)
                    codAluno = aluno?.codigoUnicoAluno
                }

                NotaPendente(
                    alunoId = p.alunoId,
                    alunoNome = p.alunoNome,
                    codigoUnicoAluno = codAluno,
                    campo = p.campo,
                    valorNovo = p.valorNovo,
                    operationId = p.operationId
                )
            }

            try {
                syncRemoto.lancarNotas(
                    turmaId = primeira.turmaId,
                    turmaNome = primeira.turmaNome,
                    codigoUnicoTurma = codigoTurma,
                    disciplinaId = primeira.disciplinaId,
                    disciplinaNome = primeira.disciplinaNome,
                    codigoUnicoDisciplina = codigoDisc,
                    professorNome = primeira.professorNome,
                    notas = payloadNotas
                )
                // Adiciona IDs processados com sucesso para apagar do Room
                idsSucesso.addAll(notasDoGrupo.map { it.id })
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao enviar lote de notas para turma $codigoTurma / disc $codigoDisc", e)
                teveErro = true
            }
        }

        if (idsSucesso.isNotEmpty()) {
            pendentesDao.deleteByIds(idsSucesso)
            Log.d(TAG, "${idsSucesso.size} notas pendentes marcadas como enviadas com sucesso.")
        }

        if (teveErro) Result.retry() else Result.success()
    }

    companion object {
        private const val TAG = "NotasSyncWorker"
        const val WORK_NAME = "notas_sync_worker"

        fun agendar(context: Context) {
            val request = OneTimeWorkRequestBuilder<NotasSyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    15, TimeUnit.SECONDS
                )
                .addTag(WORK_NAME)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
        }
    }
}

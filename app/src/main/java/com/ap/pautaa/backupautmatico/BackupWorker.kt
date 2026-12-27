package com.ap.pautaa.backupautmatico

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.main.backup.BackupTurmaEnviador
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth

class BackupWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        private const val TAG = "BackupWorker"
    }

    override suspend fun doWork(): Result {
        Log.d(TAG, "BACKUP AUTOMÁTICO INICIADO")

        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null || !ProStatusChecker.isPro(currentUser.uid)) {
            Log.w(TAG, "Usuário sem plano PRO ativo — backup cancelado")
            return Result.success()
        }

        return try {
            val appDatabase = AppDatabase.getDatabase(context)
            val alunoHelper = AlunoHelper(context)

            val turmas = appDatabase.turmaDao().getAllTurmas()

            if (turmas.isEmpty()) {
                Log.w(TAG, "Nenhuma turma encontrada")
                return Result.success()
            }

            for (turma in turmas) {
                Log.d(TAG, "Fazendo backup da turma: ${turma.nome}")

                // Mesmo motor (BackupTurmaEnviador) usado pela tela de
                // guardar turma manualmente — sem diálogos, sem estado
                // de UI, só o resultado final.
                when (val resultado = BackupTurmaEnviador.enviar(
                    context = context,
                    appDatabase = appDatabase,
                    alunoHelper = alunoHelper,
                    turma = turma
                )) {
                    is BackupTurmaEnviador.Resultado.Sucesso -> {
                        Log.d(TAG, "Turma '${turma.nome}' | Código: ${resultado.codigoTurma}")
                    }
                    is BackupTurmaEnviador.Resultado.Falha -> {
                        Log.e(TAG, "Erro na turma '${turma.nome}': ${resultado.motivo}")
                    }
                }
            }

            Log.d(TAG, "BACKUP MANUAL CONCLUÍDO COM SUCESSO")
            BackupAgendador.salvarDataUltimoBackup(context)
            Result.success()

        } catch (e: Exception) {
            Log.e(TAG, "Erro geral: ${e.message}", e)
            Result.retry()
        }
    }
}
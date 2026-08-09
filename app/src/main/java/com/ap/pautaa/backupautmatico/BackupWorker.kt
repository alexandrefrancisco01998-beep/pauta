package com.ap.pautaa.backupautmatico



import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.BackupManager
import com.ap.pautaa.GoogleDriveHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Calendar
import kotlin.coroutines.resume

class BackupWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        private const val TAG = "BackupWorker"
    }

    override suspend fun doWork(): Result {
        Log.d(TAG, " BACKUP AUTOMÁTICO INICIADO ")

        // O PeriodicWorkRequest é diário (24h), mas o SO pode disparar fora do
        // horário previsto (Doze, otimização de bateria, etc). Por segurança,
        // só executa o backup se estiver dentro da janela 17h-22h; fora dela,
        // apenas encerra sem fazer nada (a próxima execução diária corrige o horário).
        val horaAtual = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (horaAtual < BackupAgendador.HORA_INICIO || horaAtual >= BackupAgendador.HORA_FIM) {
            Log.d(TAG, "Fora da janela permitida (${BackupAgendador.HORA_INICIO}h-${BackupAgendador.HORA_FIM}h), hora atual: ${horaAtual}h — backup ignorado")
            return Result.success()
        }

        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null) {
            Log.w(TAG, "Usuário não autenticado — backup cancelado")
            return Result.failure()
        }

        return try {
            val appDatabase = AppDatabase.getDatabase(context)
            val alunoHelper = AlunoHelper(context)
            val googleDriveHelper = GoogleDriveHelper(context)

            val turmas = appDatabase.turmaDao().getAllTurmas()

            if (turmas.isEmpty()) {
                Log.w(TAG, "Nenhuma turma encontrada")
                return Result.success()
            }

            val backupManager = BackupManager(context, appDatabase, alunoHelper)

            for (turma in turmas) {
                Log.d(TAG, "Fazendo backup da turma: ${turma.nome}")

                // Chama exactamente o mesmo método que o utilizador chama manualmente
                suspendCancellableCoroutine { continuation ->
                    backupManager.fazerBackupSilencioso(
                        turma = turma,
                        onSucesso = { codigo, _ ->
                            Log.d(TAG, " Turma '${turma.nome}' | Código: $codigo")
                            continuation.resume(Unit)
                        },
                        onErro = { erro ->
                            Log.e(TAG, "Erro na turma '${turma.nome}': $erro")
                            continuation.resume(Unit)
                        }
                    )
                }
            }

            Log.d(TAG, " BACKUP AUTOMÁTICO CONCLUÍDO ")
            Result.success()

        } catch (e: Exception) {
            Log.e(TAG, "Erro geral: ${e.message}", e)
            Result.retry()
        }
    }
}

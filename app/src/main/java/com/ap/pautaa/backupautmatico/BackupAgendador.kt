package com.ap.pautaa.backupautmatico

import android.content.Context
import android.util.Log
import androidx.work.*

object BackupAgendador {

    private const val TAG = "BackupAgendador"
    private const val WORK_NAME = "backup_automatico_pautaa"

    private const val PREFS_NAME = "backup_prefs"
    private const val KEY_ULTIMO_BACKUP = "ultimo_backup_timestamp"

    /**
     * O agendamento automático periódico foi desativado para evitar gravações
     * desnecessárias no Cloud Firestore. Cancela qualquer agendamento anterior existente.
     */
    fun activar(context: Context) {
        cancelar(context)
        Log.d(TAG, "Agendamento periódico desativado. Utilizando apenas backup manual sob procura.")
    }

    fun executarAgora(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<BackupWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueue(workRequest)
        Log.d(TAG, "Backup manual imediato enfileirado")
    }

    fun cancelar(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        Log.d(TAG, "Trabalho periódico de backup cancelado")
    }

    fun salvarDataUltimoBackup(context: Context, timestamp: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_ULTIMO_BACKUP, timestamp)
            .apply()
    }

    fun obterDataUltimoBackup(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_ULTIMO_BACKUP, 0L)
    }
}
package com.ap.pautaa.backupautmatico

import android.content.Context
import android.util.Log
import androidx.work.*
import java.util.Calendar
import java.util.concurrent.TimeUnit

object BackupAgendador {

    private const val TAG = "BackupAgendador"
    private const val WORK_NAME = "backup_automatico_pautaa"

    // Janela permitida para o backup automático rodar
    const val HORA_INICIO = 17
    const val HORA_FIM = 22

    fun activar(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .build()

        // Roda 1x por dia (24h). O horário exato dentro da janela é controlado
        // pelo delay inicial + pela verificação de janela dentro do Worker.
        val workRequest = PeriodicWorkRequestBuilder<BackupWorker>(
            24, TimeUnit.HOURS
        )
            .setInitialDelay(calcularDelayInicial(), TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS
            )
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )

        Log.d(TAG, " Backup automático activado (1x/dia, janela ${HORA_INICIO}h-${HORA_FIM}h)")
    }

    /**
     * Calcula quanto tempo falta até o próximo horário-alvo dentro da janela
     * (usa o início da janela, HORA_INICIO, como horário-alvo).
     * Se já passou da hora hoje, agenda para amanhã.
     */
    private fun calcularDelayInicial(): Long {
        val agora = Calendar.getInstance()
        val alvo = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, HORA_INICIO)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (!alvo.after(agora)) {
            alvo.add(Calendar.DAY_OF_YEAR, 1)
        }

        return alvo.timeInMillis - agora.timeInMillis
    }

    fun executarAgora(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<BackupWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueue(workRequest)
        Log.d(TAG, " Backup imediato enfileirado")
    }

    fun cancelar(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        Log.d(TAG, "Backup automático cancelado")
    }
}
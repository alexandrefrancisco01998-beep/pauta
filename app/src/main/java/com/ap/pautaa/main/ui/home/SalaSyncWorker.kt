package com.ap.pautaa.sala

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.Constraints
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Worker que roda em segundo plano (mesmo com o app fechado) e
 * atualiza o cache local (SQLite, via [SalasHelper]) com os dados mais
 * recentes do Firestore, quando há internet disponível.
 *
 * Não mexe na UI — só mantém o SQLite atualizado, para que na próxima
 * vez que o usuário abrir o app a Home já mostre dados recentes antes
 * mesmo de tentar falar com o Firestore.
 *
 * Para agendar (ex: no Application.onCreate ou logo após o login):
 *
 * ```
 * SalaSyncWorker.agendar(context)
 * ```
 */
class SalaSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val firestore = FirebaseFirestore.getInstance()
        val salasHelper = SalasHelper.getInstance(applicationContext)

        return try {
            val criadorSnap = firestore.collection("users").document(uid)
                .collection("minhasSalas").get().await()
            val membroSnap = firestore.collection("users").document(uid)
                .collection("salasComoMembro").get().await()

            val criadorIds = criadorSnap.documents.map { it.id }
            val membroIds = membroSnap.documents.map { it.id }
            val todoIds = (criadorIds + membroIds).distinct()

            val salasDocs = coroutineScope {
                todoIds.map { salaId ->
                    async {
                        runCatching {
                            val doc = firestore.collection("salas").document(salaId).get().await()
                            if (!doc.exists() || doc.getBoolean("ativa") == false) return@runCatching null
                            salaId to SalaRef(
                                salaId = doc.id,
                                nome = doc.getString("nome") ?: "",
                                classe = doc.getString("classe") ?: "",
                                codigo = doc.getString("codigo") ?: "",
                                cor = doc.getString("cor") ?: "",
                                tipo = if (salaId in criadorIds) "criador" else "membro",
                                ultimaAtividade = doc.getTimestamp("ultimaAtividade") ?: Timestamp.now()
                            )
                        }.getOrNull()
                    }
                }.map { it.await() }.filterNotNull().toMap()
            }

            val criador = criadorIds.distinct().mapNotNull { salasDocs[it] }
            val membro = membroIds.distinct().mapNotNull { salasDocs[it] }
            salasHelper.salvarSalas(criador, membro)

            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Sem internet ou erro do Firestore: tenta de novo mais
            // tarde, sem apagar o cache local existente.
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "sala_sync_periodico"

        /** Agenda a sincronização passiva a cada 6h, só com internet. */
        fun agendar(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<SalaSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

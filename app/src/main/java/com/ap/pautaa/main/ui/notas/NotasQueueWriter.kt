package com.ap.pautaa.main.ui.notas

import android.content.Context
import android.util.Log
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.entity.NotaPendenteEntity
import com.ap.pautaa.worker.NotasSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitAll

internal class NotasQueueWriter(
    context: Context,
    private val persistenceScope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val writeMutex = Mutex()
    private val lock = Any()
    private val writeVersions = HashMap<String, Long>()
    private val writeFailures = HashMap<String, Throwable>()
    private val pendingWrites = mutableSetOf<Deferred<Unit>>()
    private var nextVersion = 0L

    fun guardar(nota: NotaPendenteEntity) {
        val version = synchronized(lock) {
            ++nextVersion
            writeVersions[nota.queueKey] = nextVersion
            nextVersion
        }
        val write = persistenceScope.async(
            context = Dispatchers.IO,
            start = CoroutineStart.LAZY
        ) {
            writeMutex.withLock {
                val isLatest = synchronized(lock) {
                    writeVersions[nota.queueKey] == version
                }
                if (isLatest) {
                    try {
                        AppDatabase.getDatabase(appContext)
                            .notaPendenteDao()
                            .insertOrUpdate(nota)
                        synchronized(lock) { writeFailures.remove(nota.queueKey) }
                    } catch (e: Exception) {
                        synchronized(lock) {
                            if (writeVersions[nota.queueKey] == version) {
                                writeFailures[nota.queueKey] = e
                            }
                        }
                        throw e
                    }
                }
            }
        }
        synchronized(lock) { pendingWrites.add(write) }
        write.invokeOnCompletion {
            synchronized(lock) { pendingWrites.remove(write) }
        }
        write.start()
    }

    fun sincronizarQuandoPronto(externalScope: CoroutineScope) {
        externalScope.launch {
            try {
                while (true) {
                    val writes = synchronized(lock) { pendingWrites.toList() }
                    if (writes.isEmpty()) break
                    writes.awaitAll()
                }
                val failure = synchronized(lock) { writeFailures.values.firstOrNull() }
                if (failure != null) throw failure
                NotasSyncWorker.agendar(appContext)
            } catch (e: Exception) {
                Log.e("NotasQueueWriter", "Não foi possível guardar as notas pendentes para sincronização", e)
            }
        }
    }
}

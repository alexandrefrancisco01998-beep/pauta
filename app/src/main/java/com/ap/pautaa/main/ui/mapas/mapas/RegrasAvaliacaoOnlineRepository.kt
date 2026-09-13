package com.ap.pautaa.mapas.mapas

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Persistência das Regras de Avaliação para SALAS ONLINE — mesmo modelo de dados de
 * [RegrasAvaliacaoTurma], mas 100% Firestore (sem cache local em SharedPreferences),
 * já que a sala em si só existe online e as regras devem valer para todos os
 * professores que acedem à mesma sala.
 *
 * Esquema: salas/{salaId}/config/regrasAvaliacao
 */
object RegrasAvaliacaoOnlineRepository {

    private const val TAG = "RegrasAvaliacaoOnline"

    private fun doc(firestore: FirebaseFirestore, salaId: String) =
        firestore.collection("salas")
            .document(salaId)
            .collection("config")
            .document("regrasAvaliacao")

    /** Busca as regras da sala; se não existir ou falhar, devolve os defaults. */
    suspend fun buscar(firestore: FirebaseFirestore, salaId: String): RegrasAvaliacaoTurma {
        return try {
            val snapshot = doc(firestore, salaId).get().await()
            if (snapshot.exists()) {
                RegrasAvaliacaoTurma.fromMap(snapshot.data)
            } else {
                RegrasAvaliacaoTurma()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao buscar regras de avaliação (sala=$salaId): ${e.message}")
            RegrasAvaliacaoTurma()
        }
    }

    /** Salva as regras da sala no Firestore. */
    suspend fun salvar(firestore: FirebaseFirestore, salaId: String, regras: RegrasAvaliacaoTurma) {
        try {
            doc(firestore, salaId).set(regras.toMap()).await()
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao salvar regras de avaliação (sala=$salaId): ${e.message}")
        }
    }
}

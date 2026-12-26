package com.ap.pautaa.payment.firebase

import android.content.Context
import com.ap.pautaa.R
import com.ap.pautaa.payment.model.PaymentRecord
import com.ap.pautaa.payment.model.PaymentResponse
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirebasePaymentRepository {

    private val db = FirebaseFirestore.getInstance()
    private val functions = FirebaseFunctions.getInstance("us-central1")
    private val paymentsCol get() = db.collection("payments")

    // ─────────────────────────────────────────────────────────────────
    // FIRESTORE — Gravar registo inicial (pending)
    // ─────────────────────────────────────────────────────────────────
    suspend fun savePaymentRecord(record: PaymentRecord): String {
        val doc = if (record.paymentId.isNotBlank()) {
            paymentsCol.document(record.paymentId)
        } else {
            paymentsCol.document()
        }
        doc.set(record).await()
        return doc.id
    }

    // ─────────────────────────────────────────────────────────────────
    // FIRESTORE — Actualizar status após resposta da API
    // ─────────────────────────────────────────────────────────────────
    suspend fun updatePaymentStatus(
        docId: String,
        status: String,
        reference: String = "",
        transactionId: String = ""
    ) {
        val updates = mutableMapOf<String, Any>(
            "status" to status,
            "updatedAt" to System.currentTimeMillis()
        )
        if (reference.isNotBlank()) updates["reference"] = reference
        if (transactionId.isNotBlank()) updates["transactionId"] = transactionId

        paymentsCol.document(docId).update(updates).await()
    }

    // ─────────────────────────────────────────────────────────────────
    // FIRESTORE — Escutar mudanças de estado em tempo real
    // ─────────────────────────────────────────────────────────────────
    fun listenPaymentStatus(docId: String): Flow<PaymentRecord?> = callbackFlow {
        var reg: ListenerRegistration? = null
        reg = paymentsCol.document(docId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                trySend(snap?.toObject(PaymentRecord::class.java))
            }
        awaitClose { reg?.remove() }
    }

    // ─────────────────────────────────────────────────────────────────
    // FIREBASE FUNCTIONS — Processar pagamento via Cloud Function
    // ─────────────────────────────────────────────────────────────────
    suspend fun processPaymentViaFunction(
        context: Context? = null,
        method: String,         // "mpesa" | "emola"
        amount: Double,
        phone: String,
        sourceId: String = "",
        customerName: String = "",
        customerEmail: String = ""
    ): PaymentResponse {
        val data = hashMapOf<String, Any>(
            "payment_method" to method,
            "amount" to amount,
            "currency" to "MZN",
            "phone" to phone,
            "source" to "app",
            "customer_name" to customerName,
            "customer_email" to customerEmail
        )
        if (sourceId.isNotBlank()) {
            data["source_id"] = sourceId
        }

        return try {
            val result = functions
                .getHttpsCallable("processDebitoPayment")
                .call(data)
                .await()

            val rawData = result.getData()
            val map = when (rawData) {
                is Map<*, *> -> rawData.entries.associate { it.key.toString() to it.value }
                else -> emptyMap()
            }

            PaymentResponse(
                success = map["success"] as? Boolean ?: false,
                payment_id = map["payment_id"] as? String,
                payment_method = (map["payment_method"] as? String) ?: method,
                status = map["status"] as? String,
                transactionId = map["transactionId"] as? String,
                reference = map["reference"] as? String,
                awaiting_confirmation = map["awaiting_confirmation"] as? Boolean ?: false,
                error = map["error"] as? String
            )
        } catch (e: Exception) {
            val cleanMessage = (e.message ?: "Desconhecido").replace(Regex("%\\d*\\$[dsf]"), "")
            PaymentResponse(success = false, error = "Erro na Cloud Function: $cleanMessage")
        }
    }

    // ─────────────────────────────────────────────────────────────────
    // FIREBASE FUNCTIONS — Verificar estado via Cloud Function
    // ─────────────────────────────────────────────────────────────────
    suspend fun checkStatusViaFunction(
        context: Context? = null,
        paymentId: String
    ): PaymentResponse {
        return try {
            val result = functions
                .getHttpsCallable("checkDebitoPayStatus")
                .call(hashMapOf("payment_id" to paymentId))
                .await()

            val rawData = result.getData()
            val map = when (rawData) {
                is Map<*, *> -> rawData.entries.associate { it.key.toString() to it.value }
                else -> emptyMap()
            }

            PaymentResponse(
                success = map["success"] as? Boolean ?: false,
                payment_id = (map["payment_id"] as? String) ?: paymentId,
                status = map["status"] as? String,
                payment_method = map["payment_method"] as? String,
                reference = map["reference"] as? String,
                error = map["error"] as? String
            )
        } catch (e: Exception) {
            val cleanMessage = (e.message ?: "Desconhecido").replace(Regex("%\\d*\\$[dsf]"), "")
            PaymentResponse(success = false, error = "Erro ao verificar estado: $cleanMessage")
        }
    }
}

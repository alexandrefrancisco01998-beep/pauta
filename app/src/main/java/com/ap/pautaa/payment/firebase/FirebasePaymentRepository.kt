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

data class ProAccessStatus(
    val isPro: Boolean,
    val expiresAt: String? = null
)

class FirebasePaymentRepository {

    private val db = FirebaseFirestore.getInstance()
    private val functions = FirebaseFunctions.getInstance("us-central1")
    private val paymentsCol get() = db.collection("payments")

    // ─────────────────────────────────────────────────────────────────
    // FIRESTORE — Escutar mudanças de estado em tempo real
    // (Somente leitura no cliente; escrita é feita pelo backend/webhook)
    // ─────────────────────────────────────────────────────────────────
    fun listenPaymentStatus(docId: String): Flow<PaymentRecord?> = callbackFlow {
        var reg: ListenerRegistration? = null
        reg = paymentsCol.document(docId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val record = if (snap != null && snap.exists()) {
                    snap.toObject(PaymentRecord::class.java)?.copy(
                        paymentId = snap.id
                    )
                } else {
                    null
                }
                trySend(record)
            }
        awaitClose { reg?.remove() }
    }

    // ─────────────────────────────────────────────────────────────────
    // FIREBASE FUNCTIONS — Processar pagamento via Cloud Function
    // ─────────────────────────────────────────────────────────────────
    suspend fun processPaymentViaFunction(
        context: Context? = null,
        method: String,         // "mpesa" | "emola"
        amount: Double,         // Enviado apenas para auditoria; backend define o preço oficial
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

            @Suppress("UNCHECKED_CAST")
            val map = result.getData() as? Map<String, Any?> ?: emptyMap()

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
            val erroMsg = context?.getString(R.string.payment_erro_cloud_function, e.message ?: "")
                ?: (e.message ?: "Erro na Cloud Function")
            PaymentResponse(success = false, error = erroMsg)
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

            @Suppress("UNCHECKED_CAST")
            val map = result.getData() as? Map<String, Any?> ?: emptyMap()

            PaymentResponse(
                success = map["success"] as? Boolean ?: false,
                payment_id = (map["payment_id"] as? String) ?: paymentId,
                status = map["status"] as? String,
                payment_method = map["payment_method"] as? String,
                reference = map["reference"] as? String,
                error = map["error"] as? String
            )
        } catch (e: Exception) {
            val erroMsg = context?.getString(R.string.payment_erro_verificar_estado, e.message ?: "")
                ?: (e.message ?: "Erro ao verificar estado")
            PaymentResponse(success = false, error = erroMsg)
        }
    }

    // ─────────────────────────────────────────────────────────────────
    // FIREBASE FUNCTIONS — Verificar acesso PRO no backend
    // ─────────────────────────────────────────────────────────────────
    suspend fun verificarAcessoPro(uid: String? = null): ProAccessStatus {
        return try {
            val payload = if (uid != null) hashMapOf("uid" to uid) else hashMapOf<String, Any>()
            val result = functions
                .getHttpsCallable("verificarAcessoPro")
                .call(payload)
                .await()

            @Suppress("UNCHECKED_CAST")
            val map = result.getData() as? Map<String, Any?> ?: emptyMap()

            ProAccessStatus(
                isPro = map["isPro"] as? Boolean ?: false,
                expiresAt = map["expira_em"] as? String
            )
        } catch (_: Exception) {
            ProAccessStatus(isPro = false, expiresAt = null)
        }
    }
}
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
    // (útil para e-Mola async: webhook actualiza Firestore → app reage)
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
    // (a Function chama a Debito Pay API do lado do servidor,
    //  guarda em Firestore e devolve o resultado ao app)
    // ─────────────────────────────────────────────────────────────────
    suspend fun processPaymentViaFunction(
        context: Context? = null,
        method: String,         // "mpesa" | "emola"
        merchantId: String,
        walletCode: String,
        amount: Double,
        phone: String,
        sourceId: String,
        customerName: String = "",
        customerEmail: String = ""
    ): PaymentResponse {
        val data = hashMapOf(
            "payment_method" to method,
            "merchant_id" to merchantId,
            "wallet_code" to walletCode,
            "amount" to amount,
            "currency" to "MZN",
            "phone" to phone,
            "source" to "app",
            "source_id" to sourceId,
            "customer_name" to customerName,
            "customer_email" to customerEmail
        )

        return try {
            val result = functions
                .getHttpsCallable("processDebitoPayment")
                .call(data)
                .await()

            @Suppress("UNCHECKED_CAST")
            val map = result.getData() as? Map<String, Any> ?: emptyMap()

            PaymentResponse(
                success = map["success"] as? Boolean ?: false,
                payment_id = map["payment_id"] as? String,
                payment_method = map["payment_method"] as? String,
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
    suspend fun checkStatusViaFunction(context: Context? = null, paymentId: String): PaymentResponse {
        return try {
            val result = functions
                .getHttpsCallable("checkDebitoPayStatus")
                .call(hashMapOf("payment_id" to paymentId))
                .await()

            @Suppress("UNCHECKED_CAST")
            val map = result.getData() as? Map<String, Any> ?: emptyMap()

            PaymentResponse(
                success = map["success"] as? Boolean ?: false,
                payment_id = map["payment_id"] as? String,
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
}
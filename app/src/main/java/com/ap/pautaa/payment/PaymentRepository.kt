package com.ap.pautaa.payment

import com.google.firebase.functions.FirebaseFunctions
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await

/**
 * Repositório de pagamentos PRO do Pautaa.
 *
 * Chama exclusivamente as Cloud Functions `criarPagamentoPro` e
 * `consultarEstadoPagamento` — autenticadas via Firebase ID Token,
 * seguindo o mesmo padrão de `criarSala`, `entrarNaSala`, etc.
 *
 * Nenhuma chave da Debito Pay existe neste código.
 */
class PaymentRepository(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("us-central1"),
    private val gson: Gson = Gson()
) {

    /**
     * Inicia o pagamento da assinatura PRO.
     *
     * - Para M-Pesa: retorna resultado síncrono (status "success"/"failed").
     * - Para e-Mola/mKesh: retorna "pending" + payment_id (usar [pollPaymentStatus]).
     * - Para Visa/MC e PayFast: retorna `checkout_url` (abrir em WebView).
     */
    suspend fun criarPagamentoPro(request: CreateProPaymentRequest): PaymentResult {
        val data = gson.toJsonTree(request).asJsonObject

        val result = functions
            .getHttpsCallable("criarPagamentoPro")
            .call(data.toMap())
            .await()

        return parseResult(result.data)
    }

    /**
     * Consulta o estado atual de um pagamento (fallback para quando
     * o webhook ainda não atualizou o estado local).
     */
    suspend fun consultarEstado(paymentId: String): PaymentResult {
        val data = JsonObject().apply {
            addProperty("payment_id", paymentId)
        }

        val result = functions
            .getHttpsCallable("consultarEstadoPagamento")
            .call(data.toMap())
            .await()

        return parseResult(result.data)
    }

    /**
     * Faz polling até o pagamento sair de "pending" ou atingir [maxAttempts].
     * Útil para e-Mola/mKesh enquanto se aguarda o callback.
     */
    suspend fun pollUntilResolved(
        paymentId: String,
        intervalMs: Long = 3000L,
        maxAttempts: Int = 20
    ): PaymentResult {
        repeat(maxAttempts) {
            val result = consultarEstado(paymentId)
            if (result.paymentStatus != PaymentStatus.PENDING) {
                return result
            }
            delay(intervalMs)
        }
        return consultarEstado(paymentId) // última tentativa, devolve o que houver
    }

    private fun parseResult(data: Any?): PaymentResult {
        val json = gson.toJson(data)
        return gson.fromJson(json, PaymentResult::class.java)
    }

    /** Converte um JsonObject em Map<String, Any?> exigido pelo callable. */
    private fun JsonObject.toMap(): Map<String, Any?> {
        val json = gson.toJson(this)
        @Suppress("UNCHECKED_CAST")
        return gson.fromJson(json, Map::class.java) as Map<String, Any?>
    }
}

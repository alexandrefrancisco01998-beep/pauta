package com.ap.pautaa.payment

import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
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
 *
 * IMPORTANTE: todas as chamadas são protegidas com try/catch.
 * Erros da Cloud Function (HttpsError) chegam aqui como
 * [FirebaseFunctionsException] — nunca devem propagar e crashar
 * a Activity. Em vez disso, retornamos um [PaymentResult] com
 * `success = false` e uma mensagem amigável já traduzida.
 */
class PaymentRepository(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("us-central1"),
    private val gson: Gson = Gson()
) {

    /**
     * Inicia o pagamento da assinatura PRO.
     *
     * - Para M-Pesa: retorna resultado síncrono (status "success"/"failed").
     * - Para e-Mola/mKesh: retorna "pending" + payment_id (usar [pollUntilResolved]).
     * - Para Visa/MC e PayFast: retorna `checkout_url` (abrir em WebView).
     *
     * Em caso de erro (rede, validação, ou recusa do gateway), nunca lança
     * exceção — devolve [PaymentResult] com `success = false` e `error`
     * já traduzido para o usuário.
     */
    suspend fun criarPagamentoPro(request: CreateProPaymentRequest): PaymentResult {
        return try {
            val data = gson.toJsonTree(request).asJsonObject

            val result = functions
                .getHttpsCallable("criarPagamentoPro")
                .call(data.toMap())
                .await()

            parseResult(result.getData())
        } catch (e: Exception) {
            errorResult(e)
        }
    }

    /**
     * Consulta o estado atual de um pagamento (fallback para quando
     * o webhook ainda não atualizou o estado local).
     */
    suspend fun consultarEstado(paymentId: String): PaymentResult {
        return try {
            val data = JsonObject().apply {
                addProperty("payment_id", paymentId)
            }

            val result = functions
                .getHttpsCallable("consultarEstadoPagamento")
                .call(data.toMap())
                .await()

            parseResult(result.getData())
        } catch (e: Exception) {
            errorResult(e)
        }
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

            // Se houve erro de rede/servidor no polling, devolve o erro direto
            if (!result.success && result.paymentStatus == PaymentStatus.UNKNOWN) {
                return result
            }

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

    /**
     * Converte qualquer exceção (rede, FirebaseFunctionsException, etc.)
     * num [PaymentResult] de erro com mensagem amigável em português.
     */
    private fun errorResult(e: Exception): PaymentResult {
        val rawMessage = (e as? FirebaseFunctionsException)?.message ?: e.message
        val friendlyMessage = translateGatewayError(rawMessage)

        return PaymentResult(
            success = false,
            status = "failed",
            error = friendlyMessage
        )
    }
}

/**
 * Traduz mensagens de erro vindas do gateway (Debito Pay) ou de erros
 * de rede/validação para mensagens claras e amigáveis ao usuário final.
 *
 * A Debito Pay devolve mensagens em inglês como "Insufficient balance",
 * "Invalid PIN", etc. — mapeamos as mais comuns aqui.
 */
fun translateGatewayError(rawMessage: String?): String {
    if (rawMessage == null) {
        return "Não foi possível processar o pagamento. Tente novamente."
    }

    val msg = rawMessage.lowercase()

    return when {
        // Saldo insuficiente
        msg.contains("insufficient") || msg.contains("saldo") ->
            "Saldo insuficiente. Recarregue a sua conta e tente novamente."

        // PIN incorreto
        msg.contains("pin") && (msg.contains("invalid") || msg.contains("incorrect") || msg.contains("wrong")) ->
            "PIN incorreto. Verifique o seu PIN e tente novamente."

        // Timeout / cliente não respondeu
        msg.contains("timeout") || msg.contains("not respond") || msg.contains("no response") ->
            "Tempo esgotado. Não recebemos confirmação no seu telemóvel. Tente novamente."

        // Cancelado pelo usuário
        msg.contains("cancel") ->
            "Pagamento cancelado. Tente novamente quando estiver pronto."

        // Número/telefone inválido
        msg.contains("invalid") && (msg.contains("phone") || msg.contains("number") || msg.contains("telefone")) ->
            "Número de telefone inválido. Verifique e tente novamente."

        // Carteira/configuração (erro do nosso lado, não do usuário)
        msg.contains("carteira") || msg.contains("wallet") ->
            "Pagamento indisponível neste momento. Tente novamente mais tarde."

        // Limite/valor inválido
        msg.contains("amount") || msg.contains("valor") || msg.contains("minimum") ->
            "Valor de pagamento inválido."

        // Limite de requisições
        msg.contains("rate limit") ->
            "Muitas tentativas seguidas. Aguarde um momento e tente novamente."

        // Erro de rede genérico
        msg.contains("network") || msg.contains("unable to resolve host") ->
            "Sem ligação à internet. Verifique a sua conexão e tente novamente."

        // Sessão/autenticação
        msg.contains("unauthenticated") || msg.contains("unauthorized") ->
            "A sua sessão expirou. Saia e entre novamente no aplicativo."

        // Fallback: mostra a mensagem original (pode ser útil para suporte)
        else -> "Não foi possível concluir o pagamento. ($rawMessage)"
    }
}
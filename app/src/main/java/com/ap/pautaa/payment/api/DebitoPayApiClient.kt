package com.ap.pautaa.payment.api

import com.ap.pautaa.payment.model.PaymentRequest
import com.ap.pautaa.payment.model.PaymentResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class DebitoPayApiClient(private val apiKey: String) {

    companion object {
        private const val BASE_URL =
            "https://gyqoaningqhurhvdugne.supabase.co/functions/v1"
        private const val ORCHESTRATOR = "$BASE_URL/payment-orchestrator"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    // ── Criar pagamento ───────────────────────────────────────────
    suspend fun processPayment(req: PaymentRequest): PaymentResponse =
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply {
                put("action", req.action)
                put("payment_method", req.payment_method)
                put("merchant_id", req.merchant_id)
                put("wallet_code", req.wallet_code)
                put("amount", req.amount)
                put("currency", req.currency)
                put("phone", req.phone)
                put("source", req.source)
                put("source_id", req.source_id)
                if (req.customer_name.isNotBlank()) put("customer_name", req.customer_name)
                if (req.customer_email.isNotBlank()) put("customer_email", req.customer_email)
            }

            val httpReq = Request.Builder()
                .url(ORCHESTRATOR)
                .post(body.toString().toRequestBody(JSON_MEDIA))
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("X-Idempotency-Key", UUID.randomUUID().toString())
                .build()

            return@withContext try {
                http.newCall(httpReq).execute().use { resp ->
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    parseResponse(json)
                }
            } catch (e: Exception) {
                PaymentResponse(success = false, error = e.message ?: "Erro de rede")
            }
        }

    // ── Consultar estado ──────────────────────────────────────────
    suspend fun checkStatus(paymentId: String): PaymentResponse =
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply {
                put("action", "check-status")
                put("payment_id", paymentId)
            }

            val httpReq = Request.Builder()
                .url(ORCHESTRATOR)
                .post(body.toString().toRequestBody(JSON_MEDIA))
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .build()

            return@withContext try {
                http.newCall(httpReq).execute().use { resp ->
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    // check-status devolve { success, payment: { ... } }
                    if (json.has("payment")) {
                        val p = json.getJSONObject("payment")
                        PaymentResponse(
                            success = json.optBoolean("success", false),
                            payment_id = p.optString("id"),
                            status = p.optString("status"),
                            payment_method = p.optString("payment_method"),
                            reference = p.optString("provider_reference")
                        )
                    } else {
                        parseResponse(json)
                    }
                }
            } catch (e: Exception) {
                PaymentResponse(success = false, error = e.message ?: "Erro de rede")
            }
        }

    // ── Parse genérico ────────────────────────────────────────────
    private fun parseResponse(json: JSONObject) = PaymentResponse(
        success = json.optBoolean("success", false),
        payment_id = json.optString("payment_id").ifBlank { null },
        payment_method = json.optString("payment_method").ifBlank { null },
        status = json.optString("status").ifBlank { null },
        transactionId = json.optString("transactionId").ifBlank { null },
        reference = json.optString("reference").ifBlank { null },
        awaiting_confirmation = json.optBoolean("awaiting_confirmation", false),
        error = json.optString("error").ifBlank { null }
    )
}

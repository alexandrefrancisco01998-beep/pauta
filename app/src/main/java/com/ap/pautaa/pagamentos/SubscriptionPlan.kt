package com.ap.pautaa.pagamentos

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

// ============================================================================
// ENUMS
// ============================================================================

enum class PlanType {
    MONTHLY, ANNUAL
}

enum class PaymentMethod {
    EMOLA, MPESA
}

enum class SubscriptionStatus {
    ACTIVE,           // Assinatura ativa
    EXPIRED,          // Expirada
    EXPIRING_SOON,    // Vai expirar em 3 dias
    GRACE_PERIOD,     // Período de graça (7 dias após expirar)
    NO_SUBSCRIPTION   // Nunca teve assinatura
}

// ============================================================================
// DATA CLASSES
// ============================================================================

data class SubscriptionPlan(
    val type: PlanType,
    val price: Double,
    val durationDays: Int,
    val description: String
)

data class PaymentRequest(
    @SerializedName("carteira")
    val carteira: String,

    @SerializedName("numero")
    val numero: String,

    @SerializedName("quem_comprou")  //  COM ESPAÇO - conforme documentação
    val quemComprou: String,

    @SerializedName("valor")
    val valor: String,

    @SerializedName("return_url")
    val returnUrl: String
)

data class PaymentStatusResponse(
    val status: String,
    val transaction_id: String? = null,
    val amount: String? = null,
    val currency: String? = null,
    val payment_method: String? = null,
    val timestamp: String? = null
)

data class UserSubscription(
    val userId: String = "",
    val email: String = "",
    val planType: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = "",
    val paymentReference: String = "",
    val startDate: Long = 0,
    val endDate: Long = 0,
    val status: String = "active",
    val autoRenew: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastUpdated: Long = System.currentTimeMillis()
)

data class PaymentHistory(
    val paymentId: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val planType: String = "",
    val paymentMethod: String = "",
    val status: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val transactionId: String = ""
)

// ============================================================================
// MOZPAYMENT CLIENT - Comunicação com API
// ============================================================================

class MozPaymentClient(private val carteiraId: String) {

    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val JSON = "application/json; charset=utf-8".toMediaType()

    companion object {
        private const val TAG = "MozPaymentClient"
        private const val BASE_URL = "https://mozpayment.co.mz/api/1.1/wf"
        private const val EMOLA_ENDPOINT = "$BASE_URL/pagamentorotativoemola"
        private const val MPESA_ENDPOINT = "$BASE_URL/pagamentorotativompesa"
        private const val STATUS_ENDPOINT = "$BASE_URL/payment_history"
    }

    /**
     * Valida número de telefone moçambicano
     * Aceita formatos:
     * - 84XXXXXXX (9 dígitos)
     * - 258 84XXXXXXX (com código do país)
     * - 25884XXXXXXX (sem espaço)
     */
    fun validatePhoneNumber(number: String): Boolean {
        // Remove espaços, traços e parênteses
        val cleanNumber = number.replace(Regex("[\\s\\-()]"), "")

        Log.d(TAG, " Validando número: $number -> Limpo: $cleanNumber")

        return when {
            // Formato: 84XXXXXXX, 85XXXXXXX, 86XXXXXXX, 87XXXXXXX (9 dígitos)
            cleanNumber.matches(Regex("^8[2-7]\\d{7}$")) -> {
                Log.d(TAG, " Formato válido: 8XXXXXXXX")
                true
            }
            // Formato: 25884XXXXXXX (12 dígitos com código do país)
            cleanNumber.matches(Regex("^2588[2-7]\\d{7}$")) -> {
                Log.d(TAG, " Formato válido: 2588XXXXXXXX")
                true
            }
            else -> {
                Log.e(TAG, " Formato inválido. Use: 84XXXXXXX ou 25884XXXXXXX")
                false
            }
        }
    }

    /**
     * Normaliza o número para o formato esperado pela API
     * Remove código do país se presente
     */
    fun normalizePhoneNumber(number: String): String {
        val cleanNumber = number.replace(Regex("[\\s\\-()]"), "")

        // Se tiver código do país 258, remove
        return if (cleanNumber.startsWith("258")) {
            val normalized = cleanNumber.substring(3)
            Log.d(TAG, " Número normalizado: $cleanNumber -> $normalized")
            normalized
        } else {
            Log.d(TAG, " Número já no formato correto: $cleanNumber")
            cleanNumber
        }
    }

    /**
     * Inicia pagamento com Emola
     * @param phoneNumber Número de telefone que efetuará o pagamento
     * @param userEmail Email do usuário logado (quem comprou)
     * @param amount Valor da compra
     * @param returnUrl URL de retorno após pagamento
     */


    suspend fun payWithEmola(
        phoneNumber: String,
        userEmail: String,
        amount: Double,
        returnUrl: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val normalizedNumber = normalizePhoneNumber(phoneNumber)

            val request = PaymentRequest(
                carteira = carteiraId,
                numero = normalizedNumber,
                quemComprou = userEmail,
                valor = String.format(Locale.US, "%.2f", amount), //  COM PONTO
                returnUrl = returnUrl
            )

            Log.d(TAG, " Iniciando pagamento Emola")
            Log.d(TAG, " Email: $userEmail")
            Log.d(TAG, " Telefone original: $phoneNumber")
            Log.d(TAG, " Telefone normalizado: $normalizedNumber")
            Log.d(TAG, " Valor: ${request.valor} MT")

            val response = makePostRequest(EMOLA_ENDPOINT, request)
            Log.d(TAG, " Link de pagamento recebido: $response")

            Result.success(response)
        } catch (e: Exception) {
            Log.e(TAG, " Erro no pagamento Emola: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun payWithMPesa(
        phoneNumber: String,
        userEmail: String,
        amount: Double,
        returnUrl: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val normalizedNumber = normalizePhoneNumber(phoneNumber)

            val request = PaymentRequest(
                carteira = carteiraId,
                numero = normalizedNumber,
                quemComprou = userEmail,
                valor = String.format(Locale.US, "%.2f", amount), //  COM PONTO
                returnUrl = returnUrl
            )

            Log.d(TAG, " Iniciando pagamento M-Pesa")
            Log.d(TAG, " Email: $userEmail")
            Log.d(TAG, " Telefone original: $phoneNumber")
            Log.d(TAG, " Telefone normalizado: $normalizedNumber")
            Log.d(TAG, " Valor: ${request.valor} MT")

            val response = makePostRequest(MPESA_ENDPOINT, request)
            Log.d(TAG, " Link de pagamento recebido: $response")

            Result.success(response)
        } catch (e: Exception) {
            Log.e(TAG, " Erro no pagamento M-Pesa: ${e.message}", e)
            Result.failure(e)
        }
    }


    /**
     * Verifica status do pagamento
     * @param paymentReference Referência única do pagamento
     */
    suspend fun checkPaymentStatus(
        paymentReference: String
    ): Result<PaymentStatusResponse> = withContext(Dispatchers.IO) {
        try {
            val url = "$STATUS_ENDPOINT?idpay=$paymentReference&id=$carteiraId"
            Log.d(TAG, " Verificando status do pagamento: $paymentReference")

            val response = makeGetRequest(url)
            val status = gson.fromJson(response, PaymentStatusResponse::class.java)

            Log.d(TAG, " Status recebido: ${status.status}")
            Result.success(status)
        } catch (e: Exception) {
            Log.e(TAG, " Erro ao verificar status: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Faz requisição POST
     */
    private fun makePostRequest(endpoint: String, body: Any): String {
        val jsonBody = gson.toJson(body)
        Log.d(TAG, " Request Body: $jsonBody")

        val requestBody = jsonBody.toRequestBody(JSON)

        val request = Request.Builder()
            .url(endpoint)
            .post(requestBody)
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                Log.e(TAG, " Erro HTTP ${response.code}")
                Log.e(TAG, " Response: $responseBody")

                val errorMessage = when (response.code) {
                    400 -> "Dados inválidos. Verifique o número de telefone e valor."
                    401 -> "ID da carteira inválido. Contate o suporte."
                    404 -> "Endpoint não encontrado."
                    500 -> "Erro no servidor MozPayment. Tente novamente."
                    else -> "Erro HTTP ${response.code}: $responseBody"
                }
                throw IOException(errorMessage)
            }

            if (responseBody.isEmpty()) {
                throw IOException("Resposta vazia do servidor")
            }

            Log.d(TAG, " Response: $responseBody")

            // A API pode retornar link direto ou JSON
            return if (responseBody.trim().startsWith("http")) {
                responseBody.trim()
            } else {
                try {
                    val json = gson.fromJson(responseBody, Map::class.java)
                    json["payment_url"]?.toString()
                        ?: json["link"]?.toString()
                        ?: json["url"]?.toString()
                        ?: responseBody.trim()
                } catch (e: Exception) {
                    responseBody.trim()
                }
            }
        }
    }

    /**
     * Faz requisição GET
     */
    private fun makeGetRequest(endpoint: String): String {
        val request = Request.Builder()
            .url(endpoint)
            .get()
            .addHeader("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errorBody = response.body?.string() ?: "Erro desconhecido"
                Log.e(TAG, " Erro GET ${response.code}: $errorBody")
                throw IOException("Erro HTTP ${response.code}: $errorBody")
            }

            val body = response.body?.string()
                ?: throw IOException("Resposta vazia do servidor")

            Log.d(TAG, " GET Response: $body")
            return body
        }
    }
}

// ============================================================================
// FIREBASE SUBSCRIPTION MANAGER - Gerenciamento no Firebase
// ============================================================================

class FirebaseSubscriptionManager {

    private val database = FirebaseDatabase.getInstance()
    private val auth = FirebaseAuth.getInstance()

    companion object {
        private const val TAG = "FirebaseSubscriptionManager"
    }

    /**
     * Salva assinatura do usuário
     */
    suspend fun saveSubscription(subscription: UserSubscription): Result<Unit> {
        return try {
            val userId = subscription.userId

            Log.d(TAG, " Salvando assinatura do usuário: $userId")

            // Salvar na pasta do usuário
            database.getReference("users")
                .child(userId)
                .child("subscription")
                .setValue(subscription)
                .await()

            // Salvar no histórico global
            val subscriptionId = database.getReference("subscriptions").push().key
                ?: return Result.failure(Exception("Falha ao gerar ID"))

            database.getReference("subscriptions")
                .child(subscriptionId)
                .setValue(subscription)
                .await()

            Log.d(TAG, " Assinatura salva com sucesso")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, " Erro ao salvar assinatura: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Salva histórico de pagamento
     */
    suspend fun savePaymentHistory(payment: PaymentHistory): Result<Unit> {
        return try {
            val paymentId = database.getReference("payment_history").push().key
                ?: return Result.failure(Exception("Falha ao gerar ID"))

            database.getReference("payment_history")
                .child(paymentId)
                .setValue(payment)
                .await()

            Log.d(TAG, " Histórico de pagamento salvo")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, " Erro ao salvar histórico: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Obtém assinatura do usuário
     */
    suspend fun getUserSubscription(userId: String): Result<UserSubscription?> {
        return try {
            Log.d(TAG, " Buscando assinatura do usuário: $userId")

            val snapshot = database.getReference("users")
                .child(userId)
                .child("subscription")
                .get()
                .await()

            val subscription = if (snapshot.exists()) {
                snapshot.getValue(UserSubscription::class.java)
            } else {
                null
            }

            Log.d(TAG, if (subscription != null) " Assinatura encontrada" else " Sem assinatura")
            Result.success(subscription)
        } catch (e: Exception) {
            Log.e(TAG, " Erro ao buscar assinatura: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Verifica status da assinatura
     */
    suspend fun checkSubscriptionStatus(userId: String): Result<SubscriptionStatus> {
        return try {
            val subscriptionResult = getUserSubscription(userId)

            subscriptionResult.fold(
                onSuccess = { subscription ->
                    if (subscription == null) {
                        Log.d(TAG, " Usuário sem assinatura")
                        return Result.success(SubscriptionStatus.NO_SUBSCRIPTION)
                    }

                    val currentTime = System.currentTimeMillis()
                    val daysRemaining = TimeUnit.MILLISECONDS.toDays(
                        subscription.endDate - currentTime
                    )

                    val status = when {
                        subscription.status != "active" -> {
                            Log.d(TAG, " Assinatura expirada")
                            SubscriptionStatus.EXPIRED
                        }
                        currentTime > subscription.endDate -> {
                            val daysSinceExpired = TimeUnit.MILLISECONDS.toDays(
                                currentTime - subscription.endDate
                            )
                            if (daysSinceExpired <= 7) {
                                Log.d(TAG, " Período de graça ($daysSinceExpired dias)")
                                SubscriptionStatus.GRACE_PERIOD
                            } else {
                                updateSubscriptionStatus(userId, "expired")
                                Log.d(TAG, " Assinatura expirada definitivamente")
                                SubscriptionStatus.EXPIRED
                            }
                        }
                        daysRemaining <= 3 -> {
                            Log.d(TAG, " Assinatura expirando em breve ($daysRemaining dias)")
                            SubscriptionStatus.EXPIRING_SOON
                        }
                        else -> {
                            Log.d(TAG, " Assinatura ativa ($daysRemaining dias restantes)")
                            SubscriptionStatus.ACTIVE
                        }
                    }

                    Result.success(status)
                },
                onFailure = {
                    Result.failure(it)
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, " Erro ao verificar status: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Atualiza status da assinatura
     */
    suspend fun updateSubscriptionStatus(userId: String, status: String): Result<Unit> {
        return try {
            val updates = mapOf(
                "status" to status,
                "lastUpdated" to System.currentTimeMillis()
            )

            database.getReference("users")
                .child(userId)
                .child("subscription")
                .updateChildren(updates)
                .await()

            Log.d(TAG, " Status atualizado para: $status")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, " Erro ao atualizar status: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Observa mudanças na assinatura em tempo real
     */
    fun observeSubscription(userId: String): Flow<UserSubscription?> = callbackFlow {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val subscription = snapshot.getValue(UserSubscription::class.java)
                Log.d(TAG, " Assinatura atualizada em tempo real")
                trySend(subscription)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, " Erro no listener: ${error.message}")
                close(error.toException())
            }
        }

        val ref = database.getReference("users")
            .child(userId)
            .child("subscription")

        ref.addValueEventListener(listener)

        awaitClose {
            ref.removeEventListener(listener)
        }
    }

    /**
     * Obtém ID do usuário atual
     */
    fun getCurrentUserId(): String? = auth.currentUser?.uid

    /**
     * Obtém email do usuário atual
     */
    fun getCurrentUserEmail(): String? = auth.currentUser?.email
}

// ============================================================================
// SUBSCRIPTION MANAGER - Classe principal de gerenciamento
// ============================================================================

class SubscriptionManager(private val carteiraId: String) {

    private val paymentClient = MozPaymentClient(carteiraId)
    private val firebaseManager = FirebaseSubscriptionManager()

    companion object {
        private const val TAG = "SubscriptionManager"

        val MONTHLY_PLAN = SubscriptionPlan(
            type = PlanType.MONTHLY,
            price = 15.0,
            durationDays = 30,
            description = "Assinatura Mensal - 50 MT"
        )

        val ANNUAL_PLAN = SubscriptionPlan(
            type = PlanType.ANNUAL,
            price = 150.0,
            durationDays = 365,
            description = "Assinatura Anual - 150 MT"
        )
    }

    /**
     * Inicia processo de assinatura
     * @param plan Plano escolhido (mensal ou anual)
     * @param paymentMethod Método de pagamento (Emola ou M-Pesa)
     * @param phoneNumber Número de telefone para pagamento
     * @param returnUrl URL de retorno após pagamento
     */
    suspend fun initiateSubscription(
        plan: SubscriptionPlan,
        paymentMethod: PaymentMethod,
        phoneNumber: String,
        returnUrl: String
    ): Result<String> {
        val userId = firebaseManager.getCurrentUserId()
            ?: return Result.failure(Exception("Usuário não autenticado"))

        val userEmail = firebaseManager.getCurrentUserEmail()
            ?: return Result.failure(Exception("Email não encontrado"))

        // Validar número de telefone
        if (!paymentClient.validatePhoneNumber(phoneNumber)) {
            return Result.failure(Exception("Número de telefone inválido. Use o formato: 84XXXXXXX ou 25884XXXXXXX"))
        }

        Log.d(TAG, " Iniciando assinatura")
        Log.d(TAG, " Usuário: $userEmail")
        Log.d(TAG, " Plano: ${plan.type} - ${plan.price} MT")
        Log.d(TAG, " Método: $paymentMethod")
        Log.d(TAG, " Telefone: $phoneNumber")

        return when (paymentMethod) {
            PaymentMethod.EMOLA -> {
                paymentClient.payWithEmola(
                    phoneNumber = phoneNumber,
                    userEmail = userEmail,  //  Email do usuário logado
                    amount = plan.price,
                    returnUrl = returnUrl
                )
            }
            PaymentMethod.MPESA -> {
                paymentClient.payWithMPesa(
                    phoneNumber = phoneNumber,
                    userEmail = userEmail,  //  Email do usuário logado
                    amount = plan.price,
                    returnUrl = returnUrl
                )
            }
        }
    }

    /**
     * Verifica e confirma pagamento
     * @param paymentReference Referência do pagamento retornada pela API
     * @param plan Plano que foi comprado
     * @param paymentMethod Método usado
     * @param maxRetries Número máximo de tentativas de verificação
     */
    suspend fun verifyAndConfirmPayment(
        paymentReference: String,
        plan: SubscriptionPlan,
        paymentMethod: PaymentMethod,
        maxRetries: Int = 5
    ): Result<Boolean> {
        val userId = firebaseManager.getCurrentUserId()
            ?: return Result.failure(Exception("Usuário não autenticado"))

        val userEmail = firebaseManager.getCurrentUserEmail()
            ?: return Result.failure(Exception("Email não encontrado"))

        Log.d(TAG, " Verificando pagamento: $paymentReference")
        Log.d(TAG, " Tentativas máximas: $maxRetries")

        repeat(maxRetries) { attempt ->
            delay(3000L * (attempt + 1)) // Espera progressiva: 3s, 6s, 9s...

            val statusResult = paymentClient.checkPaymentStatus(paymentReference)

            statusResult.fold(
                onSuccess = { status ->
                    Log.d(TAG, " Tentativa ${attempt + 1}/$maxRetries - Status: ${status.status}")

                    when (status.status.lowercase()) {
                        "completed", "success", "approved" -> {
                            Log.d(TAG, " Pagamento confirmado!")

                            val startDate = System.currentTimeMillis()
                            val endDate = startDate + (plan.durationDays * 24 * 60 * 60 * 1000L)

                            val subscription = UserSubscription(
                                userId = userId,
                                email = userEmail,
                                planType = plan.type.name,
                                amount = plan.price,
                                paymentMethod = paymentMethod.name,
                                paymentReference = paymentReference,
                                startDate = startDate,
                                endDate = endDate,
                                status = "active",
                                autoRenew = false
                            )

                            // Salvar assinatura
                            firebaseManager.saveSubscription(subscription).onSuccess {
                                // Salvar histórico
                                val payment = PaymentHistory(
                                    userId = userId,
                                    amount = plan.price,
                                    planType = plan.type.name,
                                    paymentMethod = paymentMethod.name,
                                    status = "completed",
                                    transactionId = status.transaction_id ?: paymentReference
                                )
                                firebaseManager.savePaymentHistory(payment)
                                Log.d(TAG, " Assinatura e histórico salvos")
                            }

                            return Result.success(true)
                        }

                        "pending", "processing" -> {
                            Log.d(TAG, " Pagamento em processamento...")
                        }

                        "failed", "cancelled" -> {
                            Log.w(TAG, " Pagamento falhou: ${status.status}")
                            return Result.success(false)
                        }

                        else -> {
                            Log.w(TAG, " Status desconhecido: ${status.status}")
                        }
                    }
                },
                onFailure = { error ->
                    Log.e(TAG, " Erro na verificação (tentativa ${attempt + 1}): ${error.message}")
                }
            )
        }

        Log.d(TAG, " Tempo limite atingido - pagamento ainda pendente")
        return Result.success(false)
    }

    /**
     * Verifica status da assinatura do usuário atual
     */
    suspend fun checkSubscriptionStatus(): Result<SubscriptionStatus> {
        val userId = firebaseManager.getCurrentUserId()
            ?: return Result.failure(Exception("Usuário não autenticado"))

        return firebaseManager.checkSubscriptionStatus(userId)
    }

    /**
     * Obtém dados da assinatura atual
     */
    suspend fun getSubscription(): Result<UserSubscription?> {
        val userId = firebaseManager.getCurrentUserId()
            ?: return Result.failure(Exception("Usuário não autenticado"))

        return firebaseManager.getUserSubscription(userId)
    }

    /**
     * Observa mudanças na assinatura em tempo real
     */
    fun observeSubscription(): Flow<UserSubscription?> {
        val userId = firebaseManager.getCurrentUserId()
            ?: return callbackFlow { close(Exception("Usuário não autenticado")) }

        return firebaseManager.observeSubscription(userId)
    }
}


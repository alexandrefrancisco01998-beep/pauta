package com.ap.pautaa.pagamentos.GerenciadorCentral


import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

/**
 *  Gerenciador central de pagamentos e assinaturas
 * Responsável por verificar status de premium, validar assinaturas e gerenciar estados
 */
class PaymentManager {

    private val database = FirebaseDatabase.getInstance()
    private val auth = FirebaseAuth.getInstance()

    companion object {
        private const val TAG = "PaymentManager"

        // Singleton pattern para acesso global
        @Volatile
        private var INSTANCE: PaymentManager? = null

        fun getInstance(): PaymentManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PaymentManager().also { INSTANCE = it }
            }
        }
    }

    /**
     *  Verifica se o usuário atual tem assinatura ativa
     * @return Result<Boolean> - true se premium ativo, false caso contrário
     */
    suspend fun isPremiumUser(): Result<Boolean> {
        return try {
            val userId = auth.currentUser?.uid
            if (userId == null) {
                Log.w(TAG, " Usuário não autenticado")
                return Result.success(false)
            }

            val status = checkSubscriptionStatus(userId)

            status.fold(
                onSuccess = { subscriptionStatus ->
                    val isPremium = subscriptionStatus == SubscriptionStatus.ACTIVE ||
                            subscriptionStatus == SubscriptionStatus.EXPIRING_SOON

                    Log.d(TAG, " Status premium: $isPremium (Status: $subscriptionStatus)")
                    Result.success(isPremium)
                },
                onFailure = { exception ->
                    Log.e(TAG, " Erro ao verificar status: ${exception.message}")
                    Result.failure(exception)
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, " Erro inesperado: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     *  Verifica o status detalhado da assinatura
     * @param userId ID do usuário Firebase
     * @return Result<SubscriptionStatus>
     */
    suspend fun checkSubscriptionStatus(userId: String): Result<SubscriptionStatus> {
        return suspendCoroutine { continuation ->
            val subscriptionRef = database.getReference("subscriptions").child(userId)

            subscriptionRef.addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) {
                        Log.d(TAG, " Nenhuma assinatura encontrada para userId: $userId")
                        continuation.resume(Result.success(SubscriptionStatus.NOT_SUBSCRIBED))
                        return
                    }

                    try {
                        val isActive = snapshot.child("isActive").getValue(Boolean::class.java) ?: false
                        val status = snapshot.child("status").getValue(String::class.java) ?: "INACTIVE"
                        val endDateStr = snapshot.child("endDate").getValue(String::class.java)

                        if (!isActive || status != "ACTIVE") {
                            Log.d(TAG, " Assinatura inativa ou expirada")
                            continuation.resume(Result.success(SubscriptionStatus.EXPIRED))
                            return
                        }

                        // Verificar data de expiração
                        if (endDateStr != null) {
                            val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault())
                            dateFormat.timeZone = TimeZone.getTimeZone("UTC")

                            val endDate = dateFormat.parse(endDateStr)
                            val now = Date()

                            if (endDate != null) {
                                when {
                                    endDate.before(now) -> {
                                        Log.d(TAG, " Assinatura expirada")
                                        continuation.resume(Result.success(SubscriptionStatus.EXPIRED))
                                    }
                                    isExpiringSoon(endDate, now) -> {
                                        Log.d(TAG, " Assinatura expirando em breve")
                                        continuation.resume(Result.success(SubscriptionStatus.EXPIRING_SOON))
                                    }
                                    else -> {
                                        Log.d(TAG, " Assinatura ativa")
                                        continuation.resume(Result.success(SubscriptionStatus.ACTIVE))
                                    }
                                }
                            } else {
                                Log.d(TAG, " Assinatura ativa (sem data de fim válida)")
                                continuation.resume(Result.success(SubscriptionStatus.ACTIVE))
                            }
                        } else {
                            Log.d(TAG, " Assinatura ativa (sem data de fim)")
                            continuation.resume(Result.success(SubscriptionStatus.ACTIVE))
                        }

                    } catch (e: Exception) {
                        Log.e(TAG, " Erro ao processar dados: ${e.message}")
                        continuation.resume(Result.failure(e))
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e(TAG, " Erro no Firebase: ${error.message}")
                    continuation.resume(Result.failure(error.toException()))
                }
            })
        }
    }

    /**
     *  Obter detalhes completos da assinatura
     * @param userId ID do usuário
     * @return Result<SubscriptionDetails?>
     */
    suspend fun getSubscriptionDetails(userId: String): Result<SubscriptionDetails?> {
        return suspendCoroutine { continuation ->
            val subscriptionRef = database.getReference("subscriptions").child(userId)

            subscriptionRef.addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) {
                        continuation.resume(Result.success(null))
                        return
                    }

                    try {
                        val details = SubscriptionDetails(
                            userId = snapshot.child("userId").getValue(String::class.java) ?: "",
                            userEmail = snapshot.child("userEmail").getValue(String::class.java) ?: "",
                            userName = snapshot.child("userName").getValue(String::class.java) ?: "",
                            planType = snapshot.child("planType").getValue(String::class.java) ?: "MONTHLY",
                            paymentMethod = snapshot.child("paymentMethod").getValue(String::class.java) ?: "",
                            amount = snapshot.child("amount").getValue(Double::class.java) ?: 0.0,
                            paymentReference = snapshot.child("paymentReference").getValue(String::class.java) ?: "",
                            status = snapshot.child("status").getValue(String::class.java) ?: "INACTIVE",
                            startDate = snapshot.child("startDate").getValue(String::class.java) ?: "",
                            endDate = snapshot.child("endDate").getValue(String::class.java) ?: "",
                            createdAt = snapshot.child("createdAt").getValue(String::class.java) ?: "",
                            updatedAt = snapshot.child("updatedAt").getValue(String::class.java) ?: "",
                            isActive = snapshot.child("isActive").getValue(Boolean::class.java) ?: false
                        )

                        Log.d(TAG, " Detalhes da assinatura obtidos: ${details.planType}")
                        continuation.resume(Result.success(details))
                    } catch (e: Exception) {
                        Log.e(TAG, " Erro ao processar detalhes: ${e.message}")
                        continuation.resume(Result.failure(e))
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e(TAG, " Erro no Firebase: ${error.message}")
                    continuation.resume(Result.failure(error.toException()))
                }
            })
        }
    }

    /**
     *  Observar mudanças em tempo real no status da assinatura
     * @param userId ID do usuário
     * @return Flow<SubscriptionStatus>
     */
    fun observeSubscriptionStatus(userId: String): Flow<SubscriptionStatus> = callbackFlow {
        val subscriptionRef = database.getReference("subscriptions").child(userId)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    trySend(SubscriptionStatus.NOT_SUBSCRIBED)
                    return
                }

                try {
                    val isActive = snapshot.child("isActive").getValue(Boolean::class.java) ?: false
                    val status = snapshot.child("status").getValue(String::class.java) ?: "INACTIVE"
                    val endDateStr = snapshot.child("endDate").getValue(String::class.java)

                    if (!isActive || status != "ACTIVE") {
                        trySend(SubscriptionStatus.EXPIRED)
                        return
                    }

                    if (endDateStr != null) {
                        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault())
                        dateFormat.timeZone = TimeZone.getTimeZone("UTC")
                        val endDate = dateFormat.parse(endDateStr)
                        val now = Date()

                        if (endDate != null) {
                            when {
                                endDate.before(now) -> trySend(SubscriptionStatus.EXPIRED)
                                isExpiringSoon(endDate, now) -> trySend(SubscriptionStatus.EXPIRING_SOON)
                                else -> trySend(SubscriptionStatus.ACTIVE)
                            }
                        } else {
                            trySend(SubscriptionStatus.ACTIVE)
                        }
                    } else {
                        trySend(SubscriptionStatus.ACTIVE)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, " Erro ao observar status: ${e.message}")
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, " Erro ao observar: ${error.message}")
            }
        }

        subscriptionRef.addValueEventListener(listener)

        awaitClose {
            subscriptionRef.removeEventListener(listener)
        }
    }

    /**
     *  Verifica se a assinatura está expirando em breve (menos de 7 dias)
     */
    private fun isExpiringSoon(endDate: Date, now: Date): Boolean {
        val diffInMillis = endDate.time - now.time
        val diffInDays = diffInMillis / (1000 * 60 * 60 * 24)
        return diffInDays in 1..7
    }

    /**
     *  Cancelar assinatura (marcar como inativa)
     */
    suspend fun cancelSubscription(userId: String): Result<Boolean> {
        return try {
            val subscriptionRef = database.getReference("subscriptions").child(userId)

            val updates = hashMapOf<String, Any>(
                "isActive" to false,
                "status" to "CANCELLED",
                "updatedAt" to SimpleDateFormat(
                    "yyyy-MM-dd'T'HH:mm:ss'Z'",
                    Locale.getDefault()
                ).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.format(Date())
            )

            subscriptionRef.updateChildren(updates).await()
            Log.d(TAG, " Assinatura cancelada com sucesso")
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, " Erro ao cancelar assinatura: ${e.message}")
            Result.failure(e)
        }
    }
}

/**
 *  Enum para status da assinatura
 */
enum class SubscriptionStatus {
    ACTIVE,           // Assinatura ativa
    EXPIRING_SOON,    // Expira em menos de 7 dias
    EXPIRED,          // Expirada
    NOT_SUBSCRIBED,   // Nunca assinou
    CANCELLED         // Cancelada pelo usuário
}

/**
 *  Data class para detalhes completos da assinatura
 */
data class SubscriptionDetails(
    val userId: String,
    val userEmail: String,
    val userName: String,
    val planType: String,
    val paymentMethod: String,
    val amount: Double,
    val paymentReference: String,
    val status: String,
    val startDate: String,
    val endDate: String,
    val createdAt: String,
    val updatedAt: String,
    val isActive: Boolean
)
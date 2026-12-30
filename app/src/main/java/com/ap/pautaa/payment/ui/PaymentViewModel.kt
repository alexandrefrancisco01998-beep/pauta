package com.ap.pautaa.payment.ui




import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.FirebaseFunctionsException.Code
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class PayState { IDLE, SENDING, WAITING, PAID, FAILED, UNKNOWN }

// Erros que garantem que nada foi cobrado.
private val REJECTED = setOf(Code.INVALID_ARGUMENT, Code.UNAUTHENTICATED, Code.PERMISSION_DENIED)
private const val MAX_PENDING_MS = 24 * 60 * 60 * 1000L
private const val TENTATIVAS = 18 // 18 x 5 s = cerca de 90 s de espera
private const val ESPERA_MS = TENTATIVAS * 5000L
private val FALHOU = setOf("failed", "refunded", "chargeback")

class PaymentViewModel(app: Application) : AndroidViewModel(app) {
    var state by mutableStateOf(PayState.IDLE); private set
    var message by mutableStateOf(""); private set

    private var job: Job? = null
    private val auth = FirebaseAuth.getInstance()
    private val functions = FirebaseFunctions.getInstance("us-central1")
    private val prefs = app.getSharedPreferences("pagamento", Context.MODE_PRIVATE)

    // Os pedidos sem resposta ficam guardados, mas não impedem um novo pagamento.
    private val orderKey get() = "order_${auth.currentUser?.uid}"
    private val timeKey get() = "time_${auth.currentUser?.uid}"
    private val oldKey get() = "antigos_${auth.currentUser?.uid}" // "orderId|hora"

    init { retomar() }

    /** Ao abrir: só mostra espera se o pedido for recente; os antigos são verificados em silêncio. */
    private fun retomar() {
        val uid = auth.currentUser?.uid ?: return
        val recente = prefs.contains(orderKey) &&
            System.currentTimeMillis() - prefs.getLong(timeKey, 0) < ESPERA_MS
        if (recente) {
            val orderId = prefs.getString(orderKey, null) ?: return
            job = viewModelScope.launch { poll("${uid}_$orderId") }
        } else {
            arquivar()
            job = viewModelScope.launch { verificarAntigos(uid) }
        }
    }

    private fun antigos(): Set<String> = prefs.getStringSet(oldKey, emptySet()).orEmpty()

    /** Passa o pedido actual para a lista de antigos. */
    private fun arquivar() {
        val orderId = prefs.getString(orderKey, null) ?: return
        val entrada = "$orderId|${prefs.getLong(timeKey, 0)}"
        prefs.edit()
            .putStringSet(oldKey, antigos() + entrada)
            .remove(orderKey).remove(timeKey)
            .apply()
    }

    /** Devolve true se um pedido antigo afinal foi pago. */
    private suspend fun verificarAntigos(uid: String): Boolean {
        for (entrada in antigos()) {
            val orderId = entrada.substringBefore('|')
            val hora = entrada.substringAfter('|').toLongOrNull() ?: 0L
            val status = try {
                withTimeoutOrNull(8000) {
                    call("checkDebitoPayStatus", mapOf("payment_id" to "${uid}_$orderId"))["status"]
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            val expirado = System.currentTimeMillis() - hora > MAX_PENDING_MS
            if (status == "success" || status in FALHOU || expirado) {
                prefs.edit().putStringSet(oldKey, antigos() - entrada).apply()
            }
            if (status == "success") {
                finish(PayState.PAID, "Pagamento confirmado. Plano activo por 30 dias.")
                return true
            }
        }
        return false
    }

    fun pay(planId: String, method: String, phone: String, discountPct: Int = 0) {
        if (state == PayState.SENDING || state == PayState.WAITING) return
        val user = auth.currentUser ?: return finish(PayState.FAILED, "Inicie sessão para pagar.")
        val uid = user.uid

        job?.cancel()
        state = PayState.SENDING // bloqueia toques repetidos
        message = "A preparar o pagamento…"

        val userName = user.displayName.orEmpty().ifBlank { "Professor" }

        job = viewModelScope.launch {
            arquivar()
            // Antes de cobrar de novo, confirmar que o anterior não foi pago.
            if (verificarAntigos(uid)) return@launch

            val orderId = UUID.randomUUID().toString()
            prefs.edit().putString(orderKey, orderId).putLong(timeKey, System.currentTimeMillis()).apply()
            message = "Confirme com o seu PIN no telemóvel."

            try {
                val result = call(
                    "processDebitoPayment",
                    mapOf(
                        "order_id" to orderId,
                        "plan_id" to planId,
                        "payment_method" to method,
                        "phone" to phone,
                        "user_name" to userName,
                        "discount_pct" to discountPct
                    )
                )
                if (!handle(result)) poll("${uid}_$orderId")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if ((e as? FirebaseFunctionsException)?.code in REJECTED) {
                    finish(PayState.FAILED, "Pedido recusado: ${e.message}")
                } else {
                    poll("${uid}_$orderId") // a ligação caiu: descobrir o resultado
                }
            }
        }
    }

    private suspend fun poll(paymentId: String) {
        state = PayState.WAITING
        message = "A confirmar o pagamento…"
        var missing = false
        repeat(TENTATIVAS) {
            delay(5000)
            try {
                val result = call("checkDebitoPayStatus", mapOf("payment_id" to paymentId))
                missing = false
                if (handle(result)) return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                missing = (e as? FirebaseFunctionsException)?.code == Code.NOT_FOUND
            }
        }
        if (missing) {
            finish(PayState.FAILED, "O pedido não chegou ao servidor. Pode tentar de novo.")
        } else {
            // Sem resposta: guarda o pedido e volta à folha de assinatura.
            arquivar()
            state = PayState.IDLE
            message = ""
        }
    }

    /** Devolve true quando o resultado é final. */
    private fun handle(result: Map<*, *>): Boolean {
        when (result["status"]) {
            "success" -> finish(PayState.PAID, "Pagamento confirmado. Plano activo por 30 dias.")
            "failed" -> finish(PayState.FAILED, "Pagamento não concluído. Verifique o saldo e tente de novo.")
            "refunded", "chargeback" -> finish(PayState.FAILED, "Este pagamento foi estornado.")
            else -> return false
        }
        return true
    }

    private fun finish(s: PayState, m: String) {
        prefs.edit().remove(orderKey).remove(timeKey).apply()
        state = s
        message = m
        if (s == PayState.PAID) {
            val uid = auth.currentUser?.uid
            if (uid != null) {
                ProStatusChecker.invalidateCache(uid)
                ProStatusChecker.init(getApplication())
            }
        }
    }

    private suspend fun call(
        name: String,
        data: Map<String, Any>
    ): Map<*, *> {
        val result = functions
            .getHttpsCallable(name)
            .call(data)
            .await()

        return result.getData() as? Map<*, *>
            ?: throw IllegalStateException(
                "Resposta inválida da Cloud Function: $name"
            )
    }  }

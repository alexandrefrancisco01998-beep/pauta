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
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class PayState { IDLE, SENDING, WAITING, PAID, FAILED, UNKNOWN }

// Erros que garantem que nada foi cobrado.
private val REJECTED = setOf(Code.INVALID_ARGUMENT, Code.UNAUTHENTICATED, Code.PERMISSION_DENIED)
private const val MAX_PENDING_MS = 24 * 60 * 60 * 1000L

class PaymentViewModel(app: Application) : AndroidViewModel(app) {
    var state by mutableStateOf(PayState.IDLE); private set
    var message by mutableStateOf(""); private set

    private var job: Job? = null
    private val auth = FirebaseAuth.getInstance()
    private val functions = FirebaseFunctions.getInstance("us-central1")
    private val prefs = app.getSharedPreferences("pagamento", Context.MODE_PRIVATE)

    // O pedido pendente sobrevive ao fecho da app (evita pagar duas vezes).
    private val orderKey get() = "order_${auth.currentUser?.uid}"
    private val timeKey get() = "time_${auth.currentUser?.uid}"

    init { checkAgain() }

    fun pay(planId: String, method: String, phone: String, discountPct: Int = 0) {
        if (state == PayState.SENDING || state == PayState.WAITING) return
        val user = auth.currentUser ?: return finish(PayState.FAILED, "Inicie sessão para pagar.")
        val uid = user.uid
        if (prefs.contains(orderKey)) return checkAgain()

        val orderId = UUID.randomUUID().toString()
        prefs.edit().putString(orderKey, orderId).putLong(timeKey, System.currentTimeMillis()).apply()
        state = PayState.SENDING
        message = "Confirme com o seu PIN no telemóvel."

        val userName = user.displayName.orEmpty().ifBlank { "Professor" }

        job = viewModelScope.launch {
            try {
                val result = call(
                    "processDebitoPayment",
                    mapOf(
                        "order_id" to orderId,
                        "plan_id" to planId,
                        "payment_method" to method,
                        "phone" to phone,
                        "user_name" to userName,
                        "offer" to (discountPct > 0),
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

    fun checkAgain() {
        val uid = auth.currentUser?.uid ?: return
        val orderId = prefs.getString(orderKey, null) ?: return
        job?.cancel()
        job = viewModelScope.launch { poll("${uid}_$orderId") }
    }

    private suspend fun poll(paymentId: String) {
        state = PayState.WAITING
        message = "A confirmar o pagamento…"
        var missing = false
        repeat(24) {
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
        when {
            missing -> finish(PayState.FAILED, "O pedido não chegou ao servidor. Pode tentar de novo.")
            System.currentTimeMillis() - prefs.getLong(timeKey, 0) > MAX_PENDING_MS ->
                finish(PayState.FAILED, "Sem confirmação há 24 h. Se o valor foi descontado, contacte o suporte.")
            else -> {
                state = PayState.UNKNOWN
                message = "Ainda sem confirmação. Não pague de novo: verifique o estado."
            }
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

package com.ap.pautaa.payment.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.R
import com.ap.pautaa.payment.firebase.FirebasePaymentRepository
import com.ap.pautaa.payment.model.PaymentMethod
import com.ap.pautaa.payment.model.PaymentResponse
import com.ap.pautaa.payment.model.PaymentUiState
import com.ap.pautaa.util.NetworkUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class PaymentViewModel : ViewModel() {

    private val firebaseRepo = FirebasePaymentRepository()

    private val _uiState = MutableStateFlow<PaymentUiState>(PaymentUiState.Idle)
    val uiState: StateFlow<PaymentUiState> = _uiState.asStateFlow()

    private val _selectedMethod = MutableStateFlow(PaymentMethod.MPESA)
    val selectedMethod: StateFlow<PaymentMethod> = _selectedMethod.asStateFlow()

    private val _lastPaymentId = MutableStateFlow<String?>(null)
    val lastPaymentId: StateFlow<String?> = _lastPaymentId.asStateFlow()

    private var listeningJob: Job? = null
    private var pollingJob: Job? = null
    private var timeoutJob: Job? = null

    fun selectMethod(method: PaymentMethod) {
        _selectedMethod.value = method
        _uiState.value = PaymentUiState.Idle
    }

    fun processPayment(
        context: Context,
        planId: String,
        amount: Double,
        phone: String,
        customerName: String = ""
    ) {
        val currentMethod = _selectedMethod.value

        if (!NetworkUtils.temInternet(context)) {
            _uiState.value = PaymentUiState.Error(
                "Sem conexão à internet. Por favor, ligue os dados móveis ou Wi-Fi para processar o pagamento."
            )
            return
        }

        if (!validatePhone(phone, currentMethod)) {
            _uiState.value = PaymentUiState.Error(
                context.getString(R.string.payment_erro_metodo_invalido, currentMethod.label)
            )
            return
        }
        if (amount < 10) {
            _uiState.value = PaymentUiState.Error(
                context.getString(R.string.payment_erro_valor_minimo)
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = PaymentUiState.Loading
            try {
                val response = firebaseRepo.processPaymentViaFunction(
                    context = context,
                    method = currentMethod.code,
                    amount = amount,
                    phone = phone,
                    sourceId = "APP_${planId}_${System.currentTimeMillis()}",
                    customerName = customerName
                )

                when {
                    !response.success -> {
                        _uiState.value = PaymentUiState.Error(
                            response.error ?: context.getString(R.string.payment_erro_desconhecido)
                        )
                    }

                    response.status == "success" -> {
                        _lastPaymentId.value = response.payment_id
                        _uiState.value = PaymentUiState.Success(response)
                    }

                    response.status == "pending" -> {
                        _lastPaymentId.value = response.payment_id
                        _uiState.value = PaymentUiState.Pending(response)
                        response.payment_id?.let { startRealtimeListener(context, it) }
                    }

                    else -> {
                        _uiState.value = PaymentUiState.Error(
                            context.getString(R.string.payment_erro_estado_inesperado, response.status ?: "")
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.value = PaymentUiState.Error(
                    e.message ?: context.getString(R.string.payment_erro_desconhecido)
                )
            }
        }
    }

    private fun startRealtimeListener(context: Context, paymentId: String) {
        cancelTimers()

        // 1. Escuta em tempo real do Firestore (Snapshot listener)
        listeningJob = viewModelScope.launch {
            firebaseRepo.listenPaymentStatus(paymentId)
                .catch {
                    if (_uiState.value is PaymentUiState.Pending) {
                        _uiState.value = PaymentUiState.Error(
                            context.getString(R.string.payment_erro_desconhecido)
                        )
                    }
                }
                .collect { record ->
                    if (record == null) return@collect

                    when (record.status) {
                        "success" -> {
                            val resp = PaymentResponse(
                                success = true,
                                payment_id = paymentId,
                                plan_id = record.planId,
                                status = "success",
                                reference = record.reference
                            )
                            _uiState.value = PaymentUiState.Success(resp)
                            cancelTimers()
                        }
                        "failed", "insufficient_funds", "wrong_pin" -> {
                            val err = context.getString(R.string.payment_erro_recusado_falhou)
                            _uiState.value = PaymentUiState.Error(err)
                            cancelTimers()
                        }
                    }
                }
        }

        // 2. Polling ativo a cada 3 segundos para garantir resposta instantânea
        pollingJob = viewModelScope.launch {
            while (_uiState.value is PaymentUiState.Pending) {
                delay(3000L)
                if (_uiState.value !is PaymentUiState.Pending) break
                try {
                    val statusRes = firebaseRepo.checkStatusViaFunction(context, paymentId)
                    if (statusRes.status == "success" || statusRes.success) {
                        _uiState.value = PaymentUiState.Success(statusRes)
                        cancelTimers()
                        break
                    } else if (statusRes.status == "failed" || !statusRes.error.isNullOrBlank()) {
                        _uiState.value = PaymentUiState.Error(statusRes.error ?: context.getString(R.string.payment_erro_recusado_falhou))
                        cancelTimers()
                        break
                    }
                } catch (e: Exception) {
                    // Ignora erros temporários de rede no polling
                }
            }
        }

        timeoutJob = viewModelScope.launch {
            delay(300_000_300L)
            if (_uiState.value is PaymentUiState.Pending) {
                cancelTimers()
                _uiState.value = PaymentUiState.Timeout
            }
        }
    }

    private fun cancelTimers() {
        listeningJob?.cancel()
        listeningJob = null
        pollingJob?.cancel()
        pollingJob = null
        timeoutJob?.cancel()
        timeoutJob = null
    }

    fun resetState() {
        cancelTimers()
        _lastPaymentId.value = null
        _uiState.value = PaymentUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        cancelTimers()
    }

    private fun validatePhone(phone: String, method: PaymentMethod): Boolean {
        val digits = phone.replace(Regex("[+\\s-]"), "")
        return when (method) {
            PaymentMethod.MPESA -> digits.matches(Regex("(258)?8[45]\\d{7}"))
            PaymentMethod.EMOLA -> digits.matches(Regex("(258)?8[67]\\d{7}"))
        }
    }
}

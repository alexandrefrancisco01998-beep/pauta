package com.ap.pautaa.payment.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.R
import com.ap.pautaa.payment.firebase.FirebasePaymentRepository
import com.ap.pautaa.payment.model.*
import com.ap.pautaa.util.NetworkUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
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

    // ─────────────────────────────────────────────────────────────
    // Seleção do Método de Pagamento
    // ─────────────────────────────────────────────────────────────
    fun selectMethod(method: PaymentMethod) {
        _selectedMethod.value = method
        _uiState.value = PaymentUiState.Idle
    }

    // ─────────────────────────────────────────────────────────────
    // Processamento do Pagamento
    // ─────────────────────────────────────────────────────────────
    fun processPayment(context: Context, amount: Double, phone: String, customerName: String = "") {
        val currentMethod = _selectedMethod.value

        if (!NetworkUtils.temInternet(context)) {
            _uiState.value = PaymentUiState.Error("Sem conexão à internet. Por favor, ligue os dados móveis ou Wi-Fi para processar o pagamento.")
            return
        }

        // Validações locais iniciais
        if (!validatePhone(phone, currentMethod)) {
            _uiState.value = PaymentUiState.Error(context.getString(R.string.payment_erro_metodo_invalido, currentMethod.label))
            return
        }
        if (amount < 10) {
            _uiState.value = PaymentUiState.Error(context.getString(R.string.payment_erro_valor_minimo))
            return
        }

        viewModelScope.launch {
            _uiState.value = PaymentUiState.Loading

            // Chamada à Cloud Function.
            // NOTA: merchantId e walletCode foram passados vazios pois a Cloud Function
            // já possui e faz o mapeamento dessas constantes com total segurança no servidor.
            val response = firebaseRepo.processPaymentViaFunction(
                method       = currentMethod.code,
                merchantId   = "",
                walletCode   = "",
                amount       = amount,
                phone        = phone,
                sourceId     = "APP_${System.currentTimeMillis()}",
                customerName = customerName
            )

            when {
                // Se a própria requisição inicial falhar
                !response.success -> {
                    _uiState.value = PaymentUiState.Error(response.error ?: context.getString(R.string.payment_erro_desconhecido))
                }

                // Se o pagamento for processado com sucesso imediato (raro em fluxos STK Push async)
                response.status == "success" -> {
                    _lastPaymentId.value = response.payment_id
                    _uiState.value = PaymentUiState.Success(response)
                    sendUidToRealtimeDatabase()
                }

                // Fluxo Padrão: Estado pendente aguardando a interação do utilizador no telemóvel
                response.status == "pending" -> {
                    _lastPaymentId.value = response.payment_id
                    _uiState.value = PaymentUiState.Pending(response)

                    // Inicia a escuta ativa e em tempo real do Firestore
                    response.payment_id?.let { startRealtimeListener(context, it) }
                }

                // Qualquer outro estado inesperado devolvido pela API
                else -> {
                    _uiState.value = PaymentUiState.Error(context.getString(R.string.payment_erro_estado_inesperado, response.status ?: ""))
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────
    // Escuta em Tempo Real (Firestore Sync via Webhook)
    // ─────────────────────────────────────────────────────────────
    private fun startRealtimeListener(context: Context, paymentId: String) {
        // Cancela qualquer escuta anterior ativa para evitar vazamento de memória
        listeningJob?.cancel()

        listeningJob = viewModelScope.launch {
            // Escuta o documento específico do Firestore. Quando o Webhook altera o status,
            // este bloco reage imediatamente sem que o app precise fazer novas requisições HTTP.
            firebaseRepo.listenPaymentStatus(paymentId).collect { record ->
                if (record == null) return@collect

                when (record.status) {
                    "success" -> {
                        val resp = PaymentResponse(
                            success = true,
                            payment_id = paymentId,
                            status = "success",
                            reference = record.reference
                        )
                        _uiState.value = PaymentUiState.Success(resp)
                        sendUidToRealtimeDatabase()
                        listeningJob?.cancel() // Pagamento concluído, encerra o listener
                    }
                    "failed" -> {
                        _uiState.value = PaymentUiState.Error(context.getString(R.string.payment_erro_recusado_falhou))
                        listeningJob?.cancel() // Encerra o listener
                    }
                    // Se o status no documento continuar "pending", o app continua no estado de pendente
                }
            }
        }

        // Timer de segurança (Timeout): Cancela o listener após 5 minutos (300.000 ms)
        // para evitar que o app fique consumindo banda indefinidamente caso o usuário desista.
        viewModelScope.launch {
            delay(300_000L)
            if (_uiState.value is PaymentUiState.Pending) {
                listeningJob?.cancel()
                _uiState.value = PaymentUiState.Timeout
            }
        }
    }

    private fun sendUidToRealtimeDatabase() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        try {
            val ref = FirebaseDatabase.getInstance().getReference("pagantes_professores").child(uid)
            val payload = mapOf(
                "uid" to uid,
                "status" to "ativo",
                "timestamp" to System.currentTimeMillis()
            )
            ref.setValue(payload)
        } catch (e: Exception) {
            Log.e("PaymentViewModel", "Erro ao enviar UID para realtime database", e)
        }
    }

    // ─────────────────────────────────────────────────────────────
    // Reset do Estado do Fluxo
    // ─────────────────────────────────────────────────────────────
    fun resetState() {
        listeningJob?.cancel()
        listeningJob = null
        _lastPaymentId.value = null
        _uiState.value = PaymentUiState.Idle
    }

    // ─────────────────────────────────────────────────────────────
    // Validação Local de Prefixos de Moçambique
    // ─────────────────────────────────────────────────────────────
    private fun validatePhone(phone: String, method: PaymentMethod): Boolean {
        val digits = phone.replace(Regex("[+\\s-]"), "")
        return when (method) {
            PaymentMethod.MPESA -> digits.matches(Regex("(258)?8[45]\\d{7}"))
            PaymentMethod.EMOLA -> digits.matches(Regex("(258)?8[67]\\d{7}"))
        }
    }
}
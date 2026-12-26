package com.ap.pautaa.payment.model


enum class PaymentMethod(val code: String, val label: String) {
    MPESA("mpesa", "M-Pesa"),
    EMOLA("emola", "e-Mola")
}

data class WalletConfig(
    val method: PaymentMethod,
    val merchantId: String,
    val walletCode: String,
    val apiKey: String
)

data class PaymentRequest(
    val action: String = "process",
    val payment_method: String,
    val plan_id: String = "individual",
    val merchant_id: String = "",
    val wallet_code: String = "",
    val amount: Double,
    val currency: String = "MZN",
    val phone: String,
    val source: String = "app",
    val source_id: String,
    val customer_name: String = "",
    val customer_email: String = ""
)

data class PaymentResponse(
    val success: Boolean = false,
    val payment_id: String? = null,
    val plan_id: String? = null,
    val payment_method: String? = null,
    val status: String? = null,
    val transactionId: String? = null,
    val reference: String? = null,
    val awaiting_confirmation: Boolean = false,
    val activated: Boolean = false,
    val expires_at: String? = null,
    val error: String? = null
)

sealed class PaymentUiState {
    object Idle    : PaymentUiState()
    object Loading : PaymentUiState()
    object Timeout : PaymentUiState()
    data class Success(val response: PaymentResponse) : PaymentUiState()
    data class Pending(val response: PaymentResponse) : PaymentUiState()
    data class Error(val message: String)             : PaymentUiState()
}

data class PaymentRecord(
    val paymentId: String = "",
    val planId: String = "individual",
    val planLabel: String = "Individual",
    val method: String = "",
    val walletCode: String = "",
    val amount: Double = 0.0,
    val currency: String = "MZN",
    val phone: String = "",
    val status: String = "pending",
    val reference: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
package com.ap.pautaa.payment

/** Métodos de pagamento suportados pela Debito Pay. */
enum class PaymentMethod(val apiValue: String) {
    MPESA("mpesa"),
    EMOLA("emola"),
    MKESH("mkesh"),
    VISA_MASTERCARD("visa_mastercard"),
    PAYFAST("payfast")
}

enum class PaymentStatus {
    PENDING, SUCCESS, FAILED, EXPIRED, UNKNOWN;

    companion object {
        fun fromApi(value: String?): PaymentStatus = when (value) {
            "pending" -> PENDING
            "success" -> SUCCESS
            "failed" -> FAILED
            "expired" -> EXPIRED
            else -> UNKNOWN
        }
    }
}

/** Payload enviado para a Cloud Function `criarPagamentoPro`. */
data class CreateProPaymentRequest(
    val payment_method: String,
    val amount: Double? = null, // ignorado para MZN (preço fixo no servidor)
    val currency: String,       // "MZN" ou "ZAR"
    val phone: String? = null,
    val customer_name: String? = null,
    val customer_email: String? = null,
    val customer_phone: String? = null,
    val return_url: String? = null
)

/** Resposta da Cloud Function `criarPagamentoPro` / `consultarEstadoPagamento`. */
data class PaymentResult(
    val success: Boolean,
    val payment_id: String? = null,
    val payment_method: String? = null,
    val status: String? = null,
    val transactionId: String? = null,
    val reference: String? = null,
    val checkout_url: String? = null,
    val awaiting_confirmation: Boolean? = null,
    val error: String? = null
) {
    val paymentStatus: PaymentStatus get() = PaymentStatus.fromApi(status)
    val isCheckout: Boolean get() = !checkout_url.isNullOrEmpty()
}

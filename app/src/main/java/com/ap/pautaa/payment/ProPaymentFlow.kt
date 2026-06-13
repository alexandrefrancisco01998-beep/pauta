package com.ap.pautaa.payment

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/**
 * Exemplo de uso completo do fluxo PRO:
 *
 * 1. Chama [PaymentRepository.criarPagamentoPro]
 * 2. M-Pesa -> resultado imediato
 * 3. e-Mola/mKesh -> poll até resolver
 * 4. Visa/MC/PayFast -> abre WebView no `checkout_url`
 */
class ProPaymentViewModel(
    private val repository: PaymentRepository = PaymentRepository()
) : ViewModel() {

    fun comprarProMpesa(phone: String, onResult: (PaymentResult) -> Unit) {
        viewModelScope.launch {
            val result = repository.criarPagamentoPro(
                CreateProPaymentRequest(
                    payment_method = PaymentMethod.MPESA.apiValue,
                    currency = "MZN",
                    phone = phone
                )
            )
            onResult(result)
        }
    }

    fun comprarProEmola(phone: String, onResult: (PaymentResult) -> Unit) {
        viewModelScope.launch {
            val created = repository.criarPagamentoPro(
                CreateProPaymentRequest(
                    payment_method = PaymentMethod.EMOLA.apiValue,
                    currency = "MZN",
                    phone = phone
                )
            )

            if (created.payment_id != null && created.paymentStatus == PaymentStatus.PENDING) {
                val final = repository.pollUntilResolved(created.payment_id)
                onResult(final)
            } else {
                onResult(created)
            }
        }
    }

    fun comprarProCartao(
        email: String,
        nome: String,
        currency: String, // "MZN" para Visa/MC, "ZAR" para PayFast
        method: PaymentMethod, // VISA_MASTERCARD ou PAYFAST
        onResult: (PaymentResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.criarPagamentoPro(
                CreateProPaymentRequest(
                    payment_method = method.apiValue,
                    currency = currency,
                    customer_email = email,
                    customer_name = nome,
                    return_url = "https://pautaa.app/checkout/result"
                )
            )
            onResult(result)
        }
    }
}

/**
 * Activity que abre o Hosted Checkout (Visa/MC ou PayFast) numa WebView
 * e captura o resultado pelo `return_url`.
 */
class CheckoutWebViewActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_CHECKOUT_URL = "checkout_url"
        private const val RETURN_URL = "https://pautaa.app/checkout/result"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val checkoutUrl = intent.getStringExtra(EXTRA_CHECKOUT_URL)
        if (checkoutUrl == null) {
            finish()
            return
        }

        val webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean {
                    val url = request.url.toString()
                    if (url.startsWith(RETURN_URL)) {
                        val uri = Uri.parse(url)
                        val status = uri.getQueryParameter("status")

                        val resultIntent = Intent().apply {
                            putExtra("status", status)
                        }
                        setResult(
                            if (status == "success") RESULT_OK else RESULT_CANCELED,
                            resultIntent
                        )
                        finish()
                        return true
                    }
                    return false
                }
            }

            loadUrl(checkoutUrl)
        }

        setContentView(webView)
    }
}

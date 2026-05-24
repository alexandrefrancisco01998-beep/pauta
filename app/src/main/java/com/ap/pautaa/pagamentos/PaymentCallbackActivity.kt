package com.ap.pautaa.pagamentos



import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.R
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class PaymentCallbackActivity : BaseActivity() {

    private lateinit var subscriptionManager: SubscriptionManager
    private val carteiraId = "1738590389989x856516854873587700"

    private lateinit var tvStatus: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnRetry: MaterialButton
    private lateinit var btnCancel: MaterialButton

    private var paymentReference: String = ""
    private var planType: String = ""
    private var paymentMethod: String = ""
    private var amount: Double = 0.0
    private var durationDays: Int = 30

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_payment_verification)

        subscriptionManager = SubscriptionManager(carteiraId)

        // Receber dados do Intent
        paymentReference = intent.getStringExtra("payment_reference") ?: ""
        planType = intent.getStringExtra("plan_type") ?: "MONTHLY"
        paymentMethod = intent.getStringExtra("payment_method") ?: "MPESA"

        // Recuperar dados temporários
        val prefs = getSharedPreferences("payment_temp", MODE_PRIVATE)
        amount = prefs.getFloat("amount", 50.0f).toDouble()
        durationDays = if (planType == "ANNUAL") 365 else 30

        initViews()
        startPaymentVerification()
    }

    private fun initViews() {
        tvStatus = findViewById(R.id.tvStatus)
        progressBar = findViewById(R.id.progressBar)
        btnRetry = findViewById(R.id.btnRetry)
        btnCancel = findViewById(R.id.btnCancel)

        btnRetry.setOnClickListener { startPaymentVerification() }
        btnCancel.setOnClickListener {
            finish()
            startActivity(Intent(this, SubscriptionActivity::class.java))
        }
    }

    private fun startPaymentVerification() {
        showLoading(true)
        tvStatus.text = "Verificando seu pagamento...\nAguarde alguns instantes"

        lifecycleScope.launch {
            val plan = if (planType == "ANNUAL") {
                SubscriptionManager.ANNUAL_PLAN
            } else {
                SubscriptionManager.MONTHLY_PLAN
            }

            val paymentMethodEnum = if (paymentMethod == "MPESA") {
                PaymentMethod.MPESA
            } else {
                PaymentMethod.EMOLA
            }

            val result = subscriptionManager.verifyAndConfirmPayment(
                paymentReference = paymentReference,
                plan = plan,
                paymentMethod = paymentMethodEnum,
                maxRetries = 6
            )

            result.fold(
                onSuccess = { isConfirmed ->
                    if (isConfirmed) {
                        onPaymentSuccess()
                    } else {
                        onPaymentFailed()
                    }
                },
                onFailure = { error ->
                    onPaymentError(error.message ?: "Erro desconhecido")
                }
            )
        }
    }

    private fun onPaymentSuccess() {
        Log.d("PaymentVerification", " Pagamento confirmado! Navegando para Success...")

        // Limpar dados temporários
        getSharedPreferences("payment_temp", MODE_PRIVATE).edit().clear().apply()

        // Navegar para SuccessActivity com todos os dados
        val intent = Intent(this, SuccessActivity::class.java).apply {
            putExtra("payment_reference", paymentReference)
            putExtra("plan_type", planType)
            putExtra("payment_method", paymentMethod)
            putExtra("amount", amount)
            putExtra("duration_days", durationDays)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }

    private fun onPaymentFailed() {
        showLoading(false)
        tvStatus.text = " Pagamento não confirmado\n\nO pagamento pode ainda estar processando ou foi cancelado."
        btnRetry.visibility = View.VISIBLE
        btnCancel.visibility = View.VISIBLE
    }

    private fun onPaymentError(message: String) {
        showLoading(false)
        tvStatus.text = " Erro na verificação\n\n$message"
        btnRetry.visibility = View.VISIBLE
        btnCancel.visibility = View.VISIBLE
    }

    private fun showLoading(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
        btnRetry.visibility = if (show) View.GONE else View.VISIBLE
        btnCancel.visibility = if (show) View.GONE else View.VISIBLE
    }

    override fun onBackPressed() {
        // Evitar que o usuário volte durante a verificação
        if (progressBar.visibility != View.VISIBLE) {
            super.onBackPressed()
        }
    }
}


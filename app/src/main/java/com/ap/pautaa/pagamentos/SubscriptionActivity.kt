

package com.ap.pautaa.pagamentos



import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import androidx.cardview.widget.CardView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.ap.pautaa.R
import com.ap.pautaa.main.MainActivity
import kotlinx.coroutines.launch




class SubscriptionActivity : BaseActivity() {

    private lateinit var subscriptionManager: SubscriptionManager
    private val carteiraId = "1738590389989x856516854873587700"

    // Views
    private lateinit var cardMonthly: CardView
    private lateinit var cardAnnual: CardView
    private lateinit var rgPaymentMethod: RadioGroup
    private lateinit var rbMPesa: RadioButton
    private lateinit var rbEmola: RadioButton
    private lateinit var tilPhone: TextInputLayout
    private lateinit var etPhone: TextInputEditText
    private lateinit var btnSubscribe: MaterialButton
    private lateinit var progressBar: ProgressBar

    private var selectedPlan: SubscriptionPlan = SubscriptionManager.MONTHLY_PLAN

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_subscription)

        subscriptionManager = SubscriptionManager(carteiraId)

        initViews()
        setupListeners()
        checkExistingSubscription()
    }

    private fun initViews() {
        cardMonthly = findViewById(R.id.cardMonthly)
        cardAnnual = findViewById(R.id.cardAnnual)
        rgPaymentMethod = findViewById(R.id.rgPaymentMethod)
        rbMPesa = findViewById(R.id.rbMPesa)
        rbEmola = findViewById(R.id.rbEmola)
        tilPhone = findViewById(R.id.tilPhone)
        etPhone = findViewById(R.id.etPhone)
        btnSubscribe = findViewById(R.id.btnSubscribe)
        progressBar = findViewById(R.id.progressBar)

        selectPlanCard(isMonthly = true)
        updateButtonText()
    }

    private fun setupListeners() {
        cardMonthly.setOnClickListener {
            selectedPlan = SubscriptionManager.MONTHLY_PLAN
            selectPlanCard(isMonthly = true)
            updateButtonText()
        }

        cardAnnual.setOnClickListener {
            selectedPlan = SubscriptionManager.ANNUAL_PLAN
            selectPlanCard(isMonthly = false)
            updateButtonText()
        }

        btnSubscribe.setOnClickListener {
            if (validateInput()) {
                showConfirmationDialog()
            }
        }
    }

    private fun selectPlanCard(isMonthly: Boolean) {
        if (isMonthly) {
            cardMonthly.cardElevation = 12f
            cardAnnual.cardElevation = 4f
            cardMonthly.setCardBackgroundColor(getColor(R.color.color_divider))
            cardAnnual.setCardBackgroundColor(getColor(R.color.color_surface))
        } else {
            cardMonthly.cardElevation = 4f
            cardAnnual.cardElevation = 12f
            cardMonthly.setCardBackgroundColor(getColor(R.color.color_surface))
            cardAnnual.setCardBackgroundColor(getColor(R.color.color_divider))
        }
    }

    private fun updateButtonText() {
        btnSubscribe.text = "Assinar por ${selectedPlan.price.toInt()} MT"
    }

    private fun validateInput(): Boolean {
        val phone = etPhone.text.toString().trim()

        if (phone.isEmpty()) {
            tilPhone.error = getString(R.string.digite_seu_numero_de_telefone)
            return false
        }

        if (phone.length < 9) {
            tilPhone.error = getString(R.string.numero_invalido)
            return false
        }

        tilPhone.error = null
        return true
    }

    private fun showConfirmationDialog() {
        val planName = if (selectedPlan.type == PlanType.MONTHLY) "Mensal" else "Anual"
        val paymentMethod = if (rbMPesa.isChecked) "M-Pesa" else "Emola"

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.confirmar_assinatura))
            .setMessage("Plano: $planName\nValor: ${selectedPlan.price.toInt()} MT\nMétodo: $paymentMethod")
            .setPositiveButton("Confirmar") { _, _ ->
                processSubscription()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun processSubscription() {
        val phoneNumber = etPhone.text.toString().trim()
        val paymentMethod = if (rbMPesa.isChecked) {
            PaymentMethod.MPESA
        } else {
            PaymentMethod.EMOLA
        }

        showLoading(true)

        lifecycleScope.launch {
            val returnUrl = "myapp://payment-return?plan=${selectedPlan.type.name}&method=${paymentMethod.name}"

            subscriptionManager.initiateSubscription(
                plan = selectedPlan,
                paymentMethod = paymentMethod,
                phoneNumber = phoneNumber,
                returnUrl = returnUrl
            ).fold(
                onSuccess = { paymentUrl ->
                    showLoading(false)
                    saveTemporaryData(paymentMethod)
                    openPaymentUrl(paymentUrl)
                },
                onFailure = { error ->
                    showLoading(false)
                    showError("Erro ao iniciar pagamento: ${error.message}")
                }
            )
        }
    }

    private fun saveTemporaryData(paymentMethod: PaymentMethod) {
        getSharedPreferences("payment_temp", MODE_PRIVATE).edit().apply {
            putString("plan_type", selectedPlan.type.name)
            putString("payment_method", paymentMethod.name)
            putFloat("amount", selectedPlan.price.toFloat())
            putLong("timestamp", System.currentTimeMillis())
            apply()
        }
    }

    private fun openPaymentUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (e: Exception) {
            showError("Erro ao abrir página de pagamento")
        }
    }

    override fun onResume() {
        super.onResume()
        handlePaymentReturn()
    }

    private fun handlePaymentReturn() {
        intent?.data?.let { uri ->
            if (uri.scheme == "myapp" && uri.host == "payment-return") {
                val paymentReference = uri.getQueryParameter("idpay")

                if (!paymentReference.isNullOrEmpty()) {
                    navigateToVerification(paymentReference)
                }
            }
        }
    }

    private fun navigateToVerification(paymentReference: String) {
        val prefs = getSharedPreferences("payment_temp", MODE_PRIVATE)
        val planType = prefs.getString("plan_type", "MONTHLY") ?: "MONTHLY"
        val paymentMethod = prefs.getString("payment_method", "MPESA") ?: "MPESA"

        val intent = Intent(this, SubscriptionActivity::class.java).apply {
            putExtra("payment_reference", paymentReference)
            putExtra("plan_type", planType)
            putExtra("payment_method", paymentMethod)
        }
        startActivity(intent)
        finish()
    }

    private fun checkExistingSubscription() {
        showLoading(true)

        lifecycleScope.launch {
            subscriptionManager.checkSubscriptionStatus().fold(
                onSuccess = { status ->
                    showLoading(false)

                    when (status) {
                        SubscriptionStatus.ACTIVE -> {
                            navigateToMain()
                        }
                        SubscriptionStatus.GRACE_PERIOD -> {
                            showGracePeriodDialog()
                        }
                        SubscriptionStatus.EXPIRING_SOON -> {
                            showExpiringSoonDialog()
                        }
                        else -> {
                            // Mostrar tela de assinatura normalmente
                        }
                    }
                },
                onFailure = {
                    showLoading(false)
                }
            )
        }
    }

    private fun showGracePeriodDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.periodo_de_graca))
            .setMessage(getString(R.string.sua_assinatura_expirou_mas_voce_ainda_tem_acesso_p))
            .setPositiveButton("Renovar") { _, _ -> }
            .setNegativeButton("Depois") { _, _ -> navigateToMain() }
            .setCancelable(false)
            .show()
    }

    private fun showExpiringSoonDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.assinatura_expirando))
            .setMessage(getString(R.string.sua_assinatura_vai_expirar_em_breve_renove_agora_p))
            .setPositiveButton("Renovar") { _, _ -> }
            .setNegativeButton("Depois") { _, _ -> navigateToMain() }
            .show()
    }

    private fun navigateToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun showLoading(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
        btnSubscribe.isEnabled = !show
        cardMonthly.isClickable = !show
        cardAnnual.isClickable = !show
    }

    private fun showError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}

package com.ap.pautaa.payment.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.airbnb.lottie.LottieAnimationView
import com.ap.pautaa.R
import com.ap.pautaa.payment.model.PaymentMethod
import com.ap.pautaa.payment.model.PaymentUiState
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch

class PaymentFragment : Fragment() {

    companion object {
        private const val ARG_PLAN_NAME   = "plan_name"
        private const val ARG_PLAN_AMOUNT = "plan_amount"
        private const val ARG_USER_NAME   = "user_name"

        fun newInstance(planName: String, amount: Double, userName: String) =
            PaymentFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PLAN_NAME,   planName)
                    putDouble(ARG_PLAN_AMOUNT, amount)
                    putString(ARG_USER_NAME,   userName)
                }
            }
    }

    private val viewModel: PaymentViewModel by viewModels()

    // ── Views ─────────────────────────────────────────────────────
    private lateinit var cardMpesa: MaterialCardView
    private lateinit var cardEmola: MaterialCardView
    private lateinit var ivMpesaCheck: LottieAnimationView
    private lateinit var ivEmolaCheck: LottieAnimationView

    private lateinit var tilAmount: TextInputLayout
    private lateinit var etAmount: TextInputEditText
    private lateinit var tilPhone: TextInputLayout
    private lateinit var etPhone: TextInputEditText
    private lateinit var tilName: TextInputLayout
    private lateinit var etName: TextInputEditText

    private lateinit var tvPhoneHint: TextView
    private lateinit var tvMethodLabel: TextView

    private lateinit var btnPay: androidx.appcompat.widget.AppCompatButton
    private lateinit var btnReset: MaterialButton

    private lateinit var lottieOverlay: FrameLayout
    private lateinit var lottieProgress: LottieAnimationView
    private lateinit var tvOverlayMessage: TextView

    private lateinit var cardResult: MaterialCardView
    private lateinit var ivResultIcon: ImageView
    private lateinit var tvResultTitle: TextView
    private lateinit var tvResultRef: TextView
    private lateinit var tvResultStatus: TextView

    // ─────────────────────────────────────────────────────────────
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.activity_pro_payment, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bindViews(view)
        prefillFromArgs()
        setupMethodCards()
        setupPayButton()
        observeState()
    }

    // ── Bind ──────────────────────────────────────────────────────
    private fun bindViews(v: View) {
        cardMpesa        = v.findViewById(R.id.cardMpesa)
        cardEmola        = v.findViewById(R.id.cardEmola)
        ivMpesaCheck     = v.findViewById(R.id.ivMpesaCheck)
        ivEmolaCheck     = v.findViewById(R.id.ivEmolaCheck)
        tilAmount        = v.findViewById(R.id.tilAmount)
        etAmount         = v.findViewById(R.id.etAmount)
        tilPhone         = v.findViewById(R.id.tilPhone)
        etPhone          = v.findViewById(R.id.etPhone)
        tilName          = v.findViewById(R.id.tilName)
        etName           = v.findViewById(R.id.etName)
        tvPhoneHint      = v.findViewById(R.id.tvPhoneHint)
        tvMethodLabel    = v.findViewById(R.id.tvMethodLabel)
        btnPay           = v.findViewById(R.id.btnPay)
        btnReset         = v.findViewById(R.id.btnReset)
        lottieOverlay    = v.findViewById(R.id.lottieOverlay)
        lottieProgress   = v.findViewById(R.id.lottieProgress)
        tvOverlayMessage = v.findViewById(R.id.tvOverlayMessage)
        cardResult       = v.findViewById(R.id.cardResult)
        ivResultIcon     = v.findViewById(R.id.ivResultIcon)
        tvResultTitle    = v.findViewById(R.id.tvResultTitle)
        tvResultRef      = v.findViewById(R.id.tvResultRef)
        tvResultStatus   = v.findViewById(R.id.tvResultStatus)
    }

    // ── Pré-preencher campos vindos da SubscriptionActivity ───────
    private fun prefillFromArgs() {
        val planName   = arguments?.getString(ARG_PLAN_NAME)   ?: ""
        val planAmount = arguments?.getDouble(ARG_PLAN_AMOUNT) ?: 0.0
        val userName   = arguments?.getString(ARG_USER_NAME)   ?: ""

        if (planAmount > 0) {
            etAmount.setText("%.2f".format(planAmount))
            etAmount.isEnabled  = false
            tilAmount.isEnabled = false
            tilAmount.helperText = "Plano $planName"
        }

        if (userName.isNotEmpty()) {
            etName.setText(userName)
            etName.isEnabled  = false
            tilName.isEnabled = false
        }
    }

    // ── Selecção de método ────────────────────────────────────────
    private fun setupMethodCards() {
        cardMpesa.setOnClickListener { viewModel.selectMethod(PaymentMethod.MPESA) }
        cardEmola.setOnClickListener { viewModel.selectMethod(PaymentMethod.EMOLA) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.selectedMethod.collect { method ->
                val mpesaSelected = method == PaymentMethod.MPESA
                applyCardSelected(cardMpesa, ivMpesaCheck, mpesaSelected)
                applyCardSelected(cardEmola, ivEmolaCheck, !mpesaSelected)
                tvMethodLabel.text = "Com ${method.label}"
                tvPhoneHint.text = when (method) {
                    PaymentMethod.MPESA -> "Formato: +258 84/85 XXX XXXX"
                    PaymentMethod.EMOLA -> "Formato: +258 86/87 XXX XXXX"
                }
                tilPhone.hint = "Número ${method.label}"
            }
        }
    }

    private fun applyCardSelected(card: MaterialCardView, check: ImageView, selected: Boolean) {
        card.strokeWidth   = if (selected) 3 else 0
        card.strokeColor   = ContextCompat.getColor(
            requireContext(), if (selected) R.color.color_primary else android.R.color.transparent
        )
        check.visibility   = if (selected) View.VISIBLE else View.GONE
        card.cardElevation = if (selected) 8f else 2f
    }

    // ── Overlay ───────────────────────────────────────────────────
    private fun showOverlay(message: String) {
        tvOverlayMessage.text = message
        lottieProgress.playAnimation()
        lottieOverlay.visibility = View.VISIBLE
    }

    private fun hideOverlay() {
        lottieOverlay.visibility = View.GONE
        lottieProgress.pauseAnimation()
    }

    // ── Botão pagar ───────────────────────────────────────────────
    private fun setupPayButton() {
        btnPay.setOnClickListener {
            val amountStr = etAmount.text.toString().trim()
            val phone     = etPhone.text.toString().trim()
            val name      = etName.text.toString().trim()

            tilAmount.error = null
            tilPhone.error  = null

            if (amountStr.isEmpty()) { tilAmount.error = "Introduza o valor"; return@setOnClickListener }
            val amount = amountStr.replace(",", ".").toDoubleOrNull()
            if (amount == null || amount <= 0) { tilAmount.error = "Valor inválido"; return@setOnClickListener }
            if (phone.isEmpty()) { tilPhone.error = "Introduza o número"; return@setOnClickListener }

            viewModel.processPayment(amount, phone, name)
        }

        btnReset.setOnClickListener {
            viewModel.resetState()
            etPhone.text?.clear()
        }
    }

    // ── Observar estado ───────────────────────────────────────────
    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.uiState.collect { state ->
                when (state) {
                    is PaymentUiState.Idle -> {
                        hideOverlay()
                        setFormEnabled(true)
                        cardResult.visibility = View.GONE
                        btnReset.visibility   = View.GONE
                        btnPay.visibility     = View.VISIBLE
                    }
                    is PaymentUiState.Loading -> {
                        showOverlay("A processar pagamento…")
                        setFormEnabled(false)
                        btnPay.visibility     = View.GONE
                        cardResult.visibility = View.GONE
                    }
                    is PaymentUiState.Pending -> {
                        showOverlay("A aguardar confirmação…")
                        setFormEnabled(false)
                        btnPay.visibility   = View.GONE
                        btnReset.visibility = View.GONE
                    }
                    is PaymentUiState.Success -> {
                        hideOverlay()
                        setFormEnabled(false)
                        btnPay.visibility   = View.GONE
                        btnReset.visibility = View.VISIBLE
                        showResult(
                            icon       = R.drawable.ic_check_circle,
                            iconTint   = R.color.color_success,
                            title      = "Pagamento confirmado!",
                            ref        = "Ref: ${state.response.reference ?: state.response.transactionId ?: "-"}",
                            statusText = "Estado: Pago"
                        )
                    }
                    is PaymentUiState.Error -> {
                        hideOverlay()
                        setFormEnabled(true)
                        btnPay.visibility     = View.VISIBLE
                        btnReset.visibility   = View.GONE
                        cardResult.visibility = View.GONE
                        Snackbar.make(btnPay, state.message, Snackbar.LENGTH_LONG)
                            .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.color_error))
                            .show()
                    }
                    is PaymentUiState.Timeout -> {
                        hideOverlay()
                        setFormEnabled(true)
                        btnPay.visibility     = View.VISIBLE
                        btnReset.visibility   = View.GONE
                        cardResult.visibility = View.GONE
                        Snackbar.make(btnPay, "Tempo esgotado. Tente novamente.", Snackbar.LENGTH_LONG)
                            .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.color_error))
                            .show()
                    }
                }
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────
    private fun setFormEnabled(enabled: Boolean) {
        etPhone.isEnabled     = enabled
        cardMpesa.isClickable = enabled
        cardEmola.isClickable = enabled
        etAmount.isEnabled    = false
        etName.isEnabled      = false
    }

    private fun showResult(icon: Int, iconTint: Int, title: String, ref: String, statusText: String) {
        cardResult.visibility = View.VISIBLE
        ivResultIcon.setImageResource(icon)
        ivResultIcon.setColorFilter(ContextCompat.getColor(requireContext(), iconTint))
        tvResultTitle.text  = title
        tvResultRef.text    = ref
        tvResultStatus.text = statusText
    }
}
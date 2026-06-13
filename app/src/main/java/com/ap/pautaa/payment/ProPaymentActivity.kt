package com.ap.pautaa.payment

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.ap.pautaa.databinding.ActivityProPaymentBinding

/**
 * Tela onde o utilizador escolhe o método de pagamento e compra a
 * assinatura PRO do Pautaa.
 *
 * Fluxo:
 *  - M-Pesa: resultado síncrono, mostra sucesso/erro direto.
 *  - e-Mola/mKesh: mostra "pending" e faz polling até resolver.
 *  - Cartão (Visa/MC, PayFast): abre [CheckoutWebViewActivity] com o checkout_url.
 *
 * Ao final, se sucesso, fecha com RESULT_OK — a tela anterior deve
 * recarregar o estado PRO (ProStatusChecker já vai refletir o novo
 * valor em `pagantes_professores/{uid}`).
 *
 * IMPORTANTE: todas as chamadas ao [PaymentRepository] já vêm protegidas
 * com try/catch e mensagens de erro traduzidas (ver [translateGatewayError]).
 * Esta Activity nunca recebe uma exceção crua — apenas [PaymentResult]
 * com `success = false` e `error` já em português.
 */
class ProPaymentActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProPaymentBinding
    private val viewModel: ProPaymentViewModel by viewModels()
    private lateinit var adapter: PaymentMethodAdapter

    private var selectedOption: PaymentOption? = null

    // Resultado do checkout via WebView (Visa/MC, PayFast)
    private val checkoutLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            mostrarSucesso()
        } else {
            mostrarErro("Pagamento não concluído.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProPaymentBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { finish() }

        setupPaymentMethodsList()
        setupListeners()
    }

    private fun setupPaymentMethodsList() {
        val options = defaultPaymentOptions()
        adapter = PaymentMethodAdapter(options) { option ->
            selectedOption = option
            atualizarCamposPorMetodo(option)
            binding.btnPagar.isEnabled = true
        }

        binding.recyclerPaymentMethods.layoutManager = LinearLayoutManager(this)
        binding.recyclerPaymentMethods.adapter = adapter
    }

    /** Mostra/oculta campos de telefone ou cartão conforme o método escolhido. */
    private fun atualizarCamposPorMetodo(option: PaymentOption) {
        binding.layoutPhone.visibility =
            if (option.requiresPhone) View.VISIBLE else View.GONE

        binding.layoutNome.visibility =
            if (option.requiresCardInfo) View.VISIBLE else View.GONE

        binding.layoutEmail.visibility =
            if (option.requiresCardInfo) View.VISIBLE else View.GONE

        binding.btnPagar.text = when (option.currency) {
            "ZAR" -> "Pagar"
            else -> "Pagar 150 MT"
        }
    }

    private fun setupListeners() {
        binding.btnPagar.setOnClickListener {
            iniciarPagamento()
        }
    }

    private fun iniciarPagamento() {
        val option = selectedOption
        if (option == null) {
            Toast.makeText(this, "Escolha um método de pagamento", Toast.LENGTH_SHORT).show()
            return
        }

        when {
            option.requiresPhone -> {
                val phone = binding.inputPhone.text?.toString()?.trim()
                if (phone.isNullOrEmpty()) {
                    binding.layoutPhone.error = "Informe o número de telefone"
                    return
                }
                binding.layoutPhone.error = null
                pagarComMobileMoney(option, phone)
            }

            option.requiresCardInfo -> {
                val nome = binding.inputNome.text?.toString()?.trim()
                val email = binding.inputEmail.text?.toString()?.trim()

                if (nome.isNullOrEmpty()) {
                    binding.layoutNome.error = "Informe o seu nome"
                    return
                }
                if (email.isNullOrEmpty() || !email.contains("@")) {
                    binding.layoutEmail.error = "Informe um e-mail válido"
                    return
                }
                binding.layoutNome.error = null
                binding.layoutEmail.error = null

                pagarComCartao(option, nome, email)
            }

            else -> {
                Toast.makeText(this, "Método não suportado.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ---------------------------------------------------------------
    // M-Pesa / e-Mola / mKesh
    // ---------------------------------------------------------------
    private fun pagarComMobileMoney(option: PaymentOption, phone: String) {
        mostrarLoading("A processar pagamento via ${option.label}...")

        when (option.method) {
            PaymentMethod.MPESA -> viewModel.comprarProMpesa(phone) { result ->
                runOnUiThread { tratarResultadoSincrono(result) }
            }

            PaymentMethod.EMOLA, PaymentMethod.MKESH -> {
                atualizarMensagemLoading("A aguardar confirmação no telemóvel...")
                viewModel.comprarProEmola(phone) { result ->
                    runOnUiThread { tratarResultadoSincrono(result) }
                }
            }

            else -> { /* não aplicável */ }
        }
    }

    /**
     * Trata resposta de M-Pesa (síncrono) ou e-Mola/mKesh (após polling).
     *
     * Quando o gateway recusa o pagamento (PIN errado, saldo insuficiente,
     * timeout, etc.), a Cloud Function devolve `status: "failed"` com uma
     * mensagem já traduzida em [result.error] — usamos essa mensagem
     * diretamente, sem texto genérico fixo.
     */
    private fun tratarResultadoSincrono(result: PaymentResult) {
        when (result.paymentStatus) {
            PaymentStatus.SUCCESS -> mostrarSucesso()

            PaymentStatus.FAILED -> mostrarErro(
                result.error ?: "Pagamento recusado. Verifique o saldo e tente novamente."
            )

            PaymentStatus.EXPIRED -> mostrarErro(
                result.error ?: "Tempo esgotado. O pedido expirou, tente novamente."
            )

            PaymentStatus.PENDING -> mostrarErro(
                "Ainda a confirmar. Verifique novamente em alguns instantes."
            )

            PaymentStatus.UNKNOWN -> mostrarErro(
                result.error ?: "Não foi possível confirmar o pagamento."
            )
        }
    }

    // ---------------------------------------------------------------
    // Visa/Mastercard e PayFast (Hosted Checkout)
    // ---------------------------------------------------------------
    private fun pagarComCartao(option: PaymentOption, nome: String, email: String) {
        mostrarLoading("A preparar checkout seguro...")

        viewModel.comprarProCartao(
            email = email,
            nome = nome,
            currency = option.currency,
            method = option.method
        ) { result ->
            runOnUiThread {
                ocultarLoading()

                if (result.isCheckout && result.checkout_url != null) {
                    val intent = Intent(this, CheckoutWebViewActivity::class.java)
                        .putExtra(CheckoutWebViewActivity.EXTRA_CHECKOUT_URL, result.checkout_url)
                    checkoutLauncher.launch(intent)
                } else {
                    mostrarErro(result.error ?: "Não foi possível iniciar o checkout.")
                }
            }
        }
    }

    // ---------------------------------------------------------------
    // Helpers de UI
    // ---------------------------------------------------------------
    private fun mostrarLoading(mensagem: String) {
        binding.btnPagar.isEnabled = false
        binding.layoutLoading.visibility = View.VISIBLE
        binding.textLoadingMessage.text = mensagem
    }

    private fun atualizarMensagemLoading(mensagem: String) {
        binding.textLoadingMessage.text = mensagem
    }

    private fun ocultarLoading() {
        binding.layoutLoading.visibility = View.GONE
        binding.btnPagar.isEnabled = true
    }

    private fun mostrarSucesso() {
        ocultarLoading()
        Toast.makeText(
            this,
            "Pagamento confirmado! O seu plano PRO foi ativado.",
            Toast.LENGTH_LONG
        ).show()
        setResult(Activity.RESULT_OK)
        finish()
    }

    private fun mostrarErro(mensagem: String) {
        ocultarLoading()
        Toast.makeText(this, mensagem, Toast.LENGTH_LONG).show()
    }
}
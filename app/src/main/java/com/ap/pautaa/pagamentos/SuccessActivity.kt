
package com.ap.pautaa.pagamentos

import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.ap.pautaa.R
import com.ap.pautaa.main.MainActivity
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import okhttp3.*
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

class SuccessActivity : BaseActivity() {

    // Views
    private lateinit var layoutVerifying: LinearLayout
    private lateinit var layoutSuccess: LinearLayout
    private lateinit var layoutError: LinearLayout

    private lateinit var tvVerifyingStep: TextView
    private lateinit var tvPlanType: TextView
    private lateinit var tvAmount: TextView
    private lateinit var tvEndDate: TextView
    private lateinit var tvErrorMessage: TextView

    private lateinit var btnStart: MaterialButton
    private lateinit var btnRetry: MaterialButton
    private lateinit var btnBack: MaterialButton

    private val database = FirebaseDatabase.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val httpClient = OkHttpClient()

    private var paymentReference: String = ""
    private var walletId: String = ""
    private var planType: String = ""
    private var paymentMethod: String = ""
    private var amount: Double = 0.0
    private var durationDays: Int = 30
    private var payerEmail: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_success)

        handleDeepLink(intent)
        initViews()
        displaySubscriptionDetails()

        // Iniciar verificação
        checkReferenceAndVerifyPayment()

        btnStart.setOnClickListener {
            navigateToMain()
        }

        btnRetry.setOnClickListener {
            showVerifyingState()
            checkReferenceAndVerifyPayment()
        }

        btnBack.setOnClickListener {
            finish()
        }
    }
    private fun handleDeepLink(intent: Intent?) {
        val data = intent?.data

        if (data != null) {
            // Pega a URL completa recebida pelo app
            val fullUrl = data.toString()

            // Mostra em alerta e log
            Toast.makeText(this, "DeepLink recebido:\n$fullUrl", Toast.LENGTH_LONG).show()
            Log.d("DeepLinkDebug", "DeepLink completo: $fullUrl")
        } else {
            Toast.makeText(this, getString(R.string.nenhum_deeplink_recebido), Toast.LENGTH_SHORT).show()
            Log.d("DeepLinkDebug", "Nenhum DeepLink recebido")
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun initViews() {
        layoutVerifying = findViewById(R.id.layoutVerifying)
        layoutSuccess = findViewById(R.id.layoutSuccess)
        layoutError = findViewById(R.id.layoutError)

        tvVerifyingStep = findViewById(R.id.tvVerifyingStep)
        tvPlanType = findViewById(R.id.tvPlanType)
        tvAmount = findViewById(R.id.tvAmount)
        tvEndDate = findViewById(R.id.tvEndDate)
        tvErrorMessage = findViewById(R.id.tvErrorMessage)

        btnStart = findViewById(R.id.btnStart)
        btnRetry = findViewById(R.id.btnRetry)
        btnBack = findViewById(R.id.btnBack)
    }

    private fun displaySubscriptionDetails() {
        tvPlanType.text = if (planType == "ANNUAL") "Anual" else "Mensal"
        tvAmount.text = "${amount.toInt()} MT"

        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, durationDays)
        val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        tvEndDate.text = dateFormat.format(calendar.time)
    }

    //  CONTROLE DE ESTADOS VISUAIS
    private fun showVerifyingState() {
        layoutVerifying.visibility = View.VISIBLE
        layoutSuccess.visibility = View.GONE
        layoutError.visibility = View.GONE
    }

    private fun showSuccessState() {
        layoutVerifying.visibility = View.GONE
        layoutSuccess.visibility = View.VISIBLE
        layoutError.visibility = View.GONE
    }

    private fun showErrorState(message: String) {
        layoutVerifying.visibility = View.GONE
        layoutSuccess.visibility = View.GONE
        layoutError.visibility = View.VISIBLE
        tvErrorMessage.text = message
    }

    private fun updateVerifyingStep(step: String) {
        runOnUiThread {
            tvVerifyingStep.text = step
        }
    }

    //  ETAPA 1: Verificar se referência já foi usada
    private fun checkReferenceAndVerifyPayment() {
        val currentUser = auth.currentUser

        if (currentUser == null) {
            showErrorState("Você precisa estar logado para ativar a assinatura")
            return
        }


        updateVerifyingStep("Etapa 1 de 3: Validando referência...")

        val usedRefsRef = database.getReference("used_payment_references").child(paymentReference)

        usedRefsRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.exists()) {
                    val usedBy = snapshot.child("usedBy").getValue(String::class.java) ?: "Desconhecido"
                    showErrorState("Esta referência já foi utilizada por $usedBy")
                } else {
                    verifyPaymentStatus()
                }
            }

            override fun onCancelled(error: DatabaseError) {
                showErrorState("Erro ao verificar referência: ${error.message}")
            }
        })
    }

    //  ETAPA 2: Verificar status do pagamento
    private fun verifyPaymentStatus() {
        updateVerifyingStep("Etapa 2 de 3: Confirmando pagamento...")

        val verifyUrl = "https://mozpayment.co.mz/api/1.1/wf/payment_history?idpay=$paymentReference&id=$walletId"

        Log.d("SuccessActivity", "Verificando: $verifyUrl")

        val request = Request.Builder()
            .url(verifyUrl)
            .get()
            .build()

        httpClient.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showErrorState("Erro ao conectar com servidor de pagamentos")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseBody = response.body?.string()

                runOnUiThread {
                    if (response.isSuccessful && responseBody != null) {
                        try {
                            val json = JSONObject(responseBody)
                            val status = json.optString("status", "")

                            Log.d("SuccessActivity", "Status: $status")

                            when (status.lowercase()) {
                                "completed" -> validateEmailAndSave()
                                "pending" -> showErrorState("Pagamento ainda em processamento. Aguarde alguns minutos.")
                                "failed", "cancelled" -> showErrorState("Pagamento não foi concluído")
                                else -> showErrorState("Status desconhecido: $status")
                            }
                        } catch (e: Exception) {
                            showErrorState("Erro ao processar resposta do servidor")
                        }
                    } else {
                        showErrorState("Erro na verificação (${response.code})")
                    }
                }
            }
        })
    }

    //  ETAPA 3: Validar email
    private fun validateEmailAndSave() {
        updateVerifyingStep("Etapa 3 de 3: Validando usuário...")

        val currentUser = auth.currentUser ?: return
        val loggedEmail = currentUser.email ?: ""

        val normalizedPayerEmail = payerEmail.trim().lowercase()
        val normalizedLoggedEmail = loggedEmail.trim().lowercase()

        if (normalizedPayerEmail != normalizedLoggedEmail) {
            showErrorState("Este pagamento foi feito por $normalizedPayerEmail, mas você está logado como $normalizedLoggedEmail")
            return
        }

        markReferenceAsUsedAndSave()
    }

    //  ETAPA 4: Marcar como usada e salvar
    private fun markReferenceAsUsedAndSave() {
        val currentUser = auth.currentUser ?: return
        val userId = currentUser.uid
        val userEmail = currentUser.email ?: ""

        val usedRefData = hashMapOf(
            "paymentReference" to paymentReference,
            "walletId" to walletId,
            "usedBy" to userEmail,
            "userId" to userId,
            "usedAt" to SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault()).format(Date()),
            "amount" to amount,
            "planType" to planType,
            "paymentMethod" to paymentMethod
        )

        val usedRefsRef = database.getReference("used_payment_references").child(paymentReference)

        usedRefsRef.setValue(usedRefData)
            .addOnSuccessListener {
                saveSubscriptionToRealtime()
            }
            .addOnFailureListener {
                showErrorState("Erro ao processar pagamento")
            }
    }

    private fun saveSubscriptionToRealtime() {
        val currentUser = auth.currentUser ?: return
        val userId = currentUser.uid
        val userEmail = currentUser.email ?: ""
        val userName = currentUser.displayName ?: "Usuário"

        val startDate = Calendar.getInstance()
        val endDate = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, durationDays)
        }

        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault())
        dateFormat.timeZone = TimeZone.getTimeZone("UTC")

        val subscriptionData = hashMapOf(
            "userId" to userId,
            "userEmail" to userEmail,
            "userName" to userName,
            "planType" to planType,
            "paymentMethod" to paymentMethod,
            "amount" to amount,
            "paymentReference" to paymentReference,
            "walletId" to walletId,
            "status" to "ACTIVE",
            "startDate" to dateFormat.format(startDate.time),
            "endDate" to dateFormat.format(endDate.time),
            "createdAt" to dateFormat.format(Date()),
            "updatedAt" to dateFormat.format(Date()),
            "isActive" to true
        )

        val subscriptionsRef = database.getReference("subscriptions").child(userId)

        subscriptionsRef.setValue(subscriptionData)
            .addOnSuccessListener {
                updateUserPremiumStatus(userId, userEmail, true)
                showSuccessState()
            }
            .addOnFailureListener {
                showErrorState("Erro ao salvar assinatura")
            }
    }

    private fun updateUserPremiumStatus(userId: String, userEmail: String, isPremium: Boolean) {
        val userRef = database.getReference("users").child(userId)

        val updates = hashMapOf<String, Any>(
            "isPremium" to isPremium,
            "premiumSince" to SimpleDateFormat(
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                Locale.getDefault()
            ).format(Date()),
            "email" to userEmail
        )

        userRef.updateChildren(updates)
    }

    private fun navigateToMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    override fun onBackPressed() {
        super.onBackPressed()
        if (layoutSuccess.visibility == View.VISIBLE) {
            navigateToMain()
        } else {
            finish()
        }
    }
}


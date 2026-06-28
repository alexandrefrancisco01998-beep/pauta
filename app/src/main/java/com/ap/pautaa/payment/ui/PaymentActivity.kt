package com.ap.pautaa.payment.ui

import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import com.ap.pautaa.R
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth

class PaymentActivity : AppCompatActivity() {

    private lateinit var fragmentContainer: FrameLayout
    private lateinit var scrollSubscription: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_subscription)

        fragmentContainer  = findViewById(R.id.fragmentContainer)
        scrollSubscription = findViewById(R.id.scrollSubscription)

        findViewById<MaterialButton>(R.id.btnIndividual).setOnClickListener {
            openPayment("Individual", 46.76)
        }

        findViewById<MaterialButton>(R.id.btnSuperTurma).setOnClickListener {
            openPayment("Super Turma", 197.00)
        }

        findViewById<MaterialButton>(R.id.btnSuperEscola).setOnClickListener {
            openPayment("Super Escola", 546.76)
        }
    }

    private fun openPayment(planName: String, amount: Double) {
        val userName = FirebaseAuth.getInstance().currentUser?.displayName ?: ""

        // Mostra o container e esconde o scroll
        fragmentContainer.visibility  = View.VISIBLE
        scrollSubscription.visibility = View.GONE

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, PaymentFragment.newInstance(planName, amount, userName))
            .addToBackStack(null)
            .commit()
    }

    // Botão back volta aos planos
    override fun onBackPressed() {
        if (supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStack()
            fragmentContainer.visibility  = View.GONE
            scrollSubscription.visibility = View.VISIBLE
        } else {
            super.onBackPressed()
        }
    }
}
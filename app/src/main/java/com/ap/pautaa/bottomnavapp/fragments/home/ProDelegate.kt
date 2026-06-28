package com.ap.pautaa.bottomnavapp.fragments.home

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import androidx.appcompat.widget.AppCompatButton
import com.ap.pautaa.R
import com.ap.pautaa.payment.ui.PaymentActivity
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth

/**
 * Responsável pelo fluxo de ativação PRO.
 */
class ProDelegate(
    private val context: Context,
    private val isAdded: () -> Boolean
) {

    fun verificarStatusProEExecutar(acao: () -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        ProStatusChecker.isPro(uid) { isPro ->
            if (!isAdded()) return@isPro

            if (isPro) {
                acao()
            } else {
                mostrarDialogoPro()
            }
        }
    }

    public fun mostrarDialogoPro() {
        val view = LayoutInflater.from(context)
            .inflate(R.layout.dialog_pro, null)

        val btnUpgrade =
            view.findViewById<AppCompatButton>(R.id.btnUpgrade)

        val dialog = AlertDialog.Builder(context)
            .setView(view)
            .create()

        btnUpgrade.setOnClickListener {
            context.startActivity(
                Intent(context, PaymentActivity::class.java)
            )
            dialog.dismiss()
        }

        dialog.show()
    }
}
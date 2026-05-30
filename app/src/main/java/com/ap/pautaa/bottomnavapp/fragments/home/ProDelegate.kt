package com.ap.pautaa.bottomnavapp.fragments.home

import android.content.Context
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatButton
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Responsável pelo fluxo de activação PRO via M-Pesa / e-Mola.
 */
class ProDelegate(
    private val context: Context,
    private val isAdded: () -> Boolean
) {

    fun verificarStatusProEExecutar(acao: () -> Unit) {
        val email = FirebaseAuth.getInstance().currentUser?.email ?: return
        ProStatusChecker.isPro(email) { isPro ->
            if (isPro) acao() else mostrarDialogoPro()
        }
    }

    fun mostrarDialogoPro() {
        val view         = LayoutInflater.from(context).inflate(R.layout.dialog_pro, null)
        val btnSerPro    = view.findViewById<AppCompatButton>(R.id.btnSerPro) ?: return
        val editSmsTexto = view.findViewById<EditText>(R.id.edit_sms_texto) ?: return

        val dialog = AlertDialog.Builder(context).setView(view).setCancelable(true).create()

        btnSerPro.setOnClickListener {
            val smsTexto = editSmsTexto.text.toString().trim()
            if (smsTexto.isEmpty()) {
                Toast.makeText(context, "Cole a mensagem do M-Pesa ou e-Mola", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnSerPro.isEnabled = false
            btnSerPro.text      = "Enviando..."

            val user = FirebaseAuth.getInstance().currentUser
            if (user == null) {
                Toast.makeText(context, "Precisa estar autenticado", Toast.LENGTH_SHORT).show()
                btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                return@setOnClickListener
            }

            val tipoPagamento = when {
                smsTexto.contains("ID da transacao", ignoreCase = true) -> "emola"
                smsTexto.contains("Confirmado",       ignoreCase = true) -> "mpesa"
                else -> {
                    Toast.makeText(context, "Mensagem invalida. Use M-Pesa ou e-Mola", Toast.LENGTH_LONG).show()
                    btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                    return@setOnClickListener
                }
            }

            val valor = Regex("""(\d+(?:\.\d+)?)MT""")
                .findAll(smsTexto)
                .map { it.groupValues[1].toDoubleOrNull() ?: 0.0 }
                .filter { it > 1.0 }
                .firstOrNull()

            if (valor == null) {
                Toast.makeText(context, "Nao foi possivel extrair o valor.", Toast.LENGTH_LONG).show()
                btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                return@setOnClickListener
            }

            val (plano, partilhas) = when {
                valor in 24.0..26.0     -> Pair("Mensal",  5)
                valor in 199.0..201.0   -> Pair("Mensal",  20)
                valor in 249.0..251.0   -> Pair("Anual",   5)
                valor in 1999.0..2001.0 -> Pair("Anual",   20)
                else -> {
                    Toast.makeText(context, "Valor invalido. Use 25MT, 200MT, 250MT ou 2000MT", Toast.LENGTH_LONG).show()
                    btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                    return@setOnClickListener
                }
            }

            val codigoTransacao =
                Regex("""Confirmado\s+([A-Z0-9]+)""").find(smsTexto)?.groupValues?.get(1)
                    ?: Regex("""ID da transacao\s+([A-Z0-9.]+)""").find(smsTexto)?.groupValues?.get(1)

            if (codigoTransacao == null) {
                Toast.makeText(context, "Nao foi possivel extrair o codigo.", Toast.LENGTH_LONG).show()
                btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                return@setOnClickListener
            }

            val ref = FirebaseDatabase.getInstance().getReference("pagantes_professores")
            ref.orderByChild("codigo_transacao").equalTo(codigoTransacao)
                .addListenerForSingleValueEvent(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        if (snapshot.exists()) {
                            Toast.makeText(context, "Este codigo ja foi utilizado.", Toast.LENGTH_LONG).show()
                            btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                            return
                        }

                        val calendar       = Calendar.getInstance()
                        val sdf            = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                        val dataEnvio      = sdf.format(calendar.time)
                        val timestampEnvio = calendar.timeInMillis
                        val diasExpiracao  = if (plano == "Anual") 365 else 30
                        calendar.add(Calendar.DAY_OF_YEAR, diasExpiracao)
                        val dataExpiracao      = sdf.format(calendar.time)
                        val timestampExpiracao = calendar.timeInMillis

                        val dados = hashMapOf(
                            "email_usuario"       to (user.email ?: ""),
                            "codigo_transacao"    to codigoTransacao,
                            "tipo_pagamento"      to tipoPagamento,
                            "valor"               to valor,
                            "plano"               to plano,
                            "partilhas"           to partilhas,
                            "dias_validade"       to diasExpiracao,
                            "sms_completo"        to smsTexto,
                            "status"              to "pendente",
                            "data_envio"          to dataEnvio,
                            "data_expiracao"      to dataExpiracao,
                            "timestamp_envio"     to timestampEnvio,
                            "timestamp_expiracao" to timestampExpiracao,
                            "data_validacao"      to "",
                            "timestamp_validacao" to 0
                        )

                        ref.push().setValue(dados)
                            .addOnSuccessListener {
                                if (!isAdded()) return@addOnSuccessListener
                                dialog.dismiss()
                                Toast.makeText(context, "Enviado! Aguarde a validacao.", Toast.LENGTH_LONG).show()
                            }
                            .addOnFailureListener { e ->
                                if (!isAdded()) return@addOnFailureListener
                                Toast.makeText(context, "Erro ao enviar: ${e.message}", Toast.LENGTH_LONG).show()
                                btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                            }
                    }

                    override fun onCancelled(error: DatabaseError) {
                        if (!isAdded()) return
                        Toast.makeText(context, "Erro: ${error.message}", Toast.LENGTH_SHORT).show()
                        btnSerPro.isEnabled = true; btnSerPro.text = "Enviar e Activar"
                    }
                })
        }
        dialog.show()
    }
}
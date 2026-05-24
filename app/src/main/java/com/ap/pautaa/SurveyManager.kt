package com.ap.pautaa

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.Window
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.database.FirebaseDatabase
import java.util.*
import com.itextpdf.text.factories.GreekAlphabetFactory.getString
/**
 * Classe responsável por gerenciar a lógica de pesquisas e surveys do aplicativo
 */
object SurveyManager {

    private const val TAG = "SurveyManager"

    /**
     * Verifica e exibe survey se necessário
     */
    fun checkAndShowSurvey(context: AppCompatActivity) {
        val deviceId = getDeviceId(context)
        val db = FirebaseDatabase.getInstance()
        val configRef = db.getReference("surveys/config")
        val respostasRef = db.getReference("surveys/respostas").child(deviceId)

        // Cria nó do dispositivo se não existir
        respostasRef.get().addOnCompleteListener { checkTask ->
            if (!checkTask.result.exists()) {
                respostasRef.setValue(mapOf<String, Boolean>())
            }

            // Pega dias válidos
            configRef.get().addOnCompleteListener { task ->
                if (task.isSuccessful && task.result.exists()) {
                    val diasValidos: List<Long> = task.result
                        .child("diasValidos")
                        .children.mapNotNull { it.getValue(Long::class.java) }

                    val calendar = Calendar.getInstance()
                    val hoje = calendar.get(Calendar.DAY_OF_MONTH)
                    val mes = calendar.get(Calendar.MONTH)
                    val ano = calendar.get(Calendar.YEAR)
                    val chave = "$ano-$mes-$hoje"

                    // Verifica se já respondeu neste dispositivo
                    respostasRef.child(chave).get().addOnCompleteListener { respTask ->
                        val jaVisto = respTask.isSuccessful && respTask.result.exists()

                        if (!jaVisto && diasValidos.contains(hoje.toLong())) {
                            showSurveyThankYouDialog(context)
                            // Marca como respondido apenas para este dispositivo
                            respostasRef.child(chave).setValue(true)
                        }
                    }
                } else {
                    Log.d(TAG, "Configuração de dias válidos não encontrada no Firebase")
                }
            }.addOnFailureListener { e ->
                Log.e(TAG, "Erro ao acessar Firebase: ${e.message}")
            }
        }
    }

    /**
     * Mostra o diálogo de agradecimento do survey
     */
    private fun showSurveyThankYouDialog(context: AppCompatActivity) {
        val dialog = Dialog(context).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(R.layout.queresavaliar)
            setCancelable(false)
            window?.setBackgroundDrawableResource(R.color.color_transparent)
        }

        val btnCancel = dialog.findViewById<Button>(R.id.btn_cancel)
        val btnNow = dialog.findViewById<Button>(R.id.btn_now)

        btnCancel.setOnClickListener {
            dialog.dismiss()
            Toast.makeText(context, getString(R.string.operacao_cancelada), Toast.LENGTH_SHORT).show()
        }

        btnNow.setOnClickListener {
            dialog.dismiss()
            proceedWithSurveyAction(context)
        }

        dialog.show()
    }

    /**
     * Procede com a ação do survey
     */
    private fun proceedWithSurveyAction(context: AppCompatActivity) {
        Toast.makeText(context, getString(R.string.processando_agora), Toast.LENGTH_SHORT).show()
        context.startActivity(Intent(context, SurveyActivity::class.java))
    }

    /**
     * Gera ou recupera ID único do dispositivo
     */
    private fun getDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        var deviceId = prefs.getString("deviceId", null)
        if (deviceId.isNullOrEmpty()) {
            deviceId = UUID.randomUUID().toString()
            prefs.edit().putString("deviceId", deviceId).apply()
        }
        return deviceId
    }

    /**
     * Verifica se há conexão com a internet
     */
    fun isInternetAvailable(context: Context): Boolean {
        // Implementar verificação de conectividade
        // Esta função deve ser implementada de acordo com suas necessidades
        return true // Placeholder
    }

    /**
     * Verifica data e abre atualização se necessário
     */
    fun verificarDataEAbrirAtualizacao(context: Context) {
        // Implementar lógica de verificação de atualização
        // Esta função deve ser implementada de acordo com suas necessidades
        Log.d(TAG, "Verificando atualizações...")
    }
}


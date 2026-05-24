package com.app.beee

import android.app.ProgressDialog
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.ap.pautaa.Main
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.android.gms.tasks.Tasks

import com.itextpdf.text.factories.GreekAlphabetFactory.getString
class PerfilDialogHelper(private val context: Context) {

    private val TAG = "PerfilDialogHelper"
    private val db = FirebaseFirestore.getInstance()
    private val progressDialog: ProgressDialog by lazy {
        ProgressDialog(context).apply { setCancelable(false) }
    }

    /** ---------- Logout ---------- */

    /** ---------- Apagar conta e dados ---------- */
    fun deletarTodosOsDadosEDeslogar(auth: FirebaseAuth) {
        AlertDialog.Builder(context)
            .setTitle("Apagar")
            .setMessage(getString(R.string.deseja_realmente_apagar_a_sua_conta_esta_acao_nao))
            .setPositiveButton("Apagar") { _, _ ->
                try {
                    agoraApagar(auth)
                } catch (e: Exception) {
                    Log.e(TAG, "Erro durante exclusão", e)
                    Toast.makeText(context, getString(R.string.erro_ao_apagar_conta), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun agoraApagar(auth: FirebaseAuth) {
        val user = auth.currentUser
        val userId = user?.uid

        if (userId == null || user == null) {
            Toast.makeText(context, getString(R.string.usuario_nao_esta_logado), Toast.LENGTH_SHORT).show()
            return
        }

        progressDialog.setMessage(getString(R.string.apagando_dados_e_conta))
        progressDialog.show()

        val colecoesRelacionadas = listOf("users", "permuta_requests", "notificacoes", "disciplinas", "permutas")
        val tarefas = colecoesRelacionadas.map { colecao ->
            db.collection(colecao).document(userId).delete()
        }

        Tasks.whenAllComplete(tarefas)
            .addOnSuccessListener {
                user.delete()
                    .addOnCompleteListener { deleteTask ->
                        progressDialog.dismiss()
                        if (deleteTask.isSuccessful) {
                            Toast.makeText(context, getString(R.string.conta_e_dados_apagados_com_sucesso), Toast.LENGTH_LONG).show()
                            auth.signOut()
                            val intent = Intent(context, Main::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            }
                            context.startActivity(intent)
                            if (context is android.app.Activity) context.finishAffinity()
                        } else {
                            Toast.makeText(context, "Erro ao deletar conta: ${deleteTask.exception?.message}", Toast.LENGTH_LONG).show()
                        }
                    }
            }
            .addOnFailureListener { e ->
                progressDialog.dismiss()
                Toast.makeText(context, "Erro ao apagar dados: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}

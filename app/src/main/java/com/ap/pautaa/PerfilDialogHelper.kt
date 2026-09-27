package com.ap.pautaa

import android.app.ProgressDialog
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.android.gms.tasks.Tasks

/**
 * onContaApagada é chamado após o signOut(), já com a conta apagada. Não reinicia
 * nenhuma Activity — LoginScreen já não é uma Activity separada, é a própria rota
 * Perfil do NavHost reagindo ao signOut() (ver PerfilViewModel.iniciar: uid == null
 * -> precisaLogin = true). O chamador deve passar algo como { navController.popBackStack() }
 * ou equivalente para voltar à rota Perfil, onde o LoginScreen aparece sozinho.
 */
class PerfilDialogHelper(
    private val context: Context,
    private val onContaApagada: () -> Unit = {}
) {

    private val TAG = "PerfilDialogHelper"
    private val db = FirebaseFirestore.getInstance()
    private val progressDialog: ProgressDialog by lazy {
        ProgressDialog(context).apply { setCancelable(false) }
    }

    fun deletarTodosOsDadosEDeslogar(auth: FirebaseAuth) {
        AlertDialog.Builder(context)
            .setTitle("Apagar")
            .setMessage(context.getString(R.string.deseja_realmente_apagar_a_sua_conta_esta_acao_nao))
            .setPositiveButton("Apagar") { _, _ ->
                try {
                    agoraApagar(auth)
                } catch (e: Exception) {
                    Log.e(TAG, "Erro durante exclusão", e)
                    Toast.makeText(context, context.getString(R.string.erro_ao_apagar_conta), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun agoraApagar(auth: FirebaseAuth) {
        val user = auth.currentUser
        val userId = user?.uid

        if (userId == null || user == null) {
            Toast.makeText(context, context.getString(R.string.usuario_nao_esta_logado), Toast.LENGTH_SHORT).show()
            return
        }

        progressDialog.setMessage(context.getString(R.string.apagando_dados_e_conta))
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
                            Toast.makeText(context, context.getString(R.string.conta_e_dados_apagados_com_sucesso), Toast.LENGTH_LONG).show()
                            auth.signOut()
                            onContaApagada()
                        } else {
                            val erroMsg = deleteTask.exception?.message ?: ""
                            Toast.makeText(context, context.getString(R.string.erro_ao_deletar_conta_param, erroMsg), Toast.LENGTH_LONG).show()
                        }
                    }
            }
            .addOnFailureListener { e ->
                progressDialog.dismiss()
                val erroMsg = e.message ?: ""
                Toast.makeText(context, context.getString(R.string.erro_ao_apagar_dados_param, erroMsg), Toast.LENGTH_LONG).show()
            }
    }
}
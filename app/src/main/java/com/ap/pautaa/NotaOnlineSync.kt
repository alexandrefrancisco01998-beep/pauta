
package com.ap.pautaa

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

object NotaOnlineSync {

    private val db = FirebaseFirestore.getInstance()
    private const val TAG = "NotaOnlineSync"

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val cap = cm.getNetworkCapabilities(network) ?: return false
        return cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun sincronizarNotas(
        context: Context,
        alunoId: Long,
        alunoNome: String,
        turmaId: Long,
        disciplinaId: Long,
        disciplinaNome: String,
        trimestre: Int,
        mt: Float? = null,
        mf: Float? = null,
        onResult: ((sucesso: Boolean, mensagem: String) -> Unit)? = null  //  NOVO
    ) {
        if (!isOnline(context)) {
            val msg = "Sem internet — sync não realizado para $alunoNome"
            Log.d(TAG, msg)
            onResult?.invoke(false, " Sem conexão à internet")  //  Informa
            return
        }

        val emailProf = FirebaseAuth.getInstance().currentUser?.email
        if (emailProf == null) {
            val msg = "Professor não autenticado"
            Log.w(TAG, "$msg — sync ignorado")
            onResult?.invoke(false, " Professor não autenticado")  //  Informa
            return
        }

        val emailKey = emailProf
            .replace("@", "_at_")
            .replace(".", "_")

        val dados = mutableMapOf<String, Any>(
            "alunoNome" to alunoNome,
            "disciplinaNome" to disciplinaNome,
            "ultimaAtualizacao" to System.currentTimeMillis()
        )

        if (trimestre in 1..3 && mt != null) {
            dados["mt$trimestre"] = mt
        }

        if (mf != null) {
            dados["mediaFinal"] = mf
        }

        val docRef = db
            .collection("professores").document(emailKey)
            .collection("turmas").document(turmaId.toString())
            .collection("disciplinas").document(disciplinaId.toString())
            .collection("alunos").document(alunoId.toString())

        docRef.set(dados, SetOptions.merge())
            .addOnSuccessListener {
                Log.d(TAG, "Sync OK: $alunoNome | T$trimestre | MT=$mt | MF=$mf")
                onResult?.invoke(true, " Notas de $alunoNome sincronizadas")  //  Informa
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Erro ao sincronizar nota de $alunoNome", e)
                onResult?.invoke(false, " Erro ao sincronizar: ${e.message}")  //  Informa
            }
    }
}
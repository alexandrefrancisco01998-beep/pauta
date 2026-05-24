
package com.ap.pautaa.pro

import com.google.firebase.database.FirebaseDatabase

/**
 * Verifica se um professor tem estado PRO activo.
 *
 * Um professor é PRO se existir pelo menos um registo em
 * "pagantes_professores" com:
 *   • email_usuario == email do professor
 *   • status == "aprovado" OU "ativo"
 *
 * Uso:
 *   ProStatusChecker.isPro(email) { isPro ->
 *       // isPro = true → PRO   |   false → normal
 *   }
 */
object ProStatusChecker {

    private val db = FirebaseDatabase.getInstance()
    private const val NODE = "pagantes_professores"

    /**
     * @param email    Email do professor a verificar
     * @param callback Chamado na main thread com true se PRO, false caso contrário
     */
    fun isPro(email: String, callback: (Boolean) -> Unit) {
        if (email.isBlank()) {
            callback(false)
            return
        }

        // ── .get() vai sempre ao servidor primeiro (ignora cache stale) ───────
        // Substitui addListenerForSingleValueEvent que devolvia cache antiga
        // quando o utilizador acabava de pagar e o app já estava aberto.
        db.getReference(NODE)
            .orderByChild("email_usuario")
            .equalTo(email)
            .get()
            .addOnSuccessListener { snapshot ->
                val pro = snapshot.children.any { child ->
                    val status = child.child("status")
                        .getValue(String::class.java) ?: ""
                    status == "aprovado" || status == "ativo"
                }
                callback(pro)
            }
            .addOnFailureListener {
                // Sem rede — tenta cache como fallback
                callback(false)
            }
    }
}

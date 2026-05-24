package com.ap.pautaa.repositorio

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener

/**
 * PresenceManager
 * 
 * Sistema de presença profissional baseado exclusivamente em escritas diretas
 * no Firebase Realtime Database.
 *
 *  NÃO depende de .info/connected nem do OnlineManager do Firebase.
 *  Ao chamar [parar], escreve isOnline=false IMEDIATAMENTE e de forma
 *    assíncrona — sem bloquear a UI.
 *  O onDisconnect() serve apenas como fallback para crashes/queda de rede.
 *  [pararComCallback] permite esperar a confirmação antes de navegar
 *    (usado no fluxo de logout manual).
 *
 * Estrutura no RTDB:
 *   status/{userId}/
 *     isOnline   : Boolean
 *     lastActive : Long  (timestamp do servidor em ms)
 */
object PresenceManager {

    private val db get() = FirebaseDatabase.getInstance()

    // Listener de .info/connected para renovar o onDisconnect() após reconexão
    private var connectedListener: ValueEventListener? = null

    // =========================================================================
    // API PÚBLICA
    // =========================================================================

    /**
     * Inicia o tracking de presença.
     * Escreve online=true imediatamente e agenda onDisconnect() como fallback.
     * O listener de .info/connected renova o onDisconnect() após reconexões.
     */
    fun iniciar(userId: String) {
        if (userId.isBlank()) return

        val statusRef = db.getReference("status/$userId")

        // 1. Escreve online agora
        statusRef.setValue(onlineData())

        // 2. Agenda fallback para crash / queda de rede
        statusRef.onDisconnect().setValue(offlineData())

        // 3. Renova o onDisconnect() após cada reconexão
        val connectedRef = db.getReference(".info/connected")
        connectedListener?.let { connectedRef.removeEventListener(it) }

        connectedListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) ?: false
                if (connected) {
                    // Reconectou — garante onDisconnect() e regrava online
                    statusRef.onDisconnect().setValue(offlineData())
                    statusRef.setValue(onlineData())
                }
            }
            override fun onCancelled(error: DatabaseError) { /* silencioso */ }
        }
        connectedRef.addValueEventListener(connectedListener!!)
    }

    /**
     * Para o tracking e marca offline de forma FIRE-AND-FORGET.
     * Chamado pelo MyApp via AuthStateListener — não bloqueia.
     */
    fun parar(userId: String) {
        if (userId.isBlank()) return
        limparListener()

        val statusRef = db.getReference("status/$userId")
        statusRef.onDisconnect().cancel()   // remove o fallback pendente
        statusRef.setValue(offlineData())   // escreve offline (fire-and-forget)
    }

    /**
     * Para o tracking e chama [onConcluido] após a confirmação da escrita.
     *
     * USE ESTE MÉTODO NO BOTÃO DE LOGOUT para garantir que o Firebase
     * registou isOnline=false ANTES de chamar FirebaseAuth.signOut().
     *
     * Exemplo de uso no Fragment de perfil:
     *
     *   PresenceManager.pararComCallback(uid) {
     *       FirebaseAuth.getInstance().signOut()
     *       startActivity(Intent(requireContext(), Main::class.java).apply {
     *           flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
     *       })
     *   }
     */
    fun pararComCallback(userId: String, onConcluido: () -> Unit) {
        if (userId.isBlank()) {
            onConcluido()
            return
        }
        limparListener()

        val statusRef = db.getReference("status/$userId")
        statusRef.onDisconnect().cancel()

        statusRef.setValue(offlineData())
            .addOnCompleteListener { onConcluido() }   // navega só depois da confirmação
            .addOnFailureListener  { onConcluido() }   // falha de rede → navega na mesma
    }

    // =========================================================================
    // PRIVADO
    // =========================================================================

    private fun limparListener() {
        connectedListener?.let {
            db.getReference(".info/connected").removeEventListener(it)
            connectedListener = null
        }
    }

    private fun onlineData() = mapOf(
        "isOnline"   to true,
        "lastActive" to ServerValue.TIMESTAMP
    )

    private fun offlineData() = mapOf(
        "isOnline"   to false,
        "lastActive" to ServerValue.TIMESTAMP
    )
}
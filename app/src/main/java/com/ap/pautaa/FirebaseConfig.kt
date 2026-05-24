package com.ap.pautaa

import com.google.firebase.database.FirebaseDatabase

/**
 * Configuracao do Firebase para suporte offline.
 *
 * OBRIGATORIO: Chamar FirebaseConfig.configurar() UMA UNICA VEZ,
 * antes de qualquer outra operacao Firebase.
 *
 * Local recomendado: Application.onCreate()
 *
 * Exemplo:
 *
 *   class PautaaApplication : Application() {
 *       override fun onCreate() {
 *           super.onCreate()
 *           FirebaseConfig.configurar()
 *       }
 *   }
 *
 * Nao chamar em Activity ou Fragment — pode ser chamado multiplas vezes
 * e o Firebase lanca IllegalStateException se setPersistenceEnabled
 * for chamado apos a primeira operacao de base de dados.
 */
object FirebaseConfig {

    /**
     * Activa a persistencia offline do Firebase Realtime Database.
     *
     * Com persistencia activa:
     *   - Escritas feitas sem internet sao guardadas em fila local
     *   - Quando a internet voltar, o Firebase envia automaticamente
     *   - O comportamento e transparente — nenhum codigo adicional necessario
     */
    fun configurar() {
        val db = FirebaseDatabase.getInstance()

        // Activa persistencia de dados em disco entre sessoes
        db.setPersistenceEnabled(true)

        // Mantem o no de backups sincronizado em background
        db.getReference("backups").keepSynced(true)
    }
}

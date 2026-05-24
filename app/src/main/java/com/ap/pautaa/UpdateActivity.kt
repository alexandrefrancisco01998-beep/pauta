package com.ap.pautaa


import com.ap.pautaa.configuracoes.BaseActivity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.google.android.material.button.MaterialButton

class UpdateActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_update)

        // Desabilitar botão de voltar
        supportActionBar?.setDisplayHomeAsUpEnabled(false)

        val btnUpdatePlayStore = findViewById<MaterialButton>(R.id.btnUpdatePlayStore)

        btnUpdatePlayStore.setOnClickListener {
            abrirPlayStore()
        }
    }

    private fun abrirPlayStore() {
        val packageName = applicationContext.packageName

        try {
            // Tentar abrir diretamente no app da Play Store
            val playStoreIntent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("market://details?id=$packageName")
                setPackage("com.android.vending")
            }
            startActivity(playStoreIntent)
        } catch (e: ActivityNotFoundException) {
            // Se não tiver o app da Play Store, abrir no navegador
            try {
                val webIntent = Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
                }
                startActivity(webIntent)
            } catch (e: Exception) {
                Toast.makeText(
                    this,
                    "Não foi possível abrir a Play Store",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Desabilitar o botão de voltar do dispositivo
    override fun onBackPressed() {
        // Não fazer nada - bloqueia o usuário de voltar
    }
}
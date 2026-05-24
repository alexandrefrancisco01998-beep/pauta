package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import com.ap.pautaa.repositorio.PerfilActivity
import com.google.android.material.button.MaterialButton

class Pergunta : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Corrige o layout usado (se tiver um específico para essa activity)
        setContentView(R.layout.activity_pergunta)

        val btnSignUp = findViewById<LinearLayout>(R.id.buttonContainer)
        val btnLogIn = findViewById<LinearLayout>(R.id.btnLogIn)

        btnSignUp.setOnClickListener {
            val intent = Intent(this, Main::class.java)
            startActivity(intent)    }

        btnLogIn.setOnClickListener {
            val intent = Intent(this, RegisterActivity::class.java)
            startActivity(intent)    }

        window.statusBarColor = ContextCompat.getColor(this, R.color.color_surface)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

    }

}

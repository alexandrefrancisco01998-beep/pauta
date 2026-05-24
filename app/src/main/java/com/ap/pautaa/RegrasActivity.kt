package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import android.widget.CheckBox
import androidx.appcompat.app.AppCompatDelegate
import com.ap.pautaa.main.MainActivity

class RegrasActivity : BaseActivity() {

    private lateinit var btnProsseguir: Button
    private lateinit var checkBoxLivre: CheckBox
    private lateinit var checkBoxGestao: CheckBox
    private lateinit var checkBoxTaxa: CheckBox
    private lateinit var checkBoxAcei: CheckBox
    private lateinit var textContainer: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )
        setContentView(R.layout.activity_regras)

        // Detectar o tema atual e ajustar cores
        adjustTheme()
        // Inicializa os componentes
        btnProsseguir = findViewById(R.id.btnContinue)
        checkBoxLivre = findViewById(R.id.checkBoxFree)
        checkBoxGestao = findViewById(R.id.checkBoxManagement)
        checkBoxTaxa = findViewById(R.id.checkBoxPremium)
        checkBoxAcei = findViewById(R.id.checkBoxAcceptAll)

        // Ocultar o botão no início
        btnProsseguir.visibility = Button.INVISIBLE

        // SharedPreferences para salvar o estado das regras
        val sharedPreferences: SharedPreferences = getSharedPreferences("AppPrefs", MODE_PRIVATE)
        val editor = sharedPreferences.edit()

        // Verifica se o usuário já preencheu as regras anteriormente
        if (sharedPreferences.getBoolean("RegrasPreenchidas", false)) {
            startActivity(Intent(this, MainActivity::class.java)) // Se já tiver preenchido, redireciona
            finish()
        }

        // Define os listeners para os CheckBoxes
        checkBoxLivre.setOnCheckedChangeListener { _, _ -> checkAllSelected() }
        checkBoxGestao.setOnCheckedChangeListener { _, _ -> checkAllSelected() }
        checkBoxTaxa.setOnCheckedChangeListener { _, _ -> checkAllSelected() }
        checkBoxAcei.setOnCheckedChangeListener { _, _ -> checkAllSelected() }

        // Ação do botão de prosseguir
        btnProsseguir.setOnClickListener {
            // Salva no SharedPreferences que o usuário aceitou as regras
            editor.putBoolean("RegrasPreenchidas", true)
            editor.apply()

            // Mensagem para o usuário
            Toast.makeText(this, getString(R.string.regras_aceitas_prosseguindo), Toast.LENGTH_SHORT).show()

            // Segue para a MainActivity (ou qualquer outra tela)
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }

    // Função para verificar se todas as opções estão selecionadas
    private fun checkAllSelected() {
        val allSelected = checkBoxLivre.isChecked && checkBoxGestao.isChecked && checkBoxTaxa.isChecked && checkBoxAcei.isChecked
        if (allSelected) {
            btnProsseguir.visibility = Button.VISIBLE // Torna o botão visível quando todas as opções são selecionadas
            btnProsseguir.isEnabled = true // Habilita o botão
        } else {
            btnProsseguir.visibility = Button.INVISIBLE // Esconde o botão se não estiver tudo selecionado
            btnProsseguir.isEnabled = false // Desabilita o botão
        }
    }

    private fun adjustTheme() {
        val isLightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_NO
        changeStatusBarColor(isLightMode)
    }

    private fun changeStatusBarColor(isLightMode: Boolean) {
        if (isLightMode) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_surface)
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        } else {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_primary_dark)
            window.decorView.systemUiVisibility = 0
        }
    }
}

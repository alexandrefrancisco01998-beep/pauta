package com.ap.pautaa.tutoriais


import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Bundle
import android.text.Html
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.viewpager.widget.ViewPager
import com.ap.pautaa.R
import com.ap.pautaa.main.MainActivity

class NavigationActivity : BaseActivity() {

    private lateinit var slideViewPager: ViewPager
    private lateinit var dotIndicator: LinearLayout
    private lateinit var backButton: Button
    private lateinit var nextButton: Button
    private lateinit var skipButton: TextView

    private lateinit var dots: Array<TextView?>
    private lateinit var viewPagerAdapter: ViewPagerAdapter

    private val viewPagerListener = object : ViewPager.OnPageChangeListener {
        override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {}

        override fun onPageSelected(position: Int) {
            setDotIndicator(position)

            // Controle do botão Voltar
            backButton.visibility = if (position > 0) View.VISIBLE else View.INVISIBLE

            // Controle do último slide
            if (position == 3) {
                nextButton.text = "Finalizar"
            } else {
                nextButton.text = "Seguir"
            }
        }

        override fun onPageScrollStateChanged(state: Int) {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_navigation)

        // Ajustar tema
        adjustTheme()

        // SharedPreferences para verificar se já completou
        val sharedPreferences: SharedPreferences = getSharedPreferences("AppPrefs", MODE_PRIVATE)

        // Se já completou a navegação, vai direto para MainActivity
        if (sharedPreferences.getBoolean("NavigationCompleted", false)) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        // Inicializar componentes
        backButton = findViewById(R.id.backButton)
        nextButton = findViewById(R.id.nextButton)
        skipButton = findViewById(R.id.skipButton)
        slideViewPager = findViewById(R.id.slideViewPager)
        dotIndicator = findViewById(R.id.dotIndicator)

        // Botão Voltar
        backButton.setOnClickListener {
            if (getItem(0) > 0) {
                slideViewPager.currentItem = getItem(-1)
            }
        }

        // Botão Seguir/Finalizar
        nextButton.setOnClickListener {
            if (getItem(0) < 3) {
                slideViewPager.currentItem = getItem(1)
            } else {
                // Última página - finalizar navegação
                finalizarNavegacao()
            }
        }

        // Botão Pular
        skipButton.setOnClickListener {
            finalizarNavegacao()
        }

        // Configurar ViewPager
        viewPagerAdapter = ViewPagerAdapter(this)
        slideViewPager.adapter = viewPagerAdapter

        setDotIndicator(0)
        slideViewPager.addOnPageChangeListener(viewPagerListener)
    }

    private fun setDotIndicator(position: Int) {
        dots = arrayOfNulls(4)
        dotIndicator.removeAllViews()

        for (i in dots.indices) {
            dots[i] = TextView(this)
            dots[i]?.text = Html.fromHtml("&#8226;", Html.FROM_HTML_MODE_LEGACY)
            dots[i]?.textSize = 35f
            dots[i]?.setTextColor(
                ContextCompat.getColor(this, R.color.color_accent)
            )
            dotIndicator.addView(dots[i])
        }

        dots[position]?.setTextColor(
            ContextCompat.getColor(this, R.color.color_text)
        )
    }

    private fun getItem(i: Int): Int {
        return slideViewPager.currentItem + i
    }

    private fun finalizarNavegacao() {
        val sharedPreferences: SharedPreferences = getSharedPreferences("AppPrefs", MODE_PRIVATE)
        val editor = sharedPreferences.edit()

        // Salvar que a navegação foi completada
        editor.putBoolean("NavigationCompleted", true)
        editor.apply()

        // Ir para MainActivity
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun adjustTheme() {
        val isLightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_NO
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



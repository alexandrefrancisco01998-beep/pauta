package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.core.content.ContextCompat

class RedesActivity : BaseActivity() {

    // ============================================================================
    // PROPRIEDADES
    // ============================================================================

    // UI Components - Navigation
    private lateinit var backButton: ImageView
    private lateinit var titleText: TextView

    // UI Components - Cards/Items
    private lateinit var cardPerformance: LinearLayout
    private lateinit var cardAttendance: LinearLayout
    private lateinit var cardGrades: LinearLayout
    private lateinit var plano: LinearLayout

    // UI Components - Containers
    private lateinit var bgMatch: ScrollView
    private lateinit var toolbar: LinearLayout

    // ============================================================================
    // LIFECYCLE METHODS
    // ============================================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.redes)

        initializeViews()
        setupUI()
        setupClickListeners()
    }

    // ============================================================================
    // INITIALIZATION METHODS
    // ============================================================================

    private fun initializeViews() {
        try {
            // Navigation components
            backButton = findViewById(R.id.back_button)

            // Cards/Items
            cardPerformance = findViewById(R.id.card_performance)
            cardAttendance = findViewById(R.id.card_attendance)
            cardGrades = findViewById(R.id.card_grades)
            plano = findViewById(R.id.plano)

            // Container components
            bgMatch = findViewById(R.id.bg_match)
            toolbar = findViewById(R.id.toolbar)

        } catch (e: Exception) {
            android.util.Log.e(TAG, "Erro ao inicializar views: ${e.message}")
            showToast("Erro ao carregar interface")
        }
    }

    private fun setupUI() {
        setupStatusBar()
        setupInitialTheme()
        setupGridLayout()
    }

    private fun setupStatusBar() {
        window.statusBarColor = ContextCompat.getColor(this, R.color.color_transparent)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
    }

    private fun setupInitialTheme() {
        val isLightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_NO

        if (!isLightMode) {
            applyDarkTheme()
        }
    }

    private fun setupGridLayout() {
        // Aplicar efeitos visuais aos cards para um layout mais atrativo
        val cards = listOf(cardPerformance, cardAttendance, cardGrades,plano)

        cards.forEachIndexed { index, card ->
            // Adicionar elevação e sombra
            card.elevation = 8f

            // Adicionar animação de entrada escalonada
            card.alpha = 0f
            card.translationY = 100f

            card.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(300)
                .setStartDelay((index * 100).toLong())
                .start()

            // Adicionar efeito de hover
            card.setOnTouchListener { view, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(100).start()
                    }
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                        view.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                        view.performClick()
                    }
                }
                false
            }
        }
    }

    // ============================================================================
    // CLICK LISTENERS
    // ============================================================================

    private fun setupClickListeners() {
        setupNavigationListeners()
        setupItemListeners()
    }

    private fun setupNavigationListeners() {
        backButton.setOnClickListener {
            onBackPressed()
        }
    }

    private fun setupItemListeners() {
        // Aproveitamento Pedagógico
        cardPerformance.setOnClickListener {
            navigateToActivity(Nivel::class.java, "Aproveitamento")
        }

        // Nível de cumprimento
        cardAttendance.setOnClickListener {
            navigateToActivity(Cumprimento::class.java, "Nível")
        }

        // Resultados de avaliação
        cardGrades.setOnClickListener {
            navigateToActivity(Resultadosdeavaliacao::class.java, "Resultados")
        }


        plano.setOnClickListener {

            val url = "https://drive.google.com/file/d/19SgjytWxY5MiYbKHhm2XphIPAKybQsKR/view?usp=drivesdk"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)

        }
    }

    // ============================================================================
    // THEME METHODS
    // ============================================================================

    private fun applyDarkTheme() {
        val darkBackground = ContextCompat.getColor(this, R.color.color_surface)
        val darkSecondary = ContextCompat.getColor(this, R.color.color_background)

        try {
            toolbar.setBackgroundColor(darkSecondary)
            bgMatch.setBackgroundColor(darkBackground)
            applyDarkThemeToContainers()

        } catch (e: Exception) {
            android.util.Log.e(TAG, "Erro ao aplicar tema escuro: ${e.message}")
        }
    }

    private fun applyDarkThemeToContainers() {
        val items = listOf(cardPerformance, cardAttendance, cardGrades)
        val darkItemColor = ContextCompat.getColor(this, R.color.color_background)

        items.forEach { item ->
            try {
                item.setBackgroundColor(darkItemColor)
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Erro ao aplicar cor escura ao item: ${e.message}")
            }
        }
    }

    // ============================================================================
    // NAVIGATION METHODS
    // ============================================================================

    private fun navigateToActivity(activityClass: Class<*>, section: String = "") {
        try {
            val intent = Intent(this, activityClass).apply {
                putExtra(EXTRA_SECTION_NAME, section)
            }
            startActivity(intent)
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)

        } catch (e: Exception) {
            android.util.Log.e(TAG, "Erro ao navegar para $section: ${e.message}")
            showToast("Erro ao abrir $section")
        }
    }

    // ============================================================================
    // UTILITY METHODS
    // ============================================================================

    private fun showToast(message: String) {
        runOnUiThread {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    // ============================================================================
    // LIFECYCLE OVERRIDES
    // ============================================================================

    override fun onBackPressed() {
        super.onBackPressed()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    // ============================================================================
    // COMPANION OBJECT
    // ============================================================================

    companion object {
        private const val TAG = "RedesActivity"
        const val EXTRA_SECTION_NAME = "section_name"
    }
}
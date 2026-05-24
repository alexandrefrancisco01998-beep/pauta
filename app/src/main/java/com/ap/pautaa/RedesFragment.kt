package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseFragment

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment

class RedesFragment : BaseFragment() {

    // ============================================================================
    // PROPRIEDADES
    // ============================================================================

    // UI Components - Navigation
    private lateinit var backButton: ImageView

    // UI Components - Cards/Items
    private lateinit var cardPerformance: LinearLayout
    private lateinit var cardAttendance: LinearLayout
    private lateinit var cardGrades: LinearLayout
    private lateinit var plano: LinearLayout

    // UI Components - Containers
    private lateinit var bgMatch: ScrollView
    private lateinit var toolbar: LinearLayout

    // ============================================================================
    // COMPANION OBJECT
    // ============================================================================

    companion object {
        private const val TAG = "RedesFragment"
        const val EXTRA_SECTION_NAME = "section_name"

        fun newInstance(): RedesFragment = RedesFragment()
    }

    // ============================================================================
    // LIFECYCLE METHODS
    // ============================================================================

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_redes, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initializeViews(view)
        setupUI()
        setupClickListeners()
    }

    // ============================================================================
    // INITIALIZATION METHODS
    // ============================================================================

    private fun initializeViews(view: View) {
        try {
            // Navigation components
            backButton = view.findViewById(R.id.back_button)

            // Cards/Items
            cardPerformance = view.findViewById(R.id.card_performance)
            cardAttendance  = view.findViewById(R.id.card_attendance)
            cardGrades      = view.findViewById(R.id.card_grades)
            plano           = view.findViewById(R.id.plano)

            // Container components
            bgMatch = view.findViewById(R.id.bg_match)
            toolbar = view.findViewById(R.id.toolbar)

        } catch (e: Exception) {
            android.util.Log.e(TAG, "Erro ao inicializar views: ${e.message}")
            showToast("Erro ao carregar interface")
        }
    }

    private fun setupUI() {
        setupInitialTheme()
        setupGridLayout()
    }

    private fun setupInitialTheme() {
        val isLightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_NO
        if (!isLightMode) {
            applyDarkTheme()
        }
    }

    private fun setupGridLayout() {
        val cards = listOf(cardPerformance, cardAttendance, cardGrades, plano)

        cards.forEachIndexed { index, card ->
            card.elevation    = 8f
            card.alpha        = 0f
            card.translationY = 100f

            card.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(300)
                .setStartDelay((index * 100).toLong())
                .start()

            card.setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(100).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                        v.performClick()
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
            parentFragmentManager.popBackStack()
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

        // Plano — abre link externo
        plano.setOnClickListener {
            val url = "https://drive.google.com/file/d/19SgjytWxY5MiYbKHhm2XphIPAKybQsKR/view?usp=drivesdk"
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    // ============================================================================
    // THEME METHODS
    // ============================================================================

    private fun applyDarkTheme() {
        val ctx = context ?: return
        try {
            toolbar.setBackgroundColor(ContextCompat.getColor(ctx, R.color.color_background))
            bgMatch.setBackgroundColor(ContextCompat.getColor(ctx, R.color.color_surface))
            applyDarkThemeToContainers()
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Erro ao aplicar tema escuro: ${e.message}")
        }
    }

    private fun applyDarkThemeToContainers() {
        val ctx = context ?: return
        val darkItemColor = ContextCompat.getColor(ctx, R.color.color_background)
        listOf(cardPerformance, cardAttendance, cardGrades).forEach { item ->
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
            val intent = Intent(requireContext(), activityClass).apply {
                putExtra(EXTRA_SECTION_NAME, section)
            }
            startActivity(intent)
            requireActivity().overridePendingTransition(
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Erro ao navegar para $section: ${e.message}")
            showToast("Erro ao abrir $section")
        }
    }

    // ============================================================================
    // UTILITY METHODS
    // ============================================================================

    private fun showToast(message: String) {
        val ctx = context ?: return
        Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show()
    }
}



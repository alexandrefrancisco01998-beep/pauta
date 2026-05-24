package com.ap.pautaa.configuracoes

import com.ap.pautaa.configuracoes.BaseFragment
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.ap.pautaa.R
import java.util.Locale

class ConfiguracoesFragment : BaseFragment() {

    companion object {
        fun newInstance() = ConfiguracoesFragment()
    }

    // ── VIEWS ────────────────────────────────────────────────────────────────

    private lateinit var btnBack          : ImageButton
    private lateinit var btnLangPt        : TextView
    private lateinit var btnLangEn        : TextView
    private lateinit var btnLangFr        : TextView
    private lateinit var btnThemeSystem   : TextView
    private lateinit var btnThemeLight    : TextView
    private lateinit var btnThemeDark     : TextView
    private lateinit var itemPublicProfile: LinearLayout
    private lateinit var itemContactInfo  : LinearLayout
    private lateinit var itemPersonalData : LinearLayout
    private lateinit var itemSchoolWork   : LinearLayout
    private lateinit var itemAccount      : LinearLayout
    private lateinit var settingsScroll   : ScrollView
    private lateinit var subContainer     : FrameLayout

    // ── LIFECYCLE ────────────────────────────────────────────────────────────

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_configuracoes, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d("LANG", "Locale atual: ${Locale.getDefault().language}")
        Log.d("LANG", "Texto traduzido: ${getString(R.string.criar_escola)}")
        bindViews(view)
        setupBackButton()
        setupLanguageToggle()
        setupThemeToggle()
        setupMenuItems()
        observeBackStack()
    }

    // ── BIND ─────────────────────────────────────────────────────────────────

    private fun bindViews(view: View) {
        btnBack           = view.findViewById(R.id.btn_back)
        btnLangPt         = view.findViewById(R.id.btn_lang_pt)
        btnLangEn         = view.findViewById(R.id.btn_lang_en)
        btnLangFr         = view.findViewById(R.id.btn_lang_fr)
        btnThemeSystem    = view.findViewById(R.id.btn_theme_system)
        btnThemeLight     = view.findViewById(R.id.btn_theme_light)
        btnThemeDark      = view.findViewById(R.id.btn_theme_dark)
        itemPublicProfile = view.findViewById(R.id.item_public_profile)
        itemContactInfo   = view.findViewById(R.id.item_contact_information)
        itemPersonalData  = view.findViewById(R.id.item_personal_data)
        itemSchoolWork    = view.findViewById(R.id.item_school_work)
        itemAccount       = view.findViewById(R.id.item_account)
        settingsScroll    = view.findViewById(R.id.settings_scroll)
        subContainer      = view.findViewById(R.id.configuracoes_container)
    }

    // ── BACK ─────────────────────────────────────────────────────────────────

    private fun setupBackButton() {
        btnBack.setOnClickListener {
            if (childFragmentManager.backStackEntryCount > 0) {
                childFragmentManager.popBackStack()
            } else {
                parentFragmentManager.popBackStack()
            }
        }
    }

    // ── IDIOMA ───────────────────────────────────────────────────────────────

    private fun setupLanguageToggle() {
        renderLanguageButtons(AppSettings.getLanguage(requireContext()))

        btnLangPt.setOnClickListener { applyLanguage("pt") }
        btnLangEn.setOnClickListener { applyLanguage("en") }
        btnLangFr.setOnClickListener { applyLanguage("fr") }
    }

    private fun renderLanguageButtons(currentLang: String) {
        val buttons = mapOf(
            "pt" to btnLangPt,
            "en" to btnLangEn,
            "fr" to btnLangFr
        )
        buttons.forEach { (lang, btn) ->
            val selected = lang == currentLang
            btn.setBackgroundResource(
                if (selected) R.drawable.bg_toggle_selected
                else android.R.color.transparent
            )
            btn.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (selected) R.color.color_text else R.color.color_text_secondary
                )
            )
        }
    }

    private fun applyLanguage(lang: String) {
        if (lang == AppSettings.getLanguage(requireContext())) return
        AppSettings.saveLanguage(requireContext(), lang)
        // Sem recreate() — AppCompatDelegate reinicia a Activity automaticamente
    }

    // ── TEMA ─────────────────────────────────────────────────────────────────

    private fun setupThemeToggle() {
        val current = AppSettings.getThemeMode(requireContext())
        renderThemeButtons(current)

        btnThemeSystem.setOnClickListener { applyTheme("system") }
        btnThemeLight.setOnClickListener  { applyTheme("light")  }
        btnThemeDark.setOnClickListener   { applyTheme("dark")   }
    }

    private fun renderThemeButtons(current: String) {
        val buttons = mapOf(
            "system" to btnThemeSystem,
            "light"  to btnThemeLight,
            "dark"   to btnThemeDark
        )
        buttons.forEach { (mode, btn) ->
            val selected = mode == current
            btn.setBackgroundResource(
                if (selected) R.drawable.bg_toggle_selected
                else android.R.color.transparent
            )
            btn.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (selected) R.color.color_text else R.color.color_text_secondary
                )
            )
        }
    }

    private fun applyTheme(mode: String) {
        if (mode == AppSettings.getThemeMode(requireContext())) return
        AppSettings.saveThemeMode(requireContext(), mode)
        val nightMode = when (mode) {
            "dark"  -> AppCompatDelegate.MODE_NIGHT_YES
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            else    -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(nightMode)
        requireActivity().recreate()
    }

    // ── MENU ITEMS ───────────────────────────────────────────────────────────

    private fun setupMenuItems() {
        itemPublicProfile.setOnClickListener { openSubFragment(PerfilPublicoFragment.newInstance()) }
        itemContactInfo.setOnClickListener   { openSubFragment(InfoContactoFragment.newInstance()) }
        itemPersonalData.setOnClickListener  { openSubFragment(DadosPessoaisFragment.newInstance()) }
        itemSchoolWork.setOnClickListener    { openSubFragment(EscolaTrabalhoFragment.newInstance()) }
        itemAccount.setOnClickListener       { openSubFragment(ContaFragment.newInstance()) }
    }

    private fun openSubFragment(fragment: Fragment) {
        settingsScroll.visibility = View.GONE
        subContainer.visibility   = View.VISIBLE
        childFragmentManager.beginTransaction()
            .setCustomAnimations(
                android.R.anim.slide_in_left,
                android.R.anim.fade_out,
                android.R.anim.fade_in,
                android.R.anim.slide_out_right
            )
            .replace(R.id.configuracoes_container, fragment)
            .addToBackStack(null)
            .commit()
    }

    private fun observeBackStack() {
        childFragmentManager.addOnBackStackChangedListener {
            if (childFragmentManager.backStackEntryCount == 0) {
                subContainer.visibility   = View.GONE
                settingsScroll.visibility = View.VISIBLE
            }
        }
    }
}
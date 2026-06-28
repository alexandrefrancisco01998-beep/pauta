package com.ap.pautaa.bottomnavapp.fragments.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.fragment.app.FragmentActivity
import com.ap.pautaa.R
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.card.MaterialCardView
import uk.co.samuelwall.materialtaptargetprompt.MaterialTapTargetPrompt
import java.util.Calendar

/**
 * Helpers de UI que não cabem nas outras classes:
 *  - saudação / nome da escola
 *  - banner de dicas
 *  - tutorial FAB
 *  - popup menu do avatar
 *  - bottom sheet de contacto
 */
object HomeUiHelper {

    private const val TAG = "HomeUiHelper"

    // -----------------------------------------------------------------------------------------
    // Escola / Saudação
    // -----------------------------------------------------------------------------------------

    fun abreviarNomeEscola(nomeCompleto: String): String {
        val palavras   = nomeCompleto.trim().split(" ").filter { it.isNotEmpty() }
        if (palavras.size < 3) return nomeCompleto
        val conectores = setOf("de", "da", "do", "dos", "das")
        var indiceFinal = palavras.size - 1
        for (i in palavras.indices.reversed()) {
            if (conectores.contains(palavras[i].lowercase())) { indiceFinal = i + 1; break }
        }
        val abreviacao = palavras
            .subList(0, minOf(indiceFinal, palavras.size - 1))
            .filter { !conectores.contains(it.lowercase()) }
            .joinToString(".") { it.first().uppercase() }
        val nomeFinal = palavras.subList(indiceFinal, palavras.size).joinToString(" ")
        return "$abreviacao-$nomeFinal"
    }

    fun obterSaudacao(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 0..11  -> "Bom dia"
        in 12..17 -> "Boa tarde"
        else      -> "Boa noite"
    }

    // -----------------------------------------------------------------------------------------
    // Banner
    // -----------------------------------------------------------------------------------------

    private const val PREFS_NAME     = "digas1_prefs"
    private const val KEY_BANNER_VISTO = "banner_visto"

    fun configurarBanner(view: View, context: Context) {
        val prefs     = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val banner    = view.findViewById<MaterialCardView>(R.id.bannerDicas)
        val btnFechar = view.findViewById<ImageView>(R.id.btnFecharBanner)
        if (prefs.getBoolean(KEY_BANNER_VISTO, false)) { banner.visibility = View.GONE; return }
        banner.visibility = View.VISIBLE
        btnFechar.setOnClickListener {
            banner.animate().alpha(0f).translationY(-20f).setDuration(220).withEndAction {
                banner.visibility = View.GONE
                prefs.edit().putBoolean(KEY_BANNER_VISTO, true).apply()
            }.start()
        }
    }

    // -----------------------------------------------------------------------------------------
    // Tutorial FAB
    // -----------------------------------------------------------------------------------------

    private const val PREF_NAME          = "main_activity_prefs"
    private const val KEY_TUTORIAL_SHOWN = "tutorial_shown"

    fun shouldShowTutorial(context: Context, turmaListEmpty: Boolean): Boolean =
        !context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_TUTORIAL_SHOWN, false) && turmaListEmpty

    fun showFabTutorial(activity: FragmentActivity, target: View, context: Context) {
        try {
            MaterialTapTargetPrompt.Builder(activity)
                .setTarget(target)
                .setPrimaryText(context.getString(R.string.turma))
                .setSecondaryText(context.getString(R.string.turmad))
                .setBackButtonDismissEnabled(true)
                .setPromptStateChangeListener { _, state ->
                    if (state == MaterialTapTargetPrompt.STATE_FOCAL_PRESSED ||
                        state == MaterialTapTargetPrompt.STATE_NON_FOCAL_PRESSED) {
                        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                            .edit().putBoolean(KEY_TUTORIAL_SHOWN, true).apply()
                    }
                }.show()
        } catch (e: Exception) {
            Log.e(TAG, "Erro tutorial", e)
        }
    }

    // -----------------------------------------------------------------------------------------
    // Popup Menu Avatar
    // -----------------------------------------------------------------------------------------

    /**
     * @param onFirebase      → verificar backup Firebase (requer PRO)
     * @param onSalas         → mostrar menu de salas
     * @param onFeed          → abrir Feed
     * @param onPlano         → abrir link de plano
     * @param onContato       → mostrar contacto
     */
    fun showAvatarPopupMenu(
        context: Context,
        anchor: View,
        onFirebase: () -> Unit,
        onSalas:    () -> Unit,
        onFeed:     () -> Unit,
        onPlano:    () -> Unit,
        onContato:  () -> Unit
    ) {
        val popupMenu = PopupMenu(context, anchor)
        popupMenu.menuInflater.inflate(R.menu.menu_avatar, popupMenu.menu)
        try {
            val field = PopupMenu::class.java.getDeclaredField("mPopup")
            field.isAccessible = true
            field.get(popupMenu).javaClass
                .getDeclaredMethod("setForceShowIcon", Boolean::class.java)
                .invoke(field.get(popupMenu), true)
        } catch (e: Exception) {
            Log.e(TAG, "Erro icones menu", e)
        }
        popupMenu.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.firebase        -> { onFirebase(); true }
                R.id.menu_mudar_foto -> { onFeed();     true }
                R.id.Plano           -> { onPlano();    true }
                R.id.cliente         -> { onContato();  true }
                else                 -> false
            }
        }
        popupMenu.show()
    }

    // -----------------------------------------------------------------------------------------
    // Contact Bottom Sheet
    // -----------------------------------------------------------------------------------------

    fun showContactBottomSheet(context: Context) {
        val dialog = BottomSheetDialog(context, R.style.ModernBottomSheet)
        val view   = android.view.LayoutInflater.from(context).inflate(R.layout.bottom_sheet_contacts, null)
        dialog.setContentView(view)
        view.findViewById<LinearLayout>(R.id.itemPhone).setOnClickListener {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:258849431020")))
            dialog.dismiss()
        }
        view.findViewById<LinearLayout>(R.id.itemWhatsApp).setOnClickListener {
            val url = "https://wa.me/258849431020?text=${Uri.encode("Ola! Gostaria de mais informacoes.")}"
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            dialog.dismiss()
        }
        dialog.show()
    }
}
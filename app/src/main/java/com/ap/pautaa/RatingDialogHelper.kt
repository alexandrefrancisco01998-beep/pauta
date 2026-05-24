package com.ap.pautaa


import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.view.LayoutInflater
import android.view.Window
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.airbnb.lottie.LottieAnimationView
import com.google.android.material.button.MaterialButton

/**
 * Helper class to show rating dialog at specific student count milestones
 */
class RatingDialogHelper(private val context: Context) {

    companion object {
        private const val PREF_NAME = "rating_preferences"
        private const val KEY_RATING_SHOWN = "rating_shown_for_count_"
        private const val KEY_NEVER_SHOW = "never_show_rating"
        private const val PACKAGE_NAME = "com.ap.pautaa" // Substitua pelo package name correto

        // Milestones where we show the rating dialog
        private val MILESTONES = listOf(5, 10, 30)
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    /**
     * Check if we should show the rating dialog based on student count
     * @param currentCount Current number of students
     */
    fun checkAndShowRatingDialog(currentCount: Int) {
        // Don't show if user selected "Never"
        if (prefs.getBoolean(KEY_NEVER_SHOW, false)) {
            return
        }

        // Check if current count matches any milestone
        val milestone = MILESTONES.find { it == currentCount } ?: return

        // Check if we've already shown dialog for this milestone
        val alreadyShown = prefs.getBoolean("$KEY_RATING_SHOWN$milestone", false)
        if (alreadyShown) {
            return
        }

        // Show the dialog
        showRatingDialog(milestone)
    }

    /**
     * Show a modern rating dialog
     */
    private fun showRatingDialog(milestone: Int) {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)

        // Inflate custom layout
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_rating, null)
        dialog.setContentView(view)

        // Configure dialog window
        dialog.window?.setBackgroundDrawableResource(R.color.color_transparent)

        // Get views
        val lottieAnimation = view.findViewById<LottieAnimationView>(R.id.lottie_celebration)
        val txtTitle = view.findViewById<TextView>(R.id.txt_rating_title)
        val txtMessage = view.findViewById<TextView>(R.id.txt_rating_message)
        val btnRate = view.findViewById<MaterialButton>(R.id.btn_rate)
        val btnLater = view.findViewById<MaterialButton>(R.id.btn_later)
        val btnNever = view.findViewById<Button>(R.id.btn_never)

        // Set content based on milestone
        txtTitle.text = "Parabéns!"
        txtMessage.text = "Está gostando do app? " +
                "Sua avaliação na Play Store nos ajuda muito a melhorar!"

        // Play celebration animation
        lottieAnimation.playAnimation()

        // Rate button - opens Play Store
        btnRate.setOnClickListener {
            markMilestoneAsShown(milestone)
            openPlayStore()
            dialog.dismiss()
        }

        // Later button - just close dialog
        btnLater.setOnClickListener {
            markMilestoneAsShown(milestone)
            dialog.dismiss()
        }

        // Never button - don't show again
        btnNever.setOnClickListener {
            markNeverShow()
            dialog.dismiss()
        }

        dialog.show()
    }

    /**
     * Open Play Store to rate the app
     */
    private fun openPlayStore() {
        try {
            // Try to open Play Store app
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("market://details?id=$PACKAGE_NAME")
                setPackage("com.android.vending")
            }
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // If Play Store app not found, open in browser
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("https://play.google.com/store/apps/details?id=$PACKAGE_NAME")
            }
            context.startActivity(intent)
        }
    }

    /**
     * Mark that dialog was shown for this milestone
     */
    private fun markMilestoneAsShown(milestone: Int) {
        prefs.edit().putBoolean("$KEY_RATING_SHOWN$milestone", true).apply()
    }

    /**
     * Mark to never show rating dialog again
     */
    private fun markNeverShow() {
        prefs.edit().putBoolean(KEY_NEVER_SHOW, true).apply()
    }

    /**
     * Reset all rating preferences (useful for testing)
     */
    fun resetRatingPreferences() {
        prefs.edit().clear().apply()
    }

    fun showRatingDialogForTesting() {
        showRatingDialog(0) // 0 ou qualquer número, só para mostrar o dialog
    }

}

package com.ap.pautaa

import android.app.Activity
import android.content.Context
import uk.co.samuelwall.materialtaptargetprompt.MaterialTapTargetPrompt

object TooltipHelper {

    private const val PREFS_NAME = "tooltips_prefsg"

    fun mostrarSeNecessario(
        activity: Activity,
        targetViewId: Int,
        prefKey: String,
        primaryText: String,
        secondaryText: String
    ) {

        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        if (prefs.getBoolean(prefKey, false)) {
            return
        }

        MaterialTapTargetPrompt.Builder(activity)
            .setTarget(targetViewId)
            .setPrimaryText(primaryText)
            .setSecondaryText(secondaryText)
            .setPromptStateChangeListener { _, state ->
                if (state == MaterialTapTargetPrompt.STATE_FOCAL_PRESSED ||
                    state == MaterialTapTargetPrompt.STATE_NON_FOCAL_PRESSED ||
                    state == MaterialTapTargetPrompt.STATE_DISMISSED
                ) {
                    prefs.edit().putBoolean(prefKey, true).apply()
                }
            }
            .show()
    }

    fun resetar(
        context: Context,
        prefKey: String
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(prefKey)
            .apply()
    }
}
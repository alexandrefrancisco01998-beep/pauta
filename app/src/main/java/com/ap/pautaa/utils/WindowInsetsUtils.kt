package com.ap.pautaa.utils

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

fun View.applySystemBarsPadding() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->

        val systemBars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars()
        )

        view.setPadding(
            view.paddingLeft,
            systemBars.top,
            view.paddingRight,
            systemBars.bottom
        )

        insets
    }

    ViewCompat.requestApplyInsets(this)
}
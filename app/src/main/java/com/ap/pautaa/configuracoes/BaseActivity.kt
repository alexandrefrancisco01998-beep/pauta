package com.ap.pautaa.configuracoes

import androidx.appcompat.app.AppCompatActivity
import com.ap.pautaa.extensions.logScreenView

abstract class BaseActivity : AppCompatActivity() {

    open val screenName: String get() = this::class.java.simpleName

    override fun onResume() {
        super.onResume()
        logScreenView(screenName)
    }

    // AppCompatDelegate.setApplicationLocales() trata de tudo automaticamente.
    // attachBaseContext e onConfigurationChanged já não são necessários para locale.
}

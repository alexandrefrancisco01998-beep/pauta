package com.ap.pautaa.configuracoes

import androidx.fragment.app.Fragment
import com.ap.pautaa.extensions.logScreenView

abstract class BaseFragment : Fragment() {

    open val screenName: String get() = this::class.java.simpleName

    override fun onResume() {
        super.onResume()
        logScreenView(screenName)
    }
}

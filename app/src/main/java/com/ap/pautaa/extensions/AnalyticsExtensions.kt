package com.ap.pautaa.extensions

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.firebase.analytics.FirebaseAnalytics

fun AppCompatActivity.logScreenView(screenName: String) {
    val bundle = Bundle()
    bundle.putString(FirebaseAnalytics.Param.SCREEN_NAME, screenName)
    bundle.putString(FirebaseAnalytics.Param.SCREEN_CLASS, screenName)
    FirebaseAnalytics.getInstance(this)
        .logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, bundle)
}

fun Fragment.logScreenView(screenName: String) {
    val bundle = Bundle()
    bundle.putString(FirebaseAnalytics.Param.SCREEN_NAME, screenName)
    bundle.putString(FirebaseAnalytics.Param.SCREEN_CLASS, screenName)
    FirebaseAnalytics.getInstance(requireContext())
        .logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, bundle)
}

package com.ap.pautaa.bottomnavapp

import com.ap.pautaa.configuracoes.BaseActivity
import android.os.Bundle
import androidx.fragment.app.Fragment
import com.ap.pautaa.R
import com.ap.pautaa.bottomnavapp.fragments.HomeFragment

import com.ap.pautaa.bottomnavapp.fragments.PerfilFragment
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mainww)

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)

        if (savedInstanceState == null) {
            loadFragment(HomeFragment())
        }

        bottomNav.setOnItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_home          -> HomeFragment()
                R.id.nav_profile       -> PerfilFragment()
                else                   -> return@setOnItemSelectedListener false
            }
            loadFragment(fragment)
            true
        }
    }

    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }
}

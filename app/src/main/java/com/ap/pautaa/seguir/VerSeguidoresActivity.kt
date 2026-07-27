package com.ap.pautaa.seguir

import com.ap.pautaa.configuracoes.BaseActivity
import android.os.Build
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.WindowInsetsControllerCompat
import androidx.viewpager2.widget.ViewPager2
import com.ap.pautaa.R
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator

class VerSeguidoresActivity : BaseActivity() {

    private lateinit var tabLayout: TabLayout
    private lateinit var viewPager: ViewPager2
    private lateinit var txtTitle: TextView
    private lateinit var btnBack: ImageView

    private var userId: String? = null
    private var userName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_ver_seguidores)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightMode()

        userId = intent.getStringExtra("USER_ID")
        userName = intent.getStringExtra("USER_NAME")
        val initialTab = intent.getIntExtra("INITIAL_TAB", 0)

        if (userId == null) {
            finish()
            return
        }

        initViews()
        setupViewPager()
        setupTabLayout()

        // Seleciona tab inicial
        viewPager.setCurrentItem(initialTab, false)
    }

    private fun initViews() {
        tabLayout = findViewById(R.id.tab_layout)
        viewPager = findViewById(R.id.view_pager)
        txtTitle = findViewById(R.id.txt_title)
        btnBack = findViewById(R.id.btn_back)

        txtTitle.text = userName?.let { "Colegas de $it" } ?: "Colegas"
        btnBack.setOnClickListener { finish() }
    }

    private fun setupViewPager() {
        val adapter = SeguidoresViewPagerAdapter(this)
        viewPager.adapter = adapter
    }

    private fun setupTabLayout() {
        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            tab.text = when (position) {
                0 -> "Seguidores"
                1 -> "Seguindo"
                else -> ""
            }
        }.attach()
    }

    private fun isLightMode(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uiMode = resources.configuration.uiMode
            (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) !=
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
        } else {
            true
        }
    }
}

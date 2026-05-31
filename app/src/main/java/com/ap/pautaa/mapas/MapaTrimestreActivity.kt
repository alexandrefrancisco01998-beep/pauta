package com.ap.pautaa.mapas

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.ap.pautaa.databinding.ActivityMapaTrimestreBinding
import com.google.android.material.tabs.TabLayoutMediator

class MapaTrimestreActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMapaTrimestreBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMapaTrimestreBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val turmaId   = intent.getLongExtra("TURMA_ID", -1L)   // Long directo
        val turmaNome = intent.getStringExtra("TURMA_NOME") ?: ""

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.tvNomeTurmaHeader.text = turmaNome

        binding.viewPager.adapter = TrimestreAdapter(this, turmaId, turmaNome)

        TabLayoutMediator(binding.tabLayout, binding.viewPager) { tab, position ->
            tab.text = when (position) {
                0    -> "1º Trimestre"
                1    -> "2º Trimestre"
                else -> "3º Trimestre"
            }
        }.attach()
    }

    private inner class TrimestreAdapter(
        activity: AppCompatActivity,
        private val turmaId: Long,
        private val turmaNome: String
    ) : FragmentStateAdapter(activity) {

        override fun getItemCount() = 3

        override fun createFragment(position: Int): Fragment {
            return MapaTrimestreFragment.newInstance(
                turmaId   = turmaId,
                turmaNome = turmaNome,
                trimestre = position + 1
            )
        }
    }
}


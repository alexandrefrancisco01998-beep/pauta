package com.ap.pautaa.seguir


import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter

class SeguidoresViewPagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = 2

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> SeguidoresFragment.newInstance()
            1 -> SeguindoFragment.newInstance()
            else -> SeguidoresFragment.newInstance()
        }
    }
}

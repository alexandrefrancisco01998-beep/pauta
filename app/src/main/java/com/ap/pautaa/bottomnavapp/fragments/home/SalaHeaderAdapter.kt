package com.ap.pautaa.bottomnavapp.fragments.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R

class SalaHeaderAdapter(private val titulo: String) :
    RecyclerView.Adapter<SalaHeaderAdapter.VH>() {

    private var visivel = false

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val txt: TextView = view.findViewById(R.id.txtSectionTitle)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(
            LayoutInflater.from(parent.context)
            .inflate(R.layout.item_sala_header, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.txt.text = titulo
    }

    override fun getItemCount() = if (visivel) 1 else 0

    fun setVisivel(show: Boolean) {
        if (visivel == show) return
        visivel = show
        if (show) notifyItemInserted(0) else notifyItemRemoved(0)
    }
}
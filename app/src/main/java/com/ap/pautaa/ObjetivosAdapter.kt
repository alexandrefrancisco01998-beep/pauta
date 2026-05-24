package com.ap.pautaa

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView

class ObjetivosAdapter(private val objetivos: List<Objetivo>) :
    RecyclerView.Adapter<ObjetivosAdapter.ObjetivoViewHolder>() {

    class ObjetivoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cardView: CardView = itemView.findViewById(R.id.cardObjective)
        val tvTipo: TextView = itemView.findViewById(R.id.tvTipo)
        val tvNivelBloom: TextView = itemView.findViewById(R.id.tvNivelBloom)
        val tvTexto: TextView = itemView.findViewById(R.id.tvTexto)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ObjetivoViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_objetivo, parent, false)
        return ObjetivoViewHolder(view)
    }

    override fun onBindViewHolder(holder: ObjetivoViewHolder, position: Int) {
        val objetivo = objetivos[position]

        holder.tvTipo.text = if (objetivo.isGeral) "${objetivo.tipo}" else " ${objetivo.tipo}"
        holder.tvTexto.text = objetivo.texto

        // Mostrar nível Bloom se disponível
        if (objetivo.nivelBloom != null) {
            holder.tvNivelBloom.visibility = View.VISIBLE
            holder.tvNivelBloom.text = objetivo.nivelBloom
        } else {
            holder.tvNivelBloom.visibility = View.GONE
        }

        // Definir cor do card baseado no tipo
        val context = holder.itemView.context
        if (objetivo.isGeral) {
            holder.cardView.setCardBackgroundColor(
                context.resources.getColor(R.color.color_accent, null)
            )
        } else {
            holder.cardView.setCardBackgroundColor(
                context.resources.getColor(R.color.color_error, null)
            )
        }
    }

    override fun getItemCount(): Int = objetivos.size
}
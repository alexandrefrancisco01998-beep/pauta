package com.ap.pautaa

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.*

/**
 * MapaRedesAdapter
 *
 * Adapter do RecyclerView no RedesFragment.
 * Mostra todos os mapas guardados (Cumprimento + Nivel + Resultados)
 * misturados numa unica lista, ordenados por data descendente.
 *
 * Cada item exibe: tipo, ano letivo, trimestre, data/hora
 * e tem dois botoes: Reimprimir e Eliminar.
 */
class MapaRedesAdapter(
    private val lista: MutableList<MapaRedesItem>,
    private val onReimprimir: (MapaRedesItem) -> Unit,
    private val onEliminar:   (MapaRedesItem, Int) -> Unit
) : RecyclerView.Adapter<MapaRedesAdapter.VH>() {

    private val sdf = SimpleDateFormat("dd/MM/yyyy  HH:mm", Locale.getDefault())

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val viewTipo:       View        = view.findViewById(R.id.viewTipo)
        val tvTipoMapa:     TextView    = view.findViewById(R.id.tvTipoMapa)
        val tvAnoTrimestre: TextView    = view.findViewById(R.id.tvAnoTrimestre)
        val tvDataHora:     TextView    = view.findViewById(R.id.tvDataHora)
        val btnReimprimir:  ImageButton = view.findViewById(R.id.btnReimprimir)
        val btnEliminar:    ImageButton = view.findViewById(R.id.btnEliminar)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_mapa_redes, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = lista[position]

        holder.tvTipoMapa.text     = item.tipoLabel
        holder.tvAnoTrimestre.text = "${item.anoLetivo}  —  ${item.trimestre}"
        holder.tvDataHora.text     = sdf.format(Date(item.timestamp))

        // Cor da barra lateral por tipo
        val cor = corPorTipo(holder.itemView.context, item.tipo)
        holder.viewTipo.setBackgroundColor(cor)
        holder.tvTipoMapa.setTextColor(cor)

        holder.btnReimprimir.setOnClickListener { onReimprimir(item) }
        holder.btnEliminar.setOnClickListener   { onEliminar(item, holder.adapterPosition) }
    }

    override fun getItemCount(): Int = lista.size

    fun removerEm(position: Int) {
        if (position in lista.indices) {
            lista.removeAt(position)
            notifyItemRemoved(position)
        }
    }

    private fun corPorTipo(context: Context, tipo: String): Int {
        return when (tipo) {
            MapaRedesItem.TIPO_CUMPRIMENTO -> context.getColor(R.color.color_accent)
            MapaRedesItem.TIPO_NIVEL       -> 0xFF1565C0.toInt()  // azul
            MapaRedesItem.TIPO_RESULTADOS  -> 0xFFE65100.toInt()  // laranja
            else                           -> context.getColor(R.color.color_accent)
        }
    }
}

//  Data class 

data class MapaRedesItem(
    val id:        Long,
    val timestamp: Long,
    val anoLetivo: String,
    val trimestre: String,
    val tipo:      String,
    val tipoLabel: String
) {
    companion object {
        const val TIPO_CUMPRIMENTO = "CUMPRIMENTO"
        const val TIPO_NIVEL       = "NIVEL"
        const val TIPO_RESULTADOS  = "RESULTADOS"
    }
}

package com.ap.pautaa.repositorio


import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R

class HeaderCarrosselAdapter(
    private val ativosAdapter: ProfessoresAtivosAdapter
) : RecyclerView.Adapter<HeaderCarrosselAdapter.VH>() {

    inner class VH(val root: View) : RecyclerView.ViewHolder(root) {
        val recyclerAtivos: RecyclerView = root.findViewById(R.id.recycler_professores_ativos)
        val shimmerAtivos: LinearLayout  = root.findViewById(R.id.shimmer_ativos)
    }

    private var currentVH: VH? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.section_professores_ativos, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        currentVH = holder

        holder.recyclerAtivos.apply {
            if (layoutManager == null) {
                layoutManager = LinearLayoutManager(
                    context,
                    LinearLayoutManager.HORIZONTAL,
                    false
                )
            }
            if (adapter == null) {
                adapter = ativosAdapter
            }
            isNestedScrollingEnabled = false
        }
    }

    override fun onViewRecycled(holder: VH) {
        super.onViewRecycled(holder)
        if (currentVH == holder) currentVH = null
    }

    override fun getItemCount() = 1

    //  Controlo do shimmer / visibilidade expostos para a Activity 

    fun mostrarShimmer() {
        currentVH?.let {
            it.shimmerAtivos.visibility  = View.VISIBLE
            it.recyclerAtivos.visibility = View.GONE
        }
    }

    fun esconderShimmer(listaVazia: Boolean) {
        currentVH?.let {
            it.shimmerAtivos.visibility  = View.GONE
            it.recyclerAtivos.visibility = if (listaVazia) View.GONE else View.VISIBLE
        }
    }
}
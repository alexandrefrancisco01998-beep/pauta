package com.ap.pautaa.repositorio


import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.squareup.picasso.Picasso

class MaterialAdapter(
    private val materiais: List<Publicacao>,
    private val onMaterialClick: (Publicacao) -> Unit
) : RecyclerView.Adapter<MaterialAdapter.MaterialViewHolder>() {

    inner class MaterialViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imgMaterial: ImageView = view.findViewById(R.id.recursoDigitalImage)
        val txtTitulo: TextView = view.findViewById(R.id.recursoDigitalTitulo)
        val txtTipo: TextView = view.findViewById(R.id.recursoDigitalTipo)

        fun bind(publicacao: Publicacao) {
            txtTitulo.text = publicacao.titulo

            // Formatar tipo e tempo
            val tipo = when {
                publicacao.documentUrl != null -> "Documento"
                publicacao.imageUrl != null -> "Imagem"
                else -> "Material"
            }
            txtTipo.text = if (publicacao.materia.isNotEmpty()) {
                "$tipo • ${publicacao.materia}"
            } else {
                tipo
            }

            // Carregar imagem
            if (publicacao.imageUrl != null && publicacao.imageUrl.isNotEmpty()) {
                Picasso.get()
                    .load(publicacao.imageUrl)
                    .placeholder(R.drawable.material_math_book)
                    .error(R.drawable.material_math_book)
                    .into(imgMaterial)
            } else {
                imgMaterial.setImageResource(R.drawable.material_math_book)
            }

            itemView.setOnClickListener {
                onMaterialClick(publicacao)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MaterialViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_recurso_digital, parent, false)
        return MaterialViewHolder(view)
    }

    override fun onBindViewHolder(holder: MaterialViewHolder, position: Int) {
        holder.bind(materiais[position])
    }

    override fun getItemCount() = materiais.size
}

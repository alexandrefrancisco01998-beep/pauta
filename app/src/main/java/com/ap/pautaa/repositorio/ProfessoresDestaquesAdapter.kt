package com.ap.pautaa.repositorio

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.google.android.material.imageview.ShapeableImageView
import com.squareup.picasso.Picasso

class ProfessoresDestaquesAdapter(
    private val onProfessorClick: (Professor) -> Unit
) : ListAdapter<Professor, ProfessoresDestaquesAdapter.VH>(DiffCallback()) {

    companion object {
        private const val COLOR_PRO = "#A855F7"
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val foto: ShapeableImageView = view.findViewById(R.id.img_destaque_foto)
        val nome: TextView           = view.findViewById(R.id.txt_destaque_nome)

        fun bind(professor: Professor) {
            nome.text = professor.name.trim().split(" ").first()

            if (professor.photoUrl.isNotEmpty() && professor.photoUrl.startsWith("http")) {
                Picasso.get()
                    .load(professor.photoUrl)
                    .resize(80, 80)
                    .centerCrop()
                    .placeholder(R.drawable.ic_person)
                    .error(R.drawable.ic_person)
                    .into(foto)
            } else {
                foto.setImageResource(R.drawable.ic_person)
            }

            // Todos os itens aqui são PRO confirmados — borda roxa
            foto.strokeColor = ColorStateList.valueOf(Color.parseColor(COLOR_PRO))

            itemView.setOnClickListener { onProfessorClick(professor) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_destaque_professor, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        try { holder.bind(getItem(position)) } catch (e: Exception) {}
    }

    class DiffCallback : DiffUtil.ItemCallback<Professor>() {
        override fun areItemsTheSame(a: Professor, b: Professor) = a.id == b.id
        override fun areContentsTheSame(a: Professor, b: Professor) =
            a.id == b.id && a.name == b.name && a.photoUrl == b.photoUrl
    }
}

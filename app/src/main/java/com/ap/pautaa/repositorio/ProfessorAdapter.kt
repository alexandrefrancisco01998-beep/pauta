package com.ap.pautaa.repositorio

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.squareup.picasso.Picasso
import com.google.android.material.imageview.ShapeableImageView

class ProfessorAdapter(
    private val professores: MutableList<Professor>,
    private val onProfessorClick: (Professor) -> Unit
) : RecyclerView.Adapter<ProfessorAdapter.ProfessorViewHolder>() {

    inner class ProfessorViewHolder(view: View) : RecyclerView.ViewHolder(view) {

        val frameProfessor: FrameLayout = view.findViewById(R.id.img_professor)
        val imgProfessor: ShapeableImageView = view.findViewById(R.id.img_professo)
        val txtName: TextView = view.findViewById(R.id.txt_professor_name)
        val txtSpecialty: TextView = view.findViewById(R.id.txt_professor_specialty)

        fun bind(professor: Professor) {
            txtName.text = if (professor.name.startsWith("@")) {
                professor.name
            } else {
                "@${professor.name}"
            }

            txtSpecialty.text = professor.specialty.ifEmpty { "Professor" }

            if (professor.photoUrl.isNotEmpty()) {
                Picasso.get()
                    .load(professor.photoUrl)
                    .placeholder(R.drawable.ic_person)
                    .error(R.drawable.ic_person)
                    .into(imgProfessor)
            } else {
                imgProfessor.setImageResource(R.drawable.ic_person)
            }

            // Border PRO no FrameLayout
            if (ProStatusChecker.isLoaded) {
                frameProfessor.setBackgroundResource(
                    if (ProStatusChecker.isPro(professor.id)) R.drawable.border_gradient
                    else R.drawable.profile_border
                )
            } else {
                ProStatusChecker.isPro(professor.id) { isPro ->
                    itemView.post {
                        frameProfessor.setBackgroundResource(
                            if (isPro) R.drawable.border_gradient
                            else R.drawable.profile_border
                        )
                    }
                }
            }

            itemView.setOnClickListener { onProfessorClick(professor) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProfessorViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_professor, parent, false)
        return ProfessorViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProfessorViewHolder, position: Int) {
        holder.bind(professores[position])
    }

    override fun getItemCount() = professores.size

    private fun reorderList() {
        professores.sortWith(
            compareByDescending<Professor> { it.followersCount }
                .thenBy { it.name.lowercase() }
        )
        notifyDataSetChanged()
    }

    fun updateData(newList: List<Professor>) {
        professores.clear()
        professores.addAll(newList)
        reorderList()
    }

    fun updateItem(professor: Professor) {
        val index = professores.indexOfFirst { it.id == professor.id }
        if (index != -1) {
            professores[index] = professor
            reorderList()
        }
    }
}
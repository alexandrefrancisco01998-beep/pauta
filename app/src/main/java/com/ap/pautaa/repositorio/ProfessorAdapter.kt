package com.ap.pautaa.repositorio

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.imageview.ShapeableImageView
import com.squareup.picasso.Picasso

class ProfessorAdapter(
    private val professores: MutableList<Professor>,
    private val onProfessorClick: (Professor) -> Unit
) : RecyclerView.Adapter<ProfessorAdapter.ProfessorViewHolder>() {

    private val borderColorCache = mutableMapOf<String, Int>()
    private val CACHE_DURATION = 15 * 60 * 1000L

    inner class ProfessorViewHolder(view: View) : RecyclerView.ViewHolder(view) {

        val imgProfessor: ShapeableImageView = view.findViewById(R.id.img_professor)
        val txtName: TextView = view.findViewById(R.id.txt_professor_name)
        val txtSpecialty: TextView = view.findViewById(R.id.txt_professor_specialty)

        private val prefs = itemView.context
            .getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)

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

            applyBorderWithCache(professor.id, professor.email)

            itemView.setOnClickListener { onProfessorClick(professor) }
        }

        private fun applyBorderWithCache(userId: String, email: String) {

            // 1. Cache em memória
            val cachedColor = borderColorCache[userId]
            if (cachedColor != null) {
                setBorderColor(cachedColor)
                return
            }

            // 2. SharedPreferences
            val savedColor = prefs.getInt("${userId}_color", -1)
            val savedTimestamp = prefs.getLong("${userId}_timestamp", 0)

            if (savedColor != -1 && !isCacheExpired(savedTimestamp)) {
                borderColorCache[userId] = savedColor
                setBorderColor(savedColor)
                return
            }

            // 3. Rede — usa ProStatusChecker
            ProStatusChecker.isPro(email) { isPro ->
                val color = if (isPro) {
                    Color.parseColor("#A855F7") // Roxo PRO
                } else {
                    Color.parseColor("#808080") // Cinza normal
                }

                borderColorCache[userId] = color

                prefs.edit()
                    .putInt("${userId}_color", color)
                    .putLong("${userId}_timestamp", System.currentTimeMillis())
                    .apply()

                setBorderColor(color)
            }
        }

        private fun setBorderColor(color: Int) {
            imgProfessor.strokeColor = ColorStateList.valueOf(color)
        }

        private fun isCacheExpired(timestamp: Long): Boolean {
            return System.currentTimeMillis() - timestamp > CACHE_DURATION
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

    fun clearCache(context: Context) {
        borderColorCache.clear()
        context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)
            .edit().clear().apply()
    }
}
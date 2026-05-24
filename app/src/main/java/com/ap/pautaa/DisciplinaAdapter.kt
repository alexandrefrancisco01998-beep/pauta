package com.ap.pautaa

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.MenuInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.entity.Disciplina

class DisciplinaAdapter(
    private val onItemClick: (Disciplina) -> Unit,
    private val onEditClick: (Disciplina) -> Unit,
    private val onDeleteClick: (Disciplina) -> Unit
) : RecyclerView.Adapter<DisciplinaAdapter.DisciplinaViewHolder>() {

    private var disciplinas: List<Disciplina> = listOf()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DisciplinaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_disciplina, parent, false)
        return DisciplinaViewHolder(view)
    }

    override fun onBindViewHolder(holder: DisciplinaViewHolder, position: Int) {
        val disciplina = disciplinas[position]
        holder.bind(disciplina)

        // Clique simples → abre activity
        holder.itemView.setOnClickListener {
            onItemClick(disciplina)
        }

        // Pressão longa → menu Editar / Apagar
        holder.itemView.setOnLongClickListener { view ->
            val popup = PopupMenu(view.context, view)
            popup.menuInflater.inflate(R.menu.menu_disciplina_item, popup.menu)
            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.action_editar -> {
                        onEditClick(disciplina)
                        true
                    }
                R.id.action_apagar -> {
                        onDeleteClick(disciplina)
                        true
                    }
                    else -> false
                }
            }
            popup.show()
            true
        }
    }

    override fun getItemCount(): Int = disciplinas.size

    fun updateDisciplinas(disciplinas: List<Disciplina>) {
        this.disciplinas = disciplinas
        notifyDataSetChanged()
    }

    class DisciplinaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val nomeTextView: TextView = itemView.findViewById(R.id.txtNomeDisciplina)
        private val professorTextView: TextView = itemView.findViewById(R.id.txtProfessor)
        private val cargaHorariaTextView: TextView = itemView.findViewById(R.id.txtCargaHoraria)
        private val descricaoTextView: TextView = itemView.findViewById(R.id.descricao)
        private val iniciaisTextView: TextView = itemView.findViewById(R.id.txtIniciais)
        private val backgroundView: View = itemView.findViewById(R.id.cardBackground)

        fun bind(disciplina: Disciplina) {
            nomeTextView.text = disciplina.nome
            professorTextView.text = disciplina.prof
            cargaHorariaTextView.text = disciplina.nomecarga
            descricaoTextView.text = disciplina.descricao

            val iniciais = getIniciais(disciplina.nome)
            iniciaisTextView.text = iniciais
            setCircleColor(disciplina.nome)

            val isDarkMode = (itemView.context.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_NO
            updateThemeColors(isDarkMode)
        }

        private fun getIniciais(nome: String): String {
            val palavras = nome.trim().split("\\s+".toRegex())
            return when {
                palavras.size >= 2 ->
                    "${palavras[0].first().uppercase()}${palavras[1].first().uppercase()}"
                palavras.size == 1 && palavras[0].length >= 2 ->
                    palavras[0].substring(0, 2).uppercase()
                palavras.size == 1 && palavras[0].length == 1 ->
                    palavras[0].uppercase()
                else -> "DI"
            }
        }

        private fun setCircleColor(nome: String) {
            val colors = arrayOf(
                arrayOf("#667eea", "#764ba2"),
                arrayOf("#f093fb", "#f5576c"),
                arrayOf("#4facfe", "#00f2fe"),
                arrayOf("#43e97b", "#38f9d7"),
                arrayOf("#fa709a", "#fee140"),
                arrayOf("#a8edea", "#fed6e3"),
                arrayOf("#ffecd2", "#fcb69f"),
                arrayOf("#ff9a9e", "#fecfef"),
                arrayOf("#a18cd1", "#fbc2eb"),
                arrayOf("#fad0c4", "#ffd1ff")
            )
            val colorIndex = kotlin.math.abs(nome.hashCode()) % colors.size
            val selectedColors = colors[colorIndex]
            val gradient = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColors(intArrayOf(
                    Color.parseColor(selectedColors[0]),
                    Color.parseColor(selectedColors[1])
                ))
                gradientType = GradientDrawable.LINEAR_GRADIENT
                orientation = GradientDrawable.Orientation.TL_BR
                setStroke(4, Color.parseColor("#FFFFFF"))
            }
            iniciaisTextView.background = gradient
        }

        private fun updateThemeColors(isDarkMode: Boolean) {
            if (isDarkMode) {
                nomeTextView.setTextColor(Color.parseColor("#FFFFFF"))
                professorTextView.setTextColor(Color.parseColor("#B0B0B0"))
                cargaHorariaTextView.setTextColor(Color.parseColor("#B0B0B0"))
                descricaoTextView.setTextColor(Color.parseColor("#B0B0B0"))
                backgroundView.setBackgroundResource(R.drawable.bg_disciplina_dark)
            } else {
                nomeTextView.setTextColor(Color.parseColor("#233533"))
                professorTextView.setTextColor(Color.parseColor("#666666"))
                cargaHorariaTextView.setTextColor(Color.parseColor("#666666"))
                descricaoTextView.setTextColor(Color.parseColor("#666666"))
                backgroundView.setBackgroundResource(R.drawable.bg_disciplina_light)
            }
        }
    }
}
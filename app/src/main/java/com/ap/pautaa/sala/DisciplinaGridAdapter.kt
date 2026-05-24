package com.ap.pautaa.sala

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R

class DisciplinaGridAdapter(
    private val onItemClick: (Disciplina) -> Unit,
    private val onEditClick: (Disciplina) -> Unit,
    private val onDeleteClick: (Disciplina) -> Unit
) : RecyclerView.Adapter<DisciplinaGridAdapter.GridViewHolder>() {

    private var disciplinas: List<Disciplina> = listOf()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GridViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_disciplina_grid, parent, false)
        return GridViewHolder(view)
    }

    override fun onBindViewHolder(holder: GridViewHolder, position: Int) {
        val disciplina = disciplinas[position]
        holder.bind(disciplina)
        holder.itemView.setOnClickListener { onItemClick(disciplina) }
        holder.itemView.setOnLongClickListener {
            showOptions(holder, disciplina)
            true
        }
    }

    private fun showOptions(holder: GridViewHolder, disciplina: Disciplina) {
        val context = holder.itemView.context
        androidx.appcompat.app.AlertDialog.Builder(context)
            .setTitle(disciplina.nome)
            .setItems(arrayOf("Editar", "Excluir")) { _, which ->
                when (which) {
                    0 -> onEditClick(disciplina)
                    1 -> onDeleteClick(disciplina)
                }
            }
            .show()
    }

    override fun getItemCount(): Int = disciplinas.size

    fun updateDisciplinas(disciplinas: List<Disciplina>) {
        this.disciplinas = disciplinas
        notifyDataSetChanged()
    }

    class GridViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val iniciaisTextView: TextView = itemView.findViewById(R.id.txtIniciaisGrid)
        private val nomeTextView: TextView = itemView.findViewById(R.id.txtNomeDisciplinaGrid)
        private val cargaTextView: TextView = itemView.findViewById(R.id.txtCargaGrid)

        fun bind(disciplina: Disciplina) {
            nomeTextView.text = disciplina.nome
            cargaTextView.text = disciplina.nomecarga

            // Gerar iniciais
            val iniciais = getIniciais(disciplina.nome)
            iniciaisTextView.text = iniciais

            // Definir cor dinâmica
            setCircleColor(disciplina.nome)
        }

        private fun getIniciais(nome: String): String {
            val palavras = nome.trim().split("\\s+".toRegex())
            return when {
                palavras.size >= 2 -> {
                    "${palavras[0].first().uppercase()}${palavras[1].first().uppercase()}"
                }
                palavras.size == 1 && palavras[0].length >= 2 -> {
                    palavras[0].substring(0, 2).uppercase()
                }
                palavras.size == 1 && palavras[0].length == 1 -> {
                    palavras[0].uppercase()
                }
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

            val colorIndex = nome.hashCode().let {
                kotlin.math.abs(it) % colors.size
            }

            val selectedColors = colors[colorIndex]
            val gradient = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColors(
                    intArrayOf(
                        Color.parseColor(selectedColors[0]),
                        Color.parseColor(selectedColors[1])
                    )
                )
                gradientType = GradientDrawable.LINEAR_GRADIENT
                orientation = GradientDrawable.Orientation.TL_BR
            }

            iniciaisTextView.background = gradient
        }
    }
}
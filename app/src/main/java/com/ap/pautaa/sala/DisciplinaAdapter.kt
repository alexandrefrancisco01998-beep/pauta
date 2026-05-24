package com.ap.pautaa.sala

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R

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

        // Click normal para abrir detalhes
        holder.itemView.setOnClickListener { onItemClick(disciplina) }

        // Long press para mostrar o menu de contexto
        holder.itemView.setOnLongClickListener {
            // Mostra o menu de contexto
            holder.showContextMenu(disciplina, onEditClick, onDeleteClick)
            true // Retorna true indicando que o evento foi consumido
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
        }

        fun showContextMenu(disciplina: Disciplina, onEdit: (Disciplina) -> Unit, onDelete: (Disciplina) -> Unit) {
            // Cria um popup menu
            val popupMenu = androidx.appcompat.widget.PopupMenu(itemView.context, itemView)

            // Infla o menu XML
            popupMenu.menuInflater.inflate(R.menu.menu_aluno_opcoes, popupMenu.menu)

            // Define ações dos itens do menu
            popupMenu.setOnMenuItemClickListener { menuItem ->
                when (menuItem.itemId) {
                    R.id.menu_editar -> {
                        onEdit(disciplina)
                        true
                    }
                    R.id.menu_excluir -> {
                        onDelete(disciplina)
                        true
                    }
                    else -> false
                }
            }

            popupMenu.show()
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
                shape = GradientDrawable.RECTANGLE
                setColors(
                    intArrayOf(
                        Color.parseColor(selectedColors[0]),
                        Color.parseColor(selectedColors[1])
                    )
                )
                gradientType = GradientDrawable.LINEAR_GRADIENT
                orientation = GradientDrawable.Orientation.TL_BR
                setStroke(4, Color.parseColor("#FFFFFF"))
            }

            iniciaisTextView.background = gradient
        }
    }
}
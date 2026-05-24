package com.ap.pautaa.repositorio



// MenuGridAdapter.kt
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R

class MenuGridAdapter(
    private var menuItems: List<MenuItem>,
    private val onItemClick: (MenuItem) -> Unit
) : RecyclerView.Adapter<MenuGridAdapter.MenuViewHolder>() {

    inner class MenuViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val menuIcon: ImageView = itemView.findViewById(R.id.menuIcon)
        private val menuTitle: TextView = itemView.findViewById(R.id.menuTitle)

        fun bind(menuItem: MenuItem) {
            menuIcon.setImageResource(menuItem.iconResId)
            menuTitle.text = menuItem.title

            itemView.setOnClickListener {
                onItemClick(menuItem)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MenuViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_menu_grid, parent, false)
        return MenuViewHolder(view)
    }

    override fun onBindViewHolder(holder: MenuViewHolder, position: Int) {
        holder.bind(menuItems[position])
    }

    override fun getItemCount(): Int = menuItems.size

    // Método para atualizar a lista dinamicamente com animação
    fun updateMenuItems(newItems: List<MenuItem>) {
        val oldSize = menuItems.size
        menuItems = newItems

        // Notifica sobre mudanças para melhores animações
        when {
            newItems.size > oldSize -> {
                notifyItemRangeInserted(oldSize, newItems.size - oldSize)
            }
            newItems.size < oldSize -> {
                notifyItemRangeRemoved(newItems.size, oldSize - newItems.size)
            }
            else -> {
                notifyDataSetChanged()
            }
        }
    }

    // Método para adicionar itens no grid (mantém a estrutura)
    fun addMenuItem(menuItem: MenuItem) {
        val mutableList = menuItems.toMutableList()
        mutableList.add(menuItem)
        menuItems = mutableList
        notifyItemInserted(menuItems.size - 1)
    }

    // Método para adicionar múltiplos itens (ex: nova linha completa)
    fun addMenuItems(newItems: List<MenuItem>) {
        val startPosition = menuItems.size
        val mutableList = menuItems.toMutableList()
        mutableList.addAll(newItems)
        menuItems = mutableList
        notifyItemRangeInserted(startPosition, newItems.size)
    }

    // Método para remover itens
    fun removeMenuItem(position: Int) {
        if (position < menuItems.size) {
            val mutableList = menuItems.toMutableList()
            mutableList.removeAt(position)
            menuItems = mutableList
            notifyItemRemoved(position)
        }
    }

    // Método para mover itens no grid
    fun moveMenuItem(fromPosition: Int, toPosition: Int) {
        if (fromPosition < menuItems.size && toPosition < menuItems.size) {
            val mutableList = menuItems.toMutableList()
            val item = mutableList.removeAt(fromPosition)
            mutableList.add(toPosition, item)
            menuItems = mutableList
            notifyItemMoved(fromPosition, toPosition)
        }
    }


    // MenuItem.kt - Modelo de dados
    data class MenuItem(
        val id: Int,
        val title: String,
        val iconResId: Int,
        val action: String? = null
    )
}
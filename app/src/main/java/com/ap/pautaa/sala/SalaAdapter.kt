package com.ap.pautaa.sala

import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.card.MaterialCardView

class SalaAdapter(
    private val salas: List<Sala>,
    private val currentUid: String,
    private val onSalaLongClick: (Sala) -> Unit,
    private val onMembrosClick: (Sala) -> Unit,
    private val onAlunosClick: (Sala) -> Unit,
    private val onDisciplinasClick: (Sala) -> Unit,
    private val onPautaClick: (Sala) -> Unit,
    private val onSairClick: (Sala) -> Unit,
    private val onBackupClick: (Sala) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_CRIADOR = 0
        private const val TYPE_MEMBRO = 1
    }


    private val borderColorCache = mutableMapOf<String, Int>()
    private val CACHE_DURATION = 15 * 60 * 1000L
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun getItemViewType(position: Int) =
        if (salas[position].criadorId == currentUid) TYPE_CRIADOR else TYPE_MEMBRO

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_CRIADOR) {
            CriadorViewHolder(inflater.inflate(R.layout.item_sala_criador, parent, false))
        } else {
            MembroViewHolder(inflater.inflate(R.layout.item_sala_membro, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val sala = salas[position]
        when (holder) {
            is CriadorViewHolder -> holder.bind(sala)
            is MembroViewHolder -> holder.bind(sala)
        }
    }

    override fun getItemCount() = salas.size

    // ─────────────────────────────────────────────
    // CRIADOR — item_sala_criador.xml
    // IDs presentes: card, containerSala, txtNomeSala, txtClasseSala,
    //   txtDescricaoSala, txtCriadorSala, txtTotalMembros,
    //   btnMembrosSala (LL), btnDisciplinasSala (LL), btnPautaSala (LL),
    //   btnAdicionarAluno (MaterialCardView)
    // NÃO tem: txtCategoria → foi removido do holder
    // ─────────────────────────────────────────────
    inner class CriadorViewHolder(view: View) : RecyclerView.ViewHolder(view) {

        private val card: MaterialCardView = view as MaterialCardView
        private val txtNome: TextView = view.findViewById(R.id.txtNomeSala)
        private val txtClasse: TextView = view.findViewById(R.id.txtClasseSala)
        private val txtCriador: TextView = view.findViewById(R.id.txtCriadorSala)
        private val txtDescricao: TextView = view.findViewById(R.id.txtDescricaoSala)
        private val txtMembros: TextView = view.findViewById(R.id.txtTotalMembros)
        private val btnAlunos: MaterialCardView = view.findViewById(R.id.btnAdicionarAluno)
        private val btnDisciplinas: LinearLayout = view.findViewById(R.id.btnDisciplinasSala)
        private val btnMembros: LinearLayout = view.findViewById(R.id.btnMembrosSala)
        private val btnPauta: LinearLayout = view.findViewById(R.id.btnPautaSala)
        private val container: View = view.findViewById(R.id.containerSala)
        private val animationView: ImageView = view.findViewById(R.id.animationView)
        private val prefs = view.context.getSharedPreferences(
            "border_colors_cache", Context.MODE_PRIVATE
        )

        fun bind(sala: Sala) {
            txtNome.text = sala.nome
            txtClasse.text = sala.classe.ifBlank { "" }
            txtClasse.visibility = if (sala.classe.isNotBlank()) View.VISIBLE else View.GONE
            txtCriador.text = "Por: ${sala.criadorNome.ifEmpty { "Desconhecido" }}"
            txtDescricao.text = sala.descricao.ifBlank { "Sem descrição" }
            txtMembros.text = "${sala.totalMembros}"

            applyBorderColor(sala.criadorId, sala.criadorEmail ?: "")
            animationView.setOnClickListener {
                onBackupClick(sala)
            }
            container.setOnLongClickListener { onSalaLongClick(sala); true }
            btnAlunos.setOnClickListener { onAlunosClick(sala) }
            btnMembros.setOnClickListener { onMembrosClick(sala) }
            btnDisciplinas.setOnClickListener { onDisciplinasClick(sala) }
            btnPauta.setOnClickListener { onPautaClick(sala) }
        }

        private fun applyBorderColor(userId: String, email: String) {
            // 1. cache de memória
            borderColorCache[userId]?.let { card.strokeColor = it; return }

            // 2. cache persistente
            val saved = prefs.getInt("${userId}_color", -1)
            val ts = prefs.getLong("${userId}_timestamp", 0)
            if (saved != -1 && System.currentTimeMillis() - ts <= CACHE_DURATION) {
                borderColorCache[userId] = saved
                card.strokeColor = saved
                return
            }

            // 3. consulta remota
            ProStatusChecker.isPro(email) { isPro ->
                val color = if (isPro) Color.parseColor("#A855F7")
                else Color.parseColor("#808080")
                borderColorCache[userId] = color
                prefs.edit()
                    .putInt("${userId}_color", color)
                    .putLong("${userId}_timestamp", System.currentTimeMillis())
                    .apply()
                mainHandler.post { card.strokeColor = color }
            }
        }
    }

    // ─────────────────────────────────────────────
    // MEMBRO — item_sala_membro.xml
    // IDs presentes: card, containerSala, txtNomeSala, txtClasseSala,
    //   txtDescricaoSala, txtCriadorSala, txtTotalMembros,
    //   btnMembrosSala (LL), btnDisciplinasSala (LL), btnSairSala (LL),
    //   btnAdicionarAluno (MaterialCardView)
    // NÃO tem: btnPautaSala → removido do holder
    // btnSairSala é LinearLayout, não AppCompatButton
    // ─────────────────────────────────────────────
    inner class MembroViewHolder(view: View) : RecyclerView.ViewHolder(view) {

        private val card: MaterialCardView = view as MaterialCardView
        private val txtNome: TextView = view.findViewById(R.id.txtNomeSala)
        private val txtClasse: TextView = view.findViewById(R.id.txtClasseSala)
        private val txtCriador: TextView = view.findViewById(R.id.txtCriadorSala)
        private val txtDescricao: TextView = view.findViewById(R.id.txtDescricaoSala)
        private val txtMembros: TextView = view.findViewById(R.id.txtTotalMembros)
        private val btnAlunos: MaterialCardView = view.findViewById(R.id.btnAdicionarAluno)
        private val btnDisciplinas: LinearLayout = view.findViewById(R.id.btnDisciplinasSala)
        private val btnMembros: LinearLayout = view.findViewById(R.id.btnMembrosSala)
        private val btnSair: LinearLayout = view.findViewById(R.id.btnSairSala) // era AppCompatButton — CORRIGIDO
        private val container: View = view.findViewById(R.id.containerSala)

        private val prefs = view.context.getSharedPreferences(
            "border_colors_cache", Context.MODE_PRIVATE
        )

        fun bind(sala: Sala) {
            txtNome.text = sala.nome
            txtClasse.text = sala.classe.ifBlank { "" }
            txtClasse.visibility = if (sala.classe.isNotBlank()) View.VISIBLE else View.GONE
            txtCriador.text = "Criador: ${sala.criadorNome.ifEmpty { "Desconhecido" }}"
            txtDescricao.text = sala.descricao.ifBlank { "Sem descrição" }
            txtMembros.text = "${sala.totalMembros} membros"

            applyBorderColor(sala.criadorId, sala.criadorEmail ?: "")

            container.setOnLongClickListener { onSalaLongClick(sala); true }
            btnAlunos.setOnClickListener { onAlunosClick(sala) }
            btnMembros.setOnClickListener { onMembrosClick(sala) }
            btnDisciplinas.setOnClickListener { onDisciplinasClick(sala) }
            btnSair.setOnClickListener { onSairClick(sala) }
        }

        private fun applyBorderColor(userId: String, email: String) {
            borderColorCache[userId]?.let { card.strokeColor = it; return }

            val saved = prefs.getInt("${userId}_color", -1)
            val ts = prefs.getLong("${userId}_timestamp", 0)
            if (saved != -1 && System.currentTimeMillis() - ts <= CACHE_DURATION) {
                borderColorCache[userId] = saved
                card.strokeColor = saved
                return
            }

            ProStatusChecker.isPro(email) { isPro ->
                val color = if (isPro) Color.parseColor("#A855F7")
                else Color.parseColor("#808080")
                borderColorCache[userId] = color
                prefs.edit()
                    .putInt("${userId}_color", color)
                    .putLong("${userId}_timestamp", System.currentTimeMillis())
                    .apply()
                mainHandler.post { card.strokeColor = color }
            }
        }
    }

    fun clearCache(context: Context) {
        borderColorCache.clear()
        context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)
            .edit().clear().apply()
    }
}
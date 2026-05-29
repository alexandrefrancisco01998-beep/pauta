package com.ap.pautaa.sala

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.imageview.ShapeableImageView
import com.squareup.picasso.Picasso

class SalaAdapter(
    private val salas: List<Sala>,
    private val currentUid: String,                      // ← novo parâmetro
    private val onSalaLongClick: (Sala) -> Unit,
    private val onMembrosClick: (Sala) -> Unit,
    private val onAlunosClick: (Sala) -> Unit,
    private val onDisciplinasClick: (Sala) -> Unit,
    private val onPautaClick: (Sala) -> Unit,
    private val onSairClick: (Sala) -> Unit              // ← novo parâmetro
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_CRIADOR = 0
        private const val TYPE_MEMBRO  = 1
    }

    private val borderColorCache = mutableMapOf<String, Int>()
    private val badgeColorCache  = mutableMapOf<String, Int>()
    private val CACHE_DURATION   = 15 * 60 * 1000L

    // -------------------------------------------------------------------------
    // ViewType
    // -------------------------------------------------------------------------

    override fun getItemViewType(position: Int): Int {
        return if (salas[position].criadorId == currentUid) TYPE_CRIADOR else TYPE_MEMBRO
    }

    // -------------------------------------------------------------------------
    // Criação dos ViewHolders
    // -------------------------------------------------------------------------

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_CRIADOR) {
            val view = inflater.inflate(R.layout.item_sala_criador, parent, false)
            CriadorViewHolder(view)
        } else {
            val view = inflater.inflate(R.layout.item_sala_membro, parent, false)
            MembroViewHolder(view)
        }
    }

    // -------------------------------------------------------------------------
    // Bind
    // -------------------------------------------------------------------------

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val sala = salas[position]
        when (holder) {
            is CriadorViewHolder -> holder.bind(sala)
            is MembroViewHolder  -> holder.bind(sala)
        }
    }

    override fun getItemCount() = salas.size

    // =========================================================================
    // ViewHolder CRIADOR  –  acesso total
    // =========================================================================

    inner class CriadorViewHolder(view: View) : RecyclerView.ViewHolder(view) {

        private val imgCriador:    ShapeableImageView = view.findViewById(R.id.imgCriadorSala)
        private val txtNome:       TextView           = view.findViewById(R.id.txtNomeSala)
        private val txtClasse:     TextView           = view.findViewById(R.id.txtClasseSala)
        private val txtCriador:    TextView           = view.findViewById(R.id.txtCriadorSala)
        private val txtCategoria:  TextView           = view.findViewById(R.id.txtCategoria)
        private val txtDescricao:  TextView           = view.findViewById(R.id.txtDescricaoSala)
        private val txtMembros:    TextView           = view.findViewById(R.id.txtTotalMembros)
        private val txtAtividade:  TextView           = view.findViewById(R.id.txtUltimaAtividade)
        private val badgeAdm:      TextView           = view.findViewById(R.id.badgeAdm)
        private val btnAlunos:     AppCompatButton    = view.findViewById(R.id.btnAlunosSala)
        private val btnDisciplinas:AppCompatButton    = view.findViewById(R.id.btnDisciplinasSala)
        private val btnMembros:    AppCompatButton    = view.findViewById(R.id.btnMembrosSala)
        private val btnPauta:      AppCompatButton    = view.findViewById(R.id.btnPautaSala)
        private val container:     View               = view.findViewById(R.id.containerSala)

        private val prefs = view.context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)

        fun bind(sala: Sala) {
            txtNome.text      = sala.nome
            txtClasse.text    = sala.classe.ifBlank { "" }
            txtClasse.visibility = if (sala.classe.isNotBlank()) View.VISIBLE else View.GONE
            txtCriador.text   = "Por: ${sala.criadorNome.ifEmpty { "Desconhecido" }}"
            txtCategoria.text = sala.categoria ?: "Geral"
            txtDescricao.text = sala.descricao.ifBlank { "Sem descrição" }
            txtMembros.text   = "${sala.totalMembros} membros"
            txtAtividade.text = formatarUltimaAtividade(sala.ultimaAtividade.toDate().time)

            carregarFoto(sala.criadorFoto)
            applyProStyleWithCache(sala.criadorId, sala.criadorEmail ?: "")

            // Long click → opções (editar, deletar, backup, ver código)
            container.setOnLongClickListener { onSalaLongClick(sala); true }

            btnAlunos.setOnClickListener      { onAlunosClick(sala) }
            btnDisciplinas.setOnClickListener { onDisciplinasClick(sala) }
            btnMembros.setOnClickListener     { onMembrosClick(sala) }
            btnPauta.setOnClickListener       { onPautaClick(sala) }
        }

        private fun carregarFoto(url: String?) {
            if (!url.isNullOrBlank()) {
                Picasso.get().load(url)
                    .placeholder(R.drawable.profile_shannice)
                    .error(R.drawable.profile_shannice)
                    .fit().centerCrop().into(imgCriador)
            } else {
                imgCriador.setImageResource(R.drawable.profile_shannice)
            }
        }

        private fun applyProStyleWithCache(userId: String, email: String) {
            borderColorCache[userId]?.let { c -> setBorderColor(c); setBadgeColor(c); return }
            val savedColor = prefs.getInt("${userId}_color", -1)
            val savedTs    = prefs.getLong("${userId}_timestamp", 0)
            if (savedColor != -1 && !isCacheExpired(savedTs)) {
                borderColorCache[userId] = savedColor
                badgeColorCache[userId]  = savedColor
                setBorderColor(savedColor); setBadgeColor(savedColor); return
            }
            ProStatusChecker.isPro(email) { isPro ->
                val color = if (isPro) Color.parseColor("#A855F7") else Color.parseColor("#808080")
                borderColorCache[userId] = color; badgeColorCache[userId] = color
                prefs.edit().putInt("${userId}_color", color)
                    .putLong("${userId}_timestamp", System.currentTimeMillis()).apply()
                setBorderColor(color); setBadgeColor(color)
            }
        }

        private fun setBorderColor(color: Int) { imgCriador.strokeColor = ColorStateList.valueOf(color) }
        private fun setBadgeColor(color: Int)  { badgeAdm.setBackgroundColor(color) }
        private fun isCacheExpired(ts: Long)   = System.currentTimeMillis() - ts > CACHE_DURATION
    }

    // =========================================================================
    // ViewHolder MEMBRO  –  acesso limitado
    // =========================================================================

    inner class MembroViewHolder(view: View) : RecyclerView.ViewHolder(view) {

        private val imgCriador:    ShapeableImageView = view.findViewById(R.id.imgCriadorSala)
        private val txtNome:       TextView           = view.findViewById(R.id.txtNomeSala)
        private val txtClasse:     TextView           = view.findViewById(R.id.txtClasseSala)
        private val txtCriador:    TextView           = view.findViewById(R.id.txtCriadorSala)
        private val txtDescricao:  TextView           = view.findViewById(R.id.txtDescricaoSala)
        private val txtMembros:    TextView           = view.findViewById(R.id.txtTotalMembros)
        private val txtAtividade:  TextView           = view.findViewById(R.id.txtUltimaAtividade)
        private val btnAlunos:     AppCompatButton    = view.findViewById(R.id.btnAlunosSala)
        private val btnDisciplinas:AppCompatButton    = view.findViewById(R.id.btnDisciplinasSala)
        private val btnMembros:    AppCompatButton    = view.findViewById(R.id.btnMembrosSala)
        private val btnSair:       AppCompatButton    = view.findViewById(R.id.btnSairSala)
        private val container:     View               = view.findViewById(R.id.containerSala)

        private val prefs = view.context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE)

        fun bind(sala: Sala) {
            txtNome.text      = sala.nome
            txtClasse.text    = sala.classe.ifBlank { "" }
            txtClasse.visibility = if (sala.classe.isNotBlank()) View.VISIBLE else View.GONE
            txtCriador.text   = "Criador: ${sala.criadorNome.ifEmpty { "Desconhecido" }}"
            txtDescricao.text = sala.descricao.ifBlank { "Sem descrição" }
            txtMembros.text   = "${sala.totalMembros} membros"
            txtAtividade.text = formatarUltimaAtividade(sala.ultimaAtividade.toDate().time)

            carregarFoto(sala.criadorFoto)
            applyBorderFromCache(sala.criadorId, sala.criadorEmail ?: "")

            container.setOnLongClickListener { onSalaLongClick(sala); true }

            // Alunos → somente leitura (sem editar/adicionar — controle na AlunoActivity)
            btnAlunos.setOnClickListener      { onAlunosClick(sala) }
            // Disciplinas → só as dele (controle na DisciplinaActivity)
            btnDisciplinas.setOnClickListener { onDisciplinasClick(sala) }
            btnMembros.setOnClickListener     { onMembrosClick(sala) }
            btnSair.setOnClickListener        { onSairClick(sala) }
        }

        private fun carregarFoto(url: String?) {
            if (!url.isNullOrBlank()) {
                Picasso.get().load(url)
                    .placeholder(R.drawable.profile_shannice)
                    .error(R.drawable.profile_shannice)
                    .fit().centerCrop().into(imgCriador)
            } else {
                imgCriador.setImageResource(R.drawable.profile_shannice)
            }
        }

        private fun applyBorderFromCache(userId: String, email: String) {
            borderColorCache[userId]?.let { imgCriador.strokeColor = ColorStateList.valueOf(it); return }
            val saved = prefs.getInt("${userId}_color", -1)
            val ts    = prefs.getLong("${userId}_timestamp", 0)
            if (saved != -1 && System.currentTimeMillis() - ts <= CACHE_DURATION) {
                borderColorCache[userId] = saved
                imgCriador.strokeColor = ColorStateList.valueOf(saved); return
            }
            ProStatusChecker.isPro(email) { isPro ->
                val color = if (isPro) Color.parseColor("#A855F7") else Color.parseColor("#808080")
                borderColorCache[userId] = color
                prefs.edit().putInt("${userId}_color", color)
                    .putLong("${userId}_timestamp", System.currentTimeMillis()).apply()
                imgCriador.strokeColor = ColorStateList.valueOf(color)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Helpers partilhados
    // -------------------------------------------------------------------------

    private fun formatarUltimaAtividade(timestamp: Long): String {
        val diff   = System.currentTimeMillis() - timestamp
        val min    = diff / 60_000
        val horas  = diff / 3_600_000
        val dias   = diff / 86_400_000
        return when {
            min  < 1  -> "Agora"
            min  < 60 -> "Ativo há ${min}min"
            horas < 24 -> "Ativo há ${horas}h"
            dias  < 7  -> "Ativo há ${dias}d"
            else       -> "Inativo"
        }
    }

    fun clearCache(context: Context) {
        borderColorCache.clear(); badgeColorCache.clear()
        context.getSharedPreferences("border_colors_cache", Context.MODE_PRIVATE).edit().clear().apply()
    }
}
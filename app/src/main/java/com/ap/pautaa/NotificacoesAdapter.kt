package com.ap.pautaa

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Locale

import com.itextpdf.text.factories.GreekAlphabetFactory.getString
class NotificacoesAdapter(
    private val onItemClick: (Notificacao) -> Unit,
    private val onAcceptClick: (Notificacao) -> Unit,
    private val onRejectClick: (Notificacao) -> Unit
) : ListAdapter<Notificacao, NotificacoesAdapter.NotificacaoViewHolder>(NotificacaoDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NotificacaoViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notificacao, parent, false)
        return NotificacaoViewHolder(view)
    }

    override fun onBindViewHolder(holder: NotificacaoViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class NotificacaoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvRemetente: TextView = itemView.findViewById(R.id.tvRemetente)
        private val tvMensagem: TextView = itemView.findViewById(R.id.tvMensagem)
        private val tvData: TextView = itemView.findViewById(R.id.tvData)
        private val tvTipo: TextView = itemView.findViewById(R.id.tvTipo)
        private val indicadorNaoLida: View = itemView.findViewById(R.id.indicadorNaoLida)
        private val layoutBotoes: LinearLayout = itemView.findViewById(R.id.layoutBotoes)
        private val btnAceitar: Button = itemView.findViewById(R.id.btnAceitar)
        private val btnRecusar: Button = itemView.findViewById(R.id.btnRecusar)
        private val tvResposta: TextView = itemView.findViewById(R.id.tvResposta)

        // Novos elementos para contatos
        private val layoutContatos: LinearLayout = itemView.findViewById(R.id.layoutContatos)
        private val tvTelefone: TextView = itemView.findViewById(R.id.tvTelefone)
        private val tvEmail: TextView = itemView.findViewById(R.id.tvEmail)
        private val btnWhatsApp: Button = itemView.findViewById(R.id.btnWhatsApp)
        private val btnCopiarContato: Button = itemView.findViewById(R.id.btnCopiarContato)

        fun bind(notificacao: Notificacao) {
            tvRemetente.text = notificacao.remetenteNome
            tvMensagem.text = notificacao.mensagem
            tvTipo.text = getTipoDisplay(notificacao.tipo)

            val dataFormatada = notificacao.criadoEm?.toDate()?.let { date ->
                SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(date)
            } ?: "Agora"

            tvData.text = dataFormatada

            indicadorNaoLida.visibility = if (!notificacao.lida) View.VISIBLE else View.GONE
            itemView.alpha = if (!notificacao.lida) 1.0f else 0.7f

            setupActionButtons(notificacao)
            setupContactInfo(notificacao)

            itemView.setOnClickListener {
                onItemClick(notificacao)
            }
        }

        private fun setupContactInfo(notificacao: Notificacao) {
            // Mostrar informações de contato apenas para notificações de resposta aceita
            if (notificacao.tipo == "resposta" && !notificacao.telefone.isNullOrEmpty()) {
                layoutContatos.visibility = View.VISIBLE

                // Configurar telefone
                tvTelefone.text = " ${notificacao.telefone}"
                tvTelefone.visibility = View.VISIBLE

                // Configurar email se disponível
                if (!notificacao.email.isNullOrEmpty()) {
                    tvEmail.text = " ${notificacao.email}"
                    tvEmail.visibility = View.VISIBLE
                } else {
                    tvEmail.visibility = View.GONE
                }

                // Botão WhatsApp
                btnWhatsApp.setOnClickListener {
                    abrirWhatsApp(notificacao.telefone!!, "Olá ${notificacao.remetenteNome}! Vi que você aceitou minha proposta de permuta.")
                }

                // Botão copiar contato
                btnCopiarContato.setOnClickListener {
                    val contato = buildString {
                        append("Contato: ${notificacao.remetenteNome}\n")
                        append("Telefone: ${notificacao.telefone}\n")
                        if (!notificacao.email.isNullOrEmpty()) {
                            append("Email: ${notificacao.email}")
                        }
                    }
                    copiarParaClipboard("Contato de ${notificacao.remetenteNome}", contato)
                }

            } else {
                layoutContatos.visibility = View.GONE
            }
        }

        private fun setupActionButtons(notificacao: Notificacao) {
            when {
                // Notificação de interesse não respondida
                notificacao.tipo == "interesse" && !notificacao.respondida -> {
                    layoutBotoes.visibility = View.VISIBLE
                    tvResposta.visibility = View.GONE

                    btnAceitar.setOnClickListener {
                        onAcceptClick(notificacao)
                    }

                    btnRecusar.setOnClickListener {
                        onRejectClick(notificacao)
                    }
                }

                // Notificação de interesse já respondida
                notificacao.tipo == "interesse" && notificacao.respondida -> {
                    layoutBotoes.visibility = View.GONE
                    tvResposta.visibility = View.VISIBLE
                    tvResposta.text = when (notificacao.resposta) {
                        "aceita" -> " Aceito"
                        "recusada" -> " Recusado"
                        else -> "Respondido"
                    }
                }

                // Notificação de resposta aceita
                notificacao.tipo == "resposta" && notificacao.mensagem.contains("aceitou") -> {
                    layoutBotoes.visibility = View.GONE
                    tvResposta.visibility = View.VISIBLE
                    tvResposta.text = " Interesse aceito!"
                }

                // Outros tipos de notificação
                else -> {
                    layoutBotoes.visibility = View.GONE
                    tvResposta.visibility = View.GONE
                }
            }
        }

        private fun abrirWhatsApp(telefone: String, mensagem: String = "") {
            try {
                val numeroLimpo = telefone.replace(Regex("[^0-9]"), "")
                val numeroComCodigo = if (!numeroLimpo.startsWith("258")) "258$numeroLimpo" else numeroLimpo

                val intent = Intent(Intent.ACTION_VIEW)
                intent.data = Uri.parse("https://wa.me/$numeroComCodigo?text=${Uri.encode(mensagem)}")
                itemView.context.startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(itemView.context, getString(R.string.nao_foi_possivel_abrir_o_whatsapp), Toast.LENGTH_SHORT).show()
            }
        }

        private fun copiarParaClipboard(label: String, texto: String) {
            val clipboard = itemView.context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText(label, texto)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(itemView.context, "$label copiado!", Toast.LENGTH_SHORT).show()
        }

        private fun getTipoDisplay(tipo: String): String {
            return when (tipo) {
                "interesse" -> " Interesse"
                "resposta" -> " Resposta"
                else -> " Notificação"
            }
        }
    }
}

class NotificacaoDiffCallback : DiffUtil.ItemCallback<Notificacao>() {
    override fun areItemsTheSame(oldItem: Notificacao, newItem: Notificacao): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: Notificacao, newItem: Notificacao): Boolean {
        return oldItem == newItem
    }
}
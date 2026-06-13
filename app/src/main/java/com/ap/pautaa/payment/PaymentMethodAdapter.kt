package com.ap.pautaa.payment

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R

/**
 * Representa uma opção de método de pagamento exibida ao utilizador,
 * com logo (imagem), nome e descrição curta.
 */
data class PaymentOption(
    val method: PaymentMethod,
    val label: String,
    val description: String,
    val logoRes: Int,
    val currency: String, // "MZN" ou "ZAR"
    val requiresPhone: Boolean = false,
    val requiresCardInfo: Boolean = false
)

/**
 * Lista padrão de métodos disponíveis no Pautaa.
 * Ajuste os `logoRes` para os drawables reais (logos oficiais).
 */
fun defaultPaymentOptions(): List<PaymentOption> = listOf(
    PaymentOption(
        method = PaymentMethod.MPESA,
        label = "M-Pesa",
        description = "Confirmação imediata via USSD",
        logoRes = R.drawable.logo_mpesa,
        currency = "MZN",
        requiresPhone = true
    ),
    PaymentOption(
        method = PaymentMethod.EMOLA,
        label = "e-Mola",
        description = "Confirmação em poucos segundos",
        logoRes = R.drawable.logo_emola,
        currency = "MZN",
        requiresPhone = true
    )
)

/**
 * Adapter de seleção única (radio) para os métodos de pagamento.
 */
class PaymentMethodAdapter(
    private val options: List<PaymentOption>,
    private val onSelected: (PaymentOption) -> Unit
) : RecyclerView.Adapter<PaymentMethodAdapter.ViewHolder>() {

    private var selectedPosition = -1

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val root: View = itemView.findViewById(R.id.rootPaymentItem)
        val logo = itemView.findViewById<android.widget.ImageView>(R.id.imgMethodLogo)
        val name = itemView.findViewById<android.widget.TextView>(R.id.textMethodName)
        val description = itemView.findViewById<android.widget.TextView>(R.id.textMethodDescription)
        val radio = itemView.findViewById<android.widget.ImageView>(R.id.imgSelected)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_payment_method, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val option = options[position]

        holder.logo.setImageResource(option.logoRes)
        holder.name.text = option.label
        holder.description.text = option.description
        holder.radio.setImageResource(
            if (position == selectedPosition) R.drawable.ic_radio_checked
            else R.drawable.ic_radio_unchecked
        )

        holder.root.setOnClickListener {
            val clickedPosition = holder.adapterPosition
            if (clickedPosition == RecyclerView.NO_POSITION) return@setOnClickListener

            val previous = selectedPosition
            selectedPosition = clickedPosition
            notifyItemChanged(previous)
            notifyItemChanged(selectedPosition)
            onSelected(options[clickedPosition])
        }
    }
    override fun getItemCount(): Int = options.size

    fun getSelected(): PaymentOption? =
        selectedPosition.takeIf { it >= 0 }?.let { options[it] }
}

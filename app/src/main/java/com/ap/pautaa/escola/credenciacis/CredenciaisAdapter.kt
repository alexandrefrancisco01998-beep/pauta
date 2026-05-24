
package com.ap.pautaa.escola.credenciacis

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.escola.credenciacis.ListaCredenciaisFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.functions.FirebaseFunctions
import com.squareup.picasso.Picasso
import java.text.SimpleDateFormat
import java.util.*

class CredenciaisAdapter(
    private val membros: List<ListaCredenciaisFragment.MembroDaEscola>,
    private var isPedagogico: Boolean,
    private val escolaId: String,
    private val onRemoverClick: (ListaCredenciaisFragment.MembroDaEscola) -> Unit
) : RecyclerView.Adapter<CredenciaisAdapter.MembroViewHolder>() {

    private val functions = FirebaseFunctions.getInstance()

    fun atualizarPermissao(pedagogico: Boolean) {
        isPedagogico = pedagogico
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MembroViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_credencial, parent, false)
        return MembroViewHolder(view)
    }

    override fun onBindViewHolder(holder: MembroViewHolder, position: Int) {
        holder.bind(membros[position])
    }

    override fun getItemCount() = membros.size

    inner class MembroViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivFoto: ShapeableImageView = itemView.findViewById(R.id.ivFotoMembro)
        private val tvNome: TextView           = itemView.findViewById(R.id.tvNomeMembro)
        private val tvTipo: TextView           = itemView.findViewById(R.id.tvTipoMembro)
        private val tvEmail: TextView          = itemView.findViewById(R.id.tvEmailMembro)
        private val tvDataVinculo: TextView    = itemView.findViewById(R.id.tvDataVinculo)
        private val btnRemover: MaterialButton = itemView.findViewById(R.id.btnRemoverMembro)

        fun bind(membro: ListaCredenciaisFragment.MembroDaEscola) {
            tvNome.text  = membro.nome
            tvEmail.text = membro.email

            // Papel
            tvTipo.text = when {
                membro.isPedagogico  -> "Pedagógico"
                membro.isCoordenador -> "Coordenador do Ciclo"
                membro.isProfessor   -> "Professor"
                else                 -> "Membro"
            }

            // Borda colorida na foto por papel
            val corBorda = when {
                membro.isPedagogico  -> itemView.context.getColor(R.color.color_accent)
                membro.isCoordenador -> itemView.context.getColor(R.color.color_error)
                membro.isProfessor   -> itemView.context.getColor(R.color.color_error)
                else                 -> itemView.context.getColor(R.color.color_text_secondary)
            }
            ivFoto.strokeColor = android.content.res.ColorStateList.valueOf(corBorda)

            // Data de vínculo
            if (membro.dataVinculo > 0) {
                val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                tvDataVinculo.text = "Vinculado em: ${sdf.format(Date(membro.dataVinculo))}"
                tvDataVinculo.visibility = View.VISIBLE
            } else {
                tvDataVinculo.visibility = View.GONE
            }

            // Foto
            if (membro.foto.isNotEmpty()) {
                Picasso.get()
                    .load(membro.foto)
                    .placeholder(R.drawable.user)
                    .error(R.drawable.user)
                    .into(ivFoto)
            } else {
                ivFoto.setImageResource(R.drawable.user)
            }

            // Botão remover via Cloud Function
            if (isPedagogico && !membro.isPedagogico) {
                btnRemover.visibility = View.VISIBLE
                btnRemover.setOnClickListener {
                    btnRemover.isEnabled = false
                    val data = hashMapOf(
                        "escolaId"    to escolaId,
                        "professorId" to membro.id
                    )
                    functions.getHttpsCallable("removerProfessor")
                        .call(data)
                        .addOnSuccessListener {
                            onRemoverClick(membro)
                        }
                        .addOnFailureListener {
                            btnRemover.isEnabled = true
                        }
                }
            } else {
                btnRemover.visibility = View.GONE
            }
        }
    }
}




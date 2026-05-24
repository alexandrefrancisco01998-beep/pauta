package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseFragment
import com.ap.pautaa.configuracoes.BaseActivity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.Parcelable
import android.view.*
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import kotlinx.parcelize.Parcelize

// ---------- DATA CLASS COM PARCELABLE ----------
@Parcelize
data class Conquista(
    val titulo: String,
    val descricao: String,
    val desbloqueada: Boolean
) : Parcelable

// ---------- ACTIVITY PRINCIPAL ----------
class Conquistas : BaseActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: ConquistasAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_conquistas)


        setupRecyclerView()
        setupToolbar()
    }

    private fun setupRecyclerView() {
        recyclerView = findViewById(R.id.recyclerView)
        recyclerView.layoutManager = GridLayoutManager(this, 2)

        val conquistas = criarConquistas()
        adapter = ConquistasAdapter(conquistas) { position ->
            mostrarCarrosselConquistas(conquistas, position)
        }
        recyclerView.adapter = adapter
    }

    private fun setupToolbar() {
        supportActionBar?.apply {
            title = "Conquistas"
            setDisplayHomeAsUpEnabled(true)
        }
    }

    private fun criarConquistas(): List<Conquista> {
        // Verificar se já houve a primeira abertura do app

        return listOf(
                  Conquista("Mestre do Conhecimento", "Ensine 50 aulas com sucesso", false),
            Conquista("Inspirador", "Receba 10 feedbacks positivos", false),
            Conquista("Inovador Digital", "Use tecnologia em 20 aulas", false),
            Conquista("Mentor Dedicado", "Ajude 5 alunos com dificuldades", false),
            Conquista("Planejador Expert", "Crie 30 planos de aula", false),
            Conquista("Comunicador", "Participe de 10 reuniões pedagógicas", false),
            Conquista("Avaliador Justo", "Corrija 100 atividades", false),
            Conquista("Professor do Mês", "Seja reconhecido pela coordenação", false),
            Conquista("Especialista", "Complete um curso de especialização", false)
        )
    }

    private fun mostrarCarrosselConquistas(conquistas: List<Conquista>, posicaoInicial: Int) {
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.setContentView(R.layout.dialog_carrossel_conquistas)

        val viewPager = dialog.findViewById<ViewPager2>(R.id.viewPagerConquistas)
        val btnFechar = dialog.findViewById<Button>(R.id.btnFechar)
        val txtContador = dialog.findViewById<TextView>(R.id.txtContador)

        val carrosselAdapter = CarrosselConquistasAdapter(this, conquistas)
        viewPager.adapter = carrosselAdapter
        viewPager.setCurrentItem(posicaoInicial, false)

        txtContador.text = "${posicaoInicial + 1} de ${conquistas.size}"

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                txtContador.text = "${position + 1} de ${conquistas.size}"
            }
        })

        btnFechar.setOnClickListener {
            dialog.dismiss()
            adapter.setCarrosselAtivo(false) // Reativar os cliques quando fechar
        }

        // Reativar também quando o dialog for cancelado (botão voltar, etc.)
        dialog.setOnDismissListener {
            adapter.setCarrosselAtivo(false)
        }

        // Configurar o dialog para ocupar toda a tela
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }

        dialog.show()
        adapter.setCarrosselAtivo(true)
    }

    /**
     * Método para atualizar as conquistas quando houver mudanças
     */
    fun atualizarConquistas() {
        val novasConquistas = criarConquistas()
        adapter.atualizarConquistas(novasConquistas)
    }

    override fun onResume() {
        super.onResume()
        // Atualizar conquistas sempre que a activity for resumida
        atualizarConquistas()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}

// ---------- ADAPTER DO RECYCLER ----------
class ConquistasAdapter(
    private var conquistas: List<Conquista>,
    private val onItemClick: (Int) -> Unit
) : RecyclerView.Adapter<ConquistasAdapter.ConquistaViewHolder>() {

    private var carrosselAtivo = false

    fun setCarrosselAtivo(ativo: Boolean) {
        carrosselAtivo = ativo
        notifyDataSetChanged()
    }

    fun atualizarConquistas(novasConquistas: List<Conquista>) {
        conquistas = novasConquistas
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ConquistaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_conquista, parent, false)
        return ConquistaViewHolder(view)
    }

    override fun onBindViewHolder(holder: ConquistaViewHolder, position: Int) {
        holder.bind(conquistas[position], carrosselAtivo) { pos ->
            if (!carrosselAtivo) {
                onItemClick(pos)
            }
        }
    }

    override fun getItemCount() = conquistas.size

    class ConquistaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val medalha: ImageView = itemView.findViewById(R.id.medalha)
        private val titulo: TextView = itemView.findViewById(R.id.titulo)
        private val container: View = itemView.findViewById(R.id.container)

        fun bind(conquista: Conquista, desativado: Boolean, onClick: (Int) -> Unit) {
            titulo.text = conquista.titulo
            container.alpha = if (desativado) 0.5f else 1.0f
            container.isEnabled = !desativado
            if (!desativado) {
                container.setOnClickListener {
                    onClick(adapterPosition)
                }
            }

            if (conquista.desbloqueada) {
                medalha.setImageResource(R.drawable.ic_medal_gold)
                medalha.alpha = 1.0f
            } else {
                medalha.setImageResource(R.drawable.ic_medal_locked)
                medalha.alpha = 0.6f
            }
        }
    }
}

// ---------- ADAPTER DO VIEWPAGER ----------
class CarrosselConquistasAdapter(
    fragmentActivity: FragmentActivity,
    private val conquistas: List<Conquista>
) : FragmentStateAdapter(fragmentActivity) {

    override fun getItemCount(): Int = conquistas.size

    override fun createFragment(position: Int): Fragment {
        return ConquistaDetalheFragment.newInstance(conquistas[position])
    }
}

// ---------- FRAGMENTO DE DETALHES ----------
class ConquistaDetalheFragment : BaseFragment() {

    companion object {
        private const val ARG_CONQUISTA = "conquista"

        fun newInstance(conquista: Conquista): ConquistaDetalheFragment {
            val fragment = ConquistaDetalheFragment()
            val args = Bundle()
            args.putParcelable(ARG_CONQUISTA, conquista)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_conquista_detalhe, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val conquista = arguments?.getParcelable<Conquista>(ARG_CONQUISTA)
        conquista?.let {
            val medalhaDetalhe = view.findViewById<ImageView>(R.id.medalhaDetalhe)
            val tituloDetalhe = view.findViewById<TextView>(R.id.tituloDetalhe)
            val descricaoDetalhe = view.findViewById<TextView>(R.id.descricaoDetalhe)
            val statusDetalhe = view.findViewById<TextView>(R.id.statusDetalhe)

            tituloDetalhe.text = it.titulo
            descricaoDetalhe.text = it.descricao

            if (it.desbloqueada) {
                medalhaDetalhe.setImageResource(R.drawable.ic_medal_gold2)
                statusDetalhe.text = "Conquista Desbloqueada!"
                statusDetalhe.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_error))
            } else {
                medalhaDetalhe.setImageResource(R.drawable.ic_medal_locked)
                statusDetalhe.text = "Conquista Bloqueada"
                statusDetalhe.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_secondary))
            }
        }
    }
}
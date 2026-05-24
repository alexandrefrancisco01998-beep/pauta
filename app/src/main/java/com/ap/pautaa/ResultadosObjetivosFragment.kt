
package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseFragment
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import android.widget.ImageView
class ResultadosObjetivosFragment : BaseFragment() {

    private lateinit var tvTitulo: TextView
    private lateinit var tvInfo: TextView
    private lateinit var recyclerView: RecyclerView
    private lateinit var btnVoltar: ImageView
    private lateinit var btnCompartilhar: ImageView

    private lateinit var objetivosAdapter: ObjetivosAdapter
    private var tema: String = ""
    private var nivel: String = ""
    private var disciplina: String = ""
    private var objetivos: List<Objetivo> = emptyList()

    companion object {
        private const val ARG_TEMA = "arg_tema"
        private const val ARG_NIVEL = "arg_nivel"
        private const val ARG_DISCIPLINA = "arg_disciplina"
        private const val ARG_OBJETIVOS = "arg_objetivos"

        fun newInstance(
            tema: String,
            nivel: String,
            disciplina: String,
            objetivos: List<Objetivo>
        ): ResultadosObjetivosFragment {
            val fragment = ResultadosObjetivosFragment()
            val args = Bundle().apply {
                putString(ARG_TEMA, tema)
                putString(ARG_NIVEL, nivel)
                putString(ARG_DISCIPLINA, disciplina)
                putSerializable(ARG_OBJETIVOS, ArrayList(objetivos))
            }
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            tema = it.getString(ARG_TEMA, "")
            nivel = it.getString(ARG_NIVEL, "")
            disciplina = it.getString(ARG_DISCIPLINA, "")
            objetivos = (it.getSerializable(ARG_OBJETIVOS) as? ArrayList<Objetivo>) ?: emptyList()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_resultados_objetivos, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initViews(view)
        setupInfo()
        setupRecyclerView()
        setupClickListeners()
    }

    private fun initViews(view: View) {
        tvTitulo = view.findViewById(R.id.tvTitulo)
        tvInfo = view.findViewById(R.id.tvInfo)
        recyclerView = view.findViewById(R.id.recyclerView)
        btnVoltar = view.findViewById(R.id.btnVoltar)
        btnCompartilhar = view.findViewById(R.id.btnCompartilhar)
    }

    private fun setupInfo() {
        tvTitulo.text = "Objetivos Gerados"
        tvInfo.text = "Tema: $tema\nNível: $nivel\nDisciplina: $disciplina"
    }

    private fun setupRecyclerView() {
        objetivosAdapter = ObjetivosAdapter(objetivos.toMutableList())
        recyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = objetivosAdapter
        }
    }

    private fun setupClickListeners() {
        btnVoltar.setOnClickListener {
            // Voltar para o fragmento anterior (formulário)
            parentFragmentManager.popBackStack()
        }

        btnCompartilhar.setOnClickListener {
            compartilharObjetivos()
        }
    }

    private fun compartilharObjetivos() {
        val texto = StringBuilder()
        texto.append("OBJETIVOS EDUCACIONAIS\n")
        texto.append("Tema: $tema\n")
        texto.append("Nível: $nivel\n")
        texto.append("Disciplina: $disciplina\n\n")

        // Objetivo Geral
        val objetivoGeral = objetivos.find { it.isGeral }
        objetivoGeral?.let {
            texto.append("OBJETIVO GERAL:\n")
            texto.append("• ${it.texto}\n\n")
        }

        // Objetivos Específicos
        val objetivosEspecificos = objetivos.filter { !it.isGeral }
        if (objetivosEspecificos.isNotEmpty()) {
            texto.append("OBJETIVOS ESPECÍFICOS:\n")
            objetivosEspecificos.forEachIndexed { index, objetivo ->
                texto.append("${index + 1}. ${objetivo.texto}\n")
            }
        }

        // Intent para compartilhar
        val shareIntent = android.content.Intent().apply {
            action = android.content.Intent.ACTION_SEND
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_TEXT, texto.toString())
            putExtra(android.content.Intent.EXTRA_SUBJECT, "Objetivos Educacionais - $tema")
        }

        startActivity(android.content.Intent.createChooser(shareIntent, "Compartilhar Objetivos"))
    }
}

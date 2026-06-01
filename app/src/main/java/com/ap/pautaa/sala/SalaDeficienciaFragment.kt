package com.ap.pautaa.sala

import com.ap.pautaa.configuracoes.BaseFragment
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.ap.pautaa.R
import com.ap.pautaa.sala.Aluno
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Versão da DeficienciaFragment que lê directamente do Firestore
 * em vez do SQLite local — para salas online.
 */
class SalaDeficienciaFragment : BaseFragment() {

    private lateinit var tableLayout: TableLayout
    private lateinit var emptyContainer: LinearLayout
    private lateinit var txtTotal: TextView

    private val firestore = FirebaseFirestore.getInstance()
    private var salaId: String = ""
    private val alunos: MutableList<Aluno> = mutableListOf()

    companion object {
        fun newInstance(salaId: String) = SalaDeficienciaFragment().apply {
            arguments = Bundle().apply { putString("SALA_ID", salaId) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        salaId = arguments?.getString("SALA_ID") ?: ""
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_deficiencia, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        tableLayout  = view.findViewById(R.id.table_layout)
        emptyContainer = view.findViewById(R.id.empty_state_container)
        txtTotal     = view.findViewById(R.id.txt_total_deficiencia)

        carregarDoFirestore()
    }

    private fun carregarDoFirestore() {
        Log.d("SalaDeficiencia", "▶ carregarDoFirestore() chamado")
        Log.d("SalaDeficiencia", "   salaId = '$salaId'")

        if (salaId.isEmpty()) {
            Log.e("SalaDeficiencia", "❌ salaId está VAZIO — fragment criado sem newInstance()?")
            Toast.makeText(requireContext(), "Erro: ID da sala inválido", Toast.LENGTH_LONG).show()
            return
        }

        val colRef = firestore
            .collection("salas").document(salaId)
            .collection("alunos")

        Log.d("SalaDeficiencia", "   Path: salas/$salaId/alunos")

        // 1. Primeiro conta TODOS os alunos da sala (sem filtro)
        colRef.get()
            .addOnSuccessListener { all ->
                Log.d("SalaDeficiencia", "   Total de alunos na sala (sem filtro): ${all.size()}")
                all.documents.forEach { doc ->
                    val temDef = doc.get("temDeficiencia")
                    Log.d("SalaDeficiencia", "   Aluno '${doc.getString("nome")}' → temDeficiencia = $temDef (tipo: ${temDef?.javaClass?.simpleName})")
                }
            }
            .addOnFailureListener { e ->
                Log.e("SalaDeficiencia", "❌ Erro ao listar todos os alunos: ${e.message}")
            }

        // 2. Query original com o filtro
        colRef.whereEqualTo("temDeficiencia", true)
            .get()
            .addOnSuccessListener { snapshot ->
                Log.d("SalaDeficiencia", "   Documentos com temDeficiencia=true: ${snapshot.size()}")

                if (!isAdded) {
                    Log.w("SalaDeficiencia", "⚠ Fragment não está attached — ignorando resultado")
                    return@addOnSuccessListener
                }

                if (snapshot.isEmpty) {
                    Log.w("SalaDeficiencia", "⚠ Nenhum aluno com deficiência encontrado")
                    mostrarDados()
                    return@addOnSuccessListener
                }

                alunos.clear()
                for (doc in snapshot.documents) {
                    Log.d("SalaDeficiencia", "   ✔ Processando: ${doc.getString("nome")} (id=${doc.id})")
                    alunos.add(
                        Aluno(
                            id               = doc.id.hashCode().toLong(),
                            nome             = doc.getString("nome") ?: "",
                            idade            = doc.getLong("idade")?.toInt() ?: 0,
                            genero           = doc.getString("genero") ?: "M",
                            disciplinaId     = 0L,
                            turmaId          = 0L,
                            numero           = 0,
                            temDeficiencia   = true,
                            tipoDeficiencia  = doc.getString("tipoDeficiencia") ?: "",
                            ehOrfao          = false,
                            tipoOrfao        = "",
                            media            = 0.0,
                            notas            = MutableList(12) { null },
                            codigoUnicoAluno = null,
                            firestoreId      = doc.id
                        )
                    )
                }

                Log.d("SalaDeficiencia", "✅ ${alunos.size} aluno(s) carregado(s) — chamando mostrarDados()")
                mostrarDados()
            }
            .addOnFailureListener { e ->
                Log.e("SalaDeficiencia", "❌ Erro na query Firestore: ${e.message}")
                Log.e("SalaDeficiencia", "   Código: ${e.javaClass.simpleName}")
                if (!isAdded) return@addOnFailureListener
                Toast.makeText(
                    requireContext(),
                    "Erro ao carregar dados: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun mostrarDados() {
        txtTotal.text = "Total de Alunos com Deficiência: ${alunos.size}"

        if (alunos.isEmpty()) {
            tableLayout.visibility   = View.GONE
            emptyContainer.visibility = View.VISIBLE
            return
        }

        tableLayout.visibility    = View.VISIBLE
        emptyContainer.visibility = View.GONE
        tableLayout.removeAllViews()

        // Cabeçalho
        val header = TableRow(requireContext())
        header.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_accent))
        listOf("Nº", "Nome", "Idade", "Género", "Tipo de Deficiência").forEach { h ->
            header.addView(TextView(requireContext()).apply {
                text = h; textSize = 16f; setPadding(16, 16, 16, 16)
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_surface))
            })
        }
        tableLayout.addView(header)

        // Linhas
        alunos.forEachIndexed { i, a ->
            val row = TableRow(requireContext())
            listOf(
                (i + 1).toString(), a.nome, a.idade.toString(),
                if (a.genero == "H") "Masculino" else "Feminino",
                a.tipoDeficiencia
            ).forEach { cell ->
                row.addView(TextView(requireContext()).apply {
                    text = cell; textSize = 14f; setPadding(16, 16, 16, 16)
                })
            }
            tableLayout.addView(row)
        }
    }
}



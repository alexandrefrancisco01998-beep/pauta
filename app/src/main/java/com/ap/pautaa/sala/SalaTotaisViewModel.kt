package com.ap.pautaa.sala

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale

/**
 * ViewModel de [SalaTotaisScreen].
 * Busca os alunos de `salas/{salaId}/alunos` no Firestore e calcula
 * as contagens por idade e género.
 */
class SalaTotaisViewModel(private val salaId: String) : ViewModel() {

    private val _uiState = MutableStateFlow(SalaTotaisUiState())
    val uiState: StateFlow<SalaTotaisUiState> = _uiState

    init {
        carregarAlunos()
    }

    fun carregarAlunos() {
        if (salaId.isBlank()) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Sala não identificada") }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val snapshot = FirebaseFirestore.getInstance()
                    .collection("salas")
                    .document(salaId)
                    .collection("alunos")
                    .get()
                    .await()

                val docs = snapshot.documents.mapNotNull { it.data }
                val estatisticas = calcularEstatisticas(docs)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isEmpty = estatisticas.totalAlunos == 0,
                        totalHomens = estatisticas.totalHomens,
                        totalMulheres = estatisticas.totalMulheres,
                        totalAlunos = estatisticas.totalAlunos,
                        idadesComAlunos = estatisticas.idadesCounts.keys.sorted(),
                        idadesGeneroCounts = estatisticas.idadesGeneroCounts
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Erro ao carregar alunos: ${e.message}")
                }
            }
        }
    }

    fun mostrarErro(msg: String) {
        _uiState.update { it.copy(errorMessage = msg) }
    }

    fun limparErro() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private data class Estatisticas(
        val totalHomens: Int,
        val totalMulheres: Int,
        val totalAlunos: Int,
        val idadesCounts: Map<Int, Int>,
        val idadesGeneroCounts: Map<String, Int>
    )

    private fun calcularEstatisticas(docs: List<Map<String, Any?>>): Estatisticas {
        var totalHomens = 0
        var totalMulheres = 0
        val idadesCounts = mutableMapOf<Int, Int>()
        val idadesGeneroCounts = mutableMapOf<String, Int>()

        for (doc in docs) {
            val sexo = (doc["sexo"] as? String)?.uppercase(Locale.ROOT)?.trim() ?: ""

            when (sexo) {
                "H" -> totalHomens++
                "M" -> totalMulheres++
            }

            val idadeRaw = doc["idade"]
            val idade: Int? = when (idadeRaw) {
                is Long -> idadeRaw.toInt()
                is Int -> idadeRaw
                is Double -> idadeRaw.toInt()
                is String -> idadeRaw.toIntOrNull()
                else -> null
            }

            if (idade != null && idade in 1..99) {
                idadesCounts[idade] = (idadesCounts[idade] ?: 0) + 1

                val generoKey = when (sexo) {
                    "H" -> "${idade}_H"
                    "M" -> "${idade}_M"
                    else -> null
                }
                if (generoKey != null) {
                    idadesGeneroCounts[generoKey] = (idadesGeneroCounts[generoKey] ?: 0) + 1
                }
            }
        }

        return Estatisticas(
            totalHomens = totalHomens,
            totalMulheres = totalMulheres,
            totalAlunos = totalHomens + totalMulheres,
            idadesCounts = idadesCounts,
            idadesGeneroCounts = idadesGeneroCounts
        )
    }

    companion object {
        fun factory(salaId: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SalaTotaisViewModel(salaId) as T
                }
            }
    }
}

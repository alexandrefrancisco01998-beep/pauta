package com.ap.pautaa.escola.mapas

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.R
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class MapaViewModel(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance()
) : ViewModel() {

    private val _estatistico =
        MutableStateFlow<MapaUiState<MapaEstatisticoResponse>>(MapaUiState.Carregando)
    val estatistico: StateFlow<MapaUiState<MapaEstatisticoResponse>> = _estatistico.asStateFlow()

    private val _aproveitamento =
        MutableStateFlow<MapaUiState<MapaAproveitamentoResponse>>(MapaUiState.Carregando)
    val aproveitamento: StateFlow<MapaUiState<MapaAproveitamentoResponse>> = _aproveitamento.asStateFlow()

    fun carregarMapaEstatistico(escolaId: String, context: Context? = null) {
        viewModelScope.launch {
            _estatistico.value = MapaUiState.Carregando
            runCatching {
                withContext(Dispatchers.IO) {
                    val resultado = functions
                        .getHttpsCallable("gerarMapaEstatisticoEscola")
                        .call(mapOf("escolaId" to escolaId))
                        .await()

                    @Suppress("UNCHECKED_CAST")
                    val data = resultado.getData() as? Map<String, Any?> ?: emptyMap()
                    parseMapaEstatistico(data)
                }
            }.onSuccess { resposta ->
                _estatistico.value = MapaUiState.Sucesso(resposta)
            }.onFailure { e ->
                val msgErro = context?.getString(R.string.erro_gerar_mapa_estatistico) ?: "Erro ao gerar mapa estatístico"
                _estatistico.value = MapaUiState.Erro(e.message ?: msgErro)
            }
        }
    }

    fun carregarMapaAproveitamento(escolaId: String, context: Context? = null) {
        viewModelScope.launch {
            _aproveitamento.value = MapaUiState.Carregando
            runCatching {
                withContext(Dispatchers.IO) {
                    val resultado = functions
                        .getHttpsCallable("gerarMapaAproveitamentoEscola")
                        .call(mapOf("escolaId" to escolaId))
                        .await()

                    @Suppress("UNCHECKED_CAST")
                    val data = resultado.getData() as? Map<String, Any?> ?: emptyMap()
                    parseMapaAproveitamento(data)
                }
            }.onSuccess { resposta ->
                _aproveitamento.value = MapaUiState.Sucesso(resposta)
            }.onFailure { e ->
                val msgErro = context?.getString(R.string.erro_gerar_mapa_aproveitamento) ?: "Erro ao gerar mapa de aproveitamento"
                _aproveitamento.value = MapaUiState.Erro(e.message ?: msgErro)
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseMapaEstatistico(data: Map<String, Any?>): MapaEstatisticoResponse {
        val linhas = (data["linhasPorTurma"] as? List<Map<String, Any?>>) ?: emptyList()
        return MapaEstatisticoResponse(
            escolaNome = data["escolaNome"] as? String ?: "",
            geradoEm = (data["geradoEm"] as? Number)?.toLong() ?: 0L,
            totalAlunos = (data["totalAlunos"] as? Number)?.toInt() ?: 0,
            totalHomens = (data["totalHomens"] as? Number)?.toInt() ?: 0,
            totalMulheres = (data["totalMulheres"] as? Number)?.toInt() ?: 0,
            pdfBase64 = data["pdfBase64"] as? String,
            xlsxBase64 = data["xlsxBase64"] as? String,
            linhasPorTurma = linhas.map { l ->
                @Suppress("UNCHECKED_CAST")
                val idadesRaw = l["idadesGenero"] as? Map<String, Map<String, Any?>> ?: emptyMap()
                val idadesGenero = idadesRaw.mapNotNull { (idadeStr, par) ->
                    val idade = idadeStr.toIntOrNull() ?: return@mapNotNull null
                    idade to ParIdadeGenero(
                        homens = (par["h"] as? Number)?.toInt() ?: 0,
                        mulheres = (par["m"] as? Number)?.toInt() ?: 0
                    )
                }.toMap()

                LinhaEstatisticaTurma(
                    turmaId = l["turmaId"] as? String ?: "",
                    turmaNome = l["turmaNome"] as? String ?: "",
                    classe = l["classe"] as? String ?: "",
                    totalHomens = (l["totalHomens"] as? Number)?.toInt() ?: 0,
                    totalMulheres = (l["totalMulheres"] as? Number)?.toInt() ?: 0,
                    totalAlunos = (l["totalAlunos"] as? Number)?.toInt() ?: 0,
                    idadesGenero = idadesGenero
                )
            }
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseMapaAproveitamento(data: Map<String, Any?>): MapaAproveitamentoResponse {
        val linhas = (data["linhasPorTurma"] as? List<Map<String, Any?>>) ?: emptyList()
        return MapaAproveitamentoResponse(
            escolaNome = data["escolaNome"] as? String ?: "",
            geradoEm = (data["geradoEm"] as? Number)?.toLong() ?: 0L,
            totalAlunos = (data["totalAlunos"] as? Number)?.toInt() ?: 0,
            pdfBase64 = data["pdfBase64"] as? String,
            linhasPorTurma = linhas.map { l ->
                LinhaAproveitamentoTurma(
                    turmaId = l["turmaId"] as? String ?: "",
                    turmaNome = l["turmaNome"] as? String ?: "",
                    classe = l["classe"] as? String ?: "",
                    totalAlunos = (l["totalAlunos"] as? Number)?.toInt() ?: 0,
                    aprovados = (l["aprovados"] as? Number)?.toInt() ?: 0,
                    naoAprovados = (l["naoAprovados"] as? Number)?.toInt() ?: 0,
                    mediaGeral = (l["mediaGeral"] as? Number)?.toDouble(),
                    taxaAproveitamento = (l["taxaAproveitamento"] as? Number)?.toDouble() ?: 0.0
                )
            }
        )
    }
}
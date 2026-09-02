package com.ap.pautaa.escola.mapas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MapaEstatisticoScreen(
    escolaId: String,
    onVoltar: () -> Unit,
    viewModel: MapaViewModel = viewModel()
) {
    val context = LocalContext.current
    val estado by viewModel.estatistico.collectAsState()

    LaunchedEffect(escolaId) {
        viewModel.carregarMapaEstatistico(escolaId)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            val sucesso = estado as? MapaUiState.Sucesso
            if (sucesso?.dados?.pdfBase64 != null) {
                ExtendedFloatingActionButton(
                    text = { Text("Exportar PDF", fontWeight = FontWeight.SemiBold) },
                    icon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                    onClick = {
                        PdfSaver.abrirPdf(
                            context = context,
                            pdfBase64 = sucesso.dados.pdfBase64,
                            nomeArquivo = "mapa_estatistico_${System.currentTimeMillis()}.pdf"
                        )
                    },
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val s = estado) {
                is MapaUiState.Carregando -> CarregandoMapa()
                is MapaUiState.Erro -> ErroMapa(
                    mensagem = s.mensagem,
                    onTentarNovamente = { viewModel.carregarMapaEstatistico(escolaId) }
                )
                is MapaUiState.Sucesso -> ConteudoMapaEstatistico(s.dados)
            }
        }
    }
}

@Composable
private fun ConteudoMapaEstatistico(dados: MapaEstatisticoResponse) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = dados.escolaNome,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (dados.geradoEm > 0) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Gerado em ${
                            SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt")).format(Date(dados.geradoEm))
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            ResumoCards(
                totalAlunos = dados.totalAlunos,
                totalHomens = dados.totalHomens,
                totalMulheres = dados.totalMulheres
            )
        }

        item {
            Text(
                text = "Estatísticas por Turma",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            TabelaEstatisticaPorTurma(dados.linhasPorTurma)
        }

        if (dados.linhasPorTurma.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                ) {
                    Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Nenhuma turma com alunos cadastrados nesta escola.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumoCards(totalAlunos: Int, totalHomens: Int, totalMulheres: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CardResumo(titulo = "Total", valor = totalAlunos.toString(), modifier = Modifier.weight(1f))
        CardResumo(titulo = "Homens", valor = totalHomens.toString(), modifier = Modifier.weight(1f))
        CardResumo(titulo = "Mulheres", valor = totalMulheres.toString(), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun CardResumo(titulo: String, valor: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = valor, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(text = titulo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TabelaEstatisticaPorTurma(linhas: List<LinhaEstatisticaTurma>) {
    val scrollState = rememberScrollState()
    Card(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.horizontalScroll(scrollState)) {
            LinhaCabecalho(listOf("Turma", "Classe", "H", "M", "Total"))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            linhas.forEach { linha ->
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CelulaTexto(linha.turmaNome, largura = 130.dp)
                    CelulaTexto(linha.classe, largura = 65.dp)
                    CelulaTexto(linha.totalHomens.toString(), largura = 40.dp)
                    CelulaTexto(linha.totalMulheres.toString(), largura = 40.dp)
                    CelulaTexto(linha.totalAlunos.toString(), largura = 50.dp, negrito = true)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
private fun LinhaCabecalho(colunas: List<String>) {
    Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val larguras = listOf(130.dp, 65.dp, 40.dp, 40.dp, 50.dp)
        colunas.forEachIndexed { i, texto ->
            Text(
                text = texto,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(larguras.getOrElse(i) { 60.dp })
            )
        }
    }
}

@Composable
private fun CelulaTexto(texto: String, largura: Dp, negrito: Boolean = false) {
    Text(
        text = texto,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (negrito) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier.width(largura)
    )
}

@Composable
private fun CarregandoMapa() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text("Gerando mapa estatístico...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ErroMapa(mensagem: String, onTentarNovamente: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Não foi possível gerar o mapa",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = mensagem,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onTentarNovamente,
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Tentar novamente")
        }
    }
}
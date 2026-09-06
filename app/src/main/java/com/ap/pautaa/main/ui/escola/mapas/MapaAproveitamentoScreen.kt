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
import androidx.compose.material.icons.outlined.Assessment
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MapaAproveitamentoScreen(
    escolaId: String,
    onVoltar: () -> Unit,
    viewModel: MapaViewModel = viewModel()
) {
    val context = LocalContext.current
    val estado by viewModel.aproveitamento.collectAsState()

    LaunchedEffect(escolaId) {
        viewModel.carregarMapaAproveitamento(escolaId)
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
                            nomeArquivo = "mapa_aproveitamento_${System.currentTimeMillis()}.pdf"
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
                is MapaUiState.Carregando -> CarregandoAproveitamento()
                is MapaUiState.Erro -> ErroAproveitamento(
                    mensagem = s.mensagem,
                    onTentarNovamente = { viewModel.carregarMapaAproveitamento(escolaId) }
                )
                is MapaUiState.Sucesso -> ConteudoMapaAproveitamento(s.dados)
            }
        }
    }
}

@Composable
private fun ConteudoMapaAproveitamento(dados: MapaAproveitamentoResponse) {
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
            Surface(
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Assessment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Total de alunos avaliados: ",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "${dados.totalAlunos}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            Text(
                text = "Aproveitamento por Turma",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            TabelaAproveitamentoPorTurma(dados.linhasPorTurma)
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
                            text = "Nenhuma turma com notas lançadas foi encontrada nesta escola.",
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
private fun TabelaAproveitamentoPorTurma(linhas: List<LinhaAproveitamentoTurma>) {
    val scrollState = rememberScrollState()
    val formatoMedia = remember { DecimalFormat("#0.0") }

    Card(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.horizontalScroll(scrollState)) {
            LinhaCabecalhoAproveitamento(
                listOf("Turma", "Classe", "Aprov.", "Não Aprov.", "Média", "Taxa")
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            linhas.forEach { linha ->
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CelulaAproveitamento(linha.turmaNome, largura = 130.dp)
                    CelulaAproveitamento(linha.classe, largura = 65.dp)
                    CelulaAproveitamento(linha.aprovados.toString(), largura = 55.dp)
                    CelulaAproveitamento(linha.naoAprovados.toString(), largura = 80.dp)
                    CelulaAproveitamento(
                        linha.mediaGeral?.let { formatoMedia.format(it) } ?: "—",
                        largura = 55.dp
                    )
                    CelulaAproveitamento(
                        "${formatoMedia.format(linha.taxaAproveitamento)}%",
                        largura = 60.dp,
                        negrito = true
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
private fun LinhaCabecalhoAproveitamento(colunas: List<String>) {
    Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val larguras = listOf(130.dp, 65.dp, 55.dp, 80.dp, 55.dp, 60.dp)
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
private fun CelulaAproveitamento(texto: String, largura: Dp, negrito: Boolean = false) {
    Text(
        text = texto,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (negrito) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier.width(largura)
    )
}

@Composable
private fun CarregandoAproveitamento() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text("Calculando aproveitamento da escola...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ErroAproveitamento(mensagem: String, onTentarNovamente: () -> Unit) {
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
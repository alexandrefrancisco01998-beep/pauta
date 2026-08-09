package com.ap.pautaa.escola.mapas

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Mapa 2 — Mapa de Aproveitamento da escola.
 * Clique independente: chama gerarMapaAproveitamentoEscola no backend,
 * que agrega médias/resultados de todas as turmas e devolve tabela + PDF prontos.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
        topBar = {
            TopAppBar(
                title = { Text("Mapa de Aproveitamento") },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        },
        floatingActionButton = {
            val sucesso = estado as? MapaUiState.Sucesso
            if (sucesso != null && sucesso.dados.pdfBase64 != null) {
                ExtendedFloatingActionButton(
                    text = { Text("Exportar PDF") },
                    icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                    onClick = {
                        abrirPdfAproveitamento(
                            context = context,
                            pdfBase64 = sucesso.dados.pdfBase64!!,
                            nomeArquivo = "mapa_aproveitamento_${System.currentTimeMillis()}.pdf"
                        )
                    }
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = dados.escolaNome,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (dados.geradoEm > 0) {
                Text(
                    text = "Gerado em ${
                        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt")).format(Date(dados.geradoEm))
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Text(
                text = "Total de alunos avaliados: ${dados.totalAlunos}",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        item {
            Text(
                text = "Por turma",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        item {
            TabelaAproveitamentoPorTurma(dados.linhasPorTurma)
        }

        if (dados.linhasPorTurma.isEmpty()) {
            item {
                Text(
                    text = "Nenhuma turma com notas lançadas foi encontrada nesta escola.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 24.dp)
                )
            }
        }
    }
}

@Composable
private fun TabelaAproveitamentoPorTurma(linhas: List<LinhaAproveitamentoTurma>) {
    val scrollState = rememberScrollState()
    val formatoMedia = remember { java.text.DecimalFormat("#0.0") }

    Card {
        Column(modifier = Modifier.horizontalScroll(scrollState)) {
            LinhaCabecalhoAproveitamento(
                listOf("Turma", "Classe", "Aprov.", "Não aprov.", "Média", "Taxa")
            )
            HorizontalDivider()
            linhas.forEach { linha ->
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CelulaAproveitamento(linha.turmaNome, largura = 140.dp)
                    CelulaAproveitamento(linha.classe, largura = 70.dp)
                    CelulaAproveitamento(linha.aprovados.toString(), largura = 60.dp)
                    CelulaAproveitamento(linha.naoAprovados.toString(), largura = 90.dp)
                    CelulaAproveitamento(
                        linha.mediaGeral?.let { formatoMedia.format(it) } ?: "—",
                        largura = 60.dp
                    )
                    CelulaAproveitamento(
                        "${formatoMedia.format(linha.taxaAproveitamento)}%",
                        largura = 60.dp,
                        negrito = true
                    )
                }
                HorizontalDivider()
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
        val larguras = listOf(140.dp, 70.dp, 60.dp, 90.dp, 60.dp, 60.dp)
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
private fun CelulaAproveitamento(texto: String, largura: androidx.compose.ui.unit.Dp, negrito: Boolean = false) {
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
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(12.dp))
        Text("A calcular aproveitamento…", style = MaterialTheme.typography.bodyMedium)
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
        Text(
            text = "Não foi possível gerar o mapa",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = mensagem,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onTentarNovamente) { Text("Tentar novamente") }
    }
}

private fun abrirPdfAproveitamento(context: android.content.Context, pdfBase64: String, nomeArquivo: String) {
    runCatching {
        val uri = PdfSaver.salvarESeUri(context, pdfBase64, nomeArquivo)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Erro ao abrir PDF: ${it.message}", Toast.LENGTH_LONG).show()
    }
}

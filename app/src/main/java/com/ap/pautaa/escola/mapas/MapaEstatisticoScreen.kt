package com.ap.pautaa.escola.mapas

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Mapa 1 — Estatística de Alunos da escola.
 * Clique independente: chama gerarMapaEstatisticoEscola no backend,
 * que agrega todas as turmas e devolve tabela + PDF prontos.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
        topBar = {
            TopAppBar(
                title = { Text("Mapa Estatístico de Alunos") },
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
                        abrirPdf(
                            context = context,
                            pdfBase64 = sucesso.dados.pdfBase64!!,
                            nomeArquivo = "mapa_estatistico_${System.currentTimeMillis()}.pdf"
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
            ResumoCards(
                totalAlunos = dados.totalAlunos,
                totalHomens = dados.totalHomens,
                totalMulheres = dados.totalMulheres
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
            TabelaEstatisticaPorTurma(dados.linhasPorTurma)
        }

        if (dados.linhasPorTurma.isEmpty()) {
            item {
                Text(
                    text = "Nenhuma turma com alunos encontrada nesta escola.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 24.dp)
                )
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
    ElevatedCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = valor, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(text = titulo, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TabelaEstatisticaPorTurma(linhas: List<LinhaEstatisticaTurma>) {
    val scrollState = rememberScrollState()
    Card {
        Column(modifier = Modifier.horizontalScroll(scrollState)) {
            LinhaCabecalho(listOf("Turma", "Classe", "H", "M", "Total"))
            HorizontalDivider()
            linhas.forEach { linha ->
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CelulaTexto(linha.turmaNome, largura = 140.dp)
                    CelulaTexto(linha.classe, largura = 70.dp)
                    CelulaTexto(linha.totalHomens.toString(), largura = 40.dp)
                    CelulaTexto(linha.totalMulheres.toString(), largura = 40.dp)
                    CelulaTexto(linha.totalAlunos.toString(), largura = 50.dp, negrito = true)
                }
                HorizontalDivider()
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
        val larguras = listOf(140.dp, 70.dp, 40.dp, 40.dp, 50.dp)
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
private fun CelulaTexto(texto: String, largura: androidx.compose.ui.unit.Dp, negrito: Boolean = false) {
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
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(12.dp))
        Text("A gerar mapa…", style = MaterialTheme.typography.bodyMedium)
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

private fun abrirPdf(context: android.content.Context, pdfBase64: String, nomeArquivo: String) {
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

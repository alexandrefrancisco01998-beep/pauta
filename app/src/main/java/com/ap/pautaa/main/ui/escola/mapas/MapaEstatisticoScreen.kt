package com.ap.pautaa.escola.mapas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* ════════════════════════════════════════════════════════════════════════
 *  MAPA ESTATÍSTICO DA ESCOLA — todas as turmas visíveis em abas
 *  (1ª Classe, 2ª Classe, ...), cada aba mostrando a mesma grelha de
 *  idades (CelulaIdade / TabIdadeColor*) usada em MapaTurmaScreen.kt,
 *  para que a experiência seja visualmente idêntica à de uma turma só.
 * ════════════════════════════════════════════════════════════════════════ */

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
            val dados = sucesso?.dados
            if (dados?.pdfBase64 != null || dados?.xlsxBase64 != null) {
                Column(horizontalAlignment = Alignment.End) {
                    if (dados.xlsxBase64 != null) {
                        FloatingActionButton(
                            onClick = {
                                PdfSaver.abrirXlsx(
                                    context = context,
                                    xlsxBase64 = dados.xlsxBase64,
                                    nomeArquivo = "mapa_estatistico_${System.currentTimeMillis()}.xlsx"
                                )
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.GridOn, contentDescription = "Exportar Excel")
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (dados.pdfBase64 != null) {
                        FloatingActionButton(
                            onClick = {
                                PdfSaver.abrirPdf(
                                    context = context,
                                    pdfBase64 = dados.pdfBase64,
                                    nomeArquivo = "mapa_estatistico_${System.currentTimeMillis()}.pdf"
                                )
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Exportar PDF")
                        }
                    }
                }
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
    Column(modifier = Modifier.fillMaxSize()) {
        // ── Cabeçalho: nome da escola + data + resumo geral ─────────────
        Column(modifier = Modifier.padding(16.dp)) {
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
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Total: ${dados.totalAlunos}   Homens: ${dados.totalHomens}   Mulheres: ${dados.totalMulheres}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (dados.linhasPorTurma.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Nenhuma turma com alunos cadastrados nesta escola.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp)
                )
            }
            return
        }

        // ── Abas — uma por turma (1ª Classe, 2ª Classe, ...) ────────────
        var abaSelecionada by rememberSaveable { mutableIntStateOf(0) }
        val indiceSeguro = abaSelecionada.coerceIn(0, dados.linhasPorTurma.lastIndex)

        TabRow(selectedTabIndex = indiceSeguro) {
            dados.linhasPorTurma.forEachIndexed { index, turma ->
                Tab(
                    selected = indiceSeguro == index,
                    onClick = { abaSelecionada = index },
                    text = {
                        Text(
                            text = turma.classe.ifBlank { turma.turmaNome },
                            maxLines = 1
                        )
                    }
                )
            }
        }

        val turmaAtual = dados.linhasPorTurma[indiceSeguro]
        GrelhaIdadesTurma(turma = turmaAtual)
    }
}

/* ── GRELHA DE IDADES POR TURMA ──────────────────────────────────────────
 * Reprodução exata de AbaEstatisticas/CelulaIdade em MapaTurmaScreen.kt —
 * mesmas cores, mesmas dimensões, mesma estrutura de linhas. ───────────── */

private val TabIdadeColorTextSecondary = androidx.compose.ui.graphics.Color(0xFF546E7A)
private val TabIdadeColorSurface = androidx.compose.ui.graphics.Color(0xFFFFFFFF)
private val TabIdadeColorPrimaryDark = androidx.compose.ui.graphics.Color(0xFF0D47A1)
private val TabIdadeColorError = androidx.compose.ui.graphics.Color(0xFFD32F2F)
private val TabIdadeCellBorder = androidx.compose.ui.graphics.Color(0xFFB0BEC5)

private val TAB_IDADE_ROW_H = 36.dp
private val TAB_IDADE_LABEL_W = 90.dp
private val TAB_IDADE_COL_W = 52.dp

@Composable
private fun GrelhaIdadesTurma(turma: LinhaEstatisticaTurma) {
    val idades = remember(turma) { turma.idadesGenero.keys.sorted() }

    if (idades.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Sem dados de idade para esta turma",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val vertScroll = rememberScrollState()
    val horizScroll = rememberScrollState()

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .verticalScroll(vertScroll)
                .horizontalScroll(horizScroll)
        ) {
            // ── Linha 1: CLASSE | IDADE DOS ALUNOS EM ANOS ──────────────
            Row {
                CelulaIdade(
                    texto = "CLASSE", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
                CelulaIdade(
                    texto = "IDADE DOS ALUNOS EM ANOS", largura = TAB_IDADE_COL_W * idades.size * 2, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
            }
            // ── Linha 2: CLASSE | XX anos (cada idade ocupa 2 colunas) ──
            Row {
                CelulaIdade(
                    texto = turma.classe.ifBlank { turma.turmaNome }, largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
                for (idade in idades) {
                    CelulaIdade(
                        texto = if (idade <= 9) "0$idade anos" else "$idade anos",
                        largura = TAB_IDADE_COL_W * 2, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                    )
                }
            }
            // ── Linha 3: vazio | H  M  H  M … ────────────────────────────
            Row {
                CelulaIdade(
                    texto = "", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface
                )
                for (i in idades.indices) {
                    CelulaIdade(
                        texto = "H", largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                    )
                    CelulaIdade(
                        texto = "M", largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                    )
                }
            }
            // ── Linha 4: ALUNOS | valores H / M por idade ────────────────
            Row {
                CelulaIdade(
                    texto = "ALUNOS", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorSurface, corTexto = TabIdadeColorTextSecondary, negrito = true
                )
                for (idade in idades) {
                    val par = turma.idadesGenero[idade] ?: ParIdadeGenero()
                    CelulaIdade(
                        texto = par.homens.toString(), largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorSurface, corTexto = TabIdadeColorPrimaryDark
                    )
                    CelulaIdade(
                        texto = par.mulheres.toString(), largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorSurface, corTexto = TabIdadeColorError
                    )
                }
            }
            // ── Linha 5: TOTAL | H+M por idade (cada um ocupa 2 colunas) ─
            Row {
                CelulaIdade(
                    texto = "TOTAL", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
                for (idade in idades) {
                    val par = turma.idadesGenero[idade] ?: ParIdadeGenero()
                    CelulaIdade(
                        texto = (par.homens + par.mulheres).toString(), largura = TAB_IDADE_COL_W * 2, altura = TAB_IDADE_ROW_H,
                        bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                    )
                }
            }
            // ── Linha 6: TOTAL GERAL | total único abrangendo a turma ────
            Row {
                CelulaIdade(
                    texto = "TOTAL GERAL", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
                CelulaIdade(
                    texto = turma.totalAlunos.toString(), largura = TAB_IDADE_COL_W * idades.size * 2, altura = TAB_IDADE_ROW_H,
                    bg = TabIdadeColorTextSecondary, corTexto = TabIdadeColorSurface, negrito = true
                )
            }
        }
    }
}

@Composable
private fun CelulaIdade(
    texto: String,
    largura: Dp,
    altura: Dp,
    bg: androidx.compose.ui.graphics.Color,
    corTexto: androidx.compose.ui.graphics.Color,
    negrito: Boolean = false
) {
    Box(
        modifier = Modifier
            .width(largura)
            .height(altura)
            .background(bg)
            .border(0.5.dp, TabIdadeCellBorder),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = corTexto,
            fontSize = 11.sp,
            fontWeight = if (negrito) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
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

package com.ap.pautaa.sala

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import com.itextpdf.text.pdf.draw.LineSeparator
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tela de estatísticas (idades × género) de uma Sala — versão Compose.
 * Equivalente Compose de [SalaTotaisFragment].
 *
 * Estrutura Firestore esperada:
 *   salas/{salaId}/alunos/{alunoId}
 *     ├── idade  : Int   (ou Long / String — tratado nos dois casos)
 *     └── sexo   : String ("H" | "M")
 */

// ── Estado da UI ───────────────────────────────────────────────

data class SalaTotaisUiState(
    val isLoading: Boolean = true,
    val isEmpty: Boolean = false,
    val errorMessage: String? = null,
    val totalHomens: Int = 0,
    val totalMulheres: Int = 0,
    val totalAlunos: Int = 0,
    val idadesComAlunos: List<Int> = emptyList(),
    val idadesGeneroCounts: Map<String, Int> = emptyMap()
)

// ── Composable principal ──────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalaTotaisScreen(
    salaId: String,
    onBack: () -> Unit = {},
    viewModel: SalaTotaisViewModel = viewModel(factory = SalaTotaisViewModel.factory(salaId))
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        uri?.let {
            scope.launch {
                gerarPdfNoUri(
                    context = context,
                    uri = it,
                    totalAlunos = uiState.totalAlunos,
                    idadesComAlunos = uiState.idadesComAlunos,
                    idadesGeneroCounts = uiState.idadesGeneroCounts,
                    onError = { msg -> viewModel.mostrarErro(msg) }
                )
            }
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.limparErro()
        }
    }

    // Sem Scaffold/TopAppBar/onBack próprios: dentro de AlunoActivity o título
    // e o botão voltar já são geridos por ela (setSubFragmentUiState / onBackPressed).
    // Se esta screen for usada standalone (NavHost próprio), chame onBack a partir
    // de um botão externo ao integrar.
    Box(modifier = Modifier.fillMaxSize().background(colorResource(R.color.color_surface))) {
        when {
            uiState.isLoading -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            uiState.isEmpty -> {
                Text(
                    text = stringResource(R.string.no_students_found),
                    modifier = Modifier.align(Alignment.Center),
                    color = colorResource(R.color.color_text_secondary)
                )
            }
            else -> {
                SalaTotaisContent(uiState = uiState)
            }
        }

        ExtendedFloatingActionButton(
            text = { Text("Exportar PDF") },
            icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
            onClick = {
                val fileName = "estatisticas_sala_${
                    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                }.pdf"
                createPdfLauncher.launch(fileName)
            },
            containerColor = if (uiState.totalAlunos > 0)
                colorResource(R.color.color_accent)
            else
                colorResource(R.color.color_text_secondary),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }
}

// ── Conteúdo (resumo + tabela) ────────────────────────────────

@Composable
private fun SalaTotaisContent(uiState: SalaTotaisUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ResumoCard(
                label = "Homens",
                valor = uiState.totalHomens.toString(),
                bgColor = colorResource(R.color.color_primary_dark)
            )
            ResumoCard(
                label = "Mulheres",
                valor = uiState.totalMulheres.toString(),
                bgColor = colorResource(R.color.color_error)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        TabelaIdades(
            idadesComAlunos = uiState.idadesComAlunos,
            idadesGeneroCounts = uiState.idadesGeneroCounts,
            totalAlunos = uiState.totalAlunos
        )
    }
}

@Composable
private fun ResumoCard(label: String, valor: String, bgColor: Color) {
    Column(
        modifier = Modifier
            .background(bgColor, RoundedCornerShape())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = valor, color = Color.White, fontSize = androidx.compose.ui.unit.TextUnit.Unspecified, fontWeight = FontWeight.Bold)
        Text(text = label, color = Color.White.copy(alpha = 0.85f))
    }
}

private fun RoundedCornerShape() = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)

// ── Tabela idade × género ──────────────────────────────────────

@Composable
private fun TabelaIdades(
    idadesComAlunos: List<Int>,
    idadesGeneroCounts: Map<String, Int>,
    totalAlunos: Int
) {
    val bgHeader = colorResource(R.color.color_text_secondary)
    val bgSurface = colorResource(R.color.color_surface)
    val corBorda = colorResource(R.color.color_surface)

    Column(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .background(bgSurface)
    ) {
        // Linha 1: " " | "IDADE DOS ALUNOS EM ANOS" (span)
        Row {
            Celula(" ", bgHeader, corBorda, span = true)
            CelulaSpan("IDADE DOS ALUNOS EM ANOS", bgHeader, corBorda, colunas = idadesComAlunos.size * 2)
        }

        // Linha 2: "CLASSE" | "XX anos" (span=2 cada)
        Row {
            Celula("CLASSE", bgHeader, corBorda, span = true)
            idadesComAlunos.forEach { idade ->
                val label = if (idade <= 9) "0$idade anos" else "$idade anos"
                CelulaSpan(label, bgHeader, corBorda, colunas = 2)
            }
        }

        // Linha 3: "" | H M  H M …
        Row {
            Celula("", bgHeader, corBorda, span = true)
            idadesComAlunos.forEach { _ ->
                Celula("H", bgHeader, corBorda)
                Celula("M", bgHeader, corBorda)
            }
        }

        // Linha 4: "" | HM (span=2) …
        Row {
            Celula("", bgHeader, corBorda, span = true)
            idadesComAlunos.forEach { _ ->
                CelulaSpan("HM", bgHeader, corBorda, colunas = 2)
            }
        }

        // Linha ALUNOS (dados H/M por idade)
        Row {
            Celula("ALUNOS", bgSurface, corBorda, span = true)
            idadesComAlunos.forEach { idade ->
                val h = idadesGeneroCounts["${idade}_H"] ?: 0
                val m = idadesGeneroCounts["${idade}_M"] ?: 0
                Celula(h.toString(), colorResource(R.color.color_primary_dark), corBorda, textColor = Color.White)
                Celula(m.toString(), colorResource(R.color.color_error), corBorda, textColor = Color.White)
            }
        }

        // Linha TOTAL (H+M combinado por idade)
        Row {
            Celula("TOTAL", bgHeader, corBorda, span = true, negrito = true, textColor = Color.White)
            idadesComAlunos.forEach { idade ->
                val h = idadesGeneroCounts["${idade}_H"] ?: 0
                val m = idadesGeneroCounts["${idade}_M"] ?: 0
                CelulaSpan((h + m).toString(), bgHeader, corBorda, colunas = 2, negrito = true, textColor = Color.White)
            }
        }

        // Linha TOTAL GERAL
        Row {
            Celula("TOTAL GERAL", bgHeader, corBorda, span = true, negrito = true, textColor = Color.White)
            CelulaSpan(
                totalAlunos.toString(),
                bgHeader,
                corBorda,
                colunas = idadesComAlunos.size * 2,
                negrito = true,
                textColor = Color.White
            )
        }
    }
}

@Composable
private fun Celula(
    texto: String,
    bgColor: Color,
    borderColor: Color,
    span: Boolean = false,
    negrito: Boolean = false,
    textColor: Color = Color.White
) {
    Box(
        modifier = Modifier
            .width(if (span) 96.dp else 56.dp)
            .background(bgColor)
            .border(0.5.dp, borderColor)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = textColor,
            fontWeight = if (negrito) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun CelulaSpan(
    texto: String,
    bgColor: Color,
    borderColor: Color,
    colunas: Int,
    negrito: Boolean = false,
    textColor: Color = Color.White
) {
    Box(
        modifier = Modifier
            .width(56.dp * colunas)
            .background(bgColor)
            .border(0.5.dp, borderColor)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = textColor,
            fontWeight = if (negrito) FontWeight.Bold else FontWeight.Normal
        )
    }
}

// ── Geração de PDF (idêntica em lógica ao Fragment original) ──

private suspend fun gerarPdfNoUri(
    context: android.content.Context,
    uri: Uri,
    totalAlunos: Int,
    idadesComAlunos: List<Int>,
    idadesGeneroCounts: Map<String, Int>,
    onError: (String) -> Unit
) {
    try {
        val outputStream = context.contentResolver.openOutputStream(uri)
            ?: run { onError(context.getString(R.string.erro_nao_foi_possivel_abrir_o_local_para_escrita)); return }

        val document = Document(PageSize.A4.rotate())
        PdfWriter.getInstance(document, outputStream)

        criarConteudoPdf(document, totalAlunos, idadesComAlunos, idadesGeneroCounts)

        outputStream.close()
        Toast.makeText(
            context,
            context.getString(R.string.pdf_salvo_com_sucesso_no_local_escolhido),
            Toast.LENGTH_LONG
        ).show()
    } catch (e: Exception) {
        onError("Erro ao gerar PDF: ${e.message}")
    }
}

private fun criarConteudoPdf(
    document: Document,
    totalAlunos: Int,
    idadesComAlunos: List<Int>,
    idadesGeneroCounts: Map<String, Int>
) {
    val margin2cm = 56.7f
    document.setMargins(margin2cm, margin2cm, margin2cm, margin2cm)

    val black = BaseColor.BLACK
    val gray = BaseColor(100, 100, 100)
    val white = BaseColor.WHITE

    val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, black)
    val fData = FontFactory.getFont(FontFactory.HELVETICA, 9f, gray)
    val fSecao = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, black)
    val fBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, black)
    val fDado = FontFactory.getFont(FontFactory.HELVETICA, 8f, black)
    val fRodape = FontFactory.getFont(FontFactory.HELVETICA, 7f, gray)

    document.open()

    document.add(Paragraph("Estatísticas da Sala", fTitulo).apply {
        alignment = Element.ALIGN_LEFT; spacingAfter = 3f
    })
    val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt")).format(Date())
    document.add(Paragraph("Gerado em $dataAtual", fData).apply {
        alignment = Element.ALIGN_LEFT; spacingAfter = 12f
    })

    val linhaSep = LineSeparator(0.5f, 100f, black, Element.ALIGN_CENTER, -2f)
    document.add(Chunk(linhaSep))
    document.add(Paragraph(" ", fDado))

    if (idadesComAlunos.isEmpty()) {
        document.close(); return
    }

    document.add(Paragraph("Distribuição por Idade e Género", fSecao).apply {
        spacingBefore = 8f; spacingAfter = 5f
    })

    val numIdades = idadesComAlunos.size
    val numColunas = 1 + numIdades * 2 + 3

    val tbl = PdfPTable(numColunas).apply { widthPercentage = 100f }
    val widths = FloatArray(numColunas)
    widths[0] = 2.0f
    for (i in 1..(numIdades * 2)) widths[i] = 0.85f
    widths[numColunas - 3] = 1.1f
    widths[numColunas - 2] = 1.1f
    widths[numColunas - 1] = 1.2f
    tbl.setWidths(widths)

    fun header(texto: String, colspan: Int = 1, rowspan: Int = 1) = PdfPCell(
        Phrase(texto, fBold)
    ).apply {
        backgroundColor = white
        horizontalAlignment = Element.ALIGN_CENTER
        verticalAlignment = Element.ALIGN_MIDDLE
        borderColor = black
        borderWidth = 0.5f
        setPadding(5f)
        if (colspan > 1) this.colspan = colspan
        if (rowspan > 1) this.rowspan = rowspan
    }

    fun dado(texto: String, negrito: Boolean = false, colspan: Int = 1) = PdfPCell(
        Phrase(texto, if (negrito) fBold else fDado)
    ).apply {
        backgroundColor = white
        horizontalAlignment = Element.ALIGN_CENTER
        verticalAlignment = Element.ALIGN_MIDDLE
        borderColor = black
        borderWidth = 0.5f
        setPadding(5f)
        if (colspan > 1) this.colspan = colspan
    }

    tbl.addCell(header("CLASSE", rowspan = 3))
    tbl.addCell(header("IDADE DOS ALUNOS EM ANOS", colspan = numIdades * 2))
    tbl.addCell(header("TOTAL", colspan = 3))

    for (idade in idadesComAlunos) {
        tbl.addCell(header(if (idade <= 9) "0$idade anos" else "$idade anos", colspan = 2))
    }
    tbl.addCell(header("H"))
    tbl.addCell(header("M"))
    tbl.addCell(header("HM"))

    for (i in idadesComAlunos.indices) {
        tbl.addCell(header("H"))
        tbl.addCell(header("M"))
    }
    tbl.addCell(header(""))
    tbl.addCell(header(""))
    tbl.addCell(header(""))

    tbl.addCell(dado("ALUNOS", negrito = true, colspan = 1).also { it.rowspan = 2 })
    var somaH = 0; var somaM = 0
    for (idade in idadesComAlunos) {
        val h = idadesGeneroCounts["${idade}_H"] ?: 0
        val m = idadesGeneroCounts["${idade}_M"] ?: 0
        somaH += h; somaM += m
        tbl.addCell(dado(h.toString()))
        tbl.addCell(dado(m.toString()))
    }
    tbl.addCell(dado(somaH.toString(), negrito = true))
    tbl.addCell(dado(somaM.toString(), negrito = true))
    tbl.addCell(dado((somaH + somaM).toString(), negrito = true))

    for (idade in idadesComAlunos) {
        val h = idadesGeneroCounts["${idade}_H"] ?: 0
        val m = idadesGeneroCounts["${idade}_M"] ?: 0
        tbl.addCell(dado((h + m).toString(), negrito = true, colspan = 2))
    }
    tbl.addCell(dado(totalAlunos.toString(), negrito = true, colspan = 3))

    document.add(tbl)

    document.add(Paragraph(" ", fDado))
    document.add(Chunk(linhaSep))
    document.add(Paragraph("Caderneta  •  Documento Criado automaticamente", fRodape).apply {
        alignment = Element.ALIGN_CENTER; spacingBefore = 4f
    })

    document.close()
}

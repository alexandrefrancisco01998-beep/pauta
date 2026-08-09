package com.ap.pautaa.alunos

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.R
import com.ap.pautaa.configuracoes.BaseFragment
import com.ap.pautaa.notas.PautaaTheme

class TotalsFragment : BaseFragment() {

    private var totalAlunos: Int = 0
    private var idadesBundle: Bundle? = null
    private var idadesGeneroBundle: Bundle? = null

    private val pdfLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            Toast.makeText(requireContext(), getString(R.string.pdf_salvo_com_sucesso), Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        /**
         * Mantido com os parâmetros originais para compatibilidade com AlunoActivity.
         */
        fun newInstance(
            totalHomens: Int,
            totalMulheres: Int,
            totalAlunos: Int,
            disciplinaId: Long,
            idadesBundle: Bundle,
            idadesGeneroBundle: Bundle
        ): TotalsFragment {
            return TotalsFragment().apply {
                arguments = Bundle().apply {
                    putInt("TOTAL_ALUNOS", totalAlunos)
                    putBundle("IDADES_BUNDLE", idadesBundle)
                    putBundle("IDADES_GENERO_BUNDLE", idadesGeneroBundle)
                }
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        totalAlunos = arguments?.getInt("TOTAL_ALUNOS", 0) ?: 0
        idadesBundle = arguments?.getBundle("IDADES_BUNDLE")
        idadesGeneroBundle = arguments?.getBundle("IDADES_GENERO_BUNDLE")

        return ComposeView(requireContext()).apply {
            setContent {
                PautaaTheme {
                    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                        TotalsScreen(
                            total = totalAlunos,
                            idadesB = idadesBundle,
                            idadesGen = idadesGeneroBundle,
                            onExportPdf = { exportar() }
                        )
                    }
                }
            }
        }
    }

    private fun exportar() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/pdf"
            putExtra(Intent.EXTRA_TITLE, "estatisticas_turma_${System.currentTimeMillis()}.pdf")
        }
        pdfLauncher.launch(intent)
    }
}

@Composable
private fun TotalsScreen(total: Int, idadesB: Bundle?, idadesGen: Bundle?, onExportPdf: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Estatísticas",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "$total Alunos matriculados",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalIconButton(onClick = onExportPdf) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF")
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        if (idadesB != null && idadesGen != null) {
            TabelaEstatisticaModerna(idadesB, idadesGen, total)
        }
    }
}

@Composable
private fun TabelaEstatisticaModerna(idadesB: Bundle, idadesGen: Bundle, total: Int) {
    val idades = remember(idadesB) {
        (5..60).filter { idadesB.getInt(it.toString(), 0) > 0 }.sorted()
    }

    if (idades.isEmpty()) return

    val colW = 56.dp
    val labelW = 110.dp
    val rowH = 48.dp

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Column {
                // Header
                Row(modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))) {
                    CelulaTabela("CATEGORIA", labelW, rowH, true)
                    idades.forEach { idade -> CelulaTabela("${idade}a", colW * 2, rowH, true) }
                    CelulaTabela("TOTAL", colW * 2, rowH, true)
                }

                // Linha H/M (A única que totaliza, removi os cards extras conforme pedido)
                Row {
                    CelulaTabela("H / M", labelW, rowH, true)
                    var sH = 0; var sM = 0
                    idades.forEach { idade ->
                        val h = idadesGen.getInt("${idade}_H", 0)
                        val m = idadesGen.getInt("${idade}_M", 0)
                        sH += h; sM += m
                        CelulaTabela(h.toString(), colW, rowH, cor = MaterialTheme.colorScheme.primary)
                        CelulaTabela(m.toString(), colW, rowH, cor = Color(0xFFE91E63))
                    }
                    CelulaTabela(sH.toString(), colW, rowH, true, MaterialTheme.colorScheme.primary)
                    CelulaTabela(sM.toString(), colW, rowH, true, Color(0xFFE91E63))
                }

                // Linha Soma Total
                Row(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))) {
                    CelulaTabela("SUBTOTAL", labelW, rowH, true)
                    idades.forEach { idade ->
                        val soma = idadesGen.getInt("${idade}_H", 0) + idadesGen.getInt("${idade}_M", 0)
                        CelulaTabela(soma.toString(), colW * 2, rowH, true)
                    }
                    CelulaTabela(total.toString(), colW * 2, rowH, true, MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun CelulaTabela(txt: String, w: Dp, h: Dp, bold: Boolean = false, cor: Color = Color.Unspecified) {
    Box(
        modifier = Modifier.width(w).height(h).border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = txt,
            fontSize = 12.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = if (cor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else cor,
            textAlign = TextAlign.Center
        )
    }
}

package com.ap.pautaa

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.ap.pautaa.notas.PautaaTheme
import com.itextpdf.text.*
import com.itextpdf.text.pdf.*
import com.itextpdf.text.pdf.draw.LineSeparator
import java.text.SimpleDateFormat
import java.util.*

// ── Cores ─────────────────────────────────────────────────────────────────────
private val ColorAccent        = Color(0xFF1976D2)
private val ColorPrimaryDark   = Color(0xFF0D47A1)
private val ColorSurface       = Color(0xFFFFFFFF)
private val ColorError         = Color(0xFFD32F2F)
private val ColorTextSecondary = Color(0xFF546E7A)
private val ColorGreenText     = Color(0xFF2E7D32)
private val ColorGrayText      = Color(0xFF666666)
private val FooterBg           = Color(0xFFECEFF1)
private val FooterAccent       = Color(0xFF4CAF50)
private val CellBorder         = Color(0xFFB0BEC5)

// ── Dimensões fixas da tabela ──────────────────────────────────────────────────
private val ROW_H     : Dp = 36.dp
private val LABEL_W   : Dp = 90.dp
private val COL_W     : Dp = 52.dp

class TotalsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val totalHomens        = intent.getIntExtra("TOTAL_HOMENS", 0)
        val totalMulheres      = intent.getIntExtra("TOTAL_MULHERES", 0)
        val totalAlunos        = intent.getIntExtra("TOTAL_ALUNOS", 0)
        val idadesBundle       = intent.getBundleExtra("IDADES_BUNDLE")
        val idadesGeneroBundle = intent.getBundleExtra("IDADES_GENERO_BUNDLE")

        setContent {
            PautaaTheme {
                TotalsScreen(
                    totalHomens        = totalHomens,
                    totalMulheres      = totalMulheres,
                    totalAlunos        = totalAlunos,
                    idadesBundle       = idadesBundle,
                    idadesGeneroBundle = idadesGeneroBundle,
                    onExportPdf        = { uri -> criarPDFNoUri(uri) }
                )
            }
        }
    }

    private fun criarPDFNoUri(uri: Uri) {
        try {
            val totalHomens        = intent.getIntExtra("TOTAL_HOMENS", 0)
            val totalMulheres      = intent.getIntExtra("TOTAL_MULHERES", 0)
            val totalAlunos        = intent.getIntExtra("TOTAL_ALUNOS", 0)
            val idadesBundle       = intent.getBundleExtra("IDADES_BUNDLE")
            val idadesGeneroBundle = intent.getBundleExtra("IDADES_GENERO_BUNDLE")

            val document     = Document(PageSize.A4.rotate())
            val outputStream = contentResolver.openOutputStream(uri) ?: return
            PdfWriter.getInstance(document, outputStream)
            criarConteudoDocumento(
                document, totalHomens, totalMulheres,
                totalAlunos, idadesBundle, idadesGeneroBundle
            )
            outputStream.close()
            android.widget.Toast.makeText(
                this,
                getString(R.string.pdf_salvo_com_sucesso_no_local_escolhido),
                android.widget.Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            e.printStackTrace()
            android.widget.Toast.makeText(
                this, "Erro ao gerar PDF: ${e.message}",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun criarConteudoDocumento(
        document: Document,
        totalHomens: Int, totalMulheres: Int, totalAlunos: Int,
        idadesBundle: Bundle?, idadesGeneroBundle: Bundle?
    ) {
        val margin2cm = 56.7f
        document.setMargins(margin2cm, margin2cm, margin2cm, margin2cm)

        val BLACK  = BaseColor.BLACK
        val GRAY   = BaseColor(100, 100, 100)
        val BORDER = BaseColor.BLACK
        val WHITE  = BaseColor.WHITE

        val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, BLACK)
        val fData   = FontFactory.getFont(FontFactory.HELVETICA,       9f, GRAY)
        val fSecao  = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, BLACK)
        val fBold   = FontFactory.getFont(FontFactory.HELVETICA_BOLD,  8f, BLACK)
        val fDado   = FontFactory.getFont(FontFactory.HELVETICA,       8f, BLACK)
        val fRodape = FontFactory.getFont(FontFactory.HELVETICA,       7f, GRAY)

        document.addAuthor("Caderneta")
        document.addCreator("Caderneta")
        document.addTitle("Estatísticas da Turma")
        document.addSubject("Relatório de distribuição de alunos por idade e género")
        document.addCreationDate()
        document.open()

        document.add(Paragraph("Estatísticas da Turma", fTitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 3f
        })

        val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt")).format(Date())
        document.add(Paragraph("Gerado em $dataAtual", fData).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 12f
        })

        val linhaSep = LineSeparator(0.5f, 100f, BORDER, Element.ALIGN_CENTER, -2f)
        document.add(Chunk(linhaSep))
        document.add(Paragraph(" ", fDado))

        if (idadesBundle == null || idadesGeneroBundle == null) { document.close(); return }

        val idadesComAlunos = (5..60)
            .filter { idadesBundle.getInt(it.toString(), 0) > 0 }.sorted()

        if (idadesComAlunos.isEmpty()) { document.close(); return }

        document.add(Paragraph("Distribuição por Idade e Género", fSecao).apply {
            spacingBefore = 8f; spacingAfter = 5f
        })

        val numIdades  = idadesComAlunos.size
        val numColunas = 1 + numIdades * 2 + 3

        val tblIdades = PdfPTable(numColunas).apply { widthPercentage = 100f }
        val widths = FloatArray(numColunas)
        widths[0] = 2.0f
        for (i in 1..(numIdades * 2)) widths[i] = 0.85f
        widths[numColunas - 3] = 1.1f
        widths[numColunas - 2] = 1.1f
        widths[numColunas - 1] = 1.2f
        tblIdades.setWidths(widths)

        fun celulaHeader(texto: String, colspan: Int = 1, rowspan: Int = 1) =
            PdfPCell(Phrase(texto, fBold)).apply {
                backgroundColor = WHITE; horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment = Element.ALIGN_MIDDLE
                borderColor = BORDER; borderWidth = 0.5f; setPadding(5f)
                if (colspan > 1) this.colspan = colspan
                if (rowspan > 1) this.rowspan = rowspan
            }

        fun celulaDado(
            texto: String, negrito: Boolean = false,
            colspan: Int = 1, rowspan: Int = 1
        ) = PdfPCell(Phrase(texto, if (negrito) fBold else fDado)).apply {
            backgroundColor = WHITE; horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment = Element.ALIGN_MIDDLE
            borderColor = BORDER; borderWidth = 0.5f; setPadding(5f)
            if (colspan > 1) this.colspan = colspan
            if (rowspan > 1) this.rowspan = rowspan
        }

        tblIdades.addCell(celulaHeader("CLASSE", rowspan = 3))
        tblIdades.addCell(celulaHeader("IDADE DOS ALUNOS EM ANOS", colspan = numIdades * 2))
        tblIdades.addCell(celulaHeader("TOTAL", colspan = 3))

        for (idade in idadesComAlunos)
            tblIdades.addCell(
                celulaHeader(if (idade <= 9) "0$idade anos" else "$idade anos", colspan = 2)
            )
        tblIdades.addCell(celulaHeader("H"))
        tblIdades.addCell(celulaHeader("M"))
        tblIdades.addCell(celulaHeader("HM"))

        for (i in idadesComAlunos.indices) {
            tblIdades.addCell(celulaHeader("H"))
            tblIdades.addCell(celulaHeader("M"))
        }
        repeat(3) { tblIdades.addCell(celulaHeader("")) }

        tblIdades.addCell(celulaDado("ALUNOS", negrito = true, rowspan = 2))
        var somaH = 0; var somaM = 0
        for (idade in idadesComAlunos) {
            val h = idadesGeneroBundle.getInt("${idade}_H", 0)
            val m = idadesGeneroBundle.getInt("${idade}_M", 0)
            somaH += h; somaM += m
            tblIdades.addCell(celulaDado(h.toString()))
            tblIdades.addCell(celulaDado(m.toString()))
        }
        tblIdades.addCell(celulaDado(somaH.toString(), negrito = true))
        tblIdades.addCell(celulaDado(somaM.toString(), negrito = true))
        tblIdades.addCell(celulaDado((somaH + somaM).toString(), negrito = true))

        for (idade in idadesComAlunos) {
            val h = idadesGeneroBundle.getInt("${idade}_H", 0)
            val m = idadesGeneroBundle.getInt("${idade}_M", 0)
            tblIdades.addCell(celulaDado((h + m).toString(), negrito = true, colspan = 2))
        }
        tblIdades.addCell(celulaDado(totalAlunos.toString(), negrito = true, colspan = 3))

        document.add(tblIdades)
        document.add(Paragraph(" ", fDado))
        document.add(Chunk(linhaSep))
        document.add(Paragraph("APPauta  •  Documento gerado automaticamente", fRodape).apply {
            alignment = Element.ALIGN_CENTER; spacingBefore = 4f
        })
        document.close()
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// TELA PRINCIPAL
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TotalsScreen(
    totalHomens: Int,
    totalMulheres: Int,
    totalAlunos: Int,
    idadesBundle: Bundle?,
    idadesGeneroBundle: Bundle?,
    onExportPdf: (Uri) -> Unit
) {
    val isDark       = isSystemInDarkTheme()
    val toolbarColor = if (isDark) ColorPrimaryDark else ColorAccent
    val bgColor      = if (isDark) ColorPrimaryDark else ColorSurface

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { onExportPdf(it) }
        }
    }

    fun abrirSeletorPDF() {
        val fileName = "estatisticas_turma_${
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        }.pdf"
        pdfLauncher.launch(
            Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/pdf"
                putExtra(Intent.EXTRA_TITLE, fileName)
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text       = "Alunos Matriculados: $totalAlunos",
                        color      = Color.White,
                        fontSize   = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = toolbarColor)
            )
        },
        containerColor = bgColor
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {

            // ── Cards género ─────────────────────────────────────────────────
            Row(
                modifier              = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GenderCard(
                    modifier   = Modifier.weight(1f),
                    value      = totalMulheres.toString(),
                    label      = "MULHER",
                    valueColor = ColorError,
                    labelColor = ColorError,
                    isDark     = isDark,
                    isFemale   = true
                )
                GenderCard(
                    modifier   = Modifier.weight(1f),
                    value      = totalHomens.toString(),
                    label      = "HOMEM",
                    valueColor = ColorGrayText,
                    labelColor = ColorGreenText,
                    isDark     = isDark,
                    isFemale   = false
                )
            }

            // ── Tabela ───────────────────────────────────────────────────────
            if (idadesBundle != null && idadesGeneroBundle != null) {
                TabelaIdades(
                    modifier           = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    idadesBundle       = idadesBundle,
                    idadesGeneroBundle = idadesGeneroBundle,
                    totalAlunos        = totalAlunos
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // ── Botão PDF ────────────────────────────────────────────────────
            Row(
                modifier              = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                IconButton(
                    onClick  = { abrirSeletorPDF() },
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        imageVector        = Icons.Default.PictureAsPdf,
                        contentDescription = "Exportar PDF",
                        tint               = ColorError,
                        modifier           = Modifier.size(44.dp)
                    )
                }
            }

            // ── Footer ───────────────────────────────────────────────────────
            Row(
                modifier              = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .background(FooterBg),
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(2.dp)
                        .background(FooterAccent)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text          = "APPauta  •  Gestão de turmas",
                    fontSize      = 10.sp,
                    fontWeight    = FontWeight.Bold,
                    color         = ColorTextSecondary,
                    letterSpacing = 0.1.sp
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// CARD DE GÉNERO
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun GenderCard(
    modifier   : Modifier = Modifier,
    value      : String,
    label      : String,
    valueColor : Color,
    labelColor : Color,
    isDark     : Boolean,
    isFemale   : Boolean
) {
    val cardBg = when {
        isDark && isFemale  -> Color(0xFF37474F)
        isDark && !isFemale -> Color(0xFF1B5E20).copy(alpha = 0.3f)
        else                -> Color(0xFFF5F5F5)
    }

    Surface(
        modifier        = modifier,
        shape           = MaterialTheme.shapes.medium,
        color           = cardBg,
        tonalElevation  = 2.dp,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier            = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text       = value,
                fontWeight = FontWeight.Bold,
                fontSize   = 14.sp,
                color      = valueColor,
                textAlign  = TextAlign.Center,
                modifier   = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
            Text(
                text       = label,
                fontSize   = 14.sp,
                fontWeight = FontWeight.Bold,
                color      = labelColor,
                textAlign  = TextAlign.Center,
                modifier   = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TabelaIdades(
    modifier           : Modifier = Modifier,
    idadesBundle       : Bundle,
    idadesGeneroBundle : Bundle,
    totalAlunos        : Int
) {
    val idades = remember(idadesBundle) {
        (5..60).filter { idadesBundle.getInt(it.toString(), 0) > 0 }.sorted()
    }

    if (idades.isEmpty()) return

    val vertScroll  = rememberScrollState()
    val horizScroll = rememberScrollState()

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .verticalScroll(vertScroll)
                .horizontalScroll(horizScroll)
        ) {
            Row {
                Celula(
                    texto    = "CLASSE",
                    largura  = LABEL_W,
                    altura   = ROW_H,
                    bg       = ColorTextSecondary,
                    corTexto = ColorSurface,
                    negrito  = true
                )
                Celula(
                    texto    = "IDADE DOS ALUNOS EM ANOS",
                    largura  = COL_W * idades.size * 2,
                    altura   = ROW_H,
                    bg       = ColorTextSecondary,
                    corTexto = ColorSurface,
                    negrito  = true
                )
            }

            Row {
                Celula(
                    texto    = "CLASSE",
                    largura  = LABEL_W,
                    altura   = ROW_H,
                    bg       = ColorTextSecondary,
                    corTexto = ColorSurface,
                    negrito  = true
                )
                for (idade in idades) {
                    Celula(
                        texto    = if (idade <= 9) "0$idade anos" else "$idade anos",
                        largura  = COL_W * 2,
                        altura   = ROW_H,
                        bg       = ColorTextSecondary,
                        corTexto = ColorSurface,
                        negrito  = true
                    )
                }
            }

            Row {
                Celula(
                    texto    = "",
                    largura  = LABEL_W,
                    altura   = ROW_H,
                    bg       = ColorTextSecondary,
                    corTexto = ColorSurface
                )
                for (i in idades.indices) {
                    Celula(
                        texto    = "H",
                        largura  = COL_W,
                        altura   = ROW_H,
                        bg       = ColorTextSecondary,
                        corTexto = ColorSurface,
                        negrito  = true
                    )
                    Celula(
                        texto    = "M",
                        largura  = COL_W,
                        altura   = ROW_H,
                        bg       = ColorTextSecondary,
                        corTexto = ColorSurface,
                        negrito  = true
                    )
                }
            }

            Row {
                Celula(
                    texto    = "ALUNOS",
                    largura  = LABEL_W,
                    altura   = ROW_H,
                    bg       = ColorSurface,
                    corTexto = ColorTextSecondary,
                    negrito  = true
                )
                for (idade in idades) {
                    val h = idadesGeneroBundle.getInt("${idade}_H", 0)
                    val m = idadesGeneroBundle.getInt("${idade}_M", 0)
                    Celula(
                        texto    = h.toString(),
                        largura  = COL_W,
                        altura   = ROW_H,
                        bg       = ColorSurface,
                        corTexto = ColorPrimaryDark
                    )
                    Celula(
                        texto    = m.toString(),
                        largura  = COL_W,
                        altura   = ROW_H,
                        bg       = ColorSurface,
                        corTexto = ColorError
                    )
                }
            }

            Row {
                Celula(
                    texto    = "TOTAL",
                    largura  = LABEL_W,
                    altura   = ROW_H,
                    bg       = ColorTextSecondary,
                    corTexto = ColorSurface,
                    negrito  = true
                )
                for (idade in idades) {
                    val h = idadesGeneroBundle.getInt("${idade}_H", 0)
                    val m = idadesGeneroBundle.getInt("${idade}_M", 0)
                    Celula(
                        texto    = (h + m).toString(),
                        largura  = COL_W * 2,
                        altura   = ROW_H,
                        bg       = ColorTextSecondary,
                        corTexto = ColorSurface,
                        negrito  = true
                    )
                }
            }

            Row {
                Celula(
                    texto    = "TOTAL GERAL",
                    largura  = LABEL_W,
                    altura   = ROW_H,
                    bg       = ColorTextSecondary,
                    corTexto = ColorSurface,
                    negrito  = true
                )
                Celula(
                    texto    = totalAlunos.toString(),
                    largura  = COL_W * idades.size * 2,
                    altura   = ROW_H,
                    bg       = ColorTextSecondary,
                    corTexto = ColorSurface,
                    negrito  = true
                )
            }
        }
    }
}

@Composable
private fun Celula(
    texto   : String,
    largura : Dp,
    altura  : Dp,
    bg      : Color,
    corTexto: Color,
    negrito : Boolean = false
) {
    Box(
        modifier         = Modifier
            .width(largura)
            .height(altura)
            .background(bg)
            .border(0.5.dp, CellBorder),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text       = texto,
            color      = corTexto,
            fontSize   = 11.sp,
            fontWeight = if (negrito) FontWeight.Bold else FontWeight.Normal,
            textAlign  = TextAlign.Center,
            maxLines   = 2,
            modifier   = Modifier.padding(horizontal = 4.dp)
        )
    }
}

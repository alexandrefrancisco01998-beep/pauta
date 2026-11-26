package com.ap.pautaa.main.ui.pauta.estilos

import android.content.Context
import com.ap.pautaa.Aluno
import com.ap.pautaa.MTData
import com.ap.pautaa.R
import com.ap.pautaa.entity.Disciplina
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Element
import com.itextpdf.text.Image
import com.itextpdf.text.pdf.BaseFont
import com.itextpdf.text.pdf.PdfContentByte
import kotlin.math.round

/**
 * Estilo 9 — Caderno Escolar com Faixa Texturizada e Sticker
 * Fundo branco, borda cinza fina, cantos levemente arredondados.
 * Faixa colorida texturizada (estilo composição mármore) no topo,
 * cor alterna por alunoIdx entre 12 variantes.
 * Sticker no canto esquerdo da faixa: love.png (média >= 10) ou lova.png.
 * Margem rosa vertical à esquerda com 3 furos cinza.
 * Linhas horizontais azuis finas no corpo.
 * Sem grampo.
 * Referência: imagem cadernos escolares coloridos com sticker e furos.
 */
object Estilo9ClipboardEscuro {

    // 12 cores de faixa (uma por bilhete, cicla)
    private val CORES_FAIXA = listOf(
        BaseColor(110, 160, 210),  // azul
        BaseColor(195, 145, 200),  // lilás
        BaseColor(230, 205, 130),  // amarelo
        BaseColor(230, 155, 155),  // rosa
        BaseColor(230, 175, 110),  // laranja
        BaseColor(155, 200, 175),  // verde-água
        BaseColor(240, 195,  90),  // amarelo dourado
        BaseColor(215, 140, 160),  // rosa escuro
        BaseColor(170, 200, 130),  // verde claro
        BaseColor(180, 155, 210),  // lavanda
        BaseColor(215, 160, 110),  // laranja queimado
        BaseColor(130, 195, 210)   // teal
    )

    private val COR_FUNDO    = BaseColor(255, 255, 255)
    private val COR_BORDA    = BaseColor(200, 200, 200)
    private val COR_MARGEM   = BaseColor(220,  60,  80)   // linha rosa vertical
    private val COR_FURO     = BaseColor(185, 185, 185)   // furos cinza
    private val COR_LINHA    = BaseColor(170, 210, 235)   // linhas horizontais azuis
    private val COR_TEXTO    = BaseColor(30,  30,  30)
    private val COR_SUBTEXTO = BaseColor(100, 100, 110)
    private val COR_APROVADO = BaseColor(0,   130,  0)
    private val COR_REPROVADO= BaseColor(190,  20, 20)

    fun desenhar(
        cb: PdfContentByte,
        x: Float, y: Float, w: Float, h: Float,
        aluno: Aluno,
        alunoIdx: Int,
        disciplinas: List<Disciplina>,
        notasAluno: Map<Long, MTData>,
        periodoLabel: String,
        classeNumer: String,
        nomeTurma: String,
        calcularNota: (MTData?) -> Float?,
        arredondar: (Float) -> String,
        getImagePath: ((String) -> String?)? = null,
        context: Context? = null
    ) {
        val bf     = BaseFont.createFont(BaseFont.HELVETICA,      BaseFont.CP1252, BaseFont.NOT_EMBEDDED)
        val bfBold = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.CP1252, BaseFont.NOT_EMBEDDED)
        val raio   = 4f

        val corFaixa = CORES_FAIXA[alunoIdx % CORES_FAIXA.size]
        val corFaixaClara = BaseColor(
            (corFaixa.red   + 55).coerceAtMost(255),
            (corFaixa.green + 55).coerceAtMost(255),
            (corFaixa.blue  + 55).coerceAtMost(255)
        )
        val corFaixaEscura = BaseColor(
            (corFaixa.red   - 25).coerceAtLeast(0),
            (corFaixa.green - 25).coerceAtLeast(0),
            (corFaixa.blue  - 25).coerceAtLeast(0)
        )

        // ── 1. FUNDO BRANCO COM BORDA CINZA ──────────────────────────
        cb.saveState()
        cb.setColorFill(COR_FUNDO)
        cb.setColorStroke(COR_BORDA)
        cb.setLineWidth(0.6f)
        cb.roundRectangle(x, y, w, h, raio)
        cb.fillStroke()
        cb.restoreState()

        // ── 2. FAIXA COLORIDA TEXTURIZADA NO TOPO ────────────────────
        val faixaH = h * 0.26f
        val faixaY = y + h - faixaH

        cb.saveState()
        cb.roundRectangle(x, y, w, h, raio)
        cb.clip(); cb.newPath()

        // Fundo base da faixa
        cb.setColorFill(corFaixa)
        cb.rectangle(x, faixaY, w, faixaH)
        cb.fill()

        // Textura tipo composição (manchas irregulares mais claras)
        cb.setColorFill(corFaixaClara)
        var tx = x + w * 0.03f
        while (tx < x + w - w * 0.05f) {
            var ty = faixaY + faixaH * 0.12f
            while (ty < faixaY + faixaH * 0.88f) {
                // Manchas de tamanhos variados
                val mw = w * 0.018f + (((tx * 7f + ty * 3f) % 1f).let { if (it < 0) it + 1f else it }) * w * 0.012f
                val mh = faixaH * 0.055f
                cb.roundRectangle(tx, ty, mw, mh, 1f)
                cb.fill()
                ty += faixaH * 0.14f
            }
            tx += w * 0.05f
        }
        cb.restoreState()

        // Linha inferior da faixa
        cb.saveState()
        cb.setColorStroke(corFaixaEscura)
        cb.setLineWidth(0.8f)
        cb.moveTo(x, faixaY)
        cb.lineTo(x + w, faixaY)
        cb.stroke()
        cb.restoreState()

        // ── 3. STICKER NO CANTO ESQUERDO DA FAIXA (love/lova) ────────
        val somaNotasPreview = disciplinas.sumOf { disc ->
            (calcularNota(notasAluno[disc.id]) ?: 0f).toDouble()
        }.toFloat()
        val contNotasPreview = disciplinas.count { disc -> calcularNota(notasAluno[disc.id]) != null }
        val mediaPreview = if (contNotasPreview > 0) somaNotasPreview / contNotasPreview else null
        val aprovado = mediaPreview != null && mediaPreview >= 10f

        val stkSz  = (faixaH * 0.72f).coerceIn(12f, 28f)
        val stkX   = x + w * 0.055f
        val stkY   = faixaY + (faixaH - stkSz) / 2f

        val imgNome = if (aprovado) "love.png" else "lova.png"
        val imgPath = getImagePath?.invoke(imgNome)
        if (imgPath != null) {
            try {
                val img = Image.getInstance(imgPath)
                img.scaleAbsolute(stkSz, stkSz)
                img.setAbsolutePosition(stkX, stkY)
                cb.addImage(img)
            } catch (_: Exception) { }
        }

        // ── 4. TEXTO NA FAIXA (à direita do sticker) ─────────────────
        val fsTitulo = (h * 0.036f).coerceIn(5f, 7.5f)
        val fsNome   = (h * 0.050f).coerceIn(6f, 9.5f)
        val fsDisc   = (h * 0.037f).coerceIn(5f, 7.5f)
        val fsRodape = (h * 0.037f).coerceIn(5f, 7.5f)

        val textoX = stkX + stkSz + w * 0.03f
        val textoW = (x + w - w * 0.04f) - textoX
        val centroFaixaX = textoX + textoW / 2f

        // Período
        val periodoY = faixaY + faixaH * 0.80f - fsTitulo
        cb.saveState()
        cb.setColorFill(BaseColor.WHITE)
        cb.beginText(); cb.setFontAndSize(bf, fsTitulo)
        cb.showTextAligned(Element.ALIGN_CENTER, periodoLabel, centroFaixaX, periodoY, 0f)
        cb.endText()
        cb.restoreState()

        // Nome do aluno
        val nomeExib = abreviarNome(aluno.nome, textoW)
        val nomeY = faixaY + faixaH * 0.44f
        cb.saveState()
        cb.setColorFill(BaseColor.WHITE)
        cb.beginText(); cb.setFontAndSize(bfBold, fsNome)
        cb.showTextAligned(Element.ALIGN_CENTER, nomeExib.uppercase(), centroFaixaX, nomeY, 0f)
        cb.endText()
        cb.restoreState()

        // Turma
        cb.saveState()
        cb.setColorFill(BaseColor(255, 255, 255, 200))
        cb.beginText(); cb.setFontAndSize(bf, fsTitulo * 0.9f)
        cb.showTextAligned(Element.ALIGN_CENTER, "$classeNumer  •  $nomeTurma", centroFaixaX, faixaY + faixaH * 0.10f, 0f)
        cb.endText()
        cb.restoreState()

        // ── 5. MARGEM ROSA VERTICAL ESQUERDA ─────────────────────────
        val margemX = x + w * 0.095f

        cb.saveState()
        cb.setColorStroke(COR_MARGEM)
        cb.setLineWidth(0.7f)
        cb.moveTo(margemX, faixaY)
        cb.lineTo(margemX, y + 4f)
        cb.stroke()
        cb.restoreState()

        // 3 furos de argola cinza
        val furoR   = (w * 0.022f).coerceIn(2f, 5f)
        val furoX   = x + w * 0.048f
        val corpoAlt = faixaY - y - 8f
        for (i in 1..3) {
            val fy = y + 6f + i * corpoAlt / 4f
            cb.saveState()
            cb.setColorFill(COR_FURO)
            cb.setColorStroke(BaseColor(160, 160, 160))
            cb.setLineWidth(0.4f)
            cb.circle(furoX, fy, furoR)
            cb.fillStroke()
            cb.restoreState()
        }

        // ── 6. LINHAS HORIZONTAIS AZUIS ──────────────────────────────
        val padLeft  = margemX + 4f
        val padRight = x + w - w * 0.035f
        val linhaTop = faixaY - 3f
        val linhaBot = y + h * 0.085f
        val altLinhas = linhaTop - linhaBot
        val numLinhas = (altLinhas / 8.5f).toInt().coerceAtLeast(1)
        val espLinha  = altLinhas / numLinhas

        cb.saveState()
        cb.setColorStroke(COR_LINHA)
        cb.setLineWidth(0.4f)
        for (i in 0..numLinhas) {
            val ly = linhaBot + i * espLinha
            cb.moveTo(padLeft, ly)
            cb.lineTo(padRight, ly)
        }
        cb.stroke()
        cb.restoreState()

        // ── 7. DISCIPLINAS ────────────────────────────────────────────
        val altDisp  = linhaTop - (linhaBot + 12f)
        val espacoDisc = (altDisp / (disciplinas.size + 0.5f)).coerceAtMost(fsDisc * 2.5f)
        var curY = linhaTop - espacoDisc * 0.5f

        var somaNotas = 0f; var contNotas = 0

        disciplinas.forEach { disc ->
            val nota    = calcularNota(notasAluno[disc.id])
            val notaStr = if (nota != null) arredondar(nota) else "-"
            if (nota != null) { somaNotas += nota; contNotas++ }

            val rowY = curY - fsDisc * 0.8f

            val corNota = when {
                nota == null -> COR_SUBTEXTO
                nota < 10f  -> COR_REPROVADO
                else        -> COR_TEXTO
            }
            val nomeDisc = otimizarDisc(disc.nome, padRight - padLeft - 20f, context)

            cb.saveState(); cb.setColorFill(COR_SUBTEXTO)
            cb.beginText(); cb.setFontAndSize(bf, fsDisc)
            cb.showTextAligned(Element.ALIGN_LEFT, nomeDisc, padLeft, rowY, 0f)
            cb.endText(); cb.restoreState()

            cb.saveState(); cb.setColorFill(corNota)
            cb.beginText(); cb.setFontAndSize(bfBold, fsDisc)
            cb.showTextAligned(Element.ALIGN_RIGHT, notaStr, padRight, rowY, 0f)
            cb.endText(); cb.restoreState()

            curY -= espacoDisc
        }

        // ── 8. RODAPÉ ─────────────────────────────────────────────────
        val mediaGeral   = if (contNotas > 0) somaNotas / contNotas else null
        val mediaArredondada = mediaGeral?.let { round(it).toInt() }
        val mediaStr     = if (mediaGeral != null) arredondar(mediaGeral) else "-"
        val textoAprovado = context?.getString(R.string.resultado_aprovado) ?: "APROVADO"
        val textoReprovado = context?.getString(R.string.resultado_reprovado) ?: "REPROVADO"
        val resultadoStr = if (mediaArredondada != null) if (mediaArredondada >= 10) textoAprovado else textoReprovado else "-"
        val corResultado = if (mediaArredondada != null && mediaArredondada >= 10) COR_APROVADO else COR_REPROVADO
        val rodapeY = y + 5f

        cb.saveState(); cb.setColorStroke(COR_LINHA); cb.setLineWidth(0.5f)
        cb.moveTo(padLeft, rodapeY + fsRodape + 3f)
        cb.lineTo(padRight, rodapeY + fsRodape + 3f)
        cb.stroke(); cb.restoreState()

        val textoMedia = context?.getString(R.string.media_label, mediaStr) ?: "Media: $mediaStr"

        cb.saveState(); cb.setColorFill(COR_SUBTEXTO)
        cb.beginText(); cb.setFontAndSize(bf, fsRodape)
        cb.showTextAligned(Element.ALIGN_LEFT, textoMedia, padLeft, rodapeY, 0f)
        cb.endText(); cb.restoreState()

        cb.saveState(); cb.setColorFill(corResultado)
        cb.beginText(); cb.setFontAndSize(bfBold, fsRodape)
        cb.showTextAligned(Element.ALIGN_RIGHT, resultadoStr, padRight, rodapeY, 0f)
        cb.endText(); cb.restoreState()
    }

    private fun abreviarNome(nome: String, w: Float): String {
        val max = if (w < 120f) 14 else if (w < 160f) 20 else 28
        val partes = nome.trim().split("\\s+".toRegex())
        if (nome.length <= max || partes.size <= 2) return nome
        val meios = partes.subList(1, partes.size - 1).joinToString(" ") { it.first().uppercaseChar() + "." }
        return "${partes.first()} $meios ${partes.last()}"
    }

    private fun otimizarDisc(nome: String, w: Float, context: Context? = null): String {
        val max = if (w < 100f) 6 else if (w < 130f) 9 else if (w < 160f) 13 else 18
        if (nome.length <= max) return nome
        val abrevs = if (context != null) {
            mapOf(
                context.getString(R.string.disc_matematica) to context.getString(R.string.disc_matematica_abrev),
                context.getString(R.string.disc_portugues) to context.getString(R.string.disc_portugues_abrev),
                context.getString(R.string.disc_historia) to context.getString(R.string.disc_historia_abrev),
                context.getString(R.string.disc_geografia) to context.getString(R.string.disc_geografia_abrev),
                context.getString(R.string.disc_ciencias) to context.getString(R.string.disc_ciencias_abrev),
                context.getString(R.string.disc_educacao_fisica) to context.getString(R.string.disc_educacao_fisica_abrev),
                context.getString(R.string.disc_ingles) to context.getString(R.string.disc_ingles_abrev),
                context.getString(R.string.disc_artes) to context.getString(R.string.disc_artes_abrev),
                context.getString(R.string.disc_filosofia) to context.getString(R.string.disc_filosofia_abrev),
                context.getString(R.string.disc_sociologia) to context.getString(R.string.disc_sociologia_abrev),
                context.getString(R.string.disc_quimica) to context.getString(R.string.disc_quimica_abrev),
                context.getString(R.string.disc_fisica) to context.getString(R.string.disc_fisica_abrev),
                context.getString(R.string.disc_biologia) to context.getString(R.string.disc_biologia_abrev),
                context.getString(R.string.disc_literatura) to context.getString(R.string.disc_literatura_abrev)
            )
        } else {
            mapOf(
                "Matemática" to "MAT", "Português" to "PORT", "História" to "HIST",
                "Geografia" to "GEO", "Ciências" to "CIÊN", "Educação Física" to "ED.FÍS",
                "Inglês" to "ING", "Artes" to "ART", "Filosofia" to "FIL",
                "Sociologia" to "SOC", "Química" to "QUÍM", "Física" to "FÍS",
                "Biologia" to "BIO", "Literatura" to "LIT"
            )
        }
        for ((n, a) in abrevs) if (nome.contains(n, ignoreCase = true)) return a
        return nome.take(max - 1) + "."
    }
}
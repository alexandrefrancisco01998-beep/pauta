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
import kotlin.math.*

/**
 * Estilo 2 — Cartão Rosa com Borda Festonada e Loba
 */
object Estilo1ClipboardVerde {

    private val COR_FUNDO        = BaseColor(245, 185, 210)
    private val COR_BORDA_FESTON = BaseColor(195,  90, 140)
    private val COR_LINHA        = BaseColor(195,  90, 140)
    private val COR_TEXTO        = BaseColor(120,  30,  80)
    private val COR_SUBTEXTO     = BaseColor(160,  60, 110)
    private val COR_APROVADO     = BaseColor(  0, 130,   0)
    private val COR_REPROVADO    = BaseColor(180,   0,   0)
    private val COR_TRACEJADO    = BaseColor(160, 160, 160)

    private var imgLobaFeliz:  Image? = null
    private var imgLobaTriste: Image? = null

    fun preCarregarImagens(context: Context) {
        try {
            context.assets.open("estilos/loba_feliz.png").use { stream ->
                imgLobaFeliz = Image.getInstance(stream.readBytes())
            }
        } catch (_: Exception) {}

        try {
            context.assets.open("estilos/loba_triste.png").use { stream ->
                imgLobaTriste = Image.getInstance(stream.readBytes())
            }
        } catch (_: Exception) {}
    }

    fun desenharLinhasCorte(
        cb: PdfContentByte,
        pageW: Float, pageH: Float,
        offX: Float,  offY: Float,
        cols: Int,    rows: Int,
        cardW: Float, cardH: Float,
        gapX: Float,  gapY: Float
    ) {
        cb.saveState()
        cb.setColorStroke(COR_TRACEJADO)
        cb.setLineWidth(0.5f)
        cb.setLineDash(4f, 3f, 0f)

        val totalW = cols * cardW + (cols - 1) * gapX
        val totalH = rows * cardH + (rows - 1) * gapY

        for (c in 1 until cols) {
            val lineX = offX + c * cardW + (c - 0.5f) * gapX
            cb.moveTo(lineX, offY)
            cb.lineTo(lineX, offY + totalH)
        }

        for (r in 1 until rows) {
            val lineY = offY + r * cardH + (r - 0.5f) * gapY
            cb.moveTo(offX, lineY)
            cb.lineTo(offX + totalW, lineY)
        }

        cb.stroke()
        cb.restoreState()

        val bf = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED)
        val fsTesoura = 6f
        cb.saveState()
        cb.setColorFill(COR_TRACEJADO)

        for (c in 1 until cols) {
            val lineX = offX + c * cardW + (c - 0.5f) * gapX
            cb.beginText()
            cb.setFontAndSize(bf, fsTesoura)
            cb.showTextAligned(Element.ALIGN_CENTER, "\u2702", lineX, offY + totalH + 2f, 90f)
            cb.endText()
        }
        for (r in 1 until rows) {
            val lineY = offY + r * cardH + (r - 0.5f) * gapY
            cb.beginText()
            cb.setFontAndSize(bf, fsTesoura)
            cb.showTextAligned(Element.ALIGN_LEFT, "\u2702", offX - fsTesoura, lineY - fsTesoura * 0.3f, 0f)
            cb.endText()
        }
        cb.restoreState()
    }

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
        context: Context? = null
    ) {
        val bf     = BaseFont.createFont(BaseFont.HELVETICA,      BaseFont.CP1252, BaseFont.NOT_EMBEDDED)
        val bfBold = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.CP1252, BaseFont.NOT_EMBEDDED)

        var somaNotas = 0f; var contNotas = 0
        disciplinas.forEach { disc ->
            val nota = calcularNota(notasAluno[disc.id])
            if (nota != null) { somaNotas += nota; contNotas++ }
        }
        val mediaGeral = if (contNotas > 0) somaNotas / contNotas else null
        val aprovado   = mediaGeral != null && mediaGeral >= 10f

        cb.saveState()
        cb.setColorFill(COR_FUNDO)
        cb.roundRectangle(x, y, w, h, 8f)
        cb.fill()
        cb.restoreState()

        desenharBordaFestonada(cb, x, y, w, h)

        val imgSize = (h * 0.13f).coerceIn(14f, 26f)
        val imgX    = x + (w - imgSize) / 2f
        val imgY    = y + h - imgSize * 1.55f

        val imgLoba = if (aprovado) imgLobaFeliz else imgLobaTriste
        if (imgLoba != null) {
            cb.saveState()
            imgLoba.scaleAbsolute(imgSize, imgSize)
            imgLoba.setAbsolutePosition(imgX, imgY)
            cb.addImage(imgLoba)
            cb.restoreState()
        } else {
            desenharCoracaoFallback(cb, x + w / 2f, imgY + imgSize / 2f, imgSize * 0.45f, aprovado)
        }

        val padH     = w * 0.09f
        val contentX = x + padH
        val contentW = w - padH * 2f

        val fsTitulo = 12f
        val fsNome   = 12f
        val fsDisc   = 12f
        val fsRodape = 12f

        var curY = imgY - fsNome * 0.4f

        val nomeExib = abreviarNome(aluno.nome, contentW)
        cb.saveState()
        cb.setColorFill(COR_TEXTO)
        cb.beginText()
        cb.setFontAndSize(bfBold, fsNome)
        cb.showTextAligned(Element.ALIGN_CENTER, nomeExib.uppercase(), x + w / 2f, curY, 0f)
        cb.endText()
        cb.restoreState()

        curY -= fsNome * 0.35f
        desenharLinhaH(cb, contentX, contentX + contentW, curY, COR_BORDA_FESTON, 0.6f)

        curY -= fsTitulo * 1.3f
        cb.saveState()
        cb.setColorFill(COR_SUBTEXTO)
        cb.beginText()
        cb.setFontAndSize(bfBold, fsTitulo)
        cb.showTextAligned(Element.ALIGN_CENTER,
            "$classeNumer  •  $nomeTurma  •  $periodoLabel", x + w / 2f, curY, 0f)
        cb.endText()
        cb.restoreState()

        curY -= fsTitulo * 0.6f

        val alturaDisp = curY - (y + 14f)
        val espacoDisc = (alturaDisp / (disciplinas.size + 1f)).coerceAtMost(fsDisc * 2.4f)
        curY -= espacoDisc * 0.4f

        somaNotas = 0f; contNotas = 0

        disciplinas.forEach { disc ->
            val nota    = calcularNota(notasAluno[disc.id])
            val notaStr = if (nota != null) arredondar(nota) else "-"
            if (nota != null) { somaNotas += nota; contNotas++ }

            val corNota = when {
                nota == null -> COR_SUBTEXTO
                nota < 10f   -> COR_REPROVADO
                else         -> COR_TEXTO
            }
            val nomeDisc = otimizarDisc(disc.nome, contentW, context)

            cb.saveState()
            cb.setColorFill(COR_SUBTEXTO)
            cb.beginText(); cb.setFontAndSize(bfBold, fsDisc)
            cb.showTextAligned(Element.ALIGN_LEFT, nomeDisc, contentX, curY, 0f)
            cb.endText()
            cb.restoreState()

            cb.saveState()
            cb.setColorFill(corNota)
            cb.beginText(); cb.setFontAndSize(bfBold, fsDisc)
            cb.showTextAligned(Element.ALIGN_RIGHT, notaStr, contentX + contentW, curY, 0f)
            cb.endText()
            cb.restoreState()

            desenharPontilhado(cb, bf, bfBold, nomeDisc, notaStr, fsDisc,
                contentX, contentW, curY, COR_LINHA)
            desenharLinhaH(cb, contentX, contentX + contentW,
                curY - fsDisc * 0.35f, COR_LINHA, 0.25f)

            curY -= espacoDisc
        }

        val mediaFinal   = if (contNotas > 0) somaNotas / contNotas else null
        val mediaArredondada = mediaFinal?.let { round(it).toInt() }
        val mediaStr     = if (mediaFinal != null) arredondar(mediaFinal) else "-"
        val textoAprovado = context?.getString(R.string.resultado_aprovado) ?: "APROVADO"
        val textoReprovado = context?.getString(R.string.resultado_reprovado) ?: "REPROVADO"

        val resultadoStr = if (aluno.statusSaida == "saiu" || aluno.motivoSaida.isNotBlank()) {
            val motivo = aluno.motivoSaida.lowercase().trim()
            when {
                motivo.contains("transfer") -> "TRANSFERIDO"
                motivo.contains("desist")   -> "DESISTIDO"
                motivo.contains("falec")    -> "FALECIDO"
                motivo.isNotEmpty()         -> aluno.motivoSaida.uppercase()
                else                        -> "DESISTIDO"
            }
        } else if (mediaArredondada != null) {
            if (mediaArredondada >= 10) textoAprovado else textoReprovado
        } else {
            "-"
        }
        val corResultado = if (resultadoStr == textoAprovado) COR_APROVADO else COR_REPROVADO
        val rodapeY      = y + 5f

        desenharLinhaH(cb, contentX, contentX + contentW, rodapeY + fsRodape + 4f, COR_BORDA_FESTON, 0.6f)

        val textoMedia = context?.getString(R.string.media_com_acento_label, mediaStr) ?: "Média: $mediaStr"

        cb.saveState()
        cb.setColorFill(COR_SUBTEXTO)
        cb.beginText(); cb.setFontAndSize(bf, fsRodape)
        cb.showTextAligned(Element.ALIGN_LEFT, textoMedia, contentX, rodapeY, 0f)
        cb.endText()
        cb.restoreState()

        cb.saveState()
        cb.setColorFill(corResultado)
        cb.beginText(); cb.setFontAndSize(bfBold, fsRodape)
        cb.showTextAligned(Element.ALIGN_RIGHT, resultadoStr, contentX + contentW, rodapeY, 0f)
        cb.endText()
        cb.restoreState()
    }

    private fun desenharBordaFestonada(cb: PdfContentByte, x: Float, y: Float, w: Float, h: Float) {
        val r  = 4.5f
        val d  = r * 2f
        cb.saveState()
        cb.setColorStroke(COR_BORDA_FESTON)
        cb.setLineWidth(1.0f)

        val nH = ((w - 2 * r) / d).roundToInt().coerceAtLeast(2)
        val sH = (w - 2 * r) / nH
        val nV = ((h - 2 * r) / d).roundToInt().coerceAtLeast(2)
        val sV = (h - 2 * r) / nV

        for (i in 0..nH) {
            arcoFeston(cb, x + r + i * sH, y + h, r, "cima")
            arcoFeston(cb, x + r + i * sH, y,     r, "baixo")
        }
        for (i in 0..nV) {
            arcoFeston(cb, x,     y + r + i * sV, r, "esquerda")
            arcoFeston(cb, x + w, y + r + i * sV, r, "direita")
        }
        cb.stroke()
        cb.restoreState()
    }

    private fun arcoFeston(cb: PdfContentByte, cx: Float, cy: Float, r: Float, dir: String) {
        val k = 0.5523f * r
        when (dir) {
            "cima"     -> { cb.moveTo(cx-r,cy); cb.curveTo(cx-r,cy+k,cx-k,cy+r,cx,cy+r); cb.curveTo(cx+k,cy+r,cx+r,cy+k,cx+r,cy) }
            "baixo"    -> { cb.moveTo(cx-r,cy); cb.curveTo(cx-r,cy-k,cx-k,cy-r,cx,cy-r); cb.curveTo(cx+k,cy-r,cx+r,cy-k,cx+r,cy) }
            "esquerda" -> { cb.moveTo(cx,cy-r); cb.curveTo(cx-k,cy-r,cx-r,cy-k,cx-r,cy); cb.curveTo(cx-r,cy+k,cx-k,cy+r,cx,cy+r) }
            "direita"  -> { cb.moveTo(cx,cy-r); cb.curveTo(cx+k,cy-r,cx+r,cy-k,cx+r,cy); cb.curveTo(cx+r,cy+k,cx+k,cy+r,cx,cy+r) }
        }
    }

    private fun desenharCoracaoFallback(cb: PdfContentByte, cx: Float, cy: Float, s: Float, feliz: Boolean) {
        val cor = if (feliz) BaseColor(220, 50, 120) else BaseColor(100, 100, 100)
        cb.saveState()
        cb.setColorFill(cor)
        cb.moveTo(cx, cy - s)
        cb.curveTo(cx-s*1.1f, cy-s*0.3f, cx-s*1.2f, cy+s*0.5f, cx-s*0.5f, cy+s*0.8f)
        cb.curveTo(cx-s*0.2f, cy+s*1.1f, cx, cy+s*0.9f, cx, cy+s*0.6f)
        cb.curveTo(cx, cy+s*0.9f, cx+s*0.2f, cy+s*1.1f, cx+s*0.5f, cy+s*0.8f)
        cb.curveTo(cx+s*1.2f, cy+s*0.5f, cx+s*1.1f, cy-s*0.3f, cx, cy-s)
        cb.fill()
        cb.restoreState()
    }

    private fun desenharLinhaH(cb: PdfContentByte, x1: Float, x2: Float, ly: Float, cor: BaseColor, lw: Float) {
        cb.saveState(); cb.setColorStroke(cor); cb.setLineWidth(lw)
        cb.moveTo(x1, ly); cb.lineTo(x2, ly); cb.stroke(); cb.restoreState()
    }

    private fun desenharPontilhado(
        cb: PdfContentByte, bf: BaseFont, bfBold: BaseFont,
        nomeDisc: String, notaStr: String, fs: Float,
        contentX: Float, contentW: Float, curY: Float, cor: BaseColor
    ) {
        val lStart = contentX + bf.getWidthPoint(nomeDisc, fs) + 3f
        val lEnd   = contentX + contentW - bfBold.getWidthPoint(notaStr, fs) - 3f
        val lY     = curY - fs * 0.12f
        if (lEnd <= lStart + 4f) return
        cb.saveState(); cb.setColorStroke(cor); cb.setLineWidth(0.25f)
        var lx = lStart
        while (lx + 1.2f < lEnd) { cb.moveTo(lx, lY); cb.lineTo(lx + 1.2f, lY); lx += 3.5f }
        cb.stroke(); cb.restoreState()
    }

    private fun abreviarNome(nome: String, w: Float): String {
        val max = if (w < 120f) 16 else if (w < 160f) 22 else 30
        val p = nome.trim().split("\\s+".toRegex())
        if (nome.length <= max || p.size <= 2) return nome
        val meios = p.subList(1, p.size - 1).joinToString(" ") { it.first().uppercaseChar() + "." }
        return "${p.first()} $meios ${p.last()}"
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
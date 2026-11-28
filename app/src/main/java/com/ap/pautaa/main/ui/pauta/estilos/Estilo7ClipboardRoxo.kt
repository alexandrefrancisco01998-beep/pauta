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
 * Estilo 7 — Clipboard Roxo
 * Fundo branco lavanda suave, grampo roxo centrado no topo, sombra roxa leve.
 */
object Estilo7ClipboardRoxo {

    private val COR_FUNDO        = BaseColor(245, 242, 255)   // lavanda muito claro
    private val COR_BORDA        = BaseColor(90,  70, 120)    // roxo escuro
    private val COR_GRAMPO       = BaseColor(130,  80, 200)   // roxo vibrante
    private val COR_GRAMPO_BORDA = BaseColor(100,  55, 165)
    private val COR_SOMBRA       = BaseColor(195, 185, 215)
    private val COR_TEXTO        = BaseColor(40,   25,  60)
    private val COR_SUBTEXTO     = BaseColor(110,  90, 140)
    private val COR_LINHA        = BaseColor(200, 190, 220)
    private val COR_APROVADO     = BaseColor(0,   130,   0)
    private val COR_REPROVADO    = BaseColor(200,   0,   0)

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
        val raio   = 6f

        // ── SOMBRA ───────────────────────────────────────────────────
        cb.saveState()
        cb.setColorFill(COR_SOMBRA)
        cb.roundRectangle(x + 3f, y - 3f, w, h, raio)
        cb.fill()
        cb.restoreState()

        // ── FUNDO ────────────────────────────────────────────────────
        cb.saveState()
        cb.setColorFill(COR_FUNDO)
        cb.setColorStroke(COR_BORDA)
        cb.setLineWidth(1f)
        cb.roundRectangle(x, y, w, h, raio)
        cb.fillStroke()
        cb.restoreState()

        // ── GRAMPO ROXO ──────────────────────────────────────────────
        val grampoW = w * 0.32f
        val grampoH = h * 0.07f
        val grampoX = x + (w - grampoW) / 2f
        val grampoY = y + h - grampoH * 0.6f

        cb.saveState()
        cb.setColorFill(COR_GRAMPO)
        cb.setColorStroke(COR_GRAMPO_BORDA)
        cb.setLineWidth(0.8f)
        cb.roundRectangle(grampoX, grampoY, grampoW, grampoH, 3f)
        cb.fillStroke()
        cb.restoreState()

        // ── CONTEÚDO ─────────────────────────────────────────────────
        val padH     = w * 0.06f
        val contentX = x + padH
        val contentW = w - padH * 2f
        val topY     = y + h - grampoH * 0.5f - h * 0.05f

        val fsTitulo = (h * 0.040f).coerceIn(5f, 8f)
        val fsNome   = (h * 0.052f).coerceIn(6f, 10f)
        val fsDisc   = (h * 0.038f).coerceIn(5f, 7.5f)
        val fsRodape = (h * 0.038f).coerceIn(5f, 7.5f)

        // Período no grampo
        cb.saveState()
        cb.setColorFill(BaseColor.WHITE)
        cb.beginText()
        cb.setFontAndSize(bf, fsTitulo * 0.85f)
        cb.showTextAligned(Element.ALIGN_CENTER, periodoLabel, x + w / 2f, grampoY + grampoH * 0.28f, 0f)
        cb.endText()
        cb.restoreState()

        var curY = topY - fsNome

        // Nome do aluno
        val nomeExib = abreviarNome(aluno.nome, contentW)
        cb.saveState()
        cb.setColorFill(COR_TEXTO)
        cb.beginText()
        cb.setFontAndSize(bfBold, fsNome)
        cb.showTextAligned(Element.ALIGN_CENTER, nomeExib.uppercase(), x + w / 2f, curY, 0f)
        cb.endText()
        cb.restoreState()

        curY -= fsNome * 0.4f
        cb.saveState()
        cb.setColorStroke(COR_LINHA)
        cb.setLineWidth(0.4f)
        cb.moveTo(contentX, curY)
        cb.lineTo(contentX + contentW, curY)
        cb.stroke()
        cb.restoreState()

        curY -= fsTitulo * 1.1f
        cb.saveState()
        cb.setColorFill(COR_SUBTEXTO)
        cb.beginText()
        cb.setFontAndSize(bf, fsTitulo)
        cb.showTextAligned(Element.ALIGN_CENTER, "$classeNumer  •  $nomeTurma", x + w / 2f, curY, 0f)
        cb.endText()
        cb.restoreState()

        curY -= fsTitulo * 0.5f

        // ── DISCIPLINAS ───────────────────────────────────────────────
        val alturaDisp = curY - (y + 14f)
        val espacoDisc = (alturaDisp / (disciplinas.size + 0.5f)).coerceAtMost(fsDisc * 2.3f)
        curY -= espacoDisc * 0.3f

        var somaNotas = 0f; var contNotas = 0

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
            cb.beginText(); cb.setFontAndSize(bf, fsDisc)
            cb.showTextAligned(Element.ALIGN_LEFT, nomeDisc, contentX, curY, 0f)
            cb.endText()
            cb.restoreState()

            cb.saveState()
            cb.setColorFill(corNota)
            cb.beginText(); cb.setFontAndSize(bfBold, fsDisc)
            cb.showTextAligned(Element.ALIGN_RIGHT, notaStr, contentX + contentW, curY, 0f)
            cb.endText()
            cb.restoreState()

            desenharPontilhado(cb, bf, bfBold, nomeDisc, notaStr, fsDisc, contentX, contentW, curY, COR_LINHA)
            curY -= espacoDisc
        }

        // ── RODAPÉ ────────────────────────────────────────────────────
        val mediaGeral   = if (contNotas > 0) somaNotas / contNotas else null
        val mediaArredondada = mediaGeral?.let { round(it).toInt() }
        val mediaStr     = if (mediaGeral != null) arredondar(mediaGeral) else "-"
        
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
        val rodapeY = y + 5f

        cb.saveState()
        cb.setColorStroke(COR_LINHA); cb.setLineWidth(0.5f)
        cb.moveTo(contentX, rodapeY + fsRodape + 3f)
        cb.lineTo(contentX + contentW, rodapeY + fsRodape + 3f)
        cb.stroke()
        cb.restoreState()

        // Imagem love.png / lova.png
        val imgNome = if (mediaGeral != null && mediaGeral >= 10f) "love.png" else "lova.png"
        val imgPath = getImagePath?.invoke(imgNome)
        if (imgPath != null) {
            try {
                val img = Image.getInstance(imgPath)
                val imgH = (fsRodape * 2.0f).coerceIn(7f, 14f)
                val imgW = imgH * (img.width / img.height.toFloat())
                img.scaleAbsolute(imgW, imgH)
                img.setAbsolutePosition(contentX, rodapeY - 1f)
                cb.addImage(img)
            } catch (_: Exception) { }
        }

        val imgOffset = if (imgPath != null) fsRodape * 2.4f else 0f

        val textoMedia = context?.getString(R.string.media_label, mediaStr) ?: "Media: $mediaStr"

        cb.saveState()
        cb.setColorFill(COR_SUBTEXTO)
        cb.beginText(); cb.setFontAndSize(bf, fsRodape)
        cb.showTextAligned(Element.ALIGN_LEFT, textoMedia, contentX + imgOffset, rodapeY, 0f)
        cb.endText()
        cb.restoreState()

        cb.saveState()
        cb.setColorFill(corResultado)
        cb.beginText(); cb.setFontAndSize(bfBold, fsRodape)
        cb.showTextAligned(Element.ALIGN_RIGHT, resultadoStr, contentX + contentW, rodapeY, 0f)
        cb.endText()
        cb.restoreState()
    }

    private fun desenharPontilhado(
        cb: PdfContentByte, bf: BaseFont, bfBold: BaseFont,
        nomeDisc: String, notaStr: String, fs: Float,
        contentX: Float, contentW: Float, curY: Float, cor: BaseColor
    ) {
        val discW  = bf.getWidthPoint(nomeDisc, fs) + 3f
        val notaW  = bfBold.getWidthPoint(notaStr, fs) + 3f
        val lStart = contentX + discW
        val lEnd   = contentX + contentW - notaW
        val lY     = curY - fs * 0.12f
        if (lEnd <= lStart + 4f) return
        cb.saveState()
        cb.setColorStroke(cor)
        cb.setLineWidth(0.3f)
        var lx = lStart
        while (lx + 1.2f < lEnd) {
            cb.moveTo(lx, lY); cb.lineTo(lx + 1.2f, lY); lx += 3.5f
        }
        cb.stroke()
        cb.restoreState()
    }

    private fun desenharRodape(
        cb: PdfContentByte, bf: BaseFont, bfBold: BaseFont,
        fs: Float, contentX: Float, contentW: Float, y: Float,
        somaNotas: Float, contNotas: Int,
        corLinha: BaseColor, corSub: BaseColor, corAprov: BaseColor, corReprov: BaseColor,
        arredondar: (Float) -> String,
        context: Context? = null
    ) {
        val mediaGeral   = if (contNotas > 0) somaNotas / contNotas else null
        val mediaStr     = if (mediaGeral != null) arredondar(mediaGeral) else "-"
        val textoAprovado = context?.getString(R.string.resultado_aprovado) ?: "APROVADO"
        val textoReprovado = context?.getString(R.string.resultado_reprovado) ?: "REPROVADO"
        val resultadoStr = if (mediaGeral != null) if (mediaGeral >= 10f) textoAprovado else textoReprovado else "-"
        val corResultado = if (mediaGeral != null && mediaGeral >= 10f) corAprov else corReprov
        val rodapeY = y + 5f

        cb.saveState()
        cb.setColorStroke(corLinha); cb.setLineWidth(0.5f)
        cb.moveTo(contentX, rodapeY + fs + 3f)
        cb.lineTo(contentX + contentW, rodapeY + fs + 3f)
        cb.stroke()
        cb.restoreState()

        val textoMedia = context?.getString(R.string.media_label, mediaStr) ?: "Media: $mediaStr"

        cb.saveState()
        cb.setColorFill(corSub)
        cb.beginText(); cb.setFontAndSize(bf, fs)
        cb.showTextAligned(Element.ALIGN_LEFT, textoMedia, contentX, rodapeY, 0f)
        cb.endText()
        cb.restoreState()

        cb.saveState()
        cb.setColorFill(corResultado)
        cb.beginText(); cb.setFontAndSize(bfBold, fs)
        cb.showTextAligned(Element.ALIGN_RIGHT, resultadoStr, contentX + contentW, rodapeY, 0f)
        cb.endText()
        cb.restoreState()
    }

    private fun abreviarNome(nome: String, w: Float): String {
        val max = if (w < 120f) 16 else if (w < 160f) 22 else 30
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
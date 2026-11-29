package com.ap.pautaa.main.ui.pauta.estilos

import android.content.Context
import com.ap.pautaa.Aluno
import com.ap.pautaa.MTData
import com.ap.pautaa.R
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.main.ui.pauta.ConfiguracaoPauta
import com.ap.pautaa.main.ui.pauta.PautaSettingsPrefs
import com.ap.pautaa.main.ui.pauta.SharedPdfHelpers
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Element
import com.itextpdf.text.pdf.BaseFont
import com.itextpdf.text.pdf.PdfContentByte

/**
 * Estilo 1 — Pauta Clássica em Preto e Branco (Sem estilização/cores)
 */
object Estilo1ClipboardVerde {

    private val COR_FUNDO = BaseColor.WHITE
    private val COR_PRETA = BaseColor.BLACK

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

        // ── 1. FUNDO BRANCO COM BORDA PRETA SÓLIDA ─────────────────────
        cb.saveState()
        cb.setColorFill(COR_FUNDO)
        cb.setColorStroke(COR_PRETA)
        cb.setLineWidth(0.8f)
        cb.rectangle(x, y, w, h)
        cb.fillStroke()
        cb.restoreState()

        val padH     = w * 0.08f
        val contentX = x + padH
        val contentW = w - padH * 2f

        val fsTitulo = 10f
        val fsNome   = 11f
        val fsDisc   = 10f
        val fsRodape = 10f

        var curY = y + h - 18f

        // Nome do aluno
        val nomeExib = abreviarNome(aluno.nome, contentW)
        cb.saveState()
        cb.setColorFill(COR_PRETA)
        cb.beginText()
        cb.setFontAndSize(bfBold, fsNome)
        cb.showTextAligned(Element.ALIGN_CENTER, nomeExib.uppercase(), x + w / 2f, curY, 0f)
        cb.endText()
        cb.restoreState()

        curY -= 12f
        desenharLinhaH(cb, contentX, contentX + contentW, curY, COR_PRETA, 0.8f)

        curY -= 14f
        cb.saveState()
        cb.setColorFill(COR_PRETA)
        cb.beginText()
        cb.setFontAndSize(bf, fsTitulo)
        cb.showTextAligned(Element.ALIGN_CENTER, "$classeNumer  •  $nomeTurma  •  $periodoLabel", x + w / 2f, curY, 0f)
        cb.endText()
        cb.restoreState()

        curY -= 10f
        desenharLinhaH(cb, contentX, contentX + contentW, curY, COR_PRETA, 0.5f)

        // Lista de Disciplinas e Notas
        val alturaDisp = curY - (y + 24f)
        val espacoDisc = (alturaDisp / (disciplinas.size + 1f)).coerceAtMost(fsDisc * 2.2f)
        curY -= espacoDisc * 0.4f

        var somaNotas = 0f; var contNotas = 0

        disciplinas.forEach { disc ->
            val nota    = calcularNota(notasAluno[disc.id])
            val notaStr = if (nota != null) arredondar(nota) else "-"
            if (nota != null) { somaNotas += nota; contNotas++ }

            val nomeDisc = otimizarDisc(disc.nome, contentW, context)

            cb.saveState()
            cb.setColorFill(COR_PRETA)
            cb.beginText(); cb.setFontAndSize(bf, fsDisc)
            cb.showTextAligned(Element.ALIGN_LEFT, nomeDisc, contentX, curY, 0f)
            cb.endText()
            cb.restoreState()

            cb.saveState()
            cb.setColorFill(COR_PRETA)
            cb.beginText(); cb.setFontAndSize(bfBold, fsDisc)
            cb.showTextAligned(Element.ALIGN_RIGHT, notaStr, contentX + contentW, curY, 0f)
            cb.endText()
            cb.restoreState()

            desenharPontilhado(cb, bf, bfBold, nomeDisc, notaStr, fsDisc, contentX, contentW, curY, COR_PRETA)

            curY -= espacoDisc
        }

        // Rodapé com Média e Resultado
        val mediaGeral   = if (contNotas > 0) somaNotas / contNotas else null
        val mediaStr     = if (mediaGeral != null) arredondar(mediaGeral) else "-"
        val config       = context?.let { PautaSettingsPrefs.carregarConfiguracao(it) } ?: ConfiguracaoPauta()
        val resultadoStr = SharedPdfHelpers.resolverResultadoBilhetinho(
            aluno = aluno,
            mediaGeral = mediaGeral,
            disciplinas = disciplinas,
            notasAluno = notasAluno,
            config = config,
            context = context
        )

        val rodapeY = y + 6f
        desenharLinhaH(cb, contentX, contentX + contentW, rodapeY + fsRodape + 4f, COR_PRETA, 0.8f)

        val textoMedia = context?.getString(R.string.media_com_acento_label, mediaStr) ?: "Média: $mediaStr"

        cb.saveState()
        cb.setColorFill(COR_PRETA)
        cb.beginText(); cb.setFontAndSize(bf, fsRodape)
        cb.showTextAligned(Element.ALIGN_LEFT, textoMedia, contentX, rodapeY, 0f)
        cb.endText()
        cb.restoreState()

        cb.saveState()
        cb.setColorFill(COR_PRETA)
        cb.beginText(); cb.setFontAndSize(bfBold, fsRodape)
        cb.showTextAligned(Element.ALIGN_RIGHT, resultadoStr, contentX + contentW, rodapeY, 0f)
        cb.endText()
        cb.restoreState()
    }

    private fun desenharLinhaH(cb: PdfContentByte, x1: Float, x2: Float, y: Float, cor: BaseColor, lw: Float) {
        cb.saveState()
        cb.setColorStroke(cor)
        cb.setLineWidth(lw)
        cb.moveTo(x1, y)
        cb.lineTo(x2, y)
        cb.stroke()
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

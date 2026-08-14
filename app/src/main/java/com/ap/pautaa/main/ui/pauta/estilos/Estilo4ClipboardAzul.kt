package com.ap.pautaa.main.ui.pauta.estilos

import com.ap.pautaa.Aluno
import com.ap.pautaa.MTData
import com.ap.pautaa.entity.Disciplina
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Element
import com.itextpdf.text.pdf.BaseFont
import com.itextpdf.text.pdf.PdfContentByte

/**
 * Estilo 4 — Clipboard Azul com Grampo Rosa
 * Fundo azul-aço, interior branco com bordas arredondadas, grampo rosa no topo,
 * bolinhas rosas na margem esquerda (substituem flores), linhas horizontais azuis.
 * Referência: imagem clipboard azul com grampo rosa (flores removidas → bolinhas).
 */
object Estilo4ClipboardAzul {

    private val COR_EXT         = BaseColor(100, 140, 180)   // azul aço (fundo externo)
    private val COR_INTERIOR    = BaseColor(255, 255, 255)   // branco interior
    private val COR_BORDA_INT   = BaseColor(255, 255, 255)
    private val COR_GRAMPO      = BaseColor(255, 182, 193)   // rosa
    private val COR_GRAMPO_BORDA= BaseColor(220, 140, 155)
    private val COR_BOLINHA     = BaseColor(255, 160, 180)   // rosa bolinha margem
    private val COR_LINHA_H     = BaseColor(173, 210, 235)   // azul linhas
    private val COR_TEXTO       = BaseColor(30,  30,  30)
    private val COR_SUBTEXTO    = BaseColor(90,  90,  90)
    private val COR_APROVADO    = BaseColor(0,   130,  0)
    private val COR_REPROVADO   = BaseColor(200,  0,   0)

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
        arredondar: (Float) -> String
    ) {
        val bf     = BaseFont.createFont(BaseFont.HELVETICA,      BaseFont.CP1252, BaseFont.NOT_EMBEDDED)
        val bfBold = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.CP1252, BaseFont.NOT_EMBEDDED)
        val raioExt = 10f
        val raioInt = 8f

        // ── FUNDO AZUL EXTERNO ────────────────────────────────────────
        cb.saveState()
        cb.setColorFill(COR_EXT)
        cb.roundRectangle(x, y, w, h, raioExt)
        cb.fill()
        cb.restoreState()

        // ── INTERIOR BRANCO (margens de 5pt) ─────────────────────────
        val marg = 5f
        cb.saveState()
        cb.setColorFill(COR_INTERIOR)
        cb.roundRectangle(x + marg, y + marg, w - marg * 2f, h - marg * 2f - h * 0.08f, raioInt)
        cb.fill()
        cb.restoreState()

        // ── GRAMPO ROSA (centrado, no topo do interior) ───────────────
        val grampoW = w * 0.38f
        val grampoH = h * 0.065f
        val grampoX = x + (w - grampoW) / 2f
        val grampoY = y + h - marg - grampoH * 0.6f

        cb.saveState()
        cb.setColorFill(COR_GRAMPO)
        cb.setColorStroke(COR_GRAMPO_BORDA)
        cb.setLineWidth(0.8f)
        cb.roundRectangle(grampoX, grampoY, grampoW, grampoH, 3f)
        cb.fillStroke()
        cb.restoreState()

        // ── LINHAS HORIZONTAIS AZUIS ──────────────────────────────────
        val intX   = x + marg
        val intTop = grampoY - 2f
        val intBot = y + marg + 14f    // espaço para rodapé
        val margemEsq = w * 0.12f      // margem para bolinhas

        val altLinhas = intTop - intBot
        val numLinhas = (altLinhas / 9f).toInt().coerceAtLeast(1)
        val espLinha  = altLinhas / numLinhas

        cb.saveState()
        cb.setColorStroke(COR_LINHA_H); cb.setLineWidth(0.35f)
        for (i in 0..numLinhas) {
            val ly = intBot + i * espLinha
            cb.moveTo(intX + margemEsq, ly); cb.lineTo(x + w - marg, ly)
        }
        cb.stroke()
        cb.restoreState()

        // ── BOLINHAS NA MARGEM ESQUERDA (substituem flores) ───────────
        val bolRaio = w * 0.022f
        val bolX    = intX + margemEsq * 0.45f
        val numBol  = disciplinas.size.coerceAtMost(12)
        val espacoBol = altLinhas / (numBol + 1f)

        for (i in 1..numBol) {
            val bolY = intBot + i * espacoBol
            cb.saveState()
            cb.setColorFill(COR_BOLINHA)
            cb.circle(bolX, bolY, bolRaio)
            cb.fill()
            cb.restoreState()
        }

        // ── CONTEÚDO ─────────────────────────────────────────────────
        val contentX = intX + margemEsq + 4f
        val contentW = w - marg - margemEsq - 6f
        val topY     = grampoY - 2f

        val fsTitulo = (h * 0.038f).coerceIn(5f, 8f)
        val fsNome   = (h * 0.048f).coerceIn(6f, 10f)
        val fsDisc   = (h * 0.036f).coerceIn(5f, 7.5f)
        val fsRodape = (h * 0.036f).coerceIn(5f, 7.5f)

        // Período no grampo
        cb.saveState(); cb.setColorFill(COR_TEXTO)
        cb.beginText(); cb.setFontAndSize(bf, fsTitulo * 0.85f)
        cb.showTextAligned(Element.ALIGN_CENTER, periodoLabel, x + w / 2f, grampoY + grampoH * 0.25f, 0f)
        cb.endText(); cb.restoreState()

        var curY = topY - fsNome

        // Nome
        val nomeExib = abreviarNome(aluno.nome, contentW)
        cb.saveState(); cb.setColorFill(COR_TEXTO)
        cb.beginText(); cb.setFontAndSize(bfBold, fsNome)
        cb.showTextAligned(Element.ALIGN_LEFT, nomeExib.uppercase(), contentX, curY, 0f)
        cb.endText(); cb.restoreState()

        curY -= fsNome * 0.35f

        // Turma
        cb.saveState(); cb.setColorFill(COR_SUBTEXTO)
        cb.beginText(); cb.setFontAndSize(bf, fsTitulo)
        cb.showTextAligned(Element.ALIGN_LEFT, "$classeNumer  •  $nomeTurma", contentX, curY, 0f)
        cb.endText(); cb.restoreState()

        curY -= fsTitulo * 0.7f

        // ── DISCIPLINAS ───────────────────────────────────────────────
        val alturaDisp = curY - (y + marg + 14f)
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
            val nomeDisc = otimizarDisc(disc.nome, contentW)

            cb.saveState(); cb.setColorFill(COR_SUBTEXTO)
            cb.beginText(); cb.setFontAndSize(bf, fsDisc)
            cb.showTextAligned(Element.ALIGN_LEFT, nomeDisc, contentX, curY, 0f)
            cb.endText(); cb.restoreState()

            cb.saveState(); cb.setColorFill(corNota)
            cb.beginText(); cb.setFontAndSize(bfBold, fsDisc)
            cb.showTextAligned(Element.ALIGN_RIGHT, notaStr, contentX + contentW, curY, 0f)
            cb.endText(); cb.restoreState()

            val dW = bf.getWidthPoint(nomeDisc, fsDisc) + 3f
            val nW = bfBold.getWidthPoint(notaStr, fsDisc) + 3f
            val lS = contentX + dW; val lE = contentX + contentW - nW
            val lY = curY - fsDisc * 0.12f
            if (lE > lS + 4f) {
                cb.saveState(); cb.setColorStroke(COR_LINHA_H); cb.setLineWidth(0.3f)
                var lx = lS
                while (lx + 1.2f < lE) { cb.moveTo(lx, lY); cb.lineTo(lx + 1.2f, lY); lx += 3.5f }
                cb.stroke(); cb.restoreState()
            }
            curY -= espacoDisc
        }

        // ── RODAPÉ ────────────────────────────────────────────────────
        val mediaGeral   = if (contNotas > 0) somaNotas / contNotas else null
        val mediaStr     = if (mediaGeral != null) arredondar(mediaGeral) else "-"
        val resultadoStr = if (mediaGeral != null) if (mediaGeral >= 10f) "APROVADO" else "REPROVADO" else "-"
        val corResultado = if (mediaGeral != null && mediaGeral >= 10f) COR_APROVADO else COR_REPROVADO
        val rodapeY = y + marg + 2f

        cb.saveState(); cb.setColorStroke(COR_LINHA_H); cb.setLineWidth(0.5f)
        cb.moveTo(contentX, rodapeY + fsRodape + 3f); cb.lineTo(contentX + contentW, rodapeY + fsRodape + 3f)
        cb.stroke(); cb.restoreState()

        cb.saveState(); cb.setColorFill(COR_SUBTEXTO)
        cb.beginText(); cb.setFontAndSize(bf, fsRodape)
        cb.showTextAligned(Element.ALIGN_LEFT, "Media: $mediaStr", contentX, rodapeY, 0f)
        cb.endText(); cb.restoreState()

        cb.saveState(); cb.setColorFill(corResultado)
        cb.beginText(); cb.setFontAndSize(bfBold, fsRodape)
        cb.showTextAligned(Element.ALIGN_RIGHT, resultadoStr, contentX + contentW, rodapeY, 0f)
        cb.endText(); cb.restoreState()
    }

    private fun abreviarNome(nome: String, w: Float): String {
        val max = if (w < 120f) 16 else if (w < 160f) 22 else 30
        val partes = nome.trim().split("\\s+".toRegex())
        if (nome.length <= max || partes.size <= 2) return nome
        val meios = partes.subList(1, partes.size - 1).joinToString(" ") { it.first().uppercaseChar() + "." }
        return "${partes.first()} $meios ${partes.last()}"
    }

    private fun otimizarDisc(nome: String, w: Float): String {
        val max = if (w < 100f) 6 else if (w < 130f) 9 else if (w < 160f) 13 else 18
        if (nome.length <= max) return nome
        val abrevs = mapOf("Matemática" to "MAT", "Português" to "PORT", "História" to "HIST",
            "Geografia" to "GEO", "Ciências" to "CIÊN", "Educação Física" to "ED.FÍS",
            "Inglês" to "ING", "Artes" to "ART", "Filosofia" to "FIL",
            "Sociologia" to "SOC", "Química" to "QUÍM", "Física" to "FÍS",
            "Biologia" to "BIO", "Literatura" to "LIT")
        for ((n, a) in abrevs) if (nome.contains(n, ignoreCase = true)) return a
        return nome.take(max - 1) + "."
    }
}

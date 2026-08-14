package com.ap.pautaa.main.ui.pauta.estilos

import com.ap.pautaa.Aluno
import com.ap.pautaa.MTData
import com.ap.pautaa.entity.Disciplina
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Element
import com.itextpdf.text.pdf.BaseFont
import com.itextpdf.text.pdf.PdfContentByte
import com.itextpdf.text.pdf.PdfShading
import com.itextpdf.text.pdf.PdfShadingPattern

/**
 * Estilo 2 — Clipboard Cinza Gradiente
 * Fundo branco/cinza claro com gradiente topo→base, grampo largo e plano no centro,
 * checkboxes quadrados na margem esquerda, linhas pontilhadas.
 * Referência: imagem clipboard preto e branco com grampo largo.
 */
object Estilo2ClipboardCinza {

    private val COR_FUNDO_TOP   = BaseColor(230, 230, 230)
    private val COR_FUNDO_BOT   = BaseColor(255, 255, 255)
    private val COR_BORDA       = BaseColor(60,  60,  60)
    private val COR_GRAMPO      = BaseColor(200, 200, 200)
    private val COR_GRAMPO_BORDA= BaseColor(80,  80,  80)
    private val COR_CHECKBOX    = BaseColor(255, 255, 255)
    private val COR_CHECKBOX_BD = BaseColor(80,  80,  80)
    private val COR_LINHA       = BaseColor(180, 180, 180)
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
        val raio   = 5f

        // ── FUNDO com gradiente simulado (2 retângulos) ───────────────
        cb.saveState()
        cb.roundRectangle(x, y, w, h, raio)
        cb.clip(); cb.newPath()

        // Metade superior mais cinza
        cb.setColorFill(COR_FUNDO_TOP)
        cb.rectangle(x, y + h / 2f, w, h / 2f)
        cb.fill()
        // Metade inferior branca
        cb.setColorFill(COR_FUNDO_BOT)
        cb.rectangle(x, y, w, h / 2f)
        cb.fill()
        cb.restoreState()

        // Borda do cartão
        cb.saveState()
        cb.setColorStroke(COR_BORDA)
        cb.setLineWidth(1f)
        cb.roundRectangle(x, y, w, h, raio)
        cb.stroke()
        cb.restoreState()

        // ── GRAMPO LARGO (centrado, sobrepõe topo) ────────────────────
        val grampoW  = w * 0.45f
        val grampoH  = h * 0.065f
        val grampoX  = x + (w - grampoW) / 2f
        val grampoY  = y + h - grampoH * 0.55f

        // Suporte lateral esquerdo
        cb.saveState()
        cb.setColorFill(COR_GRAMPO)
        cb.setColorStroke(COR_GRAMPO_BORDA)
        cb.setLineWidth(0.7f)
        cb.rectangle(grampoX - 4f, grampoY, 4f, grampoH * 0.7f)
        cb.fillStroke()
        // Suporte lateral direito
        cb.rectangle(grampoX + grampoW, grampoY, 4f, grampoH * 0.7f)
        cb.fillStroke()
        // Grampo principal
        cb.roundRectangle(grampoX, grampoY, grampoW, grampoH, 2f)
        cb.fillStroke()
        cb.restoreState()

        // ── CONTEÚDO ─────────────────────────────────────────────────
        val padH     = w * 0.05f
        val contentX = x + padH
        val contentW = w - padH * 2f
        val topY     = y + h - grampoH * 0.4f - h * 0.04f

        val fsTitulo = (h * 0.038f).coerceIn(5f, 8f)
        val fsNome   = (h * 0.050f).coerceIn(6f, 10f)
        val fsDisc   = (h * 0.036f).coerceIn(5f, 7.5f)
        val fsRodape = (h * 0.036f).coerceIn(5f, 7.5f)

        // Período no grampo
        cb.saveState()
        cb.setColorFill(COR_TEXTO)
        cb.beginText(); cb.setFontAndSize(bf, fsTitulo * 0.85f)
        cb.showTextAligned(Element.ALIGN_CENTER, periodoLabel, x + w / 2f, grampoY + grampoH * 0.25f, 0f)
        cb.endText()
        cb.restoreState()

        var curY = topY - fsNome

        // Nome
        val nomeExib = abreviarNome(aluno.nome, contentW)
        cb.saveState()
        cb.setColorFill(COR_TEXTO)
        cb.beginText(); cb.setFontAndSize(bfBold, fsNome)
        cb.showTextAligned(Element.ALIGN_CENTER, nomeExib.uppercase(), x + w / 2f, curY, 0f)
        cb.endText()
        cb.restoreState()

        curY -= fsNome * 0.35f

        // Linha separadora
        cb.saveState()
        cb.setColorStroke(COR_LINHA); cb.setLineWidth(0.5f)
        cb.moveTo(contentX, curY); cb.lineTo(contentX + contentW, curY); cb.stroke()
        cb.restoreState()

        // Turma
        curY -= fsTitulo * 1.1f
        cb.saveState()
        cb.setColorFill(COR_SUBTEXTO)
        cb.beginText(); cb.setFontAndSize(bf, fsTitulo)
        cb.showTextAligned(Element.ALIGN_CENTER, "$classeNumer  •  $nomeTurma", x + w / 2f, curY, 0f)
        cb.endText()
        cb.restoreState()

        curY -= fsTitulo * 0.6f

        // ── DISCIPLINAS com checkbox ──────────────────────────────────
        val alturaDisp = curY - (y + 14f)
        val espacoDisc = (alturaDisp / (disciplinas.size + 0.5f)).coerceAtMost(fsDisc * 2.4f)
        curY -= espacoDisc * 0.2f

        // Margem para checkboxes
        val checkSize = (fsDisc * 0.9f).coerceIn(4f, 7f)
        val checkX    = contentX
        val discX     = contentX + checkSize + 3f
        val discW     = contentW - checkSize - 3f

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

            // Checkbox
            cb.saveState()
            cb.setColorFill(COR_CHECKBOX); cb.setColorStroke(COR_CHECKBOX_BD); cb.setLineWidth(0.5f)
            cb.rectangle(checkX, curY - checkSize * 0.85f, checkSize, checkSize)
            cb.fillStroke()
            cb.restoreState()

            // Nome disciplina
            val nomeDisc = otimizarDisc(disc.nome, discW)
            cb.saveState()
            cb.setColorFill(COR_SUBTEXTO)
            cb.beginText(); cb.setFontAndSize(bf, fsDisc)
            cb.showTextAligned(Element.ALIGN_LEFT, nomeDisc, discX, curY - fsDisc * 0.8f, 0f)
            cb.endText()
            cb.restoreState()

            // Nota
            cb.saveState()
            cb.setColorFill(corNota)
            cb.beginText(); cb.setFontAndSize(bfBold, fsDisc)
            cb.showTextAligned(Element.ALIGN_RIGHT, notaStr, contentX + contentW, curY - fsDisc * 0.8f, 0f)
            cb.endText()
            cb.restoreState()

            // Pontilhado
            val dW  = bf.getWidthPoint(nomeDisc, fsDisc) + 3f
            val nW  = bfBold.getWidthPoint(notaStr, fsDisc) + 3f
            val lS  = discX + dW
            val lE  = contentX + contentW - nW
            val lY  = curY - fsDisc * 0.92f
            if (lE > lS + 4f) {
                cb.saveState(); cb.setColorStroke(COR_LINHA); cb.setLineWidth(0.3f)
                var lx = lS
                while (lx + 1.2f < lE) { cb.moveTo(lx, lY); cb.lineTo(lx + 1.2f, lY); lx += 3.5f }
                cb.stroke(); cb.restoreState()
            }

            curY -= espacoDisc
        }

        // ── RODAPÉ ────────────────────────────────────────────────────
        val mediaGeral  = if (contNotas > 0) somaNotas / contNotas else null
        val mediaStr    = if (mediaGeral != null) arredondar(mediaGeral) else "-"
        val resultadoStr = if (mediaGeral != null) if (mediaGeral >= 10f) "APROVADO" else "REPROVADO" else "-"
        val corResultado = if (mediaGeral != null && mediaGeral >= 10f) COR_APROVADO else COR_REPROVADO
        val rodapeY = y + 5f

        cb.saveState(); cb.setColorStroke(COR_LINHA); cb.setLineWidth(0.5f)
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

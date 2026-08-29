package com.ap.pautaa.main.ui.pauta.estilos

import com.ap.pautaa.Aluno
import com.ap.pautaa.MTData
import com.ap.pautaa.entity.Disciplina
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Element
import com.itextpdf.text.pdf.BaseFont
import com.itextpdf.text.pdf.PdfContentByte

/**
 * Estilo 3 — Nota com Fita Adesiva
 * Fundo creme/off-white, borda terracota fina, fita adesiva bege centrada no topo,
 * linhas horizontais finas, sem checkboxes.
 * Referência: imagem notas estilo kraft com fita adesiva.
 */
object Estilo3FitaAdesiva {

    private val COR_FUNDO       = BaseColor(252, 248, 242)   // creme
    private val COR_FUNDO_EXT   = BaseColor(245, 238, 228)   // fundo externo levemente mais escuro
    private val COR_BORDA       = BaseColor(180, 120,  80)   // terracota
    private val COR_FITA        = BaseColor(195, 163, 120)   // bege médio
    private val COR_FITA_BORDA  = BaseColor(160, 125,  85)
    private val COR_LINHA       = BaseColor(200, 165, 130)   // linhas terracota claro
    private val COR_TEXTO       = BaseColor(60,  40,  20)
    private val COR_SUBTEXTO    = BaseColor(120,  90,  60)
    private val COR_APROVADO    = BaseColor(0,   120,   0)
    private val COR_REPROVADO   = BaseColor(190,  30,  30)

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

        // ── SOMBRA EXTERNA (fundo levemente maior) ────────────────────
        cb.saveState()
        cb.setColorFill(COR_FUNDO_EXT)
        cb.rectangle(x - 2f, y - 2f, w + 4f, h + 4f)
        cb.fill()
        cb.restoreState()

        // ── FUNDO CREME ───────────────────────────────────────────────
        cb.saveState()
        cb.setColorFill(COR_FUNDO)
        cb.setColorStroke(COR_BORDA)
        cb.setLineWidth(0.7f)
        cb.rectangle(x, y, w, h)
        cb.fillStroke()
        cb.restoreState()

        // ── LINHAS HORIZONTAIS (estilo caderno) ───────────────────────
        val linhaInicioY = y + h * 0.80f   // começa abaixo da fita
        val linhaFimY    = y + h * 0.08f
        val altLinhas    = linhaInicioY - linhaFimY
        val numLinhas    = (altLinhas / 8f).toInt().coerceAtLeast(1)
        val espLinha     = altLinhas / numLinhas
        val padH         = w * 0.06f

        cb.saveState()
        cb.setColorStroke(COR_LINHA); cb.setLineWidth(0.3f)
        for (i in 0..numLinhas) {
            val ly = linhaFimY + i * espLinha
            cb.moveTo(x + padH, ly); cb.lineTo(x + w - padH, ly)
        }
        cb.stroke()
        cb.restoreState()

        // ── FITA ADESIVA (centrada, sobrepõe o topo) ──────────────────
        val fitaW = w * 0.35f
        val fitaH = h * 0.058f
        val fitaX = x + (w - fitaW) / 2f
        val fitaY = y + h - fitaH * 0.6f

        // Fita com leve rotação visual (bordas irregulares simuladas por linhas)
        cb.saveState()
        cb.setColorFill(COR_FITA)
        cb.setColorStroke(COR_FITA_BORDA)
        cb.setLineWidth(0.5f)
        cb.rectangle(fitaX, fitaY, fitaW, fitaH)
        cb.fillStroke()
        // Linhas de textura da fita
        cb.setColorStroke(BaseColor(175, 145, 105))
        cb.setLineWidth(0.2f)
        var tx = fitaX + 4f
        while (tx < fitaX + fitaW - 2f) {
            cb.moveTo(tx, fitaY + 1f); cb.lineTo(tx, fitaY + fitaH - 1f); tx += 5f
        }
        cb.stroke()
        cb.restoreState()

        // ── CONTEÚDO ─────────────────────────────────────────────────
        val contentX = x + padH
        val contentW = w - padH * 2f
        val topY     = y + h - fitaH * 0.4f - h * 0.05f

        val fsTitulo = (h * 0.038f).coerceIn(5f, 8f)
        val fsNome   = (h * 0.050f).coerceIn(6f, 10f)
        val fsDisc   = (h * 0.036f).coerceIn(5f, 7.5f)
        val fsRodape = (h * 0.036f).coerceIn(5f, 7.5f)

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

        // Período + Turma
        cb.saveState()
        cb.setColorFill(COR_SUBTEXTO)
        cb.beginText(); cb.setFontAndSize(bf, fsTitulo)
        cb.showTextAligned(Element.ALIGN_CENTER,
            "$periodoLabel  •  $classeNumer  •  $nomeTurma", x + w / 2f, curY, 0f)
        cb.endText()
        cb.restoreState()

        curY -= fsTitulo * 0.7f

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
                cb.saveState(); cb.setColorStroke(COR_LINHA); cb.setLineWidth(0.3f)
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
        val rodapeY = y + 5f

        cb.saveState(); cb.setColorStroke(COR_LINHA); cb.setLineWidth(0.4f)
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

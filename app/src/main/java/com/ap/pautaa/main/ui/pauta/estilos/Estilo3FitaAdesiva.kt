package com.ap.pautaa.main.ui.pauta.estilos

import android.content.Context
import com.ap.pautaa.Aluno
import com.ap.pautaa.MTData
import com.ap.pautaa.R
import com.ap.pautaa.entity.Disciplina
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Element
import com.itextpdf.text.pdf.BaseFont
import com.itextpdf.text.pdf.PdfContentByte
import kotlin.math.round

/**
 * Estilo 3 — Nota com Fita Adesiva
 */
object Estilo3FitaAdesiva {

    private val COR_FUNDO       = BaseColor(252, 248, 242)
    private val COR_FUNDO_EXT   = BaseColor(245, 238, 228)
    private val COR_BORDA       = BaseColor(180, 120,  80)
    private val COR_FITA        = BaseColor(195, 163, 120)
    private val COR_FITA_BORDA  = BaseColor(160, 125,  85)
    private val COR_LINHA       = BaseColor(200, 165, 130)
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
        arredondar: (Float) -> String,
        context: Context? = null
    ) {
        val bf     = BaseFont.createFont(BaseFont.HELVETICA,      BaseFont.CP1252, BaseFont.NOT_EMBEDDED)
        val bfBold = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.CP1252, BaseFont.NOT_EMBEDDED)

        cb.saveState()
        cb.setColorFill(COR_FUNDO_EXT)
        cb.rectangle(x - 2f, y - 2f, w + 4f, h + 4f)
        cb.fill()
        cb.restoreState()

        cb.saveState()
        cb.setColorFill(COR_FUNDO)
        cb.setColorStroke(COR_BORDA)
        cb.setLineWidth(0.7f)
        cb.rectangle(x, y, w, h)
        cb.fillStroke()
        cb.restoreState()

        val linhaInicioY = y + h * 0.80f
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

        val fitaW = w * 0.35f
        val fitaH = h * 0.058f
        val fitaX = x + (w - fitaW) / 2f
        val fitaY = y + h - fitaH * 0.6f

        cb.saveState()
        cb.setColorFill(COR_FITA)
        cb.setColorStroke(COR_FITA_BORDA)
        cb.setLineWidth(0.5f)
        cb.rectangle(fitaX, fitaY, fitaW, fitaH)
        cb.fillStroke()

        cb.setColorStroke(BaseColor(175, 145, 105))
        cb.setLineWidth(0.2f)
        var tx = fitaX + 4f
        while (tx < fitaX + fitaW - 2f) {
            cb.moveTo(tx, fitaY + 1f); cb.lineTo(tx, fitaY + fitaH - 1f); tx += 5f
        }
        cb.stroke()
        cb.restoreState()

        val contentX = x + padH
        val contentW = w - padH * 2f
        val topY     = y + h - fitaH * 0.4f - h * 0.05f

        val fsTitulo = (h * 0.038f).coerceIn(5f, 8f)
        val fsNome   = (h * 0.050f).coerceIn(6f, 10f)
        val fsDisc   = (h * 0.036f).coerceIn(5f, 7.5f)
        val fsRodape = (h * 0.036f).coerceIn(5f, 7.5f)

        var curY = topY - fsNome

        val nomeExib = abreviarNome(aluno.nome, contentW)
        cb.saveState()
        cb.setColorFill(COR_TEXTO)
        cb.beginText(); cb.setFontAndSize(bfBold, fsNome)
        cb.showTextAligned(Element.ALIGN_CENTER, nomeExib.uppercase(), x + w / 2f, curY, 0f)
        cb.endText()
        cb.restoreState()

        curY -= fsNome * 0.35f

        cb.saveState()
        cb.setColorFill(COR_SUBTEXTO)
        cb.beginText(); cb.setFontAndSize(bf, fsTitulo)
        cb.showTextAligned(Element.ALIGN_CENTER,
            "$periodoLabel  •  $classeNumer  •  $nomeTurma", x + w / 2f, curY, 0f)
        cb.endText()
        cb.restoreState()

        curY -= fsTitulo * 0.7f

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

        cb.saveState(); cb.setColorStroke(COR_LINHA); cb.setLineWidth(0.4f)
        cb.moveTo(contentX, rodapeY + fsRodape + 3f); cb.lineTo(contentX + contentW, rodapeY + fsRodape + 3f)
        cb.stroke(); cb.restoreState()

        val textoMedia = context?.getString(R.string.media_label, mediaStr) ?: "Media: $mediaStr"

        cb.saveState(); cb.setColorFill(COR_SUBTEXTO)
        cb.beginText(); cb.setFontAndSize(bf, fsRodape)
        cb.showTextAligned(Element.ALIGN_LEFT, textoMedia, contentX, rodapeY, 0f)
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
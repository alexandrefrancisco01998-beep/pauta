package com.ap.pautaa.main.ui.pauta

import androidx.activity.ComponentActivity
import android.net.Uri
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import kotlinx.coroutines.CoroutineScope
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.MTData
import com.ap.pautaa.MTHelper
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.ProfessorCaracteristicasEngine
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.main.ui.pauta.estilos.Estilo1ClipboardVerde
import com.ap.pautaa.main.ui.pauta.estilos.Estilo2ClipboardCinza
import com.ap.pautaa.main.ui.pauta.estilos.Estilo3FitaAdesiva
import com.ap.pautaa.main.ui.pauta.estilos.Estilo4ClipboardAzul
import com.ap.pautaa.main.ui.pauta.estilos.Estilo5Etiqueta
import com.ap.pautaa.main.ui.pauta.estilos.Estilo6ClipboardBege
import com.ap.pautaa.main.ui.pauta.estilos.Estilo7ClipboardRoxo
import com.ap.pautaa.main.ui.pauta.estilos.Estilo8ClipboardLaranja
import com.ap.pautaa.main.ui.pauta.estilos.Estilo9ClipboardEscuro
import com.ap.pautaa.repositorio.NotaRepository
import com.itextpdf.text.Document
import com.itextpdf.text.PageSize
import com.itextpdf.text.pdf.PdfWriter
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import kotlin.math.round

class BilhetinhoPdfGenerator(
    private val activity: ComponentActivity,
    private val lifecycleScope: CoroutineScope,
    private val turmaId: Long,
    private val nomeTurma: String,
    private val classeNumer: String,
    private val alunoHelper: AlunoHelper,
    private val disciplinaHelper: DisciplinaHelper,
    private val mtHelper: MTHelper,
    private val onLaunchCreatePdf: (String) -> Unit,
    private val estiloFixo: TipoEstilo? = null
) {
    private val notaRepository = NotaRepository(activity)
    private val mediaFormatada = DecimalFormat("#0.0")

    enum class TipoPeriodo(val displayName: String) {
        PRIMEIRO_TRIMESTRE("1º Trimestre"),
        SEGUNDO_TRIMESTRE("2º Trimestre"),
        TERCEIRO_TRIMESTRE("3º Trimestre"),
        RESULTADO_FINAL("Resultado Final do Ano")
    }

    enum class TipoEstilo(val displayName: String) {
        ESTILO1_VERDE("Clipboard Verde-Água"),
        ESTILO2_CINZA("Clipboard Cinza"),
        ESTILO3_FITA("Nota com Fita Adesiva"),
        ESTILO4_AZUL("Clipboard Azul"),
        ESTILO5_ETIQUETA("Etiqueta"),
        ESTILO6_BEGE("Clipboard Bege/Rosa"),
        ESTILO7_ROXO("Clipboard Roxo"),
        ESTILO8_LARANJA("Clipboard Laranja"),
        ESTILO9_ESCURO("Clipboard Escuro")
    }

    var periodoSelecionado: TipoPeriodo = TipoPeriodo.RESULTADO_FINAL
    var estiloSelecionado:  TipoEstilo  = estiloFixo ?: TipoEstilo.ESTILO1_VERDE

    fun iniciar() {
        if (estiloFixo != null) {
            estiloSelecionado = estiloFixo
            mostrarDialogoPeriodo()
        } else {
            mostrarDialogoEstilo()
        }
    }

    private fun mostrarDialogoEstilo() {
        val opcoes = TipoEstilo.values().map { it.displayName }.toTypedArray()
        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.escolher_estilo))
            .setItems(opcoes) { _, which ->
                estiloSelecionado = TipoEstilo.values()[which]
                mostrarDialogoPeriodo()
            }
            .setNegativeButton(activity.getString(R.string.cancelar), null)
            .show()
    }

    private fun mostrarDialogoPeriodo() {
        val opcoes = TipoPeriodo.values().map { it.displayName }.toTypedArray()
        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.selecionar_periodo))
            .setItems(opcoes) { _, which ->
                periodoSelecionado = TipoPeriodo.values()[which]
                lancarPicker()
            }
            .setNegativeButton(activity.getString(R.string.cancelar), null)
            .show()
    }

    private fun lancarPicker() {
        val sufixoPeriodo = when (periodoSelecionado) {
            TipoPeriodo.PRIMEIRO_TRIMESTRE -> "1T"
            TipoPeriodo.SEGUNDO_TRIMESTRE  -> "2T"
            TipoPeriodo.TERCEIRO_TRIMESTRE -> "3T"
            TipoPeriodo.RESULTADO_FINAL    -> "Final"
        }
        val sufixoEstilo = when (estiloSelecionado) {
            TipoEstilo.ESTILO1_VERDE    -> "E1"
            TipoEstilo.ESTILO2_CINZA    -> "E2"
            TipoEstilo.ESTILO3_FITA     -> "E3"
            TipoEstilo.ESTILO4_AZUL     -> "E4"
            TipoEstilo.ESTILO5_ETIQUETA -> "E5"
            TipoEstilo.ESTILO6_BEGE     -> "E6"
            TipoEstilo.ESTILO7_ROXO     -> "E7"
            TipoEstilo.ESTILO8_LARANJA  -> "E8"
            TipoEstilo.ESTILO9_ESCURO   -> "E9"
        }
        val nome = "bilhetinho_${sufixoPeriodo}_${sufixoEstilo}_" +
                "${nomeTurma.replace(" ", "")}${System.currentTimeMillis()}.pdf"
        onLaunchCreatePdf(nome)
    }

    fun gerarNoUri(uri: Uri) {
        lifecycleScope.launch {
            try {
                ProfessorCaracteristicasEngine.registarGeracaoDocumento(activity, tipoDocumento = "bilhetinho")
                mtHelper.sincronizarMTTurma(turmaId, notaRepository, alunoHelper, disciplinaHelper)

                val alunos = alunoHelper.getAlunosByTurma(turmaId)
                if (alunos.isEmpty()) {
                    toast(activity.getString(R.string.nenhum_aluno_encontrado_para_esta_turma))
                    return@launch
                }
                val disciplinas = disciplinaHelper.getDisciplinasByTurma(turmaId)
                if (disciplinas.isEmpty()) {
                    toast(activity.getString(R.string.nenhuma_disciplina_encontrada_para_esta_turma))
                    return@launch
                }

                val mapaMT = mutableMapOf<String, MTData>()
                mtHelper.obterMTTurma(turmaId).forEach { mapaMT["${it.alunoId}_${it.disciplinaId}"] = it }

                activity.contentResolver.openOutputStream(uri)?.use { outputStream ->

                    val (colunas, linhasPorPagina) = layoutParaEstilo(disciplinas.size)
                    val bilhPorPag = colunas * linhasPorPagina

                    val pageW = PageSize.A4.width
                    val pageH = PageSize.A4.height
                    val margemExt = 12f
                    val gap = 8f

                    val bilhW = (pageW - margemExt * 2f - gap * (colunas - 1)) / colunas
                    val bilhH = (pageH - margemExt * 2f - gap * (linhasPorPagina - 1)) / linhasPorPagina

                    val document = Document(PageSize.A4, 0f, 0f, 0f, 0f)
                    val writer   = PdfWriter.getInstance(document, outputStream)
                    document.open()

                    for (alunoIdx in alunos.indices) {
                        if (alunoIdx > 0 && alunoIdx % bilhPorPag == 0) document.newPage()

                        val pos   = alunoIdx % bilhPorPag
                        val col   = pos % colunas
                        val linha = pos / colunas

                        val x = margemExt + col * (bilhW + gap)
                        val y = pageH - margemExt - (linha + 1) * bilhH - linha * gap

                        val notasAluno = mutableMapOf<Long, MTData>()
                        disciplinas.forEach { disc ->
                            mapaMT["${alunos[alunoIdx].id}_${disc.id}"]?.let { notasAluno[disc.id] = it }
                        }

                        val cb = writer.directContent

                        when (estiloSelecionado) {
                            TipoEstilo.ESTILO1_VERDE    -> Estilo1ClipboardVerde.desenhar(
                                cb, x, y, bilhW, bilhH, alunos[alunoIdx], alunoIdx,
                                disciplinas, notasAluno, periodoSelecionado.displayName,
                                classeNumer, nomeTurma, ::calcularNota, ::arredondar)

                            TipoEstilo.ESTILO2_CINZA    -> Estilo2ClipboardCinza.desenhar(
                                cb, x, y, bilhW, bilhH, alunos[alunoIdx], alunoIdx,
                                disciplinas, notasAluno, periodoSelecionado.displayName,
                                classeNumer, nomeTurma, ::calcularNota, ::arredondar)

                            TipoEstilo.ESTILO3_FITA     -> Estilo3FitaAdesiva.desenhar(
                                cb, x, y, bilhW, bilhH, alunos[alunoIdx], alunoIdx,
                                disciplinas, notasAluno, periodoSelecionado.displayName,
                                classeNumer, nomeTurma, ::calcularNota, ::arredondar)

                            TipoEstilo.ESTILO4_AZUL     -> Estilo4ClipboardAzul.desenhar(
                                cb, x, y, bilhW, bilhH, alunos[alunoIdx], alunoIdx,
                                disciplinas, notasAluno, periodoSelecionado.displayName,
                                classeNumer, nomeTurma, ::calcularNota, ::arredondar)

                            TipoEstilo.ESTILO5_ETIQUETA -> Estilo5Etiqueta.desenhar(
                                cb, x, y, bilhW, bilhH, alunos[alunoIdx], alunoIdx,
                                disciplinas, notasAluno, periodoSelecionado.displayName,
                                classeNumer, nomeTurma, ::calcularNota, ::arredondar)

                            TipoEstilo.ESTILO6_BEGE     -> Estilo6ClipboardBege.desenhar(
                                cb, x, y, bilhW, bilhH, alunos[alunoIdx], alunoIdx,
                                disciplinas, notasAluno, periodoSelecionado.displayName,
                                classeNumer, nomeTurma, ::calcularNota, ::arredondar)

                            TipoEstilo.ESTILO7_ROXO     -> Estilo7ClipboardRoxo.desenhar(
                                cb, x, y, bilhW, bilhH, alunos[alunoIdx], alunoIdx,
                                disciplinas, notasAluno, periodoSelecionado.displayName,
                                classeNumer, nomeTurma, ::calcularNota, ::arredondar)

                            TipoEstilo.ESTILO8_LARANJA  -> Estilo8ClipboardLaranja.desenhar(
                                cb, x, y, bilhW, bilhH, alunos[alunoIdx], alunoIdx,
                                disciplinas, notasAluno, periodoSelecionado.displayName,
                                classeNumer, nomeTurma, ::calcularNota, ::arredondar)

                            TipoEstilo.ESTILO9_ESCURO   -> Estilo9ClipboardEscuro.desenhar(
                                cb, x, y, bilhW, bilhH, alunos[alunoIdx], alunoIdx,
                                disciplinas, notasAluno, periodoSelecionado.displayName,
                                classeNumer, nomeTurma, ::calcularNota, ::arredondar)
                        }
                    }

                    document.close()
                }

                toast(activity.getString(R.string.bilhetinhos_gerados_com_sucesso))

            } catch (e: Exception) {
                e.printStackTrace()
                toast(activity.getString(R.string.erro_ao_gerar_pdf, e.message ?: ""))
            }
        }
    }

    private fun layoutParaEstilo(numDisciplinas: Int): Pair<Int, Int> {
        return when (estiloSelecionado) {
            TipoEstilo.ESTILO5_ETIQUETA -> when {
                numDisciplinas <= 6  -> Pair(4, 4)
                numDisciplinas <= 10 -> Pair(3, 4)
                else                 -> Pair(2, 3)
            }
            else -> when {
                numDisciplinas <= 6  -> Pair(3, 4)
                numDisciplinas <= 10 -> Pair(3, 3)
                numDisciplinas <= 14 -> Pair(2, 3)
                else                 -> Pair(2, 2)
            }
        }
    }

    private fun calcularNota(mtData: MTData?): Float? {
        if (mtData == null) return null
        val notaRaw = when (periodoSelecionado) {
            TipoPeriodo.PRIMEIRO_TRIMESTRE -> mtData.mt1
            TipoPeriodo.SEGUNDO_TRIMESTRE  -> mtData.mt2
            TipoPeriodo.TERCEIRO_TRIMESTRE -> mtData.mt3
            TipoPeriodo.RESULTADO_FINAL    -> {
                if (SharedPdfHelpers.temTodasNotasTrimestre(mtData)) {
                    mtData.mediaFinal ?: ((mtData.mt1!! + mtData.mt2!! + mtData.mt3!!) / 3f)
                } else {
                    null
                }
            }
        }
        return notaRaw?.let { round(it) }
    }

    private fun arredondar(valor: Float): String = SharedPdfHelpers.arredondarNota(valor)

    private fun toast(msg: String) =
        Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
}
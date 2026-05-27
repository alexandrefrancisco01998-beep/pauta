package com.ap.pautaa

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Gerenciador de dialogos profissionais
 */
class ModernDialogManager(private val context: Context) {

    companion object {
        private const val PREF_NAME = "dialog_prefs"
        private const val KEY_BACKUP_SUCCESS_COUNT = "backup_success_count"
        private const val KEY_RESTORE_SUCCESS_COUNT = "restore_success_count"
        private const val KEY_LAST_RATING_REQUEST = "last_rating_request"
        private const val SUCCESS_COUNT_FOR_RATING = 5
        private const val RATING_INTERVAL_DAYS = 14
    }

    private val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // ============================================
    // DIALOGO DE SUCESSO DE BACKUP
    // ============================================
    fun mostrarSucessoBackup(
        nomeTurma: String,
        totalDisciplinas: Int,
        totalAlunos: Int,
        totalNotas: Int,
        temAlteracoes: Boolean,
        onDismiss: (() -> Unit)? = null
    ) {
        val mensagem = if (temAlteracoes) {
            "Os dados da turma '$nomeTurma' foram sincronizados com sucesso.\n\n" +
                    "$totalDisciplinas disciplinas\n" +
                    "$totalAlunos alunos\n" +
                    "$totalNotas registros de notas"
        } else {
            "Os dados da turma '$nomeTurma' ja estao atualizados na nuvem.\n\n" +
                    "$totalDisciplinas disciplinas\n" +
                    "$totalAlunos alunos\n" +
                    "$totalNotas registros de notas"
        }

        MaterialAlertDialogBuilder(context)
            .setTitle(context.getString(R.string.backup_concluido_2))
            .setMessage(mensagem)
            .setCancelable(true)
            .setPositiveButton("Fechar") { dialog, _ ->
                dialog.dismiss()
                onDismiss?.invoke()
                if (temAlteracoes) incrementarContadorSucesso(KEY_BACKUP_SUCCESS_COUNT)
            }
            .show()
    }

    // ============================================
    // DIALOGO DE SUCESSO DE RESTAURACAO
    // ============================================
    fun mostrarSucessoRestauracao(
        sucessos: Int,
        falhas: Int,
        onDismiss: (() -> Unit)? = null
    ) {
        val total = sucessos + falhas
        val mensagem = if (falhas == 0) {
            "Todos os backups foram restaurados com sucesso.\n\n$total turmas recuperadas"
        } else {
            "Restauracao parcialmente concluida.\n\n" +
                    "$sucessos turmas restauradas\n" +
                    "$falhas com problemas"
        }

        MaterialAlertDialogBuilder(context)
            .setTitle(context.getString(R.string.restauracao_concluida))
            .setMessage(mensagem)
            .setCancelable(true)
            .setPositiveButton("Fechar") { dialog, _ ->
                dialog.dismiss()
                onDismiss?.invoke()
                if (sucessos > 0) incrementarContadorSucesso(KEY_RESTORE_SUCCESS_COUNT)
            }
            .show()
    }

    // ============================================
    // DIALOGO DE AVALIACAO
    // ============================================
    fun mostrarPedidoAvaliacao() {
        val ultimoPedido = prefs.getLong(KEY_LAST_RATING_REQUEST, 0)
        val agora = System.currentTimeMillis()
        val diasDesdeUltimoPedido = (agora - ultimoPedido) / (1000 * 60 * 60 * 24)

        if (diasDesdeUltimoPedido < RATING_INTERVAL_DAYS) return

        MaterialAlertDialogBuilder(context)
            .setTitle(context.getString(R.string.avaliar_aplicativo))
            .setMessage(context.getString(R.string.a_sua_opiniao_e_importante_para_continuarmos_melho))
            .setCancelable(true)
            .setPositiveButton("Avaliar") { dialog, _ ->
                prefs.edit().putLong(KEY_LAST_RATING_REQUEST, System.currentTimeMillis()).apply()
                abrirPlayStore()
                dialog.dismiss()
            }
            .setNegativeButton(context.getString(R.string.mais_tarde)) { dialog, _ ->
                resetarContadores()
                dialog.dismiss()
            }
            .show()
    }

    // ============================================
    // DIALOGO DE ERRO
    // ============================================
    fun mostrarErro(
        titulo: String,
        mensagem: String,
        onDismiss: (() -> Unit)? = null
    ) {
        MaterialAlertDialogBuilder(context)
            .setTitle(titulo)
            .setMessage(mensagem)
            .setCancelable(true)
            .setPositiveButton("Fechar") { dialog, _ ->
                dialog.dismiss()
                onDismiss?.invoke()
            }
            .show()
    }

    // ============================================
    // DIALOGO DE CONFIRMACAO
    // ============================================
    fun mostrarConfirmacao(
        titulo: String,
        mensagem: String,
        textoBotaoPositivo: String = "Confirmar",
        textoBotaoNegativo: String = "Cancelar",
        onConfirmar: () -> Unit,
        onCancelar: (() -> Unit)? = null
    ) {
        MaterialAlertDialogBuilder(context)
            .setTitle(titulo)
            .setMessage(mensagem)
            .setCancelable(true)
            .setPositiveButton(textoBotaoPositivo) { dialog, _ ->
                dialog.dismiss()
                onConfirmar()
            }
            .setNegativeButton(textoBotaoNegativo) { dialog, _ ->
                dialog.dismiss()
                onCancelar?.invoke()
            }
            .show()
    }

    // ============================================
    // DIALOGO DE SUCESSO DE BACKUP COM CODIGO
    // ============================================
    fun mostrarSucessoBackupComCodigo(
        nomeTurma: String,
        codigoUnico: String,
        totalDisciplinas: Int,
        totalAlunos: Int,
        totalNotas: Int,
        onDismiss: (() -> Unit)? = null
    ) {
        val mensagem = "Backup da turma '$nomeTurma' concluido com sucesso.\n\n" +
                "Codigo de restauracao: $codigoUnico\n\n" +
                "Guarde este codigo para restaurar esta turma em qualquer dispositivo.\n\n" +
                "$totalDisciplinas disciplinas\n" +
                "$totalAlunos alunos\n" +
                "$totalNotas notas"

        MaterialAlertDialogBuilder(context)
            .setTitle(context.getString(R.string.backup_realizado))
            .setMessage(mensagem)
            .setCancelable(false)
            .setPositiveButton(context.getString(R.string.copiar_codigo_2)) { dialog, _ ->
                copiarParaClipboard(codigoUnico)
                Toast.makeText(context, context.getString(R.string.codigo_copiado_4), Toast.LENGTH_SHORT).show()
                dialog.dismiss()
                onDismiss?.invoke()
            }
            .setNegativeButton("Fechar") { dialog, _ ->
                dialog.dismiss()
                onDismiss?.invoke()
            }
            .show()
    }

    // ============================================
    // DIALOGO DE SUCESSO DE RESTAURACAO UNICA
    // ============================================
    fun mostrarSucessoRestauracaoUnica(
        nomeTurma: String,
        totalDisciplinas: Int,
        totalAlunos: Int,
        totalNotas: Int,
        onDismiss: (() -> Unit)? = null
    ) {
        val mensagem = "A turma '$nomeTurma' foi restaurada com sucesso.\n\n" +
                "$totalDisciplinas disciplinas\n" +
                "$totalAlunos alunos\n" +
                "$totalNotas notas"

        MaterialAlertDialogBuilder(context)
            .setTitle(context.getString(R.string.restauracao_concluida))
            .setMessage(mensagem)
            .setCancelable(false)
            .setPositiveButton("Fechar") { dialog, _ ->
                dialog.dismiss()
                onDismiss?.invoke()
            }
            .show()
    }

    // ============================================
    // FUNCOES AUXILIARES
    // ============================================
    private fun incrementarContadorSucesso(chave: String) {
        val contador = prefs.getInt(chave, 0) + 1
        prefs.edit().putInt(chave, contador).apply()

        val totalSucessos = prefs.getInt(KEY_BACKUP_SUCCESS_COUNT, 0) +
                prefs.getInt(KEY_RESTORE_SUCCESS_COUNT, 0)

        if (totalSucessos >= SUCCESS_COUNT_FOR_RATING) {
            mostrarPedidoAvaliacao()
        }
    }

    private fun resetarContadores() {
        prefs.edit()
            .putInt(KEY_BACKUP_SUCCESS_COUNT, 0)
            .putInt(KEY_RESTORE_SUCCESS_COUNT, 0)
            .apply()
    }

    private fun abrirPlayStore() {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}"))
            context.startActivity(intent)
        } catch (e: Exception) {
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")
            )
            context.startActivity(intent)
        }
    }

    private fun copiarParaClipboard(texto: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Codigo de Backup", texto)
        clipboard.setPrimaryClip(clip)
    }
}
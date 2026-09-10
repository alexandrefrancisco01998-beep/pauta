package com.ap.pautaa.main.backup

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.entity.Turma
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * BackupTurmaViewModel — APP DO PROFESSOR.
 *
 * Equivalente ao RestaurarBackupViewModel, mas para o sentido
 * inverso: enviar uma turma (com disciplinas, alunos e notas) para a
 * nuvem. Sem nada de Android View (sem ProgressDialog/AlertDialog) —
 * o estado sai por [estado] e quem desenha é o BackupTurmaScreen
 * (Compose).
 *
 * O trabalho de fato (montar o pacote e chamar o servidor) mora em
 * [BackupTurmaEnviador], compartilhado com o BackupWorker (backup
 * automático em segundo plano) — este ViewModel só cuida do estado
 * de tela em cima desse motor comum.
 *
 * Mensagens em linguagem simples: "guardar na nuvem" em vez de
 * "backup", sem citar Firestore/Cloud Function ao usuário.
 *
 * Cada instância cuida de UMA turma por vez — se o app precisar
 * disparar o backup de outra turma, basta chamar [pedirConfirmacao]
 * de novo com a nova turma.
 */
class BackupTurmaViewModel(
    private val context: Context,
    private val appDatabase: AppDatabase,
    private val alunoHelper: AlunoHelper,
) : ViewModel() {

    private val _estado = MutableStateFlow<EstadoBackupTurma>(EstadoBackupTurma.Ocioso)
    val estado: StateFlow<EstadoBackupTurma> = _estado.asStateFlow()

    /** Chamado quando o usuário toca no ícone de guardar/backup do card da turma. */
    fun pedirConfirmacao(turma: Turma) {
        val logado = FirebaseAuth.getInstance().currentUser != null
        if (!logado) {
            _estado.value = EstadoBackupTurma.Erro(
                titulo = "Não foi possível continuar",
                mensagem = "Entre na sua conta para guardar esta turma na nuvem."
            )
            return
        }
        _estado.value = EstadoBackupTurma.ConfirmarBackup(turma)
    }

    /** Usuário cancelou no diálogo de confirmação. */
    fun cancelar() {
        _estado.value = EstadoBackupTurma.Ocioso
    }

    /** Fecha o resultado (sucesso ou erro) e volta ao estado inicial. */
    fun fechar() {
        _estado.value = EstadoBackupTurma.Ocioso
    }

    /** Usuário confirmou — inicia o envio da turma para a nuvem. */
    fun confirmarBackup(turma: Turma) {
        _estado.value = EstadoBackupTurma.EmProgresso("Preparando os dados da turma...")

        viewModelScope.launch(Dispatchers.IO) {
            val resultado = BackupTurmaEnviador.enviar(
                context = context,
                appDatabase = appDatabase,
                alunoHelper = alunoHelper,
                turma = turma,
                onProgresso = { mensagem ->
                    _estado.value = EstadoBackupTurma.EmProgresso(mensagem)
                }
            )

            withContext(Dispatchers.Main) {
                _estado.value = when (resultado) {
                    is BackupTurmaEnviador.Resultado.Sucesso -> EstadoBackupTurma.Concluido(
                        codigoTurma = resultado.codigoTurma,
                        totalAlunos = resultado.totalAlunos,
                        totalDisciplinas = resultado.totalDisciplinas,
                        totalNotas = resultado.totalNotas
                    )
                    is BackupTurmaEnviador.Resultado.Falha -> EstadoBackupTurma.Erro(
                        titulo = "Não foi possível guardar",
                        mensagem = resultado.mensagemAmigavel
                    )
                }
            }
        }
    }

    class Factory(
        private val context: Context,
        private val appDatabase: AppDatabase,
        private val alunoHelper: AlunoHelper,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(BackupTurmaViewModel::class.java)) {
                return BackupTurmaViewModel(
                    context = context.applicationContext,
                    appDatabase = appDatabase,
                    alunoHelper = alunoHelper
                ) as T
            }
            throw IllegalArgumentException("ViewModel desconhecido: ${modelClass.name}")
        }
    }
}

/** Estado da tela de guardar uma turma na nuvem, em linguagem simples. */
sealed class EstadoBackupTurma {
    data object Ocioso : EstadoBackupTurma()
    data class ConfirmarBackup(val turma: Turma) : EstadoBackupTurma()
    data class EmProgresso(val mensagem: String) : EstadoBackupTurma()
    data class Concluido(
        val codigoTurma: String,
        val totalAlunos: Int,
        val totalDisciplinas: Int,
        val totalNotas: Int
    ) : EstadoBackupTurma()
    data class Erro(val titulo: String, val mensagem: String) : EstadoBackupTurma()
}

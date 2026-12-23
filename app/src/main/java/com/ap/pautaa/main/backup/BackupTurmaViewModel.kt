package com.ap.pautaa.main.backup

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R
import com.ap.pautaa.backupautmatico.BackupAgendador
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.worker.NotasSyncWorker
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BackupTurmaViewModel(
    private val context: Context,
    private val appDatabase: AppDatabase,
    private val alunoHelper: AlunoHelper,
) : ViewModel() {

    private val _estado = MutableStateFlow<EstadoBackupTurma>(EstadoBackupTurma.Ocioso)
    val estado: StateFlow<EstadoBackupTurma> = _estado.asStateFlow()

    fun pedirConfirmacao(turma: Turma) {
        val logado = FirebaseAuth.getInstance().currentUser != null
        if (!logado) {
            _estado.value = EstadoBackupTurma.Erro(
                titulo = context.getString(R.string.backup_erro_titulo_nao_continuar),
                mensagem = context.getString(R.string.backup_enviador_msg_conta_guardar)
            )
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val totalPendentes = try {
                appDatabase.notaPendenteDao().getQuantidadePendentes()
            } catch (e: Exception) {
                0
            }
            withContext(Dispatchers.Main) {
                _estado.value = EstadoBackupTurma.ConfirmarBackup(turma, totalPendentes)
            }
        }
    }

    fun cancelar() {
        _estado.value = EstadoBackupTurma.Ocioso
    }

    fun fechar() {
        _estado.value = EstadoBackupTurma.Ocioso
    }

    fun confirmarBackup(turma: Turma) {
        _estado.value = EstadoBackupTurma.EmProgresso(context.getString(R.string.backup_enviador_progresso_preparando))

        // agendaWorker para notas pendentes
        NotasSyncWorker.agendar(context)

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
                    is BackupTurmaEnviador.Resultado.Sucesso -> {
                        BackupAgendador.salvarDataUltimoBackup(context)
                        EstadoBackupTurma.Concluido(
                            codigoTurma = resultado.codigoTurma,
                            totalAlunos = resultado.totalAlunos,
                            totalDisciplinas = resultado.totalDisciplinas,
                            totalNotas = resultado.totalNotas
                        )
                    }
                    is BackupTurmaEnviador.Resultado.Falha -> EstadoBackupTurma.Erro(
                        titulo = context.getString(R.string.online_erro_criar_sala, "").removeSuffix(": "),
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
            throw IllegalArgumentException(
                context.getString(R.string.backup_factory_viewmodel_desconhecido, modelClass.name)
            )
        }
    }
}

sealed class EstadoBackupTurma {
    data object Ocioso : EstadoBackupTurma()
    data class ConfirmarBackup(val turma: Turma, val totalPendentes: Int = 0) : EstadoBackupTurma()
    data class EmProgresso(val mensagem: String) : EstadoBackupTurma()
    data class Concluido(
        val codigoTurma: String,
        val totalAlunos: Int,
        val totalDisciplinas: Int,
        val totalNotas: Int
    ) : EstadoBackupTurma()
    data class Erro(val titulo: String, val mensagem: String) : EstadoBackupTurma()
}

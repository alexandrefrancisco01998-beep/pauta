package com.ap.pautaa

import android.app.ProgressDialog
import android.content.Context
import android.util.Log
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.repositorio.NotaRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import android.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.content.Intent
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.main.MainActivity
import com.google.gson.Gson
import kotlinx.coroutines.delay

class BackupManager(
    private val context: Context,
    private val appDatabase: AppDatabase,
    private val alunoHelper: AlunoHelper,
    private val googleDriveHelper: GoogleDriveHelper
) {
    companion object {
        private const val TAG = "BackupManager"
        private const val BACKUP_VERSION = "3.5.0_COM_CODIGO_ALUNO"
        private const val CODIGO_TURMA_LENGTH = 8
        private const val CODIGO_ALUNO_LENGTH = 6
    }

    private var progressDialog: ProgressDialog? = null
    private val dialogManager = ModernDialogManager(context)

    private fun gerarCodigoUnicoTurma(turmaId: Long, turmaNome: String): String {
        val seed = "$turmaId-$turmaNome-PAUTAA-OFICIAL"
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(seed.toByteArray())

        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val codigo = hash.take(8).map { byte ->
            val index = (byte.toInt() and 0xFF) % chars.length
            chars[index]
        }.joinToString("")

        return "${codigo.substring(0, 4)}-${codigo.substring(4, 8)}"
    }

    private fun gerarCodigoUnicoAluno(
        turmaId: Long,
        alunoId: Long,
        alunoNome: String,
        alunoNumero: Int
    ): String {
        val seed = "ALUNO-$turmaId-$alunoId-$alunoNome-$alunoNumero-PAUTAA"
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(seed.toByteArray())

        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val codigo = hash.take(6).map { byte ->
            val index = (byte.toInt() and 0xFF) % chars.length
            chars[index]
        }.joinToString("")

        return "${codigo.substring(0, 3)}-${codigo.substring(3, 6)}"
    }

    private suspend fun obterOuGerarCodigoTurma(turmaId: Long, turmaNome: String): String {
        return withContext(Dispatchers.IO) {
            try {
                val userId = FirebaseAuth.getInstance().currentUser?.uid
                    ?: throw SecurityException("Usuario nao autenticado")

                val backupRef = FirebaseDatabase.getInstance()
                    .getReference("backups")
                    .child(userId)
                    .child("turmas")
                    .child(turmaId.toString())

                val snapshot = backupRef.get().await()
                val codigoExistente = snapshot.child("codigoUnico").value as? String

                if (!codigoExistente.isNullOrEmpty()) {
                    Log.d(TAG, "Codigo turma existente: $codigoExistente")
                    return@withContext codigoExistente
                }

                val novoCodigo = gerarCodigoUnicoTurma(turmaId, turmaNome)
                Log.d(TAG, "Novo codigo turma gerado: $novoCodigo")
                return@withContext novoCodigo

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao obter codigo turma: ${e.message}", e)
                return@withContext gerarCodigoUnicoTurma(turmaId, turmaNome)
            }
        }
    }

    fun fazerBackupTurma(
        turma: Turma,
        onSucesso: ((String, List<CodigoAluno>) -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        val currentUser = FirebaseAuth.getInstance().currentUser

        Log.d(TAG, "INICIANDO BACKUP COM CODIGOS DE ALUNO")
        Log.d(TAG, "Turma: ${turma.nome} (ID: ${turma.id})")

        if (currentUser == null) {
            mostrarDialogoErroAutenticacao(
                mensagem = "E necessario estar conectado para realizar o backup oficial."
            )
            onErro?.invoke("Usuario nao autenticado")
            return
        }

        // MOSTRAR DIALOGO DE CONFIRMACAO ANTES DE COMEÇAR O BACKUP
        mostrarDialogoConfirmacaoBackup(
            nomeTurma = turma.nome ?: "Turma",
            onConfirmar = {
                // Só depois da confirmacao é que inicia o backup
                executarBackupTurma(turma, onSucesso, onErro)
            },
            onCancelar = {
                onErro?.invoke("Backup cancelado pelo usuario")
            }
        )
    }

    // Metodo separado para executar o backup apos confirmacao
    private fun executarBackupTurma(
        turma: Turma,
        onSucesso: ((String, List<CodigoAluno>) -> Unit)?,
        onErro: ((String) -> Unit)?
    ) {
        val currentUser = FirebaseAuth.getInstance().currentUser ?: return

        mostrarProgresso("Gerando codigos individuais de alunos...")

        val userId = currentUser.uid
        val firebaseDb = FirebaseDatabase.getInstance()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val codigoTurma = obterOuGerarCodigoTurma(turma.id, turma.nome ?: "")

                val backupRefPrincipal = firebaseDb.getReference("backups")
                    .child(userId)
                    .child("turmas")
                    .child(turma.id.toString())

                val backupRefCodigo = firebaseDb.getReference("backups_codigo")
                    .child(codigoTurma.replace("-", ""))

                val alunosDaTurma = try {
                    alunoHelper.getAlunosByTurma(turma.id)
                } catch (e: Exception) {
                    emptyList()
                }

                if (alunosDaTurma.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        dismissProgresso()
                        mostrarDialogoValidacaoFalhou(
                            titulo = "Validacao Falhou",
                            mensagem = "A turma nao possui alunos cadastrados."
                        )
                        onErro?.invoke("Nenhum aluno encontrado")
                    }
                    return@launch
                }

                val disciplinas = try {
                    appDatabase.disciplinaDao().buscarPorTurmaIdSync(turma.id)
                } catch (e: Exception) {
                    emptyList()
                }

                if (disciplinas.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        dismissProgresso()
                        mostrarDialogoValidacaoFalhou(
                            titulo = "Validacao Falhou",
                            mensagem = "A turma nao possui disciplinas cadastradas."
                        )
                        onErro?.invoke("Nenhuma disciplina encontrada")
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    atualizarProgresso("Processando ${disciplinas.size} disciplinas e ${alunosDaTurma.size} alunos...")
                }

                val listaCodigosAlunos = mutableListOf<CodigoAluno>()

                var totalNotas = 0
                val disciplinasComDados = disciplinas.mapNotNull { disciplina ->
                    val alunosComNotas = alunosDaTurma.map { aluno ->
                        val codigoAluno = gerarCodigoUnicoAluno(
                            turmaId = turma.id,
                            alunoId = aluno.id,
                            alunoNome = aluno.nome ?: "",
                            alunoNumero = aluno.numero ?: 0
                        )

                        if (listaCodigosAlunos.none { it.alunoId == aluno.id }) {
                            listaCodigosAlunos.add(
                                CodigoAluno(
                                    alunoId = aluno.id,
                                    alunoNome = aluno.nome ?: "",
                                    alunoNumero = aluno.numero ?: 0,
                                    codigoUnico = codigoAluno
                                )
                            )
                        }

                        val notaRepository = NotaRepository(context)
                        val notasMap = try {
                            notaRepository.getNotasByAlunoAndDisciplina(
                                alunoId = aluno.id,
                                disciplinaId = disciplina.id
                            )
                        } catch (e: Exception) {
                            emptyMap()
                        }

                        val notasForFirebase = notasMap.mapKeys { (campoIndice, _) ->
                            "campo_$campoIndice"
                        }
                        totalNotas += notasForFirebase.size

                        hashMapOf(
                            "id" to aluno.id,
                            "nome" to (aluno.nome ?: ""),
                            "genero" to (aluno.genero ?: ""),
                            "idade" to (aluno.idade ?: 0),
                            "numero" to (aluno.numero ?: 0),
                            "codigoUnicoAluno" to codigoAluno,
                            "temDeficiencia" to (aluno.temDeficiencia ?: false),
                            "tipoDeficiencia" to (aluno.tipoDeficiencia ?: ""),
                            "ehOrfao" to (aluno.ehOrfao ?: false),
                            "tipoOrfao" to (aluno.tipoOrfao ?: ""),
                            "turmaId" to turma.id,
                            "notas" to notasForFirebase
                        )
                    }

                    hashMapOf(
                        "id" to disciplina.id,
                        "nome" to (disciplina.nome ?: ""),
                        "professorNome" to (disciplina.prof ?: ""),
                        "nomecarga" to (disciplina.nomecarga ?: ""),
                        "descricao" to (disciplina.descricao ?: ""),
                        "turmaId" to disciplina.turmaId,
                        "alunos" to alunosComNotas
                    )
                }

                val alunosIndexRef = firebaseDb.getReference("alunos_codigo")

                for (codigoAluno in listaCodigosAlunos) {
                    val codigoLimpo = codigoAluno.codigoUnico.replace("-", "")

                    val dadosPublicos = hashMapOf(
                        "alunoNome" to codigoAluno.alunoNome,
                        "alunoNumero" to codigoAluno.alunoNumero,
                        "turmaNome" to (turma.nome ?: ""),
                        "turmaClasse" to (turma.classe ?: ""),
                        "codigoTurma" to codigoTurma,
                        "timestampGeracao" to System.currentTimeMillis()
                    )

                    alunosIndexRef.child(codigoLimpo).setValue(dadosPublicos).await()
                }

                Log.d(TAG, "${listaCodigosAlunos.size} codigos de alunos gerados e salvos")

                val turmaData = hashMapOf(
                    "id" to turma.id,
                    "nome" to (turma.nome ?: ""),
                    "descricao" to (turma.descricao ?: ""),
                    "classe" to (turma.classe ?: ""),
                    "diretor" to (turma.diretor ?: ""),
                    "cor" to (turma.cor ?: "")
                )

                val backupCompleto = hashMapOf(
                    "turma" to turmaData,
                    "disciplinas" to disciplinasComDados,
                    "codigosAlunos" to listaCodigosAlunos.map {
                        hashMapOf(
                            "alunoNome" to it.alunoNome,
                            "alunoNumero" to it.alunoNumero,
                            "codigoUnico" to it.codigoUnico
                        )
                    },
                    "estatisticas" to hashMapOf(
                        "totalDisciplinas" to disciplinasComDados.size,
                        "totalAlunos" to alunosDaTurma.size,
                        "totalNotas" to totalNotas
                    ),
                    "metadados" to hashMapOf(
                        "backupTimestamp" to System.currentTimeMillis(),
                        "versaoSistema" to BACKUP_VERSION,
                        "dispositivo" to android.os.Build.MODEL,
                        "usuarioId" to userId
                    ),
                    "codigoUnico" to codigoTurma,
                    "userId" to userId
                )

                withContext(Dispatchers.Main) {
                    atualizarProgresso("Salvando backup no Firebase...")
                }

                backupRefPrincipal.setValue(backupCompleto).await()
                Log.d(TAG, "Backup salvo em: backups/$userId/turmas/${turma.id}")

                backupRefCodigo.setValue(backupCompleto).await()
                Log.d(TAG, "Backup salvo em: backups_codigo/${codigoTurma.replace("-", "")}")

                val codigoHelper = CodigoHelper(context)
                codigoHelper.salvarCodigo(
                    turmaId = turma.id,
                    codigoUnico = codigoTurma,
                    turmaNome = turma.nome ?: ""
                )
                Log.d(TAG, "Codigo salvo localmente no SQLite")

                withContext(Dispatchers.Main) {
                    dismissProgresso()
                    mostrarDialogoBackupSucesso(
                        codigoTurma = codigoTurma,
                        totalAlunos = listaCodigosAlunos.size,
                        totalDisciplinas = disciplinasComDados.size,
                        totalNotas = totalNotas,
                        listaCodigosAlunos = listaCodigosAlunos
                    )
                    onSucesso?.invoke(codigoTurma, listaCodigosAlunos)
                }

            } catch (e: Exception) {
                Log.e(TAG, "ERRO NO BACKUP", e)

                withContext(Dispatchers.Main) {
                    dismissProgresso()
                    mostrarDialogoErroBackup(
                        mensagem = "Falha: ${e.message}"
                    )
                    onErro?.invoke(e.message ?: "Erro desconhecido")
                }
            }
        }
    }

    // Dialogo de confirmacao antes do backup
    private fun mostrarDialogoConfirmacaoBackup(
        nomeTurma: String,
        onConfirmar: () -> Unit,
        onCancelar: () -> Unit
    ) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Confirmar Backup")
            .setMessage(
                "Deseja realizar o backup da turma '$nomeTurma'?\n\n" +
                        "O backup inclui:\n" +
                        "- Dados da turma\n" +
                        "- Disciplinas\n" +
                        "- Alunos\n" +
                        "- Notas\n" +
                        "- Codigos individuais dos alunos\n\n" +
                        "Os dados serao salvos na nuvem e poderao ser restaurados posteriormente."
            )
            .setPositiveButton("Sim, Fazer Backup") { dialog, _ ->
                dialog.dismiss()
                onConfirmar()
            }
            .setNegativeButton("Cancelar") { dialog, _ ->
                dialog.dismiss()
                onCancelar()
            }
            .setNeutralButton("Ver Detalhes") { dialog, _ ->
                dialog.dismiss()
                mostrarDialogoDetalhesBackup(nomeTurma, onConfirmar, onCancelar)
            }
            .show()
    }

    // Dialogo com detalhes do backup
    private fun mostrarDialogoDetalhesBackup(
        nomeTurma: String,
        onConfirmar: () -> Unit,
        onCancelar: () -> Unit
    ) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Detalhes do Backup")
            .setMessage(
                "O que sera salvo:\n\n" +
                        "1. INFORMACOES DA TURMA\n" +
                        "   - Nome, classe, diretor\n" +
                        "   - Cor e descricao\n\n" +
                        "2. DISCIPLINAS\n" +
                        "   - Nome da disciplina\n" +
                        "   - Professor responsavel\n" +
                        "   - Carga horaria\n\n" +
                        "3. ALUNOS\n" +
                        "   - Nome completo\n" +
                        "   - Numero\n" +
                        "   - Genero e idade\n" +
                        "   - Informacoes de saude\n\n" +
                        "4. NOTAS\n" +
                        "   - Todas as avaliacoes\n" +
                        "   - Por disciplina\n\n" +
                        "5. CODIGOS INDIVIDUAIS\n" +
                        "   - Codigo para cada aluno\n" +
                        "   - Permite consulta pelos encarregados\n\n" +
                        "O backup e seguro e so pode ser acessado por voce."
            )
            .setPositiveButton("Fazer Backup Agora") { dialog, _ ->
                dialog.dismiss()
                onConfirmar()
            }
            .setNegativeButton("Cancelar") { dialog, _ ->
                dialog.dismiss()
                onCancelar()
            }
            .show()
    }
    fun fazerBackupSilencioso(
        turma: Turma,
        onSucesso: ((String, List<CodigoAluno>) -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        val currentUser = FirebaseAuth.getInstance().currentUser

        Log.d(TAG, "INICIANDO BACKUP SILENCIOSO COM CODIGOS DE ALUNO")
        Log.d(TAG, "Turma: ${turma.nome} (ID: ${turma.id})")

        if (currentUser == null) {
            onErro?.invoke("Usuario nao autenticado")
            return
        }

        val userId = currentUser.uid
        val firebaseDb = FirebaseDatabase.getInstance()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val codigoTurma = obterOuGerarCodigoTurma(turma.id, turma.nome ?: "")

                val backupRefPrincipal = firebaseDb.getReference("backups")
                    .child(userId)
                    .child("turmas")
                    .child(turma.id.toString())

                val backupRefCodigo = firebaseDb.getReference("backups_codigo")
                    .child(codigoTurma.replace("-", ""))

                val alunosDaTurma = try {
                    alunoHelper.getAlunosByTurma(turma.id)
                } catch (e: Exception) {
                    emptyList()
                }

                if (alunosDaTurma.isEmpty()) {
                    onErro?.invoke("Nenhum aluno encontrado")
                    return@launch
                }

                val disciplinas = try {
                    appDatabase.disciplinaDao().buscarPorTurmaIdSync(turma.id)
                } catch (e: Exception) {
                    emptyList()
                }

                if (disciplinas.isEmpty()) {
                    onErro?.invoke("Nenhuma disciplina encontrada")
                    return@launch
                }

                val listaCodigosAlunos = mutableListOf<CodigoAluno>()

                var totalNotas = 0
                val disciplinasComDados = disciplinas.mapNotNull { disciplina ->
                    val alunosComNotas = alunosDaTurma.map { aluno ->
                        val codigoAluno = gerarCodigoUnicoAluno(
                            turmaId = turma.id,
                            alunoId = aluno.id,
                            alunoNome = aluno.nome ?: "",
                            alunoNumero = aluno.numero ?: 0
                        )

                        if (listaCodigosAlunos.none { it.alunoId == aluno.id }) {
                            listaCodigosAlunos.add(
                                CodigoAluno(
                                    alunoId = aluno.id,
                                    alunoNome = aluno.nome ?: "",
                                    alunoNumero = aluno.numero ?: 0,
                                    codigoUnico = codigoAluno
                                )
                            )
                        }

                        val notaRepository = NotaRepository(context)
                        val notasMap = try {
                            notaRepository.getNotasByAlunoAndDisciplina(
                                alunoId = aluno.id,
                                disciplinaId = disciplina.id
                            )
                        } catch (e: Exception) {
                            emptyMap()
                        }

                        val notasForFirebase = notasMap.mapKeys { (campoIndice, _) ->
                            "campo_$campoIndice"
                        }
                        totalNotas += notasForFirebase.size

                        hashMapOf(
                            "id" to aluno.id,
                            "nome" to (aluno.nome ?: ""),
                            "genero" to (aluno.genero ?: ""),
                            "idade" to (aluno.idade ?: 0),
                            "numero" to (aluno.numero ?: 0),
                            "codigoUnicoAluno" to codigoAluno,
                            "temDeficiencia" to (aluno.temDeficiencia ?: false),
                            "tipoDeficiencia" to (aluno.tipoDeficiencia ?: ""),
                            "ehOrfao" to (aluno.ehOrfao ?: false),
                            "tipoOrfao" to (aluno.tipoOrfao ?: ""),
                            "turmaId" to turma.id,
                            "notas" to notasForFirebase
                        )
                    }

                    hashMapOf(
                        "id" to disciplina.id,
                        "nome" to (disciplina.nome ?: ""),
                        "professorNome" to (disciplina.prof ?: ""),
                        "nomecarga" to (disciplina.nomecarga ?: ""),
                        "descricao" to (disciplina.descricao ?: ""),
                        "turmaId" to disciplina.turmaId,
                        "alunos" to alunosComNotas
                    )
                }

                val alunosIndexRef = firebaseDb.getReference("alunos_codigo")

                for (codigoAluno in listaCodigosAlunos) {
                    val codigoLimpo = codigoAluno.codigoUnico.replace("-", "")
                    val dadosPublicos = hashMapOf(
                        "alunoNome" to codigoAluno.alunoNome,
                        "alunoNumero" to codigoAluno.alunoNumero,
                        "turmaNome" to (turma.nome ?: ""),
                        "turmaClasse" to (turma.classe ?: ""),
                        "codigoTurma" to codigoTurma,
                        "timestampGeracao" to System.currentTimeMillis()
                    )
                    alunosIndexRef.child(codigoLimpo).setValue(dadosPublicos).await()
                }

                Log.d(TAG, "${listaCodigosAlunos.size} codigos de alunos gerados e salvos")

                val turmaData = hashMapOf(
                    "id" to turma.id,
                    "nome" to (turma.nome ?: ""),
                    "descricao" to (turma.descricao ?: ""),
                    "classe" to (turma.classe ?: ""),
                    "diretor" to (turma.diretor ?: ""),
                    "cor" to (turma.cor ?: "")
                )

                val backupCompleto = hashMapOf(
                    "turma" to turmaData,
                    "disciplinas" to disciplinasComDados,
                    "codigosAlunos" to listaCodigosAlunos.map {
                        hashMapOf(
                            "alunoNome" to it.alunoNome,
                            "alunoNumero" to it.alunoNumero,
                            "codigoUnico" to it.codigoUnico
                        )
                    },
                    "estatisticas" to hashMapOf(
                        "totalDisciplinas" to disciplinasComDados.size,
                        "totalAlunos" to alunosDaTurma.size,
                        "totalNotas" to totalNotas
                    ),
                    "metadados" to hashMapOf(
                        "backupTimestamp" to System.currentTimeMillis(),
                        "versaoSistema" to BACKUP_VERSION,
                        "dispositivo" to android.os.Build.MODEL,
                        "usuarioId" to userId
                    ),
                    "codigoUnico" to codigoTurma,
                    "userId" to userId
                )

                backupRefPrincipal.setValue(backupCompleto).await()
                backupRefCodigo.setValue(backupCompleto).await()

                val codigoHelper = CodigoHelper(context)
                codigoHelper.salvarCodigo(
                    turmaId = turma.id,
                    codigoUnico = codigoTurma,
                    turmaNome = turma.nome ?: ""
                )
                Log.d(TAG, "Codigo salvo localmente no SQLite")

                onSucesso?.invoke(codigoTurma, listaCodigosAlunos)

            } catch (e: Exception) {
                Log.e(TAG, "ERRO NO BACKUP SILENCIOSO", e)
                onErro?.invoke(e.message ?: "Erro desconhecido")
            }
        }
    }

    fun fazerBackupParaGoogleDrive(
        turma: Turma,
        googleDriveHelper: GoogleDriveHelper,
        onSucesso: ((String) -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        val currentUser = FirebaseAuth.getInstance().currentUser

        Log.d(TAG, "BACKUP PARA GOOGLE DRIVE")
        Log.d(TAG, "Turma: ${turma.nome} (ID: ${turma.id})")

        if (currentUser == null) {
            mostrarDialogoErroAutenticacao(
                mensagem = "E necessario estar conectado para realizar o backup."
            )
            onErro?.invoke("Usuario nao autenticado")
            return
        }

        // MOSTRAR DIALOGO DE CONFIRMACAO ANTES DO BACKUP DO GOOGLE DRIVE
        mostrarDialogoConfirmacaoBackupDrive(
            nomeTurma = turma.nome ?: "Turma",
            onConfirmar = {
                executarBackupGoogleDrive(turma, googleDriveHelper, onSucesso, onErro)
            },
            onCancelar = {
                onErro?.invoke("Backup cancelado pelo usuario")
            }
        )
    }

    // Dialogo de confirmacao para Google Drive
    private fun mostrarDialogoConfirmacaoBackupDrive(
        nomeTurma: String,
        onConfirmar: () -> Unit,
        onCancelar: () -> Unit
    ) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Confirmar Backup Google Drive")
            .setMessage(
                "Deseja salvar o backup da turma '$nomeTurma' no Google Drive?\n\n" +
                        "O backup inclui:\n" +
                        "- Dados da turma\n" +
                        "- Disciplinas\n" +
                        "- Alunos\n" +
                        "- Notas\n" +
                        "- Codigos individuais dos alunos\n\n" +
                        "ATENCAO: Voce precisa estar logado no Google Drive.\n" +
                        "Ocupara espaco no seu armazenamento do Google."
            )
            .setPositiveButton("Sim, Salvar no Drive") { dialog, _ ->
                dialog.dismiss()
                onConfirmar()
            }
            .setNegativeButton("Cancelar") { dialog, _ ->
                dialog.dismiss()
                onCancelar()
            }
            .show()
    }

    // Metodo separado para executar backup do Google Drive
    private fun executarBackupGoogleDrive(
        turma: Turma,
        googleDriveHelper: GoogleDriveHelper,
        onSucesso: ((String) -> Unit)?,
        onErro: ((String) -> Unit)?
    ) {
        val currentUser = FirebaseAuth.getInstance().currentUser ?: return

        CoroutineScope(Dispatchers.Main).launch {
            mostrarProgresso("Preparando backup para Google Drive...")

            val userId = currentUser.uid

            withContext(Dispatchers.IO) {
                try {
                    val codigoTurma = obterOuGerarCodigoTurma(turma.id, turma.nome ?: "")

                    val alunosDaTurma = try {
                        alunoHelper.getAlunosByTurma(turma.id)
                    } catch (e: Exception) {
                        emptyList()
                    }

                    if (alunosDaTurma.isEmpty()) {
                        withContext(Dispatchers.Main) {
                            dismissProgresso()
                            mostrarDialogoValidacaoFalhou(
                                titulo = "Validacao Falhou",
                                mensagem = "A turma nao possui alunos cadastrados."
                            )
                            onErro?.invoke("Nenhum aluno encontrado")
                        }
                        return@withContext
                    }

                    val disciplinas = try {
                        appDatabase.disciplinaDao().buscarPorTurmaIdSync(turma.id)
                    } catch (e: Exception) {
                        emptyList()
                    }

                    if (disciplinas.isEmpty()) {
                        withContext(Dispatchers.Main) {
                            dismissProgresso()
                            mostrarDialogoValidacaoFalhou(
                                titulo = "Validacao Falhou",
                                mensagem = "A turma nao possui disciplinas cadastradas."
                            )
                            onErro?.invoke("Nenhuma disciplina encontrada")
                        }
                        return@withContext
                    }

                    withContext(Dispatchers.Main) {
                        atualizarProgresso("Processando ${disciplinas.size} disciplinas e ${alunosDaTurma.size} alunos...")
                    }

                    val listaCodigosAlunos = mutableListOf<CodigoAluno>()

                    var totalNotas = 0
                    val disciplinasComDados = disciplinas.map { disciplina ->
                        val alunosComNotas = alunosDaTurma.map { aluno ->
                            val codigoAluno = gerarCodigoUnicoAluno(
                                turmaId = turma.id,
                                alunoId = aluno.id,
                                alunoNome = aluno.nome ?: "",
                                alunoNumero = aluno.numero ?: 0
                            )

                            if (listaCodigosAlunos.none { it.alunoId == aluno.id }) {
                                listaCodigosAlunos.add(
                                    CodigoAluno(
                                        alunoId = aluno.id,
                                        alunoNome = aluno.nome ?: "",
                                        alunoNumero = aluno.numero ?: 0,
                                        codigoUnico = codigoAluno
                                    )
                                )
                            }

                            val notaRepository = NotaRepository(context)
                            val notasMap = try {
                                notaRepository.getNotasByAlunoAndDisciplina(
                                    alunoId = aluno.id,
                                    disciplinaId = disciplina.id
                                )
                            } catch (e: Exception) {
                                emptyMap()
                            }

                            val notasForFirebase = notasMap.mapKeys { (campoIndice, _) ->
                                "campo_$campoIndice"
                            }
                            totalNotas += notasForFirebase.size

                            mapOf(
                                "id" to aluno.id,
                                "nome" to (aluno.nome ?: ""),
                                "genero" to (aluno.genero ?: ""),
                                "idade" to (aluno.idade ?: 0),
                                "numero" to (aluno.numero ?: 0),
                                "codigoUnicoAluno" to codigoAluno,
                                "temDeficiencia" to (aluno.temDeficiencia ?: false),
                                "tipoDeficiencia" to (aluno.tipoDeficiencia ?: ""),
                                "ehOrfao" to (aluno.ehOrfao ?: false),
                                "tipoOrfao" to (aluno.tipoOrfao ?: ""),
                                "turmaId" to turma.id,
                                "notas" to notasForFirebase
                            )
                        }

                        mapOf(
                            "id" to disciplina.id,
                            "nome" to (disciplina.nome ?: ""),
                            "professorNome" to (disciplina.prof ?: ""),
                            "nomecarga" to (disciplina.nomecarga ?: ""),
                            "descricao" to (disciplina.descricao ?: ""),
                            "turmaId" to disciplina.turmaId,
                            "alunos" to alunosComNotas
                        )
                    }

                    Log.d(TAG, "${listaCodigosAlunos.size} codigos de alunos gerados")

                    val turmaData = mapOf(
                        "id" to turma.id,
                        "nome" to (turma.nome ?: ""),
                        "descricao" to (turma.descricao ?: ""),
                        "classe" to (turma.classe ?: ""),
                        "diretor" to (turma.diretor ?: ""),
                        "cor" to (turma.cor ?: "")
                    )

                    val backupCompleto = mapOf(
                        "turma" to turmaData,
                        "disciplinas" to disciplinasComDados,
                        "codigosAlunos" to listaCodigosAlunos.map {
                            mapOf(
                                "alunoNome" to it.alunoNome,
                                "alunoNumero" to it.alunoNumero,
                                "codigoUnico" to it.codigoUnico
                            )
                        },
                        "estatisticas" to mapOf(
                            "totalDisciplinas" to disciplinasComDados.size,
                            "totalAlunos" to alunosDaTurma.size,
                            "totalNotas" to totalNotas
                        ),
                        "metadados" to mapOf(
                            "backupTimestamp" to System.currentTimeMillis(),
                            "versaoSistema" to BACKUP_VERSION,
                            "dispositivo" to android.os.Build.MODEL,
                            "usuarioId" to userId
                        ),
                        "codigoUnico" to codigoTurma,
                        "userId" to userId
                    )

                    val gson = com.google.gson.Gson()
                    val dadosJson = gson.toJson(backupCompleto)

                    Log.d(TAG, "JSON gerado: ${dadosJson.length} caracteres")

                    withContext(Dispatchers.Main) {
                        atualizarProgresso("Enviando para Google Drive...")

                        googleDriveHelper.fazerBackupParaDrive(
                            turmaId = turma.id,
                            turmaNome = turma.nome ?: "",
                            dadosJson = dadosJson,
                            onSucesso = { fileId ->
                                dismissProgresso()
                                mostrarDialogoBackupDriveSucesso(
                                    codigoTurma = codigoTurma,
                                    totalAlunos = listaCodigosAlunos.size,
                                    totalDisciplinas = disciplinasComDados.size,
                                    totalNotas = totalNotas
                                )
                                onSucesso?.invoke(fileId)
                            },
                            onErro = { erro ->
                                dismissProgresso()
                                mostrarDialogoErroBackup(
                                    mensagem = "Falha: $erro"
                                )
                                onErro?.invoke(erro)
                            }
                        )
                    }

                } catch (e: Exception) {
                    Log.e(TAG, "ERRO NO BACKUP DRIVE", e)

                    withContext(Dispatchers.Main) {
                        dismissProgresso()
                        mostrarDialogoErroBackup(
                            mensagem = "Falha: ${e.message}"
                        )
                        onErro?.invoke(e.message ?: "Erro desconhecido")
                    }
                }
            }
        }
    }
    fun iniciarRestauracaoGoogleDrive() {
        Log.d(TAG, "Iniciando restauracao do Google Drive")

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dadosJson = googleDriveHelper.lerBackupComoString()
                    ?: throw Exception("Backup nao encontrado no Google Drive")

                withContext(Dispatchers.Main) {
                    restaurarDeGoogleDriveSimples(
                        dadosJson = dadosJson,
                        onSucesso = {
                            mostrarDialogoToast("Backup restaurado com sucesso")
                        },
                        onErro = { erro ->
                            mostrarDialogoToast(erro)
                        }
                    )
                }

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao obter backup do Drive", e)
                withContext(Dispatchers.Main) {
                    mostrarDialogoToast(e.message ?: "Erro desconhecido")
                }
            }
        }
    }

    fun restaurarDeGoogleDriveSimples(
        dadosJson: String,
        onSucesso: (() -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        Log.d(TAG, "RESTAURANDO BACKUP DO GOOGLE DRIVE")
        Log.d(TAG, "Tamanho JSON: ${dadosJson.length} caracteres")

        CoroutineScope(Dispatchers.Main).launch {
            mostrarProgresso("Restaurando backup do Google Drive...")

            withContext(Dispatchers.IO) {
                try {
                    val gson = com.google.gson.Gson()
                    val backupData = gson.fromJson(dadosJson, Map::class.java)

                    Log.d(TAG, "JSON parseado com sucesso")

                    val turmaMap = backupData["turma"] as? Map<*, *>
                        ?: throw Exception("Estrutura invalida: turma nao encontrada")

                    val turmaId = (turmaMap["id"] as? Double)?.toLong()
                        ?: throw Exception("ID da turma invalido")

                    val turmaNome = turmaMap["nome"] as? String ?: "Turma"
                    val turmaExistente = appDatabase.turmaDao().getTurmaById(turmaId)

                    if (turmaExistente != null) {
                        withContext(Dispatchers.Main) {
                            dismissProgresso()
                            mostrarDialogoConfirmacaoSubstituirTurma(
                                nomeTurma = turmaNome,
                                onConfirmar = {
                                    CoroutineScope(Dispatchers.IO).launch {
                                        executarRestauracao(backupData, onSucesso, onErro)
                                    }
                                },
                                onCancelar = {
                                    onErro?.invoke("Restauracao cancelada pelo usuario")
                                }
                            )
                        }
                        return@withContext
                    }

                    executarRestauracao(backupData, onSucesso, onErro)

                } catch (e: Exception) {
                    Log.e(TAG, "Erro ao restaurar backup: ${e.message}", e)

                    withContext(Dispatchers.Main) {
                        dismissProgresso()
                        mostrarDialogoErroRestauracao(
                            mensagem = "Falha: ${e.message}"
                        )
                        onErro?.invoke(e.message ?: "Erro desconhecido")
                    }
                }
            }
        }
    }

    private suspend fun executarRestauracao(
        backupData: Map<*, *>,
        onSucesso: (() -> Unit)?,
        onErro: ((String) -> Unit)?
    ) {
        try {
            withContext(Dispatchers.Main) {
                atualizarProgresso("Restaurando turma...")
            }

            val turmaMap = backupData["turma"] as Map<*, *>
            val turma = Turma(
                id = (turmaMap["id"] as Double).toLong(),
                nome = turmaMap["nome"] as? String ?: "",
                descricao = turmaMap["descricao"] as? String ?: "",
                classe = turmaMap["classe"] as? String ?: "",
                diretor = turmaMap["diretor"] as? String ?: "",
                cor = turmaMap["cor"] as? String ?: "#2196F3"
            )

            appDatabase.turmaDao().insertTurma(turma)
            Log.d(TAG, "Turma restaurada: ${turma.nome}")

            val disciplinasList = backupData["disciplinas"] as? List<*>
                ?: throw Exception("Disciplinas nao encontradas")

            var totalAlunos = 0
            var totalNotas = 0
            var totalDisciplinas = 0

            withContext(Dispatchers.Main) {
                atualizarProgresso("Restaurando ${disciplinasList.size} disciplinas...")
            }

            for (discMap in disciplinasList) {
                val disciplinaMap = discMap as Map<*, *>

                val disciplina = com.ap.pautaa.entity.Disciplina(
                    id = (disciplinaMap["id"] as Double).toLong(),
                    nome = disciplinaMap["nome"] as? String ?: "",
                    prof = disciplinaMap["professorNome"] as? String ?: "",
                    nomecarga = disciplinaMap["nomecarga"] as? String ?: "",
                    descricao = disciplinaMap["descricao"] as? String ?: "",
                    turmaId = (disciplinaMap["turmaId"] as Double).toLong()
                )

                appDatabase.disciplinaDao().inserir(disciplina)
                totalDisciplinas++
                Log.d(TAG, "Disciplina restaurada: ${disciplina.nome}")

                val alunosList = disciplinaMap["alunos"] as? List<*> ?: continue

                for (alunoMap in alunosList) {
                    val alunoData = alunoMap as Map<*, *>

                    val alunoId = (alunoData["id"] as Double).toLong()
                    val alunoExistente = alunoHelper.getAlunoById(alunoId)

                    if (alunoExistente == null) {
                        val aluno = Aluno(
                            id = alunoId,
                            nome = alunoData["nome"] as? String ?: "",
                            genero = alunoData["genero"] as? String ?: "",
                            idade = (alunoData["idade"] as? Double)?.toInt() ?: 0,
                            numero = (alunoData["numero"] as? Double)?.toInt() ?: 0,
                            temDeficiencia = alunoData["temDeficiencia"] as? Boolean ?: false,
                            tipoDeficiencia = alunoData["tipoDeficiencia"] as? String ?: "",
                            ehOrfao = alunoData["ehOrfao"] as? Boolean ?: false,
                            tipoOrfao = alunoData["tipoOrfao"] as? String ?: "",
                            disciplinaId = (alunoData["disciplinaId"] as? Double)?.toLong() ?: 0L,
                            codigoUnicoAluno = alunoData["codigoUnicoAluno"] as? String
                        )

                        alunoHelper.addAluno(aluno)
                        totalAlunos++
                    }

                    val notasMap = alunoData["notas"] as? Map<*, *>
                    if (notasMap != null && notasMap.isNotEmpty()) {
                        val notaRepository = NotaRepository(context)

                        for ((campoKey, valor) in notasMap) {
                            val campoStr = campoKey as String
                            val campoIndice = campoStr.replace("campo_", "").toIntOrNull()
                                ?: continue

                            notaRepository.saveNota(
                                alunoId = alunoId,
                                disciplinaId = disciplina.id,
                                campoIndice = campoIndice,
                                valor = valor.toString()
                            )
                            totalNotas++
                        }
                    }
                }
            }

            Log.d(TAG, "RESTAURACAO CONCLUIDA")
            Log.d(TAG, "Turma: ${turma.nome}")
            Log.d(TAG, "Disciplinas: $totalDisciplinas")
            Log.d(TAG, "Alunos: $totalAlunos")
            Log.d(TAG, "Notas: $totalNotas")

            withContext(Dispatchers.Main) {
                dismissProgresso()
                mostrarDialogoRestauracaoSucesso(
                    nomeTurma = turma.nome,
                    totalDisciplinas = totalDisciplinas,
                    totalAlunos = totalAlunos,
                    totalNotas = totalNotas
                )
                onSucesso?.invoke()
            }

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao executar restauracao: ${e.message}", e)

            withContext(Dispatchers.Main) {
                dismissProgresso()
                mostrarDialogoErroRestauracao(
                    mensagem = "Falha: ${e.message}"
                )
                onErro?.invoke(e.message ?: "Erro desconhecido")
            }
        }
    }

    private suspend fun restaurarUmaTurmaDoBackup(json: String) = withContext(Dispatchers.IO) {
        val gson = Gson()
        val backupData = gson.fromJson(json, Map::class.java)

        val turmaMap = backupData["turma"] as? Map<*, *> ?: return@withContext

        val turma = Turma(
            id = 0,
            nome = turmaMap["nome"]?.toString() ?: "",
            descricao = turmaMap["descricao"]?.toString() ?: "",
            classe = turmaMap["classe"]?.toString() ?: "",
            diretor = turmaMap["diretor"]?.toString() ?: "",
            cor = turmaMap["cor"]?.toString() ?: ""
        )
        val novaTurmaId = appDatabase.turmaDao().insertTurma(turma)

        val disciplinas = backupData["disciplinas"] as? List<*> ?: emptyList<Any>()
        val notaRepo = NotaRepository(context)

        disciplinas.forEach { d ->
            val discMap = d as? Map<*, *> ?: return@forEach

            val discId = appDatabase.disciplinaDao().inserir(
                Disciplina(
                    id = 0,
                    turmaId = novaTurmaId,
                    nome = discMap["nome"]?.toString() ?: "",
                    prof = discMap["professorNome"]?.toString() ?: "",
                    nomecarga = discMap["nomecarga"]?.toString() ?: "",
                    descricao = discMap["descricao"]?.toString() ?: ""
                )
            )

            val alunos = discMap["alunos"] as? List<*> ?: emptyList<Any>()

            alunos.forEach { a ->
                val alunoMap = a as? Map<*, *> ?: return@forEach

                val alunoId = alunoHelper.addAluno(
                    Aluno(
                        id = 0,
                        nome = alunoMap["nome"]?.toString() ?: "",
                        genero = alunoMap["genero"]?.toString() ?: "M",
                        idade = (alunoMap["idade"] as? Double)?.toInt() ?: 0,
                        disciplinaId = discId,
                        numero = (alunoMap["numero"] as? Double)?.toInt() ?: 0,
                        temDeficiencia = (alunoMap["temDeficiencia"] as? Boolean) ?: false,
                        tipoDeficiencia = alunoMap["tipoDeficiencia"]?.toString() ?: "",
                        ehOrfao = (alunoMap["ehOrfao"] as? Boolean) ?: false,
                        tipoOrfao = alunoMap["tipoOrfao"]?.toString() ?: "",
                        media = 0.0,
                        notas = MutableList(12) { null },
                        codigoUnicoAluno = alunoMap["codigoUnicoAluno"]?.toString(),
                    )
                )

                val notas = alunoMap["notas"] as? Map<*, *> ?: emptyMap<Any, Any>()

                notas.forEach { (tipo, valor) ->
                    notaRepo.saveNota(
                        alunoId,
                        discId,
                        tipo.toString().toIntOrNull() ?: 0,
                        valor.toString()
                    )
                }
            }
        }
    }

    fun consultarNotasPorCodigoAluno(
        codigoAluno: String,
        onSucesso: ((DadosConsultaAluno) -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        val codigoLimpo = codigoAluno.replace("-", "").replace(" ", "").uppercase()

        Log.d(TAG, "CONSULTA DE NOTAS POR CODIGO")
        Log.d(TAG, "Codigo limpo: $codigoLimpo (${codigoLimpo.length} caracteres)")

        if (codigoLimpo.length != 6) {
            mostrarDialogoErro(
                titulo = "Codigo Invalido",
                mensagem = "O codigo do aluno deve ter 6 caracteres no formato XXX-XXX."
            )
            onErro?.invoke("Codigo invalido")
            return
        }

        mostrarProgresso("Buscando informacoes do aluno...")

        val alunoIndexRef = FirebaseDatabase.getInstance()
            .getReference("alunos_codigo")
            .child(codigoLimpo)

        alunoIndexRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    dismissProgresso()
                    mostrarDialogoErro(
                        titulo = "Codigo Nao Encontrado",
                        mensagem = "Nenhum aluno encontrado com o codigo '$codigoAluno'.\n\nVerifique se o codigo esta correto."
                    )
                    onErro?.invoke("Codigo nao encontrado")
                    return
                }

                try {
                    val alunoNome = snapshot.child("alunoNome").getValue(String::class.java) ?: ""
                    val alunoNumero = snapshot.child("alunoNumero").getValue(Long::class.java)?.toInt() ?: 0
                    val turmaNome = snapshot.child("turmaNome").getValue(String::class.java) ?: ""
                    val codigoTurma = snapshot.child("codigoTurma").getValue(String::class.java) ?: ""

                    if (alunoNome.isEmpty() || codigoTurma.isEmpty()) {
                        dismissProgresso()
                        mostrarDialogoErro(
                            titulo = "Dados Incompletos",
                            mensagem = "Os dados do aluno estao incompletos no sistema."
                        )
                        onErro?.invoke("Dados incompletos")
                        return
                    }

                    Log.d(TAG, "Aluno encontrado (n$alunoNumero) - Turma: $turmaNome")

                    val codigoTurmaLimpo = codigoTurma.replace("-", "").replace(" ", "")
                    val backupRef = FirebaseDatabase.getInstance()
                        .getReference("backups_codigo")
                        .child(codigoTurmaLimpo)

                    atualizarProgresso("Carregando notas...")

                    backupRef.addListenerForSingleValueEvent(object : ValueEventListener {
                        override fun onDataChange(backupSnapshot: DataSnapshot) {
                            if (!backupSnapshot.exists()) {
                                dismissProgresso()
                                mostrarDialogoErro(
                                    titulo = "Dados Nao Disponiveis",
                                    mensagem = "As notas desta turma nao estao disponiveis no momento."
                                )
                                onErro?.invoke("Backup nao encontrado")
                                return
                            }

                            CoroutineScope(Dispatchers.IO).launch {
                                try {
                                    val disciplinasData = mutableListOf<DisciplinaComNotas>()

                                    val disciplinasSnapshot = backupSnapshot.child("disciplinas")

                                    if (!disciplinasSnapshot.exists() || !disciplinasSnapshot.hasChildren()) {
                                        withContext(Dispatchers.Main) {
                                            dismissProgresso()
                                            mostrarDialogoErro(
                                                titulo = "Sem Disciplinas",
                                                mensagem = "Nenhuma disciplina encontrada para esta turma."
                                            )
                                            onErro?.invoke("Sem disciplinas")
                                        }
                                        return@launch
                                    }

                                    for (discSnapshot in disciplinasSnapshot.children) {
                                        val discData = discSnapshot.value as? Map<*, *> ?: continue
                                        val nomeDisciplina = discData["nome"] as? String ?: continue

                                        val alunosData = discData["alunos"] as? List<*> ?: continue

                                        for (alunoObj in alunosData) {
                                            val alunoData = alunoObj as? Map<*, *> ?: continue
                                            val codigoAlunoCheck = alunoData["codigoUnicoAluno"] as? String ?: ""

                                            if (codigoAlunoCheck.replace("-", "").replace(" ", "") == codigoLimpo) {
                                                val notasRaw = alunoData["notas"] as? Map<*, *>

                                                val notasMap = if (notasRaw != null && notasRaw.isNotEmpty()) {
                                                    notasRaw.mapKeys { it.key.toString() }
                                                        .mapValues {
                                                            when (val valor = it.value) {
                                                                is Number -> valor.toString()
                                                                is String -> valor
                                                                else -> ""
                                                            }
                                                        }
                                                        .filterValues { it.isNotEmpty() }
                                                } else {
                                                    emptyMap()
                                                }

                                                disciplinasData.add(
                                                    DisciplinaComNotas(
                                                        nomeDisciplina = nomeDisciplina,
                                                        professor = discData["professorNome"] as? String ?: "Nao informado",
                                                        notas = notasMap
                                                    )
                                                )
                                                break
                                            }
                                        }
                                    }

                                    if (disciplinasData.isEmpty()) {
                                        withContext(Dispatchers.Main) {
                                            dismissProgresso()
                                            mostrarDialogoErro(
                                                titulo = "Aluno Nao Encontrado",
                                                mensagem = "Este aluno nao foi encontrado nas disciplinas da turma."
                                            )
                                            onErro?.invoke("Aluno nao encontrado nas disciplinas")
                                        }
                                        return@launch
                                    }

                                    val dadosConsulta = DadosConsultaAluno(
                                        alunoNome = alunoNome,
                                        alunoNumero = alunoNumero,
                                        turmaNome = turmaNome,
                                        disciplinas = disciplinasData
                                    )

                                    Log.d(TAG, "Consulta concluida: ${disciplinasData.size} disciplinas encontradas")

                                    withContext(Dispatchers.Main) {
                                        dismissProgresso()
                                        mostrarDialogoConsultaNotas(dadosConsulta)
                                        onSucesso?.invoke(dadosConsulta)
                                    }

                                } catch (e: Exception) {
                                    Log.e(TAG, "Erro ao processar notas", e)
                                    withContext(Dispatchers.Main) {
                                        dismissProgresso()
                                        mostrarDialogoErro(
                                            titulo = "Erro ao Processar",
                                            mensagem = "Erro ao processar as notas do aluno.\n\nDetalhes: ${e.message}"
                                        )
                                        onErro?.invoke(e.message ?: "Erro desconhecido")
                                    }
                                }
                            }
                        }

                        override fun onCancelled(error: DatabaseError) {
                            dismissProgresso()
                            Log.e(TAG, "Erro ao buscar backup: ${error.message}")
                            mostrarDialogoErro(
                                titulo = "Erro de Conexao",
                                mensagem = "Nao foi possivel buscar as notas.\n\nTente novamente mais tarde."
                            )
                            onErro?.invoke(error.message)
                        }
                    })

                } catch (e: Exception) {
                    dismissProgresso()
                    Log.e(TAG, "Erro ao processar dados do aluno", e)
                    mostrarDialogoErro(
                        titulo = "Erro ao Processar",
                        mensagem = "Erro ao ler informacoes do aluno."
                    )
                    onErro?.invoke(e.message ?: "Erro desconhecido")
                }
            }

            override fun onCancelled(error: DatabaseError) {
                dismissProgresso()
                Log.e(TAG, "Erro ao verificar codigo: ${error.message}")
                mostrarDialogoErro(
                    titulo = "Erro de Conexao",
                    mensagem = "Nao foi possivel verificar o codigo.\n\nVerifique sua conexao."
                )
                onErro?.invoke(error.message)
            }
        })
    }

    fun copiarCodigoTurmaLocal(
        turma: Turma,
        onSucesso: ((String) -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        try {
            val codigoHelper = CodigoHelper(context)
            val codigo = codigoHelper.buscarCodigo(turma.id)

            if (codigo != null) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val clip = android.content.ClipData.newPlainText("Codigo da Turma", codigo)
                clipboard.setPrimaryClip(clip)

                mostrarDialogoCodigoCopiado(
                    nomeTurma = turma.nome,
                    codigo = codigo
                )

                onSucesso?.invoke(codigo)
            } else {
                mostrarDialogoErro(
                    titulo = "Codigo Nao Encontrado",
                    mensagem = "A turma '${turma.nome}' ainda nao possui codigo salvo.\n\nFaca um backup para gerar o codigo."
                )
                onErro?.invoke("Codigo nao encontrado")
            }

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao copiar codigo: ${e.message}", e)
            mostrarDialogoErro(
                titulo = "Erro",
                mensagem = "Erro: ${e.message}"
            )
            onErro?.invoke(e.message ?: "Erro desconhecido")
        }
    }

    fun restaurarPorCodigo(
        codigo: String,
        onSucesso: ((String) -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        val codigoLimpo = codigo.replace("-", "").replace(" ", "").uppercase()

        if (codigoLimpo.length != CODIGO_TURMA_LENGTH) {
            mostrarDialogoErro(
                titulo = "Codigo Invalido",
                mensagem = "O codigo deve ter 8 caracteres."
            )
            onErro?.invoke("Codigo invalido")
            return
        }

        mostrarProgresso("Buscando backup...")

        val backupRef = FirebaseDatabase.getInstance()
            .getReference("backups_codigo")
            .child(codigoLimpo)

        backupRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    dismissProgresso()
                    mostrarDialogoErro(
                        titulo = "Backup Nao Encontrado",
                        mensagem = "Codigo '$codigo' nao encontrado."
                    )
                    onErro?.invoke("Backup nao encontrado")
                    return
                }

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val turmaNome = (snapshot.child("turma/nome").value as? String) ?: "Turma"
                        val resultado = restaurarBackupComValidacao(snapshot, turmaNome)

                        withContext(Dispatchers.Main) {
                            dismissProgresso()
                            if (resultado.sucesso) {
                                mostrarDialogoRestauracaoSucessoUnica(
                                    nomeTurma = resultado.turma,
                                    totalDisciplinas = resultado.disciplinas,
                                    totalAlunos = resultado.alunos,
                                    totalNotas = resultado.notas
                                )
                                onSucesso?.invoke(resultado.turma)
                            } else {
                                mostrarDialogoErro(
                                    titulo = "Erro na Restauracao",
                                    mensagem = resultado.erro
                                )
                                onErro?.invoke(resultado.erro)
                            }
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            dismissProgresso()
                            mostrarDialogoErro(
                                titulo = "Erro",
                                mensagem = e.message ?: "Erro desconhecido"
                            )
                            onErro?.invoke(e.message ?: "Erro desconhecido")
                        }
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                dismissProgresso()
                mostrarDialogoErro(
                    titulo = "Erro",
                    mensagem = error.message
                )
                onErro?.invoke(error.message)
            }
        })
    }

    private suspend fun restaurarBackupComValidacao(
        snapshot: DataSnapshot,
        turmaNome: String
    ): ResultadoRestauracao {
        return withContext(Dispatchers.IO) {
            try {
                var totalDisciplinas = 0
                var totalAlunos = 0
                var totalNotas = 0

                val turmaData = snapshot.child("turma").value as? Map<*, *>
                    ?: return@withContext ResultadoRestauracao(
                        turma = turmaNome,
                        sucesso = false,
                        erro = "Dados da turma ausentes"
                    )

                val turmaId = (turmaData["id"] as? Long) ?: 0L
                val turma = Turma(
                    id = turmaId,
                    nome = turmaData["nome"] as? String ?: "",
                    descricao = turmaData["descricao"] as? String ?: "",
                    classe = turmaData["classe"] as? String ?: "",
                    diretor = turmaData["diretor"] as? String ?: "",
                    cor = turmaData["cor"] as? String ?: ""
                )

                val turmaExistente = try {
                    appDatabase.turmaDao().getTurmaById(turma.id)
                } catch (e: Exception) {
                    null
                }

                if (turmaExistente != null) {
                    appDatabase.turmaDao().updateTurma(turma)
                } else {
                    appDatabase.turmaDao().insertTurma(turma)
                }

                val alunosAntigos = try {
                    alunoHelper.getAlunosByTurma(turma.id)
                } catch (e: Exception) {
                    emptyList()
                }

                for (alunoAntigo in alunosAntigos) {
                    try {
                        alunoHelper.deleteAluno(alunoAntigo.id)
                    } catch (e: Exception) {
                        Log.e(TAG, "Erro ao remover: ${e.message}")
                    }
                }

                val codigosAlunosMap = mutableMapOf<String, String>()
                val codigosSnapshot = snapshot.child("codigosAlunos")

                for (codigoItem in codigosSnapshot.children) {
                    val alunoNome = (codigoItem.child("alunoNome").value as? String)?.trim()?.lowercase() ?: ""
                    val alunoNumero = ((codigoItem.child("alunoNumero").value as? Long) ?: 0).toInt()
                    val codigoUnico = codigoItem.child("codigoUnico").value as? String

                    if (alunoNome.isNotEmpty() && codigoUnico != null) {
                        val chaveUnica = "${alunoNome}_$alunoNumero"
                        codigosAlunosMap[chaveUnica] = codigoUnico
                    }
                }

                Log.d(TAG, "${codigosAlunosMap.size} codigos de alunos extraidos do backup")

                val alunosRestaurados = mutableMapOf<String, Long>()
                val disciplinasSnapshot = snapshot.child("disciplinas")
                val notaRepository = NotaRepository(context)

                for (discSnapshot in disciplinasSnapshot.children) {
                    val discData = discSnapshot.value as? Map<*, *> ?: continue
                    val disciplinaId = (discData["id"] as? Long) ?: 0L

                    val disciplina = Disciplina(
                        id = disciplinaId,
                        nome = discData["nome"] as? String ?: "",
                        turmaId = turma.id,
                        prof = discData["professorNome"] as? String ?: "",
                        nomecarga = discData["nomecarga"] as? String ?: "",
                        descricao = discData["descricao"] as? String ?: ""
                    )

                    val disciplinaExistente = try {
                        appDatabase.disciplinaDao().buscarPorId(disciplina.id)
                    } catch (e: Exception) {
                        null
                    }

                    if (disciplinaExistente != null) {
                        appDatabase.disciplinaDao().atualizar(disciplina)
                    } else {
                        appDatabase.disciplinaDao().inserir(disciplina)
                    }
                    totalDisciplinas++

                    val alunosData = discData["alunos"] as? List<*> ?: emptyList<Any>()

                    for (alunoObj in alunosData) {
                        val alunoData = alunoObj as? Map<*, *> ?: continue
                        val nomeAluno = (alunoData["nome"] as? String)?.trim() ?: ""
                        val numeroAluno = ((alunoData["numero"] as? Long) ?: 0).toInt()

                        if (nomeAluno.isEmpty()) continue

                        val chaveUnica = "${nomeAluno.lowercase()}_$numeroAluno"
                        val alunoIdLocal: Long

                        if (alunosRestaurados.containsKey(chaveUnica)) {
                            alunoIdLocal = alunosRestaurados[chaveUnica]!!
                        } else {
                            val codigoUnico = alunoData["codigoUnicoAluno"] as? String
                                ?: codigosAlunosMap[chaveUnica]

                            val novoAluno = Aluno(
                                id = 0L,
                                nome = nomeAluno,
                                genero = alunoData["genero"] as? String ?: "",
                                idade = ((alunoData["idade"] as? Long) ?: 0).toInt(),
                                disciplinaId = turma.id,
                                numero = numeroAluno,
                                temDeficiencia = alunoData["temDeficiencia"] as? Boolean ?: false,
                                tipoDeficiencia = alunoData["tipoDeficiencia"] as? String ?: "",
                                ehOrfao = alunoData["ehOrfao"] as? Boolean ?: false,
                                tipoOrfao = alunoData["tipoOrfao"] as? String ?: "",
                                codigoUnicoAluno = codigoUnico
                            )

                            try {
                                alunoIdLocal = alunoHelper.addAluno(novoAluno)
                                alunosRestaurados[chaveUnica] = alunoIdLocal
                                totalAlunos++

                                if (codigoUnico != null) {
                                    Log.d(TAG, "Aluno restaurado: $nomeAluno (Codigo: $codigoUnico)")
                                } else {
                                    Log.d(TAG, "Aluno restaurado sem codigo: $nomeAluno")
                                }
                            } catch (e: Exception) {
                                Log.e(TAG, "Erro ao criar aluno: ${e.message}")
                                continue
                            }
                        }

                        val notasData = alunoData["notas"] as? Map<*, *> ?: emptyMap<Any, Any>()
                        for ((campo, valor) in notasData) {
                            val campoStr = campo.toString()
                            if (campoStr.startsWith("campo_")) {
                                val campoIndice = campoStr.removePrefix("campo_").toIntOrNull()
                                if (campoIndice != null && campoIndice in 0..18) {
                                    try {
                                        notaRepository.saveNota(
                                            alunoId = alunoIdLocal,
                                            disciplinaId = disciplina.id,
                                            campoIndice = campoIndice,
                                            valor = valor.toString()
                                        )
                                        totalNotas++
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Erro ao salvar nota: ${e.message}")
                                    }
                                }
                            }
                        }
                    }
                }

                Log.d(TAG, "Restauracao concluida: $totalDisciplinas disc., $totalAlunos alunos (${codigosAlunosMap.size} com codigos), $totalNotas notas")

                return@withContext ResultadoRestauracao(
                    turma = turmaNome,
                    sucesso = true,
                    disciplinas = totalDisciplinas,
                    alunos = totalAlunos,
                    notas = totalNotas
                )

            } catch (e: Exception) {
                Log.e(TAG, "Erro na restauracao: ${e.message}", e)
                return@withContext ResultadoRestauracao(
                    turma = turmaNome,
                    sucesso = false,
                    erro = e.message ?: "Erro desconhecido"
                )
            }
        }
    }

    fun mostrarDialogoRestaurar(onRestauracaoConcluida: () -> Unit) {
        val currentUser = FirebaseAuth.getInstance().currentUser

        if (currentUser == null) {
            mostrarDialogoErro(
                titulo = "Erro de Autenticacao",
                mensagem = "E necessario estar conectado para restaurar backups oficiais."
            )
            return
        }

        mostrarDialogoConfirmacao(
            titulo = "Restauracao Completa",
            mensagem = "ATENCAO: Todas as turmas salvas na nuvem serao restauradas.\n\n" +
                    "- Dados locais serao atualizados\n" +
                    "- Processo pode levar alguns minutos\n" +
                    "- Mantenha internet ativa\n\n" +
                    "Deseja continuar?",
            textoBotaoPositivo = "Sim",
            textoBotaoNegativo = "Nao",
            onConfirmar = {
                buscarERestaurarTodosBackups(onRestauracaoConcluida)
            }
        )
    }

    fun mostrarDialogoRestaurarDrive(onRestauracaoConcluida: () -> Unit) {
        val currentUser = FirebaseAuth.getInstance().currentUser

        if (currentUser == null) {
            mostrarDialogoErro(
                titulo = "Erro de Autenticacao",
                mensagem = "E necessario estar conectado para restaurar backups oficiais."
            )
            return
        }

        mostrarDialogoConfirmacao(
            titulo = "Restauracao Completa",
            mensagem = "ATENCAO: Todos os backups salvos no Google Drive serao restaurados.\n\n" +
                    "- Dados locais serao atualizados\n" +
                    "- Processo pode levar alguns minutos\n" +
                    "- Mantenha internet ativa\n\n" +
                    "Deseja continuar?",
            textoBotaoPositivo = "Sim",
            textoBotaoNegativo = "Nao",
            onConfirmar = {
                iniciarRestauracaoGoogleDrive()
            }
        )
    }

    private fun buscarERestaurarTodosBackups(onConcluido: () -> Unit) {
        val currentUser = FirebaseAuth.getInstance().currentUser ?: return

        mostrarProgresso("Buscando backups oficiais...")

        val backupRef = FirebaseDatabase.getInstance()
            .getReference("backups")
            .child(currentUser.uid)
            .child("turmas")

        backupRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    dismissProgresso()
                    mostrarDialogoErro(
                        titulo = "Sem Backups",
                        mensagem = "Nenhum backup oficial foi encontrado na nuvem."
                    )
                    return
                }

                val totalBackups = snapshot.childrenCount.toInt()
                Log.d(TAG, "RESTAURACAO COMPLETA")
                Log.d(TAG, "$totalBackups backup(s) encontrado(s)")

                atualizarProgresso("Restaurando $totalBackups backup(s)...")

                (context as? MainActivity)?.lifecycleScope?.launch(Dispatchers.IO) {
                    var sucessos = 0
                    var falhas = 0
                    val detalhes = mutableListOf<String>()

                    val turmas = snapshot.children.toList()

                    turmas.chunked(2).forEach { lote ->
                        for (turmaSnapshot in lote) {
                            val turmaId = turmaSnapshot.key ?: "desconhecido"
                            val turmaNome = turmaSnapshot.child("turma/nome")
                                .getValue(String::class.java)
                                ?: "Turma $turmaId"

                            try {
                                withContext(Dispatchers.Main) {
                                    atualizarProgresso("Restaurando: $turmaNome...")
                                }

                                val resultado = restaurarBackupComValidacao(
                                    turmaSnapshot,
                                    turmaNome
                                )

                                if (resultado.sucesso) {
                                    sucessos++
                                    detalhes.add(
                                        "$turmaNome: ${resultado.disciplinas} disc., " +
                                                "${resultado.alunos} alunos, ${resultado.notas} notas"
                                    )
                                } else {
                                    falhas++
                                    detalhes.add("$turmaNome: ${resultado.erro}")
                                }

                            } catch (e: Exception) {
                                falhas++
                                detalhes.add("$turmaNome: ${e.message}")
                                Log.e(TAG, "Erro ao restaurar $turmaNome", e)
                            }

                            delay(50)
                        }
                    }

                    Log.d(TAG, "FINALIZADO")
                    Log.d(TAG, "Sucessos: $sucessos | Falhas: $falhas")

                    detalhes.forEach { Log.d(TAG, it) }

                    withContext(Dispatchers.Main) {
                        dismissProgresso()
                        val msg = if (falhas == 0) {
                            "Restauracao concluida!\n\n$sucessos turma(s) restaurada(s) com sucesso."
                        } else {
                            "Restauracao concluida!\n\n$sucessos sucesso(s)\n$falhas falha(s)"
                        }
                        mostrarDialogoRestauracaoCompleta(
                            mensagem = msg,
                            onDismiss = onConcluido
                        )
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "Erro Firebase: ${error.message}")

                dismissProgresso()
                mostrarDialogoErro(
                    titulo = "Erro ao Buscar Backups",
                    mensagem = error.message
                )
            }
        })
    }

    private fun dadosIguais(map1: Map<String, Any?>, map2: Map<String, Any?>): Boolean {
        val ignorar = setOf("timestamp", "backupTimestamp", "checksum", "codigoUnico", "metadados")
        val keys1 = map1.keys.filter { it !in ignorar }.toSet()
        val keys2 = map2.keys.filter { it !in ignorar }.toSet()

        if (keys1 != keys2) return false

        for (key in keys1) {
            val val1 = map1[key]
            val val2 = map2[key]

            when {
                val1 is Map<*, *> && val2 is Map<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    if (!dadosIguais(val1 as Map<String, Any?>, val2 as Map<String, Any?>)) return false
                }
                val1 is List<*> && val2 is List<*> -> {
                    if (val1.size != val2.size) return false
                    for (i in val1.indices) {
                        val item1 = val1[i]
                        val item2 = val2[i]
                        when {
                            item1 is Map<*, *> && item2 is Map<*, *> -> {
                                @Suppress("UNCHECKED_CAST")
                                if (!dadosIguais(item1 as Map<String, Any?>, item2 as Map<String, Any?>)) return false
                            }
                            item1 != item2 -> return false
                        }
                    }
                }
                val1 != val2 -> return false
            }
        }
        return true
    }

    private suspend fun restaurarBackupUnico(
        snapshot: DataSnapshot,
        turmaNome: String
    ): ResultadoRestauracao {
        return withContext(Dispatchers.IO) {
            try {
                var totalDisciplinas = 0
                var totalAlunos = 0
                var totalNotas = 0

                val turmaData = snapshot.child("turma").value as? Map<*, *>
                    ?: return@withContext ResultadoRestauracao(
                        turma = turmaNome,
                        sucesso = false,
                        erro = "Dados da turma nao encontrados"
                    )

                val turma = Turma(
                    id = (turmaData["id"] as? Long) ?: 0,
                    nome = turmaData["nome"] as? String ?: "",
                    descricao = turmaData["descricao"] as? String ?: "",
                    classe = turmaData["classe"] as? String ?: "",
                    diretor = turmaData["diretor"] as? String ?: "",
                    cor = turmaData["cor"] as? String ?: ""
                )

                val turmaExistente = try {
                    appDatabase.turmaDao().getTurmaById(turma.id)
                } catch (e: Exception) {
                    null
                }

                if (turmaExistente != null) {
                    appDatabase.turmaDao().updateTurma(turma)
                } else {
                    appDatabase.turmaDao().insertTurma(turma)
                }

                val disciplinasSnapshot = snapshot.child("disciplinas")
                val notaRepository = NotaRepository(context)

                for (discSnapshot in disciplinasSnapshot.children) {
                    val discData = discSnapshot.value as? Map<*, *> ?: continue

                    val disciplina = Disciplina(
                        id = (discData["id"] as? Long) ?: 0,
                        nome = discData["nome"] as? String ?: "",
                        turmaId = (discData["turmaId"] as? Long) ?: turma.id,
                        prof = discData["professorNome"] as? String ?: "",
                        nomecarga = discData["nomecarga"] as? String ?: "",
                        descricao = discData["descricao"] as? String ?: ""
                    )

                    val disciplinaExistente = try {
                        appDatabase.disciplinaDao().buscarPorId(disciplina.id)
                    } catch (e: Exception) {
                        null
                    }

                    if (disciplinaExistente != null) {
                        appDatabase.disciplinaDao().atualizar(disciplina)
                    } else {
                        appDatabase.disciplinaDao().inserir(disciplina)
                    }
                    totalDisciplinas++

                    val alunosData = discData["alunos"] as? List<Map<String, Any>> ?: emptyList()
                    val alunosJaRestaurados = mutableSetOf<Long>()

                    for (alunoObj in alunosData) {
                        val alunoData = alunoObj as? Map<*, *> ?: continue
                        val alunoId = (alunoData["id"] as? Long) ?: 0
                        val turmaIdOriginal = (alunoData["turmaId"] as? Long) ?: turma.id

                        val aluno = Aluno(
                            id = alunoId,
                            nome = alunoData["nome"] as? String ?: "",
                            genero = alunoData["genero"] as? String ?: "",
                            idade = ((alunoData["idade"] as? Long) ?: 0).toInt(),
                            disciplinaId = turmaIdOriginal,
                            numero = ((alunoData["numero"] as? Long) ?: 0).toInt(),
                            temDeficiencia = alunoData["temDeficiencia"] as? Boolean ?: false,
                            tipoDeficiencia = alunoData["tipoDeficiencia"] as? String ?: "",
                            ehOrfao = alunoData["ehOrfao"] as? Boolean ?: false,
                            tipoOrfao = alunoData["tipoOrfao"] as? String ?: ""
                        )

                        if (!alunosJaRestaurados.contains(alunoId)) {
                            val alunoExistente = try {
                                alunoHelper.getAlunoById(alunoId)
                            } catch (e: Exception) {
                                null
                            }

                            if (alunoExistente == null) {
                                alunoHelper.addAluno(aluno)
                                Log.d(TAG, "Aluno '${aluno.nome}' restaurado (ID: $alunoId)")
                            } else {
                                alunoHelper.updateAluno(aluno)
                                Log.d(TAG, "Aluno '${aluno.nome}' atualizado (ID: $alunoId)")
                            }
                            alunosJaRestaurados.add(alunoId)
                            totalAlunos++
                        }

                        val notasData = alunoData["notas"] as? Map<*, *> ?: emptyMap<Any, Any>()

                        if (notasData.isNotEmpty()) {
                            Log.d(TAG, "Restaurando ${notasData.size} notas para aluno $alunoId na disciplina ${disciplina.id}")
                        }

                        for ((campo, valor) in notasData) {
                            val campoStr = campo.toString()
                            if (campoStr.startsWith("campo_")) {
                                val campoIndice = campoStr.removePrefix("campo_").toIntOrNull()
                                if (campoIndice != null && campoIndice in 0..18) {
                                    try {
                                        notaRepository.saveNota(
                                            alunoId = alunoId,
                                            disciplinaId = disciplina.id,
                                            campoIndice = campoIndice,
                                            valor = valor.toString()
                                        )
                                        totalNotas++
                                        Log.d(TAG, "Nota restaurada: aluno=$alunoId, disc=${disciplina.id}, campo=$campoIndice, valor=$valor")
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Erro ao salvar nota: ${e.message}", e)
                                    }
                                }
                            }
                        }
                    }
                }

                return@withContext ResultadoRestauracao(
                    turma = turmaNome,
                    sucesso = true,
                    disciplinas = totalDisciplinas,
                    alunos = totalAlunos,
                    notas = totalNotas
                )

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao restaurar '$turmaNome': ${e.message}", e)
                return@withContext ResultadoRestauracao(
                    turma = turmaNome,
                    sucesso = false,
                    erro = e.message ?: "Erro desconhecido"
                )
            }
        }
    }

    // ===================== METODOS DE DIALOG COM TEMA PERSONALIZADO =====================

    private fun mostrarProgresso(mensagem: String) {
        progressDialog = ProgressDialog(context).apply {
            setMessage(mensagem)
            setCancelable(false)
            show()
        }
    }

    private fun atualizarProgresso(mensagem: String) {
        progressDialog?.setMessage(mensagem)
    }

    private fun dismissProgresso() {
        progressDialog?.dismiss()
        progressDialog = null
    }

    private fun mostrarDialogoBackupSucesso(
        codigoTurma: String,
        totalAlunos: Int,
        totalDisciplinas: Int,
        totalNotas: Int,
        listaCodigosAlunos: List<CodigoAluno>
    ) {
        val mensagem = """
            Backup concluido com sucesso!
            
            Codigo da Turma: $codigoTurma
            Total de alunos: $totalAlunos
            Total de disciplinas: $totalDisciplinas
            Total de notas: $totalNotas
            
            Codigo salvo localmente
        """.trimIndent()

        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Backup Concluido")
            .setMessage(mensagem)
            .setCancelable(false)
            .setPositiveButton("Copiar Codigo") { dialog, _ ->
                try {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    val clip = android.content.ClipData.newPlainText("codigoTurma", codigoTurma)
                    clipboard.setPrimaryClip(clip)
                    mostrarDialogoToast("Codigo copiado para a area de transferencia")
                } catch (ex: Exception) {
                    mostrarDialogoToast("Falha ao copiar codigo: ${ex.message}")
                }
                dialog.dismiss()
            }
            .setNegativeButton("Fechar") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun mostrarDialogoBackupDriveSucesso(
        codigoTurma: String,
        totalAlunos: Int,
        totalDisciplinas: Int,
        totalNotas: Int
    ) {
        val mensagem = """
            Backup salvo no Google Drive!
            
            Codigo da Turma: $codigoTurma
            Total de alunos: $totalAlunos
            Total de disciplinas: $totalDisciplinas
            Total de notas: $totalNotas
            
            Estrutura identica ao Firebase
        """.trimIndent()

        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Backup Concluido")
            .setMessage(mensagem)
            .setCancelable(false)
            .setPositiveButton("Copiar Codigo") { dialog, _ ->
                try {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    val clip = android.content.ClipData.newPlainText("codigoTurma", codigoTurma)
                    clipboard.setPrimaryClip(clip)
                    mostrarDialogoToast("Codigo copiado")
                } catch (ex: Exception) {
                    mostrarDialogoToast("Erro ao copiar: ${ex.message}")
                }
                dialog.dismiss()
            }
            .setNegativeButton("Fechar") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun mostrarDialogoRestauracaoSucesso(
        nomeTurma: String,
        totalDisciplinas: Int,
        totalAlunos: Int,
        totalNotas: Int
    ) {
        val mensagem = """
            Backup restaurado com sucesso!
            
            Turma: $nomeTurma
            Disciplinas: $totalDisciplinas
            Alunos: $totalAlunos
            Notas: $totalNotas
        """.trimIndent()

        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Restauracao Concluida")
            .setMessage(mensagem)
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun mostrarDialogoRestauracaoSucessoUnica(
        nomeTurma: String,
        totalDisciplinas: Int,
        totalAlunos: Int,
        totalNotas: Int
    ) {
        val mensagem = """
            Backup restaurado com sucesso!
            
            Turma: $nomeTurma
            Disciplinas: $totalDisciplinas
            Alunos: $totalAlunos
            Notas: $totalNotas
        """.trimIndent()

        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Restauracao Concluida")
            .setMessage(mensagem)
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun mostrarDialogoRestauracaoCompleta(
        mensagem: String,
        onDismiss: () -> Unit
    ) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Restauracao Concluida")
            .setMessage(mensagem)
            .setCancelable(false)
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
                onDismiss()
            }
            .show()
    }

    private fun mostrarDialogoConsultaNotas(dados: DadosConsultaAluno) {
        val disciplinasTexto = dados.disciplinas.joinToString("\n\n") { disciplina ->
            val notasTexto = disciplina.notas.map { (campo, valor) ->
                "  $campo: $valor"
            }.joinToString("\n")
            "${disciplina.nomeDisciplina}\nProfessor: ${disciplina.professor}\n$notasTexto"
        }

        val mensagem = """
            Aluno: ${dados.alunoNome} (N ${dados.alunoNumero})
            Turma: ${dados.turmaNome}
            
            Disciplinas:
            $disciplinasTexto
        """.trimIndent()

        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Notas do Aluno")
            .setMessage(mensagem)
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .setNeutralButton("Compartilhar") { dialog, _ ->
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, mensagem)
                }
                context.startActivity(android.content.Intent.createChooser(intent, "Compartilhar Notas"))
                dialog.dismiss()
            }
            .show()
    }

    private fun mostrarDialogoCodigoCopiado(nomeTurma: String, codigo: String) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Codigo Copiado")
            .setMessage(
                "Turma: $nomeTurma\n\n" +
                        "Codigo: $codigo\n\n" +
                        "O codigo foi copiado para a area de transferencia."
            )
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun mostrarDialogoConfirmacaoSubstituirTurma(
        nomeTurma: String,
        onConfirmar: () -> Unit,
        onCancelar: () -> Unit
    ) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Turma Ja Existe")
            .setMessage("A turma '$nomeTurma' ja existe neste dispositivo. Deseja substituir?")
            .setPositiveButton("Substituir") { dialog, _ ->
                dialog.dismiss()
                onConfirmar()
            }
            .setNegativeButton("Cancelar") { dialog, _ ->
                dialog.dismiss()
                onCancelar()
            }
            .show()
    }

    private fun mostrarDialogoConfirmacao(
        titulo: String,
        mensagem: String,
        textoBotaoPositivo: String,
        textoBotaoNegativo: String,
        onConfirmar: () -> Unit
    ) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle(titulo)
            .setMessage(mensagem)
            .setPositiveButton(textoBotaoPositivo) { dialog, _ ->
                dialog.dismiss()
                onConfirmar()
            }
            .setNegativeButton(textoBotaoNegativo) { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun mostrarDialogoErroAutenticacao(mensagem: String) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Erro de Autenticacao")
            .setMessage(mensagem)
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun mostrarDialogoValidacaoFalhou(titulo: String, mensagem: String) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle(titulo)
            .setMessage(mensagem)
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun mostrarDialogoErroBackup(mensagem: String) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Erro no Backup")
            .setMessage(mensagem)
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun mostrarDialogoErroRestauracao(mensagem: String) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Erro na Restauracao")
            .setMessage(mensagem)
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun mostrarDialogoErro(titulo: String, mensagem: String) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle(titulo)
            .setMessage(mensagem)
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun mostrarDialogoToast(mensagem: String) {
        Toast.makeText(context, mensagem, Toast.LENGTH_LONG).show()
    }

    private data class ResultadoRestauracao(
        val turma: String,
        val sucesso: Boolean,
        val disciplinas: Int = 0,
        val alunos: Int = 0,
        val notas: Int = 0,
        val erro: String = ""
    )
}

data class CodigoAluno(
    val alunoId: Long,
    val alunoNome: String,
    val alunoNumero: Int,
    val codigoUnico: String
)

data class DadosConsultaAluno(
    val alunoNome: String,
    val alunoNumero: Int,
    val turmaNome: String,
    val disciplinas: List<DisciplinaComNotas>
)

data class DisciplinaComNotas(
    val nomeDisciplina: String,
    val professor: String,
    val notas: Map<String, String>
)
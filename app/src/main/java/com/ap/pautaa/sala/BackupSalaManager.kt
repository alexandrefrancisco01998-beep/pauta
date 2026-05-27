package com.ap.pautaa.sala

import android.app.ProgressDialog
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.ap.pautaa.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/**
 *  BACKUP DE SALA FIRESTORE COM NOTAS NUMÉRICAS
 */
class BackupSalaManager(private val context: Context) {

    companion object {
        private const val TAG = "BackupSalaManager"
        private const val BACKUP_VERSION = "2.1"
    }

    private val firestore = FirebaseFirestore.getInstance()
    private val realtimeDb = FirebaseDatabase.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var progressDialog: ProgressDialog? = null

    // ============================================================
    //  GERAÇÃO DE CÓDIGOS
    // ============================================================

    private fun gerarCodigoUnicoSala(salaId: String, salaNome: String): String {
        val seed = "$salaId-$salaNome-PAUTAA-OFICIAL"
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(seed.toByteArray())

        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val codigo = hash.take(8).map { byte ->
            val index = (byte.toInt() and 0xFF) % chars.length
            chars[index]
        }.joinToString("")

        return "${codigo.substring(0, 4)}-${codigo.substring(4, 8)}"
    }

    private suspend fun codigoAlunoJaExiste(codigo: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val codigoLimpo = codigo.replace("-", "")
                val snapshot = realtimeDb.getReference("alunos_codigo")
                    .child(codigoLimpo)
                    .get()
                    .await()
                snapshot.exists()
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao verificar código: ${e.message}")
                false
            }
        }
    }

    private suspend fun gerarCodigoUnicoAlunoSeguro(
        salaId: String,
        alunoFirestoreId: String,
        alunoNome: String,
        alunoNumero: Int,
        tentativa: Int = 0
    ): String {
        if (tentativa > 10) {
            throw Exception("Não foi possível gerar código único após 10 tentativas")
        }

        val seed = "ALUNO-$salaId-$alunoFirestoreId-$alunoNome-$alunoNumero-TENTATIVA$tentativa-PAUTAA"
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(seed.toByteArray())

        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val codigo = hash.take(6).map { byte ->
            val index = (byte.toInt() and 0xFF) % chars.length
            chars[index]
        }.joinToString("")

        val codigoFormatado = "${codigo.substring(0, 3)}-${codigo.substring(3, 6)}"

        if (codigoAlunoJaExiste(codigoFormatado)) {
            Log.w(TAG, " Código $codigoFormatado já existe, gerando novo (tentativa ${tentativa + 1})")
            return gerarCodigoUnicoAlunoSeguro(salaId, alunoFirestoreId, alunoNome, alunoNumero, tentativa + 1)
        }

        return codigoFormatado
    }

    private suspend fun obterOuGerarCodigoSala(salaId: String, salaNome: String): String {
        return withContext(Dispatchers.IO) {
            try {
                val userId = auth.currentUser?.uid
                    ?: throw SecurityException("Usuário não autenticado")

                val backupRef = realtimeDb.getReference("backups")
                    .child(userId)
                    .child("turmas")
                    .child(salaId)

                val snapshot = backupRef.get().await()
                val codigoExistente = snapshot.child("codigoUnico").value as? String

                if (!codigoExistente.isNullOrEmpty()) {
                    Log.d(TAG, " Código sala existente: $codigoExistente")
                    return@withContext codigoExistente
                }

                val novoCodigo = gerarCodigoUnicoSala(salaId, salaNome)
                Log.d(TAG, " Novo código sala gerado: $novoCodigo")
                return@withContext novoCodigo

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao obter código: ${e.message}", e)
                return@withContext gerarCodigoUnicoSala(salaId, salaNome)
            }
        }
    }

    // ============================================================
    //  CONVERSÃO DE NOTAS PARA NÚMEROS
    // ============================================================

    /**
     * Converte string de nota para número (Double ou null)
     */
    private fun converterNotaParaNumero(valorString: String): Double? {
        if (valorString.isBlank()) return null

        return try {
            // Remove espaços e substitui vírgula por ponto
            val valorLimpo = valorString.trim().replace(",", ".")
            valorLimpo.toDoubleOrNull()
        } catch (e: Exception) {
            Log.w(TAG, "Valor inválido para nota: '$valorString'")
            null
        }
    }

    // ============================================================
    //  BACKUP COM NOTAS NUMÉRICAS
    // ============================================================

    fun fazerBackupSala(
        salaId: String,
        salaNome: String,
        onSucesso: ((String, List<CodigoAluno>) -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        val currentUser = auth.currentUser

        Log.d(TAG, " INICIANDO BACKUP COM NOTAS NUMÉRICAS ")
        Log.d(TAG, "Sala: $salaNome (ID: $salaId)")

        if (currentUser == null) {
            Toast.makeText(context, context.getString(R.string.e_necessario_estar_conectado), Toast.LENGTH_SHORT).show()
            onErro?.invoke("Usuário não autenticado")
            return
        }

        progressDialog = ProgressDialog(context).apply {
            setMessage("Gerando códigos individuais de alunos...")
            setCancelable(false)
            show()
        }

        val userId = currentUser.uid
        val firebaseDb = realtimeDb

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // FASE 1: Obter código permanente da sala
                val codigoSala = obterOuGerarCodigoSala(salaId, salaNome)

                val backupRefPrincipal = firebaseDb.getReference("backups")
                    .child(userId)
                    .child("turmas")
                    .child(salaId)

                val backupRefCodigo = firebaseDb.getReference("backups_codigo")
                    .child(codigoSala.replace("-", ""))

                // FASE 2: Buscar dados da sala no Firestore
                withContext(Dispatchers.Main) {
                    progressDialog?.setMessage(context.getString(R.string.buscando_informacoes_da_sala))
                }

                val salaDoc = firestore.collection("salas")
                    .document(salaId)
                    .get()
                    .await()

                if (!salaDoc.exists()) {
                    throw Exception("Sala não encontrada no Firestore")
                }

                val criadorId = salaDoc.getString("criadorId") ?: userId
                val criadorDoc = firestore.collection("users")
                    .document(criadorId)
                    .get()
                    .await()

                val nomeCriador = criadorDoc.getString("name")
                    ?: criadorDoc.getString("nome")
                    ?: "Coordenador"

                // FASE 3: Buscar alunos do Firestore
                val alunosSnapshot = firestore.collection("salas")
                    .document(salaId)
                    .collection("alunos")
                    .get()
                    .await()

                if (alunosSnapshot.isEmpty) {
                    withContext(Dispatchers.Main) {
                        progressDialog?.dismiss()
                        Toast.makeText(context, context.getString(R.string.a_sala_nao_possui_alunos), Toast.LENGTH_SHORT).show()
                        onErro?.invoke("Nenhum aluno encontrado")
                    }
                    return@launch
                }

                // FASE 4: Buscar disciplinas da sala
                val disciplinasSnapshot = firestore.collection("salas")
                    .document(salaId)
                    .collection("disciplinas")
                    .get()
                    .await()

                if (disciplinasSnapshot.isEmpty) {
                    withContext(Dispatchers.Main) {
                        progressDialog?.dismiss()
                        Toast.makeText(context, context.getString(R.string.a_sala_nao_possui_disciplinas), Toast.LENGTH_SHORT).show()
                        onErro?.invoke("Nenhuma disciplina encontrada")
                    }
                    return@launch
                }

                val alunosDaSala = alunosSnapshot.documents.sortedBy {
                    (it.getLong("numero") ?: 0).toInt()
                }

                withContext(Dispatchers.Main) {
                    progressDialog?.setMessage("Processando ${disciplinasSnapshot.size()} disciplinas e ${alunosDaSala.size} alunos...")
                }

                // FASE 5: Gerar códigos individuais para cada aluno
                val listaCodigosAlunos = mutableListOf<CodigoAluno>()

                // FASE 6: Processar disciplinas
                var totalNotas = 0
                val disciplinasComDados = disciplinasSnapshot.documents.mapNotNull { disciplinaDoc ->
                    val disciplinaId = disciplinaDoc.id
                    val disciplinaNome = disciplinaDoc.getString("nome") ?: ""

                    val professorId = disciplinaDoc.getString("criadorId") ?: ""
                    val professorDoc = if (professorId.isNotEmpty()) {
                        try {
                            firestore.collection("users")
                                .document(professorId)
                                .get()
                                .await()
                        } catch (e: Exception) {
                            null
                        }
                    } else {
                        null
                    }

                    val professorNome = professorDoc?.getString("name")
                        ?: professorDoc?.getString("nome")
                        ?: disciplinaDoc.getString("professor")
                        ?: ""

                    val alunosComNotas = alunosDaSala.map { alunoDoc ->
                        val alunoId = alunoDoc.id
                        val alunoNome = alunoDoc.getString("nome") ?: ""
                        val alunoNumero = (alunoDoc.getLong("numero") ?: 0).toInt()

                        val codigoExistente = listaCodigosAlunos.find {
                            it.alunoId == alunoId.hashCode().toLong()
                        }?.codigoUnico

                        val codigoAluno = if (codigoExistente != null) {
                            codigoExistente
                        } else {
                            gerarCodigoUnicoAlunoSeguro(
                                salaId = salaId,
                                alunoFirestoreId = alunoId,
                                alunoNome = alunoNome,
                                alunoNumero = alunoNumero
                            )
                        }

                        if (listaCodigosAlunos.none { it.alunoId == alunoId.hashCode().toLong() }) {
                            listaCodigosAlunos.add(
                                CodigoAluno(
                                    alunoId = alunoId.hashCode().toLong(),
                                    alunoNome = alunoNome,
                                    alunoNumero = alunoNumero,
                                    codigoUnico = codigoAluno
                                )
                            )
                            Log.d(TAG, " Código gerado para $alunoNome: $codigoAluno")
                        }

                        // Buscar notas do Firestore
                        val notasDoc = try {
                            firestore.collection("salas")
                                .document(salaId)
                                .collection("alunos")
                                .document(alunoId)
                                .collection("notas")
                                .document(disciplinaId)
                                .get()
                                .await()
                        } catch (e: Exception) {
                            Log.e(TAG, "Erro ao buscar notas: ${e.message}")
                            null
                        }

                        //  CONVERTER NOTAS PARA NÚMEROS
                        val notasMap = mutableMapOf<Int, Any>()
                        if (notasDoc != null && notasDoc.exists()) {
                            for (i in 0..17) {
                                val valorString = notasDoc.getString("campo_$i") ?: ""
                                if (valorString.isNotEmpty()) {
                                    val valorNumerico = converterNotaParaNumero(valorString)
                                    if (valorNumerico != null) {
                                        notasMap[i] = valorNumerico
                                    } else {
                                        // Se não for número válido, mantém como string
                                        notasMap[i] = valorString
                                    }
                                }
                            }
                        }

                        val notasForFirebase = notasMap.mapKeys { (campoIndice, _) ->
                            "campo_$campoIndice"
                        }
                        totalNotas += notasForFirebase.size

                        hashMapOf(
                            "id" to alunoId.hashCode().toLong(),
                            "nome" to alunoNome,
                            "genero" to (alunoDoc.getString("genero") ?: ""),
                            "idade" to (alunoDoc.getLong("idade") ?: 0).toInt(),
                            "numero" to alunoNumero,
                            "codigoUnicoAluno" to codigoAluno,
                            "temDeficiencia" to (alunoDoc.getBoolean("temDeficiencia") ?: false),
                            "tipoDeficiencia" to (alunoDoc.getString("tipoDeficiencia") ?: ""),
                            "ehOrfao" to (alunoDoc.getBoolean("ehOrfao") ?: false),
                            "tipoOrfao" to (alunoDoc.getString("tipoOrfao") ?: ""),
                            "turmaId" to salaId.hashCode().toLong(),
                            "notas" to notasForFirebase  //  NOTAS COMO NÚMEROS
                        )
                    }

                    hashMapOf(
                        "id" to disciplinaId.hashCode().toLong(),
                        "nome" to disciplinaNome,
                        "professorNome" to professorNome,
                        "nomecarga" to (disciplinaDoc.getString("cargaHoraria") ?: ""),
                        "descricao" to (disciplinaDoc.getString("descricao") ?: ""),
                        "turmaId" to salaId.hashCode().toLong(),
                        "alunos" to alunosComNotas
                    )
                }

                // FASE 7: Salvar códigos de alunos em índice separado
                val alunosIndexRef = firebaseDb.getReference("alunos_codigo")

                for (codigoAluno in listaCodigosAlunos) {
                    val codigoLimpo = codigoAluno.codigoUnico.replace("-", "")

                    val dadosPublicos = hashMapOf(
                        "alunoNome" to codigoAluno.alunoNome,
                        "alunoNumero" to codigoAluno.alunoNumero,
                        "turmaNome" to salaNome,
                        "turmaClasse" to salaNome,
                        "codigoTurma" to codigoSala,
                        "timestampGeracao" to System.currentTimeMillis()
                    )

                    alunosIndexRef.child(codigoLimpo).setValue(dadosPublicos).await()
                }

                Log.d(TAG, " ${listaCodigosAlunos.size} códigos de alunos gerados e salvos")

                // FASE 8: Montar backup completo
                val turmaData = hashMapOf(
                    "id" to salaId.hashCode().toLong(),
                    "nome" to salaNome,
                    "descricao" to (salaDoc.getString("descricao") ?: ""),
                    "classe" to salaNome,
                    "diretor" to nomeCriador,
                    "cor" to (salaDoc.getString("cor") ?: "")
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
                        "totalAlunos" to alunosDaSala.size,
                        "totalNotas" to totalNotas
                    ),
                    "metadados" to hashMapOf(
                        "backupTimestamp" to System.currentTimeMillis(),
                        "versaoSistema" to BACKUP_VERSION,
                        "dispositivo" to android.os.Build.MODEL,
                        "usuarioId" to userId
                    ),
                    "codigoUnico" to codigoSala,
                    "userId" to userId
                )

                // FASE 9: Salvar backup no Firebase
                withContext(Dispatchers.Main) {
                    progressDialog?.setMessage(context.getString(R.string.salvando_backup_no_firebase))
                }

                backupRefPrincipal.setValue(backupCompleto).await()
                Log.d(TAG, " Backup salvo em: backups/$userId/turmas/$salaId")

                backupRefCodigo.setValue(backupCompleto).await()
                Log.d(TAG, " Backup salvo em: backups_codigo/${codigoSala.replace("-", "")}")

                withContext(Dispatchers.Main) {
                    progressDialog?.dismiss()

                    val mensagem = """
                         Backup concluído com sucesso!
                        
                         Código da Sala: $codigoSala
                         Total de alunos: ${listaCodigosAlunos.size}
                         Total de disciplinas: ${disciplinasComDados.size}
                         Total de notas: $totalNotas
                    """.trimIndent()

                    AlertDialog.Builder(context)
                        .setTitle(context.getString(R.string.backup_concluido))
                        .setMessage(mensagem)
                        .setCancelable(false)
                        .setPositiveButton(context.getString(R.string.copiar_codigo)) { dialog, _ ->
                            try {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                val clip = android.content.ClipData.newPlainText("codigoSala", codigoSala)
                                clipboard.setPrimaryClip(clip)

                                Toast.makeText(context, context.getString(R.string.codigo_copiado_5), Toast.LENGTH_SHORT).show()
                            } catch (ex: Exception) {
                                Toast.makeText(context, "Falha ao copiar: ${ex.message}", Toast.LENGTH_LONG).show()
                            }
                            dialog.dismiss()
                        }
                        .setNegativeButton("Fechar") { dialog, _ ->
                            dialog.dismiss()
                        }
                        .show()

                    onSucesso?.invoke(codigoSala, listaCodigosAlunos)
                }

            } catch (e: Exception) {
                Log.e(TAG, " ERRO NO BACKUP ", e)

                withContext(Dispatchers.Main) {
                    progressDialog?.dismiss()

                    AlertDialog.Builder(context)
                        .setTitle(context.getString(R.string.erro_no_backup))
                        .setMessage("Falha: ${e.message}")
                        .setPositiveButton("OK") { dialog, _ ->
                            dialog.dismiss()
                            onErro?.invoke(e.message ?: "Erro desconhecido")
                        }
                        .show()
                }
            }
        }
    }
}

data class CodigoAluno(
    val alunoId: Long,
    val alunoNome: String,
    val alunoNumero: Int,
    val codigoUnico: String
)
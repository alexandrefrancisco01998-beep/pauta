package com.ap.pautaa.grid

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R
import com.ap.pautaa.entity.Direcao
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.repositorio.NotaRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

import com.itextpdf.text.factories.GreekAlphabetFactory.getString
// TurmaSyncManager.kt - Sincronização em Tempo Real

class TurmaSyncManager(
    private val context: Context,
    private val appDatabase: AppDatabase
) {
    private val firebaseDb = FirebaseDatabase.getInstance()
    private val listeners = mutableMapOf<String, ValueEventListener>()

    /**
     * Inicia sincronização de uma turma compartilhada
     */
    fun iniciarSincronizacao(codigoTurma: String, turmaId: Long) {
        val codigoLimpo = codigoTurma.replace("-", "")
        val turmaRef = firebaseDb
            .getReference("turmas_compartilhadas")
            .child(codigoLimpo)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.exists()) {
                    Log.d(TAG, " Recebendo atualização da turma $codigoTurma")
                    processarAtualizacao(snapshot, turmaId)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, " Erro na sincronização: ${error.message}")
            }
        }

        turmaRef.addValueEventListener(listener)
        listeners[codigoTurma] = listener

        Log.d(TAG, "Sincronização ativada para turma $codigoTurma")
    }

    /**
     * Para a sincronização de uma turma
     */
    fun pararSincronizacao(codigoTurma: String) {
        val codigoLimpo = codigoTurma.replace("-", "")
        listeners[codigoTurma]?.let { listener ->
            firebaseDb.getReference("turmas_compartilhadas")
                .child(codigoLimpo)
                .removeEventListener(listener)
            listeners.remove(codigoTurma)
            Log.d(TAG, "Sincronização parada para $codigoTurma")
        }
    }

    /**
     * Processa atualizações do Firebase
     */
    private fun processarAtualizacao(snapshot: DataSnapshot, turmaIdLocal: Long) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val metadados = snapshot.child("metadados")
                val versaoRemota = metadados.child("versao").getValue(Int::class.java) ?: 0

                // Verifica versão local
                val versaoLocal = obterVersaoLocal(turmaIdLocal)

                if (versaoRemota > versaoLocal) {
                    Log.d(TAG, " Aplicando atualização (v$versaoLocal → v$versaoRemota)")

                    // Atualizar turma
                    atualizarTurmaLocal(snapshot.child("turma"), turmaIdLocal)

                    // Atualizar disciplinas e notas
                    atualizarDisciplinasLocal(snapshot.child("disciplinas"), turmaIdLocal)

                    // Salvar nova versão
                    salvarVersaoLocal(turmaIdLocal, versaoRemota)

                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, getString(R.string.turma_atualizada), Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Log.d(TAG, "Turma já está atualizada (v$versaoLocal)")
                }
            } catch (e: Exception) {
                Log.e(TAG, " Erro ao processar atualização", e)
            }
        }
    }

    /**
     * Atualiza dados da turma no SQLite local
     */
    private suspend fun atualizarTurmaLocal(turmaSnapshot: DataSnapshot, turmaId: Long) {
        val turmaAtual = appDatabase.direcaoDao().getDirecaoById(turmaId) ?: return

        val turmaAtualizada = turmaAtual.copy(
            nome = turmaSnapshot.child("nome").getValue(String::class.java) ?: turmaAtual.nome,
            classe = turmaSnapshot.child("classe").getValue(String::class.java) ?: turmaAtual.classe,
            descricao = turmaSnapshot.child("descricao").getValue(String::class.java) ?: turmaAtual.descricao,
            diretor = turmaSnapshot.child("diretor").getValue(String::class.java) ?: turmaAtual.diretor,
            cor = turmaSnapshot.child("cor").getValue(String::class.java) ?: turmaAtual.cor
        )

        appDatabase.direcaoDao().updateDirecao(turmaAtualizada)
        Log.d(TAG, "Turma local atualizada")
    }

    /**
     * Atualiza disciplinas e notas localmente
     */
    private suspend fun atualizarDisciplinasLocal(disciplinasSnapshot: DataSnapshot, turmaId: Long) {
        disciplinasSnapshot.children.forEach { discSnapshot ->
            val disciplinaId = discSnapshot.key?.toLongOrNull() ?: return@forEach

            // Atualizar notas dos alunos
            val alunosSnapshot = discSnapshot.child("alunos")
            alunosSnapshot.children.forEach { alunoSnapshot ->
                val alunoId = alunoSnapshot.child("id").getValue(Long::class.java) ?: return@forEach
                val notasSnapshot = alunoSnapshot.child("notas")

                // Atualizar cada nota
                notasSnapshot.children.forEach { notaSnapshot ->
                    val campoKey = notaSnapshot.key?.replace("campo_", "") ?: return@forEach
                    val campoIndice = campoKey.toIntOrNull() ?: return@forEach
                    val valorNota = notaSnapshot.getValue(Double::class.java) ?: return@forEach

                    val notaRepository = NotaRepository(context)
                    notaRepository.saveNota(
                        alunoId = alunoId,
                        disciplinaId = disciplinaId,
                        campoIndice = campoIndice,
                        valor = valorNota.toString()
                    )
                }
            }
        }
        Log.d(TAG, "Disciplinas e notas atualizadas")
    }

    /**
     * Envia atualização para o Firebase (quando professor local edita)
     */
    fun enviarAtualizacao(
        codigoTurma: String,
        turmaId: Long,
        onSucesso: (() -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid
        if (userId == null) {
            onErro?.invoke("Usuário não autenticado")
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val codigoLimpo = codigoTurma.replace("-", "")
                val turmaRef = firebaseDb
                    .getReference("turmas_compartilhadas")
                    .child(codigoLimpo)

                // Verificar permissão
                val permissaoSnapshot = turmaRef.child("permissoes").child(userId).get().await()
                val permissao = permissaoSnapshot.getValue(String::class.java)

                if (permissao != "admin" && permissao != "editor") {
                    withContext(Dispatchers.Main) {
                        onErro?.invoke("Você não tem permissão para editar")
                    }
                    return@launch
                }

                // Incrementar versão
                val versaoAtual = obterVersaoLocal(turmaId)
                val novaVersao = versaoAtual + 1

                // Buscar dados atualizados
                val turma = appDatabase.direcaoDao().getDirecaoById(turmaId)
                val disciplinas = appDatabase.disciplinaDao().buscarPorTurmaIdSync(turmaId)
                val alunos = AlunoHelper(context).getAlunosByTurma(turmaId)

                // Atualizar Firebase
                val updates = hashMapOf<String, Any>(
                    "metadados/ultimaAtualizacao" to ServerValue.TIMESTAMP,
                    "metadados/versao" to novaVersao,
                    "turma" to construirMapaTurma(turma!!),
                    "disciplinas" to construirMapaDisciplinas(disciplinas, alunos)
                )

                turmaRef.updateChildren(updates).await()

                // Salvar versão local
                salvarVersaoLocal(turmaId, novaVersao)

                withContext(Dispatchers.Main) {
                    onSucesso?.invoke()
                    Log.d(TAG, " Atualização enviada (v$novaVersao)")
                }

            } catch (e: Exception) {
                Log.e(TAG, " Erro ao enviar atualização", e)
                withContext(Dispatchers.Main) {
                    onErro?.invoke("Erro: ${e.message}")
                }
            }
        }
    }

    // Helpers de versão
    private fun obterVersaoLocal(turmaId: Long): Int {
        val prefs = context.getSharedPreferences("turmas_versoes", Context.MODE_PRIVATE)
        return prefs.getInt("versao_$turmaId", 0)
    }

    private fun salvarVersaoLocal(turmaId: Long, versao: Int) {
        context.getSharedPreferences("turmas_versoes", Context.MODE_PRIVATE)
            .edit()
            .putInt("versao_$turmaId", versao)
            .apply()
    }

    private fun construirMapaTurma(turma: Direcao): Map<String, Any?> {
        return mapOf(
            "id" to turma.id,
            "nome" to turma.nome,
            "classe" to turma.classe,
            "descricao" to turma.descricao,
            "diretor" to turma.diretor,
            "cor" to turma.cor
        )
    }

    private suspend fun construirMapaDisciplinas(
        disciplinas: List<Disciplina>,
        alunos: List<Aluno>
    ): Map<String, Any> {
        // Implementação similar ao BackupManager
        return disciplinas.associate { disc ->
            disc.id.toString() to mapOf(
                "nome" to disc.nome,
                "professorNome" to disc.prof,
                "alunos" to alunos.map { aluno ->
                    val notaRepository = NotaRepository(context)
                    val notas = notaRepository.getNotasByAlunoAndDisciplina(aluno.id, disc.id)

                    mapOf(
                        "id" to aluno.id,
                        "nome" to aluno.nome,
                        "numero" to aluno.numero,
                        "notas" to notas.mapKeys { "campo_${it.key}" }
                    )
                }
            )
        }
    }

    companion object {
        private const val TAG = "TurmaSyncManager"
    }
}
package com.ap.pautaa


import android.app.ProgressDialog
import android.content.Context
import android.util.Log
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.repositorio.NotaRepository
import com.ap.pautaa.sala.SalaManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * TurmaOnlineManager
 *
 * Publica uma Turma local (Room/SQLite) como Sala real no Firestore,
 * com a estrutura exacta que AlunoActivity, DisciplinaActivity e NotaActivity lêem.
 *
 * Estrutura gerada:
 *
 *   salas/{salaId}                                     ← criado via SalaManager
 *     disciplinas/{discFirestoreId}                    ← DisciplinaActivity lê aqui
 *       nome, professor, cargaHoraria, descricao
 *
 *     alunos/{alunoFirestoreId}                        ← AlunoActivity lê aqui
 *       nome, genero, idade, temDeficiencia ...
 *       notas/{discFirestoreId}                        ← NotaActivity lê aqui
 *         campo_0: "15"
 *         campo_1: "12"
 *         ...
 */
class TurmaOnlineManager(
    private val context: Context,
    private val appDatabase: AppDatabase,
    private val alunoHelper: AlunoHelper
) {
    companion object {
        private const val TAG = "TurmaOnlineManager"
    }

    private val firestore   = FirebaseFirestore.getInstance()
    private val salaManager = SalaManager(context)

    // ─────────────────────────────────────────────────────────────
    //  Ponto de entrada público
    // ─────────────────────────────────────────────────────────────

    fun publicarTurma(
        turma: Turma,
        onSucesso: (codigoSala: String) -> Unit,
        onErro: (mensagem: String) -> Unit
    ) {
        if (FirebaseAuth.getInstance().currentUser == null) {
            onErro("Precisa estar autenticado para publicar online.")
            return
        }

        val progress = ProgressDialog(context).apply {
            setMessage("A preparar sala online…")
            isIndeterminate = true
            setCancelable(false)
            show()
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {

                // ── 1. Validar alunos ────────────────────────────────────────
                val alunos = try {
                    alunoHelper.getAlunosByTurma(turma.id)
                } catch (e: Exception) { emptyList() }

                if (alunos.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        progress.dismiss()
                        onErro("A turma não tem alunos.\nAdicione alunos antes de publicar online.")
                    }
                    return@launch
                }

                // ── 2. Validar disciplinas ───────────────────────────────────
                val disciplinas = try {
                    appDatabase.disciplinaDao().buscarPorTurmaIdSync(turma.id)
                } catch (e: Exception) { emptyList() }

                if (disciplinas.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        progress.dismiss()
                        onErro("A turma não tem disciplinas.\nAdicione disciplinas antes de publicar online.")
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    progress.setMessage("A criar sala no Firestore…")
                }

                // ── 3. Obter ou criar Sala ───────────────────────────────────
                // Nota: salaManager.criarSala() resolve o escolaId automaticamente
                // a partir de users/{uid}.escolaVinculadaId quando não é passado.
                val existente = buscarSalaExistente(turma.id)
                val salaId: String
                val codigoSala: String

                if (existente != null) {
                    salaId     = existente.first
                    codigoSala = existente.second
                    Log.d(TAG, "Sala existente reutilizada: $salaId")

                    // Corrige salas antigas publicadas antes de existir o vínculo com a escola:
                    // se a sala não tem escolaId gravado, tenta preenchê-lo agora.
                    try {
                        val doc = firestore.collection("salas").document(salaId).get().await()
                        val escolaIdAtual = doc.getString("escolaId") ?: ""
                        if (escolaIdAtual.isEmpty()) {
                            val uid = FirebaseAuth.getInstance().currentUser?.uid
                            val escolaIdProfessor = if (uid != null) {
                                firestore.collection("users").document(uid).get().await()
                                    .getString("escolaVinculadaId") ?: ""
                            } else ""

                            if (escolaIdProfessor.isNotEmpty()) {
                                firestore.collection("salas").document(salaId)
                                    .update("escolaId", escolaIdProfessor)
                                    .await()
                                firestore.collection("escolas").document(escolaIdProfessor)
                                    .update("turmasIds", com.google.firebase.firestore.FieldValue.arrayUnion(salaId))
                                    .await()
                                Log.d(TAG, "escolaId retroativamente vinculado à sala $salaId")
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Não foi possível corrigir escolaId da sala existente: ${e.message}")
                    }
                } else {
                    // escolaId resolvido automaticamente dentro de criarSala()
                    // a partir de users/{uid}.escolaVinculadaId.
                    val resultado = salaManager.criarSala(
                        nome      = turma.nome      ?: "Turma sem nome",
                        classe    = turma.classe    ?: "",
                        descricao = turma.descricao ?: "",
                        cor       = turma.cor       ?: "bottom_nav_glow"
                    )

                    if (resultado.isFailure) {
                        withContext(Dispatchers.Main) {
                            progress.dismiss()
                            onErro("Erro ao criar sala: ${resultado.exceptionOrNull()?.message}")
                        }
                        return@launch
                    }

                    val sala   = resultado.getOrThrow()
                    salaId     = sala.id
                    codigoSala = sala.codigo

                    marcarTurmaPublicada(turma.id, salaId, codigoSala)
                    Log.d(TAG, "Nova sala criada: $salaId | código: $codigoSala")
                }

                val salaRef = firestore.collection("salas").document(salaId)

                // ── 4. Publicar disciplinas ──────────────────────────────────
                // salas/{salaId}/disciplinas/{docId}
                //   nome, professor, cargaHoraria, descricao   ← nomes que DisciplinaActivity usa
                withContext(Dispatchers.Main) {
                    progress.setMessage("A publicar ${disciplinas.size} disciplinas…")
                }

                // localId → firestoreId  (necessário para ligar notas)
                val disciplinaIdMap = mutableMapOf<Long, String>()

                for (disc in disciplinas) {
                    val data = hashMapOf(
                        "nome"          to (disc.nome      ?: ""),
                        "professor"     to (disc.prof      ?: ""),   // DisciplinaActivity lê "professor"
                        "cargaHoraria"  to (disc.nomecarga ?: ""),   // DisciplinaActivity lê "cargaHoraria"
                        "descricao"     to (disc.descricao ?: ""),
                        "criadoEm"      to System.currentTimeMillis()
                    )
                    val docRef = salaRef.collection("disciplinas").add(data).await()
                    disciplinaIdMap[disc.id] = docRef.id
                    Log.d(TAG, "Disciplina '${disc.nome}' → ${docRef.id}")
                }

                // ── 5. Publicar alunos + notas ───────────────────────────────
                // salas/{salaId}/alunos/{docId}
                //   nome, genero, idade ...                     ← AlunoActivity lê aqui
                //   notas/{discFirestoreId}                     ← NotaActivity lê aqui
                //     campo_0: "15", campo_1: "12", ...
                withContext(Dispatchers.Main) {
                    progress.setMessage("A publicar ${alunos.size} alunos e notas…")
                }

                val notaRepository = NotaRepository(context)

                for (aluno in alunos) {
                    // Documento do aluno
                    val alunoData = hashMapOf(
                        "nome"            to (aluno.nome            ?: ""),
                        "genero"          to (aluno.genero          ?: "M"),
                        "idade"           to (aluno.idade           ?: 0),
                        "numero"          to (aluno.numero          ?: 0),
                        "temDeficiencia"  to (aluno.temDeficiencia  ?: false),
                        "tipoDeficiencia" to (aluno.tipoDeficiencia ?: ""),
                        "ehOrfao"         to (aluno.ehOrfao         ?: false),
                        "tipoOrfao"       to (aluno.tipoOrfao       ?: ""),
                        "criadoEm"        to System.currentTimeMillis()
                    )

                    val alunoRef = salaRef.collection("alunos").add(alunoData).await()
                    Log.d(TAG, "Aluno '${aluno.nome}' → ${alunoRef.id}")

                    // Subcoleção notas: uma por disciplina
                    // salas/{salaId}/alunos/{alunoId}/notas/{discFirestoreId}
                    //   campo_0: "15", campo_1: "12", ...
                    for ((localDiscId, firestoreDiscId) in disciplinaIdMap) {
                        val notasMap = try {
                            notaRepository.getNotasByAlunoAndDisciplina(
                                alunoId      = aluno.id,
                                disciplinaId = localDiscId
                            )
                        } catch (e: Exception) { emptyMap() }

                        if (notasMap.isEmpty()) continue

                        // converter chaves Int → "campo_N"  (NotaActivity lê "campo_0", "campo_1"...)
                        val notasFirestore = notasMap
                            .mapKeys { (k, _) -> "campo_$k" }
                            .filterValues { it.isNotBlank() }

                        if (notasFirestore.isNotEmpty()) {
                            alunoRef.collection("notas")
                                .document(firestoreDiscId)  // ID = firestoreId da disciplina
                                .set(notasFirestore)
                                .await()
                        }
                    }
                }

                Log.d(TAG, "Publicação concluída: ${alunos.size} alunos, ${disciplinas.size} disciplinas")

                withContext(Dispatchers.Main) {
                    progress.dismiss()
                    onSucesso(codigoSala)
                }

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao publicar turma", e)
                withContext(Dispatchers.Main) {
                    progress.dismiss()
                    onErro("Erro inesperado: ${e.message ?: "Erro desconhecido"}")
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────
    //  Helpers — controlo de duplicados
    // ─────────────────────────────────────────────────────────────

    /**
     * Verifica cache local (SharedPreferences) e depois Firestore.
     * Retorna Pair(salaId, codigo) ou null se não existir.
     */
    private suspend fun buscarSalaExistente(turmaId: Long): Pair<String, String>? {
        return try {
            val prefs       = context.getSharedPreferences("turma_online_map", Context.MODE_PRIVATE)
            val salaIdLocal = prefs.getString("sala_id_$turmaId", null)
            val codigoLocal = prefs.getString("sala_codigo_$turmaId", null)

            if (!salaIdLocal.isNullOrEmpty() && !codigoLocal.isNullOrEmpty()) {
                val doc = firestore.collection("salas").document(salaIdLocal).get().await()
                if (doc.exists() && doc.getBoolean("ativa") == true) {
                    return Pair(salaIdLocal, codigoLocal)
                }
            }

            // Fallback: procurar no Firestore pelo campo turmaLocalId
            val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return null
            val salas  = firestore.collection("salas")
                .whereEqualTo("criadorId", userId)
                .whereEqualTo("ativa", true)
                .whereEqualTo("turmaLocalId", turmaId)
                .get().await()

            if (!salas.isEmpty) {
                val doc    = salas.documents[0]
                val codigo = doc.getString("codigo") ?: return null
                marcarTurmaPublicada(turmaId, doc.id, codigo)
                return Pair(doc.id, codigo)
            }

            null
        } catch (e: Exception) {
            Log.w(TAG, "Erro ao buscar sala existente: ${e.message}")
            null
        }
    }

    private fun marcarTurmaPublicada(turmaId: Long, salaId: String, codigo: String) {
        try {
            context.getSharedPreferences("turma_online_map", Context.MODE_PRIVATE)
                .edit()
                .putString("sala_id_$turmaId", salaId)
                .putString("sala_codigo_$turmaId", codigo)
                .apply()

            // Guardar turmaLocalId no Firestore para pesquisa futura
            firestore.collection("salas").document(salaId)
                .update("turmaLocalId", turmaId)

        } catch (e: Exception) {
            Log.w(TAG, "Erro ao guardar mapeamento: ${e.message}")
        }
    }
}

package com.ap.pautaa.mapas.mapas

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Um aluno de uma sala ONLINE, com os campos necessários ao cálculo dos mapas —
 * equivalente aos campos de [com.ap.pautaa.Aluno] usados por [AproveitamentoPedagogico]
 * e [ResultadoAvaliacao], mas lidos diretamente do documento em
 * salas/{salaId}/alunos/{alunoId}.
 */
data class AlunoOnlineMapa(
    val firestoreId: String,
    val nome: String,
    val genero: String,
    val entradaTardia: Boolean,
    val statusSaida: String,
    val motivoSaida: String
)

private const val TAG = "MapasOnlineData"
private const val TOTAL_CAMPOS = 18

/**
 * Busca e calcula, 100% a partir do Firestore, os dados de um trimestre de uma sala
 * online: alunos (com situação de entrada/saída), disciplinas e as notas de cada aluno
 * em cada disciplina (campo_0..campo_17, no mesmo esquema usado por [NotasCacheOnline]).
 *
 * Não depende de Room/SQLite nem do NotaRepository local — tudo aqui vem das coleções:
 *   salas/{salaId}/alunos
 *   salas/{salaId}/disciplinas
 *   salas/{salaId}/alunos/{alunoId}/notas/{disciplinaId}
 */
object MapasOnlineDataSource {

    private fun ehMulher(genero: String): Boolean = genero != "H"

    private fun atIndice(trimestre: Int): Int = when (trimestre) {
        1 -> 4; 2 -> 10; 3 -> 16; else -> 4
    }

    private fun indicesTrimestre(trimestre: Int): IntRange = when (trimestre) {
        1 -> 0..4; 2 -> 6..10; 3 -> 12..16; else -> 0..4
    }

    private fun nota(campos: Map<Int, String>?, indice: Int): Float? =
        campos?.get(indice)?.replace(",", ".")?.toFloatOrNull()

    /** Lê todos os alunos da sala, já com os campos de entrada/saída. */
    suspend fun buscarAlunos(firestore: FirebaseFirestore, salaId: String): List<AlunoOnlineMapa> =
        withContext(Dispatchers.IO) {
            try {
                val snapshot = firestore.collection("salas")
                    .document(salaId)
                    .collection("alunos")
                    .get()
                    .await()

                snapshot.documents.mapNotNull { doc ->
                    val nome = doc.getString("nome")?.trim().orEmpty()
                    if (nome.isBlank()) return@mapNotNull null
                    AlunoOnlineMapa(
                        firestoreId = doc.id,
                        nome = nome,
                        genero = doc.getString("genero") ?: "H",
                        entradaTardia = doc.getBoolean("entradaTardia") ?: false,
                        statusSaida = doc.getString("statusSaida").orEmpty(),
                        motivoSaida = doc.getString("motivoSaida").orEmpty()
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao buscar alunos (sala=$salaId): ${e.message}")
                emptyList()
            }
        }

    /** Lê as disciplinas cadastradas na sala, ordenadas por nome. */
    suspend fun buscarDisciplinas(firestore: FirebaseFirestore, salaId: String): List<DisciplinaOnlineMapa> =
        withContext(Dispatchers.IO) {
            try {
                val snapshot = firestore.collection("salas")
                    .document(salaId)
                    .collection("disciplinas")
                    .get()
                    .await()

                snapshot.documents
                    .map { doc -> DisciplinaOnlineMapa(firestoreId = doc.id, nome = doc.getString("nome").orEmpty()) }
                    .sortedBy { it.nome }
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao buscar disciplinas (sala=$salaId): ${e.message}")
                emptyList()
            }
        }

    /**
     * Busca as notas (campo_0..campo_17) de UM aluno numa disciplina.
     * Chamada em paralelo por [calcularResultadoAvaliacao] para todos os alunos.
     */
    private suspend fun buscarNotasDoAluno(
        firestore: FirebaseFirestore,
        salaId: String,
        alunoFirestoreId: String,
        disciplinaFirestoreId: String
    ): Map<Int, String> {
        if (disciplinaFirestoreId.isBlank()) return emptyMap()
        return try {
            val doc = firestore.collection("salas")
                .document(salaId)
                .collection("alunos")
                .document(alunoFirestoreId)
                .collection("notas")
                .document(disciplinaFirestoreId)
                .get()
                .await()

            if (!doc.exists()) return emptyMap()
            val resultado = HashMap<Int, String>()
            for (i in 0 until TOTAL_CAMPOS) {
                val valor = doc.getString("campo_$i")
                if (!valor.isNullOrEmpty()) resultado[i] = valor
            }
            resultado
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao buscar notas (aluno=$alunoFirestoreId, disciplina=$disciplinaFirestoreId): ${e.message}")
            emptyMap()
        }
    }

    /**
     * Equivalente online de [ResultadoAvaliacao.calcular]: calcula, para cada disciplina
     * da sala, quantos alunos foram avaliados e quantos tiveram nota positiva no
     * trimestre, segundo as regras de avaliação da turma.
     */
    suspend fun calcularResultadoAvaliacao(
        firestore: FirebaseFirestore,
        salaId: String,
        trimestre: Int,
        alunos: List<AlunoOnlineMapa>,
        disciplinas: List<DisciplinaOnlineMapa>,
        regras: RegrasAvaliacaoTurma
    ): List<DisciplinaResultado> = withContext(Dispatchers.IO) {
        val avaliados = alunos.filter { it.statusSaida != "saiu" }
        val indiceAT = atIndice(trimestre)
        val indices = indicesTrimestre(trimestre)

        disciplinas.map { disciplina ->
            // Busca em paralelo as notas de todos os alunos avaliáveis nesta disciplina.
            val todasNotas: Map<String, Map<Int, String>> = avaliados
                .map { aluno ->
                    async { aluno.firestoreId to buscarNotasDoAluno(firestore, salaId, aluno.firestoreId, disciplina.firestoreId) }
                }
                .awaitAll()
                .toMap()

            val alunosAvaliados = avaliados.filter { aluno ->
                val notasAluno = todasNotas[aluno.firestoreId]
                when (regras.criterioAvaliado) {
                    CriterioAvaliado.APENAS_AT -> nota(notasAluno, indiceAT) != null
                    CriterioAvaliado.QUALQUER_NOTA_LANCADA -> indices.any { nota(notasAluno, it) != null }
                }
            }

            val positivos = alunosAvaliados.filter { aluno ->
                val at = nota(todasNotas[aluno.firestoreId], indiceAT) ?: 0f
                at >= regras.notaMinimaPositiva
            }

            DisciplinaResultado(
                nome = disciplina.nome,
                avalM = alunosAvaliados.count { ehMulher(it.genero) },
                avalHM = alunosAvaliados.size,
                posM = positivos.count { ehMulher(it.genero) },
                posHM = positivos.size
            )
        }
    }

    /** Equivalente online de [AproveitamentoPedagogico.calcular]. */
    fun calcularAproveitamentoPedagogico(
        turmaNome: String,
        alunos: List<AlunoOnlineMapa>,
        disciplinas: List<DisciplinaResultado>
    ): ClasseData {
        fun motivoEh(motivo: String, vararg chaves: String) = chaves.any { motivo.equals(it, ignoreCase = true) }
        fun perc(n: Int, d: Int): String {
            if (d <= 0) return "0.0"
            val valor = n * 100.0 / d
            return if (valor >= 99.95) "100" else String.format("%.1f", valor)
        }

        val matriculados = alunos.filter { !it.entradaTardia }
        val matHM = matriculados.size
        val matM = matriculados.count { ehMulher(it.genero) }

        val entradas = alunos.filter { it.entradaTardia }
        val entHM = entradas.size
        val entM = entradas.count { ehMulher(it.genero) }

        val totalHM = matHM + entHM
        val totalM = matM + entM

        val saidas = alunos.filter { it.statusSaida == "saiu" }
        val desistencias = saidas.filter { motivoEh(it.motivoSaida, "desistência", "desistencia") }
        val transferencias = saidas.filter { motivoEh(it.motivoSaida, "transferência", "transferencia") }
        val falecidos = saidas.filter { motivoEh(it.motivoSaida, "Falecido", "falecido") }

        val desHM = desistencias.size
        val desM = desistencias.count { ehMulher(it.genero) }
        val transHM = transferencias.size
        val transM = transferencias.count { ehMulher(it.genero) }
        val falHM = falecidos.size
        val falM = falecidos.count { ehMulher(it.genero) }
        val totalSaidasHM = saidas.size
        val totalSaidasM = saidas.count { ehMulher(it.genero) }

        val discMaiorAval = disciplinas.maxByOrNull { it.avalHM }
        val avalHM = discMaiorAval?.avalHM ?: 0
        val avalM = discMaiorAval?.avalM ?: 0

        val discMaiorPos = disciplinas.maxByOrNull { it.posHM }
        val posHM = discMaiorPos?.posHM ?: 0
        val posM = discMaiorPos?.posM ?: 0

        return ClasseData(
            nome = turmaNome,
            matM = matM, matHM = matHM,
            entM = entM, entHM = entHM,
            totalM = totalM, totalHM = totalHM,
            desM = desM, desHM = desHM,
            transM = transM, transHM = transHM,
            falecidosM = falM, falecidosHM = falHM,
            totalSaidasM = totalSaidasM, totalSaidasHM = totalSaidasHM,
            avalM = avalM, avalHM = avalHM,
            posM = posM, posHM = posHM,
            percRelM = perc(avalM, matM), percRelHM = perc(avalHM, matHM),
            percFimM = perc(posM, avalM), percFimHM = perc(posHM, avalHM)
        )
    }
}

data class DisciplinaOnlineMapa(
    val firestoreId: String,
    val nome: String
)

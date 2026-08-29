package com.ap.pautaa

import android.app.ProgressDialog
import android.content.Context
import android.util.Log
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.repositorio.NotaRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.widget.Toast
import com.ap.pautaa.entity.Disciplina

/**
 * BackupManager — APP DO PROFESSOR.
 *
 * Responsável apenas por criar o backup da turma via Cloud Function
 * `criarBackupTurma`. A consulta de notas por código e os vínculos
 * com encarregados pertencem ao app do Encarregado, em outro módulo
 * (ver BackupManager em app-encarregado/).
 *
 * Nenhum código (turma/aluno) é gerado aqui — tudo é calculado no
 * servidor, evitando que o algoritmo seja extraído do APK.
 */
class BackupManager(
    private val context: Context,
    private val appDatabase: AppDatabase,
    private val alunoHelper: AlunoHelper,
) {
    companion object {
        private const val TAG = "BackupManager"
    }
    private suspend fun obterTokenAtualizado(): String? {
        return try {
            val user = FirebaseAuth.getInstance().currentUser

            Log.d(TAG, "========== FIREBASE AUTH ==========")
            Log.d(TAG, "UID: ${user?.uid}")
            Log.d(TAG, "EMAIL: ${user?.email}")
            Log.d(TAG, "LOGADO: ${user != null}")

            if (user == null) {
                Log.e(TAG, "Nenhum usuário autenticado.")
                return null
            }

            val result = user.getIdToken(true).await()
            val token = result.token

            Log.d(TAG, "TOKEN EXISTE: ${token != null}")
            Log.d(TAG, "TOKEN (40 primeiros): ${token?.take(40)}")

            token
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao renovar token", e)
            null
        }
    }
    private val functions: FirebaseFunctions = Firebase.functions("us-central1")
    private var progressDialog: ProgressDialog? = null

    // =========================================================
    // BACKUP — via Cloud Function criarBackupTurma
    // =========================================================

    fun fazerBackupTurma(
        turma: Turma,
        onSucesso: ((String, Int) -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        val currentUser = FirebaseAuth.getInstance().currentUser

        if (currentUser == null) {
            mostrarDialogoErro(
                titulo = "Erro de Autenticação",
                mensagem = "É necessário estar conectado para realizar o backup oficial."
            )
            onErro?.invoke("Usuario nao autenticado")
            return
        }

        mostrarDialogoConfirmacaoBackup(
            nomeTurma = turma.nome ?: "Turma",
            onConfirmar = { executarBackupTurma(turma, onSucesso, onErro) },
            onCancelar = { onErro?.invoke("Backup cancelado pelo usuario") }
        )
    }
// ============================================================
// COLAR DENTRO DA CLASSE BackupManager.
//
// ATENÇÃO: os construtores de Turma(...) e Disciplina(...) abaixo
// foram inferidos a partir dos campos já vistos em uso no projeto
// (turma.nome, turma.descricao, turma.classe, turma.diretor,
// turma.cor, turma.codigoUnico / codigo_unico; disciplina.nome,
// disciplina.prof, disciplina.nomecarga, disciplina.descricao,
// disciplina.turmaId). Se o nome exato de algum parâmetro ou a
// ordem no data class Turma/Disciplina for diferente, ajusta as
// chamadas Turma(...) e Disciplina(...) abaixo — o resto do fluxo
// (chamada à function, gravação em Room/SQLite) já está correto.
// ============================================================

    /**
     * Restaura TODAS as turmas do backup do usuário autenticado,
     * chamando a Cloud Function `restaurarBackupTurmas` (Firestore)
     * e reconstruindo tudo localmente: turmas (Room), disciplinas
     * (Room), alunos (SQLite via AlunoHelper) e notas (NotaRepository).
     *
     * Mostra diálogo de confirmação antes, progresso durante, e
     * resumo no fim — chamado a partir do menu do avatar no HomeFragment.
     */
    fun mostrarDialogoRestaurar(onConcluido: (() -> Unit)? = null) {
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null) {
            mostrarDialogoErro(
                titulo = "Erro de Autenticação",
                mensagem = "É necessário estar conectado para restaurar o backup."
            )
            return
        }

        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Restaurar Backup")
            .setMessage(
                "Isto vai restaurar TODAS as turmas salvas na nuvem para este dispositivo.\n\n" +
                        "Turmas que já existem localmente com o mesmo nome poderão ficar duplicadas.\n\n" +
                        "Deseja continuar?"
            )
            .setPositiveButton("Sim, Restaurar") { dialog, _ ->
                dialog.dismiss()
                executarRestaurarBackup(onConcluido)
            }
            .setNegativeButton("Cancelar") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun executarRestaurarBackup(onConcluido: (() -> Unit)?) {
        mostrarProgresso("Verificando dados antigos...")

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // ─────────────────────────────────────────────────────
                // FASE 0 — MIGRAÇÃO: existe backup antigo no Realtime
                // Database para este usuário? Se sim, restaura DAÍ
                // (assume-se mais recente que qualquer coisa no
                // Firestore) e apaga o nó em seguida. Só quando não
                // houver nada no Realtime é que seguimos para o
                // Firestore normalmente.
                // ─────────────────────────────────────────────────────
                val restauradoDoRealtime = tentarRestaurarEMigrarDoRealtime()
                if (restauradoDoRealtime) {
                    withContext(Dispatchers.Main) {
                        onConcluido?.invoke()
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    atualizarProgresso("Buscando backup na nuvem...")
                }

                val token = obterTokenAtualizado()
                if (token == null) {
                    withContext(Dispatchers.Main) {
                        dismissProgresso()
                        mostrarDialogoErro(
                            "Erro de Autenticação",
                            "É necessário fazer login para continuar."
                        )
                    }
                    return@launch
                }
                val resultado = functions
                    .getHttpsCallable("restaurarBackupTurmas")
                    .call()
                    .await()

                @Suppress("UNCHECKED_CAST")
                val resposta = resultado.getData() as? Map<String, Any>
                    ?: throw Exception("Resposta inesperada do servidor")

                @Suppress("UNCHECKED_CAST")
                val turmasRaw = resposta["turmas"] as? List<Map<String, Any>> ?: emptyList()

                if (turmasRaw.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        dismissProgresso()
                        mostrarDialogoErro("Nada para Restaurar", "Não foi encontrado nenhum backup salvo na nuvem.")
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    atualizarProgresso("Restaurando ${turmasRaw.size} turma(s)...")
                }

                val (totalDisciplinas, totalAlunos, totalNotas) = restaurarTurmasLocalmente(turmasRaw)

                withContext(Dispatchers.Main) {
                    dismissProgresso()
                    mostrarDialogoRestauracaoSucesso(turmasRaw.size, totalDisciplinas, totalAlunos, totalNotas)
                    onConcluido?.invoke()
                }

            } catch (e: Exception) {
                Log.e(TAG, "ERRO AO RESTAURAR BACKUP", e)
                withContext(Dispatchers.Main) {
                    dismissProgresso()
                    mostrarDialogoErro("Erro ao Restaurar", mensagemDeErroFunction(e))
                }
            }
        }
    }

    /**
     * Verifica se o usuário autenticado ainda tem backup antigo em
     * `backups/{uid}/turmas` no Realtime Database. Se existir:
     * restaura tudo localmente a partir dali e depois apaga o nó
     * (para que o próximo backup vá limpo para o Firestore).
     *
     * Retorna true se encontrou e restaurou algo do Realtime
     * (nesse caso o Firestore NÃO é consultado nesta passada);
     * false se não havia nada lá (segue fluxo normal via Firestore).
     */
    private suspend fun tentarRestaurarEMigrarDoRealtime(): Boolean {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return false

        val realtimeRef = FirebaseDatabase.getInstance()
            .getReference("backups")
            .child(userId)
            .child("turmas")

        val snapshot: DataSnapshot = try {
            realtimeRef.get().await()
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao consultar backup antigo no Realtime Database", e)
            return false
        }

        if (!snapshot.exists() || !snapshot.hasChildren()) {
            return false
        }

        Log.d(TAG, "Backup antigo encontrado no Realtime Database (${snapshot.childrenCount} turma(s)). Migrando...")

        withContext(Dispatchers.Main) {
            atualizarProgresso("Restaurando dados antigos encontrados...")
        }

        val turmasRaw = mutableListOf<Map<String, Any>>()
        for (turmaSnapshot in snapshot.children) {
            val turmaData = turmaSnapshot.child("turma").value as? Map<*, *> ?: continue

            @Suppress("UNCHECKED_CAST")
            val turmaMap = (turmaData as Map<String, Any?>).toMutableMap()

            @Suppress("UNCHECKED_CAST")
            val disciplinasRaw = turmaSnapshot.child("disciplinas").value as? List<Map<String, Any>>
                ?: emptyList()
            turmaMap["disciplinas"] = disciplinasRaw

            @Suppress("UNCHECKED_CAST")
            turmasRaw.add(turmaMap as Map<String, Any>)
        }

        if (turmasRaw.isEmpty()) {
            // Nó existe mas não tinha dados úteis; limpa mesmo assim.
            apagarBackupRealtime(realtimeRef)
            return false
        }

        withContext(Dispatchers.Main) {
            atualizarProgresso("Restaurando ${turmasRaw.size} turma(s) antiga(s)...")
        }

        val (totalDisciplinas, totalAlunos, totalNotas) = restaurarTurmasLocalmente(turmasRaw)

        // Só apaga do Realtime depois de confirmar que a restauração
        // local terminou sem lançar exceção.
        apagarBackupRealtime(realtimeRef)

        withContext(Dispatchers.Main) {
            dismissProgresso()
            mostrarDialogoRestauracaoSucesso(turmasRaw.size, totalDisciplinas, totalAlunos, totalNotas)
        }

        return true
    }

    private suspend fun apagarBackupRealtime(realtimeRef: com.google.firebase.database.DatabaseReference) {
        try {
            realtimeRef.removeValue().await()
            Log.d(TAG, "Backup antigo removido do Realtime Database após migração.")
        } catch (e: Exception) {
            // Não interrompe o fluxo — os dados já foram restaurados
            // localmente; a limpeza pode ser tentada de novo na
            // próxima restauração.
            Log.e(TAG, "Falha ao apagar backup antigo do Realtime Database", e)
        }
    }

    /**
     * Grava localmente (Room/SQLite) uma lista de turmas no mesmo
     * formato usado pela Cloud Function `restaurarBackupTurmas`
     * (chaves: nome, descricao, classe, diretor, cor, codigoUnico,
     * disciplinas[].{nome, professorNome, nomecarga, descricao,
     * alunos[].{nome, genero, idade, numero, temDeficiencia,
     * tipoDeficiencia, ehOrfao, tipoOrfao, notas{campo_N: valor}}}).
     *
     * Retorna (totalDisciplinas, totalAlunos, totalNotas).
     */
    private suspend fun restaurarTurmasLocalmente(
        turmasRaw: List<Map<String, Any>>
    ): Triple<Int, Int, Int> {
        var totalDisciplinas = 0
        var totalAlunos = 0
        var totalNotas = 0

        val notaRepository = NotaRepository(context)

        for (turmaMap in turmasRaw) {
            val novaTurma = Turma(
                nome = textoOuVazio(turmaMap["nome"]),
                descricao = textoOuVazio(turmaMap["descricao"]),
                classe = textoOuVazio(turmaMap["classe"]),
                diretor = textoOuVazio(turmaMap["diretor"]),
                cor = turmaMap["cor"]?.toString()?.takeIf { it.isNotBlank() } ?: "#2196F3",
                codigo_unico = turmaMap["codigoUnico"]?.toString()
            )
            val novaTurmaId = appDatabase.turmaDao().insertTurma(novaTurma)

            @Suppress("UNCHECKED_CAST")
            val disciplinasRaw = turmaMap["disciplinas"] as? List<Map<String, Any>> ?: emptyList()

            for (discMap in disciplinasRaw) {
                val novaDisciplina = Disciplina(
                    nome = textoOuVazio(discMap["nome"]),
                    prof = textoOuVazio(discMap["professorNome"]),
                    nomecarga = textoOuVazio(discMap["nomecarga"]),
                    descricao = textoOuVazio(discMap["descricao"]),
                    turmaId = novaTurmaId
                )
                val novaDisciplinaId = appDatabase.disciplinaDao().inserir(novaDisciplina)
                totalDisciplinas++

                @Suppress("UNCHECKED_CAST")
                val alunosRaw = discMap["alunos"] as? List<Map<String, Any>> ?: emptyList()

                for (alunoMap in alunosRaw) {
                    val novoAluno = Aluno(
                        id = 0L,
                        nome = textoOuVazio(alunoMap["nome"]),
                        genero = textoOuVazio(alunoMap["genero"]),
                        idade = numeroParaInt(alunoMap["idade"]),
                        disciplinaId = novaDisciplinaId,
                        numero = numeroParaInt(alunoMap["numero"]),
                        temDeficiencia = alunoMap["temDeficiencia"] as? Boolean ?: false,
                        tipoDeficiencia = textoOuVazio(alunoMap["tipoDeficiencia"]),
                        ehOrfao = alunoMap["ehOrfao"] as? Boolean ?: false,
                        tipoOrfao = textoOuVazio(alunoMap["tipoOrfao"]),
                        statusSaida = "entrou",
                        motivoSaida = "",
                        entradaTardia = false
                    )
                    val novoAlunoId = alunoHelper.addAluno(novoAluno)
                    totalAlunos++

                    // ⚠️ Os valores de "notas" podem vir como String
                    // (Firestore/Cloud Function) ou como Long/Double
                    // (Realtime Database, que não força tipo em JSON
                    // numérico). Por isso o cast é para Map<String, Any?>
                    // e cada valor é convertido com toString().
                    @Suppress("UNCHECKED_CAST")
                    val notasRaw = alunoMap["notas"] as? Map<String, Any?> ?: emptyMap()

                    for ((campoChave, valorBruto) in notasRaw) {
                        // campoChave vem como "campo_0", "campo_1", etc.
                        val campoIndice = campoChave.removePrefix("campo_").toIntOrNull() ?: continue
                        val valor = valorBruto?.toString() ?: continue
                        notaRepository.saveNota(
                            alunoId = novoAlunoId,
                            disciplinaId = novaDisciplinaId,
                            campoIndice = campoIndice,
                            valor = valor
                        )
                        totalNotas++
                    }
                }
            }
        }

        return Triple(totalDisciplinas, totalAlunos, totalNotas)
    }

    /**
     * Converte com segurança um valor de origem desconhecida (String,
     * Long, Double, Boolean...) para texto. Usado porque o Realtime
     * Database não força tipo em campos que deveriam ser String —
     * um valor que parece número pode vir como Long em vez de String.
     */
    private fun textoOuVazio(valor: Any?): String = valor?.toString() ?: ""

    /**
     * Converte com segurança um valor numérico vindo de um Map de
     * origem desconhecida (Firestore devolve Long; Realtime Database
     * pode devolver Long ou Double dependendo de como foi gravado).
     */
    private fun numeroParaInt(valor: Any?): Int {
        return when (valor) {
            is Long -> valor.toInt()
            is Int -> valor
            is Double -> valor.toInt()
            is String -> valor.toIntOrNull() ?: 0
            else -> 0
        }
    }

    private fun mostrarDialogoRestauracaoSucesso(
        totalTurmas: Int,
        totalDisciplinas: Int,
        totalAlunos: Int,
        totalNotas: Int
    ) {
        val mensagem = """
        Restauração concluída com sucesso!

        Turmas restauradas: $totalTurmas
        Disciplinas: $totalDisciplinas
        Alunos: $totalAlunos
        Notas: $totalNotas
    """.trimIndent()

        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Backup Restaurado")
            .setMessage(mensagem)
            .setPositiveButton("OK") { dialog, _ -> dialog.dismiss() }
            .show()
    }
    private fun executarBackupTurma(
        turma: Turma,
        onSucesso: ((String, Int) -> Unit)?,
        onErro: ((String) -> Unit)?
    ) {
        mostrarProgresso("Preparando dados para backup...")

        CoroutineScope(Dispatchers.IO).launch {

// ✅ CORREÇÃO — colar como PRIMEIRA instrução dentro do try {}
            val token = obterTokenAtualizado()
            if (token == null) {
                withContext(Dispatchers.Main) {
                    dismissProgresso()
                    mostrarDialogoErro(
                        "Erro de Autenticação",
                        "É necessário fazer login para continuar."
                    )
                    onErro?.invoke("Token inválido ou expirado")
                }
                return@launch
            }

            try {
                val alunosDaTurma = try {
                    alunoHelper.getAlunosByTurma(turma.id)
                } catch (e: Exception) {
                    emptyList()
                }

                if (alunosDaTurma.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        dismissProgresso()
                        mostrarDialogoErro("Validação Falhou", "A turma não possui alunos cadastrados.")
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
                        mostrarDialogoErro("Validação Falhou", "A turma não possui disciplinas cadastradas.")
                        onErro?.invoke("Nenhuma disciplina encontrada")
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    atualizarProgresso("Montando pacote de ${disciplinas.size} disciplinas e ${alunosDaTurma.size} alunos...")
                }

                // Monta o payload cru — SEM nenhum código gerado aqui.
                // O servidor é quem gera codigoTurma e codigoAluno.
                val disciplinasPayload = disciplinas.map { disciplina ->
                    val notaRepository = NotaRepository(context)

                    val alunosPayload = alunosDaTurma.map { aluno ->
                        val notasMap = try {
                            notaRepository.getNotasByAlunoAndDisciplina(
                                alunoId = aluno.id,
                                disciplinaId = disciplina.id
                            )
                        } catch (e: Exception) {
                            emptyMap()
                        }
                        val notasForPayload = notasMap.mapKeys { (campoIndice, _) -> "campo_$campoIndice" }

                        hashMapOf(
                            "id" to aluno.id,
                            "nome" to (aluno.nome ?: ""),
                            "genero" to (aluno.genero ?: ""),
                            "idade" to (aluno.idade ?: 0),
                            "numero" to (aluno.numero ?: 0),
                            "temDeficiencia" to (aluno.temDeficiencia ?: false),
                            "tipoDeficiencia" to (aluno.tipoDeficiencia ?: ""),
                            "ehOrfao" to (aluno.ehOrfao ?: false),
                            "tipoOrfao" to (aluno.tipoOrfao ?: ""),
                            "notas" to notasForPayload
                        )
                    }

                    hashMapOf(
                        "id" to disciplina.id,
                        "nome" to (disciplina.nome ?: ""),
                        "professorNome" to (disciplina.prof ?: ""),
                        "nomecarga" to (disciplina.nomecarga ?: ""),
                        "descricao" to (disciplina.descricao ?: ""),
                        "alunos" to alunosPayload
                    )
                }

                val turmaPayload = hashMapOf(
                    "id" to turma.id,
                    "nome" to (turma.nome ?: ""),
                    "descricao" to (turma.descricao ?: ""),
                    "classe" to (turma.classe ?: ""),
                    "diretor" to (turma.diretor ?: ""),
                    "cor" to (turma.cor ?: "")
                )

                val payload = hashMapOf(
                    "turma" to turmaPayload,
                    "disciplinas" to disciplinasPayload
                )

                withContext(Dispatchers.Main) {
                    atualizarProgresso("Enviando backup para o servidor...")
                }

                Log.d(TAG, "===================================")
                Log.d(TAG, "Chamando Cloud Function criarBackupTurma...")

                val resultado = functions
                    .getHttpsCallable("criarBackupTurma")
                    .call(payload)
                    .await()

                Log.d(TAG, "Cloud Function respondeu com sucesso.")

                @Suppress("UNCHECKED_CAST")
                val resposta = resultado.getData() as? Map<String, Any>
                    ?: throw Exception("Resposta inesperada do servidor")

                val codigoTurma = resposta["codigoTurma"] as? String ?: ""
                val totalAlunos = (resposta["totalAlunos"] as? Long)?.toInt() ?: 0
                val totalDisciplinas = (resposta["totalDisciplinas"] as? Long)?.toInt() ?: 0
                val totalNotas = (resposta["totalNotas"] as? Long)?.toInt() ?: 0

                // Salva o código localmente no SQLite (para consulta rápida offline)
                val codigoHelper = CodigoHelper(context)
                codigoHelper.salvarCodigo(
                    turmaId = turma.id,
                    codigoUnico = codigoTurma,
                    turmaNome = turma.nome ?: ""
                )

                withContext(Dispatchers.Main) {
                    dismissProgresso()
                    mostrarDialogoBackupSucesso(codigoTurma, totalAlunos, totalDisciplinas, totalNotas)
                    onSucesso?.invoke(codigoTurma, totalAlunos)
                }

            } catch (e: Exception) {
                Log.e(TAG, "ERRO NO BACKUP", e)
                withContext(Dispatchers.Main) {
                    dismissProgresso()
                    val mensagem = mensagemDeErroFunction(e)
                    mostrarDialogoErro("Erro no Backup", mensagem)
                    onErro?.invoke(mensagem)
                }
            }
        }
    }
    /**
     * Versão silenciosa do backup, sem diálogos — usada pelo BackupWorker
     * para backups automáticos em background.
     */
    fun fazerBackupSilencioso(
        turma: Turma,
        onSucesso: ((String, Int) -> Unit)? = null,
        onErro: ((String) -> Unit)? = null
    ) {
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null) {
            onErro?.invoke("Usuario nao autenticado")
            return
        }
        executarBackupSilencioso(turma, onSucesso, onErro)
    }

    private fun executarBackupSilencioso(
        turma: Turma,
        onSucesso: ((String, Int) -> Unit)?,
        onErro: ((String) -> Unit)?
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val token = obterTokenAtualizado()
                if (token == null) {
                    withContext(Dispatchers.Main) {
                        onErro?.invoke("Token inválido ou expirado")
                    }
                    return@launch
                }

                val alunosDaTurma = try {
                    alunoHelper.getAlunosByTurma(turma.id)
                } catch (e: Exception) {
                    emptyList()
                }

                if (alunosDaTurma.isEmpty()) {
                    withContext(Dispatchers.Main) { onErro?.invoke("Nenhum aluno encontrado") }
                    return@launch
                }

                val disciplinas = try {
                    appDatabase.disciplinaDao().buscarPorTurmaIdSync(turma.id)
                } catch (e: Exception) {
                    emptyList()
                }

                if (disciplinas.isEmpty()) {
                    withContext(Dispatchers.Main) { onErro?.invoke("Nenhuma disciplina encontrada") }
                    return@launch
                }

                val disciplinasPayload = disciplinas.map { disciplina ->
                    val notaRepository = NotaRepository(context)
                    val alunosPayload = alunosDaTurma.map { aluno ->
                        val notasMap = try {
                            notaRepository.getNotasByAlunoAndDisciplina(
                                alunoId = aluno.id,
                                disciplinaId = disciplina.id
                            )
                        } catch (e: Exception) {
                            emptyMap()
                        }
                        val notasForPayload = notasMap.mapKeys { (campoIndice, _) -> "campo_$campoIndice" }

                        hashMapOf(
                            "id" to aluno.id,
                            "nome" to (aluno.nome ?: ""),
                            "genero" to (aluno.genero ?: ""),
                            "idade" to (aluno.idade ?: 0),
                            "numero" to (aluno.numero ?: 0),
                            "temDeficiencia" to (aluno.temDeficiencia ?: false),
                            "tipoDeficiencia" to (aluno.tipoDeficiencia ?: ""),
                            "ehOrfao" to (aluno.ehOrfao ?: false),
                            "tipoOrfao" to (aluno.tipoOrfao ?: ""),
                            "notas" to notasForPayload
                        )
                    }

                    hashMapOf(
                        "id" to disciplina.id,
                        "nome" to (disciplina.nome ?: ""),
                        "professorNome" to (disciplina.prof ?: ""),
                        "nomecarga" to (disciplina.nomecarga ?: ""),
                        "descricao" to (disciplina.descricao ?: ""),
                        "alunos" to alunosPayload
                    )
                }

                val turmaPayload = hashMapOf(
                    "id" to turma.id,
                    "nome" to (turma.nome ?: ""),
                    "descricao" to (turma.descricao ?: ""),
                    "classe" to (turma.classe ?: ""),
                    "diretor" to (turma.diretor ?: ""),
                    "cor" to (turma.cor ?: "")
                )

                val payload = hashMapOf(
                    "turma" to turmaPayload,
                    "disciplinas" to disciplinasPayload
                )

                val resultado = functions
                    .getHttpsCallable("criarBackupTurma")
                    .call(payload)
                    .await()

                @Suppress("UNCHECKED_CAST")
                val resposta = resultado.getData() as? Map<String, Any>
                    ?: throw Exception("Resposta inesperada do servidor")

                val codigoTurma = resposta["codigoTurma"] as? String ?: ""
                val totalAlunos = (resposta["totalAlunos"] as? Long)?.toInt() ?: 0

                val codigoHelper = CodigoHelper(context)
                codigoHelper.salvarCodigo(
                    turmaId = turma.id,
                    codigoUnico = codigoTurma,
                    turmaNome = turma.nome ?: ""
                )

                withContext(Dispatchers.Main) {
                    onSucesso?.invoke(codigoTurma, totalAlunos)
                }

            } catch (e: Exception) {
                Log.e(TAG, "ERRO NO BACKUP SILENCIOSO", e)
                withContext(Dispatchers.Main) {
                    onErro?.invoke(mensagemDeErroFunction(e))
                }
            }
        }
    }
    // =========================================================
    // Código local (SQLite) — copiar código já salvo
    // =========================================================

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
                mostrarDialogoCodigoCopiado(turma.nome ?: "", codigo)
                onSucesso?.invoke(codigo)
            } else {
                mostrarDialogoErro(
                    titulo = "Código Não Encontrado",
                    mensagem = "A turma '${turma.nome}' ainda não possui código salvo.\n\nFaça um backup para gerar o código."
                )
                onErro?.invoke("Codigo nao encontrado")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao copiar codigo: ${e.message}", e)
            mostrarDialogoErro("Erro", "Erro: ${e.message}")
            onErro?.invoke(e.message ?: "Erro desconhecido")
        }
    }

    // =========================================================
    // Tradução de erros da Cloud Function para mensagens legíveis
    // =========================================================
    private fun mensagemDeErroFunction(e: Exception): String {
        if (e is FirebaseFunctionsException) {
            return when (e.code) {
                FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                    "É necessário fazer login para continuar."
                FirebaseFunctionsException.Code.INVALID_ARGUMENT ->
                    e.message ?: "Dados inválidos."
                else -> e.message ?: "Erro desconhecido no servidor."
            }
        }
        return e.message ?: "Erro desconhecido."
    }

    // =========================================================
    // Dialogs
    // =========================================================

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
                        "- Dados da turma\n- Disciplinas\n- Alunos\n- Notas\n" +
                        "- Códigos individuais dos alunos (gerados pelo servidor)\n\n" +
                        "Os dados serão salvos na nuvem e poderão ser restaurados posteriormente.\n\n" +
                        "Encarregados vinculados a alunos com notas alteradas serão notificados."
            )
            .setPositiveButton("Sim, Fazer Backup") { dialog, _ -> dialog.dismiss(); onConfirmar() }
            .setNegativeButton("Cancelar") { dialog, _ -> dialog.dismiss(); onCancelar() }
            .show()
    }

    private fun mostrarDialogoBackupSucesso(
        codigoTurma: String,
        totalAlunos: Int,
        totalDisciplinas: Int,
        totalNotas: Int
    ) {
        val mensagem = """
            Backup concluído com sucesso!

            Código da Turma: $codigoTurma
            Total de alunos: $totalAlunos
            Total de disciplinas: $totalDisciplinas
            Total de notas: $totalNotas
        """.trimIndent()

        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Backup Concluído")
            .setMessage(mensagem)
            .setCancelable(false)
            .setPositiveButton("Copiar Código") { dialog, _ ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("codigoTurma", codigoTurma))
                Toast.makeText(context, "Código copiado", Toast.LENGTH_LONG).show()
                dialog.dismiss()
            }
            .setNegativeButton("Fechar") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun mostrarDialogoCodigoCopiado(nomeTurma: String, codigo: String) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle("Código Copiado")
            .setMessage("Turma: $nomeTurma\n\nCódigo: $codigo\n\nO código foi copiado para a área de transferência.")
            .setPositiveButton("OK") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun mostrarDialogoErro(titulo: String, mensagem: String) {
        MaterialAlertDialogBuilder(context, R.style.CustomAlertDialog)
            .setTitle(titulo)
            .setMessage(mensagem)
            .setPositiveButton("OK") { dialog, _ -> dialog.dismiss() }
            .show()
    }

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
}


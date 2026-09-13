package com.ap.pautaa.sala

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import kotlinx.coroutines.channels.awaitClose


// ─────────────────────────────────────────────────────────────────────────────
// SALA MANAGER
// ─────────────────────────────────────────────────────────────────────────────

class SalaManager(private val context: Context) {

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val prefs: SharedPreferences =
        context.getSharedPreferences("salas_cache_v2", Context.MODE_PRIVATE)
    private val gson = Gson()

    // ── Path helpers ─────────────────────────────────────────────────────────

    /** salas/{salaId} */
    private fun salaDoc(salaId: String) =
        firestore.collection(COL_SALAS).document(salaId)

    /** salas/{salaId}/membros/{uid} */
    private fun membroDoc(salaId: String, uid: String) =
        salaDoc(salaId).collection(COL_MEMBROS).document(uid)

    /** users/{uid}/minhasSalas/{salaId} */
    private fun salaRefDoc(uid: String, salaId: String) =
        firestore.collection(COL_USERS).document(uid)
            .collection(COL_MINHAS_SALAS).document(salaId)

    /** users/{uid}/minhasSalas */
    private fun minhasSalasCol(uid: String) =
        firestore.collection(COL_USERS).document(uid)
            .collection(COL_MINHAS_SALAS)

    companion object {
        private const val TAG = "SalaManager"

        // Firestore collections
        private const val COL_SALAS = "salas"
        private const val COL_MEMBROS = "membros"
        private const val COL_MENSAGENS = "mensagens"
        private const val COL_DISCIPLINAS = "disciplinas"
        private const val COL_USERS = "users"
        private const val COL_MINHAS_SALAS = "minhasSalas"

        // Cache keys
        private const val KEY_MINHAS_SALAS = "minhas_salas_v2"
        private const val KEY_SALAS_PUBLICAS = "salas_publicas_v2"
        private const val KEY_LAST_UPDATE = "last_update_"
        private const val CACHE_TTL_MS = 5 * 60 * 1000L

        private const val CODIGO_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    }

    // ── Auth helper ──────────────────────────────────────────────────────────

    private fun requireUid(): String =
        auth.currentUser?.uid ?: error("Usuário não autenticado")

    // ─────────────────────────────────────────────────────────────────────────
    // PUBLIC API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Joins a room by code.
     * Atomically writes:
     *   1. salas/{salaId}/membros/{uid}     — new member
     *   2. users/{uid}/minhasSalas/{salaId} — lightweight ref
     *   3. increments salas/{salaId}.totalMembros
     */
    suspend fun criarSala(
        nome: String,
        classe: String,
        descricao: String,
        categoria: String = "Geral",
        cor: String = "bottom_nav_glow",
        /**
         * ID da escola a vincular. Se deixado vazio, é resolvido automaticamente
         * a partir de users/{uid}.escolaVinculadaId — assim toda sala criada
         * por um professor vinculado a uma escola já nasce ligada a ela,
         * sem cada tela ter de passar o valor manualmente.
         * Passa um valor explícito só quando quiseres uma sala SEM escola
         * mesmo o professor tendo uma vinculada (caso raro).
         */
        escolaId: String = ""
    ): Result<Sala> = runCatching {
        val escolaIdResolvido = if (escolaId.isNotEmpty()) {
            escolaId
        } else {
            buscarEscolaVinculadaDoProfessor()
        }

        val resultado = FirebaseFunctions.getInstance()
            .getHttpsCallable("criarSala")
            .call(mapOf(
                "nome" to nome,
                "classe" to classe,
                "descricao" to descricao,
                "categoria" to categoria,
                "cor" to cor,
                "escolaId" to escolaIdResolvido
            ))
            .await()

        @Suppress("UNCHECKED_CAST")
        val data = resultado.getData() as Map<String, Any>
        val salaId = data["salaId"] as String
        val codigo = data["codigo"] as String

        invalidateCache(KEY_MINHAS_SALAS)
        Log.d(TAG, "Sala criada via Function: $nome | $codigo | escola: ${escolaIdResolvido.ifEmpty { "nenhuma" }}")

        Sala(
            id = salaId,
            codigo = codigo,
            nome = nome.trim(),
            classe = classe.trim(),
            descricao = descricao.trim(),
            criadorId = requireUid(),
            categoria = categoria,
            cor = cor,
            escolaId = escolaIdResolvido,
            ativa = true
        )
    }

    /**
     * Lê users/{uid}.escolaVinculadaId — a escola do professor (um professor
     * pertence no máximo a uma escola). Retorna "" se não estiver vinculado
     * ou em caso de erro de leitura (nunca lança, para não bloquear criarSala).
     */
    private suspend fun buscarEscolaVinculadaDoProfessor(): String {
        return try {
            val uid = auth.currentUser?.uid ?: return ""
            firestore.collection(COL_USERS).document(uid).get().await()
                .getString("escolaVinculadaId") ?: ""
        } catch (e: Exception) {
            Log.w(TAG, "Não foi possível obter escolaVinculadaId: ${e.message}")
            ""
        }
    }

    suspend fun entrarNaSala(codigo: String): Result<Sala> = runCatching {
        val resultado = FirebaseFunctions.getInstance()
            .getHttpsCallable("entrarNaSala")
            .call(mapOf("codigo" to codigo))
            .await()

        @Suppress("UNCHECKED_CAST")
        val data = resultado.getData() as Map<String, Any>

        @Suppress("UNCHECKED_CAST")
        val salaMap = data["sala"] as Map<String, Any>

        invalidateCache(KEY_MINHAS_SALAS)
        Log.d(TAG, "Entrou na sala via Function: ${salaMap["nome"]}")

        Sala(
            id = salaMap["id"] as String,
            codigo = salaMap["codigo"] as String,
            nome = salaMap["nome"] as String,
            classe = salaMap["classe"] as String,
            cor = salaMap["cor"] as? String ?: "bottom_nav_glow",
            criadorId = salaMap["criadorId"] as? String ?: "",
            totalMembros = (salaMap["totalMembros"] as? Number)?.toInt() ?: 0,
            ativa = true
        )
    }
    /**
     * Fetches the current user's rooms.
     * Reads ONLY users/{uid}/minhasSalas — never scans the full "salas" collection.
     * Falls back to local cache on network error.
     */
    suspend fun buscarMinhasSalas(usarCache: Boolean = true): Result<List<SalaRef>> = runCatching {
        val uid = requireUid()

        if (usarCache) {
            loadFromCache<SalaRef>(KEY_MINHAS_SALAS)
                ?.also { return@runCatching it }
        }

        val refs = minhasSalasCol(uid)
            .orderBy("ultimaAtividade", Query.Direction.DESCENDING)
            .get().await()
            .documents
            .mapNotNull { doc ->
                runCatching { doc.toObject(SalaRef::class.java) }
                    .onFailure { Log.e(TAG, "Erro ao deserializar SalaRef ${doc.id}: ${it.message}") }
                    .getOrNull()
            }

        saveToCache(KEY_MINHAS_SALAS, refs)
        Log.d(TAG, "${refs.size} refs carregadas do Firestore")
        refs
    }.recoverWith(KEY_MINHAS_SALAS)

    /**
     * Fetches full room details for a single room.
     * Use this when opening the room screen — not in list views.
     */
    suspend fun buscarSala(salaId: String): Result<Sala> = runCatching {
        val doc = salaDoc(salaId).get().await()
        deserializarSala(doc) ?: error("Sala não encontrada")
    }

    /**
     * Converte refs leves em salas completas em paralelo.
     * Leituras paralelas com async/awaitAll em vez de sequencial —
     * reduz N round-trips para ~1 janela de latência.
     */
    suspend fun buscarSalasPorRefs(refs: List<SalaRef>): List<Sala> = coroutineScope {
        refs.map { ref ->
            async {
                runCatching {
                    deserializarSala(salaDoc(ref.salaId).get().await())
                }
                    .onFailure { Log.e(TAG, "Erro ao buscar sala ${ref.salaId}", it) }
                    .getOrNull()
            }
        }.map { it.await() }
            .filterNotNull()
            .filter { it.ativa }
    }

    /**
     * Fetches public rooms — only used for the "Discover" screen.
     * Uses cache to avoid redundant reads.
     */
    suspend fun buscarSalasPublicas(limite: Int = 50, usarCache: Boolean = true): Result<List<Sala>> =
        runCatching {
            if (usarCache) {
                loadFromCache<Sala>(KEY_SALAS_PUBLICAS)
                    ?.also { return@runCatching it }
            }

            val salas = firestore.collection(COL_SALAS)
                .whereEqualTo("ativa", true)
                .whereEqualTo("privacidade", "publica")
                .orderBy("ultimaAtividade", Query.Direction.DESCENDING)
                .limit(limite.toLong())
                .get().await()
                .documents
                .mapNotNull { doc ->
                    runCatching { deserializarSala(doc) }
                        .onFailure { Log.e(TAG, "Erro sala ${doc.id}: ${it.message}") }
                        .getOrNull()
                }

            saveToCache(KEY_SALAS_PUBLICAS, salas)
            salas
        }.recoverWith(KEY_SALAS_PUBLICAS)

    /**
     * Leaves a room.
     * Se for criador: marca estaNaSala = false mas mantém a SalaRef.
     * Se for membro normal: deleta tudo.
     */
    suspend fun sairDaSala(salaId: String): Result<Unit> = runCatching {
        val uid = requireUid()

        FirebaseFunctions.getInstance()
            .getHttpsCallable("sairDaSala")
            .call(mapOf("salaId" to salaId))
            .await()

        invalidateCache(KEY_MINHAS_SALAS)
        Log.d(TAG, "Saiu da sala $salaId via Cloud Function")
    }

    /**
     * Soft-deletes a room (sets ativa = false).
     * Only the creator can do this.
     *
     * NOTA: os sub-documentos salas/{id}/membros ficam no Firestore.
     * Para limpeza completa, considere uma Cloud Function triggered on
     * ativa == false que apague a sub-coleção e os SalaRefs dos membros.
     */
    suspend fun deletarSala(salaId: String): Result<Unit> = runCatching {
        val uid = requireUid()

        val result = FirebaseFunctions.getInstance()
            .getHttpsCallable("deletarSala")
            .call(mapOf("salaId" to salaId))
            .await()

        invalidateCache(KEY_MINHAS_SALAS)
        invalidateCache(KEY_SALAS_PUBLICAS)

        // Invalida cache da escola
        context.getSharedPreferences("escola_cache_secreto", Context.MODE_PRIVATE)
            .edit()
            .remove("turmas_$uid")
            .remove("turmas_timestamp_$uid")
            .remove("last_sync_$uid")
            .apply()

        Log.d(TAG, "Sala $salaId apagada via Cloud Function")
    }
    /**
     * Edits room metadata. Only the creator can do this.
     * Also updates the lightweight SalaRef for instant list refresh.
     */
    suspend fun editarSala(
        salaId: String,
        novoNome: String,
        novaClasse: String,
        novaDescricao: String
    ): Result<Unit> = runCatching {
        require(novoNome.isNotBlank()) { "O nome da sala não pode estar vazio" }
        require(novaClasse.isNotBlank()) { "A classe não pode estar vazia" }

        val uid = requireUid()
        val sala = deserializarSala(salaDoc(salaId).get().await())
            ?: error("Sala não encontrada")

        check(sala.criadorId == uid) { "Apenas o criador pode editar a sala" }

        val agora = Timestamp.now()
        val updates = mapOf(
            "nome" to novoNome.trim(),
            "classe" to novaClasse.trim(),
            "descricao" to novaDescricao.trim(),
            "ultimaAtividade" to agora
        )

        firestore.batch().apply {
            update(salaDoc(salaId), updates)
            // Mirror the changed fields in the lightweight ref
            update(salaRefDoc(uid, salaId), mapOf(
                "nome" to novoNome.trim(),
                "classe" to novaClasse.trim(),
                "ultimaAtividade" to agora
            ))
        }.commit().await()

        invalidateCache(KEY_MINHAS_SALAS)
        invalidateCache(KEY_SALAS_PUBLICAS)
        Log.d(TAG, "Sala editada: $novoNome")
    }

    // ── Members ───────────────────────────────────────────────────────────────

    /** Returns all members of a room from the sub-collection. */
    suspend fun buscarMembros(salaId: String): Result<List<MembroSala>> = runCatching {
        salaDoc(salaId).collection(COL_MEMBROS)
            .get().await()
            .documents
            .mapNotNull { it.toObject(MembroSala::class.java) }
    }

    /** Promotes a member to admin. Only the creator can do this. */
    suspend fun promoverAdmin(salaId: String, targetUid: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val sala = deserializarSala(salaDoc(salaId).get().await())
            ?: error("Sala não encontrada")
        check(sala.criadorId == uid) { "Apenas o criador pode promover admins" }

        firestore.batch().apply {
            update(membroDoc(salaId, targetUid), "tipo", "admin")
            update(salaRefDoc(targetUid, salaId), "tipo", "admin")
        }.commit().await()
    }

    /** Removes a member. Creator or admin only. */
    suspend fun removerMembro(salaId: String, targetUid: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val meuMembro = membroDoc(salaId, uid).get().await()
            .toObject(MembroSala::class.java) ?: error("Você não é membro desta sala")

        check(meuMembro.tipo in listOf("criador", "admin")) {
            "Sem permissão para remover membros"
        }

        // Não pode remover o criador
        val sala = deserializarSala(salaDoc(salaId).get().await())
        check(sala?.criadorId != targetUid) { "Não é possível remover o criador da sala" }

        firestore.batch().apply {
            delete(membroDoc(salaId, targetUid))
            delete(salaRefDoc(targetUid, salaId))
            update(salaDoc(salaId), "totalMembros", FieldValue.increment(-1))
        }.commit().await()

        Log.d(TAG, "Membro $targetUid removido da sala $salaId")
    }

    // ── Real-time Flow ────────────────────────────────────────────────────────

    /**
     * Real-time stream of the current user's room references.
     * Emits on every Firestore change without polling.
     *
     * Cache emitido primeiro para UI imediata; listener registado
     * a seguir para substituir com dados frescos quando chegarem.
     */
    fun fluxoMinhasSalas(): Flow<List<SalaRef>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            close(Exception("Usuário não autenticado"))
            return@callbackFlow
        }

        // Emite cache imediatamente para UI instantânea
        loadFromCache<SalaRef>(KEY_MINHAS_SALAS)
            ?.let { trySend(it) }

        // Listener Firestore substitui com dados frescos
        val listener = minhasSalasCol(uid)
            .orderBy("ultimaAtividade", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val refs = snapshot?.documents
                    ?.mapNotNull { it.toObject(SalaRef::class.java) }
                    ?: emptyList()

                saveToCache(KEY_MINHAS_SALAS, refs)
                trySend(refs)
            }

        awaitClose {
            listener.remove()
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ─────────────────────────────────────────────────────────────────────────

    /** Fetches display name and photo from the users collection. */
    private data class UserInfo(val nome: String, val foto: String)

    private suspend fun fetchUserInfo(uid: String): UserInfo {
        val doc = firestore.collection(COL_USERS).document(uid).get().await()
        val nome = doc.getString("nome")
            ?: doc.getString("name")
            ?: auth.currentUser?.displayName
            ?: "Professor"
        val foto = doc.getString("photoUrl") ?: ""
        return UserInfo(nome, foto)
    }

    /**
     * Generates a unique 10-char code in XXXX-XXXX-XX format.
     * Máximo 2 tentativas — colisão com espaço de ~10^15 combinações
     * é estatisticamente desprezível.
     */
    private suspend fun gerarCodigoUnico(): String {
        val random = SecureRandom()

        fun novoRaw() = buildString {
            repeat(10) { append(CODIGO_CHARS[random.nextInt(CODIGO_CHARS.length)]) }
        }

        fun formatarCodigo(raw: String) =
            "${raw.substring(0, 4)}-${raw.substring(4, 8)}-${raw.substring(8)}"

        repeat(2) {
            val codigo = formatarCodigo(novoRaw())
            if (!verificarCodigoExiste(codigo)) return codigo
        }

        // Fallback com timestamp (praticamente impossível chegar aqui)
        return formatarCodigo(novoRaw()).dropLast(2) + System.currentTimeMillis().toString().takeLast(2)
    }

    private suspend fun verificarCodigoExiste(codigo: String): Boolean =
        runCatching {
            !firestore.collection(COL_SALAS)
                .whereEqualTo("codigo", codigo)
                .limit(1).get().await().isEmpty
        }.getOrDefault(false)

    private fun deserializarSala(doc: DocumentSnapshot): Sala? =
        runCatching { doc.toObject(Sala::class.java)?.copy(id = doc.id) }
            .onFailure { Log.e(TAG, "Erro ao deserializar sala ${doc.id}: ${it.message}") }
            .getOrNull()

    // ── Cache ─────────────────────────────────────────────────────────────────

    private inline fun <reified T> saveToCache(key: String, list: List<T>) {
        runCatching {
            prefs.edit()
                .putString(key, gson.toJson(list))
                .putLong(KEY_LAST_UPDATE + key, System.currentTimeMillis())
                .apply()
        }
    }

    private inline fun <reified T> loadFromCache(key: String): List<T>? {
        val lastUpdate = prefs.getLong(KEY_LAST_UPDATE + key, 0L)
        if (System.currentTimeMillis() - lastUpdate >= CACHE_TTL_MS) return null
        return runCatching {
            val json = prefs.getString(key, null) ?: return null
            gson.fromJson<List<T>>(json, object : TypeToken<List<T>>() {}.type)
        }.getOrNull()
    }

    private fun invalidateCache(key: String) {
        prefs.edit().remove(key).remove(KEY_LAST_UPDATE + key).apply()
    }

    fun limparTodoCache() {
        prefs.edit().clear().apply()
        Log.d(TAG, "Todo cache limpo")
    }

    /** On network failure, try returning stale cache rather than throwing. */
    private inline fun <reified T> Result<List<T>>.recoverWith(cacheKey: String): Result<List<T>> =
        recoverCatching { error ->
            Log.w(TAG, "Erro de rede, usando cache: ${error.message}")
            loadFromCache(cacheKey) ?: throw error
        }
}


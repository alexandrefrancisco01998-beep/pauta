package com.ap.pautaa.sala

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class SalaManager(private val context: Context) {

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val prefs: SharedPreferences = context.getSharedPreferences("salas_cache", Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        private const val TAG = "SalaManager"
        private const val COLLECTION_SALAS = "salas"
        private const val COLLECTION_MENSAGENS = "mensagens"
        private const val CODIGO_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        private const val KEY_MINHAS_SALAS = "minhas_salas"
        private const val KEY_SALAS_PUBLICAS = "salas_publicas"
        private const val KEY_LAST_UPDATE = "last_update_"

        private const val CACHE_TIMEOUT = 5 * 60 * 1000L
    }

    private fun isCacheValido(key: String): Boolean {
        val lastUpdate = prefs.getLong(KEY_LAST_UPDATE + key, 0L)
        val agora = System.currentTimeMillis()
        return (agora - lastUpdate) < CACHE_TIMEOUT
    }

    private fun salvarSalasNoCache(key: String, salas: List<Sala>) {
        try {
            val json = gson.toJson(salas)
            prefs.edit().apply {
                putString(key, json)
                putLong(KEY_LAST_UPDATE + key, System.currentTimeMillis())
                apply()
            }
            Log.d(TAG, "Salas salvas no cache: $key, quantidade: ${salas.size}")
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao salvar cache: ${e.message}")
        }
    }

    private fun carregarSalasDoCache(key: String): List<Sala>? {
        return try {
            if (!isCacheValido(key)) {
                Log.d(TAG, "Cache expirado para: $key")
                return null
            }

            val json = prefs.getString(key, null) ?: return null
            val type = object : TypeToken<List<Sala>>() {}.type
            val salas: List<Sala> = gson.fromJson(json, type)
            Log.d(TAG, "Salas carregadas do cache: $key, quantidade: ${salas.size}")
            salas
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao carregar cache: ${e.message}")
            null
        }
    }

    fun limparCache(key: String? = null) {
        if (key != null) {
            prefs.edit().remove(key).remove(KEY_LAST_UPDATE + key).apply()
            Log.d(TAG, "Cache limpo: $key")
        } else {
            prefs.edit().clear().apply()
            Log.d(TAG, "Todo cache limpo")
        }
    }

    private suspend fun gerarCodigoUnico(): String {
        val random = SecureRandom()
        var codigo: String
        var tentativas = 0
        val maxTentativas = 10

        do {
            codigo = buildString {
                repeat(10) {
                    append(CODIGO_CHARS[random.nextInt(CODIGO_CHARS.length)])
                }
            }

            val codigoFormatado = "${codigo.substring(0, 4)}-${codigo.substring(4, 8)}-${codigo.substring(8)}"
            val existe = verificarCodigoExiste(codigoFormatado)

            if (!existe) {
                return codigoFormatado
            }

            tentativas++
        } while (tentativas < maxTentativas)

        val timestamp = System.currentTimeMillis().toString().takeLast(4)
        return "${codigo.substring(0, 4)}-${codigo.substring(4, 8)}-$timestamp"
    }

    private suspend fun verificarCodigoExiste(codigo: String): Boolean {
        return try {
            val query = firestore.collection(COLLECTION_SALAS)
                .whereEqualTo("codigo", codigo)
                .limit(1)
                .get()
                .await()

            !query.isEmpty
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao verificar código: ${e.message}")
            false
        }
    }

    suspend fun buscarSalasPorCriador(criadorId: String): Result<List<Sala>> {
        return try {
            val salas = firestore.collection(COLLECTION_SALAS)
                .whereEqualTo("criadorId", criadorId)
                .whereEqualTo("ativa", true)
                .get()
                .await()
                .documents
                .mapNotNull { deserializarSala(it) }
                .sortedByDescending { it.ultimaAtividade }

            Log.d(TAG, "Salas encontradas para criador $criadorId: ${salas.size}")
            Result.success(salas)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao buscar salas por criador: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun criarSala(
        nome: String,
        classe: String,
        descricao: String,
        categoria: String = "Geral",
        cor: String = "bottom_nav_glow",
        escolaId: String = ""
    ): Result<Sala> {
        return try {
            if (nome.isBlank()) {
                return Result.failure(Exception("O nome da sala não pode estar vazio"))
            }
            if (classe.isBlank()) {
                return Result.failure(Exception("A classe não pode estar vazia"))
            }

            val currentUser = auth.currentUser
                ?: return Result.failure(Exception("Usuário não autenticado"))

            val userDoc = firestore.collection("users")
                .document(currentUser.uid)
                .get()
                .await()

            val userName = userDoc.getString("nome")
                ?: userDoc.getString("name")
                ?: currentUser.displayName
                ?: "Professor"

            val userPhoto = userDoc.getString("photoUrl") ?: ""
            val codigo = gerarCodigoUnico()

            val criadorMembro = MembroSala(
                userId = currentUser.uid,
                nome = userName,
                foto = userPhoto,
                tipo = "criador",
                dataEntrada = Timestamp.now()
            )

            val salaRef = firestore.collection(COLLECTION_SALAS).document()
            val sala = Sala(
                id = salaRef.id,
                codigo = codigo,
                nome = nome.trim(),
                classe = classe.trim(),
                descricao = descricao.trim(),
                criadorId = currentUser.uid,
                criadorNome = userName,
                criadorFoto = userPhoto,
                escolaId = escolaId,
                membros = mapOf(currentUser.uid to criadorMembro),
                totalMembros = 1,
                categoria = categoria,
                privacidade = "publica",
                dataCriacao = Timestamp.now(),
                ultimaAtividade = Timestamp.now(),
                cor = cor,
                ativa = true
            )

            salaRef.set(sala).await()

            limparCache(KEY_MINHAS_SALAS)

            Log.d(TAG, "Sala criada: ${sala.nome} | Classe: $classe | Código: $codigo")
            Result.success(sala)

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao criar sala: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun entrarNaSala(codigo: String): Result<Sala> {
        return try {
            val currentUser = auth.currentUser
                ?: return Result.failure(Exception("Usuário não autenticado"))

            val codigoFormatado = codigo.uppercase().trim()

            if (codigoFormatado.isBlank()) {
                return Result.failure(Exception("Código inválido"))
            }

            val query = firestore.collection(COLLECTION_SALAS)
                .whereEqualTo("codigo", codigoFormatado)
                .whereEqualTo("ativa", true)
                .limit(1)
                .get()
                .await()

            if (query.isEmpty) {
                return Result.failure(Exception("Sala não encontrada com este código"))
            }

            val salaDoc = query.documents[0]
            val sala = deserializarSala(salaDoc)
                ?: return Result.failure(Exception("Erro ao processar dados da sala"))

            if (sala.membros.containsKey(currentUser.uid)) {
                Log.d(TAG, "Usuário já é membro da sala: ${sala.nome}")
                return Result.success(sala)
            }

            val userDoc = firestore.collection("users")
                .document(currentUser.uid)
                .get()
                .await()

            val userName = userDoc.getString("nome")
                ?: userDoc.getString("name")
                ?: currentUser.displayName
                ?: "Professor"

            val userPhoto = userDoc.getString("photoUrl") ?: ""

            val novoMembro = MembroSala(
                userId = currentUser.uid,
                nome = userName,
                foto = userPhoto,
                tipo = "membro",
                dataEntrada = Timestamp.now()
            )

            salaDoc.reference.update(
                mapOf(
                    "membros.${currentUser.uid}" to novoMembro,
                    "totalMembros" to FieldValue.increment(1),
                    "ultimaAtividade" to Timestamp.now()
                )
            ).await()

            val salaAtualizada = sala.copy(
                membros = sala.membros + (currentUser.uid to novoMembro),
                totalMembros = sala.totalMembros + 1
            )

            limparCache(KEY_MINHAS_SALAS)

            Log.d(TAG, "Usuário entrou na sala: ${sala.nome}")
            Result.success(salaAtualizada)

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao entrar na sala: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun buscarMinhasSalas(usarCache: Boolean = true): Result<List<Sala>> {
        return try {
            val currentUser = auth.currentUser
                ?: return Result.failure(Exception("Usuário não autenticado"))

            Log.d(TAG, "Buscando salas para usuário: ${currentUser.uid}")

            if (usarCache) {
                val cached = carregarSalasDoCache(KEY_MINHAS_SALAS)
                if (cached != null && cached.isNotEmpty()) {
                    Log.d(TAG, "Retornando ${cached.size} salas do cache")
                    return Result.success(cached)
                }
            }

            val query = firestore.collection(COLLECTION_SALAS)
                .whereEqualTo("ativa", true)
                .get()
                .await()

            Log.d(TAG, "Firestore retornou ${query.documents.size} salas ativas")

            val salas = query.documents
                .mapNotNull { doc ->
                    try {
                        deserializarSala(doc)
                    } catch (e: Exception) {
                        Log.e(TAG, "Erro ao deserializar sala ${doc.id}: ${e.message}")
                        null
                    }
                }
                .filter { sala ->
                    val isCriador = sala.criadorId == currentUser.uid
                    val isMembro = sala.membros.containsKey(currentUser.uid)
                    val pertence = isCriador || isMembro

                    Log.d(TAG, "Sala '${sala.nome}': criador=$isCriador, membro=$isMembro, pertence=$pertence")
                    pertence
                }
                .sortedByDescending { it.ultimaAtividade }

            salvarSalasNoCache(KEY_MINHAS_SALAS, salas)

            Log.d(TAG, "${salas.size} salas do usuário encontradas")
            Result.success(salas)

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao buscar minhas salas: ${e.message}", e)

            val cached = carregarSalasDoCache(KEY_MINHAS_SALAS)
            if (cached != null) {
                Log.d(TAG, "Retornando cache após erro")
                return Result.success(cached)
            }

            Result.failure(e)
        }
    }

    suspend fun buscarSalasPublicas(limite: Int = 50, usarCache: Boolean = true): Result<List<Sala>> {
        return try {
            if (usarCache) {
                val cached = carregarSalasDoCache(KEY_SALAS_PUBLICAS)
                if (cached != null && cached.isNotEmpty()) {
                    Log.d(TAG, "Retornando ${cached.size} salas públicas do cache")
                    return Result.success(cached)
                }
            }

            val query = firestore.collection(COLLECTION_SALAS)
                .whereEqualTo("ativa", true)
                .whereEqualTo("privacidade", "publica")
                .orderBy("ultimaAtividade", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(limite.toLong())
                .get()
                .await()

            val salas = query.documents
                .mapNotNull { doc ->
                    try {
                        deserializarSala(doc)
                    } catch (e: Exception) {
                        Log.e(TAG, "Erro ao deserializar sala ${doc.id}: ${e.message}")
                        null
                    }
                }

            salvarSalasNoCache(KEY_SALAS_PUBLICAS, salas)

            Log.d(TAG, "${salas.size} salas públicas encontradas")
            Result.success(salas)

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao buscar salas públicas: ${e.message}", e)

            val cached = carregarSalasDoCache(KEY_SALAS_PUBLICAS)
            if (cached != null) {
                Log.d(TAG, "Retornando cache após erro")
                return Result.success(cached)
            }

            Result.failure(e)
        }
    }

    private fun deserializarSala(doc: com.google.firebase.firestore.DocumentSnapshot): Sala? {
        return try {
            val data = doc.data ?: return null

            val membrosRaw = data["membros"]
            val membrosMap = when (membrosRaw) {
                is Map<*, *> -> {
                    membrosRaw.entries.associate { entry ->
                        val userId = entry.key.toString()
                        val membroData = entry.value as? Map<*, *> ?: emptyMap<String, Any>()
                        userId to MembroSala(
                            userId = membroData["userId"] as? String ?: userId,
                            nome = membroData["nome"] as? String ?: "",
                            foto = membroData["foto"] as? String ?: "",
                            tipo = membroData["tipo"] as? String ?: "membro",
                            dataEntrada = membroData["dataEntrada"] as? Timestamp ?: Timestamp.now()
                        )
                    }
                }
                is List<*> -> {
                    membrosRaw.mapNotNull { item ->
                        val membroData = item as? Map<*, *> ?: return@mapNotNull null
                        val userId = membroData["userId"] as? String ?: return@mapNotNull null
                        userId to MembroSala(
                            userId = userId,
                            nome = membroData["nome"] as? String ?: "",
                            foto = membroData["foto"] as? String ?: "",
                            tipo = membroData["tipo"] as? String ?: "membro",
                            dataEntrada = membroData["dataEntrada"] as? Timestamp ?: Timestamp.now()
                        )
                    }.toMap()
                }
                else -> emptyMap()
            }

            Sala(
                id = doc.id,
                codigo = data["codigo"] as? String ?: "",
                nome = data["nome"] as? String ?: "",
                classe = data["classe"] as? String ?: "",
                descricao = data["descricao"] as? String ?: "",
                criadorId = data["criadorId"] as? String ?: "",
                criadorNome = data["criadorNome"] as? String ?: "",
                criadorFoto = data["criadorFoto"] as? String ?: "",
                escolaId = data["escolaId"] as? String ?: "",
                membros = membrosMap,
                totalMembros = (data["totalMembros"] as? Long)?.toInt() ?: membrosMap.size,
                categoria = data["categoria"] as? String ?: "Geral",
                privacidade = data["privacidade"] as? String ?: "publica",
                dataCriacao = data["dataCriacao"] as? Timestamp ?: Timestamp.now(),
                ultimaAtividade = data["ultimaAtividade"] as? Timestamp ?: Timestamp.now(),
                cor = data["cor"] as? String ?: "bottom_nav_glow",
                ativa = data["ativa"] as? Boolean ?: true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Erro crítico ao deserializar sala ${doc.id}: ${e.message}", e)
            null
        }
    }

    suspend fun sairDaSala(salaId: String): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
                ?: return Result.failure(Exception("Usuário não autenticado"))

            val salaRef = firestore.collection(COLLECTION_SALAS).document(salaId)
            val salaDoc = salaRef.get().await()
            val sala = deserializarSala(salaDoc)
                ?: return Result.failure(Exception("Sala não encontrada"))

            if (sala.criadorId == currentUser.uid) {
                return Result.failure(Exception("Criador não pode sair da sala. Delete a sala se desejar."))
            }

            if (!sala.membros.containsKey(currentUser.uid)) {
                return Result.failure(Exception("Você não é membro desta sala"))
            }

            salaRef.update(
                mapOf(
                    "membros.${currentUser.uid}" to FieldValue.delete(),
                    "totalMembros" to FieldValue.increment(-1),
                    "ultimaAtividade" to Timestamp.now()
                )
            ).await()

            limparCache(KEY_MINHAS_SALAS)

            Log.d(TAG, "Usuário saiu da sala: ${sala.nome}")
            Result.success(Unit)

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao sair da sala: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun deletarSala(salaId: String): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
                ?: return Result.failure(Exception("Usuário não autenticado"))

            val salaRef = firestore.collection(COLLECTION_SALAS).document(salaId)
            val salaDoc = salaRef.get().await()
            val sala = deserializarSala(salaDoc)
                ?: return Result.failure(Exception("Sala não encontrada"))

            if (sala.criadorId != currentUser.uid) {
                return Result.failure(Exception("Apenas o criador pode deletar a sala"))
            }

            salaRef.update("ativa", false).await()

            limparCache(KEY_MINHAS_SALAS)
            limparCache(KEY_SALAS_PUBLICAS)

            Log.d(TAG, "Sala deletada: ${sala.nome}")
            Result.success(Unit)

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao deletar sala: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun editarSala(
        salaId: String,
        novoNome: String,
        novaClasse: String,
        novaDescricao: String
    ): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
                ?: return Result.failure(Exception("Usuário não autenticado"))

            if (novoNome.isBlank()) {
                return Result.failure(Exception("O nome da sala não pode estar vazio"))
            }

            if (novaClasse.isBlank()) {
                return Result.failure(Exception("A classe não pode estar vazia"))
            }

            val salaRef = firestore.collection(COLLECTION_SALAS).document(salaId)
            val salaDoc = salaRef.get().await()
            val sala = deserializarSala(salaDoc)
                ?: return Result.failure(Exception("Sala não encontrada"))

            if (sala.criadorId != currentUser.uid) {
                return Result.failure(Exception("Apenas o criador pode editar a sala"))
            }

            salaRef.update(
                mapOf(
                    "nome" to novoNome.trim(),
                    "classe" to novaClasse.trim(),
                    "descricao" to novaDescricao.trim(),
                    "ultimaAtividade" to Timestamp.now()
                )
            ).await()

            limparCache(KEY_MINHAS_SALAS)
            limparCache(KEY_SALAS_PUBLICAS)

            Log.d(TAG, "Sala editada: $novoNome - $novaClasse")
            Result.success(Unit)

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao editar sala: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun fluxoMinhasSalas(): Flow<List<Sala>> = flow {
        val cache = carregarSalasDoCache(KEY_MINHAS_SALAS)
        if (!cache.isNullOrEmpty()) {
            emit(cache)
        }

        val resultado = buscarMinhasSalas(usarCache = false)
        if (resultado.isSuccess) {
            val atualizadas = resultado.getOrThrow()
            emit(atualizadas)
        } else if (cache == null) {
            throw resultado.exceptionOrNull() ?: Exception("Erro desconhecido ao buscar salas")
        }
    }
}
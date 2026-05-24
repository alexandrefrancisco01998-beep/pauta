package com.ap.pautaa.seguir

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import kotlin.collections.set

class SeguidoresRepository(private val context: Context) {

    private val database = FirebaseDatabase.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    companion object {
        private const val PREFS_NAME = "seguidores_cache"
        private const val KEY_SEGUIDORES = "seguidores_"
        private const val KEY_SEGUINDO = "seguindo_"
        private const val KEY_TIMESTAMP = "timestamp_"
        private const val CACHE_DURATION = 24 * 60 * 60 * 1000L // 24 horas
    }

    // ========== SEGUIDORES ==========

    fun getSeguidores(userId: String): Flow<Result<List<Seguidor>>> = callbackFlow {
        val cached = loadFromCache(KEY_SEGUIDORES + userId)
        if (cached.isNotEmpty()) {
            trySend(Result.success(cached))
        }

        val followersRef = database.getReference("users/$userId/followers")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists() || snapshot.childrenCount == 0L) {
                    saveToCache(KEY_SEGUIDORES + userId, emptyList())
                    trySend(Result.success(emptyList()))
                    return
                }

                val list = mutableListOf<Seguidor>()
                var processedCount = 0
                val totalCount = snapshot.childrenCount.toInt()

                for (childSnapshot in snapshot.children) {
                    val seguidorId = childSnapshot.key ?: continue

                    firestore.collection("users").document(seguidorId)
                        .get()
                        .addOnSuccessListener { document ->
                            if (document.exists()) {
                                val seguidor = Seguidor(
                                    id = seguidorId,
                                    name = document.getString("name") ?: "Usuário",
                                    email = document.getString("email") ?: "Usuário",

                                    specialty = document.getString("specialty") ?: "",
                                    photoUrl = document.getString("photoUrl") ?: "",
                                    followersCount = document.getLong("followersCount")?.toInt() ?: 0
                                )
                                list.add(seguidor)
                            }

                            processedCount++
                            if (processedCount == totalCount) {
                                saveToCache(KEY_SEGUIDORES + userId, list)
                                trySend(Result.success(list))
                            }
                        }
                        .addOnFailureListener { e ->
                            Log.e("Repository", "Erro Firestore: ${e.message}")
                            processedCount++
                            if (processedCount == totalCount) {
                                val cachedData = loadFromCache(KEY_SEGUIDORES + userId)
                                if (cachedData.isNotEmpty()) {
                                    trySend(Result.success(cachedData))
                                } else {
                                    trySend(Result.failure(e))
                                }
                            }
                        }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                val cachedData = loadFromCache(KEY_SEGUIDORES + userId)
                if (cachedData.isNotEmpty()) {
                    trySend(Result.success(cachedData))
                } else {
                    trySend(Result.failure(Exception(error.message)))
                }
            }
        }

        followersRef.addValueEventListener(listener)
        awaitClose { followersRef.removeEventListener(listener) }
    }

    // ========== SEGUINDO ==========

    fun getSeguindo(userId: String): Flow<Result<List<Seguidor>>> = callbackFlow {
        val cached = loadFromCache(KEY_SEGUINDO + userId)
        if (cached.isNotEmpty()) {
            trySend(Result.success(cached))
        }

        val followingRef = database.getReference("users/$userId/following")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists() || snapshot.childrenCount == 0L) {
                    saveToCache(KEY_SEGUINDO + userId, emptyList())
                    trySend(Result.success(emptyList()))
                    return
                }

                val list = mutableListOf<Seguidor>()
                var processedCount = 0
                val totalCount = snapshot.childrenCount.toInt()

                for (childSnapshot in snapshot.children) {
                    val seguindoId = childSnapshot.key ?: continue

                    firestore.collection("users").document(seguindoId)
                        .get()
                        .addOnSuccessListener { document ->
                            if (document.exists()) {
                                val seguidor = Seguidor(
                                    id = seguindoId,
                                    name = document.getString("name") ?: "Usuário",
                                    email = document.getString("email") ?: "Usuário",

                                    specialty = document.getString("specialty") ?: "",
                                    photoUrl = document.getString("photoUrl") ?: "",
                                    followersCount = document.getLong("followersCount")?.toInt() ?: 0
                                )
                                list.add(seguidor)
                            }

                            processedCount++
                            if (processedCount == totalCount) {
                                saveToCache(KEY_SEGUINDO + userId, list)
                                trySend(Result.success(list))
                            }
                        }
                        .addOnFailureListener { e ->
                            processedCount++
                            if (processedCount == totalCount) {
                                val cachedData = loadFromCache(KEY_SEGUINDO + userId)
                                if (cachedData.isNotEmpty()) {
                                    trySend(Result.success(cachedData))
                                } else {
                                    trySend(Result.failure(e))
                                }
                            }
                        }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                val cachedData = loadFromCache(KEY_SEGUINDO + userId)
                if (cachedData.isNotEmpty()) {
                    trySend(Result.success(cachedData))
                } else {
                    trySend(Result.failure(Exception(error.message)))
                }
            }
        }

        followingRef.addValueEventListener(listener)
        awaitClose { followingRef.removeEventListener(listener) }
    }

    // ========== AÇÕES DE SEGUIR/DEIXAR DE SEGUIR ==========

    suspend fun followUser(currentUserId: String, targetUserId: String): Result<Unit> {
        return try {
            val updates = hashMapOf<String, Any>(
                "users/$currentUserId/following/$targetUserId" to true,
                "users/$targetUserId/followers/$currentUserId" to true
            )

            // A gravação no Realtime Database dispara automaticamente
            // a Cloud Function "notificarNovoSeguidor"
            database.reference.updateChildren(updates).await()

            updateFollowCount(targetUserId, 1)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unfollowUser(currentUserId: String, targetUserId: String): Result<Unit> {
        return try {
            database.reference.child("users/$currentUserId/following/$targetUserId").removeValue().await()
            database.reference.child("users/$targetUserId/followers/$currentUserId").removeValue().await()

            updateFollowCount(targetUserId, -1)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun updateFollowCount(userId: String, delta: Int) {
        try {
            val document = firestore.collection("users").document(userId).get().await()
            val currentCount = document.getLong("followersCount")?.toInt() ?: 0
            val newCount = maxOf(0, currentCount + delta)

            firestore.collection("users").document(userId)
                .update("followersCount", newCount).await()
        } catch (e: Exception) {
            Log.e("Repository", "Erro ao atualizar contador: ${e.message}")
        }
    }

    suspend fun checkFollowingStatus(userIds: List<String>): Map<String, Boolean> {
        val currentUserId = auth.currentUser?.uid ?: return emptyMap()

        return try {
            val snapshot = database.getReference("users/$currentUserId/following").get().await()
            userIds.associateWith { snapshot.hasChild(it) }
        } catch (e: Exception) {
            Log.e("Repository", "Erro ao verificar following: ${e.message}")
            emptyMap()
        }
    }

    // ========== FCM TOKEN ==========

    /**
     * Obtém e salva o FCM token do usuário no Firestore.
     * Deve ser chamado no login e na inicialização do app.
     */

    suspend fun salvarFcmToken(userId: String) {
        val token = FirebaseMessaging.getInstance().token.await()
        firestore.collection("users").document(userId)
            .set(mapOf("fcmToken" to token), com.google.firebase.firestore.SetOptions.merge())
            .await()
        Log.d("Repository", "FCM token salvo com sucesso")
    }

    // ========== CACHE ==========

    private fun saveToCache(key: String, lista: List<Seguidor>) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val jsonArray = JSONArray()

            for (seguidor in lista) {
                val jsonObject = JSONObject().apply {
                    put("id", seguidor.id)
                    put("name", seguidor.name)
                    put("specialty", seguidor.specialty)
                    put("photoUrl", seguidor.photoUrl)
                    put("followersCount", seguidor.followersCount)
                    put("isFollowing", seguidor.isFollowing)
                }
                jsonArray.put(jsonObject)
            }

            prefs.edit().apply {
                putString(key, jsonArray.toString())
                putLong(KEY_TIMESTAMP + key, System.currentTimeMillis())
                apply()
            }
        } catch (e: Exception) {
            Log.e("Repository", "Erro ao salvar cache: ${e.message}")
        }
    }

    private fun loadFromCache(key: String): List<Seguidor> {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val jsonString = prefs.getString(key, null) ?: return emptyList()
            val timestamp = prefs.getLong(KEY_TIMESTAMP + key, 0)

            if (System.currentTimeMillis() - timestamp > CACHE_DURATION) {
                return emptyList()
            }

            val jsonArray = JSONArray(jsonString)
            (0 until jsonArray.length()).map { i ->
                val json = jsonArray.getJSONObject(i)
                Seguidor(
                    id = json.getString("id"),
                    name = json.getString("name"),
                    email = json.getString("email") ?: "Usuário",

                    specialty = json.optString("specialty", ""),
                    photoUrl = json.optString("photoUrl", ""),
                    followersCount = json.optInt("followersCount", 0),
                    isFollowing = json.optBoolean("isFollowing", false)
                )
            }
        } catch (e: Exception) {
            Log.e("Repository", "Erro ao carregar cache: ${e.message}")
            emptyList()
        }
    }

    fun clearCache() {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }
}








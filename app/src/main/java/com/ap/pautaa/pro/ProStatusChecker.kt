package com.ap.pautaa.pro

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import java.util.concurrent.ConcurrentHashMap
object ProStatusChecker {






    private val functions = FirebaseFunctions.getInstance("us-central1")
    private val proUids = ConcurrentHashMap<String, Boolean>()
    private val memoryCache = ConcurrentHashMap<String, Pair<Boolean, Long>>()
    private const val CACHE_DURATION = 15 * 60 * 1000L
    var isLoaded = false
        private set
    private var listener: ValueEventListener? = null

    // ── Inicializar no Application ────────────────────────────────
    fun init() {
        FirebaseDatabase.getInstance()
            .getReference("pagantes_professores")
            .also { ref ->
                listener = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        proUids.clear()
                        memoryCache.clear()
                        for (child in snapshot.children) {
                            val uid = child.key ?: continue
                            val isPro = child.child("pro").getValue(Boolean::class.java) == true
                            val expiraEm = child.child("expira_em").getValue(String::class.java)
                            if (isPro && isValid(expiraEm)) {
                                proUids[uid] = true
                            }
                        }
                        isLoaded = true
                        android.util.Log.d("PRO_SYNC", "PROs ativos: ${proUids.size}")
                    }

                    override fun onCancelled(error: DatabaseError) {
                        android.util.Log.e("PRO_SYNC", "Erro: ${error.message}")
                    }
                }
                ref.addValueEventListener(listener!!)
            }
    }

    // ── Síncrono — instantâneo após init() ───────────────────────
    fun isPro(uid: String): Boolean {
        if (uid.isBlank()) return false
        return proUids.containsKey(uid)
    }

    // ── Assíncrono — fallback enquanto ainda carrega ──────────────
    fun isPro(uid: String, callback: (Boolean) -> Unit) {
        if (uid.isBlank()) { callback(false); return }

        if (isLoaded) {
            callback(proUids.containsKey(uid))
            return
        }

        // Cache em memória
        val cached = memoryCache[uid]
        if (cached != null && System.currentTimeMillis() - cached.second < CACHE_DURATION) {
            callback(cached.first)
            return
        }

        // RTDB direto
        FirebaseDatabase.getInstance()
            .getReference("pagantes_professores/$uid")
            .get()
            .addOnSuccessListener { snapshot ->
                val isPro = snapshot.child("pro").getValue(Boolean::class.java) == true
                val expiraEm = snapshot.child("expira_em").getValue(String::class.java)
                val valido = isPro && isValid(expiraEm)
                memoryCache[uid] = Pair(valido, System.currentTimeMillis())
                if (valido) proUids[uid] = true
                callback(valido)
            }
            .addOnFailureListener {
                checkViaCloudFunction(uid, callback)
            }
    }

    private fun checkViaCloudFunction(uid: String, callback: (Boolean) -> Unit) {
        functions.getHttpsCallable("verificarAcessoPro")
            .call(hashMapOf("uid" to uid))
            .addOnSuccessListener { result ->
                val response = result.getData() as? Map<*, *>
                val isPro = response?.get("isPro") as? Boolean ?: false
                memoryCache[uid] = Pair(isPro, System.currentTimeMillis())
                if (isPro) proUids[uid] = true
                callback(isPro)
            }
            .addOnFailureListener { callback(false) }
    }

    private fun isValid(expiraEmStr: String?): Boolean {
        if (expiraEmStr == null) return false
        return try {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
            sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
            sdf.parse(expiraEmStr)?.after(java.util.Date()) == true
        } catch (e: Exception) {
            try {
                val sdf2 = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
                sdf2.timeZone = java.util.TimeZone.getTimeZone("UTC")
                sdf2.parse(expiraEmStr)?.after(java.util.Date()) == true
            } catch (e2: Exception) { false }
        }
    }

    fun invalidateCache(uid: String) {
        proUids.remove(uid)
        memoryCache.remove(uid)
    }

    fun clearCache() {
        proUids.clear()
        memoryCache.clear()
    }

    fun destroy() {
        listener?.let {
            FirebaseDatabase.getInstance()
                .getReference("pagantes_professores")
                .removeEventListener(it)
        }
        clearCache()
        isLoaded = false
    }
}
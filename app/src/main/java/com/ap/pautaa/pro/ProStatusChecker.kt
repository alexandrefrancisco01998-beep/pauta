package com.ap.pautaa.pro

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.functions.FirebaseFunctions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

object ProStatusChecker {

    private const val PREFS_NAME = "pro_status_cache_prefs"
    private val functions = FirebaseFunctions.getInstance("us-central1")
    private val proUids = ConcurrentHashMap<String, Boolean>()
    private val planUids = ConcurrentHashMap<String, String>()
    private val memoryCache = ConcurrentHashMap<String, Pair<Boolean, Long>>()
    private const val CACHE_DURATION = 15 * 60 * 1000L // 15 minutos
    private const val MAX_OFFLINE_TTL = 24 * 60 * 60 * 1000L // 24 horas de TTL estrito offline

    var isLoaded = false
        private set

    private var currentUserListener: ValueEventListener? = null
    private var listenedUid: String? = null

    /**
     * Inicializa a escuta para o utilizador atual logado com suporte a cache offline e TTL estrito.
     */
    fun init(context: Context? = null) {
        val currentUid = FirebaseAuth.getInstance().currentUser?.uid
        if (currentUid.isNullOrBlank()) {
            isLoaded = true
            return
        }

        context?.let { ctx ->
            carregarCacheLocal(ctx, currentUid)
        }

        if (listenedUid == currentUid && currentUserListener != null) return

        destroy()

        listenedUid = currentUid
        val ref = FirebaseDatabase.getInstance().getReference("pagantes_professores/$currentUid")
        currentUserListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val isPro = snapshot.child("pro").getValue(Boolean::class.java) == true
                val expiraEm = snapshot.child("expira_em").getValue(String::class.java)
                val rawPlanId = snapshot.child("plano_id").getValue(String::class.java)
                    ?: snapshot.child("planId").getValue(String::class.java)
                    ?: "gratis"
                val planId = UserPlan.fromId(rawPlanId).id
                val valido = isPro && isValid(expiraEm)

                if (valido) {
                    proUids[currentUid] = true
                    planUids[currentUid] = planId
                } else {
                    proUids.remove(currentUid)
                    planUids.remove(currentUid)
                }
                memoryCache[currentUid] = Pair(valido, System.currentTimeMillis())

                context?.let { ctx ->
                    salvarCacheLocal(ctx, currentUid, valido, expiraEm, planId)
                }
                isLoaded = true
            }

            override fun onCancelled(error: DatabaseError) {
                isLoaded = true
            }
        }
        ref.addValueEventListener(currentUserListener!!)
    }

    private fun salvarCacheLocal(context: Context, uid: String, isPro: Boolean, expiraEm: String?, planId: String) {
        try {
            val normalizedPlan = UserPlan.fromId(planId).id
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("pro_$uid", isPro)
                .putString("expira_$uid", expiraEm)
                .putString("plan_$uid", normalizedPlan)
                .putLong("cache_time_$uid", System.currentTimeMillis())
                .apply()
        } catch (_: Exception) {}
    }

    private fun carregarCacheLocal(context: Context, uid: String) {
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val cacheTime = prefs.getLong("cache_time_$uid", 0L)
            // Validação estrita de TTL offline: se passou de 24h sem internet, perde acesso pago
            if (System.currentTimeMillis() - cacheTime > MAX_OFFLINE_TTL) {
                proUids.remove(uid)
                planUids.remove(uid)
                return
            }

            val isPro = prefs.getBoolean("pro_$uid", false)
            val expiraEm = prefs.getString("expira_$uid", null)
            val rawPlan = prefs.getString("plan_$uid", "gratis") ?: "gratis"
            val planId = UserPlan.fromId(rawPlan).id
            val valido = isPro && isValid(expiraEm)

            if (valido) {
                proUids[uid] = true
                planUids[uid] = planId
                memoryCache[uid] = Pair(true, System.currentTimeMillis())
            }
        } catch (_: Exception) {}
    }

    fun isPro(uid: String): Boolean {
        if (uid.isBlank()) return false
        val cached = memoryCache[uid]
        if (cached != null && System.currentTimeMillis() - cached.second < CACHE_DURATION) {
            return cached.first
        }
        return proUids[uid] == true
    }

    fun getCurrentPlan(uid: String): String {
        if (uid.isBlank()) return "gratis"
        val inMem = planUids[uid]
        if (!inMem.isNullOrBlank()) {
            return UserPlan.fromId(inMem).id
        }
        // Se ainda não está no mapa em memória mas é PRO, tenta recuperar do plano guardado no cache
        return if (isPro(uid)) "individual" else "gratis"
    }

    fun hasAccess(uid: String, feature: Feature): Boolean {
        val planId = getCurrentPlan(uid)
        return SubscriptionPolicyEngine.hasAccess(planId, feature)
    }

    fun isPro(uid: String, context: Context? = null, callback: (Boolean) -> Unit) {
        if (uid.isBlank()) {
            callback(false)
            return
        }

        val cached = memoryCache[uid]
        if (cached != null && System.currentTimeMillis() - cached.second < CACHE_DURATION) {
            callback(cached.first)
            return
        }

        context?.let { ctx ->
            carregarCacheLocal(ctx, uid)
            if (proUids[uid] == true) {
                callback(true)
                return
            }
        }

        FirebaseDatabase.getInstance()
            .getReference("pagantes_professores/$uid")
            .get()
            .addOnSuccessListener { snapshot ->
                val isPro = snapshot.child("pro").getValue(Boolean::class.java) == true
                val expiraEm = snapshot.child("expira_em").getValue(String::class.java)
                val rawPlanId = snapshot.child("plano_id").getValue(String::class.java)
                    ?: snapshot.child("planId").getValue(String::class.java)
                    ?: "gratis"
                val planId = UserPlan.fromId(rawPlanId).id
                val valido = isPro && isValid(expiraEm)
                memoryCache[uid] = Pair(valido, System.currentTimeMillis())
                if (valido) {
                    proUids[uid] = true
                    planUids[uid] = planId
                } else {
                    proUids.remove(uid)
                    planUids.remove(uid)
                }

                context?.let { ctx ->
                    salvarCacheLocal(ctx, uid, valido, expiraEm, planId)
                }
                callback(valido)
            }
            .addOnFailureListener {
                checkViaCloudFunction(uid, context, callback)
            }
    }

    fun isPro(uid: String, callback: (Boolean) -> Unit) {
        isPro(uid, null, callback)
    }

    private fun checkViaCloudFunction(uid: String, context: Context?, callback: (Boolean) -> Unit) {
        functions.getHttpsCallable("verificarAcessoPro")
            .call(hashMapOf("uid" to uid))
            .addOnSuccessListener { result ->
                val response = result.getData() as? Map<*, *>
                val isPro = response?.get("isPro") as? Boolean ?: false
                val rawPlan = response?.get("plano_id") as? String ?: "gratis"
                val planId = UserPlan.fromId(rawPlan).id
                memoryCache[uid] = Pair(isPro, System.currentTimeMillis())
                if (isPro) {
                    proUids[uid] = true
                    planUids[uid] = planId
                } else {
                    proUids.remove(uid)
                    planUids.remove(uid)
                }
                callback(isPro)
            }
            .addOnFailureListener {
                val localPro = proUids[uid] == true
                callback(localPro)
            }
    }

    private fun isValid(expiraEmStr: String?): Boolean {
        if (expiraEmStr == null) return false
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            sdf.parse(expiraEmStr)?.after(Date()) == true
        } catch (e: Exception) {
            try {
                val sdf2 = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
                sdf2.timeZone = TimeZone.getTimeZone("UTC")
                sdf2.parse(expiraEmStr)?.after(Date()) == true
            } catch (e2: Exception) { false }
        }
    }

    fun invalidateCache(uid: String) {
        proUids.remove(uid)
        planUids.remove(uid)
        memoryCache.remove(uid)
    }

    fun clearCache() {
        proUids.clear()
        planUids.clear()
        memoryCache.clear()
    }

    fun destroy() {
        listenedUid?.let { uid ->
            currentUserListener?.let { l ->
                FirebaseDatabase.getInstance()
                    .getReference("pagantes_professores/$uid")
                    .removeEventListener(l)
            }
        }
        currentUserListener = null
        listenedUid = null
        clearCache()
        isLoaded = false
    }
}

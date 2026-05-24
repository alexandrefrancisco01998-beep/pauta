package com.ap.pautaa.repositorio

import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.imageview.ShapeableImageView
import com.squareup.picasso.Picasso
import kotlinx.coroutines.*
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class ProfessoresListAdapter(
    private val onProfessorClick: (Professor) -> Unit,
    private val onFollowClick: ((Professor) -> Unit)? = null,
    private val showFollowButton: Boolean = false,
    private val currentUserId: String? = null,
    private val lifecycleScope: LifecycleCoroutineScope
) : ListAdapter<Professor, ProfessoresListAdapter.ProfessorViewHolder>(ProfessorDiffCallback()) {

    private val borderColorCache = object : LinkedHashMap<String, CachedColor>(
        INITIAL_CACHE_CAPACITY,
        LOAD_FACTOR,
        true
    ) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedColor>?): Boolean {
            return size > MAX_MEMORY_CACHE_SIZE
        }
    }

    private val cacheLock = Any()
    private val pendingJobs = ConcurrentHashMap<String, Job>()
    private var contextRef: WeakReference<Context>? = null
    private val isDestroyed = AtomicBoolean(false)

    private val prefs: SharedPreferences? by lazy {
        contextRef?.get()?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    companion object {
        private const val CACHE_DURATION = 15 * 60 * 1000L
        private const val MAX_MEMORY_CACHE_SIZE = 500
        private const val INITIAL_CACHE_CAPACITY = 50
        private const val LOAD_FACTOR = 0.75f
        private const val PREFS_NAME = "border_colors_cache"
        private const val COLOR_PRO = "#A855F7"
        private const val COLOR_DEFAULT = "#808080"
        private const val MAX_PREFS_ENTRIES = 1000
    }

    private data class CachedColor(
        val color: Int,
        val timestamp: Long = System.currentTimeMillis()
    ) {
        fun isExpired(duration: Long = CACHE_DURATION): Boolean {
            return System.currentTimeMillis() - timestamp > duration
        }
    }

    inner class ProfessorViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imgProfile: ShapeableImageView = itemView.findViewById(R.id.img_professor)
        private val txtName: TextView = itemView.findViewById(R.id.txt_professor_name)
        private val txtSpecialty: TextView = itemView.findViewById(R.id.txt_professor_specialty)
        private val txtFollowers: TextView = itemView.findViewById(R.id.txt_professor_followers)
        private val btnFollow: ImageView = itemView.findViewById(R.id.btn_follow)
        private val iconArrow: ImageView = itemView.findViewById(R.id.icon_arrow)

        private var currentJob: Job? = null
        private var currentProfessorId: String? = null

        fun bind(professor: Professor) {
            currentJob?.cancel()
            currentProfessorId = professor.id

            bindProfessorInfo(professor)
            bindProfileImage(professor)
            bindFollowButton(professor)
            bindBorderColor(professor.id, professor.email)

            itemView.setOnClickListener {
                if (!isDestroyed.get()) {
                    onProfessorClick(professor)
                }
            }
        }

        private fun bindProfessorInfo(professor: Professor) {
            val sanitizedName = professor.name.trim().take(50)
            txtName.text = if (sanitizedName.startsWith("@")) {
                sanitizedName
            } else {
                "@$sanitizedName"
            }

            txtSpecialty.text = professor.specialty.trim()
                .takeIf { it.isNotEmpty() }
                ?: "Professor"

            val followersCount = professor.followersCount.coerceAtLeast(0)
            txtFollowers.text = formatFollowersCount(followersCount)
        }

        private fun formatFollowersCount(count: Int): String {
            return when {
                count >= 1_000_000 -> String.format("%.1fM seguidores", count / 1_000_000.0)
                count >= 1_000 -> String.format("%.1fK seguidores", count / 1_000.0)
                else -> "$count seguidores"
            }
        }

        private fun bindProfileImage(professor: Professor) {
            val photoUrl = professor.photoUrl.trim()

            if (photoUrl.isNotEmpty() && isValidUrl(photoUrl)) {
                imgProfile.scaleType = ImageView.ScaleType.CENTER_CROP
                imgProfile.setImageDrawable(null)

                Picasso.get()
                    .load(photoUrl)
                    .fit()
                    .centerCrop()
                    .into(imgProfile, object : com.squareup.picasso.Callback {
                        override fun onSuccess() {
                            // imagem carregou — nada a fazer
                        }
                        override fun onError(e: Exception?) {
                            // falhou → mostra inicial
                            showInitialAvatar(professor)
                        }
                    })
            } else {
                showInitialAvatar(professor)
            }
        }
        private fun showInitialAvatar(professor: Professor) {
            val inicial = professor.name.trim().firstOrNull()?.uppercaseChar() ?: '?'
            val cor = getAvatarColor(professor.name)
            imgProfile.setImageDrawable(null)
            imgProfile.scaleType = ImageView.ScaleType.FIT_XY
            imgProfile.setImageDrawable(TextAvatarDrawable(inicial.toString(), cor))
        }

        private fun getAvatarColor(name: String): Int {
            val colors = listOf(
                Color.parseColor("#2ecc71"),
                Color.parseColor("#27ae60"),
                Color.parseColor("#3498db"),
                Color.parseColor("#2980b9"),
                Color.parseColor("#9b59b6"),
                Color.parseColor("#8e44ad"),
                Color.parseColor("#34495e"),
                Color.parseColor("#2c3e50"),
                Color.parseColor("#f39c12"),
                Color.parseColor("#e67e22"),
                Color.parseColor("#d35400"),
                Color.parseColor("#e74c3c"),
                Color.parseColor("#c0392b"),
                Color.parseColor("#95a5a6"),
                Color.parseColor("#7f8c8d")
            )
            val index = kotlin.math.abs(name.trim().hashCode()) % colors.size
            return colors[index]
        }

        private fun isValidUrl(url: String): Boolean {
            return url.startsWith("http://", ignoreCase = true) ||
                    url.startsWith("https://", ignoreCase = true)
        }

        fun bindFollowButtonPublic(professor: Professor) = bindFollowButton(professor)

        private fun bindFollowButton(professor: Professor) {
            val isNotCurrentUser = professor.id != currentUserId
            val shouldShowFollowButton = showFollowButton && isNotCurrentUser && !isDestroyed.get()

            when {
                !shouldShowFollowButton -> {
                    btnFollow.visibility = View.GONE
                    iconArrow.visibility = View.VISIBLE
                    btnFollow.setOnClickListener(null)
                }

                professor.isFollowing -> {
                    btnFollow.visibility = View.GONE
                    iconArrow.visibility = View.VISIBLE
                    btnFollow.setOnClickListener(null)
                }

                else -> {
                    btnFollow.visibility = View.VISIBLE
                    iconArrow.visibility = View.GONE
                    btnFollow.setBackgroundResource(R.drawable.bg_follow)
                    btnFollow.setImageResource(R.drawable.ic_person_add)

                    btnFollow.setOnClickListener(null)
                    btnFollow.setOnClickListener {
                        if (!isDestroyed.get()) {
                            onFollowClick?.invoke(professor)
                        }
                    }
                }
            }
        }

        // Agora recebe também o email do professor para consultar o ProStatusChecker
        private fun bindBorderColor(professorId: String, email: String) {
            if (email.isBlank()) {
                imgProfile.setBackgroundResource(R.drawable.profile_border)
                return
            }

            ProStatusChecker.isPro(email) { isPro ->
                itemView.post {
                    if (currentProfessorId != professorId) return@post
                    imgProfile.setBackgroundResource(
                        if (isPro) R.drawable.border_gradient
                        else R.drawable.profile_border
                    )
                }
            }
        }
        private suspend fun getColorWithCache(userId: String, email: String): Int =
            withContext(Dispatchers.IO) {
                // 1. Verifica cache em memória
                synchronized(cacheLock) {
                    borderColorCache[userId]?.let { cached ->
                        if (!cached.isExpired()) {
                            return@withContext cached.color
                        } else {
                            borderColorCache.remove(userId)
                        }
                    }
                }

                // 2. Verifica cache persistido em SharedPreferences
                val savedColor = getCachedColorFromPrefs(userId)
                if (savedColor != null) {
                    synchronized(cacheLock) {
                        borderColorCache[userId] = savedColor
                    }
                    return@withContext savedColor.color
                }

                // 3. Consulta o Firebase via ProStatusChecker
                fetchColorFromNetwork(userId, email)
            }

        private suspend fun getCachedColorFromPrefs(userId: String): CachedColor? {
            return try {
                val savedColor = prefs?.getInt("${userId}_color", -1) ?: -1
                val savedTimestamp = prefs?.getLong("${userId}_timestamp", 0L) ?: 0L

                if (savedColor != -1) {
                    val cached = CachedColor(savedColor, savedTimestamp)
                    if (!cached.isExpired()) {
                        cached
                    } else {
                        prefs?.edit()
                            ?.remove("${userId}_color")
                            ?.remove("${userId}_timestamp")
                            ?.apply()
                        null
                    }
                } else {
                    null
                }
            } catch (e: Exception) {
                null
            }
        }

        // Substituído: era ShareManager.checkUserPartilhas → agora usa ProStatusChecker.isPro
        private suspend fun fetchColorFromNetwork(userId: String, email: String): Int =
            suspendCancellableCoroutine { continuation ->
                try {
                    if (isDestroyed.get()) {
                        continuation.resume(parseColorSafe(COLOR_DEFAULT)) {}
                        return@suspendCancellableCoroutine
                    }

                    ProStatusChecker.isPro(email) { isPro ->
                        try {
                            if (!continuation.isActive) return@isPro

                            val color = if (isPro) {
                                parseColorSafe(COLOR_PRO)
                            } else {
                                parseColorSafe(COLOR_DEFAULT)
                            }

                            val cachedColor = CachedColor(color)
                            synchronized(cacheLock) {
                                borderColorCache[userId] = cachedColor
                            }

                            saveColorToPrefs(userId, color)

                            continuation.resume(color) {}
                        } catch (e: Exception) {
                            if (continuation.isActive) {
                                continuation.resume(parseColorSafe(COLOR_DEFAULT)) {}
                            }
                        }
                    }

                    continuation.invokeOnCancellation {
                        // Cleanup se necessário
                    }

                } catch (e: Exception) {
                    if (continuation.isActive) {
                        continuation.resume(parseColorSafe(COLOR_DEFAULT)) {}
                    }
                }
            }

        private fun saveColorToPrefs(userId: String, color: Int) {
            try {
                prefs?.let { preferences ->
                    val allEntries = preferences.all
                    if (allEntries.size > MAX_PREFS_ENTRIES * 2) {
                        cleanupOldPrefsEntries(preferences)
                    }

                    preferences.edit()
                        .putInt("${userId}_color", color)
                        .putLong("${userId}_timestamp", System.currentTimeMillis())
                        .apply()
                }
            } catch (e: Exception) {
                // Ignora erros
            }
        }

        private fun cleanupOldPrefsEntries(preferences: SharedPreferences) {
            try {
                val editor = preferences.edit()
                val allEntries = preferences.all
                val now = System.currentTimeMillis()

                allEntries.keys.filter { it.endsWith("_timestamp") }.forEach { key ->
                    val timestamp = preferences.getLong(key, 0L)
                    if (now - timestamp > CACHE_DURATION) {
                        val userId = key.removeSuffix("_timestamp")
                        editor.remove("${userId}_color")
                        editor.remove("${userId}_timestamp")
                    }
                }

                editor.apply()
            } catch (e: Exception) {
                // Ignora erros
            }
        }

        private fun parseColorSafe(colorString: String): Int {
            return try {
                Color.parseColor(colorString)
            } catch (e: Exception) {
                Color.GRAY
            }
        }

        private fun setBorderColor(color: Int) {
            try {
                imgProfile.strokeColor = ColorStateList.valueOf(color)
            } catch (e: Exception) {
                // Ignora erros
            }
        }

        private fun setDefaultBorderColor() {
            setBorderColor(parseColorSafe(COLOR_DEFAULT))
        }

        fun cancelPendingOperations() {
            currentJob?.cancel()
            currentJob = null
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProfessorViewHolder {
        if (contextRef == null) {
            contextRef = WeakReference(parent.context.applicationContext)
        }

        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_professor_list, parent, false)
        return ProfessorViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProfessorViewHolder, position: Int) {
        if (position < itemCount && !isDestroyed.get()) {
            try {
                holder.bind(getItem(position))
            } catch (e: Exception) {
                // Protege contra crashes
            }
        }
    }

    override fun onBindViewHolder(
        holder: ProfessorViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        // Se o payload for só mudança de follow, redesenha apenas o botão — sem rebind completo
        if (payloads.isNotEmpty() && payloads.all { it == "follow_status_changed" }) {
            if (position < itemCount && !isDestroyed.get()) {
                try {
                    holder.bindFollowButtonPublic(getItem(position))
                } catch (e: Exception) {
                    // Fallback para bind completo
                    onBindViewHolder(holder, position)
                }
            }
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    override fun onViewRecycled(holder: ProfessorViewHolder) {
        super.onViewRecycled(holder)
        holder.cancelPendingOperations()
    }

    override fun onFailedToRecycleView(holder: ProfessorViewHolder): Boolean {
        holder.cancelPendingOperations()
        return super.onFailedToRecycleView(holder)
    }

    fun updateFollowStatus(professorId: String, isFollowing: Boolean) {
        if (isDestroyed.get()) return

        val index = currentList.indexOfFirst { it.id == professorId }
        if (index != -1) {
            // Actualiza o objecto directamente e notifica só esse item
            // SEM submitList — não mexe na lista, não salta para o topo
            currentList[index].isFollowing = isFollowing
            notifyItemChanged(index, "follow_status_changed")
        }
    }

    fun clearAllCaches() {
        if (isDestroyed.get()) return

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                pendingJobs.values.forEach { it.cancel() }
                pendingJobs.clear()

                synchronized(cacheLock) {
                    borderColorCache.clear()
                }

                prefs?.edit()?.clear()?.apply()

            } catch (e: Exception) {
                // Ignora erros
            }
        }
    }

    fun invalidateCache(userId: String) {
        if (isDestroyed.get()) return

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                synchronized(cacheLock) {
                    borderColorCache.remove(userId)
                }

                prefs?.edit()
                    ?.remove("${userId}_color")
                    ?.remove("${userId}_timestamp")
                    ?.apply()

            } catch (e: Exception) {
                // Ignora erros
            }
        }
    }

    fun destroy() {
        if (isDestroyed.compareAndSet(false, true)) {
            pendingJobs.values.forEach { it.cancel() }
            pendingJobs.clear()

            synchronized(cacheLock) {
                borderColorCache.clear()
            }

            contextRef?.clear()
            contextRef = null
        }
    }

    private class ProfessorDiffCallback : DiffUtil.ItemCallback<Professor>() {
        override fun areItemsTheSame(oldItem: Professor, newItem: Professor): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Professor, newItem: Professor): Boolean {
            return oldItem.id == newItem.id &&
                    oldItem.name == newItem.name &&
                    oldItem.specialty == newItem.specialty &&
                    oldItem.photoUrl == newItem.photoUrl &&
                    oldItem.followersCount == newItem.followersCount &&
                    oldItem.isFollowing == newItem.isFollowing
        }

        override fun getChangePayload(oldItem: Professor, newItem: Professor): Any? {
            return if (oldItem.isFollowing != newItem.isFollowing) {
                "follow_status_changed"
            } else {
                null
            }
        }
    }
}

package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.admin.GerenciarPagamentosActivity
import com.ap.pautaa.entity.PublicacaoEntity
import com.ap.pautaa.repositorio.AmigoActivity
import com.ap.pautaa.repositorio.PerfilActivity
import com.google.android.material.chip.Chip
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.google.firebase.firestore.FirebaseFirestore
// IMPORT REMOVIDO DAQUI
import com.squareup.picasso.Picasso
import kotlinx.coroutines.*

class Feed : BaseActivity() {

    private lateinit var searchEditText: EditText
    private lateinit var recyclerViewLivros: RecyclerView
    private lateinit var livrosAdapter: LivroAdapter
    private lateinit var chipTudo: Chip
    private lateinit var chipDosificacao: Chip
    private lateinit var chipDocumentos: Chip
    private lateinit var chipProfessores: Chip

    private var todosLivros = listOf<ItemLivro>()
    private var categoriaAtual: String? = null

    private val database = FirebaseDatabase.getInstance()
    private val publicacoesRef = database.getReference("publicacoes")
    private val firestore = FirebaseFirestore.getInstance()

    private lateinit var db: AppDatabase
    private val scope = CoroutineScope(Dispatchers.Main + Job())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.feed)

        db = AppDatabase.getDatabase(this)

        initializeViews()
        setupAdminButton()
        setupDoarButton()
        setupSearchBar()
        setupChips()
        setupRecyclerView()
        adjustTheme()
        loadCachedData()
        loadData()
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    //  SETUP

    private fun initializeViews() {
        searchEditText = findViewById(R.id.searchEditText)
        recyclerViewLivros = findViewById(R.id.recyclerViewLivros)
        chipTudo = findViewById(R.id.chipPlanosAula)
        chipDosificacao = findViewById(R.id.chipRecursosDigitais)
        chipDocumentos = findViewById(R.id.chipAvaliacoes)
        chipProfessores = findViewById(R.id.chipFormacao)
    }

    private fun setupAdminButton() {
        val settingsBtn = findViewById<ImageView>(R.id.settingsButton)
        val user = FirebaseAuth.getInstance().currentUser
        settingsBtn.visibility = if (user?.email == "alexandrefrancisco01998@gmail.com") View.VISIBLE else View.GONE
        settingsBtn.setOnClickListener {
            startActivity(Intent(this, GerenciarPagamentosActivity::class.java))
        }
    }

    private fun setupDoarButton() {
        findViewById<ImageButton>(R.id.voiceSearchButton)?.setOnClickListener {
            startActivity(Intent(this, CreatePublicacaoActivity::class.java))
        }
    }

    private fun setupSearchBar() {
        searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                performSearch(s.toString())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        searchEditText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { performSearch(searchEditText.text.toString()); true } else false
        }
    }

    private fun setupChips() {
        chipTudo.setOnClickListener {
            deselecionarChips(); chipTudo.isChecked = true
            categoriaAtual = null; mostrarFiltrado()
        }
        chipDosificacao.setOnClickListener {
            deselecionarChips(); chipDosificacao.isChecked = true
            categoriaAtual = "Dosificacao"; mostrarFiltrado()
        }
        chipDocumentos.setOnClickListener {
            deselecionarChips(); chipDocumentos.isChecked = true
            categoriaAtual = "Documentos"; mostrarFiltrado()
        }
        chipProfessores.setOnClickListener {
            deselecionarChips(); chipProfessores.isChecked = true
            categoriaAtual = "Professores"; loadTop10Professores()
        }
        chipTudo.isChecked = true
    }

    private fun deselecionarChips() {
        chipTudo.isChecked = false; chipDosificacao.isChecked = false
        chipDocumentos.isChecked = false; chipProfessores.isChecked = false
    }

    private fun setupRecyclerView() {
        livrosAdapter = LivroAdapter(emptyList()) { item ->
            abrirPerfilDoUsuario(item.autorId)
        }
        recyclerViewLivros.apply {
            layoutManager = GridLayoutManager(this@Feed, 2)
            adapter = livrosAdapter
            setHasFixedSize(false)
        }
    }

    //  TEMA

    private fun adjustTheme() {
        val isLight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_NO
        if (isLight) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_accent)
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            findViewById<ConstraintLayout>(R.id.totalContainer).setBackgroundColor(ContextCompat.getColor(this, R.color.color_surface))
            findViewById<LinearLayout>(R.id.headerContainer).setBackgroundColor(ContextCompat.getColor(this, R.color.color_accent))
            findViewById<TextView>(R.id.greetingTextView).setTextColor(ContextCompat.getColor(this, R.color.color_surface))
        } else {
            window.statusBarColor = ContextCompat.getColor(this, R.color.color_primary_dark)
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = 0
            findViewById<ConstraintLayout>(R.id.totalContainer).setBackgroundColor(ContextCompat.getColor(this, R.color.color_primary_dark))
            findViewById<LinearLayout>(R.id.headerContainer).setBackgroundColor(ContextCompat.getColor(this, R.color.color_primary_dark))
            findViewById<TextView>(R.id.greetingTextView).setTextColor(ContextCompat.getColor(this, R.color.color_accent))
        }
    }

    //  DADOS

    private fun loadCachedData() {
        scope.launch {
            try {
                val publicacoes = withContext(Dispatchers.IO) { db.publicacaoDao().getAllPublicacoes() }
                if (publicacoes.isNotEmpty()) {
                    todosLivros = publicacoes.map { it.toItemLivro() }
                    mostrarFiltrado()
                    val count = withContext(Dispatchers.IO) { db.publicacaoDao().getCount() }
                    Toast.makeText(this@Feed, "Offline — $count publicações", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                android.util.Log.e("Feed", "Erro cache: ${e.message}")
            }
        }
    }

    private fun saveCachedData(publicacoes: List<PublicacaoEntity>) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { db.publicacaoDao().updateCache(publicacoes.take(60)) }
            } catch (e: Exception) {
                android.util.Log.e("Feed", "Erro salvar cache: ${e.message}")
            }
        }
    }

    private fun loadData() {
        publicacoesRef.orderByChild("timestamp")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val livrosTemp = mutableListOf<ItemLivro>()
                    val cacheTemp = mutableListOf<PublicacaoEntity>()

                    for (data in snapshot.children) {
                        try {
                            val id = data.child("id").getValue(String::class.java) ?: ""
                            val titulo = data.child("titulo").getValue(String::class.java) ?: ""
                            val descricao = data.child("descricao").getValue(String::class.java) ?: ""
                            val materia = data.child("materia").getValue(String::class.java) ?: ""
                            val tipo = data.child("tipo").getValue(String::class.java) ?: ""
                            val imageUrl = data.child("imageUrl").getValue(String::class.java) ?: ""
                            val timestamp = data.child("timestamp").getValue(Long::class.java) ?: 0L
                            val likes = data.child("likes").getValue(Int::class.java) ?: 0
                            val documentUrl = data.child("documentUrl").getValue(String::class.java)
                            val documentName = data.child("documentName").getValue(String::class.java)
                            val autorId = data.child("autorId").getValue(String::class.java)
                                ?: data.child("userId").getValue(String::class.java)
                                ?: data.child("uid").getValue(String::class.java)
                                ?: ""

                            if (autorId.isEmpty()) continue

                            cacheTemp.add(PublicacaoEntity(
                                id = id, titulo = titulo, descricao = descricao, materia = materia,
                                tipo = tipo, imageUrl = imageUrl, timestamp = timestamp,
                                likes = likes, autorId = autorId
                            ))

                            livrosTemp.add(ItemLivro(
                                id = id.hashCode(), titulo = titulo, materia = materia,
                                tipo = tipo, imageUrl = imageUrl, likes = likes,
                                timestamp = timestamp, autorId = autorId,
                                documentUrl = documentUrl, documentName = documentName
                            ))
                        } catch (e: Exception) {
                            android.util.Log.e("Feed", "Erro item: ${e.message}")
                        }
                    }

                    todosLivros = livrosTemp.sortedByDescending { it.timestamp }
                    saveCachedData(cacheTemp.sortedByDescending { it.timestamp })
                    mostrarFiltrado()
                }

                override fun onCancelled(error: DatabaseError) {
                    // Chamada corrigida para usar o contexto da Activity
                    Toast.makeText(this@Feed, this@Feed.getString(R.string.sem_conexao_dados_salvos), Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun loadTop10Professores() {
        firestore.collection("users")
            .orderBy("followersCount", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(10)
            .get()
            .addOnSuccessListener { documents ->
                val livrosTemp = mutableListOf<ItemLivro>()
                for (doc in documents) {
                    try {
                        livrosTemp.add(ItemLivro(
                            id = doc.id.hashCode(),
                            titulo = doc.getString("name") ?: "Professor",
                            materia = doc.getString("specialty") ?: "",
                            tipo = "Professor",
                            imageUrl = doc.getString("photoUrl") ?: "",
                            likes = doc.getLong("followersCount")?.toInt() ?: 0,
                            timestamp = System.currentTimeMillis(),
                            autorId = doc.id
                        ))
                    } catch (e: Exception) { android.util.Log.e("Feed", "Erro professor: ${e.message}") }
                }
                livrosAdapter.updateData(livrosTemp)
            }
            .addOnFailureListener {
                // Chamada corrigida para usar o contexto da Activity
                Toast.makeText(this, this.getString(R.string.sem_conexao_dados_salvos), Toast.LENGTH_SHORT).show()
            }
    }

    //  FILTROS E PESQUISA

    private fun mostrarFiltrado() {
        val lista = when (categoriaAtual) {
            "Dosificacao" -> todosLivros.filter {
                it.tipo.equals("Dosificacao", ignoreCase = true) || it.tipo.equals("Plano de Aula", ignoreCase = true)
            }
            "Documentos" -> todosLivros.filter {
                it.tipo.equals("Documentos", ignoreCase = true) || it.tipo.equals("Recurso Digital", ignoreCase = true)
            }
            else -> todosLivros
        }
        livrosAdapter.updateData(lista)
    }

    private fun performSearch(query: String) {
        if (query.isEmpty()) { mostrarFiltrado(); return }
        val q = query.lowercase()
        val base = when (categoriaAtual) {
            "Dosificacao" -> todosLivros.filter { it.tipo.equals("Dosificacao", ignoreCase = true) || it.tipo.equals("Plano de Aula", ignoreCase = true) }
            "Documentos" -> todosLivros.filter { it.tipo.equals("Documentos", ignoreCase = true) || it.tipo.equals("Recurso Digital", ignoreCase = true) }
            else -> todosLivros
        }
        livrosAdapter.updateData(base.filter {
            it.titulo.lowercase().contains(q) || it.materia.lowercase().contains(q) || it.tipo.lowercase().contains(q)
        })
    }

    //  NAVEGAÇÃO

    private fun abrirPerfilDoUsuario(autorId: String) {
        if (autorId.isBlank()) return
        val currentUserId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (autorId == currentUserId) {
            startActivity(Intent(this, PerfilActivity::class.java))
        } else {
            startActivity(Intent(this, AmigoActivity::class.java).putExtra("AMIGO_ID", autorId))
        }
    }

    //  UTILS

    private fun formatTimestamp(timestamp: Long): String {
        if (timestamp == 0L) return "Recente"
        val dias = (System.currentTimeMillis() - timestamp) / (1000 * 60 * 60 * 24)
        return when {
            dias == 0L -> "Hoje"
            dias == 1L -> "Há 1 dia"
            dias < 7 -> "Há $dias dias"
            dias < 30 -> "Há ${dias / 7} sem."
            else -> "Há ${dias / 30} mês"
        }
    }

    private fun PublicacaoEntity.toItemLivro() = ItemLivro(
        id = this.id.hashCode(), titulo = this.titulo, materia = this.materia,
        tipo = this.tipo, imageUrl = this.imageUrl, likes = this.likes,
        timestamp = this.timestamp, autorId = this.autorId
    )
}

//  DATA CLASS ÚNICO

data class ItemLivro(
    val id: Int,
    val titulo: String,
    val materia: String,
    val tipo: String,
    val imageUrl: String,
    val likes: Int = 0,
    val timestamp: Long = 0,
    val autorId: String = "",
    val documentUrl: String? = null,
    val documentName: String? = null
)

//  ADAPTER ÚNICO

class LivroAdapter(
    private var lista: List<ItemLivro>,
    private val onItemClick: (ItemLivro) -> Unit
) : RecyclerView.Adapter<LivroAdapter.ViewHolder>() {

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imgCapa: ImageView = itemView.findViewById(R.id.imgCapa)
        private val txtTitulo: TextView = itemView.findViewById(R.id.txtTitulo)
        private val txtMateria: TextView = itemView.findViewById(R.id.txtMateria)
        private val txtTipo: TextView = itemView.findViewById(R.id.txtTipo)
        private val txtLikes: TextView = itemView.findViewById(R.id.txtLikes)
        private val txtAutor: TextView = itemView.findViewById(R.id.txtAutor)
        private val btnDownload: ImageView = itemView.findViewById(R.id.btnDownload)

        fun bind(item: ItemLivro) {
            txtTitulo.text = item.titulo
            txtMateria.text = item.materia
            txtTipo.text = item.tipo
            txtLikes.text = item.likes.toString()
            txtAutor.text = formatTimestamp(item.timestamp)

            Picasso.get()
                .load(item.imageUrl.takeIf { it.isNotEmpty() })
                .placeholder(R.drawable.ic_place)
                .error(R.drawable.ic_place)
                .fit().centerCrop()
                .into(imgCapa)

            if (!item.documentUrl.isNullOrEmpty()) {
                btnDownload.visibility = View.VISIBLE
                btnDownload.setOnClickListener { downloadDocument(item) }
            } else {
                btnDownload.visibility = View.GONE
            }

            itemView.setOnClickListener { onItemClick(item) }
        }

        private fun downloadDocument(item: ItemLivro) {
            val url = item.documentUrl ?: return
            val name = item.documentName ?: "documento.pdf"
            try {
                val request = DownloadManager.Request(Uri.parse(url))
                    .setDescription("Baixando $name")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                    .setAllowedOverMetered(true)
                    .setAllowedOverRoaming(true)
                (itemView.context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                // Chamada corrigida usando o contexto do itemView
                Toast.makeText(itemView.context, itemView.context.getString(R.string.download_iniciado), Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                // Chamada corrigida usando o contexto do itemView
                Toast.makeText(itemView.context, itemView.context.getString(R.string.erro_ao_baixar), Toast.LENGTH_SHORT).show()
            }
        }

        private fun formatTimestamp(timestamp: Long): String {
            if (timestamp == 0L) return "Recente"
            val dias = (System.currentTimeMillis() - timestamp) / (1000 * 60 * 60 * 24)
            return when {
                dias == 0L -> "Hoje"
                dias == 1L -> "Há 1 dia"
                dias < 7 -> "Há $dias dias"
                dias < 30 -> "Há ${dias / 7} sem."
                else -> "Há ${dias / 30} mês"
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_livro, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(lista[position])
    override fun getItemCount() = lista.size
    fun updateData(newList: List<ItemLivro>) { lista = newList; notifyDataSetChanged() }
}
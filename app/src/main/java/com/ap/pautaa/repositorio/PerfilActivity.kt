package com.ap.pautaa.repositorio


import com.ap.pautaa.R
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.ProgressBar
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.Cumprimento
import com.ap.pautaa.EditTeacherProfileActivity
import com.ap.pautaa.GridAdapter
import com.ap.pautaa.Main
import com.ap.pautaa.MainActivityHelper
import com.ap.pautaa.Nivel
import com.ap.pautaa.Objetivos
import com.ap.pautaa.Pergunta
import com.ap.pautaa.Provas
import com.ap.pautaa.RatingDialogHelper
import com.ap.pautaa.Resultadosdeavaliacao
import com.ap.pautaa.configuracoes.BaseActivity
import com.ap.pautaa.grid.UserStatusManager
import com.ap.pautaa.dao.DisciplinaDao
import com.ap.pautaa.dao.TurmaDao
import com.ap.pautaa.escola.EscolaPerfilManager

import com.ap.pautaa.grid.DiasConsecutivosManager
import com.ap.pautaa.grid.PublicacaoManager
import com.ap.pautaa.pro.ProStatusChecker
import com.ap.pautaa.seguir.VerSeguidoresActivity
import com.app.beee.PerfilDialogHelper
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FirebaseFirestore
import com.squareup.picasso.Picasso
import kotlinx.coroutines.launch

class PerfilActivity : BaseActivity() {

    private val editProfileLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val updatedName = data?.getStringExtra("updated_name")
            val updatedSpecialty = data?.getStringExtra("updated_specialty")
            val updatedPhoto = data?.getStringExtra("updated_photo")

            updatedName?.let { teacherName = it }
            updatedSpecialty?.let { teacherSpecialty = it }
            updatedPhoto?.let { teacherPhotoUrl = it }
        }
    }
    private lateinit var perfilManager: EscolaPerfilManager

    private lateinit var layoutInfoEscola: LinearLayout
    private lateinit var ivIconeEscola: ImageView
    private lateinit var tvPapelPrincipal: TextView
    private lateinit var tvNomeEscola: TextView
    private lateinit var dividerTurmas: View
    private lateinit var tvTurmasInfo: TextView
    private lateinit var tvSemEscola: TextView


    private lateinit var btnBackContainer: View
    private lateinit var btnMenuContainer: View
    private lateinit var mainActivityHelper: MainActivityHelper
    private lateinit var txtTeacherName: TextView
    private lateinit var publicacaoManager: PublicacaoManager
    private lateinit var txtSpecialty: TextView
    private lateinit var txtFollowers: TextView
    private lateinit var txtSeguindo: TextView
    private lateinit var btnFollow: AppCompatButton
    private lateinit var progressBar: ProgressBar

    private lateinit var recyclerView: RecyclerView
    private lateinit var turmaDao: TurmaDao
    private lateinit var disciplinaDao: DisciplinaDao
    private lateinit var alunoHelper: AlunoHelper

    private lateinit var header: View
    private lateinit var imgHeaderProfile: ShapeableImageView
    private lateinit var txtHeaderName: TextView
    private lateinit var scrollView: androidx.core.widget.NestedScrollView
    private var partilhasListener: ValueEventListener? = null
    private lateinit var tabDestaques: View
    private lateinit var tabMateriais: View
    private lateinit var indicatorDestaques: View
    private lateinit var indicatorMateriais: View
    private lateinit var txtTabDestaques: TextView
    private lateinit var txtTabMateriais: TextView

    private lateinit var contentDestaques: View
    private lateinit var recyclerViewContent: RecyclerView

    private lateinit var recyclerViewProfessores: RecyclerView
    private lateinit var recyclerViewMateriaisHorizontal: RecyclerView

    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase
    private lateinit var firestore: FirebaseFirestore
    private var userId: String? = null

    private lateinit var prefs: SharedPreferences

    private var isFollowing = false
    private var followersCount = 0
    private var followingCount = 0
    private var currentTab = TabType.DESTAQUES
    private var isHeaderCollapsed = false

    private var teacherName = ""
    private var teacherEmail = ""
    private var teacherSpecialty = ""
    private var teacherPhotoUrl = ""

    private val publicacoesList = mutableListOf<Publicacao>()
    private val professoresList = mutableListOf<Professor>()

    private lateinit var dialogHelper: PerfilDialogHelper
    private var publicacoesListener: ValueEventListener? = null
    private var followingListener: ValueEventListener? = null

    private val PERMISSION_REQUEST_CODE = 100

    enum class TabType {
        DESTAQUES, MATERIAIS
    }
    private lateinit var userStatusManager: UserStatusManager

    private lateinit var diasManager: DiasConsecutivosManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )
        setContentView(R.layout.activity_perfil)
        userStatusManager = UserStatusManager(this)
        publicacaoManager = PublicacaoManager(this)
        setupTemContaCard()
        setupDoadorCard()
        AppCompatDelegate.setDefaultNightMode(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )
        Handler(Looper.getMainLooper()).postDelayed({}, 2000)
        prefs = getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)

        val btnEdit = findViewById<ImageView>(R.id.caneta)
        btnEdit.setOnClickListener { openEditProfile() }

        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()
        firestore = FirebaseFirestore.getInstance()

        userId = intent.getStringExtra("USER_ID") ?: auth.currentUser?.uid

        if (userId == null) {
            val intent = Intent(this, Pergunta::class.java)
            startActivity(intent)
            finish()
            return
        }

        android.util.Log.d("PerfilActivity", "Iniciando perfil para userId: $userId")

        initViews()
        setupClickListeners()
        setupTabs()

        loadCachedData()
        loadTeacherData()

        checkStoragePermission()

        loadProfessores()
        loadMateriaisRecentes()

        mainActivityHelper = MainActivityHelper(this)

        val database = AppDatabase.getDatabase(this)
        turmaDao = database.turmaDao()
        disciplinaDao = database.disciplinaDao()
        alunoHelper = AlunoHelper(this)

        dialogHelper = PerfilDialogHelper(this)

        val layoutSair = findViewById<LinearLayout>(R.id.layout_sair)
        val layoutApagar = findViewById<LinearLayout>(R.id.layout_apagar)

        layoutSair.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.sair_da_conta))
                .setMessage(getString(R.string.deseja_realmente_sair_da_sua_conta))
                .setPositiveButton("Sair") { _, _ ->
                    FirebaseAuth.getInstance().signOut()
                    val intent = Intent(this, Main::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                    finish()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        layoutApagar.setOnClickListener {
            dialogHelper.deletarTodosOsDadosEDeslogar(auth)
        }

        findViewById<TextView>(R.id.btn_ver_todos_professores).setOnClickListener {
            val intent = Intent(this, TodosProfessoresActivity::class.java)
            startActivity(intent)
        }

        findViewById<LinearLayout>(R.id.seguidiress).setOnClickListener {
            val intent = Intent(this, VerSeguidoresActivity::class.java)
            intent.putExtra("USER_ID", userId)
            intent.putExtra("USER_NAME", teacherName)
            startActivity(intent)
        }

        findViewById<LinearLayout>(R.id.seguidiresss).setOnClickListener {
            val intent = Intent(this, VerSeguidoresActivity::class.java)
            intent.putExtra("USER_ID", userId)
            intent.putExtra("USER_NAME", teacherName)
            intent.putExtra("INITIAL_TAB", 1)
            startActivity(intent)
        }

        val leftLayout = findViewById<ImageButton>(R.id.btnShare)
            leftLayout.setOnClickListener { mainActivityHelper.mostrarModalNome() }


        diasManager = DiasConsecutivosManager(this)

        val userId = intent.getStringExtra("USER_ID") ?: FirebaseAuth.getInstance().currentUser?.uid ?: ""
        val userName = intent.getStringExtra("USER_NAME")
        val userPhoto = intent.getStringExtra("USER_PHOTO")
        val isOwnProfile = userId == FirebaseAuth.getInstance().currentUser?.uid

        val cardLayout = findViewById<LinearLayout>(R.id.cardSequencia)
        val iconImageView = findViewById<ImageView>(R.id.ivIconSequencia)
        val valueTextView = findViewById<TextView>(R.id.tvValueSequencia)
        val labelTextView = findViewById<TextView>(R.id.tvLabelSequencia)

        diasManager.setupSequenciaCard(
            cardLayout = cardLayout,
            iconImageView = iconImageView,
            valueTextView = valueTextView,
            labelTextView = labelTextView,
            userId = userId,
            userName = userName,
            isOwnProfile = isOwnProfile
        )

        perfilManager = EscolaPerfilManager(this)
        carregarDadosEscola()
    }

    private fun formatCount(count: Int): String {
        return when {
            count >= 1000 -> String.format("%.1fK Part", count / 1000.0)
            else -> "$count Part"
        }
    }

    private fun loadCachedData() {
        val cachedUserId = prefs.getString("cached_user_id", null)

        if (cachedUserId == userId) {
            teacherName = prefs.getString("teacher_name", "") ?: ""
            teacherSpecialty = prefs.getString("teacher_specialty", "") ?: ""
            teacherPhotoUrl = prefs.getString("teacher_photo", "") ?: ""
            followersCount = prefs.getInt("followers_count", 0)
            followingCount = prefs.getInt("following_count", 0)

            if (teacherName.isNotEmpty()) {
                android.util.Log.d("PerfilActivity", "Carregando dados do cache")
                updateFollowersDisplay()
                updateFollowingDisplay()
            }
        }
    }

    private fun setupTemContaCard() {
        val cardLayout = findViewById<LinearLayout>(R.id.temContaCardLayout)
        val iconImageView = findViewById<ImageView>(R.id.temconta)
        val valueTextView = findViewById<TextView>(R.id.temContaValue)
        val labelTextView = findViewById<TextView>(R.id.temContaLabel)

        userStatusManager.setupTemContaCard(
            cardLayout = cardLayout,
            iconImageView = iconImageView,
            valueTextView = valueTextView,
            labelTextView = labelTextView,
        )
    }

    private fun setupDoadorCard() {
        val cardLayout = findViewById<LinearLayout>(R.id.doadorCardLayout)
        val iconImageView = findViewById<ImageView>(R.id.doadorIcon)
        val valueTextView = findViewById<TextView>(R.id.doadorValue)
        val labelTextView = findViewById<TextView>(R.id.doadorLabel)

        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return

        publicacaoManager.setupDoadorCard(
            cardLayout = cardLayout,
            iconImageView = iconImageView,
            valueTextView = valueTextView,
            labelTextView = labelTextView,
            userId = userId
        )
    }

    private fun saveToCache() {
        prefs.edit().apply {
            putString("cached_user_id", userId)
            putString("teacher_name", teacherName)
            putString("teacher_specialty", teacherSpecialty)
            putString("teacher_photo", teacherPhotoUrl)
            putInt("followers_count", followersCount)
            putInt("following_count", followingCount)
            apply()
        }
        android.util.Log.d("PerfilActivity", "Dados salvos no cache")
    }

    private fun openEditProfile() {
        val intent = Intent(this, EditTeacherProfileActivity::class.java).apply {
            putExtra("user_id", getCurrentUserId())
            putExtra("teacher_name", findViewById<TextView>(R.id.txt_teacher_name).text.toString())
            putExtra("teacher_specialty", findViewById<TextView>(R.id.txt_specialty).text.toString())
            putExtra("teacher_photo", currentPhotoUrl)
        }
        editProfileLauncher.launch(intent)
    }

    private fun getCurrentUserId(): String {
        return FirebaseAuth.getInstance().currentUser?.uid ?: ""
    }

    private var currentPhotoUrl: String? = null

    private fun checkStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                PERMISSION_REQUEST_CODE
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, getString(R.string.permissao_concedida), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, getString(R.string.permissao_negada_nao_sera_possivel_baixar_arquivos), Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun initViews() {
        btnBackContainer = findViewById(R.id.btn_back_container)
        btnMenuContainer = findViewById(R.id.btn_menu_container)
        txtTeacherName = findViewById(R.id.txt_teacher_name)
        txtSpecialty = findViewById(R.id.txt_specialty)
        txtFollowers = findViewById(R.id.txt_followers)
        txtSeguindo = findViewById(R.id.seguindo)
        btnFollow = findViewById(R.id.btn_follow)
        progressBar = findViewById(R.id.bar)
        layoutInfoEscola = findViewById(R.id.layoutInfoEscola)
        ivIconeEscola = findViewById(R.id.ivIconeEscola)
        tvPapelPrincipal = findViewById(R.id.tvPapelPrincipal)
        tvNomeEscola = findViewById(R.id.tvNomeEscola)
        tvSemEscola = findViewById(R.id.tvSemEscola)
        header = findViewById(R.id.header)
        imgHeaderProfile = findViewById(R.id.img_header_profile)
        txtHeaderName = findViewById(R.id.txt_header_name)
        scrollView = findViewById(R.id.scroll_view)

        tabDestaques = findViewById(R.id.tab_destaques)
        tabMateriais = findViewById(R.id.tab_materiais)
        indicatorDestaques = findViewById(R.id.indicator_destaques)
        indicatorMateriais = findViewById(R.id.indicator_materiais)
        txtTabDestaques = findViewById(R.id.txt_tab_destaques)
        txtTabMateriais = findViewById(R.id.txt_tab_materiais)

        contentDestaques = findViewById(R.id.content_destaques)
        recyclerViewContent = findViewById(R.id.recycler_view_content)

        recyclerViewProfessores = findViewById(R.id.recycler_view_professores_horizontal)
        recyclerViewMateriaisHorizontal = findViewById(R.id.recycler_view_materiais_horizontal)

        clearStaticTexts()
        setupRecyclerViewsHorizontais()
        setupScrollListener()
    }

    private fun clearStaticTexts() {
        txtTeacherName.text = "Carregando..."
        // Header mostra sempre PERFIL enquanto não colapsa
        txtHeaderName.text = "PERFIL"
        txtHeaderName.visibility = View.VISIBLE
        txtHeaderName.alpha = 1f
        txtHeaderName.translationX = 0f

        txtSpecialty.text = "Carregando informações..."
        txtFollowers.text = "0 seguidores"
        txtSeguindo.text = "0 seguindo"

        findViewById<ImageView>(R.id.img_teacher)?.setImageResource(R.drawable.ic_person)
        imgHeaderProfile.setImageResource(R.drawable.ic_person)
    }

    private fun setupRecyclerViewsHorizontais() {
        recyclerViewProfessores.apply {
            layoutManager = LinearLayoutManager(
                this@PerfilActivity,
                LinearLayoutManager.HORIZONTAL,
                false
            )
            setHasFixedSize(true)
        }

        recyclerViewMateriaisHorizontal.apply {
            layoutManager = LinearLayoutManager(
                this@PerfilActivity,
                LinearLayoutManager.HORIZONTAL,
                false
            )
            setHasFixedSize(true)
        }
    }

    private fun loadProfessores() {
        android.util.Log.d("PerfilActivity", "Carregando professores do Firestore")

        firestore.collection("users")
            .limit(5)
            .get()
            .addOnSuccessListener { documents ->
                professoresList.clear()

                for (document in documents) {
                    try {
                        val id = document.id
                        val name = document.getString("name") ?: "Sem nome"
                        val specialty = document.getString("specialty") ?: "Sem especialidade"
                        val photoUrl = document.getString("photoUrl") ?: ""
                        val followersCount = document.getLong("followersCount")?.toInt() ?: 0

                        val professor = Professor(
                            id = id,
                            name = name,
                            specialty = specialty,
                            photoUrl = photoUrl,
                            followersCount = followersCount
                        )

                        professoresList.add(professor)
                    } catch (e: Exception) {
                        android.util.Log.e("PerfilActivity", "Erro ao processar professor: ${e.message}")
                    }
                }

                updateProfessoresRecyclerView()
            }
            .addOnFailureListener { e ->
                android.util.Log.e("PerfilActivity", "Erro ao carregar professores: ${e.message}")
                Toast.makeText(this, getString(R.string.erro_ao_carregar_professores), Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateProfessoresRecyclerView() {
        if (professoresList.isEmpty()) return

        val currentUserId = auth.currentUser?.uid

        val adapter = ProfessorAdapter(professoresList) { professor ->
            when {
                professor.id == currentUserId -> {
                    Toast.makeText(this, getString(R.string.este_e_o_seu_perfil), Toast.LENGTH_SHORT).show()
                }
                professor.id == userId -> {
                    Toast.makeText(this, getString(R.string.voce_ja_esta_visualizando_este_perfil), Toast.LENGTH_SHORT).show()
                }
                else -> {
                    val intent = Intent(this, AmigoActivity::class.java)
                    intent.putExtra("AMIGO_ID", professor.id)
                    startActivity(intent)
                }
            }
        }

        recyclerViewProfessores.adapter = adapter
    }

    private fun loadMateriaisRecentes() {
        val profileUserId = userId ?: return

        val userPublicacoesRef = database.getReference("userPublicacoes")
            .child(profileUserId)
            .limitToLast(4)

        userPublicacoesRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val materiaisRecentes = mutableListOf<Publicacao>()

                for (childSnapshot in snapshot.children) {
                    try {
                        val id = childSnapshot.key ?: ""
                        val titulo = childSnapshot.child("titulo").getValue(String::class.java)
                            ?: childSnapshot.child("descricao").getValue(String::class.java)
                            ?: "Sem título"
                        val descricao = childSnapshot.child("descricao").getValue(String::class.java) ?: ""
                        val imageUrl = childSnapshot.child("imageUrl").getValue(String::class.java)
                        val documentUrl = childSnapshot.child("documentUrl").getValue(String::class.java)
                        val documentName = childSnapshot.child("documentName").getValue(String::class.java)
                        val timestamp = childSnapshot.child("timestamp").getValue(Long::class.java) ?: 0L
                        val tipo = childSnapshot.child("tipo").getValue(String::class.java) ?: "material"
                        val materia = childSnapshot.child("materia").getValue(String::class.java) ?: ""

                        val publicacao = Publicacao(
                            id = id,
                            titulo = titulo,
                            descricao = descricao,
                            imageUrl = imageUrl,
                            documentUrl = documentUrl,
                            documentName = documentName,
                            timestamp = timestamp,
                            tipo = tipo,
                            materia = materia
                        )
                        materiaisRecentes.add(publicacao)
                    } catch (e: Exception) {
                        android.util.Log.e("PerfilActivity", "Erro ao processar material: ${e.message}")
                    }
                }

                materiaisRecentes.sortByDescending { it.timestamp }
                updateMateriaisRecyclerView(materiaisRecentes)
            }

            override fun onCancelled(error: DatabaseError) {
                android.util.Log.e("PerfilActivity", "Erro ao carregar materiais recentes: ${error.message}")
            }
        })
    }

    private fun updateMateriaisRecyclerView(materiais: List<Publicacao>) {
        if (materiais.isEmpty()) return

        val adapter = MaterialAdapter(materiais) { publicacao ->
            Toast.makeText(this, "Clicou em: ${publicacao.titulo}", Toast.LENGTH_SHORT).show()
        }

        recyclerViewMateriaisHorizontal.adapter = adapter
    }

    private fun setupClickListeners() {
        btnBackContainer.setOnClickListener { finish() }
        btnMenuContainer.setOnClickListener { showMenuOptions() }
        btnFollow.setOnClickListener {
            startActivity(Intent(this, TodosProfessoresActivity::class.java))
        }
    }

    private fun setupTabs() {
        tabDestaques.setOnClickListener { switchTab(TabType.DESTAQUES) }
        tabMateriais.setOnClickListener { switchTab(TabType.MATERIAIS) }
    }

    private fun switchTab(tab: TabType) {
        currentTab = tab

        txtTabDestaques.setTextColor(ContextCompat.getColor(this, R.color.color_text_secondary))
        txtTabMateriais.setTextColor(ContextCompat.getColor(this, R.color.color_text_secondary))
        indicatorDestaques.visibility = View.GONE
        indicatorMateriais.visibility = View.GONE

        when (tab) {
            TabType.DESTAQUES -> {
                txtTabDestaques.setTextColor(ContextCompat.getColor(this, R.color.color_text))
                indicatorDestaques.visibility = View.VISIBLE
                showDestaquesContent()
            }
            TabType.MATERIAIS -> {
                txtTabMateriais.setTextColor(ContextCompat.getColor(this, R.color.color_text))
                indicatorMateriais.visibility = View.VISIBLE
                loadAndShowPublicacoes()
            }
        }
    }

    private fun showDestaquesContent() {
        contentDestaques.visibility = View.VISIBLE
        recyclerViewContent.visibility = View.GONE
        cleanupPublicacoesListener()
    }

    private fun loadAndShowPublicacoes() {
        val profileUserId = userId

        if (profileUserId == null) {
            Toast.makeText(this, getString(R.string.erro_ao_carregar_publicacoes), Toast.LENGTH_SHORT).show()
            return
        }

        contentDestaques.visibility = View.GONE
        recyclerViewContent.visibility = View.VISIBLE
        showLoading(true)

        cleanupPublicacoesListener()

        val userPublicacoesRef = database.getReference("userPublicacoes").child(profileUserId)

        publicacoesListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                showLoading(false)
                publicacoesList.clear()

                for (childSnapshot in snapshot.children) {
                    try {
                        val id = childSnapshot.key ?: ""
                        val titulo = childSnapshot.child("titulo").getValue(String::class.java)
                            ?: childSnapshot.child("descricao").getValue(String::class.java)
                            ?: "Sem título"
                        val descricao = childSnapshot.child("descricao").getValue(String::class.java) ?: ""
                        val imageUrl = childSnapshot.child("imageUrl").getValue(String::class.java)
                        val documentUrl = childSnapshot.child("documentUrl").getValue(String::class.java)
                        val documentName = childSnapshot.child("documentName").getValue(String::class.java)
                        val timestamp = childSnapshot.child("timestamp").getValue(Long::class.java) ?: 0L
                        val tipo = childSnapshot.child("tipo").getValue(String::class.java) ?: "material"
                        val materia = childSnapshot.child("materia").getValue(String::class.java) ?: ""

                        val publicacao = Publicacao(
                            id = id,
                            titulo = titulo,
                            descricao = descricao,
                            imageUrl = imageUrl,
                            documentUrl = documentUrl,
                            documentName = documentName,
                            timestamp = timestamp,
                            tipo = tipo,
                            materia = materia
                        )
                        publicacoesList.add(publicacao)
                    } catch (e: Exception) {
                        android.util.Log.e("PerfilActivity", "Erro ao processar publicação: ${e.message}")
                    }
                }

                publicacoesList.sortByDescending { it.timestamp }
                showMateriaisGrid()
            }

            override fun onCancelled(error: DatabaseError) {
                showLoading(false)
                Toast.makeText(
                    this@PerfilActivity,
                    "Erro ao carregar publicações: ${error.message}",
                    Toast.LENGTH_SHORT
                ).show()
                showMateriaisGrid()
            }
        }

        userPublicacoesRef.addValueEventListener(publicacoesListener!!)
    }

    private fun showMateriaisGrid() {
        contentDestaques.visibility = View.GONE
        recyclerViewContent.visibility = View.VISIBLE

        if (publicacoesList.isEmpty()) {
            showEmptyState("Nenhuma publicação disponível")
            return
        }

        val materiais = publicacoesList.map { pub ->
            GridItem(
                title = pub.titulo,
                subtitle = if (pub.materia.isNotEmpty()) "${pub.materia} • ${formatTimestamp(pub.timestamp)}"
                else formatTimestamp(pub.timestamp),
                imageRes = R.drawable.material_math_book,
                imageUrl = pub.imageUrl,
                documentUrl = pub.documentUrl,
                documentName = pub.documentName
            )
        }

        setupRecyclerView(materiais, 2)
    }

    private fun setupRecyclerView(items: List<GridItem>, spanCount: Int) {
        recyclerViewContent.layoutManager = GridLayoutManager(this, spanCount)
        val adapter = GridAdapter(items) { item ->
            onGridItemClick(item)
        }
        recyclerViewContent.adapter = adapter
    }

    private fun onGridItemClick(item: GridItem) {
        Toast.makeText(this, getString(R.string.funcao_ainda_nao_disponivel), Toast.LENGTH_SHORT).show()
    }

    private fun showEmptyState(message: String) {
        recyclerViewContent.adapter = null
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun loadTeacherData() {
        if (userId == null) {
            Toast.makeText(this, getString(R.string.erro_ao_carregar_perfil), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        showLoading(true)

        firestore.collection("users").document(userId!!)
            .get()
            .addOnSuccessListener { document ->
                showLoading(false)

                if (document.exists()) {
                    teacherName     = document.getString("name")      ?: "Nome não disponível"
                    teacherEmail    = document.getString("email")     ?: ""
                    teacherSpecialty = document.getString("specialty") ?: "Especialidade não definida"
                    val photoUrl    = document.getString("photoUrl")  ?: ""

                    countFollowersAndFollowing()

                    txtTeacherName.text = teacherName
                    txtSpecialty.text   = teacherSpecialty

                    val imgTeacher = findViewById<ImageView>(R.id.img_teacher)

                    if (photoUrl.isNotEmpty()) {
                        Picasso.get().load(photoUrl).into(imgTeacher)
                        Picasso.get().load(photoUrl).into(imgHeaderProfile)
                    } else {
                        imgTeacher.setImageResource(R.drawable.ic_person)
                        imgHeaderProfile.setImageResource(R.drawable.ic_person)
                    }

                    saveToCache()
                    checkIfFollowing()

                    // Verifica estado PRO
                    if (teacherEmail.isNotBlank()) {
                        ProStatusChecker.isPro(teacherEmail) { isPro ->
                            runOnUiThread {
                                val proBadge    = findViewById<TextView>(R.id.pro_badge)
                                val frameBorder = findViewById<FrameLayout>(R.id.frame_profile_border)
                                proBadge?.visibility = if (isPro) View.VISIBLE else View.GONE
                                if (isPro) {
                                    frameBorder?.setBackgroundResource(R.drawable.border_gradient)
                                } else {
                                    frameBorder?.setBackgroundResource(android.R.color.transparent)
                                }
                            }
                        }
                    } else {
                        findViewById<TextView>(R.id.pro_badge)?.visibility = View.GONE
                        findViewById<FrameLayout>(R.id.frame_profile_border)
                            ?.setBackgroundResource(android.R.color.transparent)
                    }

                } else {
                    createBasicProfileIfNeeded()
                }
            }
            .addOnFailureListener { e ->
                showLoading(false)
                Toast.makeText(this, "Erro: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }
    private fun countFollowersAndFollowing() {
        val userRef = database.getReference("users").child(userId!!)

        userRef.child("followers").get().addOnSuccessListener { followersSnapshot ->
            val realFollowersCount = followersSnapshot.childrenCount.toInt()
            followersCount = realFollowersCount
            updateFollowersDisplay()

            firestore.collection("users").document(userId!!)
                .update("followersCount", realFollowersCount)
        }

        userRef.child("following").get().addOnSuccessListener { followingSnapshot ->
            val realFollowingCount = followingSnapshot.childrenCount.toInt()
            followingCount = realFollowingCount
            updateFollowingDisplay()

            firestore.collection("users").document(userId!!)
                .update("followingCount", realFollowingCount)

            saveToCache()
        }
    }

    private fun createBasicProfileIfNeeded() {
        val currentUser = auth.currentUser

        if (currentUser == null || currentUser.uid != userId) {
            Toast.makeText(this, getString(R.string.perfil_nao_encontrado), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val basicProfile = hashMapOf(
            "name" to (currentUser.displayName ?: "Usuário"),
            "email" to (currentUser.email ?: ""),
            "specialty" to "Não definida",
            "about" to "",
            "photoUrl" to (currentUser.photoUrl?.toString() ?: ""),
            "followersCount" to 0,
            "followingCount" to 0,
            "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )

        showLoading(true)

        firestore.collection("users")
            .document(userId!!)
            .set(basicProfile)
            .addOnSuccessListener {
                Toast.makeText(this, getString(R.string.perfil_criado_complete_suas_informacoes), Toast.LENGTH_LONG).show()
                loadTeacherData()
            }
            .addOnFailureListener { e ->
                showLoading(false)
                Toast.makeText(this, "Erro ao criar perfil: ${e.message}", Toast.LENGTH_SHORT).show()
                finish()
            }
    }

    private fun checkIfFollowing() {
        val currentUserId = auth.currentUser?.uid ?: return

        if (currentUserId == userId) {
            btnFollow.visibility = View.VISIBLE
            return
        }

        cleanupFollowingListener()

        val followingRef = database.getReference("users")
            .child(currentUserId)
            .child("following")
            .child(userId!!)

        followingListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                isFollowing = snapshot.exists()
                updateFollowButton()
            }

            override fun onCancelled(error: DatabaseError) {
                android.util.Log.e("PerfilActivity", "Erro ao verificar following: ${error.message}")
            }
        }

        followingRef.addValueEventListener(followingListener!!)
    }

    private fun showLoading(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun setupScrollListener() {
        scrollView.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            val threshold = 200

            if (scrollY > threshold && !isHeaderCollapsed) {
                animateHeaderCollapse()
                isHeaderCollapsed = true
            } else if (scrollY <= threshold && isHeaderCollapsed) {
                animateHeaderExpand()
                isHeaderCollapsed = false
            }
        }
    }

    private fun animateHeaderCollapse() {
        btnBackContainer.animate()
            .alpha(0f)
            .setDuration(200)
            .withEndAction { btnBackContainer.visibility = View.INVISIBLE }
            .start()

        imgHeaderProfile.apply {
            visibility = View.VISIBLE
            alpha = 0f
            scaleX = 0.8f
            scaleY = 0.8f
            animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200).start()
        }

        // Troca "PERFIL" pelo nome real quando colapsa
        txtHeaderName.apply {
            text = if (teacherName.isNotEmpty()) teacherName else "PERFIL"
            visibility = View.VISIBLE
            alpha = 0f
            translationX = -20f
            animate().alpha(1f).translationX(0f).setDuration(200).start()
        }

        header.animate().translationZ(dpToPx(8f)).setDuration(200).start()
    }

    private fun animateHeaderExpand() {
        btnBackContainer.apply {
            visibility = View.VISIBLE
            alpha = 0f
            animate().alpha(1f).setDuration(200).start()
        }

        imgHeaderProfile.animate()
            .alpha(0f)
            .scaleX(0.8f)
            .scaleY(0.8f)
            .setDuration(200)
            .withEndAction { imgHeaderProfile.visibility = View.INVISIBLE }
            .start()

        // Volta para "PERFIL" ao expandir — não esconde
        txtHeaderName.animate()
            .alpha(0f)
            .translationX(-20f)
            .setDuration(200)
            .withEndAction {
                txtHeaderName.text = "PERFIL"
                txtHeaderName.alpha = 1f
                txtHeaderName.translationX = 0f
                txtHeaderName.visibility = View.VISIBLE
            }
            .start()

        header.animate().translationZ(dpToPx(2f)).setDuration(200).start()
    }

    private fun dpToPx(dp: Float): Float {
        return dp * resources.displayMetrics.density
    }

    private fun toggleFollowStatus() {
        val currentUserId = auth.currentUser?.uid ?: return
        if (isFollowing) unfollowUser(currentUserId) else followUser(currentUserId)
    }

    private fun followUser(currentUserId: String) {
        val updates = hashMapOf<String, Any>(
            "users/$currentUserId/following/$userId" to true,
            "users/$userId/followers/$currentUserId" to true
        )

        database.reference.updateChildren(updates)
            .addOnSuccessListener {
                countFollowersAndFollowing()
                isFollowing = true
                updateFollowButton()
                Toast.makeText(this, "Você está seguindo $teacherName", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao seguir: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun unfollowUser(currentUserId: String) {
        database.reference.child("users").child(currentUserId)
            .child("following").child(userId!!).removeValue()

        database.reference.child("users").child(userId!!)
            .child("followers").child(currentUserId).removeValue()
            .addOnSuccessListener {
                countFollowersAndFollowing()
                isFollowing = false
                updateFollowButton()
                Toast.makeText(this, "Você deixou de seguir $teacherName", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao deixar de seguir: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateFollowButton() {
        if (isFollowing) {
            btnFollow.text = "Seguindo"
            btnFollow.setBackgroundResource(R.drawable.bg_follow_added)
        } else {
            btnFollow.text = "Seguir"
            btnFollow.setBackgroundResource(R.drawable.bg_follow)
        }
    }

    private fun updateFollowersDisplay() {
        txtFollowers.text = formatFollowersCount(followersCount)
    }

    private fun updateFollowingDisplay() {
        txtSeguindo.text = formatFollowingCount(followingCount)
    }

    private fun formatFollowersCount(count: Int): String {
        return when {
            count >= 1000000 -> String.format("%.1fM seguidores", count / 1000000.0)
            count >= 1000 -> String.format("%.1fK seguidores", count / 1000.0)
            count == 1 -> "1"
            else -> "$count"
        }
    }

    private fun formatFollowingCount(count: Int): String {
        return when {
            count >= 1000000 -> String.format("%.1fM seguindo", count / 1000000.0)
            count >= 1000 -> String.format("%.1fK seguindo", count / 1000.0)
            else -> "$count"
        }
    }

    private fun formatTimestamp(timestamp: Long): String {
        if (timestamp == 0L) return "Recente"

        val now = System.currentTimeMillis()
        val diff = now - timestamp

        val seconds = diff / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24
        val weeks = days / 7
        val months = days / 30

        return when {
            months > 0 -> "${months}m atrás"
            weeks > 0 -> "${weeks}sem atrás"
            days > 0 -> "${days}d atrás"
            hours > 0 -> "${hours}h atrás"
            minutes > 0 -> "${minutes}min atrás"
            else -> "Agora"
        }
    }

    private fun showMenuOptions() {
        val currentUserId = auth.currentUser?.uid

        val options = if (currentUserId == userId) {
            arrayOf("Editar Perfil", "Configurações")
        } else {
            arrayOf("Compartilhar Perfil", "Reportar", "Bloquear")
        }

        val builder = androidx.appcompat.app.AlertDialog.Builder(this)
        builder.setTitle("Opções")
        builder.setItems(options) { dialog, which ->
            if (currentUserId == userId) {
                when (which) {
                    0 -> editProfile()
                    1 -> openSettings()
                }
            } else {
                when (which) {
                    0 -> shareProfile()
                    1 -> reportProfile()
                    2 -> blockProfile()
                }
            }
        }
        builder.show()
    }

    private fun editProfile() {
        Toast.makeText(this, getString(R.string.editar_perfil), Toast.LENGTH_SHORT).show()
    }

    private fun openSettings() {
        Toast.makeText(this, "Configurações", Toast.LENGTH_SHORT).show()
    }

    private fun shareProfile() {
        val professorName = if (teacherName.isNotEmpty()) {
            teacherName
        } else {
            txtTeacherName.text.toString().replace("@Prof: ", "")
        }

        val shareText = "Confira o perfil de $professorName no Caderneta!"
        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, shareText)
            type = "text/plain"
        }
        startActivity(Intent.createChooser(shareIntent, "Compartilhar perfil"))
    }

    private fun reportProfile() {
        val builder = androidx.appcompat.app.AlertDialog.Builder(this)
        builder.setTitle(getString(R.string.reportar_perfil))
        builder.setMessage(getString(R.string.tem_certeza_que_deseja_reportar_este_perfil))
        builder.setPositiveButton("Sim") { _, _ ->
            Toast.makeText(this, getString(R.string.perfil_reportado), Toast.LENGTH_SHORT).show()
        }
        builder.setNegativeButton("Cancelar", null)
        builder.show()
    }

    private fun blockProfile() {
        val builder = androidx.appcompat.app.AlertDialog.Builder(this)
        builder.setTitle(getString(R.string.bloquear_usuario))
        builder.setMessage("Tem certeza que deseja bloquear $teacherName?")
        builder.setPositiveButton("Bloquear") { _, _ ->
            Toast.makeText(this, "$teacherName foi bloqueado", Toast.LENGTH_SHORT).show()
            finish()
        }
        builder.setNegativeButton("Cancelar", null)
        builder.show()
    }

    private fun cleanupPublicacoesListener() {
        publicacoesListener?.let {
            userId?.let { uid ->
                database.getReference("userPublicacoes")
                    .child(uid)
                    .removeEventListener(it)
            }
            publicacoesListener = null
        }
    }

    private fun cleanupFollowingListener() {
        followingListener?.let {
            val currentUserId = auth.currentUser?.uid
            if (currentUserId != null && userId != null) {
                database.getReference("users")
                    .child(currentUserId)
                    .child("following")
                    .child(userId!!)
                    .removeEventListener(it)
            }
            followingListener = null
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanupPublicacoesListener()
        cleanupFollowingListener()
    }

    override fun onResume() {
        super.onResume()
        reloadProfilePhoto()
        reloadFollowCounts()
        diasManager.sincronizarComFirebase()
    }

    private fun reloadFollowCounts() {
        userId?.let { uid ->
            val userRef = database.getReference("users").child(uid)

            userRef.child("followers").get().addOnSuccessListener { followersSnapshot ->
                val realFollowersCount = followersSnapshot.childrenCount.toInt()
                if (realFollowersCount != followersCount) {
                    followersCount = realFollowersCount
                    updateFollowersDisplay()
                    firestore.collection("users").document(uid)
                        .update("followersCount", realFollowersCount)
                }
            }

            userRef.child("following").get().addOnSuccessListener { followingSnapshot ->
                val realFollowingCount = followingSnapshot.childrenCount.toInt()
                if (realFollowingCount != followingCount) {
                    followingCount = realFollowingCount
                    updateFollowingDisplay()
                    firestore.collection("users").document(uid)
                        .update("followingCount", realFollowingCount)
                }
                saveToCache()
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        super.onBackPressed()
        finish()
    }

    private fun reloadProfilePhoto() {
        val cachedPhoto = prefs.getString("teacher_photo", "")

        if (!cachedPhoto.isNullOrEmpty()) {
            teacherPhotoUrl = cachedPhoto
            loadProfileImage(teacherPhotoUrl)
        }

        userId?.let { uid ->
            firestore.collection("users").document(uid)
                .get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        val photoUrl = document.getString("photoUrl") ?: ""
                        if (photoUrl.isNotEmpty() && photoUrl != teacherPhotoUrl) {
                            teacherPhotoUrl = photoUrl
                            prefs.edit().putString("teacher_photo", photoUrl).apply()
                            loadProfileImage(photoUrl)
                        }
                    }
                }
        }
    }

    private fun loadProfileImage(photoUrl: String) {
        if (photoUrl.isEmpty()) return

        val imgTeacher = findViewById<ShapeableImageView>(R.id.img_teacher)

        Picasso.get().cancelRequest(imgTeacher)
        Picasso.get().cancelRequest(imgHeaderProfile)

        Picasso.get()
            .load(photoUrl)
            .networkPolicy(com.squareup.picasso.NetworkPolicy.NO_CACHE)
            .memoryPolicy(com.squareup.picasso.MemoryPolicy.NO_CACHE)
            .into(imgTeacher, object : com.squareup.picasso.Callback {
                override fun onSuccess() {}
                override fun onError(e: Exception?) {
                    imgTeacher.setImageResource(R.drawable.ic_person)
                }
            })

        Picasso.get()
            .load(teacherPhotoUrl)
            .placeholder(R.drawable.ic_person)
            .error(R.drawable.ic_person)
            .into(imgHeaderProfile, object : com.squareup.picasso.Callback {
                override fun onSuccess() {}
                override fun onError(e: Exception?) {
                    imgHeaderProfile.setImageResource(R.drawable.ic_person)
                }
            })
    }

    private fun carregarDadosEscola() {
        lifecycleScope.launch {
            try {
                val resultado = perfilManager.obterDadosParaExibicao()

                if (resultado.isSuccess) {
                    val dados = resultado.getOrThrow()
                    exibirDadosEscola(dados)
                } else {
                    layoutInfoEscola.visibility = View.GONE
                }

            } catch (e: Exception) {
                Toast.makeText(
                    this@PerfilActivity,
                    "Erro ao carregar dados da escola",
                    Toast.LENGTH_SHORT
                ).show()
                layoutInfoEscola.visibility = View.GONE
            }
        }
    }

    private fun exibirDadosEscola(dados: EscolaPerfilManager.DadosExibicaoPerfil) {
        layoutInfoEscola.visibility = View.VISIBLE

        if (!dados.temEscola) {
            ivIconeEscola.visibility = View.GONE
            tvPapelPrincipal.visibility = View.GONE
            tvNomeEscola.visibility = View.GONE
            dividerTurmas.visibility = View.GONE
            tvTurmasInfo.visibility = View.GONE
            tvSemEscola.visibility = View.VISIBLE
            tvSemEscola.text = dados.mensagem
            return
        }

        ivIconeEscola.visibility = View.VISIBLE
        tvPapelPrincipal.visibility = View.VISIBLE
        tvNomeEscola.visibility = View.VISIBLE
        tvSemEscola.visibility = View.GONE

        val icone = when {
            dados.isPedagogico -> R.drawable.dae
            dados.isCoordenador -> R.drawable.coordenador
            dados.isProfessor -> R.drawable.profer
            else -> R.drawable.ic_school
        }
        ivIconeEscola.setImageResource(icone)

        tvPapelPrincipal.text = dados.papelPrincipal
        tvNomeEscola.text = dados.escolaNome

        if (dados.quantidadeTurmas > 0 && dados.informacoesCompletas.isNotEmpty()) {
            dividerTurmas.visibility = View.VISIBLE
            tvTurmasInfo.visibility = View.VISIBLE
            tvTurmasInfo.text = dados.informacoesCompletas
        } else {
            dividerTurmas.visibility = View.GONE
            tvTurmasInfo.visibility = View.GONE
        }
    }
}



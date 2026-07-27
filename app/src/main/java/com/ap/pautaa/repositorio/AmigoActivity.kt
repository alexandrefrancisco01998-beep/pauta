package com.ap.pautaa.repositorio

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.doOnPreDraw
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.GridAdapter
import com.ap.pautaa.MainActivityHelper
import com.ap.pautaa.R
import com.ap.pautaa.configuracoes.BaseActivity
import com.ap.pautaa.grid.ProfileLinkManager

import com.ap.pautaa.perfil.bottomsheets.InteracaoCard
import com.ap.pautaa.pro.ProStatusChecker
import com.ap.pautaa.seguir.VerSeguidoresActivity
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.squareup.picasso.Picasso
import com.ap.pautaa.perfil.bottomsheets.abrirCardInteracaoExemplo
class AmigoActivity : BaseActivity() {

    // ========== VIEWS ==========
    private lateinit var btnBackContainer: View
    private lateinit var btnMenuContainer: View
    private lateinit var txtTeacherName: TextView
    private lateinit var txtSpecialty: TextView
    private lateinit var txtAbout: TextView
    private lateinit var txtFollowers: TextView
    private lateinit var txtSeguindo: TextView
    private var teacherName = ""
    private lateinit var progressBar: ProgressBar
    private lateinit var imgTeacher: ShapeableImageView
    private lateinit var imgHeaderProfile: ShapeableImageView
    private lateinit var txtHeaderName: TextView
    private lateinit var scrollView: androidx.core.widget.NestedScrollView
    private lateinit var header: View
    private lateinit var tabDestaques: View
    private lateinit var tabAulas: View
    private lateinit var tabMateriais: View
    private lateinit var indicatorDestaques: View
    private lateinit var indicatorAulas: View
    private lateinit var indicatorMateriais: View
    private lateinit var txtTabDestaques: TextView
    private lateinit var txtTabAulas: TextView
    private lateinit var txtTabMateriais: TextView
    private lateinit var contentDestaques: View
    private lateinit var recyclerViewContent: RecyclerView
    private lateinit var recyclerViewProfessores: RecyclerView
    private lateinit var recyclerViewMateriaisHorizontal: RecyclerView
    private var isFollowing = false
    private lateinit var btnFollow: AppCompatButton

    // ========== FIREBASE ==========
    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase
    private lateinit var firestore: FirebaseFirestore

    // ========== DADOS ==========
    private var amigoId: String? = null
    private var followersCount = 0
    private var followingCount = 0
    private var currentTab = TabType.DESTAQUES
    private var isHeaderCollapsed = false
    private val publicacoesList = mutableListOf<Publicacao>()
    private var publicacoesListener: ValueEventListener? = null
    private var followingListener: ValueEventListener? = null
    private var sharedTransitionName: String? = null
    private val transitionResumed = java.util.concurrent.atomic.AtomicBoolean(false)

    enum class TabType {
        DESTAQUES, AULAS, MATERIAIS
    }

    // ========== LIFECYCLE ==========
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.amigo)

        // Shared element transition: se veio da lista com uma foto pra "voar",
        // adia a entrada até a imagem real carregar (evita piscar no lugar errado)
        sharedTransitionName = intent.getStringExtra("TRANSITION_NAME")
        if (sharedTransitionName != null) {
            postponeEnterTransition()
            // Timeout de segurança — se o Picasso travar/falhar sem disparar callback
            android.os.Handler(mainLooper).postDelayed({ resumeTransitionIfNeeded() }, 400)
        }

        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightMode()

        // Inicialização
        findViewById<ImageView>(R.id.caneta).visibility = View.GONE
        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()
        firestore = FirebaseFirestore.getInstance()


        amigoId = intent.getStringExtra("AMIGO_ID")
        if (amigoId == null) {
            Toast.makeText(this, getString(R.string.erro_ao_carregar_perfil), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        android.util.Log.d("AmigoActivity", "Carregando perfil: $amigoId | Online: ${temInternet()}")

        // Setup
        initViews()
        sharedTransitionName?.let { ViewCompat.setTransitionName(imgTeacher, it) }

        // ADICIONAR AQUI ”9Ð5
        setExitSharedElementCallback(object : android.app.SharedElementCallback() {
            override fun onMapSharedElements(
                names: MutableList<String>,
                sharedElements: MutableMap<String, View>
            ) {
                if (names.isEmpty()) return
                val name = names[0]

                if (isHeaderCollapsed) {
                    // Header colapsado ¡ú a foto pequena ¨¦ quem est¨¢ vis¨ªvel de verdade
                    ViewCompat.setTransitionName(imgHeaderProfile, name)
                    ViewCompat.setTransitionName(imgTeacher, null)
                    sharedElements[name] = imgHeaderProfile
                } else {
                    ViewCompat.setTransitionName(imgTeacher, name)
                    ViewCompat.setTransitionName(imgHeaderProfile, null)
                    sharedElements[name] = imgTeacher
                }
            }
        })

        setupClickListeners()
        setupTabs()
        setupScrollListener()
        setupRecyclerViewsHorizontais()

        //  CARREGA OFFLINE FIRST
        loadAmigoData()
        checkIfFollowing()
        loadMateriaisRecentes()

        // Cliques
        findViewById<LinearLayout>(R.id.seguidiress).setOnClickListener {
            val intent = Intent(this, VerSeguidoresActivity::class.java)
            intent.putExtra("USER_ID", amigoId)
            intent.putExtra("USER_NAME", teacherName)
            intent.putExtra("INITIAL_TAB", 0)
            startActivity(intent)
        }

        findViewById<LinearLayout>(R.id.seguidiresss).setOnClickListener {
            val intent = Intent(this, VerSeguidoresActivity::class.java)
            intent.putExtra("USER_ID", amigoId)
            intent.putExtra("USER_NAME", teacherName)
            intent.putExtra("INITIAL_TAB", 1)
            startActivity(intent)
        }

        findViewById<ImageButton>(R.id.btnShare).setOnClickListener {
            mostrarOpcoesCompartilhamento()
        }



    }

    // ========== VERIFICAÇÃO DE INTERNET ==========
    private fun resumeTransitionIfNeeded() {
        if (transitionResumed.compareAndSet(false, true)) {
            startPostponedEnterTransition()
        }
    }

    private fun temInternet(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    // ========== CARREGAMENTO DE DADOS ==========

    private fun loadAmigoData() {
        showLoading(true)

        val fonte = if (temInternet()) Source.SERVER else Source.CACHE

        android.util.Log.d("AmigoActivity", "Carregando de: ${if (fonte == Source.CACHE) "CACHE" else "SERVIDOR"}")

        firestore.collection("users").document(amigoId!!)
            .get(fonte)
            .addOnSuccessListener { document ->
                showLoading(false)

                if (document.exists()) {
                    teacherName = document.getString("name") ?: "Nome n0Š0o dispon¨ªvel"
                    val specialty = document.getString("specialty") ?: "Especialidade n0Š0o definida"
                    val about = document.getString("about") ?: "Nenhuma informa0Š40Š0o dispon¨ªvel"
                    val photoUrl = document.getString("photoUrl") ?: ""

                    countFollowersAndFollowing()

                    txtTeacherName.text = teacherName
                    txtHeaderName.text = teacherName
                    txtSpecialty.text = specialty
                    txtAbout.text = about

                    if (photoUrl.isNotEmpty()) {
                        Picasso.get()
                            .load(photoUrl)
                            .placeholder(R.drawable.ic_person)
                            .error(R.drawable.ic_person)
                            .into(imgTeacher, object : com.squareup.picasso.Callback {
                                override fun onSuccess() {
                                    imgTeacher.doOnPreDraw { resumeTransitionIfNeeded() }
                                }
                                override fun onError(e: Exception?) {
                                    imgTeacher.doOnPreDraw { resumeTransitionIfNeeded() }
                                }
                            })

                        Picasso.get()
                            .load(photoUrl)
                            .placeholder(R.drawable.ic_person)
                            .error(R.drawable.ic_person)
                            .into(imgHeaderProfile)
                    } else {
                        imgTeacher.setImageResource(R.drawable.ic_person)
                        imgHeaderProfile.setImageResource(R.drawable.ic_person)
                        imgTeacher.doOnPreDraw { resumeTransitionIfNeeded() }
                    }

                    // Verifica estado PRO pelo UID
                    ProStatusChecker.isPro(amigoId!!) { isPro ->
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

                    android.util.Log.d("AmigoActivity", "Perfil carregado do ${if (fonte == Source.CACHE) "cache" else "servidor"}")
                } else {
                    Toast.makeText(this, getString(R.string.perfil_nao_encontrado), Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .addOnFailureListener { e ->
                showLoading(false)
                android.util.Log.e("AmigoActivity", "Erro ao carregar: ${e.message}")

                if (fonte == Source.SERVER) {
                    loadAmigoDataFromCache()
                } else {
                    Toast.makeText(this, getString(R.string.dados_nao_disponiveis_offline), Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
    }

    private fun loadAmigoDataFromCache() {
        firestore.collection("users").document(amigoId!!)
            .get(Source.CACHE)
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    teacherName = document.getString("name") ?: "Nome n0Š0o dispon¨ªvel"
                    val specialty = document.getString("specialty") ?: "Especialidade n0Š0o definida"
                    val about = document.getString("about") ?: "Nenhuma informa0Š40Š0o dispon¨ªvel"
                    val photoUrl = document.getString("photoUrl") ?: ""

                    txtTeacherName.text = teacherName
                    txtHeaderName.text = teacherName
                    txtSpecialty.text = specialty
                    txtAbout.text = about

                    if (photoUrl.isNotEmpty()) {
                        Picasso.get()
                            .load(photoUrl)
                            .placeholder(R.drawable.ic_person)
                            .error(R.drawable.ic_person)
                            .into(imgTeacher, object : com.squareup.picasso.Callback {
                                override fun onSuccess() {
                                    imgTeacher.doOnPreDraw { resumeTransitionIfNeeded() }
                                }
                                override fun onError(e: Exception?) {
                                    imgTeacher.doOnPreDraw { resumeTransitionIfNeeded() }
                                }
                            })

                        Picasso.get()
                            .load(photoUrl)
                            .placeholder(R.drawable.ic_person)
                            .error(R.drawable.ic_person)
                            .into(imgHeaderProfile)
                    } else {
                        imgTeacher.setImageResource(R.drawable.ic_person)
                        imgHeaderProfile.setImageResource(R.drawable.ic_person)
                        imgTeacher.doOnPreDraw { resumeTransitionIfNeeded() }
                    }

                    // Sem email no cache ¡ú sem PRO
                    findViewById<TextView>(R.id.pro_badge)?.visibility = View.GONE
                    findViewById<FrameLayout>(R.id.frame_profile_border)
                        ?.setBackgroundResource(android.R.color.transparent)

                    Toast.makeText(this, getString(R.string.modo_offline), Toast.LENGTH_SHORT).show()
                    android.util.Log.d("AmigoActivity", "Carregado do cache (fallback)")
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, getString(R.string.dados_nao_disponiveis), Toast.LENGTH_SHORT).show()
                finish()
            }
    }

    private fun countFollowersAndFollowing() {
        val userRef = database.getReference("users").child(amigoId!!)

        userRef.child("followers").get().addOnSuccessListener { followersSnapshot ->
            val realFollowersCount = followersSnapshot.childrenCount.toInt()
            followersCount = realFollowersCount
            updateFollowersDisplay()

            if (temInternet()) {
                firestore.collection("users").document(amigoId!!)
                    .update("followersCount", realFollowersCount)
            }
        }

        userRef.child("following").get().addOnSuccessListener { followingSnapshot ->
            val realFollowingCount = followingSnapshot.childrenCount.toInt()
            followingCount = realFollowingCount
            updateFollowingDisplay()

            if (temInternet()) {
                firestore.collection("users").document(amigoId!!)
                    .update("followingCount", realFollowingCount)
            }
        }

        // Dentro de loadAmigoData(), após confirmar que o documento existe e temos o amigoId:
        amigoId?.let { id ->
            val composeView = findViewById<androidx.compose.ui.platform.ComposeView>(R.id.composeInteracaoCard)
            composeView.setContent {
                InteracaoCard(userId = id) { card, perfilData ->
                    val ehDono = false
                    val espAtual = txtSpecialty.text.toString()

                    abrirCardInteracaoExemplo(
                        card = card,
                        userId = id,
                        ehDono = ehDono,
                        escalaoAtual = perfilData.escalaoAtual,
                        anoInicioServico = perfilData.anoInicioServico,
                        especialidadeAtual = perfilData.especialidade.ifBlank { espAtual }
                    )
                }
            }
        }
    }

    // ========== COMPARTILHAMENTO ==========
    private fun mostrarOpcoesCompartilhamento() {
        val opcoes = arrayOf("Compartilhar Perfil", "Compartilhar Aplicativo")
        val mainActivityHelper = MainActivityHelper(this)

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.compartilhar_perfil))
            .setItems(opcoes) { _, which ->
                amigoId?.let { id ->
                    when (which) {
                        0 -> ProfileLinkManager.shareProfile(this, id, teacherName)
                        1 -> mainActivityHelper.mostrarModalNome(amigoId)
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ========== VIEWS INIT ==========
    private fun initViews() {
        btnBackContainer = findViewById(R.id.btn_back_container)
        btnMenuContainer = findViewById(R.id.btn_menu_container)
        txtTeacherName = findViewById(R.id.txt_teacher_name)
        txtSpecialty = findViewById(R.id.txt_specialty)
        txtAbout = findViewById(R.id.txt_about)
        txtFollowers = findViewById(R.id.txt_followers)
        txtSeguindo = findViewById(R.id.seguindo)
        progressBar = findViewById(R.id.bar)
        imgTeacher = findViewById(R.id.img_teacher)

        header = findViewById(R.id.header)
        imgHeaderProfile = findViewById(R.id.img_header_profile)
        txtHeaderName = findViewById(R.id.txt_header_name)
        scrollView = findViewById(R.id.scroll_view)

        tabDestaques = findViewById(R.id.tab_destaques)
        tabAulas = findViewById(R.id.tab_aulas)
        tabMateriais = findViewById(R.id.tab_materiais)
        indicatorDestaques = findViewById(R.id.indicator_destaques)
        indicatorAulas = findViewById(R.id.indicator_aulas)
        indicatorMateriais = findViewById(R.id.indicator_materiais)
        txtTabDestaques = findViewById(R.id.txt_tab_destaques)
        txtTabAulas = findViewById(R.id.txt_tab_aulas)
        txtTabMateriais = findViewById(R.id.txt_tab_materiais)

        contentDestaques = findViewById(R.id.content_destaques)
        recyclerViewContent = findViewById(R.id.recycler_view_content)
        recyclerViewProfessores = findViewById(R.id.recycler_view_professores_horizontal)
        recyclerViewMateriaisHorizontal = findViewById(R.id.recycler_view_materiais_horizontal)

        btnFollow = findViewById(R.id.btnFollow)
        btnFollow.visibility = View.VISIBLE
    }

    private fun setupRecyclerViewsHorizontais() {
        recyclerViewProfessores.apply {
            layoutManager = LinearLayoutManager(this@AmigoActivity, LinearLayoutManager.HORIZONTAL, false)
            setHasFixedSize(true)
        }

        recyclerViewMateriaisHorizontal.apply {
            layoutManager = LinearLayoutManager(this@AmigoActivity, LinearLayoutManager.HORIZONTAL, false)
            setHasFixedSize(true)
        }
    }

    private fun setupClickListeners() {
        btnBackContainer.setOnClickListener { finish() }
        btnMenuContainer.setOnClickListener { showMenuOptions() }
        btnFollow.setOnClickListener { toggleFollowStatus() }
        header.setOnClickListener { mostrarPerfilOverlay() }
        imgTeacher.setOnClickListener { mostrarPerfilOverlay() }
        txtTeacherName.setOnClickListener { mostrarPerfilOverlay() }
    }

    private fun mostrarPerfilOverlay() {
        val fragment = PerfilOverlayFragment.newInstance(
            amigoId = amigoId ?: return,
            nome = teacherName,
            bio = txtSpecialty.text.toString()
        )

        findViewById<FrameLayout>(R.id.fragment_container).visibility = View.VISIBLE

        supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
            .replace(R.id.fragment_container, fragment)
            .addToBackStack(null)
            .commit()
    }

    // ========== TABS ==========
    private fun setupTabs() {
        tabDestaques.setOnClickListener { switchTab(TabType.DESTAQUES) }
        tabAulas.setOnClickListener { switchTab(TabType.AULAS) }
        tabMateriais.setOnClickListener { switchTab(TabType.MATERIAIS) }
    }

    private fun switchTab(tab: TabType) {
        currentTab = tab

        txtTabDestaques.setTextColor(ContextCompat.getColor(this, R.color.color_text_secondary))
        txtTabAulas.setTextColor(ContextCompat.getColor(this, R.color.color_text_secondary))
        txtTabMateriais.setTextColor(ContextCompat.getColor(this, R.color.color_text_secondary))
        indicatorDestaques.visibility = View.GONE
        indicatorAulas.visibility = View.GONE
        indicatorMateriais.visibility = View.GONE

        when (tab) {
            TabType.DESTAQUES -> {
                txtTabDestaques.setTextColor(ContextCompat.getColor(this, R.color.color_text))
                indicatorDestaques.visibility = View.VISIBLE
                showDestaquesContent()
            }
            TabType.AULAS -> {
                txtTabAulas.setTextColor(ContextCompat.getColor(this, R.color.color_text))
                indicatorAulas.visibility = View.VISIBLE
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
        if (amigoId == null) {
            Toast.makeText(this, getString(R.string.erro_ao_carregar_publicacoes), Toast.LENGTH_SHORT).show()
            return
        }

        contentDestaques.visibility = View.GONE
        recyclerViewContent.visibility = View.VISIBLE
        showLoading(true)

        cleanupPublicacoesListener()

        val userPublicacoesRef = database.getReference("userPublicacoes").child(amigoId!!)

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
                        android.util.Log.e("AmigoActivity", "Erro publicação: ${e.message}")
                    }
                }

                publicacoesList.sortByDescending { it.timestamp }
                showMateriaisGrid()
            }

            override fun onCancelled(error: DatabaseError) {
                showLoading(false)
                Toast.makeText(this@AmigoActivity, getString(R.string.erro_ao_carregar_publicacoes), Toast.LENGTH_SHORT).show()
                showMateriaisGrid()
            }
        }

        userPublicacoesRef.addValueEventListener(publicacoesListener!!)
    }

    private fun showMateriaisGrid() {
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
            Toast.makeText(this, "Clicou em: ${item.title}", Toast.LENGTH_SHORT).show()
        }
        recyclerViewContent.adapter = adapter
    }

    private fun showEmptyState(message: String) {
        recyclerViewContent.adapter = null
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    // ========== SEGUIR/DEIXAR DE SEGUIR ==========
    private fun checkIfFollowing() {
        val currentUserId = auth.currentUser?.uid ?: return

        cleanupFollowingListener()

        val followingRef = database.getReference("users")
            .child(currentUserId)
            .child("following")
            .child(amigoId!!)

        followingListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                isFollowing = snapshot.exists()
                updateFollowButton()
            }

            override fun onCancelled(error: DatabaseError) {
                android.util.Log.e("AmigoActivity", "Erro following: ${error.message}")
            }
        }

        followingRef.addValueEventListener(followingListener!!)
    }

    private fun toggleFollowStatus() {
        val currentUserId = auth.currentUser?.uid ?: return

        if (!temInternet()) {
            Toast.makeText(this, getString(R.string.sem_conexao_esta_acao_requer_internet), Toast.LENGTH_SHORT).show()
            return
        }

        if (isFollowing) {
            unfollowUser(currentUserId)
        } else {
            followUser(currentUserId)
        }
    }

    private fun followUser(currentUserId: String) {
        val updates = hashMapOf<String, Any>(
            "users/$currentUserId/following/$amigoId" to true,
            "users/$amigoId/followers/$currentUserId" to true
        )

        database.reference.updateChildren(updates)
            .addOnSuccessListener {
                android.util.Log.d("AmigoActivity", " Follow realizado")
                countFollowersAndFollowing()
                isFollowing = true
                updateFollowButton()
                Toast.makeText(this, "Seguindo", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao seguir: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun unfollowUser(currentUserId: String) {
        database.reference.child("users").child(currentUserId)
            .child("following").child(amigoId!!).removeValue()

        database.reference.child("users").child(amigoId!!)
            .child("followers").child(currentUserId).removeValue()
            .addOnSuccessListener {
                android.util.Log.d("AmigoActivity", " Unfollow realizado")
                countFollowersAndFollowing()
                isFollowing = false
                updateFollowButton()
                Toast.makeText(this, getString(R.string.deixou_de_seguir), Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateFollowButton() {
        if (isFollowing) {
            btnFollow.apply {
                text = getString(R.string.seguindo)
                setBackgroundResource(R.drawable.bg_follow_added)
                setTextColor(android.graphics.Color.parseColor("#58CC02"))
            }
        } else {
            btnFollow.apply {
                text = getString(R.string.seguir)
                setBackgroundResource(R.drawable.bg_follow)
                setTextColor(android.graphics.Color.parseColor("#FFFFFF")) // Branco para "Seguir"
            }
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
            count >= 1000000 -> String.format("%.1fM Seguidores", count / 1000000.0)
            count >= 1000 -> String.format("%.1fK Seguidores", count / 1000.0)
            count == 1 -> "1"
            else -> "$count"
        }
    }

    private fun formatFollowingCount(count: Int): String {
        return when {
            count >= 1000000 -> String.format("%.1fM Seguindo", count / 1000000.0)
            count >= 1000 -> String.format("%.1fK Seguindo", count / 1000.0)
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

    // ========== MATERIAIS ==========
    private fun loadMateriaisRecentes() {
        val userPublicacoesRef = database.getReference("userPublicacoes")
            .child(amigoId!!)
            .limitToLast(4)

        userPublicacoesRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val materiaisRecentes = mutableListOf<Publicacao>()

                for (childSnapshot in snapshot.children) {
                    try {
                        val id = childSnapshot.key ?: ""
                        val titulo = childSnapshot.child("titulo").getValue(String::class.java) ?: "Sem título"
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
                        android.util.Log.e("AmigoActivity", "Erro material: ${e.message}")
                    }
                }

                materiaisRecentes.sortByDescending { it.timestamp }
                updateMateriaisRecyclerView(materiaisRecentes)
            }

            override fun onCancelled(error: DatabaseError) {
                android.util.Log.e("AmigoActivity", "Erro materiais: ${error.message}")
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

    // ========== SCROLL ==========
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
        btnBackContainer.animate().alpha(0f).setDuration(200)
            .withEndAction { btnBackContainer.visibility = View.INVISIBLE }.start()

        imgHeaderProfile.apply {
            visibility = View.VISIBLE
            alpha = 0f
            scaleX = 0.8f
            scaleY = 0.8f
            animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200).start()
        }

        txtHeaderName.apply {
            visibility = View.VISIBLE
            alpha = 0f
            translationX = -20f
            animate().alpha(1f).translationX(0f).setDuration(200).start()
        }
    }

    private fun animateHeaderExpand() {
        btnBackContainer.apply {
            visibility = View.VISIBLE
            alpha = 0f
            animate().alpha(1f).setDuration(200).start()
        }

        imgHeaderProfile.animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setDuration(200)
            .withEndAction { imgHeaderProfile.visibility = View.INVISIBLE }.start()

        txtHeaderName.animate().alpha(0f).translationX(-20f).setDuration(200)
            .withEndAction { txtHeaderName.visibility = View.INVISIBLE }.start()
    }

    // ========== MENU ==========
    private fun showMenuOptions() {
        val options = arrayOf("Compartilhar Perfil", "Reportar", "Bloquear")

        val builder = AlertDialog.Builder(this)
        builder.setTitle("Opções")
        builder.setItems(options) { _, which ->
            when (which) {
                0 -> shareProfile()
                1 -> reportProfile()
                2 -> blockProfile()
            }
        }
        builder.show()
    }

    private fun shareProfile() {
        val shareText = "Confira o perfil de $teacherName no Caderneta!"
        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, shareText)
            type = "text/plain"
        }
        startActivity(Intent.createChooser(shareIntent, "Compartilhar perfil"))
    }

    private fun reportProfile() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle(getString(R.string.reportar_perfil))
        builder.setMessage(getString(R.string.tem_certeza_que_deseja_reportar_este_perfil))
        builder.setPositiveButton("Sim") { _, _ ->
            Toast.makeText(this, getString(R.string.perfil_reportado), Toast.LENGTH_SHORT).show()
        }
        builder.setNegativeButton("Cancelar", null)
        builder.show()
    }

    private fun blockProfile() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle(getString(R.string.bloquear_usuario))
        builder.setMessage("Tem certeza que deseja bloquear $teacherName?")
        builder.setPositiveButton("Bloquear") { _, _ ->
            Toast.makeText(this, "$teacherName foi bloqueado", Toast.LENGTH_SHORT).show()
            finish()
        }
        builder.setNegativeButton("Cancelar", null)
        builder.show()
    }

    // ========== UTILIDADES ==========
    private fun showLoading(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun cleanupPublicacoesListener() {
        publicacoesListener?.let {
            database.getReference("userPublicacoes")
                .child(amigoId!!)
                .removeEventListener(it)
            publicacoesListener = null
        }
    }

    private fun cleanupFollowingListener() {
        followingListener?.let {
            val currentUserId = auth.currentUser?.uid
            if (currentUserId != null) {
                database.getReference("users")
                    .child(currentUserId)
                    .child("following")
                    .child(amigoId!!)
                    .removeEventListener(it)
            }
            followingListener = null
        }
    }

    // ========== LIFECYCLE ==========
    override fun onResume() {
        super.onResume()
        reloadFollowCounts()
    }

    private fun reloadFollowCounts() {
        amigoId?.let { id ->
            val userRef = database.getReference("users").child(id)

            userRef.child("followers").get().addOnSuccessListener { followersSnapshot ->
                val realFollowersCount = followersSnapshot.childrenCount.toInt()

                if (realFollowersCount != followersCount) {
                    android.util.Log.d("AmigoActivity", "Atualizando seguidores: $followersCount -> $realFollowersCount")
                    followersCount = realFollowersCount
                    updateFollowersDisplay()

                    if (temInternet()) {
                        firestore.collection("users").document(id)
                            .update("followersCount", realFollowersCount)
                    }
                }
            }

            userRef.child("following").get().addOnSuccessListener { followingSnapshot ->
                val realFollowingCount = followingSnapshot.childrenCount.toInt()

                if (realFollowingCount != followingCount) {
                    android.util.Log.d("AmigoActivity", "Atualizando seguindo: $followingCount -> $realFollowingCount")
                    followingCount = realFollowingCount
                    updateFollowingDisplay()

                    if (temInternet()) {
                        firestore.collection("users").document(id)
                            .update("followingCount", realFollowingCount)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanupPublicacoesListener()
        cleanupFollowingListener()
    }

    private fun isLightMode(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uiMode = resources.configuration.uiMode
            (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) != android.content.res.Configuration.UI_MODE_NIGHT_YES
        } else {
            true
        }
    }
}


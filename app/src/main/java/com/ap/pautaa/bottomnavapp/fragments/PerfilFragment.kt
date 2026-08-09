package com.ap.pautaa.bottomnavapp.fragments

import com.ap.pautaa.configuracoes.BaseFragment
import com.ap.pautaa.R
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.Cumprimento
import com.ap.pautaa.EditTeacherProfileActivity
import com.ap.pautaa.GridAdapter
import com.ap.pautaa.MainActivityHelper
import com.ap.pautaa.Nivel
import com.ap.pautaa.PerguntaFragment
import com.ap.pautaa.Provas
import com.ap.pautaa.Resultadosdeavaliacao
import com.ap.pautaa.configuracoes.ConfiguracoesFragment
import com.ap.pautaa.dao.DisciplinaDao
import com.ap.pautaa.dao.TurmaDao
import com.ap.pautaa.perfil.bottomsheets.InteracaoCard
import com.ap.pautaa.perfil.bottomsheets.abrirCardInteracaoExemplo
import com.ap.pautaa.pro.ProStatusChecker
import com.ap.pautaa.repositorio.Professor
import com.ap.pautaa.repositorio.Publicacao
import com.ap.pautaa.repositorio.ProfessorAdapter
import com.ap.pautaa.repositorio.AmigoActivity
import com.ap.pautaa.repositorio.GridItem
import com.ap.pautaa.repositorio.MaterialAdapter
import com.ap.pautaa.repositorio.ProfileRedirectHelper
import com.ap.pautaa.repositorio.TodosProfessoresActivity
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

class PerfilFragment : BaseFragment() {

    // -------------------------------------------------------
    // COMPANION
    // -------------------------------------------------------
    companion object {
        private const val ARG_USER_ID = "USER_ID"

        fun newInstance(userId: String? = null): PerfilFragment {
            return PerfilFragment().apply {
                arguments = Bundle().apply {
                    userId?.let { putString(ARG_USER_ID, it) }
                }
            }
        }
    }

    // -------------------------------------------------------
    // ENUM
    // -------------------------------------------------------
    enum class TabType { DESTAQUES, AULAS, MATERIAIS }

    // -------------------------------------------------------
    // LAUNCHER editar perfil
    // -------------------------------------------------------
    private val editProfileLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            data?.getStringExtra("updated_name")?.let      { teacherName      = it }
            data?.getStringExtra("updated_specialty")?.let { teacherSpecialty = it }
            data?.getStringExtra("updated_photo")?.let     { teacherPhotoUrl  = it }
            data?.getStringExtra("updated_about")?.let     { saveToCache(it) }
        }
    }

    // -------------------------------------------------------
    // VIEWS
    // -------------------------------------------------------
    private lateinit var btnBackContainer:                View
    private lateinit var btnMenuContainer:                View
    private lateinit var mainActivityHelper:              MainActivityHelper
    private lateinit var txtTeacherName:                  TextView
    private lateinit var txtSpecialty:                    TextView
    private lateinit var txtFollowers:                    TextView
    private lateinit var txtSeguindo:                     TextView
    private lateinit var btnFollow:                       AppCompatButton
    private lateinit var progressBar:                     ProgressBar
    private lateinit var recyclerView:                    RecyclerView
    private lateinit var turmaDao:                        TurmaDao
    private lateinit var disciplinaDao:                   DisciplinaDao
    private lateinit var alunoHelper:                     AlunoHelper
    private lateinit var header:                          View
    private lateinit var imgHeaderProfile:                ShapeableImageView
    private lateinit var txtHeaderName:                   TextView
    private lateinit var scrollView:                      androidx.core.widget.NestedScrollView
    private lateinit var tabDestaques:                    View
    private lateinit var tabAulas:                        View
    private lateinit var tabMateriais:                    View
    private lateinit var indicatorDestaques:              View
    private lateinit var indicatorAulas:                  View
    private lateinit var indicatorMateriais:              View
    private lateinit var txtTabDestaques:                 TextView
    private lateinit var txtTabAulas:                     TextView
    private lateinit var txtTabMateriais:                 TextView
    private lateinit var contentDestaques:                View
    private lateinit var recyclerViewContent:             RecyclerView
    private lateinit var recyclerViewProfessores:         RecyclerView
    private lateinit var recyclerViewMateriaisHorizontal: RecyclerView

    // -------------------------------------------------------
    // FIREBASE
    // -------------------------------------------------------
    private lateinit var auth:      FirebaseAuth
    private lateinit var database:  FirebaseDatabase
    private lateinit var firestore: FirebaseFirestore

    // -------------------------------------------------------
    // ESTADO
    // -------------------------------------------------------
    private lateinit var prefs: SharedPreferences
    private var userId:           String? = null
    private var isFollowing       = false
    private var followersCount    = 0
    private var followingCount    = 0
    private var currentTab        = TabType.DESTAQUES
    private var isHeaderCollapsed = false
    private var teacherName       = ""
    private var teacherEmail      = ""
    private var teacherSpecialty  = ""
    private var teacherPhotoUrl   = ""
    private var currentPhotoUrl:  String? = null

    private val publicacoesList = mutableListOf<Publicacao>()
    private val professoresList = mutableListOf<Professor>()

    // -------------------------------------------------------
    // LISTENERS Firebase (para cleanup)
    // -------------------------------------------------------
    private var publicacoesListener: ValueEventListener? = null
    private var followingListener:   ValueEventListener? = null

    // -------------------------------------------------------
    // HELPERS
    // -------------------------------------------------------
    private lateinit var dialogHelper:      PerfilDialogHelper
    private val PERMISSION_REQUEST_CODE = 100

    // -------------------------------------------------------
    // PROTEÇÃO CENTRAL
    // -------------------------------------------------------
    private fun isViewAvailable(): Boolean =
        isAdded && !isDetached && !isRemoving && view != null

    // -------------------------------------------------------
    // CICLO DE VIDA
    // -------------------------------------------------------
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.activity_perfil, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

        prefs = requireContext().getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)

        auth      = FirebaseAuth.getInstance()
        database  = FirebaseDatabase.getInstance()
        firestore = FirebaseFirestore.getInstance()

        userId = arguments?.getString(ARG_USER_ID) ?: auth.currentUser?.uid

        if (userId == null) {
            // Se PerguntaFragment for necessário, ele deve ser adicionado ao nav_graph.xml
            // Por agora, apenas evitamos o crash se possível, ou mantemos se for child fragment
            // Mas 'id' aqui refere-se ao container da MainActivity se for replace(id, ...).
            // A solução correta é usar navegação.
            try {
                findNavController().navigate(R.id.nav_home) // ou um destino de erro/login
            } catch (e: Exception) {
                parentFragmentManager.beginTransaction()
                    .replace(id, PerguntaFragment.newInstance())
                    .commitAllowingStateLoss()
            }
            return
        }

        initViews()
        setupClickListeners()
        setupTabs()

        loadCachedData()
        loadTeacherData()
        checkStoragePermission()
        loadProfessores()
        loadMateriaisRecentes()

        mainActivityHelper = MainActivityHelper(requireActivity() as AppCompatActivity)

        val db        = AppDatabase.getDatabase(requireContext())
        turmaDao      = db.turmaDao()
        disciplinaDao = db.disciplinaDao()
        alunoHelper   = AlunoHelper(requireContext())
        dialogHelper  = PerfilDialogHelper(requireActivity())

        view.findViewById<TextView>(R.id.btn_ver_todos_professores).setOnClickListener {
            startActivity(Intent(requireContext(), TodosProfessoresActivity::class.java))
        }

        view.findViewById<LinearLayout>(R.id.seguidiress).setOnClickListener {
            startActivity(Intent(requireContext(), VerSeguidoresActivity::class.java).apply {
                putExtra("USER_ID", userId)
                putExtra("USER_NAME", teacherName)
            })
        }

        view.findViewById<LinearLayout>(R.id.seguidiresss).setOnClickListener {
            startActivity(Intent(requireContext(), VerSeguidoresActivity::class.java).apply {
                putExtra("USER_ID", userId)
                putExtra("USER_NAME", teacherName)
                putExtra("INITIAL_TAB", 1)
            })
        }

        view.findViewById<ImageButton>(R.id.btnShare).setOnClickListener {
            mainActivityHelper.mostrarModalNome()
        }

        view.findViewById<ImageView>(R.id.caneta).setOnClickListener {
            // FIX: Usando NavController para evitar IllegalArgumentException
            findNavController().navigate(R.id.action_perfil_to_configuracoes)
        }

        val email = FirebaseAuth.getInstance().currentUser?.uid
        if (email != null) {
            ProStatusChecker.isPro(email) { isPro ->
                if (!isViewAvailable()) return@isPro
                aplicarEstadoPro(isPro)
            }
        }
        view.findViewById<androidx.compose.ui.platform.ComposeView>(R.id.composeInteracaoCard)
            .setContent {
                InteracaoCard(userId = userId ?: "") { card, perfilData ->
                    val ehDono = auth.currentUser?.uid == userId
                    abrirCardInteracaoExemplo(
                        card = card,
                        userId = userId,
                        ehDono = ehDono,
                        escalaoAtual = perfilData.escalaoAtual,
                        anoInicioServico = perfilData.anoInicioServico,
                        especialidadeAtual = perfilData.especialidade.ifBlank { teacherSpecialty }
                    )
                }
            }
    }

    override fun onResume() {
        super.onResume()
        if (!::imgHeaderProfile.isInitialized) return
        if (!isViewAvailable()) return
        reloadProfilePhoto()
        reloadFollowCounts()
        ProfileRedirectHelper.verificarPerfilCompleto(requireContext())
    }

    override fun onDestroyView() {
        super.onDestroyView()
        cleanupPublicacoesListener()
        cleanupFollowingListener()

    }

    // -------------------------------------------------------
    // INIT VIEWS
    // -------------------------------------------------------
    private fun initViews() {
        val v = requireView()

        btnBackContainer  = v.findViewById(R.id.btn_back_container)
        btnMenuContainer  = v.findViewById(R.id.btn_menu_container)
        txtTeacherName    = v.findViewById(R.id.txt_teacher_name)
        txtSpecialty      = v.findViewById(R.id.txt_specialty)
        txtFollowers      = v.findViewById(R.id.txt_followers)
        txtSeguindo       = v.findViewById(R.id.seguindo)
        btnFollow         = v.findViewById(R.id.btn_follow)
        progressBar       = v.findViewById(R.id.bar)
        header            = v.findViewById(R.id.header)
        imgHeaderProfile  = v.findViewById(R.id.img_header_profile)
        txtHeaderName     = v.findViewById(R.id.txt_header_name)
        scrollView        = v.findViewById(R.id.scroll_view)

        tabDestaques        = v.findViewById(R.id.tab_destaques)
        tabAulas            = v.findViewById(R.id.tab_aulas)
        tabMateriais        = v.findViewById(R.id.tab_materiais)
        indicatorDestaques  = v.findViewById(R.id.indicator_destaques)
        indicatorAulas      = v.findViewById(R.id.indicator_aulas)
        indicatorMateriais  = v.findViewById(R.id.indicator_materiais)
        txtTabDestaques     = v.findViewById(R.id.txt_tab_destaques)
        txtTabAulas         = v.findViewById(R.id.txt_tab_aulas)
        txtTabMateriais     = v.findViewById(R.id.txt_tab_materiais)
        contentDestaques    = v.findViewById(R.id.content_destaques)

        recyclerViewContent              = v.findViewById(R.id.recycler_view_content)
        recyclerViewProfessores          = v.findViewById(R.id.recycler_view_professores_horizontal)
        recyclerViewMateriaisHorizontal  = v.findViewById(R.id.recycler_view_materiais_horizontal)

        clearStaticTexts()
        setupRecyclerViewsHorizontais()
        setupScrollListener()
    }

    private fun clearStaticTexts() {
        txtTeacherName.text = "Carregando..."
        txtHeaderName.text  = "Perfil"
        txtSpecialty.text   = "Carregando informações..."
        txtFollowers.text   = "0"
        txtSeguindo.text    = "0"
        view?.findViewById<TextView>(R.id.txt_about)?.text    = "Carregando..."
        view?.findViewById<ImageView>(R.id.img_teacher)?.setImageResource(R.drawable.ic_person)
        imgHeaderProfile.setImageResource(R.drawable.ic_person)
    }

    // -------------------------------------------------------
    // SETUP
    // -------------------------------------------------------
    private fun setupClickListeners() {
        btnBackContainer.setOnClickListener {
            if (!findNavController().popBackStack()) {
                requireActivity().onBackPressed()
            }
        }
        btnMenuContainer.setOnClickListener { showMenuOptions() }
        btnFollow.setOnClickListener {
            startActivity(Intent(requireContext(), TodosProfessoresActivity::class.java))
        }
    }

    private fun setupTabs() {
        tabDestaques.setOnClickListener { switchTab(TabType.DESTAQUES) }
        tabAulas.setOnClickListener     { switchTab(TabType.AULAS) }
        tabMateriais.setOnClickListener { switchTab(TabType.MATERIAIS) }
    }

    private fun setupRecyclerViewsHorizontais() {
        recyclerViewProfessores.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            setHasFixedSize(true)
        }
        recyclerViewMateriaisHorizontal.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            setHasFixedSize(true)
        }
    }

    private fun setupScrollListener() {
        scrollView.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            if (scrollY > 200 && !isHeaderCollapsed) {
                animateHeaderCollapse(); isHeaderCollapsed = true
            } else if (scrollY <= 200 && isHeaderCollapsed) {
                animateHeaderExpand(); isHeaderCollapsed = false
            }
        }
    }

    private fun aplicarEstadoPro(isPro: Boolean) {
        if (!isViewAvailable()) return
        val v = requireView()

        val badge       = v.findViewById<TextView>(R.id.pro_badge)
        val frameBorder = v.findViewById<FrameLayout>(R.id.frame_profile_border)

        if (isPro) {
            badge?.visibility      = View.VISIBLE
            frameBorder?.setBackgroundResource(R.drawable.border_gradient)
        } else {
            badge?.visibility      = View.GONE
            frameBorder?.setBackgroundResource(android.R.color.transparent)
        }
    }

    // -------------------------------------------------------
    // CACHE
    // -------------------------------------------------------
    private fun loadCachedData() {
        val cachedUserId = prefs.getString("cached_user_id", null)
        if (cachedUserId != userId) return

        teacherName      = prefs.getString("teacher_name", "")     ?: ""
        teacherSpecialty = prefs.getString("teacher_specialty", "") ?: ""
        teacherPhotoUrl  = prefs.getString("teacher_photo", "")     ?: ""
        followersCount   = prefs.getInt("followers_count", 0)
        followingCount   = prefs.getInt("following_count", 0)

        if (teacherName.isNotEmpty() && isViewAvailable()) {
            updateFollowersDisplay()
            updateFollowingDisplay()
        }
    }

    private fun saveToCache(about: String) {
        prefs.edit().apply {
            putString("cached_user_id",    userId)
            putString("teacher_name",      teacherName)
            putString("teacher_specialty", teacherSpecialty)
            putString("teacher_photo",     teacherPhotoUrl)
            putString("teacher_about",     about)
            putInt("followers_count",      followersCount)
            putInt("following_count",      followingCount)
            apply()
        }
    }

    // -------------------------------------------------------
    // CARREGAR DADOS
    // -------------------------------------------------------
    private fun loadTeacherData() {
        if (userId == null) return
        showLoading(true)

        firestore.collection("users").document(userId!!).get()
            .addOnSuccessListener { document ->
                if (!isViewAvailable()) return@addOnSuccessListener
                showLoading(false)

                if (document.exists()) {
                    teacherName      = document.getString("name")      ?: "Nome não disponível"
                    teacherEmail     = document.getString("email")     ?: ""
                    teacherSpecialty = document.getString("specialty") ?: "Especialidade não definida"
                    val photoUrl     = document.getString("photoUrl")  ?: ""
                    val teacherAbout = document.getString("about")     ?: "Nenhuma informação disponível"

                    countFollowersAndFollowing()

                    txtTeacherName.text = formatProfessorName(teacherName)
                    if (teacherName.isNotEmpty()) txtHeaderName.text = teacherName
                    txtSpecialty.text   = teacherSpecialty
                    view?.findViewById<TextView>(R.id.txt_about)?.text = teacherAbout

                    val imgTeacher = view?.findViewById<ImageView>(R.id.img_teacher)
                    if (photoUrl.isNotEmpty()) {
                        imgTeacher?.let { Picasso.get().load(photoUrl).into(it) }
                        Picasso.get().load(photoUrl).into(imgHeaderProfile)
                    } else {
                        imgTeacher?.setImageResource(R.drawable.ic_person)
                        imgHeaderProfile.setImageResource(R.drawable.ic_person)
                    }

                    saveToCache(teacherAbout)
                    checkIfFollowing()
                } else {
                    createBasicProfileIfNeeded()
                }
            }
            .addOnFailureListener { e ->
                if (!isViewAvailable()) return@addOnFailureListener
                showLoading(false)
                Toast.makeText(requireContext(), "Erro: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun countFollowersAndFollowing() {
        val uid     = userId ?: return
        val userRef = database.getReference("users").child(uid)

        userRef.child("followers").get().addOnSuccessListener { snapshot ->
            if (!isViewAvailable()) return@addOnSuccessListener
            followersCount = snapshot.childrenCount.toInt()
            updateFollowersDisplay()
            firestore.collection("users").document(uid).update("followersCount", followersCount)
        }

        userRef.child("following").get().addOnSuccessListener { snapshot ->
            if (!isViewAvailable()) return@addOnSuccessListener
            followingCount = snapshot.childrenCount.toInt()
            updateFollowingDisplay()
            firestore.collection("users").document(uid).update("followingCount", followingCount)
            val about = view?.findViewById<TextView>(R.id.txt_about)?.text?.toString() ?: ""
            saveToCache(about)
        }
    }

    private fun reloadFollowCounts() {
        val uid     = userId ?: return
        val userRef = database.getReference("users").child(uid)

        userRef.child("followers").get().addOnSuccessListener { snapshot ->
            if (!isViewAvailable()) return@addOnSuccessListener
            val count = snapshot.childrenCount.toInt()
            if (count != followersCount) {
                followersCount = count
                updateFollowersDisplay()
                firestore.collection("users").document(uid).update("followersCount", count)
            }
        }

        userRef.child("following").get().addOnSuccessListener { snapshot ->
            if (!isViewAvailable()) return@addOnSuccessListener
            val count = snapshot.childrenCount.toInt()
            if (count != followingCount) {
                followingCount = count
                updateFollowingDisplay()
                firestore.collection("users").document(uid).update("followingCount", count)
            }
            val about = view?.findViewById<TextView>(R.id.txt_about)?.text?.toString() ?: ""
            saveToCache(about)
        }
    }

    private fun reloadProfilePhoto() {
        if (!isViewAvailable()) return

        val cachedPhoto = prefs.getString("teacher_photo", "")
        if (!cachedPhoto.isNullOrEmpty()) {
            teacherPhotoUrl = cachedPhoto
            loadProfileImage(teacherPhotoUrl)
        }

        userId?.let { uid ->
            firestore.collection("users").document(uid).get()
                .addOnSuccessListener { document ->
                    if (!isViewAvailable()) return@addOnSuccessListener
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
        if (!isViewAvailable()) return
        if (!::imgHeaderProfile.isInitialized) return

        val imgTeacher = view?.findViewById<ShapeableImageView>(R.id.img_teacher) ?: return

        Picasso.get().cancelRequest(imgTeacher)
        Picasso.get().cancelRequest(imgHeaderProfile)

        Picasso.get()
            .load(photoUrl)
            .networkPolicy(com.squareup.picasso.NetworkPolicy.NO_CACHE)
            .memoryPolicy(com.squareup.picasso.MemoryPolicy.NO_CACHE)
            .into(imgTeacher, object : com.squareup.picasso.Callback {
                override fun onSuccess() {}
                override fun onError(e: Exception?) {
                    if (isViewAvailable()) imgTeacher.setImageResource(R.drawable.ic_person)
                }
            })

        Picasso.get()
            .load(photoUrl)
            .placeholder(R.drawable.ic_person)
            .error(R.drawable.ic_person)
            .into(imgHeaderProfile, object : com.squareup.picasso.Callback {
                override fun onSuccess() {}
                override fun onError(e: Exception?) {
                    if (isViewAvailable() && ::imgHeaderProfile.isInitialized)
                        imgHeaderProfile.setImageResource(R.drawable.ic_person)
                }
            })
    }

    private fun loadProfessores() {
        firestore.collection("users").limit(5).get()
            .addOnSuccessListener { documents ->
                if (!isViewAvailable()) return@addOnSuccessListener
                professoresList.clear()
                for (document in documents) {
                    try {
                        professoresList.add(Professor(
                            id             = document.id,
                            name           = document.getString("name")      ?: "Sem nome",
                            specialty      = document.getString("specialty") ?: "Sem especialidade",
                            photoUrl       = document.getString("photoUrl")  ?: "",
                            followersCount = document.getLong("followersCount")?.toInt() ?: 0
                        ))
                    } catch (e: Exception) {
                        Log.e("PerfilFragment", "Erro professor: ${e.message}")
                    }
                }
                updateProfessoresRecyclerView()
            }
            .addOnFailureListener { e ->
                Log.e("PerfilFragment", "Erro ao carregar professores: ${e.message}")
            }
    }

    private fun updateProfessoresRecyclerView() {
        if (!isViewAvailable() || professoresList.isEmpty()) return
        val currentUserId = auth.currentUser?.uid
        recyclerViewProfessores.adapter = ProfessorAdapter(professoresList) { professor ->
            when {
                professor.id == currentUserId ->
                    Toast.makeText(requireContext(), getString(R.string.este_e_o_seu_perfil), Toast.LENGTH_SHORT).show()
                professor.id == userId ->
                    Toast.makeText(requireContext(), getString(R.string.voce_ja_esta_visualizando_este_perfil), Toast.LENGTH_SHORT).show()
                else -> startActivity(Intent(requireContext(), AmigoActivity::class.java).apply {
                    putExtra("AMIGO_ID", professor.id)
                })
            }
        }
    }

    private fun loadMateriaisRecentes() {
        val profileUserId = userId ?: return
        database.getReference("userPublicacoes").child(profileUserId).limitToLast(4)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!isViewAvailable()) return
                    val lista = mutableListOf<Publicacao>()
                    for (child in snapshot.children) {
                        try { lista.add(parsePublicacao(child)) }
                        catch (e: Exception) { Log.e("PerfilFragment", "Erro material: ${e.message}") }
                    }
                    lista.sortByDescending { it.timestamp }
                    updateMateriaisRecyclerView(lista)
                }
                override fun onCancelled(error: DatabaseError) {
                    Log.e("PerfilFragment", "Erro materiais: ${error.message}")
                }
            })
    }

    private fun updateMateriaisRecyclerView(materiais: List<Publicacao>) {
        if (!isViewAvailable() || materiais.isEmpty()) return
        recyclerViewMateriaisHorizontal.adapter = MaterialAdapter(materiais) { publicacao ->
            Toast.makeText(requireContext(), "Clicou em: ${publicacao.titulo}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun parsePublicacao(snapshot: DataSnapshot): Publicacao {
        return Publicacao(
            id           = snapshot.key ?: "",
            titulo       = snapshot.child("titulo").getValue(String::class.java)
                ?: snapshot.child("descricao").getValue(String::class.java) ?: "Sem título",
            descricao    = snapshot.child("descricao").getValue(String::class.java)    ?: "",
            imageUrl     = snapshot.child("imageUrl").getValue(String::class.java),
            documentUrl  = snapshot.child("documentUrl").getValue(String::class.java),
            documentName = snapshot.child("documentName").getValue(String::class.java),
            timestamp    = snapshot.child("timestamp").getValue(Long::class.java)      ?: 0L,
            tipo         = snapshot.child("tipo").getValue(String::class.java)         ?: "material",
            materia      = snapshot.child("materia").getValue(String::class.java)      ?: ""
        )
    }

    private fun createBasicProfileIfNeeded() {
        if (!isViewAvailable()) return
        val currentUser = auth.currentUser
        if (currentUser == null || currentUser.uid != userId) {
            Toast.makeText(requireContext(), getString(R.string.perfil_nao_encontrado), Toast.LENGTH_SHORT).show()
            requireActivity().finish()
            return
        }

        val basicProfile = hashMapOf(
            "name"           to (currentUser.displayName ?: "Usuário"),
            "email"          to (currentUser.email ?: ""),
            "specialty"      to "Não definida",
            "about"          to "",
            "photoUrl"       to (currentUser.photoUrl?.toString() ?: ""),
            "followersCount" to 0,
            "followingCount" to 0,
            "createdAt"      to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )

        showLoading(true)
        firestore.collection("users").document(userId!!).set(basicProfile)
            .addOnSuccessListener {
                if (!isViewAvailable()) return@addOnSuccessListener
                Toast.makeText(requireContext(), getString(R.string.perfil_criado_complete_suas_informacoes), Toast.LENGTH_LONG).show()
                loadTeacherData()
            }
            .addOnFailureListener { e ->
                if (!isViewAvailable()) return@addOnFailureListener
                showLoading(false)
                Toast.makeText(requireContext(), "Erro ao criar perfil: ${e.message}", Toast.LENGTH_SHORT).show()
                requireActivity().finish()
            }
    }

    private fun checkIfFollowing() {
        val currentUserId = auth.currentUser?.uid ?: return
        if (currentUserId == userId) {
            if (isViewAvailable()) btnFollow.visibility = View.VISIBLE
            return
        }
        cleanupFollowingListener()

        followingListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!isViewAvailable()) return
                isFollowing = snapshot.exists()
                updateFollowButton()
            }
            override fun onCancelled(error: DatabaseError) {
                Log.e("PerfilFragment", "Erro following: ${error.message}")
            }
        }

        database.getReference("users").child(currentUserId)
            .child("following").child(userId!!)
            .addValueEventListener(followingListener!!)
    }

    // -------------------------------------------------------
    // TABS
    // -------------------------------------------------------
    private fun switchTab(tab: TabType) {
        if (!isViewAvailable()) return
        currentTab = tab

        txtTabDestaques.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_secondary))
        txtTabAulas.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_secondary))
        txtTabMateriais.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text_secondary))
        indicatorDestaques.visibility = View.GONE
        indicatorAulas.visibility     = View.GONE
        indicatorMateriais.visibility = View.GONE

        when (tab) {
            TabType.DESTAQUES -> {
                txtTabDestaques.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text))
                indicatorDestaques.visibility = View.VISIBLE
                showDestaquesContent()
            }
            TabType.AULAS -> {
                txtTabAulas.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text))
                indicatorAulas.visibility = View.VISIBLE
                showAulasGrid()
            }
            TabType.MATERIAIS -> {
                txtTabMateriais.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_text))
                indicatorMateriais.visibility = View.VISIBLE
                loadAndShowPublicacoes()
            }
        }
    }

    private fun showDestaquesContent() {
        contentDestaques.visibility    = View.VISIBLE
        recyclerViewContent.visibility = View.GONE
        cleanupPublicacoesListener()
    }

    private fun showAulasGrid() {
        contentDestaques.visibility    = View.GONE
        recyclerViewContent.visibility = View.VISIBLE
        cleanupPublicacoesListener()

        setupRecyclerView(listOf(
            GridItem("Mapa de Aproveitamento Pedagógico",          "Mapa",    R.drawable.aproveitamento, null),
            GridItem("Mapa de Nível de Cumprimento do Programa",   "Mapa",    R.drawable.nivel,          null),
            GridItem("Mapa de Resultados de Avaliação",            "Mapa",    R.drawable.avaliacao,      null),
            GridItem("Criar Horario",                              "Horario", R.drawable.objetivos,      null),
            GridItem("Criar Provas e Testes",                      "Prova",   R.drawable.prova,          null),
        ), 2)
    }

    private fun loadAndShowPublicacoes() {
        val profileUserId = userId ?: return
        contentDestaques.visibility    = View.GONE
        recyclerViewContent.visibility = View.VISIBLE
        showLoading(true)
        cleanupPublicacoesListener()

        publicacoesListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!isViewAvailable()) return
                showLoading(false)
                publicacoesList.clear()
                for (child in snapshot.children) {
                    try { publicacoesList.add(parsePublicacao(child)) }
                    catch (e: Exception) { Log.e("PerfilFragment", "Erro publicação: ${e.message}") }
                }
                publicacoesList.sortByDescending { it.timestamp }
                showMateriaisGrid()
            }
            override fun onCancelled(error: DatabaseError) {
                if (!isViewAvailable()) return
                showLoading(false)
                showMateriaisGrid()
            }
        }
        database.getReference("userPublicacoes").child(profileUserId)
            .addValueEventListener(publicacoesListener!!)
    }

    private fun showMateriaisGrid() {
        if (!isViewAvailable()) return
        contentDestaques.visibility    = View.GONE
        recyclerViewContent.visibility = View.VISIBLE

        if (publicacoesList.isEmpty()) {
            showEmptyState("Nenhuma publicação disponível")
            return
        }

        setupRecyclerView(publicacoesList.map { pub ->
            GridItem(
                title        = pub.titulo,
                subtitle     = if (pub.materia.isNotEmpty()) "${pub.materia} — ${formatTimestamp(pub.timestamp)}"
                else formatTimestamp(pub.timestamp),
                imageRes     = R.drawable.material_math_book,
                imageUrl     = pub.imageUrl,
                documentUrl  = pub.documentUrl,
                documentName = pub.documentName
            )
        }, 2)
    }

    private fun setupRecyclerView(items: List<GridItem>, spanCount: Int) {
        if (!isViewAvailable()) return
        recyclerViewContent.layoutManager = GridLayoutManager(requireContext(), spanCount)
        recyclerViewContent.adapter       = GridAdapter(items) { onGridItemClick(it) }
    }

    private fun onGridItemClick(item: GridItem) {
        if (!isViewAvailable()) return
        when (item.title) {
            "Mapa de Aproveitamento Pedagógico"          -> startActivity(Intent(requireContext(), Nivel::class.java))
            "Mapa de Nível de Cumprimento do Programa"   -> startActivity(Intent(requireContext(), Cumprimento::class.java))
            "Mapa de Resultados de Avaliação"            -> startActivity(Intent(requireContext(), Resultadosdeavaliacao::class.java))
            "Criar Horario"                              -> startActivity(Intent(requireContext(), Resultadosdeavaliacao::class.java))
            "Criar Provas e Testes"                      -> startActivity(Intent(requireContext(), Provas::class.java))
            else -> Toast.makeText(requireContext(), getString(R.string.funcao_ainda_nao_disponivel), Toast.LENGTH_SHORT).show()
        }
    }

    private fun showEmptyState(message: String) {
        if (!isViewAvailable()) return
        recyclerViewContent.adapter = null
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    // -------------------------------------------------------
    // FOLLOW
    // -------------------------------------------------------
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
                if (!isViewAvailable()) return@addOnSuccessListener
                countFollowersAndFollowing()
                isFollowing = true
                updateFollowButton()
                Toast.makeText(requireContext(), "Você está seguindo $teacherName", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                if (!isViewAvailable()) return@addOnFailureListener
                Toast.makeText(requireContext(), "Erro ao seguir: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun unfollowUser(currentUserId: String) {
        database.reference.child("users").child(currentUserId).child("following").child(userId!!).removeValue()
        database.reference.child("users").child(userId!!).child("followers").child(currentUserId).removeValue()
            .addOnSuccessListener {
                if (!isViewAvailable()) return@addOnSuccessListener
                countFollowersAndFollowing()
                isFollowing = false
                updateFollowButton()
                Toast.makeText(requireContext(), "Você deixou de seguir $teacherName", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                if (!isViewAvailable()) return@addOnFailureListener
                Toast.makeText(requireContext(), "Erro ao deixar de seguir: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateFollowButton() {
        if (!isViewAvailable()) return
        btnFollow.text = if (isFollowing) "Seguindo" else "Seguir"
        btnFollow.setBackgroundResource(if (isFollowing) R.drawable.gradient_profile_bg else R.drawable.btn_bg)
    }

    private fun updateFollowersDisplay() {
        if (!isViewAvailable()) return
        txtFollowers.text = formatFollowersCount(followersCount)
    }

    private fun updateFollowingDisplay() {
        if (!isViewAvailable()) return
        txtSeguindo.text = formatFollowingCount(followingCount)
    }

    // -------------------------------------------------------
    // ANIMAÇÕES HEADER
    // -------------------------------------------------------
    private fun animateHeaderCollapse() {
        if (!isViewAvailable()) return
        btnBackContainer.animate().alpha(0f).setDuration(200)
            .withEndAction { if (isViewAvailable()) btnBackContainer.visibility = View.INVISIBLE }.start()
        imgHeaderProfile.apply {
            visibility = View.VISIBLE; alpha = 0f; scaleX = 0.8f; scaleY = 0.8f
            animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200).start()
        }
        txtHeaderName.apply {
            visibility = View.VISIBLE; alpha = 0f; translationX = -20f
            animate().alpha(1f).translationX(0f).setDuration(200).start()
        }
        header.animate().translationZ(dpToPx(8f)).setDuration(200).start()
    }

    private fun animateHeaderExpand() {
        if (!isViewAvailable()) return
        btnBackContainer.apply {
            visibility = View.VISIBLE; alpha = 0f
            animate().alpha(1f).setDuration(200).start()
        }
        imgHeaderProfile.animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setDuration(200)
            .withEndAction { if (isViewAvailable()) imgHeaderProfile.visibility = View.INVISIBLE }.start()
        txtHeaderName.animate().alpha(0f).translationX(-20f).setDuration(200)
            .withEndAction { if (isViewAvailable()) txtHeaderName.visibility = View.INVISIBLE }.start()
        header.animate().translationZ(dpToPx(2f)).setDuration(200).start()
    }

    private fun dpToPx(dp: Float): Float = dp * resources.displayMetrics.density

    // -------------------------------------------------------
    // MENU
    // -------------------------------------------------------
    private fun showMenuOptions() {
        if (!isViewAvailable()) return
        val currentUserId = auth.currentUser?.uid
        val options = if (currentUserId == userId) arrayOf("Editar Perfil", "Configurações")
        else arrayOf("Compartilhar Perfil", "Reportar", "Bloquear")

        AlertDialog.Builder(requireContext()).setTitle("Opções")
            .setItems(options) { _, which ->
                if (currentUserId == userId) {
                    when (which) { 0 -> editProfile(); 1 -> openSettings() }
                } else {
                    when (which) { 0 -> shareProfile(); 1 -> reportProfile(); 2 -> blockProfile() }
                }
            }.show()
    }

    private fun editProfile() {
        if (!isViewAvailable()) return
        Toast.makeText(requireContext(), getString(R.string.editar_perfil), Toast.LENGTH_SHORT).show()
    }

    private fun openSettings() {
        if (!isViewAvailable()) return
        // FIX: Navegação correta para configurações
        findNavController().navigate(R.id.action_perfil_to_configuracoes)
    }

    private fun shareProfile() {
        if (!isViewAvailable()) return
        val name = teacherName.ifEmpty { txtTeacherName.text.toString().replace("@Prof: ", "") }
        startActivity(Intent.createChooser(Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, "Confira o perfil de $name no Caderneta!")
            type   = "text/plain"
        }, "Compartilhar perfil"))
    }

    private fun reportProfile() {
        if (!isViewAvailable()) return
        AlertDialog.Builder(requireContext()).setTitle(getString(R.string.reportar_perfil))
            .setMessage(getString(R.string.tem_certeza_que_deseja_reportar_este_perfil))
            .setPositiveButton("Sim") { _, _ ->
                Toast.makeText(requireContext(), getString(R.string.perfil_reportado), Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun blockProfile() {
        if (!isViewAvailable()) return
        AlertDialog.Builder(requireContext()).setTitle(getString(R.string.bloquear_usuario))
            .setMessage("Tem certeza que deseja bloquear $teacherName?")
            .setPositiveButton("Bloquear") { _, _ ->
                Toast.makeText(requireContext(), "$teacherName foi bloqueado", Toast.LENGTH_SHORT).show()
                requireActivity().finish()
            }.setNegativeButton("Cancelar", null).show()
    }

    // -------------------------------------------------------
    // EDITAR PERFIL
    // -------------------------------------------------------
    private fun openEditProfile() {
        if (!isViewAvailable()) return
        editProfileLauncher.launch(Intent(requireContext(), EditTeacherProfileActivity::class.java).apply {
            putExtra("user_id",           FirebaseAuth.getInstance().currentUser?.uid ?: "")
            putExtra("teacher_name",      view?.findViewById<TextView>(R.id.txt_teacher_name)?.text?.toString() ?: "")
            putExtra("teacher_specialty", view?.findViewById<TextView>(R.id.txt_specialty)?.text?.toString() ?: "")
            putExtra("teacher_about",     view?.findViewById<TextView>(R.id.txt_about)?.text?.toString() ?: "")
            putExtra("teacher_photo",     currentPhotoUrl)
        })
    }

    // -------------------------------------------------------
    // PERMISSÕES
    // -------------------------------------------------------
    private fun checkStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                requireActivity(),
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                PERMISSION_REQUEST_CODE
            )
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (!isViewAvailable()) return
        if (requestCode == PERMISSION_REQUEST_CODE) {
            Toast.makeText(requireContext(),
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED)
                    "Permissão concedida" else "Permissão negada. Não será possível baixar arquivos.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // -------------------------------------------------------
    // CLEANUP LISTENERS
    // -------------------------------------------------------
    private fun cleanupPublicacoesListener() {
        publicacoesListener?.let {
            userId?.let { uid ->
                database.getReference("userPublicacoes").child(uid).removeEventListener(it)
            }
            publicacoesListener = null
        }
    }

    private fun cleanupFollowingListener() {
        followingListener?.let {
            val currentUserId = auth.currentUser?.uid
            if (currentUserId != null && userId != null) {
                database.getReference("users").child(currentUserId)
                    .child("following").child(userId!!).removeEventListener(it)
            }
            followingListener = null
        }
    }

    // -------------------------------------------------------
    // LOADING
    // -------------------------------------------------------
    private fun showLoading(show: Boolean) {
        if (!isViewAvailable()) return
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
    }

    // -------------------------------------------------------
    // FORMAT HELPERS
    // -------------------------------------------------------
    private fun formatProfessorName(fullName: String): String =
        "@Prof: ${fullName.trim().split(" ").firstOrNull() ?: fullName}"

    private fun formatFollowersCount(count: Int): String = when {
        count >= 1000000 -> String.format("%.1fM seguidores", count / 1000000.0)
        count >= 1000    -> String.format("%.1fK seguidores", count / 1000.0)
        count == 1       -> "1"
        else             -> "$count"
    }

    private fun formatFollowingCount(count: Int): String = when {
        count >= 1000000 -> String.format("%.1fM seguindo", count / 1000000.0)
        count >= 1000    -> String.format("%.1fK seguindo", count / 1000.0)
        else             -> "$count"
    }

    private fun formatTimestamp(timestamp: Long): String {
        if (timestamp == 0L) return "Recente"
        val diff    = System.currentTimeMillis() - timestamp
        val minutes = diff / 60000
        val hours   = minutes / 60
        val days    = hours / 24
        val weeks   = days / 7
        val months  = days / 30
        return when {
            months  > 0 -> "${months}m atrás"
            weeks   > 0 -> "${weeks}sem atrás"
            days    > 0 -> "${days}d atrás"
            hours   > 0 -> "${hours}h atrás"
            minutes > 0 -> "${minutes}min atrás"
            else        -> "Agora"
        }
    }

    private fun formatCount(count: Int): String =
        if (count >= 1000) String.format("%.1fK Part", count / 1000.0) else "$count Part"
}
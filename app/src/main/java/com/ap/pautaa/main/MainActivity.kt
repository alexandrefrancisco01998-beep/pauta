package com.ap.pautaa.main

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.ap.pautaa.*
import com.ap.pautaa.bottomnavapp.fragments.HomeFragment
import com.ap.pautaa.bottomnavapp.fragments.NotificationsFragment
import com.ap.pautaa.bottomnavapp.fragments.PerfilFragment
import com.ap.pautaa.configuracoes.BaseActivity
import com.ap.pautaa.escola.EscolaFragment
import com.ap.pautaa.grid.AppUpdateHelper
import com.ap.pautaa.offline.ReEngagementManager
import com.ap.pautaa.repositorio.ProfileRedirectHelper
import com.ap.pautaa.verificarDataEAbrirAtualizacao
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import java.util.concurrent.Executors

class MainActivity : BaseActivity() {

    companion object {
        private const val TAG = "MainActivity"
        private const val KEY_ACTIVE_FRAGMENT = "activeTag"
    }

    // ================= MANAGERS =================
    lateinit var appDatabase: AppDatabase
    lateinit var alunoHelper: AlunoHelper
    lateinit var escolaHelper: EscolaHelper
    lateinit var mainActivityHelper: MainActivityHelper
    lateinit var appUpdateHelper: AppUpdateHelper
    lateinit var backupManager: BackupManager

    // ================= FRAGMENTS (lazy) =================
    private var homeFragment: HomeFragment? = null
    private var escolaFragment: EscolaFragment? = null
    private var notificationsFragment: NotificationsFragment? = null
    private var perfilFragment: PerfilFragment? = null

    private var activeTag: String = "home"

    // ─────────────────────────────────────────────────────────
    //  FIX: attachBaseContext removido.
    //  O idioma é agora gerido exclusivamente por
    //  AppCompatDelegate.setApplicationLocales() no ConfiguracoesFragment,
    //  que é a abordagem oficial do Android e não requer override aqui.
    // ─────────────────────────────────────────────────────────

    // ================= LIFECYCLE =================
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mainww)

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightMode()

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)
        bottomNav.setBackgroundColor(ContextCompat.getColor(this,R.color.color_surface))

        // Managers PRIMEIRO — fragmentos restaurados podem precisar deles no onResume
        initializeDatabase()
        initializeManagers()

        setupLayoutOnly(savedInstanceState)

        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null) {
            showLoginBottomSheet()
        } else {
            ensureFcmTokenSync(currentUser.uid)
            setupPostLogin()
        }
    }

    // ─────────────────────────────────────────────────────────
    //  LAYOUT BASE — independente de auth
    // ─────────────────────────────────────────────────────────

    private fun setupLayoutOnly(savedInstanceState: Bundle?) {
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)

        if (savedInstanceState != null) {
            // O FragmentManager já restaurou os fragmentos automaticamente.
            // Apenas recuperamos as referências e mostramos o activo.
            activeTag = savedInstanceState.getString(KEY_ACTIVE_FRAGMENT, "home")

            homeFragment          = supportFragmentManager.findFragmentByTag("home")          as? HomeFragment
            escolaFragment        = supportFragmentManager.findFragmentByTag("search")        as? EscolaFragment
            notificationsFragment = supportFragmentManager.findFragmentByTag("notifications") as? NotificationsFragment
            perfilFragment        = supportFragmentManager.findFragmentByTag("perfil")        as? PerfilFragment

            // ✅ CORRECÇÃO — mostrar o fragmento activo após processo morto/rotação
            // Sem isto, o fragmento existe mas fica hidden → ecrã branco / crash
            val tx = supportFragmentManager.beginTransaction()
            supportFragmentManager.fragments.forEach { tx.hide(it) }
            supportFragmentManager.findFragmentByTag(activeTag)?.let { tx.show(it) }
            tx.commitAllowingStateLoss()

        } else {
            activeTag = "home"
            showFragment("home")
        }

        bottomNav.setOnItemSelectedListener { item ->
            val tag = when (item.itemId) {
                R.id.nav_home          -> "home"
                R.id.nav_search        -> "search"
                R.id.nav_notifications -> "notifications"
                R.id.nav_profile       -> "perfil"
                else -> return@setOnItemSelectedListener false
            }
            if (tag != activeTag) showFragment(tag)
            true
        }

        window.navigationBarColor = getColor(R.color.color_surface)
    }

    // ─────────────────────────────────────────────────────────
    //  LOGIN — BottomSheet por cima do layout
    // ─────────────────────────────────────────────────────────

    private fun showLoginBottomSheet() {
        val sheet = LoginBottomSheet()
        sheet.onLoginSuccess = {
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (uid != null) ensureFcmTokenSync(uid)
            setupPostLogin()
        }
        sheet.show(supportFragmentManager, LoginBottomSheet.TAG)
    }

    // ─────────────────────────────────────────────────────────
    //  PÓS-LOGIN — checks, survey, deeplink, permissões
    // ─────────────────────────────────────────────────────────

    private fun setupPostLogin() {
        performChecks()
        setupSurveySystem()
        handleDeepLink(intent)
        sincronizarNomeEscola()
        val permissoes = mutableListOf(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissoes.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        ActivityCompat.requestPermissions(this, permissoes.toTypedArray(), 1)
    }

    // ─────────────────────────────────────────────────────────
    //  FCM TOKEN
    // ─────────────────────────────────────────────────────────

    private fun ensureFcmTokenSync(uid: String) {
        val executor = Executors.newSingleThreadExecutor()
        WorkManager.getInstance(this)
            .getWorkInfosByTag("fcm_token_sync")
            .addListener({
                val infos = WorkManager.getInstance(this)
                    .getWorkInfosByTag("fcm_token_sync").get()

                val alreadyScheduled = infos.any { info ->
                    info.state == WorkInfo.State.ENQUEUED ||
                            info.state == WorkInfo.State.RUNNING
                }

                if (!alreadyScheduled) {
                    Log.d(TAG, "FCM token não sincronizado — agendando WorkManager")
                    TokenSyncWorker.agendar(this, uid)
                } else {
                    Log.d(TAG, "FCM token sync já agendado/em execução")
                }
            }, executor)
    }

    // ─────────────────────────────────────────────────────────
    //  FRAGMENTS
    // ─────────────────────────────────────────────────────────

    private fun showFragment(tag: String) {
        if (supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStackImmediate(
                null,
                FragmentManager.POP_BACK_STACK_INCLUSIVE
            )
        }

        val tx = supportFragmentManager.beginTransaction()
        supportFragmentManager.findFragmentByTag(activeTag)?.let { tx.hide(it) }

        val target: Fragment = supportFragmentManager.findFragmentByTag(tag)
            ?: createFragment(tag).also { newFrag ->
                cacheFragment(tag, newFrag)
                tx.add(R.id.fragment_container, newFrag, tag)
            }

        if (target.isAdded) tx.show(target)
        tx.commitAllowingStateLoss()
        activeTag = tag
    }

    private fun createFragment(tag: String): Fragment = when (tag) {
        "home"          -> HomeFragment().also          { homeFragment          = it }
        "search"        -> EscolaFragment().also        { escolaFragment        = it }
        "notifications" -> NotificationsFragment().also { notificationsFragment = it }
        "perfil"        -> PerfilFragment().also        { perfilFragment        = it }
        else            -> HomeFragment().also          { homeFragment          = it }
    }

    private fun cacheFragment(tag: String, frag: Fragment) {
        when (tag) {
            "home"          -> homeFragment          = frag as? HomeFragment
            "search"        -> escolaFragment        = frag as? EscolaFragment
            "notifications" -> notificationsFragment = frag as? NotificationsFragment
            "perfil"        -> perfilFragment        = frag as? PerfilFragment
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_ACTIVE_FRAGMENT, activeTag)
    }

    override fun onResume() {
        super.onResume()
        appUpdateHelper.onResume()
        ReEngagementManager.onAppOpened(this)
        ProfileRedirectHelper.verificarPerfilCompleto(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        appUpdateHelper.unregisterListener()
        mainActivityHelper.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    // ─────────────────────────────────────────────────────────
    //  DATABASE
    // ─────────────────────────────────────────────────────────

    private fun initializeDatabase() {
        appDatabase = AppDatabase.getDatabase(this)
        alunoHelper = AlunoHelper(this)
        Log.d(TAG, "Database inicializado")
    }

    // ─────────────────────────────────────────────────────────
    //  MANAGERS
    // ─────────────────────────────────────────────────────────

    private fun initializeManagers() {
        escolaHelper        = EscolaHelper(this)
        mainActivityHelper  = MainActivityHelper(this)
        appUpdateHelper     = AppUpdateHelper(this)

        val googleDriveHelper = GoogleDriveHelper(this)
        backupManager = BackupManager(
            context           = this,
            appDatabase       = appDatabase,
            alunoHelper       = alunoHelper,
            googleDriveHelper = googleDriveHelper
        )


        Log.d(TAG, "Managers inicializados")
    }

    private fun sincronizarNomeEscola() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .get()
            .addOnSuccessListener { document ->
                val nomeEscola = document.getString("nomeEscola") ?: return@addOnSuccessListener
                if (nomeEscola.isEmpty()) return@addOnSuccessListener

                val nomeLocal = escolaHelper.getNomeEscola()

                // Salva e atualiza UI apenas se o nome mudou
                if (nomeEscola != nomeLocal) {
                    escolaHelper.salvarNomeEscola(nomeEscola)
                    runOnUiThread {
                        supportFragmentManager.fragments
                            .filterIsInstance<HomeFragment>()
                            .firstOrNull()
                            ?.carregarNomeDaEscola()
                    }
                }
            }
    }
    // ─────────────────────────────────────────────────────────
    //  CHECKS
    // ─────────────────────────────────────────────────────────

    private fun performChecks() {
        verificarDataEAbrirAtualizacao(this)
        appUpdateHelper.checkForUpdates()
        mainActivityHelper.checkAndShowSurveyIfNeeded()
    }

    // ─────────────────────────────────────────────────────────
    //  SURVEY
    // ─────────────────────────────────────────────────────────

    private fun setupSurveySystem() {
        if (!temInternet()) return
        val deviceId     = mainActivityHelper.getDeviceId(this)
        val db           = FirebaseDatabase.getInstance()
        val configRef    = db.getReference("surveys/config")
        val respostasRef = db.getReference("surveys/respostas").child(deviceId)

        respostasRef.get().addOnCompleteListener { checkTask ->
            if (!checkTask.result.exists()) {
                respostasRef.setValue(mapOf<String, Boolean>())
            }
            configRef.get().addOnCompleteListener { task ->
                if (task.isSuccessful && task.result.exists()) {
                    val diasValidos: List<Long> =
                        task.result.child("diasValidos")
                            .children.mapNotNull { it.getValue(Long::class.java) }

                    val calendar = Calendar.getInstance()
                    val hoje  = calendar.get(Calendar.DAY_OF_MONTH)
                    val mes   = calendar.get(Calendar.MONTH)
                    val ano   = calendar.get(Calendar.YEAR)
                    val chave = "$ano-$mes-$hoje"

                    respostasRef.child(chave).get().addOnCompleteListener { respTask ->
                        val jaVisto = respTask.isSuccessful && respTask.result.exists()
                        if (!jaVisto && diasValidos.contains(hoje.toLong())) {
                            mainActivityHelper.showSurveyThankYouDialog()
                            respostasRef.child(chave).setValue(true)
                        }
                    }
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────
    //  DEEP LINKS
    // ─────────────────────────────────────────────────────────

    private fun handleDeepLink(intent: Intent) {
        val data: Uri? = intent.data ?: return
        Log.d(TAG, "Deep Link: $data")

        val userId = when {
            data?.scheme == "pautaa" && data.host == "profile" ->
                data.pathSegments.firstOrNull()
            data?.scheme == "https" ->
                data.getQueryParameter("id") ?: data.getQueryParameter("u")
            else -> null
        } ?: return

        buscarDadosUsuarioEAbrir(userId)
    }

    private fun buscarDadosUsuarioEAbrir(userId: String) {
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(userId)
            .get()
            .addOnSuccessListener { document ->
                val nome = if (document.exists())
                    document.getString("nome") ?: document.getString("name") ?: "Usuario"
                else "Usuario"
                abrirAmigoActivity(userId, nome)
            }
            .addOnFailureListener {
                abrirAmigoActivity(userId, "Usuario")
            }
    }

    private fun abrirAmigoActivity(userId: String, nome: String) {
        Intent(this, com.ap.pautaa.repositorio.AmigoActivity::class.java).also {
            it.putExtra("AMIGO_ID",       userId)
            it.putExtra("AMIGO_NOME",     nome)
            it.putExtra("FROM_DEEP_LINK", true)
            startActivity(it)
        }
    }

    // ─────────────────────────────────────────────────────────
    //  UTILS
    // ─────────────────────────────────────────────────────────

    private fun temInternet(): Boolean {
        val cm      = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps    = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun isLightMode(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uiMode = resources.configuration.uiMode
            (uiMode and Configuration.UI_MODE_NIGHT_MASK) !=
                    Configuration.UI_MODE_NIGHT_YES
        } else {
            true
        }
    }
}
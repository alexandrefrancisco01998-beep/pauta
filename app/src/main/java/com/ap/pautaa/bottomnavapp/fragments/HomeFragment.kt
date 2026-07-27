package com.ap.pautaa.bottomnavapp.fragments

import com.ap.pautaa.configuracoes.BaseFragment
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.Feed
import com.ap.pautaa.R
import com.ap.pautaa.SyncStatusManager
import com.ap.pautaa.bottomnavapp.fragments.home.HomeUiHelper
import com.ap.pautaa.bottomnavapp.fragments.home.ProDelegate
import com.ap.pautaa.bottomnavapp.fragments.home.SalasDelegate
import com.ap.pautaa.bottomnavapp.fragments.home.TurmasDelegate
import com.ap.pautaa.main.MainActivity
import com.ap.pautaa.repositorio.TurmaRepository
import com.ap.pautaa.sala.BackupSalaManager
import com.ap.pautaa.sala.Sala
import com.ap.pautaa.sala.SalaManager
import com.ap.pautaa.sala.SalaPdfGenerator
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import androidx.transition.Fade
import androidx.transition.TransitionManager
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * HomeFragment — ponto de entrada da tab Home.
 *
 * Toda a lógica foi movida para delegates especializados:
 *  - [TurmasDelegate]  → turmas locais (Room)
 *  - [SalasDelegate]   → salas online (Firestore)
 *  - [ProDelegate]     → activação PRO
 *  - [HomeUiHelper]    → utilitários de UI (saudação, banner, tutorial, menus)
 *
 * O FAB usa Speed Dial com três opções:
 *  - optTurmaPessoal → criar turma pessoal (local)
 *  - optTurmaEscola  → criar/entrar sala escola (online)
 *  - optEntrar       → entrar por código
 */
class HomeFragment : BaseFragment() {

    companion object {
        private const val TAG = "HomeFragment"
    }

    // -----------------------------------------------------------------------------------------
    // Views
    // -----------------------------------------------------------------------------------------

    private lateinit var backgroundContainer: CoordinatorLayout
    private lateinit var textEscola:          TextView
    private lateinit var fabAddTurma: ExtendedFloatingActionButton
    private lateinit var bannerSyncPendente: View
    /** Pai direto do <include> do banner — usado como root das transições animadas */
    private lateinit var conteudoScroll: LinearLayout

    /** Contentor das opções do Speed Dial (deve existir no layout com id speedDialMenu) */
    private lateinit var speedDialMenu: View

    // -----------------------------------------------------------------------------------------
    // Sync status (banner de internet)
    // -----------------------------------------------------------------------------------------

    private lateinit var syncStatus: SyncStatusManager

    // -----------------------------------------------------------------------------------------
    // Speed Dial state
    // -----------------------------------------------------------------------------------------

    private var isMenuOpen = false

    // -----------------------------------------------------------------------------------------
    // Delegates
    // -----------------------------------------------------------------------------------------

    private lateinit var turmasDelegate: TurmasDelegate
    private lateinit var salasDelegate:  SalasDelegate
    private lateinit var proDelegate:    ProDelegate

    // -----------------------------------------------------------------------------------------
    // Firebase / Utilitários
    // -----------------------------------------------------------------------------------------

    private val firestore = FirebaseFirestore.getInstance()
    private val auth      = FirebaseAuth.getInstance()

    private val mainActivity get() = activity as? MainActivity

    // Sala selecionada para exportar PDF
    private var salaParaPdf: Sala? = null

    private val pautaLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let {
            salaParaPdf?.let { sala ->
                SalaPdfGenerator(requireContext(), lifecycleScope, sala).gerar(it)
            }
        }
    }

    // -----------------------------------------------------------------------------------------
    // Lifecycle
    // -----------------------------------------------------------------------------------------

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.a, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        backgroundContainer = view.findViewById(R.id.bg)
        fabAddTurma         = view.findViewById(R.id.fabAddTurma)
        textEscola          = view.findViewById(R.id.trendsTitle)
        speedDialMenu       = view.findViewById(R.id.speedDialMenu)
        bannerSyncPendente  = view.findViewById(R.id.bannerSyncPendente)
        conteudoScroll      = view.findViewById(R.id.conteudoScroll)

        val rvTurmas = view.findViewById<RecyclerView>(R.id.rvTurmas)
        if (rvTurmas == null) {
            Log.e(TAG, "RecyclerView rvTurmas NAO encontrado no layout!")
            return
        }

        // ── Delegates ──────────────────────────────────────────────────────────────────────

        turmasDelegate = TurmasDelegate(
            context             = requireContext(),
            lifecycleScope      = lifecycleScope,
            turmaRepository     = TurmaRepository(requireContext()),
            fabAddTurma         = fabAddTurma,
            rvTurmas            = rvTurmas,
            backgroundContainer = backgroundContainer,
            onTurmasChanged     = {
                if (HomeUiHelper.shouldShowTutorial(requireContext(), turmasDelegate.turmaList.isEmpty())) {
                    HomeUiHelper.showFabTutorial(requireActivity(), fabAddTurma, requireContext())
                }
            },
            isAdded             = { isAdded },
            copiarParaClipboard = { texto -> copiarParaClipboard(texto) },
            carregarMinhasSalas = { salasDelegate.carregarMinhasSalas() }
        )

        salasDelegate = SalasDelegate(
            context             = requireContext(),
            lifecycleScope      = lifecycleScope,
            view                = view,
            backgroundContainer = backgroundContainer,
            firestore           = firestore,
            auth                = auth,
            salaManager         = SalaManager(requireContext()),
            backupManager       = BackupSalaManager(requireContext()),
            onPautaClick        = { sala ->
                salaParaPdf = sala
                pautaLauncher.launch("Pauta_${sala.nome.replace(" ", "")}_${System.currentTimeMillis()}.pdf")
            },
            isAdded             = { isAdded }
        )

        proDelegate = ProDelegate(
            context  = requireContext(),
            isAdded  = { isAdded }
        )

        // ── Setup RecyclerViews ────────────────────────────────────────────────────────────

        turmasDelegate.setupRecyclerView()
        turmasDelegate.setupScrollBehavior()       // scroll behaviour mantido; FAB gerido aqui

        view.findViewById<RecyclerView>(R.id.rvSalas)?.let  { salasDelegate.setupRecyclerViewSalas(it) }
            ?: Log.w(TAG, "rvSalas não encontrado")

        // ── Speed Dial ────────────────────────────────────────────────────────────────────

        setupSpeedDial(view)

        // ── Menu avatar ───────────────────────────────────────────────────────────────────

        view.findViewById<android.widget.ImageView>(R.id.fabAddTurma1).setOnClickListener { anchor ->
            HomeUiHelper.showAvatarPopupMenu(
                context    = requireContext(),
                anchor     = anchor,
                onFirebase = {
                    proDelegate.verificarStatusProEExecutar {
                        if (temInternet()) mainActivity?.backupManager?.mostrarDialogoRestaurar { turmasDelegate.loadTurmas() }
                    }
                },
                onSalas    = { mostrarMenuSalas() },
                onFeed     = { startActivity(Intent(requireContext(), Feed::class.java)) },
                onPlano    = {
                    startActivity(Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://drive.google.com/file/d/19SgjytWxY5MiYbKHhm2XphIPAKybQsKR/view?usp=drivesdk")))
                },
                onContato  = { HomeUiHelper.showContactBottomSheet(requireContext()) }
            )
        }

        // ── Carregar dados ────────────────────────────────────────────────────────────────

        carregarNomeDaEscola()
        turmasDelegate.loadTurmas()
        salasDelegate.carregarMinhasSalas()
        HomeUiHelper.configurarBanner(view, requireContext())

        // ── Banner de sincronização pendente ─────────────────────────────────────────────
        syncStatus = SyncStatusManager(
            context        = requireContext(),
            onPendente     = { mostrarBannerSync() },
            onSincronizado = { esconderBannerSync() }
        )
        syncStatus.iniciar()
    }

    override fun onResume() {
        super.onResume()
        if (!isAdded) return
        if (!::turmasDelegate.isInitialized) return
        turmasDelegate.loadTurmas()
        carregarNomeDaEscola()
        lifecycleScope.launch {
            try {
                FirebaseAuth.getInstance().currentUser?.reload()?.await()
                val uid = FirebaseAuth.getInstance().currentUser?.uid
                if (!uid.isNullOrEmpty()) {
                    salasDelegate.carregarMinhasSalas()
                }
            } catch (e: Exception) {
                salasDelegate.carregarMinhasSalas() // tenta mesmo assim
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (::salasDelegate.isInitialized) salasDelegate.cancelarCarregamento()
        if (::syncStatus.isInitialized) syncStatus.parar()
    }

    // -----------------------------------------------------------------------------------------
    // Speed Dial
    // -----------------------------------------------------------------------------------------

    private fun setupSpeedDial(view: View) {
        // Estado inicial: menu oculto e transparente (pronto para animar)
        speedDialMenu.visibility = View.GONE
        speedDialMenu.alpha      = 0f
        speedDialMenu.translationY = 30f

        // FAB principal — abre/fecha o menu
        fabAddTurma.setOnClickListener {
            if (isMenuOpen) closeSpeedDial() else openSpeedDial()
        }

        // Fechar ao clicar no fundo
        backgroundContainer.setOnClickListener {
            if (isMenuOpen) closeSpeedDial()
        }

        // Opção 1 — Turma pessoal (local, Room)
        view.findViewById<View>(R.id.optTurmaPessoal).setOnClickListener {
            closeSpeedDial()
            turmasDelegate.showAddTurmaDialog()
        }

        // Opção 2 — Turma escola (sala online, Firestore)
        view.findViewById<View>(R.id.optTurmaEscola).setOnClickListener {
            closeSpeedDial()
            salasDelegate.mostrarDialogoCriarSala()
        }

        // Opção 3 — Entrar por código
        view.findViewById<View>(R.id.optEntrar).setOnClickListener {
            closeSpeedDial()
            salasDelegate.mostrarDialogoEntrarSala()
        }
    }

    private fun openSpeedDial() {
        isMenuOpen             = true
        speedDialMenu.visibility = View.VISIBLE
        speedDialMenu.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(200)
            .start()
        fabAddTurma.animate()
            .rotation(45f)
            .setDuration(200)
            .start()
    }

    private fun closeSpeedDial() {
        isMenuOpen = false
        speedDialMenu.animate()
            .alpha(0f)
            .translationY(30f)
            .setDuration(150)
            .withEndAction { speedDialMenu.visibility = View.GONE }
            .start()
        fabAddTurma.animate()
            .rotation(0f)
            .setDuration(200)
            .start()
    }

    // -----------------------------------------------------------------------------------------
    // Escola
    // -----------------------------------------------------------------------------------------

    fun carregarNomeDaEscola() {
        val nomeEscola = mainActivity?.escolaHelper?.getNomeEscola()
        textEscola.text = if (!nomeEscola.isNullOrEmpty()) {
            HomeUiHelper.abreviarNomeEscola(nomeEscola)
        } else {
            "${HomeUiHelper.obterSaudacao()}, professor!"
        }
    }

    // -----------------------------------------------------------------------------------------
    // Menu Salas (fallback via popup do avatar)
    // -----------------------------------------------------------------------------------------

    private fun mostrarMenuSalas() {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Salas Online")
            .setItems(arrayOf("Criar Sala", "Entrar por Código")) { _, i ->
                when (i) {
                    0 -> salasDelegate.mostrarDialogoCriarSala()
                    1 -> salasDelegate.mostrarDialogoEntrarSala()
                }
            }
            .show()
    }

    // -----------------------------------------------------------------------------------------
    // Contact (chamado externamente se necessário)
    // -----------------------------------------------------------------------------------------

    fun showContactBottomSheet() {
        HomeUiHelper.showContactBottomSheet(requireContext())
    }

    // -----------------------------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------------------------

    private fun copiarParaClipboard(texto: String) {
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Código", texto))
        android.widget.Toast.makeText(requireContext(), getString(R.string.codigo_copiado_3), android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun temInternet(): Boolean {
        val cm = requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        return cm.activeNetworkInfo?.isConnected == true
    }

    // -----------------------------------------------------------------------------------------
    // Banner de sincronização pendente (animação)
    // -----------------------------------------------------------------------------------------

    private fun mostrarBannerSync() {
        if (!isAdded || bannerSyncPendente.visibility == View.VISIBLE) return
        TransitionManager.beginDelayedTransition(
            conteudoScroll,
            Fade().setDuration(250)
        )
        bannerSyncPendente.visibility = View.VISIBLE
    }

    private fun esconderBannerSync() {
        if (!isAdded || bannerSyncPendente.visibility == View.GONE) return
        TransitionManager.beginDelayedTransition(
            conteudoScroll,
            Fade().setDuration(200)
        )
        bannerSyncPendente.visibility = View.GONE
    }
}



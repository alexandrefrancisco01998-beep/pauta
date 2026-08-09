package com.ap.pautaa.sala

import com.ap.pautaa.configuracoes.BaseActivity
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import com.ap.pautaa.R
import com.ap.pautaa.alunos.OrfaosFragment
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.floatingactionbutton.FloatingActionButton

class AlunoActivity : BaseActivity(),
    SalaAlunosListaFragment.OnTotalAlunosChangedListener {

    private lateinit var appBar: AppBarLayout
    private lateinit var toolbar: androidx.appcompat.widget.Toolbar
    private lateinit var toolbarTitle: TextView
    private lateinit var btnBack: ImageButton
    private lateinit var etSearch: EditText
    private lateinit var btnPdf: ImageView
    private lateinit var chipGroup: ChipGroup
    private lateinit var chipTodos: Chip
    private lateinit var chipIdade: Chip
    private lateinit var chipDeficiencia: Chip
    private lateinit var chipOrfaos: Chip
    private lateinit var fab: FloatingActionButton
    private lateinit var efab: ExtendedFloatingActionButton
    private lateinit var totalContainer: NestedScrollView
    private lateinit var idadeContainer: LinearLayout
    private lateinit var btnCloseStats: MaterialButton
    private lateinit var bottomSheetBehavior: BottomSheetBehavior<NestedScrollView>
    private lateinit var chipsScroll: View
    private lateinit var exportacaoScroll: View
    private lateinit var chipExportTodos: Chip
    private lateinit var chipExportMasculino: Chip
    private lateinit var chipExportFeminino: Chip

    private var salaId: String = ""
    private var modoExportacao = false

    companion object {
        const val EXTRA_SALA_ID = "SALA_ID"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_aluno) // reutiliza o mesmo layout

        salaId = intent.getStringExtra(EXTRA_SALA_ID) ?: ""
        if (salaId.isEmpty()) { finish(); return }

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightMode()

        bindViews()
        setupToolbar()
        setupSearch()
        setupChips()
        setupFab()
        setupBottomSheet()
        setupBackStackListener()
        setupPdfButton()

        if (savedInstanceState == null) showAlunosLista()
    }

    @Deprecated("Use onBackPressedDispatcher")
    override fun onBackPressed() {
        if (modoExportacao) { sairModoExportacao(); return }
        if (bottomSheetBehavior.state == BottomSheetBehavior.STATE_EXPANDED ||
            bottomSheetBehavior.state == BottomSheetBehavior.STATE_HALF_EXPANDED) {
            bottomSheetBehavior.state = BottomSheetBehavior.STATE_HIDDEN
            return
        }
        if (supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStack(); return
        }
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }

    private fun bindViews() {
        appBar              = findViewById(R.id.appbar)
        toolbar             = findViewById(R.id.toolbar)
        toolbarTitle        = findViewById(R.id.toolbar_title)
        btnBack             = findViewById(R.id.btn_back)
        etSearch            = findViewById(R.id.et_search)
        btnPdf              = findViewById(R.id.alunospdf)
        chipGroup           = findViewById(R.id.filter_chip_group)
        chipTodos           = findViewById(R.id.chip_todos)
        chipIdade           = findViewById(R.id.chip_idade)
        chipDeficiencia     = findViewById(R.id.cb_deficiencia)
        chipOrfaos          = findViewById(R.id.btn_show_orfaos)
        fab                 = findViewById(R.id.fab_adicionar_aluno)
        efab                = findViewById(R.id.efab_acoes)
        totalContainer      = findViewById(R.id.total_container)
        idadeContainer      = findViewById(R.id.idade_container)
        btnCloseStats       = findViewById(R.id.btn_close_stats)
        chipsScroll         = findViewById(R.id.chips_scroll)
        exportacaoScroll    = findViewById(R.id.exportacao_scroll)
        chipExportTodos     = findViewById(R.id.chip_export_todos)
        chipExportMasculino = findViewById(R.id.chip_export_masculino)
        chipExportFeminino  = findViewById(R.id.chip_export_feminino)
    }

    private fun setupToolbar() {
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        btnBack.setOnClickListener { onBackPressed() }
    }

    private fun setupSearch() {
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                currentListaFragment()?.filterByQuery(s?.toString()?.trim() ?: "")
            }
        })
    }

    private fun setupChips() {
        chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            if (checkedIds.isEmpty()) return@setOnCheckedStateChangeListener
            when (checkedIds.first()) {
                R.id.chip_todos -> {
                    if (supportFragmentManager.backStackEntryCount > 0) {
                        supportFragmentManager.popBackStack(
                            null,
                            androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE
                        )
                    } else {
                        currentListaFragment()?.filterTodos()
                    }
                }
                R.id.chip_idade      -> openTotals()
                R.id.cb_deficiencia  -> openDeficiencia()
                R.id.btn_show_orfaos -> openOrfaos()
            }
        }
    }

    private fun setupFab() {
        fab.setOnClickListener  { currentListaFragment()?.onFabClick() }
        efab.setOnClickListener { currentListaFragment()?.onEfabClick() }
    }

    private fun setupBottomSheet() {
        bottomSheetBehavior = BottomSheetBehavior.from(totalContainer).apply {
            state      = BottomSheetBehavior.STATE_HIDDEN
            isHideable = true
            peekHeight = 0
        }
        btnCloseStats.setOnClickListener { hideBottomSheet() }
    }

    private fun setupPdfButton() {
        btnPdf.setOnClickListener {
            if (modoExportacao) sairModoExportacao() else entrarModoExportacao()
        }
        chipExportTodos.setOnClickListener {
            currentListaFragment()?.exportarPdf("todos")
        }
        chipExportMasculino.setOnClickListener {
            currentListaFragment()?.exportarPdf("H")
        }
        chipExportFeminino.setOnClickListener {
            currentListaFragment()?.exportarPdf("M")
        }
    }

    private fun entrarModoExportacao() {
        modoExportacao              = true
        chipsScroll.visibility      = View.GONE
        exportacaoScroll.visibility = View.VISIBLE
        etSearch.visibility         = View.GONE
        toolbarTitle.visibility     = View.VISIBLE
        toolbarTitle.text           = getString(R.string.export_all_students)
        fab.visibility              = View.GONE
        efab.visibility             = View.GONE
    }

    private fun sairModoExportacao() {
        modoExportacao              = false
        chipsScroll.visibility      = View.VISIBLE
        exportacaoScroll.visibility = View.GONE
        etSearch.visibility         = View.VISIBLE
        toolbarTitle.visibility     = View.GONE
        fab.visibility              = View.VISIBLE
        efab.visibility             = View.VISIBLE
    }

    private fun setupBackStackListener() {
        supportFragmentManager.addOnBackStackChangedListener {
            val isRoot = supportFragmentManager.backStackEntryCount == 0
            if (isRoot && !modoExportacao) {
                fab.visibility          = View.VISIBLE
                efab.visibility         = View.VISIBLE
                etSearch.visibility     = View.VISIBLE
                toolbarTitle.visibility = View.GONE
                etSearch.setText("")
                chipTodos.isChecked     = true
            }
        }
    }

    // ── Navegação ──────────────────────────────────────────────

    fun showAlunosLista() {
        fab.visibility          = View.VISIBLE
        efab.visibility         = View.VISIBLE
        etSearch.visibility     = View.VISIBLE
        toolbarTitle.visibility = View.GONE
        replaceFragment(SalaAlunosListaFragment.newInstance(salaId), addToBackStack = false)
    }
    fun openTotals() {
        setSubFragmentUiState(getString(R.string.statistics_title))
        hideBottomSheet()
        replaceFragment(
            SalaTotaisComposeFragment.newInstance(salaId),
            addToBackStack = true
        )
    }

    fun openOrfaos() {
        val lista       = currentListaFragment() ?: return
        val homensIds   = lista.getOrfaosHomensIds()
        val mulheresIds = lista.getOrfaosMulheresIds()
        setSubFragmentUiState(getString(R.string.orphans_button))
        hideBottomSheet()
        replaceFragment(
            OrfaosFragment.newInstance(
                turmaId             = 0L,
                orfaosHomensIds     = homensIds,
                orfaosMulheresIds   = mulheresIds,
                totalOrfaosHomens   = homensIds.size,
                totalOrfaosMulheres = mulheresIds.size
            ),
            addToBackStack = true
        )
    }

    fun openDeficiencia() {
        setSubFragmentUiState(getString(R.string.disability_button))
        hideBottomSheet()
        // DeficienciaFragment existente só lê de SQLite — usa wrapper Firestore abaixo
        replaceFragment(
            SalaDeficienciaFragment.newInstance(salaId),
            addToBackStack = true
        )
    }

    fun showBottomSheet()  { bottomSheetBehavior.state = BottomSheetBehavior.STATE_EXPANDED }
    fun hideBottomSheet()  {
        if (bottomSheetBehavior.state != BottomSheetBehavior.STATE_HIDDEN)
            bottomSheetBehavior.state = BottomSheetBehavior.STATE_HIDDEN
    }
    fun getIdadeContainer(): LinearLayout = idadeContainer

    // ── Callbacks do Fragment ──────────────────────────────────

    override fun onTotalAlunosChanged(total: Int) { /* opcional: propagar para quem abriu */ }

    // ── Utilitários ────────────────────────────────────────────

    private fun setSubFragmentUiState(title: String) {
        fab.visibility          = View.GONE
        efab.visibility         = View.GONE
        etSearch.visibility     = View.GONE
        etSearch.setText("")
        toolbarTitle.visibility = View.VISIBLE
        toolbarTitle.text       = title
    }

    private fun replaceFragment(fragment: Fragment, addToBackStack: Boolean) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                R.anim.slide_in_right, R.anim.slide_out_left,
                R.anim.slide_in_left,  R.anim.slide_out_right
            )
            .replace(R.id.fragment_container, fragment)
            .apply { if (addToBackStack) addToBackStack(fragment::class.java.simpleName) }
            .commit()
    }

    private fun currentListaFragment(): SalaAlunosListaFragment? =
        supportFragmentManager.findFragmentById(R.id.fragment_container)
                as? SalaAlunosListaFragment

    private fun isLightMode(): Boolean {
        val uiMode = resources.configuration.uiMode
        return (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) !=
                android.content.res.Configuration.UI_MODE_NIGHT_YES
    }
}



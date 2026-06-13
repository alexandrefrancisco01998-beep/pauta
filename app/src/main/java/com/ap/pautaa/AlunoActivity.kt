package com.ap.pautaa

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.Toolbar
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import com.ap.pautaa.alunos.AlunosListaFragment
import com.ap.pautaa.alunos.DeficienciaFragment
import com.ap.pautaa.alunos.OrfaosFragment
import com.ap.pautaa.alunos.TotalsFragment
import com.ap.pautaa.configuracoes.BaseActivity
import com.ap.pautaa.foto.DialogImportarFoto
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.floatingactionbutton.FloatingActionButton

class AlunoActivity : BaseActivity(), AlunosListaFragment.OnTotalAlunosChangedListener {

    private lateinit var appBar: AppBarLayout
    private lateinit var toolbar: Toolbar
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

    private var turmaId: Long = 0
    private var modoExportacao = false

    // Cache dos dados do AlunosListaFragment
    private var cachedBundles: AlunosListaFragment.IdadesBundles? = null
    private var cachedOrfaosHomensIds: ArrayList<Long> = arrayListOf()
    private var cachedOrfaosMulheresIds: ArrayList<Long> = arrayListOf()

    companion object {
        const val EXTRA_TURMA_ID = "TURMA_ID"
        const val RESULT_TOTAL   = "TOTAL_ALUNOS"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        setContentView(R.layout.activity_aluno)

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightMode()

        turmaId = intent.getLongExtra(EXTRA_TURMA_ID, 0)
        if (turmaId == 0L) { finish(); return }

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
            supportFragmentManager.popBackStack()
            return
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
                currentAlunosLista()?.filterByQuery(s?.toString()?.trim() ?: "")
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
                        currentAlunosLista()?.filterTodos()
                    }
                }
                R.id.chip_idade -> {
                    if (supportFragmentManager.findFragmentById(R.id.fragment_container)
                                !is TotalsFragment) openTotals()
                }
                R.id.cb_deficiencia -> {
                    if (supportFragmentManager.findFragmentById(R.id.fragment_container)
                                !is DeficienciaFragment) openDeficiencia()
                }
                R.id.btn_show_orfaos -> {
                    if (supportFragmentManager.findFragmentById(R.id.fragment_container)
                                !is OrfaosFragment) openOrfaos()
                }
            }
        }
    }

    private fun setupFab() {
        fab.setOnClickListener { currentAlunosLista()?.onFabClick() }
        efab.setOnClickListener { abrirDialogImportarFoto() }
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
            if (modoExportacao) sairModoExportacao()
            else entrarModoExportacao()
        }

        chipExportTodos.setOnClickListener {
            startActivity(Intent(this, PdfExportActivity::class.java).apply {
                putExtra("TURMA_ID", turmaId)
                putExtra("FILTRO", "todos")
            })
        }

        chipExportMasculino.setOnClickListener {
            startActivity(Intent(this, PdfExportActivity::class.java).apply {
                putExtra("TURMA_ID", turmaId)
                putExtra("FILTRO", "H")
            })
        }

        chipExportFeminino.setOnClickListener {
            startActivity(Intent(this, PdfExportActivity::class.java).apply {
                putExtra("TURMA_ID", turmaId)
                putExtra("FILTRO", "M")
            })
        }
    }

    private fun entrarModoExportacao() {
        modoExportacao              = true
        chipsScroll.visibility      = View.GONE
        exportacaoScroll.visibility = View.VISIBLE
        etSearch.visibility         = View.GONE
        toolbarTitle.visibility     = View.VISIBLE
        toolbarTitle.text           = "Exportar lista de alunos"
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
                chipTodos.isChecked = true
            }
        }
    }

    // Cache dos dados enquanto AlunosListaFragment ainda está activo
    private fun cacheDadosLista() {
        val lista = currentAlunosLista() ?: return
        cachedBundles           = lista.buildIdadesBundles()
        cachedOrfaosHomensIds   = lista.getOrfaosHomensIds()
        cachedOrfaosMulheresIds = lista.getOrfaosMulheresIds()
    }

    fun showAlunosLista() {
        fab.visibility          = View.VISIBLE
        efab.visibility         = View.VISIBLE
        etSearch.visibility     = View.VISIBLE
        toolbarTitle.visibility = View.GONE
        replaceFragment(AlunosListaFragment.newInstance(turmaId), addToBackStack = false)
    }

    fun openTotals() {
        cacheDadosLista()
        val bundles = cachedBundles ?: return
        setSubFragmentUiState(getString(R.string.statistics_title))
        hideBottomSheet()
        replaceFragment(
            TotalsFragment.newInstance(
                totalHomens        = bundles.totalHomens,
                totalMulheres      = bundles.totalMulheres,
                totalAlunos        = bundles.totalAlunos,
                disciplinaId       = turmaId,
                idadesBundle       = bundles.idadesBundle,
                idadesGeneroBundle = bundles.idadesGeneroBundle
            ),
            addToBackStack = true
        )
    }

    fun openOrfaos() {
        cacheDadosLista()
        val homensIds   = cachedOrfaosHomensIds
        val mulheresIds = cachedOrfaosMulheresIds
        setSubFragmentUiState(getString(R.string.orphans_button))
        hideBottomSheet()
        replaceFragment(
            OrfaosFragment.newInstance(
                turmaId             = turmaId,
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
        replaceFragment(
            DeficienciaFragment.newInstance(turmaId = turmaId, turmaNome = ""),
            addToBackStack = true
        )
    }

    fun showBottomSheet() { bottomSheetBehavior.state = BottomSheetBehavior.STATE_EXPANDED }

    fun hideBottomSheet() {
        if (bottomSheetBehavior.state != BottomSheetBehavior.STATE_HIDDEN)
            bottomSheetBehavior.state = BottomSheetBehavior.STATE_HIDDEN
    }

    fun isBottomSheetVisible(): Boolean =
        bottomSheetBehavior.state == BottomSheetBehavior.STATE_EXPANDED ||
                bottomSheetBehavior.state == BottomSheetBehavior.STATE_HALF_EXPANDED

    fun getIdadeContainer(): LinearLayout = idadeContainer

    private fun abrirDialogImportarFoto() {
        val fragment = currentAlunosLista() ?: return
        DialogImportarFoto.newInstance(
            disciplinaId = turmaId,
            listener     = fragment
        ).show(supportFragmentManager, "DialogImportarFoto")
    }

    override fun onTotalAlunosChanged(total: Int) {
        setResult(RESULT_OK, Intent().putExtra(RESULT_TOTAL, total))
    }

    private fun setSubFragmentUiState(title: String) {
        fab.visibility          = View.GONE
        efab.visibility         = View.GONE
        etSearch.visibility     = View.GONE
        etSearch.setText("")
        toolbarTitle.visibility = View.VISIBLE
        toolbarTitle.text       = title
    }

    private fun replaceFragment(fragment: Fragment, addToBackStack: Boolean) {
        val tag = fragment::class.java.simpleName
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                R.anim.slide_in_right, R.anim.slide_out_left,
                R.anim.slide_in_left,  R.anim.slide_out_right
            )
            .replace(R.id.fragment_container, fragment, tag)
            .apply { if (addToBackStack) addToBackStack(tag) }
            .commit()
    }

    private fun currentAlunosLista(): AlunosListaFragment? {
        val current = supportFragmentManager
            .findFragmentById(R.id.fragment_container)
        if (current is AlunosListaFragment) return current

        for (i in 0 until supportFragmentManager.backStackEntryCount) {
            val name = supportFragmentManager.getBackStackEntryAt(i).name
            val frag = supportFragmentManager.findFragmentByTag(name)
            if (frag is AlunosListaFragment) return frag
        }
        return null
    }

    private fun isLightMode(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uiMode = resources.configuration.uiMode
            (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) !=
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
        } else {
            true
        }
    }
}
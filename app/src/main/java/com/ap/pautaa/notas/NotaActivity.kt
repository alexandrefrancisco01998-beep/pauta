package com.ap.pautaa.notas

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.Toolbar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.F
import com.ap.pautaa.MTHelper
import com.ap.pautaa.R
import com.ap.pautaa.TooltipHelper
import com.ap.pautaa.configuracoes.BaseActivity
import com.ap.pautaa.repositorio.NotaRepository
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale

/**
 * NOTA DE MIGRAÇÃO — activity_nota_rv.xml:
 * `loadingIndicator` + `tabelaContainer` + `headerContainer` + `recyclerNotas`
 * saem; entra um único `composeContainer`.
 *
 * O Lançamento Rápido deixou de ser um Fragment/overlay separado — dava a
 * sensação de serem duas telas, porque recarregava os alunos e trocava o
 * ecrã inteiro por cima. Agora é só um `modoRapido` dentro do [NotaScreen]:
 * número e nome do aluno continuam os mesmos elementos na esquerda, e
 * apenas a zona das células à direita troca de conteúdo. `fragmentOverlay`
 * e o `LancamentoRapidoFragment` já não são usados por esta Activity.
 *
 * A geração de PDF/Word/Excel foi extraída para [CadernetaExporter]. As
 * cores do Compose vêm de [PautaaTheme], que lê o Theme.Pauta (XML) em vez
 * da paleta Material3 por omissão — respeita light/dark automaticamente
 * sem tocar em colors.xml/themes.xml.
 */
class NotaActivity : BaseActivity() {

    private lateinit var notaRepository: NotaRepository
    private lateinit var notasCache: NotasCache
    private lateinit var mtHelper: MTHelper
    private lateinit var alunoHelper: AlunoHelper
    private lateinit var alunosList: List<Aluno>
    private lateinit var store: NotasStore
    private lateinit var exportador: CadernetaExporter

    private var turmaId: Long = -1L
    private var turmaNome: String = ""
    private var disciplinaId: Long = -1L
    private var disciplinaNome: String = ""
    private var professorNome: String = ""

    private val collator = Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY }

    private var mostrarDica by mutableStateOf(false)
    private var modoRapido by mutableStateOf(false)

    private var bytesPendentes: ByteArray? = null

    private val escolherLocalPdf = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { exportarPdf(it) } }

    private val escolherLocalExcel = registerForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri -> uri?.let { gravarPendentes(it, "Excel") } }

    private val escolherLocalWord = registerForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    ) { uri -> uri?.let { gravarPendentes(it, "Word") } }

    // ════════════════════════════════════════════════════════════════
    // LIFECYCLE
    // ════════════════════════════════════════════════════════════════
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_nota_rv)

        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        WindowInsetsControllerCompat(window, window.decorView)
            .isAppearanceLightStatusBars = isLightMode()

        turmaId = intent.getLongExtra("TURMA_ID", -1L)
        turmaNome = intent.getStringExtra("TURMA_NOME") ?: ""
        disciplinaId = intent.getLongExtra("DISCIPLINA_ID", -1L)
        disciplinaNome = intent.getStringExtra("nome") ?: "Disciplina"
        // Vem de Disciplina.prof (campo "Professor" no cadastro/edição da
        // disciplina em DisciplinaActivity) — ver navigateToNotaActivity().
        professorNome = intent.getStringExtra("PROFESSOR_NOME") ?: ""

        if (turmaId == -1L || disciplinaId == -1L) {
            Toast.makeText(this, getString(R.string.erro_ao_carregar_a_turma_ou_disciplina), Toast.LENGTH_SHORT).show()
            finish(); return
        }

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            title = "Notas — $disciplinaNome"
            setDisplayHomeAsUpEnabled(true)
        }

        // ── Lançamento Rápido — agora é só um toggle de estado no mesmo
        //    ecrã, sem abrir Fragment nem recarregar os alunos ───────────
        val btnRapido = findViewById<ImageView>(R.id.btnLancamentoRapido)

        TooltipHelper.mostrarSeNecessario(
            activity = this,
            targetViewId = R.id.btnLancamentoRapido,
            prefKey = "tooltip_lancamento",
            primaryText = "Lançamento rápido",
            secondaryText = "Toque nessa foquete para lançar ou ver notas de forma rápida."
        )
        btnRapido.setOnClickListener {
            modoRapido = !modoRapido
        }
        onBackPressedDispatcher.addCallback(this) {
            if (modoRapido) {
                modoRapido = false
            } else {
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            }
        }

        notaRepository = NotaRepository(this)
        notasCache = NotasCache(notaRepository)
        mtHelper = MTHelper(this)
        alunoHelper = AlunoHelper(this)
        store = NotasStore(notasCache, disciplinaId, lifecycleScope)
        exportador = CadernetaExporter(
            context = this,
            notasCache = notasCache,
            alunosList = { alunosList },
            disciplinaNome = { disciplinaNome },
            turmaId = { turmaId }
        )

        alunosList = alunoHelper.getAlunosByTurma(turmaId)
            .sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }

        val prefs = getSharedPreferences("pautaa_banners_prefs", MODE_PRIVATE)
        mostrarDica = !prefs.getBoolean("banner_nota_activity", false)

        val composeContainer = findViewById<FrameLayout>(R.id.composeContainer)
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                PautaaTheme {
                    NotaScreen(
                        alunos = alunosList,
                        store = store,
                        mostrarDica = mostrarDica,
                        modoRapido = modoRapido,
                        onFecharDica = {
                            mostrarDica = false
                            prefs.edit().putBoolean("banner_nota_activity", true).apply()
                        },
                        onMTAtualizada = { alunoId, nome, tri, mt ->
                            mtHelper.atualizarMTTrimestre(
                                alunoId, nome, turmaId, disciplinaId, disciplinaNome, tri, mt
                            )
                        }
                    )
                }
            }
        }
        composeContainer.addView(composeView)

        lifecycleScope.launch {
            store.carregar(alunosList.map { it.id })
        }
    }

    // ════════════════════════════════════════════════════════════════
    // SINCRONIZAÇÃO REMOTA — notas editadas pelo professor
    // ════════════════════════════════════════════════════════════════
    // onPause (não onDestroy): dispara sempre que o ecrã sai de primeiro
    // plano — trocar de app, voltar atrás, apagar da lista de recentes —
    // ao contrário de onDestroy, que pode não correr em alguns finish()
    // abruptos. O envio em si roda em lifecycleScope (ver NotasStore); se a
    // Activity for destruída a seguir muito rápido, a chamada pode ser
    // cancelada a meio — a nota já está segura localmente de qualquer forma
    // (Room/SQLite via NotasCache), só a notificação em tempo real atrasa.
    override fun onPause() {
        super.onPause()
        if (::store.isInitialized) {
            store.sincronizarPendentes(
                turmaId = turmaId,
                turmaNome = turmaNome,
                disciplinaNome = disciplinaNome,
                professorNome = professorNome
            )
        }
    }

    // ════════════════════════════════════════════════════════════════
    // MENU (Resumo do aluno já vive dentro do NotaScreen via ResumoAlunoSheet)
    // ════════════════════════════════════════════════════════════════
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_notas, menu)
        menu.findItem(R.id.modo_rapido)?.isVisible = false
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.formulla -> {
                val popup = PopupMenu(this, findViewById(R.id.toolbar))
                popup.menu.add("Ensino Primário")
                popup.menu.add("Ensino Secundário")
                popup.setOnMenuItemClickListener {
                    startActivity(Intent(this, F::class.java)); true
                }
                popup.show()
                return true
            }
            R.id.action_export_pdf -> {
                val popup = PopupMenu(this, findViewById(R.id.toolbar))
                popup.menuInflater.inflate(R.menu.menu_exportar, popup.menu)
                popup.setOnMenuItemClickListener { sub ->
                    when (sub.itemId) {
                        R.id.action_pdf -> { escolherLocalPdf.launch(exportador.nomeArquivoPdf()); true }
                        R.id.action_word -> { baixarCadernetaRemota("docx"); true }
                        R.id.action_excel -> { baixarCadernetaRemota("xlsx"); true }
                        else -> false
                    }
                }
                popup.show()
                return true
            }
            android.R.id.home -> { onBackPressedDispatcher.onBackPressed(); return true }
        }
        return super.onOptionsItemSelected(item)
    }

    // ════════════════════════════════════════════════════════════════
    // EXPORTAÇÃO — delega em CadernetaExporter (ver a classe para os detalhes)
    // ════════════════════════════════════════════════════════════════
    private fun exportarPdf(uri: Uri) {
        lifecycleScope.launch {
            exportador.exportarPdf(uri)
                .onSuccess {
                    Toast.makeText(this@NotaActivity, getString(R.string.pdf_exportado_com_sucesso), Toast.LENGTH_LONG).show()
                }
                .onFailure { e ->
                    Toast.makeText(this@NotaActivity, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun baixarCadernetaRemota(formato: String) {
        val ext = if (formato == "xlsx") "xlsx" else "docx"
        Toast.makeText(this, "A gerar $ext…", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            exportador.gerarCadernetaRemota(formato)
                .onSuccess { bytes ->
                    bytesPendentes = bytes
                    val nome = exportador.nomeArquivoRemoto(formato)
                    if (formato == "xlsx") escolherLocalExcel.launch(nome) else escolherLocalWord.launch(nome)
                }
                .onFailure { e ->
                    bytesPendentes = null
                    Toast.makeText(this@NotaActivity, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun gravarPendentes(uri: Uri, tipo: String) {
        val bytes = bytesPendentes ?: return
        lifecycleScope.launch {
            exportador.gravarBytes(uri, bytes)
                .onSuccess {
                    Toast.makeText(this@NotaActivity, "$tipo guardado!", Toast.LENGTH_LONG).show()
                }
                .onFailure { e ->
                    Toast.makeText(this@NotaActivity, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                }
            bytesPendentes = null
        }
    }

    // ════════════════════════════════════════════════════════════════
    // UTIL
    // ════════════════════════════════════════════════════════════════
    private fun isLightMode(): Boolean {
        val nightModeFlags = resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK
        return nightModeFlags != android.content.res.Configuration.UI_MODE_NIGHT_YES
    }
}

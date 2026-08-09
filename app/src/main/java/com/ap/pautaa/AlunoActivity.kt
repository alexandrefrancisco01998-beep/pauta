package com.ap.pautaa

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.WindowInsetsControllerCompat
import com.ap.pautaa.alunos.AlunosListaFragment
import com.ap.pautaa.configuracoes.BaseActivity

/**
 * AlunoActivity - Atividade Host para a gestão de alunos.
 * Toda a lógica de UI, pesquisa, filtros e dados está consolidada no AlunosListaFragment (Compose).
 */
class AlunoActivity : BaseActivity(), AlunosListaFragment.OnTotalAlunosChangedListener {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        
        // Layout simplificado contendo apenas o fragment_container
        setContentView(R.layout.activity_aluno_empty) 

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLightMode()

        val turmaId = intent.getLongExtra("TURMA_ID", 0)
        if (turmaId == 0L) { finish(); return }

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, AlunosListaFragment.newInstance(turmaId), "ALUNOS_FRAG")
                .commit()
        }
    }

    override fun onTotalAlunosChanged(total: Int) {
        setResult(RESULT_OK, Intent().putExtra("TOTAL_ALUNOS", total))
    }

    /**
     * Proxy para o Fragment consolidado.
     */
    fun openTotals() {
        val fragment = supportFragmentManager.findFragmentByTag("ALUNOS_FRAG") as? AlunosListaFragment
        fragment?.setViewMode(AlunosListaFragment.ViewMode.TOTALS)
    }

    fun openOrfaos() {
        val fragment = supportFragmentManager.findFragmentByTag("ALUNOS_FRAG") as? AlunosListaFragment
        fragment?.setViewMode(AlunosListaFragment.ViewMode.ORPHANS)
    }

    fun openDeficiencia() {
        val fragment = supportFragmentManager.findFragmentByTag("ALUNOS_FRAG") as? AlunosListaFragment
        fragment?.setViewMode(AlunosListaFragment.ViewMode.DEFICIENCY)
    }

    override fun onBackPressed() {
        val fragment = supportFragmentManager.findFragmentByTag("ALUNOS_FRAG") as? AlunosListaFragment
        // Se o fragmento estiver em um modo interno (Estatísticas, etc), ele volta para a Lista primeiro.
        if (fragment?.handleBack() == true) return
        super.onBackPressed()
    }
}

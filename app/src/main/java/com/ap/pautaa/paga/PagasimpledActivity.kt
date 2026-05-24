package com.ap.pautaa.paga

import com.ap.pautaa.configuracoes.BaseActivity
import android.content.Intent
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.viewpager2.widget.ViewPager2
import com.ap.pautaa.R
import com.ap.pautaa.sala.ProfessorActivity
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator

class PagasimpledActivity : BaseActivity() {

    private lateinit var viewPager: ViewPager2
    private lateinit var tabLayout: TabLayout
    private lateinit var radioGroupType: RadioGroup
    private lateinit var radioProfessor: RadioButton
    private lateinit var radioEscola: RadioButton
    private lateinit var radioMensal: RadioButton
    private lateinit var radioAnual: RadioButton
    private lateinit var frameMensal: FrameLayout
    private lateinit var frameAnual: FrameLayout
    private lateinit var txtAmount: TextView
    private lateinit var confirma: AppCompatButton


    private var isPlanoMensalSelected = true

    // Preços para Professor
    private val professorMensal = 25
    private val professorAnual = 250

    // Preços para Escola
    private val escolaMensal = 200
    private val escolaAnual = 2000

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.pagasimpled)

        // Inicializar views
        viewPager = findViewById(R.id.view_pager)
        tabLayout = findViewById(R.id.tab_layout)
        radioGroupType = findViewById(R.id.radio_group_type)
        radioProfessor = findViewById(R.id.radio_professor)
        radioEscola = findViewById(R.id.radio_escola)
        confirma = findViewById(R.id.btn_confirm)
        radioMensal = findViewById(R.id.radio_mensal)
        radioAnual = findViewById(R.id.radio_anual)
        frameMensal = findViewById(R.id.frame_mensal)
        frameAnual = findViewById(R.id.frame_anual)
        txtAmount = findViewById(R.id.txt_amount)

        // Listeners para os frames clicáveis
        frameMensal.setOnClickListener {
            selectPlanoMensal()
        }

        frameAnual.setOnClickListener {
            selectPlanoAnual()
        }
        confirma.setOnClickListener {
            val intent = Intent(this, ValidarPagamentoActivity::class.java)
            startActivity(intent)
        }

        // Configurar adapter
        val adapter = PaymentPagerAdapter(this)
        viewPager.adapter = adapter

        // Conectar TabLayout com ViewPager2
        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            tab.text = when (position) {
                0 -> "M-Pesa"
                1 -> "e-Mola"
                else -> ""
            }
        }.attach()

        // Inicializar backgrounds e preço
        updateTypeBackgrounds()
        updatePlanBackgrounds()
        updatePrice()

        // Listener para mudança de tipo (Professor/Escola)
        radioGroupType.setOnCheckedChangeListener { _, _ ->
            updateTypeBackgrounds()
            updatePlanText()
            updatePrice()
        }
    }

    private fun selectPlanoMensal() {
        if (!isPlanoMensalSelected) {
            isPlanoMensalSelected = true
            updatePlanBackgrounds()
            updatePrice()
        }
    }

    private fun selectPlanoAnual() {
        if (isPlanoMensalSelected) {
            isPlanoMensalSelected = false
            updatePlanBackgrounds()
            updatePrice()
        }
    }

    private fun updateTypeBackgrounds() {
        val isProfessorSelected = radioProfessor.isChecked

        if (isProfessorSelected) {
            radioProfessor.setBackgroundResource(R.drawable.option_item_selecto)
            radioEscola.setBackgroundResource(R.drawable.plan_selector_backgroun)
        } else {
            radioProfessor.setBackgroundResource(R.drawable.plan_selector_backgroun)
            radioEscola.setBackgroundResource(R.drawable.option_item_selecto)
        }
    }

    private fun updatePlanBackgrounds() {
        if (isPlanoMensalSelected) {
            radioMensal.setBackgroundResource(R.drawable.option_item_selecto)
            radioAnual.setBackgroundResource(R.drawable.plan_selector_backgroun)
        } else {
            radioMensal.setBackgroundResource(R.drawable.plan_selector_backgroun)
            radioAnual.setBackgroundResource(R.drawable.option_item_selecto)
        }
    }

    private fun updatePrice() {
        val isProfessor = radioProfessor.isChecked

        val price = when {
            isProfessor && isPlanoMensalSelected -> professorMensal
            isProfessor && !isPlanoMensalSelected -> professorAnual
            !isProfessor && isPlanoMensalSelected -> escolaMensal
            else -> escolaAnual
        }

        txtAmount.text = "$price MT"
    }

    private fun updatePlanText() {
        val isProfessor = radioProfessor.isChecked

        if (isProfessor) {
            radioMensal.text = "Plano Mensal\n$professorMensal MT"
            radioAnual.text = "Plano Anual\n$professorAnual MT"
        } else {
            radioMensal.text = "Plano Mensal\n$escolaMensal MT"
            radioAnual.text = "Plano Anual\n$escolaAnual MT"
        }
    }
}


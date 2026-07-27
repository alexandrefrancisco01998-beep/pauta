package com.ap.pautaa.configuracoes

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import com.ap.pautaa.R

/**
 * ConfiguracoesFragment — agora hospeda a tela em Compose (ConfiguracoesScreen)
 * em vez de inflar fragment_configuracoes.xml.
 *
 * Sobre o "piscar": o ComposeView por padrão só define o
 * ViewCompositionStrategy quando é anexado à janela, o que pode gerar um
 * frame em branco/com a cor errada entre o Fragment aparecer e a primeira
 * composição correr — mais visível em modo escuro, porque o fundo branco
 * por defeito pisca antes das cores de @color/color_background (night)
 * entrarem. Duas coisas resolvem isso:
 *
 * 1. setViewCompositionStrategy(DisposeOnViewTreeLifecycleDestroyed) —
 *    garante que a composição corre e é descartada em sincronia com o
 *    ciclo de vida da View do Fragment, e não fica "pendurada" entre
 *    navegações do FragmentManager.
 * 2. O ComposeView já nasce com o background definido a partir do
 *    @color/color_background do tema atual (setBackgroundColor via
 *    android:windowBackground do tema, herdado da Activity) — não
 *    dependemos de recreate() para isso, ver ThemeController.kt.
 *
 * Sub-fragments (PerfilPublicoFragment, etc.) continuam como estavam —
 * a navegação entre eles usa o mesmo childFragmentManager de sempre.
 */
class ConfiguracoesFragment : BaseFragment() {

    companion object {
        fun newInstance() = ConfiguracoesFragment()
    }

    private lateinit var composeView: ComposeView
    private lateinit var subContainer: FrameLayout

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val root = FrameLayout(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        composeView = ComposeView(requireContext()).apply {
            id = View.generateViewId()
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                ConfiguracoesScreen(
                    onBack = { handleBack() },
                    onOpenPublicProfile = { openSubFragment(PerfilPublicoFragment.newInstance()) },
                    onOpenContactInfo = { openSubFragment(InfoContactoFragment.newInstance()) },
                    onOpenPersonalData = { openSubFragment(DadosPessoaisFragment.newInstance()) },
                    onOpenSchoolWork = { openSubFragment(EscolaTrabalhoFragment.newInstance()) },
                    onOpenAccount = { openSubFragment(ContaFragment.newInstance()) }
                )
            }
        }

        // Container real para os sub-fragments existentes (PerfilPublicoFragment,
        // InfoContactoFragment, etc.) — precisam de um id fixo de View, tal como
        // configuracoes_container tinha no XML antigo. Fica oculto até haver
        // algo na back stack.
        subContainer = FrameLayout(requireContext()).apply {
            id = R.id.configuracoes_container
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
        }

        root.addView(composeView)
        root.addView(subContainer)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        childFragmentManager.addOnBackStackChangedListener {
            val hasSubFragment = childFragmentManager.backStackEntryCount > 0
            subContainer.visibility = if (hasSubFragment) View.VISIBLE else View.GONE
            composeView.visibility = if (hasSubFragment) View.GONE else View.VISIBLE
        }
    }

    private fun handleBack() {
        if (childFragmentManager.backStackEntryCount > 0) {
            childFragmentManager.popBackStack()
        } else {
            parentFragmentManager.popBackStack()
        }
    }

    private fun openSubFragment(fragment: Fragment) {
        childFragmentManager.beginTransaction()
            .setCustomAnimations(
                android.R.anim.slide_in_left,
                android.R.anim.fade_out,
                android.R.anim.fade_in,
                android.R.anim.slide_out_right
            )
            .replace(R.id.configuracoes_container, fragment)
            .addToBackStack(null)
            .commit()
    }
}
package com.ap.pautaa.main.ui.onboarding

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.AlunoHelper

/**
 * Wizard de onboarding em 3 passos: Criar Turma -> Criar Disciplina -> Criar Aluno.
 *
 * Decisão de arquitetura: um wizard de estado único (em vez de 3 rotas no
 * NavHost) porque o fluxo é linear, curto, acontece uma única vez na vida do
 * usuário e não precisa de deep-link nem back stack próprio. Isso evita
 * poluir Routes.kt/App.kt com rotas que só existem para esse momento inicial.
 *
 * O onboarding nunca bloqueia: cada passo pode ser pulado ("Agora não"),
 * e uma vez concluído (mesmo pulando tudo) nunca mais aparece — ver
 * [OnboardingPrefs].
 */
@Composable
fun OnboardingScreen(
    onConcluido: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: OnboardingViewModel = viewModel(
        factory = OnboardingViewModel.Factory(context)
    )
    val estado by viewModel.uiState.collectAsState()

    OnboardingHost(
        estado = estado,
        onCriarTurma = viewModel::criarTurma,
        onCriarDisciplina = viewModel::criarDisciplina,
        onCriarAluno = viewModel::criarAluno,
        onPularPasso = viewModel::pularPasso,
        onFinalizar = {
            viewModel.marcarComoVisto()
            onConcluido()
        }
    )
}

@Composable
private fun OnboardingHost(
    estado: OnboardingUiState,
    onCriarTurma: (nome: String, classe: String, descricao: String, diretor: String) -> Unit,
    onCriarDisciplina: (nome: String, professor: String, cargaHoraria: String, detalhes: String) -> Unit,
    onCriarAluno: (nome: String, genero: String, idade: Int) -> Unit,
    onPularPasso: () -> Unit,
    onFinalizar: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            OnboardingTopo(
                passoAtual = estado.passo.ordinal,
                totalPassos = OnboardingPasso.entries.size,
                podePular = estado.passo != OnboardingPasso.CONCLUIDO,
                onPular = onPularPasso,
                onFechar = onFinalizar
            )

            AnimatedContent(
                targetState = estado.passo,
                transitionSpec = {
                    (slideInHorizontally(tween(250)) { it / 4 } + fadeIn(tween(250))) togetherWith
                        (slideOutHorizontally(tween(250)) { -it / 4 } + fadeOut(tween(150)))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "onboarding_passo"
            ) { passo ->
                when (passo) {
                    OnboardingPasso.TURMA -> PassoCriarTurma(
                        carregando = estado.carregando,
                        erro = estado.erro,
                        onConfirmar = onCriarTurma
                    )

                    OnboardingPasso.DISCIPLINA -> PassoCriarDisciplina(
                        nomeTurma = estado.turmaCriada?.nome.orEmpty(),
                        carregando = estado.carregando,
                        erro = estado.erro,
                        onConfirmar = onCriarDisciplina
                    )

                    OnboardingPasso.ALUNO -> PassoCriarAluno(
                        nomeTurma = estado.turmaCriada?.nome.orEmpty(),
                        carregando = estado.carregando,
                        erro = estado.erro,
                        onConfirmar = onCriarAluno
                    )

                    OnboardingPasso.CONCLUIDO -> PassoConcluido(
                        nomeTurma = estado.turmaCriada?.nome.orEmpty(),
                        nomeDisciplina = estado.nomeDisciplinaCriada,
                        nomeAluno = estado.nomeAlunoCriado,
                        onFinalizar = onFinalizar
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingTopo(
    passoAtual: Int,
    totalPassos: Int,
    podePular: Boolean,
    onPular: () -> Unit,
    onFechar: () -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Agora que o Onboarding é acionado pelo usuário a partir da Home
            // (e não mais obrigatório logo após o login), sempre existe uma
            // Home válida por trás — faz sentido poder sair a qualquer
            // momento, não só passo a passo com "Agora não".
            IconButton(onClick = onFechar) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Fechar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Passo ${passoAtual + 1} de $totalPassos",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (podePular) {
                TextButton(onClick = onPular) {
                    Text("Agora não")
                }
            } else {
                Spacer(Modifier.width(48.dp))
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(totalPassos) { indice ->
                val ativo = indice <= passoAtual
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape),
                    color = if (ativo) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {}
            }
        }
    }
}

/**
 * SharedPreferences simples para marcar que o onboarding já foi mostrado
 * (concluído OU pulado) — segue o mesmo padrão de PerfilFotoPrefs em App.kt.
 */
object OnboardingPrefs {
    private const val PREFS = "onboarding_prefs"
    private const val CHAVE_VISTO = "onboarding_visto"

    fun jaFoiVisto(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(CHAVE_VISTO, false)
    }

    fun marcarComoVisto(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CHAVE_VISTO, true)
            .apply()
    }
}

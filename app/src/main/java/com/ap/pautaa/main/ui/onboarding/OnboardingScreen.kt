package com.ap.pautaa.main.ui.onboarding

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.main.theme.AppTheme

/**
 * Wizard de onboarding em 3 passos:
 * Criar Turma -> Criar Disciplina -> Criar Aluno.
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
        onInserirAlunosExemplo = viewModel::inserirAlunosExemplo,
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
    onCriarTurma: (
        nome: String,
        classe: String,
        descricao: String,
        diretor: String
    ) -> Unit,
    onCriarDisciplina: (
        nome: String,
        professor: String,
        cargaHoraria: String,
        detalhes: String
    ) -> Unit,
    onCriarAluno: (
        nome: String,
        genero: String,
        idade: Int
    ) -> Unit,
    onInserirAlunosExemplo: () -> Unit,
    onPularPasso: () -> Unit,
    onFinalizar: () -> Unit
) {
    // Ação "Continuar" do passo atualmente visível.
    var acaoContinuar by remember {
        mutableStateOf<PassoAcaoContinuar?>(null)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            OnboardingTopo(
                passoAtual = estado.passo.ordinal,
                totalPassos = OnboardingPasso.entries.size,
                podePular = estado.passo != OnboardingPasso.CONCLUIDO,
                continuarHabilitado =
                    estado.passo != OnboardingPasso.CONCLUIDO &&
                            acaoContinuar?.habilitado == true,
                continuarCarregando = estado.carregando,
                onPular = onPularPasso,
                onFechar = onFinalizar,
                onContinuar = {
                    acaoContinuar?.onClick?.invoke()
                }
            )

            AnimatedContent(
                targetState = estado.passo,
                transitionSpec = {
                    (
                            slideInHorizontally(tween(250)) {
                                it / 4
                            } + fadeIn(tween(250))
                            ) togetherWith (
                            slideOutHorizontally(tween(250)) {
                                -it / 4
                            } + fadeOut(tween(150))
                            )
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
                        onConfirmar = onCriarTurma,
                        onAcaoContinuarChange = {
                            acaoContinuar = it
                        }
                    )

                    OnboardingPasso.DISCIPLINA -> PassoCriarDisciplina(
                        nomeTurma = estado.turmaCriada?.nome.orEmpty(),
                        carregando = estado.carregando,
                        erro = estado.erro,
                        onConfirmar = onCriarDisciplina,
                        onAcaoContinuarChange = {
                            acaoContinuar = it
                        }
                    )

                    OnboardingPasso.ALUNO -> PassoCriarAluno(
                        nomeTurma = estado.turmaCriada?.nome.orEmpty(),
                        carregando = estado.carregando,
                        erro = estado.erro,
                        onConfirmar = onCriarAluno,
                        onInserirExemplo = onInserirAlunosExemplo,
                        onAcaoContinuarChange = {
                            acaoContinuar = it
                        }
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

/**
 * Estado da ação "Continuar" exposta pelo passo atual
 * ao header fixo do topo.
 */
internal data class PassoAcaoContinuar(
    val habilitado: Boolean,
    val onClick: () -> Unit
)

@Composable
private fun OnboardingTopo(
    passoAtual: Int,
    totalPassos: Int,
    podePular: Boolean,
    continuarHabilitado: Boolean,
    continuarCarregando: Boolean,
    onPular: () -> Unit,
    onFechar: () -> Unit,
    onContinuar: () -> Unit
) {
    Column(
        modifier = Modifier.padding(
            horizontal = 24.dp,
            vertical = 12.dp
        )
    ) {

        // Barra de progresso visual.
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

        Spacer(
            modifier = Modifier.height(16.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            if (podePular) {
                OutlinedButton(
                    onClick = onPular,
                    shape = RoundedCornerShape(
                        topStart = 50f,
                        bottomStart = 50f
                    ),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary
                    ),
                    contentPadding = ButtonDefaults.ContentPadding
                ) {
                    Text(
                        text = stringResource(
                            R.string.onboarding_btn_agora_nao
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            OutlinedButton(
                onClick = onFechar,
                shape = RoundedCornerShape(
                    topEnd = 50f,
                    bottomEnd = 50f
                ),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.primary
                ),
                contentPadding = ButtonDefaults.ContentPadding
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(
                        R.string.onboarding_btn_fechar
                    )
                )
            }

            Spacer(
                modifier = Modifier.weight(1f)
            )

            // Botão Continuar.
            // A largura é determinada pelo conteúdo para evitar
            // que o texto seja cortado.
            Surface(
                onClick = onContinuar,
                enabled = continuarHabilitado,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.wrapContentWidth()
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = 20.dp,
                        vertical = 10.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    if (continuarCarregando) {

                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            strokeWidth = 2.dp
                        )

                    } else {

                        Text(
                            text = stringResource(
                                R.string.onboarding_btn_continuar
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false
                        )

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

/**
 * SharedPreferences simples para marcar que o onboarding
 * já foi mostrado (concluído OU pulado).
 */
object OnboardingPrefs {

    private const val PREFS = "onboarding_prefs"
    private const val CHAVE_VISTO = "onboarding_visto"

    fun jaFoiVisto(context: Context): Boolean {
        return context
            .getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE
            )
            .getBoolean(
                CHAVE_VISTO,
                false
            )
    }

    fun marcarComoVisto(context: Context) {
        context
            .getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE
            )
            .edit()
            .putBoolean(
                CHAVE_VISTO,
                true
            )
            .apply()
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingScreenPreview() {
    AppTheme {
        OnboardingHost(
            estado = OnboardingUiState(),

            onCriarTurma = {
                    _, _, _, _ ->
            },

            onCriarDisciplina = {
                    _, _, _, _ ->
            },

            onCriarAluno = {
                    _, _, _ ->
            },

            onInserirAlunosExemplo = {},

            onPularPasso = {},

            onFinalizar = {}
        )
    }
}
package com.ap.pautaa.perfil.bottomsheets

import android.app.Activity
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.Fragment

fun Fragment.abrirCardInteracaoExemplo(
    card: CardInteracao,
    userId: String?,
    ehDono: Boolean,
    escalaoAtual: String,
    anoInicioServico: String,
    especialidadeAtual: String
) {
    val container = view as? ViewGroup ?: return

    val composeView = ComposeView(requireContext()).apply {
        setContent {
            val fecharSheet = {
                container.removeView(this@apply)
            }

            when (card) {
                CardInteracao.ULTIMA_AVALIACAO -> {
                    UltimaAvaliacaoBottomSheet(
                        userId = userId.orEmpty(),
                        ehDono = ehDono,
                        onDismiss = fecharSheet
                    )
                }

                CardInteracao.CERTIFICADOS -> {
                    CertificadosBottomSheet(
                        userId = userId.orEmpty(),
                        ehDono = ehDono,
                        onDismiss = fecharSheet
                    )
                }

                CardInteracao.ZIP -> {
                    MinhaZipBottomSheet(
                        userId = userId.orEmpty(),
                        ehDono = ehDono,
                        onDismiss = fecharSheet
                    )
                }

                CardInteracao.ESCALAO -> {
                    EscalaoBottomSheet(
                        userId = userId.orEmpty(),
                        escalaoAtual = escalaoAtual,
                        ehDono = ehDono,
                        onDismiss = fecharSheet
                    )
                }

                CardInteracao.ANOS_SERVICO -> {
                    AnosServicoBottomSheet(
                        userId = userId.orEmpty(),
                        anoInicioAtual = anoInicioServico,
                        ehDono = ehDono,
                        onDismiss = fecharSheet
                    )
                }

                CardInteracao.ESPECIALIDADE -> {
                    EspecialidadeBottomSheet(
                        userId = userId.orEmpty(),
                        especialidadeAtual = especialidadeAtual,
                        ehDono = ehDono,
                        onDismiss = fecharSheet
                    )
                }
            }
        }
    }

    container.addView(composeView)
}

fun Activity.abrirCardInteracaoExemplo(
    card: CardInteracao,
    userId: String?,
    ehDono: Boolean,
    escalaoAtual: String,
    anoInicioServico: String,
    especialidadeAtual: String
) {
    val container = findViewById<ViewGroup>(android.R.id.content)

    val composeView = ComposeView(this).apply {
        setContent {
            val fecharSheet = {
                container.removeView(this@apply)
            }

            when (card) {
                CardInteracao.ULTIMA_AVALIACAO -> {
                    UltimaAvaliacaoBottomSheet(
                        userId = userId.orEmpty(),
                        ehDono = ehDono,
                        onDismiss = fecharSheet
                    )
                }

                CardInteracao.CERTIFICADOS -> {
                    CertificadosBottomSheet(
                        userId = userId.orEmpty(),
                        ehDono = ehDono,
                        onDismiss = fecharSheet
                    )
                }

                CardInteracao.ZIP -> {
                    MinhaZipBottomSheet(
                        userId = userId.orEmpty(),
                        ehDono = ehDono,
                        onDismiss = fecharSheet
                    )
                }

                CardInteracao.ESCALAO -> {
                    EscalaoBottomSheet(
                        userId = userId.orEmpty(),
                        escalaoAtual = escalaoAtual,
                        ehDono = ehDono,
                        onDismiss = fecharSheet
                    )
                }

                CardInteracao.ANOS_SERVICO -> {
                    AnosServicoBottomSheet(
                        userId = userId.orEmpty(),
                        anoInicioAtual = anoInicioServico,
                        ehDono = ehDono,
                        onDismiss = fecharSheet
                    )
                }

                CardInteracao.ESPECIALIDADE -> {
                    EspecialidadeBottomSheet(
                        userId = userId.orEmpty(),
                        especialidadeAtual = especialidadeAtual,
                        ehDono = ehDono,
                        onDismiss = fecharSheet
                    )
                }
            }
        }
    }

    container.addView(composeView)
}
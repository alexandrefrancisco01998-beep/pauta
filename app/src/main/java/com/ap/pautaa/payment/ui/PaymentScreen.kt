package com.ap.pautaa.payment.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.payment.model.PaymentMethod
import com.ap.pautaa.payment.model.PaymentUiState
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/* ════════════════════════════════════════════════════════════════════════
 *  PLANOS
 * ════════════════════════════════════════════════════════════════════════ */

data class PlanoSubscricao(
    val id: String,
    val nomeResId: Int,
    val preco: Double,
    val featureResIds: List<Int>,
    val badgePadraoResId: Int? = null
)

private val PlanosDisponiveis = listOf(
    PlanoSubscricao(
        id = "Individual",
        nomeResId = R.string.plano_individual_nome,
        preco = 46.76,
        featureResIds = listOf(
            R.string.plano_feature_pdfs_individuais,
            R.string.plano_feature_mapas_trimestrais,
            R.string.plano_feature_backup_nuvem
        )
    ),
    PlanoSubscricao(
        id = "Super Turma",
        nomeResId = R.string.plano_super_turma_nome,
        preco = 197.00,
        featureResIds = listOf(
            R.string.plano_feature_tudo_individual,
            R.string.plano_feature_salas_colaborativas,
            R.string.plano_feature_ate_5_professores,
            R.string.plano_feature_economize_40
        ),
        badgePadraoResId = R.string.badge_recomendado
    ),
    PlanoSubscricao(
        id = "Super Escola",
        nomeResId = R.string.plano_super_escola_nome,
        preco = 546.76,
        featureResIds = listOf(
            R.string.plano_feature_tudo_super_turma,
            R.string.plano_feature_professores_ilimitados,
            R.string.plano_feature_painel_admin
        )
    )
)

/* ════════════════════════════════════════════════════════════════════════
 *  ROOT
 * ════════════════════════════════════════════════════════════════════════ */

@Composable
fun PaymentScreen(onBack: () -> Unit) {
    var planoParaPagarId by rememberSaveable { mutableStateOf<String?>(null) }
    val plano = PlanosDisponiveis.find { it.id == planoParaPagarId }

    if (plano == null) {
        PlanosScreen(
            planos = PlanosDisponiveis,
            onIrParaPagamento = { planoParaPagarId = it.id }
        )
    } else {
        PagamentoScreen(
            planoNome = stringResource(plano.nomeResId),
            planoValor = plano.preco,
            onVoltarPlanos = { planoParaPagarId = null }
        )
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  ECRÃ 1 — Lista de planos
 * ════════════════════════════════════════════════════════════════════════ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanosScreen(
    planos: List<PlanoSubscricao>,
    onIrParaPagamento: (PlanoSubscricao) -> Unit
) {
    var idSelecionado by rememberSaveable { mutableStateOf(planos[1].id) }
    val selecionado = planos.find { it.id == idSelecionado } ?: planos[1]

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.payment_titulo_assinatura),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.payment_subtitulo_compare),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(4.dp))

            planos.forEach { plano ->
                val isSelecionado = plano.id == selecionado.id

                val badgeResId: Int? = when {
                    plano.badgePadraoResId != null && selecionado.id == "Super Turma" -> plano.badgePadraoResId
                    plano.id == "Individual" && selecionado.id == "Individual" -> R.string.badge_economico
                    plano.id == "Super Escola" && selecionado.id == "Super Escola" -> R.string.badge_colaborativo
                    else -> null
                }

                CartaoPlano(
                    plano = plano,
                    selecionado = isSelecionado,
                    badge = badgeResId?.let { stringResource(it) },
                    onSelecionar = { idSelecionado = plano.id },
                    onObter = { onIrParaPagamento(plano) }
                )
            }
        }
    }
}

@Composable
private fun CartaoPlano(
    plano: PlanoSubscricao,
    selecionado: Boolean,
    badge: String?,
    onSelecionar: () -> Unit,
    onObter: () -> Unit
) {
    val borderColor = if (selecionado) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val borderWidth = if (selecionado) 2.dp else 0.5.dp

    val nomePlanoString = stringResource(plano.nomeResId)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(borderWidth, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onSelecionar),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        if (badge != null) {
            val badgeColor = when (badge) {
                stringResource(R.string.badge_recomendado) -> Brush.horizontalGradient(
                    listOf(Color(0xFF9C27B0), Color(0xFFE040FB))
                )
                stringResource(R.string.badge_economico) -> Brush.horizontalGradient(
                    listOf(Color(0xFF1565C0), Color(0xFF1976D2))
                )
                stringResource(R.string.badge_colaborativo) -> Brush.horizontalGradient(
                    listOf(Color(0xFF2E7D32), Color(0xFF388E3C))
                )
                else -> Brush.horizontalGradient(listOf(Color.Gray, Color.DarkGray))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(badgeColor)
                    .padding(horizontal = 16.dp, vertical = 7.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = 1.sp
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = nomePlanoString,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.payment_preco_formato, plano.preco),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )

            plano.featureResIds.forEach { featureResId ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(featureResId),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val labelBotao = stringResource(R.string.payment_btn_obter, nomePlanoString.uppercase())
            if (selecionado) {
                Button(
                    onClick = onObter,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(labelBotao, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                }
            } else {
                OutlinedButton(
                    onClick = onObter,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(labelBotao, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                }
            }
        }
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  ECRÃ 2 — Formulário de pagamento
 * ════════════════════════════════════════════════════════════════════════ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PagamentoScreen(
    planoNome: String,
    planoValor: Double,
    onVoltarPlanos: () -> Unit,
    viewModel: PaymentViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val metodoSelecionado by viewModel.selectedMethod.collectAsState()

    val nomeUsuario = remember { FirebaseAuth.getInstance().currentUser?.displayName ?: "" }
    var telefone by rememberSaveable { mutableStateOf("") }
    var erroTelefone by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val timeoutStr = stringResource(R.string.payment_timeout_msg)

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is PaymentUiState.Error -> scope.launch { snackbarHostState.showSnackbar(state.message) }
            is PaymentUiState.Timeout -> scope.launch {
                snackbarHostState.showSnackbar(timeoutStr)
            }
            else -> Unit
        }
    }

    val formEditavel = uiState is PaymentUiState.Idle || uiState is PaymentUiState.Error

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) { Snackbar(it) } }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Text(
                        text = stringResource(R.string.payment_metodo_titulo),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PaymentMethod.entries.forEach { metodo ->
                            CartaoMetodo(
                                metodo = metodo,
                                selecionado = metodo == metodoSelecionado,
                                enabled = formEditavel,
                                onClick = { viewModel.selectMethod(metodo) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                item {
                    Text(
                        text = stringResource(R.string.payment_numero_metodo, metodoSelecionado.label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    OutlinedTextField(
                        value = telefone,
                        onValueChange = { telefone = it; erroTelefone = null },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = formEditavel,
                        placeholder = {
                            Text(
                                when (metodoSelecionado) {
                                    PaymentMethod.MPESA -> stringResource(R.string.payment_placeholder_mpesa)
                                    PaymentMethod.EMOLA -> stringResource(R.string.payment_placeholder_emola)
                                }
                            )
                        },
                        singleLine = true,
                        isError = erroTelefone != null,
                        supportingText = erroTelefone?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                }
                item {
                    OutlinedTextField(
                        value = "%.2f".format(planoValor),
                        onValueChange = {},
                        modifier = Modifier.fillMaxWidth(),
                        enabled = false,
                        label = { Text(stringResource(R.string.payment_label_valor)) },
                        supportingText = { Text(stringResource(R.string.payment_supporting_plano, planoNome)) }
                    )
                }
                if (nomeUsuario.isNotEmpty()) {
                    item {
                        OutlinedTextField(
                            value = nomeUsuario,
                            onValueChange = {},
                            modifier = Modifier.fillMaxWidth(),
                            enabled = false,
                            label = { Text(stringResource(R.string.payment_label_nome)) }
                        )
                    }
                }

                item {
                    when (val state = uiState) {
                        is PaymentUiState.Success -> ResultadoPagamento(
                            titulo = stringResource(R.string.payment_sucesso_titulo),
                            referencia = stringResource(R.string.payment_ref_formato, state.response.reference ?: state.response.transactionId ?: "-"),
                            estado = stringResource(R.string.payment_estado_pago)
                        )
                        is PaymentUiState.Pending -> ResultadoPendente()
                        else -> Unit
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (uiState !is PaymentUiState.Success) {
                            val erroInvalido = stringResource(R.string.payment_erro_numero_invalido, metodoSelecionado.label)
                            Button(
                                onClick = {
                                    erroTelefone = null
                                    val telefoneLimpo = telefone.replace("\\s".toRegex(), "")
                                    val regexMpesa = Regex("^(\\+?258)?8[45]\\d{7}$")
                                    val regexEmola = Regex("^(\\+?258)?8[67]\\d{7}$")

                                    val eValido = when (metodoSelecionado) {
                                        PaymentMethod.MPESA -> regexMpesa.matches(telefoneLimpo)
                                        PaymentMethod.EMOLA -> regexEmola.matches(telefoneLimpo)
                                    }

                                    if (!eValido) {
                                        erroTelefone = erroInvalido
                                    } else {
                                        viewModel.processPayment(
                                            context = context,
                                            amount = planoValor,
                                            phone = telefoneLimpo,
                                            customerName = nomeUsuario
                                        )
                                    }
                                },
                                enabled = formEditavel,
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (uiState is PaymentUiState.Loading) stringResource(R.string.payment_btn_processando) else stringResource(R.string.payment_btn_pagar))
                            }
                        }

                        if (uiState is PaymentUiState.Success || uiState is PaymentUiState.Error || uiState is PaymentUiState.Timeout) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.resetState()
                                    telefone = ""
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(stringResource(R.string.payment_btn_nova_tentativa))
                            }
                        }

                        OutlinedButton(
                            onClick = onVoltarPlanos,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(stringResource(R.string.payment_btn_alterar_plano))
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState is PaymentUiState.Loading,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                OverlayProgresso(mensagem = stringResource(R.string.payment_overlay_processando))
            }
        }
    }
}

@Composable
private fun CartaoMetodo(
    metodo: PaymentMethod,
    selecionado: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clickable(enabled = enabled, onClick = onClick)
            .border(
                width = if (selecionado) 2.dp else 1.dp,
                color = if (selecionado) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(14.dp)
            ),
        colors = CardDefaults.cardColors(
            containerColor = if (selecionado) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = metodo.label,
                fontWeight = FontWeight.Bold,
                color = if (selecionado) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            if (selecionado) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = "Selecionado",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ResultadoPagamento(
    titulo: String,
    referencia: String,
    estado: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(titulo, fontWeight = FontWeight.Bold)
                Text(referencia, style = MaterialTheme.typography.bodySmall)
                Text(estado, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ResultadoPendente() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.HourglassTop,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.payment_pendente_msg),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun OverlayProgresso(mensagem: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator()
                Text(mensagem, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
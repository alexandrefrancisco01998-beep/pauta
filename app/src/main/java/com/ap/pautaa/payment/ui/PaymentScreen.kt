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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.payment.model.PaymentMethod
import com.ap.pautaa.payment.model.PaymentUiState
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/* ════════════════════════════════════════════════════════════════════════
 *  PLANOS — substitui os botões estáticos do activity_subscription.xml
 * ════════════════════════════════════════════════════════════════════════ */

data class PlanoSubscricao(
    val nome: String,
    val preco: Double,
    val features: List<String>,
    /* Badge estático (ex: "RECOMENDADO"). Quando null, a badge é calculada
       dinamicamente com base no plano selecionado — ver CartaoPlano. */
    val badgePadrao: String? = null
)

private val PlanosDisponiveis = listOf(
    PlanoSubscricao(
        nome = "Individual",
        preco = 46.76,
        features = listOf(
            "PDFs de turmas individuais",
            "Mapas Trimestrais",
            "Backup automático na nuvem"
        )
    ),
    PlanoSubscricao(
        nome = "Super Turma",
        preco = 197.00,
        features = listOf(
            "Tudo do plano Individual",
            "Salas colaborativas ilimitadas",
            "Até 5 professores",
            "Economize até 40% face ao Individual"
        ),
        badgePadrao = "RECOMENDADO"
    ),
    PlanoSubscricao(
        nome = "Super Escola",
        preco = 546.76,
        features = listOf(
            "Tudo do plano Super Turma",
            "Professores ilimitados",
            "Painel administrativo da escola"
        )
    )
)

/* ════════════════════════════════════════════════════════════════════════
 *  ROOT — equivalente ao antigo PaymentActivity: alterna entre a lista de
 *  planos e o formulário de pagamento (equivalente à FragmentTransaction)
 * ════════════════════════════════════════════════════════════════════════ */

@Composable
fun PaymentScreen(onBack: () -> Unit) {
    // null = ainda na tela de planos; non-null = foi para o pagamento
    var planoParaPagar by rememberSaveable { mutableStateOf<String?>(null) }
    val plano = PlanosDisponiveis.find { it.nome == planoParaPagar }

    if (plano == null) {
        PlanosScreen(
            planos = PlanosDisponiveis,
            onIrParaPagamento = { planoParaPagar = it.nome },
            onBack = onBack
        )
    } else {
        PagamentoScreen(
            planoNome = plano.nome,
            planoValor = plano.preco,
            onBack = { planoParaPagar = null }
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
    onIrParaPagamento: (PlanoSubscricao) -> Unit,
    onBack: () -> Unit
) {
    // Super Turma selecionado por padrão (índice 1)
    var nomeSelecionado by rememberSaveable { mutableStateOf(planos[1].nome) }
    val selecionado = planos.find { it.nome == nomeSelecionado } ?: planos[1]

    // Super Escola só é clicável quando Individual está selecionado
    val escolaAtivada = selecionado.nome == "Individual"

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Assinatura",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "COMPARE OS PLANOS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(4.dp))

            planos.forEach { plano ->
                val isSelecionado = plano.nome == selecionado.nome
                val isEscola = plano.nome == "Super Escola"
                val habilitado = !isEscola || escolaAtivada

                // Badge dinâmica por plano e estado
                val badge: String? = when {
                    plano.badgePadrao != null && selecionado.nome == "Super Turma" -> plano.badgePadrao
                    plano.nome == "Individual" && selecionado.nome == "Individual" -> "ECONÓMICO"
                    plano.nome == "Super Escola" && escolaAtivada -> "COLABORATIVO"
                    else -> null
                }

                CartaoPlano(
                    plano = plano,
                    selecionado = isSelecionado,
                    badge = badge,
                    habilitado = habilitado,
                    onSelecionar = { if (habilitado) nomeSelecionado = plano.nome },
                    onObter = { if (habilitado) onIrParaPagamento(plano) }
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
    habilitado: Boolean,
    onSelecionar: () -> Unit,
    onObter: () -> Unit
) {
    val borderColor = when {
        selecionado -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val borderWidth = if (selecionado) 2.dp else 0.5.dp

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(borderWidth, borderColor, RoundedCornerShape(16.dp))
            .clickable(enabled = habilitado, onClick = onSelecionar),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        // Badge no topo do card
        if (badge != null) {
            val badgeColor = when (badge) {
                "RECOMENDADO" -> Brush.horizontalGradient(
                    listOf(Color(0xFF9C27B0), Color(0xFFE040FB))
                )
                "ECONÓMICO"   -> Brush.horizontalGradient(
                    listOf(Color(0xFF1565C0), Color(0xFF1976D2))
                )
                "COLABORATIVO" -> Brush.horizontalGradient(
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
            // Nome e preço
            Text(
                text = plano.nome,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (habilitado) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
            Text(
                text = "%.2f MT / mês".format(plano.preco),
                style = MaterialTheme.typography.bodyMedium,
                color = if (habilitado) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            )

            // Features
            plano.features.forEach { feature ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (habilitado) MaterialTheme.colorScheme.primary
                               else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = feature,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (habilitado) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
            }

            // Botão
            val labelBotao = "OBTER ${plano.nome.uppercase()}"
            if (habilitado) {
                Button(
                    onClick = onObter,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(labelBotao, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                }
            } else {
                // Botão desativado (Super Escola quando Individual não selecionado)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelBotao,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }
    }
}

/* ════════════════════════════════════════════════════════════════════════
 *  ECRÃ 2 — Formulário de pagamento (equivalente ao PaymentFragment)
 * ════════════════════════════════════════════════════════════════════════ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PagamentoScreen(
    planoNome: String,
    planoValor: Double,
    onBack: () -> Unit,
    viewModel: PaymentViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val metodoSelecionado by viewModel.selectedMethod.collectAsState()

    val nomeUsuario = remember { FirebaseAuth.getInstance().currentUser?.displayName ?: "" }
    var telefone by rememberSaveable { mutableStateOf("") }
    var erroTelefone by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Mostra erros/timeout como Snackbar, igual ao Snackbar.make() do Fragment original.
    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is PaymentUiState.Error -> scope.launch { snackbarHostState.showSnackbar(state.message) }
            is PaymentUiState.Timeout -> scope.launch {
                snackbarHostState.showSnackbar("Tempo esgotado. Tente novamente.")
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
                        text = "Método de pagamento",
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
                        text = "Número ${metodoSelecionado.label}",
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
                                    PaymentMethod.MPESA -> "Formato: +258 84/85 XXX XXXX"
                                    PaymentMethod.EMOLA -> "Formato: +258 86/87 XXX XXXX"
                                }
                            )
                        },
                        singleLine = true,
                        isError = erroTelefone != null,
                        supportingText = erroTelefone?.let { { Text(it) } },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = KeyboardType.Phone
                        )
                    )
                }
                item {
                    OutlinedTextField(
                        value = "%.2f".format(planoValor),
                        onValueChange = {},
                        modifier = Modifier.fillMaxWidth(),
                        enabled = false,
                        label = { Text("Valor") },
                        supportingText = { Text("Plano $planoNome") }
                    )
                }
                if (nomeUsuario.isNotEmpty()) {
                    item {
                        OutlinedTextField(
                            value = nomeUsuario,
                            onValueChange = {},
                            modifier = Modifier.fillMaxWidth(),
                            enabled = false,
                            label = { Text("Nome") }
                        )
                    }
                }

                item {
                    when (val state = uiState) {
                        is PaymentUiState.Success -> ResultadoPagamento(
                            sucesso = true,
                            titulo = "Pagamento confirmado!",
                            referencia = "Ref: ${state.response.reference ?: state.response.transactionId ?: "-"}",
                            estado = "Estado: Pago"
                        )
                        is PaymentUiState.Pending -> ResultadoPendente()
                        else -> Unit
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (uiState !is PaymentUiState.Success) {
                            Button(
                                onClick = {
                                    erroTelefone = null
                                    if (telefone.isBlank()) {
                                        erroTelefone = "Introduza o número"
                                    } else {
                                        viewModel.processPayment(
                                            amount = planoValor,
                                            phone = telefone,
                                            customerName = nomeUsuario
                                        )
                                    }
                                },
                                enabled = formEditavel,
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (uiState is PaymentUiState.Loading) "A processar…" else "Pagar")
                            }
                        }
                        if (uiState is PaymentUiState.Success || uiState is PaymentUiState.Error) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.resetState()
                                    telefone = ""
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Nova tentativa")
                            }
                        }
                    }
                }
            }

            // Overlay de progresso — equivalente ao lottieOverlay do Fragment.
            AnimatedVisibility(
                visible = uiState is PaymentUiState.Loading || uiState is PaymentUiState.Pending,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                OverlayProgresso(
                    mensagem = if (uiState is PaymentUiState.Pending) {
                        "A aguardar confirmação…"
                    } else {
                        "A processar pagamento…"
                    }
                )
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
    sucesso: Boolean,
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
                "Confirma o pagamento no teu telemóvel para continuar.",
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

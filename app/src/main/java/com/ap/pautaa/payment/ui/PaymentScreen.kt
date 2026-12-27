package com.ap.pautaa.payment.ui

import android.os.Bundle
import com.ap.pautaa.R
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDecoration
import java.util.Locale
import kotlin.math.floor
import android.app.Activity
import androidx.compose.ui.res.stringResource
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.delay

private val Tinta = Color(0xFF1C1B17)
private val AzulPlano = Color(0xFF1857AD)
private val Roxo = Color(0xFF9C27B0)
private val Cinzento = Color(0xFF666666)
private val Fundo = Color(0xFFF3F3F3)
private val Borda = Color(0xFFC6C6C6)
private val Cores = lightColorScheme(
    primary = AzulPlano, onPrimary = Color.White,
    background = Color.White, surface = Color.White, onSurface = Tinta
)

private data class Plan(val id: String, val nameResId: Int, val price: Double, val perkResIds: List<Int>)

@Composable
private fun Plan.localizedName(): String = stringResource(nameResId)

@Composable
private fun Plan.localizedPerks(): List<String> = perkResIds.map { stringResource(it) }

private val plans = listOf(
    Plan(
        id = "individual",
        nameResId = R.string.plan_individual_nome,
        price = 46.76,
        perkResIds = listOf(
            R.string.plan_perk_pdf_individuais,
            R.string.plan_perk_mapas_trimestrais,
            R.string.plan_perk_backup_nuvem
        )
    ),
    Plan(
        id = "turma",
        nameResId = R.string.plan_turma_nome,
        price = 197.00,
        perkResIds = listOf(
            R.string.plan_perk_tudo_individual,
            R.string.plan_perk_salas_colaborativas,
            R.string.plan_perk_ate_5_professores,
            R.string.plan_perk_economize_40
        )
    ),
    Plan(
        id = "escola",
        nameResId = R.string.plan_escola_nome,
        price = 546.76,
        perkResIds = listOf(
            R.string.plan_perk_tudo_super_turma,
            R.string.plan_perk_professores_ilimitados,
            R.string.plan_perk_painel_administracao
        )
    )
)
private data class Metodo(val id: String, val name: String, val regex: Regex, val hint: String)
private val metodos = listOf(
    Metodo("mpesa", "M-Pesa", Regex("8[45]\\d{7}"), "84 ou 85"),
    Metodo("emola", "e-Mola", Regex("8[678]\\d{7}"), "86, 87 ou 88")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseAppCheck.getInstance()
            .installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
        enableEdgeToEdge()
        setContent { PaymentScreen() }
    }
}

/* Só mude para true DEPOIS de a Cloud Function aplicar o desconto. */
private const val DESCONTO_NO_SERVIDOR = false

private fun metodoDe(numero: String) = metodos.firstOrNull { it.regex.matches(numero) }
private fun formatar(n: String) = "+258 ${n.take(2)} ${n.drop(2).take(3)} ${n.drop(5)}"
private fun Plan.preco(descontoPct: Int): Double = if (descontoPct > 0) floor(price * (100 - descontoPct)) / 100.0 else price
private fun mt(valor: Double) = String.format(Locale.US, "%.2f MT", valor)

private enum class Ecra { PLANOS, NUMEROS, OFERTA }

@Composable
fun PaymentScreen(
    onBack: (() -> Unit)? = null,
    vm: PaymentViewModel = viewModel()
) {
    Conteudo(onBack, vm)
}

@Composable
private fun Conteudo(onBack: (() -> Unit)?, vm: PaymentViewModel) {
    val context = LocalContext.current
    LaunchedEffect(vm.state) {
        if (vm.state == PayState.PAID) {
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (uid != null) {
                ProStatusChecker.invalidateCache(uid)
                ProStatusChecker.init(context)
            }
            delay(1500)
            onBack?.invoke()
        }
    }
    val sair: () -> Unit = onBack ?: { (context as? Activity)?.finish() }

    val utilizador = FirebaseAuth.getInstance().currentUser
    val uid = utilizador?.uid
    val prefs = remember { context.getSharedPreferences("numeros_pagamento", Context.MODE_PRIVATE) }
    var numeros by remember(uid) {
        mutableStateOf(prefs.getString("lista_$uid", "").orEmpty().split(",").filter { it.isNotEmpty() })
    }
    var numero by remember(uid) { mutableStateOf(prefs.getString("atual_$uid", "").orEmpty()) }

    // Sincronizar números com o Firebase Realtime Database
    LaunchedEffect(uid) {
        if (!uid.isNullOrBlank()) {
            FirebaseDatabase.getInstance()
                .getReference("users")
                .child(uid)
                .child("payment_numbers")
                .get()
                .addOnSuccessListener { snapshot ->
                    val listaRemote = snapshot.child("lista").children.mapNotNull { it.getValue(String::class.java) }
                    val atualRemote = snapshot.child("atual").getValue(String::class.java)
                    if (listaRemote.isNotEmpty()) {
                        val combinada = (numeros + listaRemote).distinct()
                        numeros = combinada
                        if (!atualRemote.isNullOrBlank()) {
                            numero = atualRemote
                        }
                        prefs.edit()
                            .putString("lista_$uid", combinada.joinToString(","))
                            .putString("atual_$uid", numero)
                            .apply()
                    }
                }
        }
    }

    var ecra by rememberSaveable { mutableStateOf(Ecra.PLANOS) }
    var folha by rememberSaveable { mutableStateOf(false) }
    var mostrarSheetPerdas by rememberSaveable { mutableStateOf(false) }
    var descontoPct by rememberSaveable { mutableIntStateOf(0) }
    var oferta by rememberSaveable { mutableStateOf(false) }
    var planId by rememberSaveable { mutableStateOf("turma") }
    val plan = plans.first { it.id == planId }

    val busy = vm.state == PayState.SENDING || vm.state == PayState.WAITING
    val pendente = busy || vm.state == PayState.UNKNOWN

    // Um pagamento pendente volta a aparecer sozinho.
    LaunchedEffect(busy) { if (busy) folha = true }

    fun escolher(n: String) {
        numeros = (numeros + n).distinct()
        numero = n
        prefs.edit()
            .putString("lista_$uid", numeros.joinToString(","))
            .putString("atual_$uid", n)
            .apply()

        if (!uid.isNullOrBlank()) {
            val ref = FirebaseDatabase.getInstance()
                .getReference("users")
                .child(uid)
                .child("payment_numbers")
            ref.child("lista").setValue(numeros)
            ref.child("atual").setValue(n)
        }
        ecra = Ecra.PLANOS
    }

    fun tentarSair() {
        when {
            pendente || vm.state == PayState.PAID -> sair()
            else -> mostrarSheetPerdas = true
        }
    }

    BackHandler { if (ecra == Ecra.PLANOS) tentarSair() else ecra = Ecra.PLANOS }

    if (ecra == Ecra.NUMEROS) {
        FormasDePagamento(
            email = utilizador?.email.orEmpty(),
            numeros = numeros,
            atual = numero,
            onEscolher = ::escolher,
            onVoltar = { ecra = Ecra.PLANOS }
        )
        return
    }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = ::tentarSair) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.acao_voltar)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        stringResource(R.string.payment_titulo_assinatura),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        stringResource(R.string.payment_subtitulo_compare),
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            plans.forEach { p ->
                CartaoPlano(
                    plan = p,
                    selecionado = p.id == planId,
                    descontoPct = if (p.id == planId) descontoPct else 0,
                    onSelecionar = {
                        if (!pendente) planId = p.id
                    },
                    onObter = {
                        if (!pendente) planId = p.id
                        folha = true
                    }
                )
            }
        }
    }

    if (folha && ecra == Ecra.PLANOS) {
        FolhaAssinatura(
            plan = plan,
            valor = plan.preco(descontoPct),
            numero = numero,
            vm = vm,
            onMudarNumero = { ecra = Ecra.NUMEROS },
            onPagar = { metodo -> vm.pay(planId, metodo, numero, descontoPct > 0) },
            onFechar = { folha = false }
        )
    }

    if (mostrarSheetPerdas) {
        FolhaBeneficiosSaida(
            plan = plan,
            onAceitarDesconto = { pct ->
                descontoPct = pct
                oferta = true
                mostrarSheetPerdas = false
                folha = true
            },
            onFicarSemDesconto = {
                mostrarSheetPerdas = false
                folha = true
            },
            onSairMesmoAssim = {
                mostrarSheetPerdas = false
                sair()
            },
            onFechar = { mostrarSheetPerdas = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolhaBeneficiosSaida(
    plan: Plan,
    onAceitarDesconto: (Int) -> Unit,
    onFicarSemDesconto: () -> Unit,
    onSairMesmoAssim: () -> Unit,
    onFechar: () -> Unit
) {
    val ehElegivelDesconto = plan.id == "turma" || plan.id == "escola"
    val descontoRandom = remember(plan.id) {
        if (ehElegivelDesconto) listOf(3, 4, 5, 8).random() else 0
    }

    ModalBottomSheet(
        onDismissRequest = onFechar,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                if (descontoRandom > 0) "Desconto Exclusivo!" else stringResource(R.string.payment_perdas_titulo),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (descontoRandom > 0) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Aproveite $descontoRandom% de desconto especial no ${plan.localizedName()}!",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                mt(plan.price),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = TextDecoration.LineThrough
                            )
                            Text(
                                mt(plan.preco(descontoRandom)),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        stringResource(R.string.payment_perdas_msg, plan.localizedName()),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    plan.localizedPerks().forEach { perk ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(perk, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }

            if (descontoRandom > 0) {
                Button(
                    onClick = { onAceitarDesconto(descontoRandom) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Aceitar $descontoRandom% de desconto", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onFicarSemDesconto,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.payment_ficar_assinar), fontWeight = FontWeight.Bold)
                }
            }

            TextButton(
                onClick = onSairMesmoAssim,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.payment_sair_mesmo_assim), color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun CartaoPlano(
    plan: Plan,
    selecionado: Boolean,
    descontoPct: Int,
    onSelecionar: () -> Unit,
    onObter: () -> Unit
) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth()
            .clip(forma)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                if (selecionado) 2.dp else 1.dp,
                if (selecionado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                forma
            )
            .clickable(onClick = onSelecionar)
    ) {
        if (selecionado) {
            val (faixa, cor) = when (plan.id) {
                "individual" -> stringResource(R.string.payment_tag_economico) to MaterialTheme.colorScheme.primary
                "turma" -> stringResource(R.string.payment_tag_recomendado) to MaterialTheme.colorScheme.secondary
                else -> stringResource(R.string.payment_tag_colaborativo) to MaterialTheme.colorScheme.tertiary
            }
            Text(
                faixa,
                Modifier.fillMaxWidth().background(cor).padding(horizontal = 16.dp, vertical = 7.dp),
                color = MaterialTheme.colorScheme.onPrimary, fontSize = 11.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Medium
            )
        }
        Column(Modifier.padding(16.dp)) {
            Text(plan.localizedName(), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            if (descontoPct > 0) {
                Text(mt(plan.price), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textDecoration = TextDecoration.LineThrough)
            }
            Text(mt(plan.preco(descontoPct)), fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
            plan.localizedPerks().forEach { perk ->
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CheckCircle, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(4.dp))
                    Text(perk, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
            val rotulo = stringResource(R.string.payment_btn_obter, plan.localizedName().uppercase())
            val botao = RoundedCornerShape(10.dp)
            if (selecionado) {
                Button(onObter, Modifier.fillMaxWidth().height(40.dp), shape = botao) {
                    Text(rotulo, fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onObter, Modifier.fillMaxWidth().height(40.dp),
                    shape = botao, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(rotulo, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(texto, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
}

@Composable
private fun BotaoPrincipal(texto: String, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp)) {
        Text(texto, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolhaAssinatura(
    plan: Plan,
    valor: Double,
    numero: String,
    vm: PaymentViewModel,
    onMudarNumero: () -> Unit,
    onPagar: (String) -> Unit,
    onFechar: () -> Unit
) {
    val metodo = metodoDe(numero)
    var verFormulario by remember { mutableStateOf(false) }
    val haptico = LocalHapticFeedback.current
    LaunchedEffect(vm.state) {
        verFormulario = false
        if (vm.state == PayState.PAID || vm.state == PayState.FAILED) {
            haptico.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onFechar,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        AnimatedContent(
            targetState = if (verFormulario) PayState.IDLE else vm.state,
            label = "estado"
        ) { estado ->
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp).padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (estado == PayState.IDLE) {
                    Text("Pautaa", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(plan.localizedName(), Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.payment_partir_hoje))
                        Text("${mt(valor)}/mês", fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        Modifier.fillMaxWidth().clickable(onClick = onMudarNumero).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (metodo != null) Logo(metodo)
                        Text(
                            if (metodo == null) stringResource(R.string.payment_adicionar_numero) else "${metodo.name} • ${formatar(numero)}",
                            Modifier.weight(1f)
                        )
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.payment_adicionar_numero))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Button(
                        onClick = {
                            verFormulario = false
                            if (metodo == null) onMudarNumero() else onPagar(metodo.id)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) { Text(stringResource(R.string.payment_btn_assinar)) }
                } else {
                    val (cor, titulo) = when (estado) {
                        PayState.SENDING -> MaterialTheme.colorScheme.primary to stringResource(R.string.payment_estado_veja_telemovel)
                        PayState.WAITING -> MaterialTheme.colorScheme.primary to stringResource(R.string.payment_estado_a_confirmar)
                        PayState.PAID -> Color(0xFF2E7D32) to stringResource(R.string.payment_estado_confirmado)
                        PayState.FAILED -> Color(0xFFC62828) to stringResource(R.string.payment_estado_falhou)
                        else -> Color(0xFFE65100) to stringResource(R.string.payment_estado_por_confirmar)
                    }
                    val icone = when (estado) {
                        PayState.SENDING -> Icons.Default.Phone
                        PayState.WAITING -> Icons.Default.Refresh
                        PayState.PAID -> Icons.Default.Check
                        PayState.FAILED -> Icons.Default.Close
                        else -> Icons.Default.Warning
                    }
                    val escala = remember { Animatable(0.4f) }
                    LaunchedEffect(Unit) { escala.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                    Box(
                        Modifier.size(80.dp)
                            .graphicsLayer { scaleX = escala.value; scaleY = escala.value }
                            .background(cor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Icon(icone, null, Modifier.size(40.dp), tint = Color.White) }
                    Text(titulo, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(vm.message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    when (estado) {
                        PayState.SENDING, PayState.WAITING -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
                        PayState.FAILED -> BotaoPrincipal(stringResource(R.string.payment_btn_voltar_pagamento)) { verFormulario = true }
                        PayState.UNKNOWN -> BotaoPrincipal(stringResource(R.string.payment_btn_nova_tentativa)) { vm.checkAgain() }
                        else -> Text("${plan.localizedName()} • ${mt(valor)}", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/* ══════════ FORMAS DE PAGAMENTOO ══════════ */

@Composable
private fun FormasDePagamento(
    email: String,
    numeros: List<String>,
    atual: String,
    onEscolher: (String) -> Unit,
    onVoltar: () -> Unit
) {
    var aAdicionar by rememberSaveable { mutableStateOf(false) }
    var novo by rememberSaveable { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize()
            .background(Color.White)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
    ) {
        Row(Modifier.padding(start = 8.dp, end = 16.dp, top = 24.dp, bottom = 20.dp)) {
            IconButton(onClick = onVoltar) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = MaterialTheme.colorScheme.onSurface)
            }
            Column(Modifier.padding(start = 8.dp, top = 8.dp)) {
                Text(stringResource(R.string.payment_formas_pagamento), color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                Text(email, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
            }
        }

        numeros.forEach { n ->
            val metodo = metodoDe(n) ?: return@forEach
            Row(
                Modifier.fillMaxWidth()
                    .height(72.dp)
                    .clickable { onEscolher(n) }
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Logo(metodo)
                Spacer(Modifier.width(16.dp))
                Text("${metodo.name} • ${formatar(n)}", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
                if (n == atual) {
                    Box(Modifier.size(22.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, "Selecionado", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            stringResource(R.string.payment_adicionar_conta_msg),
            Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp
        )
        Row(
            Modifier.fillMaxWidth()
                .clickable { novo = ""; aAdicionar = true }
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(32.dp).height(24.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(14.dp).height(22.dp).border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(3.dp)))
                Icon(
                    Icons.Default.Add, null,
                    Modifier.align(Alignment.CenterEnd).size(16.dp).background(Color.White),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(16.dp))
            Text(stringResource(R.string.payment_adicionar_outro_numero), color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
        }
    }

    if (aAdicionar) {
        AlertDialog(
            onDismissRequest = { aAdicionar = false },
            title = { Text(stringResource(R.string.payment_novo_numero)) },
            text = {
                OutlinedTextField(
                    value = novo,
                    onValueChange = {
                        var d = it.filter(Char::isDigit)
                        if (d.length > 9) d = d.removePrefix("258")
                        novo = d.take(9)
                    },
                    prefix = { Text("+258 ") },
                    supportingText = { Text(metodoDe(novo)?.name ?: "84, 85, 86, 87 ou 88") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { aAdicionar = false; onEscolher(novo) },
                    enabled = metodoDe(novo) != null
                ) { Text(stringResource(R.string.payment_guardar)) }
            },
            dismissButton = { TextButton(onClick = { aAdicionar = false }) { Text(stringResource(R.string.cancelar)) } }
        )
    }
}

@Composable
private fun Logo(metodo: Metodo) {
    val mpesa = metodo.id == "mpesa"
    Box(
        Modifier.width(32.dp).height(20.dp)
            .background(if (mpesa) Color(0xFFE60000) else Color.White, RoundedCornerShape(2.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (mpesa) "m-pesa" else "e-Mola",
            color = if (mpesa) Color.White else Color(0xFF3A9D23),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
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
                text = stringResource(R.string.payment_pendente_msg),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

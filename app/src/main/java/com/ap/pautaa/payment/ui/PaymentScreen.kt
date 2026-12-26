package com.ap.pautaa.payment.ui

import android.os.Bundle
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

private val Amarelo = Color(0xFFFFC107)
private val Tinta = Color(0xFF1C1B17)
private val Cores = lightColorScheme(
    primary = Amarelo, onPrimary = Tinta, primaryContainer = Color(0xFFFFECB3), onPrimaryContainer = Tinta,
    secondaryContainer = Color(0xFFFFECB3), onSecondaryContainer = Tinta,
    background = Color.White, surface = Color.White, surfaceVariant = Color(0xFFF5F5F2), onSurface = Tinta
)

private data class Plan(val id: String, val name: String, val price: Int, val perks: String)
private val plans = listOf(
    Plan("individual", "Individual", 50, "PDFs de turmas, mapas trimestrais, backup na nuvem"),
    Plan("turma", "Super Turma", 197, "Até 5 professores, salas colaborativas ilimitadas"),
    Plan("escola", "Super Escola", 546, "Professores ilimitados, painel da escola")
)
private data class Metodo(val id: String, val name: String, val regex: Regex, val hint: String)
private val metodos = listOf(
    Metodo("mpesa", "M-Pesa", Regex("8[45]\\d{7}"), "84 ou 85"),
    Metodo("emola", "e-Mola", Regex("8[67]\\d{7}"), "86 ou 87")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseAppCheck.getInstance()
            .installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
        enableEdgeToEdge()
        setContent { MaterialTheme(colorScheme = Cores) { PaymentScreen() } }
    }
}

@Composable
fun PaymentScreen(
    onBack: (() -> Unit)? = null,
    vm: PaymentViewModel = viewModel()
) {
    var planId by rememberSaveable { mutableStateOf("turma") }
    var metodoId by rememberSaveable { mutableStateOf("mpesa") }
    var phone by rememberSaveable { mutableStateOf("") }
    val plan = plans.first { it.id == planId }
    val metodo = metodos.first { it.id == metodoId }
    val busy = vm.state == PayState.SENDING || vm.state == PayState.WAITING
    val locked = busy || vm.state == PayState.UNKNOWN

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
                Text("Torne-se Super Professor", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            plans.forEach { p ->
                val on = p.id == planId
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth().selectable(on, enabled = !locked) { planId = p.id },
                    border = BorderStroke(if (on) 2.dp else 1.dp, if (on) Amarelo else Color(0xFFDDDDD5)),
                    colors = CardDefaults.outlinedCardColors(containerColor = if (on) Color(0xFFFFF8E1) else Color.White)
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontWeight = FontWeight.Bold)
                            Text(p.perks, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("${p.price} MT/mês", fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                metodos.forEach {
                    FilterChip(selected = it.id == metodoId, onClick = { metodoId = it.id }, enabled = !locked, label = { Text(it.name) })
                }
            }
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.filter(Char::isDigit).take(9) },
                label = { Text("Número ${metodo.name}") },
                prefix = { Text("+258 ") },
                supportingText = { Text("9 dígitos, começa por ${metodo.hint}") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true, enabled = !locked, modifier = Modifier.fillMaxWidth()
            )
            if (vm.message.isNotEmpty()) {
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(vm.message, color = if (vm.state == PayState.FAILED) MaterialTheme.colorScheme.error else Tinta)
            }
            Button(
                onClick = { if (vm.state == PayState.UNKNOWN) vm.checkAgain() else vm.pay(planId, metodoId, phone) },
                enabled = vm.state == PayState.UNKNOWN || (!busy && metodo.regex.matches(phone)),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(if (vm.state == PayState.UNKNOWN) "Verificar estado" else "Pagar ${plan.price} MT", fontWeight = FontWeight.Bold)
            }
        }
    }
}

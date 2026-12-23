package com.ap.pautaa.main.ui.perfil

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import com.google.firebase.database.*
import kotlin.math.cos
import kotlin.math.sin
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.perfil.repositorio.PerfilProfessorData
import java.util.Calendar

enum class CardInteracao { ULTIMA_AVALIACAO, CERTIFICADOS, ZIP, ESCALAO, ANOS_SERVICO, ESPECIALIDADE }

/** Painel do perfil com dados reais. Visitantes só vêem o que não está marcado como privado. */
@Composable
fun PerfilPainel(
    userId: String,
    isDono: Boolean,
    onAbrirCard: (CardInteracao, PerfilProfessorData) -> Unit
) {
    val vm: PerfilInteracaoViewModel = viewModel()
    LaunchedEffect(userId) {
        vm.carregarPerfilData(userId)
        vm.carregarAvaliacoes(userId)
        vm.carregarCertificados(userId)
        vm.carregarZipRegistos(userId)
        vm.carregarTrajetoriaEscalao(userId)
    }

    val data by vm.perfilData
    if (vm.carregando.value) {
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
        return
    }

    val avaliacoes = vm.avaliacoes.value.filter { isDono || !it.privado }
    val certificados = vm.certificados.value.filter { isDono || !it.privado }
    val zips = vm.ziRegistos.value.filter { isDono || !it.privado }
    val escaloes = vm.trajetoriaEscalao.value.filter { isDono || !it.privado }
    val especialidade = data.especialidade.takeIf { isDono || !data.especialidadePrivada }.orEmpty()
    val anoInicio = data.anoInicioServico.takeIf { isDono || !data.anoInicioServicoPrivado }?.toIntOrNull()
        ?.takeIf { it > 1900 }
    val escalao = escaloes.firstOrNull()?.categoria.orEmpty()

    fun abrir(card: CardInteracao): (() -> Unit)? =
        if (isDono) ({ onAbrirCard(card, data) }) else null

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isDono) {
            val campos = listOf(
                "especialidade" to especialidade.isNotBlank(),
                "avaliação" to avaliacoes.isNotEmpty(),
                "certificado" to certificados.isNotEmpty(),
                "ZIP" to zips.isNotEmpty(),
                "categoria" to escaloes.isNotEmpty(),
                "anos de serviço" to (anoInicio != null)
            )
            val falta = campos.filterNot { it.second }.map { it.first }
            if (falta.isNotEmpty()) {
                val feito = (campos.size - falta.size).toFloat() / campos.size
                Seccao("Perfil ${(feito * 100).toInt()}% completo") {
                    LinearProgressIndicator(progress = { feito }, modifier = Modifier.fillMaxWidth())
                    Text("Falta: ${falta.joinToString()}.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        run {
            Seccao("Especialidade", abrir(CardInteracao.ESPECIALIDADE)) {
                Text(especialidade.ifBlank { if (isDono) "Toque para definir" else "Ainda sem dados." })
            }
        }

        RadarCaracteristicas(userId)

        val porAno = avaliacoes.sortedBy { it.ano }.mapNotNull { av ->
            av.nota.substringBefore('/').replace(',', '.').trim().toFloatOrNull()?.let { av.ano to it }
        }
        val ultima = data.ultimaAvaliacaoNota
        val titulo = "Avaliação de desempenho" + when {
            ultima.isBlank() -> ""
            ultima.contains('/') || ultima.toFloatOrNull() == null -> ": $ultima"
            else -> ": $ultima/20"
        }
        Seccao(titulo, abrir(CardInteracao.ULTIMA_AVALIACAO)) {
            if (porAno.isNotEmpty()) GraficoNotas(porAno)
            else if (ultima.isBlank()) Text("Ainda sem avaliações.")
            else Text(data.ultimaAvaliacaoAno)
        }

        run {
            Seccao("Certificados: ${certificados.size}", abrir(CardInteracao.CERTIFICADOS)) {
                if (certificados.isEmpty()) Text(if (isDono) "Toque para adicionar" else "Ainda sem dados.")
                certificados.forEach { Linha(it.curso, it.ano) }
            }
        }

        run {
            Seccao("Categoria", abrir(CardInteracao.ESCALAO)) {
                if (escaloes.isEmpty()) Text(if (isDono) "Toque para registar" else "Ainda sem dados.")
                else Text(escalao, fontWeight = FontWeight.Bold)
                escaloes.forEach { Linha(it.categoria, it.data) }
            }
        }

        run {
            Seccao("Anos de serviço", abrir(CardInteracao.ANOS_SERVICO)) {
                if (anoInicio == null) Text(if (isDono) "Toque para definir" else "Ainda sem dados.")
                else {
                    val anos = (Calendar.getInstance().get(Calendar.YEAR) - anoInicio).coerceAtLeast(0)
                    Linha("Desde $anoInicio", "$anos")
                }
            }
        }

        Seccao(if (isDono) "Minha ZIP" else "ZIP", abrir(CardInteracao.ZIP)) {
            if (data.nomeZip.isBlank()) Text("Ainda sem ZIP.")
            else ArvoreZip(data.nomeZip, data.nomeEscola)
        }
    }
}

/** Escolas da mesma ZIP, com a escola do professor em destaque. */
@Composable
private fun ArvoreZip(nomeZip: String, minhaEscola: String) {
    var escolas by remember(nomeZip) { mutableStateOf<List<String>>(emptyList()) }
    DisposableEffect(nomeZip) {
        val query = FirebaseDatabase.getInstance().getReference("userPerfilData")
            .orderByChild("nomeZip").equalTo(nomeZip)
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                escolas = s.children.mapNotNull { it.child("nomeEscola").value as? String }
                    .filter { it.isNotBlank() }.distinct().sorted()
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        query.addValueEventListener(listener)
        onDispose { query.removeEventListener(listener) }
    }

    val cores = MaterialTheme.colorScheme
    val todas = (listOf(minhaEscola) + escolas).filter { it.isNotBlank() }.distinct()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Caixa("ZIP $nomeZip", cores.primary, cores.onPrimary)
        if (todas.isNotEmpty()) Box(Modifier.width(2.dp).height(14.dp).background(cores.primary))
        todas.chunked(3).forEach { linha ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 6.dp).height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                linha.forEach {
                    val minha = it == minhaEscola
                    Caixa(
                        it,
                        if (minha) cores.primary else cores.primaryContainer,
                        if (minha) cores.onPrimary else cores.onPrimaryContainer,
                        Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun Caixa(texto: String, fundo: Color, cor: Color, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(12.dp), color = fundo, contentColor = cor) {
        Box(Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
            Text(texto, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Seccao(titulo: String, onClick: (() -> Unit)? = null, conteudo: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            conteudo()
        }
    }
}

@Composable
private fun Linha(rotulo: String, valor: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(rotulo, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(valor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

/** Área com a evolução das notas (0 a 20) e os anos por baixo. */
@Composable
private fun GraficoNotas(notas: List<Pair<String, Float>>) {
    val cor = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(110.dp).padding(6.dp)) {
        val pontos = notas.mapIndexed { i, (_, n) ->
            val x = if (notas.size == 1) size.width / 2 else size.width * i / (notas.size - 1)
            Offset(x, size.height * (1f - n.coerceIn(0f, 20f) / 20f))
        }
        val area = Path().apply {
            moveTo(pontos.first().x, size.height)
            pontos.forEach { lineTo(it.x, it.y) }
            lineTo(pontos.last().x, size.height)
            close()
        }
        drawPath(area, cor.copy(alpha = 0.15f))
        pontos.zipWithNext { a, b -> drawLine(cor, a, b, strokeWidth = 3.dp.toPx()) }
        pontos.forEach { drawCircle(cor, 4.dp.toPx(), it) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        notas.forEach { Text(it.first, style = MaterialTheme.typography.labelSmall) }
    }
}

private val EIXOS = listOf(
    "aprovacoes" to "Aprovações", "participacao" to "Participação", "tecnologia" to "Tecnologia",
    "planificacao" to "Planificação", "feedback" to "Feedback", "pontualidade" to "Pontualidade"
)

/** Lê userCaracteristicas/{uid}: seis valores de 0 a 100. */
@Composable
private fun RadarCaracteristicas(userId: String) {
    var valores by remember(userId) { mutableStateOf<List<Float>?>(null) }
    DisposableEffect(userId) {
        val ref = FirebaseDatabase.getInstance().getReference("userCaracteristicas").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val lidos = EIXOS.mapNotNull { (chave, _) ->
                    (s.child(chave).value as? Number)?.toFloat()?.coerceIn(0f, 100f)
                }
                valores = lidos.takeIf { it.size == EIXOS.size }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    val v = valores
    Seccao("Características do professor") {
        if (v == null) {
            Text("Ainda sem dados.")
            return@Seccao
        }
        val cor = MaterialTheme.colorScheme.primary
        val grelha = MaterialTheme.colorScheme.outlineVariant
        val estilo = MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center
        )
        val medidor = rememberTextMeasurer()
        Canvas(Modifier.fillMaxWidth().height(260.dp)) {
            val centro = Offset(size.width / 2, size.height / 2)
            val raio = minOf(size.width / 2 - 80.dp.toPx(), size.height / 2 - 36.dp.toPx())
            fun ponto(i: Int, r: Float): Offset {
                val a = Math.toRadians(i * 60.0 - 90.0)
                return centro + Offset(cos(a).toFloat() * r, sin(a).toFloat() * r)
            }
            fun poligono(r: (Int) -> Float) = Path().apply {
                EIXOS.indices.forEach { i ->
                    val p = ponto(i, r(i))
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(poligono { raio }, grelha, style = Stroke(1.dp.toPx()))
            EIXOS.indices.forEach { drawLine(grelha, centro, ponto(it, raio), 1.dp.toPx()) }
            val area = poligono { raio * v[it] / 100f }
            drawPath(area, cor.copy(alpha = 0.6f))
            drawPath(area, cor, style = Stroke(2.dp.toPx()))
            EIXOS.forEachIndexed { i, (_, nome) ->
                val texto = medidor.measure("$nome\n${v[i].toInt()}%", estilo)
                val p = ponto(i, raio + 36.dp.toPx())
                drawText(texto, topLeft = p - Offset(texto.size.width / 2f, texto.size.height / 2f))
            }
        }
    }
}

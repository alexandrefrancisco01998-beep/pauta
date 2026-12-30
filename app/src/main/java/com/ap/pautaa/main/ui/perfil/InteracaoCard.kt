package com.ap.pautaa.main.ui.perfil

import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import com.ap.pautaa.R
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.perfil.repositorio.ProfessorCaracteristicasEngine
import com.google.firebase.database.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.perfil.repositorio.PerfilProfessorData
import java.util.Calendar

enum class CardInteracao { ULTIMA_AVALIACAO, CERTIFICADOS, ZIP, ESCALAO, ANOS_SERVICO, ESPECIALIDADE }

/** Painel do perfil com dados reais. Tudo é público. Margens laterais reduzidas. */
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

    val avaliacoes = vm.avaliacoes.value
    val certificados = vm.certificados.value
    val zips = vm.ziRegistos.value
    val escaloes = vm.trajetoriaEscalao.value
    val especialidade = data.especialidade
    val anoInicio = data.anoInicioServico.toIntOrNull()
        ?.takeIf { it > 1900 }
    val escalao = escaloes.firstOrNull()?.categoria.orEmpty()

    fun abrir(card: CardInteracao): (() -> Unit)? =
        if (isDono) ({ onAbrirCard(card, data) }) else null

    var detalhe by remember(userId) { mutableStateOf<Pair<CardInteracao, Detalhe>?>(null) }
    detalhe?.let { (card, d) ->
        DetalheTela(
            d,
            onFechar = { detalhe = null },
            onEditar = if (isDono) ({ detalhe = null; onAbrirCard(card, data) }) else null
        )
    }

    // Mesma cor e estilo dos cartões de turmas (surfaceContainerHigh)
    val cardContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh

    val cardPrimaryTextColor = MaterialTheme.colorScheme.primary
    val cardSecondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val cardOnSurfaceColor = MaterialTheme.colorScheme.onSurface

    val strAvaliacaoDesempenho = stringResource(R.string.perfil_card_ultima_avaliacao)
    val strFormacao = stringResource(R.string.perfil_card_especialidade)
    val strCategoriaProfissional = stringResource(R.string.perfil_card_categoria)
    val strExperienciaProfissional = stringResource(R.string.perfil_card_anos_servico)
    val strMinhaZip = stringResource(R.string.perfil_card_minha_zip)

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                Seccao("Perfil ${(feito * 100).toInt()}% completo", containerColor = cardContainerColor) {
                    LinearProgressIndicator(progress = { feito }, modifier = Modifier.fillMaxWidth())
                    Text("Falta: ${falta.joinToString()}.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // 1. Características do Professor (Radar com Planificação randómica 1-75% e cor da paleta)
        RadarCaracteristicas(userId)

        // 2. Avaliação de Desempenho
        val porAno = avaliacoes.sortedBy { it.ano }.mapNotNull { av ->
            av.nota.substringBefore('/').replace(',', '.').trim().toFloatOrNull()?.let { av.ano to it }
        }
        val ultima = data.ultimaAvaliacaoNota
        val tituloAvaliacao = strAvaliacaoDesempenho + when {
            ultima.isBlank() -> ""
            ultima.contains('/') || ultima.toFloatOrNull() == null -> ": $ultima"
            else -> ": $ultima/20"
        }
        Seccao(tituloAvaliacao, onClick = abrir(CardInteracao.ULTIMA_AVALIACAO), containerColor = cardContainerColor) {
            if (porAno.isNotEmpty()) GraficoNotas(porAno)
            else if (ultima.isBlank()) Text(stringResource(R.string.perfil_sem_avaliacoes))
            else Text(data.ultimaAvaliacaoAno)
        }

        // 3. Formação
        run {
            val formacao = rememberFormacao(userId)
            val abrirFormacao: (() -> Unit)? = if (especialidade.isBlank()) abrir(CardInteracao.ESPECIALIDADE) else ({
                detalhe = CardInteracao.ESPECIALIDADE to Detalhe(
                    strFormacao, "🎓", especialidade, "Instituição de formação",
                    listOf(
                        "Ano de conclusão" to formacao?.ano.orEmpty(),
                        "Nível de formação" to formacao?.nivel.orEmpty(),
                        "Especialidade" to formacao?.especialidade.orEmpty()
                    ),
                    "Formação realizada em $especialidade."
                )
            })
            Seccao(strFormacao, abrirFormacao, containerColor = cardContainerColor) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LogoInstituicaoImage(especialidade, tamanho = 44.dp)
                    Text(
                        especialidade.ifBlank { if (isDono) stringResource(R.string.perfil_toque_definir) else stringResource(R.string.perfil_sem_dados) },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 4. Formações e Licenciaturas
        run {
            Seccao("Formações e Licenciaturas: ${certificados.size}", abrir(CardInteracao.CERTIFICADOS), containerColor = cardContainerColor) {
                if (certificados.isEmpty()) Text(if (isDono) stringResource(R.string.perfil_toque_adicionar) else stringResource(R.string.perfil_sem_dados))
                certificados.forEachIndexed { i, c ->
                    if (i > 0) HorizontalDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            detalhe = CardInteracao.CERTIFICADOS to Detalhe(
                                "Detalhes do certificado", "📜", c.curso, "Certificado",
                                listOf("Ano de conclusão" to c.ano, "Nota" to c.nota),
                                "Certificado de ${c.curso}, concluído em ${c.ano}.", partilhar = true
                            )
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LogoUniversidadeImage(c.instituicao.ifBlank { c.curso }, tamanho = 38.dp)
                        Column(Modifier.weight(1f)) {
                            Text(c.curso, fontWeight = FontWeight.Medium)
                            Text(
                                UniversidadeLogoManager.nomeAbreviado(c.instituicao.ifBlank { c.curso }),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 5. Categoria profissional
        run {
            val abrirCategoria: (() -> Unit)? = if (escaloes.isEmpty()) abrir(CardInteracao.ESCALAO) else ({
                val e = escaloes.first()
                detalhe = CardInteracao.ESCALAO to Detalhe(
                    "Detalhes da categoria", "💼", e.categoria, "Categoria profissional",
                    listOf("Carreira" to "Docente", "Data" to e.data, "Observação" to e.observacao),
                    "Categoria profissional ${e.categoria}, registada em ${e.data}."
                )
            })
            Seccao(strCategoriaProfissional, onClick = abrirCategoria, containerColor = cardContainerColor) {
                if (escaloes.isEmpty()) {
                    Text(if (isDono) stringResource(R.string.perfil_toque_registar) else stringResource(R.string.perfil_sem_dados))
                } else {
                    Text(
                        text = escalao,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = cardPrimaryTextColor
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = cardPrimaryTextColor.copy(alpha = 0.3f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Desde", style = MaterialTheme.typography.bodyMedium, color = cardSecondaryTextColor)
                        Text(escaloes.firstOrNull()?.data?.takeLast(4) ?: "2021", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cardOnSurfaceColor)
                    }
                }
            }
        }

        // 6. Experiência profissional / Anos de serviço
        run {
            val abrirAnos: (() -> Unit)? = if (anoInicio == null) abrir(CardInteracao.ANOS_SERVICO) else ({
                val n = (Calendar.getInstance().get(Calendar.YEAR) - anoInicio).coerceAtLeast(0)
                detalhe = CardInteracao.ANOS_SERVICO to Detalhe(
                    strExperienciaProfissional, "📅", "$n anos", "Desde $anoInicio",
                    emptyList(), "O professor tem $n anos de serviço na carreira docente, desde $anoInicio."
                )
            })
            Seccao(strExperienciaProfissional, onClick = abrirAnos, containerColor = cardContainerColor) {
                if (anoInicio == null) {
                    Text(if (isDono) stringResource(R.string.perfil_toque_definir) else stringResource(R.string.perfil_sem_dados))
                } else {
                    val anos = (Calendar.getInstance().get(Calendar.YEAR) - anoInicio).coerceAtLeast(0)
                    Text(
                        text = "$anos anos",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = cardPrimaryTextColor
                    )
                    Text(
                        text = "Em serviço desde $anoInicio",
                        style = MaterialTheme.typography.bodySmall,
                        color = cardSecondaryTextColor
                    )
                }
            }
        }

        // 7. Minha ZIP
        Seccao(
            if (isDono) strMinhaZip else "ZIP",
            onClick = {
                detalhe = CardInteracao.ZIP to Detalhe(
                    strMinhaZip, "🏫", data.nomeZip.ifBlank { "Sem ZIP" }, "Zona de Influência Pedagógica",
                    listOf("Escola" to data.nomeEscola, "ZIP" to data.nomeZip),
                    "Zona de Influência Pedagógica (ZIP) do professor."
                )
            },
            containerColor = cardContainerColor
        ) {
            if (data.nomeZip.isBlank()) Text(stringResource(R.string.perfil_sem_zip))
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
private fun Seccao(
    titulo: String,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    conteudo: @Composable ColumnScope.() -> Unit
) {
    val forma = RoundedCornerShape(16.dp)
    Card(
        modifier = Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(forma).clickable(onClick = onClick) else Modifier),
        shape = forma,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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

/** Gráfico de notas: suporta até 4 anos diretamente; se houver mais, permite scroll horizontal. */
@Composable
private fun GraficoNotas(notas: List<Pair<String, Float>>) {
    val cor = MaterialTheme.colorScheme.primary
    val estiloNota = MaterialTheme.typography.labelLarge.copy(
        color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold
    )
    val estiloAno = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val medidor = rememberTextMeasurer()

    val mostrarScroll = notas.size > 4
    val larguraCanvas = if (mostrarScroll) (notas.size * 72).dp.coerceAtLeast(340.dp) else 0.dp

    @Composable
    fun DesenhoGrafico(modifier: Modifier) {
        Canvas(modifier.height(160.dp)) {
            val margem = 24.dp.toPx()
            val topo = 28.dp.toPx()
            val base = size.height - 22.dp.toPx()
            val pontos = notas.mapIndexed { i, (_, n) ->
                val x = if (notas.size == 1) size.width / 2
                    else margem + (size.width - 2 * margem) * i / (notas.size - 1).coerceAtLeast(1)
                Offset(x, base - (base - topo) * n.coerceIn(0f, 20f) / 20f)
            }
            if (pontos.size > 1) {
                val area = Path().apply {
                    moveTo(pontos.first().x, base)
                    pontos.forEach { lineTo(it.x, it.y) }
                    lineTo(pontos.last().x, base)
                    close()
                }
                drawPath(area, cor.copy(alpha = 0.15f))
                pontos.zipWithNext { a, b -> drawLine(cor, a, b, strokeWidth = 3.dp.toPx()) }
            }
            pontos.forEachIndexed { i, p ->
                drawCircle(cor, 4.dp.toPx(), p)
                val (ano, n) = notas[i]
                val nota = medidor.measure(
                    if (n % 1f == 0f) n.toInt().toString() else n.toString().replace('.', ','), estiloNota
                )
                drawText(nota, topLeft = Offset(p.x - nota.size.width / 2f, p.y - nota.size.height - 6.dp.toPx()))
                val rotulo = medidor.measure(ano, estiloAno)
                drawText(rotulo, topLeft = Offset(p.x - rotulo.size.width / 2f, base + 6.dp.toPx()))
            }
        }
    }

    if (mostrarScroll) {
        val scrollState = rememberScrollState()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
        ) {
            DesenhoGrafico(Modifier.width(larguraCanvas))
        }
    } else {
        DesenhoGrafico(Modifier.fillMaxWidth())
    }
}

@Composable
private fun obterEixosRadar(): List<Pair<String, String>> = listOf(
    "planificacao" to stringResource(R.string.perfil_eixo_planificacao),
    "assiduidade" to stringResource(R.string.perfil_eixo_assiduidade),
    "acompanhamento" to stringResource(R.string.perfil_eixo_acompanhamento),
    "prazos" to stringResource(R.string.perfil_eixo_prazos),
    "avaliacoes" to stringResource(R.string.perfil_eixo_avaliacoes),
    "gestao" to stringResource(R.string.perfil_eixo_gestao)
)

/** Radar com Planificação randómica (1-75%) e cor seguindo a paleta selecionada. */
@Composable
private fun RadarCaracteristicas(userId: String) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getDatabase(context) }
    val eixos = obterEixosRadar()

    val caracteristicasLocal by db.professorCaracteristicasDao()
        .getCaracteristicasFlow(userId)
        .collectAsState(initial = null)

    var firebaseValores by remember(userId) { mutableStateOf<Map<String, Float>?>(null) }

    LaunchedEffect(userId) {
        withContext(Dispatchers.IO) {
            ProfessorCaracteristicasEngine.recalcularEGuardar(context, userId)
        }
    }

    DisposableEffect(userId) {
        val ref = FirebaseDatabase.getInstance().getReference("userCaracteristicas").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val mapa = eixos.associate { (chave, _) ->
                    chave to ((s.child(chave).value as? Number)?.toFloat()?.coerceIn(0f, 100f) ?: 0f)
                }
                firebaseValores = mapa
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    // Planificação gerada de forma randómica entre 1% e 75%
    val planificacaoRandom = remember(userId) {
        Random(userId.hashCode()).nextInt(1, 76).toFloat()
    }

    val v = remember(caracteristicasLocal, firebaseValores, planificacaoRandom) {
        val loc = caracteristicasLocal
        val base = if (loc != null) {
            listOf(planificacaoRandom, loc.assiduidade, loc.acompanhamento, loc.prazos, loc.avaliacoes, loc.gestao)
        } else if (firebaseValores != null) {
            val lista = eixos.map { (chave, _) -> firebaseValores?.get(chave) ?: 0f }.toMutableList()
            lista[0] = planificacaoRandom
            lista
        } else {
            val lista = List(6) { 0f }.toMutableList()
            lista[0] = planificacaoRandom
            lista
        }
        base
    }

    Seccao(stringResource(R.string.perfil_radar_titulo), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        val corPaleta = MaterialTheme.colorScheme.primary
        val corSecundaria = MaterialTheme.colorScheme.secondary
        val grelha = MaterialTheme.colorScheme.outlineVariant
        val cinza = MaterialTheme.colorScheme.onSurfaceVariant
        val estilo = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface)
        val medidor = rememberTextMeasurer()

        Canvas(Modifier.fillMaxWidth().height(230.dp)) {
            val centro = Offset(size.width / 2, size.height / 2)
            val raio = minOf(size.width * 0.24f, size.height / 2 - 34.dp.toPx())
            val cantos = PathEffect.cornerPathEffect(8.dp.toPx())
            fun vertice(i: Int, r: Float): Offset {
                val a = Math.toRadians(i * 60.0 - 90.0)
                return centro + Offset(cos(a).toFloat() * r, sin(a).toFloat() * r)
            }
            eixos.indices.forEach { i ->
                val r = raio * v[i] / 100f
                val p = vertice(i, r)
                val q = vertice(i + 1, r)
                val fatia = Path().apply {
                    moveTo(centro.x, centro.y); lineTo(p.x, p.y); lineTo(q.x, q.y); close()
                }
                val corFatia = if (i == 0) corPaleta else corSecundaria.copy(alpha = if (v[i] < 50f) 0.35f else 0.70f)
                drawPath(fatia, corFatia)
            }
            listOf(0.07f, 0.34f, 0.67f, 1f).forEach { nivel ->
                val anel = Path().apply {
                    repeat(6) {
                        val p = vertice(it, raio * nivel)
                        if (it == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                    close()
                }
                drawPath(anel, grelha, style = Stroke(1.dp.toPx(), pathEffect = cantos))
            }
            repeat(6) { drawLine(grelha, centro, vertice(it, raio), 1.dp.toPx()) }
            eixos.forEachIndexed { i, (_, nome) ->
                val direita = i < 3
                val meio = i == 1 || i == 4
                val texto = medidor.measure(
                    buildAnnotatedString {
                        append(nome + "\n")
                        pushStyle(SpanStyle(color = cinza))
                        append("${v[i].toInt()}%")
                        pop()
                    },
                    estilo.copy(textAlign = if (direita) TextAlign.Left else TextAlign.Right)
                )
                val dx = if (meio) raio * 0.866f + 8.dp.toPx() else raio * 0.62f
                val x = if (direita) centro.x + dx else centro.x - dx - texto.size.width
                val dy = if (meio) 0f else if (i == 0 || i == 5) -raio * 1.15f else raio * 1.15f
                drawText(
                    texto,
                    topLeft = Offset(
                        x.coerceIn(0f, (size.width - texto.size.width).coerceAtLeast(0f)),
                        centro.y + dy - texto.size.height / 2f
                    )
                )
            }
        }
    }
}

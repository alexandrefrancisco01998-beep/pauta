package com.ap.pautaa.escola.mapas

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ap.pautaa.mapas.mapas.ClasseData

/**
 * Mapa de Aproveitamento Pedagógico consolidado da ESCOLA: uma linha por turma
 * (soma de todos os alunos/disciplinas daquela sala) + uma linha de Total geral.
 *
 * 100% LOCAL — nunca consulta o Firestore. Os dados vêm inteiramente do SQLite
 * ([MapaEscolaRepository]), alimentado automaticamente por [com.ap.pautaa.main.ui.mapas.MapasOnlineScreen]
 * sempre que o professor abre o mapa de uma turma. Se uma turma da escola ainda não
 * teve seu mapa aberto neste aparelho, ela simplesmente não aparece aqui até que
 * alguém a abra — não há busca automática para preencher a lacuna.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaAproveitamentoScreen(
    escolaId: String,
    onVoltar: () -> Unit
) {
    val context = LocalContext.current
    var trimestre by remember(escolaId) { mutableIntStateOf(1) }
    var turmas by remember(escolaId, trimestre) { mutableStateOf<List<ClasseData>>(emptyList()) }

    LaunchedEffect(escolaId, trimestre) {
        // Leitura 100% local — SQLite, sem Firebase.
        turmas = MapaEscolaRepository.buscarPorEscola(context, escolaId, trimestre)
    }

    val total = remember(turmas) { turmas.somarTotalEscola() }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Mapa de Aproveitamento", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors()
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                listOf(1, 2, 3).forEachIndexed { index, t ->
                    SegmentedButton(
                        selected = trimestre == t,
                        onClick = { trimestre = t },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 3)
                    ) {
                        Text("${t}º Trimestre")
                    }
                }
            }

            if (turmas.isEmpty()) {
                MapaAproveitamentoVazio()
            } else {
                TabelaAproveitamentoEscola(turmas = turmas, total = total)
            }
        }
    }
}

@Composable
private fun MapaAproveitamentoVazio() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Outlined.TableChart,
                contentDescription = null,
                modifier = Modifier.height(48.dp),
                tint = MaterialTheme.colorScheme.outline
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Nenhum mapa de turma sincronizado ainda",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Abra o mapa de cada turma pelo menos uma vez para que ela apareça aqui.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
        }
    }
}

/**
 * Tabela com scroll horizontal: colunas do [ClasseData], uma linha por turma
 * e a última linha (destacada) com o total geral da escola.
 */
@Composable
private fun TabelaAproveitamentoEscola(turmas: List<ClasseData>, total: ClasseData) {
    val hScroll = rememberScrollState()
    val larguraNome = 140.dp
    val larguraCol = 64.dp

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.horizontalScroll(hScroll)) {
            Column {
                // Cabeçalho
                Row(
                    modifier = Modifier.height(56.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CelulaTexto("Turma", larguraNome, FontWeight.Bold, TextAlign.Start)
                    CelulaTexto("Mat.", larguraCol, FontWeight.Bold)
                    CelulaTexto("Entr.", larguraCol, FontWeight.Bold)
                    CelulaTexto("Total", larguraCol, FontWeight.Bold)
                    CelulaTexto("Desist.", larguraCol, FontWeight.Bold)
                    CelulaTexto("Transf.", larguraCol, FontWeight.Bold)
                    CelulaTexto("Outros", larguraCol, FontWeight.Bold)
                    CelulaTexto("T. Saídas", larguraCol, FontWeight.Bold)
                    CelulaTexto("Avaliados", larguraCol, FontWeight.Bold)
                    CelulaTexto("Positivos", larguraCol, FontWeight.Bold)
                    CelulaTexto("% Rel.", larguraCol, FontWeight.Bold)
                    CelulaTexto("% Fim", larguraCol, FontWeight.Bold)
                }
                HorizontalDivider()

                turmas.forEach { classe ->
                    LinhaClasseData(classe, larguraNome, larguraCol)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }

                HorizontalDivider(thickness = 2.dp)
                LinhaClasseData(
                    classe = total,
                    larguraNome = larguraNome,
                    larguraCol = larguraCol,
                    destaque = true
                )
            }
        }
    }
}

@Composable
private fun LinhaClasseData(
    classe: ClasseData,
    larguraNome: androidx.compose.ui.unit.Dp,
    larguraCol: androidx.compose.ui.unit.Dp,
    destaque: Boolean = false
) {
    val peso = if (destaque) FontWeight.Bold else FontWeight.Normal
    Row(
        modifier = Modifier.height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CelulaTexto(classe.nome, larguraNome, peso, TextAlign.Start)
        CelulaTexto("${classe.matM}/${classe.matHM}", larguraCol, peso)
        CelulaTexto("${classe.entM}/${classe.entHM}", larguraCol, peso)
        CelulaTexto("${classe.totalM}/${classe.totalHM}", larguraCol, peso)
        CelulaTexto("${classe.desM}/${classe.desHM}", larguraCol, peso)
        CelulaTexto("${classe.transM}/${classe.transHM}", larguraCol, peso)
        CelulaTexto("${classe.outrosM}/${classe.outrosHM}", larguraCol, peso)
        CelulaTexto("${classe.totalSaidasM}/${classe.totalSaidasHM}", larguraCol, peso)
        CelulaTexto("${classe.avalM}/${classe.avalHM}", larguraCol, peso)
        CelulaTexto("${classe.posM}/${classe.posHM}", larguraCol, peso)
        CelulaTexto("${classe.percRelHM}%", larguraCol, peso)
        CelulaTexto("${classe.percFimHM}%", larguraCol, peso)
    }
}

@Composable
private fun CelulaTexto(
    texto: String,
    largura: androidx.compose.ui.unit.Dp,
    peso: FontWeight = FontWeight.Normal,
    alinhamento: TextAlign = TextAlign.Center
) {
    Box(modifier = Modifier.width(largura), contentAlignment = Alignment.Center) {
        Text(
            text = texto,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = peso,
            textAlign = alinhamento,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
        )
    }
}

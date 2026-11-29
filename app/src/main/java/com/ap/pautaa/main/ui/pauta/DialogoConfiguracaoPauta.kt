package com.ap.pautaa.main.ui.pauta

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ap.pautaa.R

enum class CriterioAvaliadoEstatistica(val labelResId: Int) {
    AT(R.string.criterio_at),
    MT(R.string.criterio_mt),
    ACS(R.string.criterio_acs),
    QUALQUER(R.string.criterio_qualquer)
}

enum class CriterioExclusaoFrequencia(val labelResId: Int) {
    TODOS(R.string.exclusao_todos),
    DISPENSADOS_EXCLUIDOS(R.string.exclusao_dispensados),
    EXCLUIDOS_FALTAS(R.string.exclusao_faltas)
}

data class ConfiguracaoPauta(
    val turmaTemExames: Boolean = false,
    val anexarEstatistica: Boolean = true,
    val criterioAvaliado: CriterioAvaliadoEstatistica = CriterioAvaliadoEstatistica.AT,
    val criterioExclusao: CriterioExclusaoFrequencia = CriterioExclusaoFrequencia.TODOS,
    val incluirAreasLetrasCiencias: Boolean = true,
    val formatoFolha: String = "A2",
    val notaMinimaLetras: Float = 10f,
    val notaMinimaCiencias: Float = 10f,
    val notaMinimaPassagemClasse: Float = 10f,
    val disciplinasObrigatoriasAdmissao: Set<String> = emptySet(),
    // null = ainda não configurado (usa o padrão da classe); vazio = nenhuma disciplina com exame
    val disciplinasComExame: Set<String>? = null,
    val notasMinimasPorDisciplina: Map<String, Float> = emptyMap(),
    val tamanhoFonteWord: Int = 11,
    val espacamentoLinhasWord: String = "1,15",
    val abreviarNomesMeio: Boolean = true,
    val nomesEmMaiusculas: Boolean = true
)

@Composable
fun DialogoConfiguracaoPautaContent(
    tituloPauta: String,
    onObterPauta: (ConfiguracaoPauta) -> Unit,
    onCancelar: () -> Unit
) {
    var anexarEstatistica by remember { mutableStateOf(true) }
    var criterioAvaliado by remember { mutableStateOf(CriterioAvaliadoEstatistica.AT) }
    var criterioExclusao by remember { mutableStateOf(CriterioExclusaoFrequencia.TODOS) }
    var incluirAreas by remember { mutableStateOf(true) }
    var formatoFolha by remember { mutableStateOf("A2") }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // TÍTULO DA TELA DE DEFINIÇÕES
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.definicoes_da_pauta_titulo),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = tituloPauta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            // 1. SECÇÃO: TABELA DE ESTATÍSTICA & CRITÉRIOS
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Analytics,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.tabela_de_estatistica_titulo),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { anexarEstatistica = !anexarEstatistica }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.anexar_tabela_estatistica_check),
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = anexarEstatistica,
                    onCheckedChange = { anexarEstatistica = it }
                )
            }

            if (anexarEstatistica) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.criterio_avaliados_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                CriterioAvaliadoEstatistica.entries.forEach { op ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { criterioAvaliado = op }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = criterioAvaliado == op,
                            onClick = { criterioAvaliado = op }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(op.labelResId),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            // 2. SECÇÃO: FREQUÊNCIA & EXCLUSÕES
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.secao_frequencia_exclusoes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(8.dp))

            CriterioExclusaoFrequencia.entries.forEach { op ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { criterioExclusao = op }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = criterioExclusao == op,
                        onClick = { criterioExclusao = op }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(op.labelResId),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { incluirAreas = !incluirAreas }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.exibir_areas_letras_ciencias),
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = incluirAreas,
                    onCheckedChange = { incluirAreas = it }
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            // 3. SECÇÃO: FORMATO DA FOLHA
            Text(
                text = stringResource(R.string.formato_da_folha_label),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("A2", "A3", "A4").forEach { fmt ->
                    FilterChip(
                        selected = formatoFolha == fmt,
                        onClick = { formatoFolha = fmt },
                        label = { Text(fmt, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // BOTÕES DE AÇÃO PRINCIPAL
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onCancelar) {
                    Text(stringResource(R.string.btn_cancelar))
                }
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = {
                        val config = ConfiguracaoPauta(
                            anexarEstatistica = anexarEstatistica,
                            criterioAvaliado = criterioAvaliado,
                            criterioExclusao = criterioExclusao,
                            incluirAreasLetrasCiencias = incluirAreas,
                            formatoFolha = formatoFolha
                        )
                        onObterPauta(config)
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.btn_obter_a_pauta),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

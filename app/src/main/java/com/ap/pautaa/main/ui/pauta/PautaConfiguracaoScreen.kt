package com.ap.pautaa.main.ui.pauta

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ap.pautaa.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PautaConfiguracaoScreen(
    tituloPauta: String,
    onBack: () -> Unit,
    onGuardarEBaixar: (ConfiguracaoPauta) -> Unit
) {
    val context = LocalContext.current
    val configInicial = remember(context) { PautaSettingsPrefs.carregarConfiguracao(context) }

    var anexarEstatistica by remember { mutableStateOf(configInicial.anexarEstatistica) }
    var criterioAvaliado by remember { mutableStateOf(configInicial.criterioAvaliado) }
    var criterioExclusao by remember { mutableStateOf(configInicial.criterioExclusao) }
    var incluirAreas by remember { mutableStateOf(configInicial.incluirAreasLetrasCiencias) }
    var formatoFolha by remember { mutableStateOf(configInicial.formatoFolha) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.definicoes_da_pauta_titulo),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tituloPauta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.voltar)
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // 1. SECÇÃO: TABELA DE ESTATÍSTICA & CRITÉRIOS DE AVALIAÇÃO
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.tabela_de_estatistica_titulo),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(12.dp))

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
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = anexarEstatistica,
                            onCheckedChange = { anexarEstatistica = it }
                        )
                    }

                    if (anexarEstatistica) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.criterio_avaliados_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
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
                }
            }

            Spacer(Modifier.height(16.dp))

            // 2. SECÇÃO: FREQUÊNCIA, DISPENSAS E EXCLUSÕES
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.secao_frequencia_exclusoes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(12.dp))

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

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { incluirAreas = !incluirAreas }
                            .padding(vertical = 4.dp),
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
                }
            }

            Spacer(Modifier.height(16.dp))

            // 3. SECÇÃO: FORMATO DO PAPEL
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.formato_da_folha_label),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("A2", "A3", "A4").forEach { fmt ->
                            FilterChip(
                                selected = formatoFolha == fmt,
                                onClick = { formatoFolha = fmt },
                                label = { Text(fmt, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            // BOTÕES DE AÇÃO: GUARDAR / BAIXAR
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        val config = ConfiguracaoPauta(
                            anexarEstatistica = anexarEstatistica,
                            criterioAvaliado = criterioAvaliado,
                            criterioExclusao = criterioExclusao,
                            incluirAreasLetrasCiencias = incluirAreas,
                            formatoFolha = formatoFolha
                        )
                        PautaSettingsPrefs.guardarConfiguracao(context, config)
                        onGuardarEBaixar(config)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(imageVector = Icons.Default.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.btn_obter_a_pauta),
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        val config = ConfiguracaoPauta(
                            anexarEstatistica = anexarEstatistica,
                            criterioAvaliado = criterioAvaliado,
                            criterioExclusao = criterioExclusao,
                            incluirAreasLetrasCiencias = incluirAreas,
                            formatoFolha = formatoFolha
                        )
                        PautaSettingsPrefs.guardarConfiguracao(context, config)
                        onBack()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(imageVector = Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Guardar Definições",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

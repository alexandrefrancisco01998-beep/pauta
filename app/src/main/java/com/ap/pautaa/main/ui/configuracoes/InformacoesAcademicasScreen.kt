package com.ap.pautaa.main.ui.configuracoes

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ap.pautaa.R
import com.ap.pautaa.main.ui.perfil.LogoUniversidadeImage
import com.ap.pautaa.main.ui.perfil.UniversidadeLogoManager
import com.ap.pautaa.main.ui.perfil.LogoInstituicaoImage
import com.ap.pautaa.main.ui.perfil.InstituicaoLogoManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FirebaseFirestore

data class FormacaoItem(
    val id: String = "",
    var instituicao: String = "",
    var curso: String = "",
    var nota: String = "",
    var ano: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InformacoesAcademicasScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    // 1. Formação de Professores (idêntico a EspecialidadeBottomSheet)
    var instituicaoFormacao by remember { mutableStateOf("") }
    var anoFormacao by remember { mutableStateOf("") }
    var nivelFormacao by remember { mutableStateOf("") }
    var especialidadeFormacao by remember { mutableStateOf("") }
    var salvandoFormacaoProf by remember { mutableStateOf(false) }

    // 2. Licenciatura
    var licenciaturaInstituicao by remember { mutableStateOf(carregarCampoDoCache(context, "licenciatura_instituicao")) }
    var licenciaturaCurso by remember { mutableStateOf(carregarCampoDoCache(context, "licenciatura_curso")) }
    var licenciaturaNota by remember { mutableStateOf(carregarCampoDoCache(context, "licenciatura_nota")) }
    var licenciaturaAno by remember { mutableStateOf(carregarCampoDoCache(context, "licenciatura_ano")) }
    var salvandoLicenciatura by remember { mutableStateOf(false) }

    // 3. Outras Formações / Outros Cursos (Cards inline)
    var outrasFormacoes by remember { mutableStateOf<List<FormacaoItem>>(emptyList()) }

    val sucesso = stringResource(R.string.guardado_com_sucesso)
    val usuarioNaoAutenticado = stringResource(R.string.usuario_nao_autenticado)
    val erroAoGuardar = stringResource(R.string.erro_ao_guardar)

    LaunchedEffect(currentUserId) {
        if (currentUserId != null) {
            // Carregar formação do Realtime Database (userPerfilData)
            FirebaseDatabase.getInstance().getReference("userPerfilData").child(currentUserId)
                .get().addOnSuccessListener { s ->
                    instituicaoFormacao = s.child("especialidade").value as? String ?: ""
                    anoFormacao = s.child("formacaoAno").value as? String ?: ""
                    nivelFormacao = s.child("formacaoNivel").value as? String ?: ""
                    especialidadeFormacao = s.child("formacaoEspecialidade").value as? String ?: ""
                }

            // Carregar certificados/outras formações
            FirebaseDatabase.getInstance().getReference("userCertificados").child(currentUserId)
                .get().addOnSuccessListener { snapshot ->
                    val lista = mutableListOf<FormacaoItem>()
                    snapshot.children.forEach { child ->
                        val item = FormacaoItem(
                            id = child.key.orEmpty(),
                            instituicao = child.child("instituicao").value as? String ?: "",
                            curso = child.child("curso").value as? String ?: "",
                            nota = child.child("nota").value as? String ?: "",
                            ano = child.child("ano").value as? String ?: ""
                        )
                        lista.add(item)
                    }
                    outrasFormacoes = lista
                }
        }
        carregarPerfilDoFirestore { doc ->
            licenciaturaInstituicao = doc.getString("licenciatura_instituicao") ?: licenciaturaInstituicao
            licenciaturaCurso = doc.getString("licenciatura_curso") ?: licenciaturaCurso
            licenciaturaNota = doc.getString("licenciatura_nota") ?: licenciaturaNota
            licenciaturaAno = doc.getString("licenciatura_ano") ?: licenciaturaAno
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // CARD 1: Formação de Professores (idêntico a EspecialidadeBottomSheet)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(cardShape())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Formação de Professores", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            // Instituição com sugestões e logótipo
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LogoInstituicaoImage(instituicaoNome = instituicaoFormacao, tamanho = 44.dp)
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = instituicaoFormacao,
                            onValueChange = { instituicaoFormacao = it },
                            label = { Text(stringResource(R.string.perfil_instituicao_formacao)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                val sugestoesFormacao = remember(instituicaoFormacao) {
                    if (instituicaoFormacao.isBlank()) emptyList()
                    else InstituicaoLogoManager.TODAS_INSTITUICOES.filter { inst ->
                        inst.nome.contains(instituicaoFormacao, ignoreCase = true)
                    }.take(4)
                }

                if (sugestoesFormacao.isNotEmpty() && !sugestoesFormacao.any { it.nome.equals(instituicaoFormacao, ignoreCase = true) }) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(6.dp)) {
                            sugestoesFormacao.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { instituicaoFormacao = item.nome }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    LogoInstituicaoImage(instituicaoNome = item.nome, tamanho = 32.dp)
                                    Text(item.nome, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = anoFormacao,
                onValueChange = { anoFormacao = it.filter(Char::isDigit).take(4) },
                label = { Text(stringResource(R.string.perfil_ano_conclusao)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            val opcoesFormacao = listOf("10+1", "12+3", "12+1", "10+3")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Formação (ex: 10+1)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    opcoesFormacao.forEach { opt ->
                        FilterChip(
                            selected = especialidadeFormacao == opt,
                            onClick = { especialidadeFormacao = opt },
                            label = { Text(opt, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
                OutlinedTextField(
                    value = especialidadeFormacao,
                    onValueChange = { especialidadeFormacao = it },
                    label = { Text("Formação (ex: 10+1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (salvandoFormacaoProf) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    TextButton(
                        onClick = {
                            salvandoFormacaoProf = true
                            if (currentUserId != null) {
                                FirebaseDatabase.getInstance().getReference("userPerfilData").child(currentUserId)
                                    .updateChildren(
                                        mapOf(
                                            "especialidade" to instituicaoFormacao.trim(),
                                            "formacaoAno" to anoFormacao,
                                            "formacaoNivel" to nivelFormacao.trim(),
                                            "formacaoEspecialidade" to especialidadeFormacao.trim()
                                        )
                                    )
                                    .addOnSuccessListener {
                                        salvandoFormacaoProf = false
                                        Toast.makeText(context, sucesso, Toast.LENGTH_SHORT).show()
                                    }
                                    .addOnFailureListener {
                                        salvandoFormacaoProf = false
                                        Toast.makeText(context, erroAoGuardar, Toast.LENGTH_SHORT).show()
                                    }
                            } else {
                                salvandoFormacaoProf = false
                                Toast.makeText(context, usuarioNaoAutenticado, Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("Guardar Formação", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // CARD 2: Licenciaturas
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(cardShape())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Licenciaturas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            // Instituição com sugestões e logótipo
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LogoUniversidadeImage(nomeOuCurso = licenciaturaInstituicao, tamanho = 44.dp)
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = licenciaturaInstituicao,
                            onValueChange = { licenciaturaInstituicao = it },
                            label = { Text("Universidade ou Instituto") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                val sugestoesLic = remember(licenciaturaInstituicao) {
                    if (licenciaturaInstituicao.isBlank()) emptyList()
                    else UniversidadeLogoManager.TODAS_UNIVERSIDADES.filter { univ ->
                        univ.nome.contains(licenciaturaInstituicao, ignoreCase = true) || univ.id.contains(licenciaturaInstituicao, ignoreCase = true)
                    }.take(4)
                }

                if (sugestoesLic.isNotEmpty() && !sugestoesLic.any { it.nome.equals(licenciaturaInstituicao, ignoreCase = true) }) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(6.dp)) {
                            sugestoesLic.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { licenciaturaInstituicao = item.nome }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    LogoUniversidadeImage(nomeOuCurso = item.nome, tamanho = 32.dp)
                                    Text(item.nome, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = licenciaturaCurso,
                onValueChange = { licenciaturaCurso = it },
                label = { Text(stringResource(R.string.campo_curso)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = licenciaturaNota,
                onValueChange = { licenciaturaNota = it },
                label = { Text(stringResource(R.string.campo_nota)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = licenciaturaAno,
                onValueChange = { licenciaturaAno = it.filter(Char::isDigit).take(4) },
                label = { Text(stringResource(R.string.campo_ano)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (salvandoLicenciatura) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    TextButton(
                        onClick = {
                            salvandoLicenciatura = true
                            val dadosMap = mapOf(
                                "licenciatura_instituicao" to licenciaturaInstituicao.trim(),
                                "licenciatura_curso" to licenciaturaCurso.trim(),
                                "licenciatura_nota" to licenciaturaNota.trim(),
                                "licenciatura_ano" to licenciaturaAno.trim()
                            )
                            if (currentUserId != null) {
                                FirebaseFirestore.getInstance().collection("users").document(currentUserId)
                                    .update(dadosMap)
                                    .addOnSuccessListener {
                                        val prefs = context.getSharedPreferences("perfil_cache", Context.MODE_PRIVATE).edit()
                                        dadosMap.forEach { (k, v) -> prefs.putString(k, v) }
                                        prefs.apply()
                                        salvandoLicenciatura = false
                                        Toast.makeText(context, sucesso, Toast.LENGTH_SHORT).show()
                                    }
                                    .addOnFailureListener {
                                        salvandoLicenciatura = false
                                        Toast.makeText(context, erroAoGuardar, Toast.LENGTH_SHORT).show()
                                    }
                            } else {
                                salvandoLicenciatura = false
                                Toast.makeText(context, usuarioNaoAutenticado, Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("Guardar Licenciatura", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. Outros Cursos / Outras Formações (Cards inline gerados ao clicar em "+")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(cardShape())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Outras Formações / Outros Cursos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton(onClick = {
                    outrasFormacoes = outrasFormacoes + FormacaoItem()
                }) {
                    Icon(Icons.Filled.Add, contentDescription = "Adicionar Outro Curso")
                }
            }

            if (outrasFormacoes.isEmpty()) {
                Text("Nenhum outro curso adicionado.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                outrasFormacoes.forEachIndexed { index, item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Curso ${index + 1}", fontWeight = FontWeight.Bold)
                                IconButton(onClick = {
                                    if (currentUserId != null && item.id.isNotBlank()) {
                                        FirebaseDatabase.getInstance().getReference("userCertificados").child(currentUserId).child(item.id).removeValue()
                                    }
                                    outrasFormacoes = outrasFormacoes.filterIndexed { i, _ -> i != index }
                                }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remover", tint = MaterialTheme.colorScheme.error)
                                }
                            }

                            // Instituição com sugestões
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    LogoUniversidadeImage(nomeOuCurso = item.instituicao, tamanho = 36.dp)
                                    OutlinedTextField(
                                        value = item.instituicao,
                                        onValueChange = { novoVal ->
                                            outrasFormacoes = outrasFormacoes.mapIndexed { i, f ->
                                                if (i == index) f.copy(instituicao = novoVal) else f
                                            }
                                        },
                                        label = { Text("Universidade ou Instituto") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                val sugestoesCard = remember(item.instituicao) {
                                    if (item.instituicao.isBlank()) emptyList()
                                    else UniversidadeLogoManager.TODAS_UNIVERSIDADES.filter { univ ->
                                        univ.nome.contains(item.instituicao, ignoreCase = true) || univ.id.contains(item.instituicao, ignoreCase = true)
                                    }.take(4)
                                }

                                if (sugestoesCard.isNotEmpty() && !sugestoesCard.any { item.instituicao.equals(it.nome, ignoreCase = true) }) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Column(modifier = Modifier.padding(4.dp)) {
                                            sugestoesCard.forEach { sug ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .clickable {
                                                            outrasFormacoes = outrasFormacoes.mapIndexed { i, f ->
                                                                if (i == index) f.copy(instituicao = sug.nome) else f
                                                            }
                                                        }
                                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    LogoUniversidadeImage(nomeOuCurso = sug.nome, tamanho = 24.dp)
                                                    Text(sug.nome, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = item.curso,
                                onValueChange = { novoVal ->
                                    outrasFormacoes = outrasFormacoes.mapIndexed { i, f ->
                                        if (i == index) f.copy(curso = novoVal) else f
                                    }
                                },
                                label = { Text(stringResource(R.string.campo_curso)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = item.nota,
                                onValueChange = { novoVal ->
                                    outrasFormacoes = outrasFormacoes.mapIndexed { i, f ->
                                        if (i == index) f.copy(nota = novoVal) else f
                                    }
                                },
                                label = { Text(stringResource(R.string.campo_nota)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = item.ano,
                                onValueChange = { novoVal ->
                                    outrasFormacoes = outrasFormacoes.mapIndexed { i, f ->
                                        if (i == index) f.copy(ano = novoVal.filter(Char::isDigit).take(4)) else f
                                    }
                                },
                                label = { Text(stringResource(R.string.campo_ano)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        if (currentUserId != null) {
                                            val ref = if (item.id.isNotBlank()) {
                                                FirebaseDatabase.getInstance().getReference("userCertificados").child(currentUserId).child(item.id)
                                            } else {
                                                FirebaseDatabase.getInstance().getReference("userCertificados").child(currentUserId).push()
                                            }
                                            val dados = mapOf(
                                                "instituicao" to item.instituicao.trim(),
                                                "curso" to item.curso.trim(),
                                                "nota" to item.nota.trim(),
                                                "ano" to item.ano.trim(),
                                                "timestamp" to System.currentTimeMillis()
                                            )
                                            ref.setValue(dados).addOnSuccessListener {
                                                Toast.makeText(context, sucesso, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                ) {
                                    Text("Guardar Curso", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

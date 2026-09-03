package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun LoginScreen(
    onAutenticado: () -> Unit,
    onModoCadastroChange: (Boolean) -> Unit = {},
    viewModel: LoginViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.modoCadastro) {
        onModoCadastroChange(uiState.modoCadastro)
    }

    LaunchedEffect(uiState.autenticadoComSucesso) {
        if (uiState.autenticadoComSucesso) {
            onAutenticado()
        }
    }

    val bloqueado = uiState.carregando || uiState.carregandoGoogle
    val scrollState = rememberScrollState()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(32.dp))

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "P",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = if (uiState.modoCadastro) "Criar conta" else "Bem-vindo de volta",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (uiState.modoCadastro)
                    "Crie sua conta para gerir as suas turmas no Pautaa"
                else
                    "Entre para continuar a gerir as suas turmas",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(32.dp))

            if (uiState.modoCadastro) {
                OutlinedTextField(
                    value = uiState.nome,
                    onValueChange = viewModel::onNomeChanged,
                    label = { Text("Nome") },
                    isError = uiState.erroNome != null,
                    supportingText = uiState.erroNome?.let { { Text(it) } },
                    singleLine = true,
                    enabled = !bloqueado,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = uiState.email,
                onValueChange = viewModel::onEmailChanged,
                label = { Text("Email") },
                leadingIcon = { Icon(Icons.Default.Mail, contentDescription = null) },
                isError = uiState.erroEmail != null,
                supportingText = uiState.erroEmail?.let { { Text(it) } },
                singleLine = true,
                enabled = !bloqueado,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = uiState.senha,
                onValueChange = viewModel::onSenhaChanged,
                label = { Text("Senha") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = viewModel::toggleSenhaVisivel) {
                        Icon(
                            if (uiState.senhaVisivel) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (uiState.senhaVisivel) "Ocultar senha" else "Mostrar senha"
                        )
                    }
                },
                visualTransformation = if (uiState.senhaVisivel) VisualTransformation.None else PasswordVisualTransformation(),
                isError = uiState.erroSenha != null,
                supportingText = uiState.erroSenha?.let { { Text(it) } },
                singleLine = true,
                enabled = !bloqueado,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            if (uiState.modoCadastro) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = uiState.confirmarSenha,
                    onValueChange = viewModel::onConfirmarSenhaChanged,
                    label = { Text("Confirmar senha") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    visualTransformation = if (uiState.senhaVisivel) VisualTransformation.None else PasswordVisualTransformation(),
                    isError = uiState.erroConfirmarSenha != null,
                    supportingText = uiState.erroConfirmarSenha?.let { { Text(it) } },
                    singleLine = true,
                    enabled = !bloqueado,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            uiState.mensagemErroGeral?.let {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = {
                    if (uiState.modoCadastro) {
                        viewModel.cadastrarComEmail(context)
                    } else {
                        viewModel.entrarComEmail(context)
                    }
                },
                enabled = !bloqueado,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (uiState.carregando) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        if (uiState.modoCadastro) "Criar conta" else "Entrar",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Divider(modifier = Modifier.weight(1f))
                Text(
                    "ou continue com",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                Divider(modifier = Modifier.weight(1f))
            }

            Spacer(Modifier.height(20.dp))

            OutlinedButton(
                onClick = { viewModel.iniciarLoginGoogle(context) },
                enabled = !bloqueado,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant
                ),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (uiState.carregandoGoogle) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = GoogleIcon,
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Continuar com Google",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (uiState.modoCadastro) "Já tem conta?" else "Ainda não tem conta?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        viewModel.setModoCadastro(!uiState.modoCadastro)
                    },
                    enabled = !bloqueado
                ) {
                    Text(
                        if (uiState.modoCadastro) "Entrar" else "Criar conta",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

private val GoogleIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "GoogleIcon",
        defaultWidth = 20.dp,
        defaultHeight = 20.dp,
        viewportWidth = 48f,
        viewportHeight = 48f
    ).apply {
        path(fill = SolidColor(Color(0xFF4285F4)), pathFillType = PathFillType.NonZero) {
            moveTo(45.12f, 24.5f)
            curveTo(45.12f, 22.83f, 44.98f, 21.17f, 44.68f, 19.54f)
            horizontalLineTo(24f)
            verticalLineTo(28.93f)
            horizontalLineTo(36f)
            curveTo(35.5f, 31.71f, 33.87f, 34.15f, 31.47f, 35.74f)
            verticalLineTo(41.24f)
            horizontalLineTo(38.55f)
            curveTo(42.7f, 37.41f, 45.12f, 31.5f, 45.12f, 24.5f)
            close()
        }
        path(fill = SolidColor(Color(0xFF34A853)), pathFillType = PathFillType.NonZero) {
            moveTo(24f, 46f)
            curveTo(29.94f, 46f, 34.92f, 44.03f, 38.55f, 41.24f)
            lineTo(31.47f, 35.74f)
            curveTo(29.49f, 37.08f, 26.96f, 37.85f, 24f, 37.85f)
            curveTo(18.28f, 37.85f, 13.44f, 33.99f, 11.7f, 28.8f)
            horizontalLineTo(4.4f)
            verticalLineTo(34.47f)
            curveTo(8.02f, 41.66f, 15.44f, 46f, 24f, 46f)
            close()
        }
        path(fill = SolidColor(Color(0xFFFBBC05)), pathFillType = PathFillType.NonZero) {
            moveTo(11.7f, 28.8f)
            curveTo(11.24f, 27.46f, 10.98f, 26.03f, 10.98f, 24.55f)
            curveTo(10.98f, 23.07f, 11.24f, 21.64f, 11.7f, 20.3f)
            verticalLineTo(14.63f)
            horizontalLineTo(4.4f)
            curveTo(2.87f, 17.66f, 2f, 21.0f, 2f, 24.55f)
            curveTo(2f, 28.1f, 2.87f, 31.44f, 4.4f, 34.47f)
            close()
        }
        path(fill = SolidColor(Color(0xFFEA4335)), pathFillType = PathFillType.NonZero) {
            moveTo(24f, 11.25f)
            curveTo(27.24f, 11.25f, 30.14f, 12.36f, 32.42f, 14.53f)
            lineTo(38.71f, 8.25f)
            curveTo(34.91f, 4.71f, 29.93f, 2.55f, 24f, 2.55f)
            curveTo(15.44f, 2.55f, 8.02f, 6.89f, 4.4f, 14.08f)
            lineTo(11.7f, 19.75f)
            curveTo(13.44f, 14.56f, 18.28f, 11.25f, 24f, 11.25f)
            close()
        }
    }.build()
}
package com.ap.pautaa.main.ui.perfil
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import android.app.Activity
import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.ap.pautaa.R
import com.ap.pautaa.TokenSyncWorker
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

/**
 * Ecrã de login/cadastro em Compose puro, mostrado no lugar do Perfil
 * quando não há utilizador autenticado (FirebaseAuth.currentUser == null).
 *
 * Usa Credential Manager (androidx.credentials) para o login com Google,
 * o mesmo mecanismo moderno já usado em Main.kt — nada de
 * GoogleSignInClient/startActivityForResult.
 *
 * Não é uma Activity nova: é apenas conteúdo de tela dentro do NavHost
 * existente, chamado a partir do PerfilScreen.
 */
@Composable
fun LoginScreen(
    onAutenticado: () -> Unit,
    onModoCadastroChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val auth = remember { FirebaseAuth.getInstance() }
    val firestore = remember { FirebaseFirestore.getInstance() }
    val credentialManager = remember { CredentialManager.create(context) }

    var modoCadastro by remember { mutableStateOf(false) }

    LaunchedEffect(modoCadastro) {
        onModoCadastroChange(modoCadastro)
    }

    var nome by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var confirmarSenha by remember { mutableStateOf("") }
    var senhaVisivel by remember { mutableStateOf(false) }

    var erroNome by remember { mutableStateOf<String?>(null) }
    var erroEmail by remember { mutableStateOf<String?>(null) }
    var erroSenha by remember { mutableStateOf<String?>(null) }
    var erroConfirmarSenha by remember { mutableStateOf<String?>(null) }
    var mensagemErroGeral by remember { mutableStateOf<String?>(null) }

    var carregando by remember { mutableStateOf(false) }
    var carregandoGoogle by remember { mutableStateOf(false) }

    fun limparErros() {
        erroNome = null
        erroEmail = null
        erroSenha = null
        erroConfirmarSenha = null
        mensagemErroGeral = null
    }

    fun validarCampos(): Boolean {
        limparErros()
        var valido = true

        if (modoCadastro && nome.trim().length < 3) {
            erroNome = "Nome deve ter pelo menos 3 caracteres"
            valido = false
        }
        if (email.isBlank()) {
            erroEmail = "Insira seu email"
            valido = false
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            erroEmail = "Email inválido"
            valido = false
        }
        if (senha.isBlank()) {
            erroSenha = "Insira sua senha"
            valido = false
        } else if (senha.length < 6) {
            erroSenha = "A senha deve ter pelo menos 6 caracteres"
            valido = false
        }
        if (modoCadastro && senha != confirmarSenha) {
            erroConfirmarSenha = "As senhas não coincidem"
            valido = false
        }
        return valido
    }

    fun criarPerfilBasico(userId: String, nomeUsuario: String, emailUsuario: String) {
        val dados = hashMapOf(
            "name" to nomeUsuario,
            "email" to emailUsuario,
            "provider" to "email",
            "createdAt" to System.currentTimeMillis()
        )
        firestore.collection("users").document(userId).set(dados)
            .addOnCompleteListener {
                TokenSyncWorker.agendar(context.applicationContext, userId)
                carregando = false
                onAutenticado()
            }
    }

    fun entrarComEmail() {
        if (!validarCampos()) return
        carregando = true
        val emailTrim = email.trim()
        val senhaTrim = senha.trim()

        auth.signInWithEmailAndPassword(emailTrim, senhaTrim)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val userId = auth.currentUser?.uid
                    if (userId != null) {
                        TokenSyncWorker.agendar(context.applicationContext, userId)
                    }
                    carregando = false
                    onAutenticado()
                } else {
                    carregando = false
                    mensagemErroGeral = when (val ex = task.exception) {
                        is FirebaseAuthInvalidCredentialsException -> "Email ou senha incorretos"
                        is FirebaseAuthInvalidUserException -> when (ex.errorCode) {
                            "ERROR_USER_NOT_FOUND" -> "Utilizador não encontrado. Crie uma conta primeiro"
                            "ERROR_USER_DISABLED" -> "Esta conta foi desativada"
                            else -> "Erro ao encontrar utilizador"
                        }
                        else -> "Erro no login: ${ex?.message}"
                    }
                }
            }
    }

    fun cadastrarComEmail() {
        if (!validarCampos()) return
        carregando = true
        val nomeTrim = nome.trim()
        val emailTrim = email.trim()
        val senhaTrim = senha.trim()

        auth.createUserWithEmailAndPassword(emailTrim, senhaTrim)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val userId = auth.currentUser?.uid
                    if (userId != null) {
                        criarPerfilBasico(userId, nomeTrim, emailTrim)
                    } else {
                        carregando = false
                        mensagemErroGeral = "Erro ao obter ID do utilizador"
                    }
                } else {
                    carregando = false
                    mensagemErroGeral = when (val ex = task.exception) {
                        is FirebaseAuthUserCollisionException -> "Este email já está cadastrado. Faça login"
                        is FirebaseAuthWeakPasswordException -> "Senha muito fraca. Use pelo menos 6 caracteres"
                        is FirebaseAuthInvalidCredentialsException -> "Email inválido"
                        else -> "Falha no cadastro: ${ex?.message}"
                    }
                }
            }
    }

    fun autenticarComGoogleCredential(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = auth.currentUser
                    val userId = user?.uid
                    if (userId == null) {
                        carregandoGoogle = false
                        mensagemErroGeral = "Erro ao obter ID do utilizador"
                        return@addOnCompleteListener
                    }
                    firestore.collection("users").document(userId).get()
                        .addOnSuccessListener { document ->
                            if (!document.exists()) {
                                val dados = hashMapOf(
                                    "name" to (user.displayName ?: ""),
                                    "email" to (user.email ?: ""),
                                    "photoUrl" to (user.photoUrl?.toString() ?: ""),
                                    "provider" to "google",
                                    "createdAt" to System.currentTimeMillis()
                                )
                                firestore.collection("users").document(userId).set(dados)
                                    .addOnCompleteListener {
                                        TokenSyncWorker.agendar(context.applicationContext, userId)
                                        carregandoGoogle = false
                                        onAutenticado()
                                    }
                            } else {
                                TokenSyncWorker.agendar(context.applicationContext, userId)
                                carregandoGoogle = false
                                onAutenticado()
                            }
                        }
                        .addOnFailureListener { e ->
                            carregandoGoogle = false
                            mensagemErroGeral = "Erro ao verificar utilizador: ${e.message}"
                        }
                } else {
                    carregandoGoogle = false
                    mensagemErroGeral = "Falha na autenticação: ${task.exception?.message}"
                }
            }
    }

    fun iniciarLoginGoogle() {
        limparErros()
        carregandoGoogle = true

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(context.getString(R.string.default_web_client_id))
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val activity = context as? Activity
                val result = if (activity != null) {
                    credentialManager.getCredential(request = request, context = activity)
                } else {
                    credentialManager.getCredential(request = request, context = context)
                }
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    try {
                        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                        autenticarComGoogleCredential(idToken)
                    } catch (e: GoogleIdTokenParsingException) {
                        carregandoGoogle = false
                        mensagemErroGeral = "Token inválido"
                    }
                } else {
                    carregandoGoogle = false
                    mensagemErroGeral = "Credencial não suportada"
                }
            } catch (e: GetCredentialException) {
                carregandoGoogle = false
                mensagemErroGeral = "Falha ao obter credencial: ${e.message}"
            }
        }
    }

    val bloqueado = carregando || carregandoGoogle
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

            // Monograma "P" — a mesma âncora visual em todo o fluxo de
            // autenticação, para que login/cadastro não pareçam uma tela
            // genérica emprestada de outro app.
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
                text = if (modoCadastro) "Criar conta" else "Bem-vindo de volta",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (modoCadastro)
                    "Crie sua conta para gerir as suas turmas no Pautaa"
                else
                    "Entre para continuar a gerir as suas turmas",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(32.dp))

            if (modoCadastro) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it; erroNome = null },
                    label = { Text("Nome") },
                    isError = erroNome != null,
                    supportingText = erroNome?.let { { Text(it) } },
                    singleLine = true,
                    enabled = !bloqueado,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it; erroEmail = null },
                label = { Text("Email") },
                leadingIcon = { Icon(Icons.Default.Mail, contentDescription = null) },
                isError = erroEmail != null,
                supportingText = erroEmail?.let { { Text(it) } },
                singleLine = true,
                enabled = !bloqueado,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = senha,
                onValueChange = { senha = it; erroSenha = null },
                label = { Text("Senha") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { senhaVisivel = !senhaVisivel }) {
                        Icon(
                            if (senhaVisivel) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (senhaVisivel) "Ocultar senha" else "Mostrar senha"
                        )
                    }
                },
                visualTransformation = if (senhaVisivel) VisualTransformation.None else PasswordVisualTransformation(),
                isError = erroSenha != null,
                supportingText = erroSenha?.let { { Text(it) } },
                singleLine = true,
                enabled = !bloqueado,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            if (modoCadastro) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = confirmarSenha,
                    onValueChange = { confirmarSenha = it; erroConfirmarSenha = null },
                    label = { Text("Confirmar senha") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    visualTransformation = if (senhaVisivel) VisualTransformation.None else PasswordVisualTransformation(),
                    isError = erroConfirmarSenha != null,
                    supportingText = erroConfirmarSenha?.let { { Text(it) } },
                    singleLine = true,
                    enabled = !bloqueado,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            mensagemErroGeral?.let {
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
                onClick = { if (modoCadastro) cadastrarComEmail() else entrarComEmail() },
                enabled = !bloqueado,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (carregando) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        if (modoCadastro) "Criar conta" else "Entrar",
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
                onClick = { iniciarLoginGoogle() },
                enabled = !bloqueado,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant
                ),
                // Padding conforme "Sign in with Google" branding guidelines
                // (Android/Web): 12dp antes do logo, 10dp entre logo e texto,
                // 12dp depois do texto — usamos Material guidelines para
                // boundary/cor do botão (recomendado pela própria Google
                // para apps M3), mas mantemos esta proporção do conteúdo.
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (carregandoGoogle) {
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
                    if (modoCadastro) "Já tem conta?" else "Ainda não tem conta?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        modoCadastro = !modoCadastro
                        limparErros()
                    },
                    enabled = !bloqueado
                ) {
                    Text(
                        if (modoCadastro) "Entrar" else "Criar conta",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Ícone oficial do Google ("G" multicolor), como ImageVector — evita
 * depender de um drawable XML separado no módulo de recursos. Path
 * padrão do "G" de 4 cores usado nos botões "Sign in with Google".
 */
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
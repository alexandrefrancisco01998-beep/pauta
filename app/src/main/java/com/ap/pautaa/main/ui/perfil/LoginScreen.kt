package com.ap.pautaa.main.ui.perfil

import android.app.Activity
import android.content.MutableContextWrapper
import android.util.Base64
import android.util.Patterns
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.security.SecureRandom

@Composable
fun Modifier.bounceClick(
    enabled: Boolean = true,
    scaleDownFactor: Float = 0.95f,
    onClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return this
        .escalaAoTocar(interactionSource, enabled, scaleDownFactor)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/** Efeito de "salto" para botões: usa o mesmo interactionSource do Button. */
@Composable
private fun Modifier.escalaAoTocar(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    scaleDownFactor: Float = 0.95f
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDownFactor else 1f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = 400f),
        label = "bounceScaleAnimation"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun LoginScreen(
    onVoltar: () -> Unit = {},
    onAutenticado: (ehContaNova: Boolean) -> Unit,
    viewModel: LoginViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsState()
    var folhaEmailAberta by remember { mutableStateOf(false) }

    // Evita memory leak em rotação de tela e garante um contexto de Activity válido.
    val activityContextWrapper = remember { MutableContextWrapper(context) }
    LaunchedEffect(context) {
        (context as? Activity)?.let { activityContextWrapper.baseContext = it }
    }

    val msgErroSuporte = stringResource(R.string.erro_credencial_nao_suportada)
    val msgErroEntrar = stringResource(R.string.login2_erro_entrar)
    val msgSemConta = stringResource(R.string.erro_nenhuma_conta_google)

    LaunchedEffect(uiState.autenticadoComSucesso) {
        if (uiState.autenticadoComSucesso) onAutenticado(uiState.ehContaNova)
    }

    fun gerarNonce(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING)
    }

    fun construirRequestGoogleId(filtrarAutorizadas: Boolean): GetCredentialRequest {
        val opcao = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(filtrarAutorizadas)
            .setServerClientId(context.getString(R.string.default_web_client_id))
            .setAutoSelectEnabled(false)
            .setNonce(gerarNonce())
            .build()
        return GetCredentialRequest.Builder().addCredentialOption(opcao).build()
    }

    fun construirRequestBotaoGoogle(): GetCredentialRequest {
        val opcao = GetSignInWithGoogleOption.Builder(
            serverClientId = context.getString(R.string.default_web_client_id)
        ).setNonce(gerarNonce()).build()
        return GetCredentialRequest.Builder().addCredentialOption(opcao).build()
    }

    suspend fun obterCredencial(manager: CredentialManager, request: GetCredentialRequest) =
        manager.getCredential(request = request, context = activityContextWrapper)

    fun processarCredencial(credential: androidx.credentials.Credential) {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            viewModel.autenticarComGoogleToken(idToken)
        } else {
            viewModel.definirErroGeral(msgErroSuporte)
        }
    }

    fun dispararLoginGoogle() {
        viewModel.limparErros()
        viewModel.definirCarregandoGoogle(true)
        scope.launch {
            val manager = CredentialManager.create(context)

            // 3ª tentativa: fluxo "botão", contorna o NoCredentialException falso-positivo
            suspend fun tentativaFinalComBotao() {
                try {
                    processarCredencial(obterCredencial(manager, construirRequestBotaoGoogle()).credential)
                } catch (_: GetCredentialCancellationException) {
                    viewModel.definirCarregandoGoogle(false)
                } catch (_: NoCredentialException) {
                    viewModel.definirErroGeral(msgSemConta)
                } catch (_: Exception) {
                    viewModel.definirErroGeral(msgErroEntrar)
                }
            }

            // 2ª tentativa: todas as contas do aparelho
            suspend fun tentativaSemFiltro() {
                try {
                    processarCredencial(
                        obterCredencial(manager, construirRequestGoogleId(filtrarAutorizadas = false)).credential
                    )
                } catch (_: GetCredentialCancellationException) {
                    viewModel.definirCarregandoGoogle(false)
                } catch (_: Exception) {
                    tentativaFinalComBotao()
                }
            }

            // 1ª tentativa: só contas já usadas com o app
            try {
                processarCredencial(
                    obterCredencial(manager, construirRequestGoogleId(filtrarAutorizadas = true)).credential
                )
            } catch (_: GetCredentialCancellationException) {
                viewModel.definirCarregandoGoogle(false)
            } catch (_: Exception) {
                tentativaSemFiltro()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                IconButton(onClick = onVoltar, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.login_voltar))
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_login_choice),
                    contentDescription = null,
                    modifier = Modifier.heightIn(max = 200.dp).fillMaxWidth(0.6f)
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    stringResource(R.string.login_titulo_principal),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.login_subtitulo_principal),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Column(Modifier.fillMaxWidth()) {
                val erro = uiState.mensagemErroGeral
                if (erro != null && !folhaEmailAberta) {
                    Text(
                        erro,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.medium)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                }

                val toqueGoogle = remember { MutableInteractionSource() }
                Button(
                    onClick = { dispararLoginGoogle() },
                    enabled = !uiState.carregandoGoogle,
                    interactionSource = toqueGoogle,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().height(52.dp).escalaAoTocar(toqueGoogle)
                ) {
                    if (uiState.carregandoGoogle) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Box(
                            Modifier.size(24.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "G",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.login_btn_google),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                val toqueEmail = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = {
                        viewModel.limparErros()
                        folhaEmailAberta = true
                    },
                    enabled = !uiState.carregandoGoogle,
                    interactionSource = toqueEmail,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth().height(52.dp).escalaAoTocar(toqueEmail)
                ) {
                    Text(
                        stringResource(R.string.login_btn_email),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }

        if (folhaEmailAberta) {
            FolhaEmail(
                uiState = uiState,
                viewModel = viewModel,
                onEntrar = { viewModel.submeterFormularioEmail(context) },
                onFechar = {
                    folhaEmailAberta = false
                    viewModel.limparErros()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolhaEmail(
    uiState: LoginUiState,
    viewModel: LoginViewModel,
    onEntrar: () -> Unit,
    onFechar: () -> Unit
) {
    val bloqueado = uiState.carregando
    val bloqueadoAtual by rememberUpdatedState(bloqueado)
    val estado = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !bloqueadoAtual }
    )

    var avisoSenha by remember { mutableStateOf<Int?>(null) }
    var aEnviar by remember { mutableStateOf(false) }

    fun recuperarSenha() {
        val email = uiState.email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            avisoSenha = R.string.login2_escreva_email
            return
        }
        aEnviar = true
        FirebaseAuth.getInstance().sendPasswordResetEmail(email).addOnCompleteListener {
            aEnviar = false
            avisoSenha = if (it.isSuccessful) R.string.login2_email_enviado else R.string.login2_erro_enviar
        }
    }

    val transformacao =
        if (uiState.senhaVisivel) VisualTransformation.None else PasswordVisualTransformation()

    ModalBottomSheet(
        onDismissRequest = { if (!bloqueado) onFechar() },
        sheetState = estado
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                stringResource(
                    if (uiState.modoCadastro) R.string.login_dialog_criar_conta
                    else R.string.login_dialog_aceder_email
                ),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                stringResource(
                    if (uiState.modoCadastro) R.string.login_dialog_subtitulo_cadastro
                    else R.string.login_dialog_subtitulo_login
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (uiState.modoCadastro) {
                OutlinedTextField(
                    value = uiState.nome,
                    onValueChange = viewModel::onNomeChanged,
                    label = { Text(stringResource(R.string.login_campo_nome)) },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    isError = uiState.erroNome != null,
                    supportingText = uiState.erroNome?.let { { Text(it) } },
                    singleLine = true,
                    enabled = !bloqueado,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = uiState.email,
                onValueChange = {
                    avisoSenha = null
                    viewModel.onEmailChanged(it)
                },
                label = { Text(stringResource(R.string.login_campo_email)) },
                leadingIcon = { Icon(Icons.Default.Mail, contentDescription = null) },
                isError = uiState.erroEmail != null,
                supportingText = uiState.erroEmail?.let { { Text(it) } },
                singleLine = true,
                enabled = !bloqueado,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email, imeAction = ImeAction.Next
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = uiState.senha,
                onValueChange = viewModel::onSenhaChanged,
                label = { Text(stringResource(R.string.login_campo_senha)) },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                trailingIcon = {
                    TextButton(onClick = { viewModel.toggleSenhaVisivel() }, enabled = !bloqueado) {
                        Text(
                            stringResource(
                                if (uiState.senhaVisivel) R.string.login2_ocultar else R.string.login2_mostrar
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                visualTransformation = transformacao,
                isError = uiState.erroSenha != null,
                supportingText = uiState.erroSenha?.let { { Text(it) } },
                singleLine = true,
                enabled = !bloqueado,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = if (uiState.modoCadastro) ImeAction.Next else ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { if (!bloqueado) onEntrar() }),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            if (uiState.modoCadastro) {
                OutlinedTextField(
                    value = uiState.confirmarSenha,
                    onValueChange = viewModel::onConfirmarSenhaChanged,
                    label = { Text(stringResource(R.string.login_campo_confirmar_senha)) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    visualTransformation = transformacao,
                    isError = uiState.erroConfirmarSenha != null,
                    supportingText = uiState.erroConfirmarSenha?.let { { Text(it) } },
                    singleLine = true,
                    enabled = !bloqueado,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password, imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (!bloqueado) onEntrar() }),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                TextButton(
                    onClick = { recuperarSenha() },
                    enabled = !bloqueado && !aEnviar,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        stringResource(R.string.login2_esqueci),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                avisoSenha?.let {
                    Text(stringResource(it), style = MaterialTheme.typography.bodySmall)
                }
            }

            uiState.mensagemErroGeral?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            val toque = remember { MutableInteractionSource() }
            Button(
                onClick = onEntrar,
                enabled = !bloqueado,
                interactionSource = toque,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().height(52.dp).escalaAoTocar(toque)
            ) {
                if (uiState.carregando) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        stringResource(
                            if (uiState.modoCadastro) R.string.login_btn_cadastrar
                            else R.string.login_btn_entrar
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            TextButton(
                onClick = {
                    avisoSenha = null
                    viewModel.setModoCadastro(!uiState.modoCadastro)
                },
                enabled = !bloqueado,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    stringResource(
                        if (uiState.modoCadastro) R.string.login_ja_tem_conta
                        else R.string.login_nao_tem_conta
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

package com.ap.pautaa.main.ui.perfil

import android.app.Activity
import android.util.Base64
import android.content.MutableContextWrapper
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import kotlinx.coroutines.launch
import java.security.SecureRandom

@Composable
fun Modifier.bounceClick(
    enabled: Boolean = true,
    scaleDownFactor: Float = 0.95f,
    onClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDownFactor else 1f,
        animationSpec = spring(
            dampingRatio = 0.4f,
            stiffness = 400f
        ),
        label = "bounceScaleAnimation"
    )

    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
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
    var dialogoEmailAberto by remember { mutableStateOf(false) }

    // Evita memory leak em rotação de tela e garante que o bottomsheet
    // sempre tenha um contexto de Activity válido.
    val activityContextWrapper = remember { MutableContextWrapper(context) }
    LaunchedEffect(context) {
        (context as? Activity)?.let { activityContextWrapper.baseContext = it }
    }

    val msgErroSuporte = stringResource(R.string.erro_credencial_nao_suportada)
    val msgErroGoogleFmt = stringResource(R.string.erro_falha_google)

    LaunchedEffect(uiState.autenticadoComSucesso) {
        if (uiState.autenticadoComSucesso) {
            onAutenticado(uiState.ehContaNova)
        }
    }

    fun gerarNonce(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING)
    }

    fun construirRequestGoogleId(filtrarAutorizadas: Boolean): GetCredentialRequest {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(filtrarAutorizadas)
            .setServerClientId(context.getString(R.string.default_web_client_id))
            .setAutoSelectEnabled(false)
            .setNonce(gerarNonce())
            .build()

        return GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
    }

    fun construirRequestBotaoGoogle(): GetCredentialRequest {
        val signInOption = GetSignInWithGoogleOption.Builder(
            serverClientId = context.getString(R.string.default_web_client_id)
        )
            .setNonce(gerarNonce())
            .build()

        return GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
    }

    suspend fun obterCredencial(
        credentialManager: CredentialManager,
        request: GetCredentialRequest
    ) = credentialManager.getCredential(request = request, context = activityContextWrapper)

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
            val credentialManager = CredentialManager.create(context)

            suspend fun tentativaFinalComBotao() {
                // 3ª tentativa: fluxo "botão" (GetSignInWithGoogleOption), que não
                // depende do caminho de "contas autorizadas do sistema" e por isso
                // contorna o NoCredentialException falso-positivo causado por dados
                // corrompidos do Google Play Services, mesmo havendo contas no aparelho.
                try {
                    val result = obterCredencial(credentialManager, construirRequestBotaoGoogle())
                    processarCredencial(result.credential)
                } catch (_: GetCredentialCancellationException) {
                    viewModel.definirCarregandoGoogle(false)
                } catch (_: NoCredentialException) {
                    // Realmente não há nenhuma conta Google no aparelho
                    viewModel.definirErroGeral(context.getString(R.string.erro_nenhuma_conta_google))
                } catch (e: GetCredentialException) {
                    viewModel.definirErroGeral(String.format(msgErroGoogleFmt, e.message))
                } catch (e: Exception) {
                    viewModel.definirErroGeral(String.format(msgErroGoogleFmt, e.message))
                }
            }

            suspend fun tentativaSemFiltro() {
                // 2ª tentativa: todas as contas do aparelho, não só as já autorizadas
                try {
                    val result = obterCredencial(credentialManager, construirRequestGoogleId(filtrarAutorizadas = false))
                    processarCredencial(result.credential)
                } catch (_: GetCredentialCancellationException) {
                    viewModel.definirCarregandoGoogle(false)
                } catch (_: NoCredentialException) {
                    tentativaFinalComBotao()
                } catch (_: GetCredentialException) {
                    tentativaFinalComBotao()
                } catch (_: Exception) {
                    tentativaFinalComBotao()
                }
            }

            try {
                // 1ª tentativa: só contas já usadas com o app (bottomsheet mais rápido/limpo)
                val result = obterCredencial(credentialManager, construirRequestGoogleId(filtrarAutorizadas = true))
                processarCredencial(result.credential)
            } catch (_: GetCredentialCancellationException) {
                // Usuário fechou o bottomsheet: não é erro, só desliga o carregando
                viewModel.definirCarregandoGoogle(false)
            } catch (_: NoCredentialException) {
                tentativaSemFiltro()
            } catch (_: GetCredentialException) {
                tentativaSemFiltro()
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
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                IconButton(
                    onClick = onVoltar,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.login_voltar))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_login_choice),
                    contentDescription = null,
                    modifier = Modifier
                        .heightIn(max = 200.dp)
                        .fillMaxWidth(0.6f)
                )

                Spacer(Modifier.height(24.dp))

                Text(
                    text = stringResource(R.string.login_titulo_principal),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.login_subtitulo_principal),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = {
                        viewModel.limparErros()
                        dialogoEmailAberto = true
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .bounceClick {
                            viewModel.limparErros()
                            dialogoEmailAberto = true
                        }
                ) {
                    Text(
                        stringResource(R.string.login_btn_email),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.size(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Button(
                    onClick = { dispararLoginGoogle() },
                    enabled = !uiState.carregandoGoogle,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    if (uiState.carregandoGoogle) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            stringResource(R.string.login_btn_google),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.size(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }

        if (dialogoEmailAberto) {
            LoginEmailDialog(
                uiState = uiState,
                bloqueado = uiState.carregando,
                onNomeChanged = viewModel::onNomeChanged,
                onEmailChanged = viewModel::onEmailChanged,
                onSenhaChanged = viewModel::onSenhaChanged,
                onConfirmarSenhaChanged = viewModel::onConfirmarSenhaChanged,
                onToggleSenhaVisivel = viewModel::toggleSenhaVisivel,
                onToggleModoCadastro = { viewModel.setModoCadastro(!uiState.modoCadastro) },
                onEntrar = { viewModel.submeterFormularioEmail(context) },
                onFechar = {
                    dialogoEmailAberto = false
                    viewModel.limparErros()
                }
            )
        }
    }
}

@Composable
private fun LoginEmailDialog(
    uiState: LoginUiState,
    bloqueado: Boolean,
    onNomeChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onSenhaChanged: (String) -> Unit,
    onConfirmarSenhaChanged: (String) -> Unit,
    onToggleSenhaVisivel: () -> Unit,
    onToggleModoCadastro: () -> Unit,
    onEntrar: () -> Unit,
    onFechar: () -> Unit
) {
    Dialog(
        onDismissRequest = { if (!bloqueado) onFechar() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !bloqueado,
            dismissOnClickOutside = !bloqueado
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .imePadding()
                .background(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.large
                )
                .padding(20.dp)
        ) {
            IconButton(
                onClick = onFechar,
                enabled = !bloqueado,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .bounceClick(enabled = !bloqueado) { onFechar() }
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.login_fechar_dialogo)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 36.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (uiState.modoCadastro) stringResource(R.string.login_dialog_criar_conta) else stringResource(R.string.login_dialog_aceder_email),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = if (uiState.modoCadastro)
                        stringResource(R.string.login_dialog_subtitulo_cadastro)
                    else
                        stringResource(R.string.login_dialog_subtitulo_login),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(20.dp))

                if (uiState.modoCadastro) {
                    OutlinedTextField(
                        value = uiState.nome,
                        onValueChange = onNomeChanged,
                        label = { Text(stringResource(R.string.login_campo_nome)) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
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
                    onValueChange = onEmailChanged,
                    label = { Text(stringResource(R.string.login_campo_email)) },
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
                    onValueChange = onSenhaChanged,
                    label = { Text(stringResource(R.string.login_campo_senha)) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(
                            onClick = onToggleSenhaVisivel,
                            enabled = !bloqueado
                        ) {
                            Icon(
                                if (uiState.senhaVisivel) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (uiState.senhaVisivel) stringResource(R.string.login_ocultar_senha) else stringResource(R.string.login_mostrar_senha)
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
                        onValueChange = onConfirmarSenhaChanged,
                        label = { Text(stringResource(R.string.login_campo_confirmar_senha)) },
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
                    onClick = onEntrar,
                    enabled = !bloqueado,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .bounceClick(enabled = !bloqueado) { onEntrar() }
                ) {
                    if (uiState.carregando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            if (uiState.modoCadastro) stringResource(R.string.login_btn_cadastrar) else stringResource(R.string.login_btn_entrar),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.size(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                TextButton(
                    onClick = onToggleModoCadastro,
                    enabled = !bloqueado
                ) {
                    Text(
                        if (uiState.modoCadastro)
                            stringResource(R.string.login_ja_tem_conta)
                        else
                            stringResource(R.string.login_nao_tem_conta)
                    )
                }
            }
        }
    }
}
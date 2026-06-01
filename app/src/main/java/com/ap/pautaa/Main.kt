package com.ap.pautaa

import android.os.Bundle
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.seguir.SeguidoresRepository
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch
import android.content.Intent
import android.view.View
import androidx.appcompat.widget.AppCompatButton
import com.airbnb.lottie.LottieAnimationView
import com.ap.pautaa.configuracoes.BaseActivity
import com.ap.pautaa.main.MainActivity

class Main : BaseActivity() {

    private lateinit var inputEmail: TextInputEditText
    private lateinit var inputPassword: TextInputEditText
    private lateinit var buttonLogin: TextView
    private lateinit var buttonGoogleLogin: AppCompatButton
    private lateinit var textRegister: TextView
    private lateinit var auth: FirebaseAuth
    private lateinit var credentialManager: CredentialManager
    private lateinit var repository: SeguidoresRepository
    private lateinit var progressGoogle: LottieAnimationView

    companion object {
        private const val TAG = "LoginActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main)

        auth              = FirebaseAuth.getInstance()
        credentialManager = CredentialManager.create(this)
        repository        = SeguidoresRepository(this)

        inputEmail        = findViewById(R.id.input_email)
        inputPassword     = findViewById(R.id.input_password)
        buttonLogin       = findViewById(R.id.button_login)
        buttonGoogleLogin = findViewById(R.id.button_google_login)
        textRegister      = findViewById(R.id.text_register)
        progressGoogle    = findViewById(R.id.progress_google)

        val textForgotPassword: TextView = findViewById(R.id.text_forgot_password)

        buttonLogin.setOnClickListener       { loginUser() }
        buttonGoogleLogin.setOnClickListener { startGoogleSignIn() }
        textRegister.setOnClickListener      { startActivity(Intent(this, RegisterActivity::class.java)) }
        textForgotPassword.setOnClickListener { forgotPassword() }
    }

    // 
    //  LOGIN COM EMAIL
    // 

    private fun loginUser() {
        val email    = inputEmail.text.toString().trim()
        val password = inputPassword.text.toString().trim()

        if (email.isEmpty()) {
            inputEmail.error = getString(R.string.por_favor_insira_seu_email); inputEmail.requestFocus(); return
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            inputEmail.error = getString(R.string.email_invalido); inputEmail.requestFocus(); return
        }
        if (password.isEmpty()) {
            inputPassword.error = getString(R.string.por_favor_insira_sua_senha); inputPassword.requestFocus(); return
        }
        if (password.length < 6) {
            inputPassword.error = getString(R.string.a_senha_deve_ter_pelo_menos_6_caracteres); inputPassword.requestFocus(); return
        }

        buttonLogin.isEnabled = false
        buttonLogin.text      = "A entrar..."

        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                buttonLogin.isEnabled = true
                buttonLogin.text      = "Entrar"
                if (task.isSuccessful) {
                    Log.d(TAG, "Login com email OK")
                    Toast.makeText(this, getString(R.string.login_realizado_com_sucesso), Toast.LENGTH_SHORT).show()
                    irParaMainActivity()
                } else {
                    val msg = when (val ex = task.exception) {
                        is FirebaseAuthInvalidCredentialsException -> "Email ou senha incorretos"
                        is FirebaseAuthInvalidUserException -> when (ex.errorCode) {
                            "ERROR_USER_NOT_FOUND" -> "Utilizador não encontrado. Crie uma conta primeiro"
                            "ERROR_USER_DISABLED"  -> "Esta conta foi desativada"
                            else -> "Erro ao encontrar utilizador"
                        }
                        else -> "Erro no login: ${ex?.message}"
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }
    }

    // 
    //  LOGIN COM GOOGLE — Credential Manager (moderno)
    // 

    private fun startGoogleSignIn() {
        buttonGoogleLogin.isEnabled = false
        progressGoogle.visibility   = View.VISIBLE

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(getString(R.string.default_web_client_id))
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        lifecycleScope.launch {
            try {
                val result = credentialManager.getCredential(request = request, context = this@Main)
                handleCredential(result.credential)
            } catch (e: GetCredentialException) {
                Log.e(TAG, "Credential error: ${e.message}", e)
                resetGoogleButton()
                Toast.makeText(this@Main, "Falha ao obter credencial: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleCredential(credential: androidx.credentials.Credential) {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            try {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                firebaseAuthWithGoogle(idToken)
            } catch (e: GoogleIdTokenParsingException) {
                Log.e(TAG, "Token inválido", e)
                resetGoogleButton()
                Toast.makeText(this, getString(R.string.token_invalido), Toast.LENGTH_SHORT).show()
            }
        } else {
            resetGoogleButton()
            Toast.makeText(this, getString(R.string.credencial_nao_suportada), Toast.LENGTH_SHORT).show()
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                resetGoogleButton()
                if (task.isSuccessful) {
                    Log.d(TAG, "Autenticação Google OK")
                    irParaMainActivity()
                } else {
                    Log.e(TAG, "Falha Firebase", task.exception)
                    Toast.makeText(this, "Falha: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun resetGoogleButton() {
        buttonGoogleLogin.isEnabled = true
        progressGoogle.visibility   = View.GONE
    }

    // 
    //  ESQUECI A SENHA
    // 

    private fun forgotPassword() {
        val email = inputEmail.text.toString().trim()
        if (email.isEmpty()) {
            inputEmail.error = getString(R.string.insira_o_email_para_redefinir_a_senha); inputEmail.requestFocus(); return
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            inputEmail.error = getString(R.string.email_invalido); inputEmail.requestFocus(); return
        }
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Toast.makeText(this, "Email de recuperação enviado para $email", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, "Falha ao enviar email: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                }
            }
    }

    // 
    //  NAVEGAÇÃO
    // 

    private fun irParaMainActivity() {
        val userId = auth.currentUser?.uid ?: return
        TokenSyncWorker.agendar(this, userId)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}





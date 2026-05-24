package com.ap.pautaa.main

import com.ap.pautaa.configuracoes.BaseFragment
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.AppCompatButton
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.seguir.SeguidoresRepository
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch
import android.content.Intent
import com.ap.pautaa.R
import com.ap.pautaa.RegisterActivity
import com.ap.pautaa.TokenSyncWorker

class MainLoginFragment : BaseFragment() {

    private lateinit var inputEmail: TextInputEditText
    private lateinit var inputPassword: TextInputEditText
    private lateinit var buttonLogin: TextView
    private lateinit var buttonGoogleLogin: AppCompatButton
    private lateinit var textRegister: TextView
    private lateinit var auth: FirebaseAuth
    private lateinit var credentialManager: CredentialManager
    private lateinit var repository: SeguidoresRepository
    private lateinit var progressGoogle: CircularProgressIndicator

    companion object {
        private const val TAG = "MainLoginFragment"

        fun newInstance(): MainLoginFragment = MainLoginFragment()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.main, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // INICIALIZA FIREBASE AUTH PRIMEIRO
        auth = FirebaseAuth.getInstance()

        // VERIFICA SE JÁ ESTÁ LOGADO
        if (auth.currentUser != null) {
            irParaMainActivity()
            return
        }

        // SÓ INICIALIZA O RESTO SE NÃO ESTIVER LOGADO
        credentialManager = CredentialManager.create(requireContext())
        repository = SeguidoresRepository(requireContext())

        inputEmail = view.findViewById(R.id.input_email)
        inputPassword = view.findViewById(R.id.input_password)
        buttonLogin = view.findViewById(R.id.button_login)
        buttonGoogleLogin = view.findViewById(R.id.button_google_login)
        textRegister = view.findViewById(R.id.text_register)
        progressGoogle = view.findViewById(R.id.progress_google)

        val textForgotPassword: TextView = view.findViewById(R.id.text_forgot_password)

        buttonLogin.setOnClickListener { loginUser() }
        buttonGoogleLogin.setOnClickListener { startGoogleSignIn() }
        textRegister.setOnClickListener {
            startActivity(Intent(requireContext(), RegisterActivity::class.java))
        }
        textForgotPassword.setOnClickListener { forgotPassword() }
    }

    private fun loginUser() {
        val email = inputEmail.text.toString().trim()
        val password = inputPassword.text.toString().trim()

        if (email.isEmpty()) {
            inputEmail.error = getString(R.string.por_favor_insira_seu_email)
            inputEmail.requestFocus()
            return
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            inputEmail.error = getString(R.string.email_invalido)
            inputEmail.requestFocus()
            return
        }
        if (password.isEmpty()) {
            inputPassword.error = getString(R.string.por_favor_insira_sua_senha)
            inputPassword.requestFocus()
            return
        }
        if (password.length < 6) {
            inputPassword.error = getString(R.string.a_senha_deve_ter_pelo_menos_6_caracteres)
            inputPassword.requestFocus()
            return
        }

        buttonLogin.isEnabled = false
        buttonLogin.text = "A entrar..."

        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(requireActivity()) { task ->
                buttonLogin.isEnabled = true
                buttonLogin.text = "Entrar"
                if (task.isSuccessful) {
                    Log.d(TAG, "Login com email OK")
                    Toast.makeText(requireContext(), getString(R.string.login_realizado_com_sucesso), Toast.LENGTH_SHORT).show()
                    irParaMainActivity()
                } else {
                    val msg = when (val ex = task.exception) {
                        is FirebaseAuthInvalidCredentialsException -> "Email ou senha incorretos"
                        is FirebaseAuthInvalidUserException -> when (ex.errorCode) {
                            "ERROR_USER_NOT_FOUND" -> "Utilizador não encontrado. Crie uma conta primeiro"
                            "ERROR_USER_DISABLED" -> "Esta conta foi desativada"
                            else -> "Erro ao encontrar utilizador"
                        }
                        else -> "Erro no login: ${ex?.message}"
                    }
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                }
            }
    }

    private fun startGoogleSignIn() {
        buttonGoogleLogin.isEnabled = false
        progressGoogle.visibility = View.VISIBLE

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
                val result = credentialManager.getCredential(request = request, context = requireContext())
                handleCredential(result.credential)
            } catch (e: GetCredentialException) {
                Log.e(TAG, "Credential error: ${e.message}", e)
                resetGoogleButton()
                Toast.makeText(requireContext(), "Falha ao obter credencial: ${e.message}", Toast.LENGTH_SHORT).show()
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
                Toast.makeText(requireContext(), getString(R.string.token_invalido), Toast.LENGTH_SHORT).show()
            }
        } else {
            resetGoogleButton()
            Toast.makeText(requireContext(), getString(R.string.credencial_nao_suportada), Toast.LENGTH_SHORT).show()
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener(requireActivity()) { task ->
                resetGoogleButton()
                if (task.isSuccessful) {
                    Log.d(TAG, "Autenticação Google OK")
                    irParaMainActivity()
                } else {
                    Log.e(TAG, "Falha Firebase", task.exception)
                    Toast.makeText(requireContext(), "Falha: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun resetGoogleButton() {
        buttonGoogleLogin.isEnabled = true
        progressGoogle.visibility = View.GONE
    }

    private fun forgotPassword() {
        val email = inputEmail.text.toString().trim()
        if (email.isEmpty()) {
            inputEmail.error = getString(R.string.insira_o_email_para_redefinir_a_senha)
            inputEmail.requestFocus()
            return
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            inputEmail.error = getString(R.string.email_invalido)
            inputEmail.requestFocus()
            return
        }
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Toast.makeText(requireContext(), "Email de recuperação enviado para $email", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(requireContext(), "Falha ao enviar email: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun irParaMainActivity() {
        val userId = auth.currentUser?.uid ?: return
        TokenSyncWorker.agendar(requireContext(), userId)
        startActivity(Intent(requireContext(), MainActivity::class.java))
        requireActivity().finish()
    }
}
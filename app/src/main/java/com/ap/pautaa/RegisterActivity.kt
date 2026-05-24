
package com.ap.pautaa

import com.ap.pautaa.configuracoes.BaseActivity
import android.app.ProgressDialog
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import com.ap.pautaa.main.MainActivity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.tasks.Task
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore

class RegisterActivity : BaseActivity() {

    private lateinit var inputName: TextInputEditText
    private lateinit var inputEmail: TextInputEditText
    private lateinit var inputPassword: TextInputEditText
    private lateinit var inputConfirmPassword: TextInputEditText
    private lateinit var buttonRegister: MaterialButton
    private lateinit var buttonGoogleRegister: MaterialButton
    private lateinit var textLogin: TextView
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var progressDialog: ProgressDialog
    private lateinit var googleSignInClient: GoogleSignInClient

    companion object {
        private const val RC_SIGN_IN = 9001
        private const val TAG = "RegisterActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.registro)

        // Inicializar Firebase Auth e Firestore
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // Configurar Google Sign In
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()

        googleSignInClient = GoogleSignIn.getClient(this, gso)

        // Inicializar componentes
        inputName = findViewById(R.id.input_name)
        inputEmail = findViewById(R.id.input_email)
        inputPassword = findViewById(R.id.input_password)
        inputConfirmPassword = findViewById(R.id.input_confirm_password)
        buttonRegister = findViewById(R.id.button_register)
        buttonGoogleRegister = findViewById(R.id.button_google_register)
        textLogin = findViewById(R.id.text_login)

        // Inicializar progress dialog
        progressDialog = ProgressDialog(this)
        progressDialog.setCancelable(false)

        // Configurar listeners
        buttonRegister.setOnClickListener {
            registerUser()
        }

        buttonGoogleRegister.setOnClickListener {
            signUpWithGoogle()
        }

        textLogin.setOnClickListener {
            finish()
        }
    }

    private fun registerUser() {
        val name = inputName.text.toString().trim()
        val email = inputEmail.text.toString().trim()
        val password = inputPassword.text.toString().trim()
        val confirmPassword = inputConfirmPassword.text.toString().trim()

        Log.d(TAG, "Tentando registrar usuário: $email")

        // Validar campos
        if (name.isEmpty()) {
            inputName.error = getString(R.string.por_favor_insira_seu_nome)
            inputName.requestFocus()
            return
        }

        if (name.length < 3) {
            inputName.error = getString(R.string.nome_deve_ter_pelo_menos_3_caracteres)
            inputName.requestFocus()
            return
        }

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
            inputPassword.error = getString(R.string.por_favor_crie_uma_senha)
            inputPassword.requestFocus()
            return
        }

        if (password.length < 6) {
            inputPassword.error = getString(R.string.a_senha_deve_ter_pelo_menos_6_caracteres)
            inputPassword.requestFocus()
            return
        }

        if (confirmPassword.isEmpty()) {
            inputConfirmPassword.error = getString(R.string.por_favor_confirme_sua_senha)
            inputConfirmPassword.requestFocus()
            return
        }

        if (password != confirmPassword) {
            inputConfirmPassword.error = getString(R.string.as_senhas_nao_coincidem)
            inputConfirmPassword.requestFocus()
            return
        }

        // Mostrar progress dialog
        progressDialog.setMessage(getString(R.string.criando_conta))
        progressDialog.show()

        // Registrar no Firebase Auth
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    Log.d(TAG, "Conta criada com sucesso no Firebase Auth")
                    // Salvar informações adicionais do usuário no Firestore
                    val userId = auth.currentUser?.uid
                    if (userId != null) {
                        val user = hashMapOf(
                            "name" to name,
                            "email" to email,
                            "provider" to "email",
                            "createdAt" to System.currentTimeMillis()
                        )

                        db.collection("users").document(userId)
                            .set(user)
                            .addOnSuccessListener {
                                progressDialog.dismiss()
                                Log.d(TAG, "Dados do usuário salvos no Firestore")
                                Toast.makeText(
                                    this,
                                    "Cadastro realizado com sucesso!",
                                    Toast.LENGTH_SHORT
                                ).show()
                                startActivity(Intent(this, MainActivity::class.java))
                                finish()
                            }
                            .addOnFailureListener { e ->
                                progressDialog.dismiss()
                                Log.e(TAG, " Erro ao salvar dados no Firestore", e)
                                Toast.makeText(
                                    this,
                                    "Erro ao salvar dados: ${e.message}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                    } else {
                        progressDialog.dismiss()
                        Log.e(TAG, " userId é null")
                        Toast.makeText(
                            this,
                            "Erro ao obter ID do usuário",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } else {
                    progressDialog.dismiss()

                    // Log detalhado do erro
                    val exception = task.exception
                    Log.e(TAG, " Erro no cadastro: ${exception?.javaClass?.simpleName}")
                    Log.e(TAG, "Mensagem: ${exception?.message}")

                    // Tratamento específico de erros
                    val errorMessage = when (exception) {
                        is FirebaseAuthUserCollisionException -> {
                            "Este email já está cadastrado. Faça login"
                        }
                        is FirebaseAuthWeakPasswordException -> {
                            "Senha muito fraca. Use pelo menos 6 caracteres"
                        }
                        is FirebaseAuthInvalidCredentialsException -> {
                            "Email inválido"
                        }
                        else -> {
                            "Falha no cadastro: ${exception?.message}"
                        }
                    }

                    Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show()
                }
            }
            .addOnFailureListener { exception ->
                progressDialog.dismiss()
                Log.e(TAG, " Falha crítica no cadastro", exception)
                Toast.makeText(
                    this,
                    "Erro de conexão: ${exception.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun signUpWithGoogle() {
        Log.d(TAG, "Iniciando cadastro com Google")
        // Força o Google a esquecer a conta anterior
        googleSignInClient.signOut().addOnCompleteListener {
            val signInIntent = googleSignInClient.signInIntent
            startActivityForResult(signInIntent, RC_SIGN_IN)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == RC_SIGN_IN) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            handleSignInResult(task)
        }
    }

    private fun handleSignInResult(completedTask: Task<GoogleSignInAccount>) {
        try {
            val account = completedTask.getResult(ApiException::class.java)
            Log.d(TAG, "Google Sign-In bem-sucedido: ${account.email}")
            firebaseAuthWithGoogle(account.idToken!!)
        } catch (e: ApiException) {
            Log.e(TAG, "Google sign in falhou", e)
            Toast.makeText(this, "Falha no cadastro com Google: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        progressDialog.setMessage(getString(R.string.criando_conta_com_google))
        progressDialog.show()

        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    Log.d(TAG, " Autenticação Google realizada com sucesso")
                    val user = auth.currentUser

                    // Verificar se é um novo usuário e salvar no Firestore
                    val userId = user?.uid
                    if (userId != null) {
                        // Verificar se o usuário já existe
                        db.collection("users").document(userId).get()
                            .addOnSuccessListener { document ->
                                if (!document.exists()) {
                                    Log.d(TAG, "Novo usuário Google, salvando no Firestore")
                                    // Novo usuário - salvar informações
                                    val userData = hashMapOf(
                                        "name" to (user.displayName ?: ""),
                                        "email" to (user.email ?: ""),
                                        "photoUrl" to (user.photoUrl?.toString() ?: ""),
                                        "provider" to "google",
                                        "createdAt" to System.currentTimeMillis()
                                    )

                                    db.collection("users").document(userId)
                                        .set(userData)
                                        .addOnSuccessListener {
                                            progressDialog.dismiss()
                                            Log.d(TAG, " Dados do usuário Google salvos no Firestore")
                                            Toast.makeText(
                                                this,
                                                "Bem-vindo, ${user.displayName}!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            startActivity(Intent(this, MainActivity::class.java))
                                            finish()
                                        }
                                        .addOnFailureListener { e ->
                                            progressDialog.dismiss()
                                            Log.e(TAG, " Erro ao salvar dados do Google no Firestore", e)
                                            Toast.makeText(
                                                this,
                                                "Erro ao salvar dados: ${e.message}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                } else {
                                    Log.d(TAG, "Usuário Google já existe, fazendo login")
                                    // Usuário já existe - fazer login
                                    progressDialog.dismiss()
                                    Toast.makeText(
                                        this,
                                        "Bem-vindo de volta, ${user.displayName}!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    startActivity(Intent(this, MainActivity::class.java))
                                    finish()
                                }
                            }
                            .addOnFailureListener { e ->
                                progressDialog.dismiss()
                                Log.e(TAG, " Erro ao verificar usuário no Firestore", e)
                                Toast.makeText(
                                    this,
                                    "Erro ao verificar usuário: ${e.message}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                    } else {
                        progressDialog.dismiss()
                        Log.e(TAG, " userId é null")
                        Toast.makeText(this, getString(R.string.erro_ao_obter_id_do_usuario), Toast.LENGTH_SHORT).show()
                    }
                } else {
                    progressDialog.dismiss()
                    Log.e(TAG, " Falha na autenticação Google", task.exception)
                    Toast.makeText(
                        this,
                        "Falha na autenticação: ${task.exception?.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .addOnFailureListener { exception ->
                progressDialog.dismiss()
                Log.e(TAG, " Erro crítico na autenticação Google", exception)
                Toast.makeText(
                    this,
                    "Erro de conexão: ${exception.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }
}


package com.ap.pautaa.main

import com.ap.pautaa.extensions.logScreenView

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.Toast
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.airbnb.lottie.LottieAnimationView
import com.ap.pautaa.R
import com.ap.pautaa.TokenSyncWorker
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch

class LoginBottomSheet : BottomSheetDialogFragment() {

    private lateinit var auth: FirebaseAuth
    private lateinit var credentialManager: CredentialManager

    var onLoginSuccess: (() -> Unit)? = null

    companion object {
        const val TAG = "LoginBottomSheet"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Mantém isCancelable = false — só fecha após login ou pelo X
        isCancelable = false
        auth = FirebaseAuth.getInstance()
        credentialManager = CredentialManager.create(requireContext())
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.bottom_sheet_login, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val btnGoogle  = view.findViewById<MaterialButton>(R.id.btn_google_login)
        val progress   = view.findViewById<LottieAnimationView>(R.id.progress_login)
        val btnClose   = view.findViewById<ImageButton>(R.id.btn_close)

        // Botão X — dispensa o sheet sem obrigar login
        btnClose.setOnClickListener {
            dismissAllowingStateLoss()
        }

        btnGoogle.setOnClickListener {
            btnGoogle.isEnabled = false
            progress.visibility = View.VISIBLE
            startGoogleSignIn(
                onLoading = { },
                onDone    = {
                    btnGoogle.isEnabled = true
                    progress.visibility = View.GONE
                }
            )
        }
    }

    private fun startGoogleSignIn(onLoading: () -> Unit, onDone: () -> Unit) {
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
                val result = credentialManager.getCredential(
                    request = request,
                    context = requireActivity()
                )
                handleCredential(result.credential, onDone)
            } catch (e: GetCredentialException) {
                Log.e(TAG, "Credential error: ${e.message}", e)
                onDone()
                Toast.makeText(
                    requireContext(),
                    "Falha ao obter credencial Google: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun handleCredential(
        credential: androidx.credentials.Credential,
        onDone: () -> Unit
    ) {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            try {
                val googleIdToken = GoogleIdTokenCredential
                    .createFrom(credential.data)
                    .idToken
                firebaseAuthWithGoogle(googleIdToken, onDone)
            } catch (e: GoogleIdTokenParsingException) {
                Log.e(TAG, "Token inválido", e)
                onDone()
                Toast.makeText(requireContext(), getString(R.string.token_invalido), Toast.LENGTH_SHORT).show()
            }
        } else {
            onDone()
            Toast.makeText(requireContext(), getString(R.string.credencial_nao_suportada), Toast.LENGTH_SHORT).show()
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String, onDone: () -> Unit) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener(requireActivity()) { task ->
                onDone()
                if (task.isSuccessful) {
                    Log.d(TAG, "Login Google OK — uid: ${auth.currentUser?.uid}")
                    val uid = auth.currentUser?.uid ?: return@addOnCompleteListener
                    TokenSyncWorker.agendar(requireContext(), uid)
                    dismissAllowingStateLoss()
                    onLoginSuccess?.invoke()
                } else {
                    Log.e(TAG, "Falha Firebase", task.exception)
                    Toast.makeText(
                        requireContext(),
                        "Falha na autenticação: ${task.exception?.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
    }
    override fun onResume() {
        super.onResume()
        logScreenView(this::class.java.simpleName)
    }

}
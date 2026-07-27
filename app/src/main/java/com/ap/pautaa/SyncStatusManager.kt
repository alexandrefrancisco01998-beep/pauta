package com.ap.pautaa

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper

/**
 * Monitoriza o estado da ligacao a internet e notifica a UI.
 *
 * Quando o professor lanca notas sem internet, o Room guarda localmente
 * e o Firebase envia automaticamente quando a ligacao for restaurada
 * (requer setPersistenceEnabled(true) — ver FirebaseConfig).
 *
 * Este gestor apenas informa a UI sobre o estado actual.
 *
 * Uso no Fragment:
 *
 *   private lateinit var syncStatus: SyncStatusManager
 *
 *   override fun onViewCreated(...) {
 *       syncStatus = SyncStatusManager(
 *           context      = requireContext(),
 *           onPendente   = { binding.bannerSyncPendente.visibility = View.VISIBLE },
 *           onSincronizado = { binding.bannerSyncPendente.visibility = View.GONE }
 *       )
 *       syncStatus.iniciar()
 *   }
 *
 *   override fun onDestroyView() {
 *       super.onDestroyView()
 *       syncStatus.parar()
 *   }
 */
class SyncStatusManager(
    private val context: Context,
    private val onPendente: () -> Unit,
    private val onSincronizado: () -> Unit
) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    // Handler ligado a main thread. Passado ao registerNetworkCallback para que
    // onAvailable/onLost rodem na UI thread — por padrao correm numa HandlerThread
    // interna do sistema, e mexer em Views nessa thread causa CalledFromWrongThreadException.
    private val mainHandler = Handler(Looper.getMainLooper())

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {

        override fun onAvailable(network: Network) {
            // Internet disponivel — backup sera sincronizado pelo Firebase automaticamente
            onSincronizado()
        }

        override fun onLost(network: Network) {
            // Internet perdida — notas ficam pendentes no Room ate reconectar
            onPendente()
        }
    }

    /**
     * Inicia a monitorizacao. Chamar em onViewCreated ou onResume.
     */
    fun iniciar() {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        // O 3º parametro garante que as callbacks rodam na main thread
        connectivityManager.registerNetworkCallback(request, networkCallback, mainHandler)

        // Verifica o estado actual no momento em que inicia
        val temInternet = connectivityManager.activeNetwork?.let { network ->
            connectivityManager
                .getNetworkCapabilities(network)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } ?: false

        if (!temInternet) onPendente() else onSincronizado()
    }

    /**
     * Para a monitorizacao. Chamar em onDestroyView ou onPause.
     * Obrigatorio para evitar memory leaks.
     */
    fun parar() {
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (e: IllegalArgumentException) {
            // Callback ja foi removido — ignorar
        }
    }
}
